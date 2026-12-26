"""Tests for screenshot_table.py and pr_comment.py: python3 -m unittest discover -s .github/ci"""
import os
import sys
import tempfile
import unittest
from pathlib import Path

sys.path.insert(0, os.path.dirname(__file__))
from pr_comment import merged  # noqa: E402
from screenshot_table import compare, section  # noqa: E402

BASE = "https://example/blob/reg_actions/2026-01-01_1_reg"
RUN = "https://example/runs/1"


def found(changed=(), new=(), removed=(), total=9):
    return {"changed": set(changed), "new": set(new), "removed": set(removed), "total": total}


class ScreenshotTableTest(unittest.TestCase):

    def test_a_changed_screenshot_links_its_before_after_and_delta(self):
        text = section(found(["songs/songsTab/list_dark"]), BASE, RUN)
        self.assertIn("**1 changed** of 9 screenshots", text)
        self.assertIn(f"| Songs | `songsTab/list_dark` | [before]({BASE}/expected/list_dark.png) | "
                      f"[after]({BASE}/actual/list_dark.png) | <a href=\"{BASE}/diff/list_dark.webp\">", text)
        self.assertNotIn("<details>", text)

    def test_new_and_removed_ones_link_the_side_they_have(self):
        text = section(found(new=["tab/a"], removed=["qa/tab/b"]), BASE, RUN)
        self.assertIn("**1 new, 1 removed**", text)
        self.assertIn(f"| App | `tab/a` | – | [after]({BASE}/actual/a.png) | new |", text)
        self.assertIn(f"| QA | `tab/b` | [before]({BASE}/expected/b.png) | – | removed |", text)

    def test_two_with_the_same_file_name_are_not_linked_to_one_image(self):
        text = section(found(["songs/x/same", "qa/y/same"]), BASE, RUN)
        self.assertNotIn("same.png", text)
        self.assertEqual(2, text.count(f"[the run's report]({RUN})"))

    def test_a_long_list_is_folded_and_cut(self):
        text = section(found([f"qa/tab/{i:02d}" for i in range(21)]), BASE, RUN)
        self.assertIn("<details>", text)
        self.assertEqual(20, text.count("| QA |"))
        self.assertIn("…and 1 more", text)

    def test_nothing_changed_nothing_compared_and_a_module_not_rendered(self):
        self.assertIn("No change in 9 screenshots.", section(found(), BASE, RUN))
        self.assertIn("were not compared", section(None, BASE, RUN))
        self.assertIn("may be incomplete", section(found(), BASE, RUN, rendered=False))

    def test_the_compared_folder_is_read(self):
        with tempfile.TemporaryDirectory() as root:
            self.assertIsNone(compare(root))
            for name in ("0_diff/qa/a.webp", "1_actual/qa/a.png", "2_expected/qa/a.png",
                         "1_actual/qa/new.png", "2_expected/gone.png"):
                path = Path(root, name)
                path.parent.mkdir(parents=True, exist_ok=True)
                path.touch()
            self.assertEqual(found(["qa/a"], ["qa/new"], ["gone"], total=2), compare(root))


class MergedTest(unittest.TestCase):

    def test_the_parts_read_the_same_whichever_workflow_finishes_first(self):
        tests, shots = "<!-- m -->\n## Tests\n", "### Screenshots\n"
        one = merged(merged("", "m", "tests", tests, "abc"), "m", "screenshots", shots, "abc")
        other = merged(merged("", "m", "screenshots", shots, "abc"), "m", "tests", tests, "abc")
        self.assertEqual(one, other)
        self.assertTrue(one.startswith("<!-- m -->\n"))
        self.assertEqual(1, one.count("<!-- m -->"))
        self.assertLess(one.index("## Tests"), one.index("### Screenshots"))

    def test_a_part_about_an_older_commit_is_dropped(self):
        body = merged(merged("", "m", "screenshots", "old pictures", "abc"), "m", "tests", "new tests", "def")
        self.assertNotIn("old pictures", body)

    def test_posting_a_part_again_replaces_it(self):
        body = merged(merged("", "m", "tests", "first", "abc"), "m", "tests", "second", "abc")
        self.assertNotIn("first", body)
        self.assertEqual(1, body.count("<!-- part:tests abc -->"))

    def test_a_comment_from_before_there_were_parts_is_replaced(self):
        self.assertNotIn("legacy", merged("<!-- m -->\nlegacy\n", "m", "tests", "new", "abc"))


if __name__ == "__main__":
    unittest.main()
