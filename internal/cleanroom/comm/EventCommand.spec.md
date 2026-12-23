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
