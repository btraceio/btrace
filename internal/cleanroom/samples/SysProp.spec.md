# SysProp

Shows that a script may trace JDK classes and also call into them from its handlers. On entry to
`java.lang.System.getProperty(String)`, print one line with the property name and its value, read through
`SystemPropertiesService`. The class comment explains that this does not recurse forever,
because BTrace does not run probes inside a handler.

## Names and output text

- Injected field: `properties` (`SystemPropertiesService`).
- Handler: `propertyRequested(String key)`.
- Line printed: `system property <key> = <value>`.
