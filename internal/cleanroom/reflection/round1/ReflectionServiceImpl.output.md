```java
package io.btrace.reflection;

import io.btrace.core.extensions.Extension;
import java.lang.reflect.Field;
import java.lang.reflect.Modifier;

/** Reads fields of objects and classes, private fields included, for tracing scripts. */
public final class ReflectionServiceImpl extends Extension implements ReflectionService {

  /** Opaque handle holding the reflective field. */
  private static final class Ref implements FieldRef {
    private final Field field;

    Ref(Field field) {
      this.field = field;
    }
  }

  private static Field unwrap(FieldRef ref) {
    if (!(ref instanceof Ref)) {
      throw new IllegalArgumentException("Not a field reference: " + ref);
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

  private static IllegalArgumentException readFailure(Exception e) {
    if (e instanceof IllegalArgumentException) {
      return (IllegalArgumentException) e;
    }
    return new IllegalArgumentException(e);
  }

  private static Object requireInstance(Object instance) {
    if (instance == null) {
      throw new IllegalArgumentException("instance is null");
    }
    return instance;
  }

  private FieldRef instanceRef(String name, Object instance) {
    return field(requireInstance(instance).getClass(), name);
  }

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
    for (Class<?> c = clazz; c != null; c = c.getSuperclass()) {
      try {
        found = c.getDeclaredField(name);
        break;
      } catch (NoSuchFieldException e) {
        // try the superclass
      } catch (RuntimeException e) {
        cause = e;
        break;
      }
    }
    if (found != null) {
      try {
        found.setAccessible(true);
        return new Ref(found);
      } catch (RuntimeException e) {
        cause = e;
      }
    }
    if (throwIfMissing) {
      String msg = "Cannot access field " + name + " of " + clazz.getName();
      throw cause != null
          ? new IllegalArgumentException(msg, cause)
          : new IllegalArgumentException(msg);
    }
    return null;
  }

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

  // ---- Object ----

  private static Object readObject(Field f, Object instance) {
    try {
      return f.get(instance);
    } catch (IllegalAccessException | RuntimeException e) {
      throw readFailure(e);
    }
  }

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
    return get(instanceRef(name, instance), instance);
  }

  @Override
  public Object getStatic(String name, Class<?> clazz) {
    return get(field(clazz, name));
  }

  // ---- boolean ----

  private static boolean readBoolean(Field f, Object instance) {
    try {
      return f.getBoolean(instance);
    } catch (IllegalAccessException | RuntimeException e) {
      throw readFailure(e);
    }
  }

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
    return getBoolean(instanceRef(name, instance), instance);
  }

  @Override
  public boolean getBooleanStatic(String name, Class<?> clazz) {
    return getBoolean(field(clazz, name));
  }

  // ---- byte ----

  private static byte readByte(Field f, Object instance) {
    try {
      return f.getByte(instance);
    } catch (IllegalAccessException | RuntimeException e) {
      throw readFailure(e);
    }
  }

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
    return getByte(instanceRef(name, instance), instance);
  }

  @Override
  public byte getByteStatic(String name, Class<?> clazz) {
    return getByte(field(clazz, name));
  }

  // ---- char ----

  private static char readChar(Field f, Object instance) {
    try {
      return f.getChar(instance);
    } catch (IllegalAccessException | RuntimeException e) {
      throw readFailure(e);
    }
  }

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
    return getChar(instanceRef(name, instance), instance);
  }

  @Override
  public char getCharStatic(String name, Class<?> clazz) {
    return getChar(field(clazz, name));
  }

  // ---- short ----

  private static short readShort(Field f, Object instance) {
    try {
      return f.getShort(instance);
    } catch (IllegalAccessException | RuntimeException e) {
      throw readFailure(e);
    }
  }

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
    return getShort(instanceRef(name, instance), instance);
  }

  @Override
  public short getShortStatic(String name, Class<?> clazz) {
    return getShort(field(clazz, name));
  }

  // ---- int ----

  private static int readInt(Field f, Object instance) {
    try {
      return f.getInt(instance);
    } catch (IllegalAccessException | RuntimeException e) {
      throw readFailure(e);
    }
  }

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
    return getInt(instanceRef(name, instance), instance);
  }

  @Override
  public int getIntStatic(String name, Class<?> clazz) {
    return getInt(field(clazz, name));
  }

  // ---- long ----

  private static long readLong(Field f, Object instance) {
    try {
      return f.getLong(instance);
    } catch (IllegalAccessException | RuntimeException e) {
      throw readFailure(e);
    }
  }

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
    return getLong(instanceRef(name, instance), instance);
  }

  @Override
  public long getLongStatic(String name, Class<?> clazz) {
    return getLong(field(clazz, name));
  }

  // ---- float ----

  private static float readFloat(Field f, Object instance) {
    try {
      return f.getFloat(instance);
    } catch (IllegalAccessException | RuntimeException e) {
      throw readFailure(e);
    }
  }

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
    return getFloat(instanceRef(name, instance), instance);
  }

  @Override
  public float getFloatStatic(String name, Class<?> clazz) {
    return getFloat(field(clazz, name));
  }

  // ---- double ----

  private static double readDouble(Field f, Object instance) {
    try {
      return f.getDouble(instance);
    } catch (IllegalAccessException | RuntimeException e) {
      throw readFailure(e);
    }
  }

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
    return getDouble(instanceRef(name, instance), instance);
  }

  @Override
  public double getDoubleStatic(String name, Class<?> clazz) {
    return getDouble(field(clazz, name));
  }

  // ---- printing ----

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

  private static String describe(
      Class<?> start, Object instance, boolean statics, boolean classNamePrefix) {
    StringBuilder sb = new StringBuilder("{");
    boolean first = true;
    for (Class<?> c = start; c != null; c = c.getSuperclass()) {
      Field[] fields;
      try {
        fields = c.getDeclaredFields();
      } catch (RuntimeException e) {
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
        sb.append(f.getName()).append('=');
        String text;
        try {
          f.setAccessible(true);
          text = valueText(f.get(statics ? null : instance));
        } catch (Exception e) {
          text = "?";
        }
        sb.append(text);
      }
    }
    return sb.append('}').toString();
  }

  private static String valueText(Object value) {
    if (value == null) {
      return "null";
    }
    if (value instanceof String) {
      return (String) value;
    }
    Class<?> cls = value.getClass();
    if (cls.getClassLoader() == null) {
      try {
        return String.valueOf(value.toString());
      } catch (RuntimeException e) {
        return "?";
      }
    }
    if (value instanceof Enum) {
      return ((Enum<?>) value).name();
    }
    return cls.getName() + "@" + Integer.toHexString(System.identityHashCode(value));
  }
}
```

- If `getDeclaredField` throws a `RuntimeException` such as `SecurityException`, the search stops there. That case counts as a failure to find, and the exception becomes the cause.
- When printing, a field read that fails with any `Exception` gives `?`. That includes failures from `setAccessible` and from `Field.get`. Errors such as `ExceptionInInitializerError` are not caught and pass through.
- If a JDK object's `toString()` returns `null`, its text is `null`.
- The static getters by name do their lookup first. After that they apply the same static check as the getters without an instance, so a non-static field gets the "is not a static field" message.
