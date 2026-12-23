# ArgArray

Shows matching by regular expression and receiving the arguments as an array. Trace every method
whose name starts with `read` in every class of the `java.io` package, whatever its parameters,
with one handler that takes the arguments as `AnyType[]`. On each call print the traced class
name, the method name and the argument array (each on its own output line).

## Names and output text

- Handler: `readCalled(@ProbeClassName String probedClass, @ProbeMethodName String probedMethod,
  AnyType[] arguments)`.
- It prints `class: <probedClass>`, then `method: <probedMethod>`, then the argument array with
  `printArray`.
