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
