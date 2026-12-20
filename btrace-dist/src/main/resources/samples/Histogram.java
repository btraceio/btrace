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
import io.btrace.core.annotations.OnTimer;
import io.btrace.core.annotations.Self;
import io.btrace.utils.ClassInfoService;
import io.btrace.utils.CollectionsService;

import java.util.Map;
import java.util.concurrent.atomic.AtomicInteger;

/**
 * This sample collects histogram of javax.swing.JComponets
 * created by traced app. The histogram is printed once
 * every 4 seconds.
 *
 * <p>The map, the counters and the class names come from the
 * {@code btrace-utils} extension, which needs no permission.
 */
@BTrace
public class Histogram {
    // Filled in by BTrace. Maps, atomic counters and their printing.
    @Injected
    private static CollectionsService collections;

    // Filled in by BTrace. Reads public metadata of Class objects.
    @Injected
    private static ClassInfoService classInfo;

    private static Map<String, AtomicInteger> histo = collections.newHashMap();

    @OnMethod(
            clazz = "javax.swing.JComponent",
            method = "<init>"
    )
    public static void onnewObject(@Self Object obj) {
        String cn = classInfo.name(classInfo.classOf(obj));
        AtomicInteger ai = collections.get(histo, cn);
        if (ai == null) {
            ai = collections.newAtomicInteger(1);
            collections.put(histo, cn, ai);
        } else {
            collections.incrementAndGet(ai);
        }
    }

    @OnTimer(4000)
    public static void print() {
        if (collections.size(histo) != 0) {
            collections.printNumberMap("Component Histogram", histo);
        }
    }
}
