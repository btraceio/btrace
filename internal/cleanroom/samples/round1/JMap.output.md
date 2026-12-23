```java
import static io.btrace.core.BTraceUtils.*;

import io.btrace.core.annotations.BTrace;

/**
 * Dumps the heap of the traced JVM to a file, much like the JDK's
 * {@code jmap -dump} command, and then ends the script.
 *
 * <p>All the work happens in the static initializer, so the dump is taken as
 * soon as the script is loaded. The script has no handlers.
 *
 * <p>The name of the dump file is given as a {@code file=<name>} argument
 * after the script name on the BTrace command line, for example:
 *
 * <pre>
 *     btrace &lt;pid&gt; JMap.java file=/tmp/myapp-heap.bin
 * </pre>
 *
 * If no {@code file} argument is given, the heap is written to
 * {@code heap.bin}. A relative name is resolved by the traced JVM, against
 * its working directory.
 */
@BTrace
public class JMap {
    static {
        // Read the "file=<name>" argument from the command line, if any.
        String fileName = Sys.$("file");
        if (fileName == null) {
            fileName = "heap.bin";
        }

        // Write the heap dump of the traced JVM.
        Sys.Memory.dumpHeap(fileName);
        println("heap dump written to " + fileName);

        // The work is done; end the script (the traced application keeps running).
        Sys.exit(0);
    }
}
```

- An empty `file=` argument (an empty string, not `null`) is passed through unchanged; only a missing argument falls back to `heap.bin`.
- The message reports the file name as given, not resolved to an absolute path.
- I used `Sys.exit(0)` rather than the top-level `exit(0)`. Both end the script; `Sys.exit` makes it clearer that only the script stops.
