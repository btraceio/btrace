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
