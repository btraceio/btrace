"""Lists every run of N words (default 6) that a spec shares with the original source file.

Run by the spec writer before any prompt is sent. Comments and Javadoc of the original count;
case and punctuation do not. Shared runs that remain must be API declarations the rewrite has to
keep (class, method and constructor signatures); the output is recorded with the batch.

Usage: python -I internal/cleanroom/check-spec-overlap.py <batch dir> <source dir> [N]
"""
import os
import re
import sys

batch, source = sys.argv[1], sys.argv[2]
n = int(sys.argv[3]) if len(sys.argv) > 3 else 6


def words(text):
    return re.findall(r"[A-Za-z_][A-Za-z0-9_]*|\d+", text.lower())


env_path = os.path.join(batch, "_environment.md")
env = open(env_path, encoding="utf-8").read() if os.path.exists(env_path) else ""
for spec in sorted(f for f in os.listdir(batch) if f.endswith(".spec.md")):
    cls = spec[: -len(".spec.md")]
    src = open(os.path.join(source, cls + ".java"), encoding="utf-8").read()
    # the license header is not the code: start at the package line, or for default-package
    # files (the samples) after the first comment block
    src = src[src.index("package ") :] if "package " in src else src[src.index("*/") + 2 :]
    sw, pw = words(src), words(open(os.path.join(batch, spec), encoding="utf-8").read() + env)
    grams = {tuple(sw[i : i + n]) for i in range(len(sw) - n + 1)}
    hits = sorted({" ".join(pw[i : i + n]) for i in range(len(pw) - n + 1) if tuple(pw[i : i + n]) in grams})
    print(f"{cls}: {len(hits)} shared {n}-word runs")
    for h in hits:
        print(f"    {h}")
