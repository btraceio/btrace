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
package io.btrace.utils;

import io.btrace.core.extensions.Permission;
import io.btrace.core.extensions.ServiceDescriptor;
import org.jetbrains.annotations.Nullable;

/**
 * Public metadata of classes and objects a probe already holds. Nothing here loads a class or
 * bypasses access checks.
 */
@ServiceDescriptor(permissions = {Permission.MESSAGING})
public interface ClassInfoService {
  /** The class of an object. */
  @Nullable Class<?> classOf(Object o);

  /** {@link Class#getName}. */
  String name(Class<?> c);

  /** {@link Class#getModifiers}. */
  int accessFlags(Class<?> c);

  /** {@link Class#isAssignableFrom}. */
  boolean isAssignableFrom(Class<?> to, Class<?> from);

  /** {@link Class#isInstance}. */
  boolean isInstance(Class<?> c, Object o);

  /** {@link Class#getSuperclass}. */
  @Nullable Class<?> getSuperclass(Class<?> c);

  /** {@link Class#isInterface}. */
  boolean isInterface(Class<?> c);

  /** {@link Class#isArray}. */
  boolean isArray(Class<?> c);

  /** {@link Class#isPrimitive}. */
  boolean isPrimitive(Class<?> c);

  /** {@link Class#getComponentType}. */
  @Nullable Class<?> getComponentType(Class<?> c);

  /**
   * A hash code that never runs application code: {@code hashCode()} of values and describable JDK
   * objects, the {@code List}, {@code Set} and {@code Map} contracts for plain JDK collections, and
   * the identity hash for anything else. See {@code SafeValues.hash}; the {@code btrace-appaccess}
   * extension's {@code hash} calls the object's own {@code hashCode}.
   */
  int hash(Object o);
}
