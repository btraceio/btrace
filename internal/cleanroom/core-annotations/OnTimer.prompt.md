Write the Java source file for the type `io.btrace.core.annotations.OnTimer` described by the specification below.

# OnTimer

## Role

Marks a handler that runs periodically, for example to print aggregated data.

## Declaration

A public annotation type, runtime retention, target: methods. Members, in this order:

| Member | Type | Default |
|---|---|---|
| `value` | `long` | `1000L` |
| `from` | `String` | `""` |

## Facts for the documentation

- `value` is the period in milliseconds. The first call happens one period after the script
  starts, then once every period.
- `from`, available since BTrace 1.3.11 (document with `@since 1.3.11`), names a script argument
  that supplies the period instead, written as a reference such as `"${period}"`. The argument's
  value is read as a number of milliseconds; when it is missing or not a number, `value` is used.
- The handler takes no parameters. All timer handlers of a script share one background thread, so
  a slow handler delays the others.

## Acceptance

`CoreAnnotationsCharacterizationTest.valuedHandlers` in `btrace-core`.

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
