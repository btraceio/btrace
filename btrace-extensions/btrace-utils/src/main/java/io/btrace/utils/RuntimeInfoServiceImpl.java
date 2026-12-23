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

import com.sun.management.OperatingSystemMXBean;
import io.btrace.core.extensions.Extension;
import java.lang.management.ManagementFactory;
import java.lang.management.ThreadMXBean;

/** Process-level numbers of the traced JVM, obtained from the platform management beans. */
public final class RuntimeInfoServiceImpl extends Extension implements RuntimeInfoService {

  @Override
  public int getpid() {
    long pid = getContext().processId();
    if (pid < 0 || pid > Integer.MAX_VALUE) {
      return -1;
    }
    return (int) pid;
  }

  @Override
  public int availableProcessors() {
    return Runtime.getRuntime().availableProcessors();
  }

  @Override
  public long vmUptime() {
    return ManagementFactory.getRuntimeMXBean().getUptime();
  }

  @Override
  public long vmStartTime() {
    return ManagementFactory.getRuntimeMXBean().getStartTime();
  }

  @Override
  public double systemLoadAverage() {
    return ManagementFactory.getOperatingSystemMXBean().getSystemLoadAverage();
  }

  @Override
  public long processCPUTime() {
    Object os = ManagementFactory.getOperatingSystemMXBean();
    if (os instanceof OperatingSystemMXBean) {
      return ((OperatingSystemMXBean) os).getProcessCpuTime();
    }
    return -1L;
  }

  @Override
  public long currentThreadCpuTime() {
    ThreadMXBean threads = ManagementFactory.getThreadMXBean();
    if (threads.isCurrentThreadCpuTimeSupported()) {
      return threads.getCurrentThreadCpuTime();
    }
    return -1L;
  }

  @Override
  public long currentThreadUserTime() {
    ThreadMXBean threads = ManagementFactory.getThreadMXBean();
    if (threads.isCurrentThreadCpuTimeSupported()) {
      return threads.getCurrentThreadUserTime();
    }
    return -1L;
  }
}
