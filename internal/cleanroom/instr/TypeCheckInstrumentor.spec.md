# TypeCheckInstrumentor

## Role

A method visitor base class that lets subclasses generate code immediately before and after
each type check instruction (`instanceof` and checked casts) in the method being instrumented.

## API

- `public class TypeCheckInstrumentor extends MethodInstrumentor`
- Public constructor with exactly the `MethodInstrumentor` constructor parameters, in the same
  order and types; it passes them all to the superclass constructor.
- Hooks, each `protected void`, taking the opcode and the instruction's type operand (an internal
  name or array descriptor, as ASM passes it): `onBeforeTypeCheck(int opcode, String desc)` and
  `onAfterTypeCheck(int opcode, String desc)`.

## Behaviour

- Override `visitTypeInsn(int opcode, String desc)`:
  - For `CHECKCAST` and `INSTANCEOF`: call `onBeforeTypeCheck(opcode, desc)`, then the superclass
    `visitTypeInsn(opcode, desc)`, then `onAfterTypeCheck(opcode, desc)`.
  - For any other opcode (`NEW`, `ANEWARRAY`): only the superclass `visitTypeInsn(opcode, desc)`.
- Default hook bodies: each emits, with `asm.println`, a diagnostic message that names the type
  operand and says whether it is before or after the check. The wording is free.

## Acceptance

Existing golden-bytecode tests in `btrace-agent` cover this class through the agent's type
check probes (`dynamic/onmethod/Checkcast*` and `Instanceof*` data, plain and `leveled`).
