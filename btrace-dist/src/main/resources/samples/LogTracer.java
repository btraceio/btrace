/*
 * Copyright (c) 2008, 2024, Jaroslav Bachorik <j.bachorik@btrace.io>.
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
import io.btrace.core.annotations.Self;
import io.btrace.reflection.ReflectionService;

import java.util.logging.LogRecord;
import java.util.logging.Logger;

import static io.btrace.BTrace.println;

/**
 * Simple log message tracer class. This class
 * prints all log messages regardless of log Level.
 * Note that we read LogRecord's private "message"
 * field through the btrace-reflection extension. Its
 * REFLECTION permission is privileged, so the permission
 * policy of the traced JVM must allow it first:
 * <pre>
 * btracex policy set --allowExtensions btrace-reflection
 * </pre>
 */
@BTrace
public class LogTracer {
    // Filled in by BTrace. Reads fields, private ones included.
    @Injected
    private static ReflectionService reflection;

    @OnMethod(
            clazz = "+java.util.logging.Logger",
            method = "log"
    )
    public static void onLog(@Self Logger self, LogRecord record) {
        println(reflection.get("message", record));
    }
}
