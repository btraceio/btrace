Write the Java source file for the type `io.btrace.core.annotations.Location` described by the specification below.

# Location

## Role

Inside `@OnMethod`, says where in the probed method the handler is called: which kind of
instruction or event (see `Kind`), whether before or after it (see `Where`), and, for some kinds,
which class, method, field, type or line the instruction must involve.

## Declaration

A public annotation type, runtime retention, target: methods (in practice it is only used as the
value of `OnMethod.location()`). Members, in this order:

| Member | Type | Default |
|---|---|---|
| `value` | `Kind` | `Kind.ENTRY` |
| `where` | `Where` | `Where.BEFORE` |
| `clazz` | `String` | `""` |
| `method` | `String` | `""` |
| `field` | `String` | `""` |
| `type` | `String` | `""` |
| `line` | `int` | `0` |

## Facts for the documentation

- `value`: the kind of place; default: entry into the probed method.
- `where`: before or after that place; default: before.
- `clazz`, `method` and `field` are compared with a name in the probed method's code. Each is
  either an exact name or a regular expression between slashes (`/java\\.io\\..*/`). An empty
  value matches nothing, so a location of a kind that uses one of them must set it; `"/.*/"`
  matches anything.
- `clazz` is used by `CALL` (the class declaring the called method), `FIELD_GET` and `FIELD_SET`
  (the class declaring the field), `NEW` (the class of the created object) and `NEWARRAY` (the
  element type of the created array, such as `int` or `java.lang.String`). Names are fully
  qualified, with dots.
- `method` is used by `CALL`: the name of the called method.
- `field` is used by `FIELD_GET` and `FIELD_SET`: the name of the accessed field.
- `type` is used by `CALL`: the signature of the called method, written as in Java source without
  the method and parameter names, such as `"int (java.lang.String, long)"`. Empty matches any
  signature. Whether subtypes match is decided by `OnMethod.exactTypeMatch()`.
- `line`: for `LINE`, the source line number, or `-1` for all lines. The line has to belong to a
  method that the surrounding `@OnMethod` selects; other methods are not looked at.

## Acceptance

`CoreAnnotationsCharacterizationTest.location` and `onMethodNestedDefaults` in `btrace-core`.

## Environment (common to batch 2)

- Language level: Java 8.
- Package: `io.btrace.core.annotations`. Write no license header and no `@author` tag; the build
  adds the header. Formatting is applied by google-java-format afterwards.
- These types are the public API that BTrace scripts are compiled against. Scripts already
  compiled refer to every type, member and constant by name and read the defaults from the class
  file, so the declarations given in each specification are exact: same names, same member types,
  same defaults, same retention and target, same order of enum constants. Add no other members,
  annotations, interfaces, fields or methods.
- Every type and every member gets a Javadoc comment written for script authors. The comments
  are the only part of these files that is free; write them from the facts in the specification.
  Plain HTML and `{@code}`, `{@link}`, `{@linkplain}` tags are fine; the Javadoc tool must accept
  them (no self-closing tags, headings must not skip levels within a comment).
- In code examples inside Javadoc, the Javadoc tool reads a line that starts with `@` as a block
  tag even inside `<pre>{@code ...}</pre>`, and fails. Write such an `@` as `&#64;` in a plain
  `<pre>` block without `{@code}` (escape `<`, `>` and `&` there as `&lt;`, `&gt;`, `&amp;`), or
  leave the example out.
- Other types that exist and may be linked from Javadoc:
  - in `io.btrace.core.annotations`: the parameter annotations `Self`, `ProbeClassName`,
    `ProbeMethodName`, `Return`, `Duration`, `TargetInstance`, `TargetMethodOrField`; the
    annotation `Level` (an instrumentation-level expression); and the types described in this
    batch (`BTrace`, `Kind`, `Location`, `OnError`, `OnEvent`, `OnExit`, `OnLowMemory`,
    `OnMethod`, `OnTimer`, `TLS`, `Where`).
  - `io.btrace.core.types.AnyType`: a placeholder type a handler parameter can use to accept a
    value of any type.

## Terms

- A *script* is a Java class annotated `@BTrace`. Its static methods annotated with one of the
  `On...` annotations are *handlers*. The BTrace agent loads the script into a running JVM and
  calls the handlers when the described event happens.
- The *probed method* is a method of the application that `@OnMethod` selects. The handler code
  is inserted into it at the place `@Location` describes.
- *Unannotated parameters* of a handler are the parameters that carry none of the parameter
  annotations listed above.
