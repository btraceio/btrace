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
import static org.junit.jupiter.api.Assertions.assertSame;
import static org.junit.jupiter.api.Assertions.assertThrows;
import static org.junit.jupiter.api.Assertions.assertTrue;
import static org.junit.jupiter.api.Assumptions.assumeTrue;

import java.io.ByteArrayOutputStream;
import java.io.IOException;
import java.io.OutputStream;
import java.io.PrintStream;
import java.lang.reflect.InvocationTargetException;
import java.lang.reflect.Method;
import java.net.URL;
import java.net.URLClassLoader;
import java.nio.charset.StandardCharsets;
import java.nio.file.Files;
import java.nio.file.Path;
import java.nio.file.Paths;
import java.nio.file.StandardOpenOption;
import java.util.Arrays;
import java.util.List;
import java.util.jar.JarOutputStream;
import java.util.stream.Stream;
import java.util.zip.ZipEntry;
import java.util.zip.ZipOutputStream;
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

  /** A bundle pinned to {@code zip}'s own hash, so that zips other than the built one install. */
  private VerifierBundle bundleFor(Path zip) throws IOException {
    VerifierBundle pinned = VerifierBundle.pinned();
    return new VerifierBundle(
        pinned.asset,
        HttpsFetcher.digest(zip, "SHA-256"),
        pinned.version,
        tempDir.resolve("verify/" + pinned.version));
  }

  private Path zipWith(String name, String... entries) throws IOException {
    Path zip = tempDir.resolve(name);
    try (ZipOutputStream zos = new ZipOutputStream(Files.newOutputStream(zip))) {
      for (String e : entries) {
        zos.putNextEntry(new ZipEntry(e));
        if (e.endsWith(".jar")) {
          zos.write(emptyJar());
        } else if (!e.endsWith("/")) {
          zos.write(e.getBytes(StandardCharsets.UTF_8));
        }
        zos.closeEntry();
      }
    }
    return zip;
  }

  private static byte[] emptyJar() throws IOException {
    ByteArrayOutputStream bos = new ByteArrayOutputStream();
    try (OutputStream os = new JarOutputStream(bos)) {
      // no classes
    }
    return bos.toByteArray();
  }

  @Test
  void missingLocalZipIsReported() throws Exception {
    VerifierBundle b = bundle();
    String missing = tempDir.resolve("nothing-here.zip").toString();
    IOException e =
        assertThrows(
            IOException.class, () -> b.install(missing, fetcher, new PrintStream(out, true)));
    assertEquals("No such file: " + missing, e.getMessage());
    assertFalse(Files.exists(b.installDir()));
  }

  @Test
  void plainHttpSourceIsRefusedByTheFetcher() throws Exception {
    VerifierBundle b = bundle();
    IOException e =
        assertThrows(
            IOException.class,
            () -> b.install("http://example.com/v.zip", fetcher, new PrintStream(out, true)));
    assertTrue(e.getMessage().contains("https only"), e.getMessage());
    assertFalse(Files.exists(b.installDir()));
  }

  @Test
  void reinstallReplacesTheInstalledCopy() throws Exception {
    VerifierBundle b = bundle();
    b.install(builtZip().toString(), fetcher, new PrintStream(out, true));
    Path stray = b.installDir().resolve("stray.txt");
    Files.write(stray, new byte[] {1});
    b.install(builtZip().toString(), fetcher, new PrintStream(out, true));
    assertTrue(b.installed());
    assertFalse(Files.exists(stray), "the old copy was not replaced");
    assertNoStagingLeft(b);
  }

  @Test
  void unsafeEntryInstallsNothing() throws Exception {
    Path zip = zipWith("unsafe.zip", "lib/", "../outside.txt");
    VerifierBundle b = bundleFor(zip);
    IOException e =
        assertThrows(
            IOException.class,
            () -> b.install(zip.toString(), fetcher, new PrintStream(out, true)));
    assertTrue(e.getMessage().contains("Unsafe zip entry name"), e.getMessage());
    assertFalse(Files.exists(b.installDir()));
    assertFalse(Files.exists(b.installDir().getParent().resolve("../outside.txt").normalize()));
    assertNoStagingLeft(b);
  }

  @Test
  void bundleWithoutTheVerifierCannotBeLoaded() throws Exception {
    assumeTrue(VerifierBundle.javaMajor() >= 11, "the verifier is not loaded on Java 8");
    Path zip = zipWith("empty.zip", "lib/", "lib/nothing.jar", "README.txt");
    VerifierBundle b = bundleFor(zip);
    b.install(zip.toString(), fetcher, new PrintStream(out, true));
    assertTrue(b.installed());
    assertTrue(Files.isRegularFile(b.installDir().resolve("README.txt")));
    IOException e = assertThrows(IOException.class, b::load);
    assertEquals(
        "The installed verifier in " + b.installDir() + " cannot be loaded", e.getMessage());
  }

  @Test
  void markerWithAnotherHashIsNotInstalled() throws Exception {
    VerifierBundle b = bundle();
    Files.createDirectories(b.installDir());
    Files.write(
        b.installDir().resolve(".btrace-verify.sha256"), "0000".getBytes(StandardCharsets.UTF_8));
    assertFalse(b.installed());
    assertNull(b.load());
  }

  @Test
  void loadedVerifierThrowsItsOwnException() throws Exception {
    assumeTrue(VerifierBundle.javaMajor() >= 11, "the verifier is not loaded on Java 8");
    VerifierBundle b = bundle();
    b.install(builtZip().toString(), fetcher, new PrintStream(out, true));
    try (VerifierBundle.Loaded v = b.load()) {
      assertNotNull(v);
      // not a bundle: rejected while parsing, before anything is fetched
      Exception e =
          assertThrows(
              Exception.class,
              () -> v.verify(new byte[32], "not a bundle", ".*", GitHubSource.ISSUER));
      assertFalse(e instanceof InvocationTargetException, e.toString());
    }
  }

  private static ClassLoader seenContextLoader;
  private static List<Object> seenArguments;

  /** Stands in for SigstoreVerifier.verify; fails when asked to by {@code bundleJson}. */
  public static void recordContextLoader(
      byte[] sha256, String bundleJson, String identityRegex, String issuer) {
    seenContextLoader = Thread.currentThread().getContextClassLoader();
    seenArguments = Arrays.asList(sha256, bundleJson, identityRegex, issuer);
    if ("fail".equals(bundleJson)) {
      throw new IllegalStateException("refused");
    }
  }

  @Test
  void verifierRunsWithItsOwnContextClassLoader() throws Exception {
    ClassLoader before = Thread.currentThread().getContextClassLoader();
    URLClassLoader loader = new URLClassLoader(new URL[0], null);
    Method verify =
        VerifierBundleTest.class.getMethod(
            "recordContextLoader", byte[].class, String.class, String.class, String.class);
    try (VerifierBundle.Loaded v = new VerifierBundle.Loaded(loader, verify)) {
      byte[] sha256 = new byte[32];
      v.verify(sha256, "ok", ".*", GitHubSource.ISSUER);
      assertEquals(Arrays.asList(sha256, "ok", ".*", GitHubSource.ISSUER), seenArguments);
      assertSame(loader, seenContextLoader);
      assertSame(before, Thread.currentThread().getContextClassLoader());

      seenContextLoader = null;
      assertThrows(
          IllegalStateException.class,
          () -> v.verify(new byte[32], "fail", ".*", GitHubSource.ISSUER));
      assertSame(loader, seenContextLoader);
      assertSame(before, Thread.currentThread().getContextClassLoader());
    }
  }

  @Test
  void unparseableJavaVersionIsJava8() {
    String saved = System.getProperty("java.specification.version");
    try {
      System.setProperty("java.specification.version", "nine");
      assertEquals(8, VerifierBundle.javaMajor());
      System.setProperty("java.specification.version", "17.0");
      assertEquals(17, VerifierBundle.javaMajor());
    } finally {
      System.setProperty("java.specification.version", saved);
    }
  }

  private static void assertNoStagingLeft(VerifierBundle b) throws IOException {
    try (Stream<Path> s = Files.list(b.installDir().getParent())) {
      s.forEach(
          p ->
              assertEquals(
                  b.installDir().getFileName(), p.getFileName(), "left in the verify dir: " + p));
    }
  }
}
