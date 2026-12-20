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

import io.btrace.core.annotations.BTrace;
import io.btrace.core.annotations.Injected;
import io.btrace.core.annotations.Kind;
import io.btrace.core.annotations.Location;
import io.btrace.core.annotations.OnMethod;
import io.btrace.core.annotations.Self;
import io.btrace.core.annotations.TLS;
import io.btrace.utils.StackService;

import static io.btrace.BTrace.println;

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
 * <p>
 * The stack of a throwable is printed by the {@code btrace-utils} extension, which
 * needs no permission.
 */
@BTrace
public class OnThrow {
    // Filled in by BTrace. Prints stack traces.
    @Injected
    private static StackService stack;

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
            stack.jstack(currentException);
            println("=====================");
            currentException = null;
        }
    }
}
