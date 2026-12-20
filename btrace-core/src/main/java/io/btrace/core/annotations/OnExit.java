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
 * Marks a handler that BTrace calls once when the script is being shut down because one of its
 * handlers called the built-in {@code exit(int)} function.
 *
 * <p>The handler must be a static method of a {@link BTrace} script and must take exactly one
 * parameter, of type {@code int}. That parameter receives the exit code that was passed to {@code
 * exit(int)}. The BTrace compiler rejects handlers with any other signature.
 *
 * <p>When the handler runs, the script's timers (see {@link OnTimer}) have already been cancelled.
 * Any exception thrown by the handler is ignored.
 *
 * <p>Example:
 *
 * <pre>
 * &#64;BTrace
 * public class ExitTracker {
 *   &#64;OnExit
 *   public static void onExit(int code) {
 *     println("script exiting with code " + code);
 *   }
 * }
 * </pre>
 */
@Retention(RetentionPolicy.RUNTIME)
@Target(ElementType.METHOD)
public @interface OnExit {}
