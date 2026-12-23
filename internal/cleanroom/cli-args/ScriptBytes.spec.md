# ScriptBytes

Package `io.btrace.client`. Declared `final class ScriptBytes` (package-private), not
instantiable (a private constructor).

Helpers of the `btrace` client for getting the bytes of the tracing script it submits to the
agent: a script is given either as Java source, which the client compiles, or as an already
compiled `.class` file.

## Methods

`static byte[] readClassFile(File file, PrintWriter err)`: the whole content of the file. If
reading fails with an `IOException` (including a missing file), print the exception's message to
`err` (`println`) and return `null`. An empty file gives an empty array.

`static byte[] onlyClass(Map<String, byte[]> classes, String scriptName)`: the compiler's result
for one script is a map from class name to class bytes, or `null` when compilation failed. A
script must compile to exactly one class.

- `classes` is `null`: log at error level, with an SLF4J logger of this class,
  `btrace compilation for script {} failed!` with `scriptName`, and return `null`.
- `classes` does not hold exactly one entry: log at error level
  `no classes or more than one class in script {}` with `scriptName`, and return `null`.
- Otherwise: the bytes of its only entry.

## Tests that must pass

`btrace-client`: `ClientCompileCharacterizationTest`, through `Client.compile` and
`Client.compileSource`, which use these helpers.
