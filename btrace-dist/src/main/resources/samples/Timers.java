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
import io.btrace.sysprops.SystemPropertiesService;
import io.btrace.utils.RuntimeInfoService;

import static io.btrace.BTrace.println;
import static io.btrace.BTrace.str;
import static io.btrace.BTrace.timestamp;

/**
 * Shows how to run several timers with different periods in one script.
 * <p>
 * When the script is loaded it prints the traced JVM's version and the time
 * the JVM was started. After that, two timers run independently:
 * <ul>
 *   <li>every second, the JVM's uptime is printed;</li>
 *   <li>every 3 seconds, the current time in milliseconds is printed.</li>
 * </ul>
 * Every timer line is prefixed with the period it comes from, so the output
 * of the two timers can be told apart.
 * <p>
 * No special arguments are needed: attach the script to any running JVM.
 * The version comes from the {@code btrace-sysprops} extension (standard
 * {@code SYSTEM_PROPS} permission, granted unless denied) and the times from
 * {@code btrace-utils} (no permission).
 */
@BTrace
public class Timers {
    // Filled in by BTrace. The JVM version is a system property.
    @Injected
    private static SystemPropertiesService sysprops;

    // Filled in by BTrace. Start time and uptime of the JVM.
    @Injected
    private static RuntimeInfoService runtime;

    // Runs once, when the script is loaded into the traced JVM.
    static {
        println("JVM version: " + sysprops.vmVersion());
        println("JVM start time (ms): " + str(runtime.vmStartTime()));
    }

    /**
     * Fires every 1000 ms and prints how long the traced JVM has been running.
     */
    @OnTimer(1000)
    public static void everySecond() {
        println("[1 s timer] JVM uptime (ms): " + str(runtime.vmUptime()));
    }

    /**
     * Fires every 3000 ms and prints the current wall-clock time.
     */
    @OnTimer(3000)
    public static void everyThreeSeconds() {
        println("[3 s timer] current time (ms): " + str(timestamp()));
    }
}
