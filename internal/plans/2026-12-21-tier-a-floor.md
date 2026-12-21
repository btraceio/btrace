# Tier A after the clean-room batches: the case for leaving eight files as they are

Status: decided 2026-12-21: leave the eight files as they are, under their current headers.
Measured on btraceutils-split at fa8ff604.

This is my engineering assessment, not legal advice. Nobody has reviewed it for me, and it does
not settle the licensing question for these files or for the project.

## Question

The six batches of the tier A triage (`2026-12-21-tier-a-triage.md`) are done. The census
(`git blame -w -M -C -C`, author mail `<devnull@localhost>`, non-trivial lines only) still
credits 315 lines in 8 files to Sun:

| File | Sun lines | Code lines | Share | Longest run |
|---|---:|---:|---:|---:|
| agent `instr/Instrumentor.java` | 76 | 1612 | 4.7% | 6 |
| client `Client.java` | 64 | 1256 | 5.1% | 4 |
| client `Main.java` | 39 | 368 | 10.6% | 9 |
| compiler `VerifierVisitor.java` | 34 | 660 | 5.2% | 4 |
| agent `instr/OnMethod.java` | 29 | 271 | 10.7% | 11 |
| runtime `BTraceRuntimeImplBase.java` | 27 | 736 | 3.7% | 5 |
| agent `agent/Main.java` | 24 | 1373 | 1.7% | 3 |
| agent `instr/MethodInstrumentor.java` | 22 | 582 | 3.8% | 7 |

The brief's default for live Sun code is to restore the GPLv2+CPE header and list the file in
`gradle/gpl-cpe-files.txt` and `NOTICE`. The other choice is to rewrite the Sun parts
clean-room. For these eight files I propose a third course: leave them as they are, under their
current headers. The rest of this note is the case for that.

"Share" is Sun lines over the census's code lines, as in its CSV. "Longest run" counts
consecutive Sun lines with nothing between them but lines the census does not count (blank
lines, comments, lone braces and the like).

## Recommendation

Leave the eight files as they are. What blame still credits to Sun in them is the same kind of
text, in the same amounts, that it credits to Sun in files written from scratch by isolated
implementers who never saw the old code. Rewriting them again would not lower those counts much,
because the matched lines are what any implementation of the same interfaces contains.

If a file later grows a run of Sun lines with real logic in it, it leaves this category, and the
triage rules apply to it again.

## Baseline: what clean-room files still match

The census counts 74 files as clean-room (`internal/cleanroom`, batches 1–15). Each was written
by an implementer session with no tools and no repository, from a specification, and committed
as returned (see `internal/cleanroom/README.md`). Blame still credits Sun with lines in 63 of
them, 642 lines in all:

- The median share is 26.1%. The highest are the small annotation types, whose bodies are fixed
  by their public API: `annotations/Location.java` 10 of 11 lines, `Kind.java` 17 of 19.
- Larger examples: `instr/TypeUtils.java` 47 of 267 lines, `types/BTraceMap.java` 40 of 87,
  `instr/Location.java` 36 of 71, `instr/MethodVerifier.java` 32 of 266,
  `comm/MessageCommand.java` 19 of 89.
- Their longest runs reach 36 lines (`BTraceMap`, which delegates `Map` methods one per line),
  28 (`instr/Location`, accessors) and 17 (`ValueInsns`, `Kind`).

The matched lines in these files are class and method declarations the specification fixed,
`case` labels, field declarations, one-line getters and setters, `return x;` and `super.visitX(...)`
calls. Blame matches them because the text is identical, not because it was copied.

All eight remaining files are below that median share (the highest is 10.7%), and none has a run
longer than 11 lines.

## The eight files

The lines are listed in full, sorted by kind, in `2026-12-21-tier-a-floor-lines.txt`. The kinds
come from simple patterns, so a line in "statement" is any line no pattern recognised, not
necessarily logic.

### agent `instr/Instrumentor.java` (76 of 1612 lines)

- 29 method declarations. 24 of them are overrides of hooks declared by the instrumentor base
  classes (`onBeforeArrayLoad`, `onMethodEntry`, `onAfterSyncExit` and so on). I checked that
  each hook name is declared in another class of `io.btrace.instr`; several of those classes
  (`ArrayAccessInstrumentor`, `CatchInstrumentor`, `MethodReturnInstrumentor`,
  `SynchronizedInstrumentor`, `TypeCheckInstrumentor`) are already clean-room. The other five
  are `visitEnd` (ASM) and four private helpers: `callAction`, `callOnLine`,
  `getActionMethodName` and `matches`.
- 17 `case` labels, one for each `Kind` value the class handles (`case ENTRY:`, `case CALL:`
  and so on). `Kind` is the public annotation enum, itself clean-room.
- 11 control lines and 8 statements, mostly the bodies of the hooks, such as
  `if (where == Where.AFTER) { callAction(opcode, desc); }`.
- The longest run, 6 lines (819–828), is two such hooks, `onBeforeTypeCheck` and
  `onAfterTypeCheck`.
- The triage named `matches` and `typeMatches` as the only candidates for an optional rewrite.
  They now hold 6 of these lines: `matches` (the `/regex/` or exact-name class matching) 4,
  `typeMatches` 2.

### client `Client.java` (64 of 1256 lines)

- 11 method declarations: 10 of the public client API (`Client(int port)`, `compile`,
  `attach`, two `sendExit`, two `sendEvent`, `close`, two `onCommand` overrides) and the
  private `send`. Also the class declaration, 7 field and local declarations, 2 rethrows
  (`throw re;`, `throw e;`) and 4 constructor assignments (`this.port = port;`).
- 29 statements, mostly single idioms that repeat: `listener.onCommand(cmd);` (6 times),
  `throw new IllegalStateException();` (5), `throw new IOException(uhe);` (4),
  `vm = VirtualMachine.attach(pid);` (2), `send(new ExitCommand(code));`.
- The longest run, 4 lines (1309–1315), is `sendEvent()` calling `sendEvent("")`, and
  `sendEvent(String)` sending an `EventCommand`.
- Batch 13 moved the `.class` reading and the one-class check out (`ScriptBytes`). The triage's
  other candidates (`attach`, `connectAndListProbes`, `runCommandLoop`) turned out to hold only
  the idioms above; batch 13 left them, and its record says so.

### client `Main.java` (39 of 368 lines)

- 19 statements: calls such as `registerExitHook(client);`, `usage();`,
  `errorExit("File not found: " + fileName, 1);`, `System.exit(0);`, and the two system
  properties read in the static initializer (`com.sun.btrace.dumpClasses`, `dumpDir`). The
  property names are user-facing and kept for compatibility.
- The longest run, 9 lines (458–470), is three helper methods of two or three lines each:
  `usage()` prints the usage text and exits, `isDebug()` returns a flag, `errorExit` prints a
  message and exits.
- Batch 13 rewrote the option parsing, the command printer and the Ctrl-C menu (`ClientOptions`,
  `ClientConsole`); the count fell from 75 to 39.

### compiler `VerifierVisitor.java` (34 of 660 lines)

- 14 `return super.visitX(node, v);` lines: the class extends javac's `TreeScanner`, and each
  visit method ends by handing the node back to it.
- 3 modifier tests (`isStatic`, `isSynchronized`, `isPublic`, already delegating since batch
  12), 7 declarations, 3 save-and-restore assignments (`insideMethod = oldInsideMethod;`), 5
  control lines, 2 statements (one is `reportError("no.assignment", variable);`).
- The longest run is 4 lines (345–349).

### agent `instr/OnMethod.java` (29 of 271 lines)

- Getters and setters only: 13 declarations, 6 fields, 6 `return x;`, 4 `this.x = x;`.
- The properties mirror the attributes of the public `@OnMethod` annotation (`clazz`, `method`,
  `type`, `location`) plus `targetName` and `targetDescriptor`.
- The longest run, 11 lines (155–175), is three consecutive getter and setter pairs.

### runtime `BTraceRuntimeImplBase.java` (27 of 736 lines)

- 13 field and local declarations (the management beans, the timer, the thread pool, the
  command thread), 2 method declarations, 5 control lines, 7 statements such as
  `timer.cancel();` and `throw new UnsupportedOperationException(exp);`.
- The longest run, 5 lines (856–863), is the null-checked shutdown of the timer and the memory
  listener in `exitImpl`.
- Batch 14 moved out the speculation buffers and `resolveFileName`; the count fell from 48 to 27.

### agent `agent/Main.java` (24 of 1373 lines)

- `premain` and `agentmain` (signatures fixed by `java.lang.instrument`), `usage`, `error`,
  the class declaration, the default port constant.
- Statements: `BTraceRuntime.enter();` and `leave();` around work, starting a daemon thread,
  splitting class paths with a `StringTokenizer`.
- The longest run, 3 lines (1010–1012), is `usage()`: print the usage text and exit.
- Batch 13 rewrote `parseAgentArgs`.

### agent `instr/MethodInstrumentor.java` (22 of 582 lines)

- Accessors of the method being instrumented (`getAccess`, `getName`, `getDescriptor`,
  `getReturnType`), their fields and constructor assignments.
- The longest run, 7 lines (115–121), is `visitInsn` switching on the return opcodes:
  `case IRETURN:` through `case DRETURN:`, opcode names from the JVM.

## What this does not settle

- Blame measures identical lines, not copying, and it cannot see structure. These files still
  have the method set and some of the organisation of the Sun-era classes: for example the order
  of the `Kind` cases in `Instrumentor`, and the client's public methods. I think most of that is
  dictated by the public API, which the clean-room rewrites had to keep too, but it is a judgment,
  and someone could argue that structure carries over.
- The 0–11 line runs are small, but they are not zero. Leaving them is a decision about how much
  identical text is acceptable; the baseline above is the evidence for where I put the line.
- This note covers only Sun-credited lines. The census also flags these files for lines by
  contributors whose employers' terms are unconfirmed (`EMP-*`); that is a separate question.

## If the decision goes the other way

Restoring the header is mechanical: take the GPLv2+CPE header from git history for each of the
eight files, list them in `gradle/gpl-cpe-files.txt` and `NOTICE`, and the gpl-notice guardrail
checks the rest. The cost is that the core of the agent (`Instrumentor`, `MethodInstrumentor`,
`OnMethod`, agent `Main`), the compiler's source checker, the runtime base and both client
classes become GPLv2+CPE.

A middle course is possible per file. The smallest targets would be `OnMethod` (getters and
setters, easy to specify) and `Instrumentor.matches` with `typeMatches`. Given the baseline, I expect a rewrite of
either to leave its count roughly where it is.

## Reproducing the numbers

```sh
python -I internal/plans/2026-12-20-licensing-provenance-census.py . prov.json
python -I internal/plans/2026-12-20-licensing-provenance-report.py prov.json . prov.md prov.csv
python -I internal/plans/2026-12-21-tier-a-floor-lines.py . <file>...
```

The third script uses the census's own counting rules, so its per-file totals equal the census's
`sun` column. Its output for the eight files is `2026-12-21-tier-a-floor-lines.txt`. The
clean-room baseline comes from the CSV (rows whose action is `CLEANROOM`) and from running the
third script on those files.
