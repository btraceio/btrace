```java
package io.btrace;

/** Package-private helpers that identify the method and source line found a given number of frames up the current thread's stack. */
final class ProbeSite {
  /** Index in the stack trace array of the method that called a helper (depth 0). */
  private static final int BASE_INDEX = 2;

  private ProbeSite() {}

  /**
   * Returns the name of the method at the given depth above the caller of this helper.
   *
   * @param depth 0 for the calling method, 1 for its caller, and so on; negative values are
   *     treated as 0
   * @return the method name, or {@code null} if the stack is not that deep
   */
  static String methodName(int depth) {
    StackTraceElement[] stack = Thread.currentThread().getStackTrace();
    long index = (long) (depth < 0 ? 0 : depth) + BASE_INDEX;
    if (stack == null || index >= stack.length) {
      return null;
    }
    StackTraceElement element = stack[(int) index];
    return element == null ? null : element.getMethodName();
  }

  /**
   * Returns the source line number of the frame at the given depth above the caller of this
   * helper.
   *
   * @param depth 0 for the calling method, 1 for its caller, and so on; negative values are
   *     treated as 0
   * @return the line number as reported by the JVM, or {@code -1} if the stack is not that deep
   */
  static int lineNumber(int depth) {
    StackTraceElement[] stack = Thread.currentThread().getStackTrace();
    long index = (long) (depth < 0 ? 0 : depth) + BASE_INDEX;
    if (stack == null || index >= stack.length) {
      return -1;
    }
    StackTraceElement element = stack[(int) index];
    return element == null ? -1 : element.getLineNumber();
  }
}
```

- Each helper gets the stack trace itself instead of calling a shared private method. A shared method would add a frame and shift the fixed index of 2.
- The index is computed as a `long`. This prevents overflow when `depth` is close to `Integer.MAX_VALUE`, and that case then returns the "not that deep" result.
- If the stack array or one of its elements is `null`, the helpers return `null` or `-1` rather than throw. The JVM does not do this, but the extra check costs almost nothing and keeps the no-exception guarantee.
