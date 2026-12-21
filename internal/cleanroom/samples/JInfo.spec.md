# JInfo

Works like the JDK's `jinfo` tool, all in the static initializer: print a heading and the system
properties of the traced JVM, a heading and its JVM arguments (flags), a heading and its
environment variables; then exit the script with status 0.

## Names and output text

- Injected fields: `properties` (`SystemPropertiesService`), `environment` (`EnvironmentService`).
- Headings, each on its own line: `--- system properties ---`, `--- JVM arguments ---`,
  `--- environment variables ---`.
