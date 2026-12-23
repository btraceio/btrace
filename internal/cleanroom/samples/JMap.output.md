```java
import static io.btrace.core.BTraceUtils.*;

import io.btrace.core.annotations.BTrace;

/**
 * Dumps the heap of the traced JVM to a file, like the JDK's {@code jmap -dump}
 * command, and then exits. All the work is done in the static initializer,
 * so the script has no handlers.
 *
 * <p>Choose the file name with a {@code file=<name>} argument after the script
 * name on the BTrace command line, for example:
 *
 * <pre>
 *   btrace &lt;pid&gt; JMap.java file=myapp.hprof
 * </pre>
 *
 * Without the argument the heap is dumped to {@code heap.hprof}.
 *
 * <p>Rules for the file name:
 * <ul>
 *   <li>It must be a plain file name, without any directory part.</li>
 *   <li>It must end in {@code .hprof}; the JVM refuses other names.</li>
 *   <li>The file is written by the traced JVM, not by the BTrace client. BTrace
 *       puts it into a directory it creates under the traced JVM's working
 *       directory, so look for it there, not where you ran the client.</li>
 * </ul>
 */
@BTrace
public class JMap {
    static {
        // Take the file name from the "file=<name>" argument, if one was given.
        String name = Sys.$("file");
        if (name == null) {
            name = "heap.hprof";
        }

        // Dump the heap of the traced JVM and report where it went.
        Sys.Memory.dumpHeap(name);
        println("Heap dumped to " + name);

        // Nothing else to do: end the script (the traced application keeps running).
        Sys.exit(0);
    }
}
```

- The default name is set with an `if` on `null`, not a ternary, so it reads plainly.
- The message is `Heap dumped to <name>`, using the name exactly as given. The script does not try to show the directory BTrace creates; the class comment explains where to find the file.
- The script does not check that the name ends in `.hprof` or has no directory. It leaves that to the JVM, as the specification describes.
- `Sys.exit(0)` ends the script after the message is printed.
