```java
import io.btrace.core.annotations.BTrace;
import io.btrace.core.annotations.Kind;
import io.btrace.core.annotations.Location;
import io.btrace.core.annotations.OnMethod;
import io.btrace.core.annotations.ProbeClassName;
import io.btrace.core.annotations.ProbeMethodName;

import static io.btrace.BTrace.println;

/**
 * Demonstrates line probes ({@link Kind#LINE}).
 *
 * <p>Whenever execution reaches a source line in any method of {@code java.lang.Thread}, this
 * script prints the traced class name, the method name and the line number, for example:
 *
 * <pre>
 * java.lang.Thread.run at line 42
 * </pre>
 *
 * <p>The probe below uses {@code line = -1}, which means "every line". To fire only at one
 * particular line, give that line number instead, for example
 * {@code @Location(value = Kind.LINE, line = 150)}.
 *
 * <p>Line probes need line number information in the traced classes; classes compiled without
 * debug line tables report no lines. Note that tracing every line of a heavily used class such
 * as {@code java.lang.Thread} can produce a lot of output.
 */
@BTrace
public class AllLines {

    /**
     * Runs each time execution reaches a source line in any method of {@code java.lang.Thread}.
     *
     * @param probedClass  the name of the traced class
     * @param probedMethod the name of the traced method
     * @param lineNumber   the source line that was reached
     */
    @OnMethod(
            clazz = "java.lang.Thread",
            method = "/.*/",
            location = @Location(value = Kind.LINE, line = -1)
    )
    public static void lineReached(@ProbeClassName String probedClass,
                                   @ProbeMethodName String probedMethod,
                                   int lineNumber) {
        println(probedClass + "." + probedMethod + " at line " + lineNumber);
    }
}
```

- Every method of `java.lang.Thread` is matched with the regular expression `"/.*/"`. Constructors are left out of the spec's wording, but the pattern may also match them.
- The output line is built with `+` string concatenation and printed with `println(String)`.
- The class comment gives a concrete example of a single-line probe (`line = 150`). It also adds two notes: lines are only reported when the class has line-number debug info, and tracing every line can produce a lot of output.
