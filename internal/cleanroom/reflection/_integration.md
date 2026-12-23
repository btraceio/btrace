# Batch 9 integration

How the reply became the committed file, and what was checked.

## Scope

Slice 4e of the `BTraceUtils` split (internal/plans/2026-12-20-btraceutils-split.md) adds the
extension `btrace-reflection` with `ReflectionService` (REFLECTION). The Sun-written logic it
takes over (`git blame -w -M -C -C`; 67 of the 97 lines of the private field helpers in
`BTraceUtils`, `getField` to `translate`, come from the initial Sun revision b9db96ff) is the
field lookup, the getters and `printFields`/`printStaticFields`. All of it sits in one class,
`io.btrace.reflection.ReflectionServiceImpl`, which went through the clean room whole.

Not sent to the clean room, and written directly: the `ReflectionService` interface and the
`FieldRef` handle interface, which are new API with no Sun counterpart.

## Design decisions made before the batch

- Extension service signatures may not use `java.lang.reflect` types. `field` therefore returns
  `FieldRef`, an empty interface in the extension's API; the implementation keeps the `Field`
  behind it. This also leaves the implementation free to reach fields differently later (for
  example through `VarHandle` on JDK 9+) without changing scripts.
- The `field(String className, ...)` overloads are not part of the service: they load a class
  by name, which is `CLASSLOADER` work. A script gets the class from
  `ClassLoaderService.classForName` (or `ClassInfoService.classOf`) and passes it to
  `field(Class, ...)`.
- The static `double` getter is `getDoubleStatic(String, Class)`, in line with the other types;
  `BTraceUtils` named it `getDouble(String, Class)`.

## Rounds

The isolation check ran first, in its own session, and finished before any implementer started.
Two rounds; the first is kept in [round1/](round1/):

1. The reply skipped a class whose fields cannot be listed, as the specification asked, but with
   a bare `catch`, which the `swallow` guardrail refuses without a `// swallow:` marker.
2. The specification asked for that marker on every `catch` that absorbs a failure. This reply
   is the committed file. It also read the fields through one helper per type with a plain
   `catch (Exception e)` instead of round 1's multi-catch; the behaviour the tests check is the
   same.

## From reply to source file

The committed file is the `java` block of `ReflectionServiceImpl.output.md`, with the license
header Spotless added. After the header it is byte-identical to the reply. No code or comment was
edited by hand. `BTraceUtils.java` keeps its own bodies until it is removed.

## Checks

- Spec overlap: [_overlap-check.txt](_overlap-check.txt), run against copies of
  `BTraceUtils.java` and `BTraceRuntime.java` concatenated, from the commit before this batch.
  The 19 shared runs are all method signatures (`int getintstatic string name class clazz` and
  the like), which the interface fixes and which are not expression.
- Isolation: [isolation-check.output.md](isolation-check.output.md) and its `.run.txt`.
- Acceptance tests, written by the spec writer and not shown to the implementer:
  `ReflectionServiceImplTest` (3 tests: private and inherited fields, widening, refusals, and
  printing; the application fixture throws if its `toString` is ever called).
- Live runs: without a grant the probe was refused at load with a message naming
  `grant=REFLECTION`. With `grant=REFLECTION`, on JDK 21 and JDK 8, a probe read a private
  instance field through a `FieldRef`, a field by name, a private static field, the handle's name
  and type, printed the fields, and got `null` for a missing field.
- The live run found a bug in the agent's handler preprocessing (an injected service's local
  slot could overwrite a script local after a branch); it is fixed in its own commit before this
  batch's.

## Differences from the original behaviour

Checked against the bodies in `BTraceUtils.java` at the commit before this batch.

- Scripts hold a `FieldRef` instead of a `java.lang.reflect.Field`.
- Failures throw `IllegalArgumentException`; the original rethrew runtime exceptions as they were
  and wrapped checked ones in a plain `RuntimeException`. A `null` instance or class is refused
  the same way, where the original threw `NullPointerException`.
- `printFields`/`printStaticFields` print `{a=1, b=2}`; the original left a trailing `, ` before
  the closing brace (`{a=1, b=2, }`).
- A field that cannot be made accessible or read prints as `?`, and a class whose fields cannot
  be listed is skipped; the original threw. A JDK value whose `toString()` throws prints as `?`;
  the original printed `null` for a `NullPointerException` and let other exceptions through.
- No `field(String className, ...)` overloads, and `getDouble(String, Class)` is
  `getDoubleStatic`, as described above.
