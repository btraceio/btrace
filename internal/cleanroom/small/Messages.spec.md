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
