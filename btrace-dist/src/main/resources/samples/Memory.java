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
import io.btrace.core.annotations.OnTimer;
import io.btrace.memory.MemoryService;

import static io.btrace.BTrace.println;

/**
 * Prints the memory usage of the traced JVM every 4 seconds: first the heap
 * usage, then the non-heap usage, each under its own heading.
 * <p>
 * The memory figures come from the {@code btrace-memory} extension, which
 * ships with BTrace and needs no setup.
 * <p>
 * This sample is a good starting point for your own memory checks. For
 * example, you could compare the heap usage against a limit and dump the
 * heap once usage goes past it.
 */
@BTrace
public class Memory {
    // Filled in by BTrace; reads the JVM's heap and non-heap usage.
    @Injected
    private static MemoryService memory;

    /**
     * Runs every 4000 ms and prints the current heap and non-heap usage.
     */
    @OnTimer(4000)
    public static void reportMemory() {
        println("heap usage:");
        println(memory.heapUsage());
        println("non-heap usage:");
        println(memory.nonHeapUsage());
    }
}
