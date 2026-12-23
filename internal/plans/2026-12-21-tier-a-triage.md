# Tier A triage: proposal per file

Status: done. All six batches approved and carried out (clean-room batches 10–15); the eight
files left afterwards stay as they are, see 2026-12-21-tier-a-floor.md. Census rerun 2026-12-21 on
btraceutils-split at a7c6f832
(`git blame -w -M -C -C`, author-mail `<devnull@localhost>`, non-trivial lines only).

Tier A is now 19 files, 828 lines (was 20 files, 936). `BTraceRuntime` fell to tier B (9 lines)
with the BTraceUtils removal; the dead helpers deleted in d2b0ab35 and a7c6f832 account for the rest.

## Reference point: what blame still credits to Sun after a clean-room rewrite

Files already rewritten clean-room (internal/cleanroom) still show 0–47 lines matched to Sun,
because blame matches identical text that any rewrite keeps: class declarations, `@Override`
lines, API signatures the rewrite had to keep, `case` labels, `return false;`. For example
TypeUtils 47, SocketTracker 42, Location 36. So a file whose Sun lines are only that kind of text,
spread one to four per method, is at that floor and a rewrite would not lower its count much.

## Kinds of file

- **Concentrated**: most Sun lines sit in a few methods with real logic. A clean-room rewrite of
  those methods (or the whole class when it is small) removes them.
- **Spread**: Sun lines are mostly signatures, `@Override`, `case` labels and one-line bodies
  across many methods, with at most one or two methods of real logic. Rewriting the concentrated
  methods leaves the rest at the floor above.
- **Text**: user-facing wording (messages.properties).

## Proposal

| File | Sun | Kind | Where | Proposal |
|---|---:|---|---|---|
| agent `instr/ClassFilter.java` | 41 | Concentrated | `isCandidate` 21, `init` 18, `isSubTypeOf` 8 | Clean-room rewrite of the class (about 230 lines), spec from `@OnMethod` clazz matching rules and tests |
| compiler `Verifier.java` | 39 | Concentrated | processor scaffolding, `finished` 23, `verify` 7 | Clean-room rewrite of the class (about 155 lines) |
| agent `instr/MethodVerifier.java` | 47 | Concentrated | `visitInsn` 17, `visitMethodInsn` 13 | Clean-room rewrite together with PersistedProbeVerifier, from one spec of the bytecode rules |
| agent `instr/PersistedProbeVerifier.java` | 35 | Concentrated | `visitInsn` 17, `visitMethodInsn` 7 | As above |
| agent `instr/Assembler.java` | 38 | Concentrated | `dup*` 26, `box`/`unbox` 10, `defaultValue` 4 | Clean-room rewrite of those eight methods |
| agent `instr/InstrumentUtils.java` | 25 | Concentrated | `arrayDescriptorFor` 20 (the JVM `newarray` type table), `isAssignable` 5 | Clean-room rewrite of the two methods |
| agent `instr/Constants.java` | 32 | Concentrated | descriptor and method-name constants (JVM facts) | Clean-room rewrite of the class from the list of constants callers use |
| compiler `Compiler.java` | 59 | Concentrated | `main` 47 (argument parsing), `usage`, `compile` overloads | Clean-room rewrite of `main` and `usage` from the documented `btracec` options |
| client `client/Main.java` | 75 | Concentrated | `main` 46, `registerSignalHandler` 15, `createCommandListener` 8, static init | Clean-room rewrite of those methods from the documented `btrace` options and behaviour |
| core `comm/MessageCommand.java` | 20 | Concentrated | `print` 4, read/write, accessors | Clean-room rewrite, same batch rules as the comm rewrites (wire format fixed by V1/V2 spec) |
| runtime `BTraceRuntimeImplBase.java` | 48 | Mixed | speculation queue (`accept` 14, ids 8), `resolveFileName` 9, `exitImpl` 6, memory listener 5, fields | Clean-room rewrite of the speculation queue and `resolveFileName`; the rest (fields, `exitImpl` lines) is at the floor |
| `messages.properties` | 40 | Text | the verifier's error messages (`no.loops=...` etc.) | Clean-room rewrite of the wording of the Sun keys, from a spec of each rule, keys unchanged; check tests that assert text |
| compiler `VerifierVisitor.java` | 71 | Spread | `visitClass` 22, `checkLValue` 9, `reportError` 8, `visitMethod` 8, rest 1–6 | Clean-room rewrite of `visitClass`, `checkLValue`, `reportError`; leave the rest |
| client `client/Client.java` | 74 | Spread | `compile` 17, `attach` 9, `connectAndListProbes` 9, `runCommandLoop` 7, rest 1–5 | Clean-room rewrite of the four named methods; leave the rest |
| agent `instr/Instrumentor.java` | 76 | Spread | 52 methods, at most 6 each: `case` labels, hook signatures from the instrumentor API, one-line bodies | Leave; at the floor. Rewriting `matches`/`typeMatches` (10) is optional |
| agent `agent/Main.java` | 34 | Spread | `parseAgentArgs` 11, `mainLocked` 7, `processClasspaths` 6, rest 1–4 | Clean-room rewrite of `parseAgentArgs`; leave the rest |
| agent `instr/OnMethod.java` | 29 | Spread | getters and setters, 1–2 each | Leave; at the floor |
| compiler `Postprocessor.java` | 23 | Spread | `addFields` 10, `getValues` 6, rest 1–2 | Clean-room rewrite of `addFields` and `getValues`; leave the rest |
| agent `instr/MethodInstrumentor.java` | 22 | Spread | `visitInsn` 7, accessors 1–2 | Leave; at the floor |

Alternative for any row: restore the GPLv2+CPE header from git history and list the file in
`gradle/gpl-cpe-files.txt` and `NOTICE`, as was done for the BTraceUtils stub. That is the
brief's default for live Sun code and needs no rewrite; it makes the file GPLv2+CPE.

## Suggested batches, if the rewrites are approved

1. agent verifiers: MethodVerifier, PersistedProbeVerifier (one spec).
2. agent small helpers: ClassFilter, Assembler methods, InstrumentUtils methods, Constants.
3. compiler: Verifier, VerifierVisitor methods, Postprocessor methods, Compiler `main`.
4. CLIs: client Main, client Client methods, agent Main `parseAgentArgs`.
5. runtime and comm: BTraceRuntimeImplBase speculation queue and `resolveFileName`, MessageCommand.
6. messages.properties wording.

Each batch: spec written from behaviour (tests, docs), handed to isolated implementers as recorded
in internal/cleanroom, census rerun after it lands.

## Not claimed

Lines at the floor are still lines blame matches to Sun. Leaving them is a judgment that they are
signatures, labels and idioms a rewrite would reproduce anyway, not a finding that they are clear.
This triage does not resolve the licensing question.
