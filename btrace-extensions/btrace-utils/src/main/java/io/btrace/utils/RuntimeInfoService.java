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

import io.btrace.core.extensions.Permission;
import io.btrace.core.extensions.ServiceDescriptor;

/**
 * Process-level numbers of the traced JVM: no names, paths or contents, so no permission beyond
 * messaging.
 */
@ServiceDescriptor(permissions = {Permission.MESSAGING})
public interface RuntimeInfoService {
  /** The traced JVM's process id, or -1 if unknown. */
  int getpid();

  /** {@link Runtime#availableProcessors}. */
  int availableProcessors();

  /** Milliseconds since the JVM started. */
  long vmUptime();

  /** When the JVM started, in milliseconds since the epoch. */
  long vmStartTime();

  /**
   * How many tasks were runnable or waiting, averaged over one minute as the operating system
   * reports it; negative if it does not.
   */
  double systemLoadAverage();

  /**
   * Nanoseconds of processor time the whole JVM process has consumed so far; -1 if the JVM cannot
   * tell.
   */
  long processCPUTime();

  /** CPU time used by the current thread in nanoseconds, or -1 if unavailable. */
  long currentThreadCpuTime();

  /** User-mode CPU time used by the current thread in nanoseconds, or -1 if unavailable. */
  long currentThreadUserTime();
}
