# Classload

Reports classes defined by class loaders. Probe the return of `defineClass` in
`java.lang.ClassLoader` and all its subclasses (so user-defined loaders are covered), take the
returned `Class`, and print its name, then the current thread's stack (where the class was
defined), then a separator line. The class name comes from `ClassInfoService`.

## Names and output text

- Injected field: `classes` (`ClassInfoService`).
- Handler: `classDefined(@Return Class<?> definedClass)`.
- First line printed: `defined class <name>`; then the stack; then the separator, a line of 40 `-` characters.
