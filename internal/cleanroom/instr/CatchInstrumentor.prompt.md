Write the Java source file for the class `io.btrace.instr.CatchInstrumentor` described by the specification below.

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
