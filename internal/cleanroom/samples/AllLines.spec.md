# AllLines

Shows line probes. Every time execution reaches a source line in any method of
`java.lang.Thread`, print the traced class name, method name and line number, in the form
below. Use one `Kind.LINE` probe that covers every line. The class comment
should tell the reader that a specific line number can be given instead, to fire only there.

## Names and output text

- Handler: `lineReached(@ProbeClassName String probedClass, @ProbeMethodName String probedMethod,
  int lineNumber)`.
- Each line printed: `<probedClass>.<probedMethod> at line <lineNumber>`, for example
  `java.lang.Thread.run at line 42`.
