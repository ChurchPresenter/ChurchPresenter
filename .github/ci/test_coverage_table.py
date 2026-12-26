"""Tests for coverage_table.py: python3 -m unittest discover -s .github/ci"""
import os
import sys
import tempfile
import unittest

sys.path.insert(0, os.path.dirname(__file__))
from coverage_table import COUNTERS, cell, read_floors, read_reports, table  # noqa: E402


def every(value):
    return {counter: value for counter in COUNTERS}


class CoverageTableTest(unittest.TestCase):

    def test_a_module_below_its_floor_is_shown_above_the_fold(self):
        found = {"songs": {**every(93.4), "BRANCH": 83.129}, "qa": every(90.0)}
        shown, hidden = table({"songs": every(85.0), "qa": every(85.0)}, found).split("<details>")
        row = "| Songs :warning: | 93% | **83.12% (floor 85%)** | 93% | 93% | 93% | 93% |"
        self.assertIn(":warning: **1 module below a coverage floor**", shown)
        self.assertIn(row, shown)
        self.assertNotIn("| QA |", shown)
        self.assertIn(row, hidden)
        self.assertIn("| QA | 90% | 90% | 90% | 90% | 90% | 90% |", hidden)

    def test_all_above_their_floors_shows_no_table_above_the_fold(self):
        shown = table({"qa": every(85.0)}, {"qa": every(85.0)}).split("<details>")[0]
        self.assertIn(":white_check_mark: No counter is below its floor in 1 module", shown)
        self.assertNotIn("| Module |", shown)

    def test_a_counter_just_under_its_floor_does_not_read_as_reaching_it(self):
        self.assertEqual("**84.99% (floor 85%)**", cell(84.9999, 85.0))
        self.assertEqual("89%", cell(89.99, 85.0))

    def test_a_counter_the_module_has_none_of_is_a_dash(self):
        self.assertEqual("–", cell(None, 85.0))

    def test_floors_that_could_not_be_read_are_not_reported_as_met(self):
        text = table({}, {"qa": every(10.0)})
        self.assertIn("could not be read", text)
        self.assertNotIn(":white_check_mark:", text)

    def test_no_reports_says_so(self):
        self.assertIn("No JaCoCo reports", table({}, {}))

    def test_floors_and_reports_are_read_from_disk(self):
        before = os.getcwd()
        with tempfile.TemporaryDirectory() as root:
            folder = os.path.join(root, "qa/build/reports/jacoco/test")
            os.makedirs(folder)
            with open(os.path.join(folder, "jacocoTestReport.xml"), "w") as f:
                f.write('<report><counter type="LINE" missed="1" covered="3"/>'
                        '<counter type="BRANCH" missed="0" covered="0"/></report>')
            with open(os.path.join(root, "floors.csv"), "w") as f:
                f.write("a warning\nFLOOR,qa,LINE,0.85\n")
            os.chdir(root)
            try:
                self.assertEqual({"qa": {"LINE": 75.0}}, read_reports())
                self.assertEqual({"qa": {"LINE": 85.0}}, read_floors("floors.csv"))
                self.assertEqual({}, read_floors("missing.csv"))
            finally:
                os.chdir(before)


if __name__ == "__main__":
    unittest.main()
