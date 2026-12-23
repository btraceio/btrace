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
import io.btrace.core.annotations.OnExit;
import io.btrace.core.annotations.OnTimer;

import static io.btrace.BTrace.exit;
import static io.btrace.BTrace.println;

/**
 * Shows how a BTrace script can end itself and react to its own exit with {@code @OnExit}.
 *
 * <p>A timer fires once a second and prints the running tick count. On the fifth tick the
 * script calls {@code exit(0)}. This ends the BTrace script only. The traced application keeps
 * running, and BTrace removes the script's probes from it.
 *
 * <p>Before the script goes away, BTrace runs the {@code @OnExit} handler once, passing the
 * status given to {@code exit(int)}. Use that handler to print a final summary or to clean up.
 *
 * <p>The script needs no extensions and no script arguments. It can be attached to any
 * running JVM.
 */
@BTrace
public class ProbeExit {

    /** Number of timer ticks seen so far. */
    private static volatile int ticks;

    /**
     * Runs every second. Prints the count after this tick and ends the script at the fifth tick.
     */
    @OnTimer(1000)
    public static void tick() {
        ticks = ticks + 1;
        println("tick " + ticks);
        if (ticks == 5) {
            // Ends this BTrace script, not the traced application.
            exit(0);
        }
    }

    /**
     * Runs once when the script exits through {@code exit(int)}. This is the place for a final
     * summary or clean-up.
     *
     * @param status the status passed to {@code exit(int)}
     */
    @OnExit
    public static void scriptExiting(int status) {
        println("script exiting with status " + status);
    }
}
