```java
import io.btrace.core.annotations.BTrace;

import static io.btrace.core.BTraceUtils.*;

/**
 * A BTrace version of the JDK's {@code jstack} tool.
 *
 * <p>The sample shows that a script needs no handlers at all: all the work is done in the
 * static initializer, which runs once when the script is loaded into the traced JVM. It
 * first reports any deadlocked threads (without their stacks), then prints the stack
 * traces of all threads, and finally ends the script with exit status 0.
 *
 * <p>To run it, attach the BTrace client to the target JVM with this script; no extra
 * arguments or extensions are needed. Only the script ends; the traced application keeps
 * running.
 */
@BTrace
public class JStack {
    static {
        // Report deadlocked threads first, if any; 'false' leaves out their stack traces,
        // because every thread's stack is printed in full just below.
        println("Deadlocked threads:");
        Threads.deadlocks(false);

        // Print the stack traces of all live threads, like 'jstack <pid>'.
        println("All threads:");
        Threads.jstackAll();

        // Nothing more to do: end the script (not the traced application).
        Sys.exit(0);
    }
}
```

- I added a short header line before each section ("Deadlocked threads:" and "All threads:") so the output is easier to read.
- I called `Sys.exit(0)` rather than the top-level `exit(0)`. Both are in the API; `Sys.exit` makes it clear that only the script ends.
