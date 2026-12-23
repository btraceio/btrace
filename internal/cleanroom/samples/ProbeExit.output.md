```java
import io.btrace.core.annotations.BTrace;
import io.btrace.core.annotations.OnExit;
import io.btrace.core.annotations.OnTimer;

import static io.btrace.BTrace.exit;
import static io.btrace.BTrace.println;

/**
 * Shows how a BTrace script can end itself and react to its own exit with {@code @OnExit}.
 *
 * <p>A timer fires once a second and prints the running tick count. On the fifth tick the
 * script calls {@code exit(0)}. This ends the BTrace script only. The traced application keeps
 * running, and BTrace removes the script's probes from it.
 *
 * <p>Before the script goes away, BTrace runs the {@code @OnExit} handler once, passing the
 * status given to {@code exit(int)}. Use that handler to print a final summary or to clean up.
 *
 * <p>The script needs no extensions and no script arguments. It can be attached to any
 * running JVM.
 */
@BTrace
public class ProbeExit {

    /** Number of timer ticks seen so far. */
    private static volatile int ticks;

    /**
     * Runs every second. Prints the count after this tick and ends the script at the fifth tick.
     */
    @OnTimer(1000)
    public static void tick() {
        ticks = ticks + 1;
        println("tick " + ticks);
        if (ticks == 5) {
            // Ends this BTrace script, not the traced application.
            exit(0);
        }
    }

    /**
     * Runs once when the script exits through {@code exit(int)}. This is the place for a final
     * summary or clean-up.
     *
     * @param status the status passed to {@code exit(int)}
     */
    @OnExit
    public static void scriptExiting(int status) {
        println("script exiting with status " + status);
    }
}
```

- The "greeting and count" is the single specified line `tick <ticks>`. I added no separate greeting text because the spec lists only two printed lines.
- The `ticks` field is `private`. The increment is written as `ticks = ticks + 1` so the field is plainly read and then assigned.
- The script exits on the tick where `ticks == 5`, so `tick 5` is printed before the exit.
