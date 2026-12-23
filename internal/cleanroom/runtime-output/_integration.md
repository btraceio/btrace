# Batch 14 integration

How the replies became the committed files, and what was checked.

## Scope

The Sun-derived parts of the script runtime's output path and the message command, as triaged in
`internal/plans/2026-12-21-tier-a-triage.md` (tier A, batch 5):

- `BTraceRuntimeImplBase.SpeculativeQueueManager`, the nested class holding the speculative
  buffers: replaced by the new top-level package-private `SpeculativeQueueManager` in the same
  package. The runtime's field and calls are unchanged; only the nested class was removed.
- `BTraceRuntimeImplBase.resolveFileName`: now passes the script's first argument and class name
  to the new package-private `ScriptOutputPaths`. Its private `sanitizePathSegment` helper moved
  into the spec and was removed.
- `io.btrace.core.comm.MessageCommand`: rewritten whole.

Left as they are, as the triage says: the other lines of `BTraceRuntimeImplBase` that blame
credits to Sun (field declarations, a few lines of `exitImpl`, the memory listener, `handleEvent`
and `handleException`). They are scattered single lines in code that was otherwise rewritten.

## Characterization tests first

Committed before the rewrite (`fdaf5eb1`), all passing on the originals (25 tests):

- `SpeculationCharacterizationTest` (12, `btrace-runtime`): ids, where commands go while a thread
  speculates, commit, discard, the per-thread current id, the 32768-command buffer and its
  overflow message, and `clear`. The shutdown interleavings were already covered by
  `BTraceRuntimeImplBaseTest`.
- `ResolveFileNameCharacterizationTest` (7, `btrace-runtime`): the path built from the first
  argument and class name, sanitizing, and the rejected directory name.
- `MessageCommandCharacterizationTest` (6, `btrace-core`): constructors, class shape, wire layout,
  reading back, a short body, and the printed form with a time and when urgent.

The only change to tests in this commit: `SpeculationCharacterizationTest` and
`BTraceRuntimeImplBaseTest` now name the class `SpeculativeQueueManager` instead of
`BTraceRuntimeImplBase.SpeculativeQueueManager`, because it is no longer nested.

## Rounds

One round, and a second for `SpeculativeQueueManager` (see "Round 2" below). Each reply was used
as returned.

## From reply to source file

For each class, the committed file is the `java` code block of `<Class>.output.md` with these
changes only:

- Spotless (`spotlessApply` of `btrace-runtime` and `btrace-core`) added the project's Apache
  license header from `license.header` and applied google-java-format. `SpeculativeQueueManager`
  and `ScriptOutputPaths` equal the replies apart from that header and whitespace; in
  `MessageCommand` the formatter also rewrapped Javadoc paragraphs.
- No code was edited by hand. The calling code in `BTraceRuntimeImplBase` is mine: the two-line
  `resolveFileName` and the removal of the nested class, `sanitizePathSegment` and four imports
  that became unused.
- `scripts/guardrails/baselines/main-test-hooks.txt`: the existing entry for
  `speculativeQueueCountForTest` now names the new file.

None of these files was listed in `gradle/gpl-cpe-files.txt` or `NOTICE`.

## Checks

- Spec overlap before sending: [_overlap-check.txt](_overlap-check.txt). The shared runs are
  exception messages the code throws (two pinned by the tests) and the declarations the specs
  keep exact.
- Isolation before sending: [isolation-check.output.md](isolation-check.output.md) and its
  `.run.txt`: no tools, nothing could be read.
- Tests, Windows 11: `:btrace-core:test` 514 tests, `:btrace-runtime:test` 64,
  `:btrace-agent:test` 1231 (122 skipped), `:btrace-client:test` 143; 0 failed.
- Integration tests, Windows 11, `-Pintegration :integration-tests:test`: 139 tests, 7 skipped,
  0 failed.
- Guardrails: gpl-notice, layering, doc-commands, doc-versions, message-keys, runtime-safety,
  btraceutils-use, fqn, swallow and growth all OK.

## Differences from the originals

From the implementers' notes and the code:

- `MessageCommand.read` rejects a negative byte count with an `IOException`; the original failed
  with `NegativeArraySizeException`.
- `SpeculativeQueueManager` hands out ids with an atomic counter instead of a synchronized
  method; the ids and the limit of 32767 are the same.

## Round 2: names fixed by the specification

The name-recall check of 2026-12-21
([../../plans/2026-12-21-cleanroom-name-recall.md](../../plans/2026-12-21-cleanroom-name-recall.md))
found that the `SpeculativeQueueManager` reply named its id limit and id counter as the original did (`MAX_SPECULATIVE_BUFFERS`, `nextSpeculationId`). The specification had left those names open.

For `SpeculativeQueueManager` the specification gained a `## Names` section. It fixes every constant, field, nested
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
  beyond the prompt, JDK and ASM names, except `SpeculativeQueueManager`: none.
