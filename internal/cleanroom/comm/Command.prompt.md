Write the Java source file for the type `io.btrace.core.comm.Command` described by the specification below.

# Command

## Role

The base class of every message exchanged between the BTrace client and agent. A command has a
one-byte type code and an "urgent" flag; subclasses add their payload and write and read it
themselves.

## Declaration

`public abstract class Command implements java.io.Serializable,
io.btrace.core.extensions.ClientMessage` (in that order). No `serialVersionUID` is needed.

Public constants, all `public static final byte`, with these values:

| Name | Value | Name | Value |
|---|---|---|---|
| `ERROR` | 0 | `GRID_DATA` | 10 |
| `EVENT` | 1 | `RETRANSFORMATION_START` | 11 |
| `EXIT` | 2 | `RETRANSFORM_CLASS` | 12 |
| `INSTRUMENT` | 3 | `SET_PARAMS` | 13 |
| `MESSAGE` | 4 | `LIST_PROBES` | 14 |
| `RENAME` | 5 | `DISCONNECT` | 15 |
| `STATUS` | 6 | `RECONNECT` | 16 |
| `NUMBER_MAP` | 7 | `LIST_FAILED_EXTENSIONS` | 17 |
| `STRING_MAP` | 8 | `HEARTBEAT` | 18 |
| `NUMBER` | 9 | | |

`FIRST_COMMAND` (also `public static final byte`) equals `ERROR`, and `LAST_COMMAND` equals
`HEARTBEAT`. `HEARTBEAT` is sent while a connection has nothing else to carry, to show that the
peer is still there. Only protocol version 2 knows it: in version 1 an unknown type code breaks
the stream. Say so in its Javadoc.

`public static final Command NULL`: a placeholder command meaning "no command". Its type is `-1`,
it is urgent, and writing or reading it does nothing (no bytes). Callers compare against it by
identity.

Other members:

| Member | Behaviour |
|---|---|
| `protected byte type` | the type code (a field, readable and writable by subclasses) |
| `protected Command(byte type)` | same as `Command(type, true)` |
| `protected Command(byte type, boolean urgent)` | throws `IllegalArgumentException` when `type` is outside `FIRST_COMMAND`..`LAST_COMMAND`; otherwise stores both values |
| `protected abstract void write(java.io.ObjectOutput out) throws java.io.IOException` | writes the payload (not the type) |
| `protected abstract void read(java.io.ObjectInput in) throws java.io.IOException, ClassNotFoundException` | reads the payload written by `write` |
| `public final byte getType()` | the type code |
| `public final boolean isUrgent()` | whether a sender should flush the stream right after this command |
| `final void setUrgent()` (package-private) | sets the urgent flag to `true` |

`NULL` cannot pass through the range check of the protected constructors, so the class needs a
private way to build it.

## Acceptance

`CommCommandsCharacterizationTest` in `btrace-core` (`commandTypeConstants`,
`commandConstructionAndUrgency`, `nullCommand`, `classShapes`, `apiSurface`,
`checkedExceptionsOfReadAndWrite`), and every test of the `comm` package.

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
