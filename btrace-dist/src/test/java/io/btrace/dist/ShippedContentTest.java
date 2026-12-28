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
package io.btrace.dist;

import static org.junit.jupiter.api.Assertions.assertEquals;
import static org.junit.jupiter.api.Assertions.assertNotNull;
import static org.junit.jupiter.api.Assertions.assertTrue;

import java.io.File;
import java.io.IOException;
import java.nio.charset.StandardCharsets;
import java.nio.file.Files;
import java.nio.file.Path;
import java.util.ArrayList;
import java.util.Arrays;
import java.util.Collections;
import java.util.HashSet;
import java.util.List;
import java.util.Set;
import java.util.TreeSet;
import java.util.concurrent.TimeUnit;
import java.util.jar.JarFile;
import java.util.regex.Matcher;
import java.util.regex.Pattern;
import org.junit.jupiter.api.Test;
import org.junit.jupiter.api.io.TempDir;

/**
 * {@code btrace.jar} is put together from include patterns, so a file that no pattern names is left
 * out silently. 3.1.0-RC1 shipped without {@code verifier.properties} that way.
 */
class ShippedContentTest {
  private static final Pattern SECTION =
      Pattern.compile("META-INF/btrace/(?:agent|client|shared|compile)/(.+)");

  /**
   * What the modules and their dependencies contain and {@code btrace.jar} leaves out on purpose.
   * An entry ending in '/' or '.' is a prefix.
   */
  private static final List<String> LEFT_OUT =
      Arrays.asList(
          // the JDK's tools.jar, on the compile class path only
          "com/sun/",
          "sun/",
          "org/relaxng/",
          "META-INF/services/com.sun.",
          // needed only to compile: annotations and the AutoService processor with its libraries
          "com/google/auto/",
          "com/google/common/",
          "com/google/errorprone/",
          "com/google/j2objc/",
          "com/google/thirdparty/",
          "javax/annotation/",
          "org/checkerframework/",
          "META-INF/proguard/",
          "META-INF/gradle/incremental.annotation.processors",
          // extension builds name BTrace's processor with -processor
          "META-INF/services/javax.annotation.processing.Processor",
          // build metadata of the dependencies; their licenses are in LICENSE-3RD-PARTY.txt
          "META-INF/maven/",
          "META-INF/versions/",
          "META-INF/LICENSE.txt",
          "module-info.class",
          // Lanterna falls back to a built-in default theme and English labels
          "bigsnake-theme.properties",
          "blaster-theme.properties",
          "businessmachine-theme.properties",
          "conqueror-theme.properties",
          "default-theme.properties",
          "defrost-theme.properties",
          "multilang/");

  @Test
  void everythingBuiltIsShippedOrListed() throws IOException {
    Set<String> shipped = new HashSet<>();
    for (String name : entries(btraceJar())) {
      Matcher section = SECTION.matcher(name);
      String original = section.matches() ? section.group(1) : name;
      shipped.add(original.replaceFirst("\\.classdata$", ".class"));
    }

    Set<String> forgotten = new TreeSet<>();
    int own = 0;
    for (String name : entries(new File(property("btrace.test.allClassesJar")))) {
      if (name.startsWith("io/btrace/")) {
        own++;
      }
      if (!shipped.contains(name) && !leftOut(name)) {
        forgotten.add(name);
      }
    }
    assertTrue(own > 100, "compared only " + own + " BTrace entries");
    assertEquals(
        Collections.emptySet(),
        forgotten,
        "built but not in btrace.jar: include it in btrace-dist/build.gradle, or list it in"
            + " LEFT_OUT with the reason");
  }

  /** Runs the assembled jar the way {@code bin/btracex} does. */
  @Test
  void shippedBtracexInstallsTheVerifier(@TempDir Path home) throws Exception {
    String bundle = property("btrace.test.verifierBundle");
    String installed = btracex(home, "verifier", "install", "--from", bundle);
    assertTrue(installed.contains("Installed the attestation verifier"), installed);
    assertTrue(Files.isDirectory(home.resolve(".btrace/verify")), installed);
  }

  private static String btracex(Path home, String... args) throws Exception {
    List<String> command = new ArrayList<>();
    command.add(new File(System.getProperty("java.home"), "bin/java").getPath());
    command.add("-Duser.home=" + home);
    command.add("-Dbtrace.client.main=io.btrace.extcli.Main");
    command.add("-cp");
    command.add(btraceJar().getAbsolutePath());
    command.add("io.btrace.boot.Loader");
    command.addAll(Arrays.asList(args));
    Path log = Files.createTempFile("btracex", ".log");
    try {
      Process process =
          new ProcessBuilder(command)
              .redirectErrorStream(true)
              .redirectOutput(log.toFile())
              .start();
      boolean ended = process.waitFor(60, TimeUnit.SECONDS);
      if (!ended) {
        process.destroyForcibly().waitFor();
      }
      String output = new String(Files.readAllBytes(log), StandardCharsets.UTF_8);
      assertTrue(ended, "btracex did not end within 60 s: " + output);
      assertEquals(0, process.exitValue(), output);
      return output;
    } finally {
      Files.delete(log);
    }
  }

  private static boolean leftOut(String name) {
    for (String entry : LEFT_OUT) {
      boolean prefix = entry.endsWith("/") || entry.endsWith(".");
      if (prefix ? name.startsWith(entry) : name.equals(entry)) {
        return true;
      }
    }
    return false;
  }

  private static List<String> entries(File jar) throws IOException {
    List<String> names = new ArrayList<>();
    try (JarFile file = new JarFile(jar)) {
      file.stream().filter(e -> !e.isDirectory()).forEach(e -> names.add(e.getName()));
    }
    return names;
  }

  private static File btraceJar() {
    return new File(property("btrace.test.btraceJar"));
  }

  private static String property(String name) {
    String value = System.getProperty(name);
    assertNotNull(value, "btrace-dist/build.gradle does not set " + name);
    return value;
  }
}
