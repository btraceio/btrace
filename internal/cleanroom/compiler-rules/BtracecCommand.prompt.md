Write the Java source file for the class `io.btrace.compiler.BtracecCommand` described by the specification below.

# BtracecCommand

Package `io.btrace.compiler`. Declared `final class BtracecCommand` (package-private), not
instantiable (a private constructor).

The `btracec` command line: it compiles BTrace script files into probe files. The program's entry
point does nothing but `int status = BtracecCommand.run(args, System.err)` and, when `status` is
not 0, `System.exit(status)`.

## Method

`static int run(String[] args, PrintStream err)`: returns `0` when every file was compiled and
written, `1` otherwise. Every message goes to `err`, each on its own line (`println`).
"Print the usage" below means: print `Messages.get("btracec.usage")` and return `1`.

1. No arguments: print the usage.
2. Turn off unique class-name generation, which is unwanted when compiling: set the private
   static field `uniqueClientClassNames` of `io.btrace.core.BTraceRuntimeAccess` to `false` by
   reflection. Any failure doing so is ignored.
3. Read options from the start of `args`. An argument starting with `-` is an option; the first
   argument that does not (an empty argument counts as one that does not) ends the options, and
   it and every argument after it are source files, even ones that start with `-`. For each
   option:
   - If it is the last argument, print the usage (every option, even one without a value, must
     be followed by something).
   - `-cp <path>` or `-classpath <path>`: the class path. Allowed once (giving either spelling a
     second time prints the usage).
   - `-d <directory>`: the output directory. Allowed once.
   - `-trusted` or `-unsafe`: no value. Allowed once (either spelling counts).
   - `-nopack`: no value. Write plain class files instead of probe packs. May be repeated.
   - `-packext <extension>`: the file extension for packs. May be repeated; the last one counts.
   - Anything else: print the usage.
4. No source files after the options: print the usage.
5. `-nopack` together with `-packext`: print
   `Can not specify pack extension if not using packs (-nopack)` and return `1`.
6. Check that each source file exists, in order; for the first that does not, print
   `File not found: ` followed by the argument as given, and return `1`.
7. If `-trusted` or `-unsafe` was given, print `Messages.get("btracec.trusted.ignored")` and go on
   (the option no longer does anything).
8. Compile: `new Compiler(generatePack).compile(files, new PrintWriter(err), ".", classPath)`,
   where `generatePack` is `false` exactly when `-nopack` was given, and `classPath` is the given
   class path (default `.`), then `File.pathSeparator`, then the system property
   `java.class.path`. A `null` result means compilation failed (the compiler has printed why):
   return `1`.
9. Write each compiled class: the name (Java form, such as `p.q.Probe`) gives the directory under
   the output directory (default `.`): `<output>/p/q/`, created if needed, and the file name
   `Probe.<extension>`, where the extension is the `-packext` value or else `class`. A class in
   no package goes directly into the output directory. Write the bytes, replacing any existing
   file.
10. If anything is thrown during steps 8 and 9, log it at error level with an SLF4J logger of
    this class (message `Compiler invocation failed`, with the throwable), print
    `ERROR: Compiler failed: ` followed by the throwable's message, and return `1`.

## Names

- Constant: `LOGGER`, the SLF4J logger.
- Private static methods: `showUsage(PrintStream err)` (prints the usage and returns `1`) and
  `turnOffUniqueNames()` (step 2). No other private methods.
- In `run`: `pos` (the index of the next argument), `opt` (the option being read),
  `searchPath` (the `-cp` value, `null` until given), `targetDir` (the `-d` value, `null` until
  given), `extension` (the `-packext` value, `null` until given), `plainClasses` (whether
  `-nopack` was given), `trustFlag` (whether `-trusted` or `-unsafe` was given), `sources` (the
  source files, a `java.util.List<java.io.File>`), `fullPath` (the class path handed to the
  compiler), `compiled` (the compiler's result), `binaryName` (a compiled class's name),
  `lastDot` (the index of its last dot), `folder` (its directory), `simpleName` (the file name
  without extension), `destination` (the `File` written) and `stream` (the output stream).

## Tests that must pass

`btrace-compiler`: `BtracecCommandLineCharacterizationTest` (it runs the entry point in a child
JVM for each case).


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
