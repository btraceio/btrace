```java
package io.btrace.core.annotations;

import java.lang.annotation.ElementType;
import java.lang.annotation.Retention;
import java.lang.annotation.RetentionPolicy;
import java.lang.annotation.Target;

/**
 * Marks a handler that runs when the usage of a named memory pool of the JVM reaches a threshold.
 *
 * <p>The handler takes either no parameter or a single parameter of type {@link
 * java.lang.management.MemoryUsage}, which receives the pool's usage at the moment the threshold
 * was crossed. Any other signature fails verification.
 *
 * <p>The handler is called on the script's worker thread; the thread on which the JVM delivers
 * memory notifications only hands the call over. An exception thrown by the handler is passed to
 * the script's {@link OnError} handlers, or reported to the client when the script has none.
 *
 * <p>Several handlers may watch the same pool. The JVM keeps a single usage threshold per pool, so
 * it is set to the lowest of the requested values. When a notification arrives, every handler whose
 * own {@link #threshold()} is at or below the reported usage is called. A notification comes once
 * per crossing of the set threshold, not continuously while usage stays above it.
 *
 * <p>The threshold is state of the whole JVM. When the last script watching a pool ends, the pool's
 * earlier threshold is restored, unless the application has changed it in the meantime.
 *
 * <p>Example:
 *
 * <pre>{@code
 * @OnLowMemory(pool = "Metaspace", threshold = 64 * 1024 * 1024)
 * public static void lowMetaspace(MemoryUsage usage) {
 *   println(usage);
 * }
 * }</pre>
 */
@Retention(RetentionPolicy.RUNTIME)
@Target(ElementType.METHOD)
public @interface OnLowMemory {
  /**
   * The name of the memory pool, as the JVM reports it.
   *
   * <p>Which pools exist depends on the garbage collector in use: Serial GC has {@code Tenured
   * Gen}, G1 has {@code G1 Old Gen}, and every collector has {@code Metaspace}. An unknown name, or
   * a pool without usage threshold support, produces a warning in the agent log and a message to
   * the client listing the pools that can be used.
   *
   * @return the memory pool name
   */
  String pool();

  /**
   * The usage of the pool, in bytes, at which the handler runs.
   *
   * @return the usage threshold in bytes
   */
  long threshold();
}
```

- I added a short usage example (with `{@code}` inside `<pre>`) to the type Javadoc. It is meant for script authors and adds nothing to the declaration.
- I used no `@see` tags. The links to `OnError` and `MemoryUsage` sit in the body text.
