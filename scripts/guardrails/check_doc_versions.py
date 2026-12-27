#!/usr/bin/env python3
"""Reject user documentation that names a stale release, a retired asset name or a floating image.

Install snippets are copied verbatim, so a stale one installs the wrong agent: docs/GettingStarted.md
once downloaded `v2.2.2` while README.md documented 3.0.0, and both used archive names the release
never produced. Three rules, each mirroring something the release workflow publishes:

1. One release version. README.md declares it as `BTRACE_VERSION=<x.y.z>` (or `<x.y.z>-RC<n>` while
   a release candidate is the newest published build); every pinned reference in
   the documents below (image tag, Maven coordinate, release download URL, archive name,
   `btracex install gh:` target) must name
   the same one. Bumping README.md at release time then lists every reference left behind.
2. Archive names. Release archives are `btrace-v<version>-bin.tar.gz`, `btrace-v<version>-bin.zip`
   and `btrace-v<version>-sdkman-bin.zip` (.github/workflows/release.yml, job
   `create-github-release`); `btrace-<version>.tar.gz` and `btrace-bin.tar.gz` do not exist.
3. No floating image in a build or deployment line. `FROM` and `image:` lines must pin
   `ghcr.io/btraceio/btrace:<x.y.z>[-variant]`, not `latest`, and must not use the unqualified
   `btrace:latest`, which is not the published image.

A line that must break a rule on purpose (a migration note quoting an old release) carries
`doc-version: <reason>`.

`--fix VERSION` is what the release workflow runs once VERSION is published: it rewrites the
README.md declaration and every pinned reference to VERSION, then runs the check. It never touches
a `doc-version:` line, with one exception: `doc-version: ga-only <reason>` marks a reference to
something that only a final release publishes (the Gradle plugins), which therefore stays on
x.y.z while the rest of the documentation names x.y.z-RCn. For a release candidate `--fix` leaves
such a line alone; for a final version it rewrites the line and removes the marker, which must be
an HTML comment (`<!-- doc-version: ga-only ... -->`) or a trailing `//` or `#` comment. With
`--if-newer`, nothing is rewritten unless VERSION is newer than the declared one, so a patch
release of an older line cannot move the documentation backwards.

Usage: check_doc_versions.py [REPO_ROOT]
       check_doc_versions.py --fix VERSION [--if-newer] [REPO_ROOT]
"""

import os
import re
import subprocess
import sys

DECLARATION_FILE = "README.md"
# A release candidate (x.y.z-RCn) may be declared while it is the newest published release; a
# snapshot may not, because nothing a reader can install carries that version.
DECLARATION_RE = re.compile(r"^\s*BTRACE_VERSION=(\d+\.\d+\.\d+(?:-RC\d+)?)\s*$", re.M)

# Historical or internal material that quotes old versions on purpose.
EXCLUDED_PREFIXES = ("internal/", ".github/release-notes/", ".agents/", ".claude/", "btrace-qe/")
ALLOW_MARKER = "doc-version:"
# What --fix accepts: a published release, final or candidate. Same shape as the declaration.
RELEASE_RE = re.compile(r"^(\d+)\.(\d+)\.(\d+)(?:-RC(\d+))?$")
GA_ONLY_RE = re.compile(r"doc-version:\s*ga-only\b")
# The two spellings --fix can remove without leaving comment syntax behind.
GA_ONLY_COMMENT_RES = (
    re.compile(r"[ \t]*<!--\s*doc-version:\s*ga-only\b.*?-->"),
    re.compile(r"[ \t]*(?://|#)\s*doc-version:\s*ga-only\b[^\r\n]*"),
)

VERSION = r"(\d+\.\d+\.\d+(?:[-.][A-Za-z0-9]+)*?)"
# (pattern with the version in group 1, what the reference is)
PINNED = (
    (re.compile(r"ghcr\.io/btraceio/btrace:" + VERSION + r"(?:-alpine|-distroless)?(?![\w.-])"),
     "image tag"),
    (re.compile(r"\bio\.btrace:[a-z][a-z0-9-]*:" + VERSION + r"(?![\w.-])"), "Maven coordinate"),
    (re.compile(r"btraceio/btrace/releases/download/v" + VERSION + r"/"), "release download URL"),
    (re.compile(r"\bgh:btraceio/btrace@v" + VERSION + r"(?![\w.-])"), "btracex install target"),
    (re.compile(r"\bbtrace-v" + VERSION + r"-(?:sdkman-)?bin\."), "release archive"),
    (re.compile(r"\bBTRACE_VERSION=" + VERSION + r"(?![\w.-])"), "BTRACE_VERSION"),
)
# btrace-2.2.2.tar.gz, btrace-<version>.tar.gz, btrace-${V}.zip, btrace-bin.tar.gz
RETIRED_ARCHIVE_RE = re.compile(
    r"(?<![\w/.-])btrace-(?:bin|\d[\w.]*|<version>|\$\{?\w+\}?)\.(?:tar\.gz|tgz|zip)\b"
)
DEPLOY_LINE_RE = re.compile(r"^\s*(?:[-#>*\s]*)(?:FROM\s|image:\s)", re.I)
FLOATING_IMAGE_RE = re.compile(
    r"(?:ghcr\.io/btraceio/btrace|(?<![\w/.-])btrace):latest(?:-alpine|-distroless)?(?![\w.-])"
)


def tracked_files(root):
    out = subprocess.run(
        ["git", "-C", root, "ls-files", "-z"], check=True, capture_output=True
    ).stdout
    return [p for p in out.decode("utf-8").split("\0") if p]


def in_scope(path):
    return path.endswith(".md") and not path.startswith(EXCLUDED_PREFIXES)


def check(root):
    declaration = os.path.join(root, DECLARATION_FILE)
    declared = None
    if os.path.isfile(declaration):
        with open(declaration, encoding="utf-8", errors="replace") as f:
            m = DECLARATION_RE.search(f.read())
            declared = m.group(1) if m else None
    if declared is None:
        return ["%s: no `BTRACE_VERSION=<x.y.z>` line declares the documented release"
                % DECLARATION_FILE]

    errors = []
    for path in tracked_files(root):
        if not in_scope(path):
            continue
        with open(os.path.join(root, path), encoding="utf-8", errors="replace") as f:
            for no, line in enumerate(f, 1):
                if ALLOW_MARKER in line:
                    continue
                for pattern, what in PINNED:
                    for m in pattern.finditer(line):
                        if m.group(1) != declared:
                            errors.append(
                                "%s:%d: %s names %s, but %s documents %s"
                                % (path, no, what, m.group(1), DECLARATION_FILE, declared)
                            )
                for m in RETIRED_ARCHIVE_RE.finditer(line):
                    errors.append(
                        "%s:%d: '%s' is not a release archive name; releases publish"
                        " btrace-v<version>-bin.tar.gz and btrace-v<version>-bin.zip"
                        % (path, no, m.group(0))
                    )
                if DEPLOY_LINE_RE.search(line):
                    for m in FLOATING_IMAGE_RE.finditer(line):
                        errors.append(
                            "%s:%d: '%s' is a floating image; pin ghcr.io/btraceio/btrace:%s%s"
                            % (path, no, m.group(0), declared,
                               m.group(0).split(":latest", 1)[1])
                        )
    return errors


def release_order(version):
    """Sort key: 3.0.0-RC1 < 3.0.0-RC2 < 3.0.0 < 3.0.1-RC1."""
    major, minor, patch, rc = RELEASE_RE.match(version).groups()
    return (int(major), int(minor), int(patch), float("inf") if rc is None else int(rc))


def repin(line, version):
    """Returns the line with every pinned reference naming `version`, and what changed."""
    changed = []
    for pattern, what in PINNED:
        def substitute(m, what=what):
            if m.group(1) == version:
                return m.group(0)
            changed.append("%s %s -> %s" % (what, m.group(1), version))
            start, end = m.start(1) - m.start(0), m.end(1) - m.start(0)
            return m.group(0)[:start] + version + m.group(0)[end:]
        line = pattern.sub(substitute, line)
    return line, changed


def fix(root, version, if_newer):
    """Rewrites the documented release to `version`. Returns (messages, errors)."""
    declaration = os.path.join(root, DECLARATION_FILE)
    declared = None
    if os.path.isfile(declaration):
        with open(declaration, encoding="utf-8", errors="replace") as f:
            m = DECLARATION_RE.search(f.read())
            declared = m.group(1) if m else None
    if declared is None:
        return [], ["%s: no `BTRACE_VERSION=<x.y.z>` line declares the documented release"
                    % DECLARATION_FILE]
    if if_newer and release_order(version) <= release_order(declared):
        return ["%s documents %s, and %s is not newer; nothing rewritten"
                % (DECLARATION_FILE, declared, version)], []

    final = "-RC" not in version
    messages, errors = [], []
    for path in tracked_files(root):
        if not in_scope(path):
            continue
        full = os.path.join(root, path)
        # surrogateescape and newline="": bytes this does not rewrite are written back unchanged
        with open(full, encoding="utf-8", errors="surrogateescape", newline="") as f:
            lines = f.readlines()
        dirty = False
        for i, line in enumerate(lines):
            new = line
            if ALLOW_MARKER in line:
                if not (final and GA_ONLY_RE.search(line)):
                    continue
                if not any(pattern.search(line) for pattern, _ in PINNED):
                    continue  # text about the marker (docs/releasing.md), not a marked reference
                for comment in GA_ONLY_COMMENT_RES:
                    new, removed = comment.subn("", line, count=1)
                    if removed:
                        break
                else:
                    errors.append(
                        "%s:%d: cannot remove the `doc-version: ga-only` marker; write it as"
                        " <!-- doc-version: ga-only ... --> or as a trailing // or # comment"
                        % (path, i + 1)
                    )
                    continue
                messages.append("%s:%d: ga-only marker removed" % (path, i + 1))
            new, changed = repin(new, version)
            messages.extend("%s:%d: %s" % (path, i + 1, c) for c in changed)
            if new != line:
                lines[i] = new
                dirty = True
        if dirty:
            with open(full, "w", encoding="utf-8", errors="surrogateescape", newline="") as f:
                f.writelines(lines)
    return messages, errors


def main(argv):
    args = argv[1:]
    if args and args[0] == "--fix":
        if_newer = "--if-newer" in args
        args = [a for a in args[1:] if a != "--if-newer"]
        if not args or len(args) > 2 or not RELEASE_RE.match(args[0]):
            print("doc-versions: --fix takes a published version, x.y.z or x.y.z-RCn;"
                  " usage: check_doc_versions.py --fix VERSION [--if-newer] [REPO_ROOT]")
            return 2
        root = os.path.abspath(args[1] if len(args) > 1 else ".")
        messages, fix_errors = fix(root, args[0], if_newer)
        for m in messages:
            print("doc-versions: fix: " + m)
        errors = fix_errors + check(root)
    else:
        errors = check(os.path.abspath(args[0] if args else "."))
    for e in errors:
        print("doc-versions: " + e)
    if errors:
        print("doc-versions: %d stale or unpinned reference(s)" % len(errors))
        return 1
    print("doc-versions: OK")
    return 0


if __name__ == "__main__":
    sys.exit(main(sys.argv))
