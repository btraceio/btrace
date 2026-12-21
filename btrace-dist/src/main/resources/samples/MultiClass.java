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

import static io.btrace.BTrace.println;

/**
 * Shows that a single probe can cover many classes and many methods at once
 * by using regular expressions in {@code @OnMethod}.
 * <p>
 * The probe below matches every class in the {@code java.io} package whose
 * name contains {@code Input} (for example {@code java.io.FileInputStream},
 * {@code java.io.BufferedInputStream} or {@code java.io.ObjectInputStream})
 * and, in each of those classes, every method whose name starts with
 * {@code read} ({@code read}, {@code readFully}, {@code readObject}, ...).
 * Each time one of these methods is entered, a line naming the traced class
 * is printed.
 * <p>
 * A regular expression is written between slashes. Note that a dot must be
 * escaped ({@code \\.}) to match a literal dot in a class name.
 * <p>
 * No extensions or extra setup are needed. Expect a lot of output when the
 * traced application performs heavy input.
 */
@BTrace
public class MultiClass {

    /**
     * Runs on entry to every {@code read*} method of every {@code java.io}
     * class whose name contains {@code Input}.
     *
     * @param probedClass the name of the class whose method was called
     */
    @OnMethod(
        clazz = "/java\\.io\\..*Input.*/",
        method = "/read.*/"
    )
    public static void inputRead(@ProbeClassName String probedClass) {
        println("read call in " + probedClass);
    }
}
