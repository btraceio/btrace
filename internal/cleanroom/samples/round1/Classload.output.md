```java
import io.btrace.core.annotations.BTrace;
import io.btrace.core.annotations.Kind;
import io.btrace.core.annotations.Location;
import io.btrace.core.annotations.OnMethod;
import io.btrace.core.annotations.Return;

import static io.btrace.core.BTraceUtils.*;

/**
 * Reports every class that a class loader defines.
 *
 * <p>The script probes the return of every {@code defineClass} method in
 * {@code java.lang.ClassLoader} and in all of its subclasses. Because subclasses
 * are included, custom loaders in the application are covered as well as the
 * JDK's own loaders. For each class defined, the script prints the class name,
 * then the stack of the current thread (showing the code that caused the class
 * to be defined), then a separator line.
 *
 * <p>No arguments are needed. Attach the script to a running JVM with the
 * BTrace client. Expect a lot of output if the application is still loading
 * classes.
 */
@BTrace
public class Classload {

    /**
     * Runs just before any {@code defineClass} overload of
     * {@code java.lang.ClassLoader} or a subclass returns.
     *
     * @param cl the class that was just defined (the method's return value)
     */
    @OnMethod(
        clazz = "+java.lang.ClassLoader",
        method = "defineClass",
        location = @Location(Kind.RETURN)
    )
    public static void defineClass(@Return Class<?> cl) {
        // Name of the newly defined class
        println("Class defined: " + Reflective.name(cl));
        // Where it was defined: the stack of the thread that defined it
        Threads.jstack();
        println("==========================");
    }
}
```

- I gave no `type` attribute, so the probe goes into every `defineClass` overload. They all return `Class`, so one `@Return Class<?>` handler covers all of them.
- The class name is printed with `Reflective.name(cl)` and a short `"Class defined: "` prefix.
- The separator is a line of `=` characters.
