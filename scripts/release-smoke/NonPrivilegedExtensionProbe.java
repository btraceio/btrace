import io.btrace.core.annotations.BTrace;
import io.btrace.core.annotations.Injected;
import io.btrace.core.annotations.OnMethod;
import io.btrace.utils.TextService;

import static io.btrace.BTrace.println;

@BTrace
public class NonPrivilegedExtensionProbe {
  @Injected private static TextService text;

  @OnMethod(clazz = "OrderService", method = "processOrder")
  public static void onOrder() {
    // The line goes through the injected service on purpose: the suffix is computed by it, so the
    // asserted line is printed only when the service resolved, which is exactly the failure the
    // embedded-extension leg exists to catch.
    println("release-smoke: non-privileged extension (" + text.toHexString(255) + ")");
  }
}
