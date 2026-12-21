Write the Java source file for the class `io.btrace.compiler.Verifier` described by the specification below.

# Verifier

Package `io.btrace.compiler`. Declared:

```
@SupportedAnnotationTypes("*")
@SupportedSourceVersion(SourceVersion.RELEASE_8)
public class Verifier extends AbstractProcessor implements TaskListener
```

with the implicit public no-argument constructor.

The javac plug-in that runs the BTrace safety rules on every script class once javac has fully
analyzed it, and remembers the names of the classes it saw.

## How it is used

For each compilation the compiler creates one `Verifier`, installs it both as the task's listener
(`javacTask.setTaskListener(verifier)`) and as its only annotation processor
(`javacTask.setProcessors(...)`), runs the task, and then reads `getClassNames()` to know which
compiled classes to post-process. `VerifierVisitor`, which holds the rules themselves, calls the
package-private accessors below while it scans one class.

## Members

- `public synchronized void init(ProcessingEnvironment env)`: call `super.init(env)`, obtain
  `Trees.instance(env)`, and also register a `TaskListener` with `JavacTask.instance(env)` that
  passes `finished` events on to the same handling as this class's own `finished`. (Depending on
  how javac is driven, events may arrive through either route or both.)
- `public boolean process(Set<? extends TypeElement> annotations, RoundEnvironment round)`: does
  nothing and returns `true`.
- `public void started(TaskEvent e)`: nothing needed.
- `public void finished(TaskEvent e)`: only `TaskEvent.Kind.ANALYZE` events matter, and only once
  `init` has run (before that, ignore every event). The event gives a type element and its
  compilation unit. Find, among the unit's top-level type declarations of kind
  `Tree.Kind.CLASS`, the one whose element (`Trees.getElement` of the path unit → declaration)
  equals the event's type element. If there is none, do nothing. Otherwise verify that class,
  but at most once per class for the whole compilation: an event for a class already verified,
  through either route, is ignored.
- `List<String> getClassNames()` (package-private): the names of the verified classes in the
  order they were verified: the package name, a dot and the simple name, or just the simple name
  for a class in the default package. Trusted classes (see below) are included.
- `CompilationUnitTree getCompilationUnit()` (package-private): the compilation unit of the class
  being verified or last verified; `null` before the first one.
- `Trees getTreeUtils()`, `SourcePositions getSourcePositions()` (the `Trees` instance's),
  `Messager getMessager()`, `Elements getElementUtils()`, `Types getTypeUtils()` (all
  package-private): from the processing environment.
- `String resolveAnnotationTypeName(AnnotationTree annotation)` (package-private): the qualified
  name of the annotation's type, resolved in the current compilation unit through the tree path
  of `annotation.getAnnotationType()`; `null` when no path or element is found or the element is
  not an annotation type.

## Verifying one class

1. Make its compilation unit the current one and add its name to the class names.
2. If the class is trusted, stop: trusted scripts skip the source rules.
3. Otherwise run `new VerifierVisitor(this, classElement)` over the class tree.

A class is trusted when one of its annotations resolves (with `resolveAnnotationTypeName`) to
`io.btrace.core.annotations.BTrace` and that annotation has an argument written as an assignment
whose left side is the identifier `trusted` or `unsafe` and whose right side, as source text
(`ExpressionTree.toString()`), is exactly `true`. When such an argument's right side is neither
`true` nor `false` (for example `!false`), print a warning with the text
`Messages.get("no.complex.unsafe.value")` through the messager (`Diagnostic.Kind.WARNING`, on the
class element), and do not count it as trusted. Arguments that are not assignments, or whose left
side is not one of those two identifiers, are ignored.

## Names

- Fields: `trees` (the `Trees` instance), `verifiedNames` (the list `getClassNames()` returns),
  `currentUnit` (the current compilation unit), `alreadyVerified` (a `java.util.Set` of the type
  elements verified so far), `ready` (whether `init` has run).
- The listener registered in `init` is an anonymous `TaskListener`; there is no named nested
  class.
- Private methods: `onAnalyzed(TaskEvent e)` (the handling shared by both routes),
  `check(ClassTree tree, TypeElement element, CompilationUnitTree unit)` (verifying one class),
  `isTrusted(ClassTree tree, TypeElement element)`, and `nameOf(TypeElement element)` (the name
  added to `verifiedNames`). No other private methods.
- In `isTrusted`, an annotation is `ann`, one of its arguments `arg`, the argument as an
  assignment `pair`, its left side's name `key`, and its right side's text `text`.
- In `onAnalyzed`, a top-level declaration is `decl` and its element `declared`.

## Tests that must pass

`btrace-compiler`: `SourceRulesCharacterizationTest`, `BTraceDslVerifierTest`,
`LegacyApiWarningTest` and the rest of the module's tests, which compile scripts through it.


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
