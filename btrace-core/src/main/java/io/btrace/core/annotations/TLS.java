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
package io.btrace.core.annotations;

import java.lang.annotation.ElementType;
import java.lang.annotation.Retention;
import java.lang.annotation.RetentionPolicy;
import java.lang.annotation.Target;

/**
 * Marks a static field of a BTrace script as thread-local.
 *
 * <p>The BTrace agent turns each field carrying this annotation into a {@link ThreadLocal}. Every
 * read and every write of the field in the script goes to the value belonging to the current
 * thread, so each application thread sees its own copy of the field. The field's initializer gives
 * the starting value for each thread.
 *
 * <p>The typical use is to carry a value from one probe point to another one on the same thread,
 * for example a start time stored when a method is entered and read again when it returns:
 *
 * <pre>
 * &#64;BTrace
 * public class Timing {
 *   &#64;TLS private static long start;
 *
 *   &#64;OnMethod(clazz = "com.example.Service", method = "handle")
 *   public static void onEntry() {
 *     start = timeNanos();
 *   }
 *
 *   &#64;OnMethod(clazz = "com.example.Service", method = "handle",
 *             location = &#64;Location(Kind.RETURN))
 *   public static void onReturn() {
 *     println(timeNanos() - start);
 *   }
 * }
 * </pre>
 *
 * <p>Handlers that run on BTrace's own threads &mdash; those annotated with {@link OnTimer}, {@link
 * OnEvent}, {@link OnExit}, {@link OnError} or {@link OnLowMemory} &mdash; see the copy belonging
 * to that BTrace thread and never the values stored by application threads. Thread-local data is
 * therefore only useful in {@link OnMethod} handlers.
 */
@Retention(RetentionPolicy.RUNTIME)
@Target(ElementType.FIELD)
public @interface TLS {}
