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
import org.jetbrains.annotations.Nullable;

/** The current thread's stack and state, and the stacks of throwables a probe holds. */
@ServiceDescriptor(permissions = {Permission.MESSAGING})
public interface StackService {
  /**
   * Prints the traced code's stack on this thread, at most {@code numFrames} frames; 0 prints
   * nothing, a negative number all.
   */
  void jstack(int numFrames);

  /**
   * The traced code's stack on this thread as text; 0 gives the empty string, a negative number all
   * frames.
   */
  String jstackStr(int numFrames);

  /** Prints a throwable with its stack and causes. */
  void jstack(Throwable t);

  /** Prints a throwable with at most {@code numFrames} frames per stack. */
  void jstack(Throwable t, int numFrames);

  /** A throwable with its stack and causes as text. */
  String jstackStr(Throwable t);

  /** A throwable with at most {@code numFrames} frames per stack as text. */
  String jstackStr(Throwable t, int numFrames);

  /** {@link Thread#getState}. */
  @Nullable Thread.State threadState(Thread t);

  /** {@link Thread#holdsLock}. */
  boolean holdsLock(Object o);

  /**
   * Whether the current thread is interrupted; does not clear the flag. (The name keeps the
   * historical spelling.)
   */
  boolean isInteruppted();
}
