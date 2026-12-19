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
package io.btrace.jvmstat;

import static org.junit.jupiter.api.Assertions.assertEquals;
import static org.junit.jupiter.api.Assertions.assertThrows;
import static org.junit.jupiter.api.Assertions.assertTrue;

import java.util.concurrent.atomic.AtomicInteger;
import org.junit.jupiter.api.Test;

/** {@code @Export} counters: their types, initial values and reuse across redeployments. */
class PerfCountersImplTest {
  // the JDK cannot free a perf counter, so every test uses names of its own
  private static final AtomicInteger SEQ = new AtomicInteger();

  private final PerfCountersImpl perf = new PerfCountersImpl();

  private static String name(String what) {
    return "btrace.test/PerfCountersImplTest." + what + SEQ.incrementAndGet();
  }

  @Test
  void initialValuesReadBackInTheirOwnType() {
    String f = name("f");
    String d = name("d");
    String z = name("z");
    String c = name("c");
    perf.newPerfCounter(2.5f, f, "F");
    perf.newPerfCounter(-1.25d, d, "D");
    perf.newPerfCounter(Boolean.TRUE, z, "Z");
    perf.newPerfCounter('x', c, "C");

    assertEquals(2.5f, perf.getPerfFloat(f));
    assertEquals(-1.25d, perf.getPerfDouble(d));
    assertEquals(1, perf.getPerfInt(z));
    assertEquals('x', perf.getPerfInt(c));
  }

  @Test
  void doubleCounterRoundTrips() {
    String d = name("d");
    perf.newPerfCounter(null, d, "D");
    perf.putPerfDouble(Math.PI, d);
    assertEquals(Math.PI, perf.getPerfDouble(d));
  }

  @Test
  void redeployedProbeReusesItsCounterAndResetsIt() {
    String n = name("n");
    perf.newPerfCounter(1L, n, "J");
    perf.putPerfLong(99L, n);
    perf.newPerfCounter(5L, n, "J");
    assertEquals(5L, perf.getPerfLong(n));
  }

  @Test
  void counterThatChangedKindIsRefusedClearly() {
    String n = name("n");
    perf.newPerfCounter("text", n, "Ljava/lang/String;");
    IllegalStateException e =
        assertThrows(IllegalStateException.class, () -> perf.newPerfCounter(7L, n, "J"));
    assertTrue(e.getMessage().contains("already exists as a string"), e.getMessage());
    assertEquals("text", perf.getPerfString(n));
  }

  @Test
  void missingCounterIsReportedByName() {
    String n = name("missing");
    IllegalStateException e = assertThrows(IllegalStateException.class, () -> perf.getPerfLong(n));
    assertTrue(e.getMessage().contains(n), e.getMessage());
  }

  @Test
  void longStringIsCutAtACharacterBoundary() {
    String n = name("s");
    perf.newPerfCounter(null, n, "Ljava/lang/String;");
    StringBuilder sb = new StringBuilder();
    for (int i = 0; i < 300; i++) {
      sb.append('\u00e9'); // two bytes in UTF-8
    }
    perf.putPerfString(sb.toString(), n);

    String read = perf.getPerfString(n);
    assertTrue(read.length() > 100 && read.length() < 300, "length " + read.length());
    // a split sequence would decode to U+FFFD
    for (char ch : read.toCharArray()) {
      assertEquals('\u00e9', ch);
    }
  }
}
