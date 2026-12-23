```java
import io.btrace.core.annotations.BTrace;
import io.btrace.core.annotations.Kind;
import io.btrace.core.annotations.Location;
import io.btrace.core.annotations.OnMethod;
import io.btrace.core.annotations.TLS;

import java.io.File;

import static io.btrace.BTrace.*;

/**
 * Prints the files that the traced Java application opens through
 * {@code java.io.FileInputStream} and {@code java.io.FileOutputStream}.
 *
 * <p>Two constructors are traced:
 * <ul>
 *   <li>{@code FileInputStream(File)}: the file is reported as opened for reading;</li>
 *   <li>{@code FileOutputStream(File, boolean)}: the file is reported as opened for writing.</li>
 * </ul>
 * The other {@code File}- and {@code String}-based constructors of these classes delegate to
 * these two, so files opened through them are reported as well.
 *
 * <p>The file is recorded in a per-thread field when a constructor starts and is printed only
 * when that constructor returns. A constructor that fails, for example because the file does
 * not exist, does not reach its return point, so the file is not reported.
 *
 * <p>Streams created from a {@code java.io.FileDescriptor} are not reported, because no file
 * name is passed to those constructors.
 *
 * <p>The sample needs no extensions and no special setup.
 */
@BTrace
public class FileTracker {

    /**
     * The file whose stream is being constructed on the current thread, as text. It is set
     * when a traced constructor starts and is cleared when that constructor returns.
     */
    @TLS
    private static String openedFile;

    /**
     * Runs when a {@code FileInputStream(File)} constructor starts: remember the file.
     */
    @OnMethod(clazz = "java.io.FileInputStream", method = "<init>")
    public static void inputStreamOpening(File file) {
        openedFile = str(file);
    }

    /**
     * Runs just before the {@code FileInputStream(File)} constructor returns normally: the
     * file is now open for reading.
     */
    @OnMethod(clazz = "java.io.FileInputStream", method = "<init>",
              type = "void (java.io.File)",
              location = @Location(Kind.RETURN))
    public static void inputStreamOpened() {
        println("input stream opened on " + openedFile);
        openedFile = null;
    }

    /**
     * Runs when a {@code FileOutputStream(File, boolean)} constructor starts: remember the
     * file. The {@code append} flag is only needed to select this constructor.
     */
    @OnMethod(clazz = "java.io.FileOutputStream", method = "<init>")
    public static void outputStreamOpening(File file, boolean append) {
        openedFile = str(file);
    }

    /**
     * Runs just before the {@code FileOutputStream(File, boolean)} constructor returns
     * normally: the file is now open for writing.
     */
    @OnMethod(clazz = "java.io.FileOutputStream", method = "<init>",
              type = "void (java.io.File, boolean)",
              location = @Location(Kind.RETURN))
    public static void outputStreamOpened() {
        println("output stream opened on " + openedFile);
        openedFile = null;
    }
}
```

- The entry handlers do not set `type`. Their parameter lists (`File` and `File, boolean`) already select only the intended constructors. Only the return handlers, which take no parameters, are restricted with `type`, as the specification asks.
- The return handlers print the recorded value directly, with no null check. With `type` restricting them to the same constructor as the entry handler, the field is always set on the same thread at that point.
- The class comment says that constructors which delegate to the traced ones (for example `FileInputStream(String)`) are reported too. This is just how the probes behave, and it is noted so readers know what to expect.
