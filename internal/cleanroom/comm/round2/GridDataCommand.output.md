```java
package io.btrace.core.comm;

import java.io.IOException;
import java.io.ObjectInput;
import java.io.ObjectOutput;
import java.io.PrintWriter;
import java.math.BigDecimal;
import java.math.BigInteger;
import java.util.ArrayList;
import java.util.List;

/**
 * Output data in table form, optionally named and with optional column names. Each row is an
 * {@code Object[]} whose cells are strings, numbers or other simple values. The client prints it
 * as aligned text.
 */
public class GridDataCommand extends DataCommand {
  private static final String NULL_CELL = "<null>";

  private List<String> columnNames;
  private List<Object[]> data;
  private String format;

  /** Creates an empty command; used when reading from a stream. */
  public GridDataCommand() {
    this(null, null, null, null);
  }

  /**
   * Creates a grid command without column names and without a format.
   *
   * @param name the name, may be {@code null}
   * @param data the rows, stored as is
   */
  public GridDataCommand(String name, List<Object[]> data) {
    this(name, null, data, null);
  }

  /**
   * Creates a grid command without column names.
   *
   * @param name the name, may be {@code null}
   * @param data the rows, stored as is
   * @param format the format string, may be {@code null}
   */
  public GridDataCommand(String name, List<Object[]> data, String format) {
    this(name, null, data, format);
  }

  /**
   * Creates a grid command without a format.
   *
   * @param name the name, may be {@code null}
   * @param columnNames the column names, copied, may be {@code null}
   * @param data the rows, stored as is
   */
  public GridDataCommand(String name, List<String> columnNames, List<Object[]> data) {
    this(name, columnNames, data, null);
  }

  /**
   * Creates a grid command.
   *
   * @param name the name, may be {@code null}
   * @param columnNames the column names, copied, may be {@code null}
   * @param data the rows, stored as is
   * @param format the format string, may be {@code null}
   */
  public GridDataCommand(
      String name, List<String> columnNames, List<Object[]> data, String format) {
    super(GRID_DATA, name, false);
    this.columnNames = columnNames != null ? new ArrayList<String>(columnNames) : null;
    this.data = data;
    this.format = format;
  }

  /**
   * Returns the stored row list.
   *
   * @return the rows, may be {@code null}
   */
  public List<Object[]> getData() {
    return data;
  }

  /**
   * Returns a copy of the column names.
   *
   * @return a new list of column names, or {@code null}
   */
  public List<String> getColumnNames() {
    return columnNames != null ? new ArrayList<String>(columnNames) : null;
  }

  /**
   * Prints the table as aligned text.
   *
   * @param out the writer to print to
   */
  @Override
  public void print(PrintWriter out) {
    if (data != null) {
      if (name != null && !name.isEmpty()) {
        out.println(name);
      }
      Integer[] widths = computeWidths();
      for (Object[] row : data) {
        if (row == null) {
          continue;
        }
        Object[] copy = new Object[row.length];
        for (int i = 0; i < row.length; i++) {
          copy[i] = convertCell(row[i]);
        }
        String rowFormat;
        if (format != null && !format.isEmpty()) {
          rowFormat = format;
        } else {
          StringBuilder sb = new StringBuilder();
          for (int i = 0; i < copy.length; i++) {
            Integer width = i < widths.length ? widths[i] : null;
            sb.append("  ").append(patternFor(copy[i], width));
          }
          rowFormat = sb.toString();
        }
        out.println(String.format(rowFormat, copy));
      }
    }
    out.flush();
  }

  private Integer[] computeWidths() {
    int columns = 0;
    for (Object[] row : data) {
      if (row != null && row.length > columns) {
        columns = row.length;
      }
    }
    Integer[] widths = new Integer[columns];
    for (Object[] row : data) {
      if (row == null) {
        continue;
      }
      for (int i = 0; i < row.length; i++) {
        Object cell = row[i];
        if (cell == null) {
          continue;
        }
        int len = cell.toString().length();
        if (widths[i] == null || len > widths[i]) {
          widths[i] = len;
        }
      }
    }
    for (int i = 0; i < widths.length; i++) {
      if (widths[i] != null && widths[i] == 0) {
        widths[i] = null;
      }
    }
    return widths;
  }

  private static Object convertCell(Object cell) {
    if (cell == null) {
      return NULL_CELL;
    }
    if (cell instanceof String) {
      String value = (String) cell;
      if (value.indexOf('\n') >= 0) {
        StringBuilder sb = new StringBuilder("\n");
        for (String piece : value.split("\n")) {
          sb.append('\t').append(piece).append('\n');
        }
        return sb.toString();
      }
    }
    return cell;
  }

  private static String patternFor(Object cell, Integer width) {
    Class<?> c = cell.getClass();
    if (c == Integer.class
        || c == Short.class
        || c == Byte.class
        || c == Long.class
        || c == BigInteger.class) {
      return "%" + (width != null ? width.intValue() : 15) + "d";
    }
    if (c == Double.class || c == Float.class || c == BigDecimal.class) {
      return "%" + (width != null ? width.intValue() : 15) + "f";
    }
    if (c == String.class) {
      return "%-" + (width != null ? width.intValue() : 50) + "s";
    }
    return "%-15s";
  }

  /**
   * Writes the name, format, column names and rows to the stream.
   *
   * @param out the output stream
   * @throws IOException if writing fails
   */
  @Override
  protected void write(ObjectOutput out) throws IOException {
    out.writeUTF(name != null ? name : "");
    out.writeUTF(format != null ? format : "");
    if (columnNames == null) {
      out.writeInt(0);
    } else {
      out.writeInt(columnNames.size());
      for (String col : columnNames) {
        out.writeUTF(col != null ? col : "");
      }
    }
    if (data == null) {
      out.writeInt(0);
    } else {
      out.writeInt(data.size());
      for (Object[] row : data) {
        out.writeInt(row.length);
        for (Object cell : row) {
          TypedEncoding.writeCell(out, cell);
        }
      }
    }
  }

  /**
   * Reads the name, format, column names and rows from the stream.
   *
   * @param in the input stream
   * @throws IOException if reading fails or a count is out of range
   * @throws ClassNotFoundException never thrown by this implementation
   */
  @Override
  protected void read(ObjectInput in) throws IOException, ClassNotFoundException {
    name = in.readUTF();
    String f = in.readUTF();
    format = f.isEmpty() ? null : f;

    int columnCount = in.readInt();
    if (columnCount < 0) {
      throw new IOException("Invalid column count: " + columnCount);
    }
    List<String> cols = new ArrayList<String>();
    for (int i = 0; i < columnCount; i++) {
      String col = in.readUTF();
      cols.add(col.isEmpty() ? null : col);
    }
    columnNames = cols;

    int rowCount = in.readInt();
    if (rowCount < 0 || rowCount > TypedEncoding.MAX_ROWS) {
      throw new IOException("Invalid row count: " + rowCount);
    }
    List<Object[]> rows = new ArrayList<Object[]>();
    for (int r = 0; r < rowCount; r++) {
      int cellCount = in.readInt();
      if (cellCount < 0 || cellCount > TypedEncoding.MAX_CELLS) {
        throw new IOException("Invalid cell count: " + cellCount);
      }
      Object[] row = new Object[cellCount];
      for (int c = 0; c < cellCount; c++) {
        row[c] = TypedEncoding.readCell(in);
      }
      rows.add(row);
    }
    data = rows;
  }
}
```

- **Explicit format and widths:** When a format is stored, the column widths are still worked out but never used.
- **Default patterns:** The `String` pattern `%-50s` takes the column width too (`%-5s` for width 5). The specification lists only the numeric groups for this, but its example (`  %-5s  %5d`) needs it.
- **Converted cells:** A `null` cell becomes `<null>`, and a multiline string becomes the reformatted text. Both are then `String` cells for choosing a pattern. The width they get comes from the original cells, as computed in step 2.
- **Uneven rows:** The width table is sized to the longest non-null row. Cells beyond a column's known widths get the default numbers in their patterns.
- **Row capacity:** The row list is not pre-sized when reading. This avoids allocating a large list from an untrusted count.
