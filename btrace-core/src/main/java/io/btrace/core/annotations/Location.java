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
 * Says where in the probed method a handler is called.
 *
 * <p>This annotation is used as the value of {@link OnMethod#location()}. It names the kind of
 * instruction or event in the probed method's code (see {@link Kind}). It also says whether the
 * handler runs before or after that place (see {@link Where}). For some kinds it also names the
 * class, method, field, type or line that the instruction must involve.
 *
 * <p>The members {@link #clazz()}, {@link #method()} and {@link #field()} are compared with a name
 * found in the probed method's code. Each one is either an exact name or a regular expression
 * between slashes, such as {@code "/java\\.io\\..*&#47;"}. An empty value matches nothing.
 * Therefore a location whose kind uses one of these members must set it. Use {@code "/.*&#47;"} to
 * match anything.
 *
 * <p>Example: call the handler before every call to a method of a class in {@code java.io}.
 *
 * <pre>
 * &#64;OnMethod(
 *     clazz = "com.example.Service",
 *     method = "process",
 *     location = &#64;Location(value = Kind.CALL, clazz = "/java\\.io\\..*&#47;", method = "/.*&#47;"))
 * public static void onIoCall() {
 *   // ...
 * }
 * </pre>
 */
@Retention(RetentionPolicy.RUNTIME)
@Target(ElementType.METHOD)
public @interface Location {

  /**
   * The kind of place in the probed method where the handler is called.
   *
   * @return the kind of place; by default {@link Kind#ENTRY}, the entry into the probed method
   */
  Kind value() default Kind.ENTRY;

  /**
   * Whether the handler is called before or after the place given by {@link #value()}.
   *
   * @return before or after the place; by default {@link Where#BEFORE}
   */
  Where where() default Where.BEFORE;

  /**
   * The class that the instruction must involve.
   *
   * <p>The following kinds use this member:
   *
   * <ul>
   *   <li>{@link Kind#CALL}: the class that declares the called method;
   *   <li>{@link Kind#FIELD_GET} and {@link Kind#FIELD_SET}: the class that declares the field;
   *   <li>{@link Kind#NEW}: the class of the created object;
   *   <li>{@link Kind#NEWARRAY}: the element type of the created array, such as {@code int} or
   *       {@code java.lang.String}.
   * </ul>
   *
   * <p>Names are fully qualified and use dots. The value is either an exact name or a regular
   * expression between slashes. An empty value matches nothing.
   *
   * @return the class name or pattern; empty by default
   */
  String clazz() default "";

  /**
   * The name of the called method, used by {@link Kind#CALL}.
   *
   * <p>The value is either an exact name or a regular expression between slashes. An empty value
   * matches nothing.
   *
   * @return the method name or pattern; empty by default
   */
  String method() default "";

  /**
   * The name of the accessed field, used by {@link Kind#FIELD_GET} and {@link Kind#FIELD_SET}.
   *
   * <p>The value is either an exact name or a regular expression between slashes. An empty value
   * matches nothing.
   *
   * @return the field name or pattern; empty by default
   */
  String field() default "";

  /**
   * The signature of the called method, used by {@link Kind#CALL}.
   *
   * <p>The signature is written as in Java source, without the method name and the parameter names.
   * An example is {@code "int (java.lang.String, long)"}. An empty value matches any signature.
   * Whether subtypes match is decided by {@link OnMethod#exactTypeMatch()}.
   *
   * <p>A varargs parameter is written {@code java.lang.Object...} or {@code java.lang.Object[]}.
   * The signature can also be a JVM method descriptor, {@code "(I)V"}, which matches exactly that
   * type, or a regular expression between slashes that matches whole descriptors, {@code
   * "/\\(I.*\\)V/"}. A malformed signature matches no method, and the agent logs one warning for
   * the handler.
   *
   * @return the signature of the called method; empty by default, which matches any signature
   */
  String type() default "";

  /**
   * The source line number, used by {@link Kind#LINE}.
   *
   * <p>Use {@code -1} to match all lines. The line has to belong to a method that the surrounding
   * {@link OnMethod} selects. Other methods are not looked at.
   *
   * @return the line number, or {@code -1} for all lines; {@code 0} by default
   */
  int line() default 0;
}
