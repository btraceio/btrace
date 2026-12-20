```java
package io.btrace.core.comm;

import java.io.IOException;
import java.io.ObjectInput;
import java.io.ObjectOutput;
import java.io.PrintWriter;
import java.util.Collections;
import java.util.HashMap;
import java.util.Map;

/**
 * Output data consisting of a map from strings to strings, optionally named (for example system
 * properties).
 */
public class StringMapDataCommand extends DataCommand {
  private Map<String, String> data;

  /** Creates an unnamed command holding an empty map. */
  public StringMapDataCommand() {
    this(null, null);
  }

  /**
   * Creates a command holding a copy of the given map.
   *
   * @param name the name of the data, may be {@code null}
   * @param data the map to copy; {@code null} means an empty map
   */
  public StringMapDataCommand(String name, Map<String, String> data) {
    super(STRING_MAP, name);
    if (data == null) {
      this.data = Collections.emptyMap();
    } else {
      this.data = new HashMap<String, String>(data);
    }
  }

  /**
   * Returns the stored map; never {@code null}.
   *
   * @return the stored map itself
   */
  public Map<String, String> getData() {
    return data;
  }

  /**
   * Prints the name (when not empty) followed by one {@code key = value} line per entry.
   *
   * @param out the writer to print to
   */
  @Override
  public void print(PrintWriter out) {
    if (name != null && !name.isEmpty()) {
      out.println(name);
    }
    for (Map.Entry<String, String> e : data.entrySet()) {
      out.print(e.getKey());
      out.print(" = ");
      out.println(e.getValue());
    }
  }

  /**
   * Writes the name, the entry count and the key/value pairs.
   *
   * @param out the stream to write to
   * @throws IOException if writing fails
   */
  @Override
  protected void write(ObjectOutput out) throws IOException {
    out.writeUTF(name != null ? name : "");
    out.writeInt(data.size());
    for (Map.Entry<String, String> e : data.entrySet()) {
      out.writeUTF(e.getKey());
      out.writeUTF(e.getValue());
    }
  }

  /**
   * Reads the name, the entry count and the key/value pairs.
   *
   * @param in the stream to read from
   * @throws IOException if reading fails
   * @throws ClassNotFoundException never thrown by this implementation
   */
  @Override
  protected void read(ObjectInput in) throws IOException, ClassNotFoundException {
    name = in.readUTF();
    Map<String, String> map = new HashMap<String, String>();
    data = map;
    int count = in.readInt();
    for (int i = 0; i < count; i++) {
      String key = in.readUTF();
      String value = in.readUTF();
      map.put(key, value);
    }
  }
}
```

- The specification does not give `DataCommand`'s API. I assumed it has a constructor `DataCommand(byte type, String name)` that passes `urgent = false` to `Command`. I also assumed it has a `protected String name` field, which this class reads in `print` and `write` and assigns in `read`.
- `null` keys or values are not handled specially. `writeUTF` throws `NullPointerException` for them, just as it would for any `null` string.
- When reading, the new `HashMap` is assigned before the entries are read, matching the stated order. A negative count leaves the map empty.
