# SysProp

Shows that a script may trace JDK classes and also call into them from its handlers. On entry to
`java.lang.System.getProperty(String)`, print the property name, then its value, read through the
BTrace system-property function. The class comment explains that this does not recurse forever,
because BTrace does not run probes inside a handler.
