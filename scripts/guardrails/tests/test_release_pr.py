"""Hermetic tests for scripts/release-pr.sh: a bare repository stands in for GitHub, a stub for gh."""

import os
import stat
import subprocess
import tempfile
import unittest

SCRIPT = os.path.abspath(
    os.path.join(os.path.dirname(__file__), "..", "..", "release-pr.sh")
)
# Answers the two calls the script makes. The list call prints the URL of the pull request the
# create call recorded, if any; every call is appended to $GH_LOG.
GH_STUB = """#!/usr/bin/env bash
echo "$*" >> "$GH_LOG"
case "$2" in
  *"/pulls?head="*) [ -f "$GH_LOG.pr" ] && cat "$GH_LOG.pr" ;;
  */pulls) echo "https://github.example/pr/1" | tee "$GH_LOG.pr" ;;
  *) echo "unexpected gh call: $*" >&2; exit 1 ;;
esac
exit 0
"""


def git(cwd, *args):
    return subprocess.run(
        ["git", "-C", cwd, "-c", "user.name=t", "-c", "user.email=t@example.invalid"] + list(args),
        check=True, capture_output=True, text=True,
    ).stdout.strip()


class ReleasePrTest(unittest.TestCase):
    def setUp(self):
        self.tmp = tempfile.TemporaryDirectory()
        base = self.tmp.name
        self.origin = os.path.join(base, "origin.git")
        self.work = os.path.join(base, "work")
        self.log = os.path.join(base, "gh.log")
        self.body = os.path.join(base, "body.md")
        bin_dir = os.path.join(base, "bin")
        os.makedirs(bin_dir)
        gh = os.path.join(bin_dir, "gh")
        with open(gh, "w", encoding="utf-8") as f:
            f.write(GH_STUB)
        os.chmod(gh, os.stat(gh).st_mode | stat.S_IXUSR)
        with open(self.body, "w", encoding="utf-8") as f:
            f.write("## Testing\n\nbody\n")
        subprocess.run(["git", "init", "-q", "--bare", "-b", "main", self.origin], check=True)
        subprocess.run(["git", "init", "-q", "-b", "main", self.work], check=True)
        with open(os.path.join(self.work, "Server.java"), "w", encoding="utf-8") as f:
            f.write("//DEPS io.btrace:btrace:3.0.0-RC1\n")
        git(self.work, "add", "-A")
        git(self.work, "commit", "-q", "-m", "base")
        git(self.work, "remote", "add", "origin", self.origin)
        git(self.work, "push", "-q", "origin", "main")
        self.base_sha = git(self.origin, "rev-parse", "main")
        self.env = dict(os.environ, GH_LOG=self.log, PATH=bin_dir + os.pathsep + os.environ["PATH"])
        self.env.pop("GITHUB_STEP_SUMMARY", None)

    def tearDown(self):
        self.tmp.cleanup()

    def edit(self, version):
        with open(os.path.join(self.work, "Server.java"), "w", encoding="utf-8") as f:
            f.write("//DEPS io.btrace:btrace:%s\n" % version)

    def run_script(self, branch="release-automation/btrace-3.0.0"):
        r = subprocess.run(
            ["bash", SCRIPT, "btraceio/agent-plugins", "main", branch, "chore: run BTrace 3.0.0",
             self.body],
            cwd=self.work, env=self.env, capture_output=True, text=True,
        )
        return r.returncode, r.stdout + r.stderr

    def gh_calls(self):
        if not os.path.exists(self.log):
            return []
        with open(self.log, encoding="utf-8") as f:
            return f.read().splitlines()

    def test_change_is_pushed_to_a_branch_and_proposed_never_to_the_base(self):
        self.edit("3.0.0")
        code, out = self.run_script()
        self.assertEqual(0, code, out)
        self.assertEqual(self.base_sha, git(self.origin, "rev-parse", "main"))
        self.assertEqual(
            "//DEPS io.btrace:btrace:3.0.0",
            git(self.origin, "show", "release-automation/btrace-3.0.0:Server.java"),
        )
        self.assertEqual(
            self.base_sha, git(self.origin, "rev-parse", "release-automation/btrace-3.0.0^")
        )
        calls = self.gh_calls()
        self.assertEqual(2, len(calls), calls)
        self.assertIn(
            "repos/btraceio/agent-plugins/pulls?head=btraceio:release-automation/btrace-3.0.0"
            "&base=main&state=all", calls[0],
        )
        self.assertIn("api repos/btraceio/agent-plugins/pulls -f title=chore: run BTrace 3.0.0"
                      " -f head=release-automation/btrace-3.0.0 -f base=main", calls[1])
        self.assertIn("release-pr: opened https://github.example/pr/1", out)

    def test_no_change_pushes_nothing_and_opens_nothing(self):
        code, out = self.run_script()
        self.assertEqual(0, code, out)
        self.assertIn("nothing to propose", out)
        self.assertEqual("main", git(self.origin, "for-each-ref", "--format=%(refname:short)"))
        self.assertEqual([], self.gh_calls())

    def test_second_run_neither_pushes_over_the_branch_nor_opens_a_second_pull_request(self):
        self.edit("3.0.0")
        self.assertEqual(0, self.run_script()[0])
        pushed = git(self.origin, "rev-parse", "release-automation/btrace-3.0.0")
        # the release job re-run: a fresh checkout of the base with the same rewrite applied
        git(self.work, "checkout", "-q", "main")
        self.edit("3.0.0")
        code, out = self.run_script()
        self.assertEqual(0, code, out)
        self.assertIn("already exists in btraceio/agent-plugins; not pushing over it", out)
        self.assertIn("pull request already exists: https://github.example/pr/1", out)
        self.assertEqual(pushed, git(self.origin, "rev-parse", "release-automation/btrace-3.0.0"))
        creates = [c for c in self.gh_calls() if " -f title=" in c]
        self.assertEqual(1, len(creates), creates)

    def test_base_branch_is_refused_as_the_pull_request_branch(self):
        self.edit("3.0.0")
        code, out = self.run_script(branch="main")
        self.assertEqual(2, code, out)
        self.assertIn("refusing to use the base branch 'main'", out)
        self.assertEqual(self.base_sha, git(self.origin, "rev-parse", "main"))
        self.assertEqual([], self.gh_calls())


if __name__ == "__main__":
    unittest.main()
