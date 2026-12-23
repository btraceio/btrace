```java
import io.btrace.core.annotations.BTrace;
import io.btrace.core.annotations.OnMethod;
import io.btrace.core.annotations.ProbeClassName;
import io.btrace.core.annotations.ProbeMethodName;
import io.btrace.core.types.AnyType;

import static io.btrace.BTrace.printArray;
import static io.btrace.BTrace.println;

/**
 * Shows two things at once: matching classes and methods with regular
 * expressions, and receiving the arguments of the traced method as an array.
 *
 * <p>The script traces every method whose name starts with {@code read} in
 * every class of the {@code java.io} package (for example
 * {@code FileInputStream.read} or {@code BufferedReader.readLine}). The
 * methods may have any parameters. A single handler covers them all because
 * it takes the arguments as an {@code AnyType[]}.
 *
 * <p>On each call the script prints the traced class name, the method name
 * and the arguments of the call, each on its own line.
 *
 * <p>No extension or extra setup is needed. Attach the script to any Java
 * application that does I/O through {@code java.io}. The output can be large.
 */
@BTrace
public class ArgArray {

    /**
     * Runs on entry to every {@code read*} method of every {@code java.io}
     * class.
     *
     * <p>{@code clazz} and {@code method} are regular expressions because each
     * is written between slashes. A handler whose only unannotated parameter
     * is an {@code AnyType[]} matches every overload, whatever its parameters.
     * The array holds the arguments of the call in order.
     *
     * @param probedClass  name of the traced class
     * @param probedMethod name of the traced method
     * @param arguments    all arguments passed to the traced method
     */
    @OnMethod(clazz = "/java\\.io\\..*/", method = "/read.*/")
    public static void readCalled(@ProbeClassName String probedClass,
                                  @ProbeMethodName String probedMethod,
                                  AnyType[] arguments) {
        println("class: " + probedClass);
        println("method: " + probedMethod);
        printArray(arguments);
    }
}
```

- I used `/read.*/` as the method pattern, which matches any name that begins with `read`.
- I used one static import per BTrace method instead of the `*` wildcard.
- The probe uses the default `Kind.ENTRY` location, so I did not write a `location` explicitly.
