#!/usr/bin/env python3
"""Summarize JaCoCo XML reports as a Markdown table.

Usage: coverage_summary.py ROOT
       coverage_summary.py --packages REPORT_XML

The first form finds every build/reports/jacoco/coverageReport/coverageReport.xml below ROOT
(unit tests, written by `./gradlew -Pcoverage test coverageReport`, see gradle/coverage.gradle) and
prints line and branch coverage per module plus a total.

The second form reads one report that spans modules (integration tests, written by
`:integration-tests:integrationCoverageReport`) and prints a row per package group: the first
three package segments, such as io.btrace.agent.

Either form exits 1 when it finds no report, so the coverage workflow fails instead of publishing an
empty summary.
"""

import os
import sys
import xml.etree.ElementTree as ET

REPORT = os.path.join("build", "reports", "jacoco", "coverageReport", "coverageReport.xml")
KINDS = ("LINE", "BRANCH")


def counters(element):
    """{type: (missed, covered)} from an element's direct counters."""
    return {
        c.get("type"): (int(c.get("missed")), int(c.get("covered")))
        for c in element.findall("counter")
    }


def pct(missed, covered):
    total = missed + covered
    return "n/a" if total == 0 else "%.1f%%" % (100.0 * covered / total)


def find_reports(root):
    suffix = os.path.dirname(REPORT)
    found = []
    for dirpath, dirnames, _ in os.walk(root):
        dirnames[:] = [d for d in dirnames if not d.startswith(".") and d != "node_modules"]
        if dirpath.endswith(os.sep + suffix):
            report = os.path.join(dirpath, "coverageReport.xml")
            if os.path.isfile(report):
                module = os.path.relpath(dirpath[: -len(suffix) - 1], root)
                found.append((module, counters(ET.parse(report).getroot())))
    return sorted(found)


def package_groups(path):
    """[(group, counters)] with the package counters of one report summed per group."""
    # JaCoCo reports name a DOCTYPE; the parser does not fetch external entities.
    groups = {}
    for package in ET.parse(path).getroot().findall("package"):
        group = ".".join(package.get("name").split("/")[:3])
        sums = groups.setdefault(group, {kind: (0, 0) for kind in KINDS})
        for kind, (missed, covered) in counters(package).items():
            if kind in sums:
                m, c = sums[kind]
                sums[kind] = (m + missed, c + covered)
    return sorted(groups.items())


def table(heading, rows):
    """Markdown table of [(name, counters)] with a total row."""
    totals = {kind: [0, 0] for kind in KINDS}
    lines = [
        "| %s | Line coverage | Lines covered / total | Branch coverage |" % heading,
        "|---|---:|---:|---:|",
    ]
    for name, c in rows:
        line = c.get("LINE", (0, 0))
        branch = c.get("BRANCH", (0, 0))
        for kind, (missed, covered) in (("LINE", line), ("BRANCH", branch)):
            totals[kind][0] += missed
            totals[kind][1] += covered
        lines.append(
            "| `%s` | %s | %d / %d | %s |"
            % (name, pct(*line), line[1], line[0] + line[1], pct(*branch))
        )
    lm, lc = totals["LINE"]
    bm, bc = totals["BRANCH"]
    lines.append(
        "| **Total** | **%s** | **%d / %d** | **%s** |" % (pct(lm, lc), lc, lm + lc, pct(bm, bc))
    )
    return "\n".join(lines)


def main(argv):
    if len(argv) == 3 and argv[1] == "--packages":
        if not os.path.isfile(argv[2]):
            print("coverage: no report at %s" % argv[2], file=sys.stderr)
            return 1
        print(table("Package", package_groups(argv[2])))
        return 0
    if len(argv) != 2 or argv[1].startswith("-"):
        print(__doc__.strip(), file=sys.stderr)
        return 2
    reports = find_reports(argv[1])
    if not reports:
        print("coverage: no %s found below %s" % (REPORT, argv[1]), file=sys.stderr)
        return 1
    print(table("Module", reports))
    return 0


if __name__ == "__main__":
    sys.exit(main(sys.argv))
