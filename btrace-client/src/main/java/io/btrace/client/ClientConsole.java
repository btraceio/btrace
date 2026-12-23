/*
 * Copyright (c) 2026, Jaroslav Bachorik <j.bachorik@btrace.io>.
 * All rights reserved.
 *
 * Licensed under the Apache License, Version 2.0 (the "License");
 * you may not use this file except in compliance with the License.
 * You may obtain a copy of the License at
 *
 *     https://www.apache.org/licenses/LICENSE-2.0
 *
 * Unless required by applicable law or agreed to in writing, software
 * distributed under the License is distributed on an "AS IS" BASIS,
 * WITHOUT WARRANTIES OR CONDITIONS OF ANY KIND, either express or implied.
 * See the License for the specific language governing permissions and
 * limitations under the License.
 */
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
