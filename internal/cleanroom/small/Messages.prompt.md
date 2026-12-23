Write the Java source file for the class `io.btrace.core.Messages` described by the specification below.

# Messages

Package `io.btrace.core`.

## Role

Looks up the user-facing texts of BTrace (compiler errors, verifier errors, usage help) in the
resource bundle `io.btrace.core.messages` (the file `io/btrace/core/messages.properties` next to
the class).

## Declaration

`public final class Messages` with a private constructor (no instances) and two methods:

| Member | Behaviour |
|---|---|
| `public static String get(String key)` | the bundle's text for `key`; an unknown key throws `java.util.MissingResourceException` |
| `public static String format(String key, Object... args)` | `get(key)` passed through `java.text.MessageFormat.format` with `args` |

The bundle is loaded once, when the class is initialized, for the JVM's default locale and with
the class loader that loaded `Messages` (not the thread's context class loader, and not the
system class loader: BTrace classes may live in a loader of their own).

## Acceptance

`CoreSmallClassesCharacterizationTest` in `btrace-core` (`messagesReadTheCoreBundle`,
`messagesFormatUsesMessageFormat`, `messagesShape`), and every compiler test that checks an error
text.

## Environment (common to batch 4)

- Language level: Java 8. No `var`, no switch expressions, no records, no text blocks.
- Write no license header and no `@author` tag; the build adds the header. Formatting is applied
  by google-java-format afterwards.
- The package of each class is given in its specification. Other code calls these classes, so
  every public, protected and package-private declaration listed is exact. Private members are
  free; add no other non-private members.
- Each public type and each public or protected member gets a short Javadoc comment. In Javadoc
  code examples, never start a line with `@`.
- Only the Java standard library is available (including `javax.tools` for the compiler class).
