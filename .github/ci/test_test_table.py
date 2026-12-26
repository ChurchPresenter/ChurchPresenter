"""Tests for test_table.py: python3 -m unittest discover -s .github/ci"""
import os
import sys
import tempfile
import unittest

sys.path.insert(0, os.path.dirname(__file__))
from test_table import duration, gather, table  # noqa: E402


def report(name, tests, failures=0, errors=0, skipped=0, time=1.0, cases=""):
    return (f'<testsuite name="{name}" tests="{tests}" skipped="{skipped}" failures="{failures}" '
            f'errors="{errors}" time="{time}">{cases}</testsuite>')


def gathered(files):
    """What gather() reads from `{path: xml}`, laid out as the artifacts are."""
    before = os.getcwd()
    with tempfile.TemporaryDirectory() as root:
        for path, xml in files.items():
            full = os.path.join(root, path)
            os.makedirs(os.path.dirname(full), exist_ok=True)
            with open(full, "w") as f:
                f.write(xml)
        os.chdir(root)
        try:
            return gather()
        finally:
            os.chdir(before)


class TestTableTest(unittest.TestCase):

    def test_screenshot_classes_are_counted_apart_from_unit_ones(self):
        text = table(*gathered({
            "composeApp/build/test-results/jvmTest/TEST-a.xml": report("a.b.MainTest", 10, skipped=2, time=60),
            "composeApp/build/test-results/jvmTestSerial/TEST-b.xml": report("a.b.AppPreviewScreenshotTest", 3, time=5),
            "songs/build/test-results/test/TEST-c.xml": report("a.b.SongsScreenshotTestDark", 4),
            "songs/build/test-results/test/TEST-d.xml": report("a.b.ScreenshotInvariantsTest", 5),
        }))
        self.assertIn("| App | 10 | 3 | 11 | 2 | 0 | 1m 05s |", text)
        self.assertIn("| Songs | 5 | 4 | 9 | 0 | 0 | 2s |", text)
        self.assertIn("| **Total** | **15** | **7** | **20** | **2** | **0** | **1m 07s** |", text)

    def test_a_kind_the_module_did_not_run_is_a_dash(self):
        text = table(*gathered({"atem/build/test-results/test/TEST-a.xml": report("a.AtemTest", 6)}))
        self.assertIn("| ATEM client | 6 | – | 6 | 0 | 0 | 1s |", text)

    def test_the_app_comes_first_then_the_modules_by_name(self):
        paths = ["theme", "composeApp", "atem", "not-in-the-plan"]
        text = table(*gathered({f"{m}/build/test-results/test/TEST-a.xml": report("a.T", 1) for m in paths}))
        rows = [line.split(" | ")[0] for line in text.splitlines() if line.startswith("| ")]
        self.assertEqual(["| Module", "| App", "| ATEM client", "| not-in-the-plan", "| Theme", "| **Total**"], rows)

    def test_failures_and_errors_are_named_with_their_message(self):
        cases = ('<testcase classname="a.b.FindTest" name="finds"/>'
                 '<testcase classname="a.b.FindTest" name="loses"><failure message="m">stack</failure></testcase>'
                 '<testcase classname="a.b.FindTest" name="breaks"><error message="boom"/></testcase>')
        text = table(*gathered({
            "qa/build/test-results/test/TEST-a.xml": report("a.b.FindTest", 3, failures=1, errors=1, cases=cases),
        }))
        self.assertIn("| QA :x: | 3 | – | 1 | 0 | 2 | 1s |", text)
        self.assertIn("**:x: QA:** `FindTest > loses`\n\n````\nstack\n````", text)
        self.assertIn("**:x: QA:** `FindTest > breaks`\n\n````\nboom\n````", text)

    def test_a_long_list_of_failures_is_cut(self):
        rows, _ = gathered({"qa/build/test-results/test/TEST-a.xml": report("a.T", 21, failures=21)})
        text = table(rows, [("qa", "T > t", "x" * 5000)] * 21)
        self.assertEqual(20, text.count("**:x: QA:**"))
        self.assertIn("…and 1 more", text)
        self.assertLess(len(text), 65536)

    def test_a_report_cut_short_is_left_out(self):
        self.assertEqual(({}, []), gathered({"qa/build/test-results/test/TEST-a.xml": "<testsuite>"}))

    def test_no_results_says_so(self):
        self.assertIn("No test results", table({}, []))

    def test_durations(self):
        self.assertEqual(["0s", "59s", "1m 00s"], [duration(s) for s in (0.2, 59.4, 59.8)])


if __name__ == "__main__":
    unittest.main()
