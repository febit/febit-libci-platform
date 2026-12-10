#!/usr/bin/env python3
"""paths.workdir contract tests."""
from __future__ import annotations

import os
import shutil
import tempfile
import unittest

from lib import paths


class PathsTest(unittest.TestCase):
    def test_workdir_override(self):
        self.assertEqual(str(paths.workdir("/tmp/x")), os.path.realpath("/tmp/x"))

    def test_workdir_not_found_raises(self):
        # Build a fake __file__ with no .agent/.git ancestor, verifying the loud failure
        d = tempfile.mkdtemp()
        try:
            fake = os.path.join(d, "x.py")
            open(fake, "w").close()
            orig = paths.__file__
            paths.__file__ = fake
            try:
                with self.assertRaises(paths.WorkdirNotFound):
                    paths.workdir()
            finally:
                paths.__file__ = orig
        finally:
            shutil.rmtree(d, ignore_errors=True)


if __name__ == "__main__":
    unittest.main()
