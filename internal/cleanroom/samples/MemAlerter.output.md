```java
import static io.btrace.BTrace.*;

import io.btrace.core.annotations.BTrace;
import io.btrace.core.annotations.OnLowMemory;
import java.lang.management.MemoryUsage;

/**
 * Shows low-memory alerts. When the old-generation memory pool crosses a usage threshold
 * (here 6,000,000 bytes), the script prints the pool's current usage.
 *
 * <p>The old-generation pool is named after the garbage collector the traced JVM uses:
 *
 * <ul>
 *   <li>{@code G1 Old Gen} with the G1 collector (the default from JDK 9 on);
 *   <li>{@code PS Old Gen} with the Parallel collector (the default on JDK 8);
 *   <li>{@code Tenured Gen} with the Serial collector.
 * </ul>
 *
 * <p>Change the {@code pool} attribute below to match the collector of the JVM you trace. If the
 * name is wrong, the BTrace agent prints a warning that lists the memory pools available.
 *
 * <p>The handler only prints here, but it could do something else, for example dump the heap.
 */
@BTrace
public class MemAlerter {

    /**
     * Runs when the usage of the {@code G1 Old Gen} pool crosses 6,000,000 bytes.
     *
     * @param usage the pool's memory usage at the time the threshold was crossed
     */
    @OnLowMemory(pool = "G1 Old Gen", threshold = 6000000)
    public static void poolAboveThreshold(MemoryUsage usage) {
        println("memory pool above threshold: " + str(usage));
    }
}
```

- The usage is turned into text with `str(usage)` and added to the fixed text with `+`. That keeps the whole message on a single `println` call.
- The threshold is written as the literal `6000000` straight in the annotation. There is no named constant for it.
