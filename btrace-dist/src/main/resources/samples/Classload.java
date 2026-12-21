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
import io.btrace.core.annotations.Injected;
import io.btrace.core.annotations.Kind;
import io.btrace.core.annotations.Location;
import io.btrace.core.annotations.OnMethod;
import io.btrace.core.annotations.Return;
import io.btrace.utils.ClassInfoService;

/**
 * Reports every class that a class loader defines while the traced
 * application runs.
 *
 * <p>The script probes the return of {@code defineClass} in
 * {@code java.lang.ClassLoader} and in all of its subclasses, so custom,
 * user-written class loaders are covered as well. For each class it prints:
 * <ol>
 *   <li>a line {@code defined class <name>},</li>
 *   <li>the stack of the current thread, showing where the class was
 *       defined,</li>
 *   <li>a separator line of dashes.</li>
 * </ol>
 *
 * <p>The class name is obtained from {@code ClassInfoService}, which is part
 * of the {@code btrace-utils} extension. That extension ships with BTrace and
 * needs no extra setup.
 */
@BTrace
public class Classload {

    /** Provides the name of a {@code Class}; filled in by BTrace. */
    @Injected
    private static ClassInfoService classes;

    /**
     * Runs just before any {@code defineClass} method of a class loader
     * returns. The "+" prefix in {@code clazz} matches
     * {@code java.lang.ClassLoader} and all of its subclasses.
     *
     * @param definedClass the class that {@code defineClass} has just defined
     */
    @OnMethod(
        clazz = "+java.lang.ClassLoader",
        method = "defineClass",
        location = @Location(Kind.RETURN)
    )
    public static void classDefined(@Return Class<?> definedClass) {
        println("defined class " + classes.name(definedClass));
        // The current stack shows which code caused the class to be defined.
        printStack();
        println("----------------------------------------");
    }
}
