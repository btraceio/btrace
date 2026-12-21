```java
import static io.btrace.BTrace.*;

import io.btrace.core.annotations.BTrace;
import io.btrace.core.annotations.Kind;
import io.btrace.core.annotations.Location;
import io.btrace.core.annotations.OnMethod;
import io.btrace.core.annotations.Self;
import io.btrace.core.annotations.TLS;

import java.net.Proxy;
import java.net.URL;

/**
 * Prints every URL to which the traced application successfully opens a
 * connection.
 *
 * <p>The sample shows how to pass a value from an entry handler to the
 * matching return handler on the same thread with a {@code @TLS} field.
 * The entry handlers on {@code java.net.URL.openConnection()} and
 * {@code java.net.URL.openConnection(java.net.Proxy)} remember the URL
 * being opened. The return handler then prints it. The return handler runs
 * only when {@code openConnection} returns normally, so a URL whose
 * connection attempt throws an exception is not printed.
 *
 * <p>The sample uses only the core BTrace API and needs no extensions or
 * other setup.
 */
@BTrace
public class URLTracker {

    /**
     * The URL whose connection is being opened on the current thread, or
     * {@code null} when no {@code openConnection} call is in progress.
     */
    @TLS
    private static URL connecting;

    /**
     * Runs on entry to {@code URL.openConnection()}. This handler takes no
     * traced-method arguments, so the probe goes only into the no-argument
     * overload.
     */
    @OnMethod(clazz = "java.net.URL", method = "openConnection")
    public static void connectionOpening(@Self URL target) {
        remember(target);
    }

    /**
     * Runs on entry to {@code URL.openConnection(Proxy)}. The extra
     * {@code Proxy} parameter makes the probe go only into the overload
     * that takes a proxy.
     */
    @OnMethod(clazz = "java.net.URL", method = "openConnection")
    public static void connectionOpeningViaProxy(@Self URL target, Proxy proxy) {
        remember(target);
    }

    /**
     * Runs just before either {@code openConnection} overload returns.
     * Prints the URL remembered on entry, then clears it for the next call.
     */
    @OnMethod(clazz = "java.net.URL", method = "openConnection",
              location = @Location(Kind.RETURN))
    public static void connectionOpened() {
        if (connecting != null) {
            println("connection opened to " + str(connecting));
            connecting = null;
        }
    }

    // Shared by both entry handlers, because one handler may not call another.
    private static void remember(URL target) {
        connecting = target;
    }
}
```

- The two entry handlers share a small `private static` helper, `remember`, to store the URL.
- The return handler prints only when `connecting` is not `null`. This avoids printing `null` if a return is seen without a matching entry.
- If `openConnection` throws, the return handler does not run, so the stale URL is left in the field. The next entry on that thread overwrites it, so I did not add any extra cleanup.
