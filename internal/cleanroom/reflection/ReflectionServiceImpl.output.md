```java
package io.btrace.reflection;

import io.btrace.core.extensions.Extension;
import java.lang.reflect.Field;
import java.lang.reflect.Modifier;

/** Reads fields of objects and classes for tracing scripts, private fields included. */
public final class ReflectionServiceImpl extends Extension implements ReflectionService {

  /** The opaque handle given to scripts; holds the accessible field. */
  private static final class Ref implements FieldRef {
    private final Field field;

    private Ref(Field field) {
      this.field = field;
    }
  }

  public ReflectionServiceImpl() {}

  // ---------------------------------------------------------------------------------------------
  // Finding fields

  @Override
  public FieldRef field(Class<?> clazz, String name) {
    return field(clazz, name, true);
  }

  @Override
  public FieldRef field(Class<?> clazz, String name, boolean throwIfMissing) {
    if (clazz == null) {
      throw new IllegalArgumentException("class is null");
    }
    if (name == null) {
      throw new IllegalArgumentException("field name is null");
    }
    Field found = null;
    RuntimeException cause = null;
    try {
      for (Class<?> c = clazz; c != null && found == null; c = c.getSuperclass()) {
        try {
          found = c.getDeclaredField(name);
        } catch (NoSuchFieldException e) { // swallow: try the superclass
          found = null;
        }
      }
      if (found != null) {
        found.setAccessible(true);
      }
    } catch (RuntimeException e) { // swallow: reported below if required
      cause = e;
      found = null;
    }
    if (found == null) {
      if (throwIfMissing) {
        String msg = "cannot access field " + name + " of " + clazz.getName();
        throw cause != null
            ? new IllegalArgumentException(msg, cause)
            : new IllegalArgumentException(msg);
      }
      return null;
    }
    return new Ref(found);
  }

  // ---------------------------------------------------------------------------------------------
  // Field properties

  @Override
  public String name(FieldRef field) {
    return unwrap(field).getName();
  }

  @Override
  public int accessFlags(FieldRef field) {
    return unwrap(field).getModifiers();
  }

  @Override
  public Class<?> declaringClass(FieldRef field) {
    return unwrap(field).getDeclaringClass();
  }

  @Override
  public Class<?> type(FieldRef field) {
    return unwrap(field).getType();
  }

  // ---------------------------------------------------------------------------------------------
  // Object

  @Override
  public Object get(FieldRef field) {
    return readObject(staticField(field), null);
  }

  @Override
  public Object get(FieldRef field, Object instance) {
    return readObject(unwrap(field), instance);
  }

  @Override
  public Object get(String name, Object instance) {
    return readObject(instanceField(name, instance), instance);
  }

  @Override
  public Object getStatic(String name, Class<?> clazz) {
    return readObject(staticField(name, clazz), null);
  }

  // ---------------------------------------------------------------------------------------------
  // boolean

  @Override
  public boolean getBoolean(FieldRef field) {
    return readBoolean(staticField(field), null);
  }

  @Override
  public boolean getBoolean(FieldRef field, Object instance) {
    return readBoolean(unwrap(field), instance);
  }

  @Override
  public boolean getBoolean(String name, Object instance) {
    return readBoolean(instanceField(name, instance), instance);
  }

  @Override
  public boolean getBooleanStatic(String name, Class<?> clazz) {
    return readBoolean(staticField(name, clazz), null);
  }

  // ---------------------------------------------------------------------------------------------
  // byte

  @Override
  public byte getByte(FieldRef field) {
    return readByte(staticField(field), null);
  }

  @Override
  public byte getByte(FieldRef field, Object instance) {
    return readByte(unwrap(field), instance);
  }

  @Override
  public byte getByte(String name, Object instance) {
    return readByte(instanceField(name, instance), instance);
  }

  @Override
  public byte getByteStatic(String name, Class<?> clazz) {
    return readByte(staticField(name, clazz), null);
  }

  // ---------------------------------------------------------------------------------------------
  // char

  @Override
  public char getChar(FieldRef field) {
    return readChar(staticField(field), null);
  }

  @Override
  public char getChar(FieldRef field, Object instance) {
    return readChar(unwrap(field), instance);
  }

  @Override
  public char getChar(String name, Object instance) {
    return readChar(instanceField(name, instance), instance);
  }

  @Override
  public char getCharStatic(String name, Class<?> clazz) {
    return readChar(staticField(name, clazz), null);
  }

  // ---------------------------------------------------------------------------------------------
  // short

  @Override
  public short getShort(FieldRef field) {
    return readShort(staticField(field), null);
  }

  @Override
  public short getShort(FieldRef field, Object instance) {
    return readShort(unwrap(field), instance);
  }

  @Override
  public short getShort(String name, Object instance) {
    return readShort(instanceField(name, instance), instance);
  }

  @Override
  public short getShortStatic(String name, Class<?> clazz) {
    return readShort(staticField(name, clazz), null);
  }

  // ---------------------------------------------------------------------------------------------
  // int

  @Override
  public int getInt(FieldRef field) {
    return readInt(staticField(field), null);
  }

  @Override
  public int getInt(FieldRef field, Object instance) {
    return readInt(unwrap(field), instance);
  }

  @Override
  public int getInt(String name, Object instance) {
    return readInt(instanceField(name, instance), instance);
  }

  @Override
  public int getIntStatic(String name, Class<?> clazz) {
    return readInt(staticField(name, clazz), null);
  }

  // ---------------------------------------------------------------------------------------------
  // long

  @Override
  public long getLong(FieldRef field) {
    return readLong(staticField(field), null);
  }

  @Override
  public long getLong(FieldRef field, Object instance) {
    return readLong(unwrap(field), instance);
  }

  @Override
  public long getLong(String name, Object instance) {
    return readLong(instanceField(name, instance), instance);
  }

  @Override
  public long getLongStatic(String name, Class<?> clazz) {
    return readLong(staticField(name, clazz), null);
  }

  // ---------------------------------------------------------------------------------------------
  // float

  @Override
  public float getFloat(FieldRef field) {
    return readFloat(staticField(field), null);
  }

  @Override
  public float getFloat(FieldRef field, Object instance) {
    return readFloat(unwrap(field), instance);
  }

  @Override
  public float getFloat(String name, Object instance) {
    return readFloat(instanceField(name, instance), instance);
  }

  @Override
  public float getFloatStatic(String name, Class<?> clazz) {
    return readFloat(staticField(name, clazz), null);
  }

  // ---------------------------------------------------------------------------------------------
  // double

  @Override
  public double getDouble(FieldRef field) {
    return readDouble(staticField(field), null);
  }

  @Override
  public double getDouble(FieldRef field, Object instance) {
    return readDouble(unwrap(field), instance);
  }

  @Override
  public double getDouble(String name, Object instance) {
    return readDouble(instanceField(name, instance), instance);
  }

  @Override
  public double getDoubleStatic(String name, Class<?> clazz) {
    return readDouble(staticField(name, clazz), null);
  }

  // ---------------------------------------------------------------------------------------------
  // Printing

  @Override
  public void printFields(Object instance) {
    printFields(instance, false);
  }

  @Override
  public void printFields(Object instance, boolean classNamePrefix) {
    if (instance == null) {
      throw new IllegalArgumentException("instance is null");
    }
    getContext().send(describe(instance.getClass(), instance, false, classNamePrefix));
  }

  @Override
  public void printStaticFields(Class<?> clazz) {
    printStaticFields(clazz, false);
  }

  @Override
  public void printStaticFields(Class<?> clazz, boolean classNamePrefix) {
    if (clazz == null) {
      throw new IllegalArgumentException("class is null");
    }
    getContext().send(describe(clazz, null, true, classNamePrefix));
  }

  // ---------------------------------------------------------------------------------------------
  // Helpers

  private static Field unwrap(FieldRef ref) {
    if (!(ref instanceof Ref)) {
      throw new IllegalArgumentException("not a field reference: " + ref);
    }
    return ((Ref) ref).field;
  }

  private static Field staticField(FieldRef ref) {
    Field f = unwrap(ref);
    if (!Modifier.isStatic(f.getModifiers())) {
      throw new IllegalArgumentException(f.getName() + " is not a static field");
    }
    return f;
  }

  private Field staticField(String name, Class<?> clazz) {
    return staticField(field(clazz, name));
  }

  private Field instanceField(String name, Object instance) {
    if (instance == null) {
      throw new IllegalArgumentException("instance is null");
    }
    return unwrap(field(instance.getClass(), name));
  }

  private static IllegalArgumentException failure(Exception e) {
    if (e instanceof IllegalArgumentException) {
      return (IllegalArgumentException) e;
    }
    return new IllegalArgumentException(e);
  }

  private static Object readObject(Field f, Object instance) {
    try {
      return f.get(instance);
    } catch (Exception e) {
      throw failure(e);
    }
  }

  private static boolean readBoolean(Field f, Object instance) {
    try {
      return f.getBoolean(instance);
    } catch (Exception e) {
      throw failure(e);
    }
  }

  private static byte readByte(Field f, Object instance) {
    try {
      return f.getByte(instance);
    } catch (Exception e) {
      throw failure(e);
    }
  }

  private static char readChar(Field f, Object instance) {
    try {
      return f.getChar(instance);
    } catch (Exception e) {
      throw failure(e);
    }
  }

  private static short readShort(Field f, Object instance) {
    try {
      return f.getShort(instance);
    } catch (Exception e) {
      throw failure(e);
    }
  }

  private static int readInt(Field f, Object instance) {
    try {
      return f.getInt(instance);
    } catch (Exception e) {
      throw failure(e);
    }
  }

  private static long readLong(Field f, Object instance) {
    try {
      return f.getLong(instance);
    } catch (Exception e) {
      throw failure(e);
    }
  }

  private static float readFloat(Field f, Object instance) {
    try {
      return f.getFloat(instance);
    } catch (Exception e) {
      throw failure(e);
    }
  }

  private static double readDouble(Field f, Object instance) {
    try {
      return f.getDouble(instance);
    } catch (Exception e) {
      throw failure(e);
    }
  }

  private static String describe(
      Class<?> start, Object instance, boolean statics, boolean classNamePrefix) {
    StringBuilder sb = new StringBuilder("{");
    boolean first = true;
    for (Class<?> c = start; c != null; c = c.getSuperclass()) {
      Field[] fields;
      try {
        fields = c.getDeclaredFields();
      } catch (RuntimeException e) { // swallow: class contributes nothing
        continue;
      }
      for (Field f : fields) {
        if (Modifier.isStatic(f.getModifiers()) != statics) {
          continue;
        }
        if (!first) {
          sb.append(", ");
        }
        first = false;
        if (classNamePrefix) {
          sb.append(f.getDeclaringClass().getName()).append('.');
        }
        sb.append(f.getName()).append('=').append(fieldText(f, statics ? null : instance));
      }
    }
    return sb.append('}').toString();
  }

  private static String fieldText(Field f, Object target) {
    Object value;
    try {
      f.setAccessible(true);
      value = f.get(target);
    } catch (IllegalAccessException | RuntimeException e) { // swallow: printed as ?
      return "?";
    }
    return valueText(value);
  }

  private static String valueText(Object value) {
    if (value == null) {
      return "null";
    }
    if (value instanceof String) {
      return (String) value;
    }
    Class<?> c = value.getClass();
    if (c.getClassLoader() == null) {
      try {
        return String.valueOf(value.toString());
      } catch (RuntimeException e) { // swallow: printed as ?
        return "?";
      }
    }
    if (value instanceof Enum) {
      return ((Enum<?>) value).name();
    }
    return c.getName() + "@" + Integer.toHexString(System.identityHashCode(value));
  }
}
```

Choices where the specification left room:
- `getDeclaredField` failing with a `RuntimeException` (such as a `SecurityException`) during the lookup ends the search. It is treated as a failure to find, like a failed `setAccessible`. The result is an `IllegalArgumentException` with that exception as the cause, or `null` when `throwIfMissing` is `false`.
- The failure message for a missing field names the field and the starting class. Wrapped read exceptions use `new IllegalArgumentException(cause)`.
- When printing, an `ExceptionInInitializerError` from reading a static field is not caught; only `IllegalAccessException` and `RuntimeException` give `?`. This matches how the getters treat that error.
- The `toString()` result of a JDK object goes through `String.valueOf`, so a `null` return prints as `null`.
- Arrays follow the general rule: primitive arrays and arrays of JDK types use their `toString()`. Arrays of application types print as class name `@` identity hash.
- When printing, `setAccessible(true)` is called on every field listed, and a failure there gives `?`.
