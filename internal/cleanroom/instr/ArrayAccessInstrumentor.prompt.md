Write the Java source file for the class `io.btrace.instr.ArrayAccessInstrumentor` described by the specification below.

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

## Environment (common to batch 1)

- Language level: Java 8. No `var`, no switch expressions, no records, no text blocks.
- Package: `io.btrace.instr`. Write no license header and no `@author` tag; the build adds the
  header.
- Bytecode library: ASM (`org.objectweb.asm`): `MethodVisitor`, `Label`, `Type`, `Opcodes`.
  `Opcodes` constants may be imported statically.
- Existing classes in the same package that the new code may use. Only the members listed here
  exist for the purpose of this task:
  - `class MethodInstrumentor extends BTraceMethodVisitor` (which extends ASM `MethodVisitor`).
    - Constructor: `MethodInstrumentor(ClassLoader cl, MethodVisitor mv, MethodInstrumentorHelper
      mHelper, String parentClz, String superClz, int access, String name, String desc)`.
    - `protected final Assembler asm;` code emitter. `asm.println(String)` emits bytecode that
      prints the given text when the instrumented method runs; it returns the `Assembler`.
    - `public final String getName()`: the instrumented method's name.
    - `public final String getDescriptor()`: the instrumented method's JVM descriptor.
    - `public void insertFrameReplaceStack(Label label, Type... stack)`: records that at `label`
      the operand stack holds exactly the given types (used at exception handler entry points).
    - `public void visitInsn(int opcode)` and `public void visitTypeInsn(int opcode, String type)`,
      `public void visitLabel(Label label)`, `public void visitTryCatchBlock(Label start, Label end,
      Label handler, String type)`: the ASM visitor methods; calling the superclass version passes
      the instruction on to the next visitor in the chain.
  - `class MethodEntryInstrumentor extends MethodInstrumentor`, same constructor parameters. It
    calls `protected void onMethodEntry()` once, at the start of the instrumented method's code.
  - `class MethodEntryExitInstrumentor`, same constructor parameters, indirectly a subclass of the
    `MethodReturnInstrumentor` described in this batch. Before every normal return instruction it
    calls `protected void onMethodReturn(int opcode)`. It wraps the method body in a handler for any
    `Throwable` and, in that handler, before rethrowing, calls `protected void onErrorReturn()`. It
    also calls `onMethodEntry()` as above.
  - `final class Constants` with `public static final Type` fields `OBJECT_TYPE`
    (`java.lang.Object`), `ANYTYPE_TYPE` (`io.btrace.core.types.AnyType`) and `VOIDREF_TYPE`
    (`java.lang.Void`).
  - `class InstrumentationException extends RuntimeException` with a constructor taking a
    `String` message.
- Enums from `io.btrace.core.annotations`: `Kind` (has a constant `ENTRY`) and `Where` (has a
  constant `BEFORE`).
