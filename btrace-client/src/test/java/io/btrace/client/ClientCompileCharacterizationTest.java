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

import static org.junit.jupiter.api.Assertions.assertArrayEquals;
import static org.junit.jupiter.api.Assertions.assertEquals;
import static org.junit.jupiter.api.Assertions.assertNotNull;
import static org.junit.jupiter.api.Assertions.assertNull;
import static org.junit.jupiter.api.Assertions.assertTrue;

import java.io.PrintWriter;
import java.io.StringWriter;
import java.nio.charset.StandardCharsets;
import java.nio.file.Files;
import java.nio.file.Path;
import org.junit.jupiter.api.Test;
import org.junit.jupiter.api.io.TempDir;

/**
 * Pins down what {@code Client.compile} and {@code Client.compileSource} return for each kind of
 * script file: a compiled {@code .java}, the bytes of a {@code .class}, and the failures. Written
 * against the code as it stands, ahead of the clean-room rewrite recorded in
 * internal/cleanroom/cli-args.
 */
class ClientCompileCharacterizationTest {

  private static final String ONE_PROBE =
      "@BTrace public class Probe {\n"
          + "  @OnTimer(1000) public static void t() { println(\"x\"); }\n"
          + "}\n";

  private static final String TWO_PROBES =
      ONE_PROBE + "@BTrace class Second {\n  @OnTimer(1000) void t() {}\n}\n";

  @TempDir Path dir;

  private final StringWriter err = new StringWriter();

  private byte[] compile(String name, byte[] content) throws Exception {
    Path f = dir.resolve(name);
    Files.write(f, content);
    return new Client(2020).compile(f.toString(), ".", new PrintWriter(err, true));
  }

  @Test
  void aJavaScriptCompilesToOneClass() throws Exception {
    assertNotNull(
        compile("Probe.java", ONE_PROBE.getBytes(StandardCharsets.UTF_8)), err.toString());
  }

  @Test
  void aJavaScriptWithTwoClassesIsRefused() throws Exception {
    assertNull(compile("Probe.java", TWO_PROBES.getBytes(StandardCharsets.UTF_8)));
  }

  @Test
  void aJavaScriptThatFailsToCompileGivesNull() throws Exception {
    assertNull(compile("Probe.java", "public class Probe {}\n".getBytes(StandardCharsets.UTF_8)));
  }

  @Test
  void aClassFileIsReturnedAsItIs() throws Exception {
    byte[] content = new byte[70000];
    for (int i = 0; i < content.length; i++) {
      content[i] = (byte) (i * 31);
    }
    assertArrayEquals(content, compile("Probe.class", content));
    assertArrayEquals(new byte[0], compile("Empty.class", new byte[0]));
  }

  @Test
  void aMissingClassFileIsReported() throws Exception {
    Path missing = dir.resolve("Missing.class");
    byte[] code = new Client(2020).compile(missing.toString(), ".", new PrintWriter(err, true));
    assertNull(code);
    assertTrue(err.toString().contains("Missing.class"), err.toString());
  }

  @Test
  void otherFileKindsAreRefused() throws Exception {
    assertNull(compile("Probe.txt", ONE_PROBE.getBytes(StandardCharsets.UTF_8)));
    assertEquals("BTrace script has to be a .java or a .class", err.toString().trim());
  }

  @Test
  void sourceTextCompilesToOneClassOrNothing() {
    Client c = new Client(2020);
    assertNotNull(c.compileSource("Probe.java", ONE_PROBE, ".", new PrintWriter(err, true)));
    assertNull(c.compileSource("Probe.java", TWO_PROBES, ".", new PrintWriter(err, true)));
  }
}
