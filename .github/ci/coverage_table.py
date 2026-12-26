"""The coverage comment on a pull request: every module's six JaCoCo counters against its floor.

    ./gradlew coverageFloors -q > floors.csv
    python3 .github/ci/coverage_table.py floors.csv > coverage.md

The CSV's lines are `FLOOR,<module>,<counter>,<minimum>`, so the floor shown is the floor the
verification task enforces. The modules below a floor are shown; the whole table is folded away.
Never gates: the `jacocoTestCoverageVerification` tasks do.
"""
import glob
import math
import os
import re
import sys
import xml.etree.ElementTree as ET

from test_table import count, folded, in_order, label

REPORTS = "*/build/reports/jacoco/*/*.xml"
COUNTERS = ["INSTRUCTION", "BRANCH", "LINE", "COMPLEXITY", "METHOD", "CLASS"]
HEADER = ["| Module | " + " | ".join(c.title() for c in COUNTERS) + " |", "|---|" + "---:|" * len(COUNTERS)]


def read_floors(path):
    floors = {}
    if path and os.path.exists(path):
        with open(path) as lines:
            for text in lines:
                parts = text.strip().split(",")
                if len(parts) == 4 and parts[0] == "FLOOR":
                    floors.setdefault(parts[1], {})[parts[2]] = float(parts[3]) * 100
    return floors


def read_reports(pattern=REPORTS):
    """Per module directory, the percentage covered of each counter, from the report's own totals."""
    found = {}
    for path in glob.glob(pattern):
        try:
            root = ET.parse(path).getroot()
        except ET.ParseError:
            continue
        ratios = {}
        for counter in root.findall("counter"):
            missed, covered = int(counter.get("missed")), int(counter.get("covered"))
            if missed + covered:
                ratios[counter.get("type")] = 100 * covered / (missed + covered)
        if ratios:
            found[re.split(r"[/\\]", path)[0]] = ratios
    return found


def is_under(actual, floor):
    return actual is not None and floor is not None and actual < floor


def cell(actual, floor):
    """Rounded down, so a counter just under its floor never reads as having reached it."""
    if actual is None:
        return "–"
    if is_under(actual, floor):
        return f"**{math.floor(actual * 100) / 100:.2f}% (floor {floor:.0f}%)**"
    return f"{math.floor(actual)}%"


def table(floors, found):
    out = ["<!-- coverage-table -->", "## Coverage", ""]
    if not found:
        return "\n".join(out + ["No JaCoCo reports were produced in this run."]) + "\n"
    lines, under = {}, []
    for module in in_order(found):
        actual, floor = found[module], floors.get(module, {})
        if any(is_under(actual.get(c), floor.get(c)) for c in COUNTERS):
            under.append(module)
        mark = " :warning:" if module in under else ""
        lines[module] = f"| {label(module)}{mark} | " + " | ".join(cell(actual.get(c), floor.get(c)) for c in COUNTERS) + " |"
    if under:
        out += [f":warning: **{count(len(under), 'module')} below a coverage floor**", "", *HEADER]
        out += [lines[module] for module in under]
    elif not floors:
        out.append(f"The floors could not be read, so {count(len(found), 'module')} went unchecked here.")
    else:
        out.append(f":white_check_mark: No counter is below its floor in {count(len(found), 'module')}")
    out += folded([*HEADER, *lines.values(), "",
                   "Modules whose tests did not run in this build are not listed. The floors are enforced by the",
                   "`jacocoTestCoverageVerification` tasks, not by this table."])
    return "\n".join(out) + "\n"


if __name__ == "__main__":
    sys.stdout.write(table(read_floors(sys.argv[1] if len(sys.argv) > 1 else None), read_reports()))
