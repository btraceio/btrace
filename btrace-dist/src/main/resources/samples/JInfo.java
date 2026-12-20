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

import static io.btrace.core.BTraceUtils.*;

/**
 * A BTrace sample that works like the JDK's {@code jinfo} tool.
 *
 * <p>When attached to a running JVM, this script prints, in order:
 * <ol>
 *   <li>the system properties of the traced JVM,</li>
 *   <li>the JVM arguments (flags) the traced JVM was started with,</li>
 *   <li>the environment variables of the traced JVM's process.</li>
 * </ol>
 * Each section is preceded by a heading. All the work happens in the static
 * initializer, so the script needs no probes: it prints the information once
 * and then exits (with status 0), leaving the traced application running.
 *
 * <p>To run it, attach it to the target JVM by its process id, for example
 * {@code btrace <pid> JInfo.java}.
 */
@BTrace
public class JInfo {
    // Runs once when the script is loaded into the traced JVM.
    static {
        println("System Properties:");
        printProperties();

        println("VM Flags:");
        printVmArguments();

        println("OS Environment:");
        printEnv();

        // End the script (not the traced application) with status 0.
        Sys.exit(0);
    }
}
