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
