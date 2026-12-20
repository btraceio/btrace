# ArrayAccessInstrumentor

## Role

A method visitor base class that lets subclasses run code generation immediately before and
immediately after each array element read and each array element write in the method being
instrumented. Subclasses are anonymous classes elsewhere in the agent that override the hooks.

## API

- `public class ArrayAccessInstrumentor extends MethodInstrumentor`
- Public constructor with exactly the `MethodInstrumentor` constructor parameters, in the same
  order and types; it passes them all to the superclass constructor and does nothing else.
- Hooks, each `protected void`, taking the instruction's opcode as an `int`, with empty bodies:
  `onBeforeArrayLoad(int)`, `onAfterArrayLoad(int)`, `onBeforeArrayStore(int)`,
  `onAfterArrayStore(int)`.
- `protected final boolean locationTypeMismatch(Location location, Type arrayType, Type elementType)`.

## Behaviour

- Override `visitInsn(int opcode)`:
  - The array element read opcodes are `IALOAD`, `LALOAD`, `FALOAD`, `DALOAD`, `AALOAD`, `BALOAD`,
    `CALOAD`, `SALOAD`. For one of these: call `onBeforeArrayLoad(opcode)`, then pass the
    instruction on by calling the superclass `visitInsn(opcode)`, then call
    `onAfterArrayLoad(opcode)`.
  - The array element write opcodes are `IASTORE`, `LASTORE`, `FASTORE`, `DASTORE`, `AASTORE`,
    `BASTORE`, `CASTORE`, `SASTORE`. For one of these: `onBeforeArrayStore(opcode)`, the superclass
    `visitInsn(opcode)`, then `onAfterArrayStore(opcode)`.
  - Any other opcode: only the superclass `visitInsn(opcode)`.
- `locationTypeMismatch` decides whether a probe location's type filter excludes an access. Let
  `t` be `location.getType()` (a `String`, never null). Return `false` if `t` is empty. Otherwise return
  `true` when `t` equals neither `arrayType.getClassName()` nor `elementType.getClassName()`, and
  `false` when it equals either.

## Acceptance

Existing golden-bytecode tests in `btrace-agent` cover this class through the agent's array
access probes (`dynamic/onmethod/ArrayGet*` and `ArraySet*` data, plain and `leveled`).
