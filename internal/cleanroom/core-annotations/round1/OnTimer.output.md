```java
package io.btrace.core.annotations;

import java.lang.annotation.ElementType;
import java.lang.annotation.Retention;
import java.lang.annotation.RetentionPolicy;
import java.lang.annotation.Target;

/**
 * Marks a handler method that BTrace calls periodically, for example to print aggregated data
 * collected by other handlers.
 *
 * <p>The first call happens one period after the script starts; after that the handler is called
 * once every period. The period is given by {@link #value()} in milliseconds, or can be taken from
 * a script argument named by {@link #from()}.
 *
 * <p>The handler must take no parameters. All timer handlers of a script share a single
 * background thread, so a handler that takes a long time to run delays the other timer handlers
 * of the same script.
 *
 * <p>Example:
 *
 * <pre>{@code
 * @OnTimer(5000)
 * public static void printStats() {
 *   // print the data aggregated so far
 * }
 * }</pre>
 */
@Retention(RetentionPolicy.RUNTIME)
@Target(ElementType.METHOD)
public @interface OnTimer {
  /**
   * The period of the timer in milliseconds. The handler is first called one period after the
   * script starts and then once every period.
   *
   * <p>This value is also used when {@link #from()} names a script argument that is missing or
   * whose value is not a number.
   *
   * @return the timer period in milliseconds; {@code 1000} (one second) by default
   */
  long value() default 1000L;

  /**
   * Names a script argument that supplies the timer period instead of {@link #value()}. The
   * argument is written as a reference, for example {@code "${period}"}. Its value is read as a
   * number of milliseconds. When the argument is not given, or its value is not a number, the
   * period from {@link #value()} is used.
   *
   * @return a reference to the script argument holding the period, or an empty string to use
   *     {@link #value()}
   * @since 1.3.11
   */
  String from() default "";
}
```

- Put a short usage example in the type Javadoc, inside `<pre>{@code ...}</pre>`, so that the Javadoc tool accepts the `@` characters.
- Explained the fallback to `value` in the Javadoc of both members.
- Described the `from` default (`""`) as meaning "use `value`". The specification implies this but does not state it.
