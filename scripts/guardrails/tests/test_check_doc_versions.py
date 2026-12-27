"""Hermetic tests for check_doc_versions.py: each builds a throw-away git repository."""

import os
import subprocess
import sys
import tempfile
import unittest

SCRIPT = os.path.join(os.path.dirname(__file__), "..", "check_doc_versions.py")
README = "Install:\n```sh\nBTRACE_VERSION=3.0.0\n```\n"


class DocVersionsCheckTest(unittest.TestCase):
    def setUp(self):
        self.tmp = tempfile.TemporaryDirectory()
        self.root = self.tmp.name
        subprocess.run(["git", "init", "-q", self.root], check=True)
        self.write("README.md", README)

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

    def run_fix(self, *args):
        subprocess.run(["git", "-C", self.root, "add", "-A"], check=True)
        r = subprocess.run(
            [sys.executable, "-I", SCRIPT, "--fix"] + list(args) + [self.root],
            capture_output=True, text=True,
        )
        return r.returncode, r.stdout

    def read(self, rel):
        with open(os.path.join(self.root, rel), encoding="utf-8", newline="") as f:
            return f.read()

    def assertFlags(self, rel, text, expected):
        self.write(rel, text)
        code, out = self.run_check()
        self.assertEqual(1, code, out)
        self.assertIn(expected, out)

    def assertClean(self, rel, text):
        self.write(rel, text)
        code, out = self.run_check()
        self.assertEqual(0, code, out)
        self.assertIn("doc-versions: OK", out)

    def test_stale_download_url_fails(self):
        # The snippet docs/GettingStarted.md carried while README.md documented 3.0.0.
        self.assertFlags(
            "docs/GettingStarted.md",
            "RUN curl -L https://github.com/btraceio/btrace/releases/download/v2.2.2/x | tar -xz\n",
            "docs/GettingStarted.md:1: release download URL names 2.2.2, but README.md documents"
            " 3.0.0",
        )

    def test_retired_archive_names_fail(self):
        for name in ("btrace-2.2.2.tar.gz", "btrace-<version>.tar.gz", "btrace-bin.tar.gz",
                     "btrace-${BTRACE_VERSION}.zip"):
            with self.subTest(name=name):
                self.assertFlags(
                    "docs/Install.md", "tar -xzf %s\n" % name,
                    "docs/Install.md:1: '%s' is not a release archive name" % name,
                )

    def test_stale_image_tag_fails(self):
        self.assertFlags(
            "docker/README.md", "FROM ghcr.io/btraceio/btrace:2.3.0-alpine\n",
            "docker/README.md:1: image tag names 2.3.0, but README.md documents 3.0.0",
        )

    def test_stale_maven_coordinate_and_archive_fail(self):
        self.assertFlags(
            "docs/Guide.md", "Run `jbang io.btrace:btrace:2.3.0 <PID>`.\n",
            "docs/Guide.md:1: Maven coordinate names 2.3.0",
        )
        self.assertFlags(
            "docs/Guide.md", "curl -LO btrace-v2.2.6-bin.zip\n",
            "docs/Guide.md:1: release archive names 2.2.6",
        )

    def test_stale_btracex_install_target_fails(self):
        self.assertFlags(
            "docs/a.md",
            "`btracex install gh:btraceio/btrace@v2.9.9/btrace-statsd`\n",
            "btracex install target names 2.9.9",
        )
        self.assertClean(
            "docs/a.md",
            "btracex install gh:btraceio/btrace@v3.0.0/btrace-statsd\n"
            "btracex install gh:btraceio/btrace@v<version>/btrace-statsd\n"
            "btracex install gh:example-org/my-extension@v1.2.0\n",
        )

    def test_fix_rewrites_a_btracex_install_target(self):
        self.write("docs/a.md", "btracex install gh:btraceio/btrace@v3.0.0/btrace-statsd\n")
        code, out = self.run_fix("3.1.0-RC1")
        self.assertEqual(0, code, out)
        self.assertEqual(
            "btracex install gh:btraceio/btrace@v3.1.0-RC1/btrace-statsd\n", self.read("docs/a.md")
        )

    def test_floating_image_in_from_line_fails(self):
        self.assertFlags(
            "docs/Guide.md", "```dockerfile\nFROM ghcr.io/btraceio/btrace:latest AS btrace\n```\n",
            "docs/Guide.md:2: 'ghcr.io/btraceio/btrace:latest' is a floating image;"
            " pin ghcr.io/btraceio/btrace:3.0.0",
        )

    def test_floating_image_in_kubernetes_manifest_fails(self):
        self.assertFlags(
            "docs/Guide.md", "      - name: btrace\n        image: ghcr.io/btraceio/btrace:latest-alpine\n",
            "docs/Guide.md:2: 'ghcr.io/btraceio/btrace:latest-alpine' is a floating image;"
            " pin ghcr.io/btraceio/btrace:3.0.0-alpine",
        )

    def test_unqualified_floating_image_fails(self):
        self.assertFlags(
            "docs/FAQ.md", "    image: btrace:latest\n", "docs/FAQ.md:1: 'btrace:latest' is a floating image"
        )

    def test_missing_declaration_fails(self):
        self.assertFlags("README.md", "# BTrace\n", "README.md: no `BTRACE_VERSION=<x.y.z>` line")

    def test_current_references_pass(self):
        self.assertClean(
            "docs/Guide.md",
            "FROM ghcr.io/btraceio/btrace:3.0.0-distroless AS btrace\n"
            "    image: ghcr.io/btraceio/btrace:3.0.0-alpine\n"
            "jbang io.btrace:btrace:3.0.0 <PID>\n"
            "curl -LO https://github.com/btraceio/btrace/releases/download/v3.0.0/btrace-v3.0.0-bin.tar.gz\n"
            "unzip btrace-v<version>-bin.zip && unzip btrace-v${BTRACE_VERSION}-sdkman-bin.zip\n"
            "file('/path/to/btrace-metrics-3.0.0-extension.zip')\n"
            "jbang io.btrace:btrace:<version> <PID>\n",
        )

    def test_release_candidate_declaration_passes(self):
        self.write("README.md", "Install:\n```sh\nBTRACE_VERSION=3.0.0-RC1\n```\n")
        self.assertClean(
            "docs/Guide.md",
            "FROM ghcr.io/btraceio/btrace:3.0.0-RC1-distroless AS btrace\n"
            "    image: ghcr.io/btraceio/btrace:3.0.0-RC1-alpine\n"
            "jbang io.btrace:btrace:3.0.0-RC1 <PID>\n"
            "curl -LO https://github.com/btraceio/btrace/releases/download/v3.0.0-RC1/btrace-v3.0.0-RC1-bin.tar.gz\n",
        )

    def test_final_version_left_behind_under_release_candidate_fails(self):
        self.write("README.md", "Install:\n```sh\nBTRACE_VERSION=3.0.0-RC1\n```\n")
        self.assertFlags(
            "docs/Guide.md",
            "jbang io.btrace:btrace:3.0.0 <PID>\n",
            "docs/Guide.md:1: Maven coordinate names 3.0.0, but README.md documents 3.0.0-RC1",
        )

    def test_other_prerelease_suffix_is_not_a_declaration(self):
        self.assertFlags(
            "README.md",
            "Install:\n```sh\nBTRACE_VERSION=3.0.0-SNAPSHOT\n```\n",
            "README.md: no `BTRACE_VERSION=",
        )

    def test_floating_tag_may_be_named_in_prose(self):
        self.assertClean(
            "docker/README.md",
            "The `ghcr.io/btraceio/btrace:latest` tag moves with every release.\n"
            "    image: myapp:latest\n"
            "docker build -t ghcr.io/btraceio/btrace:local .\n",
        )

    def test_marked_line_is_exempt(self):
        self.assertClean(
            "docs/Migration.md",
            "FROM ghcr.io/btraceio/btrace:2.2.6  # doc-version: the image being migrated from\n",
        )

    def test_history_and_internal_notes_are_out_of_scope(self):
        self.write(".github/release-notes/v2.3.0.md", "jbang io.btrace:btrace:2.3.0 <PID>\n")
        self.assertClean("internal/plans/old.md", "FROM ghcr.io/btraceio/btrace:latest\n")

    # --fix VERSION: what the release workflow runs once VERSION is published.

    def test_fix_rewrites_the_declaration_and_every_pinned_reference(self):
        self.write("README.md", "Install:\n```sh\nBTRACE_VERSION=3.0.0-RC1\n```\n")
        self.write(
            "docs/Guide.md",
            "FROM ghcr.io/btraceio/btrace:3.0.0-RC1-distroless AS btrace\n"
            "    image: ghcr.io/btraceio/btrace:3.0.0-RC1-alpine\n"
            "jbang io.btrace:btrace:3.0.0-RC1 <PID> and io.btrace:btrace-metrics:2.2.6:extension@zip\n"
            "curl -LO https://github.com/btraceio/btrace/releases/download/v3.0.0-RC1/btrace-v3.0.0-RC1-bin.tar.gz\n"
            "unzip btrace-v<version>-bin.zip  # BTrace 3.0.0-RC1 prose is not a pinned reference\n",
        )
        code, out = self.run_fix("3.0.0")
        self.assertEqual(0, code, out)
        self.assertEqual("Install:\n```sh\nBTRACE_VERSION=3.0.0\n```\n", self.read("README.md"))
        self.assertEqual(
            "FROM ghcr.io/btraceio/btrace:3.0.0-distroless AS btrace\n"
            "    image: ghcr.io/btraceio/btrace:3.0.0-alpine\n"
            "jbang io.btrace:btrace:3.0.0 <PID> and io.btrace:btrace-metrics:3.0.0:extension@zip\n"
            "curl -LO https://github.com/btraceio/btrace/releases/download/v3.0.0/btrace-v3.0.0-bin.tar.gz\n"
            "unzip btrace-v<version>-bin.zip  # BTrace 3.0.0-RC1 prose is not a pinned reference\n",
            self.read("docs/Guide.md"),
        )
        self.assertIn("doc-versions: fix: docs/Guide.md:3: Maven coordinate 2.2.6 -> 3.0.0", out)
        self.assertIn("doc-versions: OK", out)

    def test_fix_to_a_release_candidate(self):
        self.write("docs/Guide.md", "jbang io.btrace:btrace:3.0.0 <PID>\n")
        code, out = self.run_fix("3.1.0-RC2")
        self.assertEqual(0, code, out)
        self.assertEqual("Install:\n```sh\nBTRACE_VERSION=3.1.0-RC2\n```\n", self.read("README.md"))
        self.assertEqual("jbang io.btrace:btrace:3.1.0-RC2 <PID>\n", self.read("docs/Guide.md"))

    def test_fix_leaves_marked_lines_and_out_of_scope_files_alone(self):
        marked = "FROM ghcr.io/btraceio/btrace:2.2.6  # doc-version: the image being migrated from\n"
        self.write("docs/Migration.md", marked)
        self.write(".github/release-notes/v2.3.0.md", "jbang io.btrace:btrace:2.3.0 <PID>\n")
        self.write("internal/plans/old.md", "jbang io.btrace:btrace:2.3.0 <PID>\n")
        self.write("docs/notes.txt", "jbang io.btrace:btrace:2.3.0 <PID>\n")
        code, out = self.run_fix("3.0.1")
        self.assertEqual(0, code, out)
        self.assertEqual(marked, self.read("docs/Migration.md"))
        for rel in (".github/release-notes/v2.3.0.md", "internal/plans/old.md", "docs/notes.txt"):
            self.assertEqual("jbang io.btrace:btrace:2.3.0 <PID>\n", self.read(rel))

    GA_ONLY = (
        "name it: `maven('io.btrace:btrace-metrics:3.0.0:extension@zip')`. <!-- doc-version: ga-only the Gradle plugins publish at GA -->\n"
        "    apiCompileOnly 'io.btrace:btrace:3.0.0'  // doc-version: ga-only plugin publishes at GA\n"
        "  image: ghcr.io/btraceio/btrace:3.0.0  # doc-version: ga-only\n"
    )

    def test_fix_leaves_ga_only_lines_alone_for_a_release_candidate(self):
        self.write("README.md", "Install:\n```sh\nBTRACE_VERSION=3.0.0-RC1\n```\n")
        self.write("docs/Plugin.md", self.GA_ONLY)
        code, out = self.run_fix("3.0.0-RC2")
        self.assertEqual(0, code, out)
        self.assertEqual("Install:\n```sh\nBTRACE_VERSION=3.0.0-RC2\n```\n", self.read("README.md"))
        self.assertEqual(self.GA_ONLY, self.read("docs/Plugin.md"))
        # and the check accepts the marker: the lines name 3.0.0 under a 3.0.0-RC2 declaration
        self.assertEqual(0, self.run_check()[0])

    def test_fix_updates_ga_only_lines_and_removes_the_marker_for_a_final_release(self):
        self.write("README.md", "Install:\n```sh\nBTRACE_VERSION=3.1.0-RC1\n```\n")
        self.write("docs/Plugin.md", self.GA_ONLY)
        code, out = self.run_fix("3.1.0")
        self.assertEqual(0, code, out)
        self.assertEqual(
            "name it: `maven('io.btrace:btrace-metrics:3.1.0:extension@zip')`.\n"
            "    apiCompileOnly 'io.btrace:btrace:3.1.0'\n"
            "  image: ghcr.io/btraceio/btrace:3.1.0\n",
            self.read("docs/Plugin.md"),
        )
        self.assertIn("doc-versions: fix: docs/Plugin.md:2: ga-only marker removed", out)

    def test_fix_refuses_a_ga_only_marker_it_cannot_remove(self):
        line = "The plugin (doc-version: ga-only) resolves io.btrace:btrace:2.9.0 today.\n"
        self.write("docs/Plugin.md", line)
        code, out = self.run_fix("3.0.0")
        self.assertEqual(1, code, out)
        self.assertIn("docs/Plugin.md:1: cannot remove the `doc-version: ga-only` marker", out)
        self.assertEqual(line, self.read("docs/Plugin.md"))

    def test_fix_leaves_text_about_the_ga_only_marker_alone(self):
        # docs/releasing.md explains the marker; a line with no pinned reference is not a marked one
        text = (
            "Write `doc-version: ga-only <reason>` on the line.\n"
            "`maven('io.btrace:btrace-metrics:X.Y.Z:extension@zip')` <!-- doc-version: ga-only why -->\n"
        )
        self.write("docs/releasing.md", text)
        code, out = self.run_fix("3.0.1")
        self.assertEqual(0, code, out)
        self.assertEqual(text, self.read("docs/releasing.md"))

    def test_fix_is_idempotent(self):
        self.write("README.md", "Install:\n```sh\nBTRACE_VERSION=3.0.0-RC1\n```\n")
        self.write("docs/Guide.md", "jbang io.btrace:btrace:3.0.0-RC1 <PID>\r\n" + self.GA_ONLY)
        self.assertEqual(0, self.run_fix("3.0.0")[0])
        first = self.read("README.md"), self.read("docs/Guide.md")
        self.assertTrue(first[1].startswith("jbang io.btrace:btrace:3.0.0 <PID>\r\n"), first[1])
        code, out = self.run_fix("3.0.0")
        self.assertEqual(0, code, out)
        self.assertNotIn("doc-versions: fix:", out)
        self.assertEqual(first, (self.read("README.md"), self.read("docs/Guide.md")))

    def test_fix_if_newer_never_moves_the_documentation_backwards(self):
        self.write("README.md", "Install:\n```sh\nBTRACE_VERSION=3.1.0-RC1\n```\n")
        self.write("docs/Guide.md", "jbang io.btrace:btrace:3.1.0-RC1 <PID>\n")
        for older in ("3.0.2", "3.1.0-RC1", "2.2.7"):
            with self.subTest(version=older):
                code, out = self.run_fix(older, "--if-newer")
                self.assertEqual(0, code, out)
                self.assertIn("README.md documents 3.1.0-RC1, and %s is not newer" % older, out)
                self.assertEqual("jbang io.btrace:btrace:3.1.0-RC1 <PID>\n", self.read("docs/Guide.md"))
        for newer, declared in (("3.1.0-RC2", "3.1.0-RC1"), ("3.1.0", "3.1.0-RC2"), ("3.1.1", "3.1.0")):
            with self.subTest(version=newer):
                code, out = self.run_fix(newer, "--if-newer")
                self.assertEqual(0, code, out)
                self.assertEqual("jbang io.btrace:btrace:%s <PID>\n" % newer, self.read("docs/Guide.md"))

    def test_fix_rejects_a_version_that_is_not_a_published_release(self):
        self.write("docs/Guide.md", "jbang io.btrace:btrace:3.0.0 <PID>\n")
        for bad in ("3.1.0-SNAPSHOT", "v3.1.0", "3.1", ""):
            with self.subTest(version=bad):
                code, out = self.run_fix(bad)
                self.assertEqual(2, code, out)
                self.assertIn("--fix takes a published version", out)
                self.assertEqual(README, self.read("README.md"))

    def test_fix_reports_what_it_cannot_rewrite(self):
        self.write("docs/Install.md", "tar -xzf btrace-bin.tar.gz\n")
        code, out = self.run_fix("3.0.1")
        self.assertEqual(1, code, out)
        self.assertIn("docs/Install.md:1: 'btrace-bin.tar.gz' is not a release archive name", out)
        self.assertEqual("Install:\n```sh\nBTRACE_VERSION=3.0.1\n```\n", self.read("README.md"))


if __name__ == "__main__":
    unittest.main()
