# OnError

## Role

Marks a handler that BTrace calls when another handler of the same script throws.

## Declaration

A public annotation type, runtime retention, target: methods. No members.

## Facts for the documentation

- The handler must take exactly one parameter, of type `java.lang.Throwable`; it receives the
  exception thrown by the failing handler. The compiler rejects other signatures.
- When a script has no such handler, the exception is reported to the BTrace client instead.

## Acceptance

`CoreAnnotationsCharacterizationTest.markerHandlers` in `btrace-core`.
