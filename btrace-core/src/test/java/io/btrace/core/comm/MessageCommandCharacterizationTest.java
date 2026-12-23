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
import static org.junit.jupiter.api.Assertions.assertNull;
import static org.junit.jupiter.api.Assertions.assertThrows;
import static org.junit.jupiter.api.Assertions.assertTrue;

import java.io.ByteArrayInputStream;
import java.io.ByteArrayOutputStream;
import java.io.IOException;
import java.io.ObjectInputStream;
import java.io.ObjectOutput;
import java.io.ObjectOutputStream;
import java.io.PrintWriter;
import java.io.StringWriter;
import java.io.Writer;
import java.lang.reflect.Modifier;
import java.nio.charset.StandardCharsets;
import java.text.SimpleDateFormat;
import java.util.Date;
import org.junit.jupiter.api.Test;

/** Pins the shape, wire layout and printed form of {@link MessageCommand}. */
class MessageCommandCharacterizationTest {

  interface Body {
    void write(ObjectOutput out) throws IOException;
  }

  private static byte[] bytes(Body b) throws IOException {
    ByteArrayOutputStream bos = new ByteArrayOutputStream();
    try (ObjectOutputStream out = new ObjectOutputStream(bos)) {
      b.write(out);
    }
    return bos.toByteArray();
  }

  private static MessageCommand read(byte[] data) throws Exception {
    MessageCommand m = new MessageCommand();
    try (ObjectInputStream in = new ObjectInputStream(new ByteArrayInputStream(data))) {
      m.read(in);
    }
    return m;
  }

  @Test
  void shape() throws Exception {
    assertTrue(Modifier.isPublic(MessageCommand.class.getModifiers()));
    assertFalse(Modifier.isFinal(MessageCommand.class.getModifiers()));
    assertEquals(DataCommand.class, MessageCommand.class.getSuperclass());
    assertTrue(Modifier.isProtected(MessageCommand.class.getDeclaredConstructor().getModifiers()));
    assertTrue(
        Modifier.isProtected(
            MessageCommand.class.getDeclaredMethod("write", ObjectOutput.class).getModifiers()));
  }

  @Test
  void constructors() {
    MessageCommand a = new MessageCommand(42L, "x");
    assertEquals(Command.MESSAGE, a.getType());
    assertEquals(42L, a.getTime());
    assertEquals("x", a.getMessage());
    assertFalse(a.isUrgent());
    assertNull(a.getName());
    MessageCommand b = new MessageCommand(7L, "y", true);
    assertTrue(b.isUrgent());
    assertEquals(7L, b.getTime());
    MessageCommand c = new MessageCommand("z");
    assertEquals(0L, c.getTime());
    assertFalse(c.isUrgent());
    assertTrue(new MessageCommand("u", true).isUrgent());
    MessageCommand d = new MessageCommand();
    assertNull(d.getMessage());
    assertEquals(0L, d.getTime());
    assertFalse(d.isUrgent());
    assertNull(MessageCommand.terminated(null));
    assertNull(MessageCommand.line(null).getMessage());
    assertEquals(System.lineSeparator(), MessageCommand.terminated(""));
  }

  @Test
  void wireLayout() throws Exception {
    byte[] text = "h\u00e9".getBytes(StandardCharsets.UTF_8);
    byte[] expected =
        bytes(
            out -> {
              out.writeBoolean(true);
              out.writeLong(99L);
              out.writeInt(text.length);
              out.write(text);
            });
    assertArrayEquals(expected, bytes(new MessageCommand(99L, "h\u00e9", true)::write));
    byte[] empty =
        bytes(
            out -> {
              out.writeBoolean(false);
              out.writeLong(0L);
              out.writeInt(0);
            });
    assertArrayEquals(empty, bytes(new MessageCommand(0L, null)::write));
    assertArrayEquals(empty, bytes(new MessageCommand(0L, "")::write));
  }

  @Test
  void readBack() throws Exception {
    MessageCommand m = read(bytes(new MessageCommand(99L, "h\u00e9", true)::write));
    assertEquals(99L, m.getTime());
    assertEquals("h\u00e9", m.getMessage());
    assertTrue(m.isUrgent());
    MessageCommand n = read(bytes(new MessageCommand(0L, null)::write));
    assertEquals("", n.getMessage());
    assertFalse(n.isUrgent());
  }

  @Test
  void aShortBodyFails() throws Exception {
    byte[] data =
        bytes(
            out -> {
              out.writeBoolean(false);
              out.writeLong(0L);
              out.writeInt(10);
              out.write(new byte[] {65, 66});
            });
    IOException e = assertThrows(IOException.class, () -> read(data));
    assertEquals("Unexpected end of stream", e.getMessage());
  }

  private static final class Flushes extends Writer {
    final StringBuilder sb = new StringBuilder();
    int flushes;

    @Override
    public void write(char[] c, int off, int len) {
      sb.append(c, off, len);
    }

    @Override
    public void flush() {
      flushes++;
    }

    @Override
    public void close() {}
  }

  @Test
  void printing() {
    long t = 1_700_000_123_456L;
    Flushes w = new Flushes();
    PrintWriter pw = new PrintWriter(w);
    new MessageCommand(t, "msg").print(pw);
    assertEquals(
        new SimpleDateFormat("HH:mm:ss:SSS").format(new Date(t)) + " : msg", w.sb.toString());
    assertEquals(0, w.flushes);
    new MessageCommand(0L, "u", true).print(pw);
    assertEquals(1, w.flushes);
    assertTrue(w.sb.toString().endsWith(" : msgu"));

    StringWriter sw = new StringWriter();
    PrintWriter p2 = new PrintWriter(sw);
    new MessageCommand(t, null).print(p2);
    new MessageCommand(0L, null).print(p2);
    p2.flush();
    assertEquals(new SimpleDateFormat("HH:mm:ss:SSS").format(new Date(t)) + " : ", sw.toString());
  }
}
