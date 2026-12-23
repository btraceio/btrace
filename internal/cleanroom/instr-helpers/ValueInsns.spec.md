# ValueInsns

Package `io.btrace.instr`. Declared `final class ValueInsns` (package-private), not instantiable
(a private constructor). Static helpers that emit, into a given ASM `MethodVisitor`, the
instructions for handling one value on the operand stack: copying it, converting between a
primitive and its wrapper object, and pushing a type's zero value. They are called while
instrumenting a method.

In this specification a *descriptor* is a JVM field descriptor (`Z`, `C`, `B`, `S`, `I`, `J`,
`F`, `D`, `Lpkg/Name;`, `[...`) or `V`; only its first character decides what is emitted.
*Reference* means a descriptor starting with `L` or `[`. *Category 1* values take one stack slot
(references and `Z`, `C`, `B`, `S`, `I`, `F`), *category 2* two (`J`, `D`).

## Methods

`static void dupValue(MethodVisitor mv, String desc)`: emits `DUP` for a category 1 descriptor,
`DUP2` for a category 2 one. For any other first character (including `V`) emits nothing and
throws `InstrumentationException` with a message that contains `desc`.

`static void dupValue(MethodVisitor mv, Type type)`: emits `DUP` when `type.getSize()` is 1,
`DUP2` when it is 2, nothing otherwise.

`static void dupReturnValue(MethodVisitor mv, int returnOpcode)`: for the value a return
instruction is about to return: `IRETURN`, `FRETURN`, `ARETURN` emit `DUP`; `LRETURN`,
`DRETURN` emit `DUP2`; `RETURN` emits nothing. Any other opcode: emits nothing and throws
`IllegalArgumentException`.

`static void dupArrayValue(MethodVisitor mv, int arrayOpcode)`: for an array load or store
instruction, emits `DUP` when its element is category 1 (`IALOAD`, `FALOAD`, `AALOAD`,
`BALOAD`, `CALOAD`, `SALOAD` and the six matching stores) and `DUP2` for `LALOAD`, `DALOAD`,
`LASTORE`, `DASTORE`. Any other opcode: emits nothing, no exception.

`static void box(MethodVisitor mv, String desc)`: for a primitive descriptor, emits the call to
the wrapper's static factory, `INVOKESTATIC <wrapper>.valueOf(<primitive>)L<wrapper>;` (not an
interface call), where the wrapper of `Z`, `C`, `B`, `S`, `I`, `J`, `F`, `D` is
`java/lang/Boolean`, `Character`, `Byte`, `Short`, `Integer`, `Long`, `Float`, `Double` (all in
`java/lang/`); for example `I` gives
`INVOKESTATIC java/lang/Integer.valueOf (I)Ljava/lang/Integer;`. For a reference, `V` or anything
else, emits nothing.

`static void unbox(MethodVisitor mv, String desc)`: converts the object on the stack to a value of
type `desc`:

- reference: `CHECKCAST` to the type's internal name as `Type.getType(desc).getInternalName()`
  gives it (for arrays that is the descriptor itself, for example `[I`);
- `Z`: `CHECKCAST java/lang/Boolean`, then `INVOKEVIRTUAL java/lang/Boolean.booleanValue ()Z`;
- `C`: `CHECKCAST java/lang/Character`, then `INVOKEVIRTUAL java/lang/Character.charValue ()C`;
- `B`, `S`, `I`, `J`, `F`, `D`: `CHECKCAST java/lang/Number`, then `INVOKEVIRTUAL` of
  `java/lang/Number`'s `byteValue ()B`, `shortValue ()S`, `intValue ()I`, `longValue ()J`,
  `floatValue ()F` or `doubleValue ()D` respectively;
- anything else (including `V`): nothing.

`static void defaultValue(MethodVisitor mv, String desc)`: pushes the zero value of the type:
`ACONST_NULL` for a reference; `ICONST_0` for `Z`, `C`, `B`, `S`, `I`; `LCONST_0` for `J`;
`FCONST_0` for `F`; `DCONST_0` for `D`; nothing for anything else.

`static String arrayDescriptorFor(int typeCode)`: the descriptor of the array that a `NEWARRAY`
instruction with this operand creates: `T_BOOLEAN` → `[Z`, `T_CHAR` → `[C`, `T_FLOAT` → `[F`,
`T_DOUBLE` → `[D`, `T_BYTE` → `[B`, `T_SHORT` → `[S`, `T_INT` → `[I`, `T_LONG` → `[J` (the
`Opcodes.T_*` constants). Any other code: throws `IllegalArgumentException`.

## Tests that must pass

`btrace-agent`: `ValueBytecodeCharacterizationTest` (through `Assembler` and `InstrumentUtils`,
which delegate to this class) and the golden-bytecode instrumentation tests
(`InstrumentorTestBase` subclasses).
