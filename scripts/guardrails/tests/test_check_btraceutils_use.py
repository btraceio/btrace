"""Hermetic tests for check_btraceutils_use.py: each builds a throw-away git repository."""

import os
import subprocess
import sys
import tempfile
import unittest

SCRIPT = os.path.join(os.path.dirname(__file__), "..", "check_btraceutils_use.py")
SAMPLE = "btrace-dist/src/main/resources/samples/Hello.java"
CLEAN_PROBE = (
    "import io.btrace.core.annotations.BTrace;\n"
    "import static io.btrace.BTrace.println;\n"
    "@BTrace public class Hello { static { println(\"hi\"); } }\n"
)


class BTraceUtilsUseCheckTest(unittest.TestCase):
    def setUp(self):
        self.tmp = tempfile.TemporaryDirectory()
        self.root = self.tmp.name
        subprocess.run(["git", "init", "-q", self.root], check=True)
        self.write(SAMPLE, CLEAN_PROBE)

    def tearDown(self):
        self.tmp.cleanup()

    def write(self, rel, text):
        path = os.path.join(self.root, rel)
        os.makedirs(os.path.dirname(path), exist_ok=True)
        with open(path, "w", encoding="utf-8") as f:
            f.write(text)

    def run_check(self):
        subprocess.run(["git", "-C", self.root, "add", "-A"], check=True)
        r = subprocess.run(
            [sys.executable, "-I", SCRIPT, self.root], capture_output=True, text=True
        )
        return r.returncode, r.stdout

    def assertFlags(self, rel, text, expected):
        self.write(rel, text)
        code, out = self.run_check()
        self.assertEqual(1, code, out)
        self.assertIn(expected, out)

    def assertClean(self, rel, text):
        self.write(rel, text)
        code, out = self.run_check()
        self.assertEqual(0, code, out)
        self.assertIn("btraceutils-use: OK", out)

    def test_clean_tree_passes(self):
        code, out = self.run_check()
        self.assertEqual(0, code, out)

    def test_static_import_in_sample_fails(self):
        self.assertFlags(
            SAMPLE,
            "import static io.btrace.core.BTraceUtils.*;\n" + CLEAN_PROBE,
            SAMPLE + ":1: imports BTraceUtils",
        )

    def test_historic_packages_fail(self):
        for pkg in ("com.sun.btrace", "org.openjdk.btrace.core", "io . btrace . core"):
            with self.subTest(pkg=pkg):
                self.assertFlags(
                    "docs/Guide.md",
                    "```java\nimport static %s.BTraceUtils.println;\n```\n" % pkg,
                    "docs/Guide.md:2: imports BTraceUtils",
                )

    def test_type_import_fails(self):
        self.assertFlags(
            "demos/01/Probe.java", "import io.btrace.core.BTraceUtils;\n", "imports BTraceUtils"
        )

    def test_member_use_in_doc_prose_fails(self):
        self.assertFlags(
            "docs/QuickReference.md",
            "Call `BTraceUtils.setInstrumentationLevel(n)` from a handler.\n",
            "docs/QuickReference.md:1: uses a BTraceUtils member",
        )

    def test_generator_template_in_string_literal_fails(self):
        self.assertFlags(
            "btrace-compiler/src/main/java/io/btrace/compiler/oneliner/Gen.java",
            'class Gen { String s = "BTraceUtils.println(x);"; }\n',
            "uses a BTraceUtils member",
        )

    def test_release_smoke_and_qe_probes_are_checked(self):
        for rel in ("scripts/release-smoke/P.java", "btrace-qe/src/main/btrace/P.java"):
            with self.subTest(rel=rel):
                self.assertFlags(rel, "import static io.btrace.core.BTraceUtils.*;\n", rel + ":1:")
                os.remove(os.path.join(self.root, rel))

    def test_readme_is_checked(self):
        self.assertFlags("README.md", "BTraceUtils.println(\"x\")\n", "README.md:1:")

    def test_plain_mention_passes(self):
        self.assertClean(
            "docs/Migration.md",
            "BTraceUtils is deprecated since 3.1.0; old probes are rewritten at load time.\n",
        )

    def test_marker_exempts_line(self):
        self.assertClean(
            "docs/Migration.md",
            "```java\nimport static io.btrace.core.BTraceUtils.*; // btraceutils: the 2.x import\n"
            "```\n",
        )

    def test_marker_before_fence_exempts_block(self):
        self.assertClean(
            "docs/Upgrade.md",
            "<!-- btraceutils: quoted script output -->\n\n```\n"
            "13:import static io.btrace.core.BTraceUtils.println;\n```\n",
        )

    def test_block_marker_covers_only_the_next_block(self):
        self.assertFlags(
            "docs/Upgrade.md",
            "<!-- btraceutils: quoted script output -->\n```\nok\n```\n\n"
            "```java\nimport static io.btrace.core.BTraceUtils.*;\n```\n",
            "docs/Upgrade.md:7: imports BTraceUtils",
        )

    def test_block_marker_needs_the_fence_to_follow(self):
        self.assertFlags(
            "docs/Upgrade.md",
            "<!-- btraceutils: quoted script output -->\nSome prose.\n"
            "```java\nimport static io.btrace.core.BTraceUtils.*;\n```\n",
            "docs/Upgrade.md:4: imports BTraceUtils",
        )

    def test_legacy_directory_is_skipped(self):
        self.assertClean(
            "demos/02-upgrade/legacy/Old.java", "import static io.btrace.core.BTraceUtils.*;\n"
        )

    def test_out_of_scope_paths_pass(self):
        self.assertClean(
            "btrace-agent/src/test/btrace/Old.java", "import static io.btrace.core.BTraceUtils.*;\n"
        )
        self.assertClean("internal/plans/x.md", "BTraceUtils.println\n")
        self.assertClean("demos/06/session.jsonl", "BTraceUtils.println\n")

    def test_no_file_in_scope_is_an_error(self):
        os.remove(os.path.join(self.root, SAMPLE))
        self.write("other/x.txt", "x\n")
        code, out = self.run_check()
        self.assertEqual(2, code, out)
        self.assertIn("no file in scope", out)


if __name__ == "__main__":
    unittest.main()
