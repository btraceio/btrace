```java
import io.btrace.core.annotations.BTrace;
import io.btrace.core.annotations.OnMethod;
import io.btrace.core.annotations.ProbeClassName;
import io.btrace.core.annotations.ProbeMethodName;
import io.btrace.core.types.AnyType;

import static io.btrace.core.BTraceUtils.*;

/**
 * Shows two BTrace features at once: choosing classes and methods with
 * regular expressions, and taking all of a traced method's arguments
 * as a single array.
 * <p>
 * The script traces every method whose name begins with {@code read}
 * in every class of the {@code java.io} package. This covers
 * {@code InputStream.read()}, {@code Reader.read(char[], int, int)},
 * {@code DataInputStream.readInt()} and so on. One handler serves all of
 * these overloads because it takes its arguments as {@code AnyType[]}.
 * <p>
 * On each call the script prints the class name, the method name and the
 * argument array, each on its own line.
 * <p>
 * Attach the script to a running JVM with the BTrace client. It needs
 * no extra arguments. Expect a lot of output when the application does
 * I/O: matching a whole package with a regular expression is broad.
 */
@BTrace
public class ArgArray {

    /**
     * Runs on entry to every {@code read*} method of every {@code java.io}
     * class.
     * <p>
     * The {@code clazz} and {@code method} values sit between slashes, so
     * BTrace reads them as regular expressions and not literal names.
     * {@code AnyType[] args} is the only unannotated parameter. It receives
     * every argument of the traced method, whatever the overload, and is
     * empty for methods with no parameters.
     *
     * @param probeClass  name of the class whose method was called
     * @param probeMethod name of the method that was called
     * @param args        all the arguments passed to that method
     */
    @OnMethod(
        clazz = "/java\\.io\\..*/",
        method = "/read.*/"
    )
    public static void onRead(@ProbeClassName String probeClass,
                              @ProbeMethodName String probeMethod,
                              AnyType[] args) {
        println(probeClass);
        println(probeMethod);
        printArray(args);
    }
}
```

- The class regex `/java\.io\..*/` matches classes in `java.io` and also in any subpackages. This is the simplest regex that fits the "every class of the `java.io` package" wording.
- The method regex `/read.*/` matches any method name that starts with `read`. BTrace applies the regex to the whole name, so no anchors are needed.
- The handler prints the argument array with `printArray(args)`, which writes it on a line of its own. I did not format each argument separately.
