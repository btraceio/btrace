"""Per-file, per-author line census with git blame -w -M -C -C (same counting as Phase 2).

Counted ("code") lines: non-blank, outside comments, not import/package lines.
"Non-trivial" additionally drops lines like `}`, `@Override`, `try {`, `return null;`.
Usage: python -I 2026-12-20-licensing-provenance-census.py <repo> <out.json>
"""
import concurrent.futures as cf
import json
import re
import subprocess
import sys

REPO, OUT = sys.argv[1], sys.argv[2]
C_STYLE = (".java", ".groovy", ".gradle", ".kts", ".c", ".h", ".btrc")
HASH_STYLE = (".py", ".sh", ".properties", ".yaml", ".yml")
TRIV = re.compile(
    r"^(?:[{}();,\s]*|@Override|else\s*\{?|try\s*\{|\}\s*(?:else|finally)\s*\{|\}\s*catch.*\{"
    r"|finally\s*\{|(?:return|break|continue)(?:\s+(?:null|true|false|0|-1))?;|default:|\} else \{)$"
)


def c_code_lines(lines):
    in_block = False
    out = []
    for text in lines:
        s = text.strip()
        i = 0
        buf = []
        while i < len(s):
            if in_block:
                end = s.find("*/", i)
                if end < 0:
                    i = len(s)
                else:
                    in_block = False
                    i = end + 2
                continue
            if s.startswith("//", i):
                break
            if s.startswith("/*", i):
                in_block = True
                i += 2
                continue
            if s[i] == '"':
                j = i + 1
                while j < len(s) and s[j] != '"':
                    j += 2 if s[j] == "\\" else 1
                buf.append(s[i : j + 1])
                i = j + 1
                continue
            buf.append(s[i])
            i += 1
        rest = "".join(buf).strip()
        out.append(bool(rest) and not rest.startswith("import ") and not rest.startswith("package "))
    return out


def hash_code_lines(lines):
    out = []
    for text in lines:
        s = text.strip()
        out.append(bool(s) and not s.startswith("#"))
    return out


def header_kind(path):
    try:
        with open(f"{REPO}/{path}", "rb") as f:
            head = f.read(3000).decode("utf-8", "replace")
    except OSError:
        return "missing"
    if "GNU General Public License" in head:
        return "gpl"
    if "Apache License" in head:
        return "apache"
    if "Copyright" in head or "copyright" in head:
        return "other"
    return "none"


def blame(path):
    r = subprocess.run(
        ["git", "-C", REPO, "blame", "-w", "-M", "-C", "-C", "--line-porcelain", "HEAD", "--", path],
        capture_output=True, text=True, encoding="utf-8", errors="replace",
    )
    if r.returncode != 0:
        return {"path": path, "error": r.stderr.strip()}
    authors, texts, years = [], [], []
    cur = mail = None
    for line in r.stdout.splitlines():
        if line.startswith("author "):
            cur = line[7:]
        elif line.startswith("author-mail "):
            mail = line[12:].strip("<>")
        elif line.startswith("author-time "):
            year = int(line[12:])
        elif line.startswith("\t"):
            authors.append((cur, mail))
            texts.append(line[1:])
            years.append(year)
    flags = c_code_lines(texts) if path.endswith(C_STYLE) else hash_code_lines(texts)
    per = {}
    for (name, mail), code, text, yr in zip(authors, flags, texts, years):
        if not code:
            continue
        key = f"{name} <{mail}>"
        e = per.setdefault(key, {"code": 0, "nontrivial": 0, "years": set()})
        e["code"] += 1
        e["years"].add(yr)
        if not TRIV.match(text.strip()):
            e["nontrivial"] += 1
    for e in per.values():
        e["years"] = sorted(e["years"])
    return {
        "path": path,
        "header": header_kind(path),
        "total": sum(flags),
        "authors": per,
    }


def main():
    files = subprocess.run(
        ["git", "-C", REPO, "ls-files"], capture_output=True, text=True, encoding="utf-8"
    ).stdout.splitlines()
    files = [f for f in files if f.endswith(C_STYLE + HASH_STYLE) and not f.startswith("internal/")]
    with cf.ThreadPoolExecutor(max_workers=8) as ex:
        results = list(ex.map(blame, files))
    import datetime

    for r in results:
        for e in r.get("authors", {}).values():
            e["years"] = [datetime.datetime.fromtimestamp(y, datetime.timezone.utc).year for y in e["years"]]
            e["years"] = sorted(set(e["years"]))
    head = subprocess.run(
        ["git", "-C", REPO, "rev-parse", "--short", "HEAD"], capture_output=True, text=True
    ).stdout.strip()
    with open(OUT, "w", encoding="utf-8") as f:
        json.dump({"head": head, "files": results}, f, indent=1)
    print(len(results), "files")


main()
