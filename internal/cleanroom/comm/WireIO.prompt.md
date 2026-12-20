Write the Java source file for the type `io.btrace.core.comm.WireIO` described by the specification below.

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

## Environment (common to batch 3)

- Language level: Java 8. No `var`, no switch expressions, no records, no text blocks.
- Package: `io.btrace.core.comm`. Write no license header and no `@author` tag; the build adds
  the header. Formatting is applied by google-java-format afterwards.
- These classes are the command model that the BTrace client and agent exchange. Other classes in
  the package and in other modules extend `Command` and `DataCommand`, and old clients exchange
  the byte layouts given here, so every public and protected declaration and every byte layout in
  the specifications is exact. Private members are free. Add no public, protected or
  package-private members beyond those listed.
- Each public type and each public or protected member gets a short Javadoc comment. In Javadoc
  code examples, never start a line with `@`.
- Existing types the new code may use. Only the members listed here exist for the purpose of this
  task:
  - `io.btrace.core.extensions.ClientMessage`: a public marker interface with no methods.
  - `interface PrintableCommand` (this package): `void print(java.io.PrintWriter out)`; writes a
    human-readable form of the command.
  - `final class TypedEncoding` (this package), all members `public static`:
    - `void writeNumber(ObjectOutput out, Number n) throws IOException` and
      `Number readNumber(ObjectInput in) throws IOException`: a tagged encoding of any `Number`,
      including `null`.
    - `void writeCell(ObjectOutput out, Object cell) throws IOException` and
      `Object readCell(ObjectInput in) throws IOException`: a tagged encoding of one table cell
      (`null`, strings, numbers, booleans and so on).
    - `int MAX_MAP_SIZE`, `int MAX_ROWS`, `int MAX_CELLS`: limits for data read from a stream.
  - Command classes of this package that `WireIO` creates, each with a no-argument constructor
    accessible from the package: `ErrorCommand`, `InstrumentCommand`, `MessageCommand`,
    `StatusCommand`, `RetransformationStartNotification`, `RetransformClassNotification`,
    `SetSettingsCommand`, `ListProbesCommand`, `DisconnectCommand`, `ReconnectCommand`,
    `ListFailedExtensionsCommand`.
  - `BinaryWireProtocol` (this package): the version 2 protocol; may be linked from Javadoc.
- `java.io.ObjectOutput` / `ObjectInput` are used only as data streams (`writeByte`, `writeInt`,
  `writeUTF`, `readUTF` and so on, plus `flush`); commands are never written with `writeObject`.
