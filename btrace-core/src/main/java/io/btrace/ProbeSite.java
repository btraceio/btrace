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
package io.btrace;

/**
 * Finds the method and source line at a given number of counted frames up the current thread's
 * stack, ignoring frames of BTrace's auxiliary handler classes.
 */
final class ProbeSite {
  private static final String AUXILIARY_PREFIX = "io.btrace.runtime.auxiliary.";

  /** Index of the first frame above the helper: [0] is getStackTrace, [1] is the helper. */
  private static final int FIRST_CALLER_INDEX = 2;

  private ProbeSite() {}

  /**
   * Returns the method name of the frame {@code depth} counted frames above the caller of this
   * method, or {@code null} when the stack is not that deep.
   *
   * @param depth number of counted frames to go up; 0 is the calling method, negative means 0
   * @return the method name, or {@code null}
   */
  static String methodName(int depth) {
    StackTraceElement[] stack = Thread.currentThread().getStackTrace();
    StackTraceElement frame = frameAt(stack, depth);
    return frame != null ? frame.getMethodName() : null;
  }

  /**
   * Returns the source line number of the frame {@code depth} counted frames above the caller of
   * this method, or {@code -1} when the stack is not that deep.
   *
   * @param depth number of counted frames to go up; 0 is the calling method, negative means 0
   * @return the line number as reported by the stack trace element, or {@code -1}
   */
  static int lineNumber(int depth) {
    StackTraceElement[] stack = Thread.currentThread().getStackTrace();
    StackTraceElement frame = frameAt(stack, depth);
    return frame != null ? frame.getLineNumber() : -1;
  }

  private static StackTraceElement frameAt(StackTraceElement[] stack, int depth) {
    if (stack == null) {
      return null;
    }
    int remaining = depth < 0 ? 0 : depth;
    for (int i = FIRST_CALLER_INDEX; i < stack.length; i++) {
      StackTraceElement element = stack[i];
      if (element == null) {
        continue;
      }
      String className = element.getClassName();
      if (className != null && className.startsWith(AUXILIARY_PREFIX)) {
        continue;
      }
      if (remaining == 0) {
        return element;
      }
      remaining--;
    }
    return null;
  }
}
