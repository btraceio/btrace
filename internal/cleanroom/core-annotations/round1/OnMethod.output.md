```java
package io.btrace.core.annotations;

import java.lang.annotation.ElementType;
import java.lang.annotation.Retention;
import java.lang.annotation.RetentionPolicy;
import java.lang.annotation.Target;

/**
 * Marks a handler that the BTrace agent inserts into methods of the traced application.
 *
 * <p>The annotation selects the classes ({@link #clazz()}) and the methods within them ({@link
 * #method()}, optionally narrowed by {@link #type()}). Through {@link #location()} it also selects
 * the place inside each selected method where the handler is called. A method selected this way is
 * called the <em>probed method</em>.
 *
 * <p>The handler's parameters receive the values that the location's {@link Kind} provides. Each
 * {@link Kind} constant describes which values these are, and which parameter annotations (such as
 * {@link Self}, {@link Return} or {@link Duration}) can be used to request them.
 *
 * <p>Example:
 *
 * <pre>{@code
 * @OnMethod(clazz = "java.util.ArrayList", method = "add")
 * public static void onAdd(@Self Object list, Object element) {
 *   // ...
 * }
 * }</pre>
 */
@Retention(RetentionPolicy.RUNTIME)
@Target(ElementType.METHOD)
public @interface OnMethod {
  /**
   * Selects the classes to instrument.
   *
   * <p>The value takes one of these forms:
   *
   * <ul>
   *   <li>a fully qualified class name, such as {@code java.util.ArrayList};
   *   <li>a regular expression between slashes, such as {@code /java\\.util\\..*Map/}, which is
   *       matched against the fully qualified class name;
   *   <li>{@code @} followed by the fully qualified name of an annotation, which selects every
   *       class carrying that annotation. The annotation name may itself be given as a regular
   *       expression between slashes;
   *   <li>{@code +} followed by the fully qualified name of a class or interface, which selects
   *       that type itself and every class that extends or implements it, directly or indirectly.
   * </ul>
   *
   * @return the class selector
   */
  String clazz();

  /**
   * Selects methods of the selected classes.
   *
   * <p>The value is a method name, a regular expression between slashes, or {@code @} followed by
   * the fully qualified name of an annotation carried by the methods to select. An empty value (the
   * default) selects every method. The single character {@code #} selects the method whose name is
   * the same as the handler's name.
   *
   * <p>Constructors are named {@code <init>} and static initializers are named {@code <clinit>}.
   *
   * @return the method selector; empty for every method
   */
  String method() default "";

  /**
   * Controls how strictly types are compared for this handler.
   *
   * <p>This setting governs every type comparison the agent makes for the handler: the types
   * written in {@link #type()} and in {@link Location#type()} against the actual signature of the
   * method, and the handler's parameter types against the values they are to receive.
   *
   * <p>When {@code false} (the default), a type also accepts its subtypes. When {@code true}, only
   * identical types match.
   *
   * @return {@code true} to require identical types, {@code false} to also accept subtypes
   */
  boolean exactTypeMatch() default false;

  /**
   * Restricts the selection to methods with this signature.
   *
   * <p>The signature is written like a Java method declaration without the method name, the
   * parameter names and the throws clause. For example, the method {@code public String find(int
   * id, String name)} is selected by {@code "java.lang.String (int, java.lang.String)"}.
   *
   * <p>An empty value (the default) accepts any signature. Whether subtypes are accepted is
   * controlled by {@link #exactTypeMatch()}.
   *
   * @return the method signature; empty for any signature
   */
  String type() default "";

  /**
   * The place within the probed method where the handler is called.
   *
   * <p>The default is the entry of the method. See {@link Location} and {@link Kind} for the
   * available places and the values each of them provides to the handler.
   *
   * @return the location within the probed method
   */
  Location location() default @Location;

  /**
   * Ties the handler to the instrumentation level.
   *
   * <p>The handler only runs while the current instrumentation level satisfies the given {@link
   * Level} expression, for example {@code @Level(">1")}. The default is satisfied at any level.
   *
   * <p>Handlers that work together, such as an entry handler and a return handler that share data,
   * should use compatible levels, so that one does not run while the other does not.
   *
   * @return the level expression under which the handler runs
   * @since 1.3.4
   */
  Level enableAt() default @Level;
}
```

- The class Javadoc has a short `ArrayList.add` example inside `<pre>{@code ...}</pre>`. Javadoc text that starts with `@` is wrapped in `{@code}` so it is not read as a block tag.
- `<init>` and `<clinit>` sit inside `{@code}` so that HTML does not swallow them.
- No regex example contains the sequence that would end the comment early.
- I used `@since 1.3.4` only on `enableAt`, as the specification says.
