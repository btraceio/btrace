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

import io.btrace.core.extensions.Extension;
import java.lang.management.ManagementFactory;
import java.lang.management.ThreadMXBean;

/** Implementation of {@link ThreadsService}. */
public final class ThreadsServiceImpl extends Extension implements ThreadsService {
  @Override
  public void jstackAll() {
    jstackAll(-1);
  }

  @Override
  public void jstackAll(int numFrames) {
    getContext().send(ThreadDumps.allStacks(numFrames, true));
  }

  @Override
  public String jstackAllStr() {
    return jstackAllStr(-1);
  }

  @Override
  public String jstackAllStr(int numFrames) {
    return numFrames == 0 ? "" : ThreadDumps.allStacks(numFrames, false);
  }

  @Override
  public void deadlocks() {
    deadlocks(true);
  }

  @Override
  public void deadlocks(boolean stackTrace) {
    String report = ThreadDumps.deadlocks(threads(), stackTrace);
    if (report != null) {
      getContext().send(report);
    }
  }

  @Override
  public long threadCount() {
    return threads().getThreadCount();
  }

  @Override
  public long peakThreadCount() {
    return threads().getPeakThreadCount();
  }

  @Override
  public long totalStartedThreadCount() {
    return threads().getTotalStartedThreadCount();
  }

  @Override
  public long daemonThreadCount() {
    return threads().getDaemonThreadCount();
  }

  private static ThreadMXBean threads() {
    return ManagementFactory.getThreadMXBean();
  }
}
