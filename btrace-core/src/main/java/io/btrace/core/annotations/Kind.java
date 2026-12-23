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

/**
 * The kinds of place in a probed method where an {@link OnMethod} handler can be called. A kind is
 * chosen with {@link Location#value()}.
 *
 * <p>Besides the place, the kind also decides which values the parameters of the handler can
 * receive. The documentation of each constant lists them.
 *
 * <p>Rules that apply to every kind:
 *
 * <ul>
 *   <li>A parameter annotated {@link Self} receives the instance the probed method runs on, or
 *       {@code null} when the probed method is static.
 *   <li>A parameter annotated {@link ProbeClassName} receives the name of the class the probed
 *       method belongs to.
 *   <li>A parameter annotated {@link ProbeMethodName} receives the name of the probed method.
 *   <li>These three values are available at every kind.
 *   <li>A handler may leave out any value it does not need. Annotated parameters are matched by
 *       their annotation. Unannotated parameters are matched by their order.
 *   <li>{@link io.btrace.core.types.AnyType} can be used as the type of a parameter when the
 *       handler does not want to name the actual type.
 * </ul>
 *
 * <p>Some values are available only when the handler runs after the event, that is with {@code
 * where = }{@link Where#AFTER}. This is noted where it applies.
 *
 * <p>At {@link #CATCH}, {@link #ERROR} and {@link #THROW} the exception can also be received by an
 * unannotated parameter of type {@link java.lang.Throwable}: when no parameter is annotated {@link
 * TargetInstance}, the last unannotated {@code Throwable} parameter receives the exception.
 */
public enum Kind {
  /**
   * Fires when the probed method reads an element of an array.
   *
   * <ul>
   *   <li>Unannotated parameter: the index of the element ({@code int}).
   *   <li>{@link TargetInstance}: the array.
   *   <li>{@link Return}: the element read (only with {@link Where#AFTER}).
   * </ul>
   */
  ARRAY_GET,

  /**
   * Fires when the probed method writes an element of an array.
   *
   * <ul>
   *   <li>Unannotated parameters, in this order: the index of the element ({@code int}), then the
   *       value written.
   *   <li>{@link TargetInstance}: the array.
   * </ul>
   */
  ARRAY_SET,

  /**
   * Fires when the probed method calls another method. The called methods are selected by {@code
   * Location.clazz}, {@code Location.method} and {@code Location.type}.
   *
   * <ul>
   *   <li>Unannotated parameters: the arguments of the call, in order; or a single {@code
   *       AnyType[]} parameter holding all of them.
   *   <li>{@link TargetInstance}: the object the method is called on, or {@code null} when the
   *       called method is static.
   *   <li>{@link TargetMethodOrField}: the name of the called method.
   *   <li>{@link Return}: the result of the call (only with {@link Where#AFTER}).
   *   <li>{@link Duration}: the time the call took, in nanoseconds (only with {@link Where#AFTER}).
   * </ul>
   */
  CALL,

  /**
   * Fires at the start of an exception handler (a catch block) in the probed method.
   *
   * <ul>
   *   <li>{@link TargetInstance}: the caught exception. An unannotated {@link Throwable} parameter
   *       can be used instead, see the rules on {@link Kind}.
   * </ul>
   */
  CATCH,

  /**
   * Fires when the probed method casts an object to a type.
   *
   * <ul>
   *   <li>Unannotated parameter: the name of the type cast to ({@code String}).
   *   <li>{@link TargetInstance}: the object being cast.
   * </ul>
   */
  CHECKCAST,

  /**
   * Fires at the start of the probed method.
   *
   * <ul>
   *   <li>Unannotated parameters: the arguments of the probed method, in order; or a single {@code
   *       AnyType[]} parameter holding all of them.
   * </ul>
   */
  ENTRY,

  /**
   * Fires when the probed method ends because an exception is thrown out of it.
   *
   * <ul>
   *   <li>{@link TargetInstance}: the exception. An unannotated {@link Throwable} parameter can be
   *       used instead, see the rules on {@link Kind}.
   *   <li>{@link Duration}: the time the probed method ran, in nanoseconds.
   * </ul>
   */
  ERROR,

  /**
   * Fires when the probed method reads a field. The fields are selected by {@code Location.clazz}
   * and {@code Location.field}.
   *
   * <ul>
   *   <li>{@link TargetInstance}: the object owning the field, or {@code null} for a static field.
   *   <li>{@link TargetMethodOrField}: the name of the field.
   *   <li>{@link Return}: the value read (only with {@link Where#AFTER}).
   * </ul>
   */
  FIELD_GET,

  /**
   * Fires when the probed method writes a field. The fields are selected by {@code Location.clazz}
   * and {@code Location.field}.
   *
   * <ul>
   *   <li>Unannotated parameter: the value written.
   *   <li>{@link TargetInstance}: the object owning the field, or {@code null} for a static field.
   *   <li>{@link TargetMethodOrField}: the name of the field.
   * </ul>
   */
  FIELD_SET,

  /**
   * Fires when the probed method performs an {@code instanceof} test.
   *
   * <ul>
   *   <li>Unannotated parameter: the name of the type tested against ({@code String}).
   *   <li>{@link TargetInstance}: the object being tested.
   * </ul>
   */
  INSTANCEOF,

  /**
   * Fires when the probed method reaches the source line given by {@code Location.line}, or at
   * every line when that value is {@code -1}.
   *
   * <ul>
   *   <li>Unannotated parameter: the line number ({@code int}).
   * </ul>
   *
   * <p>Only the methods selected by {@link OnMethod} are probed. javac places the code of some
   * lines in generated or special methods: the body of a lambda goes to a method named {@code
   * lambda$<enclosing method>$<number>}, instance field initializers go to {@code <init>}, and
   * static initializers go to {@code <clinit>}. To reach such lines, the {@code OnMethod} selection
   * must include that method as well (for example a regular expression matching both the method and
   * its lambdas), or the method must be left empty so that the whole class is covered.
   */
  LINE,

  /**
   * Fires when the probed method creates an object of a class selected by {@code Location.clazz}.
   *
   * <ul>
   *   <li>Unannotated parameter: the class name of the new object ({@code String}).
   *   <li>{@link Return}: the new object (only with {@link Where#AFTER}).
   * </ul>
   */
  NEW,

  /**
   * Fires when the probed method creates an array whose element type is selected by {@code
   * Location.clazz}.
   *
   * <ul>
   *   <li>Unannotated parameters, in this order: the name of the element type ({@code String}),
   *       then the number of dimensions ({@code int}).
   *   <li>{@link Return}: the new array (only with {@link Where#AFTER}).
   * </ul>
   */
  NEWARRAY,

  /**
   * Fires at each normal return from the probed method.
   *
   * <ul>
   *   <li>Unannotated parameters: the arguments of the probed method, in order; or a single {@code
   *       AnyType[]} parameter holding all of them.
   *   <li>{@link Return}: the returned value (not available for {@code void} methods).
   *   <li>{@link Duration}: the time the probed method ran, in nanoseconds.
   * </ul>
   */
  RETURN,

  /**
   * Fires when the probed method enters a synchronized block, or when a synchronized method is
   * entered.
   *
   * <ul>
   *   <li>{@link TargetInstance}: the lock object.
   * </ul>
   */
  SYNC_ENTRY,

  /**
   * Fires when the probed method leaves a synchronized block, or when a synchronized method is
   * left.
   *
   * <ul>
   *   <li>{@link TargetInstance}: the lock object.
   * </ul>
   */
  SYNC_EXIT,

  /**
   * Fires at a {@code throw} statement in the probed method.
   *
   * <ul>
   *   <li>{@link TargetInstance}: the exception about to be thrown. An unannotated {@link
   *       Throwable} parameter can be used instead, see the rules on {@link Kind}.
   * </ul>
   */
  THROW
}
