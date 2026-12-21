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
package io.btrace.extcli;

import static org.junit.jupiter.api.Assertions.assertEquals;
import static org.junit.jupiter.api.Assertions.assertFalse;
import static org.junit.jupiter.api.Assertions.assertNotNull;
import static org.junit.jupiter.api.Assertions.assertNull;
import static org.junit.jupiter.api.Assertions.assertThrows;
import static org.junit.jupiter.api.Assertions.assertTrue;

import java.io.ByteArrayOutputStream;
import java.io.IOException;
import java.io.PrintStream;
import java.nio.file.Files;
import java.nio.file.Path;
import java.nio.file.Paths;
import java.nio.file.StandardOpenOption;
import org.junit.jupiter.api.Test;
import org.junit.jupiter.api.io.TempDir;

/** Uses the btrace-verify zip built by this build, whose SHA-256 the client pins. */
class VerifierBundleTest {
  @TempDir Path tempDir;

  private final ByteArrayOutputStream out = new ByteArrayOutputStream();
  private final InstallerTest.FakeFetcher fetcher = new InstallerTest.FakeFetcher();

  private static Path builtZip() {
    return Paths.get(System.getProperty("btrace.verify.zip"));
  }

  private VerifierBundle bundle() throws IOException {
    VerifierBundle pinned = VerifierBundle.pinned();
    return new VerifierBundle(
        pinned.asset, pinned.sha256, pinned.version, tempDir.resolve("verify/" + pinned.version));
  }

  @Test
  void pinIsTheBuiltZip() throws Exception {
    VerifierBundle pinned = VerifierBundle.pinned();
    assertEquals(builtZip().getFileName().toString(), pinned.asset);
    assertEquals(HttpsFetcher.digest(builtZip(), "SHA-256"), pinned.sha256);
    assertTrue(
        pinned.defaultUrl().startsWith(VerifierBundle.RELEASES + "v" + pinned.version + "/"),
        pinned.defaultUrl());
  }

  @Test
  void installsThePinnedZipAndLoadsIt() throws Exception {
    VerifierBundle b = bundle();
    assertFalse(b.installed());
    assertNull(b.load());
    b.install(builtZip().toString(), fetcher, new PrintStream(out, true));
    assertTrue(b.installed());
    assertTrue(Files.isRegularFile(b.installDir().resolve("THIRD-PARTY.txt")));
    try (VerifierBundle.Loaded v = b.load()) {
      assertNotNull(v, "the verifier loads on this Java " + VerifierBundle.javaMajor());
    }
  }

  @Test
  void installsFromTheReleaseUrlByDefault() throws Exception {
    VerifierBundle b = bundle();
    fetcher.files.put(b.defaultUrl(), builtZip());
    b.install(null, fetcher, new PrintStream(out, true));
    assertTrue(b.installed());
  }

  @Test
  void refusesAnyOtherZip() throws Exception {
    VerifierBundle b = bundle();
    Path tampered = tempDir.resolve("tampered.zip");
    Files.copy(builtZip(), tampered);
    Files.write(tampered, new byte[] {0}, StandardOpenOption.APPEND);
    IOException e =
        assertThrows(
            IOException.class,
            () -> b.install(tampered.toString(), fetcher, new PrintStream(out, true)));
    assertTrue(e.getMessage().contains("but this btracex expects"), e.getMessage());
    assertFalse(b.installed());
    assertFalse(Files.exists(b.installDir()));
  }

  @Test
  void parsesJavaVersions() {
    String saved = System.getProperty("java.specification.version");
    try {
      System.setProperty("java.specification.version", "1.8");
      assertEquals(8, VerifierBundle.javaMajor());
      System.setProperty("java.specification.version", "11");
      assertEquals(11, VerifierBundle.javaMajor());
    } finally {
      System.setProperty("java.specification.version", saved);
    }
  }
}
