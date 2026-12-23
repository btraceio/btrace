"""Puts the reply's entries into messages.properties (batch 15).

Usage: python -I splice.py messages.output.md btrace-core/src/main/resources/io/btrace/core/messages.properties

Run against the file as it was before batch 15. Error messages replace the values of their keys;
each usage.* entry replaces only the text of its help line, keeping the indentation, the option
column and the line ending. Fails unless every target line is found exactly once. Also drops the
old header comment (the first line).
"""

import re
import sys

with open(sys.argv[1], encoding="utf-8") as fh:
    blk = re.findall(r"```properties\n(.*?)\n```", fh.read(), re.S)
assert len(blk) == 1
new = dict(l.split("=", 1) for l in blk[0].split("\n"))
p = sys.argv[2]
with open(p, encoding="iso-8859-1") as fh:
    lines = fh.read().split("\n")
assert lines[0].startswith('# BTrace "compile time"')
msgkeys = [k for k in new if not k.startswith("usage.")]
for i, l in enumerate(lines):
    k = l.split("=", 1)[0]
    if k in msgkeys:
        lines[i] = k + "=" + new[k]
        msgkeys.remove(k)
assert not msgkeys, msgkeys


def sub(prefix_re, key):
    hits = [i for i, l in enumerate(lines) if re.match(prefix_re, l)]
    assert len(hits) == 1, (prefix_re, hits)
    i = hits[0]
    m = re.match(prefix_re, lines[i])
    lines[i] = m.group(1) + new[key] + lines[i][lines[i].index("\\n") :]


sub(r"^(  )Usage: btracec <options>", "usage.btracec.synopsis")
sub(r"^(  )Usage: btrace <options>", "usage.btrace.synopsis")
w = [i for i, l in enumerate(lines) if l.startswith("  where possible options include:")]
assert len(w) == 2
for i, key in zip(w, ["usage.btracec.options.intro", "usage.btrace.options.intro"]):
    lines[i] = "  " + new[key] + lines[i][lines[i].index("\\n") :]
sub(r"^(    -classpath <path> )Specify", "usage.btracec.classpath")
sub(r"^(    -cp <path>        )Specify", "usage.btracec.cp")
sub(r"^(    -classpath <path>     )Specify", "usage.btrace.classpath")
sub(r"^(    -cp <path>            )Specify", "usage.btrace.cp")
sub(r"^(  )where arguments is comma", "usage.agent.arguments.intro")
sub(r"^(    debug            )boolean", "usage.agent.debug")
sub(r"^(    dumpClasses      )boolean", "usage.agent.dumpClasses")
sub(r"^(    dumpDir          )directory", "usage.agent.dumpDir")
sub(r"^(    help             )print", "usage.agent.help")
with open(p, "w", encoding="iso-8859-1", newline="\n") as fh:
    fh.write("\n".join(lines[1:]))
