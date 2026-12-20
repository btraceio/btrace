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

import static io.btrace.core.BTraceUtils.*;

/**
 * Shows how a single probe can cover many classes and many methods at once
 * by using regular expressions in {@code @OnMethod}.
 *
 * <p>The probe below matches every method whose name starts with
 * {@code read} in every class of the {@code java.io} package whose name
 * contains {@code Input} (for example {@code java.io.FileInputStream},
 * {@code java.io.BufferedInputStream}, {@code java.io.DataInputStream}).
 * Each time such a method is entered, a line is printed naming the class.
 *
 * <p>A regular expression is written between slashes; inside a Java string
 * literal the dot that should match a literal "." must be escaped as
 * {@code \\.}.
 *
 * <p>Attach the script to any running Java application that reads input,
 * for example: {@code btrace <pid> MultiClass.java}. Note that busy
 * applications may produce a lot of output.
 */
@BTrace
public class MultiClass {

    /**
     * Runs on entry to any {@code read*} method of any {@code java.io}
     * class whose name contains "Input".
     *
     * @param className the name of the class whose method was called
     */
    @OnMethod(
        clazz = "/java\\.io\\..*Input.*/",
        method = "/read.*/"
    )
    public static void onRead(@ProbeClassName String className) {
        println("read on " + className);
    }
}
