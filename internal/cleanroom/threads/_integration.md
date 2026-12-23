# Batch 7 integration

How the replies became the committed files, and what was checked.

## Scope

Slice 4c of the `BTraceUtils` split (internal/plans/2026-12-20-btraceutils-split.md) adds the
extensions `btrace-threads` and `btrace-classloader`. Of the methods they take over, the ones
whose logic is Sun-written (`git blame -w -M -C -C`) went through the clean room:

- the all-thread stack dump behind `jstackAll`/`jstackAllStr` and the deadlock report behind
  `deadlocks`, as the package-private helper `io.btrace.threads.ThreadDumps`. The logic sits in
  `BTraceRuntime` (`stackTraceAll`, `stackTraceAllStr`, `deadlocks`); `BTraceUtils` only
  delegates. The deadlock report was not marked for fresh implementation in the plan's appendix,
  which marks by the `BTraceUtils` body; 37 of the 63 lines of `BTraceRuntime.deadlocks` come
  from the initial Sun revision (b9db96ff), so it was added to this batch;
- `classForName`, together with the rest of `ClassLoaderService`, as
  `io.btrace.classloader.ClassLoaderServiceImpl`.

Not sent to the clean room, and written directly:

- `ThreadsServiceImpl`: delegation to `ThreadDumps` and the `ThreadMXBean` counters
  (`getThreadCount` and the like), one JDK call each.
- The service interfaces, the `ExtensionContext.callerClass()` hook and its runtime
  implementation (`BTraceRuntimeImplBase.pickCaller` and the per-JDK `stackClasses`), which are
  new code with no Sun counterpart.

## Rounds

One round for `ClassLoaderServiceImpl`, two for `ThreadDumps` (see "Round 2" below). The
isolation check ran first in its own session; the `ClassLoaderServiceImpl`
implementer was started at the same time, in parallel, not after the check had finished. Each run
is a separate session with the setup in the README, so the order does not change what either
session could see.

## From reply to source file

Each committed file is the `java` block of `<Class>.output.md`, with the license header Spotless
added. Spotless changed nothing else: after the header the files are byte-identical to the
replies. No code or comment was edited by hand. `BTraceRuntime.java` and `BTraceUtils.java` keep
their own bodies until they are removed.

## Checks

- Spec overlap: [_overlap-check.txt](_overlap-check.txt), run against copies of
  `BTraceRuntime.java` (for `ThreadDumps`) and `BTraceUtils.java` (for `ClassLoaderServiceImpl`)
  from the commit before this batch. No shared runs.
- Isolation: [isolation-check.output.md](isolation-check.output.md) and its `.run.txt`.
- Acceptance tests, written by the spec writer and not shown to the implementer:
  `ThreadDumpsTest` (4 tests, including a real two-thread monitor deadlock) and
  `ClassLoaderServiceImplTest` (4 tests).
- Live runs with CLASSLOADER and THREADS granted: a probe in the target's own class called
  `classForName("Target")`, `threadCount()`, `jstackAllStr(1)` and `deadlocks()`. On JDK 21 and
  JDK 8 the class was found through the traced class's loader.

## Differences from the original behaviour

- The deadlock report has a new layout (header, owner, frames with held monitors, ownable
  synchronizers), chosen in the specification. The original left the header line unterminated
  when a thread had no lock owner.
- The all-thread dump lists threads in id order; the original used the JVM's map order.
- `classForName` throws `IllegalArgumentException` (cause: `ClassNotFoundException`) where the
  original wrapped it in a plain `RuntimeException`; a `null` name is refused the same way.
- `loader(null)` and `parentLoader(null)` return `null` where the original threw.

## Round 2: names fixed by the specification

The name-recall check of 2026-12-21
([../../plans/2026-12-21-cleanroom-name-recall.md](../../plans/2026-12-21-cleanroom-name-recall.md))
found that the `ThreadDumps` reply named locals as the original did (`infos`, `monitors`), with one line identical to it, and a constant `INDENT` as the original. The specification had left those names open.

For `ThreadDumps` the specification gained a `## Names` section. It fixes every constant, field, nested
type and private method name, and the local names where the check found matches, each chosen
unlike the original's. [_environment-round2.md](_environment-round2.md) is `_environment.md`
plus a rule to use those names exactly and add no others. The earlier specification, prompt, reply
and run record moved to [round1/](round1/). Nothing else in the batch was rerun.

- Spec overlap: [_overlap-check-round2.txt](_overlap-check-round2.txt), against the originals
  as of the batch commit's parent. The shared runs are signatures and texts the tests fix.
- Isolation: [isolation-check-round2.output.md](isolation-check-round2.output.md) and its
  `.run.txt`: no tools.
- The reply was used as returned, formatted by Spotless, under the same license header.
- Name check of the new reply: no declared name shared with the original's Sun-authored lines
  beyond the prompt, JDK and ASM names, except `ThreadDumps`: none.
