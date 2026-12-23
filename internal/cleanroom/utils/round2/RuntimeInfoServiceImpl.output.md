```java
package io.btrace.utils;

import io.btrace.core.extensions.Extension;
import java.lang.management.ManagementFactory;
import java.lang.management.OperatingSystemMXBean;
import java.lang.management.ThreadMXBean;

/** Reports process-level numbers of the traced JVM to tracing scripts. */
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
    if (bean instanceof com.sun.management.OperatingSystemMXBean) { // fqn: same simple name as java.lang.management.OperatingSystemMXBean
      return ((com.sun.management.OperatingSystemMXBean) bean).getProcessCpuTime(); // fqn: same simple name as java.lang.management.OperatingSystemMXBean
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

- The constructor is left implicit. The class has no fields; every bean is fetched inside the method that uses it, each time that method is called.
- For `getpid()`, a value of `-1` (or any other negative value) and any value above `Integer.MAX_VALUE` both return -1.
- The CPU-time and load-average methods pass the bean's values through unchanged. For example, `getProcessCpuTime()` returning -1 or a negative load average is returned as is.
- No exceptions are caught or thrown on purpose. Anything the management API throws (for example `UnsupportedOperationException`) is left to propagate, since the specification gives no fallback for it.
