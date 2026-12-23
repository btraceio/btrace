```java
package io.btrace.core.comm;

import java.io.IOException;
import java.io.ObjectInput;
import java.io.ObjectOutput;
import java.io.PrintWriter;

/** Output data consisting of one number, optionally named. */
public class NumberDataCommand extends DataCommand {
  private Number value;

  /** Creates an unnamed command holding the {@code Integer} zero. */
  public NumberDataCommand() {
    this(null, 0);
  }

  /**
   * Creates a command holding the given number.
   *
   * @param name the name of the value, may be {@code null}
   * @param value the value, may be {@code null}
   */
  public NumberDataCommand(String name, Number value) {
    super(NUMBER, name);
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
   * Prints the value, preceded by its name and {@code " = "} when a non-empty name is set.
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
   * @param out the stream to write to
   * @throws IOException if writing fails
   */
  @Override
  protected void write(ObjectOutput out) throws IOException {
    out.writeUTF(name != null ? name : "");
    TypedEncoding.writeNumber(out, value);
  }

  /**
   * Reads the name and the tagged value.
   *
   * @param in the stream to read from
   * @throws IOException if reading fails
   * @throws ClassNotFoundException never thrown by this implementation
   */
  @Override
  protected void read(ObjectInput in) throws IOException, ClassNotFoundException {
    name = in.readUTF();
    value = TypedEncoding.readNumber(in);
  }
}
```

- The specification for `DataCommand` was not provided. I assumed it has a `DataCommand(byte type, String name)` constructor that marks the command as not urgent. I also assumed it exposes the name as a mutable `protected String name` field, which `read` assigns. Both need checking against the real class.
- `print` relies on `PrintWriter.println(Object)` to print a `null` value as `null`.
- `read` keeps the name exactly as read, so an empty string stays empty and is not turned into `null`.
