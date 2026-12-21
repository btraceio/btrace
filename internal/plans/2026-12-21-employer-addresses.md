# Code committed from employer addresses

Status: author's position recorded 2026-12-21, see "Answers" at the end. No code changes follow
from it. Measured on btraceutils-split at cf2889eb with the census (`git blame -w -M -C -C`,
non-trivial lines only).

This is my engineering assessment, not legal advice, and it does not settle the licensing
question.

## What the flags are

The census marks a file `EMP-<employer>` when it has lines committed from one of these addresses.
All of them are the maintainer's own addresses at the time; the flags are about who owns those
lines, not about other people.

| Address | Years | Commits | Live lines, all files | In non-GPL files that were not rewritten clean-room |
|---|---|---:|---:|---:|
| `yardus@kenai.com`, `yardus@netbeans.org` | 2008–2012 | 275 | 1,408 in 181 files | 1,078 in 64 files |
| `jaroslav.bachorik@oracle.com` | 2014 | 43 | 1,559 in 152 files | 1,391 in 87 files |
| `jaroslav@unraveldata.com` | 2018 | 2 | 41 in 2 files | 41 in 2 files |
| `jaroslav.bachorik@datadoghq.com` | 2020–2021 | 106 | 3,420 in 321 files | 2,136 in 139 files |

Lines in GPL-headed files keep the license they were released under, whoever owns them, so the
question only matters for the Apache-headed files. Lines in files rewritten clean-room are
coincident matches, as for Sun.

Whether a line belongs to the author or the employer depends on the employment or IP agreement in
force when it was written. The address alone does not decide it, and I cannot see the
agreements.

## What the history shows

For each address I looked at the Java files first added from it, and the copyright line each file
carried in that commit:

- `oracle.com` (2014): 32 of the 45 files carried `Copyright (c) 2014, Oracle and/or its
  affiliates. All rights reserved.`, 6 a Sun Microsystems line (files moved or split from older
  ones), 7 none. The work was released with Oracle named as the owner.
- `kenai.com` (2008–2010): 165 of 216 files carried a Sun Microsystems copyright line, 3 an
  INRIA/France Telecom line (ASM code), 48 none. That is the project's header convention of the
  time; it does not by itself say whether the author was a Sun employee or an outside
  contributor under Sun's contributor agreement.
- `datadoghq.com` (2020–2021): none of the 8 files added carried a copyright line.
- `unraveldata.com` (2018): the one file added carried none.

## What each answer would mean

If an employer owns the lines, they are in the same position as Sun's: released under GPLv2+CPE
(or, for Datadog and Unravel, under whatever the project's license was then), and they cannot be
relicensed by the author alone. The same rules would apply as for Sun: restore the GPLv2+CPE
header where the owner's lines reach 30% of a file, and rewrite clean-room or leave at the floor
below that.

Measured counts, for the files without a GPL header that were not rewritten clean-room (the file
lists are in `2026-12-21-employer-scenarios.txt`):

- Oracle-owned, counted alone: 1,391 lines in 87 files; 12 files at or above 30%. The main ones
  are `instr/StackTrackingMethodVisitor.java` (473 of 1,195 lines), `instr/MethodTracker.java`
  (80 of 121), `instr/Assembler.java` (107 of 353), the `@Sampled` annotation and three tests,
  a benchmark and a sample.
- Oracle-owned, counted together with Sun (both now Oracle's): 2,058 lines in 160 files; 13
  files at or above 30% (the 12 above and `RewrittenProbe.java`, whose 2 Sun lines are
  coincident).
- Kenai-era lines also owned by Sun/Oracle: 3,136 lines in 189 files; 41 files at or above 30%,
  adding `compiler/Postprocessor.java` (290 of 598), `core/types/BTraceDeque.java` (81 of 163),
  most of the small probe-parameter annotations (`@Self`, `@Return`, `@Duration` and others,
  2 to 4 lines each), and many samples.
- Datadog-owned: 2,136 lines in 139 files; 22 files at or above 30%, mostly small instrumentors
  (`MethodEntryInstrumentor`, `ThrowInstrumentor`, `ObjectAllocInstrumentor` and others),
  `core/Args.java`, `instr/ProbeRenameVisitor.java`, two benchmark scripts and a few tests.
- Unravel-owned: 41 lines in `ArgsMapTest.java` (34) and `ArgsMap.java` (7). Cheap to rewrite
  in any case.

The 30% counts above treat each owner separately (except where stated), and the small files
reach 30% with very few lines, as the Sun census showed.

## Questions for the author

1. Kenai/NetBeans addresses, 2008–2012: were you a Sun (later Oracle) employee when you wrote
   your BTrace code then, or an outside contributor?
2. Oracle address, 2014: does Oracle own the BTrace code you wrote then? The Oracle copyright
   lines on the files you added suggest it does.
3. Datadog address, 2020–2021: did your agreement leave this open-source work with you, or
   assign it to Datadog?
4. Unravel address, 2018: the same question, for 41 lines.

## Options, once the facts are known

- Lines that are the author's: nothing to do. The 2026 relicensing covers them.
- Lines an employer owns:
  - restore the GPLv2+CPE header on files at or above 30% (mechanical; the files become
    GPLv2+CPE), or rewrite them clean-room, as was done for Sun in tier A;
  - below 30%, triage like tiers A–C: rewrite where the lines carry logic, leave the floor;
  - or ask the employer for a written release. That is outreach, which this cleanup has not used
    so far, so I list it only for completeness.

## What this does not settle

- Blame measures identical lines; it does not see structure, and it cannot tell who owned what.
- An employer's ownership may also reach lines committed from a personal address during the same
  employment. I have not looked for that: it would need the employment dates, which only the
  author knows.

## Answers (2026-12-21)

The author answered the questions above. The answers, and what follows from them in law, are kept
outside the repository.

Decision: the lines from all four addresses are treated as the author's. They need no header
change and no rewrite.

Residual risk, recorded so it is not lost:

- The files first added from the `oracle.com` address were published with Oracle copyright
  lines. Those notices are part of the public history and say the opposite of this position. If
  this is ever challenged, the 12 files where those lines reach 30% (listed above) are where it
  would matter; a clean-room rewrite of them would remove the question.
- The decision rests on the author's answers; it has not been tested.
