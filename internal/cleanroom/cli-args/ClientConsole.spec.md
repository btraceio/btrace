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
