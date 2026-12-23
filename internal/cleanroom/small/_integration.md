# Batch 4 integration

How the replies became the committed files, and what was checked.

## Scope

Five single GPL classes in shipped modules were looked at:

- `io.btrace.runtime.ExitException` was not rewritten but deleted (commit "remove the unused
  Sun-era ExitException"): nothing constructed it, its only uses were an `instanceof` branch that
  could not be taken and a class-name comparison that was always true.
- `io.btrace.core.Messages`, `io.btrace.core.VerifierException`,
  `io.btrace.core.types.BTraceMap` and `io.btrace.compiler.MemoryJavaFileManager` were rewritten
  here, one round each; `MemoryJavaFileManager` had a second (see "Round 2" below).

## From reply to source file

Each committed file is the `java` block of `<Class>.output.md`, formatted by Spotless, which also
added the license header. No code or comment was edited by hand. The four files were removed from
`gradle/gpl-cpe-files.txt` and from the file list in `NOTICE`.

## Checks

- Spec overlap: [_overlap-check.txt](_overlap-check.txt), run against copies of the originals
  taken from the commit before this batch. The shared runs are signatures and the fixed fallback
  URI `mfm:///org/openjdk/btrace/script/java/java_source`, which `toURI` must keep returning.
- Isolation: [isolation-check.output.md](isolation-check.output.md) and its `.run.txt`.
- Characterization tests, written first and run against the originals:
  `CoreSmallClassesCharacterizationTest` (`btrace-core`, 9 tests) and
  `MemoryJavaFileManagerCharacterizationTest` (`btrace-compiler`, 6 tests, which compile real
  sources through the manager). All pass before and after.
- Windows 11: `:btrace-core:test`, `:btrace-compiler:test`, `:btrace-client:test`,
  `:btrace-runtime:test` and `:btrace-dist:test` pass; `:btrace-agent:test` fails only the 10
  `OnMethodInstrumenterTest` cases that fail on Windows before this change too.
  `:btrace-core:javadoc` builds.
- Not run here: integration tests (Linux CI).

## Differences from the originals

- `VerifierException` declares a private `serialVersionUID`. The exception is never serialized
  between BTrace versions, so the changed serialized form does not matter.
- `MemoryJavaFileManager.toURI` falls back to the fixed URI only on `IllegalArgumentException`
  (what `URI.create` throws for an invalid name); the original caught any `Exception`.
- No `@author` tags.

## Observations

- `git blame -w -M -C -C` still matches signature lines to the originals; the files are listed in
  [_targets.txt](_targets.txt) so the provenance census reports them as rewrites.

## Round 2: names fixed by the specification

The name-recall check of 2026-12-21
([../../plans/2026-12-21-cleanroom-name-recall.md](../../plans/2026-12-21-cleanroom-name-recall.md))
found that the `MemoryJavaFileManager` reply named its nested classes, its class map field and a local as the original did (`ClassOutputBuffer`, `StringInputBuffer`, `classBytes`, `bos`). The specification had left those names open.

For `MemoryJavaFileManager` the specification gained a `## Names` section. It fixes every constant, field, nested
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
  beyond the prompt, JDK and ASM names, except `MemoryJavaFileManager`: none.
