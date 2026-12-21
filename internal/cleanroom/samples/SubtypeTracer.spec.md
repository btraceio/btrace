# SubtypeTracer

Shows subtype matching with a `+` class pattern. On entry to `run()` of every implementation of
`java.lang.Runnable`, print the traced class and method name, in the form below.

## Names and output text

- Handler: `runEntered(@ProbeClassName String probedClass, @ProbeMethodName String probedMethod)`.
- Line printed: `entering <probedClass>.<probedMethod>`.
