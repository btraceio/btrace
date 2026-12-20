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
 * This sample prints the memory usage of the traced JVM every 4 seconds.
 * Each report contains a heading and the current heap usage, followed by
 * a heading and the current non-heap usage.
 * <p>
 * The script needs no arguments; attach it to any running JVM. The numbers
 * come from the {@code btrace-memory} extension, which needs the standard
 * {@code MEMORY_INFO} permission: it is granted unless the permission policy
 * denies it.
 * <p>
 * You can extend this sample to do more. For example, you could check the
 * used heap against a limit and call {@code DumpService.dumpHeap(fileName)} of
 * the {@code btrace-dump} extension to write a heap dump once usage goes past
 * that limit.
 */
@BTrace
public class Memory {
    // Filled in by BTrace. Reads the memory usage of the traced JVM.
    @Injected
    private static MemoryService memory;

    /**
     * Runs every 4 seconds (4000 ms) and prints the heap and non-heap
     * memory usage of the traced JVM.
     */
    @OnTimer(4000)
    public static void printMem() {
        println("Heap:");
        println(memory.heapUsage());
        println("Non-Heap:");
        println(memory.nonHeapUsage());
    }
}
