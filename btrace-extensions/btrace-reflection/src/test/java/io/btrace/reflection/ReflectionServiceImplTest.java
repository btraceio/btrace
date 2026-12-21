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
import static org.junit.jupiter.api.Assertions.assertNull;
import static org.junit.jupiter.api.Assertions.assertSame;
import static org.junit.jupiter.api.Assertions.assertThrows;
import static org.junit.jupiter.api.Assertions.assertTrue;

import java.lang.reflect.Modifier;
import org.junit.jupiter.api.Test;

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
}
