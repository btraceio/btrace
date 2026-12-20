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
import io.btrace.core.annotations.OnMethod;
import io.btrace.core.annotations.ProbeClassName;
import io.btrace.core.annotations.ProbeMethodName;

import static io.btrace.core.BTraceUtils.*;

/**
 * Shows subtype matching with a {@code +} class pattern.
 * <p>
 * The class pattern {@code "+java.lang.Runnable"} matches the interface
 * {@code java.lang.Runnable} and every class that implements it, directly or
 * through a superclass or sub-interface. On entry to {@code run()} in any of
 * these classes, the script prints the traced class and method name in the
 * form {@code ClassName.run}.
 * <p>
 * Attach the script to any running Java application; every task that runs
 * through a {@code Runnable} (threads, executor tasks, timers and so on) will
 * be reported. No script arguments or extensions are needed.
 */
@BTrace
public class SubtypeTracer {

    /**
     * Runs on entry to {@code run()} of every implementation of
     * {@code java.lang.Runnable}. The leading {@code +} in the class pattern
     * asks BTrace to match all subtypes, not just the named type itself.
     *
     * @param className  the name of the class whose {@code run()} was entered
     * @param methodName the name of the traced method (always {@code run})
     */
    @OnMethod(clazz = "+java.lang.Runnable", method = "run")
    public static void onRun(@ProbeClassName String className,
                             @ProbeMethodName String methodName) {
        println(className + "." + methodName);
    }
}
