package traces.issues;

import static io.btrace.BTrace.println;
import static io.btrace.BTrace.str;

import io.btrace.core.annotations.*;
import io.btrace.core.extensions.Permission;
import io.btrace.statsd.Statsd;

@BTrace
class BTRACE256 {
  @Injected
  private Statsd sd;

  @OnMethod(clazz = "/.*\\.BTRACE256/", method = "doStuff")
  void entry(@ProbeMethodName(fqn = true) String probeMethod) {
    println(probeMethod);
  }

  @OnMethod(
      clazz = "/.*\\.BTRACE256/",
      method = "doStuff",
      location = @Location(value = Kind.RETURN))
  void exit(@ProbeMethodName(fqn = true) String probeMethod, @Duration long duration) {
    println(probeMethod + " took " + str(duration));
    sd.increment("my.metric.b", "regular,distribution:gaussian");
  }
}
