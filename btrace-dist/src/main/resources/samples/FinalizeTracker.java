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
import io.btrace.core.annotations.OnMethod;
import io.btrace.core.annotations.OnTimer;
import io.btrace.core.annotations.Self;
import io.btrace.jvmcontrol.JvmControlService;
import io.btrace.reflection.ReflectionService;

import static io.btrace.BTrace.*;

/**
 * Helps find {@code java.io.FileInputStream} objects that are never closed
 * and are left for the garbage collector to clean up.
 * <p>
 * Every 4 seconds the script asks the JVM to run pending finalizers. Each
 * stream that reaches {@code finalize()} is reported with its fields and the
 * fields of its file descriptor ({@code fd}). Each stream that is closed
 * properly through {@code close()} is reported the same way, together with
 * the thread and stack that closed it. A stream that shows up as finalized
 * but was never reported as closed was leaked.
 * <p>
 * JDK limits:
 * <ul>
 *   <li>{@code FileInputStream.finalize()} exists only on older JDKs (JDK 8
 *       has it, JDK 21 does not). On newer JDKs only the {@code close()}
 *       part of this script reports anything.</li>
 *   <li>From JDK 9 on, reading the private {@code fd} field fails unless the
 *       traced JVM was started with
 *       {@code --add-opens java.base/java.io=ALL-UNNAMED}.</li>
 * </ul>
 * <p>
 * This script uses the privileged extensions {@code btrace-reflection} and
 * {@code btrace-jvmcontrol}. Allow them in the traced JVM's permission
 * policy before running it:
 * <pre>
 * btracex policy set --allowExtensions btrace-reflection,btrace-jvmcontrol
 * </pre>
 */
@BTrace
public class FinalizeTracker {

    /** Reads and prints fields of objects, private ones included. */
    @Injected
    private static ReflectionService fields;

    /** Lets the script ask the JVM to run pending finalizers. */
    @Injected
    private static JvmControlService finalizers;

    /**
     * Every 4 seconds, ask the JVM to run the finalizers of objects that are
     * waiting for finalization, so that leaked streams are reported soon.
     */
    @OnTimer(4000)
    public static void runFinalizers() {
        finalizers.runFinalization();
    }

    /**
     * A stream is being finalized: it is being cleaned up by the garbage
     * collector. Print the stream and its file descriptor.
     */
    @OnMethod(clazz = "java.io.FileInputStream", method = "finalize")
    public static void streamFinalizing(@Self Object stream) {
        println("finalize() called on " + str(stream));
        printStreamFields(stream);
        printSeparator();
    }

    /**
     * A stream is being closed properly. Print the stream, its file
     * descriptor, and where the close came from.
     */
    @OnMethod(clazz = "java.io.FileInputStream", method = "close")
    public static void streamClosing(@Self Object stream) {
        println("close() called on " + str(stream));
        println("called from thread " + str(currentThread()));
        printStreamFields(stream);
        printStack();
        printSeparator();
    }

    /** Prints the stream's fields and the fields of its private fd field. */
    private static void printStreamFields(Object stream) {
        fields.printFields(stream);
        fields.printFields(fields.get("fd", stream));
    }

    /** Prints the line that ends each report: 40 '-' characters. */
    private static void printSeparator() {
        println("----------" + "----------" + "----------" + "----------");
    }
}
