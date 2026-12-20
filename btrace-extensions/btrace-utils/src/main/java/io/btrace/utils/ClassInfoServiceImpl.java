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

import io.btrace.core.extensions.Extension;

/** Reports public metadata of classes and objects that tracing scripts already hold. */
public final class ClassInfoServiceImpl extends Extension implements ClassInfoService {

  @Override
  public Class<?> classOf(Object o) {
    return o == null ? null : o.getClass();
  }

  @Override
  public String name(Class<?> c) {
    return requireClass(c).getName();
  }

  @Override
  public int accessFlags(Class<?> c) {
    return requireClass(c).getModifiers();
  }

  @Override
  public boolean isAssignableFrom(Class<?> to, Class<?> from) {
    return requireClass(to).isAssignableFrom(requireClass(from));
  }

  @Override
  public boolean isInstance(Class<?> c, Object o) {
    return requireClass(c).isInstance(o);
  }

  @Override
  public Class<?> getSuperclass(Class<?> c) {
    return requireClass(c).getSuperclass();
  }

  @Override
  public boolean isInterface(Class<?> c) {
    return requireClass(c).isInterface();
  }

  @Override
  public boolean isArray(Class<?> c) {
    return requireClass(c).isArray();
  }

  @Override
  public boolean isPrimitive(Class<?> c) {
    return requireClass(c).isPrimitive();
  }

  @Override
  public Class<?> getComponentType(Class<?> c) {
    return requireClass(c).getComponentType();
  }

  @Override
  public int hash(Object o) {
    if (o == null) {
      return 0;
    }
    if (o.getClass().getClassLoader() == null) {
      return o.hashCode();
    }
    return System.identityHashCode(o);
  }

  private static Class<?> requireClass(Class<?> c) {
    if (c == null) {
      throw new IllegalArgumentException("class must not be null");
    }
    return c;
  }
}
