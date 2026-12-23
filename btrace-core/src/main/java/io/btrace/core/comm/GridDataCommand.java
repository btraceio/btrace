/*
 * Copyright (c) 2026, Jaroslav Bachorik <j.bachorik@btrace.io>.
 * All rights reserved.
 *
 * Licensed under the Apache License, Version 2.0 (the "License");
 * you may not use this file except in compliance with the License.
 * You may obtain a copy of the License at
 *
 *     https://www.apache.org/licenses/LICENSE-2.0
 *
 * Unless required by applicable law or agreed to in writing, software
 * distributed under the License is distributed on an "AS IS" BASIS,
 * WITHOUT WARRANTIES OR CONDITIONS OF ANY KIND, either express or implied.
 * See the License for the specific language governing permissions and
 * limitations under the License.
 */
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
 * Output data in table form, optionally named and with optional column names. Each row is an {@code
 * Object[]} of simple values; the client prints it as aligned text.
 */
public class GridDataCommand extends DataCommand {
  private static final String NULL_TEXT = "<null>";

  private List<String> titles;
  private List<Object[]> table;
  private String fixedFormat;

  /** Creates an empty command; used when reading from a stream. */
  public GridDataCommand() {
    this(null, null, null, null);
  }

  /**
   * Creates a grid command without column names and format.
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
   * @param columnNames the column names, copied; may be {@code null}
   * @param data the rows, stored as is
   * @param format the format string used for each row; may be {@code null}
   */
  public GridDataCommand(
      String name, List<String> columnNames, List<Object[]> data, String format) {
    super(GRID_DATA, name, false);
    this.titles = columnNames != null ? new ArrayList<String>(columnNames) : null;
    this.table = data;
    this.fixedFormat = format;
  }

  /**
   * Returns the rows.
   *
   * @return the stored row list
   */
  public List<Object[]> getData() {
    return table;
  }

  /**
   * Returns the column names.
   *
   * @return a copy of the column names, or {@code null}
   */
  public List<String> getColumnNames() {
    return titles != null ? new ArrayList<String>(titles) : null;
  }

  /**
   * Prints the grid as aligned text.
   *
   * @param out the writer to print to
   */
  @Override
  public void print(PrintWriter out) {
    if (table != null) {
      if (name != null && !name.isEmpty()) {
        out.println(name);
      }
      Integer[] widths = widestPerColumn();
      for (Object[] row : table) {
        if (row == null) {
          continue;
        }
        Object[] shown = new Object[row.length];
        for (int i = 0; i < row.length; i++) {
          shown[i] = displayValue(row[i]);
        }
        String lineFormat;
        if (fixedFormat != null && !fixedFormat.isEmpty()) {
          lineFormat = fixedFormat;
        } else {
          StringBuilder sb = new StringBuilder();
          for (int i = 0; i < shown.length; i++) {
            Integer width = i < widths.length ? widths[i] : null;
            sb.append("  ").append(defaultPattern(shown[i], width));
          }
          lineFormat = sb.toString();
        }
        out.println(String.format(lineFormat, shown));
      }
    }
    out.flush();
  }

  private Integer[] widestPerColumn() {
    int columns = 0;
    for (Object[] row : table) {
      if (row != null && row.length > columns) {
        columns = row.length;
      }
    }
    Integer[] result = new Integer[columns];
    for (Object[] row : table) {
      if (row == null) {
        continue;
      }
      for (int i = 0; i < row.length; i++) {
        Object cell = row[i];
        if (cell == null) {
          continue;
        }
        int len = cell.toString().length();
        if (len > 0 && (result[i] == null || len > result[i])) {
          result[i] = len;
        }
      }
    }
    return result;
  }

  private Object displayValue(Object cell) {
    if (cell == null) {
      return NULL_TEXT;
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

  private String defaultPattern(Object cell, Integer width) {
    Class<?> cls = cell != null ? cell.getClass() : null;
    if (cls == Integer.class
        || cls == Short.class
        || cls == Byte.class
        || cls == Long.class
        || cls == BigInteger.class) {
      return width != null ? "%" + width + "d" : "%15d";
    }
    if (cls == Double.class || cls == Float.class || cls == BigDecimal.class) {
      return width != null ? "%" + width + "f" : "%15f";
    }
    if (cls == String.class) {
      return width != null ? "%-" + width + "s" : "%-50s";
    }
    return "%-15s";
  }

  /**
   * Writes the name, format, column names and rows.
   *
   * @param out the output stream
   * @throws IOException if writing fails
   */
  @Override
  protected void write(ObjectOutput out) throws IOException {
    out.writeUTF(name != null ? name : "");
    out.writeUTF(fixedFormat != null ? fixedFormat : "");
    if (titles == null) {
      out.writeInt(0);
    } else {
      out.writeInt(titles.size());
      for (String title : titles) {
        out.writeUTF(title != null ? title : "");
      }
    }
    if (table == null) {
      out.writeInt(0);
    } else {
      out.writeInt(table.size());
      for (Object[] row : table) {
        out.writeInt(row.length);
        for (Object cell : row) {
          TypedEncoding.writeCell(out, cell);
        }
      }
    }
  }

  /**
   * Reads the name, format, column names and rows.
   *
   * @param in the input stream
   * @throws IOException if reading fails or a count is invalid
   * @throws ClassNotFoundException never thrown by this implementation
   */
  @Override
  protected void read(ObjectInput in) throws IOException, ClassNotFoundException {
    name = in.readUTF();
    String fmt = in.readUTF();
    fixedFormat = fmt.isEmpty() ? null : fmt;
    int titleTotal = in.readInt();
    if (titleTotal < 0) {
      throw new IOException("Invalid column count: " + titleTotal);
    }
    List<String> readTitles = new ArrayList<String>();
    for (int t = 0; t < titleTotal; t++) {
      String title = in.readUTF();
      readTitles.add(title.isEmpty() ? null : title);
    }
    titles = readTitles;
    int rowTotal = in.readInt();
    if (rowTotal < 0 || rowTotal > TypedEncoding.MAX_ROWS) {
      throw new IOException("Invalid row count: " + rowTotal);
    }
    List<Object[]> rows = new ArrayList<Object[]>();
    for (int r = 0; r < rowTotal; r++) {
      int cellTotal = in.readInt();
      if (cellTotal < 0 || cellTotal > TypedEncoding.MAX_CELLS) {
        throw new IOException("Invalid cell count: " + cellTotal);
      }
      Object[] cells = new Object[cellTotal];
      for (int c = 0; c < cellTotal; c++) {
        cells[c] = TypedEncoding.readCell(in);
      }
      rows.add(cells);
    }
    table = rows;
  }
}
