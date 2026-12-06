#!/usr/bin/env python3
"""Summarize per-module JaCoCo XML reports as a Markdown table.

Usage: coverage_summary.py ROOT

Finds every build/reports/jacoco/coverageReport/coverageReport.xml below ROOT (written by
`./gradlew -Pcoverage test coverageReport`, see gradle/coverage.gradle) and prints line and branch
coverage per module plus a total. Exits 1 when no report is found, so the coverage workflow fails
instead of publishing an empty summary.
"""

import os
import sys
import xml.etree.ElementTree as ET

REPORT = os.path.join("build", "reports", "jacoco", "coverageReport", "coverageReport.xml")


def counters(path):
    """{type: (missed, covered)} from the report's top-level counters."""
    # JaCoCo reports name a DOCTYPE; the parser does not fetch external entities.
    root = ET.parse(path).getroot()
    return {
        c.get("type"): (int(c.get("missed")), int(c.get("covered")))
        for c in root.findall("counter")
    }


def pct(missed, covered):
    total = missed + covered
    return "n/a" if total == 0 else "%.1f%%" % (100.0 * covered / total)


def find_reports(root):
    found = []
    for dirpath, dirnames, _ in os.walk(root):
        dirnames[:] = [d for d in dirnames if not d.startswith(".") and d != "node_modules"]
        if dirpath.endswith(os.path.join("build", "reports", "jacoco", "coverageReport")):
            report = os.path.join(dirpath, "coverageReport.xml")
            if os.path.isfile(report):
                module = os.path.relpath(dirpath[: -len(os.path.dirname(REPORT)) - 1], root)
                found.append((module, report))
    return sorted(found)


def main(argv):
    if len(argv) != 2:
        print(__doc__.strip(), file=sys.stderr)
        return 2
    root = argv[1]
    reports = find_reports(root)
    if not reports:
        print("coverage: no %s found below %s" % (REPORT, root), file=sys.stderr)
        return 1
    totals = {"LINE": [0, 0], "BRANCH": [0, 0]}
    rows = []
    for module, path in reports:
        c = counters(path)
        line = c.get("LINE", (0, 0))
        branch = c.get("BRANCH", (0, 0))
        for kind, (missed, covered) in (("LINE", line), ("BRANCH", branch)):
            totals[kind][0] += missed
            totals[kind][1] += covered
        rows.append((module, pct(*line), line[1], line[0] + line[1], pct(*branch)))
    print("| Module | Line coverage | Lines covered / total | Branch coverage |")
    print("|---|---:|---:|---:|")
    for module, lpct, lcov, ltot, bpct in rows:
        print("| `%s` | %s | %d / %d | %s |" % (module, lpct, lcov, ltot, bpct))
    lm, lc = totals["LINE"]
    bm, bc = totals["BRANCH"]
    print("| **Total** | **%s** | **%d / %d** | **%s** |" % (pct(lm, lc), lc, lm + lc, pct(bm, bc)))
    return 0


if __name__ == "__main__":
    sys.exit(main(sys.argv))
