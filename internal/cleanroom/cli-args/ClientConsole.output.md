```java
package io.btrace.client;

import io.btrace.core.comm.Command;
import io.btrace.core.comm.CommandListener;
import io.btrace.core.comm.ExitCommand;
import io.btrace.core.comm.PrintableCommand;
import java.io.IOException;
import java.io.PrintWriter;
import java.util.function.IntConsumer;
import org.slf4j.Logger;
import org.slf4j.LoggerFactory;

/** The interactive side of the btrace client: command output printing and the Ctrl-C menu. */
final class ClientConsole {
  private static final Logger log = LoggerFactory.getLogger(ClientConsole.class);

  private static final String MENU =
      "Please enter your option:\n"
          + "\t1. exit\n"
          + "\t2. send an event\n"
          + "\t3. send a named event\n"
          + "\t4. flush console output\n"
          + "\t5. list probes\n"
          + "\t6. detach client\n"
          + "\t7. list failed extensions\n";

  /** A minimal line-oriented terminal. */
  interface Terminal {
    void print(String text);

    void flush();

    String readLine();
  }

  /** The actions offered by the interactive menu. */
  interface MenuActions {
    void exit();

    void sendEvent() throws IOException;

    void sendEvent(String name) throws IOException;

    void flushOutput();

    void listProbes() throws IOException;

    void disconnect() throws IOException;

    void listFailedExtensions() throws IOException;
  }

  private ClientConsole() {}

  static CommandListener printer(PrintWriter out, Runnable beforeExit, IntConsumer exit) {
    return new CommandListener() {
      @Override
      public void onCommand(Command cmd) throws IOException {
        if (cmd instanceof PrintableCommand) {
          ((PrintableCommand) cmd).print(out);
          out.flush();
        } else if (cmd.getType() == Command.EXIT) {
          beforeExit.run();
          out.flush();
          exit.accept(((ExitCommand) cmd).getExitCode());
        }
        if (cmd.getType() == Command.DISCONNECT) {
          exit.accept(0);
        }
      }
    };
  }

  static void runMenu(Terminal terminal, MenuActions actions) {
    try {
      terminal.print(MENU);
      terminal.flush();
      String line = terminal.readLine();
      if (line == null) {
        return;
      }
      String option = line.trim();
      if ("1".equals(option)) {
        actions.exit();
      } else if ("2".equals(option)) {
        actions.sendEvent();
      } else if ("3".equals(option)) {
        terminal.print("Please enter the event name: ");
        String name = terminal.readLine();
        if (name != null) {
          actions.sendEvent(name);
        }
      } else if ("4".equals(option)) {
        actions.flushOutput();
      } else if ("5".equals(option)) {
        actions.listProbes();
      } else if ("6".equals(option)) {
        actions.disconnect();
      } else if ("7".equals(option)) {
        actions.listFailedExtensions();
      } else {
        terminal.print("invalid option!\n");
      }
    } catch (IOException e) { // swallow: runs in a signal handler; logged at debug per spec
      log.debug("Menu action failed", e);
    }
  }
}
```

- The `catch` block logs at debug level, as the specification asks. It carries the `// swallow:` comment so the build accepts it.
- The event-name prompt is not followed by a `flush()`, because the specification asks for a print only.
- `printer` returns an anonymous `CommandListener`. A lambda would work equally well.
- Only `IOException` is caught. Runtime exceptions from the actions are not caught, since the specification mentions only `IOException`.
