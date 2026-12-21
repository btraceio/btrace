# Clean-room batches: names recalled from the originals

Status: done, 2026-12-21. All eight flagged replies were rerun (see "Rerun").

The branch review found that the batch 5 implementers had filled in names and output text the
specifications left open with the Sun originals' own (fixed in round 3 of that batch). This
checks the other 14 batches the same way.

## Method

For each batch, the originals are the files its commit took code from (or, for the batches that
created new extension classes, the files their `_integration.md` names: `BTraceUtils.java`,
`BTraceRuntime.java`, `BTraceRuntimeImplBase.java`), as of the commit before the batch. Only their
Sun-authored lines count: `git blame -w -M -C -C`, author mail `devnull@localhost`.

For each implementer reply (the `java` block of the latest `<Class>.output.md`), list:

- identifiers the reply declares (classes, fields, methods, parameters, locals) that occur in
  those Sun lines but nowhere in the prompt or the batch environment;
- string literals and whole lines shared with the Sun lines and absent from the prompt.

For `messages` (properties text), list the runs of four words a reply shares with the Sun-blamed
values and not with the prompt.

The check compares replies, not committed files, so later edits do not hide or add matches. It is
a heuristic: a short or idiomatic name (`sb`, `ti`, `key`) can coincide by itself.

## Findings

Strong: names that only the original supplies.

| Batch | Reply | Names from Sun lines, not in the prompt |
|---|---|---|
| 4 small | `MemoryJavaFileManager` | the nested classes `ClassOutputBuffer` and `StringInputBuffer`, the field `classBytes`, the local `bos` |
| 14 runtime-output | `SpeculativeQueueManager` | the constants and fields `MAX_SPECULATIVE_BUFFERS`, `nextSpeculationId` |

Medium: names from Sun lines that the spec did not give, but that a writer could plausibly pick
unaided.

| Batch | Reply | Names |
|---|---|---|
| 3 comm | `GridDataCommand` | `rowCount`, `cellCount` (the locals of the reader loop) |
| 11 instr-helpers | `ClassFilter` | the field `superTypes`, the loop variable `st` |
| 7 threads | `ThreadDumps` | `infos`, `monitors`, and the line `MonitorInfo[] monitors = ti.getLockedMonitors();` |
| 12 compiler-rules | `Verifier` | the fields `treeUtils`, `classNames` (the spec gives the getters `getTreeUtils()` and `getClassNames()`) |
| 12 compiler-rules | `BtracecCommand` | `outputDir`, `dir` |
| 12 compiler-rules | `ShortSyntaxFields` | `fv`, `attributes` (`attributes` is also the ASM field it reads) |

No finding: every other reply. Its shared names and lines are ones the prompt gives or the API
dictates: public and protected signatures, annotation attributes and defaults, JDK and ASM names,
opcodes, the overridden `visit*` methods, and imports. This covers batches 1 (instr), 2
(core-annotations), 6 (dsl), 8 (utils), 9 (reflection), 10 (verifiers), 13 (cli-args) and 15
(messages), and the other replies of batches 3, 4, 7, 11, 12 and 14. In `messages` the shared
four-word runs are "... are not allowed", which the prompt asks for ("say what is not allowed"),
and the agent synopsis the spec quotes.

## Rerun

All eight flagged replies, strong and medium, were rerun. Each specification gained a `## Names`
section fixing every constant, field, nested type and private method name, and the local names
near the findings, all chosen unlike the original's (checked against every identifier of the
originals, not only their Sun lines). Each batch got an `_environment-round<N>.md` with a rule to
use those names and add no others, a spec overlap check and an isolation check. The replies were
used as returned and formatted by Spotless. Each batch's `_integration.md` has a "Round N" section.

The same check on the new replies finds no recalled name. What it still lists is API-dictated or
generic: `variable` in `Verifier` (the value of `AssignmentTree.getVariable()`), `outputDir` in
`BtracecCommand` (a local the spec leaves open and calls "the output directory") and `result` in
`GridDataCommand`.
