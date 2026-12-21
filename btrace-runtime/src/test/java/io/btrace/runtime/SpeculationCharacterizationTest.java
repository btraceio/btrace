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
package io.btrace.runtime;

import static org.junit.jupiter.api.Assertions.assertEquals;
import static org.junit.jupiter.api.Assertions.assertSame;
import static org.junit.jupiter.api.Assertions.assertThrows;
import static org.junit.jupiter.api.Assertions.assertTrue;

import io.btrace.core.comm.Command;
import io.btrace.core.comm.ExitCommand;
import io.btrace.core.comm.MessageCommand;
import java.util.ArrayList;
import java.util.List;
import org.junit.jupiter.api.Test;

/**
 * Pins the behaviour of the per-runtime speculative buffers: ids, where commands go, commit,
 * discard and overflow. The shutdown interleavings are covered by {@link
 * BTraceRuntimeImplBaseTest}.
 */
class SpeculationCharacterizationTest {
  private final BTraceRuntimeImplBase.SpeculativeQueueManager manager =
      new BTraceRuntimeImplBase.SpeculativeQueueManager();
  private final CommandQueue result = new CommandQueue(1 << 17);

  private static List<Command> drain(CommandQueue queue) {
    List<Command> out = new ArrayList<>();
    if (queue.sizeForTest() > 0) {
      queue.drain(out::add, idle -> idle, () -> queue.sizeForTest() > 0);
    }
    return out;
  }

  private static List<String> texts(List<Command> cmds) {
    List<String> out = new ArrayList<>();
    for (Command c : cmds) {
      out.add(
          c instanceof MessageCommand ? ((MessageCommand) c).getMessage() : "type " + c.getType());
    }
    return out;
  }

  private void send(String msg) {
    manager.send(new MessageCommand(msg), result);
  }

  @Test
  void idsStartAtZeroAndCountUp() {
    assertEquals(0, manager.speculation());
    assertEquals(1, manager.speculation());
    assertEquals(2, manager.speculation());
    assertEquals(3, manager.speculativeQueueCountForTest());
    assertEquals(0, new BTraceRuntimeImplBase.SpeculativeQueueManager().speculation());
  }

  @Test
  void withoutSpeculationCommandsGoStraightToTheResult() {
    send("a");
    send("b");
    assertEquals(List.of("a", "b"), texts(drain(result)));
  }

  @Test
  void speculatedCommandsWaitForCommit() {
    int id = manager.speculation();
    manager.speculate(id);
    send("a");
    send("b");
    assertEquals(0, result.sizeForTest());
    manager.commit(id, result);
    assertEquals(List.of("a", "b"), texts(drain(result)));
    assertEquals(0, manager.speculativeQueueCountForTest());
    send("after");
    assertEquals(List.of("after"), texts(drain(result)));
  }

  @Test
  void discardDropsTheBuffer() {
    int id = manager.speculation();
    manager.speculate(id);
    send("a");
    manager.discard(id);
    assertEquals(0, result.sizeForTest());
    assertEquals(0, manager.speculativeQueueCountForTest());
    send("after");
    assertEquals(List.of("after"), texts(drain(result)));
  }

  @Test
  void exitIsNeverBuffered() {
    int id = manager.speculation();
    manager.speculate(id);
    ExitCommand exit = new ExitCommand(2);
    manager.send(exit, result);
    send("a");
    List<Command> out = drain(result);
    assertEquals(1, out.size());
    assertSame(exit, out.get(0));
  }

  @Test
  void unknownIdsAreRejected() {
    RuntimeException e = assertThrows(RuntimeException.class, () -> manager.speculate(5));
    assertEquals("invalid speculative buffer id: 5", e.getMessage());
    assertEquals(RuntimeException.class, e.getClass());
    assertThrows(RuntimeException.class, () -> manager.commit(5, result));
    assertThrows(RuntimeException.class, () -> manager.discard(5));
    int id = manager.speculation();
    manager.commit(id, result);
    RuntimeException again = assertThrows(RuntimeException.class, () -> manager.commit(id, result));
    assertEquals("invalid speculative buffer id: " + id, again.getMessage());
    assertEquals(1, manager.speculation());
  }

  @Test
  void theCurrentBufferIsPerThread() throws Exception {
    int id = manager.speculation();
    manager.speculate(id);
    Thread other = new Thread(() -> send("other"));
    other.start();
    other.join();
    send("mine");
    assertEquals(List.of("other"), texts(drain(result)));
    manager.commit(id, result);
    assertEquals(List.of("mine"), texts(drain(result)));
  }

  @Test
  void committingAnotherIdStillEndsTheThreadsSpeculation() {
    int a = manager.speculation();
    int b = manager.speculation();
    manager.speculate(a);
    send("in a");
    manager.commit(b, result);
    send("direct");
    assertEquals(List.of("direct"), texts(drain(result)));
    assertEquals(1, manager.speculativeQueueCountForTest());
    manager.commit(a, result);
    assertEquals(List.of("in a"), texts(drain(result)));
  }

  @Test
  void speculatingAgainSwitchesBuffers() {
    int a = manager.speculation();
    int b = manager.speculation();
    manager.speculate(a);
    send("1");
    manager.speculate(b);
    send("2");
    manager.discard(b);
    manager.commit(a, result);
    assertEquals(List.of("1"), texts(drain(result)));
  }

  @Test
  void aBufferHolds32768Commands() {
    int id = manager.speculation();
    manager.speculate(id);
    for (int i = 0; i < 32768; i++) {
      send("m" + i);
    }
    manager.commit(id, result);
    List<String> out = texts(drain(result));
    assertEquals(32768, out.size());
    assertEquals("m0", out.get(0));
    assertEquals("m32767", out.get(32767));
  }

  @Test
  void overflowReplacesTheBufferWithOneMessage() {
    int id = manager.speculation();
    assertEquals(0, id);
    manager.speculate(id);
    for (int i = 0; i < 32770; i++) {
      send("m" + i);
    }
    manager.commit(id, result);
    assertEquals(
        List.of("speculative buffer overflow: 0" + System.lineSeparator(), "m32769"),
        texts(drain(result)));
  }

  @Test
  void clearEmptiesTheResultAndClosesTheManager() {
    send("queued");
    int id = manager.speculation();
    manager.speculate(id);
    manager.clear(result);
    assertEquals(0, result.sizeForTest());
    assertEquals(0, manager.speculativeQueueCountForTest());
    assertEquals(-1, manager.speculation());
    send("ignored");
    assertTrue(drain(result).isEmpty());
  }
}
