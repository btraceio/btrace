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
import static org.junit.jupiter.api.Assertions.assertThrows;
import static org.junit.jupiter.api.Assertions.assertTrue;

import org.junit.jupiter.api.Test;

class NumbersServiceImplTest {
  private final NumbersServiceImpl n = new NumbersServiceImpl();

  @Test
  void boxesEveryPrimitive() {
    assertEquals(Boolean.TRUE, n.box(true));
    assertEquals(Byte.valueOf((byte) -7), n.box((byte) -7));
    assertEquals(Character.valueOf('q'), n.box('q'));
    assertEquals(Double.valueOf(1.5d), n.box(1.5d));
    assertEquals(Float.valueOf(2.5f), n.box(2.5f));
    assertEquals(Integer.valueOf(-3), n.box(-3));
    assertEquals(Long.valueOf(1L << 40), n.box(1L << 40));
    assertEquals(Short.valueOf((short) 300), n.box((short) 300));
  }

  @Test
  void unboxesEveryWrapper() {
    assertTrue(n.unbox(Boolean.TRUE));
    assertEquals((byte) -7, n.unbox(Byte.valueOf((byte) -7)));
    assertEquals('q', n.unbox(Character.valueOf('q')));
    assertEquals(1.5d, n.unbox(Double.valueOf(1.5d)), 0.0);
    assertEquals(2.5f, n.unbox(Float.valueOf(2.5f)), 0.0f);
    assertEquals(-3, n.unbox(Integer.valueOf(-3)));
    assertEquals(1L << 40, n.unbox(Long.valueOf(1L << 40)));
    assertEquals((short) 300, n.unbox(Short.valueOf((short) 300)));
  }

  @Test
  void mathFollowsTheJdk() {
    assertEquals(1.0, n.exp(0), 0.0);
    assertEquals(Math.E, n.exp(1), 1e-15);
    assertEquals(0.0, n.log(1), 0.0);
    assertEquals(1.0, n.log(Math.E), 1e-15);
    assertTrue(Double.isNaN(n.log(-1)));
    assertEquals(3.0, n.log10(1000), 0.0);
    assertEquals(Double.NEGATIVE_INFINITY, n.log10(0), 0.0);
  }

  @Test
  void classifiesInfinityAndNaN() {
    assertTrue(n.isInfinite(Double.POSITIVE_INFINITY));
    assertTrue(n.isInfinite(Double.NEGATIVE_INFINITY));
    assertFalse(n.isInfinite(Double.MAX_VALUE));
    assertFalse(n.isInfinite(Double.NaN));
    assertTrue(n.isInfinite(Float.POSITIVE_INFINITY));
    assertFalse(n.isInfinite(Float.MAX_VALUE));
    assertTrue(n.isNaN(Float.NaN));
    assertFalse(n.isNaN(1.0f));
    assertFalse(n.isNaN(Double.POSITIVE_INFINITY));
  }

  @Test
  void parsesEveryType() {
    assertTrue(n.parseBoolean("TRUE"));
    assertFalse(n.parseBoolean("yes"));
    assertFalse(n.parseBoolean(null));
    assertEquals((byte) -128, n.parseByte("-128"));
    assertEquals(0.25d, n.parseDouble("0.25"), 0.0);
    assertEquals(-1.5f, n.parseFloat("-1.5"), 0.0f);
    assertEquals(Integer.MIN_VALUE, n.parseInt("-2147483648"));
    assertEquals(Long.MAX_VALUE, n.parseLong("9223372036854775807"));
    assertEquals((short) 32767, n.parseShort("32767"));
  }

  @Test
  void refusesUnparsableNumbersLikeTheJdk() {
    assertThrows(NumberFormatException.class, () -> n.parseByte("128"));
    assertThrows(NumberFormatException.class, () -> n.parseShort("32768"));
    assertThrows(NumberFormatException.class, () -> n.parseInt("1.0"));
    assertThrows(NumberFormatException.class, () -> n.parseLong("x"));
    assertThrows(NumberFormatException.class, () -> n.parseDouble("one"));
    assertThrows(NumberFormatException.class, () -> n.parseFloat(""));
  }

  @Test
  void randomIsInTheUnitInterval() {
    for (int i = 0; i < 100; i++) {
      double r = n.random();
      assertTrue(r >= 0.0 && r < 1.0, String.valueOf(r));
    }
  }
}
