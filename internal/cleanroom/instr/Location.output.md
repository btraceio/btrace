```java
package io.btrace.instr;

import io.btrace.core.annotations.Kind;
import io.btrace.core.annotations.Where;

public class Location {
  private String clazz = "";
  private String method = "";
  private String type = "";
  private String field = "";
  private int line = 0;
  private Kind value = Kind.ENTRY;
  private Where where = Where.BEFORE;

  public Location() {}

  public String getClazz() {
    return clazz;
  }

  public void setClazz(String clazz) {
    this.clazz = clazz;
  }

  public String getMethod() {
    return method;
  }

  public void setMethod(String method) {
    this.method = method;
  }

  public String getType() {
    return type;
  }

  public void setType(String type) {
    this.type = type;
  }

  public String getField() {
    return field;
  }

  public void setField(String field) {
    this.field = field;
  }

  public int getLine() {
    return line;
  }

  public void setLine(int line) {
    this.line = line;
  }

  public Kind getValue() {
    return value;
  }

  public void setValue(Kind value) {
    this.value = value;
  }

  public Where getWhere() {
    return where;
  }

  public void setWhere(Where where) {
    this.where = where;
  }

  @Override
  public String toString() {
    return "Location{"
        + "clazz=" + clazz
        + ", method=" + method
        + ", type=" + type
        + ", field=" + field
        + ", line=" + line
        + ", value=" + value
        + ", where=" + where
        + "}";
  }
}
```

- `toString()` uses a simple `Location{name=value, ...}` format, labelling each property by its field name (`clazz`, `value` for the kind). `null` values are printed as `null` and do not cause an error.
- Setters accept `null` without checks, because the specification says there is no validation.
- The backing fields have the same names as the accessors (`clazz`, `value`, and so on), so the source matches the getter and setter names.
