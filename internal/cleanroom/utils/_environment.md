## Environment (common to batch 8)

- Language level: Java 8. No `var`, no switch expressions, no records, no text blocks, no
  `StackWalker`.
- Write no license header and no `@author` tag; the build adds the header. Formatting is applied
  by google-java-format afterwards.
- The class is part of a BTrace extension: a separately packaged library whose services tracing
  scripts call. Its declaration is
  `public final class <Name> extends Extension implements <Service>`, with an implicit or explicit
  public no-argument constructor. Every method of the service is implemented with `@Override`;
  private members are free; add no other non-private members.
- Import `io.btrace.core.extensions.Extension`; reach the context through `getContext()`.
- Each class gets a short Javadoc comment; the overriding methods need none. In Javadoc, write `<`
  and `>` as `&lt;` and `&gt;`.
- Only the Java standard library and the BTrace types named in the specification are available.
  Do not use `java.lang.reflect`, `Class.forName`, class loaders, or anything that starts threads.
- This code runs inside other people's applications, at points where their methods are being
  traced. Throw only the exceptions the specification asks for, and do not log or print other
  than through the context.
- "Line" means text followed by the platform line separator, `System.lineSeparator()`.
- A class is a *JDK class* when `getClass().getClassLoader()` of an object, or
  `getClassLoader()` of a class, is `null`.
