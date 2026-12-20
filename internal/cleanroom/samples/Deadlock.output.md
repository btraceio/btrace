```java
import io.btrace.core.annotations.BTrace;
import io.btrace.core.annotations.OnTimer;

import static io.btrace.core.BTraceUtils.*;

/**
 * Shows the BTrace deadlock detector.
 * <p>
 * Every 4 seconds this script checks the traced JVM for deadlocked
 * threads and prints any it finds, together with their stack traces.
 * If no threads are deadlocked, nothing is printed for that check.
 * <p>
 * No arguments are needed: attach the script to any running JVM.
 */
@BTrace
public class Deadlock {

    /**
     * Runs every 4000 milliseconds and prints the threads that are
     * currently deadlocked in the traced JVM, including their stacks.
     */
    @OnTimer(4000)
    public static void checkDeadlocks() {
        Threads.deadlocks();
    }
}
```

- I called `Threads.deadlocks()` with no arguments because it prints the stacks, which is what the specification asks for. I did not use `deadlocks(true)`.
- The script prints no header or timestamp, so output appears only when a deadlock is found.
- The timer interval is the literal `4000` milliseconds. It cannot be configured.
