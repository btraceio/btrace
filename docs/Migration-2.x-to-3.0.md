# Migrating from BTrace 2.x to 3.0

Good news first: for most users, migrating to BTrace 3.0 requires **no action at all**. The agent transparently handles old compiled probes, the compiler auto-imports the 3.0 API (a 2.x source still has to drop or rename its `org.openjdk.btrace` imports), and old and new clients/agents keep talking to each other. The few things that do require a change are mechanical.

## TL;DR

| What you have | What you must do |
|---|---|
| Compiled/persisted probes (`.class`) | **Nothing** — the agent auto-migrates them at load time |
| BTrace script sources (`.java`) | A mechanical rename of the `org.openjdk.btrace` imports — or delete them (see below) |
| Scripts that call `BTraceUtils` | Usually **nothing** — removed from the runtime in 3.1, but scripts still compile against a stub and the agent rewrites the calls; privileged helpers (reflection, class loading, environment, GC, heap dumps) need a grant or `compat=btrace2`; new code uses the flat DSL and extension services ([details](#btraceutils-removed-in-31)) |
| Mixed 2.x/3.0 client and agent (dynamic attach) | **Nothing** — the wire protocol auto-negotiates |
| 2.x client against a 3.0 *prepared* agent (`-javaagent:...=port=`) | **Upgrade the client** — prepared mode is authenticated and rejects old clients |
| Maven/Gradle dependencies | Update coordinates to `io.btrace:btrace` |
| Launch scripts referencing multiple BTrace jars | Point to the single `btrace.jar` |
| `libs=` / profiles agent options | **Migrate to extensions** — removed, loads nothing |
| Target JVMs on Java 8–16 | **Nothing** — deprecated, but fully supported throughout 3.x |

## Compiled and Persisted Probes: No Action Needed

BTrace 3.0 moved from the `org.openjdk.btrace` package namespace to `io.btrace`. Probes you compiled with BTrace 2.x (or persisted probe `.class` files) still reference the old namespace — and that is fine.

When the agent loads a persisted probe, it scans the class bytes for legacy `org/openjdk/btrace/` references and, only if any are found, rewrites every class, method, field, descriptor, and annotation reference to `io/btrace/` on the fly. Probes with no legacy references pass through untouched. The same loading step also upgrades even older probes compiled against the pre-2.0 `com/sun/btrace` namespace. The migration is completely transparent: no recompilation, no flags, no changes to your deployment.

## Script Sources: Mechanical Rename (Often Just Delete Imports)

If you keep BTrace scripts as `.java` sources, the only change is the package prefix:

```
org.openjdk.btrace  →  io.btrace
```

This covers imports and fully-qualified references alike, e.g. `org.openjdk.btrace.core.BTraceUtils` becomes `io.btrace.core.BTraceUtils`, and `org.openjdk.btrace.core.annotations.OnMethod` becomes `io.btrace.core.annotations.OnMethod`.

It gets simpler still: the 3.0 compiler automatically injects

```java
import static io.btrace.BTrace.*;
import io.btrace.core.annotations.*;
```

into every script that does not already import the BTrace DSL (`io.btrace.BTrace` or the deprecated `io.btrace.core.BTraceUtils`) and the annotations package. So for most scripts you can simply **drop the BTrace imports entirely** — the annotations and the flat DSL (`println(...)`, `print(...)`, ...) are available out of the box.

For batch migration, a helper script is included:

```bash
# Rewrites org.openjdk.btrace → io.btrace in place, keeping .bak backups
scripts/migrate-btrace-script.sh MyScript.java OtherScript.java

# Preview changes without touching anything
scripts/migrate-btrace-script.sh --dry-run MyScript.java

# Recurse into a directory of scripts
scripts/migrate-btrace-script.sh -r scripts-dir/
```

## `BTraceUtils`: Removed in 3.1

Since 3.1 `io.btrace.core.BTraceUtils` is no longer part of the runtime. A renamed 2.x script that
calls it still compiles, against a stub that only the compiler reads, and runs: the agent rewrites
its calls when it loads the probe. The compiler warns which extensions the probe needs. New code
uses the flat DSL `io.btrace.BTrace` (the import the compiler adds for you) plus extension services
injected with `@Injected`. The helpers moved like this:

| 2.x `BTraceUtils` helpers | Now | Permission |
|---|---|---|
| `println`, `print`, `str`, `strcat` (now `concat`), `strlen` (now `length`), `timestamp`, `exit`, `jstack()` (now `printStack()`), ... | flat DSL `io.btrace.BTrace` | none |
| `Strings`, `Numbers`, maps, deques and atomic counters (`Collections`, `Atomic`), class info, stack inspection, runtime info | `btrace-utils`: `io.btrace.utils.TextService`, `NumbersService`, `CollectionsService`, `ClassInfoService`, `StackService`, `RuntimeInfoService`, `SpeculationService` | none |
| `Jfr` | `btrace-jfr`: `io.btrace.jfr.JfrService` | standard |
| `Sys.Memory` (heap usage, GC time, ...) | `btrace-memory`: `io.btrace.memory.MemoryService` | standard |
| `Threads` (all-thread dumps, thread counts) | `btrace-threads`: `io.btrace.threads.ThreadsService` | standard |
| `Sys.Env.property`, `Sys.VM` arguments and class paths | `btrace-sysprops`: `io.btrace.sysprops.SystemPropertiesService` | standard |
| `Reflective` (`field`, `get`, `getInt`, ...) | `btrace-reflection`: `io.btrace.reflection.ReflectionService` (fields are `FieldRef`, not `java.lang.reflect.Field`) | privileged |
| `classForName`, `contextClassLoader`, ... | `btrace-classloader`: `io.btrace.classloader.ClassLoaderService` | privileged |
| `Sys.Env.getenv` | `btrace-env`: `io.btrace.env.EnvironmentService` | privileged |
| `Sys.Memory.gc`, `runFinalization` | `btrace-jvmcontrol`: `io.btrace.jvmcontrol.JvmControlService` | privileged |
| map lookups with application objects as keys (2.x `get`, `containsKey`, `put`, ... used their `equals`) | `btrace-appaccess`: `io.btrace.appaccess.AppAccessService` | privileged |
| `Sys.Memory.dumpHeap`, `Export.serialize` | `btrace-dump`: `io.btrace.dump.DumpService` | privileged |

Standard extensions link unless the policy denies them. A privileged one links only when the
permission policy allows it, for example `btracex policy set --allowExtensions btrace-reflection`.

A counter that a 2.x script kept with `newAtomicLong`/`incrementAndGet`/`get` now looks like this:

```java
import io.btrace.utils.CollectionsService;
import java.util.concurrent.atomic.AtomicLong;

@BTrace
public class SlowCharges {
  @Injected private static CollectionsService collections;

  private static final AtomicLong slow = collections.newAtomicLong(0);

  @OnMethod(clazz = "OrderService", method = "chargeCard", location = @Location(Kind.RETURN))
  public static void onCharge(@Duration long duration) {
    if (duration > 200_000_000L) {
      collections.incrementAndGet(slow);
    }
  }

  @OnTimer(5000)
  public static void report() {
    println(concat("slow charges: ", str(collections.get(slow))));
  }
}
```

Compiled probes need nothing: when the agent loads a probe it rewrites each `BTraceUtils` call to
the flat DSL or to the service that took the method over. The extension must be installed (the
ten that replace `BTraceUtils` ship in `$BTRACE_HOME/extensions`, with `btrace-appaccess`); without it the agent refuses the
probe and names the extensions it needs. A probe whose calls land in a privileged extension needs
that extension allowed, or the `compat=btrace2` switch; see
[BTrace 2 compatibility](PermissionPolicy.md#btrace-2-compatibility).

### Application objects are never called

`str`, `compare` and the `btrace-utils` services do not run application code, as in 2.x, and 3.1
closes the ways around that rule. 2.x trusted every JDK object, but a JDK list calls its elements'
`toString`, `Collections.unmodifiableMap(m)` passes every call on to `m`, and a `TreeMap` calls its
comparator. Since 3.1:

- `str` lists arrays and plain JDK collections (`ArrayList`, `HashMap` and the like) element by
  element itself, so an application object inside one prints as `class@identityHash`; a JDK
  wrapper or sorted collection prints as its own identity. `compare` and `ClassInfoService.hash`
  follow the same rules.
- `CollectionsService` reads the application's plain JDK maps and collections but no longer looks
  them up by key, and refuses wrappers and sorted maps. The keys of the probe's own maps must be
  strings, numbers, enum constants, classes, threads or similar JDK values: `put` refuses an
  application object as a key. Use `identityStr(o)` as the key, or `btrace-appaccess`.
- `printf` formats an application object as its `str` text and an enum constant as its name, so
  `%s` and `%h` no longer call the object's `toString`, `hashCode` or `formatTo`.
- `instanceOf(o, "name")` matches the name against the classes and interfaces of `o`'s class, and
  no longer asks `o`'s class loader to load the named class.
- `jstack(Throwable)` and `jstackStr(Throwable)` print an application exception's message, frames
  and causes only where it uses `Throwable`'s own methods. One that overrides `toString`,
  `getMessage` or `getLocalizedMessage` prints as `class@identityHash`, and one that overrides
  `getStackTrace` or `getCause` without its frames or causes.

A probe that needs the application's own `toString`, `hashCode`, `equals` or `compareTo` calls
`AppAccessService` of `btrace-appaccess`, which needs the privileged `APPLICATION_ACCESS`
permission. Under `compat=btrace2` the agent sends the 2.x map lookups there itself.

## Maven and Gradle Coordinates

The group id changed from `org.openjdk.btrace` to `io.btrace`, and BTrace now publishes a single artifact containing the agent, client, compiler, and the default extensions:

```xml
<dependency>
    <groupId>io.btrace</groupId>
    <artifactId>btrace</artifactId>
    <version>3.0.0</version>
</dependency>
```

Note that the `btrace-instr` artifact no longer exists — the instrumentation engine was merged into the agent, so there is no separate module (or jar) to depend on.

## Packaging: One `btrace.jar`

The 2.x multi-jar layout (`btrace-agent.jar`, `btrace-boot.jar`, `btrace-client.jar`) is gone. BTrace 3.0 ships a single, self-contained `btrace.jar` that serves as the agent, the client, and the launcher — its manifest declares `io.btrace.boot.Loader` as the `Premain-Class`, `Agent-Class`, and `Main-Class` all at once.

Internally the jar uses *classdata masking*: only a small core API is visible to the bootstrap classloader, while the rest (ASM, compiler, client, instrumentation engine) stays invisible to the target application. See [Masked JAR Architecture](architecture/MaskedJarArchitecture.md) for details. If your launch scripts reference the old jar names, update them to point at `btrace.jar`.

## `libs` and Profiles: Removed in Favor of Extensions

The `libs=<profile>` agent option has been removed. The agent ignores the argument (no message is logged) and loads nothing, so classes that used to reach probes through `btrace-libs/<profile>/` no longer resolve — typically surfacing as a probe failing on a type it previously saw. Extensions are the replacement — they provide isolation, permissions, and per-extension enable/disable instead of mutating the global classpath. See [Migrating from libs/profiles to Extensions](architecture/migrating-from-libs-profiles.md) for a step-by-step guide, or the [`btrace-legacy-libs-migration`](https://github.com/btraceio/agent-plugins/blob/main/plugins/btrace-observability/skills/btrace-legacy-libs-migration/SKILL.md) skill to walk it with an assistant.

## Wire Protocol: Mixed Versions Keep Working

BTrace 3.0 defaults to the binary V2 wire protocol (faster, 2–5x smaller payloads), but every connection starts with an automatic negotiation: the receiving side inspects the first bytes of the stream for the V2 magic prefix (`BTR2`) and falls back to the V1 Java-serialization protocol when it is absent. A 2.x client can therefore talk to a 3.0 agent and vice versa — no configuration required. One cost to know about: a 3.0 client connecting to a 2.x agent waits for a V2 reply that never comes before it falls back, so the first connect pays the negotiation timeout (about 5 s, `-Dbtrace.protocol.negotiation.timeout=<ms>` on the client). Set `-Dbtrace.comm.protocol=v1` on the client JVM to skip the wait when you know the agent is 2.x.

The one exception is *prepared mode*: a 3.0 agent started with `-javaagent:btrace.jar=port=...`
authenticates every connection before it decodes a command and binds loopback only, so a 2.x client
cannot connect to it (see [Getting Started](GettingStarted.md#startup-modes-and-the-30-security-boundary) for the
3.0 client flow). Dynamic attach is unaffected.

## Permissions Live in Extensions, Not in Scripts

2.x scripts carried no permission declarations and still need none. In 3.0 permissions are declared
by extensions and granted on the agent side, per extension — the `allowExtensions=`,
`allowPrivileged=`, `grant=` and `deny=` agent arguments or the
[permission policy file](PermissionPolicy.md); the `btrace` client has no `--grant` flag. (In 3.0.x
`grant=`, `deny=` and `grantAll=` were accepted but had no effect; since 3.1.0 they are rules of the
extension policy.) (If you tried a 3.0 pre-release build: the probe-level `@RequestPermission(s)` /
`@RequiresPermission(s)` annotations it had were removed before 3.0.0 and never existed in 2.x.)

## Perf Counters, @Property and DTrace

Since 3.1 jvmstat perf counters and the `@Property` MBean are provided by two extensions that ship
with BTrace, and DTrace support is gone:

| Feature | Now | Notes |
|---|---|---|
| `@Export` fields, `Counters.perfInt/perfLong/perfString` | `btrace-jvmstat` extension (`io.btrace.jvmstat.PerfCounters`) | Needs privileged consent: `allowPrivileged=true` or the [permission policy](PermissionPolicy.md) |
| `@Property` fields | `btrace-jmx` extension | Needs privileged consent as well |
| `@DTrace`, `@DTraceRef`, `D.probe` / `dtraceProbe` | removed | |

Both extensions carry code originally written at Sun Microsystems and are licensed under GPLv2 with
the Classpath Exception, with that license and the attribution in each extension. The Classpath
Exception lets scripts and the rest of BTrace, which stays Apache 2.0, link to them under their own
terms.

`@Export` and `@Property` keep their `io.btrace.core.annotations` names, so scripts that use them
compile unchanged. A script that read counters through `BTraceUtils.Counters` gets the service <!-- btraceutils: names the 2.x API -->
instead:

```java
@Injected
private static PerfCounters perf;   // io.btrace.jvmstat.PerfCounters
...
println(perf.perfLong("sun.rt.createVmBeginTime"));
```

Probes compiled earlier, including 2.x persisted probes, need no recompilation: when the agent
loads them it rewrites their perf counter calls into calls to the `btrace-jvmstat` service and
registers their `@Property` fields with `btrace-jmx`. A probe that needs one of these extensions is
refused at deploy time, with a message naming the service it needs, when the extension is missing
or not allowed. DTrace calls in compiled probes become no-ops that return 0, and
`@DTrace`/`@DTraceRef` D-scripts are ignored; the agent logs one warning for each probe that uses
them.

`@OnLowMemory` stays in the core. The built-in MXBean helpers (`Sys.Memory`, `Sys.VM`, ...) moved
to extension services; see [`BTraceUtils`: Removed in 3.1](#btraceutils-removed-in-31).

## Aggregations API: Removed

The 2.x `Aggregations` API (`Aggregations.newAggregation(AggregationFunction.…)`,
`addToAggregation`, `printAggregation`, `clearAggregation`) is not part of 3.0. Scripts that use it
fail to compile. For latency distributions and simple stats use the bundled `btrace-metrics`
extension (HdrHistogram histograms and `StatsMetric`, see
[Getting Started](GettingStarted.md#quick-start-histogram-metrics-extension)); for plain counts use
the maps and atomic counters of `CollectionsService` from `btrace-utils` (see
[above](#btraceutils-removed-in-31)).

## License

BTrace 3.0 is licensed under the **Apache License, Version 2.0** (previously GPLv2 with the Classpath Exception). Since 3.1 the `btrace-jvmstat` and `btrace-jmx` extensions, which carry code originally written at Sun Microsystems, are licensed under GPLv2 with the Classpath Exception (see [above](#perf-counters-property-and-dtrace)), and so is the `BTraceUtils` compatibility class that `btrace.jar` contains for compiling older scripts (see [above](#btraceutils-removed-in-31) and [NOTICE](../NOTICE)).

## Java Support Policy

BTrace 3.0 runs on Java 8–27+. Running BTrace against a JVM older than Java 17 is deprecated: it continues to work throughout 3.x but emits a deprecation warning. Support for Java < 17 will be removed in the next major release (4.0).

The warning is printed once per target JVM when the agent starts:

```
[BTrace] WARNING: This JVM is Java <N>. Running BTrace on Java versions older than 17 is deprecated and support will be removed in the next major release. Please upgrade to Java 17 or newer. Suppress this warning with -Dbtrace.suppressJavaDeprecationWarning=true.
```

If the warning is noise in your environment, suppress it by setting the system property `btrace.suppressJavaDeprecationWarning=true` on the target JVM (agent notice) and on the client JVM, e.g. via `JAVA_TOOL_OPTIONS`, for the console notice printed at attach time.
