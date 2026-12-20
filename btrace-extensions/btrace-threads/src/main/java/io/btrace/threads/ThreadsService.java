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

import io.btrace.core.extensions.Permission;
import io.btrace.core.extensions.ServiceDescriptor;

/**
 * Stacks, deadlocks and counts of all threads of the traced JVM. The current thread's own stack is
 * in the core DSL ({@code printStack}, {@code stackTrace}).
 */
@ServiceDescriptor(permissions = {Permission.THREAD_INFO})
public interface ThreadsService {
  /** Prints the stacks of all threads. */
  void jstackAll();

  /**
   * Prints the stacks of all threads, at most {@code numFrames} frames each; 0 or less prints all.
   */
  void jstackAll(int numFrames);

  /** The stacks of all threads as text. */
  String jstackAllStr();

  /**
   * The stacks of all threads as text, at most {@code numFrames} frames each; 0 gives the empty
   * string and a negative number all frames.
   */
  String jstackAllStr(int numFrames);

  /** Prints the deadlocked threads with their stacks, if there are any. */
  void deadlocks();

  /** Prints the deadlocked threads, with their stacks if {@code stackTrace}, if there are any. */
  void deadlocks(boolean stackTrace);

  /** The number of live threads. */
  long threadCount();

  /** The highest number of live threads since the JVM started or the peak was reset. */
  long peakThreadCount();

  /** The number of threads started since the JVM started. */
  long totalStartedThreadCount();

  /** The number of live daemon threads. */
  long daemonThreadCount();
}
