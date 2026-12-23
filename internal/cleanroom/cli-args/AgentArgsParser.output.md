```java
package io.btrace.agent;

import io.btrace.core.ArgsMap;
import java.util.Set;

/**
 * Parses the BTrace agent option string into an {@link ArgsMap}, putting back list values that
 * the comma separator split into several pieces.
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
```

- When I append to a list key, a missing value in the map counts as the empty string. This cannot happen in practice, because the key is always put in the map before it becomes the current list key.
- For a bare piece, the check against `listKeys` uses the piece exactly as written, not trimmed. This matches the rule that the piece is stored untrimmed.
- If `helpKey` is `null`, a trimmed piece never matches it. In that case every bare piece after a list key is appended to the list.
