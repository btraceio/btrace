# Batch 15 integration

How the reply became the committed text, and what was checked.

## Scope

The lines of `btrace-core/src/main/resources/io/btrace/core/messages.properties` that blame
credits to Sun, as triaged in `internal/plans/2026-12-21-tier-a-triage.md` (tier A, batch 6):

- 25 error messages of the script verifiers (compiler and agent): new wording, keys unchanged.
- In the `btracec` and `btrace` help: the first line, the line introducing the options, and the
  `-classpath` and `-cp` descriptions.
- In the agent help: the line introducing the argument names, and the `debug`, `dumpClasses`,
  `dumpDir` and `help` descriptions.
- The header comment of the file (`# BTrace "compile time" ...`) was deleted, not rewritten.

Every other line of the file is unchanged.

The old `-classpath`/`-cp` description said the path is also where annotation processors are
found. It isn't: the compiler registers its own verifier as the processor, and the path is the
class path for compiling the script. The spec asked for that meaning, and the one-line entry in
`docs/QuickReference.md` now says the same.

## Implementer setup

The Java system prompt asks for a Java file, so this batch used a text variant,
[implementer-system-prompt-text.md](../implementer-system-prompt-text.md), with the same rules
(no tools, work only from the spec, do not reproduce remembered wording). `run-implementer.sh`
now takes the system prompt file name from `CLEANROOM_SYSTEM_PROMPT` (default unchanged) and
records the one used in each `.run.txt`.

## Characterization tests

None were added: the text is data, and the tests refer to the messages by key. Two assertions in
`CoreSmallClassesCharacterizationTest` compare two messages word for word; they now expect the
new wording. `ArgsRegistryTest` (agent help layout), `MainTest`,
`ClientCommandLineCharacterizationTest` and `BtracecCommandLineCharacterizationTest` read the
help text from the catalogue and passed unchanged.

## Rounds

- Round 1 ([round1/](round1/)): my environment note said option descriptions start with a
  capital letter. That holds for the `btrace` and `btracec` help but not for the agent help,
  whose other descriptions start lowercase, so the reply's agent lines would not have matched
  their neighbours. I corrected the note and ran the prompt again in a fresh session.
  `round1/` holds that round's prompt, reply and run record.
- Round 2: the reply used.

## From reply to file

The reply is one `properties` block of 37 entries. The 25 error messages replace the values of
their keys. Each `usage.*` entry replaces only the text of its help line: the indentation, the
option names in front, and the `\n\` line endings stay as they were. No entry was edited. The
splicing script is [splice.py](splice.py); run on the file before this batch, it reproduces the
committed file byte for byte, and it fails unless each target line is found exactly once.

## Checks

- Spec overlap before sending: [_overlap-check.txt](_overlap-check.txt). The only shared run is
  the agent synopsis line, which the spec quotes as context and which is not one of the
  Sun-matched lines.
- Isolation before sending: [isolation-check.output.md](isolation-check.output.md) and its
  `.run.txt` (text system prompt): no tools, nothing could be read.
- Tests, Windows 11: core 514, compiler 131, runtime 64, agent 1231 (122 skipped), client 143;
  0 failed.
- Integration tests, Windows 11, `-Pintegration :integration-tests:test`: 139 tests, 7 skipped,
  0 failed.
- Guardrails: gpl-notice, layering, doc-commands, doc-versions, message-keys, runtime-safety,
  btraceutils-use, fqn, swallow and growth all OK.

## Notes

Several new messages share short generic phrases with the old ones, such as "synchronized blocks
are not allowed". The implementer did not see the old text; those phrases are the plain way to
state the rule.
