Write the Java source file for the class `io.btrace.client.ClientOptions` described by the specification below.

# ClientOptions

Package `io.btrace.client`. Declared `final class ClientOptions` (package-private).

The options of the `btrace` command line, read from its arguments. The command is

```
btrace <options> <target JVM> <script file> <script arguments>
```

where the target JVM is a PID or a name, and some options make the script file unnecessary.
Reading stops at the target: what follows is the caller's business. A few arguments (`--version`,
`-l`, `doctor`, `-r help`) are handled by the caller before this class is used.

## API

```
static ClientOptions parse(String[] args) throws Invalid
```

and these package-private `final` fields, filled by `parse`:

| field | type | default | set by |
|---|---|---|---|
| `port` | `int` | `2020` | `-p` |
| `portGiven` | `boolean` | `false` | `-p` |
| `host` | `String` | `"localhost"` | `-host` |
| `hostGiven` | `boolean` | `false` | `-host` |
| `classPath` | `String` | `"."` | `-cp`, `-classpath` |
| `classPathGiven` | `boolean` | `false` | `-cp`, `-classpath` |
| `trusted` | `boolean` | `false` | `-u` |
| `outputFile` | `String` | `null` | `-o` |
| `dumpDir` | `String` | `null` | `-d` |
| `statsd` | `String` | `""` | `-statsd` |
| `compat` | `String` | `null` | `--compat` |
| `resumeProbe` | `String` | `null` | `-r` |
| `probeCommand` | `String` | `null` | `-r` |
| `probeCommandArg` | `String` | `null` | `-r` |
| `listProbes` | `boolean` | `false` | `-lp` |
| `listFailedExtensions` | `boolean` | `false` | `-le` |
| `unattended` | `boolean` | `false` | `-x` |
| `oneliner` | `String` | `null` | `-n`, `--oneliner` |
| `targetIndex` | `int` | | the index in `args` of the target JVM argument |

and a nested `static final class Invalid extends Exception`, constructed with a message or with
`null`. A `null` message means "print the usage text"; a non-null message is an error to print
instead. Give it the constructor `Invalid(String message)` and nothing else.

A private constructor is fine; `parse` fills one instance.

## Reading the arguments

"Usage" below means: throw `new Invalid(null)`.

1. Fewer than two arguments: usage.
2. Go through the arguments from the start:
   - An empty argument is skipped.
   - An argument that does not start with `-` is the target: record its index in `targetIndex`
     and stop.
   - An argument that starts with `-` is an option. If it is the last argument, usage (every
     option must be followed by something, even one that takes no value). Otherwise:
     - `-p <port>`: `port` is the next argument parsed as a decimal `int` (not a number: usage);
       `portGiven` = true. A second `-p` is usage.
     - `-host <host>`: `host`, `hostGiven` = true. A second `-host` is usage.
     - `-cp <path>` or `-classpath <path>`: `classPath`, `classPathGiven` = true. A second one
       (either spelling) is usage.
     - `-u`: `trusted` = true. No value.
     - `-o <file>`: `outputFile`. May repeat; the last counts.
     - `-d <directory>`: `dumpDir`. May repeat; the last counts.
     - `-statsd <definition>`: `statsd`. May repeat; the last counts.
     - `--compat <level>`: `compat` is the next argument lowercased with `Locale.ROOT`. If that
       is not `btrace2` (case-insensitively), throw `Invalid` with the message
       `Unknown compatibility level '<compat>' for --compat; the only known level is btrace2`,
       where `<compat>` is the lowercased value.
     - `-v`: nothing (handled by the caller). No value.
     - `-r <probe> [<command> [<argument>]]`: `resumeProbe` is the next argument. Then, if at
       least two arguments follow the probe argument and the one right after it does not start
       with `-`, that one is the command: `probeCommand` is it lowercased (`toLowerCase()`). If
       the command is `event` (case-insensitively) and at least two arguments follow the command
       argument, the next one is `probeCommandArg`. For example, in
       `-r p1 event e1 <target> <script>` the command is `event` and its argument `e1`; in
       `-r p1 exit <target>` the command is `exit`; in `-r p1 event <target>` the command is
       `event` with no argument; in `-r p1 exit` there is no command, and `exit` is the target.
     - `-lp`: `listProbes` = true. No value.
     - `-le`: `listFailedExtensions` = true. No value.
     - `-x`: `unattended` = true. No value.
     - `-n <script>` or `--oneliner <script>`: `oneliner`. May repeat; the last counts.
     - Anything else: usage.
3. If no target was found (the arguments ran out, possibly on empty arguments): usage.

## Tests that must pass

`btrace-client`: `ClientCommandLineCharacterizationTest` (it runs the client's `main` in a child
JVM per case), `MainTest`.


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
