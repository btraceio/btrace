# RenameCommand

## Role

A command whose only payload is one value: the name the agent gave the loaded script (its class name in the target JVM), which the agent sends to the client.

## Declaration

`public class RenameCommand extends Command` (not final).

| Member | Behaviour |
|---|---|
| `public RenameCommand(String newName)` | type `Command.RENAME`, urgent; stores the value |
| `protected RenameCommand()` | same as `RenameCommand(null)`; used when a command of this type is read from a stream |
| `public String getNewName()` | returns the value |
| `protected void write(java.io.ObjectOutput out) throws java.io.IOException` | writes the value with `out.writeUTF` |
| `protected void read(java.io.ObjectInput in) throws IOException` (exceptions given by simple name, from `java.io` and `java.lang`) | reads it with `in.readUTF` and stores it |

## Wire layout

The payload is exactly the bytes `out.writeUTF(value)` produces; nothing before or after it.

A `null` value cannot be written in this layout; `write` may fail with a `NullPointerException`
in that case (the client never sends `null`).

## Acceptance

`CommCommandsCharacterizationTest` (`renameCommand`, `classShapes`, `apiSurface`).
