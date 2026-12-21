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

import java.io.ByteArrayOutputStream;
import java.io.File;
import java.io.IOException;
import java.io.InputStream;
import java.nio.charset.StandardCharsets;
import java.nio.file.Files;
import java.nio.file.Path;
import java.util.ArrayList;
import java.util.List;
import java.util.concurrent.TimeUnit;

/** The two ways {@code btracex} checks a GitHub artifact attestation. */
final class AttestationChecks {
  private AttestationChecks() {}

  /** The checks usable here, in order of preference; empty when neither can run. */
  static List<GitHubSource.AttestationCheck> available() {
    List<GitHubSource.AttestationCheck> checks = new ArrayList<>();
    try {
      VerifierBundle.Loaded v = VerifierBundle.pinned().load();
      if (v != null) {
        checks.add(inProcess(v));
      }
    } catch (IOException e) { // swallow: a broken verifier install falls back to the gh CLI
      System.err.println("Warning: " + e.getMessage());
    }
    String gh = findOnPath("gh");
    if (gh != null) {
      checks.add(ghCli(gh));
    }
    return checks;
  }

  /** What to tell the user when {@link #available()} is empty. */
  static String howToEnable() {
    return VerifierBundle.javaMajor() >= 11
        ? "Run 'btracex verifier install', or install the GitHub CLI (gh)"
        : "Install the GitHub CLI (gh), or run btracex on Java 11+ after 'btracex verifier"
            + " install'";
  }

  /** sigstore-java, through the installed btrace-verify bundle. */
  static GitHubSource.AttestationCheck inProcess(VerifierBundle.Check verifier) {
    return new GitHubSource.AttestationCheck() {
      @Override
      public String name() {
        return "Sigstore (btrace-verify)";
      }

      @Override
      public void check(
          Path zip, String sha256, List<String> bundles, GitHubSource.Target t, String identity)
          throws Exception {
        Exception last = null;
        for (String bundle : bundles) {
          try {
            verifier.verify(hex(sha256), bundle, identity, GitHubSource.ISSUER);
            return;
          } catch (Exception e) {
            last = e;
          }
        }
        throw new Exception(
            "no attestation verified" + (last != null ? ": " + last.getMessage() : ""), last);
      }
    };
  }

  /** {@code gh attestation verify}, given the bundles btracex selected. */
  static GitHubSource.AttestationCheck ghCli(String gh) {
    return new GitHubSource.AttestationCheck() {
      @Override
      public String name() {
        return "gh attestation verify";
      }

      @Override
      public void check(
          Path zip, String sha256, List<String> bundles, GitHubSource.Target t, String identity)
          throws Exception {
        Path jsonl = Files.createTempFile("btracex-attestations-", ".jsonl");
        try {
          StringBuilder sb = new StringBuilder();
          for (String b : bundles) {
            sb.append(b.replace("\r", "").replace("\n", "")).append('\n');
          }
          Files.write(jsonl, sb.toString().getBytes(StandardCharsets.UTF_8));
          List<String> cmd = new ArrayList<>();
          cmd.add(gh);
          cmd.add("attestation");
          cmd.add("verify");
          cmd.add(zip.toString());
          cmd.add("--repo");
          cmd.add(t.repository());
          cmd.add("--bundle");
          cmd.add(jsonl.toString());
          cmd.add("--cert-identity-regex");
          cmd.add(identity);
          cmd.add("--cert-oidc-issuer");
          cmd.add(GitHubSource.ISSUER);
          cmd.add("--predicate-type");
          cmd.add(GitHubSource.SLSA_PROVENANCE);
          Process p = new ProcessBuilder(cmd).redirectErrorStream(true).start();
          p.getOutputStream().close();
          String output = readAll(p.getInputStream());
          if (!p.waitFor(5, TimeUnit.MINUTES)) {
            p.destroyForcibly();
            throw new Exception("gh attestation verify did not finish");
          }
          if (p.exitValue() != 0) {
            throw new Exception("gh attestation verify failed:\n" + output.trim());
          }
        } finally {
          Files.deleteIfExists(jsonl);
        }
      }
    };
  }

  private static String readAll(InputStream in) throws IOException {
    ByteArrayOutputStream bos = new ByteArrayOutputStream();
    byte[] buf = new byte[8192];
    int n;
    while ((n = in.read(buf)) > 0) {
      if (bos.size() < (1 << 20)) {
        bos.write(buf, 0, n);
      }
    }
    return new String(bos.toByteArray(), StandardCharsets.UTF_8);
  }

  static String findOnPath(String name) {
    String path = System.getenv("PATH");
    if (path == null) {
      return null;
    }
    boolean windows = File.separatorChar == '\\';
    for (String dir : path.split(File.pathSeparator)) {
      if (dir.isEmpty()) {
        continue;
      }
      for (String ext : windows ? new String[] {".exe", ".cmd", ".bat"} : new String[] {""}) {
        File f = new File(dir, name + ext);
        if (f.isFile() && f.canExecute()) {
          return f.getAbsolutePath();
        }
      }
    }
    return null;
  }

  static byte[] hex(String s) {
    byte[] b = new byte[s.length() / 2];
    for (int i = 0; i < b.length; i++) {
      b[i] = (byte) Integer.parseInt(s.substring(2 * i, 2 * i + 2), 16);
    }
    return b;
  }
}
