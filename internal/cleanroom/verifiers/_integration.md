# Batch 10 integration

How the replies became the committed files, and what was checked.

## Characterization tests first

`btrace-agent/src/test/java/io/btrace/instr/VerifierRulesCharacterizationTest.java` (29 tests)
pins down each rule of both verifiers through their real entry points: the probe factory for
`MethodVerifier`, `PersistedProbeVerifier.verify` for packs. It was written from the originals'
behaviour and passed on them first (`./gradlew :btrace-agent:test --tests
'*VerifierRulesCharacterizationTest'`, 29 passed), and is committed before the rewrite.

## Rounds

- Round 1 ([round1/](round1/)): the `MethodVerifier` reply declared a placeholder constant in
  place of a static import of `SASTORE`, then retracted it in its notes and described the edit to
  make. Rather than edit the code by hand, the same prompt was run again in a fresh session.
  The `PersistedProbeVerifier` reply of round 1 is the one used.
- Round 2: the `MethodVerifier` reply used. The prompt did not change.

## From reply to source file

For each class, the committed `btrace-agent/src/main/java/io/btrace/instr/<Class>.java` is the
`java` code block of `<Class>.output.md` with these changes only:

- Spotless (`./gradlew :btrace-agent:spotlessApply`) added the project's Apache license header
  from `license.header` and applied google-java-format. Compared with all whitespace removed, the
  committed files equal the replies apart from that header.
- No code was edited by hand.

Neither file was listed in `gradle/gpl-cpe-files.txt` or `NOTICE`.

## Checks

- Spec overlap before sending: [_overlap-check.txt](_overlap-check.txt). Every shared run of six
  words is the public constructor or `verify` signature. Three phrases that the first draft of the
  `PersistedProbeVerifier` spec shared with the original's Javadoc were reworded before sending.
- Isolation before sending: [isolation-check.output.md](isolation-check.output.md) and its
  `.run.txt`: no tools, nothing could be read.
- Tests, Windows 11, `./gradlew :btrace-agent:test`: 1193 tests, 122 skipped, 0 failed,
  including the characterization tests, `MethodVerifierDslTest`, `PersistedProbeVerifierTest`,
  `HandlerCallVerifierTest` and the golden-bytecode instrumentation tests.
- Integration tests, Windows 11, `-Pintegration :integration-tests:test`: 138 tests, 7 skipped,
  1 failed: `Issue884PublishedFatAgentE2ETest`, which fails on this machine before the change too
  (Gradle native-access warnings on stderr).

## Differences from the originals

From the implementers' notes and the code:

- `MethodVerifier`: a sampled method probe whose location is null is refused with
  `sampler.invalid.location`; the original failed with a `NullPointerException`.
- `MethodVerifier`: an `INVOKEVIRTUAL` with no tracked receiver on the stack is treated as not
  calling an injected service (refused unless otherwise allowed); the original failed with an
  `IndexOutOfBoundsException`. The search through a value's parents remembers what it visited.
- `PersistedProbeVerifier`: an invoke opcode other than the four method-call opcodes would be
  refused; ASM reports no others through `visitMethodInsn`.
- The private helper `isExtensionTarget` of the original `MethodVerifier`, which nothing called,
  has no counterpart.
