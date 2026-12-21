# Batch 13 integration

How the replies became the committed files, and what was checked.

## Scope

The Sun-derived parts of the two command lines, as triaged in
`internal/plans/2026-12-21-tier-a-triage.md` (tier A, batch 4):

- agent `Main.parseAgentArgs`: now calls the new package-private `AgentArgsParser`, passing the
  list-valued keys and the help key it already holds.
- client `Main`:
  - the option loop of `main` is replaced by the new package-private `ClientOptions`; `main` maps
    its fields onto the variables and static flags it used before;
  - `createCommandListener` and the menu of `registerSignalHandler` call the new package-private
    `ClientConsole`. `main` adapts the system console and the `Client` to its two interfaces.
- `Client.compile` and `compileInternal`: reading a `.class` script and the one-class check of a
  compiled script call the new package-private `ScriptBytes`.

Left as they are, a deviation from the triage: `Client.attach`, `connectAndListProbes` and
`runCommandLoop`. The lines blame credits to Sun there are single idioms spread through methods
that were otherwise rewritten long ago (`VirtualMachine vm = null;`, `throw re;`,
`listener.onCommand(cmd);`, `while (true) {`), not a body of Sun code. The `.java`/`.class`
dispatch in `Client.compile` (five such lines) and the static initializer of client `Main` stay
for the same reason.

## Characterization tests first

Committed before the rewrite, all passing on the originals (31 tests):

- `AgentArgsParsingCharacterizationTest` (12, `btrace-agent`): edge cases of `parseAgentArgs`
  beyond `MainTest` and `AgentArgsPropertyTest`.
- `ClientCommandLineCharacterizationTest` (12, `btrace-client`): runs the client's `main` in a
  child JVM per case; each case ends at the usage text, an error, or the failed lookup of a JVM
  that does not exist, whose message shows which argument was taken as the target.
- `ClientCompileCharacterizationTest` (7, `btrace-client`): `Client.compile` and
  `compileSource` for `.java`, `.class` and other files.

The console menu and the command printer could not be exercised before: they lived in lambdas
that read the system console inside a signal handler or call `System.exit`. `ClientConsoleTest`
(9 tests), added in this commit, tests the new `ClientConsole` through its interfaces; the
behaviour in the spec was taken from reading the original code.

## Rounds

- Round 1 ([round1/](round1/)): the `ClientOptions` spec got the `-r` look-ahead wrong. It said a
  command needs at least three arguments after the probe, where the original takes one when at
  least two follow. The implementer followed the rule and pointed out that the spec's own
  example contradicted it. I corrected the spec (and its examples) and ran the prompt again in a
  fresh session. `round1/` holds that round's prompt, reply and run record.
- Round 2: the `ClientOptions` reply used. The other three replies of round 1 are the ones used.

## From reply to source file

For each class, the committed file is the `java` code block of `<Class>.output.md` with these
changes only:

- Spotless (`spotlessApply` of `btrace-agent` and `btrace-client`) added the project's Apache
  license header from `license.header` and applied google-java-format. `ClientOptions` and
  `ClientConsole` equal the replies apart from that header and whitespace; in `AgentArgsParser`
  and `ScriptBytes` the formatter also rewrapped Javadoc paragraphs.
- No code was edited by hand. The calling code in agent `Main`, client `Main` and `Client` is
  mine: one-line delegations, the mapping of `ClientOptions` fields in `main`, and the two
  adapters for `ClientConsole`.

None of these files was listed in `gradle/gpl-cpe-files.txt` or `NOTICE`.

## Checks

- Spec overlap before sending: [_overlap-check.txt](_overlap-check.txt). The shared runs are the
  `--compat` error message and the compile log message, both printed by the program, and the
  `CommandListener` method signature. One phrase the first draft of the `AgentArgsParser` spec
  shared with a code comment of the original was reworded.
- Isolation before sending: [isolation-check.output.md](isolation-check.output.md) and its
  `.run.txt`: no tools, nothing could be read.
- Tests, Windows 11: `:btrace-client:test` 143 tests, 0 failed; `:btrace-agent:test`
  1231 tests, 122 skipped, 0 failed.
- Integration tests, Windows 11, `-Pintegration :integration-tests:test`: 139 tests, 7 skipped,
  0 failed.
- Guardrails: gpl-notice, layering, doc-commands, doc-versions, message-keys, runtime-safety,
  btraceutils-use, fqn, swallow and growth all OK.

## Differences from the originals

From the implementers' notes and the code:

- Menu option 1 calls only the exit action. The original's `case "1"` had no `break` after
  `System.exit(0)`; it never fell through in practice because `System.exit` does not return.
- The client no longer writes its debug log lines for each option it reads, for "assuming default
  port/classpath", for sending events from the menu, or for reading and compiling a script.
- `ScriptBytes.readClassFile` reads with a `FileInputStream` as before; the error printed for a
  missing file is still the stream's message.
