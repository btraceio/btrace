# DataCommand

## Role

Base class for commands that carry output data from a script to the client (numbers, maps,
tables, messages). Each has an optional name, used as a heading when it is printed.

## Declaration

`public abstract class DataCommand extends Command implements PrintableCommand`.

| Member | Behaviour |
|---|---|
| `protected String name` | the name; may be `null` |
| `public DataCommand(byte type, String name, boolean urgent)` | passes `type` and `urgent` to `Command`, stores `name` |
| `public String getName()` | returns `name` |

`print` stays abstract (inherited from `PrintableCommand`).

## Acceptance

`CommCommandsCharacterizationTest.dataCommandName`, `classShapes`, `apiSurface`.
