```java
import io.btrace.core.annotations.BTrace;
import io.btrace.core.annotations.OnExit;
import io.btrace.core.annotations.OnTimer;

import static io.btrace.core.BTraceUtils.*;

/**
 * Demonstrates the {@code @OnExit} probe.
 *
 * <p>A timer fires once a second and prints a greeting together with a running
 * count. On the fifth tick the script calls {@code Sys.exit(0)} to end itself.
 * That triggers the {@code @OnExit} handler, which prints a final message.
 *
 * <p>Exiting here ends only the BTrace script. The traced application keeps
 * running and is not affected. {@code @OnExit} is the right place to print a
 * final summary or do any clean-up before the script goes away.
 *
 * <p>To run it, attach the script to any running JVM. It does not depend on
 * the application's code.
 */
@BTrace
public class ProbeExit {
    // Number of timer ticks seen so far.
    private static int count;

    /**
     * Runs every second. It prints a greeting and the current count, and on
     * the fifth tick it ends the script with status 0.
     */
    @OnTimer(1000)
    public static void ontimer() {
        count++;
        println("hello world: " + count);
        if (count == 5) {
            // This ends the BTrace script, not the traced application.
            Sys.exit(0);
        }
    }

    /**
     * Runs once when the script exits through exit(int). The argument is the
     * exit status. Use this handler for a final summary or for clean-up.
     */
    @OnExit
    public static void onexit(int code) {
        println("BTrace program exits with code " + code);
    }
}
```

- I used `Sys.exit(0)` rather than the top-level `exit(0)`. The comment on that line says it ends the script, not the application.
- The counter is a plain `private static int`. Timer callbacks run one after another, so it needs no synchronization. It is increased before printing, so the first tick prints 1 and the fifth tick prints 5 and then exits.
- The greeting reads "hello world: N", and the exit line includes the exit code.
