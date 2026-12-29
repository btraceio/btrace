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
 * Marks a handler that the BTrace agent inserts into methods of the traced application.
 *
 * <p>The annotation selects the classes ({@link #clazz()}) and the methods within them ({@link
 * #method()}, optionally narrowed by {@link #type()}) to instrument. These are the <em>probed
 * methods</em>. Through {@link #location()} it also selects the place inside each probed method
 * where the handler is called. By default this is the method entry.
 *
 * <p>The handler's parameters receive the values that the location's {@link Kind} provides. Each
 * {@link Kind} constant describes which values these are. Parameters can be marked with the
 * parameter annotations, such as {@link Self}, {@link ProbeClassName}, {@link ProbeMethodName},
 * {@link Return}, {@link Duration}, {@link TargetInstance} and {@link TargetMethodOrField}, to
 * receive particular values.
 *
 * <p>Example: a handler called on entry to every method of {@code java.util.ArrayList}:
 *
 * <pre>
 * &#64;BTrace
 * public class Trace {
 *   &#64;OnMethod(clazz = "java.util.ArrayList")
 *   public static void onEntry(&#64;ProbeMethodName String name) {
 *     // ...
 *   }
 * }
 * </pre>
 *
 * @see Location
 * @see Kind
 * @see Level
 */
@Retention(RetentionPolicy.RUNTIME)
@Target(ElementType.METHOD)
public @interface OnMethod {
  /**
   * Selects the classes to instrument. The value takes one of these forms:
   *
   * <ul>
   *   <li>a fully qualified class name, such as {@code java.util.ArrayList};
   *   <li>a regular expression between slashes, such as {@code /java\\.util\\..*Map/}, matched
   *       against the fully qualified class name;
   *   <li>{@code @} followed by the fully qualified name of an annotation: every class carrying
   *       that annotation is selected. The annotation name may itself be written as a {@code
   *       /regex/};
   *   <li>{@code +} followed by the fully qualified name of a class or interface: that type itself
   *       and every class that extends or implements it, directly or indirectly, are selected.
   * </ul>
   *
   * @return the class selector
   */
  String clazz();

  /**
   * Selects methods of the selected classes. The value is one of:
   *
   * <ul>
   *   <li>a method name;
   *   <li>a regular expression between slashes, matched against the method name;
   *   <li>{@code @} followed by the fully qualified name of an annotation: every method carrying
   *       that annotation is selected;
   *   <li>the single character {@code #}: selects the method whose name is the same as the
   *       handler's name;
   *   <li>the empty string (the default): selects every method.
   * </ul>
   *
   * <p>Constructors are named {@code <init>} and static initializers {@code <clinit>}.
   *
   * @return the method selector
   */
  String method() default "";

  /**
   * Governs every type comparison the agent makes for this handler. This covers the types written
   * in {@link #type()} and in {@link Location#type()} compared with the actual signature of the
   * method, and the handler's parameter types compared with the values they are to receive.
   *
   * <p>When {@code false} (the default) a type also accepts its subtypes. When {@code true} only
   * identical types match.
   *
   * @return whether type comparisons require identical types
   */
  boolean exactTypeMatch() default false;

  /**
   * Restricts the selection to methods with this signature. The signature is written like a Java
   * method declaration without the method name, the parameter names and the throws clause. For
   * example, the method {@code public String find(int id, String name)} is selected by {@code
   * "java.lang.String (int, java.lang.String)"}.
   *
   * <p>A varargs parameter is written {@code java.lang.Object...} or {@code java.lang.Object[]}.
   * The signature can also be a JVM method descriptor, {@code "(I)V"}, which matches exactly that
   * type, or a regular expression between slashes that matches whole descriptors, {@code
   * "/\\(I.*\\)V/"}. A malformed signature matches no method, and the agent logs one warning for
   * the handler.
   *
   * <p>The empty string (the default) accepts any signature. See {@link #exactTypeMatch()} for how
   * the types are compared.
   *
   * @return the required method signature, or an empty string for any signature
   */
  String type() default "";

  /**
   * The place within the probed method where the handler is called. The default is the method
   * entry.
   *
   * @return the location of the handler call
   * @see Location
   * @see Kind
   */
  Location location() default @Location;

  /**
   * Ties the handler to the instrumentation level. The handler only runs while the current level
   * satisfies this {@link Level} expression, for example {@code @Level(">1")}. The default is
   * satisfied at any level.
   *
   * <p>Handlers that work together, such as an entry handler and a return handler that share data,
   * should use compatible levels.
   *
   * @return the level expression that enables this handler
   * @since 1.3.4
   */
  Level enableAt() default @Level;
}
