```java
import io.btrace.core.annotations.BTrace;
import io.btrace.core.annotations.Kind;
import io.btrace.core.annotations.Location;
import io.btrace.core.annotations.OnMethod;
import io.btrace.core.annotations.Self;
import io.btrace.core.annotations.TLS;

import static io.btrace.core.BTraceUtils.*;

/**
 * Prints the stack trace of every {@code java.lang.Throwable} at the moment it is created.
 * This reveals exceptions the traced application catches and silently ignores.
 * <p>
 * The script records the new throwable when any {@code Throwable} constructor starts.
 * It prints the stack trace when the constructor returns. Subclass constructors also call
 * a {@code Throwable} constructor, so every exception and error is reported.
 * <p>
 * Assumption: an exception is thrown right after it is created. The printed stack is
 * therefore taken to be the stack at the throw site.
 * <p>
 * Applications that create many exceptions can produce a lot of output.
 */
@BTrace
public class OnThrow {
    // The throwable under construction. It is @TLS because several threads may create
    // exceptions at the same time, and each thread must see only its own.
    @TLS
    static Throwable currentException;

    // Throwable()
    @OnMethod(clazz = "java.lang.Throwable", method = "<init>", type = "void ()")
    public static void onThrow(@Self Throwable self) {
        currentException = self;
    }

    // Throwable(String message)
    @OnMethod(clazz = "java.lang.Throwable", method = "<init>",
              type = "void (java.lang.String)")
    public static void onThrow1(@Self Throwable self, String message) {
        currentException = self;
    }

    // Throwable(String message, Throwable cause)
    @OnMethod(clazz = "java.lang.Throwable", method = "<init>",
              type = "void (java.lang.String, java.lang.Throwable)")
    public static void onThrow2(@Self Throwable self, String message, Throwable cause) {
        currentException = self;
    }

    // Throwable(Throwable cause)
    @OnMethod(clazz = "java.lang.Throwable", method = "<init>",
              type = "void (java.lang.Throwable)")
    public static void onThrow3(@Self Throwable self, Throwable cause) {
        currentException = self;
    }

    // Runs when any Throwable constructor returns. The throwable is now fully initialized,
    // and its stack trace has been filled in, so it can be printed.
    @OnMethod(clazz = "java.lang.Throwable", method = "<init>",
              location = @Location(Kind.RETURN))
    public static void onThrowReturn() {
        if (currentException != null) {
            Threads.jstack(currentException);
            println("=====================");
            currentException = null;
        }
    }
}
```

Choices made where the specification left room:
- **Selecting overloads:** each entry handler uses an explicit `type` signature, so it is placed only into its own constructor overload. Without one, the no-argument handler could also match constructors that take arguments.
- **Unused parameters:** the entry handlers declare the constructor arguments (message, cause) as parameters even though they never use them. This keeps the signature of each handler matched to its overload.
- **Return handler:** it takes no parameters and reads only the `@TLS` field.
- **Separator:** the separator line is a fixed run of `=` characters.
- **Field type:** the `@TLS` field is typed `Throwable`, and "not set" means it is `null`.
