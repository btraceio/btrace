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
package io.btrace.boot;

import java.lang.reflect.Method;

/**
 * Keeps probes from firing on the current thread while BTrace reads its own classes.
 *
 * <p>A probe on a JDK I/O method, such as {@code RandomAccessFile.read}, also fires when {@link
 * MaskedClassLoader} reads {@code btrace.jar}. Running that probe loads more classes from the same
 * jar on the same thread, which moves the jar file's shared read position under the outer read: the
 * outer read then inflates the wrong bytes and the class fails to load. Instrumented code skips its
 * probes while {@code io.btrace.core.LinkingFlag} is raised, so the loader raises it around each
 * read.
 *
 * <p>{@code LinkingFlag} is a root entry of {@code btrace.jar} and is taken from the bootstrap
 * loader, where instrumented classes see it. Where it is not there (the client, or before the jar
 * is appended to the bootstrap search) the guard does nothing.
 */
final class ProbeGuard {
  private static volatile Method guard;
  private static volatile Method reset;
  private static volatile boolean resolved;

  private ProbeGuard() {}

  /**
   * Raises the flag on this thread.
   *
   * @return whether it was raised, and so must be lowered with {@link #exit()}
   */
  static boolean enter() {
    if (!resolved) {
      resolve();
    }
    Method m = guard;
    if (m == null) {
      return false;
    }
    try {
      m.invoke(null);
      return true;
    } catch (ReflectiveOperationException | RuntimeException e) {
      return false; // swallow: without the flag the read goes ahead unguarded, as before
    }
  }

  /** Lowers the flag raised by a successful {@link #enter()}. */
  static void exit() {
    try {
      reset.invoke(null);
    } catch (ReflectiveOperationException | RuntimeException e) {
      // swallow: nothing more can be done; the flag only suppresses probes on this thread
    }
  }

  private static synchronized void resolve() {
    if (resolved) {
      return;
    }
    try {
      Class<?> flag = Class.forName("io.btrace.core.LinkingFlag", true, null);
      Method r = flag.getMethod("reset");
      Method g = flag.getMethod("guardLinking");
      reset = r;
      guard = g;
    } catch (ClassNotFoundException | NoSuchMethodException | LinkageError e) {
      // swallow: no bootstrap LinkingFlag, so no instrumented code is checking it either
    }
    resolved = true;
  }
}
