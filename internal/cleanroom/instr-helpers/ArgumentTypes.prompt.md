Write the Java source file for the class `io.btrace.instr.ArgumentTypes` described by the specification below.

# ArgumentTypes

Package `io.btrace.instr`. Declared `final class ArgumentTypes` (package-private), not
instantiable (a private constructor).

Decides whether the parameter list of a probe handler can accept the values BTrace has for an
instrumented call site.

## Method

`static boolean isAssignable(Type[] to, Type[] from, ClassLoader cl, boolean exactTypeCheck)`:
`to` are the handler's parameter types, `from` the types of the values available, position by
position.

- Lists of different lengths: `false`.
- Otherwise every position must accept its value, and then the result is `true`. A position
  accepts its value when any of these holds:
  1. `to[i]` equals `from[i]`;
  2. `to[i]` is the wildcard type (`TypeUtils.isAnyType`) and `from[i]` is an object type, an
     array type or a primitive type (`Type.getSort()` is `Type.OBJECT` or `Type.ARRAY`, or
     `TypeUtils.isPrimitive`). This holds whatever `exactTypeCheck` is;
  3. `InstrumentUtils.isAssignable(to[i], from[i], cl, exactTypeCheck)` is true.
- Empty lists: `true`.

## Tests that must pass

`btrace-agent`: `ValueBytecodeCharacterizationTest` (through `InstrumentUtils.isAssignable(Type[],
Type[], ClassLoader, boolean)`, which delegates to this method) and the instrumentation tests.


## Environment (common to batch 11)

- Language level: Java 8. No `var`, no switch expressions, no records, no text blocks, no
  lambdas in static initializers.
- Package: `io.btrace.instr`. Write no license header and no `@author` tag; the build adds the
  header. Formatting is applied by google-java-format afterwards. Each class gets a short Javadoc
  comment; in Javadoc write `<` and `>` as `&lt;` and `&gt;`. Write no fully qualified type name;
  import every type and use its simple name. `Opcodes` constants may be imported statically.
- This code runs inside a Java agent, partly while the JVM is transforming classes. Do not log,
  start threads, or use reflection beyond what the specification names.
- Bytecode library: ASM 9 (`org.objectweb.asm`): `MethodVisitor` (`visitInsn(int)`,
  `visitTypeInsn(int, String)`, `visitMethodInsn(int, String, String, String, boolean)`), `Type`,
  `Opcodes`, `ClassReader`, `AnnotationVisitor`, `FieldVisitor`, `Attribute`.
- Existing types the new code may use. Only the members listed here exist for this task:
  - `public class InstrumentationException extends RuntimeException` (package `io.btrace.instr`),
    constructor `InstrumentationException(String message)`.
  - `class Constants` (package `io.btrace.instr`): `public static final String OBJECT_INTERNAL`
    = `java/lang/Object`.
  - `public final class TypeUtils` (package `io.btrace.instr`): `public static boolean isAnyType(Type t)`
    (whether `t` is BTrace's wildcard parameter type `io.btrace.core.types.AnyType`) and
    `public static boolean isPrimitive(Type t)` (whether `t` is one of the eight primitive types).
  - `public final class InstrumentUtils` (package `io.btrace.instr`): `public static boolean
    isAssignable(Type to, Type from, ClassLoader cl, boolean exactTypeCheck)`: whether a single
    value of type `from` may be passed where `to` is expected.
  - `public final class OnMethod` (package `io.btrace.instr`), one `@OnMethod` declaration of a
    probe: `public String getClazz()` (the class pattern with its markers removed, possibly
    empty), `public boolean isClassRegexMatcher()`, `public boolean isClassAnnotationMatcher()`,
    `public boolean isSubtypeMatcher()`. A pattern written `+name` is a subtype matcher; `@name`
    an annotation matcher; `/regex/` a regex matcher; `@/regex/` both an annotation and a regex
    matcher; anything else an exact class name.
  - `public final class ClassCache` (package `io.btrace.instr`): `public static ClassCache
    getInstance()`; `public ClassInfo get(ClassLoader cl, String className)` (className in Java
    or internal form; may return null).
  - `public final class ClassInfo` (package `io.btrace.instr`): `public Collection<ClassInfo>
    getSupertypes(boolean onlyDirect)` (with `false`: all superclasses and interfaces, transitively;
    may be null), `public String getClassName()` (internal form), `public String
    getJavaClassName()` (Java form).
  - `io.btrace.core.PrefixMap`: `public PrefixMap()`, `public void add(CharSequence prefix)`,
    `public boolean contains(CharSequence value)` (true when `value` starts with any added prefix).
  - `io.btrace.core.annotations.BTrace`, an annotation with runtime retention.
