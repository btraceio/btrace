"""Lists and sorts the lines the provenance census counts as Sun in the given files.

Uses the census's own rules (git blame -w -M -C -C at HEAD, code lines outside comments, the
census's "non-trivial" filter, author mail devnull@localhost), so the per-file totals equal the
census "sun" column. Each line is put in the first kind whose pattern matches; lines no pattern
matches are listed as "statement".

Also prints each file's counted code lines and its longest run of Sun lines: consecutive Sun
lines with nothing between them but lines the census does not count (blank, comment, or trivial
such as a lone brace).

Usage: python -I 2026-12-21-tier-a-floor-lines.py <repo> <file>...
"""
import collections
import re
import subprocess
import sys

HERE = __file__.rsplit("/", 1)[0].rsplit("\\", 1)[0]
with open(HERE + "/2026-12-20-licensing-provenance-census.py", encoding="utf-8") as fh:
    src = fh.read()
src = src.replace("REPO, OUT = sys.argv[1], sys.argv[2]", "REPO, OUT = None, None")
src = src[: src.index("\ndef main(")]
census = {}
exec(compile(src, "census", "exec"), census)

KINDS = [
    ("annotation", r"^@\w+"),
    ("return or throw of a single name", r"^(return|throw) (this\.)?\w+;$"),
    ("case label", r"^case .*:$"),
    ("class declaration", r"^(public |final |abstract |static )*(class|interface|enum) "),
    (
        "method or constructor declaration",
        r"^(public |protected |private |static |final |synchronized |abstract )*"
        r"([\w.<>\[\], ?]+ )?\w+\([^;]*\)( throws [\w., ]+)? \{$",
    ),
    (
        "field or local variable declaration",
        r"^((private|protected|public|static|final|volatile|transient) )*[\w.<>\[\], ?]+ \w+"
        r"( = [^;]{0,60})?;$",
    ),
    ("one-word assignment", r"^(this\.)?\w+ = (this\.)?\w+;$"),
    ("call passed to super", r"^(return )?super\.\w+\(.*\);$"),
    ("control structure line", r"^(\} )?(if|for|while|switch|do|synchronized|static) ?.*\{$|^\}\)?\)?;$|^static \{$"),
]


def kind(text):
    for name, rx in KINDS:
        if re.search(rx, text):
            return name
    return "statement"


def sun_lines(repo, path):
    r = subprocess.run(
        ["git", "-C", repo, "blame", "-w", "-M", "-C", "-C", "--line-porcelain", "HEAD", "--", path],
        capture_output=True, text=True, encoding="utf-8", errors="replace", check=True,
    )
    mails, texts = [], []
    mail = None
    for line in r.stdout.splitlines():
        if line.startswith("author-mail "):
            mail = line[12:].strip("<>")
        elif line.startswith("\t"):
            mails.append(mail)
            texts.append(line[1:])
    flags = census["c_code_lines"](texts)
    out = []
    counted = [code and not census["TRIV"].match(t.strip()) for code, t in zip(flags, texts)]
    for n, (m, c, t) in enumerate(zip(mails, counted, texts), 1):
        if c and m == "devnull@localhost":
            out.append((n, t.strip()))
    best, cur = (0, 0, 0), None
    sun = {n for n, _ in out}
    for n in range(1, len(texts) + 1):
        if n in sun:
            cur = (cur[0] + 1, cur[1], n) if cur else (1, n, n)
            if cur[0] > best[0]:
                best = cur
        elif counted[n - 1]:
            cur = None
    return out, sum(counted), best


def main():
    repo = sys.argv[1]
    for path in sys.argv[2:]:
        lines, counted, (run, first, last) = sun_lines(repo, path)
        by = collections.OrderedDict((k, []) for k, _ in KINDS + [("statement", "")])
        for n, t in lines:
            by[kind(t)].append((n, t))
        print(f"## {path}: {len(lines)} of {counted} counted lines; longest run {run} (lines {first}-{last})")
        for k, ls in by.items():
            if ls:
                print(f"- {k}: {len(ls)}")
        for k, ls in by.items():
            if ls:
                print(f"\n{k}:")
                for n, t in ls:
                    print(f"    {n:5d}  {t}")
        print()


main()
