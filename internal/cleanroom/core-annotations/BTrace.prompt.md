Write the Java source file for the type `io.btrace.core.annotations.BTrace` described by the specification below.

# BTrace

## Role

Marks a class as a BTrace script. The compiler and the agent accept a class as a script only when
it carries this annotation.

## Declaration

A public annotation type, runtime retention, target: types (classes). Members, in this order:

| Member | Type | Default | Notes |
|---|---|---|---|
| `name` | `String` | `""` | |
| `description` | `String` | `""` | |
| `unsafe` | `boolean` | `false` | carries `@Deprecated` |
| `trusted` | `boolean` | `false` | |

## Facts for the documentation

- `name`: an optional name for the script. The agent no longer uses it (it once named a JMX bean
  for the script); it is kept so that existing scripts still compile.
- `description`: optional free text that says what the script does. Not used by the agent.
- `trusted`: when `true` the script asks to run without the safety checks that normally restrict
  what a script may do. The compiler then skips those checks. An agent that does not allow trusted
  scripts rejects such a script with an error instead of loading it. In source, only the literal
  values `true` and `false` are understood.
- `unsafe`: the old name of `trusted`, with the same effect. Deprecated; the documentation should
  point to `trusted` with a `{@link}`, as a normal `@deprecated` Javadoc tag on the member.

## Acceptance

`CoreAnnotationsCharacterizationTest.btrace` in `btrace-core`.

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
