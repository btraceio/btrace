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

/**
 * Command sent by the agent to the client carrying the name the agent gave the loaded script, that
 * is, the script's class name in the target JVM.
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
