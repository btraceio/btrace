```java
import io.btrace.core.annotations.BTrace;
import io.btrace.core.annotations.Kind;
import io.btrace.core.annotations.Location;
import io.btrace.core.annotations.OnMethod;
import io.btrace.core.annotations.Self;
import io.btrace.core.annotations.TLS;

import java.io.File;

import static io.btrace.core.BTraceUtils.*;

/**
 * Prints the files a Java application opens for reading and writing.
 *
 * <p>The script traces two constructors:
 * <ul>
 *   <li>{@code java.io.FileInputStream(java.io.File)} reports a file opened for reading.</li>
 *   <li>{@code java.io.FileOutputStream(java.io.File, boolean)} reports a file opened for
 *       writing.</li>
 * </ul>
 * The other {@code File}-based and {@code String}-based constructors of these classes delegate
 * to the two above, so they are covered as well.
 *
 * <p>The file is recorded on constructor entry in a per-thread ({@code @TLS}) field. It is
 * printed, and the field cleared, only when the constructor returns. A constructor that fails,
 * for example because the file does not exist, throws instead of returning, so it is not
 * reported.
 *
 * <p>Streams created from a {@code java.io.FileDescriptor} are not reported, because no
 * {@code File} is involved.
 */
@BTrace
public class FileTracker {
    // The file passed to the FileInputStream constructor that is running on this thread.
    @TLS
    private static File inFile;

    // The file passed to the FileOutputStream constructor that is running on this thread.
    @TLS
    private static File outFile;

    /**
     * Entry of FileInputStream(File): remember the file until the constructor returns.
     */
    @OnMethod(clazz = "java.io.FileInputStream", method = "<init>",
              type = "void (java.io.File)")
    public static void onNewFileInputStream(@Self Object self, File f) {
        inFile = f;
    }

    /**
     * Normal return of FileInputStream(File): the file is open for reading.
     */
    @OnMethod(clazz = "java.io.FileInputStream", method = "<init>",
              type = "void (java.io.File)",
              location = @Location(Kind.RETURN))
    public static void onNewFileInputStreamReturn() {
        if (inFile != null) {
            report("opened for reading: ", inFile);
            inFile = null;
        }
    }

    /**
     * Entry of FileOutputStream(File, boolean): remember the file until the constructor returns.
     */
    @OnMethod(clazz = "java.io.FileOutputStream", method = "<init>",
              type = "void (java.io.File, boolean)")
    public static void onNewFileOutputStream(@Self Object self, File f, boolean append) {
        outFile = f;
    }

    /**
     * Normal return of FileOutputStream(File, boolean): the file is open for writing.
     */
    @OnMethod(clazz = "java.io.FileOutputStream", method = "<init>",
              type = "void (java.io.File, boolean)",
              location = @Location(Kind.RETURN))
    public static void onNewFileOutputStreamReturn() {
        if (outFile != null) {
            report("opened for writing: ", outFile);
            outFile = null;
        }
    }

    // Prints one line: the message followed by the file.
    private static void report(String message, File f) {
        println(Strings.strcat(message, str(f)));
    }
}
```

- I repeated `type` on the entry handlers as well as the return handlers, so each pair targets exactly the same constructor.
- I used two separate `@TLS` fields, one for input streams and one for output streams, so the two kinds cannot overwrite each other's file.
- Each return handler checks for `null` before printing.
- The output format is `opened for reading: <file>` and `opened for writing: <file>`. The text is built by a shared `private static` helper.
- The entry handlers take `@Self` but do not use it.
