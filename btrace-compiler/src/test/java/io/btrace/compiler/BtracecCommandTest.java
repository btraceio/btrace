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

import io.btrace.core.BTraceRuntimeAccess;
import io.btrace.core.Messages;
import java.io.ByteArrayOutputStream;
import java.io.IOException;
import java.io.PrintStream;
import java.lang.reflect.Field;
import java.nio.charset.StandardCharsets;
import java.nio.file.Files;
import java.nio.file.Path;
import org.junit.jupiter.api.AfterEach;
import org.junit.jupiter.api.BeforeEach;
import org.junit.jupiter.api.Test;
import org.junit.jupiter.api.io.TempDir;

/**
 * Calls {@link BtracecCommand#run} directly, in the test JVM, for the cases that {@link
 * BtracecCommandLineCharacterizationTest} checks through a child JVM, plus the ones that one does
 * not reach. Every run that compiles names its output directory, so nothing is written to the
 * working directory; the default output directory ({@code .}) is left to the child-JVM test.
 */
class BtracecCommandTest {

  private static final String SCRIPT =
      "package p;\n"
          + "@BTrace public class Probe {\n"
          + "  @OnTimer(1000) public static void t() { println(\"x\"); }\n"
          + "}\n";

  private static final String DEFAULT_PACKAGE_SCRIPT =
      "@BTrace public class Top {\n"
          + "  @OnTimer(1000) public static void t() { println(\"x\"); }\n"
          + "}\n";

  @TempDir Path dir;

  private boolean uniqueNames;

  private static final class Run {
    final int exit;
    final String err;

    Run(int exit, String err) {
      this.exit = exit;
      this.err = err;
    }
  }

  @BeforeEach
  void saveUniqueNames() {
    uniqueNames = BTraceRuntimeAccess.isUniqueClientClassNames();
  }

  @AfterEach
  void restoreUniqueNames() throws Exception {
    setUniqueNames(uniqueNames);
  }

  private static void setUniqueNames(boolean value) throws Exception {
    Field field = BTraceRuntimeAccess.class.getDeclaredField("uniqueClientClassNames");
    field.setAccessible(true);
    field.setBoolean(null, value);
  }

  private static Run btracec(String... args) throws IOException {
    ByteArrayOutputStream buf = new ByteArrayOutputStream();
    int exit;
    try (PrintStream err = new PrintStream(buf, true, StandardCharsets.UTF_8.name())) {
      exit = BtracecCommand.run(args, err);
    }
    return new Run(exit, buf.toString(StandardCharsets.UTF_8.name()));
  }

  private String write(String name, String source) throws IOException {
    Path src = dir.resolve(name);
    Files.write(src, source.getBytes(StandardCharsets.UTF_8));
    return src.toString();
  }

  private String script() throws IOException {
    return write("Probe.java", SCRIPT);
  }

  private String out() {
    return dir.resolve("out").toString();
  }

  private static String firstLine(String key) {
    return Messages.get(key).split("\n")[0];
  }

  private static void assertUsage(Run r) {
    assertEquals(1, r.exit, r.err);
    assertTrue(r.err.contains(firstLine("btracec.usage")), r.err);
  }

  private static boolean isClassFile(Path file) throws IOException {
    byte[] bytes = Files.readAllBytes(file);
    return bytes.length >= 4
        && (((bytes[0] & 0xff) << 24)
                | ((bytes[1] & 0xff) << 16)
                | ((bytes[2] & 0xff) << 8)
                | (bytes[3] & 0xff))
            == 0xCAFEBABE;
  }

  @Test
  void noArgumentsPrintsUsage() throws Exception {
    assertUsage(btracec());
  }

  @Test
  void anOptionWithNothingAfterItPrintsUsage() throws Exception {
    assertUsage(btracec("-cp"));
    assertUsage(btracec("-nopack"));
    assertUsage(btracec("-trusted"));
    assertUsage(btracec("-d", "out"));
    assertUsage(btracec("-packext", "btclass"));
  }

  @Test
  void onlyOptionsAndNoFilePrintsUsage() throws Exception {
    assertUsage(btracec("-nopack", "-d", out()));
  }

  @Test
  void anUnknownOptionPrintsUsage() throws Exception {
    String s = script();
    assertUsage(btracec("-x", s));
    // option names are case sensitive
    assertUsage(btracec("-D", out(), s));
  }

  @Test
  void repeatingClasspathOutputOrTrustedPrintsUsage() throws Exception {
    String s = script();
    assertUsage(btracec("-cp", ".", "-classpath", ".", s));
    assertUsage(btracec("-classpath", ".", "-cp", ".", s));
    assertUsage(btracec("-d", "a", "-d", "b", s));
    assertUsage(btracec("-trusted", "-unsafe", s));
    assertUsage(btracec("-unsafe", "-unsafe", s));
  }

  @Test
  void aPackExtensionWithoutPacksIsRefused() throws Exception {
    Run r = btracec("-nopack", "-packext", "btclass", script());
    assertEquals(1, r.exit, r.err);
    assertTrue(
        r.err.contains("Can not specify pack extension if not using packs (-nopack)"), r.err);
    // the order of the two options does not matter
    assertEquals(1, btracec("-packext", "btclass", "-nopack", script()).exit);
  }

  @Test
  void thePackExtensionConflictIsReportedBeforeMissingFiles() throws Exception {
    Run r = btracec("-nopack", "-packext", "btclass", "Missing.java");
    assertEquals(1, r.exit, r.err);
    assertTrue(r.err.contains("-nopack"), r.err);
    assertFalse(r.err.contains("File not found"), r.err);
  }

  @Test
  void aMissingFileIsReportedAndNothingIsCompiled() throws Exception {
    Run r = btracec("-d", out(), script(), "Missing.java");
    assertEquals(1, r.exit, r.err);
    assertTrue(r.err.contains("File not found: Missing.java"), r.err);
    assertFalse(Files.exists(dir.resolve("out")));
  }

  @Test
  void optionsAfterTheFirstFileAreTakenAsFiles() throws Exception {
    Run r = btracec(script(), "-nopack");
    assertEquals(1, r.exit, r.err);
    assertTrue(r.err.contains("File not found: -nopack"), r.err);
  }

  @Test
  void writesClassFilesUnderThePackageDirectories() throws Exception {
    Run r = btracec("-nopack", "-d", out(), script());
    assertEquals(0, r.exit, r.err);
    assertTrue(isClassFile(dir.resolve("out").resolve("p").resolve("Probe.class")));
  }

  @Test
  void writesAClassInTheDefaultPackageDirectlyIntoTheOutputDirectory() throws Exception {
    Run r = btracec("-nopack", "-d", out(), write("Top.java", DEFAULT_PACKAGE_SCRIPT));
    assertEquals(0, r.exit, r.err);
    assertTrue(isClassFile(dir.resolve("out").resolve("Top.class")));
  }

  @Test
  void writesPacksWithTheClassExtensionByDefault() throws Exception {
    Run r = btracec("-d", out(), script());
    assertEquals(0, r.exit, r.err);
    Path pack = dir.resolve("out").resolve("p").resolve("Probe.class");
    assertTrue(Files.isRegularFile(pack), r.err);
    // a pack is not a plain class file
    assertFalse(isClassFile(pack));
  }

  @Test
  void writesPacksWithTheGivenExtension() throws Exception {
    Run r = btracec("-d", out(), "-packext", "btclass", script());
    assertEquals(0, r.exit, r.err);
    assertTrue(Files.isRegularFile(dir.resolve("out").resolve("p").resolve("Probe.btclass")));
    assertFalse(Files.exists(dir.resolve("out").resolve("p").resolve("Probe.class")));
  }

  @Test
  void compilesEveryFileGiven() throws Exception {
    Run r =
        btracec(
            "-nopack",
            "-cp",
            dir.toString(),
            "-d",
            out(),
            script(),
            write("Top.java", DEFAULT_PACKAGE_SCRIPT));
    assertEquals(0, r.exit, r.err);
    assertTrue(isClassFile(dir.resolve("out").resolve("p").resolve("Probe.class")));
    assertTrue(isClassFile(dir.resolve("out").resolve("Top.class")));
  }

  @Test
  void trustedAndUnsafeAreAcceptedWithAWarning() throws Exception {
    String warning = firstLine("btracec.trusted.ignored");
    Run trusted = btracec("-trusted", "-nopack", "-d", out(), script());
    assertEquals(0, trusted.exit, trusted.err);
    assertTrue(trusted.err.contains(warning), trusted.err);
    Run unsafe = btracec("-unsafe", "-nopack", "-d", out(), script());
    assertEquals(0, unsafe.exit, unsafe.err);
    assertTrue(unsafe.err.contains(warning), unsafe.err);
    Run plain = btracec("-nopack", "-d", out(), script());
    assertFalse(plain.err.contains(warning), plain.err);
  }

  @Test
  void aScriptThatFailsVerificationExitsWithOneAndWritesNothing() throws Exception {
    String src = write("Bad.java", "public class Bad { public static void t() {} }\n");
    Run r = btracec("-d", out(), src);
    assertEquals(1, r.exit, r.err);
    assertTrue(r.err.contains(Messages.get("not.a.btrace.program")), r.err);
    assertFalse(Files.exists(dir.resolve("out")));
  }

  @Test
  void anOutputDirectoryThatCannotBeCreatedIsReported() throws Exception {
    Path blocker = dir.resolve("blocker");
    Files.write(blocker, new byte[0]);
    Run r = btracec("-nopack", "-d", blocker.toString(), script());
    assertEquals(1, r.exit, r.err);
    assertTrue(r.err.contains("ERROR: Compiler failed: "), r.err);
  }

  @Test
  void compilingTurnsOffUniqueClientClassNames() throws Exception {
    setUniqueNames(true);
    assertEquals(0, btracec("-nopack", "-d", out(), script()).exit);
    assertFalse(BTraceRuntimeAccess.isUniqueClientClassNames());
  }

  @Test
  void printingTheUsageLeavesUniqueClientClassNamesAlone() throws Exception {
    setUniqueNames(true);
    assertUsage(btracec());
    assertTrue(BTraceRuntimeAccess.isUniqueClientClassNames());
  }
}
