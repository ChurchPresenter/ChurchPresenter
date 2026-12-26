"""The tests comment on a pull request: per module, how many unit and how many screenshot tests ran.

    python3 .github/ci/test_table.py > tests.md

Run in a workspace holding the JUnit XML the jobs uploaded. A screenshot test is one whose class is
named `*ScreenshotTest*`, the filter screenshots.yml records with. Never gates: the suites already
decided.
"""
import glob
import re
import sys
import xml.etree.ElementTree as ET

from plan_ci import MODULES

REPORTS = "*/build/test-results/**/TEST-*.xml"
SCREENSHOT_CLASS = "ScreenshotTest"
MAX_FAILURES = 20
MAX_MESSAGE = 1500


def empty_row():
    return {"unit": 0, "screenshots": 0, "failed": 0, "skipped": 0, "secs": 0.0}


def failures(root):
    """(test, message) of every failed test in one report."""
    found = []
    for case in root.iter("testcase"):
        problem = case.find("failure")
        if problem is None:
            problem = case.find("error")
        if problem is not None:
            test = f"{case.get('classname', '').rsplit('.', 1)[-1]} > {case.get('name', '')}"
            found.append((test, (problem.text or problem.get("message") or "").strip()))
    return found


def gather(pattern=REPORTS):
    """Per module directory its counts, and (module, test, message) of every failed test."""
    rows, failed = {}, []
    for path in sorted(glob.glob(pattern, recursive=True)):
        try:
            root = ET.parse(path).getroot()
        except ET.ParseError:
            continue
        module = re.split(r"[/\\]", path)[0]
        row = rows.setdefault(module, empty_row())
        class_name = root.get("name", "").rsplit(".", 1)[-1]
        row["screenshots" if SCREENSHOT_CLASS in class_name else "unit"] += int(root.get("tests", 0))
        row["failed"] += int(root.get("failures", 0)) + int(root.get("errors", 0))
        row["skipped"] += int(root.get("skipped", 0))
        row["secs"] += float(root.get("time", 0))
        failed += [(module, test, message) for test, message in failures(root)]
    return rows, failed


def duration(secs):
    minutes, rest = divmod(round(secs), 60)
    return f"{minutes}m {rest:02d}s" if minutes else f"{rest}s"


def cells(row):
    passed = row["unit"] + row["screenshots"] - row["failed"] - row["skipped"]
    kinds = [str(row[kind] or "–") for kind in ("unit", "screenshots")]
    return kinds + [str(passed), str(row["skipped"]), str(row["failed"]), duration(row["secs"])]


def table(rows, failed):
    out = ["<!-- test-table -->", "## Tests", ""]
    if not rows:
        return "\n".join(out + ["No test results were gathered in this run."]) + "\n"
    names = {"composeApp": "App", **{directory: name for directory, name, _ in MODULES}}
    out += ["| Module | Unit | Screenshots | Passed | Skipped | Failed | Time |", "|---|---:|---:|---:|---:|---:|---:|"]
    total = empty_row()
    for module in sorted(rows, key=lambda m: (m != "composeApp", names.get(m, m).lower())):
        row = rows[module]
        mark = " :x:" if row["failed"] else ""
        out.append(f"| {names.get(module, module)}{mark} | " + " | ".join(cells(row)) + " |")
        for column in total:
            total[column] += row[column]
    out.append("| **Total** | " + " | ".join(f"**{cell}**" for cell in cells(total)) + " |")
    for module, test, message in failed[:MAX_FAILURES]:
        # Four backticks: a message may hold three of its own.
        out += ["", f"**:x: {names.get(module, module)}:** `{test}`", "", "````", message[:MAX_MESSAGE], "````"]
    if len(failed) > MAX_FAILURES:
        out += ["", f"…and {len(failed) - MAX_FAILURES} more: see the run's log."]
    out += ["", "A dash: the module ran no tests of that kind.",
            "Modules this change could not affect did not run and are not listed."]
    return "\n".join(out) + "\n"


if __name__ == "__main__":
    sys.stdout.write(table(*gather()))
