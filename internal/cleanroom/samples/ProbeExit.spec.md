# ProbeExit

Shows `@OnExit`. Every second, print a greeting and count; at the fifth tick, exit the script with
status 0. The `@OnExit` handler prints a line saying the script is exiting. Comments explain that
exiting ends the BTrace script, not the traced application, and that `@OnExit` is the place for a
final summary or clean-up.

## Names and output text

- Field: `ticks` (`volatile int`).
- Handlers: `tick()` (the timer) and `scriptExiting(int status)` (`@OnExit`).
- Lines printed: `tick <ticks>` (the count after this tick) and
  `script exiting with status <status>`.
