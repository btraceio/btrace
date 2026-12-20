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
