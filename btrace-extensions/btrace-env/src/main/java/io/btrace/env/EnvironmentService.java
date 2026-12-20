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
package io.btrace.env;

import io.btrace.core.extensions.Permission;
import io.btrace.core.extensions.ServiceDescriptor;
import java.util.Map;
import org.jetbrains.annotations.Nullable;

/**
 * Environment variables of the traced JVM. Privileged: environment variables often hold
 * credentials, so an operator has to allow this extension.
 */
@ServiceDescriptor(permissions = {Permission.ENVIRONMENT})
public interface EnvironmentService {
  /** The value of an environment variable, or {@code null} if it is not set. */
  String getenv(String name);

  /** All environment variables. */
  @Nullable
  Map<String, String> getenv();

  /** Prints all environment variables. */
  void printEnv();
}
