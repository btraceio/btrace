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

import static io.btrace.BTrace.*;

import io.btrace.core.annotations.BTrace;
import io.btrace.core.annotations.OnLowMemory;
import java.lang.management.MemoryUsage;

/**
 * Shows low-memory alerts. When the old-generation memory pool crosses a usage threshold
 * (here 6,000,000 bytes), the script prints the pool's current usage.
 *
 * <p>The old-generation pool is named after the garbage collector the traced JVM uses:
 *
 * <ul>
 *   <li>{@code G1 Old Gen} with the G1 collector (the default from JDK 9 on);
 *   <li>{@code PS Old Gen} with the Parallel collector (the default on JDK 8);
 *   <li>{@code Tenured Gen} with the Serial collector.
 * </ul>
 *
 * <p>Change the {@code pool} attribute below to match the collector of the JVM you trace. If the
 * name is wrong, the BTrace agent prints a warning that lists the memory pools available.
 *
 * <p>The handler only prints here, but it could do something else, for example dump the heap.
 */
@BTrace
public class MemAlerter {

    /**
     * Runs when the usage of the {@code G1 Old Gen} pool crosses 6,000,000 bytes.
     *
     * @param usage the pool's memory usage at the time the threshold was crossed
     */
    @OnLowMemory(pool = "G1 Old Gen", threshold = 6000000)
    public static void poolAboveThreshold(MemoryUsage usage) {
        println("memory pool above threshold: " + str(usage));
    }
}
