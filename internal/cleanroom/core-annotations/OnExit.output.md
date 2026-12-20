```java
package io.btrace.core.annotations;

import java.lang.annotation.ElementType;
import java.lang.annotation.Retention;
import java.lang.annotation.RetentionPolicy;
import java.lang.annotation.Target;

/**
 * Marks a handler that BTrace calls once when the script is being shut down because one of its
 * handlers called the built-in {@code exit(int)} function.
 *
 * <p>The handler must be a static method of a {@link BTrace} script and must take exactly one
 * parameter, of type {@code int}. That parameter receives the exit code that was passed to {@code
 * exit(int)}. The BTrace compiler rejects handlers with any other signature.
 *
 * <p>When the handler runs, the script's timers (see {@link OnTimer}) have already been cancelled.
 * Any exception thrown by the handler is ignored.
 *
 * <p>Example:
 *
 * <pre>
 * &#64;BTrace
 * public class ExitTracker {
 *   &#64;OnExit
 *   public static void onExit(int code) {
 *     println("script exiting with code " + code);
 *   }
 * }
 * </pre>
 */
@Retention(RetentionPolicy.RUNTIME)
@Target(ElementType.METHOD)
public @interface OnExit {}
```

- I put in a short example script. It uses `&#64;` inside a plain `<pre>` block, as the environment rules require.
- I linked `BTrace` and `OnTimer` from the Javadoc. Both are listed as types that exist.
- The Javadoc says the handler is a static method. This follows the definition of a handler in "Terms".
