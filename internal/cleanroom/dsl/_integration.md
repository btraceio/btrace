# Batch 6 integration

How the replies became the committed files, and what was checked.

## Scope

Phase 3 of the `BTraceUtils` split (internal/plans/2026-12-20-btraceutils-split.md) grows the
core DSL `io.btrace.BTrace` from 34 to 63 methods. Of the new and changed methods, only those
whose `BTraceUtils` body is mostly Sun-written logic (`git blame -w -M -C -C`, marked "yes" in
the plan's appendix) went through the clean room:

- `str(Object)` (now with the enum case `BTraceUtils` has), `str(Object[])` and `identityStr`,
  as the package-private helper `io.btrace.DslStrings`;
- `probeMethod` and `probeLine`, as the package-private stack helper `io.btrace.ProbeSite`.

Not sent to the clean room, and written directly in `io.btrace.BTrace`:

- `str(char)`: `String.valueOf(c)`, a JDK one-liner (rule 3 of the plan).
- `printArray(Object[])`: `println(str(array))`. This is a new definition, not a port: the
  `BTraceUtils` version printed a trailing `, ` before the closing bracket and threw on `null`.
- `print`/`println` overloads, `printf`, `substr(String,int)`, `instanceOf`, `compare`,
  `probeClass`, `$`, `$length`, `get/setInstrumentationLevel`, `size`, `exit`: calls to the JDK
  or to `BTraceRuntime` (Apache, under the 30% threshold), whose needed methods were made public.

## Rounds

`DslStrings` took one round. `ProbeSite` took two; round 1 is kept in [round1/](round1/). Its
specification counted every reported frame, and `probeMethod` used depth 2 (this method, the
handler, the probed method). A live run on JDK 21 returned the probed method's caller: BTrace
defines probe handler classes in `io.btrace.runtime.auxiliary` as hidden classes on JDK 15+, and
hidden frames are not reported, while on JDK 8-14 they are. The runtime's `getCallerClass`
already skips that package. The round 2 specification adds the same rule (frames of
`io.btrace.runtime.auxiliary.*` are neither counted nor returned), and `probeMethod`/`probeLine`
use depth 1. The `BTraceUtils` versions used a fixed depth and so reported the caller's caller on
JDK 15+.

## From reply to source file

Each committed file is the `java` block of `<Class>.output.md`, formatted by Spotless, which also
added the license header. No code or comment was edited by hand. `BTraceUtils.java` stays on the
GPL list: it keeps its own bodies until it is removed.

## Checks

- Spec overlap: [_overlap-check.txt](_overlap-check.txt), run against copies of `BTraceUtils.java`
  from the commit before this batch (once per spec name). One phrase was reworded before any
  prompt was sent; no shared runs remain.
- Isolation: [isolation-check.output.md](isolation-check.output.md) and its `.run.txt`.
- Acceptance tests, written by the spec writer and not shown to the implementer:
  `DslStringsTest` (8 tests) and `ProbeSiteTest` (6 tests, including a call through a direct
  method handle, the way `invokedynamic` links DSL calls, and a frame of a class in
  `io.btrace.runtime.auxiliary`) in `btrace-core`.
- Live run of a probe on the entry of `java.lang.Thread.start`, attached to a JDK 21 and a JDK 8
  target: on both, `probeClass()` printed `class java.lang.Thread`, `probeMethod()` printed
  `start` and `probeLine()` printed `-1` (an entry probe runs before the method's first line
  entry). `str` of an enum, `println(char)`, `println(double)`, `$length()`,
  `getInstrumentationLevel()`, `print`, `println()` and `exit` behaved as documented.

## Differences from the specification

- `DslStrings.str(Object)` returns the text `null` when a JDK object's `toString()` returns
  `null`. The specification did not cover that case; the reply explains it keeps the method
  from returning a Java `null`. Kept.
