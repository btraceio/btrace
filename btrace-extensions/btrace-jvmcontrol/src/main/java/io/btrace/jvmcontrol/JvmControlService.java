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
package io.btrace.jvmcontrol;

import io.btrace.core.extensions.Permission;
import io.btrace.core.extensions.ServiceDescriptor;

/**
 * Actions that change the traced JVM's state instead of reading it. Privileged: they can pause the
 * application and affect its performance.
 */
@ServiceDescriptor(permissions = {Permission.JVM_CONTROL})
public interface JvmControlService {
  /** Asks the JVM to run the garbage collector. */
  void gc();

  /** Asks the JVM to run pending finalizers. */
  void runFinalization();
}
