Write the Java source file for the type `io.btrace.core.annotations.OnLowMemory` described by the specification below.

# OnLowMemory

## Role

Marks a handler that runs when the usage of a named memory pool of the JVM reaches a threshold.

## Declaration

A public annotation type, runtime retention, target: methods. Members, in this order, neither
with a default:

| Member | Type |
|---|---|
| `pool` | `String` |
| `threshold` | `long` |

## Facts for the documentation

- `pool`: the memory pool's name as the JVM reports it. Which pools exist is up to the collector
  in use (Serial GC has `Tenured Gen`, G1 has `G1 Old Gen`; every collector has `Metaspace`). An
  unknown name, or a pool without threshold support, produces a warning in the agent log and a
  message to the client that lists the pools that can be used.
- `threshold`: the usage, in bytes, at which the handler runs.
- Handler signature: no parameter, or one parameter of type `java.lang.management.MemoryUsage`,
  which receives the pool's usage at the moment the threshold was crossed. Other signatures fail
  verification.
- The handler is called on the script's worker thread; the thread on which the JVM delivers
  memory notifications only hands the call over. An exception from the handler is passed to the
  script's `@OnError` handlers, or reported to the client when the script has none.
- Several handlers may watch one pool. A pool has a single usage threshold in the JVM, so it is set
  to the lowest of the requested values; on a notification, every handler whose own threshold is
  at or below the reported usage is called. A notification comes once per crossing of the set
  threshold, not continuously while usage stays above it.
- The threshold is state of the whole JVM. When the last script watching a pool ends, the pool's
  earlier threshold is restored, unless the application has changed it in the meantime.

## Acceptance

`CoreAnnotationsCharacterizationTest.valuedHandlers` in `btrace-core`.

## Environment (common to batch 2)

- Language level: Java 8.
- Package: `io.btrace.core.annotations`. Write no license header and no `@author` tag; the build
  adds the header. Formatting is applied by google-java-format afterwards.
- These types are the public API that BTrace scripts are compiled against. Scripts already
  compiled refer to every type, member and constant by name and read the defaults from the class
  file, so the declarations given in each specification are exact: same names, same member types,
  same defaults, same retention and target, same order of enum constants. Add no other members,
  annotations, interfaces, fields or methods.
- Every type and every member gets a Javadoc comment written for script authors. The comments
  are the only part of these files that is free; write them from the facts in the specification.
  Plain HTML and `{@code}`, `{@link}`, `{@linkplain}` tags are fine; the Javadoc tool must accept
  them (no self-closing tags, headings must not skip levels within a comment).
- In code examples inside Javadoc, the Javadoc tool reads a line that starts with `@` as a block
  tag even inside `<pre>{@code ...}</pre>`, and fails. Write such an `@` as `&#64;` in a plain
  `<pre>` block without `{@code}` (escape `<`, `>` and `&` there as `&lt;`, `&gt;`, `&amp;`), or
  leave the example out.
- Other types that exist and may be linked from Javadoc:
  - in `io.btrace.core.annotations`: the parameter annotations `Self`, `ProbeClassName`,
    `ProbeMethodName`, `Return`, `Duration`, `TargetInstance`, `TargetMethodOrField`; the
    annotation `Level` (an instrumentation-level expression); and the types described in this
    batch (`BTrace`, `Kind`, `Location`, `OnError`, `OnEvent`, `OnExit`, `OnLowMemory`,
    `OnMethod`, `OnTimer`, `TLS`, `Where`).
  - `io.btrace.core.types.AnyType`: a placeholder type a handler parameter can use to accept a
    value of any type.

## Terms

- A *script* is a Java class annotated `@BTrace`. Its static methods annotated with one of the
  `On...` annotations are *handlers*. The BTrace agent loads the script into a running JVM and
  calls the handlers when the described event happens.
- The *probed method* is a method of the application that `@OnMethod` selects. The handler code
  is inserted into it at the place `@Location` describes.
- *Unannotated parameters* of a handler are the parameters that carry none of the parameter
  annotations listed above.
