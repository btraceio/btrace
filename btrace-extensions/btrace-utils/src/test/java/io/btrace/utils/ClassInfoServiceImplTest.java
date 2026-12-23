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
package io.btrace.utils;

import static org.junit.jupiter.api.Assertions.assertEquals;
import static org.junit.jupiter.api.Assertions.assertFalse;
import static org.junit.jupiter.api.Assertions.assertNull;
import static org.junit.jupiter.api.Assertions.assertSame;
import static org.junit.jupiter.api.Assertions.assertThrows;
import static org.junit.jupiter.api.Assertions.assertTrue;

import java.lang.reflect.Modifier;
import org.junit.jupiter.api.Test;

class ClassInfoServiceImplTest {
  /** Neither hashCode nor equals may be called. */
  static final class AppValue {
    @Override
    public boolean equals(Object o) {
      throw new AssertionError("application equals ran");
    }

    @Override
    public int hashCode() {
      throw new AssertionError("application hashCode ran");
    }
  }

  private final ClassInfoServiceImpl s = new ClassInfoServiceImpl();

  @Test
  void metadata() {
    assertSame(String.class, s.classOf("x"));
    assertNull(s.classOf(null));
    assertEquals("java.lang.String", s.name(String.class));
    assertTrue(Modifier.isFinal(s.accessFlags(String.class)));
    assertTrue(s.isAssignableFrom(CharSequence.class, String.class));
    assertTrue(s.isInstance(CharSequence.class, "x"));
    assertSame(Object.class, s.getSuperclass(String.class));
    assertTrue(s.isInterface(CharSequence.class));
    assertTrue(s.isArray(int[].class));
    assertTrue(s.isPrimitive(int.class));
    assertSame(int.class, s.getComponentType(int[].class));
    assertFalse(s.isArray(String.class));
    assertThrows(IllegalArgumentException.class, () -> s.name(null));
  }

  @Test
  void hashNeverRunsApplicationCode() {
    assertEquals("abc".hashCode(), s.hash("abc"));
    assertEquals(0, s.hash(null));
    AppValue v = new AppValue();
    assertEquals(System.identityHashCode(v), s.hash(v));
  }
}
