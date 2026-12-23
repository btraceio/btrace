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
package io.btrace.threads;

import static org.junit.jupiter.api.Assertions.assertEquals;
import static org.junit.jupiter.api.Assertions.assertFalse;
import static org.junit.jupiter.api.Assertions.assertNotNull;
import static org.junit.jupiter.api.Assertions.assertNull;
import static org.junit.jupiter.api.Assertions.assertTrue;

import java.lang.management.ManagementFactory;
import java.lang.management.ThreadMXBean;
import java.lang.reflect.Proxy;
import java.util.concurrent.CountDownLatch;
import java.util.concurrent.TimeUnit;
import org.junit.jupiter.api.Test;

class ThreadDumpsTest {
  private static final String NL = System.lineSeparator();

  @Test
  void dumpsEveryThreadInIdOrder() throws Exception {
    CountDownLatch done = new CountDownLatch(1);
    Thread later = new Thread(() -> await(done), "dump-later");
    later.setDaemon(true);
    later.start();
    try {
      String dump = ThreadDumps.allStacks(-1, true);
      Thread me = Thread.currentThread();
      int mine = dump.indexOf(me.toString() + NL + NL);
      int theirs = dump.indexOf(later.toString() + NL + NL);
      assertTrue(mine >= 0, dump);
      assertTrue(theirs >= 0, dump);
      assertEquals(me.getId() < later.getId(), mine < theirs);
      // a frame may carry a module or loader prefix, such as app//
      assertTrue(dump.contains("ThreadDumpsTest.dumpsEveryThreadInIdOrder("), dump);
      assertFalse(dump.contains("more frame(s)"), dump);
    } finally {
      done.countDown();
    }
  }

  @Test
  void limitsFramesAndNotesTheRest() {
    String noted = ThreadDumps.allStacks(1, true);
    assertTrue(noted.contains(" more frame(s) ..." + NL), noted);
    String quiet = ThreadDumps.allStacks(1, false);
    assertFalse(quiet.contains("more frame(s)"), quiet);
  }

  @Test
  void nothingToReportWithoutDeadlockSupportOrDeadlocks() {
    assertNull(ThreadDumps.deadlocks(bean(false), true));
    assertNull(ThreadDumps.deadlocks(bean(true), true));
  }

  @Test
  void reportsADeadlock() throws Exception {
    Object a = new Object();
    Object b = new Object();
    CountDownLatch bothHold = new CountDownLatch(2);
    Thread first = deadlocking("deadlock-first", a, b, bothHold);
    Thread second = deadlocking("deadlock-second", b, a, bothHold);
    first.start();
    second.start();
    ThreadMXBean threads = ManagementFactory.getThreadMXBean();
    String report = null;
    for (int i = 0; i < 200 && report == null; i++) {
      report = ThreadDumps.deadlocks(threads, true);
      if (report == null) {
        Thread.sleep(25);
      }
    }
    assertNotNull(report);
    assertTrue(
        report.contains("Thread \"deadlock-first\" (id " + first.getId() + ") BLOCKED"), report);
    assertTrue(report.contains(", waiting on "), report);
    assertTrue(
        report.contains("    lock held by \"deadlock-second\" (id " + second.getId() + ")"),
        report);
    assertTrue(report.contains("    at "), report);
    assertTrue(report.contains("      holds "), report);
    assertTrue(report.contains("    holds no ownable synchronizers" + NL), report);

    String brief = ThreadDumps.deadlocks(threads, false);
    assertFalse(brief.contains("    at "), brief);
  }

  private static Thread deadlocking(
      String name, Object mine, Object theirs, CountDownLatch bothHold) {
    Thread t =
        new Thread(
            () -> {
              synchronized (mine) {
                bothHold.countDown();
                await(bothHold);
                synchronized (theirs) {
                  bothHold.countDown();
                }
              }
            },
            name);
    // never ends; daemon so that the test JVM can exit
    t.setDaemon(true);
    return t;
  }

  private static void await(CountDownLatch latch) {
    try {
      latch.await(30, TimeUnit.SECONDS);
    } catch (InterruptedException e) {
      Thread.currentThread().interrupt();
    }
  }

  private static ThreadMXBean bean(boolean supported) {
    return (ThreadMXBean)
        Proxy.newProxyInstance(
            ThreadDumpsTest.class.getClassLoader(),
            new Class<?>[] {ThreadMXBean.class},
            (proxy, method, args) -> {
              if (method.getName().equals("isSynchronizerUsageSupported")) {
                return supported;
              }
              if (method.getName().equals("findDeadlockedThreads")) {
                return null;
              }
              throw new AssertionError("unexpected call: " + method.getName());
            });
  }
}
