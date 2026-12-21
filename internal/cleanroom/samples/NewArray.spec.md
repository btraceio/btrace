# NewArray

Shows array-creation probes. Count every `char` array created anywhere (in all methods of all
classes), using a `Kind.NEWARRAY` probe for element type `char` whose handler also takes the
traced class and method names and the two array parameters. Keep the count in a `volatile long`
field, and every 2 seconds print the count. Comments point out that the class and method patterns
can be narrowed to the reader's own code, and that the array type and dimension parameters must
come in that order.

## Names and output text

- Field: `charArrays` (`volatile long`).
- Handlers: `charArrayCreated(@ProbeClassName String probedClass, @ProbeMethodName String
  probedMethod, String arrayType, int dimensions)` and `reportCount()` (the timer).
- Line printed: `char arrays created so far: <charArrays>`.
