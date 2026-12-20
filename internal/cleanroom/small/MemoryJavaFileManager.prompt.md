Write the Java source file for the class `io.btrace.compiler.MemoryJavaFileManager` described by the specification below.

# MemoryJavaFileManager

Package `io.btrace.compiler`.

## Role

The BTrace compiler runs `javac` through the `javax.tools` API. This file manager lets it compile
source held in strings and keeps the produced class files in memory instead of writing them to
disk. Everything else is delegated to the standard file manager it wraps.

## Declaration

`public final class MemoryJavaFileManager extends
javax.tools.ForwardingJavaFileManager<javax.tools.JavaFileManager>`.

| Member | Behaviour |
|---|---|
| `public MemoryJavaFileManager(JavaFileManager fileManager)` | delegates to `fileManager`; starts with an empty class map |
| `static JavaFileObject makeStringSource(String name, String code)` (package-private) | a source file object (`Kind.SOURCE`) whose URI is `toURI(name)`; `getCharContent(...)` returns `code` (as a `CharSequence`, the flag is ignored) and `openReader(...)` reads `code` |
| `static java.net.URI toURI(String name)` (package-private) | if a file named `name` exists, that file's URI (`new java.io.File(name).toURI()`); otherwise `URI.create("mfm:///" + name)`; if that throws (the name is not valid in a URI, for example it contains a space or a backslash), the fixed URI `mfm:///org/openjdk/btrace/script/java/java_source` |
| `public java.util.Map<String, byte[]> getClassBytes()` | the current class map itself (binary class name, for example `p.A$In`, to class file bytes) |
| `public void close() throws java.io.IOException` | replaces the class map with a new empty one (the old map object is left as it was); does not close the delegate |
| `public void flush() throws java.io.IOException` | does nothing |
| `public JavaFileObject getJavaFileForOutput(JavaFileManager.Location location, String className, JavaFileObject.Kind kind, FileObject sibling) throws java.io.IOException` | for `Kind.CLASS`: a new in-memory class file object for `className` (below); for any other kind: the delegate's result |

The in-memory class file object has kind `Kind.CLASS` and URI `toURI(className)`. Each call to its
`openOutputStream()` returns a fresh stream that collects bytes; only when that stream is closed
is the result put into the class map under `className`, replacing any earlier entry. Nothing is
stored before `close`.

The class map is a `java.util.HashMap`. No other public members.

## Acceptance

`MemoryJavaFileManagerCharacterizationTest` in `btrace-compiler`, and every compiler test (all
scripts are compiled through this class).

## Environment (common to batch 4)

- Language level: Java 8. No `var`, no switch expressions, no records, no text blocks.
- Write no license header and no `@author` tag; the build adds the header. Formatting is applied
  by google-java-format afterwards.
- The package of each class is given in its specification. Other code calls these classes, so
  every public, protected and package-private declaration listed is exact. Private members are
  free; add no other non-private members.
- Each public type and each public or protected member gets a short Javadoc comment. In Javadoc
  code examples, never start a line with `@`.
- Only the Java standard library is available (including `javax.tools` for the compiler class).
