# Batch 1 integration

How the replies became the committed files, and what was checked.

## From reply to source file

For each class, the committed `btrace-agent/src/main/java/io/btrace/instr/<Class>.java` is the
`java` code block of `<Class>.output.md` with these changes only:

- Spotless (`./gradlew :btrace-agent:spotlessApply`) added the project's Apache license header
  from `license.header` and applied google-java-format.
- No code was edited by hand.

The seven files were removed from `gradle/gpl-cpe-files.txt` and from the file list in `NOTICE`.

## Checks

- Spec overlap before sending: [_overlap-check.txt](_overlap-check.txt). Every shared run of six
  words is an API declaration the rewrite has to keep (class declarations, the
  `MethodInstrumentor` constructor, ASM visitor signatures, two helper signatures).
- Isolation before sending: [isolation-check.output.md](isolation-check.output.md) and its
  `.run.txt`.
- Tests, Windows 11, JDK used by the Gradle build, `./gradlew :btrace-agent:test`: 1141 tests,
  122 skipped, 10 failed. The 10 failures are the `OnMethodInstrumenterTest` cases that fail on
  Windows before this change too (path separators in `issues\...` and two `onmethod` cases);
  the set is identical. All golden-bytecode cases for array access, catch, type checks, returns,
  errors and synchronization pass, and so do the ten tests of `TypeUtilsCharacterizationTest`,
  which were written against the original classes and passed on them first.
- Not run here: integration tests and the JDK 24 class-file API backend tests (skipped on this
  machine). Linux CI covers both.

## Differences from the originals

Behaviour that the specs left open and the implementers chose differently, as visible from the
replies:

- `TypeUtils.declarationToDescriptor` throws `IllegalArgumentException` when the first `)` comes
  before the first `(`; the original failed with a `StringIndexOutOfBoundsException`.
- `TypeUtils` exception messages are worded differently; they still name the method and give
  the opcode as `0x` and two upper-case hex digits.
- `Location.toString()` format: free per spec.
- Default hook messages (used only when a subclass does not override the hook, which no agent
  code does): free per spec.

## Observations

- Some default hook messages in the replies are word for word the same as the originals'
  (for example the `MethodReturnInstrumentor` default naming the method being left, and the four
  `SynchronizedInstrumentor` defaults). They are short functional strings. Whether the
  implementer arrived at them independently or recalled the public BTrace sources cannot be
  told from the output; see "Limits" in the [README](../README.md).
- `git blame -w -M -C -C` attributes some lines of the rewrites to A. Sundararajan, because it
  matches identical text, not origin: the class declarations and API signatures the specs
  require, `case IALOAD:`-style labels, `return Type.INT_TYPE;` and the like. A line-based
  census cannot tell these files from the originals, so the provenance report lists the files
  in [_targets.txt](_targets.txt) as clean-room rewrites instead of counting their matches.
- For the five hook classes the spec fixes the control flow (which hook, before or after which
  superclass call), so the rewrites follow the same structure as the originals by necessity.
