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
package io.btrace.sysprops;

import io.btrace.core.extensions.Permission;
import io.btrace.core.extensions.ServiceDescriptor;
import java.util.List;
import java.util.Properties;
import org.jetbrains.annotations.Nullable;

/** System properties and the JVM command line of the traced JVM. */
@ServiceDescriptor(permissions = {Permission.SYSTEM_PROPS})
public interface SystemPropertiesService {
  /**
   * The value of a system property, or {@code null}. Also {@code null} when the application has
   * replaced the system properties with its own {@code Properties} subclass, which is not read.
   */
  String property(String key);

  /** All system properties. */
  @Nullable Properties properties();

  /** Prints all system properties. */
  void printProperties();

  /** The arguments the JVM was started with, excluding those of the main method. */
  @Nullable List<String> vmArguments();

  /** Prints {@link #vmArguments()}. */
  void printVmArguments();

  /** The JVM implementation version. */
  String vmVersion();

  /** Whether the JVM has a boot class path ({@code false} on JDK 9 and later). */
  boolean isBootClassPathSupported();

  /** The boot class path; throws {@link UnsupportedOperationException} where it does not exist. */
  String bootClassPath();

  /** The {@code java.class.path} property. */
  String classPath();

  /** The {@code java.library.path} property. */
  String libraryPath();
}
