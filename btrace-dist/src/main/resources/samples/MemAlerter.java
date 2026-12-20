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
import io.btrace.core.annotations.OnLowMemory;
import java.lang.management.MemoryUsage;

import static io.btrace.BTrace.*;

/**
 * Shows low-memory alerts. When the memory pool "G1 Old Gen" crosses
 * 6,000,000 bytes of usage, the pool's usage is printed.
 * <p>
 * The old-generation memory pool is named after the garbage collector
 * in use, so pick the name that matches the traced JVM:
 * <ul>
 *   <li>{@code G1 Old Gen} with G1 (the default from JDK 9 on)</li>
 *   <li>{@code PS Old Gen} with Parallel GC (the default on JDK 8)</li>
 *   <li>{@code Tenured Gen} with Serial GC</li>
 * </ul>
 * If the name is wrong, the BTrace agent prints a warning that lists
 * the memory pools that are available.
 * <p>
 * The handler does not have to just print; it could, for example,
 * dump the heap with {@code DumpService.dumpHeap(String)} of the
 * {@code btrace-dump} extension.
 */
@BTrace
public class MemAlerter {

    /**
     * Called when the usage of the "G1 Old Gen" pool crosses the
     * threshold of 6,000,000 bytes.
     *
     * @param mu the current usage of the memory pool
     */
    @OnLowMemory(pool = "G1 Old Gen", threshold = 6000000)
    public static void onLowMem(MemoryUsage mu) {
        println(mu);
    }
}
