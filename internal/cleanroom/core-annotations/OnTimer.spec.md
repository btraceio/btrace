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
