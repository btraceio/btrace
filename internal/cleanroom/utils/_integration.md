# Batch 8 integration

How the replies became the committed files, and what was checked.

## Scope

Slice 4d of the `BTraceUtils` split (internal/plans/2026-12-20-btraceutils-split.md) moves the
remaining script utilities into services of the `btrace-utils` extension: `TextService`,
`NumbersService`, `CollectionsService`, `SpeculationService`, `ClassInfoService`, `StackService`
and `RuntimeInfoService`. Of the methods they take over, the ones whose logic is Sun-written
(`git blame -w -M -C -C` over `BTraceUtils.java` and `BTraceRuntime.java`) went through the clean
room, each as the whole implementation class that holds them:

- `CollectionsServiceImpl`: the guard that admits only BTrace's own or JDK collections (the
  `BTraceMap`/bootstrap-loader test in `BTraceRuntime`, 36 of 227 blamed lines of the collections
  block from the initial Sun revision b9db96ff), `contains` with its equality rule, `get`,
  `deref`, the atomics (93 of 201 lines from b9db96ff) and `printMap`;
- `StackServiceImpl`: `jstack`/`jstackStr` for the current thread and for throwables;
- `ClassInfoServiceImpl`: `hash`, which in the original sits next to the class metadata methods;
- `RuntimeInfoServiceImpl`: `getpid` and the management-bean numbers.

Not sent to the clean room, and written directly:

- `TextServiceImpl`, `NumbersServiceImpl`: one JDK call per method (`compareTo`,
  `Pattern.compile`, `Integer.valueOf`, `Math.log10` and the like). `append` and `length` also
  refuse application `Appendable`s, which the original did not.
- `SpeculationServiceImpl`: delegation to the new runtime hooks.
- The seven service interfaces, the `ExtensionContext` hooks `processId()`, `speculation()`,
  `speculate(int)`, `commitSpeculation(int)` and `discardSpeculation(int)`, and the runtime's
  per-JDK `processId()` (`ProcessHandle` on JDK 9+, the runtime bean's name on JDK 8 only, so no
  management bean is touched for the pid on current JDKs). These are new code with no Sun
  counterpart.

## Rounds

The isolation check ran first, in its own session, and finished before any implementer started.
The four implementers then ran in parallel, each in a separate session with the setup in the
README.

`RuntimeInfoServiceImpl` took three rounds; the earlier ones are kept in [round1/](round1/) and
[round2/](round2/):

1. The reply wrote `com.sun.management.OperatingSystemMXBean` fully qualified, which the `fqn`
   guardrail refuses without a `// fqn:` marker. The specification was not wrong, only silent
   on names.
2. The specification asked for the marker on each such line. The reply did so, but
   google-java-format wrapped those lines and moved the markers off them, so the guardrail still
   refused the file.
3. The specification asked for no fully qualified name at all: import the `com.sun.management`
   type and never name the `java.lang.management` one. This reply is the committed file.

## From reply to source file

Each committed file is the `java` block of `<Class>.output.md`, with the license header Spotless
added. For `StackServiceImpl`, `ClassInfoServiceImpl` and `RuntimeInfoServiceImpl` the files are
byte-identical to the replies after the header. In `CollectionsServiceImpl` Spotless also
re-wrapped the two lines of the class Javadoc; the words are unchanged. No code or comment was
edited by hand. `BTraceRuntime.java` and `BTraceUtils.java` keep their own bodies until they are
removed.

## Checks

- Spec overlap: [_overlap-check.txt](_overlap-check.txt), run against copies of `BTraceUtils.java`
  and `BTraceRuntime.java` concatenated, from the commit before this batch. The first run found
  four runs in the `RuntimeInfoService` Javadoc, phrases taken from the original Javadoc; they
  were reworded in the interface and the specification before any implementer ran. In the final
  run, the only shared runs are in `CollectionsServiceImpl`: import lines and method signatures
  (`void putall map k v src`, `void printnumbermap string name map string` and the like), which
  the interface fixes and which are not expression.
- Isolation: [isolation-check.output.md](isolation-check.output.md) and its `.run.txt`.
- Acceptance tests, written by the spec writer and not shown to the implementers:
  `CollectionsServiceImplTest` (6), `StackServiceImplTest` (4), `ClassInfoServiceImplTest` (2),
  `RuntimeInfoServiceImplTest` (2), and `SmallServicesTest` (3) for the directly written classes.
  The application-class fixtures throw if their `get`, `equals`, `hashCode` or `append` is ever
  called.
- Live runs with no permission granted, on JDK 21 and JDK 8: a probe in the target called
  `getpid()` (it matched the process id on both), `printMap` of a map from `newHashMap()`,
  `jstack(2)` (the first frame was the traced method), and a discarded then a committed
  speculation (only the committed line reached the client).

## Differences from the original behaviour

Checked against the bodies in `BTraceUtils.java` and `BTraceRuntime.java` at the commit before
this batch.

- `getpid()` asks the runtime for the process id; the original parsed the first script argument,
  `$(0)`, and returned -1 if that was not a number.
- `jstack(int)` finds the traced method by skipping BTrace and JDK-internal frames; the original
  skipped a fixed number of frames.
- Nulls: `contains` with a `null` element or a `null` array, `hash(null)`, `printMap(null)` and
  the class metadata methods with a `null` class threw `NullPointerException` in the original.
  Now `contains` handles them, `hash(null)` is 0, `printMap(null)` prints `null`, and the
  metadata methods throw `IllegalArgumentException`.
- `printMap` puts a `null` key or value into the printed map as `null`, where the original used
  the string `"null"`; an application enum key or value prints as its identity string, where the
  original printed its `name()`.
- `TextService.append` and `length` refuse application `Appendable`s; the original called them.
