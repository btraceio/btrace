Write the Java source file for the class `io.btrace.utils.ClassInfoServiceImpl` described by the specification below.

# ClassInfoServiceImpl

Package `io.btrace.utils`. Implements `ClassInfoService`.

Public metadata of classes and objects that tracing scripts already hold.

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

  /** Sends a protocol message to the user's console. */
  void send(ClientMessage message);

  // other members are not used here
}
```

```java
package io.btrace.utils;

/**
 * Public metadata of classes and objects a probe already holds. Nothing here loads a class or
 * bypasses access checks.
 */
public interface ClassInfoService {
  /** The class of an object. */
  Class<?> classOf(Object o);

  /** {@link Class#getName}. */
  String name(Class<?> c);

  /** {@link Class#getModifiers}. */
  int accessFlags(Class<?> c);

  /** {@link Class#isAssignableFrom}. */
  boolean isAssignableFrom(Class<?> to, Class<?> from);

  /** {@link Class#isInstance}. */
  boolean isInstance(Class<?> c, Object o);

  /** {@link Class#getSuperclass}. */
  Class<?> getSuperclass(Class<?> c);

  /** {@link Class#isInterface}. */
  boolean isInterface(Class<?> c);

  /** {@link Class#isArray}. */
  boolean isArray(Class<?> c);

  /** {@link Class#isPrimitive}. */
  boolean isPrimitive(Class<?> c);

  /** {@link Class#getComponentType}. */
  Class<?> getComponentType(Class<?> c);

  /** A hash code that never runs application code: {@code hashCode()} for JDK objects, the identity hash for others. */
  int hash(Object o);
}
```

(The interface's own annotations are left out here; they do not affect the implementation.)

## Methods

- `classOf(o)`: `o.getClass()`, or `null` for `null`.
- `name`, `accessFlags`, `isAssignableFrom`, `isInstance`, `getSuperclass`, `isInterface`,
  `isArray`, `isPrimitive`, `getComponentType`: the `Class` method of the same meaning
  (`accessFlags` is `getModifiers()`). A `null` class throws `IllegalArgumentException`.
- `hash(o)`: 0 for `null`; `o.hashCode()` when `o` is of a JDK class; otherwise
  `System.identityHashCode(o)`, so that an application's `hashCode()` is never called.

## Acceptance

`ClassInfoServiceImplTest` in `btrace-extensions/btrace-utils`.

## Environment (common to batch 8)

- Language level: Java 8. No `var`, no switch expressions, no records, no text blocks, no
  `StackWalker`.
- Write no license header and no `@author` tag; the build adds the header. Formatting is applied
  by google-java-format afterwards.
- The class is part of a BTrace extension: a separately packaged library whose services tracing
  scripts call. Its declaration is
  `public final class <Name> extends Extension implements <Service>`, with an implicit or explicit
  public no-argument constructor. Every method of the service is implemented with `@Override`;
  private members are free; add no other non-private members.
- Import `io.btrace.core.extensions.Extension`; reach the context through `getContext()`.
- Each class gets a short Javadoc comment; the overriding methods need none. In Javadoc, write `<`
  and `>` as `&lt;` and `&gt;`.
- Only the Java standard library and the BTrace types named in the specification are available.
  Do not use `java.lang.reflect`, `Class.forName`, class loaders, or anything that starts threads.
- This code runs inside other people's applications, at points where their methods are being
  traced. Throw only the exceptions the specification asks for, and do not log or print other
  than through the context.
- "Line" means text followed by the platform line separator, `System.lineSeparator()`.
- A class is a *JDK class* when `getClass().getClassLoader()` of an object, or
  `getClassLoader()` of a class, is `null`.
