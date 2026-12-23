```java
package io.btrace.core.comm;

import java.io.IOException;
import java.io.ObjectInput;
import java.io.ObjectOutput;

/**
 * Command sent by the agent to the client carrying the name the agent gave the loaded script,
 * that is, the script's class name in the target JVM.
 */
public class RenameCommand extends Command {
  private String newName;

  /**
   * Creates an urgent rename command carrying the given script name.
   *
   * @param newName the name the agent gave the loaded script
   */
  public RenameCommand(String newName) {
    super(RENAME, true);
    this.newName = newName;
  }

  /** Creates an empty rename command; used when a command of this type is read from a stream. */
  protected RenameCommand() {
    this(null);
  }

  /**
   * Returns the name the agent gave the loaded script.
   *
   * @return the new script name, or {@code null} if not set
   */
  public String getNewName() {
    return newName;
  }

  /**
   * Writes the new name using {@link ObjectOutput#writeUTF(String)}.
   *
   * @param out the stream to write to
   * @throws IOException if writing fails
   */
  @Override
  protected void write(ObjectOutput out) throws IOException {
    out.writeUTF(newName);
  }

  /**
   * Reads the new name using {@link ObjectInput#readUTF()} and stores it.
   *
   * @param in the stream to read from
   * @throws IOException if reading fails
   */
  @Override
  protected void read(ObjectInput in) throws IOException {
    newName = in.readUTF();
  }
}
```

- The superclass constructor is assumed to be `Command(byte type, boolean urgent)`, so the public constructor calls `super(RENAME, true)`.
- The stored value is a private, non-final field, so `read` can set it after the no-argument constructor has run.
- `write` does not check for `null` first. A `null` value makes it fail with the `NullPointerException` that `writeUTF` throws, as the specification allows.
- The stream and exception types are imported (`java.io.IOException`, `java.io.ObjectInput`, `java.io.ObjectOutput`) rather than written with fully qualified names. The signatures are the same either way.
