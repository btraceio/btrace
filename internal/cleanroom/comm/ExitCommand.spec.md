# ExitCommand

## Role

A command whose only payload is one value, an exit code. The client sends it to stop the script; the agent and the client also use it to report that a script has ended.

## Declaration

`public class ExitCommand extends Command` (not final).

| Member | Behaviour |
|---|---|
| `public ExitCommand(int exitCode)` | type `Command.EXIT`, urgent; stores the value |
| `protected ExitCommand()` | same as `ExitCommand(0)`; used when a command of this type is read from a stream |
| `public int getExitCode()` | returns the value |
| `protected void write(java.io.ObjectOutput out) throws java.io.IOException` | writes the value with `out.writeInt` |
| `protected void read(java.io.ObjectInput in) throws IOException` (exceptions given by simple name, from `java.io` and `java.lang`) | reads it with `in.readInt` and stores it |

## Wire layout

The payload is exactly the bytes `out.writeInt(value)` produces; nothing before or after it.

## Acceptance

`CommCommandsCharacterizationTest` (`exitCommand`, `classShapes`, `apiSurface`).
