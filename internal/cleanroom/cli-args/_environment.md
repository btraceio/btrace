## Environment (common to batch 13)

- Language level: Java 8. No `var`, no switch expressions, no records, no text blocks.
- Packages: `io.btrace.agent` (the BTrace agent, loaded into the traced JVM) and
  `io.btrace.client` (the `btrace` command-line client, which attaches the agent to a running JVM,
  compiles and submits a tracing script, and prints what the script reports). Write no license
  header and no `@author` tag; the build adds the header. Formatting is applied by
  google-java-format afterwards. Each class gets a short Javadoc comment; in Javadoc write `<` and
  `>` as `&lt;` and `&gt;`. Write no fully qualified type name; import every type and use its
  simple name.
- The build rejects a `catch` block that neither rethrows nor logs at warn level or above, unless
  the `catch` line itself ends with a comment `// swallow: <reason>`.
- Libraries: the JDK; SLF4J (`org.slf4j.Logger`, `LoggerFactory`).
- Existing types the new code may use. Only the members listed here exist for this task:
  - `io.btrace.core.ArgsMap`: a string-to-string map. `public ArgsMap()`, `public String
    get(String key)` (`null` when absent), `public String put(String key, String value)`
    (replaces an existing value), `public boolean containsKey(String key)`, `public int size()`.
  - `io.btrace.core.comm.Command`: `public byte getType()`; type constants `Command.EXIT` and
    `Command.DISCONNECT` (among others).
  - `io.btrace.core.comm.ExitCommand extends Command`: `public int getExitCode()`.
  - `io.btrace.core.comm.PrintableCommand`: an interface, `void print(PrintWriter out)`.
    Commands that carry output for the user implement it.
  - `io.btrace.core.comm.CommandListener`: a functional interface, `void onCommand(Command cmd)
    throws IOException`.
