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
package io.btrace.agent;

import io.btrace.core.ArgsMap;
import java.util.Set;

/**
 * Parses the BTrace agent option string into an {@link ArgsMap}, putting back list values that the
 * comma separator split into several pieces.
 */
final class AgentArgsParser {

  private AgentArgsParser() {}

  /**
   * Parses the agent option string.
   *
   * @param args the option string; {@code null} is read as the empty string
   * @param listKeys the keys whose value is a comma-separated list
   * @param helpKey the bare word that asks for help
   * @return the parsed options
   */
  static ArgsMap parse(String args, Set<String> listKeys, String helpKey) {
    String text = args == null ? "" : args;
    ArgsMap map = new ArgsMap();
    String currentListKey = null;

    String[] pieces = text.split(",");
    for (String piece : pieces) {
      int eq = piece.indexOf('=');
      if (eq >= 0) {
        String key = piece.substring(0, eq).trim();
        String value = piece.substring(eq + 1).trim();
        map.put(key, value);
        currentListKey = listKeys.contains(key) ? key : null;
      } else {
        String trimmed = piece.trim();
        if (currentListKey != null && !trimmed.equals(helpKey)) {
          String existing = map.get(currentListKey);
          if (existing == null) {
            existing = "";
          }
          map.put(currentListKey, existing + "," + trimmed);
        } else {
          map.put(piece, "");
          currentListKey = listKeys.contains(piece) ? piece : null;
        }
      }
    }
    return map;
  }
}
