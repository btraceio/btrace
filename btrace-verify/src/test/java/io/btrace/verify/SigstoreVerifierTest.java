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
package io.btrace.verify;

import static org.junit.jupiter.api.Assertions.assertThrows;
import static org.junit.jupiter.api.Assumptions.assumeTrue;

import java.io.InputStream;
import java.net.HttpURLConnection;
import java.net.URL;
import java.nio.charset.StandardCharsets;
import org.junit.jupiter.api.BeforeAll;
import org.junit.jupiter.api.Test;

/**
 * Verifies a real GitHub attestation: the SLSA provenance of the GitHub CLI's {@code
 * gh_2.108.0_linux_amd64.tar.gz} release asset (public data from the cli/cli repository).
 * Sigstore's trusted roots come from its TUF repository, so these tests need the network and are
 * skipped without it.
 */
class SigstoreVerifierTest {
  private static final String DIGEST =
      "09e70fd99387e52be0194131aafbac111d3404970ccc0a936f77654bba5f691e";
  private static final String ISSUER = "https://token.actions.githubusercontent.com";
  private static final String SIGNER =
      "https://github\\.com/cli/cli/\\.github/workflows/deployment\\.yml@refs/heads/trunk";

  private static String bundle;

  @BeforeAll
  static void load() throws Exception {
    try (InputStream in =
        SigstoreVerifierTest.class.getResourceAsStream("gh-2.108.0-linux-amd64.sigstore.json")) {
      bundle = new String(in.readAllBytes(), StandardCharsets.UTF_8);
    }
  }

  private static void assumeSigstoreReachable() {
    try {
      HttpURLConnection c =
          (HttpURLConnection) new URL("https://tuf-repo-cdn.sigstore.dev/").openConnection();
      c.setConnectTimeout(5000);
      c.setReadTimeout(5000);
      c.getResponseCode();
    } catch (Exception e) {
      assumeTrue(false, "Sigstore TUF repository not reachable: " + e);
    }
  }

  private static byte[] hex(String s) {
    byte[] b = new byte[s.length() / 2];
    for (int i = 0; i < b.length; i++) {
      b[i] = (byte) Integer.parseInt(s.substring(2 * i, 2 * i + 2), 16);
    }
    return b;
  }

  @Test
  void verifiesTheReleaseProvenance() throws Exception {
    assumeSigstoreReachable();
    SigstoreVerifier.verify(hex(DIGEST), bundle, SIGNER, ISSUER);
  }

  @Test
  void refusesAnotherSigner() {
    assumeSigstoreReachable();
    assertThrows(
        Exception.class,
        () ->
            SigstoreVerifier.verify(
                hex(DIGEST), bundle, SIGNER.replace("cli/cli", "evil/cli"), ISSUER));
  }

  @Test
  void refusesAnotherArtifact() {
    assumeSigstoreReachable();
    byte[] other = hex(DIGEST);
    other[0] ^= 1;
    assertThrows(Exception.class, () -> SigstoreVerifier.verify(other, bundle, SIGNER, ISSUER));
  }
}
