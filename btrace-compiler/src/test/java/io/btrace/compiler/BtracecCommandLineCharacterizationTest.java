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
package io.btrace.compiler;

import static org.junit.jupiter.api.Assertions.assertEquals;
import static org.junit.jupiter.api.Assertions.assertFalse;
import static org.junit.jupiter.api.Assertions.assertTrue;

import io.btrace.core.Messages;
import java.io.ByteArrayOutputStream;
import java.io.File;
import java.io.IOException;
import java.io.InputStream;
import java.nio.charset.StandardCharsets;
import java.nio.file.Files;
import java.nio.file.Path;
import java.util.ArrayList;
import java.util.Arrays;
import java.util.List;
import java.util.concurrent.TimeUnit;
import org.junit.jupiter.api.Test;
import org.junit.jupiter.api.io.TempDir;

/**
 * Pins down the {@code btracec} command line ({@code Compiler.main}): option parsing, its errors
 * and where the compiled files go. Each case runs {@code main} in a child JVM because it ends with
 * {@code System.exit}. Written against the code as it stands, ahead of the clean-room rewrite
 * recorded in internal/cleanroom/compiler-rules.
 */
class BtracecCommandLineCharacterizationTest {

  private static final String SCRIPT =
      "package p;\n"
          + "@BTrace public class Probe {\n"
          + "  @OnTimer(1000) public static void t() { println(\"x\"); }\n"
          + "}\n";

  @TempDir Path dir;

  private static final class Run {
    final int exit;
    final String err;

    Run(int exit, String err) {
      this.exit = exit;
      this.err = err;
    }
  }

  private Run btracec(String... args) throws IOException, InterruptedException {
    List<String> cmd = new ArrayList<>();
    cmd.add(new File(new File(System.getProperty("java.home"), "bin"), "java").getPath());
    cmd.add("-cp");
    cmd.add(System.getProperty("java.class.path"));
    cmd.add(Compiler.class.getName());
    cmd.addAll(Arrays.asList(args));
    Process p = new ProcessBuilder(cmd).directory(dir.toFile()).redirectErrorStream(true).start();
    p.getOutputStream().close();
    String out = read(p.getInputStream());
    assertTrue(p.waitFor(120, TimeUnit.SECONDS), "btracec did not finish");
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

  private String script() throws IOException {
    Path src = dir.resolve("Probe.java");
    Files.write(src, SCRIPT.getBytes(StandardCharsets.UTF_8));
    return src.toString();
  }

  private static String usageLine() {
    return Messages.get("btracec.usage").split("\n")[0];
  }

  private static void assertUsage(Run r) {
    assertEquals(1, r.exit, r.err);
    assertTrue(r.err.contains(usageLine()), r.err);
  }

  @Test
  void noArgumentsPrintsUsage() throws Exception {
    assertUsage(btracec());
  }

  @Test
  void anOptionWithNothingAfterItPrintsUsage() throws Exception {
    assertUsage(btracec("-cp"));
    assertUsage(btracec("-nopack"));
    assertUsage(btracec("-d", "out"));
  }

  @Test
  void anUnknownOptionPrintsUsage() throws Exception {
    assertUsage(btracec("-x", script()));
  }

  @Test
  void repeatingClasspathOutputOrTrustedPrintsUsage() throws Exception {
    String s = script();
    assertUsage(btracec("-cp", ".", "-classpath", ".", s));
    assertUsage(btracec("-d", "a", "-d", "b", s));
    assertUsage(btracec("-trusted", "-unsafe", s));
  }

  @Test
  void aPackExtensionWithoutPacksIsRefused() throws Exception {
    Run r = btracec("-nopack", "-packext", "btclass", script());
    assertEquals(1, r.exit, r.err);
    assertTrue(
        r.err.contains("Can not specify pack extension if not using packs (-nopack)"), r.err);
  }

  @Test
  void aMissingFileIsReported() throws Exception {
    Run r = btracec("Missing.java");
    assertEquals(1, r.exit, r.err);
    assertTrue(r.err.contains("File not found: Missing.java"), r.err);
  }

  @Test
  void optionsAfterTheFirstFileAreTakenAsFiles() throws Exception {
    Run r = btracec(script(), "-nopack");
    assertEquals(1, r.exit, r.err);
    assertTrue(r.err.contains("File not found: -nopack"), r.err);
  }

  @Test
  void writesClassFilesUnderThePackageDirectories() throws Exception {
    Run r = btracec("-nopack", "-d", "out", script());
    assertEquals(0, r.exit, r.err);
    byte[] bytes = Files.readAllBytes(dir.resolve("out/p/Probe.class"));
    assertEquals(
        0xCAFEBABE,
        ((bytes[0] & 0xff) << 24)
            | ((bytes[1] & 0xff) << 16)
            | ((bytes[2] & 0xff) << 8)
            | (bytes[3] & 0xff));
  }

  @Test
  void writesPacksWithTheGivenExtension() throws Exception {
    Run r = btracec("-d", "out", "-packext", "btclass", script());
    assertEquals(0, r.exit, r.err);
    assertTrue(Files.isRegularFile(dir.resolve("out/p/Probe.btclass")), r.err);
    assertFalse(Files.exists(dir.resolve("out/p/Probe.class")));
  }

  @Test
  void writesToTheCurrentDirectoryByDefault() throws Exception {
    Run r = btracec("-classpath", ".", script());
    assertEquals(0, r.exit, r.err);
    assertTrue(Files.isRegularFile(dir.resolve("p" + File.separator + "Probe.class")), r.err);
  }

  @Test
  void trustedIsAcceptedWithAWarning() throws Exception {
    Run r = btracec("-trusted", "-nopack", "-d", "out", script());
    assertEquals(0, r.exit, r.err);
    assertTrue(r.err.contains(Messages.get("btracec.trusted.ignored").split("\n")[0]), r.err);
  }

  @Test
  void aScriptThatFailsVerificationExitsWithOne() throws Exception {
    Path src = dir.resolve("Bad.java");
    Files.write(
        src, "public class Bad { public static void t() {} }\n".getBytes(StandardCharsets.UTF_8));
    Run r = btracec("-d", "out", src.toString());
    assertEquals(1, r.exit, r.err);
    assertTrue(r.err.contains(Messages.get("not.a.btrace.program")), r.err);
  }
}
