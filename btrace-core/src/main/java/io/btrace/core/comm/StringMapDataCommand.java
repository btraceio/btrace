/*
 * Copyright (c) 2026, Jaroslav Bachorik <j.bachorik@btrace.io>.
 * All rights reserved.
 *
 * Licensed under the Apache License, Version 2.0 (the "License");
 * you may not use this file except in compliance with the License.
 * You may obtain a copy of the License at
 *
 *     https://www.apache.org/licenses/LICENSE-2.0
 *
 * Unless required by applicable law or agreed to in writing, software
 * distributed under the License is distributed on an "AS IS" BASIS,
 * WITHOUT WARRANTIES OR CONDITIONS OF ANY KIND, either express or implied.
 * See the License for the specific language governing permissions and
 * limitations under the License.
 */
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
