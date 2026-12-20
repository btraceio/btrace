# MethodReturnInstrumentor

## Role

A method visitor base class that lets subclasses generate code immediately before each normal
return instruction of the method being instrumented. Other classes in the agent extend it (one
of them, through further subclasses, is `MethodEntryExitInstrumentor`).

## API

- `public class MethodReturnInstrumentor extends MethodEntryInstrumentor`
- Public constructor with exactly the `MethodInstrumentor` constructor parameters, in the same
  order and types; it passes them all to the superclass constructor.
- `protected void onMethodReturn(int opcode)`: hook; `opcode` is the return instruction about to
  execute.

## Behaviour

- Override `visitInsn(int opcode)`:
  - For the return opcodes `IRETURN`, `LRETURN`, `FRETURN`, `DRETURN`, `ARETURN` and `RETURN`:
    first call `onMethodReturn(opcode)`, then call the superclass `visitInsn(opcode)`.
  - For every other opcode (including `ATHROW`): only the superclass `visitInsn(opcode)`.
  - The hook must be called before the superclass method, not after: the superclass may emit
    code of its own when it sees a return instruction, and that code must follow the hook's.
- Default `onMethodReturn` body: emit, with `asm.println`, a diagnostic message that names the
  method being left, using `getName()` and `getDescriptor()`. The wording is free.

## Acceptance

Existing golden-bytecode tests in `btrace-agent` cover this class through the agent's return
probes (`dynamic/onmethod/*Return*` data, plain and `leveled`) and, through its subclasses,
the error and synchronized probes.
