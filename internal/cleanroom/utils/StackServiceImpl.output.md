```java
package io.btrace.utils;

import io.btrace.core.extensions.Extension;
import java.util.Collections;
import java.util.IdentityHashMap;
import java.util.Set;

/** Provides the current thread's stack and state, and the stacks of throwables, to scripts. */
public final class StackServiceImpl extends Extension implements StackService {
  private static final String LS = System.lineSeparator();

  @Override
  public void jstack(int numFrames) {
    if (numFrames == 0) {
      return;
    }
    StringBuilder sb = new StringBuilder();
    appendFrames(sb, tracedStack(), numFrames, true);
    getContext().send(stripTrailingSeparator(sb));
  }

  @Override
  public String jstackStr(int numFrames) {
    if (numFrames == 0) {
      return "";
    }
    StringBuilder sb = new StringBuilder();
    appendFrames(sb, tracedStack(), numFrames, false);
    return sb.toString();
  }

  @Override
  public void jstack(Throwable t) {
    jstack(t, -1);
  }

  @Override
  public void jstack(Throwable t, int numFrames) {
    if (t == null) {
      getContext().send("null");
      return;
    }
    if (numFrames == 0) {
      return;
    }
    getContext().send(stripTrailingSeparator(formatThrowable(t, numFrames, true)));
  }

  @Override
  public String jstackStr(Throwable t) {
    return jstackStr(t, -1);
  }

  @Override
  public String jstackStr(Throwable t, int numFrames) {
    if (t == null) {
      return null;
    }
    if (numFrames == 0) {
      return "";
    }
    return formatThrowable(t, numFrames, false).toString();
  }

  @Override
  public Thread.State threadState(Thread t) {
    return t == null ? null : t.getState();
  }

  @Override
  public boolean holdsLock(Object o) {
    return o != null && Thread.holdsLock(o);
  }

  @Override
  public boolean isInteruppted() {
    return Thread.currentThread().isInterrupted();
  }

  private static StackTraceElement[] tracedStack() {
    StackTraceElement[] all = Thread.currentThread().getStackTrace();
    int start = 0;
    while (start < all.length && isSkipped(all[start].getClassName())) {
      start++;
    }
    StackTraceElement[] result = new StackTraceElement[all.length - start];
    System.arraycopy(all, start, result, 0, result.length);
    return result;
  }

  private static boolean isSkipped(String className) {
    return "java.lang.Thread".equals(className)
        || className.startsWith("io.btrace.")
        || className.startsWith("java.lang.invoke.")
        || className.startsWith("jdk.internal.")
        || className.startsWith("sun.reflect.");
  }

  private static StringBuilder formatThrowable(Throwable t, int numFrames, boolean noteOmission) {
    StringBuilder sb = new StringBuilder();
    Set<Throwable> seen = Collections.newSetFromMap(new IdentityHashMap<Throwable, Boolean>());
    sb.append(t.toString()).append(LS);
    appendFrames(sb, t.getStackTrace(), numFrames, noteOmission);
    seen.add(t);
    Throwable cause = t.getCause();
    while (cause != null && seen.add(cause)) {
      sb.append("Caused by: ").append(cause.toString()).append(LS);
      appendFrames(sb, cause.getStackTrace(), numFrames, noteOmission);
      cause = cause.getCause();
    }
    return sb;
  }

  private static void appendFrames(
      StringBuilder sb, StackTraceElement[] frames, int numFrames, boolean noteOmission) {
    if (frames == null) {
      frames = new StackTraceElement[0];
    }
    int shown = numFrames < 0 ? frames.length : Math.min(numFrames, frames.length);
    for (int i = 0; i < shown; i++) {
      sb.append('\t').append(String.valueOf(frames[i])).append(LS);
    }
    int omitted = frames.length - shown;
    if (noteOmission && omitted > 0) {
      sb.append('\t').append(omitted).append(" more frame(s) ...").append(LS);
    }
  }

  private static String stripTrailingSeparator(StringBuilder sb) {
    int len = sb.length();
    if (len >= LS.length() && sb.substring(len - LS.length()).equals(LS)) {
      sb.setLength(len - LS.length());
    }
    return sb.toString();
  }
}
```

- When the throwable is `null`, that check comes before the `n == 0` check. So `jstack(null, 0)` sends `null` and `jstackStr(null, 0)` returns `null`.
- If no frames remain after skipping, `jstack(int)` still sends once, and the text it sends is empty.
- The omission note is added only when at least one frame was actually left out.
- A `null` array from `getStackTrace()` is treated as an empty stack.
- Causes already printed are tracked by identity, not by `equals`. The top-level throwable counts as printed.
