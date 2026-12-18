#!/usr/bin/env python3
"""Fail when a change adds a public composable to the :composables module without a screenshot test.

Lists the public @Composable functions (named with a capital letter, not private or internal) in
composables/src/main at a base git ref and in the working tree. Every one added since the base must
be named in a *ScreenshotTest*.kt under composables/src/test. Composables that already existed at
the base are not checked.

Prints GitHub Actions ::error:: annotations plus a Markdown summary, and exits 1 when a new
composable has no screenshot test.

Usage: python3 -I config/screenshots/check_new_composables.py <base-ref> [module-dir]
"""
import re
import subprocess
import sys
from pathlib import Path

DECLARATION = re.compile(
    r"@Composable\b(?:\s*@\w+(?:\([^)]*\))?)*\s*"
    r"((?:(?:public|internal|private|inline|actual|override)\s+)*)"
    r"fun\s+(?:[\w.<>?, ]+\.)?([A-Z]\w*)\s*\("
)


def public_composables(text: str) -> set[str]:
    return {
        name for modifiers, name in DECLARATION.findall(text)
        if "private" not in modifiers and "internal" not in modifiers
    }


def git(*args: str) -> str:
    result = subprocess.run(["git", *args], capture_output=True, text=True, encoding="utf-8", check=False)
    return result.stdout if result.returncode == 0 else ""


def main() -> int:
    if len(sys.argv) < 2:
        print("usage: check_new_composables.py <base-ref> [module-dir]")
        return 2
    ref = sys.argv[1]
    module = Path(sys.argv[2] if len(sys.argv) > 2 else "composables")
    main_dir, test_dir = module / "src" / "main", module / "src" / "test"

    before = set()
    for path in git("ls-tree", "-r", "--name-only", ref, "--", main_dir.as_posix()).split():
        if path.endswith(".kt"):
            before |= public_composables(git("show", f"{ref}:{path}"))

    added = {}
    for path in sorted(main_dir.rglob("*.kt")):
        for name in sorted(public_composables(path.read_text(encoding="utf-8")) - before):
            added[name] = path

    tests = "\n".join(p.read_text(encoding="utf-8") for p in test_dir.rglob("*ScreenshotTest*.kt"))
    missing = {n: p for n, p in added.items() if not re.search(rf"\b{re.escape(n)}\b", tests)}

    lines = ["## New composables need screenshot tests", ""]
    if not added:
        lines.append(f"No public composables added to `{module}`.")
    else:
        lines.append(f"{len(added)} public composables added: {', '.join(added)}")
        lines.append("")
        if missing:
            lines += ["| Composable | File |", "|---|---|"]
            lines += [f"| {n} | {p} |" for n, p in missing.items()]
        else:
            lines.append("Every one is in a screenshot test.")
    for name, path in missing.items():
        print(f"::error file={path}::{name} has no screenshot test (a *ScreenshotTest*.kt under {test_dir})")
    print("\n".join(lines))
    return 1 if missing else 0


if __name__ == "__main__":
    sys.exit(main())
