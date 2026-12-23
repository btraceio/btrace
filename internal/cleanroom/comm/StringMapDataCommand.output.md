```java
package io.btrace.core.comm;

import java.io.IOException;
import java.io.ObjectInput;
import java.io.ObjectOutput;
import java.io.PrintWriter;
import java.util.Collections;
import java.util.HashMap;
import java.util.Map;

/** Output data consisting of an optionally named map from strings to strings. */
public class StringMapDataCommand extends DataCommand {
  private Map<String, String> data;

  /** Creates an unnamed command with no entries. */
  public StringMapDataCommand() {
    this(null, null);
  }

  /**
   * Creates a command with the given name and a copy of the given map.
   *
   * @param name the name, may be {@code null}
   * @param data the entries, may be {@code null} for no entries
   */
  public StringMapDataCommand(String name, Map<String, String> data) {
    super(STRING_MAP, name, false);
    if (data == null) {
      this.data = Collections.emptyMap();
    } else {
      this.data = new HashMap<String, String>(data);
    }
  }

  /**
   * Returns the stored map.
   *
   * @return the map, never {@code null}
   */
  public Map<String, String> getData() {
    return data;
  }

  /** {@inheritDoc} */
  @Override
  public void print(PrintWriter out) {
    if (name != null && !name.isEmpty()) {
      out.println(name);
    }
    for (Map.Entry<String, String> entry : data.entrySet()) {
      out.print(entry.getKey());
      out.print(" = ");
      out.println(entry.getValue());
    }
  }

  /** {@inheritDoc} */
  @Override
  protected void write(ObjectOutput out) throws IOException {
    out.writeUTF(name != null ? name : "");
    out.writeInt(data.size());
    for (Map.Entry<String, String> entry : data.entrySet()) {
      out.writeUTF(entry.getKey());
      out.writeUTF(entry.getValue());
    }
  }

  /** {@inheritDoc} */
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

- Keys and values are passed to `writeUTF` as they are, so a `null` key or value makes `writeUTF` throw. The specification does not say what to do with `null` entries, so I did not substitute anything.
- `print` uses `PrintWriter.print` and `println`. A `null` value is therefore printed as `null`.
- The `data` field is not final, because `read` replaces it with a new `HashMap`.
