# Splitting `BTraceUtils` into a core DSL and extension services

**Status:** in progress. Phase 1 (profiler removal) done in b74c66ce; phase 2 (permissions) done in 5baeb136, scanner rules in the commit after it. Phase 3 (core DSL, 63 methods, clean-room batch 6 in internal/cleanroom/dsl) done in the commit after that. Phase 4: scanner precision for management beans in 880cabb7; env, jvmcontrol, sysprops, memory, dump and jfr extensions in bcd5ea0e (ExtensionContext.resolveFileName added for dump; btrace-dump scans to FILE_WRITE, FILE_READ and MEMORY_INFO). Thread calls judged by what they do in 93448575 (context class loader needs THREADS and CLASSLOADER; btrace-otel gains CLASSLOADER). btrace-threads (THREAD_INFO) and btrace-classloader (CLASSLOADER, THREADS) with clean-room batch 7 and ExtensionContext.callerClass in the commit after it; deadlocks added to the clean room (Sun logic in BTraceRuntime). j.u.c narrowed and ExtensionContext.send reported as MESSAGING in 9972ac37 (contracts, llm-trace, rag-quality, gpu-bridge become unprivileged). Own-thread getStackTrace exempt from THREAD_INFO in ff5cb546. btrace-utils services (7, MESSAGING only), clean-room batch 8, processId and speculation hooks in d91e3058. btrace-core no longer shaded into impl jars, scanner Windows path fix, in 9c444c6e. Stack tracker max-locals fix (injected-service slots overwrote script locals after a branch) in 8115d810. btrace-reflection (46 methods, REFLECTION) with clean-room batch 9 in 93efcf79; decisions there: `field` returns the API handle `FieldRef` instead of `java.lang.reflect.Field` (service signatures may not use reflect types), `field(String className, ...)` dropped (rewriter: `field(classForName(name), f)`), `getDouble(String,Class)` becomes `getDoubleStatic`. Phase 5 (rewriter) in 86dc7c99: `BTraceUtilsCalls` with the 533-entry `BTraceUtilsCallTable` in btrace-agent, run from `LegacyExtensionUsageRewriter` so fresh probes, packs and class files all pass through it; deviations from this plan: load time only, no compile-time rewrite (the compiler cannot know which extensions the agent has, and golden data stays unchanged); the existing `bootstrapServiceCall` is reused; class files below 52 are still upgraded by the legacy rewriter, not refused; `Field` becomes `FieldRef` throughout the class whenever btrace-reflection is installed; `field(String,...)` resolves the class through btrace-classloader, or `BTraceUtils.classForName` without it. Appendix errors found by the coverage test: `$` methods missing from my extraction, `serialize` takes `Object`, `availableProcessors` returns `int` (widened), perf counters go to `io.btrace.jvmstat.PerfCounters` (legacy rewriter), `Counters`/`Profiling` no longer exist in `BTraceUtils`. Phase 6 (compat=btrace2) in aacbf9ae: the rewriter marks a class in which it rewrote a call with `@io.btrace.extension.RewrittenProbe` (runtime-visible, on the boot path next to `ExtensionBridge`); `ExtensionIndy` reads it from the calling probe class and the deploy check reads it from the bytecode, and `PermissionPolicy.blockReason(id, required, rewrittenProbe)` allows the split extensions for marked probes under `compat=btrace2` (deny= and denyExtensions still win); a refusal of a marked probe points at the switch; each probe relying on it is reported to the log and the client with the `allowExtensions=`/`grant=` that would replace it; startup warning; agent option, policy file key, `btrace --compat` (only when the client loads the agent), `btracex policy set --compat btrace2|none`. Extensions without `BTrace-Permission-Rules` (now read into `ExtensionDescriptorDTO.getPermissionRules()`, 1 when absent; the plugin already wrote it) are not refused for undeclared ENVIRONMENT/JVM_CONTROL under the switch, with a warning. Plan errors: there are ten split extensions, not eleven (the table lists ten); THREADS is unlocked too (btrace-classloader declares it). Also fixed: agent and client help still said grant/deny/grantAll have no effect. Phase 7 in 422b4eb8: 36 samples, the oneliner generator (btrace-utils services for count, numeric filters and stack depth; btrace-utils is a test dependency of btrace-compiler), docs, tutorials, demos, release-smoke and qe probes on the DSL and services; demos 04/05 policies gain btrace-reflection; extension guide table; PrinterService removed (integration and smoke probes print a TextService value instead); BTraceUtils @Deprecated; verifier message names the DSL; guardrail G16 check_btraceutils_use.py (per-line or before-a-fence `btraceutils:` marker, legacy/ skipped). Found while smoking samples, fixed in 33786612: @Injected reads in <clinit> were never rewritten (NoSuchFieldError; pre-existing on main), and an injected field named `runtime` captured the agent's own runtime field. Next: tier A/B Sun lines.

**Correction (2026-12-20):** `fa2cd871` on `main` already moved the jvmstat counters (`perfInt`, `perfLong`, `perfString`) out of `BTraceUtils` into the `btrace-jvmstat` extension (`PerfCounters`), so the `btrace-perfcounters` extension below is dropped; the counts in the tables still include its 3 signatures.
**Target:** 3.1.0. `BTraceUtils` is deprecated once everything below has landed; it is removed in a later release.
**Builds on:** `internal/superpowers/specs/2026-05-03-btrace-core-dsl-indy-design.md` (core DSL, `invokedynamic` linking, extensions through `@Injected`). It replaces `internal/superpowers/plans/2026-05-03-btrace-utils-split.md`.

## Goal

`BTraceUtils` is a god class: 6,193 lines and 548 public static methods (319 distinct signatures), spread over the class and its 17 nested classes. It is also about one third Sun Microsystems code, which is why it is on the GPLv2+CPE list.

After the split:

- `io.btrace.BTrace`, the flat core DSL, holds what nearly every probe needs and what only the probe runtime can provide. It grows from 34 to 63 signatures.
- Everything else moves into extension services, which scripts reach through `@Injected` fields. The services are grouped into eleven extensions by the permissions they need, so a probe is granted no more than it uses.
- The method profiler (`BTraceUtils.Profiling`, `io.btrace.core.Profiler`) is removed rather than migrated.
- Scripts written against `BTraceUtils`, as source or already compiled, are rewritten automatically: each call goes to its core op or to an extension service. Script authors change nothing.
- `BTraceUtils` itself is then only a deprecated fallback, and can be deleted later without breaking anyone.

## Rules used for the split

1. **Core** means one of two things: a one-liner nearly every probe uses (printing, `str`, string basics, time, current thread, stack, object identity, exit), or something only the probe runtime can answer (probe arguments, probe class, method and line, instrumentation level).
2. **Everything else is an extension service.** Each service covers one concern. Services share an extension only when they need exactly the same permission set (least privilege).
3. **No paraphrased Sun code.** Where a `BTraceUtils` body is real Sun-written logic, the new implementation is written from a behaviour description by someone who has not read that body. That rules out a port and also rules out a light rewrite. One-line delegations to `BTraceRuntime` (Apache, under the 30% threshold) or the JDK are simply called directly.
4. **New code never calls `BTraceUtils`.** The DSL methods that call it today (`print`, `println`, `printf`, `printStack`, `size`, `exit`) switch to `BTraceRuntime`.

## Summary

| Destination | Signatures | Notes |
|---|---:|---|
| Core DSL, already there | 15 | |
| Core DSL, mapped onto an existing op | 13 | `strcat` → `concat`, `timeNanos` → `monotonic`, `jstack()` → `printStack()` and similar |
| Core DSL, new | 29 | print/println overloads, probe context, `$`/`$length`, instrumentation level, `instanceOf`, `compare` |
| `btrace-utils` (`MESSAGING`) | 143 | text, numbers, collections, speculation, class metadata, current-thread stacks, process numbers |
| `btrace-reflection` (`REFLECTION`) | 48 | field lookup and access, field printing |
| `btrace-jfr` (`JFR_EVENTS`) | 14 | JFR event preparation, fields, commit |
| `btrace-memory` (`MEMORY_INFO`) | 12 | heap, pools, GC counts and time |
| `btrace-threads` (`THREAD_INFO`) | 10 | all-thread stacks, deadlocks, thread counts |
| `btrace-sysprops` (`SYSTEM_PROPS`) | 10 | system properties, JVM arguments, class and library paths |
| Removed: `Profiling` | 9 | refused at load with a clear message (see below) |
| `btrace-classloader` (`CLASSLOADER`) | 5 | `classForName`, class loaders |
| `btrace-env` (`ENVIRONMENT`, new) | 3 | environment variables |
| `btrace-jvmcontrol` (`JVM_CONTROL`, new) | 2 | `gc`, `runFinalization` |
| `btrace-dump` (`FILE_WRITE`) | 3 | `dumpHeap`, `serialize` |
| **Total** | **319** | |

## Core DSL after the split (63 signatures)

**Already there (34):** `print(String)`, `println(String)`, `println()`, `printf`, `str` (Object, boolean, int, long, float, double), `concat`, `substr(String,int,int)`, `matches`, `startsWith`, `endsWith`, `length`, `abs`/`min`/`max` (long and double), `timestamp`, `monotonic`, `currentThread`, `threadName`, `threadId`, `stackTrace`, `printStack`, `stackDepth`, `className`, `identity`, `size`, `exit`.

**New (29):**

| Group | Signatures |
|---|---|
| Output | `print` and `println` for `Object`, `boolean`, `char`, `int`, `long`, `float`, `double` (14); `printArray(Object[])` |
| Strings | `str(char)`, `str(Object[])`, `substr(String,int)`, `identityStr(Object)` |
| Objects | `instanceOf(Object,String)`, `compare(Object,Object)` |
| Probe context | `probeClass()`, `probeMethod()`, `probeLine()`, `$(int)`, `$(String)`, `$length()` |
| Control | `getInstrumentationLevel()`, `setInstrumentationLevel(int)` |

`probeClass()`, `probeMethod()` and `probeLine()` need the instrumentor to supply probe metadata at the call site; the May 2026 design already notes this. **Outcome (phase 3):** no instrumentor change was needed. `probeClass()` uses the runtime's `getCallerClass`, and `probeMethod()`/`probeLine()` read the stack skipping the `io.btrace.runtime.auxiliary` handler frames, which gives the same answer on JDK 8 and 21.

## Extension services, grouped by permission

An extension declares one permission set in its manifest (`BTrace-Extension-Permissions`). Everything inside it shares that set:

- **At link time**, `PermissionPolicy.blockReason` decides for each extension. It blocks an extension that `denyExtensions` names or that declares a permission listed in `deny=`. It lets a privileged extension link only when `allowExtensions` names it, `allowPrivileged`/`grantAll` is set, or `grant=` lists every privileged permission it declares. This is the only permission gate (see the prerequisite below).

The operator therefore decides per extension. If harmless and risky services shared an extension, allowing the harmless part would also allow the risky part, and denying the risky part would also take away the harmless part. The rule is: **services that need the same permission set share an extension; a different set means a different extension.** Separate extensions also make `deny=` precise: `deny=SYSTEM_PROPS` takes away `btrace-sysprops` and `btrace-perfcounters` and nothing else. Default-tier permissions cannot be denied, so `btrace-utils` and `btrace-jfr` can only be turned off by ID (`denyExtensions=`).

Today none of these methods are gated: every `BTraceUtils` method works in every probe. The split is what introduces the permission checks.

| Extension | Permission set (tier) | Services | Signatures |
|---|---|---|---:|
| `btrace-utils` | `MESSAGING` (default) | `TextService` (20), `NumbersService` (31), `CollectionsService` (60), `SpeculationService` (4), `ClassInfoService` (11), `StackService` (9), `RuntimeInfoService` (8) | 143 |
| `btrace-jfr` | `JFR_EVENTS` (default) | `JfrService` | 14 |
| `btrace-threads` | `THREAD_INFO` (standard) | `ThreadsService` | 10 |
| `btrace-memory` | `MEMORY_INFO` (standard) | `MemoryService` | 12 |
| `btrace-sysprops` | `SYSTEM_PROPS` (standard) | `SystemPropertiesService` | 10 |
| `btrace-env` | `ENVIRONMENT` (privileged, new) | `EnvironmentService` | 3 |
| `btrace-jvmcontrol` | `JVM_CONTROL` (privileged, new) | `JvmControlService` | 2 |
| `btrace-reflection` | `REFLECTION` (privileged) | `ReflectionService` | 48 |
| `btrace-classloader` | `CLASSLOADER` (privileged) | `ClassLoaderService` | 5 |
| `btrace-dump` | `FILE_WRITE` (privileged) | `DumpService` | 3 |
| **Total** | | | **253** |

What each service covers:

| Service | Methods | Why it sits there | Runtime access needed |
|---|---|---|---|
| `TextService` | `compareTo`/`strcmp`, `compareToIgnoreCase`/`stricmp`, `indexOf`, `lastIndexOf`, `strstr`, `pattern`/`regexp`, `matches(Pattern,String)`, `toHexString`, `newStringBuilder`, `append`, `length(Appendable)`, `formatTimestamp()` | pure functions | none |
| `NumbersService` | `parse*`, `box`/`unbox`, `random`, `log`, `log10`, `exp`, `isNaN`, `isInfinite` | pure functions | none |
| `CollectionsService` | `newHashMap`, `newWeakMap`, `newDeque`, map/collection/deque operations, atomics, `weakRef`/`softRef`/`deref`, `printMap`/`printStringMap`/`printNumberMap`/`printNumber` | only the probe's own objects; printing needs `MESSAGING` | `ExtensionContext.send(ClientMessage)` |
| `SpeculationService` | `speculation`, `speculate`, `commit(int)`, `discard` | buffers the probe's own output | **a new hook** to the runtime's `specQueueManager`, which `ExtensionContext` does not expose |
| `ClassInfoService` | `classOf`, `name(Class)`, `accessFlags(Class)`, `isAssignableFrom`, `isInstance`, `getSuperclass`, `isInterface`, `isArray`, `isPrimitive`, `getComponentType`, `hash` | public `Class` metadata of objects the probe already holds; nothing bypasses access checks or loads classes | none |
| `StackService` | `jstack(int)`, `jstackStr(int)`, `jstack`/`jstackStr` for a `Throwable`, `threadState`, `holdsLock`, `isInteruppted` | the current thread or an object the probe already holds | output to the client |
| `RuntimeInfoService` | `getpid`, `availableProcessors`, `vmUptime`, `vmStartTime`, `systemLoadAverage`, `processCPUTime`, `currentThreadCpuTime`, `currentThreadUserTime` | process-level numbers with no names, paths or contents in them; no permission, decided 2026-12-20 | none |
| `JfrService` | `prepareEvent`, `setEventField`, `shouldCommit`, `commit`, `begin`, `end` | `JFR_EVENTS` | none: the event objects are core types the instrumentor creates |
| `ThreadsService` | `jstackAll…`, `jstackAllStr…`, `deadlocks`, `threadCount`, `peakThreadCount`, `totalStartedThreadCount`, `daemonThreadCount` | other threads' stacks and state | output to the client |
| `MemoryService` | `freeMemory`, `totalMemory`, `maxMemory`, `heapUsage`, `nonHeapUsage`, `MemoryUsage` accessors, `finalizationCount`, `getTotalGcTime`, `getMemoryPoolUsage` | memory and GC information | none |
| `SystemPropertiesService` | `property`, `properties`, `printProperties`, `vmArguments`, `printVmArguments`, `vmVersion`, `isBootClassPathSupported`, `bootClassPath`, `classPath`, `libraryPath` | all of it is system properties or the JVM command line | none |
| `EnvironmentService` | `getenv(String)`, `getenv()`, `printEnv` | environment variables often hold credentials | none |
| `JvmControlService` | `gc`, `runFinalization` | they change the target JVM's state instead of reading it | none |
| `ReflectionService` | `field` (4), the `get*`/`get*Static` getters (36), `printFields`, `printStaticFields`, `declaringClass`/`name`/`type`/`accessFlags` of a `Field` | reads private fields through `setAccessible` | the caller's class loader, which `BTraceRuntime.getCallerClassloader` provides today |
| `ClassLoaderService` | `classForName` (2), `contextClassLoader`, `loader`, `parentLoader` | loads and initialises classes, hands out loaders | the caller's class loader |
| `DumpService` | `dumpHeap` (2), `serialize` | writes files | none |

`ClassInfoService` and `ReflectionService` split one `BTraceUtils` group. `getStatic*(String, Class)` takes a `Class` that a probe gets either from `ClassInfoService.classOf` or from `ClassLoaderService.classForName`, so a probe needs `CLASSLOADER` only if it really loads a class by name.

All eleven extensions go into `releaseExtensionProjects`, so they ship in the distribution and are embedded in the fat agent. `btrace-utils` already exists; its current `PrinterService` is dissolved because printing is core. The other ten are new projects.

## Removing the profiler

**Done:** b74c66ce (2026-12-20).

`BTraceUtils.Profiling` (9 signatures) and the `io.btrace.core.Profiler` type are removed, not migrated. None of it is Sun code, so there is no licensing angle.

- **Removed with it:**
  - `Profiler` in `btrace-core` (on the public-API guardrail list);
  - `MethodInvocationProfiler` and `MethodInvocationRecorder` in `btrace-runtime` and their tests;
  - the `newProfiler` hooks in `BTraceRuntime` and `BTraceRuntimeImplBase`;
  - the `Profiler` special cases in `BTraceMBean`;
  - the `Profiling.java` sample;
  - `ProfilerBenchmark`.
- **Old scripts:** a probe that calls `Profiling.*` or declares a `Profiler` field is refused at load with a message saying the profiler was removed, the same way as `@OnProbe`. The compiler reports the same thing as an error.
- **Test data:** the `issues/BTRACE256` test script uses the profiler. It needs replacing or deleting, along with its golden file. That test already fails on unmodified `main` on Windows.

## Rewriting old scripts

The rewriter maps every `INVOKESTATIC` on `io/btrace/core/BTraceUtils` or one of its nested classes using a single table, the appendix of this document turned into code.

- **At compile time.** The compiler's `Postprocessor` rewrites calls before the existing DSL rewriter turns core calls into `invokedynamic`. Scripts written against `BTraceUtils` still compile and come out using the new API.
- **At load time.** The agent rewrites precompiled probe classes and packs (3.0 and earlier) when it loads them. It runs after the existing upgrade visitors, so `com.sun.btrace` and `org.openjdk.btrace` scripts get the same treatment.
- **Core targets** become `invokedynamic` calls to `BTraceBootstrap`, like every DSL call. Renames are mechanical: `exit()` pushes 0 and calls `exit(int)`. `matches(regex, input)` swaps its two arguments and calls `matches(input, regex)`.
- **Extension targets** need a new bootstrap, `ExtensionIndy.bootstrapServiceCall`. It takes the service interface as a bootstrap argument, finds the service instance the same way an `@Injected` field does, and binds the method. The call keeps the `BTraceUtils` call's arguments. The verifier's list of allowed bootstraps grows by this one entry.
- **Permissions of rewritten probes.** The rewriter marks a probe whose `BTraceUtils` calls it rewrote. Permissions are then enforced the same way for old and new probes: per extension, by the extension policy, when the call links.
- **Missing extension.** While `BTraceUtils` still exists, a call whose extension is not installed stays on `BTraceUtils`, with a warning naming the extension. Once `BTraceUtils` is removed, the probe is refused at load with a message naming the extension.
- **Missing permission.** The extension does not link, and the probe is refused with the policy's message (the `allowExtensions=` or `grant=` value that would allow it), plus a pointer to the `compat=btrace2` switch (below). The call never falls back to `BTraceUtils`: that would bypass the check this split exists to add.
- **Class files older than Java 8.** BTrace supports Java 8 and later only, and the compiler already emits version 52. A precompiled probe with a class version below 52 is refused at load with a message to recompile it with the 3.1.0 compiler. Nothing raises versions or computes frames.
- **Coverage test.** A test reads every public static method of `BTraceUtils` and its nested classes by reflection. It fails if any method has no entry in the table (a target or "removed"), or if a target does not exist with a compatible descriptor. This keeps the mapping complete for as long as `BTraceUtils` exists.

## BTrace 2 compatibility switch

A single switch lets old probes run as they did under BTrace 2. It turns on every extension a `BTraceUtils` call can be rewritten to, together with the privileges those extensions need.

- **How to turn it on.** Agent option `compat=btrace2`, the same for the client (`btrace --compat btrace2`) and the policy file (`btracex policy set --compat btrace2`). It is off by default. A value rather than a boolean leaves room for later compatibility levels.
- **What it allows.** The eleven split extensions are linked even where they are privileged. This is equivalent to listing all eleven ids in `allowExtensions`, not to `allowPrivileged=true`, so other privileged extensions such as `btrace-otel` stay blocked. The privileged permissions this unlocks are `REFLECTION`, `CLASSLOADER`, `FILE_WRITE`, `ENVIRONMENT` and `JVM_CONTROL`.
- **Extensions built before 3.1.0.** Since 3.1.0 the permission scanner (`BytecodePermissionRules`, shared by the Gradle plugin and the agent) reports `System.getenv`, `ProcessBuilder.environment` as `ENVIRONMENT` and `System`/`Runtime` `gc`/`runFinalization` and `MemoryMXBean.gc` as `JVM_CONTROL` (decided 2026-12-20). The agent rescans an extension's implementation at load and refuses it when the scan finds a permission the manifest does not declare, so a third-party extension built before 3.1.0 that reads an environment variable is refused until it is rebuilt. With `compat=btrace2` the agent does not refuse an extension for missing `ENVIRONMENT` or `JVM_CONTROL` when its manifest was written before 3.1.0; it logs a warning naming the extension and the permission instead. The manifest does not record which plugin wrote it (`BTrace-API-Version` is a requirement), so 3.1.0's plugin adds an attribute such as `BTrace-Permission-Rules: 2`; a manifest without it counts as pre-3.1.0. None of the bundled extensions is affected: their scanned permissions do not change.
- **Which probes it applies to.** Only probes whose `BTraceUtils` calls were rewritten, at compile time or at load time. For a probe written against the new API, the eleven extensions are still subject to the normal policy. A probe still links only the extensions it calls.
- **Visibility.** At startup the agent logs one warning saying the switch is on and listing what it allows. For each probe that relies on it, the agent logs the permissions it actually used, so users can replace the switch with exact grants.
- **Lifetime.** The switch lives as long as `BTraceUtils` rewriting does, and goes away when `BTraceUtils` is removed.

**Prerequisite, done on branch `btraceutils-split`: one permission gate.** Before 3.1.0 there were two half-gates:

- a per-probe check in `Client.java`, which compared permissions recorded in the probe with `grant=`, `deny=` and `grantAll=`;
- the per-extension link policy.

The per-probe check was dead code. Since f476295e (2026-01-07) removed `@RequestPermission`, nothing records permissions in a probe. The compiler still collected some, but never read them back. `grant=` and the other two options therefore did nothing, and 0b672edb documented that.

The cleanup makes the extension policy the single model:

- **Policy rules.** `grant=`, `deny=` and `grantAll=` are now rules of the policy, in agent arguments and in the policy file (`grant=`, `deny=`). `btracex policy set` gains `--grant` and `--deny`.
- **Tiers mean what they say.** Default permissions cannot be denied, standard ones can, and privileged ones need a grant or an allow.
- **Per-probe plumbing removed.** The probe check, the compiler's collector, the probe permission API, the `SharedSettings` grant/deny/grantAll state and the "no effect" warning are gone. Packs still have their permission block: it is skipped on read and written empty.
- **Extension context.** `ExtensionContext.getPermissions()` and `hasPermission()` now report the calling extension's own declared permissions, and are deprecated.
- **Unused permissions.** `AGGREGATION` and `PROFILING` are deprecated.

What this means for the switch: `compat=btrace2` is a policy rule too. It allows the eleven split extensions when the calling probe is a rewritten one. The policy check at link time has the calling probe class (`ExtensionIndy`), so no permission list has to be recorded in old probes.

## Clashes and how they are resolved

| Clash | Resolution |
|---|---|
| `timestamp()` returns a `long` in the DSL but a formatted `String` in `BTraceUtils` | The DSL keeps the `long`. The `String` forms go to `TextService.formatTimestamp()` and `formatTimestamp(String)`. |
| `matches(regex, input)` in `BTraceUtils` against `matches(input, regex)` in the DSL | The rewriter swaps the arguments. |
| `size(Object)` is `sizeof` in the DSL; `size(Map)` and `size(Collection)` count entries in `BTraceUtils` | The entry counts go to `CollectionsService.size`, so the DSL has a single meaning for `size`. |
| `substr(s, start, x)`: the third parameter is called `length` in `BTraceUtils` and `end` in the DSL | Both pass it to `String.substring` as an end index, so it maps directly. `BTraceUtils`'s parameter name is misleading. |
| `str(Object)` prints an enum's `name()` in `BTraceUtils` but not in the DSL | Add the enum case to the DSL, so rewritten scripts print what they printed before. |

## Methods that need a fresh implementation

Rule 3 applies to the methods whose `BTraceUtils` body is mostly non-trivial Sundararajan code (`git blame -w -M -C -C`). They are marked "yes" in the appendix: 68 signatures from 35 bodies, all overloads of the same names counted. That covers the `jstack` family, the reflective field getters, `printFields`/`printStaticFields`, `probeMethod`/`probeLine`, `printArray`, `identityStr`, `hash`, `contains`, `deref`, `classForName`, `field`, `getpid` and `str`.

Proposed method: I write a behaviour description of each one (inputs, outputs, edge cases, observable output format) with tests. A separate agent that has not seen `BTraceUtils` implements against that description and the Apache runtime APIs.

## Other consequences

- **Core op registration.** `Main.registerCoreOps` lists DSL methods by hand. It should register every public static method of `io.btrace.BTrace` by reflection, so a new DSL method cannot be forgotten.
- **Golden test data.** The agent's instrumentation tests compile scripts that use `BTraceUtils`. Rewriting at compile time changes most of the golden files under `instrumentorTestData`; they need `-PupdateTestData` and a review of the diff.
- **Samples, docs and the oneliner generator move to the new API in 3.1.0.** Nothing shipped in 3.1.0 calls `BTraceUtils`; a guardrail check keeps it that way. Each sample declares only the extensions it uses, so the samples also show which permissions each kind of probe needs. The samples were rewritten clean-room (batch 5) and are Apache.
- **Memory and VM methods stay out of the JMX extension.** They read MXBeans too, but they go to `btrace-memory`, `btrace-threads`, `btrace-sysprops` and `btrace-utils` by permission. The planned JMX extension does not take them over.
- **Old probes can lose access.** A probe that used reflection, `classForName`, `getenv`, `gc`, `runFinalization`, `dumpHeap` or `serialize` through `BTraceUtils` worked without any grant. After the split it needs the permission and an allowed privileged extension, or it is refused at load with a message saying exactly what to grant. `compat=btrace2` restores the old behaviour in one step. The 3.1.0 release notes have to call out both.
- **Two new permissions.** `Permission` gets two privileged constants: `ENVIRONMENT` (read environment variables; risk: credential disclosure) and `JVM_CONTROL` (trigger actions that change the target JVM's state, such as GC and finalization; risk: pauses and performance impact). Both go after the existing privileged entries, because `isDefault`/`isStandard`/`isPrivileged` compare ordinals. That touches `getRiskDescription`, `PermissionSet` parsing, the CLI help and the extension Gradle plugin's validation.
- **Unused methods.** 119 of the 205 names are used nowhere in the repository: not in samples, docs, tests, extensions or the oneliner generator. They still need mapping, because users' scripts may call them.

## Decisions

Settled on 2026-12-20:

- extensions are split by permission set (least privilege);
- memory and VM methods do not go to the JMX extension;
- probe classes below Java 8 are refused;
- samples, docs and the oneliner generator move to the new API in 3.1.0;
- the clean-room method applies to the Sun-logic methods;
- environment variables get a new privileged `ENVIRONMENT` permission;
- `gc` and `runFinalization` get a new privileged `JVM_CONTROL` permission;
- `RuntimeInfoService` needs no permission;
- a `compat=btrace2` switch turns on everything old `BTraceUtils` calls need;
- the switch applies only to rewritten probes, and the permission model is cleaned up first (done on `btraceutils-split`: one per-extension policy, with `grant=`, `deny=` and `grantAll=` as its rules).

No open questions remain.

## Appendix: every `BTraceUtils` signature

"Used" counts calls in shipped samples, docs and the oneliner generator; the counts are by name, so they are approximate. "Fresh implementation" means the body is mostly Sun-written logic (rule 3), marked by name, so every overload of such a name is included.

| `BTraceUtils` group | Signature | Goes to | Target | Used in samples/docs/oneliner | Fresh implementation |
|---|---|---|---|---:|---|
| top | `compare(Object,Object)` | core DSL (new) | `compare(Object,Object)` | 3 |  |
| top | `getInstrumentationLevel()` | core DSL (new) | `getInstrumentationLevel()` | 1 |  |
| top | `hash(Object)` | `btrace-utils` ClassInfoService | `hash(Object)` |  | yes |
| top | `identityHashCode(Object)` | core DSL (renamed) | `identity(Object)` | 1 |  |
| top | `identityStr(Object)` | core DSL (new) | `identityStr(Object)` | 2 | yes |
| top | `instanceOf(Object,String)` | core DSL (new) | `instanceOf(Object,String)` |  |  |
| top | `loader(Class)` | `btrace-classloader` ClassLoaderService | `loader(Class)` | 2 |  |
| top | `parentLoader(ClassLoader)` | `btrace-classloader` ClassLoaderService | `parentLoader(ClassLoader)` |  |  |
| top | `print(Object)` | core DSL (new) | `print(Object)` | 17 |  |
| top | `print(boolean)` | core DSL (new) | `print(boolean)` | 17 |  |
| top | `print(char)` | core DSL (new) | `print(char)` | 17 |  |
| top | `print(double)` | core DSL (new) | `print(double)` | 17 |  |
| top | `print(float)` | core DSL (new) | `print(float)` | 17 |  |
| top | `print(int)` | core DSL (new) | `print(int)` | 17 |  |
| top | `print(long)` | core DSL (new) | `print(long)` | 17 |  |
| top | `printArray(Object[])` | core DSL (new) | `printArray(Object[])` | 5 | yes |
| top | `printMap(Map)` | `btrace-utils` CollectionsService | `printMap(Map)` | 2 |  |
| top | `printNumber(String,Number)` | `btrace-utils` CollectionsService | `printNumber(String,Number)` |  |  |
| top | `printNumberMap(String,Map)` | `btrace-utils` CollectionsService | `printNumberMap(String,Map)` | 3 |  |
| top | `printStringMap(String,Map)` | `btrace-utils` CollectionsService | `printStringMap(String,Map)` |  |  |
| top | `println()` | core DSL (existing) | `println()` | 226 |  |
| top | `println(Object)` | core DSL (new) | `println(Object)` | 226 |  |
| top | `println(boolean)` | core DSL (new) | `println(boolean)` | 226 |  |
| top | `println(char)` | core DSL (new) | `println(char)` | 226 |  |
| top | `println(double)` | core DSL (new) | `println(double)` | 226 |  |
| top | `println(float)` | core DSL (new) | `println(float)` | 226 |  |
| top | `println(int)` | core DSL (new) | `println(int)` | 226 |  |
| top | `println(long)` | core DSL (new) | `println(long)` | 226 |  |
| top | `probeClass()` | core DSL (new) | `probeClass()` | 1 |  |
| top | `probeLine()` | core DSL (new) | `probeLine()` |  | yes |
| top | `probeMethod()` | core DSL (new) | `probeMethod()` |  | yes |
| top | `setInstrumentationLevel(int)` | core DSL (new) | `setInstrumentationLevel(int)` | 6 |  |
| top | `sizeof(Object)` | core DSL (renamed) | `size(Object)` | 2 |  |
| top | `timeMillis()` | core DSL (renamed) | `timestamp()` | 1 |  |
| top | `timeNanos()` | core DSL (renamed) | `monotonic()` | 9 |  |
| Strings | `append(Appendable,String)` | `btrace-utils` TextService | `append(Appendable,String)` |  |  |
| Strings | `compareTo(String,String)` | `btrace-utils` TextService | `compareTo(String,String)` |  |  |
| Strings | `compareToIgnoreCase(String,String)` | `btrace-utils` TextService | `compareToIgnoreCase(String,String)` |  |  |
| Strings | `concat(String,String)` | core DSL (existing) | `concat(String,String)` | 10 |  |
| Strings | `endsWith(String,String)` | core DSL (existing) | `endsWith(String,String)` | 1 |  |
| Strings | `indexOf(String,String)` | `btrace-utils` TextService | `indexOf(String,String)` |  |  |
| Strings | `lastIndexOf(String,String)` | `btrace-utils` TextService | `lastIndexOf(String,String)` |  |  |
| Strings | `length(Appendable)` | `btrace-utils` TextService | `length(Appendable)` | 6 |  |
| Strings | `length(String)` | core DSL (existing) | `length(String)` | 6 |  |
| Strings | `matches(Pattern,String)` | `btrace-utils` TextService | `matches(Pattern,String)` | 1 |  |
| Strings | `matches(String,String)` | core DSL (renamed) | `matches(String,String), arguments swapped` | 1 |  |
| Strings | `newStringBuilder()` | `btrace-utils` TextService | `newStringBuilder()` |  |  |
| Strings | `newStringBuilder(boolean)` | `btrace-utils` TextService | `newStringBuilder(boolean)` |  |  |
| Strings | `pattern(String)` | `btrace-utils` TextService | `pattern(String)` | 1 |  |
| Strings | `pattern(String,int)` | `btrace-utils` TextService | `pattern(String,int)` | 1 |  |
| Strings | `regexp(String)` | `btrace-utils` TextService | `regexp(String)` |  |  |
| Strings | `regexp(String,int)` | `btrace-utils` TextService | `regexp(String,int)` |  |  |
| Strings | `startsWith(String,String)` | core DSL (existing) | `startsWith(String,String)` | 1 |  |
| Strings | `str(Object)` | core DSL (existing) | `str(Object)` | 71 | yes |
| Strings | `str(Object[])` | core DSL (new) | `str(Object[])` | 71 | yes |
| Strings | `str(boolean)` | core DSL (existing) | `str(boolean)` | 71 | yes |
| Strings | `str(char)` | core DSL (new) | `str(char)` | 71 | yes |
| Strings | `str(double)` | core DSL (existing) | `str(double)` | 71 | yes |
| Strings | `str(float)` | core DSL (existing) | `str(float)` | 71 | yes |
| Strings | `str(int)` | core DSL (existing) | `str(int)` | 71 | yes |
| Strings | `str(long)` | core DSL (existing) | `str(long)` | 71 | yes |
| Strings | `strcat(String,String)` | core DSL (renamed) | `concat(String,String)` | 20 |  |
| Strings | `strcmp(String,String)` | `btrace-utils` TextService | `strcmp(String,String)` | 1 |  |
| Strings | `stricmp(String,String)` | `btrace-utils` TextService | `stricmp(String,String)` |  |  |
| Strings | `strlen(String)` | core DSL (renamed) | `length(String)` |  |  |
| Strings | `strstr(String,String)` | `btrace-utils` TextService | `strstr(String,String)` |  |  |
| Strings | `substr(String,int)` | core DSL (new) | `substr(String,int)` | 1 |  |
| Strings | `substr(String,int,int)` | core DSL (existing) | `substr(String,int,int)` | 1 |  |
| Strings | `toHexString(int)` | `btrace-utils` TextService | `toHexString(int)` |  |  |
| Strings | `toHexString(long)` | `btrace-utils` TextService | `toHexString(long)` |  |  |
| Numbers | `box(boolean)` | `btrace-utils` NumbersService | `box(boolean)` |  |  |
| Numbers | `box(byte)` | `btrace-utils` NumbersService | `box(byte)` |  |  |
| Numbers | `box(char)` | `btrace-utils` NumbersService | `box(char)` |  |  |
| Numbers | `box(double)` | `btrace-utils` NumbersService | `box(double)` |  |  |
| Numbers | `box(float)` | `btrace-utils` NumbersService | `box(float)` |  |  |
| Numbers | `box(int)` | `btrace-utils` NumbersService | `box(int)` |  |  |
| Numbers | `box(long)` | `btrace-utils` NumbersService | `box(long)` |  |  |
| Numbers | `box(short)` | `btrace-utils` NumbersService | `box(short)` |  |  |
| Numbers | `exp(double)` | `btrace-utils` NumbersService | `exp(double)` |  |  |
| Numbers | `isInfinite(double)` | `btrace-utils` NumbersService | `isInfinite(double)` |  |  |
| Numbers | `isInfinite(float)` | `btrace-utils` NumbersService | `isInfinite(float)` |  |  |
| Numbers | `isNaN(double)` | `btrace-utils` NumbersService | `isNaN(double)` |  |  |
| Numbers | `isNaN(float)` | `btrace-utils` NumbersService | `isNaN(float)` |  |  |
| Numbers | `log(double)` | `btrace-utils` NumbersService | `log(double)` | 1 |  |
| Numbers | `log10(double)` | `btrace-utils` NumbersService | `log10(double)` |  |  |
| Numbers | `parseBoolean(String)` | `btrace-utils` NumbersService | `parseBoolean(String)` |  |  |
| Numbers | `parseByte(String)` | `btrace-utils` NumbersService | `parseByte(String)` |  |  |
| Numbers | `parseDouble(String)` | `btrace-utils` NumbersService | `parseDouble(String)` | 1 |  |
| Numbers | `parseFloat(String)` | `btrace-utils` NumbersService | `parseFloat(String)` |  |  |
| Numbers | `parseInt(String)` | `btrace-utils` NumbersService | `parseInt(String)` |  |  |
| Numbers | `parseLong(String)` | `btrace-utils` NumbersService | `parseLong(String)` |  |  |
| Numbers | `parseShort(String)` | `btrace-utils` NumbersService | `parseShort(String)` |  |  |
| Numbers | `random()` | `btrace-utils` NumbersService | `random()` |  |  |
| Numbers | `unbox(Boolean)` | `btrace-utils` NumbersService | `unbox(Boolean)` |  |  |
| Numbers | `unbox(Byte)` | `btrace-utils` NumbersService | `unbox(Byte)` |  |  |
| Numbers | `unbox(Character)` | `btrace-utils` NumbersService | `unbox(Character)` |  |  |
| Numbers | `unbox(Double)` | `btrace-utils` NumbersService | `unbox(Double)` |  |  |
| Numbers | `unbox(Float)` | `btrace-utils` NumbersService | `unbox(Float)` |  |  |
| Numbers | `unbox(Integer)` | `btrace-utils` NumbersService | `unbox(Integer)` |  |  |
| Numbers | `unbox(Long)` | `btrace-utils` NumbersService | `unbox(Long)` |  |  |
| Numbers | `unbox(Short)` | `btrace-utils` NumbersService | `unbox(Short)` |  |  |
| Time | `millis()` | core DSL (renamed) | `timestamp()` | 1 |  |
| Time | `nanos()` | core DSL (renamed) | `monotonic()` |  |  |
| Time | `timestamp()` | `btrace-utils` TextService | `formatTimestamp()` | 7 |  |
| Time | `timestamp(String)` | `btrace-utils` TextService | `formatTimestamp(String)` | 7 |  |
| Threads | `currentThread()` | core DSL (existing) | `currentThread()` | 8 |  |
| Threads | `deadlocks()` | `btrace-threads` ThreadsService | `deadlocks()` | 3 |  |
| Threads | `deadlocks(boolean)` | `btrace-threads` ThreadsService | `deadlocks(boolean)` | 3 |  |
| Threads | `holdsLock(Object)` | `btrace-utils` StackService | `holdsLock(Object)` |  |  |
| Threads | `isInteruppted()` | `btrace-utils` StackService | `isInteruppted()` |  |  |
| Threads | `jstack()` | core DSL (renamed) | `printStack()` | 8 | yes |
| Threads | `jstack(Throwable)` | `btrace-utils` StackService | `jstack(Throwable)` | 8 | yes |
| Threads | `jstack(Throwable,int)` | `btrace-utils` StackService | `jstack(Throwable,int)` | 8 | yes |
| Threads | `jstack(int)` | `btrace-utils` StackService | `jstack(int)` | 8 | yes |
| Threads | `jstackAll()` | `btrace-threads` ThreadsService | `jstackAll()` | 2 |  |
| Threads | `jstackAll(int)` | `btrace-threads` ThreadsService | `jstackAll(int)` | 2 |  |
| Threads | `jstackAllStr()` | `btrace-threads` ThreadsService | `jstackAllStr()` |  | yes |
| Threads | `jstackAllStr(int)` | `btrace-threads` ThreadsService | `jstackAllStr(int)` |  | yes |
| Threads | `jstackStr()` | core DSL (renamed) | `stackTrace()` |  | yes |
| Threads | `jstackStr(Throwable)` | `btrace-utils` StackService | `jstackStr(Throwable)` |  | yes |
| Threads | `jstackStr(Throwable,int)` | `btrace-utils` StackService | `jstackStr(Throwable,int)` |  | yes |
| Threads | `jstackStr(int)` | `btrace-utils` StackService | `jstackStr(int)` |  | yes |
| Threads | `name(Thread)` | core DSL (renamed) | `threadName(Thread)` | 15 |  |
| Threads | `threadId(Thread)` | core DSL (existing) | `threadId(Thread)` | 2 |  |
| Threads | `threadState(Thread)` | `btrace-utils` StackService | `threadState(Thread)` |  |  |
| Collections | `addLast(Deque,Object)` | `btrace-utils` CollectionsService | `addLast(Deque,Object)` |  |  |
| Collections | `clear(Map)` | `btrace-utils` CollectionsService | `clear(Map)` |  |  |
| Collections | `contains(Collection,Object)` | `btrace-utils` CollectionsService | `contains(Collection,Object)` |  | yes |
| Collections | `contains(Object[],Object)` | `btrace-utils` CollectionsService | `contains(Object[],Object)` |  | yes |
| Collections | `containsKey(Map,Object)` | `btrace-utils` CollectionsService | `containsKey(Map,Object)` |  |  |
| Collections | `containsValue(Map,Object)` | `btrace-utils` CollectionsService | `containsValue(Map,Object)` |  |  |
| Collections | `copy(Collection,Collection)` | `btrace-utils` CollectionsService | `copy(Collection,Collection)` |  |  |
| Collections | `copy(Map,Map)` | `btrace-utils` CollectionsService | `copy(Map,Map)` |  |  |
| Collections | `get(Map,Object)` | `btrace-utils` CollectionsService | `get(Map,Object)` | 18 | yes |
| Collections | `isEmpty(Collection)` | `btrace-utils` CollectionsService | `isEmpty(Collection)` |  |  |
| Collections | `isEmpty(Map)` | `btrace-utils` CollectionsService | `isEmpty(Map)` |  |  |
| Collections | `newDeque()` | `btrace-utils` CollectionsService | `newDeque()` | 1 |  |
| Collections | `newHashMap()` | `btrace-utils` CollectionsService | `newHashMap()` | 5 |  |
| Collections | `newWeakMap()` | `btrace-utils` CollectionsService | `newWeakMap()` | 1 |  |
| Collections | `peek(Deque)` | `btrace-utils` CollectionsService | `peek(Deque)` |  |  |
| Collections | `peekFirst(Deque)` | `btrace-utils` CollectionsService | `peekFirst(Deque)` |  |  |
| Collections | `peekLast(Deque)` | `btrace-utils` CollectionsService | `peekLast(Deque)` |  |  |
| Collections | `poll(Deque)` | `btrace-utils` CollectionsService | `poll(Deque)` |  |  |
| Collections | `push(Deque,Object)` | `btrace-utils` CollectionsService | `push(Deque,Object)` |  |  |
| Collections | `put(Map,Object,Object)` | `btrace-utils` CollectionsService | `put(Map,Object,Object)` | 5 |  |
| Collections | `putAll(Map,Map)` | `btrace-utils` CollectionsService | `putAll(Map,Map)` |  |  |
| Collections | `remove(Map,Object)` | `btrace-utils` CollectionsService | `remove(Map,Object)` |  |  |
| Collections | `removeFirst(Deque)` | `btrace-utils` CollectionsService | `removeFirst(Deque)` |  |  |
| Collections | `removeLast(Deque)` | `btrace-utils` CollectionsService | `removeLast(Deque)` |  |  |
| Collections | `size(Collection)` | `btrace-utils` CollectionsService | `size(Collection)` | 6 |  |
| Collections | `size(Map)` | `btrace-utils` CollectionsService | `size(Map)` | 6 |  |
| Collections | `toArray(Collection)` | `btrace-utils` CollectionsService | `toArray(Collection)` |  |  |
| Atomic | `addAndGet(AtomicInteger,int)` | `btrace-utils` CollectionsService | `addAndGet(AtomicInteger,int)` |  |  |
| Atomic | `addAndGet(AtomicLong,long)` | `btrace-utils` CollectionsService | `addAndGet(AtomicLong,long)` |  |  |
| Atomic | `compareAndSet(AtomicInteger,int,int)` | `btrace-utils` CollectionsService | `compareAndSet(AtomicInteger,int,int)` |  |  |
| Atomic | `compareAndSet(AtomicLong,long,long)` | `btrace-utils` CollectionsService | `compareAndSet(AtomicLong,long,long)` |  |  |
| Atomic | `decrementAndGet(AtomicInteger)` | `btrace-utils` CollectionsService | `decrementAndGet(AtomicInteger)` |  |  |
| Atomic | `decrementAndGet(AtomicLong)` | `btrace-utils` CollectionsService | `decrementAndGet(AtomicLong)` |  |  |
| Atomic | `get(AtomicInteger)` | `btrace-utils` CollectionsService | `get(AtomicInteger)` | 18 | yes |
| Atomic | `get(AtomicLong)` | `btrace-utils` CollectionsService | `get(AtomicLong)` | 18 | yes |
| Atomic | `getAndAdd(AtomicInteger,int)` | `btrace-utils` CollectionsService | `getAndAdd(AtomicInteger,int)` |  |  |
| Atomic | `getAndAdd(AtomicLong,long)` | `btrace-utils` CollectionsService | `getAndAdd(AtomicLong,long)` |  |  |
| Atomic | `getAndDecrement(AtomicInteger)` | `btrace-utils` CollectionsService | `getAndDecrement(AtomicInteger)` |  |  |
| Atomic | `getAndDecrement(AtomicLong)` | `btrace-utils` CollectionsService | `getAndDecrement(AtomicLong)` |  |  |
| Atomic | `getAndIncrement(AtomicInteger)` | `btrace-utils` CollectionsService | `getAndIncrement(AtomicInteger)` |  |  |
| Atomic | `getAndIncrement(AtomicLong)` | `btrace-utils` CollectionsService | `getAndIncrement(AtomicLong)` |  |  |
| Atomic | `getAndSet(AtomicInteger,int)` | `btrace-utils` CollectionsService | `getAndSet(AtomicInteger,int)` |  |  |
| Atomic | `getAndSet(AtomicLong,long)` | `btrace-utils` CollectionsService | `getAndSet(AtomicLong,long)` |  |  |
| Atomic | `incrementAndGet(AtomicInteger)` | `btrace-utils` CollectionsService | `incrementAndGet(AtomicInteger)` | 8 |  |
| Atomic | `incrementAndGet(AtomicLong)` | `btrace-utils` CollectionsService | `incrementAndGet(AtomicLong)` | 8 |  |
| Atomic | `lazySet(AtomicInteger,int)` | `btrace-utils` CollectionsService | `lazySet(AtomicInteger,int)` |  |  |
| Atomic | `lazySet(AtomicLong,long)` | `btrace-utils` CollectionsService | `lazySet(AtomicLong,long)` |  |  |
| Atomic | `newAtomicInteger(int)` | `btrace-utils` CollectionsService | `newAtomicInteger(int)` | 8 |  |
| Atomic | `newAtomicLong(long)` | `btrace-utils` CollectionsService | `newAtomicLong(long)` |  |  |
| Atomic | `set(AtomicInteger,int)` | `btrace-utils` CollectionsService | `set(AtomicInteger,int)` | 5 |  |
| Atomic | `set(AtomicLong,long)` | `btrace-utils` CollectionsService | `set(AtomicLong,long)` | 5 |  |
| Atomic | `weakCompareAndSet(AtomicInteger,int,int)` | `btrace-utils` CollectionsService | `weakCompareAndSet(AtomicInteger,int,int)` |  |  |
| Atomic | `weakCompareAndSet(AtomicLong,long,long)` | `btrace-utils` CollectionsService | `weakCompareAndSet(AtomicLong,long,long)` |  |  |
| References | `deref(Reference)` | `btrace-utils` CollectionsService | `deref(Reference)` |  | yes |
| References | `softRef(Object)` | `btrace-utils` CollectionsService | `softRef(Object)` |  |  |
| References | `weakRef(Object)` | `btrace-utils` CollectionsService | `weakRef(Object)` |  |  |
| Reflective | `accessFlags(Class)` | `btrace-utils` ClassInfoService | `accessFlags(Class)` |  |  |
| Reflective | `accessFlags(Field)` | `btrace-reflection` ReflectionService | `accessFlags(Field)` |  |  |
| Reflective | `classForName(String)` | `btrace-classloader` ClassLoaderService | `classForName(String)` |  | yes |
| Reflective | `classForName(String,ClassLoader)` | `btrace-classloader` ClassLoaderService | `classForName(String,ClassLoader)` |  | yes |
| Reflective | `classOf(Object)` | `btrace-utils` ClassInfoService | `classOf(Object)` | 10 |  |
| Reflective | `contextClassLoader()` | `btrace-classloader` ClassLoaderService | `contextClassLoader()` |  |  |
| Reflective | `declaringClass(Field)` | `btrace-reflection` ReflectionService | `declaringClass(Field)` |  |  |
| Reflective | `field(Class,String)` | `btrace-reflection` ReflectionService | `field(Class,String)` | 19 | yes |
| Reflective | `field(Class,String,boolean)` | `btrace-reflection` ReflectionService | `field(Class,String,boolean)` | 19 | yes |
| Reflective | `field(String,String)` | `btrace-reflection` ReflectionService | `field(String,String)` | 19 | yes |
| Reflective | `field(String,String,boolean)` | `btrace-reflection` ReflectionService | `field(String,String,boolean)` | 19 | yes |
| Reflective | `get(Field)` | `btrace-reflection` ReflectionService | `get(Field)` | 18 | yes |
| Reflective | `get(Field,Object)` | `btrace-reflection` ReflectionService | `get(Field,Object)` | 18 | yes |
| Reflective | `get(String,Object)` | `btrace-reflection` ReflectionService | `get(String,Object)` | 18 | yes |
| Reflective | `getBoolean(Field)` | `btrace-reflection` ReflectionService | `getBoolean(Field)` |  | yes |
| Reflective | `getBoolean(Field,Object)` | `btrace-reflection` ReflectionService | `getBoolean(Field,Object)` |  | yes |
| Reflective | `getBoolean(String,Object)` | `btrace-reflection` ReflectionService | `getBoolean(String,Object)` |  | yes |
| Reflective | `getBooleanStatic(String,Class)` | `btrace-reflection` ReflectionService | `getBooleanStatic(String,Class)` |  |  |
| Reflective | `getByte(Field)` | `btrace-reflection` ReflectionService | `getByte(Field)` |  | yes |
| Reflective | `getByte(Field,Object)` | `btrace-reflection` ReflectionService | `getByte(Field,Object)` |  | yes |
| Reflective | `getByte(String,Object)` | `btrace-reflection` ReflectionService | `getByte(String,Object)` |  | yes |
| Reflective | `getByteStatic(String,Class)` | `btrace-reflection` ReflectionService | `getByteStatic(String,Class)` |  |  |
| Reflective | `getChar(Field)` | `btrace-reflection` ReflectionService | `getChar(Field)` |  | yes |
| Reflective | `getChar(Field,Object)` | `btrace-reflection` ReflectionService | `getChar(Field,Object)` |  | yes |
| Reflective | `getChar(String,Object)` | `btrace-reflection` ReflectionService | `getChar(String,Object)` |  | yes |
| Reflective | `getCharStatic(String,Class)` | `btrace-reflection` ReflectionService | `getCharStatic(String,Class)` |  |  |
| Reflective | `getComponentType(Class)` | `btrace-utils` ClassInfoService | `getComponentType(Class)` |  |  |
| Reflective | `getDouble(Field)` | `btrace-reflection` ReflectionService | `getDouble(Field)` |  | yes |
| Reflective | `getDouble(Field,Object)` | `btrace-reflection` ReflectionService | `getDouble(Field,Object)` |  | yes |
| Reflective | `getDouble(String,Class)` | `btrace-reflection` ReflectionService | `getDouble(String,Class)` |  | yes |
| Reflective | `getDouble(String,Object)` | `btrace-reflection` ReflectionService | `getDouble(String,Object)` |  | yes |
| Reflective | `getFloat(Field)` | `btrace-reflection` ReflectionService | `getFloat(Field)` | 1 | yes |
| Reflective | `getFloat(Field,Object)` | `btrace-reflection` ReflectionService | `getFloat(Field,Object)` | 1 | yes |
| Reflective | `getFloat(String,Object)` | `btrace-reflection` ReflectionService | `getFloat(String,Object)` | 1 | yes |
| Reflective | `getFloatStatic(String,Class)` | `btrace-reflection` ReflectionService | `getFloatStatic(String,Class)` |  |  |
| Reflective | `getInt(Field)` | `btrace-reflection` ReflectionService | `getInt(Field)` | 7 | yes |
| Reflective | `getInt(Field,Object)` | `btrace-reflection` ReflectionService | `getInt(Field,Object)` | 7 | yes |
| Reflective | `getInt(String,Object)` | `btrace-reflection` ReflectionService | `getInt(String,Object)` | 7 | yes |
| Reflective | `getIntStatic(String,Class)` | `btrace-reflection` ReflectionService | `getIntStatic(String,Class)` |  |  |
| Reflective | `getLong(Field)` | `btrace-reflection` ReflectionService | `getLong(Field)` |  | yes |
| Reflective | `getLong(Field,Object)` | `btrace-reflection` ReflectionService | `getLong(Field,Object)` |  | yes |
| Reflective | `getLong(String,Object)` | `btrace-reflection` ReflectionService | `getLong(String,Object)` |  | yes |
| Reflective | `getLongStatic(String,Class)` | `btrace-reflection` ReflectionService | `getLongStatic(String,Class)` |  |  |
| Reflective | `getShort(Field)` | `btrace-reflection` ReflectionService | `getShort(Field)` |  | yes |
| Reflective | `getShort(Field,Object)` | `btrace-reflection` ReflectionService | `getShort(Field,Object)` |  | yes |
| Reflective | `getShort(String,Object)` | `btrace-reflection` ReflectionService | `getShort(String,Object)` |  | yes |
| Reflective | `getShortStatic(String,Class)` | `btrace-reflection` ReflectionService | `getShortStatic(String,Class)` |  |  |
| Reflective | `getStatic(String,Class)` | `btrace-reflection` ReflectionService | `getStatic(String,Class)` |  |  |
| Reflective | `getSuperclass(Class)` | `btrace-utils` ClassInfoService | `getSuperclass(Class)` |  |  |
| Reflective | `isArray(Class)` | `btrace-utils` ClassInfoService | `isArray(Class)` |  |  |
| Reflective | `isAssignableFrom(Class,Class)` | `btrace-utils` ClassInfoService | `isAssignableFrom(Class,Class)` |  |  |
| Reflective | `isInstance(Class,Object)` | `btrace-utils` ClassInfoService | `isInstance(Class,Object)` | 1 |  |
| Reflective | `isInterface(Class)` | `btrace-utils` ClassInfoService | `isInterface(Class)` |  |  |
| Reflective | `isPrimitive(Class)` | `btrace-utils` ClassInfoService | `isPrimitive(Class)` |  |  |
| Reflective | `name(Class)` | `btrace-utils` ClassInfoService | `name(Class)` | 15 |  |
| Reflective | `name(Field)` | `btrace-reflection` ReflectionService | `name(Field)` | 15 |  |
| Reflective | `printFields(Object)` | `btrace-reflection` ReflectionService | `printFields(Object)` | 4 | yes |
| Reflective | `printFields(Object,boolean)` | `btrace-reflection` ReflectionService | `printFields(Object,boolean)` | 4 | yes |
| Reflective | `printStaticFields(Class)` | `btrace-reflection` ReflectionService | `printStaticFields(Class)` |  | yes |
| Reflective | `printStaticFields(Class,boolean)` | `btrace-reflection` ReflectionService | `printStaticFields(Class,boolean)` |  | yes |
| Reflective | `type(Field)` | `btrace-reflection` ReflectionService | `type(Field)` | 2 |  |
| Sys | `$(String)` | core DSL (new) | `$(String)` |  |  |
| Sys | `$(int)` | core DSL (new) | `$(int)` |  |  |
| Sys | `$length()` | core DSL (new) | `$length()` |  |  |
| Sys | `exit()` | core DSL (renamed) | `exit(int), passing 0` | 11 |  |
| Sys | `exit(int)` | core DSL (existing) | `exit(int)` | 11 |  |
| Sys | `getpid()` | `btrace-utils` RuntimeInfoService | `getpid()` |  | yes |
| Sys.Env | `availableProcessors()` | `btrace-utils` RuntimeInfoService | `availableProcessors()` |  |  |
| Sys.Env | `getenv()` | `btrace-env` EnvironmentService | `getenv()` | 1 |  |
| Sys.Env | `getenv(String)` | `btrace-env` EnvironmentService | `getenv(String)` | 1 |  |
| Sys.Env | `printEnv()` | `btrace-env` EnvironmentService | `printEnv()` | 1 |  |
| Sys.Env | `printProperties()` | `btrace-sysprops` SystemPropertiesService | `printProperties()` | 1 |  |
| Sys.Env | `properties()` | `btrace-sysprops` SystemPropertiesService | `properties()` |  |  |
| Sys.Env | `property(String)` | `btrace-sysprops` SystemPropertiesService | `property(String)` | 2 |  |
| Sys.Memory | `committed(MemoryUsage)` | `btrace-memory` MemoryService | `committed(MemoryUsage)` |  |  |
| Sys.Memory | `dumpHeap(String)` | `btrace-dump` DumpService | `dumpHeap(String)` |  |  |
| Sys.Memory | `dumpHeap(String,boolean)` | `btrace-dump` DumpService | `dumpHeap(String,boolean)` |  |  |
| Sys.Memory | `finalizationCount()` | `btrace-memory` MemoryService | `finalizationCount()` |  |  |
| Sys.Memory | `freeMemory()` | `btrace-memory` MemoryService | `freeMemory()` |  |  |
| Sys.Memory | `gc()` | `btrace-jvmcontrol` JvmControlService | `gc()` |  |  |
| Sys.Memory | `getMemoryPoolUsage(String)` | `btrace-memory` MemoryService | `getMemoryPoolUsage(String)` |  |  |
| Sys.Memory | `getTotalGcTime()` | `btrace-memory` MemoryService | `getTotalGcTime()` |  |  |
| Sys.Memory | `heapUsage()` | `btrace-memory` MemoryService | `heapUsage()` | 1 |  |
| Sys.Memory | `init(MemoryUsage)` | `btrace-memory` MemoryService | `init(MemoryUsage)` |  |  |
| Sys.Memory | `max(MemoryUsage)` | `btrace-memory` MemoryService | `max(MemoryUsage)` | 1 |  |
| Sys.Memory | `maxMemory()` | `btrace-memory` MemoryService | `maxMemory()` |  |  |
| Sys.Memory | `nonHeapUsage()` | `btrace-memory` MemoryService | `nonHeapUsage()` | 1 |  |
| Sys.Memory | `runFinalization()` | `btrace-jvmcontrol` JvmControlService | `runFinalization()` | 1 |  |
| Sys.Memory | `totalMemory()` | `btrace-memory` MemoryService | `totalMemory()` |  |  |
| Sys.Memory | `used(MemoryUsage)` | `btrace-memory` MemoryService | `used(MemoryUsage)` | 1 |  |
| Sys.VM | `bootClassPath()` | `btrace-sysprops` SystemPropertiesService | `bootClassPath()` |  |  |
| Sys.VM | `classPath()` | `btrace-sysprops` SystemPropertiesService | `classPath()` |  |  |
| Sys.VM | `currentThreadCpuTime()` | `btrace-utils` RuntimeInfoService | `currentThreadCpuTime()` |  |  |
| Sys.VM | `currentThreadUserTime()` | `btrace-utils` RuntimeInfoService | `currentThreadUserTime()` |  |  |
| Sys.VM | `daemonThreadCount()` | `btrace-threads` ThreadsService | `daemonThreadCount()` |  |  |
| Sys.VM | `isBootClassPathSupported()` | `btrace-sysprops` SystemPropertiesService | `isBootClassPathSupported()` |  |  |
| Sys.VM | `libraryPath()` | `btrace-sysprops` SystemPropertiesService | `libraryPath()` |  |  |
| Sys.VM | `peakThreadCount()` | `btrace-threads` ThreadsService | `peakThreadCount()` |  |  |
| Sys.VM | `printVmArguments()` | `btrace-sysprops` SystemPropertiesService | `printVmArguments()` | 1 |  |
| Sys.VM | `processCPUTime()` | `btrace-utils` RuntimeInfoService | `processCPUTime()` |  |  |
| Sys.VM | `systemLoadAverage()` | `btrace-utils` RuntimeInfoService | `systemLoadAverage()` |  |  |
| Sys.VM | `threadCount()` | `btrace-threads` ThreadsService | `threadCount()` |  |  |
| Sys.VM | `totalStartedThreadCount()` | `btrace-threads` ThreadsService | `totalStartedThreadCount()` |  |  |
| Sys.VM | `vmArguments()` | `btrace-sysprops` SystemPropertiesService | `vmArguments()` |  |  |
| Sys.VM | `vmStartTime()` | `btrace-utils` RuntimeInfoService | `vmStartTime()` |  |  |
| Sys.VM | `vmUptime()` | `btrace-utils` RuntimeInfoService | `vmUptime()` |  |  |
| Sys.VM | `vmVersion()` | `btrace-sysprops` SystemPropertiesService | `vmVersion()` |  |  |
| Counters | `perfInt(String)` | `btrace-perfcounters` PerfCountersService | `perfInt(String)` |  |  |
| Counters | `perfLong(String)` | `btrace-perfcounters` PerfCountersService | `perfLong(String)` | 1 |  |
| Counters | `perfString(String)` | `btrace-perfcounters` PerfCountersService | `perfString(String)` |  |  |
| Export | `serialize(Serializable,String)` | `btrace-dump` DumpService | `serialize(Serializable,String)` |  |  |
| Profiling | `newProfiler()` | removed | refused at load | 1 |  |
| Profiling | `newProfiler(int)` | removed | refused at load | 1 |  |
| Profiling | `printSnapshot(String,Profiler)` | removed | refused at load | 1 |  |
| Profiling | `printSnapshot(String,Profiler,String)` | removed | refused at load | 1 |  |
| Profiling | `recordEntry(Profiler,String)` | removed | refused at load | 1 |  |
| Profiling | `recordExit(Profiler,String,long)` | removed | refused at load | 1 |  |
| Profiling | `reset(Profiler)` | removed | refused at load | 3 |  |
| Profiling | `snapshot(Profiler)` | removed | refused at load | 3 |  |
| Profiling | `snapshotAndReset(Profiler)` | removed | refused at load |  |  |
| Jfr | `begin(JfrEvent)` | `btrace-jfr` JfrService | `begin(JfrEvent)` | 3 |  |
| Jfr | `commit(JfrEvent)` | `btrace-jfr` JfrService | `commit(JfrEvent)` | 11 |  |
| Jfr | `end(JfrEvent)` | `btrace-jfr` JfrService | `end(JfrEvent)` | 3 |  |
| Jfr | `prepareEvent(JfrEvent.Factory)` | `btrace-jfr` JfrService | `prepareEvent(JfrEvent.Factory)` | 8 |  |
| Jfr | `setEventField(JfrEvent,String,String)` | `btrace-jfr` JfrService | `setEventField(JfrEvent,String,String)` | 17 |  |
| Jfr | `setEventField(JfrEvent,String,boolean)` | `btrace-jfr` JfrService | `setEventField(JfrEvent,String,boolean)` | 17 |  |
| Jfr | `setEventField(JfrEvent,String,byte)` | `btrace-jfr` JfrService | `setEventField(JfrEvent,String,byte)` | 17 |  |
| Jfr | `setEventField(JfrEvent,String,char)` | `btrace-jfr` JfrService | `setEventField(JfrEvent,String,char)` | 17 |  |
| Jfr | `setEventField(JfrEvent,String,double)` | `btrace-jfr` JfrService | `setEventField(JfrEvent,String,double)` | 17 |  |
| Jfr | `setEventField(JfrEvent,String,float)` | `btrace-jfr` JfrService | `setEventField(JfrEvent,String,float)` | 17 |  |
| Jfr | `setEventField(JfrEvent,String,int)` | `btrace-jfr` JfrService | `setEventField(JfrEvent,String,int)` | 17 |  |
| Jfr | `setEventField(JfrEvent,String,long)` | `btrace-jfr` JfrService | `setEventField(JfrEvent,String,long)` | 17 |  |
| Jfr | `setEventField(JfrEvent,String,short)` | `btrace-jfr` JfrService | `setEventField(JfrEvent,String,short)` | 17 |  |
| Jfr | `shouldCommit(JfrEvent)` | `btrace-jfr` JfrService | `shouldCommit(JfrEvent)` | 7 |  |
| Speculation | `commit(int)` | `btrace-utils` SpeculationService | `commit(int)` | 11 |  |
| Speculation | `discard(int)` | `btrace-utils` SpeculationService | `discard(int)` |  |  |
| Speculation | `speculate(int)` | `btrace-utils` SpeculationService | `speculate(int)` |  |  |
| Speculation | `speculation()` | `btrace-utils` SpeculationService | `speculation()` |  |  |
