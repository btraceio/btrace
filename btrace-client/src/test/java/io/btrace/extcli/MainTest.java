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

import static org.junit.jupiter.api.Assertions.*;
import static org.junit.jupiter.api.Assumptions.assumeTrue;

import java.io.ByteArrayOutputStream;
import java.io.PrintStream;
import java.nio.charset.StandardCharsets;
import java.nio.file.Files;
import java.nio.file.Path;
import java.nio.file.Paths;
import java.util.Collections;
import java.util.Properties;
import org.junit.jupiter.api.AfterEach;
import org.junit.jupiter.api.BeforeEach;
import org.junit.jupiter.api.Test;
import org.junit.jupiter.api.io.TempDir;

class MainTest {

  @TempDir Path tempDir;

  private final ByteArrayOutputStream outContent = new ByteArrayOutputStream();
  private final ByteArrayOutputStream errContent = new ByteArrayOutputStream();
  private final PrintStream originalOut = System.out;
  private final PrintStream originalErr = System.err;
  private final String originalHome = System.getProperty("user.home");
  private Path home;

  @BeforeEach
  void setUpStreams() throws Exception {
    System.setOut(new PrintStream(outContent));
    System.setErr(new PrintStream(errContent));
    // btracex reads ~/.btrace; keep it inside the test's directory
    home = Files.createDirectories(tempDir.resolve("home"));
    System.setProperty("user.home", home.toString());
  }

  @AfterEach
  void restoreStreams() {
    System.setOut(originalOut);
    System.setErr(originalErr);
    System.setProperty("user.home", originalHome);
  }

  private String out() {
    return new String(outContent.toByteArray(), StandardCharsets.UTF_8);
  }

  private String err() {
    return new String(errContent.toByteArray(), StandardCharsets.UTF_8);
  }

  private static void assumeNoBTraceHome() {
    assumeTrue(System.getenv("BTRACE_HOME") == null, "BTRACE_HOME is set");
    assumeTrue(System.getenv("BTRACE_EXT_PATH") == null, "BTRACE_EXT_PATH is set");
  }

  @Test
  void showsHelpWithNoArgs() throws Exception {
    Main.main(new String[] {});

    String output = outContent.toString();
    assertTrue(output.contains("Usage") || output.contains("usage"), "Should show usage");
  }

  @Test
  void showsHelpWithHelpFlag() throws Exception {
    Main.main(new String[] {"--help"});

    String output = outContent.toString();
    assertTrue(output.contains("Usage") || output.contains("usage"), "Should show usage");
  }

  @Test
  void inspectCommandWithValidExtension() throws Exception {
    Path extDir = tempDir.resolve("test-ext");
    TestExtensionBuilder.createExtensionDirectory("test-ext", "1.0.0", extDir, false);

    Main.main(new String[] {"inspect", extDir.toString()});

    String output = outContent.toString();
    assertTrue(output.contains("test-ext"), "Should display extension ID");
  }

  @Test
  void inspectCommandWithJsonFlag() throws Exception {
    Path extDir = tempDir.resolve("test-ext");
    TestExtensionBuilder.createExtensionDirectory("test-ext", "1.0.0", extDir, false);

    Main.main(new String[] {"inspect", extDir.toString(), "--json"});

    String output = outContent.toString();
    assertTrue(output.contains("{") && output.contains("}"), "Should output JSON");
    assertTrue(output.contains("\"id\""), "JSON should contain id field");
  }

  @Test
  void listCommandExecutes() throws Exception {
    Main.main(new String[] {"list"});

    // Should execute without throwing exception
    String output = outContent.toString();
    assertNotNull(output);
  }

  @Test
  void unknownCommandShowsError() throws Exception {
    Main.main(new String[] {"invalid-command"});

    String error = errContent.toString();
    assertTrue(error.contains("Unknown command"), "Should show unknown command error");
  }

  @Test
  void usageListsInstallAndVerifier() throws Exception {
    Main.main(new String[] {"-h"});
    String usage = out();
    assertTrue(usage.startsWith("btracex - BTrace extensions CLI"), usage);
    assertTrue(
        usage.contains(
            "btracex install <gh:owner/repo@tag[/asset]|groupId:artifactId:version|zip|https-url>"
                + " [--repo <url> ...]"),
        usage);
    assertTrue(usage.contains("[--id <extId>] [--trust-unverified] [--accept-license <spdx>]"));
    assertTrue(usage.contains("btracex verifier status"), usage);
    assertTrue(usage.contains("btracex verifier install [--from <zip|https-url>]"), usage);
  }

  @Test
  void verifierStatusIsTheDefaultSubcommand() throws Exception {
    VerifierBundle pinned = VerifierBundle.pinned();
    Main.main(new String[] {"verifier"});
    String status = out();
    assertTrue(
        status.contains("Verifier bundle: " + pinned.asset + " (SHA-256 " + pinned.sha256 + ")"),
        status);
    assertTrue(status.contains("Installed      : no"), status);
    assertTrue(status.contains("Install it with: btracex verifier install"), status);
    assertTrue(
        status.contains("Usable here    : yes (Java " + VerifierBundle.javaMajor() + ")")
            || status.contains("Usable here    : no, needs Java 11+"),
        status);
  }

  @Test
  void verifierInstallFromALocalZipShowsInStatus() throws Exception {
    Path zip = Paths.get(System.getProperty("btrace.verify.zip"));
    Main.main(new String[] {"verifier", "install", "--from", zip.toString()});
    VerifierBundle pinned = VerifierBundle.pinned();
    assertTrue(pinned.installDir().startsWith(home), pinned.installDir().toString());
    assertTrue(
        out().contains("Installed the attestation verifier into " + pinned.installDir()), out());
    assertTrue(pinned.installed());

    outContent.reset();
    Main.main(new String[] {"verifier", "status"});
    assertTrue(out().contains("Installed      : yes, in " + pinned.installDir()), out());
    assertFalse(out().contains("Install it with"), out());
  }

  @Test
  void installDryRunOfACoordinateTriesEveryRepository() throws Exception {
    Main.main(
        new String[] {
          "install",
          "org.example:test-ext:1.0.0",
          "--repo",
          "https://one.example.com/m2/",
          "--repo",
          "https://two.example.com/m2",
          "--dry-run"
        });
    String o = out();
    assertTrue(o.contains("[DRY-RUN] Candidate URLs"), o);
    assertTrue(
        o.contains(
            "  https://one.example.com/m2/org/example/test-ext/1.0.0/test-ext-1.0.0-extension.zip"),
        o);
    assertTrue(
        o.contains("  https://two.example.com/m2/org/example/test-ext/1.0.0/test-ext-1.0.0.zip"),
        o);
    assertFalse(o.contains("repo1.maven.org"), "--repo replaces the default: " + o);
  }

  @Test
  void installDryRunOfAGitHubReleaseNamesTheSigner() throws Exception {
    Main.main(new String[] {"install", "gh:acme/ext@v1.0.0", "--dry-run"});
    String o = out();
    assertTrue(o.contains("[DRY-RUN] Would look up release v1.0.0 of acme/ext"), o);
    assertTrue(o.contains("/repos/acme/ext/releases/tags/v1.0.0"), o);
    assertTrue(o.contains("attestation signer must match: "), o);
  }

  @Test
  void installDryRunOfAUrlTakesEveryOption() throws Exception {
    Main.main(
        new String[] {
          "install",
          "https://example.com/test-ext.zip",
          "--id",
          "test-ext",
          "--trust-unverified",
          "--replace-source",
          "--accept-license",
          "MIT",
          "--dry-run"
        });
    assertTrue(
        out().contains("[DRY-RUN] Would download: https://example.com/test-ext.zip (unverified)"),
        out());

    outContent.reset();
    Main.main(new String[] {"install", "--dry-run", "https://example.com/test-ext.zip"});
    assertTrue(out().contains("(needs --trust-unverified)"), out());
  }

  @Test
  void installOfATrustedLocalZipGoesIntoTheHomeExtensions() throws Exception {
    assumeNoBTraceHome();
    Path zip = tempDir.resolve("test-ext.zip");
    TestExtensionBuilder.createExtensionZip(
        "test-ext", "1.0.0", zip, false, "Apache-2.0", Collections.emptyMap());
    Main.main(new String[] {"install", zip.toString(), "--trust-unverified"});
    Path dir = home.resolve(".btrace").resolve("extensions").resolve("test-ext");
    assertTrue(out().contains("Installed extension 'test-ext' 1.0.0 into: " + dir), out());
    Properties record = SourceRecord.read(dir);
    assertEquals(Installer.UNVERIFIED, record.getProperty(SourceRecord.VERIFIED));
    assertEquals(zip.toAbsolutePath().toString(), record.getProperty(SourceRecord.ORIGIN));
  }

  @Test
  void inspectOfAnUnknownIdIsAnError() throws Exception {
    assumeNoBTraceHome();
    Main.main(new String[] {"inspect", "no-such-ext"});
    assertTrue(err().contains("Extension id not found in known repositories: no-such-ext"), err());
    assertEquals("", out());
  }

  @Test
  void inspectOfAnInstalledIdFindsIt() throws Exception {
    assumeNoBTraceHome();
    Path dir = home.resolve(".btrace").resolve("extensions").resolve("test-ext");
    TestExtensionBuilder.createExtensionDirectory("test-ext", "1.0.0", dir, false);
    Main.main(new String[] {"inspect", "test-ext", "--json"});
    assertTrue(out().contains("\"id\""), out());
    assertTrue(out().contains("test-ext"), out());
  }

  @Test
  void policyNeedsASubcommand() throws Exception {
    Main.main(new String[] {"policy"});
    assertTrue(err().contains("policy requires a subcommand: print|set|edit"), err());
    assertTrue(out().contains("Usage:"), out());
  }

  @Test
  void policySetThenPrint() throws Exception {
    Path policy = tempDir.resolve("perms.properties");
    Main.main(
        new String[] {
          "policy", "set", "--allowPrivileged", "true", "--policy-file", policy.toString()
        });
    assertTrue(out().contains("Policy saved to " + policy), out());
    assertTrue(Files.isRegularFile(policy));

    outContent.reset();
    Main.main(new String[] {"policy", "print", "--policy-file", policy.toString(), "--json"});
    assertTrue(out().contains("\"allowPrivileged\":\"true\""), out());
  }

  @Test
  void unknownPolicySubcommandIsAnError() throws Exception {
    Path policy = tempDir.resolve("perms.properties");
    Main.main(new String[] {"policy", "bogus", "--policy-file", policy.toString()});
    assertTrue(err().contains("Unknown policy subcommand: bogus"), err());
    assertTrue(out().contains("Usage:"), out());
  }
}
