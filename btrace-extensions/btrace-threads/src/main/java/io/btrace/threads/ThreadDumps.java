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

import java.lang.management.LockInfo;
import java.lang.management.MonitorInfo;
import java.lang.management.ThreadInfo;
import java.lang.management.ThreadMXBean;
import java.util.ArrayList;
import java.util.Collections;
import java.util.Comparator;
import java.util.List;
import java.util.Map;

/** Formats what the JVM reports about its threads as text for the BTrace console. */
final class ThreadDumps {
  private static final String INDENT = "    ";

  private ThreadDumps() {}

  /**
   * Returns a text dump of the stacks of all live threads, ordered by thread id.
   *
   * @param maxFrames the maximum number of frames listed per thread; 0 or negative lists all
   * @param noteOmitted whether to add a line noting how many frames were left out
   * @return the dump, or the empty string if there are no threads
   */
  static String allStacks(int maxFrames, boolean noteOmitted) {
    Map<Thread, StackTraceElement[]> traces = Thread.getAllStackTraces();
    if (traces == null || traces.isEmpty()) {
      return "";
    }
    List<Map.Entry<Thread, StackTraceElement[]>> entries =
        new ArrayList<Map.Entry<Thread, StackTraceElement[]>>(traces.entrySet());
    Collections.sort(
        entries,
        new Comparator<Map.Entry<Thread, StackTraceElement[]>>() {
          @Override
          public int compare(
              Map.Entry<Thread, StackTraceElement[]> a, Map.Entry<Thread, StackTraceElement[]> b) {
            long x = a.getKey().getId();
            long y = b.getKey().getId();
            return x < y ? -1 : (x == y ? 0 : 1);
          }
        });
    String nl = System.lineSeparator();
    StringBuilder sb = new StringBuilder();
    for (Map.Entry<Thread, StackTraceElement[]> entry : entries) {
      sb.append(entry.getKey().toString()).append(nl);
      sb.append(nl);
      StackTraceElement[] frames = entry.getValue();
      int total = frames == null ? 0 : frames.length;
      int shown = (maxFrames > 0 && maxFrames < total) ? maxFrames : total;
      for (int i = 0; i < shown; i++) {
        sb.append('\t').append(String.valueOf(frames[i])).append(nl);
      }
      int omitted = total - shown;
      if (omitted > 0 && noteOmitted) {
        sb.append('\t').append(omitted).append(" more frame(s) ...").append(nl);
      }
      sb.append(nl);
    }
    return sb.toString();
  }

  /**
   * Returns a report of the deadlocked threads, or {@code null} when there is nothing to report.
   *
   * @param bean the thread management bean to query
   * @param withStacks whether to include each thread's stack and the monitors it holds
   * @return the report, or {@code null}
   */
  static String deadlocks(ThreadMXBean bean, boolean withStacks) {
    if (!bean.isSynchronizerUsageSupported()) {
      return null;
    }
    long[] ids = bean.findDeadlockedThreads();
    if (ids == null || ids.length == 0) {
      return null;
    }
    ThreadInfo[] infos = bean.getThreadInfo(ids, true, true);
    if (infos == null) {
      return null;
    }
    String nl = System.lineSeparator();
    StringBuilder sb = new StringBuilder();
    boolean any = false;
    for (ThreadInfo ti : infos) {
      if (ti == null) {
        continue;
      }
      any = true;
      sb.append("Thread \"")
          .append(ti.getThreadName())
          .append("\" (id ")
          .append(ti.getThreadId())
          .append(") ")
          .append(ti.getThreadState());
      if (ti.getLockName() != null) {
        sb.append(", waiting on ").append(ti.getLockName());
      }
      if (ti.isSuspended()) {
        sb.append(", suspended");
      }
      if (ti.isInNative()) {
        sb.append(", in native code");
      }
      sb.append(nl);
      if (ti.getLockOwnerName() != null) {
        sb.append(INDENT)
            .append("lock held by \"")
            .append(ti.getLockOwnerName())
            .append("\" (id ")
            .append(ti.getLockOwnerId())
            .append(")")
            .append(nl);
      }
      if (withStacks) {
        StackTraceElement[] stack = ti.getStackTrace();
        MonitorInfo[] monitors = ti.getLockedMonitors();
        if (stack != null) {
          for (int d = 0; d < stack.length; d++) {
            sb.append(INDENT).append("at ").append(String.valueOf(stack[d])).append(nl);
            if (monitors != null) {
              for (MonitorInfo m : monitors) {
                if (m != null && m.getLockedStackDepth() == d) {
                  sb.append(INDENT).append("  holds ").append(m.toString()).append(nl);
                }
              }
            }
          }
        }
      }
      LockInfo[] syncs = ti.getLockedSynchronizers();
      if (syncs == null || syncs.length == 0) {
        sb.append(INDENT).append("holds no ownable synchronizers").append(nl);
      } else {
        sb.append(INDENT)
            .append("holds ")
            .append(syncs.length)
            .append(" ownable synchronizer(s):")
            .append(nl);
        for (LockInfo li : syncs) {
          sb.append(INDENT).append("  ").append(String.valueOf(li)).append(nl);
        }
      }
      sb.append(nl);
    }
    return any ? sb.toString() : null;
  }
}
