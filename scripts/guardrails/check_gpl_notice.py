#!/usr/bin/env python3
"""Keep the GPLv2 + Classpath Exception file list, the files and NOTICE in step (gate G15).

Most of BTrace is under the Apache License 2.0. Files carried over from the original Sun
Microsystems code base, and some test scripts, keep their GPLv2 + Classpath Exception header.
`gradle/gpl-cpe-files.txt` lists them; Spotless keeps those files out of its license-header step,
and NOTICE names them. The check fails when

  header    a listed file is missing, or its first 3000 bytes do not say "GNU General Public
            License" and "Classpath";
  notice    NOTICE does not name exactly the listed files (each as an indented line of its own);
  unlisted  a tracked file whose first 3000 bytes say "GNU General Public License" is not listed.
            The license texts themselves (BTrace's and the bundled libraries'), NOTICE, the
            distribution's COPYRIGHT, internal/, the extension publishing script (which names the
            GPL as a license choice) and this check with its tests are not scanned. Neither is a GPL module: a directory below the root
            that ships its own LICENSE saying "GNU General Public License" (the btrace-jvmstat and
            btrace-jmx extensions). Such a module is GPL as a whole and carries its own NOTICE.

An empty or unreadable list, or a NOTICE that names no file, is an error, not a pass.

Usage:
  check_gpl_notice.py [ROOT]
"""

import subprocess
import sys

LIST = "gradle/gpl-cpe-files.txt"
NOTICE = "NOTICE"
GPL = "GNU General Public License"
HEAD_BYTES = 3000
NOT_SCANNED = {
    LIST,
    NOTICE,
    "LICENSE-GPLv2-CPE.txt",
    "btrace-dist/src/main/resources/COPYRIGHT",
    # the bundled libraries' licenses, among them the LGPL and GPL version 3 texts for Lanterna
    "btrace-dist/src/main/resources/LICENSE-3RD-PARTY.txt",
    "gradle/extension-publishing.gradle",
}
NOT_SCANNED_PREFIXES = ("internal/", "scripts/guardrails/")


def head(root, path):
    with open(f"{root}/{path}", "rb") as f:
        return f.read(HEAD_BYTES).decode("utf-8", "replace")


def main(argv):
    root = argv[1] if len(argv) > 1 else "."
    errors = []
    try:
        with open(f"{root}/{LIST}", encoding="utf-8") as f:
            listed = [l.strip() for l in f if l.strip() and not l.lstrip().startswith("#")]
    except OSError as e:
        print(f"gpl-notice: cannot read {LIST}: {e}")
        return 1
    if not listed:
        print(f"gpl-notice: {LIST} lists no file")
        return 1
    listed_set = set(listed)
    if len(listed_set) != len(listed):
        errors.append(f"{LIST} lists a file twice")

    for path in listed:
        try:
            text = head(root, path)
        except OSError:
            errors.append(f"header: {path} is listed but missing")
            continue
        if GPL not in text or "Classpath" not in text:
            errors.append(f"header: {path} is listed but has no GPLv2 + Classpath Exception header")

    try:
        with open(f"{root}/{NOTICE}", encoding="utf-8") as f:
            named = {l.strip() for l in f if l.startswith("  ") and l.strip()}
    except OSError as e:
        print(f"gpl-notice: cannot read {NOTICE}: {e}")
        return 1
    if not named:
        print(f"gpl-notice: {NOTICE} names no file")
        return 1
    for path in sorted(listed_set - named):
        errors.append(f"notice: {path} is listed but NOTICE does not name it")
    for path in sorted(named - listed_set):
        errors.append(f"notice: NOTICE names {path}, which is not listed")

    tracked = subprocess.run(
        ["git", "-C", root, "ls-files", "-z"], capture_output=True, check=False
    )
    if tracked.returncode != 0:
        print(f"gpl-notice: git ls-files failed: {tracked.stderr.decode(errors='replace').strip()}")
        return 1
    paths = [p for p in tracked.stdout.decode("utf-8").split("\0") if p]
    gpl_modules = []
    for path in paths:
        if path.endswith("/LICENSE"):
            try:
                if GPL in head(root, path):
                    gpl_modules.append(path[: -len("LICENSE")])
            except OSError:
                # An unreadable LICENSE file is treated as not GPL: its module is left
                # out of gpl_modules rather than failing the whole check.
                pass
    gpl_modules = tuple(gpl_modules)
    for path in paths:
        if path in listed_set or path in NOT_SCANNED:
            continue
        if path.startswith(NOT_SCANNED_PREFIXES):
            continue
        if gpl_modules and path.startswith(gpl_modules):
            continue
        try:
            text = head(root, path)
        except OSError:
            continue  # deleted in the work tree
        if GPL in text:
            errors.append(f"unlisted: {path} has a GPL header but is not in {LIST}")

    for e in errors:
        print(f"gpl-notice: {e}")
    if errors:
        return 1
    print(f"gpl-notice: OK ({len(listed)} files)")
    return 0


if __name__ == "__main__":
    sys.exit(main(sys.argv))
