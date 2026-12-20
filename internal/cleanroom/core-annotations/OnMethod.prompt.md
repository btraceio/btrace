Write the Java source file for the type `io.btrace.core.annotations.OnMethod` described by the specification below.

# OnMethod

## Role

Marks a handler that the agent inserts into methods of the application: it selects classes and
methods, and, through `location`, the place in those methods where the handler is called.

## Declaration

A public annotation type, runtime retention, target: methods. Members, in this order:

| Member | Type | Default |
|---|---|---|
| `clazz` | `String` | none (required) |
| `method` | `String` | `""` |
| `exactTypeMatch` | `boolean` | `false` |
| `type` | `String` | `""` |
| `location` | `Location` | `@Location` (all of its defaults) |
| `enableAt` | `Level` | `@Level` (all of its defaults) |

## Facts for the documentation

- `clazz` selects the classes to instrument, in one of these forms:
  - a fully qualified class name, such as `java.util.ArrayList`;
  - a regular expression between slashes, such as `/java\\.util\\..*Map/`, matched against the
    fully qualified name;
  - `@` followed by an annotation's fully qualified name: every class carrying that annotation
    (the annotation part may itself be a `/regex/`);
  - `+` followed by a fully qualified class or interface name: that type itself and every class
    that extends or implements it, directly or indirectly.
- `method` selects methods of those classes by name, or by a `/regex/`, or with `@` by a method
  annotation. Empty selects every method. The single character `#` selects the method whose name
  is the same as the handler's. Constructors are named `<init>`, static initializers `<clinit>`.
- `type` restricts the selection to methods with this signature, written like a Java method
  declaration without the method name, the parameter names and the throws clause: the method
  `public String find(int id, String name)` is selected by `"java.lang.String (int,
  java.lang.String)"`. Empty means any signature.
- `exactTypeMatch` governs every type comparison the agent makes for this handler: the types
  written in `type` (and in `Location.type`) against the method's actual signature, and the
  handler's parameter types against the values they are to receive. When `false` (the default) a
  type also accepts its subtypes; when `true` only identical types match.
- `location` gives the place within the method (default: method entry); see `Location` and
  `Kind`.
- `enableAt` (`@since 1.3.4`) ties the handler to the instrumentation level: the handler only runs
  while the current level satisfies the `Level` expression, for example `@Level(">1")`. The
  default is satisfied at any level. Handlers that work together (such as an entry handler and a
  return handler that share data) should use compatible levels.
- The handler's parameters receive the values the location's kind provides; which ones is
  described on each `Kind` constant.

## Acceptance

`CoreAnnotationsCharacterizationTest.onMethod` and `onMethodNestedDefaults` in `btrace-core`.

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
