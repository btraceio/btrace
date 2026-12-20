```java
import static io.btrace.core.BTraceUtils.*;

import io.btrace.core.annotations.BTrace;
import io.btrace.core.annotations.Export;
import io.btrace.core.annotations.Injected;
import io.btrace.core.annotations.OnMethod;
import io.btrace.core.annotations.OnTimer;
import io.btrace.jvmstat.PerfCounters;

/**
 * Counts the threads the traced application starts and publishes the
 * count as a jvmstat performance counter.
 *
 * <p>A static {@code long} field annotated with {@code @Export} is also
 * published as a jvmstat counter named
 * {@code btrace.<class name>.<field name>}. The class name is the internal
 * one, so for a script in a package the dots become slashes, for example
 * {@code btrace.com/example/X.count}. This script is in the default
 * package, so its counter is {@code btrace.ThreadCounter.count}.
 *
 * <p>This sample needs the {@code btrace-jvmstat} extension. The extension
 * is part of the BTrace distribution. It reads JDK-internal performance
 * data, so the permission policy of the traced JVM must allow it before you
 * run the script:
 *
 * <pre>
 * btracex policy set --allowExtensions btrace-jvmstat
 * </pre>
 *
 * <p>You can also read the counter from outside the traced JVM:
 *
 * <pre>
 * jcmd &lt;pid&gt; PerfCounter.print
 * </pre>
 *
 * <p>Every 2 seconds the script prints the field's value. It then prints
 * the same value again, read back through the {@code PerfCounters}
 * service, to show that the field and the counter agree.
 */
@BTrace
public class ThreadCounter {

    // Published as the jvmstat counter "btrace.ThreadCounter.count".
    @Export
    private static long count;

    // Filled in by BTrace. Reads jvmstat counters by name.
    @Injected
    private static PerfCounters perfCounters;

    /**
     * Runs on entry to Thread.start(). Counts one started thread.
     */
    @OnMethod(clazz = "java.lang.Thread", method = "start")
    public static void onThreadStart() {
        count++;
    }

    /**
     * Runs every 2 seconds. Prints the field, then the counter value read
     * back through the jvmstat extension.
     */
    @OnTimer(2000)
    public static void printCount() {
        println("count (field):         " + count);
        println("count (perf counter):  "
                + perfCounters.perfLong("btrace.ThreadCounter.count"));
    }
}
```

- The script declares the `count` and `perfCounters` fields `private static`. The environment notes don't say what access these fields should have.
- On each timer tick it prints two labelled lines: the field value first, then the counter value. There is no blank separator line between ticks.
- The `@OnMethod` probe for `Thread.start()` leaves out `type`. `start()` has only one overload.
