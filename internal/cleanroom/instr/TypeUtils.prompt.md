Write the Java source file for the class `io.btrace.instr.TypeUtils` described by the specification below.

# TypeUtils

## Role

Static helpers for JVM type descriptors and ASM `Type` objects, used across the agent's
instrumentation code: type predicates, the types behind array opcodes, and conversions between
Java-style declarations and JVM descriptors.

## API

`public final class TypeUtils` that cannot be instantiated (private constructor), with these
`public static` methods. Further members may be added if useful, but must be private.

| Method | Returns |
|---|---|
| `isPrimitive(String typeDesc)` | `boolean` |
| `isPrimitive(Type t)` | `boolean` |
| `isAnyType(Type t)` | `boolean` |
| `isAnyTypeArray(Type t)` | `boolean` |
| `isObject(Type t)` | `boolean` |
| `isVoid(Type t)` | `boolean` |
| `getArrayType(int arrayOpcode)` | `Type` |
| `getElementType(int arrayOpcode)` | `Type` |
| `declarationToDescriptor(String decl)` | `String` |
| `descriptorToSimplified(String desc, String owner, String name)` | `String` |
| `getJavaType(String desc)` | `String` |

## Behaviour

Terms: the *primitive keywords* and their descriptor letters are `boolean` Z, `byte` B, `char` C,
`short` S, `int` I, `long` J, `float` F, `double` D, and also `void` V.

### Predicates

- `isPrimitive(String)`: `true` exactly when the string is one character long and that
  character is one of `Z B C S I J F D`. `V` is not primitive. Any other string, including the
  empty string, is not.
- `isPrimitive(Type)`: `true` exactly when the type's sort is one of the eight primitive sorts
  (boolean, byte, char, short, int, long, float, double). Void, objects and arrays are not.
- `isAnyType(Type)`: the type equals `Constants.ANYTYPE_TYPE`.
- `isAnyTypeArray(Type)`: the type is the one-dimensional array whose element type is
  `io.btrace.core.types.AnyType` (descriptor `[Lio/btrace/core/types/AnyType;`).
- `isObject(Type)`: the type equals `Constants.OBJECT_TYPE` (`java.lang.Object`, not an array).
- `isVoid(Type)`: the type is the primitive void type, or equals `Constants.VOIDREF_TYPE`
  (`java.lang.Void`).

### Array opcodes

Each array load or store opcode has an array type and an element type:

| Opcodes | Array type | Element type |
|---|---|---|
| `IALOAD`, `IASTORE` | `int[]` | `int` |
| `LALOAD`, `LASTORE` | `long[]` | `long` |
| `FALOAD`, `FASTORE` | `float[]` | `float` |
| `DALOAD`, `DASTORE` | `double[]` | `double` |
| `AALOAD`, `AASTORE` | `java.lang.Object[]` | `java.lang.Object` |
| `BALOAD`, `BASTORE` | `byte[]` | `byte` |
| `CALOAD`, `CASTORE` | `char[]` | `char` |
| `SALOAD`, `SASTORE` | `short[]` | `short` |

`getArrayType` returns the ASM `Type` of the array type, `getElementType` that of the element
type. For any other opcode both throw `InstrumentationException`; the message names the method
that rejected it and gives the opcode in hexadecimal as `0x` followed by two upper-case digits
(for example `0x60`).

### `declarationToDescriptor(String decl)`

Converts a method declaration written as `<return type> (<parameter types>)` into a JVM method
descriptor. Examples: `void ()` gives `()V`; `int (int, long)` gives `(IJ)I`;
`java.lang.String (java.lang.Object[], int[][])` gives `([Ljava/lang/Object;[[I)Ljava/lang/String;`.

- Find the first `(` and the first `)` in `decl`. If either is missing, throw
  `IllegalArgumentException`.
- The parameter list is the text between them. Split it at commas. Pieces that are completely
  empty (two commas in a row, or an empty list) are skipped. Every other piece is trimmed of
  surrounding whitespace; if a piece is then empty (it was only whitespace), throw
  `IllegalArgumentException`. Each remaining piece is a type, converted as below, in order.
- The return type is the text before the `(`, trimmed. If it is empty, throw
  `IllegalArgumentException`.
- Text after the `)` is ignored.
- Converting one type name:
  - If the whole name is a primitive keyword (including `void`), use its letter.
  - Otherwise count the occurrences of the two-character sequence `[]` in the name; call the
    count `n`. Remove the last `2n` characters of the name; call the rest the base. The result
    is `n` times `[`, followed by: the base's letter if the base is a primitive keyword, or else
    `L`, the base with every `.` replaced by `/`, and `;`.
- The descriptor is `(`, the parameter types' descriptors, `)`, the return type's descriptor.

### `descriptorToSimplified(String desc, String owner, String name)`

Produces a readable signature such as `void a.b.C#m(int, java.lang.String)`.

- If `desc` contains `(`, it is a method descriptor: the result type is its return type and the
  parameter types are its argument types.
- Otherwise `desc` is a field descriptor: the result type is `desc` itself (a one-letter
  primitive descriptor is used as it is; any other descriptor is passed through ASM's
  `Type.getType(desc).getDescriptor()`), and there are no parameter types.
- The result is: `getJavaType` of the result type's descriptor, a space, `owner` with every `/`
  replaced by `.`, `#`, and `name`. If there is at least one parameter type, append `(`, the
  `getJavaType` of each parameter type's descriptor separated by `, ` (comma and space), and
  `)`. With no parameter types nothing is appended: no empty parentheses.

### `getJavaType(String desc)`

Turns a field descriptor into Java source form: `I` gives `int`, `V` gives `void`, `[[J` gives
`long[][]`, `Ljava/lang/String;` gives `java.lang.String`, `[Lx/Y;` gives `x.Y[]`.

- Let `d` be one plus the position of the last `[` in `desc` (zero if there is none). Drop the
  first `d` characters.
- If what is left starts with `L`, drop its first and last character and replace every `/` with
  `.`. Otherwise, if it is the descriptor letter of a primitive keyword (including `V`), replace
  it with the keyword. Otherwise leave it unchanged.
- Append `[]` `d` times.

## Acceptance

`TypeUtilsCharacterizationTest` in `btrace-agent`, written against the original, must pass
unchanged; so must all agent tests, since most instrumentation passes through these helpers.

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
