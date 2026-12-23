```java
package io.btrace.core.annotations;

import java.lang.annotation.ElementType;
import java.lang.annotation.Retention;
import java.lang.annotation.RetentionPolicy;
import java.lang.annotation.Target;

/**
 * Marks a class as a BTrace script.
 *
 * <p>A script is a Java class carrying this annotation. Its static methods annotated with one of
 * the {@code On...} annotations (for example {@link OnMethod}, {@link OnTimer} or {@link
 * OnEvent}) are handlers, which the BTrace agent calls when the described event happens in the
 * target JVM.
 *
 * <p>Both the BTrace compiler and the agent accept a class as a script only when it carries this
 * annotation.
 *
 * <pre>{@code
 * @BTrace(description = "Prints every call to Foo.bar()")
 * public class MyScript {
 *   @OnMethod(clazz = "com.example.Foo", method = "bar")
 *   public static void onBar() {
 *     // ...
 *   }
 * }
 * }</pre>
 */
@Retention(RetentionPolicy.RUNTIME)
@Target(ElementType.TYPE)
public @interface BTrace {
  /**
   * An optional name for the script.
   *
   * <p>The agent no longer uses this value; it once served as the name of a JMX bean for the
   * script. It is kept so that existing scripts still compile.
   *
   * @return the script name, or an empty string if none is given
   */
  String name() default "";

  /**
   * Optional free text describing what the script does.
   *
   * <p>The agent does not use this value.
   *
   * @return the script description, or an empty string if none is given
   */
  String description() default "";

  /**
   * Requests that the script run without the usual safety checks.
   *
   * <p>This is the old name of {@link #trusted()} and has exactly the same effect.
   *
   * @return {@code true} if the script asks to run without the safety checks
   * @deprecated Use {@link #trusted()} instead.
   */
  @Deprecated
  boolean unsafe() default false;

  /**
   * Requests that the script run without the safety checks that normally restrict what a script
   * may do.
   *
   * <p>When {@code true}, the compiler skips those checks. An agent that does not allow trusted
   * scripts rejects such a script with an error instead of loading it.
   *
   * <p>Only the literal values {@code true} and {@code false} are understood in source; any other
   * expression, such as a constant reference, is not recognised.
   *
   * @return {@code true} if the script asks to run as trusted
   */
  boolean trusted() default false;
}
```

- The class Javadoc has a short usage example in `<pre>{@code ...}</pre>`, since the specification lets me write the comments freely.
- The `trusted` docs say that a constant reference counts as an expression that is not recognised. I took that from "only the literal values are understood".
