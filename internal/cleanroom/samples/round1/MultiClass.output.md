```java
import io.btrace.core.annotations.BTrace;
import io.btrace.core.annotations.OnMethod;
import io.btrace.core.annotations.ProbeClassName;

import static io.btrace.core.BTraceUtils.*;

/**
 * Shows how a single probe can cover many classes and many methods at once
 * by using regular expressions in {@code @OnMethod}.
 *
 * <p>The probe below matches every method whose name starts with
 * {@code read} in every class of the {@code java.io} package whose name
 * contains {@code Input} (for example {@code java.io.FileInputStream},
 * {@code java.io.BufferedInputStream}, {@code java.io.DataInputStream}).
 * Each time such a method is entered, a line is printed naming the class.
 *
 * <p>A regular expression is written between slashes; inside a Java string
 * literal the dot that should match a literal "." must be escaped as
 * {@code \\.}.
 *
 * <p>Attach the script to any running Java application that reads input,
 * for example: {@code btrace <pid> MultiClass.java}. Note that busy
 * applications may produce a lot of output.
 */
@BTrace
public class MultiClass {

    /**
     * Runs on entry to any {@code read*} method of any {@code java.io}
     * class whose name contains "Input".
     *
     * @param className the name of the class whose method was called
     */
    @OnMethod(
        clazz = "/java\\.io\\..*Input.*/",
        method = "/read.*/"
    )
    public static void onRead(@ProbeClassName String className) {
        println("read on " + className);
    }
}
```

- The handler takes only `@ProbeClassName` and no argument parameters, so it is placed in every `read*` overload whatever its parameters are.
- The output line is `read on <class name>`.
- The class regular expression is `java\.io\..*Input.*`. It also matches nested classes and classes in subpackages of `java.io`, since `.*` matches any characters.
