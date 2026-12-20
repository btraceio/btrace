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
import io.btrace.core.annotations.OnMethod;
import io.btrace.core.annotations.OnTimer;
import io.btrace.core.annotations.Self;

import java.io.FileInputStream;
import java.lang.reflect.Field;

import static io.btrace.core.BTraceUtils.*;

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
 */
@BTrace
public class FinalizeTracker {

    // The private "fd" field of FileInputStream, looked up once when the script loads.
    private static Field fdField;

    static {
        fdField = field("java.io.FileInputStream", "fd");
    }

    /**
     * Every 4 seconds, ask the JVM to run pending finalizers so that
     * unclosed streams get finalized (and reported) sooner.
     */
    @OnTimer(4000)
    public static void runFinalizers() {
        runFinalization();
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
        println(concat("thread: ", str(Threads.currentThread())));
        printStreamFields(me);
        Threads.jstack();
        println("==========================");
    }

    // Prints the fields of the stream and the fields of its "fd" value.
    private static void printStreamFields(FileInputStream stream) {
        printFields(stream);
        printFields(get(fdField, stream));
    }
}
