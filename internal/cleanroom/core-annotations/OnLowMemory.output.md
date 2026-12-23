```java
package io.btrace.core.annotations;

import java.lang.annotation.ElementType;
import java.lang.annotation.Retention;
import java.lang.annotation.RetentionPolicy;
import java.lang.annotation.Target;

/**
 * Marks a handler that runs when the usage of a named memory pool of the JVM reaches a threshold.
 *
 * <p>The handler must be a static method of the script and take either no parameter or exactly one
 * parameter of type {@link java.lang.management.MemoryUsage}. That parameter receives the pool's
 * usage at the moment the threshold was crossed. Any other signature fails verification.
 *
 * <p>The handler is called on the script's worker thread; the thread on which the JVM delivers
 * memory notifications only hands the call over. An exception thrown by the handler is passed to
 * the script's {@link OnError} handlers, or reported to the client when the script has none.
 *
 * <p>Several handlers may watch the same pool. Because a pool has a single usage threshold in the
 * JVM, it is set to the lowest of the requested values; when a notification arrives, every handler
 * whose own {@link #threshold()} is at or below the reported usage is called. A notification comes
 * once per crossing of the set threshold, not continuously while usage stays above it.
 *
 * <p>The threshold is state of the whole JVM. When the last script watching a pool ends, the
 * pool's earlier threshold is restored, unless the application has changed it in the meantime.
 *
 * <p>Example:
 *
 * <pre>
 * &#64;BTrace
 * public class LowMemory {
 *   &#64;OnLowMemory(pool = "G1 Old Gen", threshold = 100000000L)
 *   public static void onLowMem(MemoryUsage usage) {
 *     println(usage);
 *   }
 * }
 * </pre>
 */
@Retention(RetentionPolicy.RUNTIME)
@Target(ElementType.METHOD)
public @interface OnLowMemory {
  /**
   * The name of the memory pool to watch, as the JVM reports it.
   *
   * <p>Which pools exist depends on the garbage collector in use: for example, Serial GC has
   * {@code Tenured Gen} and G1 has {@code G1 Old Gen}; every collector has {@code Metaspace}. An
   * unknown name, or a pool that does not support usage thresholds, produces a warning in the agent
   * log and a message to the client that lists the pools that can be used.
   *
   * @return the memory pool name
   */
  String pool();

  /**
   * The pool usage, in bytes, at which the handler runs.
   *
   * @return the usage threshold in bytes
   */
  long threshold();
}
```

- The class Javadoc includes a short example. It is written in a plain `<pre>` block, and each `@` is escaped as `&#64;` so the Javadoc tool accepts it.
- The `MemoryUsage` reference is a fully qualified `{@link}`, so the file needs no extra import that would exist only for documentation.
