# Tier B triage: proposal per file

Status: decided 2026-12-21 as recommended: `Printer.java` and the `Histogram` sample deleted in
cf2889eb (census after: 23 files, 216 lines); the other 23 files stay as they are; no optional
batch. Measured on btraceutils-split at fa8ff604 with the census
(`git blame -w -M -C -C`, author mail `<devnull@localhost>`, non-trivial lines only).

This is my engineering assessment, not legal advice, and it does not settle the licensing
question.

## What tier B is

Tier B is the files without a GPL header where the census credits 5 to 19 lines to Sun: 25
files, 229 lines. Every line is listed, sorted by kind, in `2026-12-21-tier-b-lines.txt`
(produced by `2026-12-21-tier-a-floor-lines.py`, whose totals equal the census).

None of these files reaches the rule for restoring a header: Sun lines are at most 29.2% of any
file's code lines (`ThrowInstrumentor`, 7 of 24), below the 30% at which a file gets its
GPLv2+CPE header back. So for each file the choice is to leave it, delete it, or rewrite part of
it clean-room.

## Yardstick

The same as for the last eight tier A files (`2026-12-21-tier-a-floor.md`, decided: leave them).
Files written from scratch by isolated implementers still match Sun at a median share of 26.1%,
with runs of up to 36 lines, because blame matches identical text such as declarations, `case`
labels and `super` calls. All 25 tier B files are at or below that kind of text and amount:

- the highest shares are small classes whose bodies are fixed by an API (`ThrowInstrumentor`
  29.2%, `ArrayAllocInstrumentor` 26.8%, `FieldAccessInstrumentor` 25.6%, `InstrumentCommand`
  24.1%, the `Histogram` sample 21.4%); the median is 9.5%;
- the longest run in any of them is 7 lines.

So I propose leaving almost all of them. Two files are different: one is dead code and one is a
sample of the kind already deleted.

## Proposal

| File | Sun | Share | Run | What the lines are | Proposal |
|---|---:|---:|---:|---|---|
| compiler `Printer.java` | 7 | 15.9% | 3 | indentation and `#ifdef` bookkeeping of a printer | **Delete**: nothing in the repository refers to the class (I checked with `git grep`) |
| samples `Histogram.java` | 6 | 21.4% | 3 | the `@OnMethod(clazz = "javax.swing.JComponent", method = "<init>")` probe and its timer | **Delete**, like the six Swing and AWT samples deleted in the samples batch (`NewComponent`, `HistogramBean` and others). It was not in that batch only because its header is Apache |
| compiler `CompilerHelper.java` | 17 | 6.0% | 6 | in `compile`: the javac options (`-Xlint:all`, `-g:lines`, `-deprecation`, `-sourcepath`, `-classpath`), registering the verifier as task listener and processor, collecting the class bytes | Leave. Optional rewrite of that part of `compile` |
| agent `instr/Verifier.java` | 16 | 11.9% | 5 | `reportError` (message lookup, `": " + msg`, throw), and access-flag checks (`(access & ACC_STATIC) == 0` and so on) in the ASM visitor methods | Leave. Optional rewrite of the whole class (86 counted lines) |
| agent `instr/ArrayAllocInstrumentor.java` | 15 | 26.8% | 4 | the class declaration, ASM overrides that check `NEWARRAY`/`ANEWARRAY` and call the hooks, `super` calls | Leave |
| core `comm/InstrumentCommand.java` | 14 | 24.1% | 3 | constructor and accessor declarations, `write`/`read` of the code bytes (`writeInt(code.length)`, `readFully(code)`) | Leave; the wire layout is fixed by the protocol |
| agent `agent/RemoteClient.java` | 13 | 2.3% | 2 | `switch (cmd.getType())`, `case Command.EXIT:`, starting the handler thread | Leave |
| compiler `Compiler.java` | 13 | 10.1% | 4 | the public `compile` overloads (signatures and one-line delegations), the constructor, `main` | Leave |
| agent `agent/Client.java` | 10 | 1.4% | 2 | `closeAll();`, `errorExit(th);`, a static block | Leave |
| agent `instr/FieldAccessInstrumentor.java` | 10 | 25.6% | 7 | `visitFieldInsn` calling the before/after get/put hooks and `super` | Leave |
| core `comm/v2/BinaryCommand.java` | 10 | 12.8% | 6 | the command type codes (`ERROR = 0` ... `GRID_DATA = 10`), protocol values | Leave |
| agent `instr/LineNumberInstrumentor.java` | 9 | 7.5% | 2 | `visitLineNumber` and the two line hooks | Leave |
| core `BTraceRuntime.java` | 9 | 5.6% | 7 | the body of `compare(Object, Object)`: `equals` for strings and bootstrap classes, identity otherwise | Leave. Optional rewrite of `compare` |
| core `comm/ErrorCommand.java` | 9 | 13.4% | 3 | constructors, `write`/`read` declarations, `getCause` | Leave |
| agent `instr/InstrumentingMethodVisitor.java` | 8 | 0.5% | 4 | ASM override declarations, the standard `equals` opening (`this == obj`, `obj == null`, `getClass()`) | Leave |
| agent `instr/ErrorReturnInstrumentor.java` | 7 | 18.9% | 3 | `visitLabel(start)`, `visitInsn(ATHROW)`, the hook | Leave |
| agent `instr/ThrowInstrumentor.java` | 7 | 29.2% | 6 | `visitInsn` checking `ATHROW`, the hook | Leave |
| compiler `Postprocessor.java` | 7 | 1.2% | 2 | ASM override declarations | Leave |
| core `DebugSupport.java` | 7 | 9.5% | 3 | in `dumpClass`: building the directory from the class name, adding `.class`, writing the bytes | Leave. Optional rewrite of `dumpClass` |
| agent `agent/FileClient.java` | 6 | 5.8% | 3 | `onCommand` with `case Command.EXIT:` | Leave |
| agent `instr/BTraceMethodNode.java` | 6 | 1.7% | 1 | ASM annotation-visitor declarations (`visit`, `visitEnum`) | Leave |
| agent `instr/BTraceProbePersisted.java` | 6 | 1.0% | 4 | two field declarations, the standard `equals` opening | Leave |
| agent `instr/ClassInfo.java` | 6 | 2.2% | 4 | the standard `equals` opening, twice | Leave |
| agent `instr/StackTrackingMethodVisitor.java` | 6 | 0.5% | 2 | ASM override declarations | Leave |
| core `comm/v2/BinaryInstrumentCommand.java` | 5 | 10.6% | 2 | `this.code = code;`, `this.args = args;`, getters | Leave |

"Share" is Sun lines over the census's code lines. "Run" is the longest run of consecutive Sun
lines, counting only lines the census counts.

## The optional rewrites

Four spots hold lines that are logic someone chose rather than text an API dictates. They are
small, and I don't think they need rewriting, but if you want tier B to carry no Sun logic at
all, they would make one small clean-room batch:

- `CompilerHelper.compile`: the javac option list, the verifier registration and the
  class-bytes collection (17 lines).
- `instr/Verifier`: the whole class (86 counted lines), from a spec of its class-level rules.
  Its method-level siblings `MethodVerifier` and `PersistedProbeVerifier` were rewritten in
  batch 10.
- `BTraceRuntime.compare` (7 lines), from its documented meaning; `BTrace.compare` calls it.
- `DebugSupport.dumpClass` (about 10 lines).

Judging by the yardstick, a rewrite would remove the logic lines but leave most declarations
and `super` calls matched, so the counts would fall less than the line numbers suggest.

## Recommendation

1. Delete `Printer.java` (dead code) and the `Histogram` sample (a Swing sample like the six
   already deleted).
2. Leave the other 23 files as they are.
3. Skip the optional batch, unless you want the four logic spots gone too.

With 1 and 2, tier B would go from 25 files and 229 lines to 23 files and 216 lines.

## What this does not settle

- As for tier A, blame measures identical lines, not copying, and it does not see structure.
- Tier C (90 files, 136 lines, 1 to 4 Sun lines each) and the employer-terms flags (`EMP-*`)
  are not covered here.
- While checking the 30% rule I found that every file without a GPL header at or above 30% is
  one rewritten clean-room, except `btrace-core/.../extension/RewrittenProbe.java` in tier C:
  2 Sun lines of 5 (40%). It is a file of the BTraceUtils split, so its 2 lines are presumably
  coincident, but I have not looked at them yet. It belongs to the tier C triage.
