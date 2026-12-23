# Batch 11 integration

How the replies became the committed files, and what was checked.

## Scope

The Sun-derived parts of the instrumentation helpers, as triaged in
`internal/plans/2026-12-21-tier-a-triage.md` (tier A, batch 2):

- `ClassFilter`: the whole class, rewritten.
- `Assembler`: the eight value methods (`dupArrayValue`, `dupReturnValue`, both `dupValue`,
  `box(String)`, `unbox(String)`, `defaultValue`) now delegate to the new package-private
  `ValueInsns`. Their public signatures stay. `box(Type)` and `unbox(Type)` already only passed
  the descriptor on.
- `InstrumentUtils`: `arrayDescriptorFor` delegates to `ValueInsns`, and the argument-list
  `isAssignable(Type[], Type[], ClassLoader, boolean)` to the new package-private `ArgumentTypes`.
- `Constants`: not rewritten. Its values are JVM and API names that a specification would have to
  list verbatim, so a clean-room pass would only copy them. Instead, the fields that nothing read
  were deleted: 14 before this batch (a separate commit) and the 26 boxing and unboxing names that
  the old `Assembler` bodies were the last readers of (this commit).

## Characterization tests first

`ClassFilterCharacterizationTest` (11 tests) and `ValueBytecodeCharacterizationTest` (15 tests),
both in `btrace-agent/src/test/java/io/btrace/instr/`, were written from the originals'
behaviour and passed on them first (26 passed), and are committed before the rewrite. They found
one defect in the original: `Assembler.dupValue(String)` rejected `F` with an
`InstrumentationException`, so a field-get probe with `@Return` on a `float` field failed to
instrument. The test recorded that, and the spec asks for `DUP`; this commit changes the test to
expect `DUP`.

## Rounds

- Round 1 ([round1/](round1/)): the `ClassFilter` reply passed every test but caught the failure
  to read the `@BTrace` annotation without logging, which the swallow guardrail
  (`scripts/guardrails/check_swallow.py`) rejects without a `// swallow: <reason>` marker on the
  `catch` line. Rather than add the comment by hand, the spec gained that rule (step 3 of
  `isCandidate`) and the prompt was run again in a fresh session. The round-1 `.run.txt` was
  overwritten by the round-2 run before it was moved, so `round1/` holds the prompt and reply
  only.
- Round 2: the `ClassFilter` reply, used until round 3 (below). The `ValueInsns` and `ArgumentTypes` replies of round 1
  are the ones used.

## From reply to source file

For each class, the committed `btrace-agent/src/main/java/io/btrace/instr/<Class>.java` is the
`java` code block of `<Class>.output.md` with these changes only:

- Spotless (`./gradlew :btrace-agent:spotlessApply`) added the project's Apache license header
  from `license.header` and applied google-java-format. `ValueInsns` and `ArgumentTypes` equal
  the replies apart from that header. `ClassFilter` also has two Javadoc lines rewrapped.
- No code was edited by hand. The delegation bodies in `Assembler` and `InstrumentUtils` are
  mine. They are one-line calls, and those classes' unused imports were dropped.

None of these files was listed in `gradle/gpl-cpe-files.txt` or `NOTICE`.

## Checks

- Spec overlap before sending: [_overlap-check.txt](_overlap-check.txt). `ValueInsns` and
  `ArgumentTypes` share no run of six words with `Assembler` and `InstrumentUtils`. `ClassFilter`
  shares only the public `isSubTypeOf(Class, String)` and `isSensitiveMethod` signatures.
- Isolation before sending: [isolation-check.output.md](isolation-check.output.md) and its
  `.run.txt`: no tools, nothing could be read.
- Tests, Windows 11, `./gradlew :btrace-agent:test`: 1219 tests, 122 skipped, 0 failed,
  including both characterization tests, `ClassFilterSensitiveTest` and the golden-bytecode
  instrumentation tests.
- Integration tests, Windows 11, `-Pintegration :integration-tests:test`: 139 tests, 7 skipped,
  0 failed.
- Guardrails: gpl-notice, layering, doc-commands, doc-versions, message-keys, runtime-safety,
  btraceutils-use, fqn, swallow and growth all OK.

## Differences from the originals

From the implementers' notes and the code:

- `dupValue(String)` handles `F` (see above). Its exception message for an unusable descriptor is
  now `Can not duplicate value of type: <desc>`, and `dupReturnValue` and `arrayDescriptorFor`
  name the bad opcode or type code in theirs.
- `ClassFilter.isSubTypeOf(Class, String)` walks the hierarchy breadth-first with a visited set,
  so a shared interface is checked once.
- `ClassFilter.isCandidate` reads a class's annotations only when an annotation pattern was
  declared. The result is the same.
- `ClassFilter` skips a null `OnMethod` pattern like an empty one. The original's unused
  `superTypesInternal` field has no counterpart.

## Round 3: names fixed by the specification

The name-recall check of 2026-12-21
([../../plans/2026-12-21-cleanroom-name-recall.md](../../plans/2026-12-21-cleanroom-name-recall.md))
found that the `ClassFilter` reply named its supertype field and loop variable as the original did (`superTypes`, `st`). The specification had left those names open.

For `ClassFilter` the specification gained a `## Names` section. It fixes every constant, field, nested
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
  beyond the prompt, JDK and ASM names, except `ClassFilter`: none.
