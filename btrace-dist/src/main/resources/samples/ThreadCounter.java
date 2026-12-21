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
import io.btrace.core.annotations.Export;
import io.btrace.core.annotations.Injected;
import io.btrace.core.annotations.OnMethod;
import io.btrace.core.annotations.OnTimer;
import io.btrace.core.annotations.Self;
import io.btrace.jvmstat.PerfCounters;

/**
 * Counts the threads started in the traced JVM and publishes the count as a
 * jvmstat performance counter.
 *
 * <p>A static {@code long} field annotated {@code @Export} is also published as
 * a jvmstat counter named {@code btrace.<class name>.<field name>}. The class
 * name is the script's internal class name, so a script declared in a package
 * gets slashes instead of dots, for example {@code btrace.com/example/X.count}.
 * This script is in the default package, so its counter is
 * {@code btrace.ThreadCounter.threadsStarted}.
 *
 * <p>Every 2 seconds the script prints the field's value and then the same
 * value read back from the performance counter through the
 * {@code PerfCounters} service.
 *
 * <p>Requirements: the {@code btrace-jvmstat} extension. It is part of the
 * BTrace distribution, but because it accesses JDK-internal performance data
 * it is privileged, and the permission policy of the traced JVM has to allow
 * it first:
 * <pre>
 *   btracex policy set --allowExtensions btrace-jvmstat
 * </pre>
 *
 * <p>While the script runs, the counter can also be read from outside the
 * traced JVM with:
 * <pre>
 *   jcmd &lt;pid&gt; PerfCounter.print
 * </pre>
 */
@BTrace
public class ThreadCounter {

    /** Number of threads started; exported as btrace.ThreadCounter.threadsStarted. */
    @Export
    private static long threadsStarted;

    /** Reads jvmstat performance counters; filled in by BTrace. */
    @Injected
    private static PerfCounters counters;

    /**
     * Runs on entry to Thread.start() and counts one more started thread.
     */
    @OnMethod(clazz = "java.lang.Thread", method = "start")
    public static void threadStarting(@Self Thread thread) {
        threadsStarted++;
    }

    /**
     * Every 2 seconds prints the field's value, then the same value read back
     * through the exported performance counter.
     */
    @OnTimer(2000)
    public static void report() {
        println("threads started: " + threadsStarted);
        println("threads started (perf counter): "
                + counters.perfLong("btrace.ThreadCounter.threadsStarted"));
    }
}
