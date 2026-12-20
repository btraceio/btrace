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

import io.btrace.core.extensions.Permission;
import io.btrace.core.extensions.ServiceDescriptor;
import java.lang.management.MemoryUsage;
import org.jetbrains.annotations.Nullable;

/** Heap, memory pool and garbage collection information of the traced JVM. */
@ServiceDescriptor(permissions = {Permission.MEMORY_INFO})
public interface MemoryService {
  /** {@link Runtime#freeMemory()}. */
  long freeMemory();

  /** {@link Runtime#totalMemory()}. */
  long totalMemory();

  /** {@link Runtime#maxMemory()}. */
  long maxMemory();

  /** Current heap usage. */
  @Nullable
  MemoryUsage heapUsage();

  /** Current non-heap usage. */
  @Nullable
  MemoryUsage nonHeapUsage();

  /** {@link MemoryUsage#getInit()}. */
  long init(MemoryUsage usage);

  /** {@link MemoryUsage#getCommitted()}. */
  long committed(MemoryUsage usage);

  /** {@link MemoryUsage#getMax()}. */
  long max(MemoryUsage usage);

  /** {@link MemoryUsage#getUsed()}. */
  long used(MemoryUsage usage);

  /** The approximate number of objects pending finalization. */
  long finalizationCount();

  /** The accumulated collection time of all garbage collectors, in milliseconds. */
  long getTotalGcTime();

  /**
   * One line per memory pool, formatted with {@code format} from the pool's name, max, used,
   * committed and init sizes; {@code null} means {@code "%1$s;%2$d;%3$d;%4$d;%5$d"}.
   */
  String getMemoryPoolUsage(String format);
}
