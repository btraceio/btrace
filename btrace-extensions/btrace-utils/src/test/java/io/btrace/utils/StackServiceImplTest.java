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
import static org.junit.jupiter.api.Assertions.assertTrue;

import org.junit.jupiter.api.Test;
import stackcaller.Caller;

class StackServiceImplTest {
  private final RecordingContext ctx = new RecordingContext();

  private StackServiceImpl service() throws Exception {
    StackServiceImpl s = new StackServiceImpl();
    s.initialize(ctx);
    return s;
  }

  @Test
  void stackStartsAtTheCaller() throws Exception {
    String stack = new Caller().stack(service());
    String first = stack.split(System.lineSeparator())[0];
    assertTrue(first.startsWith("\t" + Caller.class.getName() + ".stack("), first);
    assertEquals(2, stack.split(System.lineSeparator()).length);
  }

  @Test
  void zeroFramesIsNothing() throws Exception {
    StackServiceImpl s = service();
    assertEquals("", s.jstackStr(0));
    s.jstack(0);
    assertTrue(ctx.sent.isEmpty());
  }

  @Test
  void printsThrowableWithCauses() throws Exception {
    StackServiceImpl s = service();
    Exception cause = new IllegalStateException("inner");
    Exception top = new RuntimeException("outer", cause);
    String text = s.jstackStr(top);
    assertTrue(text.startsWith(top.toString() + System.lineSeparator()));
    assertTrue(text.contains("Caused by: " + cause));
    assertFalse(text.contains("more frame(s)"));
    s.jstack(top, 1);
    String sent = (String) ctx.sent.get(0);
    assertTrue(sent.contains("more frame(s) ..."));
    assertFalse(sent.endsWith(System.lineSeparator()));
    assertNull(s.jstackStr((Throwable) null));
  }

  @Test
  void threadState() throws Exception {
    StackServiceImpl s = service();
    assertEquals(Thread.State.RUNNABLE, s.threadState(Thread.currentThread()));
    Object lock = new Object();
    synchronized (lock) {
      assertTrue(s.holdsLock(lock));
    }
    assertFalse(s.holdsLock(null));
    assertFalse(s.isInteruppted());
  }
}
