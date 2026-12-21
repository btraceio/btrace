```java
package io.btrace.client;

import java.io.ByteArrayOutputStream;
import java.io.File;
import java.io.FileInputStream;
import java.io.IOException;
import java.io.InputStream;
import java.io.PrintWriter;
import java.util.Map;
import org.slf4j.Logger;
import org.slf4j.LoggerFactory;

/**
 * Helpers of the {@code btrace} client for getting the bytes of the tracing script submitted to
 * the agent, either from a compiled {@code .class} file or from the compiler's result.
 */
final class ScriptBytes {
  private static final Logger log = LoggerFactory.getLogger(ScriptBytes.class);

  private ScriptBytes() {}

  /**
   * Reads the whole content of the given class file.
   *
   * @param file the file to read
   * @param err where to report a read failure
   * @return the file content, or {@code null} when reading failed
   */
  static byte[] readClassFile(File file, PrintWriter err) {
    try (InputStream in = new FileInputStream(file)) {
      ByteArrayOutputStream out = new ByteArrayOutputStream();
      byte[] buffer = new byte[8192];
      int read;
      while ((read = in.read(buffer)) != -1) {
        out.write(buffer, 0, read);
      }
      return out.toByteArray();
    } catch (IOException e) { // swallow: reported to the user through err
      err.println(e.getMessage());
      return null;
    }
  }

  /**
   * Returns the bytes of the only class produced by compiling a script.
   *
   * @param classes the compiler's result, class name to class bytes, or {@code null} on failure
   * @param scriptName the script name used in log messages
   * @return the bytes of the only class, or {@code null} when there is not exactly one class
   */
  static byte[] onlyClass(Map<String, byte[]> classes, String scriptName) {
    if (classes == null) {
      log.error("btrace compilation for script {} failed!", scriptName);
      return null;
    }
    if (classes.size() != 1) {
      log.error("no classes or more than one class in script {}", scriptName);
      return null;
    }
    return classes.values().iterator().next();
  }
}
```

- I read the file with `FileInputStream`. For a missing file it throws `FileNotFoundException`, whose message names the path and gives the reason. That message is what gets printed to `err`.
- The `catch` in `readClassFile` reports the failure to `err` and does not log it. It is marked `// swallow:` to meet the build rule.
- `onlyClass` returns the bytes of the map's single value and ignores the class name.
