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
import io.btrace.sysprops.SystemPropertiesService;

import static io.btrace.BTrace.println;

/**
 * Shows that a BTrace script may trace classes of the JDK itself, and may
 * also call into those same classes from its handlers.
 * <p>
 * Every time the traced application calls
 * {@code java.lang.System.getProperty(String)}, this script prints the name
 * of the requested property and then its value. The value is read with
 * {@code SystemPropertiesService.property(String)} of the {@code btrace-sysprops}
 * extension (standard {@code SYSTEM_PROPS} permission, granted unless denied),
 * which itself ends up calling {@code System.getProperty}.
 * <p>
 * You might expect this to recurse forever: the handler calls
 * {@code System.getProperty}, which would fire the probe again, which would
 * call {@code System.getProperty} again, and so on. It does not, because
 * BTrace does not run probes while a handler is already running on the
 * same thread. The call made from inside the handler is simply not traced.
 */
@BTrace
public class SysProp {
    // Filled in by BTrace. Reads system properties.
    @Injected
    private static SystemPropertiesService sysprops;

    /**
     * Runs on entry to {@code System.getProperty(String)}. The single
     * {@code String} parameter receives the property name passed by the
     * application, and also restricts the probe to that one-argument
     * overload.
     */
    @OnMethod(
        clazz = "java.lang.System",
        method = "getProperty"
    )
    public static void onGetProperty(String name) {
        println(name);
        // Calls back into System.getProperty; this is safe because BTrace
        // does not fire probes from inside a handler.
        println(sysprops.property(name));
    }
}
