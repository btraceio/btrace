```java
import io.btrace.core.annotations.BTrace;
import io.btrace.core.annotations.Kind;
import io.btrace.core.annotations.Location;
import io.btrace.core.annotations.OnMethod;
import io.btrace.core.annotations.ProbeClassName;
import io.btrace.core.annotations.ProbeMethodName;

import static io.btrace.core.BTraceUtils.*;

/**
 * Shows line probes. Every time execution reaches a source line in any
 * method of {@code java.lang.Thread}, this script prints the class name,
 * method name and line number, for example {@code java.lang.Thread.run:42}.
 * <p>
 * The probe uses {@code line = -1}, which matches every line. To fire only
 * at one specific line, give that line number instead, for example
 * {@code @Location(value = Kind.LINE, line = 42)}.
 * <p>
 * Note that tracing every line of a commonly used class produces a lot of
 * output; this sample is meant to illustrate the feature.
 */
@BTrace
public class AllLines {

    /**
     * Runs at every source line of every method in java.lang.Thread.
     *
     * @param pcn  the traced class name
     * @param pmn  the traced method name
     * @param line the source line number reached
     */
    @OnMethod(
        clazz = "java.lang.Thread",
        method = "/.*/",
        location = @Location(value = Kind.LINE, line = -1)
    )
    public static void online(@ProbeClassName String pcn, @ProbeMethodName String pmn, int line) {
        println(pcn + "." + pmn + ":" + line);
    }
}
```

- Matched all methods with the regular expression `"/.*/"`.
- Built the output with string concatenation (`+`) and printed it with the top-level `println`.
- Added a note in the class comment that tracing every line produces a lot of output.
