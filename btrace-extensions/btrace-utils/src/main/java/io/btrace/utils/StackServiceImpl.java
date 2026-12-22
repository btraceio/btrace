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
import io.btrace.core.extensions.SafeValues;
import java.lang.invoke.MethodHandles;
import java.lang.invoke.MethodType;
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

  /**
   * The throwable and its causes, without running application code: each of {@code toString},
   * {@code getStackTrace} and {@code getCause} is called only when the throwable's class uses the
   * JDK's own implementation. An application exception that overrides {@code toString}, {@code
   * getMessage} or {@code getLocalizedMessage} is named by {@link SafeValues#identityStr}; one that
   * overrides {@code getStackTrace} or {@code getCause} is shown without its frames or causes.
   */
  private static StringBuilder formatThrowable(Throwable t, int numFrames, boolean noteOmission) {
    StringBuilder sb = new StringBuilder();
    Set<Throwable> seen = Collections.newSetFromMap(new IdentityHashMap<Throwable, Boolean>());
    sb.append(header(t)).append(LS);
    appendFramesOf(sb, t, numFrames, noteOmission);
    seen.add(t);
    Throwable cause = causeOf(t);
    while (cause != null && seen.add(cause)) {
      sb.append("Caused by: ").append(header(cause)).append(LS);
      appendFramesOf(sb, cause, numFrames, noteOmission);
      cause = causeOf(cause);
    }
    return sb;
  }

  private static String header(Throwable t) {
    if (jdkImplementation(t, "toString", String.class)
        && jdkImplementation(t, "getLocalizedMessage", String.class)
        && jdkImplementation(t, "getMessage", String.class)) {
      return t.toString();
    }
    return SafeValues.identityStr(t) + " (its message is read only through btrace-appaccess)";
  }

  private static void appendFramesOf(
      StringBuilder sb, Throwable t, int numFrames, boolean noteOmission) {
    if (jdkImplementation(t, "getStackTrace", StackTraceElement[].class)) {
      appendFrames(sb, t.getStackTrace(), numFrames, noteOmission);
    } else {
      sb.append("\t(frames not shown: ").append(t.getClass().getName());
      sb.append(" overrides getStackTrace)").append(LS);
    }
  }

  private static Throwable causeOf(Throwable t) {
    return jdkImplementation(t, "getCause", Throwable.class) ? t.getCause() : null;
  }

  /**
   * Whether calling the no-argument method {@code name} on {@code t} runs a JDK class's
   * implementation. Answered from a method handle, which names the class whose implementation a
   * call would run without running it or loading any class. A class the JDK loaded has only JDK
   * implementations; an application class the handle cannot be made for, one that is not public,
   * counts as overriding.
   */
  private static boolean jdkImplementation(Throwable t, String name, Class<?> returnType) {
    if (t.getClass().getClassLoader() == null) {
      return true;
    }
    MethodHandles.Lookup lookup = MethodHandles.lookup();
    try {
      Class<?> declaring =
          lookup
              .revealDirect(
                  lookup.findVirtual(t.getClass(), name, MethodType.methodType(returnType)))
              .getDeclaringClass();
      return declaring.getClassLoader() == null;
    } catch (ReflectiveOperationException | RuntimeException e) { // swallow: treated as overridden
      return false;
    }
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
