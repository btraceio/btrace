Write the Java source file for the class `io.btrace.instr.MethodReturnInstrumentor` described by the specification below.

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
