# Clean-room rewrites

This directory records how code derived from the original Sun Microsystems BTrace sources is
replaced by independently written code. It is kept in the repository as evidence of the process.
The list of affected files and why each one is affected is in
[2026-12-20-licensing-provenance.md](../plans/2026-12-20-licensing-provenance.md).

## Roles

- **Spec writer** (has read the original). Writes a behaviour specification for one file: its
  role, the API other code depends on (class, method and field names, signatures), behaviour,
  edge cases and errors. A spec contains no code from the original, no Javadoc or comment
  wording, and no private names. It may name public JDK, ASM and BTrace types, since those are
  interfaces the new code has to meet.
- **Implementer** (has not read the original). A fresh agent session with no access to the
  repository and no tools. Its input is the prompt recorded here (a fixed preamble and one spec)
  plus the context Claude Code adds to every session by itself: the working directory, the
  platform and shell, the date, and account details such as the account's email address. That
  context names no repository content. It replies with the new source file.

## Implementer setup

Every implementer run goes through [run-implementer.sh](run-implementer.sh), which starts a new
headless Claude Code session (`claude -p`) with:

| Setting | Value | Effect |
|---|---|---|
| `--tools ""` | no built-in tools | cannot read or write files, run commands, search or fetch |
| `--strict-mcp-config` (no `--mcp-config`) | no MCP servers | no connector tools either |
| `--setting-sources ""` | no user, project or local settings | no hooks, permissions or plugins from settings |
| `--no-session-persistence` | session not saved | nothing to resume or reuse |
| `--system-prompt` | [implementer-system-prompt.md](implementer-system-prompt.md), or for message text [implementer-system-prompt-text.md](implementer-system-prompt-text.md) (`CLEANROOM_SYSTEM_PROMPT`, from batch 15) | replaces the default system prompt |
| working directory | a new empty temporary directory, deleted afterwards | no repository, `CLAUDE.md` or project memory nearby |
| stdin | `/dev/null` | the prompt argument is the only input |
| model | `claude-opus-5-5` unless `CLEANROOM_MODEL` is set | |

Each session starts fresh: it shares nothing with the session that wrote the specs. The script
writes the exact command, Claude Code version, model, working directory, times and SHA-256 sums
of the system prompt, prompt and reply next to each reply.

Before each batch the same setup is run with [isolation-check.prompt.md](isolation-check.prompt.md),
which asks the implementer which tools it has and to read a repository file. The batch
directory keeps that run's reply and `.run.txt`. For batch 1 it had no tools and could not read
anything. In the committed replies the local user name in the temporary directory paths the
sessions report is replaced by `<user>`; the reply checksums in the `.run.txt` files are those of
the replies as returned.

Before any prompt is sent, [check-spec-overlap.py](check-spec-overlap.py) lists every run of six
words a spec shares with its original (comments included); the remaining matches must be API
declarations. Its output is kept with the batch. Run it against the originals as committed (for
example a `git show HEAD:<path>` copy), never against a working tree that already holds a
rewrite.

When a reply fails a check that the spec or environment should have prevented (for example a
Javadoc construct the build rejects), the environment or spec is amended and the implementer is
run again with a fresh session. The earlier prompts and replies move to `round<N>/` in the batch
directory, and `_integration.md` says what changed between rounds.

## What is recorded

For each rewritten file, in a subdirectory per package:

| File | Content |
|---|---|
| `<Class>.spec.md` | The specification, as written by the spec writer. |
| `<Class>.prompt.md` | The exact prompt given to the implementer, verbatim. |
| `<Class>.output.md` | The implementer's reply, verbatim. |
| `<Class>.output.md.run.txt` | How that reply was produced (see above). |

A batch directory also lists its rewritten files, one repository path per line, in
`_targets.txt`; the provenance census reads it.

It also holds `_environment.md`, the description of the surrounding code that is
part of every spec in the batch, and the isolation check run for that batch.

The source file committed to the tree is the code block from `<Class>.output.md`. Changes made
afterwards (formatting by Spotless, the license header, fixes for failing tests) go in the same
commit and are listed in the batch's `_integration.md`, together with the test results and any
behaviour that differs from the original, so that every difference between the reply and the
committed file is accounted for.

## Acceptance

The original and the rewrite must pass the same tests:

- the existing tests that exercise the file (named in each spec);
- characterization tests written by the spec writer from the original's observable behaviour
  where no such tests existed. They are committed before the rewrite and must pass against the
  original first.

## Limits

- The implementer is a language model. It has not seen the original in this process, but it
  may have seen the public BTrace sources during training. The prompts ask it not to draw on
  such recollection; that cannot be verified.
- Outside contributors whose lines are affected cannot be reached (most addresses are defunct,
  and earlier requests went unanswered), so their lines are rewritten rather than relicensed.

## Batches

| Batch | Files | Directory |
|---|---|---|
| 1 | The seven Sun-derived classes in `io.btrace.instr` | [instr/](instr/) |
| 2 | The eleven core script annotations and enums in `io.btrace.core.annotations` | [core-annotations/](core-annotations/) |
| 3 | The command model shared by protocols 1 and 2, and the version 1 reader/writer, in `io.btrace.core.comm` ; `GridDataCommand` rerun in round 3 with names fixed by the specification | [comm/](comm/) |
| 4 | `Messages`, `VerifierException`, `BTraceMap`, `MemoryJavaFileManager` (rerun in round 2 with names fixed by the specification) | [small/](small/) |
| 5 | 25 sample scripts in `btrace-dist` (six more were deleted); 18 rerun in round 3 with names and texts fixed by the specifications | [samples/](samples/) |
| 6 | The Sun-derived bodies of the core DSL growth: `str`, `identityStr`, `probeMethod`, `probeLine` (`io.btrace.DslStrings`, `io.btrace.ProbeSite`) | [dsl/](dsl/) |
| 7 | The all-thread dump, the deadlock report and `classForName`, for the `btrace-threads` and `btrace-classloader` extensions (`io.btrace.threads.ThreadDumps`, `io.btrace.classloader.ClassLoaderServiceImpl`); `ThreadDumps` rerun in round 2 with names fixed by the specification | [threads/](threads/) |
| 8 | The Sun-derived bodies of the remaining script utilities in the `btrace-utils` extension: the collection guard, atomics and map printing, the current-thread and throwable stacks, `hash`, `getpid` and the runtime numbers (`io.btrace.utils.CollectionsServiceImpl`, `StackServiceImpl`, `ClassInfoServiceImpl`, `RuntimeInfoServiceImpl`) | [utils/](utils/) |
| 9 | The Sun-derived field lookup, getters and field printing, for the `btrace-reflection` extension (`io.btrace.reflection.ReflectionServiceImpl`) | [reflection/](reflection/) |
| 10 | The two bytecode verifiers of probe classes, for compiled classes and for probe packs (`io.btrace.instr.MethodVerifier`, `PersistedProbeVerifier`) | [verifiers/](verifiers/) |
| 11 | The class filter of `@OnMethod` patterns and the value bytecode helpers: dup, box, unbox, default values, `NEWARRAY` descriptors and argument-list assignability (`io.btrace.instr.ClassFilter`, `ValueInsns`, `ArgumentTypes`); `ClassFilter` rerun in round 3 with names fixed by the specification | [instr-helpers/](instr-helpers/) |
| 12 | The javac plug-in that runs the source rules, the class-declaration and assignment rules and their error form, the short-syntax field copy, and the `btracec` command line (`io.btrace.compiler.Verifier`, `ScriptClassRules`, `ShortSyntaxFields`, `BtracecCommand`); all but `ScriptClassRules` rerun in round 2 with names fixed by the specification | [compiler-rules/](compiler-rules/) |
| 13 | Agent option-string parsing, the `btrace` client's option reading, command printer and Ctrl-C menu, and reading a compiled script (`io.btrace.agent.AgentArgsParser`, `io.btrace.client.ClientOptions`, `ClientConsole`, `ScriptBytes`) | [cli-args/](cli-args/) |
| 14 | Speculative output buffers and script output file paths of the script runtime, and the message command (`io.btrace.runtime.SpeculativeQueueManager`, `ScriptOutputPaths`, `io.btrace.core.comm.MessageCommand`); `SpeculativeQueueManager` rerun in round 2 with names fixed by the specification | [runtime-output/](runtime-output/) |
| 15 | Wording of the verifier's error messages and of the usage lines blame credits to Sun (`messages.properties`, keys unchanged) | [messages/](messages/) |
