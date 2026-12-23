"""Hermetic tests for check_gpl_notice.py: each builds a throw-away git repository and runs the script."""

import os
import subprocess
import sys
import tempfile
import unittest

SCRIPT = os.path.join(os.path.dirname(__file__), "..", "check_gpl_notice.py")

GPL_HEADER = """/*
 * Copyright (c) 2008, Oracle and/or its affiliates. All rights reserved.
 * under the terms of the GNU General Public License version 2 only, as
 * particular file as subject to the "Classpath" exception as provided
 */
class A {}
"""
APACHE_HEADER = """/*
 * Licensed under the Apache License, Version 2.0 (the "License");
 */
class B {}
"""


class GplNoticeCheckTest(unittest.TestCase):
    def setUp(self):
        self.tmp = tempfile.TemporaryDirectory()
        self.root = self.tmp.name
        subprocess.run(["git", "init", "-q", self.root], check=True)
        self.write("gradle/gpl-cpe-files.txt", "# comment\nsrc/A.java\n")
        self.write("NOTICE", "BTrace\n\nFiles:\n\n  src/A.java\n")
        self.write("src/A.java", GPL_HEADER)
        self.write("src/B.java", APACHE_HEADER)
        self.write("LICENSE-GPLv2-CPE.txt", "GNU General Public License\n")

    def tearDown(self):
        self.tmp.cleanup()

    def write(self, path, text):
        full = os.path.join(self.root, path)
        os.makedirs(os.path.dirname(full), exist_ok=True)
        with open(full, "w", encoding="utf-8", newline="\n") as f:
            f.write(text)
        subprocess.run(["git", "-C", self.root, "add", path], check=True)

    def run_check(self):
        return subprocess.run(
            [sys.executable, "-I", SCRIPT, self.root], capture_output=True, text=True
        )

    def test_consistent_tree_passes(self):
        r = self.run_check()
        self.assertEqual(0, r.returncode, r.stdout)
        self.assertIn("OK (1 files)", r.stdout)

    def test_listed_file_missing_from_notice_fails(self):
        self.write("NOTICE", "BTrace\n\n  src/Other.java\n")
        r = self.run_check()
        self.assertEqual(1, r.returncode)
        self.assertIn("src/A.java is listed but NOTICE does not name it", r.stdout)
        self.assertIn("NOTICE names src/Other.java, which is not listed", r.stdout)

    def test_listed_file_without_gpl_header_fails(self):
        self.write("gradle/gpl-cpe-files.txt", "src/A.java\nsrc/B.java\n")
        self.write("NOTICE", "  src/A.java\n  src/B.java\n")
        r = self.run_check()
        self.assertEqual(1, r.returncode)
        self.assertIn("src/B.java is listed but has no GPLv2", r.stdout)

    def test_unlisted_gpl_file_fails(self):
        self.write("src/C.java", GPL_HEADER)
        r = self.run_check()
        self.assertEqual(1, r.returncode)
        self.assertIn("unlisted: src/C.java", r.stdout)

    def test_gpl_module_with_its_own_license_is_not_scanned(self):
        self.write("ext/gpl-ext/LICENSE", "GNU General Public License, version 2\n")
        self.write("ext/gpl-ext/src/C.java", GPL_HEADER)
        r = self.run_check()
        self.assertEqual(0, r.returncode, r.stdout)

    def test_module_with_an_apache_license_is_still_scanned(self):
        self.write("ext/apache-ext/LICENSE", "Apache License, Version 2.0\n")
        self.write("ext/apache-ext/src/C.java", GPL_HEADER)
        r = self.run_check()
        self.assertEqual(1, r.returncode)
        self.assertIn("ext/apache-ext/src/C.java has a GPL header", r.stdout)

    def test_empty_list_is_an_error(self):
        self.write("gradle/gpl-cpe-files.txt", "# nothing\n")
        r = self.run_check()
        self.assertEqual(1, r.returncode)
        self.assertIn("lists no file", r.stdout)


if __name__ == "__main__":
    unittest.main()
