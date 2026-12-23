/*
 * Copyright (c) 2008, 2024, Jaroslav Bachorik <j.bachorik@btrace.io>.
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
import static org.junit.jupiter.api.Assertions.assertNull;
import static org.junit.jupiter.api.Assertions.assertThrows;
import static org.junit.jupiter.api.Assertions.assertTrue;

import java.io.ByteArrayOutputStream;
import java.io.IOException;
import java.io.PrintStream;
import java.nio.charset.StandardCharsets;
import java.nio.file.Files;
import java.nio.file.Path;
import java.nio.file.Paths;
import java.nio.file.StandardCopyOption;
import java.util.ArrayList;
import java.util.Arrays;
import java.util.Collections;
import java.util.HashMap;
import java.util.LinkedHashMap;
import java.util.List;
import java.util.Map;
import java.util.Properties;
import java.util.jar.Attributes;
import java.util.jar.JarEntry;
import java.util.jar.JarOutputStream;
import java.util.jar.Manifest;
import java.util.stream.Stream;
import java.util.zip.ZipEntry;
import java.util.zip.ZipOutputStream;
import org.junit.jupiter.api.BeforeEach;
import org.junit.jupiter.api.Test;
import org.junit.jupiter.api.io.TempDir;

class InstallerTest {
  private static final String REPO = "https://repo.example.com/maven2";
  private static final String ZIP_URL =
      REPO + "/org/example/test-ext/1.0.0/test-ext-1.0.0-extension.zip";

  @TempDir Path tempDir;

  private final ByteArrayOutputStream out = new ByteArrayOutputStream();
  private final ByteArrayOutputStream err = new ByteArrayOutputStream();
  private final FakeFetcher fetcher = new FakeFetcher();
  private final List<String> prompts = new ArrayList<>();

  /** The prompt's answer; {@code null} fails the test if a prompt is shown. */
  private Boolean answer;

  private Path root;
  private Installer installer;

  @BeforeEach
  void setUp() {
    root = tempDir.resolve("home/extensions");
    installer =
        new Installer(
            fetcher,
            root,
            new PrintStream(out, true),
            new PrintStream(err, true),
            q -> {
              prompts.add(q);
              if (answer == null) {
                throw new AssertionError("unexpected prompt: " + q);
              }
              return answer;
            });
  }

  private static Installer.Options options() {
    Installer.Options o = new Installer.Options();
    o.repos = Collections.singletonList(REPO);
    return o;
  }

  private static Installer.Options trusted() {
    Installer.Options o = options();
    o.trustUnverified = true;
    return o;
  }

  private Path zip(String name, String id) throws IOException {
    return zip(name, id, "Apache-2.0", Collections.emptyMap());
  }

  private Path zip(String name, String id, String license, Map<String, String> extra)
      throws IOException {
    Path zip = tempDir.resolve(name);
    TestExtensionBuilder.createExtensionZip(id, "1.0.0", zip, false, license, extra);
    return zip;
  }

  private static final String GPL = "GPL-2.0-only WITH Classpath-exception-2.0";

  private Path gplZip(boolean withText) throws IOException {
    Map<String, String> extra = new HashMap<>();
    if (withText) {
      extra.put("LICENSE", "GNU GENERAL PUBLIC LICENSE text");
      extra.put("NOTICE", "notice text");
    }
    return zip("gpl.zip", "test-ext", GPL, extra);
  }

  private String output() {
    return new String(out.toByteArray(), StandardCharsets.UTF_8);
  }

  @Test
  void dryRunFromLocalZipSaysItNeedsTrust() throws Exception {
    Installer.Options o = options();
    o.dryRun = true;
    installer.run(zip("test-ext.zip", "test-ext").toString(), o);
    assertTrue(output().contains("[DRY-RUN] Would install zip"), output());
    assertTrue(output().contains("needs --trust-unverified"), output());
    assertFalse(Files.exists(root.resolve("test-ext")));
  }

  @Test
  void dryRunFromUrl() throws Exception {
    Installer.Options o = options();
    o.dryRun = true;
    installer.run("https://example.com/test-ext.zip", o);
    assertTrue(output().contains("[DRY-RUN] Would download"), output());
  }

  @Test
  void dryRunListsEveryRepositoryCandidate() throws Exception {
    Installer.Options o = options();
    o.dryRun = true;
    o.repos = Arrays.asList("https://repo1.example.com", "https://repo2.example.com");
    installer.run("com.example:test:1.0", o);
    assertTrue(output().contains("Candidate URLs"), output());
    assertTrue(output().contains("repo1.example.com"), output());
    assertTrue(output().contains("repo2.example.com"), output());
  }

  @Test
  void invalidCoordinateIsRejected() {
    assertThrows(
        IllegalArgumentException.class, () -> installer.run("invalid:coordinate", options()));
  }

  @Test
  void unrecognisedTargetIsRejected() {
    assertThrows(
        IllegalArgumentException.class, () -> installer.run("not-a-valid-input", options()));
  }

  @Test
  void plainHttpIsRefused() {
    IllegalArgumentException e =
        assertThrows(
            IllegalArgumentException.class,
            () -> installer.run("http://example.com/x-1.0-extension.zip", trusted()));
    assertTrue(e.getMessage().contains("https only"), e.getMessage());
  }

  @Test
  void anArchiveThatUnpacksBeyondTheLimitIsRefused() throws Exception {
    Path zip = tempDir.resolve("big-1.0.0-extension.zip");
    TestExtensionBuilder.createExtensionZip(
        "big", "1.0.0", zip, false, "Apache-2.0", Collections.emptyMap());
    ExtensionArchive archive = ExtensionArchive.open(zip);
    IOException e =
        assertThrows(IOException.class, () -> archive.extractTo(tempDir.resolve("small"), 16));
    assertTrue(e.getMessage().contains("unpacks to more than"), e.getMessage());
    archive.extractTo(tempDir.resolve("roomy"));
    assertTrue(ExtensionArchive.MAX_EXTRACTED >= HttpsFetcher.MAX_DOWNLOAD);
  }

  @Test
  void localZipNeedsTrustUnverified() throws Exception {
    Path zip = zip("test-ext-1.0.0-extension.zip", "test-ext");
    IllegalArgumentException e =
        assertThrows(
            IllegalArgumentException.class, () -> installer.run(zip.toString(), options()));
    assertTrue(e.getMessage().contains("--trust-unverified"), e.getMessage());
    assertFalse(Files.exists(root.resolve("test-ext")));
  }

  @Test
  void plainUrlNeedsTrustUnverified() {
    IllegalArgumentException e =
        assertThrows(
            IllegalArgumentException.class,
            () -> installer.run("https://example.com/test-ext-1.0.0-extension.zip", options()));
    assertTrue(e.getMessage().contains("--trust-unverified"), e.getMessage());
  }

  @Test
  void trustedLocalZipIsInstalledUnderItsManifestId() throws Exception {
    // the file name suggests another id; the manifest decides
    Path zip = zip("something-else-9.9-extension.zip", "test-ext");
    installer.run(zip.toString(), trusted());
    Path dir = root.resolve("test-ext");
    assertTrue(Files.exists(dir.resolve("test-ext-1.0.0-api.jar")));
    assertTrue(Files.exists(dir.resolve("test-ext-1.0.0-impl.jar")));
    assertFalse(Files.exists(root.resolve("something-else")));
    assertWorkDirEmpty();
  }

  @Test
  void idOptionMustMatchTheManifest() throws Exception {
    Path zip = zip("test-ext.zip", "test-ext");
    Installer.Options o = trusted();
    o.id = "other";
    IOException e = assertThrows(IOException.class, () -> installer.run(zip.toString(), o));
    assertTrue(
        e.getMessage().contains("declares extension id 'test-ext', not 'other'"), e.getMessage());
    assertFalse(Files.exists(root.resolve("test-ext")));
    assertFalse(Files.exists(root.resolve("other")));
  }

  @Test
  void entryEscapingTheDirectoryIsRefused() throws Exception {
    Path zip = tempDir.resolve("evil.zip");
    Map<String, String> extra = new HashMap<>();
    extra.put("../../evil.txt", "x");
    TestExtensionBuilder.createExtensionZip("test-ext", "1.0.0", zip, false, null, extra);
    IOException e = assertThrows(IOException.class, () -> installer.run(zip.toString(), trusted()));
    assertTrue(e.getMessage().contains("Unsafe zip entry name"), e.getMessage());
    assertFalse(Files.exists(root.resolve("test-ext")));
    assertFalse(Files.exists(tempDir.resolve("evil.txt")));
    assertFalse(Files.exists(tempDir.resolve("home/evil.txt")));
  }

  @Test
  void secondApiJarIsRefused() throws Exception {
    Path zip = tempDir.resolve("two.zip");
    Map<String, String> extra = new HashMap<>();
    extra.put("other-api.jar", "x");
    TestExtensionBuilder.createExtensionZip("test-ext", "1.0.0", zip, false, null, extra);
    IOException e = assertThrows(IOException.class, () -> installer.run(zip.toString(), trusted()));
    assertTrue(e.getMessage().contains("more than one *-api.jar"), e.getMessage());
  }

  /**
   * A zip with an api jar whose manifest has {@code attrs}, an impl jar, and {@code extra} entries
   * (name to content); {@code apiName} is the api jar's entry name.
   */
  private Path rawZip(String apiName, Map<String, String> attrs, Map<String, byte[]> extra)
      throws IOException {
    Manifest mf = new Manifest();
    mf.getMainAttributes().put(Attributes.Name.MANIFEST_VERSION, "1.0");
    for (Map.Entry<String, String> a : attrs.entrySet()) {
      mf.getMainAttributes().putValue(a.getKey(), a.getValue());
    }
    ByteArrayOutputStream api = new ByteArrayOutputStream();
    try (JarOutputStream jos = new JarOutputStream(api, mf)) {
      jos.putNextEntry(new JarEntry("META-INF/btrace-extension.properties"));
      jos.write(
          "extension.id=btrace-statsd\nextension.version=9.9\n".getBytes(StandardCharsets.UTF_8));
      jos.closeEntry();
    }
    Path zip = tempDir.resolve("raw-" + Math.abs(apiName.hashCode()) + ".zip");
    try (ZipOutputStream zos = new ZipOutputStream(Files.newOutputStream(zip))) {
      zos.putNextEntry(new ZipEntry(apiName));
      zos.write(api.toByteArray());
      zos.closeEntry();
      zos.putNextEntry(new ZipEntry("x-1.0-impl.jar"));
      zos.write(new byte[] {0});
      zos.closeEntry();
      for (Map.Entry<String, byte[]> e : extra.entrySet()) {
        zos.putNextEntry(new ZipEntry(e.getKey()));
        zos.write(e.getValue());
        zos.closeEntry();
      }
    }
    return zip;
  }

  private static Map<String, String> manifest(String... keysAndValues) {
    if (keysAndValues.length % 2 != 0) {
      throw new IllegalArgumentException("keys and values must come in pairs");
    }
    Map<String, String> m = new LinkedHashMap<>();
    for (int i = 0; i + 1 < keysAndValues.length; i += 2) {
      m.put(keysAndValues[i], keysAndValues[i + 1]);
    }
    return m;
  }

  /**
   * Without a version in the manifest the agent reads the id from btrace-extension.properties
   * instead, so the installer would check one id and the agent load another.
   */
  @Test
  void aManifestWithoutAVersionIsRefused() throws Exception {
    Path zip =
        rawZip("x-1.0-api.jar", manifest("BTrace-Extension-Id", "my-ext"), Collections.emptyMap());
    IOException e = assertThrows(IOException.class, () -> installer.run(zip.toString(), trusted()));
    assertTrue(e.getMessage().contains("no BTrace-Extension-Version"), e.getMessage());
    assertFalse(Files.exists(root.resolve("my-ext")));
  }

  /** The agent's file matching may ignore case, so 0-API.JAR could be the api jar it reads. */
  @Test
  void anApiJarSuffixInAnotherCaseIsRefused() throws Exception {
    Map<String, byte[]> extra = new HashMap<>();
    extra.put("0-API.JAR", new byte[] {0});
    Path zip =
        rawZip(
            "x-1.0-api.jar",
            manifest("BTrace-Extension-Id", "my-ext", "BTrace-Extension-Version", "1.0"),
            extra);
    IOException e = assertThrows(IOException.class, () -> installer.run(zip.toString(), trusted()));
    assertTrue(e.getMessage().contains("more than one *-api.jar"), e.getMessage());
  }

  /** The agent looks for the api jar only at the top of the extension directory. */
  @Test
  void anApiJarBelowTheTopLevelIsRefused() throws Exception {
    Path zip =
        rawZip(
            "lib/x-1.0-api.jar",
            manifest("BTrace-Extension-Id", "my-ext", "BTrace-Extension-Version", "1.0"),
            Collections.emptyMap());
    IOException e = assertThrows(IOException.class, () -> installer.run(zip.toString(), trusted()));
    assertTrue(e.getMessage().contains("must be a top-level *-api.jar"), e.getMessage());
  }

  /** The agent loads the jar BTrace-Extension-Impl names, which must be the one in the zip. */
  @Test
  void anImplementationNamedElsewhereIsRefused() throws Exception {
    Path zip =
        rawZip(
            "x-1.0-api.jar",
            manifest(
                "BTrace-Extension-Id",
                "my-ext",
                "BTrace-Extension-Version",
                "1.0",
                "BTrace-Extension-Impl",
                "../btrace-statsd/btrace-statsd-impl.jar"),
            Collections.emptyMap());
    IOException e = assertThrows(IOException.class, () -> installer.run(zip.toString(), trusted()));
    assertTrue(e.getMessage().contains("as its implementation"), e.getMessage());
  }

  /** --id adds to the id the target names: both must be the one the zip declares. */
  @Test
  void idOptionDoesNotReplaceTheArtifactId() throws Exception {
    Path zip = zip("dl.zip", "other");
    fetcher.files.put(ZIP_URL, zip);
    fetcher.texts.put(ZIP_URL + ".sha256", HttpsFetcher.digest(zip, "SHA-256"));
    Installer.Options o = options();
    o.id = "other";
    IOException e =
        assertThrows(IOException.class, () -> installer.run("org.example:test-ext:1.0.0", o));
    assertTrue(
        e.getMessage().contains("declares extension id 'other', not 'test-ext'"), e.getMessage());
    assertFalse(Files.exists(root.resolve("other")));
  }

  /** Coordinate parts become URL path segments: '..' or '/' could leave the group's directory. */
  @Test
  void coordinatePartsThatAreNotPlainNamesAreRefused() {
    for (String target :
        new String[] {
          "io.btrace:btrace-x:1/../../../com/evil/art/1/art-1",
          "io.btrace:btrace-x:1..0",
          "io..btrace:btrace-x:1.0",
          "io.btrace:btrace-x:1.0?x",
          "io.btrace:btrace-x:1.0#x"
        }) {
      IllegalArgumentException e =
          assertThrows(
              IllegalArgumentException.class, () -> installer.run(target, options()), target);
      assertTrue(e.getMessage().contains("Invalid coordinate part"), target + ": " + e);
    }
    assertTrue(fetcher.seenHeaders.isEmpty(), String.valueOf(fetcher.seenHeaders.keySet()));
  }

  @Test
  void reinstallReplacesTheWholeDirectory() throws Exception {
    Path dir = root.resolve("test-ext");
    Files.createDirectories(dir);
    Files.write(dir.resolve("stale.jar"), new byte[] {1});
    installer.run(zip("test-ext.zip", "test-ext").toString(), trusted());
    assertFalse(Files.exists(dir.resolve("stale.jar")));
    assertTrue(Files.exists(dir.resolve("test-ext-1.0.0-api.jar")));
    assertWorkDirEmpty();
  }

  @Test
  void coordinateIsCheckedAgainstPublishedSha256() throws Exception {
    Path zip = zip("dl.zip", "test-ext");
    fetcher.files.put(ZIP_URL, zip);
    fetcher.texts.put(ZIP_URL + ".sha256", HttpsFetcher.digest(zip, "SHA-256") + "  x.zip\n");
    installer.run("org.example:test-ext:1.0.0", options());
    assertTrue(Files.exists(root.resolve("test-ext/test-ext-1.0.0-api.jar")));
    assertTrue(output().contains("Checked SHA-256"), output());
  }

  @Test
  void sha1IsUsedWhenNoSha256IsPublished() throws Exception {
    Path zip = zip("dl.zip", "test-ext");
    fetcher.files.put(ZIP_URL, zip);
    fetcher.texts.put(ZIP_URL + ".sha1", HttpsFetcher.digest(zip, "SHA-1"));
    installer.run("org.example:test-ext:1.0.0", options());
    assertTrue(output().contains("Checked SHA-1"), output());
  }

  @Test
  void checksumMismatchInstallsNothing() throws Exception {
    Path zip = zip("dl.zip", "test-ext");
    fetcher.files.put(ZIP_URL, zip);
    fetcher.texts.put(ZIP_URL + ".sha256", repeat('0', 64));
    IOException e =
        assertThrows(
            IOException.class, () -> installer.run("org.example:test-ext:1.0.0", options()));
    assertTrue(e.getMessage().contains("but the repository publishes"), e.getMessage());
    assertFalse(Files.exists(root.resolve("test-ext")));
  }

  @Test
  void missingChecksumNeedsTrustUnverified() throws Exception {
    fetcher.files.put(ZIP_URL, zip("dl.zip", "test-ext"));
    IOException e =
        assertThrows(
            IOException.class, () -> installer.run("org.example:test-ext:1.0.0", options()));
    assertTrue(e.getMessage().contains("--trust-unverified"), e.getMessage());
    assertFalse(Files.exists(root.resolve("test-ext")));
    installer.run("org.example:test-ext:1.0.0", trusted());
    assertTrue(Files.exists(root.resolve("test-ext")));
  }

  @Test
  void artifactIdMustMatchTheManifestId() throws Exception {
    Path zip = zip("dl.zip", "another-id");
    fetcher.files.put(ZIP_URL, zip);
    fetcher.texts.put(ZIP_URL + ".sha256", HttpsFetcher.digest(zip, "SHA-256"));
    IOException e =
        assertThrows(
            IOException.class, () -> installer.run("org.example:test-ext:1.0.0", options()));
    assertTrue(e.getMessage().contains("declares extension id 'another-id'"), e.getMessage());
    assertFalse(Files.exists(root.resolve("another-id")));
  }

  @Test
  void everyFailedCandidateIsReported() {
    IOException e =
        assertThrows(
            IOException.class, () -> installer.run("org.example:test-ext:1.0.0", options()));
    assertTrue(e.getMessage().contains("test-ext-1.0.0-extension.zip: HTTP 404"), e.getMessage());
    assertTrue(e.getMessage().contains("test-ext-1.0.0.zip: HTTP 404"), e.getMessage());
  }

  @Test
  void extensionWithoutLicenseIsRefused() throws Exception {
    Path zip = zip("nolicense.zip", "test-ext", null, Collections.emptyMap());
    IOException e = assertThrows(IOException.class, () -> installer.run(zip.toString(), trusted()));
    assertTrue(e.getMessage().contains("declares no license"), e.getMessage());
    assertFalse(Files.exists(root.resolve("test-ext")));
  }

  @Test
  void shownOnlyLicenseIsShownAndRecorded() throws Exception {
    Path zip = zip("test-ext.zip", "test-ext");
    installer.run(zip.toString(), trusted());
    assertTrue(output().contains("License: Apache-2.0"), output());
    assertTrue(prompts.isEmpty(), prompts.toString());
    Properties rec = SourceRecord.read(root.resolve("test-ext"));
    assertEquals("Apache-2.0", rec.getProperty(SourceRecord.LICENSE));
    assertEquals(LicenseGate.SHOWN, rec.getProperty(SourceRecord.LICENSE_ACCEPTED));
    assertEquals(Installer.UNVERIFIED, rec.getProperty(SourceRecord.VERIFIED));
    assertEquals(HttpsFetcher.digest(zip, "SHA-256"), rec.getProperty(SourceRecord.SHA256));
    assertEquals(zip.toAbsolutePath().toString(), rec.getProperty(SourceRecord.ORIGIN));
  }

  @Test
  void otherLicenseShowsItsTextsAndIsInstalledWhenAccepted() throws Exception {
    answer = true;
    installer.run(gplZip(true).toString(), trusted());
    assertEquals(1, prompts.size());
    assertTrue(prompts.get(0).contains(GPL), prompts.get(0));
    assertTrue(output().contains("GNU GENERAL PUBLIC LICENSE text"), output());
    assertTrue(output().contains("notice text"), output());
    assertEquals(
        LicenseGate.PROMPT,
        SourceRecord.read(root.resolve("test-ext")).getProperty(SourceRecord.LICENSE_ACCEPTED));
  }

  @Test
  void declinedLicenseInstallsNothing() throws Exception {
    answer = false;
    Path zip = gplZip(true);
    IOException e = assertThrows(IOException.class, () -> installer.run(zip.toString(), trusted()));
    assertTrue(e.getMessage().contains("not accepted"), e.getMessage());
    assertFalse(Files.exists(root.resolve("test-ext")));
  }

  @Test
  void otherLicenseWithoutAPromptNeedsAcceptLicense() throws Exception {
    Installer noPrompt =
        new Installer(fetcher, root, new PrintStream(out, true), new PrintStream(err, true), null);
    Path zip = gplZip(true);
    IOException e = assertThrows(IOException.class, () -> noPrompt.run(zip.toString(), trusted()));
    assertTrue(e.getMessage().contains("--accept-license '" + GPL + "'"), e.getMessage());
    assertFalse(Files.exists(root.resolve("test-ext")));
    Installer.Options o = trusted();
    o.acceptLicense = GPL;
    noPrompt.run(zip.toString(), o);
    assertEquals(
        LicenseGate.OPTION,
        SourceRecord.read(root.resolve("test-ext")).getProperty(SourceRecord.LICENSE_ACCEPTED));
  }

  @Test
  void acceptLicenseMustMatchTheDeclaredExpression() throws Exception {
    Path zip = gplZip(true);
    Installer.Options o = trusted();
    o.acceptLicense = "GPL-2.0-only";
    IOException e = assertThrows(IOException.class, () -> installer.run(zip.toString(), o));
    assertTrue(e.getMessage().contains("does not match the declared license"), e.getMessage());
    assertFalse(Files.exists(root.resolve("test-ext")));
  }

  @Test
  void otherLicenseWithoutTextIsRefused() throws Exception {
    Path zip = gplZip(false);
    Installer.Options o = trusted();
    o.acceptLicense = GPL;
    IOException e = assertThrows(IOException.class, () -> installer.run(zip.toString(), o));
    assertTrue(e.getMessage().contains("ships no LICENSE text"), e.getMessage());
  }

  @Test
  void shownOnlyCoversJustTheListedIdentifiers() {
    assertTrue(LicenseGate.shownOnly("Apache-2.0"));
    assertTrue(LicenseGate.shownOnly("apache-2.0"));
    assertTrue(LicenseGate.shownOnly("(MIT OR BSD-3-Clause) AND BSD-2-Clause"));
    assertFalse(LicenseGate.shownOnly(GPL));
    assertFalse(LicenseGate.shownOnly("Apache-2.0+"));
    assertFalse(LicenseGate.shownOnly("LicenseRef-Proprietary"));
    assertFalse(LicenseGate.shownOnly("MIT WITH Some-exception"));
    assertFalse(LicenseGate.shownOnly("AND"));
  }

  @Test
  void inspectShowsTheLicenseAndTheSource() throws Exception {
    installer.run(zip("test-ext.zip", "test-ext").toString(), trusted());
    ExtensionReport r = ExtensionInspector.inspect(root.resolve("test-ext"));
    assertEquals("Apache-2.0", r.license);
    assertTrue(r.toString().contains("License  : Apache-2.0"), r.toString());
    assertTrue(r.toString().contains("Accepted : " + LicenseGate.SHOWN), r.toString());
    assertTrue(r.toJson().contains("\"license\":\"Apache-2.0\""), r.toJson());
  }

  @Test
  void trustedPlainUrlIsDownloadedAndRecordedAsUnverified() throws Exception {
    String url = "https://downloads.example.com/test-ext.zip";
    fetcher.files.put(url, zip("test-ext.zip", "test-ext"));
    installer.run(url, trusted());
    Path dir = root.resolve("test-ext");
    assertTrue(Files.exists(dir.resolve("test-ext-1.0.0-api.jar")));
    Properties record = SourceRecord.read(dir);
    assertEquals(url, record.getProperty(SourceRecord.ORIGIN));
    assertEquals(Installer.UNVERIFIED, record.getProperty(SourceRecord.VERIFIED));
    assertTrue(output().contains("Installed extension 'test-ext' 1.0.0 into: " + dir), output());
    assertWorkDirEmpty();
  }

  @Test
  void privilegedExtensionGetsTheAllowPrivilegedHint() throws Exception {
    Path zip = tempDir.resolve("priv.zip");
    TestExtensionBuilder.createExtensionZip(
        "test-ext", "1.0.0", zip, true, "Apache-2.0", Collections.emptyMap());
    installer.run(zip.toString(), trusted());
    assertTrue(output().contains("This extension requires privileged permissions"), output());
    assertTrue(output().contains("btracex policy set --allowPrivileged true"), output());
  }

  @Test
  void unprivilegedExtensionGetsNoAllowPrivilegedHint() throws Exception {
    installer.run(zip("test-ext.zip", "test-ext").toString(), trusted());
    assertTrue(output().contains("btracex policy set --allowExtensions test-ext"), output());
    assertFalse(output().contains("--allowPrivileged"), output());
  }

  @Test
  void defaultExtensionsRootIsUnderTheUserHome() {
    String btraceHome = System.getenv("BTRACE_HOME");
    String saved = System.getProperty("user.home");
    try {
      System.setProperty("user.home", tempDir.toString());
      assertEquals(
          btraceHome != null && !btraceHome.isEmpty()
              ? Paths.get(btraceHome, "extensions")
              : tempDir.resolve(".btrace").resolve("extensions"),
          Installer.defaultExtensionsRoot());
    } finally {
      System.setProperty("user.home", saved);
    }
  }

  @Test
  void sourceRepositoryIsTheLowerCasedGitHubRepository() {
    assertEquals("gh:acme/ext", Installer.sourceRepository("gh:Acme/Ext@v1/x.zip"));
    assertEquals("gh:acme/ext", Installer.sourceRepository("gh:acme/ext"));
    assertNull(Installer.sourceRepository("https://example.com/x.zip"));
    assertNull(Installer.sourceRepository(null));
  }

  @Test
  void deleteTreeRemovesNestedDirectoriesAndIgnoresMissingOnes() throws Exception {
    Path dir = tempDir.resolve("tree");
    Files.createDirectories(dir.resolve("a/b"));
    Files.write(dir.resolve("a/b/f.txt"), new byte[] {1});
    Files.write(dir.resolve("g.txt"), new byte[] {2});
    Installer.deleteTree(dir);
    assertFalse(Files.exists(dir));
    Installer.deleteTree(dir);
  }

  @Test
  void zipCannotForgeItsSourceRecord() throws Exception {
    Map<String, String> extra = new HashMap<>();
    extra.put(SourceRecord.FILE, "origin=gh:btraceio/btrace@v9/test-ext\nverified=forged\n");
    Path zip = zip("forged.zip", "test-ext", "Apache-2.0", extra);
    installer.run(zip.toString(), trusted());
    Properties record = SourceRecord.read(root.resolve("test-ext"));
    assertEquals(zip.toAbsolutePath().toString(), record.getProperty(SourceRecord.ORIGIN));
    assertEquals(Installer.UNVERIFIED, record.getProperty(SourceRecord.VERIFIED));
  }

  @Test
  void failedPlacementKeepsTheInstalledVersion() throws Exception {
    installer.run(zip("test-ext.zip", "test-ext").toString(), trusted());
    Path dir = root.resolve("test-ext");
    Properties before = SourceRecord.read(dir);

    // a directory where the source record goes: writing the record fails after extraction
    Map<String, String> extra = new HashMap<>();
    extra.put(SourceRecord.FILE + "/x", "x");
    Path bad = zip("bad.zip", "test-ext", "Apache-2.0", extra);
    assertThrows(IOException.class, () -> installer.run(bad.toString(), trusted()));
    assertEquals(before, SourceRecord.read(dir));
    assertTrue(Files.exists(dir.resolve("test-ext-1.0.0-api.jar")));
    assertWorkDirEmpty();
  }

  private void assertWorkDirEmpty() throws IOException {
    Path work = root.resolveSibling(".btracex-work");
    try (Stream<Path> s = Files.list(work)) {
      assertEquals(0, s.count(), "staging or old copies left in " + work);
    }
  }

  private static String repeat(char c, int n) {
    char[] cs = new char[n];
    Arrays.fill(cs, c);
    return new String(cs);
  }

  /** Serves files and texts from maps; everything else is a 404. */
  static final class FakeFetcher implements Fetcher {
    final Map<String, Path> files = new HashMap<>();
    final Map<String, String> texts = new HashMap<>();
    final Map<String, Map<String, String>> seenHeaders = new HashMap<>();

    @Override
    public Path download(String url, Map<String, String> headers) throws IOException {
      HttpsFetcher.requireHttps(url);
      seenHeaders.put(url, headers);
      Path p = files.get(url);
      if (p == null) {
        throw new IOException("HTTP 404 for " + url);
      }
      Path copy = Files.createTempFile("fake-dl-", ".zip");
      Files.copy(p, copy, StandardCopyOption.REPLACE_EXISTING);
      return copy;
    }

    @Override
    public String text(String url, Map<String, String> headers) throws IOException {
      HttpsFetcher.requireHttps(url);
      seenHeaders.put(url, headers);
      return texts.get(url);
    }
  }
}
