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
 * Marks a class as a BTrace script.
 *
 * <p>The BTrace compiler and the BTrace agent accept a class as a script only when it carries this
 * annotation. The static methods of the script that are annotated with one of the {@code On...}
 * annotations (for example {@link OnMethod} or {@link OnTimer}) are its handlers; the agent loads
 * the script into a running JVM and calls the handlers when the described events happen.
 *
 * <p>Example:
 *
 * <pre>
 * &#64;BTrace
 * public class MyScript {
 *   &#64;OnMethod(clazz = "com.example.Service", method = "process")
 *   public static void onProcess() {
 *     // handler code
 *   }
 * }
 * </pre>
 */
@Retention(RetentionPolicy.RUNTIME)
@Target(ElementType.TYPE)
public @interface BTrace {
  /**
   * An optional name for the script.
   *
   * <p>The agent no longer uses this value (it was once used to name a JMX bean for the script). It
   * is kept so that existing scripts still compile.
   *
   * @return the script name, or an empty string if none is given
   */
  String name() default "";

  /**
   * Optional free text that describes what the script does.
   *
   * <p>The agent does not use this value.
   *
   * @return the script description, or an empty string if none is given
   */
  String description() default "";

  /**
   * The old name of {@link #trusted()}, with the same effect.
   *
   * <p>When {@code true} the script asks to run without the safety checks that normally restrict
   * what a script may do. In source, only the literal values {@code true} and {@code false} are
   * understood.
   *
   * @return {@code true} if the script asks to run without the safety checks
   * @deprecated Use {@link #trusted()} instead.
   */
  @Deprecated
  boolean unsafe() default false;

  /**
   * Whether the script asks to run without the safety checks.
   *
   * <p>Normally the compiler checks a script against a set of safety rules that restrict what it
   * may do. When this is {@code true} the compiler skips those checks. An agent that does not allow
   * trusted scripts rejects such a script with an error instead of loading it.
   *
   * <p>In source, only the literal values {@code true} and {@code false} are understood; constant
   * expressions or references to constants are not.
   *
   * @return {@code true} if the script asks to run without the safety checks
   */
  boolean trusted() default false;
}
