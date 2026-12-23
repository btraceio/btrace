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
