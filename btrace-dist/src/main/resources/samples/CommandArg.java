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

import static io.btrace.BTrace.$;
import static io.btrace.BTrace.compare;
import static io.btrace.BTrace.currentThread;
import static io.btrace.BTrace.println;
import static io.btrace.BTrace.threadName;

import io.btrace.core.annotations.BTrace;
import io.btrace.core.annotations.OnMethod;

/**
 * Shows how to pass arguments to a BTrace script from the command line.
 *
 * <p>Arguments are given as {@code key=value} pairs after the script name. This script expects
 * an argument {@code thread=<name>}. When a thread with that name starts running (that is, when
 * {@code java.lang.Thread.run()} is entered on it), the script prints a line saying so.
 *
 * <p>To run it, for example:
 *
 * <pre>
 *     btrace &lt;pid&gt; CommandArg.java thread=main
 * </pre>
 *
 * <p>Inside the script, the value of an argument is read with {@code $("key")}, which returns
 * {@code null} if the user did not give that argument.
 */
@BTrace
public class CommandArg {

    /**
     * Runs on entry to java.lang.Thread.run(). Reads the "thread" argument from the command
     * line and, if the current thread's name equals it, reports that the thread has started.
     */
    @OnMethod(clazz = "java.lang.Thread", method = "run")
    public static void onThreadRun() {
        // The value given as thread=<name> on the BTrace command line, or null if none.
        String wanted = $("thread");
        if (wanted == null) {
            return;
        }

        String current = threadName(currentThread());
        if (compare(current, wanted)) {
            println("thread " + current + " has started");
        }
    }
}
