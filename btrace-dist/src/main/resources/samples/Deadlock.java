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
import io.btrace.core.annotations.OnTimer;
import io.btrace.threads.ThreadsService;

/**
 * Shows the BTrace deadlock detector.
 * <p>
 * Every 4 seconds this script checks the traced JVM for deadlocked
 * threads and prints any it finds, together with their stack traces.
 * If no threads are deadlocked, nothing is printed for that check.
 * <p>
 * No arguments are needed: attach the script to any running JVM.
 * <p>
 * The detector is in the {@code btrace-threads} extension. It reads the
 * state of other threads, which needs the standard {@code THREAD_INFO}
 * permission: it is granted unless the permission policy denies it.
 */
@BTrace
public class Deadlock {

    // Filled in by BTrace. Reads the threads of the traced JVM.
    @Injected
    private static ThreadsService threads;

    /**
     * Runs every 4000 milliseconds and prints the threads that are
     * currently deadlocked in the traced JVM, including their stacks.
     */
    @OnTimer(4000)
    public static void checkDeadlocks() {
        threads.deadlocks();
    }
}
