Write the Java source file for the class `io.btrace.compiler.ScriptClassRules` described by the specification below.

# ScriptClassRules

Package `io.btrace.compiler`. Declared `final class ScriptClassRules` (package-private), not
instantiable (a private constructor). Static helpers for the source verifier of BTrace scripts
(`VerifierVisitor`): the rules about the shape of a script class, the rule about what a script
may assign to, and the form in which a rule violation is reported.

Violations are reported through a callback `BiConsumer<String, Tree> report`, given a message key
and the tree the violation is about; the caller turns the key into a diagnostic.

## A script class

A script is one top-level class annotated `@BTrace`. It may be written in *full syntax*, as a
`public` class whose fields and methods are `static`, or in *short syntax*, as a class with no
access modifier whose fields and methods are written without `static` (the compiler later makes
them static).

## Methods

`static boolean usesShortSyntax(ClassTree cls)`: `true` when the class's modifier flags contain
none of `PUBLIC`, `PROTECTED`, `PRIVATE`.

`static boolean hasModifier(Set<Modifier> modifiers, Modifier modifier)`: whether `modifiers`
contains `modifier`.

`static boolean checkDeclaration(ClassTree cls, boolean insideMethod, boolean shortSyntax,
BiConsumer<String, Tree> report)`: reports what is wrong with the class declaration and returns
whether it is annotated `@BTrace`. `insideMethod` says the class is declared inside a method body;
`shortSyntax` says the script being checked uses short syntax. Reports, in this order:

1. `insideMethod`: `no.local.class` on `cls`.
2. For each member of the class, in declaration order:
   - a member of kind `Tree.Kind.CLASS`: `no.nested.class` on the member;
   - a member of kind `Tree.Kind.VARIABLE` (a field): if `shortSyntax` and the field is `static`,
     `no.static.variables`; if not `shortSyntax` and the field is not `static`,
     `no.instance.variables`; on the member.
3. An `extends` clause whose source text (`toString()`) is neither `Object` nor
   `java.lang.Object`: `object.superclass.required` on the clause.
4. A non-empty `implements` clause: `no.interface.implementation` on its first entry.
5. Not `shortSyntax` and the class is not `public`: `class.should.be.public` on `cls`.

It returns `true` when one of the class's annotations has the type written (source text of
`AnnotationTree.getAnnotationType()`) as `BTrace` or `io.btrace.core.annotations.BTrace`.

`static boolean isAllowedAssignmentTarget(Tree target, String scriptClassName)`: whether a script
may assign to `target`, the left side of an assignment or compound assignment. `scriptClassName`
is the simple name of the script class being checked, or `null` when none is known. Scripts may
change only their own fields:

- a plain name (`Tree.Kind.IDENTIFIER`): allowed;
- an array element (`Tree.Kind.ARRAY_ACCESS`): not allowed;
- anything else (a field selected from an expression, such as `Probe.count` or `p.x`): allowed
  only when `scriptClassName` is not `null` and the source text of `target` up to, not including,
  its last `.` equals `scriptClassName`. Text without a `.` is not allowed.

`static void reportError(Messager messager, CompilationUnitTree unit, SourcePositions positions,
Tree node, Supplier<Element> element, String key)`: prints one `Diagnostic.Kind.ERROR` through
`messager`. When `unit` is `null`, the text is `Messages.get(key)` and nothing else is looked up.
Otherwise call `element.get()` once, and the text is

```
<source file name>:<line>:<Messages.get(key)> [<element>]
```

where the file name is `unit.getSourceFile().getName()`, the line is the line number
(`unit.getLineMap().getLineNumber`) of the start position of `node`
(`positions.getStartPosition(unit, node)`), and `<element>` is the element's `toString()` (or
`null`); print it with that element (`printMessage(kind, text, element)`, which accepts `null`).
For example `/Probe.java:3:for loops are not allowed [t()]`.

## Tests that must pass

`btrace-compiler`: `SourceRulesCharacterizationTest`, `BTraceDslVerifierTest` and the module's
other tests, through `VerifierVisitor`, which delegates to this class.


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
