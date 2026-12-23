Write the Java source file for the class `io.btrace.runtime.ScriptOutputPaths` described by the specification below.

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


## Environment (common to batch 14)

- Language level: Java 8. No `var`, no switch expressions, no records, no text blocks.
- Packages: `io.btrace.runtime` (the runtime that runs inside the traced JVM and passes what a
  tracing script reports to the client) and `io.btrace.core.comm` (the commands that the BTrace
  agent and client exchange). Write no license header and no `@author` tag; the build adds the
  header. Formatting is applied by google-java-format afterwards. Each class gets a short Javadoc
  comment, and so does each public or protected member; in Javadoc write `<` and `>` as `&lt;`
  and `&gt;`, and never start a line with `@` in a code example. Write no fully qualified type
  name; import every type and use its simple name.
- Every declaration the specification lists is exact: name, parameter and return types,
  modifiers and thrown exceptions. Private members are free. Add no public, protected or
  package-private members beyond those listed.
- The build rejects a `catch` block that neither rethrows nor logs at warn level or above, unless
  the `catch` line itself ends with a comment `// swallow: <reason>`.
- Libraries: the JDK; JCTools (`org.jctools.queues.atomic.MpmcAtomicArrayQueue<E>`: a lock-free
  bounded queue that many threads may use at once; `new MpmcAtomicArrayQueue<>(int capacity)`
  rounds the capacity up to a power of two; it implements `java.util.Queue`, so it has `offer`
  (returns `false` when full), `poll`, `clear`, `size` and iteration in queue order).
- Existing types the new code may use. Only the members listed here exist for this task:
  - `io.btrace.core.comm.Command` (abstract, `java.io.Serializable`): the `public static final
    byte` type constants `MESSAGE` and `EXIT` (among others); `protected Command(byte type,
    boolean urgent)`; `public final byte getType()`; `public final boolean isUrgent()`; `final
    void setUrgent()` (package-private: marks the command urgent); `protected abstract void
    write(ObjectOutput out) throws IOException` and `protected abstract void read(ObjectInput in)
    throws IOException, ClassNotFoundException`, which put the command's body on a data stream
    and read it back (only the data methods of `ObjectOutput`/`ObjectInput` are used, never
    `writeObject`).
  - `io.btrace.core.comm.DataCommand extends Command implements PrintableCommand` (abstract):
    `public DataCommand(byte type, String name, boolean urgent)`; `protected String name`;
    `public String getName()`.
  - `io.btrace.core.comm.PrintableCommand`: `void print(PrintWriter out)`; writes the command
    in human-readable form.
  - `io.btrace.runtime.CommandQueue` (package-private, the queue the runtime's sender thread
    takes commands from for the client): `boolean enqueue(Command cmd)`; `boolean
    addAll(Collection<? extends Command> commands)`, which enqueues them in iteration order;
    `void clear()`.
  - `io.btrace.core.comm.MessageCommand` (written in this batch, see its specification), for
    the runtime: `public static MessageCommand line(String text)`.
