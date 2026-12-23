Write the Java source file for the class `io.btrace.DslStrings` described by the specification below.

# DslStrings

Package `io.btrace`. Declaration: `final class DslStrings`, with a private no-argument
constructor and the three static methods below. Tracing scripts use them to turn values into
text that is safe to produce while the traced application is running.

## Safety rule

Calling `toString()` on an application object runs the application's code inside a tracing
point, which may have side effects, take locks or fail. Text for such objects is therefore built
without running any of their code. Only objects whose class the bootstrap class loader defined
(JDK classes such as `java.lang.Integer` or `java.util.ArrayList`; their
`getClass().getClassLoader()` returns `null`) are trusted to describe themselves.

## `static String str(Object value)`

Rules, checked in this order:

| Input | Result |
|---|---|
| `null` | the four characters `null` |
| a `java.lang.String` | that same string |
| an object of a bootstrap-loaded class | its `toString()`. If that call throws a `NullPointerException`, the result is `null` (the text) instead; any other exception propagates. |
| an enum constant whose class is not bootstrap-loaded | the constant's `name()` (final in `java.lang.Enum`, so no application code runs) |
| any other object | the same text as `identityStr(value)` |

Arrays are objects like any other here: an array of a JDK element type is bootstrap-loaded and
gets the JDK's `toString()`; this method does not list array elements.

## `static String str(Object[] values)`

- `null` gives `null` (the text).
- Otherwise: an opening square bracket, then the elements converted with `str(Object)` and
  separated by a comma followed by one space, then a closing square bracket. An empty array
  gives `[]`. Examples: `{1, "a", null}` gives `[1, a, null]`.
- Nested arrays are not expanded; each element goes through `str(Object)`.

## `static String identityStr(Object value)`

- `null` gives `null` (the text).
- Otherwise the fully qualified binary class name of the object (what `Class.getName()` returns,
  so `$` for nested classes and `[L...;` forms for arrays), an at sign, and the lowercase
  hexadecimal form, without leading zeros, of `System.identityHashCode(value)`. No application
  code runs.

## Acceptance

`DslStringsTest` in `btrace-core`.

## Environment (common to batch 6)

- Language level: Java 8. No `var`, no switch expressions, no records, no text blocks, no
  `StackWalker`.
- Write no license header and no `@author` tag; the build adds the header. Formatting is applied
  by google-java-format afterwards.
- Both classes are in package `io.btrace` and are package-private helpers of the public class
  `io.btrace.BTrace`, the flat API that tracing scripts call. Every declaration listed in a
  specification is exact; private members are free; add no other non-private members.
- Each class and each listed method gets a short Javadoc comment.
- Only the Java standard library is available.
- This code runs inside other people's applications, at points where their methods are being
  traced. It must never throw an exception the specification does not ask for, must not
  allocate more than it needs, and must not start threads, take locks, log, or print.
