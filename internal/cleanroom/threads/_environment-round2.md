## Environment (common to batch 7)

- Language level: Java 8. No `var`, no switch expressions, no records, no text blocks, no
  `StackWalker`.
- Write no license header and no `@author` tag; the build adds the header. Formatting is applied
  by google-java-format afterwards.
- The class is part of a BTrace extension: a separately packaged library whose services tracing
  scripts call. Every declaration listed in a specification is exact; private members are free;
  add no other non-private members.
- Each class and each listed method gets a short Javadoc comment. In Javadoc, write `<` and `>`
  as `&lt;` and `&gt;`, and do not use `@throws` for exceptions the method does not declare.
- Only the Java standard library and the BTrace types named in the specification are available.
- This code runs inside other people's applications, at points where their methods are being
  traced. It must not throw an exception the specification does not ask for, must not start
  threads, take locks (other than what the JDK calls named here do internally), log, or print.
- "Line" below means text followed by the platform line separator, `System.lineSeparator()`.
  "An empty line" is the line separator alone.

### Names

The specification gives a `## Names` section: the names of the class's constants, fields, nested
types and private methods, and of some local variables. Use those names exactly. Do not add
constants, fields, nested types or private methods it does not name. Any other name (another
local variable, a parameter of a private or overriding method) you choose yourself. Do not take
names from any existing version of the class.
