```java
import io.btrace.core.annotations.BTrace;
import io.btrace.core.annotations.OnTimer;

import static io.btrace.core.BTraceUtils.*;

/**
 * Shows how to run several timers with different periods in one script.
 * <p>
 * When the script is loaded it prints the traced JVM's version and the time
 * the JVM was started. After that, two timers run independently:
 * <ul>
 *   <li>every second, the JVM's uptime is printed;</li>
 *   <li>every 3 seconds, the current time in milliseconds is printed.</li>
 * </ul>
 * Every timer line is prefixed with the period it comes from, so the output
 * of the two timers can be told apart.
 * <p>
 * No special arguments are needed: attach the script to any running JVM.
 */
@BTrace
public class Timers {

    // Runs once, when the script is loaded into the traced JVM.
    static {
        println("JVM version: " + Sys.VM.vmVersion());
        println("JVM start time (ms): " + str(Sys.VM.vmStartTime()));
    }

    /**
     * Fires every 1000 ms and prints how long the traced JVM has been running.
     */
    @OnTimer(1000)
    public static void everySecond() {
        println("[1 s timer] JVM uptime (ms): " + str(Sys.VM.vmUptime()));
    }

    /**
     * Fires every 3000 ms and prints the current wall-clock time.
     */
    @OnTimer(3000)
    public static void everyThreeSeconds() {
        println("[3 s timer] current time (ms): " + str(Time.millis()));
    }
}
```

- The startup information is printed from a static initializer because it is the code that runs once when the script loads.
- Both times are printed as raw milliseconds, with no date formatting.
- Each timer line starts with a label (`[1 s timer]` or `[3 s timer]`) that names its period.
- Long values are converted with `str(...)` before they are joined with `+`.
