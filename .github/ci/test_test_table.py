"""Tests for test_table.py: python3 -m unittest discover -s .github/ci"""
import json
import os
import sys
import tempfile
import unittest

sys.path.insert(0, os.path.dirname(__file__))
from test_table import detekt_findings, duration, gather, table, trimmed  # noqa: E402


def report(name, tests, failures=0, errors=0, skipped=0, time=1.0, cases=""):
    return (f'<testsuite name="{name}" tests="{tests}" skipped="{skipped}" failures="{failures}" '
            f'errors="{errors}" time="{time}">{cases}</testsuite>')


def needs(*shards, **results):
    """The `needs` context, with every suite job successful unless [results] says otherwise."""
    jobs = {name: {"result": results.get(name, "success"), "outputs": {}} for name in ("prepare", "detekt", "app", "modules", "changed-tests")}
    jobs["prepare"]["outputs"]["shards"] = json.dumps([{"modules": modules} for modules in shards])
    return jobs


def gathered(files, read=gather):
    """What [read] finds from `{path: xml}`, laid out as the artifacts are."""
    before = os.getcwd()
    with tempfile.TemporaryDirectory() as root:
        for path, xml in files.items():
            full = os.path.join(root, path)
            os.makedirs(os.path.dirname(full), exist_ok=True)
            with open(full, "w") as f:
                f.write(xml)
        os.chdir(root)
        try:
            return read()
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
        rows = [line.split(" | ")[0] for line in text.split("<details>")[1].splitlines() if line.startswith("| ")]
        self.assertEqual(["| Module", "| App", "| ATEM client", "| not-in-the-plan", "| Theme", "| **Total**"], rows)

    def test_failures_and_errors_are_named_with_their_message(self):
        cases = ('<testcase classname="a.b.FindTest" name="finds"/>'
                 '<testcase classname="a.b.FindTest" name="loses"><failure message="m">stack</failure></testcase>'
                 '<testcase classname="a.b.FindTest" name="breaks"><error message="boom"/></testcase>')
        text = table(*gathered({
            "qa/build/test-results/test/TEST-a.xml": report("a.b.FindTest", 3, failures=1, errors=1, cases=cases),
        }))
        self.assertIn("| QA :x: | 3 | – | 1 | 0 | 2 | 1s |", text)
        self.assertIn("**:x: Unit test, QA:** `FindTest > loses`\n\n````\nstack\n````", text)
        self.assertIn("**:x: Unit test, QA:** `FindTest > breaks`\n\n````\nboom\n````", text)

    def test_a_long_list_of_failures_is_cut(self):
        rows, _ = gathered({"qa/build/test-results/test/TEST-a.xml": report("a.T", 21, failures=21)})
        text = table(rows, [("qa", "unit", "T > t", "x" * 5000)] * 21)
        self.assertIn(":x: **21 tests failed**", text)
        self.assertEqual(20, text.count("**:x: Unit test, QA:**"))
        self.assertIn("…and 1 more", text)
        self.assertLess(len(text), 65536)

    def test_a_report_cut_short_is_left_out(self):
        self.assertEqual(({}, []), gathered({"qa/build/test-results/test/TEST-a.xml": "<testsuite>"}))

    def test_a_green_run_is_one_line_above_the_fold(self):
        files = {"composeApp/build/test-results/jvmTest/TEST-a.xml": report("a.T", 5, skipped=1),
                 "qa/build/test-results/test/TEST-a.xml": report("a.T", 2)}
        shown = table(*gathered(files), needs("qa")).split("<details>")[0]
        self.assertIn(":white_check_mark: **7 tests in 2 modules:** 6 passed, 1 skipped, 0 failed, detekt clean (2s)", shown)
        self.assertNotIn("| Module |", shown)

    def test_a_module_that_left_no_results_is_shown_not_dropped(self):
        files = {"composeApp/build/test-results/jvmTest/TEST-a.xml": report("a.T", 5),
                 "qa/build/test-results/test/TEST-a.xml": report("a.T", 2)}
        shown = table(*gathered(files), needs("qa", "songs", modules="failure")).split("<details>")[0]
        self.assertIn(":x: **1 module left no results**", shown)
        self.assertIn("| Songs :x: | no results | | | | | |", shown)
        self.assertNotIn("| QA |", shown)

    def test_nothing_at_all_from_a_planned_run_names_every_module(self):
        text = table({}, [], needs("qa songs", app="failure", modules="failure"))
        self.assertIn(":x: **3 modules left no results**", text)

    def test_a_job_that_failed_without_a_failed_test_is_not_reported_green(self):
        files = {"composeApp/build/test-results/jvmTest/TEST-a.xml": report("a.T", 5)}
        text = table(*gathered(files), needs(app="failure"))
        self.assertIn(":x: **`app` did not finish successfully", text)
        self.assertNotIn(":white_check_mark:", text)

    def test_a_failed_screenshot_test_is_labeled_as_one(self):
        cases = '<testcase classname="a.TabScreenshotTest" name="dark"><failure>gone</failure></testcase>'
        text = table(*gathered({
            "qa/build/test-results/test/TEST-a.xml": report("a.TabScreenshotTest", 1, failures=1, cases=cases),
        }))
        self.assertIn("**:x: Screenshot test, QA:** `TabScreenshotTest > dark`", text)

    def test_detekt_findings_are_listed(self):
        xml = ('<checkstyle><file name="/home/runner/work/qa/src/main/kotlin/QaTab.kt">'
               '<error line="7" column="1" severity="error" message="a | b&#10;c" source="detekt.MaxLineLength"/>'
               '</file></checkstyle>')
        findings = gathered({"qa/build/reports/detekt/detekt.xml": xml,
                             "ndi/build/reports/detekt/detekt.xml": "<checkstyle/>",
                             "omt/build/reports/detekt/detekt.xml": "<checkstyle>"}, detekt_findings)
        self.assertEqual([("qa", "QaTab.kt:7", "MaxLineLength", "a | b\nc")], findings)

        files = {"composeApp/build/test-results/jvmTest/TEST-a.xml": report("a.T", 5)}
        shown = table(*gathered(files), needs(detekt="failure"), findings).split("<details>")[0]
        self.assertIn(":x: **detekt has 1 finding**", shown)
        self.assertIn("| QA | `QaTab.kt:7` | MaxLineLength | a \\| b c |", shown)

    def test_several_problems_read_as_one_list(self):
        rows, _ = gathered({"qa/build/test-results/test/TEST-a.xml": report("a.T", 5, failures=2)})
        text = table(rows, [], needs("qa"), [("qa", "A.kt:1", "Rule", "m")])
        self.assertIn(":x: **2 tests failed, 1 module left no results and detekt has 1 finding**", text)

    def test_a_stack_trace_keeps_only_our_own_frames(self):
        message = "expected 1\n\tat org.junit.Assert.fail(A.java:1)\n\tat org.churchpresenter.qa.T.t(T.kt:9)"
        self.assertEqual("expected 1\n\tat org.churchpresenter.qa.T.t(T.kt:9)", trimmed(message))

    def test_a_long_list_of_findings_is_cut(self):
        text = table({}, [], findings=[("qa", "A.kt:1", "Rule", "m")] * 31)
        self.assertEqual(30, text.count("`A.kt:1`"))
        self.assertIn("…and 1 more", text)

    def test_detekt_failing_without_a_finding_is_not_called_clean(self):
        files = {"composeApp/build/test-results/jvmTest/TEST-a.xml": report("a.T", 5)}
        text = table(*gathered(files), needs(detekt="failure"))
        self.assertIn(":x: **`detekt` did not finish successfully", text)
        self.assertNotIn("detekt clean", text)

    def test_a_flaky_rerun_is_named_beside_a_failed_test(self):
        files = {"composeApp/build/test-results/jvmTest/TEST-a.xml": report("a.T", 5, failures=1)}
        text = table(*gathered(files), needs(**{"app": "failure", "changed-tests": "failure"}))
        self.assertIn(":x: **1 test failed and `changed-tests` did not finish successfully", text)

    def test_no_module_affected_expects_only_the_app(self):
        files = {"composeApp/build/test-results/jvmTest/TEST-a.xml": report("a.T", 5)}
        self.assertIn(":white_check_mark: **5 tests in 1 module:**", table(*gathered(files), needs(modules="skipped")))

    def test_no_results_says_so(self):
        self.assertIn("No test results", table({}, []))

    def test_durations(self):
        self.assertEqual(["0s", "59s", "1m 00s"], [duration(s) for s in (0.2, 59.4, 59.8)])


if __name__ == "__main__":
    unittest.main()
