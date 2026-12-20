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

import static io.btrace.BTrace.$;
import static io.btrace.BTrace.exit;
import static io.btrace.BTrace.println;

import io.btrace.core.annotations.BTrace;
import io.btrace.core.annotations.Injected;
import io.btrace.dump.DumpService;

/**
 * Dumps the heap of the traced JVM to a file, like the JDK's {@code jmap -dump}
 * command, and then exits. All the work is done in the static initializer,
 * so the script has no handlers.
 *
 * <p>Choose the file name with a {@code file=<name>} argument after the script
 * name on the BTrace command line, for example:
 *
 * <pre>
 *   btrace &lt;pid&gt; JMap.java file=myapp.hprof
 * </pre>
 *
 * Without the argument the heap is dumped to {@code heap.hprof}.
 *
 * <p>Rules for the file name:
 * <ul>
 *   <li>It must be a plain file name, without any directory part.</li>
 *   <li>It must end in {@code .hprof}; the JVM refuses other names.</li>
 *   <li>The file is written by the traced JVM, not by the BTrace client. BTrace
 *       puts it into a directory it creates under the traced JVM's working
 *       directory, so look for it there, not where you ran the client.</li>
 * </ul>
 *
 * <p>The dump is written by the {@code btrace-dump} extension. Writing files needs
 * the privileged {@code FILE_WRITE} permission, so the permission policy of the
 * traced JVM must allow the extension first:
 *
 * <pre>
 * btracex policy set --allowExtensions btrace-dump
 * </pre>
 */
@BTrace
public class JMap {
    // Filled in by BTrace. Writes heap dumps.
    @Injected
    private static DumpService dump;

    static {
        // Take the file name from the "file=<name>" argument, if one was given.
        String name = $("file");
        if (name == null) {
            name = "heap.hprof";
        }

        // Dump the heap of the traced JVM and report where it went.
        dump.dumpHeap(name);
        println("Heap dumped to " + name);

        // Nothing else to do: end the script (the traced application keeps running).
        exit(0);
    }
}
