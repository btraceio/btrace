# Classload

Reports classes defined by class loaders. Probe the return of `defineClass` in
`java.lang.ClassLoader` and all its subclasses (so user-defined loaders are covered), take the
returned `Class`, and print its name, then the current thread's stack (where the class was
defined), then a separator line.
