```java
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
  /** Indentation used in deadlock reports. */
  private static final String PAD = "    ";

  /** Not instantiable. */
  private ThreadDumps() {}

  /**
   * Returns a text dump of the stacks of all live threads, ordered by thread id.
   *
   * @param maxFrames the maximum number of frames listed per thread; 0 or negative lists all
   * @param noteOmitted whether to add a line counting the frames left out
   * @return the dump, or the empty string if there are no threads
   */
  static String allStacks(int maxFrames, boolean noteOmitted) {
    String nl = System.lineSeparator();
    Map<Thread, StackTraceElement[]> byThread = Thread.getAllStackTraces();
    List<Thread> ordered = new ArrayList<Thread>(byThread.keySet());
    Collections.sort(
        ordered,
        new Comparator<Thread>() {
          @Override
          public int compare(Thread a, Thread b) {
            long x = a.getId();
            long y = b.getId();
            return x < y ? -1 : (x == y ? 0 : 1);
          }
        });
    StringBuilder out = new StringBuilder();
    for (Thread thread : ordered) {
      out.append(thread.toString()).append(nl);
      out.append(nl);
      StackTraceElement[] frames = byThread.get(thread);
      if (frames == null) {
        frames = new StackTraceElement[0];
      }
      int shown = frames.length;
      if (maxFrames > 0 && maxFrames < shown) {
        shown = maxFrames;
      }
      int hidden = frames.length - shown;
      for (int i = 0; i < shown; i++) {
        out.append('\t').append(frames[i].toString()).append(nl);
      }
      if (hidden > 0 && noteOmitted) {
        out.append('\t').append(hidden).append(" more frame(s) ...").append(nl);
      }
      out.append(nl);
    }
    return out.toString();
  }

  /**
   * Returns a report of the deadlocked threads, or {@code null} when there is nothing to report.
   *
   * @param bean the thread management bean to query
   * @param withStacks whether to include each thread's stack and held monitors
   * @return the report, or {@code null}
   */
  static String deadlocks(ThreadMXBean bean, boolean withStacks) {
    if (!bean.isSynchronizerUsageSupported()) {
      return null;
    }
    long[] stuck = bean.findDeadlockedThreads();
    if (stuck == null || stuck.length == 0) {
      return null;
    }
    ThreadInfo[] details = bean.getThreadInfo(stuck, true, true);
    if (details == null) {
      return null;
    }
    StringBuilder report = new StringBuilder();
    boolean reported = false;
    for (ThreadInfo info : details) {
      if (info != null) {
        describe(report, info, withStacks);
        reported = true;
      }
    }
    return reported ? report.toString() : null;
  }

  private static void describe(StringBuilder out, ThreadInfo info, boolean withStacks) {
    String nl = System.lineSeparator();
    out.append("Thread \"")
        .append(info.getThreadName())
        .append("\" (id ")
        .append(info.getThreadId())
        .append(") ")
        .append(info.getThreadState());
    if (info.getLockName() != null) {
      out.append(", waiting on ").append(info.getLockName());
    }
    if (info.isSuspended()) {
      out.append(", suspended");
    }
    if (info.isInNative()) {
      out.append(", in native code");
    }
    out.append(nl);
    if (info.getLockOwnerName() != null) {
      out.append(PAD)
          .append("lock held by \"")
          .append(info.getLockOwnerName())
          .append("\" (id ")
          .append(info.getLockOwnerId())
          .append(")")
          .append(nl);
    }
    if (withStacks) {
      StackTraceElement[] frames = info.getStackTrace();
      MonitorInfo[] held = info.getLockedMonitors();
      if (frames != null) {
        for (int depth = 0; depth < frames.length; depth++) {
          out.append(PAD).append("at ").append(frames[depth].toString()).append(nl);
          if (held != null) {
            for (MonitorInfo mon : held) {
              if (mon != null && mon.getLockedStackDepth() == depth) {
                out.append(PAD).append("  holds ").append(mon.toString()).append(nl);
              }
            }
          }
        }
      }
    }
    LockInfo[] syncs = info.getLockedSynchronizers();
    if (syncs == null || syncs.length == 0) {
      out.append(PAD).append("holds no ownable synchronizers").append(nl);
    } else {
      out.append(PAD)
          .append("holds ")
          .append(syncs.length)
          .append(" ownable synchronizer(s):")
          .append(nl);
      for (LockInfo sync : syncs) {
        out.append(PAD).append("  ").append(String.valueOf(sync)).append(nl);
      }
    }
    out.append(nl);
  }
}
```

- Threads are sorted with an anonymous `Comparator` comparing the `long` ids directly. I used this instead of `Long.compare` with a lambda; either works on Java 8.
- A `null` value from these sources is treated as empty instead of causing an exception:
  - a thread's frame array, the frame array or monitor array in `ThreadInfo`, and the synchronizer array;
  - a `null` array from `getThreadInfo`, which `deadlocks` reports as "nothing to report" (`null`);
  - a `null` synchronizer entry, which is printed as `null` via `String.valueOf`.
- `bean.isObjectMonitorUsageSupported()` is not checked, because the specification names only the synchronizer check. On a JVM without monitor-usage support, `getThreadInfo(ids, true, true)` would throw `UnsupportedOperationException`.
- The private constructor also has a short Javadoc comment.
