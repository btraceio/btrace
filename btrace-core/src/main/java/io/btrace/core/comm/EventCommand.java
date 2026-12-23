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
 * A command carrying the name of a script event that the client asks the agent to deliver to the
 * script's event handlers. An unnamed event is sent as an empty string.
 */
public class EventCommand extends Command {
  private String event;

  /**
   * Creates an urgent event command for the given event name.
   *
   * @param event the event name; an empty string denotes an unnamed event
   */
  public EventCommand(String event) {
    super(EVENT, true);
    this.event = event;
  }

  /** Creates an event command with no value; used when the command is read from a stream. */
  protected EventCommand() {
    this(null);
  }

  /**
   * Returns the event name carried by this command.
   *
   * @return the event name, an empty string for an unnamed event
   */
  public String getEvent() {
    return event;
  }

  /**
   * Writes the event name as modified UTF-8.
   *
   * @param out the output to write to
   * @throws IOException if writing fails
   */
  @Override
  protected void write(ObjectOutput out) throws IOException {
    out.writeUTF(event);
  }

  /**
   * Reads the event name as modified UTF-8 and stores it.
   *
   * @param in the input to read from
   * @throws ClassNotFoundException never thrown by this implementation
   * @throws IOException if reading fails
   */
  @Override
  protected void read(ObjectInput in) throws ClassNotFoundException, IOException {
    event = in.readUTF();
  }
}
