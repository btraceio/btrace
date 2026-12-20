```java
package io.btrace.core.annotations;

import java.lang.annotation.ElementType;
import java.lang.annotation.Retention;
import java.lang.annotation.RetentionPolicy;
import java.lang.annotation.Target;

/**
 * Marks a handler that BTrace calls when another handler of the same {@linkplain BTrace script}
 * throws an exception.
 *
 * <p>The annotated method must take exactly one parameter, of type {@code java.lang.Throwable}.
 * When a handler of the script throws, BTrace calls this handler and passes it the exception that
 * the failing handler threw. The BTrace compiler rejects an {@code @OnError} handler with any
 * other signature.
 *
 * <p>When a script declares no {@code @OnError} handler, the exception is reported to the BTrace
 * client instead.
 *
 * <p>Example:
 *
 * <pre>{@code
 * @OnError
 * public static void onError(Throwable t) {
 *   // react to the failure of another handler
 * }
 * }</pre>
 */
@Retention(RetentionPolicy.RUNTIME)
@Target(ElementType.METHOD)
public @interface OnError {}
```

- Added a short usage example in the Javadoc. It shows only the handler signature, so it does not depend on any other API.
- Linked `BTrace` from the word "script" so readers can find what a script is. I did not add any other links.
