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
 * Marks a handler that BTrace calls when another handler of the same script throws an exception.
 *
 * <p>The annotated method must be a static method of a {@link BTrace} script and must declare
 * exactly one parameter, of type {@link java.lang.Throwable}. When a handler of the script fails,
 * this handler receives the exception that handler threw. The BTrace compiler rejects an {@code
 * OnError} handler with any other signature.
 *
 * <p>If a script declares no {@code OnError} handler, an exception thrown by one of its handlers is
 * reported to the BTrace client instead.
 *
 * <p>Example:
 *
 * <pre>
 * &#64;BTrace
 * public class Errors {
 *   &#64;OnError
 *   public static void onError(Throwable t) {
 *     // react to the failure of another handler
 *   }
 * }
 * </pre>
 *
 * @see BTrace
 */
@Retention(RetentionPolicy.RUNTIME)
@Target(ElementType.METHOD)
public @interface OnError {}
