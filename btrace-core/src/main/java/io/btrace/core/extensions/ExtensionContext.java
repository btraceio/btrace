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
package io.btrace.core.extensions;

import io.btrace.core.ArgsMap;

/**
 * Context provided to extensions at initialization.
 *
 * <p>Extensions use this context to access BTrace runtime services such as messaging, script
 * arguments, and permission checking.
 */
public interface ExtensionContext {
  /**
   * Sends a message to the BTrace client.
   *
   * @param message the message text
   */
  void send(String message);

  /**
   * Sends a protocol command to the BTrace client.
   *
   * @param message the command to send; must be a protocol command, see {@link ClientMessage}
   * @throws IllegalArgumentException if {@code message} is not a protocol command
   */
  void send(ClientMessage message);

  /**
   * Returns the script arguments.
   *
   * @return script arguments map
   */
  ArgsMap getArgs();

  /**
   * Where a file an extension writes for the script goes: the same rules as other BTrace output
   * files. The name may not contain a directory; the result is under {@code
   * btrace<argument>/<script class>/} in the traced JVM's working directory.
   *
   * @param name the file name the script gave
   * @return the path to write to
   * @throws IllegalArgumentException if the name contains a directory
   * @since 3.1.0
   */
  default String resolveFileName(String name) {
    throw new UnsupportedOperationException("resolveFileName");
  }

  /**
   * The class whose code triggered the probe that is calling this extension on the current thread:
   * the traced class. Use its class loader to find the application's classes the way the traced
   * code sees them.
   *
   * @return the traced class, or {@code null} when the extension is not called from a probe
   * @since 3.1.0
   */
  default Class<?> callerClass() {
    throw new UnsupportedOperationException("callerClass");
  }

  /**
   * Returns the fully qualified name of the script class using this extension.
   *
   * @return script class name
   */
  String getScriptClassName();

  /**
   * Returns the permissions declared by this extension. BTrace grants permissions per extension,
   * not per script: an extension links only when the extension policy allows every permission it
   * declares, so a linked extension always holds all of them.
   *
   * @return the extension's declared permissions
   * @deprecated since 3.1.0, for removal; a linked extension already holds every permission it
   *     declares, so there is nothing to check at run time.
   */
  @Deprecated
  PermissionSet getPermissions();

  /**
   * Checks whether this extension declares the specified permission.
   *
   * @param permission the permission to check
   * @return true if the extension declares the permission
   * @deprecated since 3.1.0, for removal; see {@link #getPermissions()}.
   */
  @Deprecated
  boolean hasPermission(Permission permission);
}
