# Releasing BTrace

## Automated Release Process

BTrace uses an automated release process via GitHub Actions. The release is triggered using the `scripts/release.sh` script.

### Prerequisites

1. **GitHub CLI**: Install and authenticate with `gh auth login`
2. **Clean working directory**: Commit or stash any local changes
3. **Correct branch**: Be on `main` for major/minor releases, or `release/X.Y._` for patch releases

### Release Types

| Type | When to Use | Example |
|------|-------------|---------|
| **major** | Breaking changes, major new features | 2.3.0-SNAPSHOT → 3.0.0 |
| **minor** | New features, non-breaking changes | 2.3.0-SNAPSHOT → 2.3.0 |
| **patch** | Bug fixes on release branch | 2.3.1-SNAPSHOT → 2.3.1 |
| **rc** | Release candidate before a release | 3.0.0-SNAPSHOT → 3.0.0-RC1 (nothing is bumped) |

The type is a version *operation* on the snapshot currently in the root `build.gradle`, not a
description of the release. `major` always bumps the major number, so when `main` has already
been pre-bumped to the target major snapshot (as it is for 3.0.0: `version = '3.0.0-SNAPSHOT'`),
release it with `minor` (`3.0.0-SNAPSHOT → 3.0.0`, next snapshot on `main` `3.1.0-SNAPSHOT`, branch
`release/3.0._`). Running `major` in that state would release `4.0.0`. Always confirm the
`RELEASE SUMMARY` printed by `DRY_RUN=true ./scripts/release.sh <type>` before triggering.

### Running a Release

```bash
# Minor release from main (most common)
./scripts/release.sh minor

# Major release from main
./scripts/release.sh major

# Patch release from a release branch
./scripts/release.sh patch release/2.3._

# Release candidate of the current version from main (3.0.0-RC1, then RC2, ...)
./scripts/release.sh rc

# Dry run (see what would happen without triggering)
DRY_RUN=true ./scripts/release.sh minor
```

### Release Candidates

`./scripts/release.sh rc [source-ref]` publishes `X.Y.Z-RCn` for the version in the source
reference's `build.gradle`, numbered after the existing `vX.Y.Z-RCn` tags (override with
`RC_NUMBER=n`). It runs the same validation, build, test, integration, Maven Central, distribution
and release-smoke stages as a release, so `io.btrace:btrace:X.Y.Z-RCn` and every bundled
extension's `io.btrace:<id>:X.Y.Z-RCn` can be installed and tested before `X.Y.Z` exists. The
deb and rpm packages are versioned `X.Y.Z~RCn`, which both package managers sort before `X.Y.Z`.
GitHub rewrites `~` in asset names, so the release uploads them as `btrace_X.Y.Z-RCn-1_all.deb`
and `btrace-X.Y.Z-RCn-1.noarch.rpm`; the version inside the packages stays `X.Y.Z~RCn`. (3.0.0-RC1
predates this and was published as `btrace_3.0.0.RC1-1_all.deb` and `btrace-3.0.0.RC1-1.noarch.rpm`.)

A candidate stays out of every channel that tracks the latest release:

| Channel | Release | Release candidate |
|---------|---------|-------------------|
| Maven Central | `X.Y.Z` | `X.Y.Z-RCn` |
| GitHub | release, marked latest | pre-release, never latest |
| Container images | `<version>` and `latest` tags | `<version>` tags only |
| Gradle Plugin Portal | published | not published |
| JBang catalog, SDKMAN | updated | unchanged |
| Release branch, version bumps, milestone | created, bumped, closed | none |
| Announcements discussion | created | none |
| Documentation on `main`, `btraceio/agent-plugins`, project site | follow the release | follow the candidate |

The last row is not a "latest release" channel: a candidate is a published release, and the
documentation, the agent plugins and the site name the newest published build (see
[After the release is published](#after-the-release-is-published)).

The version commit is tagged `vX.Y.Z-RCn` on a detached commit; no branch is created or pushed.
Maven Central artifacts are permanent, so a broken candidate is superseded by the next one
(`RC2`), not deleted. When a candidate is good, release `X.Y.Z` from the same commit with the
usual `minor` or `patch` type.

The GitHub release body is `.github/release-notes/v<version>.md` from the tagged commit, followed
by the generated pull-request list. The list starts at the tag `scripts/release-previous-tag.py`
names: the previous candidate for `X.Y.Z-RC2` and later, and otherwise the previous final release
(3.0.0 lists everything since 2.2.6). The workflow runs the script from its own commit, so a
release cut from an older commit still uses it. Left to GitHub, the list for 3.0.0-RC2 started at
`v2.2.2`. The file name carries the full version, so a candidate needs
its own `.github/release-notes/vX.Y.Z-RCn.md` (start from the previous candidate's file, or from
`vX.Y.Z.md` with the links, download names, coordinates and image tags changed to the candidate);
without it the pre-release has only the generated list.

A pull request labelled `no-release-notes` is left out of the generated list: `.github/release.yml`
excludes that label, and GitHub reads the file when it generates the list.

The workflow pushes no tag until the release-smoke job has passed: the release commit travels
between jobs as the run's `release-commit` artifact (a git bundle), and `finalize-tag` pushes only
the final `vX.Y.Z` tag, which carries the commit with it. (Earlier runs pushed an internal
`vX.Y.Z_RC` tag and tried to delete it at the end; the repository's tag rules refuse deletion, so
`v3.0.0-RC1_RC` was left behind and can be removed by a maintainer the rules allow.)

### What Happens During Release

The release workflow performs these steps:

1. **Validation**: Verifies inputs, checks tag doesn't exist, fails before the build if a [secret the release needs](#secrets) is not set, and (unless it is a dry run) fails unless the workflow was dispatched from `main` or a `release/X.Y._` branch: the release assets are attested for the dispatch branch, and `btracex` accepts BTrace's attestations only from those. `scripts/release.sh` dispatches on `main`
2. **Build & Test**: Runs full build and unit tests, then `scripts/rehearse-btracex-install.sh`: the built `btracex` installs its verifier bundle and an extension from an existing release, with the attestation checked in process. The same check on the released files comes only after Maven Central, which cannot be corrected
3. **Integration Tests**: Tests on JDK 8, 11, 17, 21, 25, 27, and the configured OpenJDK EA build
4. **Prepare Release**: Creates/updates release branch, updates version, creates tag
5. **Stage to Maven Central**: Uploads artifacts to a staging repository on the Central Portal's OSSRH Staging API and closes it, which hands it to the Portal as a deployment awaiting your release (without the close, nothing appears under Deployments)
6. **⏸️ MANUAL CHECKPOINT**: You must release artifacts via Central Portal
7. **Wait for Maven Central**: Polls until artifacts are available (30 min timeout)
7b. **Gradle Plugin Portal and JBang catalog**: Publishes `io.btrace.extension` and `io.btrace.fat-agent` and updates `btraceio/jbang-catalog` (both skipped for release candidates)
8. **Build Distributions**: Creates tar.gz, zip, deb, rpm packages
9. **Release Smoke**: Exercises acquisition, first-trace, prepared, migration, extension, protocol,
   archive, container, version, and license paths against the release candidate
10. **Attest Release Assets**: Signs one SLSA build provenance attestation over every file the release attaches except `btrace-<version>.jar`, a copy of the Maven Central artifact that is signed there, in a job of its own that runs only GitHub's actions, since any step of a job allowed to sign could sign as this workflow
10a. **GitHub Release**: Creates release with artifacts and changelog, then installs one of its extensions with the released `btracex` from `gh:btraceio/btrace@<tag>`, checked once with the `gh` CLI and once with the verifier bundle `btracex verifier install` fetches from the release
10b. **Container images**: Builds the Debian, Alpine, and distroless variants for `linux/amd64` and `linux/arm64` from the candidate distribution and pushes them to `ghcr.io/btraceio/btrace` (tags `<version>`, `latest`, `-alpine`, `-distroless`) using the workflow's `GITHUB_TOKEN`; no registry account or secret is needed
11. **SDKMan Update**: Announces new version to SDKMan (not for release candidates; see above)
12. **JBang**: Verifies both the Maven coordinate and catalog alias
13. **Version Bumps**: Pushes the next patch snapshot to the release branch, and opens a pull request moving `main` to the next snapshot (`main` accepts changes only through pull requests)
14. **Milestones**: Creates/closes milestone, associates merged PRs
15. **Follow-up**: Opens the documentation pull request against `main` and the pin pull request against `btraceio/agent-plugins`, rebuilds the project site on `gh-pages`, and (not for release candidates) creates the Announcements discussion; see [After the release is published](#after-the-release-is-published)

The final tag and GitHub release depend on the release-smoke job. Failures upload the individual
target, client, compiler, migration, and doctor logs so packaging and readiness failures can be
diagnosed without rerunning the release. The gate reads artifact availability only; it never uses
download counts or network analytics.
Every release must also complete the [BTrace 3.0 Release Gate Checklist](ReleaseChecklist.md). The
workflow records exact commands, full logs, and filtered Markdown summaries for the focused module,
plugin, formatting, clean masked-JAR, distribution, and target-JDK matrix gates.

### Manual Release Step

After step 5, the workflow pauses and waits for you to manually release the Maven artifacts:

1. Go to [Central Portal Deployments](https://central.sonatype.com/publishing/deployments)
2. Find the staged repository for BTrace
3. **Review** the artifacts to ensure everything looks correct
4. Click **Publish** to release to Maven Central
5. The workflow will detect the release and continue automatically

If you don't want to proceed:
- Simply let the workflow timeout (30 minutes), or
- Cancel the workflow run
- Drop the staging repository via Central Portal

This checkpoint allows you to verify the release before it becomes irreversible.

### Branch Strategy

BTrace uses trunk-based development with `main` as the trunk:

- **main**: The trunk (called `develop` before 3.0.0) - all development and releases start here; `master` was retired and kept as `archive/master-2.x`
- **release/X.Y._**: Long-lived branches for patch releases, for example `release/3.0._` (created automatically during major/minor releases)
- **Tags**: `vX.Y.Z` format (e.g., `v2.3.0`) - the latest release is always identifiable via tags

### Manual Verification (Optional)

For critical releases, you can trigger a dry run first:

```bash
DRY_RUN=true ./scripts/release.sh minor
```

Or use the GitHub Actions UI to trigger with `dry_run: true`. A dry run publishes nothing and skips
the release smoke, but it rehearses the `btracex` install, and it fails if a [secret the release needs](#secrets) is not set.

To run the live portion locally after building from a clean checkout:

```bash
./gradlew clean :btrace-dist:btraceJar :btrace-dist:fatAgentJar :btrace-dist:explodeExtensions
./gradlew :btrace-dist:releaseSmoke
```

The smoke task requires JDK 18+ (its telemetry legs record DNS lookups through
`java.net.spi.InetAddressResolverProvider`), Bash, Python 3, and a local JVM that permits Attach
API access.

## After the release is published

Four jobs run once the GitHub release exists. None of them gates the release: a failure shows in
the run summary and is repaired by re-running the job or by doing its step by hand, and every one
of them can be re-run without doing its work twice.

| Job | Runs for | What it does | Token |
|-----|----------|--------------|-------|
| `update-docs-version` | releases and candidates | Runs `check_doc_versions.py --fix <version> --if-newer` on `main` and opens a pull request `docs: document <version> as the current release` from `release-automation/docs-v<version>` | `RELEASE_AUTOMATION_PAT`, else `GITHUB_TOKEN` |
| `update-agent-plugins` | releases and candidates | Rewrites every `//DEPS io.btrace:btrace:<old>` line in `btraceio/agent-plugins` and opens a pull request from `release-automation/btrace-<version>`; plugin versions are not touched | `RELEASE_AUTOMATION_PAT`; skipped with a notice without it |
| `update-site` | releases and candidates | On `gh-pages`: `node tools/set-release.mjs <version>`, `npm ci`, `npm run build`, then commits `site/release.json` and the generated files | `RELEASE_AUTOMATION_PAT`, else `GITHUB_TOKEN` |
| `announce-discussion` | releases only | Creates a discussion in the Announcements category from the release notes, linked from the release | `GITHUB_TOKEN` (`discussions: write`) |

`update-docs-version` and `update-site` also wait for the container images, because the
documentation and the site print image tags.

### Documented version

`main`'s documentation names the newest published build, candidates included, so every release
and candidate proposes the rewrite. `--if-newer` compares the release with the `BTRACE_VERSION`
that `README.md` declares (`3.0.0-RC1` < `3.0.0-RC2` < `3.0.0` < `3.0.1-RC1`) and rewrites nothing
unless the release is newer: a patch release moves the documentation forward (`3.0.0` to `3.0.1`),
and a patch release of an older line (`3.0.2` while `main` documents `3.1.0`) leaves it alone.
The release branch's own documentation is not rewritten.

The rewrite is a pull request, not a push: the "Merging" ruleset on `main` accepts changes
only through pull requests with the `build`, `tests-passed` and `pr-metadata` checks, and
`github-actions[bot]` is not a bypass actor. Merge the pull request once its checks pass.

The same applies to the snapshot bump: `update-develop` (major and minor releases) opens
`build: bump develop to <next_snapshot> after v<version>` from `release-automation/develop-v<version>`
instead of pushing to `main`. Merge it before starting work that depends on the new version.
`update-release-branch` still pushes, as `prepare-release` does when it creates the branch, but
with `RELEASE_AUTOMATION_PAT` rather than `GITHUB_TOKEN`.

Two rulesets cover `release/*`. "Release Branches" forbids deletion and force-pushes. "Release
Branch Writes" lets only repository admins create or update the branches. That is what protects
the attestations of patch releases: `btracex` accepts BTrace's attestations from `release.yml` run
on `main` or on a `release/X.Y._` branch, and the attestation is signed by whatever `release.yml`
that branch holds, so anyone who could push to a release branch, or create one, could change the
workflow there and sign with it, without a pull request. GitHub does not accept GitHub Actions as
a bypass actor in a repository ruleset, so the two pushes use `RELEASE_AUTOMATION_PAT`, and **the
token's owner must be a repository admin**: otherwise a release fails at "Push release branch",
before anything is published, and a patch release's version bump fails in `update-release-branch`.

`--fix` rewrites the pinned references the check knows (image tags, Maven coordinates, download
URLs, archive names, `btracex install gh:btraceio/btrace@v<version>` targets, `BTRACE_VERSION=`). It does not rewrite prose: after a candidate becomes the
release, remove the "3.0 is in release candidate" note and similar wording in `README.md` in the
same pull request.

#### The `ga-only` marker

A line with `doc-version: <reason>` is exempt from the check and from `--fix`. One form is
understood by `--fix`:

```markdown
`maven('io.btrace:btrace-metrics:X.Y.Z:extension@zip')` <!-- doc-version: ga-only the Gradle plugins publish with a final release -->
```

`doc-version: ga-only` marks a reference to something only a final release publishes (today: the
Gradle plugin workflows), which therefore names `X.Y.Z` while the rest of the documentation names
`X.Y.Z-RCn`. For a candidate `--fix` leaves the line alone. For a final release it rewrites the
line to that release and removes the marker, so the line is checked like any other from then on.
The marker must be an HTML comment or a trailing `//` or `#` comment; `--fix` fails on any other
spelling instead of leaving half a comment behind. A line that only talks about the marker, with
no pinned reference on it (like the example above, which says `X.Y.Z`), is left alone.

Because the marker is removed at the final release, it has to be put back before the next
candidate: when `X.Y+1.0-RC1` is published, `--fix` would otherwise move the Gradle-plugin lines
to a candidate the Plugin Portal does not have. Re-add `doc-version: ga-only` to those lines
before running `./scripts/release.sh rc` for a new version.

### agent-plugins

The pull request changes only the `//DEPS io.btrace:btrace:` lines of the JBang-launched MCP
servers (other `io.btrace:` pins, such as `jfr-mcp`, have their own releases). It never pushes to
`main` and never changes a plugin or marketplace version; add a `CHANGELOG.md` entry in the pull
request if the change should be listed.

### Project site

`update-site` commits to `gh-pages` directly. The branch has no rules, and the commit is the
site build's output for one changed input, `site/release.json`; `docs/Website.md` on `gh-pages`
describes what the page derives from it. `tools/set-release.mjs` does not write a version that is
not newer than the one the site shows.

GitHub Pages [does not build](https://docs.github.com/en/pages/getting-started-with-github-pages/configuring-a-publishing-source-for-your-github-pages-site)
for a commit pushed with `GITHUB_TOKEN` when it publishes from a branch, which is how this site
is published. With `RELEASE_AUTOMATION_PAT` set the push publishes the site; without it the
commit lands, the job warns, and the site changes with the next push a person makes.

### Announcement

The job asks GitHub to create the release's linked discussion (`discussion_category_name` on the
release, through the REST API), so the post's body is the release notes and the release page shows
its comments. It needs GitHub Discussions enabled with an **Announcements** category. Neither the
REST API nor the GraphQL API has an operation that pins a discussion: pin it by hand.

### What stays manual

- The blog post and the launch posts (Mastodon, Reddit, Hacker News and the like).
- The "changes since RC" section of `.github/release-notes/vX.Y.Z.md`, written before the release
  is triggered.
- Pinning the announcement discussion.
- Merging the two pull requests, and the prose around the version in `README.md`.
- Re-adding `doc-version: ga-only` markers before the first candidate of the next release.

### Secrets

The `validate` job stops a release when a secret it will need is not set, before anything is
built or published. A dry run checks the same secrets for the same release type: it reports any
that are missing and keeps going, so that the build and tests still run, and the summary job then
fails the run. A green dry run therefore means the real run will not stop on a missing secret.

| Secret | Needed for | Checked for |
|--------|------------|-------------|
| `SONATYPE_USERNAME`, `SONATYPE_PASSWORD`, `GPG_SIGNING_KEY`, `GPG_SIGNING_PWD` | Maven Central | releases and candidates |
| `GRADLE_PUBLISH_KEY`, `GRADLE_PUBLISH_SECRET` | Gradle Plugin Portal | releases |
| `JBANG_CATALOG_PAT` | push to `btraceio/jbang-catalog` | releases |
| `SDKMAN_KEY`, `SDKMAN_TOKEN` | SDKMAN announcement | releases |
| `RELEASE_AUTOMATION_PAT` | the follow-up jobs above | releases; a candidate only warns |

`RELEASE_AUTOMATION_PAT` is a fine-grained personal access token owned by a maintainer, with
resource owner `btraceio` and:

| Repository | Permissions | Why |
|------------|-------------|-----|
| `btraceio/agent-plugins` | Contents: read and write; Pull requests: read and write | push the `release-automation/*` branch and open the pull request; `GITHUB_TOKEN` has no access to another repository |
| `btraceio/btrace` | Contents: read and write; Pull requests: read and write | push the release branch and its version bump (only admins may, see above), push to `gh-pages` so that Pages builds, and open the documentation pull request so that its checks run (a pull request opened with `GITHUB_TOKEN` starts no workflow) |

`GITHUB_TOKEN` can push to `gh-pages` (no rule covers the branch), so the `btraceio/btrace` grant
is not about access: it is what makes the push publish and the pull request testable.

## Maven Central

Artifacts are staged to Maven Central via the [Central Portal](https://central.sonatype.com/).
The workflow does **not** auto-release - you must manually publish from the Central Portal after reviewing the staged artifacts.

### Staged Release Process

1. Workflow uploads signed artifacts to a staging repository
2. You review artifacts at [Central Portal Deployments](https://central.sonatype.com/publishing/deployments)
3. Click "Publish" to release, or "Drop" to discard
4. Once published, artifacts sync to Maven Central within ~10 minutes

### Maven Coordinates

```xml
<dependency>
    <groupId>io.btrace</groupId>
    <artifactId>btrace</artifactId>
    <version>VERSION</version>
</dependency>
```

Available artifacts:
- `io.btrace:btrace` — the single masked JAR (agent + client + boot merged; see [Masked JAR Architecture](architecture/MaskedJarArchitecture.md)), with the default extensions embedded so that Maven and jbang users get the same capability a distribution install has
- `io.btrace:<extension-id>` — one artifact per release extension (for example `io.btrace:btrace-metrics`)

Maven Central rejects a release component without a `-sources.jar` and a `-javadoc.jar`; snapshots are
not checked. `./gradlew :btrace-dist:verifyBtracePublication verifyReleaseExtensionPublications` (both
part of `check`, and prerequisites of the Sonatype upload) publish to a scratch repository and fail when
one is missing.

The release workflow publishes the `:btrace-dist` publications and the release extensions in one invocation (`./gradlew :btrace-dist:publishAllPublicationsToSonatypeRepository publishReleaseExtensionsToSonatype`); the legacy `btrace-agent`/`btrace-client`/`btrace-boot` artifacts are no longer published.

### Credentials

The workflow uses these GitHub secrets:
- `SONATYPE_USERNAME`: Central Portal user token username
- `SONATYPE_PASSWORD`: Central Portal user token password
- `GPG_SIGNING_KEY`: GPG private key for artifact signing
- `GPG_SIGNING_PWD`: GPG key passphrase

Generate Central Portal tokens at: https://central.sonatype.com/account

## Container images

Images are published to the GitHub Container Registry by the `publish-container-images` job, not
to Docker Hub (the `btrace` Docker Hub namespace belongs to an unrelated account). The job
authenticates with the workflow's `GITHUB_TOKEN` (`packages: write`), so nothing has to be
configured for a release. One-time setup after the first successful push: open the `btrace`
package under https://github.com/orgs/btraceio/packages, change its visibility to **public**, and
confirm it is linked to this repository (the `org.opencontainers.image.source` label links it
automatically). Until the package is public, `docker pull ghcr.io/btraceio/btrace:<version>`
requires a GitHub login.

## SDKMan

After the GitHub release is created, the workflow announces the new version to SDKMan.
BTrace will be available via:

```bash
sdk install btrace
```

The workflow always runs `sdkMajorRelease` (announce and set as default, `.github/workflows/release.yml` "Announce to SDKMan" step); `sdkMinorRelease` is only for manual use.

## JBang

Once Maven Central has the artifact and the catalog is updated, users can run:

```bash
jbang catalog add --name btraceio https://raw.githubusercontent.com/btraceio/jbang-catalog/main/jbang-catalog.json
jbang btrace@btraceio <PID> script.java
```

Release checklist for JBang:
- The release workflow updates `btraceio/jbang-catalog` automatically when `JBANG_CATALOG_PAT` is configured:
  `btrace.java` (the `btrace` alias) moves to the release; on a major or minor release
  `btrace-latest.java` (the `btrace-latest` alias) moves to the next snapshot on main, with the
  `//REPOS` line that lists Maven Central and the Central snapshot repository (a `//REPOS` line
  replaces JBang's default repository). A patch release leaves `btrace-latest` alone, and a release
  candidate leaves the catalog unchanged.
- The release-smoke gate executes both `jbang io.btrace:btrace:<version> --version` and the
  `btrace@btraceio` catalog alias before the final release tag is created.
- If the workflow cannot push, update `btrace.java` in `btraceio/jbang-catalog` to the new major/minor version.

## Rollback Procedure

### Before Maven Central release (reversible)

If the workflow is waiting for Maven Central and you want to abort:

1. **Cancel the workflow** in GitHub Actions
2. **Drop the staging repository** via [Central Portal](https://central.sonatype.com/publishing/deployments)
3. **No tag to delete**: no tag is pushed before the release-smoke job passes, so nothing blocks the next run. For a release candidate the release commit exists only in the run's `release-commit` artifact; a major, minor or patch release has also pushed it to `release/X.Y._`.
4. **Reset release branch** if needed:
   ```bash
   git checkout release/X.Y._
   git reset --hard <previous-commit>
   git push --force origin release/X.Y._
   ```

### After Maven Central release (irreversible)

Once artifacts are released to Maven Central, they cannot be deleted. You can only:
- Release a new patch version with fixes
- Document the issue in release notes

Similarly, SDKMan announcements cannot be retracted.

## Troubleshooting

### Workflow fails during tests
- Check test reports in workflow artifacts
- Fix issues and re-run the release script

### Wait for Maven Central times out
- The workflow waits 30 minutes for you to release via Central Portal
- If you missed it, publish the staged deployment in the
  [Central Portal](https://central.sonatype.com/publishing/deployments) and finish the release
  with **Re-run failed jobs** on the same run, or with a new run as described in
  [Resuming a stopped release](#resuming-a-stopped-release)

### Resuming a stopped release

A major, minor or patch release that stopped after Prepare Release has pushed `release/X.Y._` with
its `Release vX.Y.Z` commit, so a new run cannot release it from scratch: Prepare Release would
find the version already set and have nothing to commit, and the ruleset forbids deleting the
branch. Two ways finish it:

1. **Re-run failed jobs** on the stopped run, while its `release-commit` and
   `release-distributions` artifacts exist (14 days). Runs before the Cleanup job kept
   `release-commit` deleted it, so this works only for runs made with the current workflow.
2. **A new run with `resume`**, with the stopped run's inputs:

   ```bash
   gh workflow run release.yml -f release_type=minor -f release_version=3.0.0 \
     -f commit_sha=<the stopped run's commit_sha> -f release_branch=release/3.0._ \
     -f next_snapshot=3.1.0-SNAPSHOT -f resume=true
   ```

   It builds and tests the source commit again, then Prepare Release takes the tip of the release
   branch as the release commit instead of committing one. It refuses to unless the branch tip
   contains `commit_sha` and differs from it only by the version line set to the release version:
   a branch that has moved on is not the stopped release. Stage to Maven Central is skipped when
   Maven Central already serves the version, and staged as usual otherwise. Everything after it
   runs as in a normal release; the pull requests it opens are not opened twice.

`resume` is refused for a release candidate, which pushes no branch: run the candidate again.

### Maven Central staging fails
- Verify credentials are valid (regenerate tokens if needed)
- Check signing key hasn't expired
- Review Sonatype status: https://status.sonatype.com/

### Plugin Portal publication waits for approval
- The first publication of a plugin ID goes through
  [manual review](https://plugins.gradle.org/docs/publish-plugin#approval), and a domain-based ID
  such as `io.btrace.extension` may need a DNS TXT record proving ownership of the domain.
- Until it is approved, "Verify Plugin Portal availability" in `publish-gradle-plugins` fails, so
  `release-smoke`, `finalize-tag`, `create-github-release` and the jobs after them do not run, while
  Maven Central already has the release.
- Once the plugins resolve, use **Re-run failed jobs** on the same workflow run. The re-run does not
  publish the plugins again (portal versions are fixed): it finds both IDs at the release version on
  the portal and goes straight to the availability check. This works while the run's
  `release-commit` and `release-distributions` artifacts exist (14 days); after that, finish the
  release with a new run with `resume` (see [Resuming a stopped release](#resuming-a-stopped-release)).
- To finish the release without waiting for the approval, start a new run with `resume` and
  `skip_plugin_portal` (add `-f skip_plugin_portal=true` to the command in
  [Resuming a stopped release](#resuming-a-stopped-release)). Publish Gradle Plugins then
  neither publishes nor verifies the plugins, and the rest of the release runs. The portal keeps
  the uploaded version until it is approved; check
  `https://plugins.gradle.org/plugin/<id>/<version>` for both IDs afterwards. The
  `update-docs-version` pull request rewrites the `doc-version: ga-only` Gradle-plugin lines to
  the release, so hold it until the plugins resolve. **Re-run failed jobs** cannot set the
  input: a re-run uses the workflow and inputs of the original run.

### SDKMan update fails
- Verify SDKMan API credentials
- SDKMan updates can be retried manually via Gradle:
  ```bash
  # For minor/patch releases
  ./gradlew :btrace-dist:sdkMinorRelease

  # For major releases
  ./gradlew :btrace-dist:sdkMajorRelease
  ```
