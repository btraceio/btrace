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
package io.btrace.agent;

import io.btrace.core.extensions.Permission;
import io.btrace.core.extensions.PermissionSet;
import io.btrace.extension.PermissionPolicy;
import java.util.Map;
import java.util.Set;
import java.util.TreeSet;

/** What a probe links only because of {@code compat=btrace2}. */
final class CompatUse {
  private CompatUse() {}

  /**
   * Names what a probe links only because of {@code compat=btrace2}, and the grants that would
   * replace the switch for it.
   *
   * @param viaCompat extension id to its declared permissions
   * @return the message, or {@code null} when the probe does not rely on the switch
   */
  static String message(String probeName, Map<String, PermissionSet> viaCompat) {
    if (viaCompat.isEmpty()) {
      return null;
    }
    Set<String> privileged = new TreeSet<>();
    StringBuilder exts = new StringBuilder();
    for (Map.Entry<String, PermissionSet> e : viaCompat.entrySet()) {
      if (exts.length() > 0) {
        exts.append(", ");
      }
      exts.append(e.getKey()).append(' ').append(e.getValue());
      for (Permission p : e.getValue()) {
        if (p.isPrivileged()) {
          privileged.add(p.name());
        }
      }
    }
    return "probe "
        + probeName
        + " links "
        + exts
        + " through compat="
        + PermissionPolicy.COMPAT_BTRACE2
        + "; allowExtensions="
        + String.join(",", viaCompat.keySet())
        + " or grant="
        + String.join(",", privileged)
        + " would replace it";
  }
}
