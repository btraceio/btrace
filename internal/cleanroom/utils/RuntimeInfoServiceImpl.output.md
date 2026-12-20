```java
package io.btrace.utils;

import com.sun.management.OperatingSystemMXBean;
import io.btrace.core.extensions.Extension;
import java.lang.management.ManagementFactory;
import java.lang.management.ThreadMXBean;

/** Process-level numbers of the traced JVM, obtained from the platform management beans. */
public final class RuntimeInfoServiceImpl extends Extension implements RuntimeInfoService {

  @Override
  public int getpid() {
    long pid = getContext().processId();
    if (pid < 0 || pid > Integer.MAX_VALUE) {
      return -1;
    }
    return (int) pid;
  }

  @Override
  public int availableProcessors() {
    return Runtime.getRuntime().availableProcessors();
  }

  @Override
  public long vmUptime() {
    return ManagementFactory.getRuntimeMXBean().getUptime();
  }

  @Override
  public long vmStartTime() {
    return ManagementFactory.getRuntimeMXBean().getStartTime();
  }

  @Override
  public double systemLoadAverage() {
    return ManagementFactory.getOperatingSystemMXBean().getSystemLoadAverage();
  }

  @Override
  public long processCPUTime() {
    Object os = ManagementFactory.getOperatingSystemMXBean();
    if (os instanceof OperatingSystemMXBean) {
      return ((OperatingSystemMXBean) os).getProcessCpuTime();
    }
    return -1L;
  }

  @Override
  public long currentThreadCpuTime() {
    ThreadMXBean threads = ManagementFactory.getThreadMXBean();
    if (threads.isCurrentThreadCpuTimeSupported()) {
      return threads.getCurrentThreadCpuTime();
    }
    return -1L;
  }

  @Override
  public long currentThreadUserTime() {
    ThreadMXBean threads = ManagementFactory.getThreadMXBean();
    if (threads.isCurrentThreadCpuTimeSupported()) {
      return threads.getCurrentThreadUserTime();
    }
    return -1L;
  }
}
```

- The constructor is left implicit, since the class needs no state of its own.
- `systemLoadAverage()` calls the method straight on the bean returned by `ManagementFactory`. That way the `java.lang.management.OperatingSystemMXBean` type never has to be written.
- `processCPUTime()` stores the bean in an `Object` variable before the `instanceof` check against the imported `com.sun.management` type.
- If the bean's `getProcessCpuTime()` itself reports -1, that value is passed through as it is.
- A pid of exactly `Integer.MAX_VALUE` is still returned unchanged. Only negative values, or values too large for an `int`, become -1.
