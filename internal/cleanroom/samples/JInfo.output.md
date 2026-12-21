```java
import io.btrace.core.annotations.BTrace;
import io.btrace.core.annotations.Injected;
import io.btrace.env.EnvironmentService;
import io.btrace.sysprops.SystemPropertiesService;

import static io.btrace.BTrace.exit;
import static io.btrace.BTrace.println;

/**
 * A BTrace version of the JDK's {@code jinfo} tool.
 * <p>
 * When attached, this script prints the system properties, the JVM arguments
 * (flags) and the environment variables of the traced JVM, then exits. It has
 * no handlers: all the work is done once, in the static initializer, which
 * runs as soon as the script is loaded.
 * <p>
 * This sample uses the {@code btrace-sysprops} extension (no setup needed) and
 * the privileged {@code btrace-env} extension. Before running it, allow the
 * privileged extension in the traced JVM's permission policy:
 * <pre>
 * btracex policy set --allowExtensions btrace-env
 * </pre>
 */
@BTrace
public class JInfo {
    // Gives access to the traced JVM's system properties and JVM arguments.
    @Injected
    private static SystemPropertiesService properties;

    // Gives access to the traced JVM's environment variables (privileged).
    @Injected
    private static EnvironmentService environment;

    static {
        println("--- system properties ---");
        properties.printProperties();

        println("--- JVM arguments ---");
        properties.printVmArguments();

        println("--- environment variables ---");
        environment.printEnv();

        // Everything has been printed; end the script (the traced
        // application keeps running).
        exit(0);
    }
}
```

- I imported each API method on its own line (`exit` and `println`) instead of using a wildcard import.
- The injected fields are `private static`, which follows the convention the environment gives for services.
- No blank lines are printed between the sections. Each heading follows straight after the previous section's output.
