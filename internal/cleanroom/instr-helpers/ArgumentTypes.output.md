```java
package io.btrace.instr;

import org.objectweb.asm.Type;

/**
 * Checks whether the parameter types of a probe handler can accept the values available at an
 * instrumented call site.
 */
final class ArgumentTypes {
  private ArgumentTypes() {}

  static boolean isAssignable(Type[] to, Type[] from, ClassLoader cl, boolean exactTypeCheck) {
    if (to.length != from.length) {
      return false;
    }
    for (int i = 0; i < to.length; i++) {
      if (!accepts(to[i], from[i], cl, exactTypeCheck)) {
        return false;
      }
    }
    return true;
  }

  private static boolean accepts(Type to, Type from, ClassLoader cl, boolean exactTypeCheck) {
    if (to.equals(from)) {
      return true;
    }
    if (TypeUtils.isAnyType(to)) {
      int sort = from.getSort();
      if (sort == Type.OBJECT || sort == Type.ARRAY || TypeUtils.isPrimitive(from)) {
        return true;
      }
    }
    return InstrumentUtils.isAssignable(to, from, cl, exactTypeCheck);
  }
}
```

- The three conditions are checked in the order the specification lists them. Checking stops at the first one that holds.
- If the wildcard check fails, the code still tries `InstrumentUtils.isAssignable` as the last option. This means the conditions combine as "any of these holds".
- Null arrays and null elements are not handled specially, because the specification does not define behaviour for them.
