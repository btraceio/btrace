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
package io.btrace.reflection;

import static org.junit.jupiter.api.Assertions.assertEquals;
import static org.junit.jupiter.api.Assertions.assertFalse;
import static org.junit.jupiter.api.Assertions.assertNull;
import static org.junit.jupiter.api.Assertions.assertSame;
import static org.junit.jupiter.api.Assertions.assertThrows;
import static org.junit.jupiter.api.Assertions.assertTrue;

import java.lang.reflect.Field;
import java.lang.reflect.Modifier;
import java.util.AbstractList;
import org.junit.jupiter.api.Test;
import org.junit.jupiter.api.function.Executable;

class ReflectionServiceImplTest {
  enum Colour {
    RED
  }

  /** toString must never be called. */
  static final class Opaque {
    @Override
    public String toString() {
      throw new AssertionError("application toString ran");
    }
  }

  static class Base {
    private int hidden = 7;
    static long counter = 3;
  }

  static final class Sub extends Base {
    private final String label = "x";
    private Colour colour = Colour.RED;
    private Object nothing;
  }

  static final class Flat {
    private Opaque opaque = new Opaque();
  }

  static final class Empty {}

  static final class Prims {
    private boolean z = true;
    private byte b = -2;
    private char c = 'c';
    private short s = 300;
    private int i = 70000;
    private long j = 1L << 40;
    private float f = 1.5f;
    private double d = 2.25;
    private static boolean sz = true;
    private static byte sb = 11;
    private static char sc = 'S';
    private static short ss = 12;
    private static int si = 13;
    private static long sj = 1L << 41;
    private static float sf = 15.5f;
    private static double sd = 16.25;
    private static String so = "static";
  }

  /** A class whose superclass is a JDK class with an instance field. */
  static final class OwnList extends AbstractList<Object> {
    private int own = 1;

    @Override
    public Object get(int index) {
      throw new AssertionError("application code ran");
    }

    @Override
    public int size() {
      throw new AssertionError("application code ran");
    }
  }

  /** Whether this JVM lets reflection open a private field of a JDK class. */
  private static boolean jdkFieldOpens(Class<?> clazz, String name) throws Exception {
    Field f = clazz.getDeclaredField(name);
    try {
      f.setAccessible(true);
      return true;
    } catch (RuntimeException e) { // InaccessibleObjectException on Java 16+
      return false;
    }
  }

  private final RecordingContext ctx = new RecordingContext();

  private ReflectionServiceImpl service() throws Exception {
    ReflectionServiceImpl s = new ReflectionServiceImpl();
    s.initialize(ctx);
    return s;
  }

  @Test
  void findsPrivateAndInheritedFields() throws Exception {
    ReflectionServiceImpl s = service();
    Sub sub = new Sub();
    FieldRef hidden = s.field(Sub.class, "hidden");
    assertEquals("hidden", s.name(hidden));
    assertSame(Base.class, s.declaringClass(hidden));
    assertSame(int.class, s.type(hidden));
    assertTrue(Modifier.isPrivate(s.accessFlags(hidden)));
    assertEquals(7, s.getInt(hidden, sub));
    assertEquals(7L, s.getLong(hidden, sub), "int widens to long");
    assertEquals(7, s.getInt("hidden", sub));
    assertEquals("x", s.get("label", sub));
    assertEquals(3L, s.getLongStatic("counter", Sub.class));
    assertEquals(3L, s.getLong(s.field(Base.class, "counter")));
  }

  /** Probes that printed the {@code Field} from {@code BTraceUtils.field} print the same now. */
  @Test
  void fieldHandlePrintsLikeTheReflectField() throws Exception {
    FieldRef hidden = service().field(Sub.class, "hidden");
    assertEquals(Base.class.getDeclaredField("hidden").toString(), String.valueOf(hidden));
  }

  @Test
  void refusesWhatItCannotRead() throws Exception {
    ReflectionServiceImpl s = service();
    assertNull(s.field(Sub.class, "missing", false));
    assertThrows(IllegalArgumentException.class, () -> s.field(Sub.class, "missing"));
    assertThrows(IllegalArgumentException.class, () -> s.field(null, "x", false));
    FieldRef hidden = s.field(Sub.class, "hidden");
    IllegalArgumentException notStatic =
        assertThrows(IllegalArgumentException.class, () -> s.getInt(hidden));
    assertEquals("hidden is not a static field", notStatic.getMessage());
    assertThrows(IllegalArgumentException.class, () -> s.getInt(hidden, null));
    assertThrows(IllegalArgumentException.class, () -> s.getBoolean(hidden, new Sub()));
    assertThrows(IllegalArgumentException.class, () -> s.getIntStatic("hidden", Sub.class));
    assertThrows(IllegalArgumentException.class, () -> s.get(new FieldRef() {}, new Sub()));
    assertThrows(IllegalArgumentException.class, () -> s.get("hidden", null));
  }

  @Test
  void aMissingFieldIsNamedInTheError() throws Exception {
    ReflectionServiceImpl s = service();
    IllegalArgumentException byClass =
        assertThrows(IllegalArgumentException.class, () -> s.field(Sub.class, "notThere"));
    assertTrue(byClass.getMessage().contains("notThere"), byClass.getMessage());
    IllegalArgumentException byInstance =
        assertThrows(IllegalArgumentException.class, () -> s.getInt("notThere", new Sub()));
    assertTrue(byInstance.getMessage().contains("notThere"), byInstance.getMessage());
  }

  @Test
  void printsFieldsWithoutRunningApplicationCode() throws Exception {
    ReflectionServiceImpl s = service();
    s.printFields(new Sub());
    assertEquals("{label=x, colour=RED, nothing=null, hidden=7}", ctx.sent.get(0));
    s.printStaticFields(Base.class, true);
    assertEquals("{" + Base.class.getName() + ".counter=3}", ctx.sent.get(1));
    Flat flat = new Flat();
    s.printFields(flat);
    String text = (String) ctx.sent.get(2);
    assertTrue(
        text.startsWith("{opaque=" + Opaque.class.getName() + "@")
            && text.endsWith(Integer.toHexString(System.identityHashCode(flat.opaque)) + "}"),
        text);
    s.printFields(new Empty());
    assertEquals("{}", ctx.sent.get(3));
    assertThrows(IllegalArgumentException.class, () -> s.printFields(null));
  }

  @Test
  void readsEveryPrimitiveTypeFromAnInstance() throws Exception {
    ReflectionServiceImpl r = service();
    Prims p = new Prims();
    assertTrue(r.getBoolean(r.field(Prims.class, "z"), p));
    assertTrue(r.getBoolean("z", p));
    assertEquals((byte) -2, r.getByte(r.field(Prims.class, "b"), p));
    assertEquals((byte) -2, r.getByte("b", p));
    assertEquals('c', r.getChar(r.field(Prims.class, "c"), p));
    assertEquals('c', r.getChar("c", p));
    assertEquals((short) 300, r.getShort(r.field(Prims.class, "s"), p));
    assertEquals((short) 300, r.getShort("s", p));
    assertEquals(70000, r.getInt(r.field(Prims.class, "i"), p));
    assertEquals(70000, r.getInt("i", p));
    assertEquals(1L << 40, r.getLong(r.field(Prims.class, "j"), p));
    assertEquals(1L << 40, r.getLong("j", p));
    assertEquals(1.5f, r.getFloat(r.field(Prims.class, "f"), p), 0.0f);
    assertEquals(1.5f, r.getFloat("f", p), 0.0f);
    assertEquals(2.25, r.getDouble(r.field(Prims.class, "d"), p), 0.0);
    assertEquals(2.25, r.getDouble("d", p), 0.0);
    assertEquals(Integer.valueOf(70000), r.get(r.field(Prims.class, "i"), p), "boxed");
    assertEquals(Boolean.TRUE, r.get("z", p));
  }

  @Test
  void readsEveryPrimitiveTypeFromAClass() throws Exception {
    ReflectionServiceImpl r = service();
    assertTrue(r.getBoolean(r.field(Prims.class, "sz")));
    assertTrue(r.getBoolean(r.field(Prims.class, "sz"), null));
    assertTrue(r.getBooleanStatic("sz", Prims.class));
    assertEquals((byte) 11, r.getByte(r.field(Prims.class, "sb")));
    assertEquals((byte) 11, r.getByte(r.field(Prims.class, "sb"), null));
    assertEquals((byte) 11, r.getByteStatic("sb", Prims.class));
    assertEquals('S', r.getChar(r.field(Prims.class, "sc")));
    assertEquals('S', r.getChar(r.field(Prims.class, "sc"), null));
    assertEquals('S', r.getCharStatic("sc", Prims.class));
    assertEquals((short) 12, r.getShort(r.field(Prims.class, "ss")));
    assertEquals((short) 12, r.getShort(r.field(Prims.class, "ss"), null));
    assertEquals((short) 12, r.getShortStatic("ss", Prims.class));
    assertEquals(13, r.getInt(r.field(Prims.class, "si")));
    assertEquals(13, r.getInt(r.field(Prims.class, "si"), null));
    assertEquals(13, r.getIntStatic("si", Prims.class));
    assertEquals(1L << 41, r.getLong(r.field(Prims.class, "sj")));
    assertEquals(1L << 41, r.getLong(r.field(Prims.class, "sj"), null));
    assertEquals(1L << 41, r.getLongStatic("sj", Prims.class));
    assertEquals(15.5f, r.getFloat(r.field(Prims.class, "sf")), 0.0f);
    assertEquals(15.5f, r.getFloat(r.field(Prims.class, "sf"), null), 0.0f);
    assertEquals(15.5f, r.getFloatStatic("sf", Prims.class), 0.0f);
    assertEquals(16.25, r.getDouble(r.field(Prims.class, "sd")), 0.0);
    assertEquals(16.25, r.getDouble(r.field(Prims.class, "sd"), null), 0.0);
    assertEquals(16.25, r.getDoubleStatic("sd", Prims.class), 0.0);
    assertEquals("static", r.get(r.field(Prims.class, "so")));
    assertEquals("static", r.get(r.field(Prims.class, "so"), null));
    assertEquals("static", r.getStatic("so", Prims.class));
    FieldRef so = r.field(Prims.class, "so");
    assertEquals("so", r.name(so));
    assertSame(String.class, r.type(so));
    assertSame(Prims.class, r.declaringClass(so));
    assertTrue(Modifier.isStatic(r.accessFlags(so)) && Modifier.isPrivate(r.accessFlags(so)));
  }

  @Test
  void primitiveGettersWidenLikeField() throws Exception {
    ReflectionServiceImpl r = service();
    Prims p = new Prims();
    assertEquals((short) -2, r.getShort("b", p));
    assertEquals(-2, r.getInt("b", p));
    assertEquals(-2L, r.getLong("b", p));
    assertEquals(-2f, r.getFloat("b", p), 0.0f);
    assertEquals(-2d, r.getDouble("b", p), 0.0);
    assertEquals('c', r.getInt("c", p));
    assertEquals('c', r.getLong("c", p));
    assertEquals('c', r.getFloat("c", p), 0.0f);
    assertEquals('c', r.getDouble("c", p), 0.0);
    assertEquals(300, r.getInt("s", p));
    assertEquals(300L, r.getLong("s", p));
    assertEquals(70000d, r.getDouble("i", p), 0.0);
    assertEquals(70000f, r.getFloat("i", p), 0.0f);
    assertEquals((float) (1L << 40), r.getFloat("j", p), 0.0f);
    assertEquals((double) (1L << 40), r.getDouble("j", p), 0.0);
    assertEquals(1.5, r.getDouble("f", p), 0.0);
    assertEquals(13L, r.getLongStatic("si", Prims.class));
  }

  @Test
  void primitiveGettersRefuseNarrowingAndOtherTypes() throws Exception {
    ReflectionServiceImpl r = service();
    Prims p = new Prims();
    assertThrows(IllegalArgumentException.class, () -> r.getByte("i", p));
    assertThrows(IllegalArgumentException.class, () -> r.getShort("i", p));
    assertThrows(IllegalArgumentException.class, () -> r.getShort("c", p), "char is not short");
    assertThrows(IllegalArgumentException.class, () -> r.getChar("b", p), "byte is not char");
    assertThrows(IllegalArgumentException.class, () -> r.getInt("j", p));
    assertThrows(IllegalArgumentException.class, () -> r.getLong("f", p));
    assertThrows(IllegalArgumentException.class, () -> r.getFloat("d", p));
    assertThrows(IllegalArgumentException.class, () -> r.getBoolean("i", p));
    assertThrows(IllegalArgumentException.class, () -> r.getInt("z", p));
    assertThrows(IllegalArgumentException.class, () -> r.getDouble("z", p));
    assertThrows(IllegalArgumentException.class, () -> r.getIntStatic("so", Prims.class));
    assertThrows(
        IllegalArgumentException.class, () -> r.get(r.field(Prims.class, "i"), "not a Prims"));
  }

  /** An instance field read without an instance fails as IllegalArgumentException, every type. */
  @Test
  void anInstanceFieldWithoutAnInstanceIsRefused() throws Exception {
    ReflectionServiceImpl r = service();
    FieldRef z = r.field(Prims.class, "z");
    FieldRef b = r.field(Prims.class, "b");
    FieldRef c = r.field(Prims.class, "c");
    FieldRef s = r.field(Prims.class, "s");
    FieldRef i = r.field(Prims.class, "i");
    FieldRef j = r.field(Prims.class, "j");
    FieldRef f = r.field(Prims.class, "f");
    FieldRef d = r.field(Prims.class, "d");
    Executable[] reads = {
      () -> r.get(i, null),
      () -> r.getBoolean(z, null),
      () -> r.getByte(b, null),
      () -> r.getChar(c, null),
      () -> r.getShort(s, null),
      () -> r.getInt(i, null),
      () -> r.getLong(j, null),
      () -> r.getFloat(f, null),
      () -> r.getDouble(d, null)
    };
    for (Executable read : reads) {
      IllegalArgumentException e = assertThrows(IllegalArgumentException.class, read);
      assertTrue(e.getCause() instanceof NullPointerException, String.valueOf(e.getCause()));
    }
    Executable[] statics = {
      () -> r.get(i),
      () -> r.getBoolean(z),
      () -> r.getByte(b),
      () -> r.getChar(c),
      () -> r.getShort(s),
      () -> r.getLong(j),
      () -> r.getFloat(f),
      () -> r.getDouble(d),
      () -> r.getStatic("i", Prims.class),
      () -> r.getBooleanStatic("z", Prims.class),
      () -> r.getByteStatic("b", Prims.class),
      () -> r.getCharStatic("c", Prims.class),
      () -> r.getShortStatic("s", Prims.class),
      () -> r.getLongStatic("j", Prims.class),
      () -> r.getFloatStatic("f", Prims.class),
      () -> r.getDoubleStatic("d", Prims.class)
    };
    for (Executable read : statics) {
      IllegalArgumentException e = assertThrows(IllegalArgumentException.class, read);
      assertTrue(e.getMessage().endsWith(" is not a static field"), e.getMessage());
    }
  }

  @Test
  void namesBadArguments() throws Exception {
    ReflectionServiceImpl r = service();
    IllegalArgumentException e =
        assertThrows(IllegalArgumentException.class, () -> r.field(null, "x"));
    assertEquals("class is null", e.getMessage());
    e = assertThrows(IllegalArgumentException.class, () -> r.field(Sub.class, null, false));
    assertEquals("field name is null", e.getMessage());
    e = assertThrows(IllegalArgumentException.class, () -> r.field(Sub.class, "missing"));
    assertEquals("cannot access field missing of " + Sub.class.getName(), e.getMessage());
    e = assertThrows(IllegalArgumentException.class, () -> r.name(null));
    assertEquals("not a field reference: null", e.getMessage());
    assertThrows(IllegalArgumentException.class, () -> r.accessFlags(null));
    assertThrows(IllegalArgumentException.class, () -> r.declaringClass(null));
    assertThrows(IllegalArgumentException.class, () -> r.type(null));
    assertThrows(IllegalArgumentException.class, () -> r.getStatic("x", null));
    assertThrows(IllegalArgumentException.class, () -> r.getDouble("d", null));
  }

  /** On Java 16+ a JDK class's private field cannot be opened: refused, or null if asked. */
  @Test
  void aFieldThatCannotBeOpenedIsRefused() throws Exception {
    ReflectionServiceImpl r = service();
    if (jdkFieldOpens(String.class, "value")) {
      FieldRef value = r.field(String.class, "value");
      assertSame(String.class, r.declaringClass(value));
      assertFalse(r.field(String.class, "value", false) == null);
    } else {
      IllegalArgumentException e =
          assertThrows(IllegalArgumentException.class, () -> r.field(String.class, "value"));
      assertEquals("cannot access field value of java.lang.String", e.getMessage());
      assertTrue(e.getCause() instanceof RuntimeException, String.valueOf(e.getCause()));
      assertNull(r.field(String.class, "value", false));
    }
  }

  @Test
  void printsWithAndWithoutClassNames() throws Exception {
    ReflectionServiceImpl r = service();
    r.printFields(new Base(), true);
    assertEquals("{" + Base.class.getName() + ".hidden=7}", ctx.sent.get(0));
    r.printStaticFields(Base.class);
    assertEquals("{counter=3}", ctx.sent.get(1));
    r.printStaticFields(Empty.class);
    assertEquals("{}", ctx.sent.get(2));
    IllegalArgumentException e =
        assertThrows(IllegalArgumentException.class, () -> r.printStaticFields(null));
    assertEquals("class is null", e.getMessage());
    e = assertThrows(IllegalArgumentException.class, () -> r.printFields(null, true));
    assertEquals("instance is null", e.getMessage());
    assertEquals(3, ctx.sent.size(), "nothing sent for refused calls");
  }

  /** A JDK superclass field that cannot be opened prints as ?, never failing the whole print. */
  @Test
  void printsAnUnreadableInheritedFieldAsQuestionMark() throws Exception {
    ReflectionServiceImpl r = service();
    r.printFields(new OwnList());
    String text = (String) ctx.sent.get(0);
    String modCount = jdkFieldOpens(AbstractList.class, "modCount") ? "0" : "?";
    assertTrue(text.startsWith("{own=1, "), text);
    assertTrue(text.contains("modCount=" + modCount), text);
  }
}
