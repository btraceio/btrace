```java
import io.btrace.core.annotations.BTrace;

import static io.btrace.core.BTraceUtils.*;

/**
 * A BTrace sample that works like the JDK's {@code jinfo} tool.
 *
 * <p>When attached to a running JVM, this script prints, in order:
 * <ol>
 *   <li>the system properties of the traced JVM,</li>
 *   <li>the JVM arguments (flags) the traced JVM was started with,</li>
 *   <li>the environment variables of the traced JVM's process.</li>
 * </ol>
 * Each section is preceded by a heading. All the work happens in the static
 * initializer, so the script needs no probes: it prints the information once
 * and then exits (with status 0), leaving the traced application running.
 *
 * <p>To run it, attach it to the target JVM by its process id, for example
 * {@code btrace <pid> JInfo.java}.
 */
@BTrace
public class JInfo {
    // Runs once when the script is loaded into the traced JVM.
    static {
        println("System Properties:");
        printProperties();

        println("VM Flags:");
        printVmArguments();

        println("OS Environment:");
        printEnv();

        // End the script (not the traced application) with status 0.
        Sys.exit(0);
    }
}
```

- Heading text is "System Properties:", "VM Flags:" and "OS Environment:". I did not add blank lines or separators between the sections.
- I ended the script with `Sys.exit(0)`. The top-level `exit(0)` would have worked too.
- The script has no handlers. Nothing in the specification calls for one, so there is no `@OnExit` handler either.
