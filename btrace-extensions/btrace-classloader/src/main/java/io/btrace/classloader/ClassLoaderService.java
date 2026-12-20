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
package io.btrace.classloader;

import io.btrace.core.extensions.Permission;
import io.btrace.core.extensions.ServiceDescriptor;
import org.jetbrains.annotations.Nullable;

/**
 * Class lookup by name and class loaders of the traced application. Privileged: looking classes up
 * by name and handing out class loaders lets a script reach code it was not given.
 *
 * <p>{@link Permission#THREADS} is needed as well because {@link #contextClassLoader()} reads a
 * thread's context class loader.
 */
@ServiceDescriptor(permissions = {Permission.CLASSLOADER, Permission.THREADS})
public interface ClassLoaderService {
  /**
   * The class with this binary name as the traced class's loader finds it, not initialised.
   *
   * @throws IllegalArgumentException if there is no such class
   */
  @Nullable Class<?> classForName(String name);

  /**
   * The class with this binary name as {@code loader} finds it ({@code null}: the bootstrap
   * loader), not initialised.
   *
   * @throws IllegalArgumentException if there is no such class
   */
  @Nullable Class<?> classForName(String name, ClassLoader loader);

  /** The current thread's context class loader. */
  @Nullable ClassLoader contextClassLoader();

  /** The loader of {@code clazz}; {@code null} for the bootstrap loader. */
  @Nullable ClassLoader loader(Class<?> clazz);

  /** The parent of {@code loader}; {@code null} for the bootstrap loader. */
  @Nullable ClassLoader parentLoader(ClassLoader loader);
}
