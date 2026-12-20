# ThreadCounterBean

Publishes script state as a JMX MBean attribute. A `@Property` `long` field `count` is incremented
on entry to `java.lang.Thread.start()`; every 2 seconds, print its value.

The class comment explains:

- while the script runs, a JMX client such as JConsole or VisualVM connected to the traced JVM
  shows the attribute;
- the `btrace-jmx` extension is required. It is part of the BTrace distribution, but since it uses
  reflection on the script's fields, the permission policy of the traced JVM has to allow it
  first, with `btracex policy set --allowExtensions btrace-jmx`;
- the MBean's object name is `btrace:name=<name>`. `<name>` is the script's `@BTrace(name = ...)`
  when given, else the class name of the loaded script. Unregistration happens when the script
  exits.
