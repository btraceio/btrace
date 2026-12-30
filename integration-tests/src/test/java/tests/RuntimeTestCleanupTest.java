/*
 * Copyright (c) 2026, Jaroslav Bachorik <j.bachorik@btrace.io>.
 * All rights reserved.
 *
 * Licensed under the Apache License, Version 2.0 (the "License");
 * you may not use this file except in compliance with the License.
 * You may obtain a copy of the License at
 *
 *     https://www.apache.org/licenses/LICENSE-2.0
 *
 * Unless required by applicable law or agreed to in writing, software
 * distributed under the License is distributed on an "AS IS" BASIS,
 * WITHOUT WARRANTIES OR CONDITIONS OF ANY KIND, either express or implied.
 * See the License for the specific language governing permissions and
 * limitations under the License.
 */
package tests;

import static org.junit.jupiter.api.Assertions.assertEquals;
import static org.junit.jupiter.api.Assertions.assertFalse;
import static org.junit.jupiter.api.Assertions.assertThrows;
import static org.junit.jupiter.api.Assertions.assertTrue;

import java.util.ArrayList;
import java.util.List;
import org.junit.jupiter.api.AfterAll;
import org.junit.jupiter.api.BeforeAll;
import org.junit.jupiter.api.Test;
import tests.harness.Completion;
import tests.harness.TargetRegistry;

/** What {@link RuntimeTest} does when a test fails before its own shutdown code runs. */
public class RuntimeTestCleanupTest extends RuntimeTest {
  private static final List<Process> ABANDONED = new ArrayList<>();

  @BeforeAll
  public static void setup() {
    classSetup();
  }

  /** The tests below abandon their targets, so only the harness can have destroyed them. */
  @AfterAll
  public static void abandonedTargetsAreGone() {
    assertEquals(3, ABANDONED.size(), "every test must have abandoned a target");
    for (Process process : ABANDONED) {
      assertFalse(process.isAlive(), "the harness left an abandoned target running");
    }
  }

  @Test
  public void failedAttachLeavesNoTarget() {
    assertThrows(
        NullPointerException.class,
        () ->
            testDynamic(
                "resources.Main",
                "no/such/Script.java",
                Completion.untilContains("never"),
                (stdout, stderr, retcode, jfrFile) -> {}));
    abandon("testDynamic target");
  }

  @Test
  public void failedOnelinerAttachLeavesNoTarget() {
    assertThrows(
        NullPointerException.class,
        () ->
            testDynamicOneliner(
                "resources.Main",
                null,
                Completion.untilContains("never"),
                (stdout, stderr, retcode, jfrFile) -> {}));
    abandon("testDynamicOneliner target");
  }

  @Test
  public void unstoppedTestAppLeavesNoTarget() throws Exception {
    launchTestApp("resources.Main").getPid();
    abandon("TestApp target");
  }

  @Test
  public void earlyExitReportsBothStreams() throws Exception {
    TestApp app = launchTestApp("resources.EarlyExitTarget");
    String message = assertThrows(IllegalStateException.class, app::getPid).getMessage();
    assertTrue(message.contains("early-exit stdout"), message);
    assertTrue(message.contains("early-exit stderr"), message);
  }

  /** Remembers the one live target, which must carry the label of the method that started it. */
  private static void abandon(String label) {
    List<Process> found = new ArrayList<>();
    for (TargetRegistry.Snapshot snapshot : TargetRegistry.liveTargets()) {
      if (label.equals(snapshot.getLabel())) {
        found.add(snapshot.getProcess());
      }
    }
    assertEquals(1, found.size(), "live processes labelled '" + label + "'");
    ABANDONED.addAll(found);
  }
}
