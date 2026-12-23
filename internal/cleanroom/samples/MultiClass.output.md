```java
import io.btrace.core.annotations.BTrace;
import io.btrace.core.annotations.OnMethod;
import io.btrace.core.annotations.ProbeClassName;

import static io.btrace.BTrace.println;

/**
 * Shows that a single probe can cover many classes and many methods at once
 * by using regular expressions in {@code @OnMethod}.
 * <p>
 * The probe below matches every class in the {@code java.io} package whose
 * name contains {@code Input} (for example {@code java.io.FileInputStream},
 * {@code java.io.BufferedInputStream} or {@code java.io.ObjectInputStream})
 * and, in each of those classes, every method whose name starts with
 * {@code read} ({@code read}, {@code readFully}, {@code readObject}, ...).
 * Each time one of these methods is entered, a line naming the traced class
 * is printed.
 * <p>
 * A regular expression is written between slashes. Note that a dot must be
 * escaped ({@code \\.}) to match a literal dot in a class name.
 * <p>
 * No extensions or extra setup are needed. Expect a lot of output when the
 * traced application performs heavy input.
 */
@BTrace
public class MultiClass {

    /**
     * Runs on entry to every {@code read*} method of every {@code java.io}
     * class whose name contains {@code Input}.
     *
     * @param probedClass the name of the class whose method was called
     */
    @OnMethod(
        clazz = "/java\\.io\\..*Input.*/",
        method = "/read.*/"
    )
    public static void inputRead(@ProbeClassName String probedClass) {
        println("read call in " + probedClass);
    }
}
```

- The class pattern `/java\\.io\\..*Input.*/` matches classes in `java.io` and also in its subpackages. I chose this simple pattern over one that stops at package boundaries.
- The method pattern `/read.*/` matches every overload of each `read*` method. The handler takes no argument parameters, so no overload is excluded.
- The probe is placed at method entry, which is the default location.
