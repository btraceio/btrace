# Batch 3 integration

How the replies became the committed files, and what was checked.

## What was rewritten

The command model shared by the version 1 and version 2 protocols: `Command`,
`CommandListener`, `DataCommand`, `EventCommand`, `ExitCommand`, `RenameCommand`,
`NumberDataCommand`, `NumberMapDataCommand`, `StringMapDataCommand`, `GridDataCommand` and the
version 1 reader/writer `WireIO`. The specs fix every public and protected declaration and every
byte layout, because other classes extend these and old clients exchange the bytes. Facts came
from the code, the callers in the client and agent, and the characterization test.

## Rounds

- Round 1: all eleven classes. The replies for `NumberDataCommand`, `NumberMapDataCommand`,
  `StringMapDataCommand` and `GridDataCommand` did not compile: they called a two-argument
  `DataCommand` constructor. `DataCommand` was described only in its own spec, which these
  implementers never saw, so each guessed its constructor.
- Between rounds, [_environment.md](_environment.md) gained a description of the protected API
  of the two in-batch base classes, `Command` and `DataCommand`. The specs did not change.
- Round 2: those four classes again. All four compile and pass. [round2/](round2/) keeps the
  `GridDataCommand` records of this round; round 3 (below) replaced that reply.

[round1/](round1/) keeps the round-1 prompts, replies and run records of those four. The
other seven prompts are round-1 prompts and lack the added environment entry.

## From reply to source file

The committed `btrace-core/src/main/java/io/btrace/core/comm/<Class>.java` is the `java` block of
`<Class>.output.md` (round 2 where there was one), formatted by Spotless, which also added the
license header. No code or comment was edited by hand.

The eleven files were removed from `gradle/gpl-cpe-files.txt` and from the file list in `NOTICE`.

## Checks

- Spec overlap: [_overlap-check.txt](_overlap-check.txt), run against copies of the originals
  taken from the commit before this batch. The shared runs are method and constructor
  signatures, and the exact error message `HEARTBEAT is only supported by the v2 protocol`, which
  callers and tests depend on (it was written in 2026 by the maintainer, not by Sun).
- Isolation: [isolation-check.output.md](isolation-check.output.md) and its `.run.txt`. The
  implementer had no tools and no file access. It reported that the CLI attaches some account
  context (the signed-in user), which carries no repository content.
- `CommCommandsCharacterizationTest` (`btrace-core`), written first and run against the originals:
  24 tests, all passing before and after. It pins the type constants, construction and urgency,
  `Command.NULL`, the exact bytes each command writes, round trips, the read limits and their
  messages, the `WireIO` dispatch table, errors and flushing, the print output of the four data
  commands (including the grid's width and multi-line rules), and the public, protected and
  package-private API of every class.
- `:btrace-core:javadoc` builds with no warnings for these files.
- Windows 11: `:btrace-core:test` passes in full (version 2 protocol tests included), and so do
  `:btrace-client:test`, `:btrace-compiler:test`, `:btrace-runtime:test` and `:btrace-dist:test`.
  `:btrace-agent:test` fails only the 10 `OnMethodInstrumenterTest` cases that fail on Windows
  before this change too.
- Not run here: integration tests (Linux CI).

## Differences from the originals

- `GridDataCommand.print` skips `null` cells when computing column widths. The original threw a
  `NullPointerException` from the width computation whenever a row contained a `null` cell, even
  though it then meant to print such a cell as `<null>`.
- `GridDataCommand.read` rejects a negative column count with `IOException("Invalid column count:
  ...")`; the original failed with an `IllegalArgumentException` from `ArrayList`.
- `GridDataCommand.read` does not pre-size its row list from the count read off the stream.
- `Command`'s range check now has a message; the original threw a bare
  `IllegalArgumentException`.
- `WireIO` maps type codes through a private helper instead of inline code; the behaviour is
  the same.
- No `@author` tags. The original `GridDataCommand` carried an outside contributor's `@author`
  tag; the rewrite contains none of that code.

## Observations

- `git blame -w -M -C -C` still matches signature lines and `case` labels to the originals. The
  files are listed in [_targets.txt](_targets.txt) so the provenance census reports them as
  rewrites.

## Round 3: names fixed by the specification

The name-recall check of 2026-12-21
([../../plans/2026-12-21-cleanroom-name-recall.md](../../plans/2026-12-21-cleanroom-name-recall.md))
found that the `GridDataCommand` reply named the reader's locals as the original did (`rowCount`, `cellCount`). The specification had left those names open.

For `GridDataCommand` the specification gained a `## Names` section. It fixes every constant, field, nested
type and private method name, and the local names where the check found matches, each chosen
unlike the original's. [_environment-round3.md](_environment-round3.md) is `_environment.md`
plus a rule to use those names exactly and add no others. The earlier specification, prompt, reply
and run record moved to [round2/](round2/). Nothing else in the batch was rerun.

- Spec overlap: [_overlap-check-round3.txt](_overlap-check-round3.txt), against the originals
  as of the batch commit's parent. The shared runs are signatures and texts the tests fix.
- Isolation: [isolation-check-round3.output.md](isolation-check-round3.output.md) and its
  `.run.txt`: no tools.
- The reply was used as returned, formatted by Spotless, under the same license header.
- Name check of the new reply: no declared name shared with the original's Sun-authored lines
  beyond the prompt, JDK and ASM names, except `GridDataCommand`: `result`, a local of the width computation.
