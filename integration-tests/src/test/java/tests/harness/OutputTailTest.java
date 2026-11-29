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
package tests.harness;

import static org.junit.jupiter.api.Assertions.assertEquals;
import static org.junit.jupiter.api.Assertions.assertThrows;
import static org.junit.jupiter.api.Assertions.assertTrue;

import org.junit.jupiter.api.Test;

class OutputTailTest {

  @Test
  void keepsTheLastLinesInOrderAndCountsTheDroppedOnes() {
    OutputTail tail = new OutputTail(2);
    tail.add("out", "first");
    tail.add("err", "second");
    tail.add("out", "third");

    assertEquals(
        "target JVM output (last 2 lines; 1 earlier dropped):\nerr| second\nout| third",
        tail.render());
  }

  @Test
  void saysSoWhenTheTargetPrintedNothing() {
    assertEquals("target JVM output (last 0 lines):\n(no output)", new OutputTail(5).render());
  }

  @Test
  void attachesTheOutputToAFailureWithoutChangingIt() {
    OutputTail tail = new OutputTail(5);
    tail.add("out", "[main] WARN agent - handler skipped");
    AssertionError failure = new AssertionError("the handler did not run");

    tail.attachTo(failure);

    assertEquals("the handler did not run", failure.getMessage());
    assertEquals(1, failure.getSuppressed().length, "the output was not attached");
    String attached = failure.getSuppressed()[0].getMessage();
    assertTrue(
        attached.contains("out| [main] WARN agent - handler skipped"),
        "the attached output lacks the target's line: " + attached);
  }

  @Test
  void rejectsANonPositiveCapacity() {
    assertThrows(IllegalArgumentException.class, () -> new OutputTail(0));
  }
}
