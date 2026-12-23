```java
import static io.btrace.core.BTraceUtils.*;

import io.btrace.core.annotations.BTrace;
import io.btrace.core.annotations.OnMethod;
import io.btrace.core.annotations.OnTimer;
import io.btrace.core.annotations.Self;
import java.lang.reflect.Field;

/**
 * Helps find {@code java.io.FileInputStream} objects that are never closed
 * and are instead left for the garbage collector to clean up.
 *
 * <p>The script traces both {@code FileInputStream.finalize()} and
 * {@code FileInputStream.close()}. For each call it prints the stream, its
 * fields and the fields of its file descriptor ({@code fd}). For
 * {@code close()} it also prints the calling thread and its stack, so you can
 * see where streams are closed properly. A stream that shows up only in the
 * "finalizing" output was never closed by the application.
 *
 * <p>To make finalization happen promptly, the script asks the JVM to run
 * pending finalizers every 4 seconds.
 *
 * <p>Note: {@code FileInputStream.finalize()} exists only on older JDKs. On
 * newer JDKs the finalize probe matches nothing and only the close() output
 * is produced.
 */
@BTrace
public class FinalizeTracker {
    // The "fd" field of java.io.FileInputStream, looked up once at load time.
    private static Field fdField;

    static {
        fdField = field("java.io.FileInputStream", "fd");
    }

    /**
     * Every 4 seconds, ask the JVM to run any pending finalizers.
     */
    @OnTimer(4000)
    public static void runFinalizers() {
        runFinalization();
    }

    /**
     * A FileInputStream is being finalized by the garbage collector.
     */
    @OnMethod(clazz = "java.io.FileInputStream", method = "finalize")
    public static void onFinalize(@Self Object stream) {
        println(concat("finalizing ", str(stream)));
        printStreamFields(stream);
        println("==========================");
    }

    /**
     * A FileInputStream is being closed explicitly; show who closes it.
     */
    @OnMethod(clazz = "java.io.FileInputStream", method = "close")
    public static void onClose(@Self Object stream) {
        println(concat("closing ", str(stream)));
        println(concat("thread: ", str(Threads.currentThread())));
        printStreamFields(stream);
        Threads.jstack();
        println("==========================");
    }

    // Prints the stream's own fields, then the fields of its file descriptor.
    private static void printStreamFields(Object stream) {
        printFields(stream);
        Object fd = get(fdField, stream);
        printFields(fd);
    }
}
```

- The `fd` field is looked up in a static initializer and kept in a private static `Field`, so it is looked up only once.
- The `close()` probe has no `type`. `FileInputStream.close()` has no overloads, so it is not needed.
- The current thread is printed with `str(Threads.currentThread())`.
- The output first lists the stream's own fields and then the fields of its `fd` value. Both handlers use one shared `private static` helper for this.
- The separator line is a row of `=` characters.
