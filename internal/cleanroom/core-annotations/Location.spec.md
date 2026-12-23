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
