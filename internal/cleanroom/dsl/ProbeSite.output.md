```java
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
```

- Each public helper calls `getStackTrace()` itself and passes the array to a private method. This keeps the fixed layout: `[0]` is `getStackTrace` and `[1]` is the helper. Counting starts at index 2.
- Frames whose class name starts with `io.btrace.runtime.auxiliary.` are skipped and not counted. As a defensive step, null elements and null class names are also skipped or tolerated rather than risking an exception.
- No try/catch wrapper is used. Nothing in the code path throws for the current thread, so the code stays minimal.
