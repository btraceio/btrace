/*
 * Copyright (c) 2008, 2015, Oracle and/or its affiliates. All rights reserved.
 * DO NOT ALTER OR REMOVE COPYRIGHT NOTICES OR THIS FILE HEADER.
 *
 * This code is free software; you can redistribute it and/or modify it
 * under the terms of the GNU General Public License version 2 only, as
 * published by the Free Software Foundation.  Oracle designates this
 * particular file as subject to the Classpath exception as provided
 * by Oracle in the LICENSE file that accompanied this code.
 *
 * This code is distributed in the hope that it will be useful, but WITHOUT
 * ANY WARRANTY; without even the implied warranty of MERCHANTABILITY or
 * FITNESS FOR A PARTICULAR PURPOSE.  See the GNU General Public License
 * version 2 for more details (a copy is included in the LICENSE file that
 * accompanied this code).
 *
 * You should have received a copy of the GNU General Public License version
 * 2 along with this work; if not, write to the Free Software Foundation,
 * Inc., 51 Franklin St, Fifth Floor, Boston, MA 02110-1301 USA.
 *
 * Please contact Oracle, 500 Oracle Parkway, Redwood Shores, CA 94065 USA
 * or visit www.oracle.com if you need additional information or have any
 * questions.
 */


import io.btrace.core.annotations.BTrace;
import io.btrace.core.annotations.OnLowMemory;

import java.lang.management.MemoryUsage;

import static io.btrace.BTrace.println;
import static io.btrace.BTrace.str;

/**
 * This sample traces memory threshold exceeds.
 * You need to specify the memory pool to watch
 * out and the usage threshold. You can write
 * script that dumps heap by dumpHeap on crossing
 * the threshold instead of just printing a message.
 * Note that the name of the old gen is dependent on
 * GC algorithm. "G1 Old Gen" is the G1 collector's, the
 * default since JDK 9; with the Parallel collector (the
 * JDK 8 default) it is "PS Old Gen", with the Serial
 * collector "Tenured Gen". If the pool does not exist
 * the agent warns and lists the pools it can watch.
 */
@BTrace
public class MemAlerter {
    @OnLowMemory(
            pool = "G1 Old Gen",
            threshold = 6000000
    )
    public static void onLowMem(MemoryUsage mu) {
        println(str(mu));
    }
}
