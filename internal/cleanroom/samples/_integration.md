# Batch 5 integration

How the replies became the committed sample scripts, and what was checked.

## Scope

The 31 GPL sample scripts in `btrace-dist/src/main/resources/samples/`:

- Six were deleted, not rewritten (commit "drop six Sun-era Swing, AWT and JAX-WS samples"):
  `AWTEventTracer`, `AllSync`, `HistoOnEvent`, `HistogramBean`, `NewComponent`,
  `WebServiceTracker`.
- The other 25, listed in [_targets.txt](_targets.txt), were rewritten here. 23 in one round;
  `JMap` and `FinalizeTracker` in two (see below). 18 of them were rewritten again in a third
  round, because the first replies had taken private names and output text from the originals
  (see [Round 3](#round-3)).

## From reply to source file

Each committed file is the license header from `license.header` (year 2026, as Spotless writes it
for the Java sources of the earlier batches), a blank line, and the `java` block of
`<Sample>.output.md` unchanged. Spotless does not cover the samples folder, so nothing reformatted
them. No code or comment was edited by hand. The 25 files left `gradle/gpl-cpe-files.txt` and the
file list in `NOTICE`.

## Rounds

Round 1 (now in [round1/](round1/)) ran all 25. Running the samples against a live JVM showed two
problems that the originals have too, because the specifications had kept their behaviour:

- `JMap` defaulted to `heap.bin`; current JDKs refuse heap dump names that do not end in `.hprof`.
  BTrace also accepts only a plain file name and writes it under a directory it creates in the
  traced JVM's working directory, which the reply's message did not make clear.
- `FinalizeTracker` reads the private `FileInputStream.fd` field, which fails from JDK 9 on unless
  the traced JVM opens `java.io`, and probes `FileInputStream.finalize()`, which JDK 21 no longer
  has.

Round 2 reran both with corrected specifications (default `heap.hprof` and the naming rules;
the JDK limits and the `--add-opens java.base/java.io=ALL-UNNAMED` remedy in the class comment).

## Checks

- Spec overlap: [_overlap-check.txt](_overlap-check.txt), against copies of the originals taken
  from the commit before this batch. Shared runs are the BTrace import line, annotation and
  `type` syntax, and the required `btracex policy set --allowExtensions ...` commands. The first
  draft of three specifications (`MemAlerter`, `ThreadCounter`, `ThreadCounterBean`) shared
  sentences with the originals' class comments; those sentences were written in 2026 by the
  maintainer, but the specifications were rephrased anyway before any implementer ran.
  `check-spec-overlap.py` learned to skip the header of default-package files, which have no
  `package` line.
- Isolation: [isolation-check.output.md](isolation-check.output.md) and its `.run.txt`.
- All 44 shipped samples compile with the distribution's own `btracec` (Windows 11, JDK 21);
  `:btrace-dist:test` and `:btrace-client:test` pass. The Linux CI test
  `LauncherExtensionCompileIntegrationTest.everyBundledSampleCompiles` was not run here.
- Run against a live JDK 21 target that starts threads, opens files, server sockets (classic and
  NIO), URL connections, throws and catches exceptions and reads a system property:
  `CommandArg` (with `thread=worker-1`), `SocketTracker`, `URLTracker`, `FileTracker`, `OnThrow`,
  `ThreadStart`, `SysProp`, `Timers`, `Deadlock` (no output, as there is no deadlock),
  `ProbeExit`, `JInfo`, `JStack`, `JMap` (with and without `file=`), `Memory`, `MemAlerter`,
  `SubtypeTracer`, `MultiClass`, `ArgArray` and `FinalizeTracker` (with `--add-opens`) print
  what their specifications describe. `ThreadCounter` and `ThreadCounterBean` are refused until
  their extension is allowed, as their comments say. `Classload` and `NewArray` printed nothing
  and 0, as the target loads no classes and creates no `char[]` after start. `FileTrackerJfr`
  produces flight-recorder events, not output; the recording was not inspected. `AllLines` printed
  nothing, and neither did the original on the same target.

## Differences from the originals

- `CommandArg` and `JMap` take named arguments (`thread=<name>`, `file=<name>`) read with
  `Sys.$(String)`. The originals read positional arguments `$(2)` and `$length() == 3`, which no
  longer match how the agent indexes arguments (the user's first argument is index 0, and a bare
  argument reads back with a trailing `=`), so `CommandArg` never matched and `JMap` ignored the
  name given.
- `JMap` defaults to `heap.hprof` instead of `heap.bin`.
- `SocketTracker` restricts the NIO `bind` return probe with the method's real signature
  `java.nio.channels.ServerSocketChannel (java.net.SocketAddress, int)`; the original's
  `void (...)` did not match that method.
- Comments are the implementers' own. Since round 3, handler, field and parameter names and
  output texts are the ones the specifications give (see [Round 3](#round-3)); in the seven
  samples not rerun they are the round-1 implementers' own, and none of them matches the
  original.
- No `@author` tags.

## Round 3

A review of the branch compared each committed sample with its original, listing the
identifiers, string literals and whole lines that both share but that neither the prompt nor the
environment contains. In 18 of the 25 the round-1 (for `FinalizeTracker`, round-2) reply had
taken private names or output text that only the original could have supplied: in
`SocketTracker` the `@TLS` fields `inetAddr` and `sockAddr` and the handlers `onServerSocket`,
`onBind`, `onBindReturn` and `onAcceptReturn`; in `AllLines` the whole handler line `online(...
pcn, ... pmn, int line)`; in `NewArray` `arrType` and the text `char[] count = `; in
`FileTrackerJfr` the event label `BTrace File Event`; and, in the others, handler names such as
`onLowMem`, `printMem` and `onGetProperty`, parameter names such as `pcn`, `pmn`, `self` and
`cause`, and output texts such as `finalizing `, `System Properties:`, `Heap:` and separator lines
of the original's exact length. The specifications had left these names and texts open, so the
implementers filled them in, apparently from recollection of the public BTrace sources. The
earlier statement here that they were the implementers' own was wrong for these 18.

The 18 (`AllLines`, `ArgArray`, `Classload`, `FileTracker`, `FileTrackerJfr`,
`FinalizeTracker`, `JInfo`, `MemAlerter`, `Memory`, `MultiClass`, `NewArray`, `OnThrow`,
`ProbeExit`, `SocketTracker`, `SubtypeTracer`, `SysProp`, `ThreadCounter`, `URLTracker`) were
rerun with fresh implementer sessions. Their earlier records moved to [round1/](round1/) (and
`FinalizeTracker`'s round-2 records to [round2/](round2/)). What changed:

- Each specification gained a "Names and output text" section that fixes every field, handler,
  helper and parameter name and the exact text of every printed line (and, for
  `FileTrackerJfr`, of the event's name, label, description, categories and fields). The spec
  writer chose them, and none is an identifier of the original. The `FileTrackerJfr` event
  (`fileEvent` with `fileName` and `operation` before) is now `sampleFileOpen` with `path` and
  `mode`; `ThreadCounter`'s counter is `btrace.ThreadCounter.threadsStarted`;
  `SocketTracker`'s specification also gives the three `type` signatures.
- The environment for this round is [_environment-round3.md](_environment-round3.md). It adds a
  "Names and output text" section (use the names and texts given; name anything else yourself,
  not from an existing version of the sample) and describes the API the samples have used since
  the move off `BTraceUtils`: the `io.btrace.BTrace` DSL and `@Injected` extension services, with
  the privileged ones and the `btracex policy set --allowExtensions` command. The round-1 replies
  had been ported to that API by hand afterwards; the round-3 replies target it directly.
- Spec overlap: [_overlap-check-round3.txt](_overlap-check-round3.txt), against the originals
  from the commit before this batch, with the round-3 environment. The only shared runs are the
  `type` signatures of `FileTracker`, `FileTrackerJfr` and `SocketTracker`, the `@Event.Field`
  syntax and the `btracex policy set --allowExtensions btrace-jvmstat` command.
- Isolation: [isolation-check-round3.output.md](isolation-check-round3.output.md) and its
  `.run.txt`. The implementer had no tools and could read nothing. As in the earlier isolation
  checks, the session carried environment metadata (platform, the empty working directory, a
  scratchpad path) and account context identifying the user; it carried no repository content.

Each committed file is again the license header and the reply's `java` block, unchanged.

Checks after round 3:

- The same comparison with the originals finds no shared identifier or string literal other
  than ones the prompt gives or the API dictates (class names, `clazz` patterns, `type`
  signatures, `@Location` arguments, the `btracex` command).
- All 42 shipped samples compile with the distribution's own `btracec` (Windows 11, JDK 26).
- Run as startup scripts (`-javaagent:btrace.jar=script=<class>,allowPrivileged=true`) in a JDK 26
  target that starts threads, opens files, server sockets (classic and NIO) and file URL
  connections, throws and catches an exception with a cause, reads a system property, creates
  `char` arrays and retains memory: `FileTracker`, `FinalizeTracker` (with `--add-opens`, the
  `close()` part), `JInfo`, `MemAlerter` (with `-Xmx128m`), `Memory`, `MultiClass`, `NewArray`,
  `OnThrow`, `ProbeExit`, `SocketTracker`, `SubtypeTracer`, `SysProp`, `ThreadCounter` (with the
  perf counter read back), `URLTracker` and `Classload` print what their specifications
  describe; `FileTrackerJfr` recorded `sampleFileOpen` events with `path` and `mode` in a flight
  recording. `AllLines` printed nothing: the agent reports that it could not instrument
  `java.lang.Thread` (`StackOverflowError`), which round 1 also saw with the original.
  `ArgArray`, as a startup script, makes the agent fail to load its own classes (`ZipException`
  reading `btrace.jar`, as the agent's jar reads go through the traced `java.io` methods); the
  round-1 file fails the same way, so this is an agent issue, not one of the rewrite.
- `:btrace-dist:build` and `:btrace-client:test` pass.
