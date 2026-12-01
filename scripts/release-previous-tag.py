#!/usr/bin/env python3
"""Print the tag a release's generated pull-request list starts from.

Usage: git tag -l 'v*' | release-previous-tag.py <version>

<version> is X.Y.Z or X.Y.Z-RCn. Tags are read from stdin, one per line; only vX.Y.Z and
vX.Y.Z-RCn count (a leftover such as v3.0.0-RC1_RC is ignored), and <version>'s own tag is
ignored.

- A candidate after the first (X.Y.Z-RCn, n > 1) starts from the newest earlier candidate of
  X.Y.Z, so its list is what changed since the candidate testers already have.
- A first candidate and a final release start from the newest final release older than X.Y.Z,
  so 3.0.0 lists everything since 2.2.6 rather than only what changed since its last candidate.

Without such a tag nothing is printed and the exit status is 1. GitHub's own choice, when the
release workflow left it to GitHub, made 3.0.0-RC2's list start at v2.2.2.
"""

import re
import sys

TAG_RE = re.compile(r"^v(\d+)\.(\d+)\.(\d+)(?:-RC([1-9]\d*))?$")
VERSION_RE = re.compile(r"^(\d+)\.(\d+)\.(\d+)(?:-RC([1-9]\d*))?$")


def parse(match):
    major, minor, patch, rc = match.groups()
    return (int(major), int(minor), int(patch)), (int(rc) if rc else None)


def previous_tag(version, tags):
    m = VERSION_RE.match(version)
    if not m:
        raise ValueError("not X.Y.Z or X.Y.Z-RCn: " + version)
    base, rc = parse(m)
    finals, candidates = [], []
    for tag in tags:
        t = TAG_RE.match(tag.strip())
        if not t:
            continue
        tag_base, tag_rc = parse(t)
        if tag_rc is None:
            if tag_base < base:
                finals.append((tag_base, tag.strip()))
        elif rc is not None and rc > 1 and tag_base == base and tag_rc < rc:
            candidates.append((tag_rc, tag.strip()))
    if candidates:
        return max(candidates)[1]
    if finals:
        return max(finals)[1]
    return None


def main(argv):
    if len(argv) != 2:
        sys.stderr.write(__doc__)
        return 64
    try:
        tag = previous_tag(argv[1], sys.stdin.read().splitlines())
    except ValueError as e:
        sys.stderr.write("release-previous-tag: %s\n" % e)
        return 64
    if tag is None:
        return 1
    print(tag)
    return 0


if __name__ == "__main__":
    sys.exit(main(sys.argv))
