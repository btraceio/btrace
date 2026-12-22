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
import static org.junit.jupiter.api.Assertions.assertNull;
import static org.junit.jupiter.api.Assertions.assertThrows;
import static org.junit.jupiter.api.Assertions.assertTrue;

import java.io.ByteArrayOutputStream;
import java.io.IOException;
import java.io.InputStream;
import java.io.PrintStream;
import java.nio.charset.StandardCharsets;
import java.nio.file.Files;
import java.nio.file.Path;
import java.util.ArrayList;
import java.util.Arrays;
import java.util.Base64;
import java.util.Collections;
import java.util.List;
import java.util.Map;
import java.util.Properties;
import java.util.regex.Pattern;
import org.junit.jupiter.api.BeforeEach;
import org.junit.jupiter.api.Test;
import org.junit.jupiter.api.io.TempDir;

class GitHubInstallTest {
  private static final String API = "https://api.example.com";
  private static final String RELEASE = API + "/repos/acme/ext/releases/tags/v1.0.0";
  private static final String DL = "https://github.example.com/acme/ext/releases/download/v1.0.0/";
  private static final String ASSET = "test-ext-1.0.0-extension.zip";

  @TempDir Path tempDir;

  private final ByteArrayOutputStream out = new ByteArrayOutputStream();
  private final ByteArrayOutputStream err = new ByteArrayOutputStream();
  private final InstallerTest.FakeFetcher fetcher = new InstallerTest.FakeFetcher();
  private final List<String> verifiedFor = new ArrayList<>();
  private Path root;
  private Path zip;
  private String sha;
  private boolean verifies = true;

  private final GitHubSource.AttestationCheck check =
      new GitHubSource.AttestationCheck() {
        @Override
        public String name() {
          return "fake";
        }

        @Override
        public void check(
            Path z, String sha256, List<String> bundles, GitHubSource.Target t, String identity)
            throws Exception {
          verifiedFor.add(sha256 + " " + bundles.size() + " " + identity);
          if (!verifies) {
            throw new Exception("signature does not match");
          }
        }
      };

  @BeforeEach
  void setUp() throws IOException {
    root = tempDir.resolve("home/extensions");
    zip = tempDir.resolve(ASSET);
    TestExtensionBuilder.createExtensionZip(
        "test-ext", "1.0.0", zip, false, "Apache-2.0", Collections.emptyMap());
    sha = HttpsFetcher.digest(zip, "SHA-256");
    fetcher.files.put(DL + ASSET, zip);
  }

  private Installer installer(List<GitHubSource.AttestationCheck> checks) {
    return new Installer(
            fetcher,
            root,
            new PrintStream(out, true),
            new PrintStream(err, true),
            q -> {
              throw new AssertionError("unexpected prompt: " + q);
            })
        .withGitHub(new GitHubSource(fetcher, API, null), checks);
  }

  private Installer installer() {
    return installer(Collections.singletonList(check));
  }

  private void release(String digest, String... extraAssets) {
    StringBuilder sb = new StringBuilder("{\"tag_name\":\"v1.0.0\",\"assets\":[");
    sb.append(asset(ASSET, digest));
    for (String a : extraAssets) {
      sb.append(',').append(asset(a, null));
    }
    fetcher.texts.put(RELEASE, sb.append("]}").toString());
  }

  private static String asset(String name, String digest) {
    return "{\"name\":\""
        + name
        + "\",\"browser_download_url\":\""
        + DL
        + name
        + "\""
        + (digest != null ? ",\"digest\":\"sha256:" + digest + "\"" : "")
        + "}";
  }

  /** A bundle whose statement is {@code predicateType} over {@code digest}; not signed. */
  static String bundle(String predicateType, String digest) {
    String stmt =
        "{\"_type\":\"https://in-toto.io/Statement/v1\",\"subject\":[{\"name\":\"x.zip\","
            + "\"digest\":{\"sha256\":\""
            + digest
            + "\"}}],\"predicateType\":\""
            + predicateType
            + "\",\"predicate\":{}}";
    return "{\"mediaType\":\"application/vnd.dev.sigstore.bundle.v0.3+json\","
        + "\"dsseEnvelope\":{\"payloadType\":\"application/vnd.in-toto+json\",\"payload\":\""
        + Base64.getEncoder().encodeToString(stmt.getBytes(StandardCharsets.UTF_8))
        + "\",\"signatures\":[]}}";
  }

  /** A digest that differs from {@code sha256} whatever its first digit. */
  private static String otherDigest(String sha256) {
    return (sha256.charAt(0) == '0' ? "1" : "0") + sha256.substring(1);
  }

  private void attestations(String... bundles) throws IOException {
    StringBuilder sb = new StringBuilder("{\"attestations\":[");
    for (int i = 0; i < bundles.length; i++) {
      Path f = tempDir.resolve("bundle-" + i + ".json");
      Files.write(f, bundles[i].getBytes(StandardCharsets.UTF_8));
      String url = "https://blobs.example.com/b" + i;
      fetcher.files.put(url, f);
      sb.append(i > 0 ? "," : "")
          .append("{\"bundle\":null,\"bundle_url\":\"")
          .append(url)
          .append("\"}");
    }
    fetcher.texts.put(
        API + "/repos/acme/ext/attestations/sha256:" + sha + "?predicate_type=provenance",
        sb.append("]}").toString());
  }

  private String output() {
    return new String(out.toByteArray(), StandardCharsets.UTF_8);
  }

  private String errors() {
    return new String(err.toByteArray(), StandardCharsets.UTF_8);
  }

  @Test
  void attestedReleaseAssetIsInstalled() throws Exception {
    release(sha);
    attestations(
        bundle("https://in-toto.io/attestation/release/v0.2", sha),
        bundle(GitHubSource.SLSA_PROVENANCE, sha),
        bundle(GitHubSource.SLSA_PROVENANCE, otherDigest(sha)));
    installer().run("gh:acme/ext@v1.0.0", new Installer.Options());

    String identity = GitHubSource.identityRegex(GitHubSource.Target.parse("gh:acme/ext@v1.0.0"));
    assertEquals(Collections.singletonList(sha + " 1 " + identity), verifiedFor);
    Properties rec = SourceRecord.read(root.resolve("test-ext"));
    assertEquals("gh:acme/ext@v1.0.0/" + ASSET, rec.getProperty(SourceRecord.ORIGIN));
    assertTrue(rec.getProperty(SourceRecord.VERIFIED).startsWith("GitHub attestation, fake"));
    assertTrue(output().contains("Checked SHA-256 against the release asset digest"), output());
  }

  @Test
  void sha256SumsIsUsedWithoutAnAssetDigest() throws Exception {
    release(null, "SHA256SUMS");
    Path sums = tempDir.resolve("SHA256SUMS");
    Files.write(sums, (sha + "  " + ASSET + "\n").getBytes(StandardCharsets.UTF_8));
    fetcher.texts.put(DL + "SHA256SUMS", new String(Files.readAllBytes(sums), "UTF-8"));
    attestations(bundle(GitHubSource.SLSA_PROVENANCE, sha));
    installer().run("gh:acme/ext@v1.0.0", new Installer.Options());
    assertTrue(output().contains("against the release's SHA256SUMS"), output());
  }

  @Test
  void digestMismatchInstallsNothing() throws Exception {
    release("ab" + sha.substring(2));
    IOException e =
        assertThrows(
            IOException.class,
            () -> installer().run("gh:acme/ext@v1.0.0", new Installer.Options()));
    assertTrue(e.getMessage().contains("release asset digest"), e.getMessage());
    assertFalse(Files.exists(root.resolve("test-ext")));
  }

  @Test
  void failingAttestationInstallsNothing() throws Exception {
    release(sha);
    attestations(bundle(GitHubSource.SLSA_PROVENANCE, sha));
    verifies = false;
    IOException e =
        assertThrows(IOException.class, () -> installer().run("gh:acme/ext@v1.0.0", trusted()));
    assertTrue(e.getMessage().contains("does not verify"), e.getMessage());
    assertFalse(Files.exists(root.resolve("test-ext")));
  }

  @Test
  void missingAttestationNeedsTrustUnverified() throws Exception {
    release(sha);
    attestations(bundle("https://in-toto.io/attestation/release/v0.2", sha));
    IOException e =
        assertThrows(
            IOException.class,
            () -> installer().run("gh:acme/ext@v1.0.0", new Installer.Options()));
    assertTrue(e.getMessage().contains("no build provenance attestation"), e.getMessage());
    assertFalse(Files.exists(root.resolve("test-ext")));

    installer().run("gh:acme/ext@v1.0.0", trusted());
    assertEquals(
        "SHA-256 against the release asset digest only (--trust-unverified)",
        SourceRecord.read(root.resolve("test-ext")).getProperty(SourceRecord.VERIFIED));
    assertTrue(errors().contains("only the SHA-256 checked, against the release asset digest"));
  }

  @Test
  void anUnattestedAssetWithNoDigestIsRecordedAsNothingChecked() throws Exception {
    release(null);
    attestations();
    installer().run("gh:acme/ext@v1.0.0", trusted());
    assertEquals(
        Installer.UNVERIFIED,
        SourceRecord.read(root.resolve("test-ext")).getProperty(SourceRecord.VERIFIED));
    assertTrue(errors().contains("installed with nothing checked"), errors());
    assertFalse(errors().contains("only the SHA-256"), errors());
  }

  @Test
  void anUnattestedAssetMustStillDeclareTheIdItWasAskedFor() throws Exception {
    String other = "other-ext-1.0.0-extension.zip";
    fetcher.files.put(DL + other, zip); // declares test-ext
    fetcher.texts.put(RELEASE, "{\"tag_name\":\"v1.0.0\",\"assets\":[" + asset(other, sha) + "]}");
    attestations();
    IOException e =
        assertThrows(
            IOException.class, () -> installer().run("gh:acme/ext@v1.0.0/other-ext", trusted()));
    assertTrue(e.getMessage().contains("declares extension id 'test-ext'"), e.getMessage());
    assertFalse(Files.exists(root.resolve("test-ext")));
    assertFalse(Files.exists(root.resolve("other-ext")));
  }

  @Test
  void noVerifierRefusesUnlessTrusted() throws Exception {
    release(sha);
    attestations(bundle(GitHubSource.SLSA_PROVENANCE, sha));
    IOException e =
        assertThrows(
            IOException.class,
            () ->
                installer(Collections.emptyList())
                    .run("gh:acme/ext@v1.0.0", new Installer.Options()));
    assertTrue(e.getMessage().contains("No attestation verifier can run here"), e.getMessage());
    assertFalse(Files.exists(root.resolve("test-ext")));
  }

  @Test
  void severalExtensionZipsNeedAnAssetName() throws Exception {
    release(sha, "other-1.0.0-extension.zip");
    IOException e =
        assertThrows(
            IOException.class,
            () -> installer().run("gh:acme/ext@v1.0.0", new Installer.Options()));
    assertTrue(e.getMessage().contains("name one as gh:acme/ext@v1.0.0/<asset>"), e.getMessage());

    attestations(bundle(GitHubSource.SLSA_PROVENANCE, sha));
    installer().run("gh:acme/ext@v1.0.0/" + ASSET, new Installer.Options());
    assertTrue(Files.exists(root.resolve("test-ext")));
  }

  @Test
  void extensionIdSelectsItsZip() throws Exception {
    release(sha, "test-ext-two-1.0.0-extension.zip", "other-1.0.0-extension.zip");
    attestations(bundle(GitHubSource.SLSA_PROVENANCE, sha));
    installer().run("gh:acme/ext@v1.0.0/test-ext", new Installer.Options());
    assertTrue(Files.exists(root.resolve("test-ext")));
  }

  @Test
  void extensionIdMustMatchTheManifest() throws Exception {
    String renamed = "other-1.0.0-extension.zip";
    fetcher.files.put(DL + renamed, zip);
    fetcher.texts.put(RELEASE, "{\"assets\":[" + asset(renamed, sha) + "]}");
    attestations(bundle(GitHubSource.SLSA_PROVENANCE, sha));
    IOException e =
        assertThrows(
            IOException.class,
            () -> installer().run("gh:acme/ext@v1.0.0/other", new Installer.Options()));
    assertTrue(
        e.getMessage().contains("declares extension id 'test-ext', not 'other'"), e.getMessage());
    assertFalse(Files.exists(root.resolve("test-ext")));
  }

  @Test
  void targetSelection() {
    GitHubSource.Target llm = GitHubSource.Target.parse("gh:a/b@v1/btrace-llm");
    assertTrue(llm.selects("btrace-llm-3.1.0-extension.zip"));
    assertTrue(llm.selects("btrace-llm-3.1.0-RC1-extension.zip"));
    assertFalse(llm.selects("btrace-llm-trace-3.1.0-extension.zip"));
    assertFalse(llm.selects("btrace-llm-3.1.0.zip"));
    assertEquals("btrace-llm", llm.extensionId());
    GitHubSource.Target named = GitHubSource.Target.parse("gh:a/b@v1/x-extension.zip");
    assertTrue(named.selects("x-extension.zip"));
    assertNull(named.extensionId());
    assertFalse(GitHubSource.Target.parse("gh:a/b@v1").selects("btrace-verify-3.1.0.zip"));
  }

  @Test
  void missingReleaseIsReported() {
    IOException e =
        assertThrows(
            IOException.class,
            () -> installer().run("gh:acme/ext@v1.0.0", new Installer.Options()));
    assertEquals("No release v1.0.0 in acme/ext", e.getMessage());
  }

  @Test
  void extensionFromOneRepositoryIsNotReplacedFromAnother() throws Exception {
    release(sha);
    attestations(bundle(GitHubSource.SLSA_PROVENANCE, sha));
    installer().run("gh:acme/ext@v1.0.0", new Installer.Options());

    String other = API + "/repos/evil/ext/releases/tags/v1.0.0";
    fetcher.texts.put(other, fetcher.texts.get(RELEASE));
    fetcher.texts.put(
        API + "/repos/evil/ext/attestations/sha256:" + sha + "?predicate_type=provenance",
        fetcher.texts.get(
            API + "/repos/acme/ext/attestations/sha256:" + sha + "?predicate_type=provenance"));
    IOException e =
        assertThrows(
            IOException.class,
            () -> installer().run("gh:evil/ext@v1.0.0", new Installer.Options()));
    assertTrue(e.getMessage().contains("was installed from gh:acme/ext"), e.getMessage());
    assertEquals(
        "gh:acme/ext@v1.0.0/" + ASSET,
        SourceRecord.read(root.resolve("test-ext")).getProperty(SourceRecord.ORIGIN));

    Installer.Options replace = new Installer.Options();
    replace.replaceSource = true;
    installer().run("gh:evil/ext@v1.0.0", replace);
    assertEquals(
        "gh:evil/ext@v1.0.0/" + ASSET,
        SourceRecord.read(root.resolve("test-ext")).getProperty(SourceRecord.ORIGIN));
  }

  @Test
  void btraceIdsComeOnlyFromBTrace() throws Exception {
    Path btraceZip = tempDir.resolve("btrace-jmx-1.0.0-extension.zip");
    TestExtensionBuilder.createExtensionZip(
        "btrace-jmx", "1.0.0", btraceZip, false, "Apache-2.0", Collections.emptyMap());
    sha = HttpsFetcher.digest(btraceZip, "SHA-256");
    String name = btraceZip.getFileName().toString();
    fetcher.files.put(DL + name, btraceZip);
    fetcher.texts.put(RELEASE, "{\"assets\":[" + asset(name, sha) + "]}");
    attestations(bundle(GitHubSource.SLSA_PROVENANCE, sha));
    IOException e =
        assertThrows(
            IOException.class,
            () -> installer().run("gh:acme/ext@v1.0.0/btrace-jmx", new Installer.Options()));
    assertTrue(e.getMessage().contains("are BTrace's"), e.getMessage());
    assertFalse(Files.exists(root.resolve("btrace-jmx")));

    IOException local =
        assertThrows(IOException.class, () -> installer().run(btraceZip.toString(), trusted()));
    assertTrue(
        local.getMessage().contains("gh:btraceio/btrace@<tag>/btrace-jmx"), local.getMessage());

    Installer.Options replace = trusted();
    replace.replaceSource = true;
    installer().run(btraceZip.toString(), replace);
    assertTrue(Files.exists(root.resolve("btrace-jmx")));
  }

  @Test
  void btraceIdsInstallFromBTraceSources() throws Exception {
    Path btraceZip = tempDir.resolve("btrace-jmx-1.0.0-extension.zip");
    TestExtensionBuilder.createExtensionZip(
        "btrace-jmx", "1.0.0", btraceZip, false, "Apache-2.0", Collections.emptyMap());
    sha = HttpsFetcher.digest(btraceZip, "SHA-256");
    String name = btraceZip.getFileName().toString();
    String btraceRelease = API + "/repos/btraceio/btrace/releases/tags/v1.0.0";
    fetcher.files.put(DL + name, btraceZip);
    fetcher.texts.put(btraceRelease, "{\"assets\":[" + asset(name, sha) + "]}");
    fetcher.texts.put(
        API + "/repos/btraceio/btrace/attestations/sha256:" + sha + "?predicate_type=provenance",
        "{\"attestations\":[{\"bundle\":" + bundle(GitHubSource.SLSA_PROVENANCE, sha) + "}]}");
    installer().run("gh:btraceio/btrace@v1.0.0/btrace-jmx", new Installer.Options());
    assertEquals(
        "gh:btraceio/btrace@v1.0.0/" + name,
        SourceRecord.read(root.resolve("btrace-jmx")).getProperty(SourceRecord.ORIGIN));

    String maven = Installer.MAVEN_CENTRAL + "/io/btrace/btrace-jmx/1.0.0/btrace-jmx-1.0.0";
    fetcher.files.put(maven + "-extension.zip", btraceZip);
    fetcher.texts.put(maven + "-extension.zip.sha256", sha);
    root.resolve("btrace-jmx").resolve(SourceRecord.FILE).toFile().delete();
    installer().run("io.btrace:btrace-jmx:1.0.0", new Installer.Options());
    assertTrue(
        SourceRecord.read(root.resolve("btrace-jmx"))
            .getProperty(SourceRecord.ORIGIN)
            .startsWith(maven));
  }

  /** Any repository can publish under io.btrace, and the checksum it serves is its own. */
  @Test
  void btraceIdsComeFromIoBtraceCoordinatesOnlyOnMavenCentral() throws Exception {
    Path btraceZip = tempDir.resolve("btrace-jmx-1.0.0-extension.zip");
    TestExtensionBuilder.createExtensionZip(
        "btrace-jmx", "1.0.0", btraceZip, false, "Apache-2.0", Collections.emptyMap());
    String maven = "https://repo.example.com/m2/io/btrace/btrace-jmx/1.0.0/btrace-jmx-1.0.0";
    fetcher.files.put(maven + "-extension.zip", btraceZip);
    fetcher.texts.put(maven + "-extension.zip.sha256", HttpsFetcher.digest(btraceZip, "SHA-256"));
    Installer.Options o = new Installer.Options();
    o.repos = Arrays.asList(Installer.MAVEN_CENTRAL, "https://repo.example.com/m2");
    IOException e =
        assertThrows(IOException.class, () -> installer().run("io.btrace:btrace-jmx:1.0.0", o));
    assertTrue(e.getMessage().contains("are BTrace's"), e.getMessage());
    assertFalse(Files.exists(root.resolve("btrace-jmx")));
  }

  /**
   * On a case-insensitive file system, BTrace-jmx would replace the directory of an installed
   * btrace-jmx that has no source record, as a bundled extension has none.
   */
  @Test
  void anIdDifferingOnlyInCaseFromAnInstalledOneIsRefused() throws Exception {
    Path installed = Files.createDirectories(root.resolve("btrace-jmx"));
    Files.write(installed.resolve("bundled"), new byte[0]);
    Path upper = tempDir.resolve("upper.zip");
    TestExtensionBuilder.createExtensionZip(
        "BTrace-jmx", "1.0.0", upper, false, "Apache-2.0", Collections.emptyMap());
    Installer.Options replace = trusted();
    replace.replaceSource = true;
    IOException e =
        assertThrows(IOException.class, () -> installer().run(upper.toString(), replace));
    assertTrue(e.getMessage().contains("differs only in case"), e.getMessage());
    assertTrue(Files.exists(installed.resolve("bundled")));
  }

  @Test
  void theBTracePrefixIsMatchedInAnyCase() throws Exception {
    Path upper = tempDir.resolve("upper.zip");
    TestExtensionBuilder.createExtensionZip(
        "BTrace-jmx", "1.0.0", upper, false, "Apache-2.0", Collections.emptyMap());
    IOException e =
        assertThrows(IOException.class, () -> installer().run(upper.toString(), trusted()));
    assertTrue(e.getMessage().contains("are BTrace's"), e.getMessage());
  }

  @Test
  void dryRunNamesTheReleaseAndSigner() throws Exception {
    Installer.Options o = new Installer.Options();
    o.dryRun = true;
    installer().run("gh:btraceio/btrace@v3.1.0", o);
    assertTrue(output().contains(API + "/repos/btraceio/btrace/releases/tags/v3.1.0"), output());
    assertTrue(output().contains("release\\.yml@refs/heads/(main|release/"), output());
  }

  @Test
  void tokenGoesToTheApiOnly() throws Exception {
    release(sha);
    attestations(bundle(GitHubSource.SLSA_PROVENANCE, sha));
    new Installer(fetcher, root, new PrintStream(out, true), new PrintStream(err, true), null)
        .withGitHub(new GitHubSource(fetcher, API, "secret"), Collections.singletonList(check))
        .run("gh:acme/ext@v1.0.0", new Installer.Options());
    assertEquals("Bearer secret", fetcher.seenHeaders.get(RELEASE).get("Authorization"));
    Map<String, String> dl = fetcher.seenHeaders.get(DL + ASSET);
    assertTrue(dl == null || !dl.containsKey("Authorization"));
  }

  private static Installer.Options trusted() {
    Installer.Options o = new Installer.Options();
    o.trustUnverified = true;
    return o;
  }

  // GitHubSource pieces

  @Test
  void targetsAreParsed() {
    GitHubSource.Target t = GitHubSource.Target.parse("gh:btraceio/btrace@v3.1.0/x-extension.zip");
    assertEquals("btraceio/btrace", t.repository());
    assertEquals("v3.1.0", t.tag);
    assertEquals("x-extension.zip", t.asset);
    assertNull(GitHubSource.Target.parse("gh:a/b@v1").asset);
    for (String bad :
        new String[] {
          "gh:a@v1", "gh:a/b", "gh:a/b@", "gh:a/b@v1/c/d", "gh:../b@v1", "gh:a/..@v1", "gh:a/b@.."
        }) {
      assertThrows(IllegalArgumentException.class, () -> GitHubSource.Target.parse(bad), bad);
    }
  }

  @Test
  void signerPatterns() {
    Pattern btrace =
        Pattern.compile(
            GitHubSource.identityRegex(GitHubSource.Target.parse("gh:btraceio/btrace@v3.1.0")));
    String wf = "https://github.com/btraceio/btrace/.github/workflows/";
    for (String ok :
        new String[] {"release.yml@refs/heads/main", "release.yml@refs/heads/release/3.1._"}) {
      assertTrue(btrace.matcher(wf + ok).find(), ok);
    }
    for (String bad :
        new String[] {
          "other.yml@refs/heads/main",
          "release.yml@refs/heads/feature",
          "release.yml@refs/heads/main2",
          "release.yml@refs/tags/v3.1.0",
          "release.yml@refs/heads/release/3.1._x",
          "releaseXyml@refs/heads/main"
        }) {
      assertFalse(btrace.matcher(wf + bad).find(), bad);
    }

    Pattern other =
        Pattern.compile(GitHubSource.identityRegex(GitHubSource.Target.parse("gh:acme/ext@v1.0")));
    String acme = "https://github.com/acme/ext/.github/workflows/";
    for (String ok :
        new String[] {
          "build.yml@refs/tags/v1.0", "release.yaml@refs/heads/main", "r.yml@refs/heads/rel/1.x"
        }) {
      assertTrue(other.matcher(acme + ok).find(), ok);
    }
    for (String san :
        new String[] {
          "https://github.com/acme/extra/.github/workflows/build.yml@refs/tags/v1.0",
          "https://github.com/acmeXext/.github/workflows/build.yml@refs/tags/v1.0",
          "https://github.com/evil/x/.github/workflows/a.yml@refs/tags/v1.0#"
              + acme
              + "b.yml@refs/tags/v1.0",
          acme + "sub/build.yml@refs/tags/v1.0",
          acme + "build.yml@refs/pull/1/merge",
          acme + "build.yml"
        }) {
      assertFalse(other.matcher(san).find(), san);
    }
  }

  /**
   * GitHub finds a repository whatever the case it is typed in, and its certificates spell the name
   * as GitHub does: a target typed in another case still matches.
   */
  @Test
  void signerPatternsIgnoreTheCaseTheRepositoryIsTypedIn() {
    Pattern btrace =
        Pattern.compile(
            GitHubSource.identityRegex(GitHubSource.Target.parse("gh:BTraceIO/BTrace@v3.1.0")));
    assertTrue(
        btrace
            .matcher(
                "https://github.com/btraceio/btrace/.github/workflows/release.yml@refs/heads/main")
            .find());
    Pattern other =
        Pattern.compile(GitHubSource.identityRegex(GitHubSource.Target.parse("gh:ACME/Ext@v1.0")));
    assertTrue(
        other
            .matcher("https://github.com/acme/ext/.github/workflows/build.yml@refs/tags/v1.0")
            .find());
    // only the repository is matched in any case, not the rest of the SAN
    assertFalse(
        other
            .matcher("https://github.com/acme/ext/.GITHUB/workflows/build.yml@refs/tags/v1.0")
            .find());
  }

  private static byte[] resource(String name) throws IOException {
    try (InputStream in = GitHubInstallTest.class.getResourceAsStream(name)) {
      ByteArrayOutputStream b = new ByteArrayOutputStream();
      byte[] buf = new byte[8192];
      int n;
      while ((n = in.read(buf)) > 0) {
        b.write(buf, 0, n);
      }
      return b.toByteArray();
    }
  }

  /** A blob GitHub served for the GitHub CLI's v2.108.0 release attestation. */
  @Test
  void decodesGitHubSnappyBlob() throws Exception {
    byte[] json = resource("cli-2.108.0-release-attestation.json");
    assertEquals(
        new String(json, StandardCharsets.UTF_8),
        new String(
            Snappy.decompress(resource("cli-2.108.0-release-attestation.snappy")),
            StandardCharsets.UTF_8));
  }

  @Test
  void corruptSnappyIsAnIoException() throws Exception {
    byte[] blob = resource("cli-2.108.0-release-attestation.snappy");
    assertThrows(IOException.class, () -> Snappy.decompress(Arrays.copyOf(blob, 200)));
    assertThrows(IOException.class, () -> Snappy.decompress(new byte[] {(byte) 0x80}));
  }

  @Test
  void snappyTagCutShortIsAnIoException() {
    // Length 4, then a tag whose extra bytes are missing: a long literal length, and copies
    // with 1-, 2- and 4-byte offsets.
    for (int tag : new int[] {60 << 2, 0x01, 0x02, 0x03}) {
      IOException e =
          assertThrows(
              IOException.class, () -> Snappy.decompress(new byte[] {4, (byte) tag}), "tag " + tag);
      assertTrue(e.getMessage().contains("inside a tag"), e.getMessage());
    }
  }

  /** The SLSA provenance of the GitHub CLI's gh_2.108.0_linux_amd64.tar.gz. */
  @Test
  void selectsProvenanceForTheDigest() throws Exception {
    String prov = new String(resource("cli-2.108.0-provenance.json"), StandardCharsets.UTF_8);
    String release =
        new String(resource("cli-2.108.0-release-attestation.json"), StandardCharsets.UTF_8);
    String digest = "09e70fd99387e52be0194131aafbac111d3404970ccc0a936f77654bba5f691e";
    assertTrue(GitHubSource.isProvenanceFor(prov, digest));
    assertFalse(GitHubSource.isProvenanceFor(prov, "00" + digest.substring(2)));
    assertFalse(GitHubSource.isProvenanceFor(release, digest));
    assertFalse(GitHubSource.isProvenanceFor("{\"x\":1}", digest));
    assertFalse(GitHubSource.isProvenanceFor("not json", digest));
  }

  @Test
  void jsonRoundTrip() {
    String text = "{\"a\":\"line1\\nline2\\t\\\"q\\\" \\\\ \\u0001\",\"n\":[1,2.5,true,null]}";
    Object parsed = Json.parse(text);
    assertEquals(parsed, Json.parse(ExtensionReport.toJson(parsed)));
  }

  @Test
  void jsonReader() {
    Object v = Json.parse("{\"a\":[1,2.5,true,null,\"x\\u0041\\n\"],\"b\":{}}");
    Map<String, Object> m = Json.object(v, "top");
    List<Object> a = Json.array(m.get("a"), "a");
    assertEquals(1L, a.get(0));
    assertEquals(2.5, a.get(1));
    assertEquals(Boolean.TRUE, a.get(2));
    assertNull(a.get(3));
    assertEquals("xA\n", a.get(4));
    for (String bad : new String[] {"", "{", "[1,]", "{\"a\" 1}", "\"\\q\"", "1 2", "tru"}) {
      assertThrows(IllegalArgumentException.class, () -> Json.parse(bad), bad);
    }
  }
}
