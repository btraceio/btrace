# Instrumentation Backends

**Document Version:** 1.0
**Last Updated:** July 2026
**Status:** Implemented (v3.0.0+)

---

## Overview

BTrace performs bytecode instrumentation through a small internal SPI, `InstrumentationBackend`, with two implementations:

| Backend | Source set | Availability | Class file versions |
|---------|-----------|--------------|---------------------|
| `AsmInstrumentationBackend` | `src/main/java` (Java 8) | Always | ≤ 71 (up to Java 27) |
| `ClassFileApiBackend` | `src/main/java24` (Java 24) | Agent running on JDK 24+ | > 71 (Java 28+) |

All types live in the `io.btrace.instr` package of the **btrace-agent** module:

- `btrace-agent/src/main/java/io/btrace/instr/InstrumentationBackend.java`
- `btrace-agent/src/main/java/io/btrace/instr/AsmInstrumentationBackend.java`
- `btrace-agent/src/main/java/io/btrace/instr/BackendSelector.java`
- `btrace-agent/src/main/java/io/btrace/instr/ClassMeta.java`
- `btrace-agent/src/main/java24/io/btrace/instr/ClassFileApiBackend.java`

## Why: the ASM Ceiling

BTrace's instrumentation pipeline is built on ASM. ASM can only parse class files up to a major version it explicitly knows about and throws when handed anything newer, so every new Java release used to need an ASM upgrade before BTrace could instrument it. The ASM backend's ceiling is the highest class-file version BTrace has validated its ASM pipeline against, class file major version **71 (Java 27)**; anything newer is routed to the ClassFile API backend, regardless of whether the bundled ASM release (9.11.1, `settings.gradle`) happens to parse it:

```java
/** Highest class file major version handled by the ASM backend (see class javadoc). */
static final int MAX_ASM_MAJOR_VERSION = 71; // Java 27
```

The constant is raised deliberately once the ASM path has been validated on a new class-file version, not automatically with each ASM dependency bump, so the ClassFile API backend covers the JDK versions ahead of the validated ASM ceiling (at the time of writing: JDK 28 early-access builds, class file major version 72).

Without an alternative backend, an application compiled for a Java release newer than the ASM ceiling (currently Java 28+, class file major version 72+) could not be instrumented at all. The JDK ClassFile API (`java.lang.classfile.*`, standardized in JDK 24) always understands the class file format of the JDK it ships with, so it provides a forward-compatible path for such classes.

## The SPI

```java
interface InstrumentationBackend {

  /** Returns {@code true} when this backend can process the given class file major version. */
  boolean supports(int classFileMajorVersion);

  /**
   * Instruments {@code classfileBuffer} by applying all applicable probes.
   *
   * @param loader the classloader loading the target class (may be {@code null})
   * @param classfileBuffer raw class file bytes
   * @param probes all currently registered probes
   * @return transformed class bytes if at least one probe matched, {@code null} otherwise
   */
  byte[] instrument(ClassLoader loader, byte[] classfileBuffer, Collection<BTraceProbe> probes);
}
```

The `ClassMeta` interface complements the SPI: it exposes the minimal class metadata (Java class name, internal name, runtime-visible annotation types, classloader) needed for probe-to-class matching in `BTraceProbeSupport`, decoupling the matching logic from ASM's `ClassReader` so alternative backends can perform matching without constructing an ASM object.

## Backend Selection

`BackendSelector` chooses a backend based on the class file major version:

1. Class file version ≤ 71 → ASM backend (the default, full-featured path).
2. Class file version > 71 → ClassFile API backend.
3. Class file version > 71 and the ClassFile API backend failed to load → `select` throws an
   `IllegalStateException` that names the load failure. The class stays uninstrumented, and the
   transformer reports it to the attached clients as `[BTRACE WARN] Could not instrument <class> …`
   (once per class, for a limited number of classes per probe).
   Handing the class to ASM instead would only produce ASM's "unsupported class file version"
   error and hide the real cause.

The ClassFile API backend is loaded **reflectively** so the main (Java 8-compiled) source set has no
compile-time dependency on `java.lang.classfile`, and **lazily**, the first time a class file newer
than the ASM ceiling arrives:

```java
Class<?> cls =
    Class.forName(
        "io.btrace.instr.ClassFileApiBackend", true, BackendSelector.class.getClassLoader());
return (InstrumentationBackend) cls.getDeclaredConstructor().newInstance();
```

Such class files only reach the agent on a JVM new enough to run them, and every such JVM has the
ClassFile API, so a load failure means a broken installation (for example a class missing from the
masked JAR). It is logged once at WARN with its stack trace, and every later class that needs the
backend fails with the same cause.

### Preferring the ClassFile API backend

The `btrace.instr.backend` system property overrides the split by version:

| Value | Effect |
|---|---|
| `auto` (default) | The rules above. |
| `classfile` | On JDK 24+, every class from Java 7 (major version 51) on goes to the ClassFile API backend. Older class files stay on ASM: probes are `invokedynamic` calls, and only the ASM backend raises a class file to version 51 and recomputes its frames. On a JDK without the ClassFile API, a warning is logged once and ASM is used. |

Set it with `-Dbtrace.instr.backend=classfile` on the target JVM, or with the agent argument
`$btrace.instr.backend=classfile` when attaching. `BackendSelector` reads it for every class, so
it applies to classes transformed after it is set. It is meant for trying the ClassFile API backend
on current JDKs; check the [differences from ASM](#known-differences-from-asm) first.

## ClassFile API Backend

### Requirements

- The **agent must run on JDK 24+** — the backend is compiled with `sourceCompatibility = 24` / `targetCompatibility = 24` and uses `java.lang.classfile.*`.
- By default it is engaged only for **class file major versions > 71** (`supports()` returns `classFileMajorVersion > AsmInstrumentationBackend.MAX_ASM_MAJOR_VERSION`); with `btrace.instr.backend=classfile` it takes every class from version 51 on (see [Preferring the ClassFile API backend](#preferring-the-classfile-api-backend)).

### How It Instruments

The backend parses the class with `ClassFile.parse()`, builds a `ClassMeta` from the class model (name, runtime-visible annotations, classloader), collects applicable handlers via `BTraceProbe.getApplicableHandlers(meta)`, and injects probe calls as `invokedynamic` instructions bootstrapped by `io.btrace.runtime.IndyDispatcher.bootstrap(...)` — entry probes before the first real instruction, return probes before each `ReturnInstruction`.

In a constructor, as in the ASM backend, the method prologue runs once `this(...)` or `super(...)`
has returned: the entry timestamp, the entry probes (whose `@Self` is the initialized instance) and
the start of the range covered by the synthesized exception-exit handler. `LINE` probes with
`Where.BEFORE` for lines before that point are held back until then. Before the delegating call,
`this` is uninitialized: code that uses it, or a handler covering code where it is uninitialized,
fails verification.

### Supported Probe Kinds and Current Limitations

Verified in `btrace-agent/src/main/java24/io/btrace/instr/ClassFileApiBackend.java` (class javadoc
and the handler dispatch in `instrument(...)`):

- **All probe kinds are supported**: `ENTRY`, `RETURN`, `CALL`, `LINE`, `FIELD_GET`, `FIELD_SET`,
  `ARRAY_GET`, `ARRAY_SET`, `CHECKCAST`, `INSTANCEOF`, `THROW`, `CATCH`, `ERROR`, `NEWARRAY`, `NEW`,
  `SYNC_ENTRY`, and `SYNC_EXIT`.
- Method matching supports exact names, `/regex/` patterns, and type-constrained matching (a
  non-empty `type` in `@OnMethod`).
- Handler parameters: `@ProbeClassName`, `@ProbeMethodName`, `@Self`, ordinary probed-method
  arguments (including `AnyType[]`), `@Return`, `@TargetInstance` (caught/escaping throwable for
  `CATCH`/`ERROR`, lock object for `SYNC_*`), and `@Duration` where the kind defines it.
- `@Duration` is defined only for `RETURN`, `ERROR`, and `CALL` with `Where.AFTER`. The probe
  verifier (`BTraceMethodNode.verifySpecialParameters`) rejects it on any other kind, including
  `SYNC_ENTRY`/`SYNC_EXIT`, before either backend sees the handler, so this is a probe-language
  rule and not a backend difference.
- Classes the ClassFile API fails to parse are skipped (warning logged) rather than failing class
  loading.

### Known differences from ASM

`BackendParityTest` (`btrace-agent`, run on JDK 24 by the `backendParityTest` task, part of
`check`) runs each instrumentor test trace through both backends on the same target class, links
both results, then calls every constructor and method of each and compares which handlers fire, in
what order and with what arguments. It writes `build/reports/backend-parity.txt`. Differences
already known are listed with their reasons in
`btrace-agent/src/test/resources/backendParityKnownDifferences.txt`; the test fails on any other
difference and on a listed one that no longer occurs.

At the time of writing 191 of the 209 traces behave the same. The others fall into these groups:

- **Handlers that return a value** (`RETURN`, `CALL` with `Where.AFTER`) are not supported; the
  class is left uninstrumented.
- **Matching:** methods matched by annotation (`method = "@..."`) are not matched.
- **Handler arguments:** `@ProbeMethodName(fqn = true)` passes the simple name, and a `RETURN`
  handler with `@Return Void` on a void method is skipped (ASM passes `null`).
- **Order:** several handlers at one point (`ENTRY` or `RETURN` of one method) fire in declaration
  order; ASM fires them in reverse.

One more difference lies outside the test's targets, which are all classes: ASM never instruments
interfaces (`Instrumentor.create` returns null for them), while the ClassFile API backend
instruments their default and static methods. In `java.base` that is about 360 classes more for a
probe on every method.

## Packaging

The `java24` source set is declared in `btrace-agent/build.gradle` and compiled with a JDK 24 toolchain. Its output is merged into the **root** of the regular agent jar:

```gradle
jar {
    into('') {
        from sourceSets.java24.output
    }
}
```

Important consequences:

- The agent jar is **NOT a Multi-Release JAR** — there is no `META-INF/versions/24/` entry and no `Multi-Release` manifest attribute. The compiled-at-24 `ClassFileApiBackend.class` sits at the jar root next to the Java 8-compatible classes.
- The class is never referenced directly from Java 8-compiled code; it is only ever loaded **reflectively** by `BackendSelector`, and only when a class file newer than the ASM ceiling arrives. An older JDK never loads such a class file, so it never attempts the load and runs on the ASM backend alone; see [Backend Selection](#backend-selection) for what happens if the load fails on a newer JDK.

## Performance

`benchmarks/instrumentation-backends` measures both backends on identical input: the same class
bytes, the same compiled probe and the same class loader. One operation is one full
`instrument()` call, which is what the agent pays for each class it is offered. The ClassFile API
backend is called directly, so it also processes class files that `BackendSelector` would give to
ASM. JMH forks run on JDK 24, the oldest JDK the ClassFile API backend supports.

```bash
GRADLE_USER_HOME=$(pwd)/.gradle-user ./gradlew :benchmarks:instrumentation-backends:jmh
```

The `gc` profiler is on by default: `gc.alloc.rate.norm` is the bytes allocated per call.
`-PjmhProfilers=none` turns it off. To fork another JDK, build the benchmark jar with
`:benchmarks:instrumentation-backends:jmhJar` and pass that JDK's `java` to it with `-jvm`.

Results on JDK 26 (December 2026; 5 × 1 s warmup, 5 × 1 s measurement, two JVMs per pair).
`BenchTarget` is a small (about 4 KB) application class, and its probes aim at one method, or at
every line:

| Target and probe | ASM µs/op | ClassFile API µs/op | ASM KB/op | ClassFile API KB/op |
|---|---:|---:|---:|---:|
| `BenchTarget`, ENTRY on one method | 8.2 | 10.7 | 40.1 | 51.7 |
| `BenchTarget`, RETURN with `@Duration` on one method | 9.8 | 12.5 | 44.6 | 53.9 |
| `BenchTarget`, CALL in one method | 8.9 | 10.7 | 42.3 | 51.5 |
| `BenchTarget`, FIELD_GET in one method | 9.1 | 11.1 | 44.8 | 52.7 |
| `BenchTarget`, LINE on every line | 68.4 | 72.6 | 261 | 302 |
| `HashMap` (26 KB), no matching probe | 15.8 | 2.0 | 78.9 | 9.1 |
| `HashMap`, ENTRY on every method | 790 | 429 | 1,836 | 956 |
| `HashMap`, RETURN with `@Duration` on every method | 1,061 | 599 | 2,404 | 1,143 |
| `HashMap`, CALL on every call site | 1,304 | 725 | 3,134 | 1,496 |
| `ConcurrentHashMap` (65 KB), no matching probe | 38.7 | 4.2 | 175 | 17.5 |
| `ConcurrentHashMap`, ENTRY on every method | 1,914 | 1,032 | 4,264 | 1,738 |
| `ConcurrentHashMap`, RETURN with `@Duration` on every method | 2,435 | 1,348 | 5,380 | 2,046 |
| `ConcurrentHashMap`, CALL on every call site | 3,253 | 1,768 | 7,818 | 3,024 |

- **Rejecting a class** costs the ClassFile API backend about a tenth of what it costs ASM. Its
  `parse()` is lazy and reads little more than the header before the probes rule the class out,
  while `BTraceClassReader` indexes the whole constant pool first. Most classes an agent sees match
  no probe.
- **Instrumenting a large class** takes the ClassFile API backend a little over half the time and
  40–50% of the allocation, despite recomputing stack maps for every method it rewrites.
- **Instrumenting a small class with a narrow probe** is where ASM is ahead, by a fixed 2–3 µs and
  about 10 KB. Both backends pay a cost proportional to the constant pool: ASM copies it into the
  `ClassWriter`'s symbol table up front, and the ClassFile API indexes it (`SplitConstantPool`'s
  full scan) when the transform adds its first entry. On a small class with little to rewrite that
  cost dominates, and the ClassFile API's is the larger. Caching the stack-map class hierarchy
  resolver across calls made no measurable difference.
- The ClassFile API backend's output is larger: 17–20% for RETURN-with-duration and every-call-site
  probes on `HashMap`.

The ClassFile API is faster on JDK 26 than on JDK 24, so the benchmark's default JDK 24 forks
understate its lead. The same run on JDK 24 forks:

| Target and probe | ASM µs/op | ClassFile API µs/op |
|---|---:|---:|
| `BenchTarget`, ENTRY on one method | 8.5 | 10.8 |
| `BenchTarget`, RETURN with `@Duration` on one method | 9.7 | 13.0 |
| `BenchTarget`, CALL in one method | 9.1 | 11.2 |
| `BenchTarget`, LINE on every line | 86.8 | 158.6 |
| `HashMap`, no matching probe | 16.1 | 2.0 |
| `HashMap`, ENTRY on every method | 769 | 602 |
| `HashMap`, RETURN with `@Duration` on every method | 1,015 | 805 |
| `HashMap`, CALL on every call site | 1,306 | 964 |
| `ConcurrentHashMap`, ENTRY on every method | 1,983 | 1,180 |
| `ConcurrentHashMap`, CALL on every call site | 3,209 | 2,069 |

Rejection is just as cheap, but on large classes the ClassFile API's lead shrinks to roughly
1.3–1.7×, and LINE probes on every line of a small class take it nearly twice as long as ASM.
Allocation is the same as on JDK 26 to within a few percent, except that the ClassFile API backend
allocates up to 20% more on `HashMap`.

### Cold start

An agent does most of its instrumenting while the JVM is cold, at startup or right after attach,
which the JMH numbers above do not show. `ColdStart` in the same module measures that: each run is
a fresh JVM that times `instrument()` over every class of `java.base`, in a fixed order, from the
creation of the backend (for the ClassFile API backend, including loading the ClassFile API).

```bash
GRADLE_USER_HOME=$(pwd)/.gradle-user ./gradlew :benchmarks:instrumentation-backends:coldStart -PcoldStartJdk=26
```

Medians of five JVMs on JDK 26 (December 2026); elapsed ms / allocated MB after the first N
classes. `java.base` has 7,434 classes on JDK 26.

| Probe | Backend | First 1 | First 100 | First 1,000 | All |
|---|---|---:|---:|---:|---:|
| No matching probe | ASM | 11.4 / 0.8 | 24.1 / 3.1 | 44.0 / 15.7 | 126 / 140 |
| No matching probe | ClassFile API | 4.1 / 0.3 | 15.0 / 1.0 | 27.3 / 3.3 | 56 / 22 |
| ENTRY on every method | ASM | 29.4 / 1.6 | 152.5 / 23.4 | 425 / 155 | 1,318 / 1,369 |
| ENTRY on every method | ClassFile API | 29.7 / 1.8 | 186.4 / 15.5 | 435 / 115 | 1,112 / 903 |

Loading the ClassFile API costs nothing measurable: the first class is rejected in a third of
ASM's time. Rejection stays about twice as fast cold, with a sixth of the allocation. When every
class is instrumented, the ClassFile API backend is up to about 20% slower over the first few
hundred classes, while its code is still interpreted, and faster from there on, finishing about
15% sooner with a third less allocation, despite also instrumenting the interfaces ASM skips.

## Related Documents

- [ExtensionInvokeDynamicBridge](ExtensionInvokeDynamicBridge.md) — invokedynamic-based extension linkage
