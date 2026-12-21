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

import static org.junit.jupiter.api.Assertions.assertEquals;
import static org.junit.jupiter.api.Assertions.assertTrue;

import io.btrace.core.comm.Command;
import io.btrace.core.comm.CommandListener;
import io.btrace.core.comm.DisconnectCommand;
import io.btrace.core.comm.EventCommand;
import io.btrace.core.comm.ExitCommand;
import io.btrace.core.comm.MessageCommand;
import java.io.IOException;
import java.io.PrintWriter;
import java.io.StringWriter;
import java.util.ArrayDeque;
import java.util.ArrayList;
import java.util.Arrays;
import java.util.Deque;
import java.util.List;
import org.junit.jupiter.api.Test;

/** The command printer and the Ctrl-C menu of the command-line client. */
class ClientConsoleTest {

  private final StringWriter printed = new StringWriter();
  private final List<String> events = new ArrayList<>();

  private CommandListener printer() {
    return ClientConsole.printer(
        new PrintWriter(printed),
        () -> events.add("beforeExit"),
        code -> events.add("exit " + code));
  }

  @Test
  void printableCommandsArePrinted() throws IOException {
    printer().onCommand(new MessageCommand("hello"));
    assertEquals("hello", printed.toString());
    assertTrue(events.isEmpty(), events.toString());
  }

  @Test
  void anExitCommandExitsWithItsCode() throws IOException {
    printer().onCommand(new ExitCommand(3));
    assertEquals(Arrays.asList("beforeExit", "exit 3"), events);
  }

  @Test
  void otherCommandsAreIgnored() throws IOException {
    printer().onCommand(new EventCommand("e"));
    assertTrue(events.isEmpty(), events.toString());
    assertEquals("", printed.toString());
  }

  @Test
  void aDisconnectIsPrintedAndExitsWithZero() throws IOException {
    DisconnectCommand d = new DisconnectCommand("p1");
    assertEquals(Command.DISCONNECT, d.getType());
    printer().onCommand(d);
    assertEquals(Arrays.asList("exit 0"), events);
  }

  private static final class FakeTerminal implements ClientConsole.Terminal {
    final StringBuilder out = new StringBuilder();
    final Deque<String> lines;
    int flushes;

    FakeTerminal(String... lines) {
      this.lines = new ArrayDeque<>(Arrays.asList(lines));
    }

    @Override
    public void print(String text) {
      out.append(text);
    }

    @Override
    public void flush() {
      flushes++;
    }

    @Override
    public String readLine() {
      return lines.poll();
    }
  }

  private final class RecordingActions implements ClientConsole.MenuActions {
    @Override
    public void exit() {
      events.add("exit");
    }

    @Override
    public void sendEvent() {
      events.add("event");
    }

    @Override
    public void sendEvent(String name) {
      events.add("event " + name);
    }

    @Override
    public void flushOutput() {
      events.add("flush");
    }

    @Override
    public void listProbes() {
      events.add("probes");
    }

    @Override
    public void disconnect() {
      events.add("disconnect");
    }

    @Override
    public void listFailedExtensions() throws IOException {
      throw new IOException("closed");
    }
  }

  private String menu(String... lines) {
    FakeTerminal t = new FakeTerminal(lines);
    ClientConsole.runMenu(t, new RecordingActions());
    assertTrue(t.flushes >= 1);
    return t.out.toString();
  }

  @Test
  void theMenuListsTheOptions() {
    String shown = menu();
    assertTrue(shown.startsWith("Please enter your option:\n\t1. exit\n"), shown);
    assertTrue(shown.endsWith("\t7. list failed extensions\n"), shown);
    assertTrue(events.isEmpty());
  }

  @Test
  void eachOptionCallsItsAction() {
    menu(" 1 ");
    menu("2");
    menu("4");
    menu("5");
    menu("6");
    assertEquals(Arrays.asList("exit", "event", "flush", "probes", "disconnect"), events);
  }

  @Test
  void aNamedEventAsksForTheName() {
    String shown = menu("3", " boom");
    assertTrue(shown.endsWith("Please enter the event name: "), shown);
    assertEquals(Arrays.asList("event  boom"), events);
    events.clear();
    menu("3");
    assertTrue(events.isEmpty());
  }

  @Test
  void anUnknownOptionIsReported() {
    assertTrue(menu("9").endsWith("invalid option!\n"));
    assertTrue(events.isEmpty());
  }

  @Test
  void aFailingActionEndsTheMenuQuietly() {
    menu("7");
    assertTrue(events.isEmpty());
  }
}
