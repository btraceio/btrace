```java
package io.btrace.core.annotations;

import java.lang.annotation.ElementType;
import java.lang.annotation.Retention;
import java.lang.annotation.RetentionPolicy;
import java.lang.annotation.Target;

/**
 * Marks a handler that BTrace calls when another handler of the same script throws an exception.
 *
 * <p>The annotated method must be a static method of a {@link BTrace} script and must declare
 * exactly one parameter, of type {@link java.lang.Throwable}. When a handler of the script fails,
 * this handler receives the exception that handler threw. The BTrace compiler rejects an
 * {@code OnError} handler with any other signature.
 *
 * <p>If a script declares no {@code OnError} handler, an exception thrown by one of its handlers
 * is reported to the BTrace client instead.
 *
 * <p>Example:
 *
 * <pre>
 * &#64;BTrace
 * public class Errors {
 *   &#64;OnError
 *   public static void onError(Throwable t) {
 *     // react to the failure of another handler
 *   }
 * }
 * </pre>
 *
 * @see BTrace
 */
@Retention(RetentionPolicy.RUNTIME)
@Target(ElementType.METHOD)
public @interface OnError {}
```

- **Javadoc example:** I included a short script example. It uses `&#64;` in a plain `<pre>` block so the Javadoc tool does not read the `@` as a block tag. It does not call any BTrace utility methods, so it links to nothing that is not listed.
- **Static handler:** I said the handler is a static method. The specification's terms define handlers as static methods of the script.
- **`@see BTrace`:** I added a single `@see BTrace` link and no other cross-references.
