# ScriptOutputPaths

Package `io.btrace.runtime`. Declared `final class ScriptOutputPaths` (package-private), not
instantiable (a private constructor).

A tracing script may write files, such as heap dumps, through the runtime. It gives only a file
name; the runtime decides the directory, below the traced JVM's working directory, so that a
script cannot write anywhere else.

## Method

`static String resolve(String name, String firstArgument, String className)`

- `name`: the file name the script gave.
- `firstArgument`: the first argument the script was started with, as one string, or `null` when
  it has none.
- `className`: the name of the script's class.

Rules, with `sep` standing for `File.separatorChar`:

1. If `name` contains `sep`, throw `new IllegalArgumentException("directories are not allowed")`
   before anything is created.
2. The directory is `"." + sep + "btrace" + tag + sep + className`, where `tag` is
   `firstArgument` made safe for a path (below), or the empty string when `firstArgument` is
   `null`.
3. Create that directory and any missing parents (`File.mkdirs()`; whether it succeeded is not
   checked).
4. Return the directory, then `sep`, then `name`, unchanged.

Making the argument safe, in this order:

- each `sep`, `/` and `\` becomes `_`;
- then each character other than an ASCII letter, an ASCII digit, `.`, `_` or `-` becomes `_`;
- then each run of two or more `_` becomes a single `_`.

For example, on a system whose separator is `/`, `resolve("heap.hprof", "run 1=x/y", "Probe")`
returns `./btracerun_1_x_y/Probe/heap.hprof` and creates `./btracerun_1_x_y/Probe`.

## Tests that must pass

`btrace-runtime`: `ResolveFileNameCharacterizationTest`, through the runtime method that calls
this class.
