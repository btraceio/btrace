```java
import static io.btrace.core.BTraceUtils.*;

import io.btrace.core.annotations.BTrace;
import io.btrace.core.annotations.OnMethod;

/**
 * Shows how to pass arguments to a BTrace script from the command line.
 *
 * <p>Arguments are given as {@code key=value} pairs after the script name. This script expects
 * an argument {@code thread=<name>}. When a thread with that name starts running (that is, when
 * {@code java.lang.Thread.run()} is entered on it), the script prints a line saying so.
 *
 * <p>To run it, for example:
 *
 * <pre>
 *     btrace &lt;pid&gt; CommandArg.java thread=main
 * </pre>
 *
 * <p>Inside the script, the value of an argument is read with {@code Sys.$("key")}, which returns
 * {@code null} if the user did not give that argument.
 */
@BTrace
public class CommandArg {

    /**
     * Runs on entry to java.lang.Thread.run(). Reads the "thread" argument from the command
     * line and, if the current thread's name equals it, reports that the thread has started.
     */
    @OnMethod(clazz = "java.lang.Thread", method = "run")
    public static void onThreadRun() {
        // The value given as thread=<name> on the BTrace command line, or null if none.
        String wanted = Sys.$("thread");
        if (wanted == null) {
            return;
        }

        String current = Threads.name(Threads.currentThread());
        if (Strings.strcmp(current, wanted) == 0) {
            println("thread " + current + " has started");
        }
    }
}
```

- The `thread` argument is read with `Sys.$("thread")` inside the handler on every call. I did not cache it in a static field.
- If the user does not give `thread=...`, the handler does nothing. It prints no warning.
- The probe targets only `java.lang.Thread.run()`, exactly as specified. It does not use `+java.lang.Thread`, so subclasses that override `run()` without calling `super.run()` are not reported.
- The output line reads `thread <name> has started`.
