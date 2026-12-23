```java
import io.btrace.core.annotations.BTrace;
import io.btrace.core.annotations.OnMethod;
import io.btrace.core.annotations.Self;

import static io.btrace.core.BTraceUtils.*;

/**
 * Prints a line every time a thread is started in the traced application.
 * <p>
 * The probe is placed at the entry of {@code java.lang.Thread.start()}, and
 * the {@code @Self} parameter gives the {@code Thread} object being started
 * (not the thread that calls {@code start()}). Its name is printed.
 * <p>
 * No arguments or extensions are needed; attach the script to any running
 * Java application.
 */
@BTrace
public class ThreadStart {

    /**
     * Runs on entry to {@code Thread.start()}.
     *
     * @param t the thread about to be started
     */
    @OnMethod(clazz = "java.lang.Thread", method = "start")
    public static void onThreadStart(@Self Thread t) {
        println("starting thread: " + Threads.name(t));
    }
}
```

- The handler matches `start` by name with the default entry location and no `type`. `Thread.start()` has no overloads, so it does not need to pick one.
- The output format is `starting thread: <name>`.
- The thread name comes from `Threads.name(t)` and is joined to the text with `+`. I did not use `concat`.
