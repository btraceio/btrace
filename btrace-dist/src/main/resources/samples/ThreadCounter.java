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

import static io.btrace.core.BTraceUtils.*;

import io.btrace.core.annotations.BTrace;
import io.btrace.core.annotations.Export;
import io.btrace.core.annotations.Injected;
import io.btrace.core.annotations.OnMethod;
import io.btrace.core.annotations.OnTimer;
import io.btrace.jvmstat.PerfCounters;

/**
 * Counts the threads the traced application starts and publishes the
 * count as a jvmstat performance counter.
 *
 * <p>A static {@code long} field annotated with {@code @Export} is also
 * published as a jvmstat counter named
 * {@code btrace.<class name>.<field name>}. The class name is the internal
 * one, so for a script in a package the dots become slashes, for example
 * {@code btrace.com/example/X.count}. This script is in the default
 * package, so its counter is {@code btrace.ThreadCounter.count}.
 *
 * <p>This sample needs the {@code btrace-jvmstat} extension. The extension
 * is part of the BTrace distribution. It reads JDK-internal performance
 * data, so the permission policy of the traced JVM must allow it before you
 * run the script:
 *
 * <pre>
 * btracex policy set --allowExtensions btrace-jvmstat
 * </pre>
 *
 * <p>You can also read the counter from outside the traced JVM:
 *
 * <pre>
 * jcmd &lt;pid&gt; PerfCounter.print
 * </pre>
 *
 * <p>Every 2 seconds the script prints the field's value. It then prints
 * the same value again, read back through the {@code PerfCounters}
 * service, to show that the field and the counter agree.
 */
@BTrace
public class ThreadCounter {

    // Published as the jvmstat counter "btrace.ThreadCounter.count".
    @Export
    private static long count;

    // Filled in by BTrace. Reads jvmstat counters by name.
    @Injected
    private static PerfCounters perfCounters;

    /**
     * Runs on entry to Thread.start(). Counts one started thread.
     */
    @OnMethod(clazz = "java.lang.Thread", method = "start")
    public static void onThreadStart() {
        count++;
    }

    /**
     * Runs every 2 seconds. Prints the field, then the counter value read
     * back through the jvmstat extension.
     */
    @OnTimer(2000)
    public static void printCount() {
        println("count (field):         " + count);
        println("count (perf counter):  "
                + perfCounters.perfLong("btrace.ThreadCounter.count"));
    }
}
