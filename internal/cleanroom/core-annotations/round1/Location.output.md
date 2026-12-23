```java
package io.btrace.core.annotations;

import java.lang.annotation.ElementType;
import java.lang.annotation.Retention;
import java.lang.annotation.RetentionPolicy;
import java.lang.annotation.Target;

/**
 * Describes where in a probed method a handler is called. It is used as the value of {@link
 * OnMethod#location()}.
 *
 * <p>A location consists of the kind of place (see {@link Kind}), whether the handler runs before
 * or after that place (see {@link Where}) and, for some kinds, the class, method, field, type or
 * line that the instruction must involve.
 *
 * <p>The members {@link #clazz()}, {@link #method()} and {@link #field()} are compared with a name
 * found in the probed method's code. Each of them is either an exact name or a regular expression
 * enclosed in slashes, such as {@code "/java\\.io\\..*\/"}. An empty value matches nothing, so a
 * location whose kind uses one of these members must set it; {@code "/.*\/"} matches anything.
 *
 * <p>Example:
 *
 * <pre>{@code
 * @OnMethod(
 *     clazz = "com.example.Service",
 *     method = "handle",
 *     location = @Location(
 *         value = Kind.CALL,
 *         clazz = "/java\\.io\\..*\/",
 *         method = "/.*\/",
 *         where = Where.AFTER))
 * public static void afterIoCall() { ... }
 * }</pre>
 */
@Retention(RetentionPolicy.RUNTIME)
@Target(ElementType.METHOD)
public @interface Location {
  /**
   * The kind of place in the probed method where the handler is called.
   *
   * @return the kind of place; by default {@link Kind#ENTRY}, the entry into the probed method
   */
  Kind value() default Kind.ENTRY;

  /**
   * Whether the handler is called before or after the place given by {@link #value()}.
   *
   * @return before or after; by default {@link Where#BEFORE}
   */
  Where where() default Where.BEFORE;

  /**
   * The class the instruction must involve. It is used by these kinds:
   *
   * <ul>
   *   <li>{@link Kind#CALL}: the class declaring the called method;
   *   <li>{@link Kind#FIELD_GET} and {@link Kind#FIELD_SET}: the class declaring the accessed
   *       field;
   *   <li>{@link Kind#NEW}: the class of the created object;
   *   <li>{@link Kind#NEWARRAY}: the element type of the created array, such as {@code int} or
   *       {@code java.lang.String}.
   * </ul>
   *
   * <p>Names are fully qualified and use dots. The value is either an exact name or a regular
   * expression between slashes. An empty value matches nothing; {@code "/.*\/"} matches any class.
   *
   * @return the class name or pattern; empty by default
   */
  String clazz() default "";

  /**
   * The name of the called method, used by {@link Kind#CALL}. The value is either an exact name or
   * a regular expression between slashes. An empty value matches nothing; {@code "/.*\/"} matches
   * any method.
   *
   * @return the method name or pattern; empty by default
   */
  String method() default "";

  /**
   * The name of the accessed field, used by {@link Kind#FIELD_GET} and {@link Kind#FIELD_SET}. The
   * value is either an exact name or a regular expression between slashes. An empty value matches
   * nothing; {@code "/.*\/"} matches any field.
   *
   * @return the field name or pattern; empty by default
   */
  String field() default "";

  /**
   * The signature of the called method, used by {@link Kind#CALL}. It is written as in Java source
   * but without the method and parameter names, such as {@code "int (java.lang.String, long)"}. An
   * empty value matches any signature. Whether subtypes match is decided by {@link
   * OnMethod#exactTypeMatch()}.
   *
   * @return the signature; empty by default, matching any signature
   */
  String type() default "";

  /**
   * The source line number, used by {@link Kind#LINE}; {@code -1} selects all lines. The line has
   * to belong to a method that the surrounding {@link OnMethod} selects; other methods are not
   * looked at.
   *
   * @return the line number, or {@code -1} for all lines; {@code 0} by default
   */
  int line() default 0;
}
```

- In the Javadoc examples, the closing `*/` of each regex is written as `*\/`. Otherwise it would end the comment early. The rendered docs will therefore show a backslash before that slash.
- The class-level example uses `Kind.CALL` and `Where.AFTER`, which are names the specification gives. The handler body is left as `...`.
- The documentation for `line` mentions only the `-1` sentinel and the default value. The specification says nothing about what `0` means, so I didn't describe it further.
