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
 * Shows that a script may trace JDK classes and may also call into them from
 * its handlers.
 *
 * <p>Every time the traced application calls
 * {@code java.lang.System.getProperty(String)}, this script prints the name of
 * the requested property together with its value. The value is read through
 * {@link SystemPropertiesService} (from the {@code btrace-sysprops} extension,
 * which ships with BTrace and needs no setup).
 *
 * <p>Reading the value may itself end up calling
 * {@code System.getProperty}, the very method being traced. This does not
 * recurse forever: BTrace does not run probes while a handler is already
 * running, so calls made from inside the handler are not traced again.
 */
@BTrace
public class SysProp {

    /** Filled in by BTrace; gives access to the traced JVM's system properties. */
    @Injected
    private static SystemPropertiesService properties;

    /**
     * Runs on entry to {@code System.getProperty(String)}. The single
     * {@code String} parameter receives the property name, which also
     * restricts the probe to that one-argument overload.
     */
    @OnMethod(clazz = "java.lang.System", method = "getProperty", type = "java.lang.String (java.lang.String)")
    public static void propertyRequested(String key) {
        println("system property " + key + " = " + properties.property(key));
    }
}
