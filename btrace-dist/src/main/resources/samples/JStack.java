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
import io.btrace.threads.ThreadsService;

import static io.btrace.BTrace.exit;
import static io.btrace.BTrace.println;

/**
 * A BTrace version of the JDK's {@code jstack} tool.
 *
 * <p>The sample shows that a script needs no handlers at all: all the work is done in the
 * static initializer, which runs once when the script is loaded into the traced JVM. It
 * first reports any deadlocked threads (without their stacks), then prints the stack
 * traces of all threads, and finally ends the script with exit status 0.
 *
 * <p>To run it, attach the BTrace client to the target JVM with this script; no extra
 * arguments are needed. Only the script ends; the traced application keeps running.
 *
 * <p>The thread dump comes from the {@code btrace-threads} extension, which needs the
 * standard {@code THREAD_INFO} permission: it is granted unless the permission policy denies
 * it.
 */
@BTrace
public class JStack {
    // Filled in by BTrace. Reads the threads of the traced JVM.
    @Injected
    private static ThreadsService threads;

    static {
        // Report deadlocked threads first, if any; 'false' leaves out their stack traces,
        // because every thread's stack is printed in full just below.
        println("Deadlocked threads:");
        threads.deadlocks(false);

        // Print the stack traces of all live threads, like 'jstack <pid>'.
        println("All threads:");
        threads.jstackAll();

        // Nothing more to do: end the script (not the traced application).
        exit(0);
    }
}
