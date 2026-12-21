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
import io.btrace.core.annotations.Kind;
import io.btrace.core.annotations.Location;
import io.btrace.core.annotations.OnMethod;
import io.btrace.core.annotations.ProbeClassName;
import io.btrace.core.annotations.ProbeMethodName;

import static io.btrace.BTrace.println;

/**
 * Demonstrates line probes ({@link Kind#LINE}).
 *
 * <p>Whenever execution reaches a source line in any method of {@code java.lang.Thread}, this
 * script prints the traced class name, the method name and the line number, for example:
 *
 * <pre>
 * java.lang.Thread.run at line 42
 * </pre>
 *
 * <p>The probe below uses {@code line = -1}, which means "every line". To fire only at one
 * particular line, give that line number instead, for example
 * {@code @Location(value = Kind.LINE, line = 150)}.
 *
 * <p>Line probes need line number information in the traced classes; classes compiled without
 * debug line tables report no lines. Note that tracing every line of a heavily used class such
 * as {@code java.lang.Thread} can produce a lot of output.
 */
@BTrace
public class AllLines {

    /**
     * Runs each time execution reaches a source line in any method of {@code java.lang.Thread}.
     *
     * @param probedClass  the name of the traced class
     * @param probedMethod the name of the traced method
     * @param lineNumber   the source line that was reached
     */
    @OnMethod(
            clazz = "java.lang.Thread",
            method = "/.*/",
            location = @Location(value = Kind.LINE, line = -1)
    )
    public static void lineReached(@ProbeClassName String probedClass,
                                   @ProbeMethodName String probedMethod,
                                   int lineNumber) {
        println(probedClass + "." + probedMethod + " at line " + lineNumber);
    }
}
