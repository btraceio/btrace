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
 * Marks a handler method that is called periodically, for example to print data aggregated by other
 * handlers.
 *
 * <p>The first call happens one period after the script starts; after that the handler is called
 * once every period. The period is given in milliseconds by {@link #value()}, or it can be taken
 * from a script argument named by {@link #from()}.
 *
 * <p>The handler method must be {@code static} and take no parameters. All timer handlers of a
 * script share a single background thread, so a handler that takes a long time delays the other
 * timer handlers of the same script.
 *
 * <p>Example:
 *
 * <pre>
 * &#64;OnTimer(5000)
 * public static void printStats() {
 *     // called every 5 seconds
 * }
 * </pre>
 */
@Retention(RetentionPolicy.RUNTIME)
@Target(ElementType.METHOD)
public @interface OnTimer {
  /**
   * The period between calls, in milliseconds. The first call happens one period after the script
   * starts.
   *
   * <p>This value is also used when {@link #from()} names a script argument that is missing or
   * whose value is not a number.
   *
   * @return the period in milliseconds
   */
  long value() default 1000L;

  /**
   * The script argument that supplies the period, written as a reference such as {@code
   * "${period}"}. The argument's value is read as a number of milliseconds. When the argument is
   * missing or its value is not a number, {@link #value()} is used instead.
   *
   * <p>The default, an empty string, means that no argument is used and the period is always {@link
   * #value()}.
   *
   * @return a reference to the script argument holding the period, or an empty string
   * @since 1.3.11
   */
  String from() default "";
}
