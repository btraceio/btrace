```java
package io.btrace.core.annotations;

import java.lang.annotation.ElementType;
import java.lang.annotation.Retention;
import java.lang.annotation.RetentionPolicy;
import java.lang.annotation.Target;

/**
 * Marks a static field of a BTrace script as thread-local.
 *
 * <p>The agent turns each field annotated with {@code @TLS} into a {@link ThreadLocal}. Every read
 * and every write of the field in the script goes to the value belonging to the current thread, so
 * each application thread sees its own copy of the field. The field's initializer supplies the
 * starting value for each thread.
 *
 * <p>The typical use is to carry a value from one probe point to another one on the same thread,
 * for example a start time stored when a method is entered and read again when it returns:
 *
 * <pre>{@code
 * @TLS private static long startTime;
 *
 * @OnMethod(clazz = "com.example.Service", method = "handle")
 * public static void onEntry() {
 *   startTime = timeNanos();
 * }
 *
 * @OnMethod(clazz = "com.example.Service", method = "handle",
 *           location = @Location(Kind.RETURN))
 * public static void onReturn() {
 *   println(timeNanos() - startTime);
 * }
 * }</pre>
 *
 * <p>Handlers that run on BTrace's own threads (those annotated with {@link OnTimer}, {@link
 * OnEvent}, {@link OnExit}, {@link OnError} and {@link OnLowMemory}) see the copy belonging to that
 * BTrace thread and never the values stored by application threads. Thread-local data is
 * therefore only useful in {@link OnMethod} handlers.
 */
@Retention(RetentionPolicy.RUNTIME)
@Target(ElementType.FIELD)
public @interface TLS {}
```

- I included a short example in a `<pre>{@code ...}</pre>` block. The helper calls `timeNanos()` and `println(...)` are only illustrative, and the class and method names in it are made up.
- The last paragraph links each handler annotation from the batch by its type, rather than just describing them as "timer, event, …" handlers.
