```java
import io.btrace.core.annotations.BTrace;
import io.btrace.core.annotations.Injected;
import io.btrace.core.annotations.OnMethod;
import io.btrace.sysprops.SystemPropertiesService;

import static io.btrace.BTrace.println;

/**
 * Shows that a script may trace JDK classes and may also call into them from
 * its handlers.
 *
 * <p>Every time the traced application calls
 * {@code java.lang.System.getProperty(String)}, this script prints the name of
 * the requested property together with its value. The value is read through
 * {@link SystemPropertiesService} (from the {@code btrace-sysprops} extension,
 * which ships with BTrace and needs no setup).
 *
 * <p>Reading the value may itself end up calling
 * {@code System.getProperty}, the very method being traced. This does not
 * recurse forever: BTrace does not run probes while a handler is already
 * running, so calls made from inside the handler are not traced again.
 */
@BTrace
public class SysProp {

    /** Filled in by BTrace; gives access to the traced JVM's system properties. */
    @Injected
    private static SystemPropertiesService properties;

    /**
     * Runs on entry to {@code System.getProperty(String)}. The single
     * {@code String} parameter receives the property name, which also
     * restricts the probe to that one-argument overload.
     */
    @OnMethod(clazz = "java.lang.System", method = "getProperty", type = "java.lang.String (java.lang.String)")
    public static void propertyRequested(String key) {
        println("system property " + key + " = " + properties.property(key));
    }
}
```

- I gave `@OnMethod` an explicit `type` for the `getProperty(String)` overload. The handler's single `String` parameter would already exclude the two-argument overload, but the `type` makes the target obvious to a reader.
- Only the specific annotation classes and `println` are imported, not wildcards.
- A property that is not set is printed as `null`, which is what string concatenation does with the service's return value.
