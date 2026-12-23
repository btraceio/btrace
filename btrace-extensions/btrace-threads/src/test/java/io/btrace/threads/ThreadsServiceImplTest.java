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
import static org.junit.jupiter.api.Assertions.assertTrue;

import java.lang.management.ManagementFactory;
import org.junit.jupiter.api.Test;

class ThreadsServiceImplTest {
  @Test
  void printsAndReturnsStacks() throws Exception {
    ThreadsServiceImpl threads = new ThreadsServiceImpl();
    RecordingContext ctx = new RecordingContext();
    threads.initialize(ctx);
    threads.jstackAll(2);
    assertTrue(((String) ctx.sent.get(0)).contains(Thread.currentThread().toString()));
    assertEquals("", threads.jstackAllStr(0));
    assertTrue(threads.jstackAllStr().contains(Thread.currentThread().toString()));
  }

  @Test
  void countsThreads() {
    ThreadsServiceImpl threads = new ThreadsServiceImpl();
    assertTrue(threads.threadCount() >= 1);
    assertTrue(threads.peakThreadCount() >= threads.daemonThreadCount());
    assertTrue(
        threads.totalStartedThreadCount()
            >= ManagementFactory.getThreadMXBean().getDaemonThreadCount());
  }
}
