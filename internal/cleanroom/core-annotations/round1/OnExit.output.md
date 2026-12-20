```java
package io.btrace.core.annotations;

import java.lang.annotation.ElementType;
import java.lang.annotation.Retention;
import java.lang.annotation.RetentionPolicy;
import java.lang.annotation.Target;

/**
 * Marks a handler that BTrace calls once when the script is shut down because one of its
 * handlers called the built-in {@code exit(int)} function.
 *
 * <p>The annotated method must be a static method of a {@link BTrace} script and must take exactly
 * one parameter, of type {@code int}. That parameter receives the exit code that was passed to
 * {@code exit(int)}. The script compiler rejects any other signature.
 *
 * <p>Things to keep in mind when writing the handler:
 *
 * <ul>
 *   <li>By the time the handler runs, the script's timers (see {@link OnTimer}) have already been
 *       cancelled.
 *   <li>Any exception thrown by the handler is ignored.
 * </ul>
 *
 * <p>Example:
 *
 * <pre>{@code
 * @OnExit
 * public static void onExit(int code) {
 *   println("script exiting with code " + code);
 * }
 * }</pre>
 */
@Retention(RetentionPolicy.RUNTIME)
@Target(ElementType.METHOD)
public @interface OnExit {}
```

- I added a short usage example to the Javadoc, wrapped in `<pre>{@code ...}</pre>`. Inside `{@code}`, the `@OnExit` at the start of a line is not read as a block tag.
- The Javadoc says the handler is a static method of a `@BTrace` script. This comes from the Terms section, not from the facts listed for this annotation.
- The timer note links to `OnTimer`.
