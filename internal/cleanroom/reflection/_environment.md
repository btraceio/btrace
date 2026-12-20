## Environment (common to batch 9)

- Language level: Java 8. No `var`, no switch expressions, no records, no text blocks, no
  `VarHandle`, no `StackWalker`.
- Write no license header and no `@author` tag; the build adds the header. Formatting is applied
  by google-java-format afterwards.
- The class is part of a BTrace extension: a separately packaged library whose services tracing
  scripts call. Its declaration is
  `public final class <Name> extends Extension implements <Service>`, with an implicit or explicit
  public no-argument constructor. Every method of the service is implemented with `@Override`;
  private members, including private nested classes, are free; add no other non-private members.
- Import `io.btrace.core.extensions.Extension`; reach the context through `getContext()`.
- Each class gets a short Javadoc comment; the overriding methods need none. In Javadoc, write `<`
  and `>` as `&lt;` and `&gt;`.
- Only the Java standard library and the BTrace types named in the specification are available.
  From `java.lang.reflect` use only `Field` and `Modifier`. Do not use `Class.forName`, class
  loaders, method handles, or anything that starts threads.
- Write no fully qualified type name; import every type and use its simple name.
- This code runs inside other people's applications, at points where their methods are being
  traced. Throw only the exceptions the specification asks for, and do not log or print other
  than through the context.
- A class is a *JDK class* when its `getClassLoader()` is `null`; an object is of a JDK class when
  its class is.
