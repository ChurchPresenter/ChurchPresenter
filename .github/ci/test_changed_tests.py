"""Tests for changed_tests.py: python3 -m unittest discover -s .github/ci"""
import unittest

from changed_tests import CLASSES_PER_SHARD, MAX_SHARDS, changed_paths, shard_count, shard_groups, task_for, test_classes


def reader(files):
    return lambda path: files[path]


class TestClassesTest(unittest.TestCase):

    def test_a_module_test_is_named_by_its_package_line_and_grouped_under_its_task(self):
        path = "lower-third/src/test/kotlin/org/churchpresenter/lowerthird/LowerThirdTabTest.kt"
        groups = test_classes([path], reader({path: "package org.churchpresenter.lowerthird\n\nclass X"}))
        self.assertEqual({":lower-third:test": ["org.churchpresenter.lowerthird.LowerThirdTabTest"]}, groups)

    def test_the_package_line_wins_over_the_directory(self):
        path = "diagnostics/src/test/kotlin/org/elsewhere/HungTestReporterTest.kt"
        groups = test_classes([path], reader({path: "// header\npackage org.churchpresenter.diagnostics\n"}))
        self.assertEqual(["org.churchpresenter.diagnostics.HungTestReporterTest"], groups[":diagnostics:test"])

    def test_compose_app_tests_run_in_jvm_test(self):
        path = "composeApp/src/jvmTest/kotlin/org/churchpresenter/app/churchpresenter/MainLogicTest.kt"
        groups = test_classes([path], reader({path: "package org.churchpresenter.app.churchpresenter"}))
        self.assertEqual([":composeApp:jvmTest"], list(groups))

    def test_screenshot_suites_helpers_and_main_sources_are_left_out(self):
        paths = [
            "composeApp/src/jvmTest/kotlin/a/b/SongsTabScreenshotTest.kt",
            "lower-third/src/testFixtures/kotlin/a/b/LowerThirdTabTestSupport.kt",
            "lower-third/src/test/kotlin/a/b/LowerThirdTabTestSupport.kt",
            "songs/src/main/kotlin/a/b/SongsTest.kt",
            "README.md",
        ]
        self.assertEqual({}, test_classes(paths, reader({p: "package a.b" for p in paths})))

    def test_a_file_without_a_package_is_named_alone_and_classes_are_deduplicated(self):
        a = "live-show/src/test/kotlin/x/CueTest.kt"
        b = "live-show/src/test/kotlin/y/CueTest.kt"
        groups = test_classes([a, b], reader({a: "class CueTest", b: "class CueTest"}))
        self.assertEqual({":live-show:test": ["CueTest"]}, groups)

    def test_a_file_named_for_what_it_tests_runs_the_class_it_declares(self):
        path = "updater/src/test/kotlin/org/churchpresenter/updater/UpdateCheckerTest.kt"
        text = "package org.churchpresenter.updater\n\nclass IsNewerVersionTest {\n    class InnerTest\n}\n"
        groups = test_classes([path], reader({path: text}))
        self.assertEqual({":updater:test": ["org.churchpresenter.updater.IsNewerVersionTest"]}, groups)

    def test_every_test_class_a_file_declares_is_run(self):
        path = "qa/src/test/kotlin/org/churchpresenter/qa/QATest.kt"
        text = "package org.churchpresenter.qa\nclass QATest\ninternal class QAEdgeTest\nclass Fixture\n"
        groups = test_classes([path], reader({path: text}))
        self.assertEqual(["org.churchpresenter.qa.QAEdgeTest", "org.churchpresenter.qa.QATest"], groups[":qa:test"])

    def test_a_file_that_cannot_be_read_is_skipped(self):
        def unreadable(_):
            raise OSError("gone")
        self.assertEqual({}, test_classes(["qa/src/test/kotlin/a/QATest.kt"], unreadable))

    def test_added_modified_and_edited_renames_count_but_an_unchanged_move_does_not(self):
        name_status = "\n".join([
            "A\tqa/src/test/kotlin/a/NewTest.kt",
            "M\tqa/src/test/kotlin/a/EditedTest.kt",
            "R100\tcanvas/src/test/kotlin/a/MovedTest.kt\tcanvas-engine/src/test/kotlin/a/MovedTest.kt",
            "R087\tcanvas/src/test/kotlin/a/BothTest.kt\tcanvas-engine/src/test/kotlin/a/BothTest.kt",
        ])
        self.assertEqual(
            [
                "qa/src/test/kotlin/a/NewTest.kt",
                "qa/src/test/kotlin/a/EditedTest.kt",
                "canvas-engine/src/test/kotlin/a/BothTest.kt",
            ],
            changed_paths(name_status),
        )

    def test_only_the_source_set_that_runs_tests_maps_to_a_task(self):
        self.assertIsNone(task_for("composeApp", "test"))
        self.assertIsNone(task_for("songs", "jvmTest"))
        self.assertEqual(":songs:test", task_for("songs", "test"))


if __name__ == "__main__":
    unittest.main()


class ShardTest(unittest.TestCase):

    def test_one_shard_per_forty_classes_between_one_and_the_cap(self):
        self.assertEqual(1, shard_count(0))
        self.assertEqual(1, shard_count(CLASSES_PER_SHARD))
        self.assertEqual(2, shard_count(CLASSES_PER_SHARD + 1))
        self.assertEqual(MAX_SHARDS, shard_count(10_000))

    def test_the_shards_together_run_every_class_exactly_once_and_keep_modules_together(self):
        groups = {":a:test": [f"a.A{i}" for i in range(5)], ":b:test": [f"b.B{i}" for i in range(4)]}
        slices = [shard_groups(groups, 3, i) for i in (1, 2, 3)]
        seen = [(task, name) for part in slices for task in part for name in part[task]]
        self.assertEqual(sorted((t, n) for t in groups for n in groups[t]), sorted(seen))
        self.assertEqual(len(seen), len(set(seen)))
        self.assertEqual({":a:test": ["a.A0", "a.A1", "a.A2"]}, slices[0])

    def test_an_empty_change_gives_every_shard_nothing(self):
        self.assertEqual({}, shard_groups({}, 1, 1))
