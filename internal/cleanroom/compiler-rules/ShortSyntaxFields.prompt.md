Write the Java source file for the class `io.btrace.compiler.ShortSyntaxFields` described by the specification below.

# ShortSyntaxFields

Package `io.btrace.compiler`. Declared `final class ShortSyntaxFields` (package-private), with a
no-argument constructor.

Used by the class rewriter that runs after javac (an ASM `ClassVisitor`) on a script written in
short syntax: a class without access modifier whose fields are declared without `static`. Such a
script's fields must end up `public static`. The rewriter does not pass the fields through as it
reads them: it hands each one to this class and has them all written out, changed, when the class
ends.

## Methods

`FieldVisitor capture(int access, String name, String descriptor, String signature, Object
value)`: called in place of writing a field. Returns a visitor (ASM 9 API) for the rest of that
field's events. It records:

- each annotation on the field, with its type descriptor, its visibility (the `visible` flag) and
  all of its values, of every kind ASM reports: plain values, enum constants, arrays and nested
  annotations (`org.objectweb.asm.tree.AnnotationNode` records all of this and replays it with
  `accept`);
- each non-standard attribute (`visitAttribute`).

Type annotations need not be kept. The field is added to the queue, after those captured before
it, when its visitor's `visitEnd` is called.

`void emitInto(ClassVisitor target)`: writes every queued field to `target`, in queue order:

1. `target.visitField(newAccess, name, descriptor, signature, value)`, where `newAccess` is the
   recorded access with `ACC_PRIVATE` and `ACC_PROTECTED` cleared and `ACC_PUBLIC` and
   `ACC_STATIC` set; every other flag (for example `ACC_FINAL`) stays. If it returns `null`, go on
   with the next field.
2. Each recorded annotation, in the order seen, with its recorded visibility and all its values.
3. Each recorded attribute, in the order seen.
4. `visitEnd()`.

## Names

- Field: `pending`, the queue (a `java.util.List<HeldField>`).
- Nested types, both `private static final`:
  - `HeldField`, one captured field, with the fields `modifiers` (the access flags),
    `memberName`, `typeDescriptor`, `genericSignature`, `initialValue`, `notes` (a
    `List<HeldAnnotation>`) and `extras` (a `List<Attribute>`);
  - `HeldAnnotation`, one captured annotation, with the fields `recorded` (the `AnnotationNode`)
    and `runtimeVisible` (the visibility flag).
- `capture` returns an anonymous `FieldVisitor`; it keeps the field being captured in a local
  `held`. In its methods the parameters are `annotationDescriptor` and `isVisible`
  (`visitAnnotation`) and `extra` (`visitAttribute`).
- In `emitInto`: the visitor `visitField` returns is `written`, the new access `publicStatic`,
  and the loop variables are `held`, `note` and `extra`.

## Tests that must pass

`btrace-compiler`: `SourceRulesCharacterizationTest` (the short-syntax field cases),
`PostprocessorDslRewriteTest` and the module's other tests, through `Postprocessor`.


## Environment (common to batch 12)

- Language level: Java 8. No `var`, no switch expressions, no records, no text blocks.
- Package: `io.btrace.compiler`, in the module that compiles BTrace scripts (Java sources that
  are checked against safety rules and then turned into probe classes). Write no license header
  and no `@author` tag; the build adds the header. Formatting is applied by google-java-format
  afterwards. Each class gets a short Javadoc comment; in Javadoc write `<` and `>` as `&lt;` and
  `&gt;`. Write no fully qualified type name; import every type and use its simple name.
- The build rejects a `catch` block that neither rethrows nor logs at warn level or above, unless
  the `catch` line itself ends with a comment `// swallow: <reason>`.
- Libraries: the JDK, including the compiler APIs (`javax.annotation.processing`,
  `javax.lang.model`, `javax.tools`, and the javac Tree API in `com.sun.source.tree` and
  `com.sun.source.util`: `JavacTask`, `TaskListener`, `TaskEvent`, `Trees`, `TreePath`,
  `SourcePositions`, `ClassTree`, `CompilationUnitTree`, `AnnotationTree`, `AssignmentTree`,
  `IdentifierTree`, `ExpressionTree`, `ModifiersTree`, `VariableTree`, `Tree`); ASM 9
  (`org.objectweb.asm`, and `org.objectweb.asm.tree` with `AnnotationNode`); SLF4J
  (`org.slf4j.Logger`, `LoggerFactory`).
- Existing types the new code may use. Only the members listed here exist for this task:
  - `io.btrace.core.Messages`: `public static String get(String key)`, the text of a message key.
  - `io.btrace.core.annotations.BTrace`: the annotation that marks a script class; it has the
    boolean elements `trusted` and `unsafe` (two names for the same switch).
  - `io.btrace.core.BTraceRuntimeAccess`: a class with a `private static volatile boolean`
    field `uniqueClientClassNames` (default `true`).
  - `public class VerifierVisitor` (package `io.btrace.compiler`), a `TreeScanner<Void, Void>`
    that checks one script class against the safety rules and reports through the messager:
    constructor `VerifierVisitor(Verifier verifier, Element classElement)`; run it with
    `classTree.accept(visitor, null)`.
  - `public class Compiler` (package `io.btrace.compiler`): constructor `Compiler(boolean
    generatePack)`; `public Map<String, byte[]> compile(File[] files, Writer err, String
    sourcePath, String classPath)` compiles script files and returns class name (Java form, for
    example `p.Probe`) to bytes, or `null` when compilation failed, in which case it has already
    printed the diagnostics to `err`.

### Names

The specification gives a `## Names` section: the names of the class's constants, fields, nested
types and private methods, and of some local variables. Use those names exactly. Do not add
constants, fields, nested types or private methods it does not name. Any other name (another
local variable, a parameter of a private or overriding method) you choose yourself. Do not take
names from any existing version of the class.
