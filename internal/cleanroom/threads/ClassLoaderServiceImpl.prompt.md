Write the Java source file for the class `io.btrace.classloader.ClassLoaderServiceImpl` described by the specification below.

# ClassLoaderServiceImpl

Package `io.btrace.classloader`. Declaration:
`public final class ClassLoaderServiceImpl extends Extension implements ClassLoaderService`,
with an implicit or explicit public no-argument constructor. It implements the service below,
which tracing scripts call to look up classes and class loaders of the application they trace.

## Types it uses

```java
package io.btrace.core.extensions;

public abstract class Extension implements AutoCloseable {
  /** The context of the script this extension instance serves; never null once in use. */
  protected final ExtensionContext getContext();
  // other members are not used here
}

public interface ExtensionContext {
  /**
   * The class whose code triggered the probe that is calling this extension on the current
   * thread (the traced class), or null if there is none.
   */
  Class<?> callerClass();
  // other members are not used here
}
```

```java
package io.btrace.classloader;

public interface ClassLoaderService {
  Class<?> classForName(String name);
  Class<?> classForName(String name, ClassLoader loader);
  ClassLoader contextClassLoader();
  ClassLoader loader(Class<?> clazz);
  ClassLoader parentLoader(ClassLoader loader);
}
```

(The interface's own annotations are left out here; they do not affect the implementation.)

Import `io.btrace.core.extensions.Extension`; `ExtensionContext` is reached through
`getContext()`.

## Methods

Each method overrides the interface method of the same signature.

- `classForName(String name)`: looks `name` up in the class loader of the traced class, that is
  `getContext().callerClass()`'s class loader, or the bootstrap loader when `callerClass()`
  returns null or the class has no loader. Then behaves as `classForName(name, thatLoader)`.
- `classForName(String name, ClassLoader loader)`: the class with the binary name `name` as
  `loader` finds it (`null` meaning the bootstrap loader), without initialising it. If it cannot
  be found, throws `IllegalArgumentException` whose message contains `name` and whose cause is
  the `ClassNotFoundException`. A `null` name throws `IllegalArgumentException` too.
- `contextClassLoader()`: the current thread's context class loader (may be null).
- `loader(Class<?> clazz)`: the class loader of `clazz`, or null when it has none or `clazz` is
  null.
- `parentLoader(ClassLoader loader)`: the parent of `loader`, or null when it has none or `loader`
  is null.

## Acceptance

`ClassLoaderServiceImplTest` in `btrace-extensions/btrace-classloader`.

## Environment (common to batch 7)

- Language level: Java 8. No `var`, no switch expressions, no records, no text blocks, no
  `StackWalker`.
- Write no license header and no `@author` tag; the build adds the header. Formatting is applied
  by google-java-format afterwards.
- The class is part of a BTrace extension: a separately packaged library whose services tracing
  scripts call. Every declaration listed in a specification is exact; private members are free;
  add no other non-private members.
- Each class and each listed method gets a short Javadoc comment. In Javadoc, write `<` and `>`
  as `&lt;` and `&gt;`, and do not use `@throws` for exceptions the method does not declare.
- Only the Java standard library and the BTrace types named in the specification are available.
- This code runs inside other people's applications, at points where their methods are being
  traced. It must not throw an exception the specification does not ask for, must not start
  threads, take locks (other than what the JDK calls named here do internally), log, or print.
- "Line" below means text followed by the platform line separator, `System.lineSeparator()`.
  "An empty line" is the line separator alone.
