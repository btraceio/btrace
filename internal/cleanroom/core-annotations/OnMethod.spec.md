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
