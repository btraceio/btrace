# ThreadCounter

Publishes a jvmstat performance counter. A `@Export` `long` field is incremented on entry
to `java.lang.Thread.start()`. Every 2 seconds, print the field's value, and then the same value
read back through the injected `io.btrace.jvmstat.PerfCounters` service from the counter
`btrace.ThreadCounter.threadsStarted`.

The class comment explains:

- an exported field becomes the counter `btrace.<class name>.<field name>`, where the class name
  is the internal one, so a script in a package gets slashes (`btrace.com/example/X.count`);
- the `btrace-jvmstat` extension is required. It is part of the BTrace distribution, but since it
  accesses JDK-internal performance data, the permission policy of the traced JVM has to allow it
  first, with `btracex policy set --allowExtensions btrace-jvmstat`;
- the counter can be read from outside with `jcmd <pid> PerfCounter.print`.

## Names and output text

- Fields: `threadsStarted` (the `@Export` `long`), `counters` (the injected `PerfCounters`).
- Handlers: `threadStarting(@Self Thread thread)` and `report()` (the timer).
- Lines printed: `threads started: <threadsStarted>` and
  `threads started (perf counter): <value read back>`.
