Write the Java source file for the class `io.btrace.instr.SynchronizedInstrumentor` described by the specification below.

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
