```java
package io.btrace.utils;

import io.btrace.core.extensions.Extension;

/** Reports public metadata of classes and objects that tracing scripts already hold. */
public final class ClassInfoServiceImpl extends Extension implements ClassInfoService {

  @Override
  public Class<?> classOf(Object o) {
    return o == null ? null : o.getClass();
  }

  @Override
  public String name(Class<?> c) {
    return requireClass(c).getName();
  }

  @Override
  public int accessFlags(Class<?> c) {
    return requireClass(c).getModifiers();
  }

  @Override
  public boolean isAssignableFrom(Class<?> to, Class<?> from) {
    return requireClass(to).isAssignableFrom(requireClass(from));
  }

  @Override
  public boolean isInstance(Class<?> c, Object o) {
    return requireClass(c).isInstance(o);
  }

  @Override
  public Class<?> getSuperclass(Class<?> c) {
    return requireClass(c).getSuperclass();
  }

  @Override
  public boolean isInterface(Class<?> c) {
    return requireClass(c).isInterface();
  }

  @Override
  public boolean isArray(Class<?> c) {
    return requireClass(c).isArray();
  }

  @Override
  public boolean isPrimitive(Class<?> c) {
    return requireClass(c).isPrimitive();
  }

  @Override
  public Class<?> getComponentType(Class<?> c) {
    return requireClass(c).getComponentType();
  }

  @Override
  public int hash(Object o) {
    if (o == null) {
      return 0;
    }
    if (o.getClass().getClassLoader() == null) {
      return o.hashCode();
    }
    return System.identityHashCode(o);
  }

  private static Class<?> requireClass(Class<?> c) {
    if (c == null) {
      throw new IllegalArgumentException("class must not be null");
    }
    return c;
  }
}
```

- In `isAssignableFrom`, a `null` for either argument throws `IllegalArgumentException`, not only `to`.
- In `isInstance`, a `null` object is allowed and returns `false`, as `Class#isInstance` does. Only a `null` class throws.
- In `hash`, JDK objects are detected by checking whether the object's class loader is `null`. This follows the environment's definition of a JDK class. Arrays of application types are not JDK classes under this check, so they get the identity hash.
- `getContext()` is never called, because none of the methods sends output.
