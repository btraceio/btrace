#!/usr/bin/env python3
"""Reject shipped probes, docs and generators that still use the deprecated BTraceUtils class.

BTraceUtils is deprecated since 3.1.0: probes use the core DSL (io.btrace.BTrace) and the
extension services that replaced the rest. Old compiled probes keep working because the agent
rewrites their calls at load time, but nothing BTrace ships should teach the old API. This check
covers what users copy from:

- the samples (btrace-dist/src/main/resources/samples),
- user documentation (README.md and docs/, Markdown and Java),
- the demos (demos/, Markdown and Java),
- the release smoke probes (scripts/release-smoke) and the qe probes (btrace-qe/src/main),
- the oneliner generator (btrace-compiler/.../compiler/oneliner), whose output is a probe.

A line fails when it imports BTraceUtils (any of its historic packages: com.sun.btrace,
org.openjdk.btrace.core, io.btrace.core) or names a member of it (`BTraceUtils.x`). Plain mentions
of the class name in prose pass. Files under a `legacy/` directory are skipped: they show an old
probe being upgraded. A line that must quote the old API on purpose (a migration guide) carries
`btraceutils: <reason>`. In Markdown, a line carrying the marker that comes right before a fenced
block (only blank lines between) exempts the whole block, so quoted tool output can stay verbatim:
`<!-- btraceutils: quoted output of the migration script -->`.

Usage: check_btraceutils_use.py [REPO_ROOT]
"""

import os
import re
import subprocess
import sys

# (path prefix, file suffixes)
SCOPES = (
    ("btrace-dist/src/main/resources/samples/", (".java",)),
    ("docs/", (".md", ".java")),
    ("demos/", (".md", ".java")),
    ("scripts/release-smoke/", (".java",)),
    ("btrace-qe/src/main/", (".java",)),
    ("btrace-compiler/src/main/java/io/btrace/compiler/oneliner/", (".java",)),
)
TOP_LEVEL_FILES = ("README.md",)
SKIPPED_DIR = "/legacy/"
ALLOW_MARKER = "btraceutils:"

IMPORT_RE = re.compile(
    r"\bimport\s+(?:static\s+)?"
    r"(?:com\s*\.\s*sun\s*\.\s*btrace|org\s*\.\s*openjdk\s*\.\s*btrace\s*\.\s*core"
    r"|io\s*\.\s*btrace\s*\.\s*core)\s*\.\s*BTraceUtils\b"
)
MEMBER_RE = re.compile(r"\bBTraceUtils\s*\.\s*[A-Za-z_$]")


def tracked_files(root):
    out = subprocess.run(
        ["git", "-C", root, "ls-files", "-z"], check=True, capture_output=True
    ).stdout
    return [p for p in out.decode("utf-8").split("\0") if p]


def in_scope(rel):
    if SKIPPED_DIR in "/" + rel:
        return False
    if rel in TOP_LEVEL_FILES:
        return True
    for prefix, suffixes in SCOPES:
        if rel.startswith(prefix) and rel.endswith(suffixes):
            return True
    return False


FENCE_RE = re.compile(r"^\s*(```|~~~)")


def violations(text):
    found = []
    pending_block = False  # a marker line was seen; the next fenced block is exempt
    in_block = None  # fence string of the block being read
    exempt_block = False
    for lineno, line in enumerate(text.splitlines(), 1):
        fence = FENCE_RE.match(line)
        if in_block is not None:
            if fence and fence.group(1) == in_block:
                in_block = None
                exempt_block = False
                continue
            if exempt_block:
                continue
        elif fence:
            in_block = fence.group(1)
            exempt_block = pending_block
            pending_block = False
            continue
        if ALLOW_MARKER in line:
            if in_block is None:
                pending_block = True
            continue
        if in_block is None and line.strip():
            pending_block = False
        if IMPORT_RE.search(line):
            found.append((lineno, "imports BTraceUtils"))
        elif MEMBER_RE.search(line):
            found.append((lineno, "uses a BTraceUtils member"))
    return found


def main(argv):
    root = argv[1] if len(argv) > 1 else "."
    files = [rel for rel in tracked_files(root) if in_scope(rel)]
    if not files:
        print("btraceutils-use: ERROR: no file in scope; the scope paths are out of date")
        return 2
    errors = []
    for rel in files:
        path = os.path.join(root, rel)
        if not os.path.exists(path):
            continue  # deleted in the working tree, not yet staged
        try:
            with open(path, encoding="utf-8") as f:
                text = f.read()
        except (OSError, UnicodeDecodeError) as e:
            errors.append("%s: unreadable: %s" % (rel, e))
            continue
        for lineno, what in violations(text):
            errors.append("%s:%d: %s" % (rel, lineno, what))
    if errors:
        print("btraceutils-use: FAILED")
        for e in errors:
            print("  " + e)
        print(
            "BTraceUtils is deprecated: use the core DSL (import static io.btrace.BTrace.*) and"
            " the extension services. A line that quotes the old API on purpose carries"
            " `btraceutils: <reason>`."
        )
        return 1
    print("btraceutils-use: OK (%d files)" % len(files))
    return 0


if __name__ == "__main__":
    sys.exit(main(sys.argv))
