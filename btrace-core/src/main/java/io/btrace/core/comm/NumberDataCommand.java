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
