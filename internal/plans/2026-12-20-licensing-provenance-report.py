"""Turn provenance.json into the Markdown report and a per-file CSV.

Usage: python -I 2026-12-20-licensing-provenance-report.py <provenance.json> <repo> <out.md> <out.csv>
"""
import collections
import csv
import json
import subprocess
import sys

SRC, REPO, OUT_MD, OUT_CSV = sys.argv[1:5]
RELICENSE = "2026-05-03"  # 7176e0e5

OWN = {"j.bachorik@gmail.com", "j.bachorik@btrace.io"}
EMPLOYER = {
    "jaroslav.bachorik@oracle.com": "oracle",
    "jaroslav.bachorik@datadoghq.com": "datadog",
    "jaroslav@unraveldata.com": "unravel",
    "yardus@kenai.com": "kenai",
    "yardus@netbeans.org": "kenai",
}
EMPLOYER_LABEL = {
    "oracle": "oracle.com address (2014)",
    "datadog": "datadoghq.com address (2020–2021)",
    "unravel": "unraveldata.com address (2018)",
    "kenai": "kenai.com / netbeans.org address (2008–2012)",
}
BOTS = {"renovate[bot]", "dependabot[bot]"}
AI_MAILS = {"noreply@anthropic.com", "198982749+Copilot@users.noreply.github.com"}
# One person, several identities.
PERSON = {
    "jhs@jhs.local": "Joachim Haagen Skeie",
    "jhs@joachim-haagen-skeies-imac.local": "Joachim Haagen Skeie",
    "joachim@haagen-software.no": "Joachim Haagen Skeie",
    "anunes@elnounch.net": "ElNounch (AlxNu)",
    "wz9712203617@gmail.com": "ggggght",
    "2261413+tmohme@users.noreply.github.com": "Thomas Mohme",
}


def bucket(key):
    name, mail = key[: key.rindex(" <")], key[key.rindex(" <") + 2 : -1]
    if mail in OWN:
        return "own", None
    if mail == "devnull@localhost":
        return "sun", None
    if mail in EMPLOYER:
        return EMPLOYER[mail], None
    if name in BOTS:
        return "bot", None
    if mail in AI_MAILS:
        return "ai", None
    if not mail and name == "Thomas Mohme":
        return "contrib", "Thomas Mohme"
    return "contrib", PERSON.get(mail, name), mail


def first_commit_date(ident):
    out = subprocess.run(
        ["git", "-C", REPO, "log", "--reverse", "--format=%ad", "--date=short", f"--author={ident}"],
        capture_output=True, text=True, encoding="utf-8",
    ).stdout.split()
    return out[0] if out else None


import glob
import os

# Files replaced by clean-room rewrites (internal/cleanroom/<batch>/_targets.txt). Blame matches
# identical text, so their remaining "Sun" lines are coincident lines, not inherited code.
CLEANROOM = {}
for t in glob.glob(os.path.join(REPO, "internal", "cleanroom", "*", "_targets.txt")):
    batch = os.path.basename(os.path.dirname(t))
    with open(t, encoding="utf-8") as fh:
        for line in fh:
            if line.strip():
                CLEANROOM[line.strip()] = batch

with open(SRC, encoding="utf-8") as fh:
    data = json.load(fh)
files = data["files"]

# Contributors: whether every commit came after the relicensing (then Apache section 5 covers it).
contrib_mails = collections.defaultdict(set)
for f in files:
    for key in f["authors"]:
        b = bucket(key)
        if b[0] == "contrib":
            mail = key[key.rindex(" <") + 2 : -1]
            contrib_mails[b[1]].add(mail or b[1])
contrib_first = {}
for person, mails in contrib_mails.items():
    dates = [d for d in (first_commit_date(m) for m in mails) if d]
    contrib_first[person] = min(dates) if dates else None
post_relicense = {p for p, d in contrib_first.items() if d and d >= RELICENSE}

rows = []
totals = collections.defaultdict(lambda: collections.Counter())  # group -> bucket -> nontrivial
totals_files = collections.defaultdict(lambda: collections.Counter())
contrib_detail = collections.defaultdict(lambda: {"nt": 0, "years": set(), "files": collections.Counter()})
for f in files:
    if f["path"] in CLEANROOM:
        group = "cleanroom"
    else:
        group = "gpl" if f["header"] == "gpl" else "non-gpl"
    per = collections.Counter()
    sun_code = 0
    people = collections.Counter()
    for key, e in f["authors"].items():
        b = bucket(key)
        kind = b[0]
        if kind == "contrib":
            kind = "contrib-post" if b[1] in post_relicense else "contrib-pre"
            if e["nontrivial"]:
                people[b[1]] += e["nontrivial"]
                if group == "non-gpl":
                    cd = contrib_detail[b[1]]
                    cd["nt"] += e["nontrivial"]
                    cd["years"].update(e["years"])
                    cd["files"][f["path"]] += e["nontrivial"]
        if kind == "sun":
            sun_code += e["code"]
        per[kind] += e["nontrivial"]
    for k, v in per.items():
        if v:
            totals[group][k] += v
            totals_files[group][k] += 1
    total = f["total"]
    actions = []
    if f["path"] in CLEANROOM:
        actions.append(f"CLEANROOM: rewritten in batch {CLEANROOM[f['path']]}; blame matches are coincident lines")
    elif group == "non-gpl":
        s = per["sun"]
        if s >= 20:
            actions.append("SUN-A: restore GPLv2+CPE header or rewrite the Sun parts clean-room")
        elif s >= 5:
            actions.append("SUN-B: rewrite the Sun lines clean-room or restore GPLv2+CPE header")
        elif s >= 1:
            actions.append("SUN-C: review the Sun lines (likely idiomatic); rewrite if not")
        for emp in ("oracle", "datadog", "unravel", "kenai"):
            if per[emp]:
                actions.append(f"EMP-{emp}: confirm employer terms")
        pre = [p for p in people if p not in post_relicense]
        if pre:
            actions.append("CONSENT: " + ", ".join(sorted(pre)))
    rows.append(
        {
            "path": f["path"],
            "header": f["header"],
            "code_lines": total,
            "own": per["own"],
            "sun": per["sun"],
            "sun_pct": round(100 * per["sun"] / total, 1) if total else 0,
            "oracle": per["oracle"],
            "datadog": per["datadog"],
            "unravel": per["unravel"],
            "kenai": per["kenai"],
            "contrib_pre": per["contrib-pre"],
            "contrib_post": per["contrib-post"],
            "ai": per["ai"],
            "bot": per["bot"],
            "contributors": "; ".join(f"{p} ({n})" for p, n in people.most_common()),
            "actions": " | ".join(actions),
        }
    )

with open(OUT_CSV, "w", encoding="utf-8", newline="") as fh:
    w = csv.DictWriter(fh, fieldnames=list(rows[0].keys()))
    w.writeheader()
    for r in sorted(rows, key=lambda r: r["path"]):
        w.writerow(r)


def note(path):
    if path.endswith(("JavaSerializationProtocol.java", "WireIO.java")) or (
        "/core/comm/" in path and "JavaSerialization" in path
    ):
        return "V1 protocol only (deprecated)"
    if "/core/comm/v2/" in path:
        return "V2 protocol"
    if "/core/comm/" in path:
        return "wire command model (V1 and V2)"
    if path.endswith(("BTraceRuntime.java", "BTraceRuntimeImplBase.java")):
        return "BTraceUtils split"
    if path.startswith(("integration-tests/", "benchmarks/", "btrace-qe/")) or "/src/test/" in path:
        return "test code"
    if path.startswith(("demos/", "docs/")) or "/samples/" in path:
        return "sample or demo"
    return ""


ng = [r for r in rows if r["header"] != "gpl" and r["path"] not in CLEANROOM]
sun_rows = sorted(
    (r for r in ng if r["sun"] and r["path"] not in CLEANROOM), key=lambda r: (-r["sun"], r["path"])
)
cr_rows = sorted((r for r in rows if r["path"] in CLEANROOM), key=lambda r: r["path"])
tier = lambda r: "A" if r["sun"] >= 20 else ("B" if r["sun"] >= 5 else "C")
tiers = collections.Counter(tier(r) for r in sun_rows)
tier_lines = collections.Counter()
for r in sun_rows:
    tier_lines[tier(r)] += r["sun"]

L = []
P = L.append
P("# Licensing provenance report")
P("")
P(f"Generated 2026-12-20 from `{data['head']}` (branch `btraceutils-split`, rebased on `origin/main`).")
P("Internal working document, not legal advice; it records who wrote the code that is in the tree")
P("now, so that each file can be given a decision. The per-file data is in")
P("[2026-12-20-licensing-provenance.csv](2026-12-20-licensing-provenance.csv).")
P("")
P("## Method")
P("")
P(f"- Every tracked `.java`, `.groovy`, `.gradle`, `.kts`, `.c`, `.h`, `.btrc`, `.py`, `.sh`, `.properties`, "
  f"`.yaml` and `.yml` file outside `internal/`: {len(files)} files.")
P("- `git blame -w -M -C -C --line-porcelain HEAD`, the rule fixed for this cleanup.")
P("- Counted lines are the Phase 2 ones: non-blank, outside comments, not `import`/`package`. Lines are")
P("  then reported as *non-trivial*, which drops `}`, `@Override`, `try {`, `return null;` and the like,")
P("  because `-C -C` hands such lines to the oldest author that ever wrote the same text.")
P("- Header: the first 3000 bytes mention the GPL (`gpl`), the Apache License (`apache`), another")
P("  copyright (`other`), or nothing (`none`).")
P(f"- Contributions made only after the relicensing ({RELICENSE}, 7176e0e5) came in under Apache-2.0")
P("  (section 5 of that license) and are counted apart from earlier ones.")
P("- To rerun from the repository root (about two minutes):")
P("  `python -I internal/plans/2026-12-20-licensing-provenance-census.py . census.json`, then")
P("  `python -I internal/plans/2026-12-20-licensing-provenance-report.py census.json . <out.md> <out.csv>`.")
P("")
P("## Summary")
P("")
P("Non-trivial lines (files) by origin. *Non-GPL* = files with an Apache header, another header or none.")
P("")
labels = [
    ("own", "You, personal and btrace.io addresses"),
    ("sun", "A. Sundararajan (Sun Microsystems, now Oracle)"),
    ("oracle", "You, " + EMPLOYER_LABEL["oracle"]),
    ("datadog", "You, " + EMPLOYER_LABEL["datadog"]),
    ("unravel", "You, " + EMPLOYER_LABEL["unravel"]),
    ("kenai", "You, " + EMPLOYER_LABEL["kenai"]),
    ("contrib-pre", "Outside contributors, before the relicensing"),
    ("contrib-post", "Outside contributors, after the relicensing"),
    ("ai", "AI agents (Claude, Copilot), merged by you"),
    ("bot", "Dependency bots (Renovate, Dependabot)"),
]
P("| Origin | Non-GPL files | GPL files |")
P("|---|---:|---:|")
for k, label in labels:
    P(f"| {label} | {totals['non-gpl'][k]:,} ({totals_files['non-gpl'][k]}) | "
      f"{totals['gpl'][k]:,} ({totals_files['gpl'][k]}) |")
P("")
hc = collections.Counter(r["header"] for r in rows)
P(f"Headers: {hc['apache']} Apache, {hc['gpl']} GPL, {hc['other']} other, {hc['none']} none.")
P("")
P("Files replaced by clean-room rewrites are in neither column (see section 1).")
P("")
P("The non-GPL column is where decisions are needed. Outside contributions to GPL files stay under")
P("GPLv2+CPE, the license they were contributed under. Lines from employer addresses in GPL files")
P("raise the same ownership question as in section 2, with less at stake, since they keep the")
P("license they were released under.")
P("")
P("## 1. Sun code left in non-GPL files")
P("")
P(f"{len(sun_rows)} non-GPL files hold {sum(r['sun'] for r in sun_rows):,} non-trivial Sundararajan lines. All are")
P("under the 30% threshold that decided which files went back to GPLv2+CPE, but a file-level share")
P("is not a copyright test: 100 lines of someone else's expression are 100 lines whatever the file")
P("around them. Proposed tiers:")
P("")
P("| Tier | Non-trivial Sun lines | Files | Lines | Proposed action |")
P("|---|---|---:|---:|---|")
P(f"| A | 20 or more | {tiers['A']} | {tier_lines['A']:,} | Restore the GPLv2+CPE header and list the file, or rewrite the Sun parts clean-room |")
P(f"| B | 5–19 | {tiers['B']} | {tier_lines['B']:,} | Rewrite those lines clean-room, or restore the header |")
P(f"| C | 1–4 | {tiers['C']} | {tier_lines['C']:,} | Review: mostly signatures, constants and idioms that `-C -C` attributes to the oldest author; rewrite what is not |")
P("")
P("A clean-room rewrite here means the replacement is written from a description of the behaviour")
P("(tests, docs, a spec written by someone else), not by editing or looking at the Sun lines.")
P("")
P("### Tiers A and B")
P("")
P("| File | Sun lines | Share | Tier | Note |")
P("|---|---:|---:|---|---|")
for r in sun_rows:
    if tier(r) == "C":
        continue
    P(f"| `{r['path']}` | {r['sun']} | {r['sun_pct']}% | {tier(r)} | {note(r['path'])} |")
P("")
P("### Tier C")
P("")
for r in sun_rows:
    if tier(r) == "C":
        n = note(r["path"])
        P(f"- `{r['path']}`: {r['sun']}" + (f" ({n})" if n else ""))
P("")
P("### Clean-room rewrites")
P("")
P("These files were replaced by clean-room rewrites recorded in `internal/cleanroom/`. Blame still")
P("credits some of their lines to Sundararajan or to the earlier authors, because it matches")
P("identical text (class declarations, API signatures the rewrite had to keep, `case` labels and")
P("the like), not origin. They are not counted in the tiers above.")
P("")
P("| File | Batch | Lines blame matches to Sun |")
P("|---|---|---:|")
for r in cr_rows:
    P(f"| `{r['path']}` | {CLEANROOM[r['path']]} | {r['sun']} |")
P("")
P("## 2. Code committed from employer addresses")
P("")
P("Lines you committed from an employer's address. Whether you or the employer owns them depends on")
P("your employment or IP agreement at the time; the address alone does not decide it. If an employer")
P("owns them, the options are a written release from that employer, or a rewrite.")
P("")
for emp in ("kenai", "oracle", "datadog", "unravel"):
    er = sorted(
        (r for r in ng if r[emp] and r["path"] not in CLEANROOM), key=lambda r: (-r[emp], r["path"])
    )
    P(f"### {EMPLOYER_LABEL[emp]}: {sum(r[emp] for r in er):,} non-trivial lines in {len(er)} non-GPL files")
    P("")
    if emp == "kenai":
        P("Project-hosting account addresses (Kenai, NetBeans), not necessarily an employer's. They are")
        P("listed because they cover 2008–2012, when BTrace was hosted by Sun and then Oracle. Whether")
        P("these lines are yours depends on whether you wrote them under an employment agreement then.")
        P("")
    top = er[:15]
    P("Largest: " + ", ".join(f"`{r['path'].rsplit('/', 1)[-1]}` ({r[emp]})" for r in top)
      + (f", and {len(er) - len(top)} more (see the CSV)." if len(er) > len(top) else "."))
    P("")
P("## 3. Outside contributors")
P("")
P("BTrace has no CLA or DCO (`CONTRIBUTING.md`, `.github/`). Contributions before the relicensing came in")
P("under GPLv2+CPE (and, in the OpenJDK years, the Oracle Contributor Agreement). Asking for consent")
P("is not practical: an earlier attempt to reach these contributors got no replies and most of the")
P("addresses are defunct. Their lines in non-GPL files are rewritten. Contributors whose every")
P("commit came after the relicensing are covered by Apache-2.0 section 5.")
P("")
P("| Contributor | First commit | Non-trivial lines in non-GPL files | Files | Status |")
P("|---|---|---:|---:|---|")
for person, cd in sorted(contrib_detail.items(), key=lambda kv: -kv[1]["nt"]):
    status = "covered (after relicensing)" if person in post_relicense else "rewrite"
    P(f"| {person} | {contrib_first.get(person) or '?'} | {cd['nt']} | {len(cd['files'])} | {status} |")
P("")
P("Most of Thomas Mohme's and ElNounch's lines are in Gradle build files; check whether they are")
P("more than boilerplate before rewriting them. Files per contributor whose lines are rewritten:")
P("")
for person, cd in sorted(contrib_detail.items(), key=lambda kv: -kv[1]["nt"]):
    if person in post_relicense:
        continue
    fl = sorted(cd["files"].items(), key=lambda x: (-x[1], x[0]))
    P(f"- **{person}**: " + ", ".join(f"`{p}` ({n})" for p, n in fl))
P("")
P("## 4. AI agents and bots")
P("")
P(f"- AI agents: {totals['non-gpl']['ai']:,} non-trivial lines in {totals_files['non-gpl']['ai']} non-GPL files,")
P("  authored as Claude or Copilot in commits you merged. They carry no third-party copyright claim")
P("  that consent could resolve; whether such output is copyrightable at all is unsettled, which")
P("  does not stop it being distributed under Apache-2.0.")
P(f"- Bots: {totals['non-gpl']['bot']:,} non-trivial lines in {totals_files['non-gpl']['bot']} files, dependency version bumps. No action.")
P("")
P("## 5. What this report cannot see")
P("")
P("- **History before the 2008 import.** Blame starts at the first commit; code brought in from the")
P("  earlier Sun repository shows as that commit's author.")
P("- **Code copied from outside the repository** (other projects, Stack Overflow, the JDK) shows as")
P("  the author who committed it. A search for comments such as \"copied from\" or \"adapted from\"")
P("  found one: `BTraceRuntime.java` says \"The following constants are copied from VM code for")
P("  jvmstat\", but the constants it introduced are gone (the comment is stale). No vendored")
P("  third-party packages are in `src/main` (the only non-`io.btrace` packages are test and demo")
P("  fixtures).")
P("- **Files outside the scanned types**: Markdown docs, images, video, test golden data, Windows")
P("  batch files. They were not blamed.")
P("- **`-C -C` attribution is an approximation.** It finds the oldest identical text, so short")
P("  common lines can be credited to Sundararajan when they were written independently, and code")
P("  rewritten in a different style is credited to the person who rewrote it even where it")
P("  follows the Sun original closely. Tier C exists for the first case; the second is a limit of")
P("  any line-based census.")
P("- **Third-party dependencies** shipped in the distribution (ASM, SLF4J and others) need")
P("  their own notices; that is Phase 4, not this census.")
P("")
P("## Proposed order of work")
P("")
P("0. GPL files in shipped modules: clean-room rewrites, recorded in `internal/cleanroom/`. Batch 1")
P("   (the seven `io.btrace.instr` classes), batch 2 (the eleven core script annotations) and")
P("   batch 3 (the eleven `comm` command classes) and batch 4 (four single classes; `ExitException`")
P("   was unused and deleted) and batch 5 (25 samples; six more deleted) are done. Left in shipped")
P("   code: `BTraceUtils`, which the planned split replaces.")
P("1. Tier A files: decide per file between restoring the GPLv2+CPE header and a clean-room rewrite.")
P("   The files the BTraceUtils split rewrites anyway are the cheap ones; the `comm` command classes")
P("   are shared by V1 and V2, so the V1 removal does not take them away.")
P("2. Outside contributors before the relicensing: rewrite their lines in non-GPL files (consent")
P("   cannot be obtained). Add a DCO (`Signed-off-by`) requirement so new contributions state")
P("   their license.")
P("3. Employer addresses: check the agreements; get releases or rewrite.")
P("4. Tier B, then tier C.")
P("5. Rerun this census.")
P("")

with open(OUT_MD, "w", encoding="utf-8", newline="\n") as fh:
    fh.write("\n".join(L))
print("files with Sun lines", len(sun_rows), dict(tiers), dict(tier_lines))
print("post-relicense", sorted(post_relicense))
print({k: dict(v) for k, v in totals.items()})
