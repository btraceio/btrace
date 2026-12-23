```java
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
```

- The three sanitizing steps run in one pass that turns separators and disallowed characters into `_`. A second pass then collapses runs of `_`. The result is the same as applying the steps one after another.
- An empty `firstArgument` gives an empty tag, the same as `null`, because the rules don't treat it differently.
- `name` is checked only for `File.separatorChar`, as rule 1 says. On a system whose separator is `\`, a name containing `/` is accepted.
- The return value of `mkdirs()` is ignored, as rule 3 says. No exception is caught, so no swallow comment is needed.
- The package-private static method `resolve` has no Javadoc, because the environment asks for it only on public and protected members.
