# Batch 5 integration

How the replies became the committed sample scripts, and what was checked.

## Scope

The 31 GPL sample scripts in `btrace-dist/src/main/resources/samples/`:

- Six were deleted, not rewritten (commit "drop six Sun-era Swing, AWT and JAX-WS samples"):
  `AWTEventTracer`, `AllSync`, `HistoOnEvent`, `HistogramBean`, `NewComponent`,
  `WebServiceTracker`.
- The other 25, listed in [_targets.txt](_targets.txt), were rewritten here. 23 in one round;
  `JMap` and `FinalizeTracker` in two (see below).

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
- Output texts, handler names and comments are the implementers' own.
- No `@author` tags.
