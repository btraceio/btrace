```java
import io.btrace.core.annotations.BTrace;
import io.btrace.core.annotations.OnMethod;

import static io.btrace.core.BTraceUtils.*;

/**
 * Shows that a BTrace script may trace classes of the JDK itself, and may
 * also call into those same classes from its handlers.
 * <p>
 * Every time the traced application calls
 * {@code java.lang.System.getProperty(String)}, this script prints the name
 * of the requested property and then its value. The value is read with the
 * BTrace function {@code Sys.Env.property(String)}, which itself ends up
 * calling {@code System.getProperty}.
 * <p>
 * You might expect this to recurse forever: the handler calls
 * {@code System.getProperty}, which would fire the probe again, which would
 * call {@code System.getProperty} again, and so on. It does not, because
 * BTrace does not run probes while a handler is already running on the
 * same thread. The call made from inside the handler is simply not traced.
 */
@BTrace
public class SysProp {

    /**
     * Runs on entry to {@code System.getProperty(String)}. The single
     * {@code String} parameter receives the property name passed by the
     * application, and also restricts the probe to that one-argument
     * overload.
     */
    @OnMethod(
        clazz = "java.lang.System",
        method = "getProperty"
    )
    public static void onGetProperty(String name) {
        println(name);
        // Calls back into System.getProperty; this is safe because BTrace
        // does not fire probes from inside a handler.
        println(Sys.Env.property(name));
    }
}
```

- I chose the `getProperty(String)` overload by giving the handler a single `String` parameter, not by adding a `type` attribute.
- The name and the value are printed on two separate lines, with no labels.
- The handler is named `onGetProperty`.
