Write the Java source file for the class `io.btrace.instr.Location` described by the specification below.

# Location

## Role

A mutable value holder for the attributes of a probe's `@Location` annotation. The agent reads
the annotation's attributes from the probe class file and stores them here, because the
annotation itself is not available through reflection at that point. Code elsewhere creates
instances with the no-argument constructor and fills them through the setters.

## API

`public class Location` with a public no-argument constructor and seven read/write properties,
each with a public getter and a public setter (`void`, one parameter of the property's type):

| Property | Getter | Setter | Type | Initial value |
|---|---|---|---|---|
| class | `getClazz` | `setClazz` | `String` | `""` |
| method | `getMethod` | `setMethod` | `String` | `""` |
| type | `getType` | `setType` | `String` | `""` |
| field | `getField` | `setField` | `String` | `""` |
| line | `getLine` | `setLine` | `int` | `0` |
| kind | `getValue` | `setValue` | `io.btrace.core.annotations.Kind` | `Kind.ENTRY` |
| where | `getWhere` | `setWhere` | `io.btrace.core.annotations.Where` | `Where.BEFORE` |

## Behaviour

- Getters return the last value set, or the initial value. Setters store the value as given,
  with no validation and no copying.
- `toString()` returns a single-line, human-readable text that contains the value of each of the
  seven properties. Nothing parses it; the format is free.
- No `equals`/`hashCode` override.

## Acceptance

`TypeUtilsCharacterizationTest.locationDefaultsAndProperties` in `btrace-agent`, and every agent
test that compiles and instruments a probe with `@Location`.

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
