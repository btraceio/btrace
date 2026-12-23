/*
 * Copyright (c) 2026, Jaroslav Bachorik <j.bachorik@btrace.io>.
 * All rights reserved.
 *
 * Licensed under the Apache License, Version 2.0 (the "License");
 * you may not use this file except in compliance with the License.
 * You may obtain a copy of the License at
 *
 *     https://www.apache.org/licenses/LICENSE-2.0
 *
 * Unless required by applicable law or agreed to in writing, software
 * distributed under the License is distributed on an "AS IS" BASIS,
 * WITHOUT WARRANTIES OR CONDITIONS OF ANY KIND, either express or implied.
 * See the License for the specific language governing permissions and
 * limitations under the License.
 */

import static io.btrace.BTrace.*;

import io.btrace.core.annotations.BTrace;
import io.btrace.core.annotations.Injected;
import io.btrace.core.annotations.Kind;
import io.btrace.core.annotations.Location;
import io.btrace.core.annotations.OnMethod;
import io.btrace.core.annotations.Self;
import io.btrace.core.annotations.TLS;
import io.btrace.utils.StackService;

/**
 * Prints the stack trace of every {@code java.lang.Throwable} at the moment
 * it is created.
 *
 * <p>Applications often catch exceptions and silently ignore them. Such
 * exceptions never show up in logs, but they still cost time and can hide
 * real problems. This sample makes them visible by tracing the constructors
 * of {@code java.lang.Throwable}.
 *
 * <p>How it works: on entry to a {@code Throwable} constructor, the new
 * instance is remembered in a per-thread ({@code @TLS}) field, because
 * different threads may be creating exceptions at the same time. When the
 * constructor returns, the stack trace has been filled in, so the script
 * prints it, followed by a separator line, and forgets the instance.
 *
 * <p>The sample assumes that an exception is thrown right after it is
 * created, so the stack trace recorded at creation is the one of the
 * throw site.
 *
 * <p>Uses the {@code btrace-utils} extension (no setup needed).
 */
@BTrace
public class OnThrow {

    /** The throwable being constructed on the current thread, if any. */
    @TLS
    private static Throwable newThrowable;

    /** Prints the stack trace of a given throwable. */
    @Injected
    private static StackService stacks;

    /** Entry to {@code Throwable()}. */
    @OnMethod(clazz = "java.lang.Throwable", method = "<init>",
              type = "void ()")
    public static void created(@Self Throwable t) {
        newThrowable = t;
    }

    /** Entry to {@code Throwable(String message)}. */
    @OnMethod(clazz = "java.lang.Throwable", method = "<init>",
              type = "void (java.lang.String)")
    public static void createdWithMessage(@Self Throwable t, String message) {
        newThrowable = t;
    }

    /** Entry to {@code Throwable(String message, Throwable cause)}. */
    @OnMethod(clazz = "java.lang.Throwable", method = "<init>",
              type = "void (java.lang.String, java.lang.Throwable)")
    public static void createdWithMessageAndCause(@Self Throwable t, String message,
                                                  Throwable reason) {
        newThrowable = t;
    }

    /** Entry to {@code Throwable(Throwable cause)}. */
    @OnMethod(clazz = "java.lang.Throwable", method = "<init>",
              type = "void (java.lang.Throwable)")
    public static void createdWithCause(@Self Throwable t, Throwable reason) {
        newThrowable = t;
    }

    /**
     * Return from any {@code Throwable} constructor: the stack trace is now
     * filled in, so print it and clear the per-thread field.
     */
    @OnMethod(clazz = "java.lang.Throwable", method = "<init>",
              location = @Location(Kind.RETURN))
    public static void constructed() {
        if (newThrowable != null) {
            stacks.jstack(newThrowable);
            println("----------------------------------------");
            newThrowable = null;
        }
    }
}
