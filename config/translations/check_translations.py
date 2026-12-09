#!/usr/bin/env python3
"""Report translation gaps in the :strings module, without ever blocking a merge.

Compares every values-<code>/strings.xml against the English values/strings.xml and reports:
  - keys English has that the locale lacks (the app falls back to English, so this is only a gap)
  - keys the locale has that English no longer has (stale)
  - values whose %1$d / %1$s placeholders differ from English (this can crash String.format)

Prints GitHub Actions ::warning:: annotations plus a Markdown summary, and exits 1 when it finds
anything. The workflow runs it with continue-on-error, so the result is advisory.

Usage: python3 -I config/translations/check_translations.py [path/to/composeResources]
"""
import re
import sys
from collections import Counter
from pathlib import Path

ROOT = Path(sys.argv[1] if len(sys.argv) > 1 else "strings/src/main/composeResources")
ENTRY = re.compile(r'<string name="([^"]+)"[^>]*>(.*?)</string>', re.S)
PLACEHOLDER = re.compile(r"%\d+\$[sdf]|%[sdf](?![A-Za-z])")


def load(path: Path) -> dict[str, str]:
    return dict(ENTRY.findall(path.read_text(encoding="utf-8")))


def placeholders(value: str) -> Counter:
    return Counter(PLACEHOLDER.findall(value))


def main() -> int:
    english = load(ROOT / "values" / "strings.xml")
    rows, problems = [], 0
    for folder in sorted(ROOT.glob("values-*")):
        path = folder / "strings.xml"
        if not path.is_file():
            continue
        locale = load(path)
        missing = [k for k in english if k not in locale]
        stale = [k for k in locale if k not in english]
        mismatched = [
            k for k, v in locale.items()
            if k in english and placeholders(v) != placeholders(english[k])
        ]
        for k in mismatched:
            print(f"::warning file={path}::{k}: placeholders differ from English")
        if missing:
            print(f"::warning file={path}::{len(missing)} keys missing, e.g. {', '.join(missing[:3])}")
        if stale:
            print(f"::warning file={path}::{len(stale)} keys no longer in English, e.g. {', '.join(stale[:3])}")
        problems += len(missing) + len(stale) + len(mismatched)
        if missing or stale or mismatched:
            rows.append((folder.name, len(missing), len(stale), len(mismatched)))
    lines = ["## Translation gaps (advisory)", ""]
    if rows:
        lines += ["| Locale | Missing | Stale | Placeholder mismatch |", "|---|---|---|---|"]
        lines += [f"| {n} | {a} | {b} | {c} |" for n, a, b, c in rows]
    else:
        lines.append("Every locale matches English.")
    print("\n".join(lines))
    return 1 if problems else 0


if __name__ == "__main__":
    sys.exit(main())
