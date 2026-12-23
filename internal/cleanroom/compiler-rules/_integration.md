# Batch 12 integration

How the replies became the committed files, and what was checked.

## Scope

The Sun-derived parts of the script compiler, as triaged in
`internal/plans/2026-12-21-tier-a-triage.md` (tier A, batch 3):

- `Verifier`: the whole class, rewritten.
- `VerifierVisitor`: the class-declaration rules of `visitClass`, `checkLValue`, `reportError` and
  the three modifier tests `isStatic`, `isSynchronized` and `isPublic` now delegate to the new
  package-private `ScriptClassRules`. The rest of `visitClass` (saving and restoring the state of
  the class being scanned) is kept as it was; it lost one level of nesting, so its lines are
  indented two spaces less.
- `Postprocessor`: the short-syntax field handling (`addFields`, the field-capturing visitor and
  its two holder classes) now goes through the new package-private `ShortSyntaxFields`.
- `Compiler`: `main` now calls the new package-private `BtracecCommand.run` and exits with the
  status it returns; the two `usage` methods and the logger that only `main` used are gone.

## Characterization tests first

`SourceRulesCharacterizationTest` (15 tests) and `BtracecCommandLineCharacterizationTest`
(12 tests, each running `Compiler.main` in a child JVM), both in
`btrace-compiler/src/test/java/io/btrace/compiler/`, were written from the originals' behaviour
and passed on them first (27 passed), and are committed before the rewrite.

They led to one fix. The original short-syntax field copy kept only plain annotation values:
enum constants, arrays and nested annotations were dropped, so a short-syntax
`@Event(name = ..., fields = {...})` field lost its `fields`. The spec asks for every value. The
new test `shortSyntaxFieldsKeepEveryKindOfAnnotationValue` failed on the originals (it got
`@Event(name=E)`) and passes now; it is added in this commit.

## Rounds

One round for `ScriptClassRules`; `Verifier`, `BtracecCommand` and `ShortSyntaxFields` were
run a second time with their names fixed (see "Round 2" below). Every reply is the one used.

## From reply to source file

For each class, the committed `btrace-compiler/src/main/java/io/btrace/compiler/<Class>.java` is
the `java` code block of `<Class>.output.md` with these changes only:

- Spotless (`./gradlew :btrace-compiler:spotlessApply`) added the project's Apache license header
  from `license.header` and applied google-java-format. `Verifier`, `ScriptClassRules` and
  `BtracecCommand` equal the replies apart from that header and whitespace. In
  `ShortSyntaxFields` the formatter also rewrapped one Javadoc paragraph and joined one method
  signature onto a single line.
- No code was edited by hand. The delegating code in `VerifierVisitor`, `Postprocessor` and
  `Compiler` is mine: one-line calls, and in `visitClass` the condition that now comes from
  `ScriptClassRules.checkDeclaration`.

None of these files was listed in `gradle/gpl-cpe-files.txt` or `NOTICE`.

## Checks

- Spec overlap before sending: [_overlap-check.txt](_overlap-check.txt). The shared runs of six
  words are public API declarations, the message key `no.complex.unsafe.value`, and the
  `-nopack` error text, which `btracec` prints and the tests check.
- Isolation before sending: [isolation-check.output.md](isolation-check.output.md) and its
  `.run.txt`: no tools, nothing could be read.
- Tests, Windows 11: `:btrace-compiler:test` 131 tests, 0 failed; `:btrace-agent:test`
  1219 tests, 122 skipped, 0 failed.
- Integration tests, Windows 11, `-Pintegration :integration-tests:test`: 139 tests, 7 skipped,
  0 failed.
- Guardrails: gpl-notice, layering, doc-commands, doc-versions, message-keys, runtime-safety,
  btraceutils-use, fqn, swallow and growth all OK.

## Differences from the originals

From the implementers' notes and the code:

- `Verifier` checks each class once. The original ran the rules twice per class, once through
  each of its two listeners, so `getClassNames()` listed every class twice and the compiler
  post-processed it twice. The compiler already printed the verifier's warnings once each; I did
  not check whether javac showed a rule error twice before.
- `Verifier` keeps the compilation unit from the analysis event instead of collecting units as
  javac enters them. When an analysis event matches no class declaration (for example a top-level
  interface), nothing is verified; the original verified the previous class again.
- `Verifier` checks every `trusted`/`unsafe` argument and warns for each computed one. The
  original stopped at the first `true`.
- `ScriptClassRules.reportError` prints the message text when there is no compilation unit. The
  original printed the message key.
- `BtracecCommand` treats an empty argument as a file name. The original failed with a
  `StringIndexOutOfBoundsException`.
- `ShortSyntaxFields` keeps each annotation's recorded visibility. The original wrote every copied
  annotation as runtime-visible, which matters only for an annotation with class retention; the
  BTrace field annotations all have runtime retention.

## Round 2: names fixed by the specification

The name-recall check of 2026-12-21
([../../plans/2026-12-21-cleanroom-name-recall.md](../../plans/2026-12-21-cleanroom-name-recall.md))
found that the `Verifier` reply named its fields as the original did (`treeUtils`, `classNames`); the `BtracecCommand` reply named locals as the original did (`outputDir`, `dir`); the `ShortSyntaxFields` reply named locals and a field as the original did (`fv`, `attributes`). The specification had left those names open.

For `Verifier`, `BtracecCommand`, `ShortSyntaxFields` the specification gained a `## Names` section. It fixes every constant, field, nested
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
  beyond the prompt, JDK and ASM names, except `Verifier`: `variable`, the local holding `AssignmentTree.getVariable()`; `BtracecCommand`: `outputDir`, a local the spec leaves open (it calls the value "the output directory"); `ShortSyntaxFields`: none.
