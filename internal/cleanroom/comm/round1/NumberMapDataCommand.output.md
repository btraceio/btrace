```java
package io.btrace.core.comm;

import java.io.IOException;
import java.io.ObjectInput;
import java.io.ObjectOutput;
import java.io.PrintWriter;
import java.util.HashMap;
import java.util.Map;

/**
 * Output data consisting of a map from string keys to numbers, optionally named (for example a
 * histogram or a set of counters).
 */
public class NumberMapDataCommand extends DataCommand {
  private Map<String, ? extends Number> data;

  /** Creates an unnamed command without data. */
  public NumberMapDataCommand() {
    this(null, null);
  }

  /**
   * Creates a command with the given name and a copy of the given data.
   *
   * @param name the name of the data; may be {@code null}
   * @param data the data to copy; may be {@code null}
   */
  public NumberMapDataCommand(String name, Map<String, ? extends Number> data) {
    super(NUMBER_MAP, name);
    this.data = data == null ? null : new HashMap<String, Number>(data);
  }

  /**
   * Returns the stored map.
   *
   * @return the stored map itself; may be {@code null}
   */
  public Map<String, ? extends Number> getData() {
    return data;
  }

  /**
   * Prints the optional name followed by one {@code key = value} line per entry.
   *
   * @param out the writer to print to
   */
  @Override
  public void print(PrintWriter out) {
    if (name != null && !name.isEmpty()) {
      out.println(name);
    }
    if (data != null) {
      for (Map.Entry<String, ? extends Number> e : data.entrySet()) {
        out.print(e.getKey());
        out.print(" = ");
        out.println(e.getValue());
      }
    }
  }

  /**
   * Writes the name, the entry count and the entries.
   *
   * @param out the stream to write to
   * @throws IOException if writing fails
   */
  @Override
  protected void write(ObjectOutput out) throws IOException {
    out.writeUTF(name != null ? name : "");
    if (data == null) {
      out.writeInt(0);
      return;
    }
    out.writeInt(data.size());
    for (Map.Entry<String, ? extends Number> e : data.entrySet()) {
      out.writeUTF(e.getKey());
      TypedEncoding.writeNumber(out, e.getValue());
    }
  }

  /**
   * Reads the name, the entry count and the entries.
   *
   * @param in the stream to read from
   * @throws IOException if reading fails or the entry count is invalid
   * @throws ClassNotFoundException never thrown by this implementation
   */
  @Override
  protected void read(ObjectInput in) throws IOException, ClassNotFoundException {
    name = in.readUTF();
    int size = in.readInt();
    if (size < 0 || size > TypedEncoding.MAX_MAP_SIZE) {
      throw new IOException("Invalid map size: " + size);
    }
    Map<String, Number> map = new HashMap<String, Number>();
    for (int i = 0; i < size; i++) {
      String key = in.readUTF();
      Number value = TypedEncoding.readNumber(in);
      map.put(key, value);
    }
    data = map;
  }
}
```

- The `DataCommand` members were not given in this specification. I assumed a constructor `DataCommand(byte type, String name)` and an accessible field `name`. I also assumed that `DataCommand` passes "not urgent" on to `Command` itself.
- `print` builds each line with `print(key)`, `print(" = ")` and `println(value)`. A `null` value is therefore printed as `null`.
- The copy made in the constructor uses `HashMap<String, Number>`. A `null` key or value is kept as it is in that copy.
