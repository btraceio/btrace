"""Tests for scripts/release-previous-tag.py, the start of a release's generated pull-request list."""

import os
import subprocess
import sys
import unittest

SCRIPT = os.path.abspath(
    os.path.join(os.path.dirname(__file__), "..", "..", "release-previous-tag.py")
)
# The repository's tags when 3.0.0-RC2 was released, including the leftover internal tag.
TAGS = [
    "v2.2.2", "v2.2.5", "v2.2.6", "v3.0.0-RC1", "v3.0.0-RC1_RC", "v3.0.0-RC2", "v1.3.11.4",
]


def run(version, tags):
    return subprocess.run(
        [sys.executable, "-I", SCRIPT, version],
        input="\n".join(tags) + "\n", capture_output=True, text=True,
    )


class ReleasePreviousTagTest(unittest.TestCase):
    def assertPrevious(self, version, expected, tags=TAGS):
        result = run(version, tags)
        self.assertEqual(0, result.returncode, result.stderr)
        self.assertEqual(expected, result.stdout.strip())

    def test_later_candidate_starts_from_the_previous_candidate(self):
        # GitHub's own choice for this release was v2.2.2.
        self.assertPrevious("3.0.0-RC2", "v3.0.0-RC1")

    def test_candidate_skips_its_own_and_later_candidates(self):
        self.assertPrevious("3.0.0-RC3", "v3.0.0-RC2", TAGS + ["v3.0.0-RC3", "v3.0.0-RC4"])

    def test_first_candidate_starts_from_the_previous_final_release(self):
        self.assertPrevious("3.0.0-RC1", "v2.2.6", ["v2.2.2", "v2.2.6", "v3.0.0-RC1"])

    def test_final_release_starts_from_the_previous_final_release(self):
        self.assertPrevious("3.0.0", "v2.2.6", TAGS + ["v3.0.0"])

    def test_versions_compare_numerically(self):
        self.assertPrevious("2.10.0", "v2.9.0", ["v2.10.0", "v2.9.0", "v2.1.0"])

    def test_candidate_of_another_version_is_not_a_start(self):
        self.assertPrevious("3.0.1-RC2", "v3.0.0", TAGS + ["v3.0.0", "v3.0.0-RC3"])

    def test_leftover_internal_tag_is_ignored(self):
        self.assertPrevious("3.0.0-RC2", "v2.2.6", ["v2.2.6", "v3.0.0-RC1_RC"])

    def test_no_earlier_release_exits_1_and_prints_nothing(self):
        result = run("1.0.0", ["v1.0.0", "v2.0.0"])
        self.assertEqual(1, result.returncode)
        self.assertEqual("", result.stdout)

    def test_malformed_version_is_rejected(self):
        result = run("3.0.0-rc2", TAGS)
        self.assertEqual(64, result.returncode)
        self.assertIn("not X.Y.Z or X.Y.Z-RCn", result.stderr)


if __name__ == "__main__":
    unittest.main()
