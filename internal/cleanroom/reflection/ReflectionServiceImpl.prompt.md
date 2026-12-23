Write the Java source file for the class `io.btrace.reflection.ReflectionServiceImpl` described by the specification below.

# ReflectionServiceImpl

Package `io.btrace.reflection`. Implements `ReflectionService`.

Reads fields of objects and classes for tracing scripts, private fields included. Scripts get a
field as an opaque `FieldRef` and pass it back; the `java.lang.reflect.Field` behind it never
leaves this class.

## Types it uses

```java
package io.btrace.core.extensions;

public abstract class Extension implements AutoCloseable {
  /** The context of the script this extension instance serves; never null once in use. */
  protected final ExtensionContext getContext();
  // other members are not used here
}

public interface ExtensionContext {
  /** Sends one line of text to the user's console (a line separator is added). */
  void send(String line);
  // other members are not used here
}
```

```java
package io.btrace.reflection;

/**
 * A field found by {@link ReflectionService#field(Class, String)}. Scripts only hold it and pass it
 * back to {@link ReflectionService}; how the field is reached stays inside the implementation.
 */
public interface FieldRef {}
```

```java
package io.btrace.reflection;

/**
 * Reads fields of objects and classes the probe already holds, private fields included. Fields are
 * looked up in the given class and then its superclasses. To read a field of a class known only by
 * name, get the class from {@code ClassLoaderService.classForName} first.
 *
 * <p>Getters of a primitive type accept a field of that type or of one that widens to it, as
 * {@link java.lang.reflect.Field#getInt} does. Any failure to read throws {@link
 * IllegalArgumentException}.
 */
public interface ReflectionService {
  /**
   * The field {@code name} declared by {@code clazz} or the nearest of its superclasses, made
   * readable even if private.
   *
   * @throws IllegalArgumentException if there is no such field or it cannot be made readable
   */
  FieldRef field(Class<?> clazz, String name);

  /**
   * Like {@link #field(Class, String)}, but returns {@code null} instead of throwing when {@code
   * throwIfMissing} is {@code false}.
   */
  FieldRef field(Class<?> clazz, String name, boolean throwIfMissing);

  /** The field's name. */
  String name(FieldRef field);

  /** The field's modifiers, as {@link java.lang.reflect.Modifier} encodes them. */
  int accessFlags(FieldRef field);

  /** The class that declares the field. */
  Class<?> declaringClass(FieldRef field);

  /** The field's type. */
  Class<?> type(FieldRef field);

  /** The value of a static field. */
  Object get(FieldRef field);

  /** The value of the field in {@code instance}; {@code null} instance for a static field. */
  Object get(FieldRef field, Object instance);

  /** The value of the field {@code name} of {@code instance}, looked up from its class. */
  Object get(String name, Object instance);

  /** The value of the static field {@code name} of {@code clazz}. */
  Object getStatic(String name, Class<?> clazz);

  /** The value of a static boolean field. */
  boolean getBoolean(FieldRef field);

  /** The value of the boolean field in {@code instance}; {@code null} instance for a static field. */
  boolean getBoolean(FieldRef field, Object instance);

  /** The value of the boolean field {@code name} of {@code instance}, looked up from its class. */
  boolean getBoolean(String name, Object instance);

  /** The value of the static boolean field {@code name} of {@code clazz}. */
  boolean getBooleanStatic(String name, Class<?> clazz);

  /** The value of a static byte field. */
  byte getByte(FieldRef field);

  /** The value of the byte field in {@code instance}; {@code null} instance for a static field. */
  byte getByte(FieldRef field, Object instance);

  /** The value of the byte field {@code name} of {@code instance}, looked up from its class. */
  byte getByte(String name, Object instance);

  /** The value of the static byte field {@code name} of {@code clazz}. */
  byte getByteStatic(String name, Class<?> clazz);

  /** The value of a static char field. */
  char getChar(FieldRef field);

  /** The value of the char field in {@code instance}; {@code null} instance for a static field. */
  char getChar(FieldRef field, Object instance);

  /** The value of the char field {@code name} of {@code instance}, looked up from its class. */
  char getChar(String name, Object instance);

  /** The value of the static char field {@code name} of {@code clazz}. */
  char getCharStatic(String name, Class<?> clazz);

  /** The value of a static short field. */
  short getShort(FieldRef field);

  /** The value of the short field in {@code instance}; {@code null} instance for a static field. */
  short getShort(FieldRef field, Object instance);

  /** The value of the short field {@code name} of {@code instance}, looked up from its class. */
  short getShort(String name, Object instance);

  /** The value of the static short field {@code name} of {@code clazz}. */
  short getShortStatic(String name, Class<?> clazz);

  /** The value of a static int field. */
  int getInt(FieldRef field);

  /** The value of the int field in {@code instance}; {@code null} instance for a static field. */
  int getInt(FieldRef field, Object instance);

  /** The value of the int field {@code name} of {@code instance}, looked up from its class. */
  int getInt(String name, Object instance);

  /** The value of the static int field {@code name} of {@code clazz}. */
  int getIntStatic(String name, Class<?> clazz);

  /** The value of a static long field. */
  long getLong(FieldRef field);

  /** The value of the long field in {@code instance}; {@code null} instance for a static field. */
  long getLong(FieldRef field, Object instance);

  /** The value of the long field {@code name} of {@code instance}, looked up from its class. */
  long getLong(String name, Object instance);

  /** The value of the static long field {@code name} of {@code clazz}. */
  long getLongStatic(String name, Class<?> clazz);

  /** The value of a static float field. */
  float getFloat(FieldRef field);

  /** The value of the float field in {@code instance}; {@code null} instance for a static field. */
  float getFloat(FieldRef field, Object instance);

  /** The value of the float field {@code name} of {@code instance}, looked up from its class. */
  float getFloat(String name, Object instance);

  /** The value of the static float field {@code name} of {@code clazz}. */
  float getFloatStatic(String name, Class<?> clazz);

  /** The value of a static double field. */
  double getDouble(FieldRef field);

  /** The value of the double field in {@code instance}; {@code null} instance for a static field. */
  double getDouble(FieldRef field, Object instance);

  /** The value of the double field {@code name} of {@code instance}, looked up from its class. */
  double getDouble(String name, Object instance);

  /** The value of the static double field {@code name} of {@code clazz}. */
  double getDoubleStatic(String name, Class<?> clazz);

  /** Prints the instance fields of {@code instance} and its superclasses as name-value pairs. */
  void printFields(Object instance);

  /**
   * Prints the instance fields of {@code instance} and its superclasses, each name prefixed with its
   * declaring class if {@code classNamePrefix}.
   */
  void printFields(Object instance, boolean classNamePrefix);

  /** Prints the static fields of {@code clazz} and its superclasses as name-value pairs. */
  void printStaticFields(Class<?> clazz);

  /**
   * Prints the static fields of {@code clazz} and its superclasses, each name prefixed with its
   * declaring class if {@code classNamePrefix}.
   */
  void printStaticFields(Class<?> clazz, boolean classNamePrefix);
}
```

(The interfaces' own annotations are left out here; they do not affect the implementation.)

## The handle

`field` returns an instance of a private static nested class of `ReflectionServiceImpl` that
implements `FieldRef` and holds the `Field`. Every method that takes a `FieldRef` throws
`IllegalArgumentException` when it is `null` or not such an instance.

## Finding a field

`field(clazz, name, throwIfMissing)`:

1. A `null` class or name throws `IllegalArgumentException`, whatever `throwIfMissing` says.
2. Starting at `clazz` and moving to each superclass in turn, ask the class for its declared
   field of that name (`getDeclaredField`). The first class that has one wins; interfaces are not
   searched.
3. Make the field accessible with `setAccessible(true)`. That can fail with any
   `RuntimeException` (for example when a module does not open its package); treat that as a
   failure to find.
4. When no field was found, or it could not be made accessible: throw `IllegalArgumentException`
   (with the underlying exception as the cause, if there was one) when `throwIfMissing`, otherwise
   return `null`.

`field(clazz, name)` is `field(clazz, name, true)`.

## Reading

- `name`, `accessFlags`, `declaringClass` and `type` return the `Field`'s `getName()`,
  `getModifiers()`, `getDeclaringClass()` and `getType()`.
- `get(field, instance)` returns `Field.get(instance)`; each primitive getter calls the `Field`
  method of the same type (`getInt`, `getBoolean`, ...). Any exception from the `Field` method
  (`IllegalAccessException`, `IllegalArgumentException`, `NullPointerException` for a missing
  instance, `ExceptionInInitializerError` is not caught) is reported as an
  `IllegalArgumentException`: thrown as is when it already is one, otherwise wrapped as the cause.
- The getters without an instance (`get(field)`, `getInt(field)`, ...) read a static field: when
  the field is not static (`Modifier.isStatic`), throw `IllegalArgumentException` whose message
  is the field's name followed by ` is not a static field`; otherwise read it with a `null`
  instance.
- The getters by name and instance (`get(name, instance)`, `getInt(name, instance)`, ...) throw
  `IllegalArgumentException` for a `null` instance; otherwise find the field from
  `instance.getClass()` as `field(class, name)` does and read it from `instance`.
- The static getters by name (`getStatic(name, clazz)`, `getIntStatic(name, clazz)`, ...) find
  the field from `clazz` as `field(clazz, name)` does, then read it as the getters without an
  instance do (so a non-static field is refused).

## Printing

`printFields(instance, prefix)` and `printStaticFields(clazz, prefix)` send one line with
`send(String)`. A `null` instance or class throws `IllegalArgumentException`. The one-argument
forms pass `false`.

The line is `{`, then entries separated by `, `, then `}` (so an object without fields prints
`{}`). Entries come from the class (the instance's class for `printFields`) and then each
superclass in turn; within a class, in the order `getDeclaredFields()` returns them.
`printFields` takes the fields that are not static, `printStaticFields` the static ones.

An entry is: when `prefix`, the declaring class's `getName()` and `.`; then the field name, `=`
and the text of the value. A field that cannot be made accessible or read gives `?` as its text.
Getting a class's declared fields can itself fail with a `RuntimeException`; that class then
contributes no entries, and its superclasses are still visited.

The text of a value: `null` gives `null`; a `String` gives itself; an object of a JDK class gives
its `toString()`, or `?` if that throws a `RuntimeException`; an `Enum` of another class gives its
`name()`; any other object gives its class name, `@`, and its identity hash code in lower-case
hexadecimal (`System.identityHashCode`). No method of a non-JDK class other than `Enum.name()` is
ever called.

## Failures that are not reported

Some failures are deliberately absorbed: a class whose fields cannot be listed, a field that
cannot be read, a `toString()` that throws. Every `catch` that absorbs a failure this way, without
rethrowing it, carries a comment on the line of the `catch` itself of the form
`// swallow: <reason>`, with a reason of a few words, so that the line stays within 100
characters (for example `} catch (RuntimeException e) { // swallow: printed as ?`).

## Acceptance

`ReflectionServiceImplTest` in `btrace-extensions/btrace-reflection`.


## Environment (common to batch 9)

- Language level: Java 8. No `var`, no switch expressions, no records, no text blocks, no
  `VarHandle`, no `StackWalker`.
- Write no license header and no `@author` tag; the build adds the header. Formatting is applied
  by google-java-format afterwards.
- The class is part of a BTrace extension: a separately packaged library whose services tracing
  scripts call. Its declaration is
  `public final class <Name> extends Extension implements <Service>`, with an implicit or explicit
  public no-argument constructor. Every method of the service is implemented with `@Override`;
  private members, including private nested classes, are free; add no other non-private members.
- Import `io.btrace.core.extensions.Extension`; reach the context through `getContext()`.
- Each class gets a short Javadoc comment; the overriding methods need none. In Javadoc, write `<`
  and `>` as `&lt;` and `&gt;`.
- Only the Java standard library and the BTrace types named in the specification are available.
  From `java.lang.reflect` use only `Field` and `Modifier`. Do not use `Class.forName`, class
  loaders, method handles, or anything that starts threads.
- Write no fully qualified type name; import every type and use its simple name.
- This code runs inside other people's applications, at points where their methods are being
  traced. Throw only the exceptions the specification asks for, and do not log or print other
  than through the context.
- A class is a *JDK class* when its `getClassLoader()` is `null`; an object is of a JDK class when
  its class is.
