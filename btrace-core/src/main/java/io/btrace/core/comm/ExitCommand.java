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
 * A command carrying a single exit code. The client sends it to stop the script; the agent and the
 * client also use it to report that a script has ended.
 */
public class ExitCommand extends Command {
  private int exitCode;

  /**
   * Creates an urgent exit command with the given exit code.
   *
   * @param exitCode the exit code
   */
  public ExitCommand(int exitCode) {
    super(EXIT, true);
    this.exitCode = exitCode;
  }

  /** Creates an exit command with exit code 0; used when the command is read from a stream. */
  protected ExitCommand() {
    this(0);
  }

  /**
   * Returns the exit code.
   *
   * @return the exit code
   */
  public int getExitCode() {
    return exitCode;
  }

  /**
   * Writes the exit code as a single {@code int}.
   *
   * @param out the output to write to
   * @throws IOException if writing fails
   */
  @Override
  protected void write(ObjectOutput out) throws IOException {
    out.writeInt(exitCode);
  }

  /**
   * Reads the exit code as a single {@code int} and stores it.
   *
   * @param in the input to read from
   * @throws IOException if reading fails
   */
  @Override
  protected void read(ObjectInput in) throws IOException {
    exitCode = in.readInt();
  }
}
