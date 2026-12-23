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
import static org.junit.jupiter.api.Assertions.assertTrue;

import org.junit.jupiter.api.Test;

class RuntimeInfoServiceImplTest {
  @Test
  void pidComesFromTheRuntime() throws Exception {
    RecordingContext ctx = new RecordingContext();
    RuntimeInfoServiceImpl s = new RuntimeInfoServiceImpl();
    s.initialize(ctx);
    assertEquals(4242, s.getpid());
    ctx.pid = -1;
    assertEquals(-1, s.getpid());
    ctx.pid = Integer.MAX_VALUE + 1L;
    assertEquals(-1, s.getpid());
  }

  @Test
  void numbers() {
    RuntimeInfoServiceImpl s = new RuntimeInfoServiceImpl();
    assertEquals(Runtime.getRuntime().availableProcessors(), s.availableProcessors());
    assertTrue(s.vmUptime() >= 0);
    assertTrue(s.vmStartTime() > 0);
    assertTrue(s.processCPUTime() >= -1);
    assertTrue(s.currentThreadCpuTime() >= -1);
    assertTrue(s.currentThreadUserTime() >= -1);
  }
}
