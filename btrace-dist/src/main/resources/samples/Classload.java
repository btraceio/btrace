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
import io.btrace.core.annotations.Kind;
import io.btrace.core.annotations.Location;
import io.btrace.core.annotations.OnMethod;
import io.btrace.core.annotations.Return;
import io.btrace.utils.ClassInfoService;

import static io.btrace.BTrace.printStack;
import static io.btrace.BTrace.println;

/**
 * Reports every class that a class loader defines.
 *
 * <p>The script probes the return of every {@code defineClass} method in
 * {@code java.lang.ClassLoader} and in all of its subclasses. Because subclasses
 * are included, custom loaders in the application are covered as well as the
 * JDK's own loaders. For each class defined, the script prints the class name,
 * then the stack of the current thread (showing the code that caused the class
 * to be defined), then a separator line.
 *
 * <p>No arguments are needed. Attach the script to a running JVM with the
 * BTrace client. Expect a lot of output if the application is still loading
 * classes.
 *
 * <p>Class names come from the {@code btrace-utils} extension, which needs no
 * permission.
 */
@BTrace
public class Classload {

    // Filled in by BTrace. Reads public metadata of Class objects.
    @Injected
    private static ClassInfoService classInfo;

    /**
     * Runs just before any {@code defineClass} overload of
     * {@code java.lang.ClassLoader} or a subclass returns.
     *
     * @param cl the class that was just defined (the method's return value)
     */
    @OnMethod(
        clazz = "+java.lang.ClassLoader",
        method = "defineClass",
        location = @Location(Kind.RETURN)
    )
    public static void defineClass(@Return Class<?> cl) {
        // Name of the newly defined class
        println("Class defined: " + classInfo.name(cl));
        // Where it was defined: the stack of the thread that defined it
        printStack();
        println("==========================");
    }
}
