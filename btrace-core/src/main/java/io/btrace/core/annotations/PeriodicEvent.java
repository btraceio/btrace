/*
 * Copyright (c) 2008, 2024, Jaroslav Bachorik <j.bachorik@btrace.io>.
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
import jdk.jfr.Category;
import jdk.jfr.Description;
import jdk.jfr.Label;
import jdk.jfr.Name;
import jdk.jfr.Period;

/**
 * Mark a method as a JFR periodic event handler.
 *
 * <pre>
 *     <code>
 * \@PeriodicEvent(name="periodicEvent", fields="boolean hit", period="eachChunk")
 * public static void periodicEventHandler(JfrEvent periodic) {
 *     // jfr is an injected JfrService of the btrace-jfr extension
 *     jfr.setEventField(periodic, "hit", true);
 *     jfr.commit(periodic);
 * }
 *     </code>
 * </pre>
 *
 * @since 2.1.0
 */
@Target({ElementType.METHOD, ElementType.FIELD})
@Retention(RetentionPolicy.RUNTIME)
public @interface PeriodicEvent {
  /**
   * Event name
   *
   * @return event name
   * @see Name#value()
   */
  String name();

  /**
   * Event label
   *
   * @return event label
   * @see Label#value()
   */
  String label() default "";

  /**
   * Event description
   *
   * @return event description
   * @see Description#value()
   */
  String description() default "";

  /**
   * Event category
   *
   * @return event category
   * @see Category#value()
   */
  String[] category() default "";

  /**
   * Event fields
   *
   * @return event field definitions
   */
  Event.Field[] fields();

  /**
   * Event period
   *
   * @return event period
   * @see Period#value()
   */
  String period() default "eachChunk";
}
