```java
import io.btrace.core.annotations.BTrace;
import io.btrace.core.annotations.OnMethod;
import io.btrace.core.annotations.ProbeClassName;
import io.btrace.core.annotations.ProbeMethodName;

import static io.btrace.BTrace.println;

/**
 * Demonstrates subtype matching with a {@code +} class pattern.
 *
 * <p>The class pattern {@code "+java.lang.Runnable"} matches the
 * {@code java.lang.Runnable} interface and every class that implements it,
 * directly or through a superclass or superinterface. Each time the
 * {@code run()} method of any such class is entered, the script prints the
 * name of the traced class and method.
 *
 * <p>No extensions or extra setup are needed. Attach the script to any Java
 * application that runs {@code Runnable}s (for example, one that starts
 * threads or uses executors) and watch the output.
 */
@BTrace
public class SubtypeTracer {

    /**
     * Runs on entry to {@code run()} in every implementation of
     * {@code java.lang.Runnable}.
     *
     * <p>The leading {@code +} in {@code clazz} asks BTrace to match the
     * named type and all of its subtypes, instead of only the type itself.
     * No {@code location} is given, so the probe is placed at method entry.
     *
     * @param probedClass  the name of the class whose {@code run()} was entered
     * @param probedMethod the name of the traced method (always {@code run} here)
     */
    @OnMethod(clazz = "+java.lang.Runnable", method = "run")
    public static void runEntered(@ProbeClassName String probedClass,
                                  @ProbeMethodName String probedMethod) {
        println("entering " + probedClass + "." + probedMethod);
    }
}
```

- No `type` is given, so the probe goes into every `run` method of matching classes. Because the handler has no unannotated parameters, it still fits `run()` with no arguments.
- The probe uses the default `Kind.ENTRY` location, and I did not write an explicit `@Location`.
- The class name and method name are joined with `+` concatenation, not `concat(...)`.
