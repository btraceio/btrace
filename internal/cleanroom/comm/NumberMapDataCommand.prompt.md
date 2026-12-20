Write the Java source file for the type `io.btrace.core.comm.NumberMapDataCommand` described by the specification below.

# NumberMapDataCommand

## Role

Output data consisting of a map from string keys to numbers, optionally named (for example a
histogram or a set of counters).

## Declaration

`public class NumberMapDataCommand extends DataCommand` (not final). Type
`Command.NUMBER_MAP`, not urgent.

| Member | Behaviour |
|---|---|
| `public NumberMapDataCommand()` | same as `NumberMapDataCommand(null, null)` |
| `public NumberMapDataCommand(String name, java.util.Map<String, ? extends Number> data)` | stores the name; stores a new `java.util.HashMap` copy of `data`, or `null` when `data` is `null` |
| `public java.util.Map<String, ? extends Number> getData()` | the stored map itself (no copy; `null` possible) |
| `public void print(java.io.PrintWriter out)` | see below |
| `protected void write(java.io.ObjectOutput out) throws java.io.IOException` | see below |
| `protected void read(java.io.ObjectInput in) throws java.io.IOException, ClassNotFoundException` | see below |

## Wire layout

1. The name with `writeUTF`; `null` is written as the empty string.
2. The number of entries with `writeInt` (0 when the map is `null`).
3. For each entry, in the map's iteration order: the key with `writeUTF`, then the value with
   `TypedEncoding.writeNumber`.

Reading: the name (kept as read), the count, then the entries into a new `HashMap`, which becomes
the data. A count below 0 or above `TypedEncoding.MAX_MAP_SIZE` makes `read` throw
`java.io.IOException` with the message `Invalid map size: ` followed by the count, before any entry
is read.

## Printing

If the name is neither `null` nor empty, the name on a line of its own (`println`). Then, unless the
map is `null`, one line per entry in iteration order: the key, `" = "`, the value.

## Acceptance

`CommCommandsCharacterizationTest.numberMapDataCommand`, `numberMapReadLimits`, `classShapes`,
`apiSurface`.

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
