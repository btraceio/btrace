Write the Java source file for the type `io.btrace.core.comm.EventCommand` described by the specification below.

# EventCommand

## Role

A command whose only payload is one value: the name of a script event the client asks the agent to deliver to the script's event handlers. The client sends an empty string for an unnamed event.

## Declaration

`public class EventCommand extends Command` (not final).

| Member | Behaviour |
|---|---|
| `public EventCommand(String event)` | type `Command.EVENT`, urgent; stores the value |
| `protected EventCommand()` | same as `EventCommand(null)`; used when a command of this type is read from a stream |
| `public String getEvent()` | returns the value |
| `protected void write(java.io.ObjectOutput out) throws java.io.IOException` | writes the value with `out.writeUTF` |
| `protected void read(java.io.ObjectInput in) throws ClassNotFoundException, IOException` (exceptions given by simple name, from `java.io` and `java.lang`) | reads it with `in.readUTF` and stores it |

## Wire layout

The payload is exactly the bytes `out.writeUTF(value)` produces; nothing before or after it.

A `null` value cannot be written in this layout; `write` may fail with a `NullPointerException`
in that case (the client never sends `null`).

## Acceptance

`CommCommandsCharacterizationTest` (`eventCommand`, `classShapes`, `apiSurface`).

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
