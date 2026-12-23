```java
package io.btrace.core.annotations;

import java.lang.annotation.ElementType;
import java.lang.annotation.Retention;
import java.lang.annotation.RetentionPolicy;
import java.lang.annotation.Target;

/**
 * Marks a handler method of a {@link BTrace} script that runs when the BTrace client sends an
 * event to the script.
 *
 * <p>An event is sent, for example, when the user presses Ctrl-C in the command-line client and
 * chooses to send an event, or when the user types an event name.
 *
 * <p>The handler must take no parameters.
 *
 * <p>Each handler answers to a single event name, given by {@link #value()}. A handler with the
 * default empty name answers events that are sent without a name. Only one handler is called per
 * event: if several handlers declare the same name, only one of them is called, and which one is
 * not specified.
 *
 * <p>Example:
 *
 * <pre>
 * &#64;BTrace
 * public class Events {
 *   &#64;OnEvent
 *   public static void onUnnamed() {
 *     // runs for events sent without a name
 *   }
 *
 *   &#64;OnEvent("dump")
 *   public static void onDump() {
 *     // runs for events named "dump"
 *   }
 * }
 * </pre>
 */
@Retention(RetentionPolicy.RUNTIME)
@Target(ElementType.METHOD)
public @interface OnEvent {
  /**
   * The name of the event this handler answers to.
   *
   * <p>The empty default means the handler answers events sent without a name.
   *
   * <p>The name may refer to script arguments in the form {@code ${argName}}. Each such reference
   * is replaced by the value of the named argument before the name is compared with the name of
   * the sent event.
   *
   * @return the event name, or an empty string for events sent without a name
   */
  String value() default "";
}
```

- I added a short example in a plain `<pre>` block and wrote each `@` as `&#64;`, so the Javadoc tool accepts it.
- When several handlers declare the same name, the documentation says only that one of them is called and that which one is not specified. The specification gives no rule for choosing, so I did not invent one.
