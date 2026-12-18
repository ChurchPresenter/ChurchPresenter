#!/usr/bin/env python3
"""Fail when a change adds English strings without their translations.

Compares the English values/strings.xml at a base git ref with the working tree. Every key added
since the base must also be in every values-<code>/strings.xml, so a new string never ships in
English only. Keys that already existed at the base are left to check_translations.py.

Prints GitHub Actions ::error:: annotations plus a Markdown summary, and exits 1 when a new key
is missing from any locale.

Usage: python3 -I config/translations/check_new_strings.py <base-ref> [path/to/composeResources]
"""
import re
import subprocess
import sys
from pathlib import Path

ENTRY = re.compile(r'<string name="([^"]+)"[^>]*>(.*?)</string>', re.S)


def keys(text: str) -> list[str]:
    return [name for name, _ in ENTRY.findall(text)]


def base_keys(ref: str, path: Path) -> set[str]:
    result = subprocess.run(
        ["git", "show", f"{ref}:{path.as_posix()}"],
        capture_output=True, text=True, encoding="utf-8", check=False,
    )
    return set(keys(result.stdout)) if result.returncode == 0 else set()


def main() -> int:
    if len(sys.argv) < 2:
        print("usage: check_new_strings.py <base-ref> [path/to/composeResources]")
        return 2
    ref = sys.argv[1]
    root = Path(sys.argv[2] if len(sys.argv) > 2 else "strings/src/main/composeResources")
    english_path = root / "values" / "strings.xml"
    before = base_keys(ref, english_path)
    added = [k for k in keys(english_path.read_text(encoding="utf-8")) if k not in before]

    lines = ["## New strings need translations", ""]
    if not added:
        lines.append("No English strings added.")
        print("\n".join(lines))
        return 0

    gaps = {}
    for folder in sorted(root.glob("values-*")):
        path = folder / "strings.xml"
        if not path.is_file():
            continue
        present = set(keys(path.read_text(encoding="utf-8")))
        missing = [k for k in added if k not in present]
        if missing:
            gaps[folder.name] = missing
            print(f"::error file={path}::{len(missing)} new strings not translated: {', '.join(missing[:5])}")

    lines.append(f"{len(added)} English strings added: {', '.join(added[:10])}"
                 + (" …" if len(added) > 10 else ""))
    lines.append("")
    if gaps:
        lines += ["| Locale | Missing new keys |", "|---|---|"]
        lines += [f"| {name} | {', '.join(missing)} |" for name, missing in gaps.items()]
    else:
        lines.append("Every locale has them.")
    print("\n".join(lines))
    return 1 if gaps else 0


if __name__ == "__main__":
    sys.exit(main())
