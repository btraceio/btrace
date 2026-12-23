```java
package io.btrace.core.annotations;

/**
 * Tells whether a handler runs just before or just after the place in the probed method that a
 * {@link Location} describes.
 *
 * <p>Use it as the value of {@link Location#where()}, for example {@code @Location(value =
 * Kind.CALL, clazz = "/.*&#47;", method = "/.*&#47;", where = Where.AFTER)}.
 *
 * @see Location
 * @see Kind
 */
public enum Where {

  /**
   * The handler runs once the instruction of interest has completed.
   *
   * <p>Because the instruction has already executed, its result can be passed to the handler
   * through a parameter annotated with {@link Return}, and the time it took through a parameter
   * annotated with {@link Duration}, for those location kinds that support them.
   */
  AFTER,

  /**
   * The handler runs before the instruction of interest executes, for example before the method
   * call, the field access or the object allocation.
   *
   * <p>This is the default value of {@link Location#where()}.
   */
  BEFORE
}
```

- The class Javadoc contains a short usage example, `where = Where.AFTER`, to show where the enum is used. Inside the `{@code}` example the regex slash is written as `&#47;`. A plain `*/` there would end the comment early.
- The Javadoc says that `@Return` and `@Duration` depend on the location kind. It does not list the specific kinds, because the specification does not name them.
