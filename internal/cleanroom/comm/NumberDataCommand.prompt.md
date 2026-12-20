Write the Java source file for the type `io.btrace.core.comm.NumberDataCommand` described by the specification below.

# NumberDataCommand

## Role

Output data consisting of one number, optionally named.

## Declaration

`public class NumberDataCommand extends DataCommand` (not final). Type `Command.NUMBER`, not
urgent.

| Member | Behaviour |
|---|---|
| `public NumberDataCommand()` | same as `NumberDataCommand(null, 0)` (the `Integer` zero) |
| `public NumberDataCommand(String name, Number value)` | stores both; `value` may be `null` |
| `public Number getValue()` | the value |
| `public void print(java.io.PrintWriter out)` | see below |
| `protected void write(java.io.ObjectOutput out) throws java.io.IOException` | see below |
| `protected void read(java.io.ObjectInput in) throws java.io.IOException, ClassNotFoundException` | see below |

## Wire layout

1. The name with `writeUTF`; a `null` name is written as the empty string.
2. The value with `TypedEncoding.writeNumber`.

Reading reverses this. The name read is kept as read (an empty string stays empty, it does not
become `null`).

## Printing

If the name is neither `null` nor empty: the name, then `" = "`, then the value and a line
separator (`println`). Otherwise only the value and a line separator. A `null` value prints as
`null`.

## Acceptance

`CommCommandsCharacterizationTest.numberDataCommand`, `classShapes`, `apiSurface`.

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
  - The two base classes of this batch, as other implementers write them (use only these
    members):
    - `public abstract class Command`: the `public static final byte` type constants named in
      the specifications (`NUMBER`, `NUMBER_MAP`, `STRING_MAP`, `GRID_DATA`, `EVENT`, `EXIT`,
      `RENAME`, `HEARTBEAT` and others); `protected Command(byte type)` (urgent) and
      `protected Command(byte type, boolean urgent)`; `protected abstract void
      write(ObjectOutput out) throws IOException`; `protected abstract void read(ObjectInput in)
      throws IOException, ClassNotFoundException`; `public final byte getType()`;
      `public final boolean isUrgent()`.
    - `public abstract class DataCommand extends Command implements PrintableCommand`:
      `protected String name` (may be `null`); the only constructor is
      `public DataCommand(byte type, String name, boolean urgent)`; `public String getName()`.
- `java.io.ObjectOutput` / `ObjectInput` are used only as data streams (`writeByte`, `writeInt`,
  `writeUTF`, `readUTF` and so on, plus `flush`); commands are never written with `writeObject`.
