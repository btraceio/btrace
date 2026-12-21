package btrace;

import io.btrace.core.annotations.BTrace;
import io.btrace.core.annotations.OnTimer;

import static io.btrace.BTrace.println;

/**
 * Timer probe for the fat agent built from the published Gradle plugin markers (Issue 884).
 *
 * Uses the core DSL only: that agent has no extensions installed, so a probe that calls
 * BTraceUtils methods whose replacements live in extensions is refused there.
 */
@BTrace
public class FatAgentTimerTest {
  @OnTimer(500)
  public static void ontimer() {
    println("timer");
  }
}
