```java
import io.btrace.core.annotations.BTrace;
import io.btrace.core.annotations.Injected;
import io.btrace.core.annotations.OnTimer;
import io.btrace.memory.MemoryService;

import static io.btrace.BTrace.println;

/**
 * Prints the memory usage of the traced JVM every 4 seconds: first the heap
 * usage, then the non-heap usage, each under its own heading.
 * <p>
 * The memory figures come from the {@code btrace-memory} extension, which
 * ships with BTrace and needs no setup.
 * <p>
 * This sample is a good starting point for your own memory checks. For
 * example, you could compare the heap usage against a limit and dump the
 * heap once usage goes past it.
 */
@BTrace
public class Memory {
    // Filled in by BTrace; reads the JVM's heap and non-heap usage.
    @Injected
    private static MemoryService memory;

    /**
     * Runs every 4000 ms and prints the current heap and non-heap usage.
     */
    @OnTimer(4000)
    public static void reportMemory() {
        println("heap usage:");
        println(memory.heapUsage());
        println("non-heap usage:");
        println(memory.nonHeapUsage());
    }
}
```

- Each `MemoryUsage` is printed with `println(Object)`, which uses its standard `toString()` form. I did not format the individual fields.
- No blank line is printed between reports. The spec lists only the four lines.
- The heap-dump idea appears only in the class comment as a suggestion. It is not implemented.
