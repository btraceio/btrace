/*
 * Copyright (c) 2008, 2024, Jaroslav Bachorik <j.bachorik@btrace.io>.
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
package io.btrace.extension;

import io.btrace.core.extensions.PermissionSet;

/**
 * Bridge interface for accessing BTrace extensions from invokedynamic bootstrap methods.
 * Implemented by agent-side code to provide access to extension classes.
 */
public interface ExtensionBridge {
  /**
   * Load and return the specified extension service class.
   *
   * @param serviceClassName fully qualified service class name
   * @return service class, or null if not found
   * @throws Exception if class loading fails
   */
  Class<?> getExtensionClass(String serviceClassName) throws Exception;

  /**
   * Load and return the specified extension service class for a given probe. The permission policy
   * may decide differently for a probe whose {@code BTraceUtils} calls were rewritten ({@code
   * compat=btrace2}).
   *
   * @param serviceClassName fully qualified service class name
   * @param rewrittenProbe whether the probe linking the service carries {@link RewrittenProbe}
   * @return service class, or null if not found
   * @throws Exception if class loading fails
   */
  default Class<?> getExtensionClass(String serviceClassName, boolean rewrittenProbe)
      throws Exception {
    return getExtensionClass(serviceClassName);
  }

  /**
   * Returns the permissions declared by the extension that provides a service. Once the extension
   * has linked, the policy has allowed all of them.
   *
   * @param serviceClassName fully qualified service class name
   * @return the declared permissions, empty if the extension is unknown
   */
  default PermissionSet getExtensionPermissions(String serviceClassName) {
    return PermissionSet.empty();
  }
}
