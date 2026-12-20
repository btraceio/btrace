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
