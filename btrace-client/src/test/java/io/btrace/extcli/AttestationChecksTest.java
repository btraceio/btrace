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

import static org.junit.jupiter.api.Assertions.assertArrayEquals;
import static org.junit.jupiter.api.Assertions.assertEquals;
import static org.junit.jupiter.api.Assertions.assertFalse;
import static org.junit.jupiter.api.Assertions.assertNull;
import static org.junit.jupiter.api.Assertions.assertSame;
import static org.junit.jupiter.api.Assertions.assertThrows;
import static org.junit.jupiter.api.Assertions.assertTrue;
import static org.junit.jupiter.api.Assumptions.assumeTrue;

import java.io.ByteArrayOutputStream;
import java.io.File;
import java.io.PrintStream;
import java.nio.charset.StandardCharsets;
import java.nio.file.Files;
import java.nio.file.Path;
import java.util.ArrayList;
import java.util.Arrays;
import java.util.Collections;
import java.util.List;
import org.junit.jupiter.api.Test;
import org.junit.jupiter.api.io.TempDir;

class AttestationChecksTest {
  private static final boolean WINDOWS = File.separatorChar == '\\';
  private static final String SHA =
      "00ff7f80" + "0123456789abcdef0123456789abcdef0123456789abcdef01234567";
  private static final GitHubSource.Target TARGET =
      new GitHubSource.Target("acme", "ext", "v1.0.0", null);

  @TempDir Path tempDir;

  @Test
  void hexDecodesLowerCaseDigests() {
    assertArrayEquals(new byte[] {0, -1, 127, -128}, AttestationChecks.hex("00ff7f80"));
    assertEquals(32, AttestationChecks.hex(SHA).length);
    assertEquals(0, AttestationChecks.hex("").length);
  }

  @Test
  void howToEnableDependsOnTheJavaVersion() {
    String saved = System.getProperty("java.specification.version");
    try {
      System.setProperty("java.specification.version", "1.8");
      String java8 = AttestationChecks.howToEnable();
      assertTrue(java8.startsWith("Install the GitHub CLI (gh)"), java8);
      assertTrue(java8.contains("Java 11+"), java8);
      System.setProperty("java.specification.version", "11");
      assertEquals(
          "Run 'btracex verifier install', or install the GitHub CLI (gh)",
          AttestationChecks.howToEnable());
    } finally {
      System.setProperty("java.specification.version", saved);
    }
  }

  @Test
  void inProcessStopsAtTheFirstBundleThatVerifies() throws Exception {
    List<String> calls = new ArrayList<>();
    GitHubSource.AttestationCheck check =
        AttestationChecks.inProcess(
            (sha256, bundle, identity, issuer) -> {
              assertArrayEquals(AttestationChecks.hex(SHA), sha256);
              calls.add(bundle + " " + identity + " " + issuer);
              if (bundle.equals("b1")) {
                throw new Exception("b1 is not signed");
              }
            });
    assertEquals("Sigstore (btrace-verify)", check.name());
    check.check(tempDir, SHA, Arrays.asList("b1", "b2", "b3"), TARGET, "signer");
    assertEquals(
        Arrays.asList("b1 signer " + GitHubSource.ISSUER, "b2 signer " + GitHubSource.ISSUER),
        calls);
  }

  @Test
  void inProcessReportsTheLastFailure() {
    Exception last = new Exception("b2 is not signed");
    GitHubSource.AttestationCheck check =
        AttestationChecks.inProcess(
            (sha256, bundle, identity, issuer) -> {
              throw bundle.equals("b2") ? last : new Exception("b1 is not signed");
            });
    Exception e =
        assertThrows(
            Exception.class,
            () -> check.check(tempDir, SHA, Arrays.asList("b1", "b2"), TARGET, "signer"));
    assertEquals("no attestation verified: b2 is not signed", e.getMessage());
    assertSame(last, e.getCause());
  }

  @Test
  void inProcessWithoutBundlesVerifiesNothing() {
    GitHubSource.AttestationCheck check =
        AttestationChecks.inProcess(
            (sha256, bundle, identity, issuer) -> {
              throw new AssertionError("no bundle to verify");
            });
    Exception e =
        assertThrows(
            Exception.class,
            () -> check.check(tempDir, SHA, Collections.emptyList(), TARGET, "signer"));
    assertEquals("no attestation verified", e.getMessage());
    assertNull(e.getCause());
  }

  /** A stand-in for {@code gh} that records its arguments and the bundle file it was given. */
  private Path fakeGh(int exitCode) throws Exception {
    Path gh;
    String script;
    if (WINDOWS) {
      gh = tempDir.resolve("gh.cmd");
      script =
          "@echo off\r\n"
              + "echo %*> \""
              + tempDir.resolve("args.txt")
              + "\"\r\n"
              + "copy /y \"%~7\" \""
              + tempDir.resolve("bundles.jsonl")
              + "\" > nul\r\n"
              + "echo fake gh output\r\n"
              + "exit /b "
              + exitCode
              + "\r\n";
    } else {
      gh = tempDir.resolve("gh");
      script =
          "#!/bin/sh\n"
              + "echo \"$@\" > '"
              + tempDir.resolve("args.txt")
              + "'\n"
              + "cp \"$7\" '"
              + tempDir.resolve("bundles.jsonl")
              + "'\n"
              + "echo fake gh output\n"
              + "exit "
              + exitCode
              + "\n";
    }
    Files.write(gh, script.getBytes(StandardCharsets.UTF_8));
    assumeTrue(gh.toFile().setExecutable(true), "cannot make " + gh + " executable");
    return gh;
  }

  private String recordedArgs() throws Exception {
    return new String(Files.readAllBytes(tempDir.resolve("args.txt")), StandardCharsets.UTF_8)
        .trim();
  }

  @Test
  void ghCliGetsTheSelectedBundlesOnePerLine() throws Exception {
    Path gh = fakeGh(0);
    Path zip = Files.write(tempDir.resolve("ext.zip"), new byte[] {1, 2, 3});
    GitHubSource.AttestationCheck check = AttestationChecks.ghCli(gh.toString());
    assertEquals("gh attestation verify", check.name());
    check.check(zip, SHA, Arrays.asList("{\"a\":1}", "{\"b\":\r\n2}"), TARGET, "acme-signer");

    String args = recordedArgs();
    assertTrue(args.startsWith("attestation verify " + zip + " --repo acme/ext --bundle "), args);
    assertTrue(
        args.endsWith(
            " --cert-identity-regex acme-signer --cert-oidc-issuer "
                + GitHubSource.ISSUER
                + " --predicate-type "
                + GitHubSource.SLSA_PROVENANCE),
        args);
    // line breaks inside a bundle would split it in two; the JSON lines file must not have them
    assertEquals(
        "{\"a\":1}\n{\"b\":2}\n",
        new String(Files.readAllBytes(tempDir.resolve("bundles.jsonl")), StandardCharsets.UTF_8));
    String bundleFile = args.split(" ")[6];
    assertFalse(Files.exists(tempDir.resolve(bundleFile)), "left behind: " + bundleFile);
  }

  @Test
  void ghCliFailureCarriesItsOutput() throws Exception {
    Path gh = fakeGh(3);
    Path zip = Files.write(tempDir.resolve("ext.zip"), new byte[] {1, 2, 3});
    Exception e =
        assertThrows(
            Exception.class,
            () ->
                AttestationChecks.ghCli(gh.toString())
                    .check(zip, SHA, Collections.singletonList("{}"), TARGET, "acme-signer"));
    assertEquals("gh attestation verify failed:\nfake gh output", e.getMessage());
    String bundleFile = recordedArgs().split(" ")[6];
    assertFalse(Files.exists(tempDir.resolve(bundleFile)), "left behind: " + bundleFile);
  }

  @Test
  void findOnPathMissesUnknownTools() {
    assertNull(AttestationChecks.findOnPath("btracex-no-such-tool-" + System.nanoTime()));
  }

  @Test
  void findOnPathFindsAShell() {
    String name = WINDOWS ? "cmd" : "sh";
    String found = AttestationChecks.findOnPath(name);
    assumeTrue(found != null, name + " is not on PATH");
    File f = new File(found);
    assertTrue(f.isAbsolute(), found);
    assertTrue(f.isFile() && f.canExecute(), found);
    assertTrue(f.getName().equals(name) || f.getName().equalsIgnoreCase(name + ".exe"), found);
  }

  @Test
  void availableOffersGhOnlyWhenTheVerifierIsNotInstalled() throws Exception {
    String saved = System.getProperty("user.home");
    try {
      System.setProperty("user.home", tempDir.toString());
      List<GitHubSource.AttestationCheck> checks = AttestationChecks.available();
      List<String> names = new ArrayList<>();
      for (GitHubSource.AttestationCheck c : checks) {
        names.add(c.name());
      }
      assertEquals(
          AttestationChecks.findOnPath("gh") != null
              ? Collections.singletonList("gh attestation verify")
              : Collections.emptyList(),
          names);
    } finally {
      System.setProperty("user.home", saved);
    }
  }

  @Test
  void brokenVerifierInstallIsAWarning() throws Exception {
    assumeTrue(VerifierBundle.javaMajor() >= 11, "the verifier is not loaded on Java 8");
    String saved = System.getProperty("user.home");
    PrintStream savedErr = System.err;
    ByteArrayOutputStream err = new ByteArrayOutputStream();
    try {
      System.setProperty("user.home", tempDir.toString());
      // marked as installed, but its lib directory is gone
      VerifierBundle pinned = VerifierBundle.pinned();
      Files.createDirectories(pinned.installDir());
      Files.write(
          pinned.installDir().resolve(".btrace-verify.sha256"),
          pinned.sha256.getBytes(StandardCharsets.UTF_8));
      assertTrue(pinned.installed());
      System.setErr(new PrintStream(err, true));
      List<GitHubSource.AttestationCheck> checks = AttestationChecks.available();
      for (GitHubSource.AttestationCheck c : checks) {
        assertEquals("gh attestation verify", c.name());
      }
      String warning = new String(err.toByteArray(), StandardCharsets.UTF_8);
      assertTrue(warning.startsWith("Warning: "), warning);
      assertTrue(warning.contains("lib"), warning);
    } finally {
      System.setErr(savedErr);
      System.setProperty("user.home", saved);
    }
  }
}
