# Batch 2 integration

How the replies became the committed files, and what was checked.

## What was rewritten

The declarations of these types are binary API: compiled scripts refer to every member and
constant by name and read the defaults from the class file. The specs therefore fix the
declarations exactly (names, member types, defaults, retention, target, order of enum constants),
and the creative part of the rewrite is the Javadoc, written by the implementer from the facts in
the spec. The facts were taken from the agent, runtime and compiler code and from the golden test
probes, not from the original Javadoc, which in several places no longer matched the code (see
"Differences from the originals").

## Rounds

- Round 1: all eleven types. The replies for `BTrace`, `Location`, `OnError`, `OnEvent`, `OnExit`,
  `OnLowMemory`, `OnMethod`, `OnTimer` and `TLS` put code examples in `<pre>{@code ...}</pre>`
  with lines starting with `@`; the Javadoc tool reads such lines as block tags and
  `:btrace-core:javadoc` failed (21 errors). The `Kind` and `Where` replies had no such example
  and were kept.
- Between rounds, one bullet was added to [_environment.md](_environment.md) (the one about `@`
  in code examples). Nothing else changed; the specs are the same in both rounds.
- Round 2: the nine failing types again, with the amended environment. All nine replies build.

[round1/](round1/) keeps the round-1 prompts and replies of those nine types. Their `.run.txt`
files name the prompt by the path it had when the run was made (this directory); the prompt now
lives in `round1/` and its SHA-256 still matches. The round-1 prompts had been overwritten by the
round-2 ones by mistake and were rebuilt from the unchanged specs and the round-1 environment;
every rebuilt prompt has the SHA-256 recorded in its `.run.txt`.

`Kind.prompt.md` and `Where.prompt.md` are round-1 prompts, so they lack the added bullet.

## From reply to source file

The committed `btrace-core/src/main/java/io/btrace/core/annotations/<Type>.java` is the `java`
block of `<Type>.output.md` (round 2 where there was one), formatted by Spotless, which also added
the license header. No code or comment was edited by hand.

The eleven files were removed from `gradle/gpl-cpe-files.txt` and from the file list in `NOTICE`.

## Checks

- Spec overlap: [_overlap-check.txt](_overlap-check.txt), run against the originals as they are in
  the commit before this batch: no shared run of six words.
- Isolation: [isolation-check.output.md](isolation-check.output.md) and its `.run.txt`.
- `CoreAnnotationsCharacterizationTest` (`btrace-core`), written first and run against the
  originals: all nine tests passed before and pass after. It pins retention, target, members,
  member types, defaults (including the nested `@Location` default of `OnMethod.location()`),
  the absence of other annotations and members, and the order of the `Kind` and `Where`
  constants.
- `:btrace-core:javadoc` builds with no warnings for these files.
- Windows 11, `:btrace-core:test :btrace-compiler:test :btrace-runtime:test :btrace-agent:test
  :btrace-dist:test`: everything passes except the 10 `OnMethodInstrumenterTest` cases that fail
  on Windows before this change too.
- Not run here: integration tests (Linux CI).

## Differences from the originals

The declarations are unchanged. The documentation now says what the code does where the old
Javadoc did not:

- `Kind`: arrays (`ARRAY_GET`, `ARRAY_SET`), lock objects (`SYNC_ENTRY`, `SYNC_EXIT`) and
  exceptions (`CATCH`, `ERROR`, `THROW`) reach the handler through `@TargetInstance`; the old text
  listed them as unannotated parameters. The fallback to an unannotated `Throwable` parameter is
  documented. `@Duration` at `SYNC_EXIT`, which the code binds, is not documented, because I did
  not confirm what it measures there.
- `Location`: an empty `clazz`, `method` or `field` matches nothing (the old text did not say;
  `"/.*/"` matches anything). `clazz` is used by `CALL`, `FIELD_GET`, `FIELD_SET`, `NEW` and
  `NEWARRAY` only, and `type` by `CALL` only.
- `OnMethod`: documents the `+Type` subtype form, `method = "#"`, and that `exactTypeMatch` also
  governs handler parameter checks.
- `BTrace.name`: says the agent no longer uses it (the JMX bean it named is gone).
- `TLS`: the old note said thread-local data "is not accessible" outside `@OnMethod` handlers;
  the new text says what happens (other handlers see their own thread's copy).
- No `@author` tags.

## Observations

- `git blame -w -M -C -C` still matches declaration lines (`String clazz();`,
  `@Retention(RetentionPolicy.RUNTIME)`, enum constant names) to the originals, because the specs
  require them verbatim. The files are listed in [_targets.txt](_targets.txt) so the provenance
  census reports them as rewrites.
