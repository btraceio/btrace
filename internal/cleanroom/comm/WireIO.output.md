```java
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
   * Writes one command, its type byte followed by its payload, to the given stream. Urgent
   * commands are flushed after writing.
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
```

- The spec does not list the members of `Command`. I assumed it has:
  - compile-time `byte` type constants (`Command.ERROR`, `Command.HEARTBEAT` and so on);
  - `getType()` and `isUrgent()`;
  - `read(ObjectInput)`, which declares `ClassNotFoundException`, and `write(ObjectOutput)`.
- The type byte is widened to a signed `int` before the switch. So the `invalid command: ` message shows the byte's signed decimal value.
- `HEARTBEAT` gets no case of its own. It falls into the `default` branch and is rejected like any other unknown type.
- The mapping from type to command class is a private helper method. The spec allows private members.
