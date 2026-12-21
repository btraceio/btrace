# GridDataCommand

## Role

Output data in table form, optionally named and with optional column names: each row is an
`Object[]` whose cells are strings, numbers or other simple values. The client prints it as
aligned text.

## Declaration

`public class GridDataCommand extends DataCommand` (not final). Type `Command.GRID_DATA`, not
urgent. State: the name (inherited), a list of column names, the list of rows, and an optional
format string.

Constructors (all public):

| Constructor | Equivalent to |
|---|---|
| `GridDataCommand()` | `GridDataCommand(null, null, null, null)`; used when reading from a stream |
| `GridDataCommand(String name, java.util.List<Object[]> data)` | `(name, null, data, null)` |
| `GridDataCommand(String name, java.util.List<Object[]> data, String format)` | `(name, null, data, format)` |
| `GridDataCommand(String name, java.util.List<String> columnNames, java.util.List<Object[]> data)` | `(name, columnNames, data, null)` |
| `GridDataCommand(String name, java.util.List<String> columnNames, java.util.List<Object[]> data, String format)` | stores the name; stores a new `java.util.ArrayList` copy of `columnNames`, or `null`; stores `data` itself (not copied); stores `format` |

Other members:

| Member | Behaviour |
|---|---|
| `public java.util.List<Object[]> getData()` | the stored row list itself |
| `public java.util.List<String> getColumnNames()` | a new `ArrayList` copy on every call, or `null` |
| `public void print(java.io.PrintWriter out)` | see "Printing" |
| `protected void write(java.io.ObjectOutput out) throws java.io.IOException` | see "Wire layout" |
| `protected void read(java.io.ObjectInput in) throws java.io.IOException, ClassNotFoundException` | see "Wire layout" |

## Wire layout

In this order:

1. Name with `writeUTF` (`null` as the empty string).
2. Format with `writeUTF` (`null` as the empty string).
3. Column names: their count with `writeInt` (0 when the list is `null`), then each name with
   `writeUTF` (a `null` name as the empty string).
4. Rows: their count with `writeInt` (0 when the list is `null`), then for each row its cell count
   with `writeInt` followed by each cell with `TypedEncoding.writeCell`. Rows are not `null` when
   written.

Reading reverses this:

- The name is kept as read. An empty format becomes `null`.
- The column names become a new `ArrayList`, each empty name becoming `null`. With a count of 0
  this is an empty list, not `null`. A negative column count makes `read` throw
  `java.io.IOException` with the message `Invalid column count: ` followed by the count.
- A row count below 0 or above `TypedEncoding.MAX_ROWS` makes `read` throw `java.io.IOException`
  with the message `Invalid row count: ` followed by the count. Likewise a cell count below 0 or
  above `TypedEncoding.MAX_CELLS`: `Invalid cell count: ` followed by the count.
- The rows become a new `ArrayList` of `Object[]`, cells read with `TypedEncoding.readCell`.

## Printing

When the row list is `null`, nothing is printed. Otherwise:

1. If the name is neither `null` nor empty, the name on a line of its own.
2. Column widths: for each column index, the greatest `toString()` length among the non-null
   cells at that index across all non-null rows, using the cells as stored (before step 3). A
   column whose greatest length is 0, or that has no non-null cell, has no width.
3. For each non-null row (`null` rows are skipped), in order, work on a copy of the row:
   - a `null` cell becomes the string `<null>`;
   - a `String` cell that contains a line feed (`\n`) becomes: a line feed, then for each piece
     of `value.split("\n")` a tab, the piece and a line feed.
4. The format for the row is the stored format if it is neither `null` nor empty. Otherwise it is
   built cell by cell: for each cell of the copy, two spaces followed by that cell's pattern,
   chosen by the cell's exact class:
   - `Integer`, `Short`, `Byte`, `Long`, `java.math.BigInteger`: `%15d`;
   - `Double`, `Float`, `java.math.BigDecimal`: `%15f`;
   - `String`: `%-50s`;
   - any other class: `%-15s`, used as is.
   For the first three groups, when the column has a width (step 2), the number in the pattern is
   replaced by that width (so `%15d` becomes `%7d` for width 7).
5. The line printed (`println`) is `String.format(format, copyOfRow)`.

After the last row, and also when the row list is `null`, the writer is flushed.

Example: a row `{"alpha", 1}` followed by `{"b", 12345}` with no stored format gives the patterns
`  %-5s  %5d` for both rows.

## Names

- Constant: `NULL_TEXT`, the string `<null>`.
- Fields: `titles` (the column names), `table` (the rows), `fixedFormat` (the format string).
- Private methods: `widestPerColumn()`, the column widths of step 2 of "Printing" (an `Integer[]`
  with `null` for a column without width); `displayValue(Object cell)`, step 3 for one cell;
  `defaultPattern(Object cell, Integer width)`, the pattern of step 4 for one cell.
- In `read`: the counts read are `titleTotal`, `rowTotal` and, per row, `cellTotal`; the row
  being filled is `cells`. Loop indexes are `r` (rows), `c` (cells) and `t` (titles).
- In `print`: the copy of a row is `shown`, the format for it `lineFormat`, and the widths
  `widths`.

## Acceptance

`CommCommandsCharacterizationTest`: `gridDataCommandConstructionAndWire`, `gridReadLimits`,
`gridPrintDefaultFormat`, `gridPrintWidthStaysDefaultForEmptyColumn`,
`gridPrintExplicitFormatAndMultiline`, `gridPrintNullDataPrintsNothing`,
`gridPrintMultilineDefaultFormat`, `classShapes`, `apiSurface`.
