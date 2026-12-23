```java
package io.btrace.core.comm;

import java.io.IOException;
import java.io.ObjectInput;
import java.io.ObjectOutput;
import java.io.PrintWriter;
import java.math.BigDecimal;
import java.math.BigInteger;
import java.util.ArrayList;
import java.util.HashMap;
import java.util.List;
import java.util.Map;

/** Output data in table form, optionally named and with optional column names. */
public class GridDataCommand extends DataCommand {
  private static final String INT_PATTERN = "d";
  private static final String FLOAT_PATTERN = "f";
  private static final String STRING_PATTERN = "s";

  private List<String> columnNames;
  private List<Object[]> data;
  private String format;

  /** Creates an empty command, used when reading from a stream. */
  public GridDataCommand() {
    this(null, null, null, null);
  }

  /**
   * Creates a grid command without column names or format.
   *
   * @param name the name of the grid
   * @param data the rows
   */
  public GridDataCommand(String name, List<Object[]> data) {
    this(name, null, data, null);
  }

  /**
   * Creates a grid command without column names.
   *
   * @param name the name of the grid
   * @param data the rows
   * @param format the format string used for each row
   */
  public GridDataCommand(String name, List<Object[]> data, String format) {
    this(name, null, data, format);
  }

  /**
   * Creates a grid command without a format.
   *
   * @param name the name of the grid
   * @param columnNames the column names
   * @param data the rows
   */
  public GridDataCommand(String name, List<String> columnNames, List<Object[]> data) {
    this(name, columnNames, data, null);
  }

  /**
   * Creates a grid command.
   *
   * @param name the name of the grid
   * @param columnNames the column names, copied
   * @param data the rows, stored as is
   * @param format the format string used for each row
   */
  public GridDataCommand(
      String name, List<String> columnNames, List<Object[]> data, String format) {
    super(GRID_DATA, name);
    this.columnNames = columnNames != null ? new ArrayList<String>(columnNames) : null;
    this.data = data;
    this.format = format;
  }

  /**
   * Returns the rows.
   *
   * @return the stored row list
   */
  public List<Object[]> getData() {
    return data;
  }

  /**
   * Returns the column names.
   *
   * @return a copy of the column names, or {@code null}
   */
  public List<String> getColumnNames() {
    return columnNames != null ? new ArrayList<String>(columnNames) : null;
  }

  /**
   * Prints the grid as aligned text.
   *
   * @param out the writer to print to
   */
  @Override
  public void print(PrintWriter out) {
    if (data != null) {
      if (name != null && !name.isEmpty()) {
        out.println(name);
      }
      Map<Integer, Integer> widths = computeWidths();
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
            sb.append("  ").append(patternFor(copy[i], widths.get(i)));
          }
          rowFormat = sb.toString();
        }
        out.println(String.format(rowFormat, copy));
      }
    }
    out.flush();
  }

  private Map<Integer, Integer> computeWidths() {
    Map<Integer, Integer> widths = new HashMap<Integer, Integer>();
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
        Integer current = widths.get(i);
        if (current == null || len > current) {
          widths.put(i, len);
        }
      }
    }
    Map<Integer, Integer> result = new HashMap<Integer, Integer>();
    for (Map.Entry<Integer, Integer> e : widths.entrySet()) {
      if (e.getValue() > 0) {
        result.put(e.getKey(), e.getValue());
      }
    }
    return result;
  }

  private static Object convertCell(Object cell) {
    if (cell == null) {
      return "<null>";
    }
    if (cell instanceof String) {
      String value = (String) cell;
      if (value.indexOf('\n') >= 0) {
        StringBuilder sb = new StringBuilder();
        sb.append('\n');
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
      return "%" + (width != null ? width.intValue() : 15) + INT_PATTERN;
    }
    if (c == Double.class || c == Float.class || c == BigDecimal.class) {
      return "%" + (width != null ? width.intValue() : 15) + FLOAT_PATTERN;
    }
    if (c == String.class) {
      return "%-" + (width != null ? width.intValue() : 50) + STRING_PATTERN;
    }
    return "%-15s";
  }

  /**
   * Writes the command payload.
   *
   * @param out the output
   * @throws IOException on write failure
   */
  @Override
  protected void write(ObjectOutput out) throws IOException {
    out.writeUTF(name != null ? name : "");
    out.writeUTF(format != null ? format : "");
    if (columnNames == null) {
      out.writeInt(0);
    } else {
      out.writeInt(columnNames.size());
      for (String c : columnNames) {
        out.writeUTF(c != null ? c : "");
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
   * Reads the command payload.
   *
   * @param in the input
   * @throws IOException on read failure or invalid counts
   * @throws ClassNotFoundException never in practice
   */
  @Override
  protected void read(ObjectInput in) throws IOException, ClassNotFoundException {
    name = in.readUTF();
    String fmt = in.readUTF();
    format = fmt.isEmpty() ? null : fmt;

    int columnCount = in.readInt();
    if (columnCount < 0) {
      throw new IOException("Invalid column count: " + columnCount);
    }
    List<String> cols = new ArrayList<String>();
    for (int i = 0; i < columnCount; i++) {
      String c = in.readUTF();
      cols.add(c.isEmpty() ? null : c);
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
      for (int i = 0; i < cellCount; i++) {
        row[i] = TypedEncoding.readCell(in);
      }
      rows.add(row);
    }
    data = rows;
  }
}
```

- `DataCommand` was not specified, so I assumed it has a `DataCommand(byte type, String name)` constructor and a protected `name` field. I used these both to set the name and to read it.
- The example output (`%-5s`) only makes sense if "the first three groups" means integers, floating-point and `String`. So column width replaces the number in the `String` pattern too, giving `%-<width>s`.
- A column has a width only when its largest length is above 0. Columns with no non-null cells, or only empty strings, keep the default patterns.
- If a row is longer than every row before it, its extra columns use the default patterns where no width exists.
- `classShapes` and `apiSurface` will fail if the field name above is wrong.
