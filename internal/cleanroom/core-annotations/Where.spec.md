# Where

## Role

Tells whether a handler runs just before or just after the place in the code that `@Location`
describes.

## Declaration

A public enum with exactly two constants, in this order: `AFTER`, `BEFORE`. No other members.

## Facts for the documentation

- `BEFORE`: the handler runs before the instruction of interest executes (before the call, the
  field access, the allocation and so on). It is the default of `Location.where()`.
- `AFTER`: the handler runs once that instruction has completed, so the result is available to
  the handler through `@Return` where the kind supports it, and the elapsed time through
  `@Duration` where the kind supports it.

## Acceptance

`CoreAnnotationsCharacterizationTest.whereConstantsInOrder` in `btrace-core`.
