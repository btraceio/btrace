```java
import io.btrace.core.annotations.BTrace;
import io.btrace.core.annotations.OnMethod;
import io.btrace.core.annotations.OnTimer;
import io.btrace.core.annotations.Property;

import static io.btrace.core.BTraceUtils.*;

/**
 * Publishes script state as a JMX MBean attribute.
 *
 * <p>The {@code @Property} field {@link #count} counts calls to
 * {@code java.lang.Thread.start()} and is also printed every 2 seconds.
 * While the script runs, a JMX client such as JConsole or VisualVM connected
 * to the traced JVM shows {@code count} as an attribute of the script's MBean.
 *
 * <p>This sample needs the {@code btrace-jmx} extension. The extension ships
 * with the BTrace distribution, but it uses reflection on the script's fields,
 * so the permission policy of the traced JVM must allow it first:
 * <pre>
 *   btracex policy set --allowExtensions btrace-jmx
 * </pre>
 *
 * <p>The MBean is registered under the object name {@code btrace:name=<name>}.
 * {@code <name>} is the script's {@code @BTrace(name = ...)} if one is given,
 * and otherwise the class name of the loaded script. The MBean is unregistered
 * when the script exits.
 */
@BTrace
public class ThreadCounterBean {

    /**
     * Number of threads started since the script was loaded.
     * {@code @Property} publishes this field as an MBean attribute.
     */
    @Property
    private static long count;

    /**
     * Runs on entry to {@code Thread.start()} and counts the call.
     */
    @OnMethod(clazz = "java.lang.Thread", method = "start")
    public static void onThreadStart() {
        count++;
    }

    /**
     * Prints the current count every 2 seconds.
     */
    @OnTimer(2000)
    public static void printCount() {
        println("thread count = " + count);
    }
}
```

- I left `@BTrace` without a `name`, so the MBean is registered under the script's class name.
- The counter is a `private static` field, and the output has the form `thread count = N`.
- `count++` is not atomic: if several threads start at the same moment, an update can be lost. I accepted this because the script may not use `synchronized`.
