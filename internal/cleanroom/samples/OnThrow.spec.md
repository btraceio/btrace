# OnThrow

Prints the stack trace of every `java.lang.Throwable` as it is created, which reveals exceptions
the application catches and ignores.

- Handlers on entry to each `Throwable` constructor: no arguments, `(String)`,
  `(String, Throwable)`, `(Throwable)`. Each stores the new instance (`@Self`) in a `@TLS` field
  (a per-thread field: different threads create exceptions at the same time).
- One handler at the return of any `Throwable` constructor: if the field is set, print that
  throwable's stack trace, then a separator line, then clear the field.

The class comment notes the assumption that exceptions are thrown right after they are created.

## Names and output text

- `@TLS` field: `newThrowable` (`Throwable`).
- Injected field: `stacks` (`StackService`).
- Entry handlers: `created(@Self Throwable t)`, `createdWithMessage(@Self Throwable t, String
  message)`, `createdWithMessageAndCause(@Self Throwable t, String message, Throwable reason)`,
  `createdWithCause(@Self Throwable t, Throwable reason)`.
- Return handler: `constructed()`.
- The separator is a line of 40 `-` characters.
