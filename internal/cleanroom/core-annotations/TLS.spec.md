# TLS

## Role

Marks a static field of a script as thread-local.

## Declaration

A public annotation type, runtime retention, target: fields. No members.

## Facts for the documentation

- The agent turns each such field into a `ThreadLocal`. Every read and write in the script goes to
  the value of the current thread, so each application thread sees its own copy; the field's
  initializer gives each thread's starting value.
- Typical use: keep a value from one probe point to another one on the same thread, such as a
  start time stored at method entry and read at method return.
- Handlers that run on BTrace's own threads (timer, event, exit, error and low-memory handlers)
  see the copy of that BTrace thread, never the values stored by application threads. Thread-local
  data is therefore only useful in `@OnMethod` handlers.

## Acceptance

`CoreAnnotationsCharacterizationTest.markerHandlers` in `btrace-core`.
