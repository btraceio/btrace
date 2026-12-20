```java
package io.btrace.classloader;

import io.btrace.core.extensions.Extension;

/**
 * Service that lets tracing scripts look up classes and class loaders of the traced application.
 */
public final class ClassLoaderServiceImpl extends Extension implements ClassLoaderService {

  /**
   * Looks up a class by binary name in the class loader of the traced class, or in the bootstrap
   * loader when there is no traced class or it has no loader.
   *
   * @param name the binary name of the class
   * @return the class, not initialised
   */
  @Override
  public Class<?> classForName(String name) {
    Class<?> caller = getContext().callerClass();
    ClassLoader loader = caller != null ? caller.getClassLoader() : null;
    return classForName(name, loader);
  }

  /**
   * Looks up a class by binary name in the given class loader, without initialising it.
   *
   * @param name the binary name of the class
   * @param loader the class loader to use; {@code null} means the bootstrap loader
   * @return the class, not initialised
   */
  @Override
  public Class<?> classForName(String name, ClassLoader loader) {
    if (name == null) {
      throw new IllegalArgumentException("Class name must not be null");
    }
    try {
      return Class.forName(name, false, loader);
    } catch (ClassNotFoundException e) {
      throw new IllegalArgumentException("Class not found: " + name, e);
    }
  }

  /**
   * Returns the context class loader of the current thread.
   *
   * @return the context class loader, possibly {@code null}
   */
  @Override
  public ClassLoader contextClassLoader() {
    return Thread.currentThread().getContextClassLoader();
  }

  /**
   * Returns the class loader of the given class.
   *
   * @param clazz the class, possibly {@code null}
   * @return the class loader, or {@code null} when there is none or {@code clazz} is null
   */
  @Override
  public ClassLoader loader(Class<?> clazz) {
    return clazz != null ? clazz.getClassLoader() : null;
  }

  /**
   * Returns the parent of the given class loader.
   *
   * @param loader the class loader, possibly {@code null}
   * @return the parent loader, or {@code null} when there is none or {@code loader} is null
   */
  @Override
  public ClassLoader parentLoader(ClassLoader loader) {
    return loader != null ? loader.getParent() : null;
  }
}
```

- The class uses the implicit public no-argument constructor.
- A `null` name is rejected with an `IllegalArgumentException` that has no cause, so `Class.forName` never sees it.
- Only `ClassNotFoundException` is wrapped. Linkage errors from `Class.forName` pass through unchanged, since the spec only asks for the not-found case.
- The `IllegalArgumentException` message for a missing class is `"Class not found: " + name`.
