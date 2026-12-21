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

import dev.sigstore.KeylessVerifier;
import dev.sigstore.VerificationOptions;
import dev.sigstore.bundle.Bundle;
import dev.sigstore.strings.StringMatcher;
import java.io.StringReader;

/**
 * Verifies a GitHub artifact attestation in process, for {@code btracex install}.
 *
 * <p>{@code btracex} runs on Java 8 and loads this class reflectively, from the separately
 * installed verifier bundle, only on Java 11 or later. It calls {@link #verify} with the SHA-256 of
 * the downloaded zip and one Sigstore bundle from GitHub's attestation API. The bundle must be
 * signed by a Fulcio certificate whose subject alternative name matches {@code identityRegex} and
 * whose OIDC issuer is {@code issuer}, logged in Rekor, and its in-toto statement must name the
 * digest as a subject. Sigstore's trusted roots are taken from its public-good TUF repository.
 */
public final class SigstoreVerifier {
  private SigstoreVerifier() {}

  /**
   * Verifies {@code bundleJson} for the artifact with digest {@code sha256}.
   *
   * @param sha256 the artifact's SHA-256
   * @param bundleJson a Sigstore bundle (v0.1 to v0.3)
   * @param identityRegex the regular expression the signing certificate's SAN must match in full
   * @param issuer the OIDC issuer the certificate must name
   * @throws Exception when the bundle does not verify, with the reason in its message
   */
  public static void verify(byte[] sha256, String bundleJson, String identityRegex, String issuer)
      throws Exception {
    Bundle bundle = Bundle.from(new StringReader(bundleJson));
    VerificationOptions options =
        VerificationOptions.builder()
            .addCertificateMatchers(
                VerificationOptions.CertificateMatcher.fulcio()
                    .subjectAlternativeName(StringMatcher.regex(identityRegex))
                    .issuer(StringMatcher.string(issuer))
                    .build())
            .build();
    KeylessVerifier.builder().sigstorePublicDefaults().build().verify(sha256, bundle, options);
  }
}
