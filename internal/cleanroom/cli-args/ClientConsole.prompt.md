Write the Java source file for the class `io.btrace.client.ClientConsole` described by the specification below.

# ClientConsole

Package `io.btrace.client`. Declared `final class ClientConsole` (package-private), not
instantiable (a private constructor).

The interactive side of the `btrace` command-line client: how it shows what the tracing script
sends, and the menu it offers when the user presses Ctrl-C.

## Nested types (package-private, static)

```
interface Terminal {
  void print(String text);   // print the text as it is, no newline added
  void flush();
  String readLine();         // the next line typed, without the line end; null at end of input
}

interface MenuActions {
  void exit();
  void sendEvent() throws IOException;
  void sendEvent(String name) throws IOException;
  void flushOutput();
  void listProbes() throws IOException;
  void disconnect() throws IOException;
  void listFailedExtensions() throws IOException;
}
```

## Methods

`static CommandListener printer(PrintWriter out, Runnable beforeExit, IntConsumer exit)`: a
listener for the commands received from the agent. For each command:

1. If it implements `PrintableCommand`: `print(out)` on it, then `out.flush()`.
   Otherwise, if its type is `Command.EXIT` (it is then an `ExitCommand`): run `beforeExit`, flush
   `out`, then call `exit` with the command's exit code.
2. Then, if its type is `Command.DISCONNECT` (whether or not it was printed): call `exit` with 0.

Commands of other types are ignored. (`exit` ends the JVM in real use; in tests it may return, and
the listener then simply returns too.)

`static void runMenu(Terminal terminal, MenuActions actions)`: shows the menu once and acts on the
answer.

1. Print exactly
   ```
   Please enter your option:
   	1. exit
   	2. send an event
   	3. send a named event
   	4. flush console output
   	5. list probes
   	6. detach client
   	7. list failed extensions
   ```
   (each item line starts with one tab character; every line, the last one included, ends with
   `\n`), then `flush()`.
2. Read a line. `null`: return. Otherwise trim it and act:
   - `1`: `actions.exit()`, nothing else;
   - `2`: `actions.sendEvent()`;
   - `3`: print `Please enter the event name: ` (no newline), read a line, and if it is not
     `null`, `actions.sendEvent(line)` with the line as read (not trimmed);
   - `4`: `actions.flushOutput()`;
   - `5`: `actions.listProbes()`;
   - `6`: `actions.disconnect()`;
   - `7`: `actions.listFailedExtensions()`;
   - anything else: print `invalid option!\n`.
3. An `IOException` from an action ends the menu; log it at debug level with an SLF4J logger of
   this class and return. (It runs in a signal handler thread: nothing may escape.)

## Tests that must pass

`btrace-client`: the client tests; this class is new and the menu could not be exercised before
(it reads from the system console inside a signal handler).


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
