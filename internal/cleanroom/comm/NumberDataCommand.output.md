```java
package io.btrace.core.comm;

import java.io.IOException;
import java.io.ObjectInput;
import java.io.ObjectOutput;
import java.io.PrintWriter;

/** Output data consisting of one number, optionally named. */
public class NumberDataCommand extends DataCommand {
  private Number value;

  /** Creates an unnamed command holding the integer zero. */
  public NumberDataCommand() {
    this(null, 0);
  }

  /**
   * Creates a command with the given name and value.
   *
   * @param name the name, may be {@code null}
   * @param value the value, may be {@code null}
   */
  public NumberDataCommand(String name, Number value) {
    super(NUMBER, name, false);
    this.value = value;
  }

  /**
   * Returns the value.
   *
   * @return the value, may be {@code null}
   */
  public Number getValue() {
    return value;
  }

  /**
   * Prints the value, preceded by the name and {@code " = "} when a non-empty name is set.
   *
   * @param out the writer to print to
   */
  @Override
  public void print(PrintWriter out) {
    if (name != null && !name.isEmpty()) {
      out.print(name);
      out.print(" = ");
    }
    out.println(value);
  }

  /**
   * Writes the name (empty when {@code null}) and the tagged value.
   *
   * @param out the output stream
   * @throws IOException on write failure
   */
  @Override
  protected void write(ObjectOutput out) throws IOException {
    out.writeUTF(name != null ? name : "");
    TypedEncoding.writeNumber(out, value);
  }

  /**
   * Reads the name and the tagged value.
   *
   * @param in the input stream
   * @throws IOException on read failure
   * @throws ClassNotFoundException never thrown by this implementation
   */
  @Override
  protected void read(ObjectInput in) throws IOException, ClassNotFoundException {
    name = in.readUTF();
    value = TypedEncoding.readNumber(in);
  }
}
```

- The value field is private and not final, because `read` has to assign it.
- `print` uses `PrintWriter.println(Object)`, so a `null` value prints as `null`.
- `read` assigns the inherited protected `name` field directly, so an empty name stays empty.
