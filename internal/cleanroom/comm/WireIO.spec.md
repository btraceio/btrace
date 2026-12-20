# WireIO

## Role

Reads and writes commands in protocol version 1, where a command on the stream is its type byte
followed by its payload.

## Declaration

`@Deprecated public class WireIO` with a private constructor (no instances). The class Javadoc
has a `@deprecated` tag. Facts for it: protocol version 1 was deprecated in BTrace 3.1.0 and a
later release drops it; new code uses version 2, the binary protocol
(`{@link BinaryWireProtocol}`).

| Member | Behaviour |
|---|---|
| `public static final int VERSION` | `1` |
| `public static Command read(java.io.ObjectInput in) throws java.io.IOException` | see below |
| `public static void write(java.io.ObjectOutput out, Command cmd) throws java.io.IOException` | see below |

## read

1. Read one byte, the type.
2. Create an empty command for it with the class's no-argument constructor:

   | Type | Class | Type | Class |
   |---|---|---|---|
   | `ERROR` | `ErrorCommand` | `GRID_DATA` | `GridDataCommand` |
   | `EVENT` | `EventCommand` | `RETRANSFORMATION_START` | `RetransformationStartNotification` |
   | `EXIT` | `ExitCommand` | `RETRANSFORM_CLASS` | `RetransformClassNotification` |
   | `INSTRUMENT` | `InstrumentCommand` | `SET_PARAMS` | `SetSettingsCommand` |
   | `MESSAGE` | `MessageCommand` | `LIST_PROBES` | `ListProbesCommand` |
   | `RENAME` | `RenameCommand` | `DISCONNECT` | `DisconnectCommand` |
   | `STATUS` | `StatusCommand` | `RECONNECT` | `ReconnectCommand` |
   | `NUMBER_MAP` | `NumberMapDataCommand` | `LIST_FAILED_EXTENSIONS` | `ListFailedExtensionsCommand` |
   | `STRING_MAP` | `StringMapDataCommand` | | |
   | `NUMBER` | `NumberDataCommand` | | |

   Any other value, `HEARTBEAT` included, makes `read` throw `java.io.IOException` with the
   message `invalid command: ` followed by the type's decimal value. It must be an
   `IOException`, so that callers close the connection as for any other stream error.
3. Let the command read its payload (`cmd.read(in)`). A `ClassNotFoundException` from it is
   rethrown as an `IOException` with that exception as the cause.
4. Return the command.

## write

1. If `cmd` has the type `HEARTBEAT`, throw `java.io.IOException` with the message
   `HEARTBEAT is only supported by the v2 protocol`, before anything is written, so the stream
   stays usable.
2. Otherwise, holding the monitor of `out` (so that commands written by several threads do not
   interleave): write the type with `writeByte`, let the command write its payload
   (`cmd.write(out)`), and, if the command is urgent, flush `out`.

## Acceptance

`CommCommandsCharacterizationTest`: `wireIoVersionAndErrors`, `wireIoReadsEveryV1Type`,
`wireIoFlushesOnlyUrgentCommands`, `classShapes`, `apiSurface`, `checkedExceptionsOfReadAndWrite`;
and the `comm` package tests (`CommandTableParityTest`, `WireProtocolTest` and others).
