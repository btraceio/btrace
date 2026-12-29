# Installing Extensions

`btracex install` adds an extension to the extensions directory the agent scans:
`$BTRACE_HOME/extensions`, or `~/.btrace/extensions` when `BTRACE_HOME` is not set. The extensions
BTrace builds are already in the distribution's `extensions/` directory; install is for a newer
version, an extension from another project, or one you built yourself.

Before it writes anything, `btracex install` checks where the zip came from and that it is intact,
shows the extension's license and, for some licenses, asks you to accept it. A failed install
leaves an installed version as it was.

## Sources

```bash
# A GitHub release, checked against its build provenance attestation
btracex install gh:btraceio/btrace@v3.1.0-RC2/btrace-statsd
btracex install gh:example-org/my-extension@v1.2.0

# A Maven repository, checked against the .sha256 (or .sha1) published next to the zip
btracex install io.btrace:btrace-statsd:3.1.0-RC2
btracex install com.example:my-extension:1.2.0 --repo https://maven.example.com/releases

# A local zip or a plain https URL: nothing can be checked, so you must say so
btracex install ./build/distributions/my-extension-1.2.0-extension.zip --trust-unverified
```

| Target | Checked | Without the check |
|--------|---------|-------------------|
| `gh:<owner>/<repo>@<tag>[/<asset or id>]` | The zip matches the SHA-256 GitHub publishes for the asset (or the release's `SHA256SUMS`), and the repository has a GitHub artifact attestation (SLSA build provenance) for it, signed by one of the repository's workflows | Refused, unless `--trust-unverified` |
| `groupId:artifactId:version` | The zip matches the `.sha256` or `.sha1` the repository publishes | Refused when no checksum is published, unless `--trust-unverified` |
| A local `.zip` or an `https://` URL | Nothing | Always needs `--trust-unverified` |
| An `http://` URL | | Always refused |

For a `gh:` target, the part after the tag picks the asset: an asset name ending in `.zip`, or an
extension id, which picks `<id>-<version>-extension.zip`. Without it, the release must have exactly
one `*-extension.zip`. BTrace's own releases attach one zip per extension, so name the one you want:
`gh:btraceio/btrace@v3.1.0-RC2/btrace-jmx`.

The extension id always comes from the zip's manifest. If you name one (an id in a `gh:` target, the
artifactId of a coordinate, or `--id`), the manifest must declare the same id; with `--id` and a
target that names one too, both must match.

`btracex install` reads the zip the way the agent will, so that both see the same extension: the
zip holds exactly one `*-api.jar` and one `*-impl.jar`, at its top level, with the suffix in lower
case (no other entry may end in either suffix, in any case); the api jar's manifest declares both
`BTrace-Extension-Id` and `BTrace-Extension-Version`; and a `BTrace-Extension-Impl` attribute, when
present, names the zip's `*-impl.jar`. A zip that breaks any of these is refused. The agent, too,
skips an extension directory that holds more than one `*-api.jar` or `*-impl.jar`.

Coordinate parts may use only letters, digits and `.` `_` `-` `+`, start with a letter or digit, and
contain no `..`.

`--dry-run` prints what would be downloaded and checked, and installs nothing.

## GitHub attestations

GitHub records who built a release asset in an *artifact attestation*: a statement that the
asset's SHA-256 was produced by a workflow run in that repository, signed with a short-lived
certificate GitHub Actions obtains from Sigstore and logged in Sigstore's public transparency log.
`btracex` requires the signer to be:

- for `btraceio/btrace`, its release workflow (`.github/workflows/release.yml`) run from `main` or a
  `release/X.Y._` branch;
- for any other repository, a workflow of that same repository, run from a branch or a tag.

So an attested zip was built by the repository's own CI, not uploaded by hand. It does not tell you
whether that repository's code is any good; that is your decision when you choose to install it.

### Verifying attestations

`btracex` checks the signature in one of two ways, in this order:

1. **In process**, with the separately installed verifier bundle. It needs Java 11 or later, and
   about 23 MB of Sigstore libraries, which is why it is not part of the distribution:

   ```bash
   btracex verifier install    # downloads btrace-verify-<version>.zip from this version's release
   btracex verifier status
   ```

   `btracex` carries the SHA-256 of the bundle built with it and installs only a download with that
   exact hash, into `~/.btrace/verify/<version>/`. On a machine without internet access, download
   the zip elsewhere and run `btracex verifier install --from btrace-verify-<version>.zip`.
2. **With the GitHub CLI**, `gh attestation verify`, when `gh` is on the `PATH`. This also works on
   Java 8.

With neither, `btracex install gh:...` stops and tells you how to enable one. Passing
`--trust-unverified` instead installs the zip with only its SHA-256 checked against what the
release publishes, or with nothing checked when it publishes none, and records which. The zip must
still declare the extension id the target names.

`btracex` refuses a download larger than 256 MiB and an extension zip that unpacks to more than
1 GiB.

### Rate limits and tokens

The GitHub API allows 60 unauthenticated requests an hour; one install uses three or four. Set
`GITHUB_TOKEN` (or `GH_TOKEN`) to use your own limit. The token is sent to `api.github.com` only,
never to download hosts.

### Where an extension came from

Once an extension is installed from a GitHub repository, `btracex install` replaces it only with a
zip from the same repository. Extension ids starting with `btrace-` are BTrace's: they install only
from `gh:btraceio/btrace` or an `io.btrace` Maven coordinate from Maven Central (another `--repo` can
publish under any group), so a zip from elsewhere cannot replace an extension BTrace ships. To
install from another source anyway, pass `--replace-source`. An id that differs only in case from an
installed one (`BTrace-metrics` next to `btrace-metrics`) is always refused: on Windows and macOS it
would replace that extension's directory.

## Licenses

Every extension declares an SPDX license expression in its manifest. `btracex install` prints it.

- `Apache-2.0`, `MIT`, `BSD-2-Clause` and `BSD-3-Clause` (alone, or combined with `AND` and `OR`)
  are shown and installed without a question.
- Any other license, including the GPL with the Classpath Exception that some BTrace extensions use,
  prints the full license texts the extension ships and asks you to accept them. Without a console
  (a script, CI, an agent), pass the exact expression instead:

  ```bash
  btracex install gh:btraceio/btrace@v3.1.0-RC2/btrace-jvmstat \
      --accept-license 'GPL-2.0-only WITH Classpath-exception-2.0'
  ```

An extension that declares no license, or a license outside the list without its texts, is
refused.

## What is recorded

Each installed extension directory holds a `.btracex-source` file: where the zip came from, its
SHA-256, what was checked, the license and how it was accepted. `btracex inspect <id>` and
`btracex list` show it:

```
Extension: btrace-statsd
Version  : <version>
License  : Apache-2.0
Privileged: true
Required : [NETWORK]
Services : io.btrace.statsd.Statsd
Source   : gh:btraceio/btrace@v<version>/btrace-statsd-<version>-extension.zip
Checked  : GitHub attestation, Sigstore (btrace-verify), signer ^https://github\.com/btraceio/btrace/\.github/workflows/release\.yml@refs/heads/(main|release/[0-9]+\.[0-9]+\._)$
Accepted : shown
```

Installing an extension does not let it run privileged code. Linking its implementation is still
decided by the [permission policy](PermissionPolicy.md): `btracex policy set --allowExtensions <id>`.

## Publishing extensions that install this way

See [Publishing on GitHub releases](BTraceExtensionDevelopmentGuide.md#publishing-on-github-releases)
in the Extension Development Guide.
