```java
package io.btrace.core.annotations;

import java.lang.annotation.ElementType;
import java.lang.annotation.Retention;
import java.lang.annotation.RetentionPolicy;
import java.lang.annotation.Target;

/**
 * Says where in the probed method a handler is called.
 *
 * <p>This annotation is used as the value of {@link OnMethod#location()}. It names the kind of
 * instruction or event in the probed method's code (see {@link Kind}). It also says whether the
 * handler runs before or after that place (see {@link Where}). For some kinds it also names the
 * class, method, field, type or line that the instruction must involve.
 *
 * <p>The members {@link #clazz()}, {@link #method()} and {@link #field()} are compared with a name
 * found in the probed method's code. Each one is either an exact name or a regular expression
 * between slashes, such as {@code "/java\\.io\\..*&#47;"}. An empty value matches nothing.
 * Therefore a location whose kind uses one of these members must set it. Use {@code "/.*&#47;"} to
 * match anything.
 *
 * <p>Example: call the handler before every call to a method of a class in {@code java.io}.
 *
 * <pre>
 * &#64;OnMethod(
 *     clazz = "com.example.Service",
 *     method = "process",
 *     location = &#64;Location(value = Kind.CALL, clazz = "/java\\.io\\..*&#47;", method = "/.*&#47;"))
 * public static void onIoCall() {
 *   // ...
 * }
 * </pre>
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
   * @return before or after the place; by default {@link Where#BEFORE}
   */
  Where where() default Where.BEFORE;

  /**
   * The class that the instruction must involve.
   *
   * <p>The following kinds use this member:
   *
   * <ul>
   *   <li>{@link Kind#CALL}: the class that declares the called method;
   *   <li>{@link Kind#FIELD_GET} and {@link Kind#FIELD_SET}: the class that declares the field;
   *   <li>{@link Kind#NEW}: the class of the created object;
   *   <li>{@link Kind#NEWARRAY}: the element type of the created array, such as {@code int} or
   *       {@code java.lang.String}.
   * </ul>
   *
   * <p>Names are fully qualified and use dots. The value is either an exact name or a regular
   * expression between slashes. An empty value matches nothing.
   *
   * @return the class name or pattern; empty by default
   */
  String clazz() default "";

  /**
   * The name of the called method, used by {@link Kind#CALL}.
   *
   * <p>The value is either an exact name or a regular expression between slashes. An empty value
   * matches nothing.
   *
   * @return the method name or pattern; empty by default
   */
  String method() default "";

  /**
   * The name of the accessed field, used by {@link Kind#FIELD_GET} and {@link Kind#FIELD_SET}.
   *
   * <p>The value is either an exact name or a regular expression between slashes. An empty value
   * matches nothing.
   *
   * @return the field name or pattern; empty by default
   */
  String field() default "";

  /**
   * The signature of the called method, used by {@link Kind#CALL}.
   *
   * <p>The signature is written as in Java source, without the method name and the parameter
   * names. An example is {@code "int (java.lang.String, long)"}. An empty value matches any
   * signature. Whether subtypes match is decided by {@link OnMethod#exactTypeMatch()}.
   *
   * @return the signature of the called method; empty by default, which matches any signature
   */
  String type() default "";

  /**
   * The source line number, used by {@link Kind#LINE}.
   *
   * <p>Use {@code -1} to match all lines. The line has to belong to a method that the
   * surrounding {@link OnMethod} selects. Other methods are not looked at.
   *
   * @return the line number, or {@code -1} for all lines; {@code 0} by default
   */
  int line() default 0;
}
```

- The class Javadoc includes a usage example. It is written in a plain `<pre>` block with `&#64;` in place of `@`, as the environment requires. The closing slash of each regex is written as `&#47;` so that `*/` does not end the comment early. The same escape is used in the class description.
- The Javadoc links to the constants `Kind.ENTRY`, `CALL`, `FIELD_GET`, `FIELD_SET`, `NEW`, `NEWARRAY` and `LINE`, and to `Where.BEFORE`. I assumed these constants exist, because the specification names them.
- For `line`, the Javadoc states the default value `0` and makes no claim about what `0` means. The specification does not say.
