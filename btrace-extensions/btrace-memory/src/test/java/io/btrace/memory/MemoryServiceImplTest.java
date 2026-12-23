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
package io.btrace.memory;

import static org.junit.jupiter.api.Assertions.assertEquals;
import static org.junit.jupiter.api.Assertions.assertTrue;

import java.lang.management.ManagementFactory;
import java.lang.management.MemoryUsage;
import org.junit.jupiter.api.Test;

class MemoryServiceImplTest {
  private final MemoryServiceImpl memory = new MemoryServiceImpl();

  @Test
  void runtimeAndUsageValues() {
    assertEquals(Runtime.getRuntime().maxMemory(), memory.maxMemory());
    MemoryUsage usage = new MemoryUsage(1, 2, 3, 4);
    assertEquals(1, memory.init(usage));
    assertEquals(2, memory.used(usage));
    assertEquals(3, memory.committed(usage));
    assertEquals(4, memory.max(usage));
    assertTrue(memory.heapUsage().getCommitted() > 0);
    assertTrue(memory.getTotalGcTime() >= 0);
  }

  @Test
  void poolUsageHasOneLinePerPool() {
    int pools = ManagementFactory.getMemoryPoolMXBeans().size();
    String text = memory.getMemoryPoolUsage(null);
    assertEquals(pools, text.split("\n").length);
    String first = ManagementFactory.getMemoryPoolMXBeans().get(0).getName();
    assertTrue(text.startsWith(first + ";"), text);
    assertTrue(memory.getMemoryPoolUsage("%1$s").startsWith(first + "\n"));
  }
}
