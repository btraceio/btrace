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
package io.btrace.core.comm;

import static org.junit.jupiter.api.Assertions.assertArrayEquals;
import static org.junit.jupiter.api.Assertions.assertEquals;
import static org.junit.jupiter.api.Assertions.assertFalse;
import static org.junit.jupiter.api.Assertions.assertNotSame;
import static org.junit.jupiter.api.Assertions.assertNull;
import static org.junit.jupiter.api.Assertions.assertSame;
import static org.junit.jupiter.api.Assertions.assertThrows;
import static org.junit.jupiter.api.Assertions.assertTrue;

import io.btrace.core.extensions.ClientMessage;
import java.io.ByteArrayInputStream;
import java.io.ByteArrayOutputStream;
import java.io.IOException;
import java.io.ObjectInput;
import java.io.ObjectInputStream;
import java.io.ObjectOutput;
import java.io.ObjectOutputStream;
import java.io.PrintWriter;
import java.io.Serializable;
import java.io.StringWriter;
import java.lang.reflect.Constructor;
import java.lang.reflect.Field;
import java.lang.reflect.Member;
import java.lang.reflect.Method;
import java.lang.reflect.Modifier;
import java.util.ArrayList;
import java.util.Arrays;
import java.util.Collections;
import java.util.HashMap;
import java.util.List;
import java.util.Map;
import java.util.TreeSet;
import org.junit.jupiter.api.Test;

/**
 * Pins the wire format, print output and API surface of the V1/V2 shared command model: Command,
 * CommandListener, DataCommand, EventCommand, ExitCommand, RenameCommand, NumberDataCommand,
 * NumberMapDataCommand, StringMapDataCommand, GridDataCommand and WireIO.
 */
@SuppressWarnings("deprecation")
class CommCommandsCharacterizationTest {
  private static final String NL = System.lineSeparator();

  interface Writer {
    void write(ObjectOutput out) throws IOException;
  }

  private static byte[] bytes(Writer w) throws IOException {
    ByteArrayOutputStream bos = new ByteArrayOutputStream();
    try (ObjectOutputStream out = new ObjectOutputStream(bos)) {
      w.write(out);
    }
    return bos.toByteArray();
  }

  private static ObjectInput input(byte[] data) throws IOException {
    return new ObjectInputStream(new ByteArrayInputStream(data));
  }

  private static Command roundTrip(Command cmd) throws IOException {
    return WireIO.read(input(bytes(out -> WireIO.write(out, cmd))));
  }

  private static String print(PrintableCommand cmd) {
    StringWriter sw = new StringWriter();
    PrintWriter pw = new PrintWriter(sw);
    cmd.print(pw);
    pw.flush();
    return sw.toString();
  }

  private static String lines(String... ls) {
    StringBuilder sb = new StringBuilder();
    for (String l : ls) {
      sb.append(l).append(NL);
    }
    return sb.toString();
  }

  // ---------------------------------------------------------------- Command

  @Test
  void commandTypeConstants() {
    assertEquals(0, Command.ERROR);
    assertEquals(1, Command.EVENT);
    assertEquals(2, Command.EXIT);
    assertEquals(3, Command.INSTRUMENT);
    assertEquals(4, Command.MESSAGE);
    assertEquals(5, Command.RENAME);
    assertEquals(6, Command.STATUS);
    assertEquals(7, Command.NUMBER_MAP);
    assertEquals(8, Command.STRING_MAP);
    assertEquals(9, Command.NUMBER);
    assertEquals(10, Command.GRID_DATA);
    assertEquals(11, Command.RETRANSFORMATION_START);
    assertEquals(12, Command.RETRANSFORM_CLASS);
    assertEquals(13, Command.SET_PARAMS);
    assertEquals(14, Command.LIST_PROBES);
    assertEquals(15, Command.DISCONNECT);
    assertEquals(16, Command.RECONNECT);
    assertEquals(17, Command.LIST_FAILED_EXTENSIONS);
    assertEquals(18, Command.HEARTBEAT);
    assertEquals(Command.ERROR, Command.FIRST_COMMAND);
    assertEquals(Command.HEARTBEAT, Command.LAST_COMMAND);
  }

  static final class Probe extends Command {
    Probe(byte type) {
      super(type);
    }

    Probe(byte type, boolean urgent) {
      super(type, urgent);
    }

    @Override
    protected void write(ObjectOutput out) {}

    @Override
    protected void read(ObjectInput in) {}
  }

  @Test
  void commandConstructionAndUrgency() {
    assertTrue(new Probe(Command.EVENT).isUrgent());
    assertEquals(Command.EVENT, new Probe(Command.EVENT).getType());
    Probe lazy = new Probe(Command.NUMBER, false);
    assertFalse(lazy.isUrgent());
    lazy.setUrgent();
    assertTrue(lazy.isUrgent());
    assertEquals(Command.HEARTBEAT, new Probe(Command.HEARTBEAT, false).getType());
    assertThrows(IllegalArgumentException.class, () -> new Probe((byte) -1));
    assertThrows(IllegalArgumentException.class, () -> new Probe((byte) 19, true));
  }

  @Test
  void nullCommand() throws Exception {
    assertEquals(-1, Command.NULL.getType());
    assertTrue(Command.NULL.isUrgent());
    assertArrayEquals(bytes(out -> {}), bytes(out -> Command.NULL.write(out)));
    Command.NULL.read(input(bytes(out -> out.writeInt(42))));
    assertSame(Command.NULL, Command.NULL);
  }

  // ------------------------------------------------------- simple commands

  @Test
  void eventCommand() throws Exception {
    EventCommand e = new EventCommand("tick");
    assertEquals(Command.EVENT, e.getType());
    assertTrue(e.isUrgent());
    assertEquals("tick", e.getEvent());
    assertArrayEquals(
        bytes(
            out -> {
              out.writeByte(Command.EVENT);
              out.writeUTF("tick");
            }),
        bytes(out -> WireIO.write(out, e)));
    assertEquals("tick", ((EventCommand) roundTrip(e)).getEvent());
    assertEquals("", ((EventCommand) roundTrip(new EventCommand(""))).getEvent());
    assertNull(new EventCommand().getEvent());
  }

  @Test
  void exitCommand() throws Exception {
    ExitCommand e = new ExitCommand(-3);
    assertEquals(Command.EXIT, e.getType());
    assertTrue(e.isUrgent());
    assertArrayEquals(
        bytes(
            out -> {
              out.writeByte(Command.EXIT);
              out.writeInt(-3);
            }),
        bytes(out -> WireIO.write(out, e)));
    assertEquals(-3, ((ExitCommand) roundTrip(e)).getExitCode());
    assertEquals(0, new ExitCommand().getExitCode());
  }

  @Test
  void renameCommand() throws Exception {
    RenameCommand r = new RenameCommand("probe-1");
    assertEquals(Command.RENAME, r.getType());
    assertTrue(r.isUrgent());
    assertArrayEquals(
        bytes(
            out -> {
              out.writeByte(Command.RENAME);
              out.writeUTF("probe-1");
            }),
        bytes(out -> WireIO.write(out, r)));
    assertEquals("probe-1", ((RenameCommand) roundTrip(r)).getNewName());
    assertNull(new RenameCommand().getNewName());
  }

  // --------------------------------------------------------- data commands

  @Test
  void dataCommandName() {
    DataCommand d = new NumberDataCommand("n", 1);
    assertEquals("n", d.getName());
    assertFalse(d.isUrgent());
  }

  @Test
  void numberDataCommand() throws Exception {
    NumberDataCommand n = new NumberDataCommand("count", 42L);
    assertEquals(Command.NUMBER, n.getType());
    assertFalse(n.isUrgent());
    assertEquals(42L, n.getValue());
    assertArrayEquals(
        bytes(
            out -> {
              out.writeByte(Command.NUMBER);
              out.writeUTF("count");
              TypedEncoding.writeNumber(out, 42L);
            }),
        bytes(out -> WireIO.write(out, n)));
    assertArrayEquals(
        bytes(
            out -> {
              out.writeByte(Command.NUMBER);
              out.writeUTF("");
              TypedEncoding.writeNumber(out, null);
            }),
        bytes(out -> WireIO.write(out, new NumberDataCommand(null, null))));
    NumberDataCommand back = (NumberDataCommand) roundTrip(n);
    assertEquals("count", back.getName());
    assertEquals(42L, back.getValue());
    NumberDataCommand unnamed = (NumberDataCommand) roundTrip(new NumberDataCommand(null, 7));
    assertEquals("", unnamed.getName());

    assertEquals(lines("count = 42"), print(n));
    assertEquals(lines("7"), print(new NumberDataCommand(null, 7)));
    assertEquals(lines("7"), print(new NumberDataCommand("", 7)));
    assertEquals(lines("null"), print(new NumberDataCommand(null, null)));
    NumberDataCommand dflt = new NumberDataCommand();
    assertNull(dflt.getName());
    assertEquals(0, dflt.getValue());
  }

  @Test
  void numberMapDataCommand() throws Exception {
    Map<String, Integer> src = new HashMap<>();
    src.put("a", 1);
    NumberMapDataCommand m = new NumberMapDataCommand("hist", src);
    assertEquals(Command.NUMBER_MAP, m.getType());
    assertFalse(m.isUrgent());
    src.put("b", 2);
    assertEquals(Collections.singletonMap("a", 1), m.getData(), "constructor copies the map");
    assertSame(m.getData(), m.getData());
    assertArrayEquals(
        bytes(
            out -> {
              out.writeByte(Command.NUMBER_MAP);
              out.writeUTF("hist");
              out.writeInt(1);
              out.writeUTF("a");
              TypedEncoding.writeNumber(out, 1);
            }),
        bytes(out -> WireIO.write(out, m)));
    assertArrayEquals(
        bytes(
            out -> {
              out.writeByte(Command.NUMBER_MAP);
              out.writeUTF("");
              out.writeInt(0);
            }),
        bytes(out -> WireIO.write(out, new NumberMapDataCommand(null, null))));

    Map<String, Number> many = new HashMap<>();
    many.put("x", 1.5d);
    many.put("y", null);
    many.put("z", 3);
    NumberMapDataCommand back =
        (NumberMapDataCommand) roundTrip(new NumberMapDataCommand("m", many));
    assertEquals(many, back.getData());
    assertTrue(back.getData() instanceof HashMap);

    assertNull(new NumberMapDataCommand().getData());
    assertEquals(lines("hist", "a = 1"), print(m));
    assertEquals(
        lines("a = 1"), print(new NumberMapDataCommand("", Collections.singletonMap("a", 1))));
    assertEquals(lines("only"), print(new NumberMapDataCommand("only", null)));
    assertEquals("", print(new NumberMapDataCommand(null, null)));
  }

  @Test
  void numberMapReadLimits() throws Exception {
    IOException tooBig =
        assertThrows(
            IOException.class,
            () ->
                WireIO.read(
                    input(
                        bytes(
                            out -> {
                              out.writeByte(Command.NUMBER_MAP);
                              out.writeUTF("");
                              out.writeInt(TypedEncoding.MAX_MAP_SIZE + 1);
                            }))));
    assertEquals("Invalid map size: " + (TypedEncoding.MAX_MAP_SIZE + 1), tooBig.getMessage());
    IOException negative =
        assertThrows(
            IOException.class,
            () ->
                WireIO.read(
                    input(
                        bytes(
                            out -> {
                              out.writeByte(Command.NUMBER_MAP);
                              out.writeUTF("");
                              out.writeInt(-1);
                            }))));
    assertEquals("Invalid map size: -1", negative.getMessage());
  }

  @Test
  void stringMapDataCommand() throws Exception {
    Map<String, String> src = new HashMap<>();
    src.put("k", "v");
    StringMapDataCommand s = new StringMapDataCommand("props", src);
    assertEquals(Command.STRING_MAP, s.getType());
    assertFalse(s.isUrgent());
    src.put("k2", "v2");
    assertEquals(Collections.singletonMap("k", "v"), s.getData(), "constructor copies the map");
    assertArrayEquals(
        bytes(
            out -> {
              out.writeByte(Command.STRING_MAP);
              out.writeUTF("props");
              out.writeInt(1);
              out.writeUTF("k");
              out.writeUTF("v");
            }),
        bytes(out -> WireIO.write(out, s)));
    StringMapDataCommand empty = new StringMapDataCommand(null, null);
    assertEquals(Collections.emptyMap(), empty.getData());
    assertArrayEquals(
        bytes(
            out -> {
              out.writeByte(Command.STRING_MAP);
              out.writeUTF("");
              out.writeInt(0);
            }),
        bytes(out -> WireIO.write(out, empty)));
    assertEquals(Collections.emptyMap(), new StringMapDataCommand().getData());

    StringMapDataCommand back =
        (StringMapDataCommand) roundTrip(new StringMapDataCommand("p", src));
    assertEquals(src, back.getData());
    assertEquals("p", back.getName());

    assertEquals(lines("props", "k = v"), print(s));
    assertEquals("", print(empty));
    assertEquals(
        lines("k = v"), print(new StringMapDataCommand("", Collections.singletonMap("k", "v"))));

    // no size limit check on read: a negative size reads as an empty map
    StringMapDataCommand neg =
        (StringMapDataCommand)
            WireIO.read(
                input(
                    bytes(
                        out -> {
                          out.writeByte(Command.STRING_MAP);
                          out.writeUTF("n");
                          out.writeInt(-5);
                        })));
    assertEquals(Collections.emptyMap(), neg.getData());
  }

  // --------------------------------------------------------- grid command

  private static List<Object[]> rows(Object[]... rows) {
    return new ArrayList<>(Arrays.asList(rows));
  }

  @Test
  void gridDataCommandConstructionAndWire() throws Exception {
    List<Object[]> data = rows(new Object[] {"a", 1}, new Object[] {null, 2.5d});
    List<String> cols = new ArrayList<>(Arrays.asList("name", null));
    GridDataCommand g = new GridDataCommand("grid", cols, data, "%s|%s");
    assertEquals(Command.GRID_DATA, g.getType());
    assertFalse(g.isUrgent());
    assertSame(data, g.getData());
    cols.add("extra");
    assertEquals(Arrays.asList("name", null), g.getColumnNames());
    assertNotSame(g.getColumnNames(), g.getColumnNames());
    assertArrayEquals(
        bytes(
            out -> {
              out.writeByte(Command.GRID_DATA);
              out.writeUTF("grid");
              out.writeUTF("%s|%s");
              out.writeInt(2);
              out.writeUTF("name");
              out.writeUTF("");
              out.writeInt(2);
              out.writeInt(2);
              TypedEncoding.writeCell(out, "a");
              TypedEncoding.writeCell(out, 1);
              out.writeInt(2);
              TypedEncoding.writeCell(out, null);
              TypedEncoding.writeCell(out, 2.5d);
            }),
        bytes(out -> WireIO.write(out, g)));
    assertArrayEquals(
        bytes(
            out -> {
              out.writeByte(Command.GRID_DATA);
              out.writeUTF("");
              out.writeUTF("");
              out.writeInt(0);
              out.writeInt(0);
            }),
        bytes(out -> WireIO.write(out, new GridDataCommand(null, null))));

    GridDataCommand back = (GridDataCommand) roundTrip(g);
    assertEquals("grid", back.getName());
    assertEquals(Arrays.asList("name", null), back.getColumnNames());
    assertEquals(2, back.getData().size());
    assertArrayEquals(new Object[] {"a", 1}, back.getData().get(0));
    assertArrayEquals(new Object[] {null, 2.5d}, back.getData().get(1));

    GridDataCommand plain = (GridDataCommand) roundTrip(new GridDataCommand("p", rows()));
    assertEquals(Collections.emptyList(), plain.getColumnNames());
    assertEquals(Collections.emptyList(), plain.getData());

    assertNull(new GridDataCommand().getData());
    assertNull(new GridDataCommand().getColumnNames());
    assertNull(new GridDataCommand("n", rows()).getColumnNames());
    assertNull(new GridDataCommand("n", rows(), "%s").getColumnNames());
    assertEquals(
        Collections.singletonList("c"),
        new GridDataCommand("n", Collections.singletonList("c"), rows()).getColumnNames());
  }

  @Test
  void gridReadLimits() {
    IOException rows =
        assertThrows(
            IOException.class,
            () ->
                WireIO.read(
                    input(
                        bytes(
                            out -> {
                              out.writeByte(Command.GRID_DATA);
                              out.writeUTF("");
                              out.writeUTF("");
                              out.writeInt(0);
                              out.writeInt(TypedEncoding.MAX_ROWS + 1);
                            }))));
    assertEquals("Invalid row count: " + (TypedEncoding.MAX_ROWS + 1), rows.getMessage());
    IOException cells =
        assertThrows(
            IOException.class,
            () ->
                WireIO.read(
                    input(
                        bytes(
                            out -> {
                              out.writeByte(Command.GRID_DATA);
                              out.writeUTF("");
                              out.writeUTF("");
                              out.writeInt(0);
                              out.writeInt(1);
                              out.writeInt(-1);
                            }))));
    assertEquals("Invalid cell count: -1", cells.getMessage());
  }

  @Test
  void gridPrintDefaultFormat() {
    GridDataCommand g =
        new GridDataCommand(
            "title",
            rows(
                new Object[] {"alpha", 1, 2.5d, true},
                null,
                new Object[] {"b", 12345, 0.25f, false}));
    String expected =
        "title"
            + NL
            + String.format("  %-5s  %5d  %8f  %-15s", "alpha", 1, 2.5d, true)
            + NL
            + String.format("  %-5s  %5d  %8f  %-15s", "b", 12345, 0.25f, false)
            + NL;
    assertEquals(expected, print(g));
  }

  @Test
  void gridPrintWidthStaysDefaultForEmptyColumn() {
    GridDataCommand g = new GridDataCommand(null, rows(new Object[] {"", 3L}));
    assertEquals(String.format("  %-50s  %1d", "", 3L) + NL, print(g));
  }

  @Test
  void gridPrintExplicitFormatAndMultiline() {
    GridDataCommand g = new GridDataCommand("", rows(new Object[] {"x\ny", 5}), "[%s] (%d)");
    assertEquals("[" + "\n\tx\n\ty\n" + "] (5)" + NL, print(g));
  }

  @Test
  void gridPrintNullDataPrintsNothing() {
    assertEquals("", print(new GridDataCommand("name", null)));
  }

  @Test
  void gridPrintMultilineDefaultFormat() {
    GridDataCommand g = new GridDataCommand(null, rows(new Object[] {"ab\ncd"}));
    assertEquals(String.format("  %-5s", "\n\tab\n\tcd\n") + NL, print(g));
  }

  // ---------------------------------------------------------------- WireIO

  @Test
  void wireIoVersionAndErrors() throws Exception {
    assertEquals(1, WireIO.VERSION);
    IOException unknown =
        assertThrows(IOException.class, () -> WireIO.read(input(bytes(out -> out.writeByte(99)))));
    assertEquals("invalid command: 99", unknown.getMessage());
    IOException hb =
        assertThrows(
            IOException.class,
            () -> WireIO.read(input(bytes(out -> out.writeByte(Command.HEARTBEAT)))));
    assertEquals("invalid command: 18", hb.getMessage());

    ByteArrayOutputStream bos = new ByteArrayOutputStream();
    ObjectOutputStream oos = new ObjectOutputStream(bos);
    oos.flush();
    int before = bos.size();
    IOException refused =
        assertThrows(IOException.class, () -> WireIO.write(oos, new HeartbeatCommand()));
    assertEquals("HEARTBEAT is only supported by the v2 protocol", refused.getMessage());
    oos.flush();
    assertEquals(before, bos.size(), "nothing written");
  }

  @Test
  void wireIoReadsEveryV1Type() throws Exception {
    Map<Byte, Class<?>> expected = new HashMap<>();
    expected.put(Command.ERROR, ErrorCommand.class);
    expected.put(Command.EVENT, EventCommand.class);
    expected.put(Command.EXIT, ExitCommand.class);
    expected.put(Command.INSTRUMENT, InstrumentCommand.class);
    expected.put(Command.MESSAGE, MessageCommand.class);
    expected.put(Command.RENAME, RenameCommand.class);
    expected.put(Command.STATUS, StatusCommand.class);
    expected.put(Command.NUMBER_MAP, NumberMapDataCommand.class);
    expected.put(Command.STRING_MAP, StringMapDataCommand.class);
    expected.put(Command.NUMBER, NumberDataCommand.class);
    expected.put(Command.GRID_DATA, GridDataCommand.class);
    expected.put(Command.RETRANSFORMATION_START, RetransformationStartNotification.class);
    expected.put(Command.RETRANSFORM_CLASS, RetransformClassNotification.class);
    expected.put(Command.SET_PARAMS, SetSettingsCommand.class);
    expected.put(Command.LIST_PROBES, ListProbesCommand.class);
    expected.put(Command.DISCONNECT, DisconnectCommand.class);
    expected.put(Command.RECONNECT, ReconnectCommand.class);
    expected.put(Command.LIST_FAILED_EXTENSIONS, ListFailedExtensionsCommand.class);
    for (Map.Entry<Byte, Class<?>> e : expected.entrySet()) {
      // the type byte followed by zeros: every reader takes them as empty strings, zero counts
      // and zero numbers, which is enough to see which class the dispatcher picked
      byte type = e.getKey();
      Command back =
          WireIO.read(
              input(
                  bytes(
                      out -> {
                        out.writeByte(type);
                        out.write(new byte[256]);
                      })));
      assertEquals(e.getValue(), back.getClass(), "type " + type);
      assertEquals(type, back.getType());
    }
  }

  static final class CountingOutput extends ObjectOutputStream {
    int flushes;

    CountingOutput() throws IOException {
      super(new ByteArrayOutputStream());
    }

    @Override
    public void flush() throws IOException {
      flushes++;
      super.flush();
    }
  }

  @Test
  void wireIoFlushesOnlyUrgentCommands() throws Exception {
    CountingOutput out = new CountingOutput();
    int start = out.flushes;
    WireIO.write(out, new NumberDataCommand("n", 1));
    assertEquals(start, out.flushes);
    WireIO.write(out, new ExitCommand(0));
    assertEquals(start + 1, out.flushes);
  }

  // ------------------------------------------------------------ API surface

  private static String sig(Member m) {
    int mod = m.getModifiers() & ~Modifier.TRANSIENT; // varargs bit on methods
    StringBuilder sb = new StringBuilder();
    if (Modifier.isPublic(mod)) {
      sb.append("public ");
    } else if (Modifier.isProtected(mod)) {
      sb.append("protected ");
    } else if (Modifier.isPrivate(mod)) {
      return null;
    } else {
      sb.append("package ");
    }
    if (Modifier.isStatic(mod)) {
      sb.append("static ");
    }
    if (Modifier.isFinal(mod)) {
      sb.append("final ");
    }
    if (Modifier.isAbstract(mod)) {
      sb.append("abstract ");
    }
    if (m instanceof Field) {
      sb.append(((Field) m).getType().getSimpleName()).append(' ').append(m.getName());
    } else if (m instanceof Method) {
      Method me = (Method) m;
      sb.append(me.getReturnType().getSimpleName()).append(' ').append(me.getName());
      params(sb, me.getParameterTypes());
    } else {
      sb.append("<init>");
      params(sb, ((Constructor<?>) m).getParameterTypes());
    }
    return sb.toString();
  }

  private static void params(StringBuilder sb, Class<?>[] ps) {
    sb.append('(');
    for (int i = 0; i < ps.length; i++) {
      if (i > 0) {
        sb.append(',');
      }
      sb.append(ps[i].getSimpleName());
    }
    sb.append(')');
  }

  private static TreeSet<String> surface(Class<?> c) {
    TreeSet<String> s = new TreeSet<>();
    List<Member> ms = new ArrayList<>();
    ms.addAll(Arrays.asList(c.getDeclaredFields()));
    ms.addAll(Arrays.asList(c.getDeclaredMethods()));
    ms.addAll(Arrays.asList(c.getDeclaredConstructors()));
    for (Member m : ms) {
      if (m.isSynthetic()) {
        continue;
      }
      String g = sig(m);
      if (g != null) {
        s.add(g);
      }
    }
    return s;
  }

  private static void assertSurface(Class<?> c, String... expected) {
    assertEquals(new TreeSet<>(Arrays.asList(expected)), surface(c), c.getSimpleName());
  }

  @Test
  void classShapes() {
    assertTrue(Modifier.isAbstract(Command.class.getModifiers()));
    assertTrue(Modifier.isPublic(Command.class.getModifiers()));
    assertEquals(Object.class, Command.class.getSuperclass());
    assertEquals(2, Command.class.getInterfaces().length);
    assertTrue(Serializable.class.isAssignableFrom(Command.class));
    assertTrue(ClientMessage.class.isAssignableFrom(Command.class));
    assertTrue(CommandListener.class.isInterface());
    assertTrue(Modifier.isAbstract(DataCommand.class.getModifiers()));
    assertEquals(Command.class, DataCommand.class.getSuperclass());
    assertEquals(
        new TreeSet<>(Collections.singletonList("PrintableCommand")),
        names(DataCommand.class.getInterfaces()));
    for (Class<?> c : new Class<?>[] {EventCommand.class, ExitCommand.class, RenameCommand.class}) {
      assertEquals(Command.class, c.getSuperclass());
      assertEquals(0, c.getInterfaces().length);
      assertFalse(Modifier.isFinal(c.getModifiers()));
      assertFalse(Modifier.isAbstract(c.getModifiers()));
    }
    for (Class<?> c :
        new Class<?>[] {
          NumberDataCommand.class,
          NumberMapDataCommand.class,
          StringMapDataCommand.class,
          GridDataCommand.class
        }) {
      assertEquals(DataCommand.class, c.getSuperclass());
      assertEquals(0, c.getInterfaces().length);
      assertFalse(Modifier.isFinal(c.getModifiers()));
    }
    assertTrue(WireIO.class.isAnnotationPresent(Deprecated.class));
    assertEquals(Object.class, WireIO.class.getSuperclass());
  }

  private static TreeSet<String> names(Class<?>[] cs) {
    TreeSet<String> s = new TreeSet<>();
    for (Class<?> c : cs) {
      s.add(c.getSimpleName());
    }
    return s;
  }

  @Test
  void apiSurface() {
    assertSurface(
        Command.class,
        "public static final byte ERROR",
        "public static final byte EVENT",
        "public static final byte EXIT",
        "public static final byte INSTRUMENT",
        "public static final byte MESSAGE",
        "public static final byte RENAME",
        "public static final byte STATUS",
        "public static final byte NUMBER_MAP",
        "public static final byte STRING_MAP",
        "public static final byte NUMBER",
        "public static final byte GRID_DATA",
        "public static final byte RETRANSFORMATION_START",
        "public static final byte RETRANSFORM_CLASS",
        "public static final byte SET_PARAMS",
        "public static final byte LIST_PROBES",
        "public static final byte DISCONNECT",
        "public static final byte RECONNECT",
        "public static final byte LIST_FAILED_EXTENSIONS",
        "public static final byte HEARTBEAT",
        "public static final byte FIRST_COMMAND",
        "public static final byte LAST_COMMAND",
        "public static final Command NULL",
        "protected byte type",
        "protected <init>(byte)",
        "protected <init>(byte,boolean)",
        "protected abstract void write(ObjectOutput)",
        "protected abstract void read(ObjectInput)",
        "public final byte getType()",
        "public final boolean isUrgent()",
        "package final void setUrgent()");
    assertSurface(CommandListener.class, "public abstract void onCommand(Command)");
    assertSurface(
        DataCommand.class,
        "protected String name",
        "public <init>(byte,String,boolean)",
        "public String getName()");
    assertSurface(
        EventCommand.class,
        "public <init>(String)",
        "protected <init>()",
        "protected void write(ObjectOutput)",
        "protected void read(ObjectInput)",
        "public String getEvent()");
    assertSurface(
        ExitCommand.class,
        "public <init>(int)",
        "protected <init>()",
        "protected void write(ObjectOutput)",
        "protected void read(ObjectInput)",
        "public int getExitCode()");
    assertSurface(
        RenameCommand.class,
        "public <init>(String)",
        "protected <init>()",
        "protected void write(ObjectOutput)",
        "protected void read(ObjectInput)",
        "public String getNewName()");
    assertSurface(
        NumberDataCommand.class,
        "public <init>()",
        "public <init>(String,Number)",
        "public void print(PrintWriter)",
        "public Number getValue()",
        "protected void write(ObjectOutput)",
        "protected void read(ObjectInput)");
    assertSurface(
        NumberMapDataCommand.class,
        "public <init>()",
        "public <init>(String,Map)",
        "public Map getData()",
        "public void print(PrintWriter)",
        "protected void write(ObjectOutput)",
        "protected void read(ObjectInput)");
    assertSurface(
        StringMapDataCommand.class,
        "public <init>()",
        "public <init>(String,Map)",
        "public Map getData()",
        "public void print(PrintWriter)",
        "protected void write(ObjectOutput)",
        "protected void read(ObjectInput)");
    assertSurface(
        GridDataCommand.class,
        "public <init>()",
        "public <init>(String,List)",
        "public <init>(String,List,String)",
        "public <init>(String,List,List)",
        "public <init>(String,List,List,String)",
        "public List getData()",
        "public List getColumnNames()",
        "public void print(PrintWriter)",
        "protected void write(ObjectOutput)",
        "protected void read(ObjectInput)");
    assertSurface(
        WireIO.class,
        "public static final int VERSION",
        "public static Command read(ObjectInput)",
        "public static void write(ObjectOutput,Command)");
  }

  @Test
  void checkedExceptionsOfReadAndWrite() throws Exception {
    assertEquals(
        Arrays.asList(IOException.class),
        Arrays.asList(
            Command.class.getDeclaredMethod("write", ObjectOutput.class).getExceptionTypes()));
    assertEquals(
        new TreeSet<>(Arrays.asList("ClassNotFoundException", "IOException")),
        names(Command.class.getDeclaredMethod("read", ObjectInput.class).getExceptionTypes()));
    assertEquals(
        Arrays.asList(IOException.class),
        Arrays.asList(
            CommandListener.class.getMethod("onCommand", Command.class).getExceptionTypes()));
    assertEquals(
        Arrays.asList(IOException.class),
        Arrays.asList(WireIO.class.getMethod("read", ObjectInput.class).getExceptionTypes()));
    assertEquals(
        Arrays.asList(IOException.class),
        Arrays.asList(
            WireIO.class
                .getMethod("write", ObjectOutput.class, Command.class)
                .getExceptionTypes()));
  }
}
