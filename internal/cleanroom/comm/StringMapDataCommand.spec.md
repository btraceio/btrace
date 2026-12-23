# StringMapDataCommand

## Role

Output data consisting of a map from strings to strings, optionally named (for example system
properties).

## Declaration

`public class StringMapDataCommand extends DataCommand` (not final). Type
`Command.STRING_MAP`, not urgent.

| Member | Behaviour |
|---|---|
| `public StringMapDataCommand()` | same as `StringMapDataCommand(null, null)` |
| `public StringMapDataCommand(String name, java.util.Map<String, String> data)` | stores the name; stores a new `java.util.HashMap` copy of `data`, or an empty immutable map (`java.util.Collections.emptyMap()`) when `data` is `null`. The data is never `null`. |
| `public java.util.Map<String, String> getData()` | the stored map itself (no copy) |
| `public void print(java.io.PrintWriter out)` | see below |
| `protected void write(java.io.ObjectOutput out) throws java.io.IOException` | see below |
| `protected void read(java.io.ObjectInput in) throws java.io.IOException, ClassNotFoundException` | see below |

## Wire layout

1. The name with `writeUTF`; `null` is written as the empty string.
2. The number of entries with `writeInt`.
3. For each entry, in the map's iteration order: the key, then the value, each with `writeUTF`.

Reading: the name (kept as read), then a new `HashMap` becomes the data, then the count, then that
many key/value pairs. There is no upper limit; a negative count reads no entries.

## Printing

If the name is neither `null` nor empty, the name on a line of its own. Then one line per entry in
iteration order: the key, `" = "`, the value.

## Acceptance

`CommCommandsCharacterizationTest.stringMapDataCommand`, `classShapes`, `apiSurface`.
