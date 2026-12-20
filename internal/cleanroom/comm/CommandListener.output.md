```java
package io.btrace.core.comm;

import java.io.IOException;

/** A callback that receives commands as they arrive from the other side of a connection. */
public interface CommandListener {
  /**
   * Handles a command received from the other side of the connection.
   *
   * @param cmd the received command
   * @throws IOException if handling the command fails with an I/O error
   */
  void onCommand(Command cmd) throws IOException;
}
```

- I imported `java.io.IOException` instead of writing the fully qualified name in the `throws` clause. The compiled signature is the same either way.
- I did not add the `@FunctionalInterface` annotation. That keeps the declared API exactly as listed.
