```java
import static io.btrace.BTrace.*;

import io.btrace.core.annotations.BTrace;
import io.btrace.core.annotations.Injected;
import io.btrace.core.annotations.Kind;
import io.btrace.core.annotations.Location;
import io.btrace.core.annotations.OnMethod;
import io.btrace.core.annotations.Return;
import io.btrace.utils.ClassInfoService;

/**
 * Reports every class that a class loader defines while the traced
 * application runs.
 *
 * <p>The script probes the return of {@code defineClass} in
 * {@code java.lang.ClassLoader} and in all of its subclasses, so custom,
 * user-written class loaders are covered as well. For each class it prints:
 * <ol>
 *   <li>a line {@code defined class <name>},</li>
 *   <li>the stack of the current thread, showing where the class was
 *       defined,</li>
 *   <li>a separator line of dashes.</li>
 * </ol>
 *
 * <p>The class name is obtained from {@code ClassInfoService}, which is part
 * of the {@code btrace-utils} extension. That extension ships with BTrace and
 * needs no extra setup.
 */
@BTrace
public class Classload {

    /** Provides the name of a {@code Class}; filled in by BTrace. */
    @Injected
    private static ClassInfoService classes;

    /**
     * Runs just before any {@code defineClass} method of a class loader
     * returns. The "+" prefix in {@code clazz} matches
     * {@code java.lang.ClassLoader} and all of its subclasses.
     *
     * @param definedClass the class that {@code defineClass} has just defined
     */
    @OnMethod(
        clazz = "+java.lang.ClassLoader",
        method = "defineClass",
        location = @Location(Kind.RETURN)
    )
    public static void classDefined(@Return Class<?> definedClass) {
        println("defined class " + classes.name(definedClass));
        // The current stack shows which code caused the class to be defined.
        printStack();
        println("----------------------------------------");
    }
}
```

- The handler has no `type` filter. It therefore applies to every `defineClass` overload whose return value can be passed as a `Class<?>`.
- The class name is printed as returned by `ClassInfoService.name(...)`. The script adds no null check, since no special handling was specified.
- The separator is written as a literal string of 40 `-` characters, because loops are not allowed.
