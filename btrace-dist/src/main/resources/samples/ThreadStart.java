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
import io.btrace.core.annotations.Self;

import static io.btrace.core.BTraceUtils.*;

/**
 * Prints a line every time a thread is started in the traced application.
 * <p>
 * The probe is placed at the entry of {@code java.lang.Thread.start()}, and
 * the {@code @Self} parameter gives the {@code Thread} object being started
 * (not the thread that calls {@code start()}). Its name is printed.
 * <p>
 * No arguments or extensions are needed; attach the script to any running
 * Java application.
 */
@BTrace
public class ThreadStart {

    /**
     * Runs on entry to {@code Thread.start()}.
     *
     * @param t the thread about to be started
     */
    @OnMethod(clazz = "java.lang.Thread", method = "start")
    public static void onThreadStart(@Self Thread t) {
        println("starting thread: " + Threads.name(t));
    }
}
