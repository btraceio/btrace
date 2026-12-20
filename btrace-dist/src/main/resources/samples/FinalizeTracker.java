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

import java.io.FileInputStream;

import static io.btrace.BTrace.concat;
import static io.btrace.BTrace.currentThread;
import static io.btrace.BTrace.printStack;
import static io.btrace.BTrace.println;
import static io.btrace.BTrace.str;

/**
 * Helps find {@code java.io.FileInputStream} objects that are never closed
 * and are instead left for the garbage collector (via finalization) to clean up.
 *
 * <p>The script reports every {@code FileInputStream.finalize()} call and every
 * {@code FileInputStream.close()} call, printing the stream, its fields and the
 * fields of its file descriptor ({@code fd}). The {@code close()} report also
 * includes the calling thread and its stack. Comparing the two outputs shows
 * which streams were properly closed and which were only finalized.
 *
 * <p>To make finalization happen promptly, the script asks the JVM to run
 * pending finalizers every 4 seconds.
 *
 * <p>JDK limitations:
 * <ul>
 *   <li>{@code FileInputStream.finalize()} exists only on older JDKs (for example
 *       JDK 8 has it, JDK 21 does not). On newer JDKs only the {@code close()}
 *       part of this script reports anything.</li>
 *   <li>From JDK 9 on, reading the private {@code fd} field fails unless the traced
 *       JVM was started with {@code --add-opens java.base/java.io=ALL-UNNAMED}.</li>
 * </ul>
 *
 * <p>The script reads private fields through the {@code btrace-reflection} extension
 * ({@code REFLECTION}) and runs finalizers through {@code btrace-jvmcontrol}
 * ({@code JVM_CONTROL}). Both permissions are privileged, so the permission policy of the
 * traced JVM must allow the two extensions first:
 *
 * <pre>
 * btracex policy set --allowExtensions btrace-reflection,btrace-jvmcontrol
 * </pre>
 */
@BTrace
public class FinalizeTracker {

    // Filled in by BTrace. Reads fields, private ones included.
    @Injected
    private static ReflectionService reflection;

    // Filled in by BTrace. Runs pending finalizers.
    @Injected
    private static JvmControlService jvm;

    /**
     * Every 4 seconds, ask the JVM to run pending finalizers so that
     * unclosed streams get finalized (and reported) sooner.
     */
    @OnTimer(4000)
    public static void runFinalizers() {
        jvm.runFinalization();
    }

    /**
     * Called when a FileInputStream is being finalized, i.e. it was
     * reclaimed by the garbage collector (possibly without being closed).
     */
    @OnMethod(clazz = "java.io.FileInputStream", method = "finalize")
    public static void onFinalize(@Self FileInputStream me) {
        println(concat("finalizing ", str(me)));
        printStreamFields(me);
        println("==========================");
    }

    /**
     * Called when a FileInputStream is closed explicitly. The stack shows
     * the code that closed it.
     */
    @OnMethod(clazz = "java.io.FileInputStream", method = "close")
    public static void onClose(@Self FileInputStream me) {
        println(concat("closing ", str(me)));
        println(concat("thread: ", str(currentThread())));
        printStreamFields(me);
        printStack();
        println("==========================");
    }

    // Prints the fields of the stream and the fields of its "fd" value.
    private static void printStreamFields(FileInputStream stream) {
        reflection.printFields(stream);
        reflection.printFields(reflection.get("fd", stream));
    }
}
