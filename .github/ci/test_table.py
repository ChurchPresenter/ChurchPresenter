"""The tests comment on a pull request: how many unit and screenshot tests ran, what failed, and
what detekt found.

    RESULTS='${{ toJson(needs) }}' python3 .github/ci/test_table.py > tests.md

Run in a workspace holding the JUnit and detekt XML the jobs uploaded. The modules that failed or left no results
are shown; the whole table is folded away. A screenshot test is one whose class is named
`*ScreenshotTest*`, the filter screenshots.yml records with. `RESULTS` says which modules were meant to
run and how their jobs ended. Never gates: the suites already decided.
"""
import glob
import json
import os
import re
import sys
import xml.etree.ElementTree as ET

from plan_ci import MODULES

REPORTS = "*/build/test-results/**/TEST-*.xml"
SCREENSHOT_CLASS = "ScreenshotTest"
SUITE_JOBS = ("app", "modules")
DETEKT_REPORTS = "*/build/reports/detekt/detekt.xml"
NAMES = {"composeApp": "App", **{directory: name for directory, name, _ in MODULES}}
HEADER = ["| Module | Unit | Screenshots | Passed | Skipped | Failed | Time |", "|---|---:|---:|---:|---:|---:|---:|"]
MAX_FAILURES = 20
MAX_FINDINGS = 30
MAX_MESSAGE = 1500


def label(module):
    return NAMES.get(module, module)


def in_order(modules):
    """The app first, then by name."""
    return sorted(modules, key=lambda m: (m != "composeApp", label(m).lower()))


def folded(lines):
    return ["", "<details><summary>Show all modules</summary>", "", *lines, "", "</details>"]


def count(number, noun):
    return f"{number} {noun}" if number == 1 else f"{number} {noun}s"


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
    """Per module directory its counts, and (module, kind, test, message) of every failed test."""
    rows, failed = {}, []
    for path in sorted(glob.glob(pattern, recursive=True)):
        try:
            root = ET.parse(path).getroot()
        except ET.ParseError:
            continue
        module = re.split(r"[/\\]", path)[0]
        row = rows.setdefault(module, empty_row())
        class_name = root.get("name", "").rsplit(".", 1)[-1]
        kind = "screenshots" if SCREENSHOT_CLASS in class_name else "unit"
        row[kind] += int(root.get("tests", 0))
        row["failed"] += int(root.get("failures", 0)) + int(root.get("errors", 0))
        row["skipped"] += int(root.get("skipped", 0))
        row["secs"] += float(root.get("time", 0))
        failed += [(module, kind, test, message) for test, message in failures(root)]
    return rows, failed


def detekt_findings(pattern=DETEKT_REPORTS):
    """(module, where, rule, message) of everything detekt found."""
    found = []
    for path in sorted(glob.glob(pattern)):
        try:
            root = ET.parse(path).getroot()
        except ET.ParseError:
            continue
        module = re.split(r"[/\\]", path)[0]
        for file in root.iter("file"):
            name = re.split(r"[/\\]", file.get("name", ""))[-1]
            for error in file.iter("error"):
                rule = error.get("source", "").removeprefix("detekt.")
                found.append((module, f"{name}:{error.get('line')}", rule, error.get("message", "")))
    return found


def expected(needs):
    """The modules this run was meant to test: the app, and every one `prepare` put in a group."""
    if not needs:
        return set()
    shards = json.loads(needs.get("prepare", {}).get("outputs", {}).get("shards") or "[]")
    return {"composeApp"}.union(*(shard["modules"].split() for shard in shards))


def unexplained(needs, tests_failed, findings):
    """The jobs that did not end well for a reason nothing else in the comment gives."""
    explained = (SUITE_JOBS if tests_failed else ()) + (("detekt",) if findings else ())
    return [job for job, ended in needs.items()
            if ended.get("result") not in ("success", "skipped") and job not in explained]


def duration(secs):
    minutes, rest = divmod(round(secs), 60)
    return f"{minutes}m {rest:02d}s" if minutes else f"{rest}s"


def passed(row):
    return row["unit"] + row["screenshots"] - row["failed"] - row["skipped"]


def cells(row):
    kinds = [str(row[kind] or "–") for kind in ("unit", "screenshots")]
    return kinds + [str(passed(row)), str(row["skipped"]), str(row["failed"]), duration(row["secs"])]


def line(module, row):
    if row is None:
        return f"| {label(module)} :x: | no results | | | | | |"
    return f"| {label(module)}{' :x:' if row['failed'] else ''} | " + " | ".join(cells(row)) + " |"


def table_cell(text):
    return " ".join(text.split()).replace("|", "\\|")


def finding_lines(findings):
    if not findings:
        return []
    out = ["", "**:x: Detekt**", "", "| Module | Where | Rule | Problem |", "|---|---|---|---|"]
    out += [f"| {label(module)} | `{where}` | {rule} | {table_cell(message)} |"
            for module, where, rule, message in findings[:MAX_FINDINGS]]
    if len(findings) > MAX_FINDINGS:
        out += ["", f"…and {len(findings) - MAX_FINDINGS} more: see the run's log."]
    return out


def and_list(parts):
    return parts[0] if len(parts) == 1 else f"{', '.join(parts[:-1])} and {parts[-1]}"


def trimmed(message):
    """The message with only this app's own frames of its stack trace."""
    kept = [text for text in message.splitlines()
            if not text.lstrip().startswith("at ") or "org.churchpresenter." in text]
    return "\n".join(kept)[:MAX_MESSAGE]


def headline(rows, total, missing, findings, needs):
    problems = []
    if total["failed"]:
        problems.append(f"{count(total['failed'], 'test')} failed")
    if missing:
        problems.append(f"{count(len(missing), 'module')} left no results")
    jobs = unexplained(needs, bool(problems), findings)
    if findings:
        problems.append(f"detekt has {count(len(findings), 'finding')}")
    if jobs:
        names = ", ".join(f"`{job}`" for job in jobs)
        problems.append(f"{names} did not finish successfully (see the run's log)")
    if problems:
        return f":x: **{and_list(problems)}**"
    clean = ", detekt clean" if needs.get("detekt", {}).get("result") == "success" else ""
    tests = count(total["unit"] + total["screenshots"], "test")
    return (f":white_check_mark: **{tests} in {count(len(rows), 'module')}:** {passed(total)} passed, "
            f"{total['skipped']} skipped, 0 failed{clean} ({duration(total['secs'])})")


def table(rows, failed, needs=None, findings=()):
    needs = needs or {}
    missing = expected(needs) - set(rows)
    out = ["<!-- test-table -->", "## Tests", ""]
    if not rows and not missing and not findings:
        return "\n".join(out + ["No test results were gathered in this run."]) + "\n"
    total = empty_row()
    for row in rows.values():
        for column in total:
            total[column] += row[column]
    total_line = "| **Total** | " + " | ".join(f"**{cell}**" for cell in cells(total)) + " |"
    lines = {module: line(module, rows.get(module)) for module in in_order(set(rows) | missing)}

    out.append(headline(rows, total, missing, findings, needs))
    wrong = [text for module, text in lines.items() if module in missing or rows[module]["failed"]]
    if wrong:
        out += ["", *HEADER, *wrong, total_line]
    for module, kind, test, message in failed[:MAX_FAILURES]:
        # Four backticks: a message may hold three of its own.
        what = "Screenshot test" if kind == "screenshots" else "Unit test"
        out += ["", f"**:x: {what}, {label(module)}:** `{test}`", "", "````", trimmed(message), "````"]
    if len(failed) > MAX_FAILURES:
        out += ["", f"…and {len(failed) - MAX_FAILURES} more: see the run's log."]
    out += finding_lines(findings)
    out += folded([*HEADER, *lines.values(), total_line, "",
                   "A dash: the module ran no tests of that kind.",
                   "Modules this change could not affect did not run and are not listed."])
    return "\n".join(out) + "\n"


if __name__ == "__main__":
    sys.stdout.write(table(*gather(), json.loads(os.environ.get("RESULTS") or "{}"), detekt_findings()))
