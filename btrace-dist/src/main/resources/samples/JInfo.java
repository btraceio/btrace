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
import io.btrace.env.EnvironmentService;
import io.btrace.sysprops.SystemPropertiesService;

import static io.btrace.BTrace.exit;
import static io.btrace.BTrace.println;

/**
 * A BTrace version of the JDK's {@code jinfo} tool.
 * <p>
 * When attached, this script prints the system properties, the JVM arguments
 * (flags) and the environment variables of the traced JVM, then exits. It has
 * no handlers: all the work is done once, in the static initializer, which
 * runs as soon as the script is loaded.
 * <p>
 * This sample uses the {@code btrace-sysprops} extension (no setup needed) and
 * the privileged {@code btrace-env} extension. Before running it, allow the
 * privileged extension in the traced JVM's permission policy:
 * <pre>
 * btracex policy set --allowExtensions btrace-env
 * </pre>
 */
@BTrace
public class JInfo {
    // Gives access to the traced JVM's system properties and JVM arguments.
    @Injected
    private static SystemPropertiesService properties;

    // Gives access to the traced JVM's environment variables (privileged).
    @Injected
    private static EnvironmentService environment;

    static {
        println("--- system properties ---");
        properties.printProperties();

        println("--- JVM arguments ---");
        properties.printVmArguments();

        println("--- environment variables ---");
        environment.printEnv();

        // Everything has been printed; end the script (the traced
        // application keeps running).
        exit(0);
    }
}
