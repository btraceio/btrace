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
 * Marks a handler method of a {@link BTrace} script that runs when the BTrace client sends an event
 * to the script.
 *
 * <p>An event is sent, for example, when the user presses Ctrl-C in the command-line client and
 * chooses to send an event, or when the user types an event name.
 *
 * <p>The handler must take no parameters.
 *
 * <p>Each handler answers to a single event name, given by {@link #value()}. A handler with the
 * default empty name answers events that are sent without a name. Only one handler is called per
 * event: if several handlers declare the same name, only one of them is called, and which one is
 * not specified.
 *
 * <p>Example:
 *
 * <pre>
 * &#64;BTrace
 * public class Events {
 *   &#64;OnEvent
 *   public static void onUnnamed() {
 *     // runs for events sent without a name
 *   }
 *
 *   &#64;OnEvent("dump")
 *   public static void onDump() {
 *     // runs for events named "dump"
 *   }
 * }
 * </pre>
 */
@Retention(RetentionPolicy.RUNTIME)
@Target(ElementType.METHOD)
public @interface OnEvent {
  /**
   * The name of the event this handler answers to.
   *
   * <p>The empty default means the handler answers events sent without a name.
   *
   * <p>The name may refer to script arguments in the form {@code ${argName}}. Each such reference
   * is replaced by the value of the named argument before the name is compared with the name of the
   * sent event.
   *
   * @return the event name, or an empty string for events sent without a name
   */
  String value() default "";
}
