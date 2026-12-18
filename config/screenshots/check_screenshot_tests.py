#!/usr/bin/env python3
"""Fail when a change adds UI without screenshot tests.

Compares a base git ref with the working tree:
  - The :composables module: every public composable added since the base must be named in a
    *ScreenshotTest*.kt under composables/src/test.
  - Every feature, output, integration and app module (config/architecture/layers.properties): when
    the change adds a composable to the module's main code (private ones included, since a tab's own
    composables are shot through the tab), the change must also add or change one of that module's
    *ScreenshotTest*.kt files or committed screenshots/*.png.

Prints GitHub Actions ::error:: annotations plus a Markdown summary, and exits 1 on any gap.

Usage: python3 -I config/screenshots/check_screenshot_tests.py <base-ref>
"""
import re
import subprocess
import sys
from pathlib import Path

LAYERS = Path("config/architecture/layers.properties")
UI_LAYERS = {"feature", "output", "integration", "app"}
STRICT_MODULE = "composables"
DECLARATION = re.compile(
    r"@Composable\b(?:\s*@\w+(?:\([^)]*\))?)*\s*"
    r"((?:(?:public|internal|private|inline|actual|override)\s+)*)"
    r"fun\s+(?:[\w.<>?, ]+\.)?([A-Z]\w*)\s*\("
)


def git(*args: str) -> str:
    result = subprocess.run(["git", *args], capture_output=True, text=True, encoding="utf-8", check=False)
    return result.stdout if result.returncode == 0 else ""


def composables(text: str, public_only: bool) -> set[str]:
    return {
        name for modifiers, name in DECLARATION.findall(text)
        if not public_only or ("private" not in modifiers and "internal" not in modifiers)
    }


def main_dir(module: str) -> Path:
    return Path(module) / "src" / ("jvmMain" if module == "composeApp" else "main")


def added_composables(ref: str, module: str, public_only: bool) -> dict[str, Path]:
    source = main_dir(module)
    before = set()
    for path in git("ls-tree", "-r", "--name-only", ref, "--", source.as_posix()).splitlines():
        if path.endswith(".kt"):
            before |= composables(git("show", f"{ref}:{path}"), public_only)
    added = {}
    for path in sorted(source.rglob("*.kt")):
        for name in sorted(composables(path.read_text(encoding="utf-8"), public_only) - before):
            added[name] = path
    return added


def ui_modules() -> list[str]:
    modules = []
    for line in LAYERS.read_text(encoding="utf-8").splitlines():
        name, _, layer = line.partition("=")
        if layer.strip() in UI_LAYERS and main_dir(name.strip()).is_dir():
            modules.append(name.strip())
    return modules


def strict_gaps(ref: str) -> dict[str, Path]:
    added = added_composables(ref, STRICT_MODULE, public_only=True)
    test_dir = Path(STRICT_MODULE) / "src" / "test"
    tests = "\n".join(p.read_text(encoding="utf-8") for p in test_dir.rglob("*ScreenshotTest*.kt"))
    return {n: p for n, p in added.items() if not re.search(rf"\b{re.escape(n)}\b", tests)}


def module_gaps(ref: str) -> dict[str, list[str]]:
    base = git("merge-base", ref, "HEAD").strip() or ref
    changed = git("diff", "--name-only", base).splitlines() + git(
        "ls-files", "--others", "--exclude-standard").splitlines()
    gaps = {}
    for module in ui_modules():
        added = added_composables(ref, module, public_only=False)
        if not added:
            continue
        shot = any(
            path.startswith(f"{module}/") and (
                re.search(r"ScreenshotTest[^/]*\.kt$", path)
                or (path.startswith(f"{module}/screenshots/") and path.endswith(".png"))
            )
            for path in changed
        )
        if not shot:
            gaps[module] = sorted(added)
    return gaps


def main() -> int:
    if len(sys.argv) < 2:
        print("usage: check_screenshot_tests.py <base-ref>")
        return 2
    ref = sys.argv[1]
    strict, modules = strict_gaps(ref), module_gaps(ref)
    for name, path in strict.items():
        print(f"::error file={path}::{name} has no screenshot test under {STRICT_MODULE}/src/test")
    for module, names in modules.items():
        print(f"::error::{module} adds composables ({', '.join(names[:5])}) but no screenshot test or image")
    lines = ["## New UI needs screenshot tests", ""]
    if not strict and not modules:
        lines.append("Every new composable is covered.")
    if strict:
        lines += [f"**`:{STRICT_MODULE}`** composables with no screenshot test:", ""]
        lines += [f"- `{n}` ({p})" for n, p in strict.items()]
        lines.append("")
    if modules:
        lines += ["Modules that add composables but change no screenshot test or image:", ""]
        lines += [f"- `:{m}`: {', '.join(names)}" for m, names in modules.items()]
    print("\n".join(lines))
    return 1 if strict or modules else 0


if __name__ == "__main__":
    sys.exit(main())
