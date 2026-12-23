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

import io.btrace.core.extensions.Extension;
import java.lang.management.GarbageCollectorMXBean;
import java.lang.management.ManagementFactory;
import java.lang.management.MemoryPoolMXBean;
import java.lang.management.MemoryUsage;

/** Implementation of {@link MemoryService}. */
public final class MemoryServiceImpl extends Extension implements MemoryService {
  private static final String DEFAULT_POOL_FORMAT = "%1$s;%2$d;%3$d;%4$d;%5$d";

  @Override
  public long freeMemory() {
    return Runtime.getRuntime().freeMemory();
  }

  @Override
  public long totalMemory() {
    return Runtime.getRuntime().totalMemory();
  }

  @Override
  public long maxMemory() {
    return Runtime.getRuntime().maxMemory();
  }

  @Override
  public MemoryUsage heapUsage() {
    return ManagementFactory.getMemoryMXBean().getHeapMemoryUsage();
  }

  @Override
  public MemoryUsage nonHeapUsage() {
    return ManagementFactory.getMemoryMXBean().getNonHeapMemoryUsage();
  }

  @Override
  public long init(MemoryUsage usage) {
    return usage.getInit();
  }

  @Override
  public long committed(MemoryUsage usage) {
    return usage.getCommitted();
  }

  @Override
  public long max(MemoryUsage usage) {
    return usage.getMax();
  }

  @Override
  public long used(MemoryUsage usage) {
    return usage.getUsed();
  }

  @Override
  public long finalizationCount() {
    return ManagementFactory.getMemoryMXBean().getObjectPendingFinalizationCount();
  }

  @Override
  public long getTotalGcTime() {
    long total = 0;
    for (GarbageCollectorMXBean gc : ManagementFactory.getGarbageCollectorMXBeans()) {
      long time = gc.getCollectionTime();
      if (time > 0) {
        total += time;
      }
    }
    return total;
  }

  @Override
  public String getMemoryPoolUsage(String format) {
    String fmt = format == null ? DEFAULT_POOL_FORMAT : format;
    StringBuilder out = new StringBuilder();
    for (MemoryPoolMXBean pool : ManagementFactory.getMemoryPoolMXBeans()) {
      MemoryUsage usage = pool.getUsage();
      out.append(
              String.format(
                  fmt,
                  pool.getName(),
                  usage.getMax(),
                  usage.getUsed(),
                  usage.getCommitted(),
                  usage.getInit()))
          .append('\n');
    }
    return out.toString();
  }
}
