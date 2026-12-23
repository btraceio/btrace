# ArgumentTypes

Package `io.btrace.instr`. Declared `final class ArgumentTypes` (package-private), not
instantiable (a private constructor).

Decides whether the parameter list of a probe handler can accept the values BTrace has for an
instrumented call site.

## Method

`static boolean isAssignable(Type[] to, Type[] from, ClassLoader cl, boolean exactTypeCheck)`:
`to` are the handler's parameter types, `from` the types of the values available, position by
position.

- Lists of different lengths: `false`.
- Otherwise every position must accept its value, and then the result is `true`. A position
  accepts its value when any of these holds:
  1. `to[i]` equals `from[i]`;
  2. `to[i]` is the wildcard type (`TypeUtils.isAnyType`) and `from[i]` is an object type, an
     array type or a primitive type (`Type.getSort()` is `Type.OBJECT` or `Type.ARRAY`, or
     `TypeUtils.isPrimitive`). This holds whatever `exactTypeCheck` is;
  3. `InstrumentUtils.isAssignable(to[i], from[i], cl, exactTypeCheck)` is true.
- Empty lists: `true`.

## Tests that must pass

`btrace-agent`: `ValueBytecodeCharacterizationTest` (through `InstrumentUtils.isAssignable(Type[],
Type[], ClassLoader, boolean)`, which delegates to this method) and the instrumentation tests.
