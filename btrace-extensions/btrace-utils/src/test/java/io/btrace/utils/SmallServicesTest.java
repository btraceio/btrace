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
import static org.junit.jupiter.api.Assertions.assertThrows;
import static org.junit.jupiter.api.Assertions.assertTrue;

import java.util.Arrays;
import org.junit.jupiter.api.Test;

class SmallServicesTest {
  @Test
  void text() {
    TextServiceImpl t = new TextServiceImpl();
    assertEquals(0, t.stricmp("A", "a"));
    assertEquals(2, t.strstr("abcd", "cd"));
    assertTrue(t.matches(t.regexp("a+"), "aaa"));
    Appendable b = t.newStringBuilder();
    t.append(b, "hello");
    assertEquals(5, t.length(b));
    assertThrows(IllegalArgumentException.class, () -> t.append(new StringBuilderLike(), "x"));
    assertEquals("ff", t.toHexString(255));
  }

  @Test
  void numbers() {
    NumbersServiceImpl n = new NumbersServiceImpl();
    assertEquals(Integer.valueOf(3), n.box(3));
    assertEquals(3L, n.unbox(Long.valueOf(3)));
    assertEquals(42, n.parseInt("42"));
    assertTrue(n.isNaN(Double.NaN));
    assertEquals(2.0, n.log10(100), 0.0);
  }

  @Test
  void speculationGoesToTheRuntime() throws Exception {
    RecordingContext ctx = new RecordingContext();
    SpeculationServiceImpl s = new SpeculationServiceImpl();
    s.initialize(ctx);
    int id = s.speculation();
    s.speculate(id);
    s.commit(id);
    s.discard(id);
    assertEquals(Arrays.asList("speculation", "speculate 7", "commit 7", "discard 7"), ctx.calls);
  }

  /** An application Appendable: must be refused. */
  static final class StringBuilderLike implements Appendable {
    @Override
    public Appendable append(CharSequence csq) {
      throw new AssertionError("application code ran");
    }

    @Override
    public Appendable append(CharSequence csq, int start, int end) {
      throw new AssertionError("application code ran");
    }

    @Override
    public Appendable append(char c) {
      throw new AssertionError("application code ran");
    }
  }
}
