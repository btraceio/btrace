```java
import static io.btrace.core.BTraceUtils.*;

import io.btrace.core.annotations.BTrace;
import io.btrace.core.annotations.Kind;
import io.btrace.core.annotations.Location;
import io.btrace.core.annotations.OnMethod;
import io.btrace.core.annotations.OnTimer;
import io.btrace.core.annotations.ProbeClassName;
import io.btrace.core.annotations.ProbeMethodName;

/**
 * Shows how to use array-creation probes ({@code Kind.NEWARRAY}).
 *
 * <p>This script counts every {@code char[]} array created anywhere in the
 * traced application (in all methods of all classes) and prints the running
 * total every 2 seconds.
 *
 * <p>Tracing every method of every class is expensive. In real use, narrow
 * the {@code clazz} and {@code method} patterns of the probe down to your own
 * code.
 */
@BTrace
public class NewArray {
    // Number of char arrays created so far. Handlers can run on many threads
    // at once, so the field is volatile to make updates visible to the timer.
    private static volatile long count;

    /**
     * Runs just before any method of any class creates an array whose element
     * type is {@code char}.
     *
     * <p>The {@code clazz = "/.*\/"} and {@code method = "/.*\/"} patterns match
     * everything; replace them with patterns for your own classes and methods
     * to reduce overhead, e.g. {@code clazz = "/com\\.example\\..*\/"}.
     *
     * <p>After the annotated parameters, a NEWARRAY handler receives two extra
     * parameters, and they must come in this order: the array's type
     * ({@code String}) and then its number of dimensions ({@code int}).
     */
    @OnMethod(
        clazz = "/.*/",
        method = "/.*/",
        location = @Location(value = Kind.NEWARRAY, clazz = "char")
    )
    public static void onNew(@ProbeClassName String pcn, @ProbeMethodName String pmn,
                             String arrType, int dim) {
        // The class/method names and array details are available here if you
        // want to print them; this sample only counts.
        count++;
    }

    /**
     * Prints the number of char arrays created so far, every 2 seconds.
     */
    @OnTimer(2000)
    public static void print() {
        println("char[] count = " + count);
    }
}
```

- The handler only counts. It does not print the class, method, type or dimension parameters, which keeps the per-array overhead low.
- `count++` on a volatile field is not atomic, so the count is approximate under contention. This is the simplest option allowed without synchronization.
- The output format is `char[] count = N`, printed using string concatenation.
- The Javadoc writes the slash-delimited patterns as `/.*\/` so that the `*/` does not end the comment early.
