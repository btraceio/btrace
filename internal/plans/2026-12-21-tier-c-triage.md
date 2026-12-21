# Tier C triage

Status: decided 2026-12-21: all 90 files stay as they are. Measured on btraceutils-split at
cf2889eb with the census
(`git blame -w -M -C -C`, author mail `<devnull@localhost>`, non-trivial lines only).

This is my engineering assessment, not legal advice, and it does not settle the licensing
question.

## What tier C is

Tier C is the files without a GPL header where the census credits 1 to 4 lines to Sun: 90
files, 136 lines. 61 files have a single line, 19 have two, 3 have three, 7 have four. Every
line is listed, sorted by kind, in `2026-12-21-tier-c-lines.txt` (produced by
`2026-12-21-tier-a-floor-lines.py`, whose totals equal the census).

The files are spread over the whole repository: 25 in `btrace-agent`, 19 in `btrace-core`, 11
in `integration-tests`, 5 samples, a few each in runtime, compiler, client and boot, and 19 others:
demo and tutorial apps, QE targets, benchmarks and one extension file.

## What the lines are

- 84 of the 136 are method declarations, and 22 distinct texts cover them all. The most common
  are `public static void main(String[] args) throws Exception {` (35 times, mostly demo apps,
  QE targets, benchmarks and test applications), `protected void write(ObjectOutput out) throws
  IOException {` and `protected void read(ObjectInput in) ...` (17, the command wire API),
  `public void close() throws IOException {` (8), and ASM overrides such as
  `public void visitMaxs(int maxStack, int maxLocals) {`.
- 10 are annotations: `@Retention(RetentionPolicy.RUNTIME)`, `@Target(ElementType.TYPE)` and
  the `@OnMethod(` openers of samples.
- The other 42 are single lines such as JVM names (`"<init>"`, `"<clinit>"`), the
  `Byte`/`Short` range tests that pick `BIPUSH` or `SIPUSH` in `Assembler`, `super.visit(...)`
  calls, `this.name = name;`, `BTraceRuntime.enter();` and `leave();`, the opening line of an
  `equals` method, the `@OnMethod` targets of samples (`clazz = "javax.swing.JComponent"`), and
  `throw new SecurityException("unsafe defineClass");` in the two version-specific runtimes.

The longest run of Sun lines is 4 (the `getName`/`setName` pair in `BinaryDataCommand`); 78
files have no two Sun lines in a row. The only run with logic in it is the 3-line counter step
of `HistoProbe`, below. The median share of Sun lines in a file is 2.5%.

## Files worth a second look

- `btrace-core/.../extension/RewrittenProbe.java` (2 of 5 lines, 40%), flagged in the tier B
  triage because it is the only file without a GPL header, apart from clean-room files, at or
  above 30%. Its two lines are `@Retention(RetentionPolicy.RUNTIME)` and
  `@Target(ElementType.TYPE)`, the standard meta-annotations of any runtime-visible type
  annotation. The file was written for the BTraceUtils split (aacbf9ae, 2026-12-20). The match
  is coincident: leave it.
- `btrace-compiler/src/test/resources/HistoProbe.java` (4 of 18 lines, 22%): a test probe that
  counts objects per class in a map. The four lines are the get-or-create counter step
  (`if (ai == null) { ai = newAtomicInteger(1); put(histo, cn, ai); }`) and the map field. The
  pattern is the same as in the old Histogram sample; it is the usual way to count in a map.
  Leave it.
- `btrace-dist/.../samples/Sizeof.java` (3 of 13 lines): the `@OnMethod` target lines
  (`javax.swing.JComponent`, `<init>`). Many kept samples trace Swing classes in the same way
  (`AllCalls1`, `AllMethods`, `AllMethodsSampled` and others), so the target alone is no reason
  to remove it. Leave it.

## Not a licensing question, but found on the way

`btrace-agent/.../instr/ProbeDump.java` is a `main` that writes the two class files of a probe
pack to a directory. Nothing in the repository refers to it: no launcher script, build file,
test or doc. It was added in 2017 by the BTrace project (bb5ce194), and its only Sun-matched line
is its `main` declaration. It may still be a hand-run debugging tool, so I would ask before
deleting it; it does not affect this triage either way.

## Recommendation

Leave all 90 files as they are. Their Sun-matched lines are idioms, declarations fixed by an API
and JVM facts, at most four per file, and lower in share than what blame credits to Sun in
clean-room files (median 26.1%, see `2026-12-21-tier-a-floor.md`).

With this, every file the census flags for Sun lines has been triaged:

- tier A: rewritten in six clean-room batches; the 8 files left are at the floor and stay
  (decided);
- tier B: 2 files deleted, 23 stay (decided);
- tier C: all 90 stay (decided).

## What this does not settle

- As for tiers A and B, blame measures identical lines, not copying, and it does not see
  structure.
- The census also flags files for lines by contributors whose employers' terms are unconfirmed
  (`EMP-*`). That is a separate question, not covered here.
