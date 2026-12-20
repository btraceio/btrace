package btrace;

import io.btrace.core.annotations.BTrace;
import io.btrace.core.annotations.Injected;
import io.btrace.core.annotations.OnMethod;
import io.btrace.utils.TextService;

import static io.btrace.core.BTraceUtils.exit;
import static io.btrace.BTrace.println;

@BTrace
public class ExtensionLifecycleTest {
  private static boolean exited = false;

  @Injected private static TextService text;

  @OnMethod(clazz = "resources.Main", method = "callB")
  public static void onCallB() {
    println("extension callB (" + text.toHexString(255) + ")");
    if (!exited) {
      exited = true;
      exit();
    }
  }
}
