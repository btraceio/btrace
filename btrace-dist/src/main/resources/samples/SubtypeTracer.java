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

import static io.btrace.BTrace.println;

/**
 * Demonstrates subtype matching with a {@code +} class pattern.
 *
 * <p>The class pattern {@code "+java.lang.Runnable"} matches the
 * {@code java.lang.Runnable} interface and every class that implements it,
 * directly or through a superclass or superinterface. Each time the
 * {@code run()} method of any such class is entered, the script prints the
 * name of the traced class and method.
 *
 * <p>No extensions or extra setup are needed. Attach the script to any Java
 * application that runs {@code Runnable}s (for example, one that starts
 * threads or uses executors) and watch the output.
 */
@BTrace
public class SubtypeTracer {

    /**
     * Runs on entry to {@code run()} in every implementation of
     * {@code java.lang.Runnable}.
     *
     * <p>The leading {@code +} in {@code clazz} asks BTrace to match the
     * named type and all of its subtypes, instead of only the type itself.
     * No {@code location} is given, so the probe is placed at method entry.
     *
     * @param probedClass  the name of the class whose {@code run()} was entered
     * @param probedMethod the name of the traced method (always {@code run} here)
     */
    @OnMethod(clazz = "+java.lang.Runnable", method = "run")
    public static void runEntered(@ProbeClassName String probedClass,
                                  @ProbeMethodName String probedMethod) {
        println("entering " + probedClass + "." + probedMethod);
    }
}
