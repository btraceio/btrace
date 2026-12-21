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
package io.btrace.client;

import static org.junit.jupiter.api.Assertions.assertEquals;
import static org.junit.jupiter.api.Assertions.assertTrue;

import io.btrace.core.Messages;
import java.io.ByteArrayOutputStream;
import java.io.File;
import java.io.IOException;
import java.io.InputStream;
import java.nio.charset.StandardCharsets;
import java.util.ArrayList;
import java.util.Arrays;
import java.util.List;
import java.util.concurrent.TimeUnit;
import org.junit.jupiter.api.Test;

/**
 * Pins down how the {@code btrace} command line ({@code io.btrace.client.Main}) reads its options:
 * which argument it takes as the target JVM, and which mistakes end in the usage text or an error.
 * Each case runs {@code main} in a child JVM, stopping before any attach because the named target
 * JVM does not exist. Written against the code as it stands, ahead of the clean-room rewrite
 * recorded in internal/cleanroom/cli-args.
 */
class ClientCommandLineCharacterizationTest {

  private static final String NO_VM = "NoSuchVmForCharacterization";

  private static final class Run {
    final int exit;
    final String out;

    Run(int exit, String out) {
      this.exit = exit;
      this.out = out;
    }
  }

  private static Run btrace(String... args) throws IOException, InterruptedException {
    List<String> cmd = new ArrayList<>();
    cmd.add(new File(new File(System.getProperty("java.home"), "bin"), "java").getPath());
    cmd.add("-cp");
    cmd.add(System.getProperty("java.class.path"));
    cmd.add(Main.class.getName());
    cmd.addAll(Arrays.asList(args));
    Process p = new ProcessBuilder(cmd).redirectErrorStream(true).start();
    p.getOutputStream().close();
    String out = read(p.getInputStream());
    assertTrue(p.waitFor(120, TimeUnit.SECONDS), "btrace did not finish");
    return new Run(p.exitValue(), out);
  }

  private static String read(InputStream in) throws IOException {
    ByteArrayOutputStream buf = new ByteArrayOutputStream();
    byte[] b = new byte[8192];
    int n;
    while ((n = in.read(b)) != -1) {
      buf.write(b, 0, n);
    }
    return buf.toString(StandardCharsets.UTF_8.name());
  }

  private static void assertUsage(Run r) {
    assertEquals(1, r.exit, r.out);
    assertTrue(r.out.contains(Messages.get("btrace.usage").split("\n")[0]), r.out);
  }

  /** The lookup of the target failed for exactly {@code target}. */
  private static void assertTarget(Run r, String target) {
    assertEquals(1, r.exit, r.out);
    assertTrue(
        r.out.contains("Unable to find JVM with either PID or name: " + target + "\n")
            || r.out.contains("Unable to find JVM with either PID or name: " + target + "\r\n"),
        r.out);
  }

  @Test
  void fewerThanTwoArgumentsPrintUsage() throws Exception {
    assertUsage(btrace());
    assertUsage(btrace(NO_VM));
  }

  @Test
  void theFirstNonOptionIsTheTarget() throws Exception {
    assertTarget(btrace(NO_VM, "Probe.java"), NO_VM);
    assertTarget(
        btrace(
            "-p",
            "2021",
            "-cp",
            "lib",
            "-u",
            "-o",
            "out.txt",
            "-d",
            "dump",
            "-statsd",
            "h:1",
            "-host",
            "localhost",
            "-x",
            NO_VM,
            "Probe.java",
            "a1"),
        NO_VM);
    assertTarget(btrace("-classpath", "lib", NO_VM, "Probe.java"), NO_VM);
  }

  @Test
  void emptyArgumentsAreSkipped() throws Exception {
    assertTarget(btrace("", "-u", "", NO_VM, "Probe.java"), NO_VM);
  }

  @Test
  void anOptionAsTheLastArgumentPrintsUsage() throws Exception {
    assertUsage(btrace("-u", "-p"));
    assertUsage(btrace("-p", "2021", "-u"));
  }

  @Test
  void aPortThatIsNotANumberPrintsUsage() throws Exception {
    assertUsage(btrace("-p", "x", NO_VM, "Probe.java"));
  }

  @Test
  void portClasspathAndHostAreAllowedOnce() throws Exception {
    assertUsage(btrace("-p", "1", "-p", "2", NO_VM, "Probe.java"));
    assertUsage(btrace("-cp", "a", "-classpath", "b", NO_VM, "Probe.java"));
    assertUsage(btrace("-host", "a", "-host", "b", NO_VM, "Probe.java"));
  }

  @Test
  void otherOptionsMayRepeat() throws Exception {
    assertTarget(btrace("-u", "-u", "-o", "a", "-o", "b", NO_VM, "Probe.java"), NO_VM);
  }

  @Test
  void anUnknownOptionPrintsUsage() throws Exception {
    assertUsage(btrace("-zz", NO_VM, "Probe.java"));
  }

  @Test
  void anUnknownCompatibilityLevelIsReported() throws Exception {
    Run r = btrace("--compat", "btrace1", NO_VM, "Probe.java");
    assertEquals(1, r.exit, r.out);
    assertTrue(r.out.contains("Unknown compatibility level 'btrace1' for --compat"), r.out);
    assertTarget(btrace("--compat", "BTrace2", NO_VM, "Probe.java"), NO_VM);
  }

  @Test
  void aMissingScriptIsReportedInFileMode() throws Exception {
    Run r = btrace("-p", "2021", NO_VM);
    assertEquals(1, r.exit, r.out);
    assertTrue(
        r.out.contains("Missing BTrace script: expected <pid> <btrace source or .class file>"),
        r.out);
  }

  @Test
  void listingAndOnelinersNeedNoScript() throws Exception {
    assertTarget(btrace("-lp", NO_VM), NO_VM);
    assertTarget(btrace("-le", NO_VM), NO_VM);
    assertTarget(btrace("-n", "m:a.B::c @entry { print(method) }", NO_VM), NO_VM);
    assertTarget(btrace("--oneliner", "m:a.B::c @entry { print(method) }", NO_VM), NO_VM);
  }

  @Test
  void reconnectTakesAProbeAndAnOptionalCommand() throws Exception {
    assertTarget(btrace("-r", "probe1", NO_VM), NO_VM);
    assertTarget(btrace("-r", "probe1", "exit", NO_VM), NO_VM);
    assertTarget(btrace("-r", "probe1", "event", NO_VM), NO_VM);
    assertTarget(btrace("-r", "probe1", "event", "e1", NO_VM), NO_VM);
    // a command word must be followed by more than the target, or it is the target
    assertTarget(btrace("-r", "probe1", "exit"), "exit");
  }
}
