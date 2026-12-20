```java
package io.btrace.core.annotations;

import java.lang.annotation.ElementType;
import java.lang.annotation.Retention;
import java.lang.annotation.RetentionPolicy;
import java.lang.annotation.Target;

/**
 * Marks a handler that runs when the BTrace client sends an event to the script.
 *
 * <p>Events are sent on request of the user of the client. For example, pressing Ctrl-C in the
 * command-line client offers a menu where one can choose to send an event, either without a name
 * or with a name typed in by the user.
 *
 * <p>The annotated method must be a static method of a {@link BTrace} script and must take no
 * parameters.
 *
 * <p>Only one handler is called for each event. If several handlers declare the same event name,
 * one of them is chosen and the others are not called, so give every handler a distinct name.
 *
 * <p>Example:
 *
 * <pre>{@code
 * @OnEvent("dump")
 * public static void dump() {
 *   // print the collected data
 * }
 * }</pre>
 */
@Retention(RetentionPolicy.RUNTIME)
@Target(ElementType.METHOD)
public @interface OnEvent {
  /**
   * The name of the event this handler answers to.
   *
   * <p>The default, an empty string, makes the handler answer events sent without a name.
   *
   * <p>The name may refer to script arguments in the form {@code ${argName}}. Such references are
   * replaced by the values of the arguments before the name is compared with the name of the
   * event sent by the client.
   *
   * @return the event name, or an empty string for unnamed events
   */
  String value() default "";
}
```

- I added a short usage example in the type Javadoc that shows a parameterless static handler with a named event. The specification lists no example.
- The Javadoc says which handler wins is not specified, because the specification only says "one of them wins". It also advises giving each handler a distinct name.
- The Ctrl-C menu is described in general terms ("offers a menu"). The specification gives no exact client wording.
