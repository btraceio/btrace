# RuntimeInfoServiceImpl

Package `io.btrace.utils`. Implements `RuntimeInfoService`.

Process-level numbers of the JVM being traced, for tracing scripts.

## Types it uses

```java
package io.btrace.core.extensions;

public abstract class Extension implements AutoCloseable {
  /** The context of the script this extension instance serves; never null once in use. */
  protected final ExtensionContext getContext();
  // other members are not used here
}

public interface ExtensionContext {
  /** Sends one line of text to the user's console (a line separator is added). */
  void send(String line);

  /** Sends a protocol message to the user's console. */
  void send(ClientMessage message);

  /** The traced JVM's process id, or -1 if it cannot be determined. */
  long processId();

  // other members are not used here
}
```

```java
package io.btrace.utils;

/**
 * Process-level numbers of the traced JVM: no names, paths or contents, so no permission beyond
 * messaging.
 */
public interface RuntimeInfoService {
  /** The traced JVM's process id, or -1 if unknown. */
  int getpid();

  /** {@link Runtime#availableProcessors}. */
  int availableProcessors();

  /** Milliseconds since the JVM started. */
  long vmUptime();

  /** When the JVM started, in milliseconds since the epoch. */
  long vmStartTime();

  /** How many tasks were runnable or waiting, averaged over one minute as the operating system reports it; negative if it does not. */
  double systemLoadAverage();

  /** Nanoseconds of processor time the whole JVM process has consumed so far; -1 if the JVM cannot tell. */
  long processCPUTime();

  /** CPU time used by the current thread in nanoseconds, or -1 if unavailable. */
  long currentThreadCpuTime();

  /** User-mode CPU time used by the current thread in nanoseconds, or -1 if unavailable. */
  long currentThreadUserTime();
}
```

(The interface's own annotations are left out here; they do not affect the implementation.)

## Names

`java.lang.management.OperatingSystemMXBean` and `com.sun.management.OperatingSystemMXBean` have
the same simple name. Import `com.sun.management.OperatingSystemMXBean` and never write the
`java.lang.management` one: call methods directly on the result of
`ManagementFactory.getOperatingSystemMXBean()`, or hold it in a variable of type `Object`. Write
no fully qualified type name anywhere; import every type and use its simple name.

## Methods

Obtain any `java.lang.management` bean inside the method that needs it, when it is called; keep
no bean in a field or a static initialiser, and do not call
`ManagementFactory.getPlatformMBeanServer()`.

- `getpid()`: `getContext().processId()` as an `int`; -1 when that is negative or does not fit in
  an `int`.
- `availableProcessors()`: `Runtime.getRuntime().availableProcessors()`.
- `vmUptime()` and `vmStartTime()`: `getUptime()` and `getStartTime()` of
  `ManagementFactory.getRuntimeMXBean()`.
- `systemLoadAverage()`: `getSystemLoadAverage()` of
  `ManagementFactory.getOperatingSystemMXBean()`.
- `processCPUTime()`: when the operating-system bean is a
  `com.sun.management.OperatingSystemMXBean`, its `getProcessCpuTime()`; otherwise -1.
- `currentThreadCpuTime()` and `currentThreadUserTime()`: when
  `ManagementFactory.getThreadMXBean().isCurrentThreadCpuTimeSupported()`, the bean's
  `getCurrentThreadCpuTime()` / `getCurrentThreadUserTime()` (which are -1 when measurement is
  switched off); otherwise -1. Never switch measurement on.

## Acceptance

`RuntimeInfoServiceImplTest` in `btrace-extensions/btrace-utils`.