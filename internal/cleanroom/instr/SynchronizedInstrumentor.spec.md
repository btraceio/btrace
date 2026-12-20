# SynchronizedInstrumentor

## Role

A method visitor base class that lets subclasses generate code around monitor acquisition and
release in the method being instrumented: both explicit monitor instructions (synchronized
blocks) and the implicit monitor of a `synchronized` method.

## API

- `public class SynchronizedInstrumentor extends MethodEntryExitInstrumentor`
- Public constructor with exactly the `MethodInstrumentor` constructor parameters, in the same
  order and types. It passes them all to the superclass constructor and then sets the two
  fields below from the `access` flags.
- `protected final boolean isStatic`: whether `access` has `ACC_STATIC`. (Subclasses read this
  field by this name.)
- `protected final boolean isSyncMethod`: whether `access` has `ACC_SYNCHRONIZED`. (Subclasses
  read this field by this name.)
- Hooks, each `protected void` with no parameters: `onBeforeSyncEntry()`, `onAfterSyncEntry()`,
  `onBeforeSyncExit()`, `onAfterSyncExit()`.

## Behaviour

- Explicit monitors. Override `visitInsn(int opcode)`:
  - `MONITORENTER`: call `onBeforeSyncEntry()`, then the superclass `visitInsn(opcode)`, then
    `onAfterSyncEntry()`.
  - `MONITOREXIT`: call `onBeforeSyncExit()`, then the superclass `visitInsn(opcode)`, then
    `onAfterSyncExit()`.
  - Any other opcode: only the superclass `visitInsn(opcode)`.
- The implicit monitor of a synchronized method. The superclass reports method entry, normal
  returns and exceptional exit through the hooks described in the environment section; override
  them as follows:
  - `onMethodEntry()`: if `isSyncMethod`, call `onAfterSyncEntry()`; otherwise do nothing.
  - `onMethodReturn(int opcode)`: call `onErrorReturn()`, so that a normal return is handled
    exactly like an exceptional exit. Call it as an ordinary virtual call: a subclass that
    overrides `onErrorReturn()` must see it called here too.
  - `onErrorReturn()`: if `isSyncMethod`, call `onBeforeSyncExit()`; otherwise do nothing.
- Default bodies of the four hooks: each emits, with `asm.println`, a diagnostic message that
  says which of the four points was reached. The wording is free.

## Acceptance

Existing golden-bytecode tests in `btrace-agent` cover this class through the agent's
synchronization probes (`dynamic/onmethod/Sync*` data, plain and `leveled`).
