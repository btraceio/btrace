# OnExit

## Role

Marks a handler that BTrace calls once when the script is being shut down because one of its
handlers called the built-in `exit(int)` function.

## Declaration

A public annotation type, runtime retention, target: methods. No members.

## Facts for the documentation

- The handler must take exactly one parameter, of type `int`; it receives the exit code that was
  passed to `exit(int)`. The compiler rejects other signatures.
- By the time it runs, timers of the script are already cancelled. An exception thrown by the
  handler is ignored.

## Acceptance

`CoreAnnotationsCharacterizationTest.markerHandlers` in `btrace-core`.
