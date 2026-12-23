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
 * Reads and writes commands in protocol version 1, where a command on the stream is its type byte
 * followed by its payload.
 *
 * @deprecated Protocol version 1 was deprecated in BTrace 3.1.0 and a later release drops it. New
 *     code should use protocol version 2, the binary protocol ({@link BinaryWireProtocol}).
 */
@Deprecated
public class WireIO {
  /** The protocol version handled by this class. */
  public static final int VERSION = 1;

  private WireIO() {}

  /**
   * Reads one command, its type byte followed by its payload, from the given stream.
   *
   * @param in the stream to read from
   * @return the command read
   * @throws IOException if the stream fails, the type is unknown or the payload cannot be read
   */
  public static Command read(ObjectInput in) throws IOException {
    int type = in.readByte();
    Command cmd = newCommand(type);
    try {
      cmd.read(in);
    } catch (ClassNotFoundException e) {
      throw new IOException(e);
    }
    return cmd;
  }

  /**
   * Writes one command, its type byte followed by its payload, to the given stream. Urgent commands
   * are flushed after writing.
   *
   * @param out the stream to write to
   * @param cmd the command to write
   * @throws IOException if the stream fails or the command is not supported by protocol version 1
   */
  public static void write(ObjectOutput out, Command cmd) throws IOException {
    if (cmd.getType() == Command.HEARTBEAT) {
      throw new IOException("HEARTBEAT is only supported by the v2 protocol");
    }
    synchronized (out) {
      out.writeByte(cmd.getType());
      cmd.write(out);
      if (cmd.isUrgent()) {
        out.flush();
      }
    }
  }

  private static Command newCommand(int type) throws IOException {
    switch (type) {
      case Command.ERROR:
        return new ErrorCommand();
      case Command.EVENT:
        return new EventCommand();
      case Command.EXIT:
        return new ExitCommand();
      case Command.INSTRUMENT:
        return new InstrumentCommand();
      case Command.MESSAGE:
        return new MessageCommand();
      case Command.RENAME:
        return new RenameCommand();
      case Command.STATUS:
        return new StatusCommand();
      case Command.NUMBER_MAP:
        return new NumberMapDataCommand();
      case Command.STRING_MAP:
        return new StringMapDataCommand();
      case Command.NUMBER:
        return new NumberDataCommand();
      case Command.GRID_DATA:
        return new GridDataCommand();
      case Command.RETRANSFORMATION_START:
        return new RetransformationStartNotification();
      case Command.RETRANSFORM_CLASS:
        return new RetransformClassNotification();
      case Command.SET_PARAMS:
        return new SetSettingsCommand();
      case Command.LIST_PROBES:
        return new ListProbesCommand();
      case Command.DISCONNECT:
        return new DisconnectCommand();
      case Command.RECONNECT:
        return new ReconnectCommand();
      case Command.LIST_FAILED_EXTENSIONS:
        return new ListFailedExtensionsCommand();
      default:
        throw new IOException("invalid command: " + type);
    }
  }
}
