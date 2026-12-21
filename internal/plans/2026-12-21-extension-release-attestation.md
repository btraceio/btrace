# Plan: extensions from attested GitHub release artifacts

Status: approved 2026-12-21 with the decisions below; being implemented on btraceutils-split.
Written 2026-12-21.

## Goal

`btracex install` can take an extension from a GitHub Release instead of Maven Central, and installs
it only after checking that the zip is the one a named repository's release workflow built and
attested. Maven Central stays supported. Building from source is not the default path.

The same install step shows the extension's license and, for licenses outside an allowlist, asks the
user to accept it (the licensing question raised alongside this one).

## What the code does today (checked on branch btraceutils-split, a7c6f832)

- `btrace-client/src/main/java/io/btrace/extcli/Installer.java` takes a URL, a local `.zip` or a
  `group:artifact:version`. For coordinates it tries `<repo>/<group path>/<artifact>/<version>/
  <artifact>-<version>-extension.zip`, then `...-<version>.zip`, against `--repo` values, default
  `https://repo1.maven.org/maven2`.
- It verifies nothing about what it downloads: no checksum, no signature, `http://` URLs are
  accepted, and a failed candidate is swallowed silently before the next one is tried.
- The only content check is that the zip holds some `*-api.jar` and some `*-impl.jar`. Everything in
  the zip is then copied into `$BTRACE_HOME/extensions/<id>` (or `~/.btrace/extensions/<id>`) over
  whatever was there. Whether a zip entry name with `..` can escape that directory through
  `root.relativize` on the zip file system is not yet checked; it must be before anything here ships.
- The id comes from the file name (`<id>-<version>-extension.zip`), not from the extension's
  manifest. The release check in `build.gradle` exists only to keep these two in step.
- The extension Gradle plugin already records an SPDX expression in every jar manifest as
  `BTrace-Extension-License` (default `Apache-2.0`; btrace-jmx and btrace-jvmstat set
  `GPL-2.0-only WITH Classpath-exception-2.0`) and copies `LICENSE*`/`NOTICE*` from the project
  into the archives. `btracex` never reads them.
- `.github/workflows/release.yml` (`create-github-release`) attaches the distribution bundles,
  `.deb`, `.rpm` and `btrace-<version>.jar` to the release. The individual
  `*-extension.zip` files are not attached; they reach users inside the distribution's
  `extensions/` directory or from Maven Central. No step attests anything.

I have not verified the Maven Central deploy limits that motivate this; the plan does not depend on
them, since Central stays as one source.

## Design

### Where artifacts come from

1. Bundled extensions: unchanged, they ship in the distribution.
2. GitHub Release: new target form `gh:<owner>/<repo>@<tag>[/<asset>]`. Without `<asset>`, the
   release must have exactly one `*-extension.zip`, or the command lists them and stops.
3. Maven Central and other `--repo` values: unchanged in form, hardened (checksums, https only).
4. Local zip and plain URL: still allowed, but install refuses them without `--trust-unverified`,
   because nothing can be checked. The message names the flag and what it skips.

### What is checked, in order

1. Download over https only.
2. SHA-256 of the zip against the value published with it: for GitHub, the release asset's
   `digest` field from the REST API (GitHub reports `sha256:` digests on release assets; confirm on a
   real release before relying on it), else a `SHA256SUMS` asset; for Maven, the `.sha256`/`.sha1`
   sidecar.
3. Provenance attestation: the zip's SHA-256 has a GitHub artifact attestation (Sigstore bundle,
   SLSA build provenance) whose signer is a GitHub Actions workflow in `<owner>/<repo>`, built from
   the ref `refs/tags/<tag>`. For BTrace's own extensions the expected signer workflow is pinned to
   `btraceio/btrace/.github/workflows/release.yml`.
4. Contents: the id, version and license are read from the jar manifests
   (`BTrace-Extension-*`), not from the file name; a mismatch with the requested id refuses the
   install. Every zip entry must resolve inside the target directory.
5. Install into a temporary directory, then move it into place, so a failed install leaves the old
   version intact.

How the client checks step 3 is the one open technical choice:

- A. Run `gh attestation verify <zip> --repo <owner>/<repo> --signer-workflow ...` when `gh` is on
  the PATH. No new dependency; but most users of a JVM tracing tool will not have `gh`.
- B. Verify the Sigstore bundle in process with sigstore-java. No external tool; adds a sizeable
  dependency tree to the client (not the agent, which never sees it). Its minimum Java version and
  size need checking against the client's Java 8 baseline.
- C. Do both: in-process when the library can load, `gh` otherwise, and refuse when neither can run
  unless the user passes `--trust-unverified`.

Recommendation: C, with B as the main path if sigstore-java fits the client's baseline; decide after
step 0 below measures it.

### Trust on first use

The first install of an id from `gh:<owner>/<repo>` records the pair, with the verified signer
identity, in `<extensions root>/<id>/.btracex-source`. A later install or upgrade of the same id from
a different repository or signer is refused unless `--replace-source` is given. BTrace's own ids
(`btrace-*` from the distribution) are pinned to `btraceio/btrace` from the start.

### License acceptance

- Read `BTrace-Extension-License` and the bundled `META-INF/LICENSE*`/`NOTICE*` after the checks
  above, before anything is moved into place.
- Show the SPDX expression always. For expressions made only of identifiers on an allowlist (start
  with OSI-approved licenses, as a list kept in the client, not a summary of their terms), show it
  and continue. For anything else, show the full license text and ask y/N; non-interactive runs need
  `--accept-license '<exact SPDX expression>'`.
- An extension with no `BTrace-Extension-License` attribute, or with license texts missing for a
  non-Apache expression, is refused; the release check in `build.gradle` already enforces this for
  BTrace's own extensions and the plugin can enforce it for others.
- Record the accepted expression and the time in `.btracex-source`; `btracex list` and
  `btracex inspect` show the license. No license is paraphrased or summarised by BTrace.

### Building from source

Optional, later: `--from-source` clones the tag, checks it is the commit the attestation names, and
runs the extension's Gradle build. Documented as needing a JDK and network access to Gradle's own
repositories, and as running the repository's build scripts with the user's permissions. Not part of
the first delivery.

## Work, in commits

0. Spike (no commit): measure sigstore-java (version, minimum Java, transitive size) and confirm on a
   throwaway repository that release assets carry a `digest` and that
   `actions/attest-build-provenance` attestations verify with both `gh` and the library.
1. `fix(btracex)`: harden the existing installer: https only, Maven checksum sidecars, no silent
   fallback between candidates without saying why, zip-entry containment, install via a temporary
   directory, id from the manifest. Tests for each refusal.
2. `feat(release)`: attach each bundled `*-extension.zip` and a `SHA256SUMS` to the GitHub release,
   and attest them with `actions/attest-build-provenance` (job permissions `id-token: write`,
   `attestations: write`). Extend "Verify GitHub release assets" to list them and run
   `gh attestation verify` on one.
3. `feat(btracex)`: `gh:` targets via the GitHub REST API (unauthenticated, `GITHUB_TOKEN` honoured
   for rate limits), digest check, attestation check (the option chosen in step 0), trust-on-first-use
   record. Tests against recorded API responses and a fixture bundle.
4. `feat(btracex)`: license display and acceptance, `--accept-license`, `list`/`inspect` show the
   license.
5. `feat(gradle-plugin)`: a reusable workflow, or a documented snippet, that third-party extension
   repositories use to build, attest and release their zip; the plugin fails the build when
   `license` is not an SPDX expression or a non-Apache license has no text.
6. `docs`: BTraceExtensionDevelopmentGuide (publishing to GitHub Releases), Troubleshooting (each
   refusal message and its fix), QuickReference (`btracex install gh:...`).

Steps 1 and 2 are independent and useful alone. Release-notes entries are listed per step when it
lands, not written now.

## Decisions (2026-12-21)

- Attestation checks: in-process with sigstore-java on Java 11+, the `gh` CLI otherwise, refused
  when neither can run unless `--trust-unverified` (option C). `btracex` itself keeps Java 8.
- The in-process verifier ships as a separate `btrace-verify-<version>.zip` attached to each GitHub
  release, not in the distribution. `btracex verifier install` downloads it once and checks it
  against a SHA-256 built into the distribution, which anchors it in the already-trusted download.
- `--trust-unverified` stays, for local zips and plain https URLs; the refusal message names it.
- Licenses that install after being shown, without a prompt: `Apache-2.0`, `MIT`,
  `BSD-2-Clause`, `BSD-3-Clause`. Any other expression (the GPL+CPE extensions too) shows the
  full license text and asks y/N; non-interactive runs need `--accept-license '<expression>'`.
- BTrace's own extensions are published both to GitHub releases (attested) and to Maven Central.

## Changed while building (2026-12-21)

- Signer identity: `release.yml` runs on `workflow_dispatch`, so its Fulcio certificate names the
  branch it was dispatched from, not the release tag (the cli/cli spike showed the same,
  `@refs/heads/trunk`). Step 3 above therefore does not hold as written. BTrace's own zips must be
  signed by `release.yml` from `main` or `release/X.Y._`; other repositories' zips by any of their
  workflows from a branch or a tag. The attested SHA-256 ties an attestation to the zip; the tag
  only selects the release.
- `gh:<owner>/<repo>@<tag>/<extension-id>` selects `<id>-<version>-extension.zip`, since a BTrace
  release attaches one zip per extension, and requires that id in the manifest.
- Ids starting with `btrace-` without a GitHub source record install only from
  `gh:btraceio/btrace` or an `io.btrace` coordinate unless `--replace-source` is given (the
  "pinned from the start" rule above).
- The investigation skills in btraceio/agent-plugins gained `btrace-extension-install`, which keeps
  installing, license acceptance, `--trust-unverified`, `--replace-source`, the verifier download
  and the policy change as questions for the user.

## Spike results (2026-12-21, step 0)

- A public release asset (cli/cli v2.108.0) carries `digest: sha256:...` in the REST API,
  unauthenticated.
- `GET /repos/{owner}/{repo}/attestations/sha256:<hex>` answers unauthenticated for a public
  repository (60 requests an hour without a token). Bundles are not inline: each entry has a
  `bundle_url` to an `application/x-snappy` blob, raw (block) Snappy of a Sigstore bundle v0.3
  JSON. The client decodes it with a small decoder of its own.
- A release has several attestations per digest (here one `release/v0.2` and three SLSA
  `provenance/v1`); the client takes the SLSA provenance ones.
- sigstore-java 2.4.0 (Java 11) verified the provenance bundle against the asset digest with the
  signer identity `https://github.com/cli/cli/.github/workflows/deployment.yml@refs/heads/trunk`
  and issuer `https://token.actions.githubusercontent.com`, and refused a different signer and a
  changed digest. Its runtime set is 42 jars / 35.4 MB; without `grpc-netty-shaded` and the
  `com.google.oauth-client` group (only needed for signing) it still verifies, at 34 jars /
  23.6 MB. The distribution is 4.4 MB, hence the separate verifier bundle.

## Not claimed

This does not settle any licensing question about the extensions themselves; it only makes sure the
user sees the license an extension declares and that the bytes installed are the ones its release
built.
