```java
package io.btrace.utils;

import io.btrace.core.extensions.Extension;
import java.lang.management.ManagementFactory;
import java.lang.management.OperatingSystemMXBean;
import java.lang.management.ThreadMXBean;

/** Provides process-level numbers of the traced JVM to tracing scripts. */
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
    OperatingSystemMXBean bean = ManagementFactory.getOperatingSystemMXBean();
    if (bean instanceof com.sun.management.OperatingSystemMXBean) {
      return ((com.sun.management.OperatingSystemMXBean) bean).getProcessCpuTime();
    }
    return -1L;
  }

  @Override
  public long currentThreadCpuTime() {
    ThreadMXBean bean = ManagementFactory.getThreadMXBean();
    if (bean.isCurrentThreadCpuTimeSupported()) {
      return bean.getCurrentThreadCpuTime();
    }
    return -1L;
  }

  @Override
  public long currentThreadUserTime() {
    ThreadMXBean bean = ManagementFactory.getThreadMXBean();
    if (bean.isCurrentThreadCpuTimeSupported()) {
      return bean.getCurrentThreadUserTime();
    }
    return -1L;
  }
}
```

- The constructor is the implicit public no-argument one.
- `com.sun.management.OperatingSystemMXBean` is written out in full, so it does not clash with the imported `java.lang.management` interface. It is referenced directly; no reflection is used.
- Results from the management beans are returned unchanged. No exceptions are caught or translated, since the specification does not ask for this.
