# CatchInstrumentor

## Role

A method visitor base class that lets subclasses generate code at the start of each exception
handler that catches a specific exception type, in the method being instrumented.

## API

- `public class CatchInstrumentor extends MethodInstrumentor`
- Public constructor with exactly the `MethodInstrumentor` constructor parameters, in the same
  order and types; it passes them all to the superclass constructor.
- `protected void onCatch(String type)`: hook; `type` is the internal name (slash-separated, as in
  the class file) of the caught exception class.

## Behaviour

- Override `visitTryCatchBlock(Label start, Label end, Label handler, String type)`:
  - If `type` is not null, remember that `handler` is the entry point of a handler for `type`. If
    the same handler label is registered more than once, the type from the latest registration
    is the one remembered.
  - A null `type` (a handler for any exception, as used for `finally`) is not remembered.
  - In every case, pass the call on unchanged to the superclass `visitTryCatchBlock`.
- Override `visitLabel(Label label)`:
  - First pass the label on with the superclass `visitLabel(label)`.
  - Then, if `label` was remembered as a handler entry point for some type `T`: call
    `insertFrameReplaceStack(label, <ASM object Type for the internal name T>)`, then call
    `onCatch(T)`.
  - Labels that are not remembered handler entry points get no further treatment.
- Default `onCatch` body: emit, with `asm.println`, a diagnostic message that names the caught
  type. The wording is free.

## Acceptance

Existing golden-bytecode tests in `btrace-agent` cover this class through the agent's catch
probes (`dynamic/onmethod/Catch`, `CatchBareThrowable` and the `leveled` variants).
