```java
import io.btrace.core.annotations.BTrace;
import io.btrace.core.annotations.OnTimer;

import static io.btrace.core.BTraceUtils.*;

/**
 * This sample prints the memory usage of the traced JVM every 4 seconds.
 * Each report contains a heading and the current heap usage, followed by
 * a heading and the current non-heap usage.
 * <p>
 * The script needs no arguments; attach it to any running JVM.
 * <p>
 * You can extend this sample to do more. For example, you could check the
 * used heap against a limit and call {@code Sys.Memory.dumpHeap(fileName)}
 * to write a heap dump once usage goes past that limit.
 */
@BTrace
public class Memory {

    /**
     * Runs every 4 seconds (4000 ms) and prints the heap and non-heap
     * memory usage of the traced JVM.
     */
    @OnTimer(4000)
    public static void printMem() {
        println("Heap:");
        println(Sys.Memory.heapUsage());
        println("Non-Heap:");
        println(Sys.Memory.nonHeapUsage());
    }
}
```

- The handler is named `printMem`. The headings are `"Heap:"` and `"Non-Heap:"`.
- Each `MemoryUsage` value is printed with `println(Object)`. This uses the value's own string form and does not format it any further.
- No blank line or separator goes between the reports.
