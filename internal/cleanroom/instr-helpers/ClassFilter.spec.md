# ClassFilter

Package `io.btrace.instr`. Declared `public class ClassFilter`.

Decides which classes of the traced application a probe wants to instrument, from the class
patterns of the probe's `@OnMethod` declarations. It also holds the fixed lists of JDK and BTrace
classes and methods that are never instrumented, because instrumenting them would make BTrace's
own code re-enter itself.

## API other code depends on

- `public ClassFilter(Iterable<OnMethod> onMethods)`.
- `public boolean isCandidate(Class<?> target)`.
- `public boolean isNameMatching(String className)`.
- `public static boolean isSubTypeOf(Class<?> clazz, String typeName)`.
- `public static boolean isSubTypeOf(String typeName, ClassLoader loader, String... types)`.
- `public static boolean isSensitiveClass(String internalName)`.
- `public static boolean isSensitiveMethod(String owner, String name, String desc)`.

Class names passed to `isCandidate` and `isNameMatching`, and written in `@OnMethod` patterns,
are in Java form (`java.util.ArrayList`, nested classes with `$`).

## Construction

The constructor reads every `OnMethod` once and sorts its pattern (`getClazz()`) into one of five
groups; an empty pattern is ignored:

| `OnMethod` flags | Group |
|---|---|
| regex and annotation matcher | annotation name patterns (compiled `java.util.regex.Pattern`) |
| regex matcher only | class name patterns (compiled `Pattern`) |
| annotation matcher only | exact annotation names |
| subtype matcher | supertype names |
| none | exact class names |

A regex that does not compile is skipped: print one line to `System.err` that starts with
`btrace ERROR:` and contains the pattern text, and go on with the next declaration. No exception
leaves the constructor.

## `isNameMatching(String className)`

True when `className` is one of the exact class names, or when one of the class name patterns
matches the whole of `className` (`Pattern.matcher(...).matches()`). Supertype and annotation
groups play no part.

## `isCandidate(Class<?> target)`

Checked in this order:

1. An interface, a primitive type or an array type: `false`.
2. `java.lang.ref.Reference` itself (not its subclasses): `false`.
3. A class annotated with `io.btrace.core.annotations.BTrace` (a tracing script): `false`. If
   reading that annotation throws anything (any `Throwable`), `false`. The build's checker
   rejects a `catch` that neither rethrows nor logs unless the `catch` line itself ends with a
   comment of the form `// swallow: <reason>`; give this one such a comment (the reason: such a
   class cannot be inspected safely, so it is left alone).
4. `isNameMatching(target.getName())`: `true`.
5. `isSubTypeOf(target, name)` for any supertype name: `true`.
6. Of the annotations `target.getAnnotations()` returns, take the annotation type names
   (`annotationType().getName()`). Any of them equal to an exact annotation name, or matched in
   whole by an annotation name pattern: `true`.
7. Otherwise `false`.

## `isSubTypeOf(Class<?> clazz, String typeName)`

Whether `clazz` is, or extends or implements, directly or indirectly, the type named `typeName`
(Java form), comparing by `Class.getName()`. Superclasses and interfaces, including interfaces of
interfaces and of superclasses, are all searched. `null` for `clazz`: `false`. The comparison is
by name only; nothing is loaded.

## `isSubTypeOf(String typeName, ClassLoader loader, String... types)`

Whether the class named `typeName` is one of `types` or has one of them among its supertypes,
without loading it: its hierarchy comes from `ClassCache`.

1. `typeName` null, or exactly `java/lang/Object`: `false`. No `types`: `false`.
2. The name form is decided by the first entry of `types`: if it contains `/`, all comparison is in
   internal form and `typeName` is converted to it (`.` → `/`); otherwise in Java form (`/` → `.`).
3. If the converted `typeName` equals one of `types`: `true`.
4. Look it up with `ClassCache.getInstance().get(loader, convertedName)`, using the system class
   loader when `loader` is null. If there is no `ClassInfo`, or its `getSupertypes(false)` is null:
   `false`.
5. `true` if the name of any of those supertypes, in the chosen form (`getClassName()` for internal,
   `getJavaClassName()` for Java), equals one of `types`; else `false`.

## Classes and methods never instrumented

`isSensitiveClass(String internalName)` is true when `internalName` starts with one of these
prefixes (internal form; a `PrefixMap` holding them is the intended structure):

```
java/lang/Integer
java/lang/Number
java/lang/Object
java/lang/String
java/lang/StringUTF16
java/lang/ThreadLocal
java/lang/ThreadLocal$ThreadLocalMap
java/lang/WeakPairMap
java/lang/WeakPairMap$Pair$Weak
java/lang/instrument/
java/lang/invoke/
java/lang/ref/
java/util/concurrent/
jdk/internal/
sun/invoke/
sun/reflect/
io/btrace/
java/lang/classfile/
```

Why, in short: BTrace's own runtime uses these classes (thread locals, boxing, strings, references,
method handles, concurrency utilities), so probes in them would call back into BTrace while it
runs; `java/lang/classfile/` is used by the agent's own class transformation on newer JDKs;
`io/btrace/` is BTrace itself.

`isSensitiveMethod(String owner, String name, String desc)` is true when `owner` (internal form)
and `name` are one of the pairs below; `desc` is ignored, so every overload of a listed name is
covered:

| owner | names |
|---|---|
| `java/lang/Thread` | `threadLocals`, `setThreadLocals`, `inheritableThreadLocals`, `setInheritableThreadLocals`, `terminatingThreadLocals`, `setTerminatingThreadLocals`, `getAndClearInterrupt`, `setInterrupt`, `clearInterrupt`, `dispatchUncaughtException`, `getUncaughtExceptionHandler` |

(On recent JDKs thread-local access and interrupt handling go through these methods, which BTrace's
runtime calls itself.)

Both lists are fixed, built once when the class is initialized, and only read afterwards; reads
may come from many threads at once.

## Class initialization

The agent initializes this class early, on purpose, before it starts transforming classes. During
that initialization, also make sure these ASM classes are loaded, by referring to their class
objects: `ClassReader`, `AnnotationVisitor`, `FieldVisitor`, `MethodVisitor`, `Attribute` (for
example by calling `getClassLoader()` on each). Loading them later, from inside a class
transformation, can deadlock.

## Names

- Static fields: `NEVER_CLASSES` (the `PrefixMap` of class prefixes) and `NEVER_METHODS` (a
  `java.util.Map<String, java.util.Set<String>>` from owner to method names).
- Instance fields, one per group of "Construction": `exactNames` (exact class names),
  `namePatterns` (class name patterns), `exactAnnotations` (exact annotation names),
  `annotationPatterns` (annotation name patterns), `parentTypes` (supertype names).
- Private static method `neverMethods(String owner, String... names)`, which fills
  `NEVER_METHODS` in the static initializer. No other private methods.
- In the constructor, the `OnMethod` being read is `decl` and its pattern `spec`.
- In `isCandidate`, the supertype name being tried is `parent` and an annotation type name
  `annoName`.
- In `isSubTypeOf(String, ClassLoader, String...)`: `internalForm` (the boolean form choice),
  `wanted` (the converted name), `info` (the `ClassInfo`), `ancestor` (one supertype).
- In `isSubTypeOf(Class<?>, String)`, the type being examined is `type`; the search may be
  written with a work list `pending` or by recursion through this same method.

## Tests that must pass

`btrace-agent`: `ClassFilterCharacterizationTest`, `ClassFilterSensitiveTest`, and the
instrumentation and probe tests that select classes (`InstrumentorTestBase` subclasses).
