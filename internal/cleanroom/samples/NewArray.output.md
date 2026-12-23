```java
import io.btrace.core.annotations.BTrace;
import io.btrace.core.annotations.Kind;
import io.btrace.core.annotations.Location;
import io.btrace.core.annotations.OnMethod;
import io.btrace.core.annotations.OnTimer;
import io.btrace.core.annotations.ProbeClassName;
import io.btrace.core.annotations.ProbeMethodName;

import static io.btrace.BTrace.*;

/**
 * Shows array-creation probes ({@code Kind.NEWARRAY}).
 * <p>
 * The script counts every {@code char} array created by any method of any class
 * in the traced application, and prints the running total every 2 seconds.
 * <p>
 * Probing every method of every class is expensive. In practice, narrow the
 * {@code clazz} and {@code method} patterns of the probe to your own code,
 * for example {@code clazz = "/com\\.example\\..*&#47;"}.
 * <p>
 * No extensions or extra setup are needed to run this sample.
 */
@BTrace
public class NewArray {

    /** Number of char arrays created so far. */
    private static volatile long charArrays;

    /**
     * Runs just before any method creates an array whose element type is
     * {@code char}.
     * <p>
     * The class and method patterns below match everything; replace them
     * with patterns for your own classes and methods to reduce overhead.
     * <p>
     * After the annotated parameters, a {@code Kind.NEWARRAY} handler may
     * take two extra parameters, and they must come in this order: the
     * array's type ({@code String}) and then its number of dimensions
     * ({@code int}).
     */
    @OnMethod(
        clazz = "/.*/",
        method = "/.*/",
        location = @Location(value = Kind.NEWARRAY, clazz = "char")
    )
    public static void charArrayCreated(@ProbeClassName String probedClass,
                                        @ProbeMethodName String probedMethod,
                                        String arrayType,
                                        int dimensions) {
        // The parameters show what is available here; this sample only counts.
        charArrays++;
    }

    /**
     * Prints the number of char arrays created so far, every 2 seconds.
     */
    @OnTimer(2000)
    public static void reportCount() {
        println("char arrays created so far: " + charArrays);
    }
}
```

- The probe uses the patterns `"/.*/"` for both `clazz` and `method` to match all methods of all classes.
- The array handler only counts. It does not use the class and method names or the array parameters; they are there to show the full handler signature.
- `charArrays` is `private`. It is incremented with `++` with no extra coordination, since the spec asks only for a `volatile long`.
- The class Javadoc writes the example regex's closing slash as `&#47;` so it does not end the comment early.
