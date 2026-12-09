#!/usr/bin/env python3
"""Report translation gaps in the :strings module, without ever blocking a merge.

Compares every values-<code>/strings.xml against the English values/strings.xml and reports:
  - keys English has that the locale lacks (the app falls back to English, so this is only a gap)
  - keys the locale has that English no longer has (stale)
  - values whose %1$d / %1$s placeholders differ from English (this can crash String.format)
  - values that differ from English in leading or trailing whitespace
  - values identical to English, which usually means a string nobody translated (a value with no
    letters, a value under SAME_MIN_WORDS words, which is mostly names and units, and the words in
    KEEP_AS_IS are not reported)
  - values far longer than English (LONG_RATIO), which overflow the tight video wall and lower-third
    fields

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


KEEP_AS_IS = {"ndi", "api", "ok", "url", "wifi", "wi-fi", "ip", "dmx", "midi", "rtmp", "srt", "vlc"}
SAME_MIN_WORDS = 4
LONG_RATIO = 2.0
LONG_MIN = 40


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
        spacing = [
            k for k, v in locale.items()
            if k in english and (v != v.strip()) != (english[k] != english[k].strip())
        ]
        same = [
            k for k, v in locale.items()
            if k in english and v == english[k] and re.search(r"[^\W\d_]", v)
            and len(v.split()) >= SAME_MIN_WORDS and v.strip().lower() not in KEEP_AS_IS
        ]
        long = [
            k for k, v in locale.items()
            if k in english and len(english[k]) >= LONG_MIN and len(v) > LONG_RATIO * len(english[k])
        ]
        for k in spacing:
            print(f"::warning file={path}::{k}: leading or trailing whitespace differs from English")
        if same:
            print(f"::warning file={path}::{len(same)} values identical to English, e.g. {', '.join(same[:3])}")
        if long:
            print(f"::warning file={path}::{len(long)} values over {LONG_RATIO}x English length, e.g. {', '.join(long[:3])}")
        for k in mismatched:
            print(f"::warning file={path}::{k}: placeholders differ from English")
        if missing:
            print(f"::warning file={path}::{len(missing)} keys missing, e.g. {', '.join(missing[:3])}")
        if stale:
            print(f"::warning file={path}::{len(stale)} keys no longer in English, e.g. {', '.join(stale[:3])}")
        counts = (len(missing), len(stale), len(mismatched), len(spacing), len(same), len(long))
        problems += sum(counts)
        if any(counts):
            rows.append((folder.name, *counts))
    lines = ["## Translation gaps (advisory)", ""]
    if rows:
        lines += [
            "| Locale | Missing | Stale | Placeholders | Spacing | Same as English | Too long |",
            "|---|---|---|---|---|---|---|",
        ]
        lines += ["| " + " | ".join(str(c) for c in row) + " |" for row in rows]
    else:
        lines.append("Every locale matches English.")
    print("\n".join(lines))
    return 1 if problems else 0


if __name__ == "__main__":
    sys.exit(main())
