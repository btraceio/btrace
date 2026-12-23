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
package io.btrace.runtime;

import java.io.File;

/** Resolves the paths of files that a tracing script writes, below the working directory. */
final class ScriptOutputPaths {

  private ScriptOutputPaths() {}

  static String resolve(String name, String firstArgument, String className) {
    char sep = File.separatorChar;
    if (name.indexOf(sep) >= 0) {
      throw new IllegalArgumentException("directories are not allowed");
    }
    String tag = firstArgument == null ? "" : sanitize(firstArgument, sep);
    String dir = "." + sep + "btrace" + tag + sep + className;
    new File(dir).mkdirs();
    return dir + sep + name;
  }

  private static String sanitize(String value, char sep) {
    StringBuilder replaced = new StringBuilder(value.length());
    for (int i = 0; i < value.length(); i++) {
      char c = value.charAt(i);
      if (c == sep || c == '/' || c == '\\') {
        c = '_';
      }
      if (!isAllowed(c)) {
        c = '_';
      }
      replaced.append(c);
    }
    StringBuilder collapsed = new StringBuilder(replaced.length());
    for (int i = 0; i < replaced.length(); i++) {
      char c = replaced.charAt(i);
      if (c == '_' && collapsed.length() > 0 && collapsed.charAt(collapsed.length() - 1) == '_') {
        continue;
      }
      collapsed.append(c);
    }
    return collapsed.toString();
  }

  private static boolean isAllowed(char c) {
    return (c >= 'a' && c <= 'z')
        || (c >= 'A' && c <= 'Z')
        || (c >= '0' && c <= '9')
        || c == '.'
        || c == '_'
        || c == '-';
  }
}
