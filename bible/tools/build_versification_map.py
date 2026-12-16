#!/usr/bin/env python3
"""Convert STEPBible's TVTMS into the verse map the app lines differently numbered Bibles up with.

TVTMS ("Translators Versification Traditions with Methodology for Standardisation", STEPBible.org,
based on work at Tyndale House Cambridge, CC BY 4.0) says, verse by verse, which verse of its
Standard numbering a verse of a Bible in another tradition holds -- Greek, Latin, Hebrew, Slavonic
and others -- and gives the tests on the Bible's own verse counts that tell which tradition it
follows. Run it once by hand and commit the output; nothing here belongs in the Gradle build.

    python3 bible/tools/build_versification_map.py            # downloads the pinned file
    python3 bible/tools/build_versification_map.py --file /path/to/TVTMS.txt

Output: ``bible/src/main/resources/versification/tvtms-kjv.txt``

What is kept, and why (the data is cut and converted, which its licence asks us to say):

* Only the 66 books a ``.spb`` holds, and only rows that number a whole verse of the Bible being
  read. A ``.spb`` has no subverses, so a row about ``Gen.6:1!a`` cannot apply to one.
* Each verse is written in KJV numbering, which is what ``.spb`` verse codes follow, not in TVTMS's
  Standard (NRSV-based) numbering. The two differ at 2 Cor 13, 3 John 1, Rev 12:18-13:1 and Phil
  1:16-17; the Standard verse is turned into the KJV verses that hold its words, read from TVTMS's
  own English-KJV rows.
* A row of an English-KJV tradition maps a verse to itself. A verse whose rows all map it to
  itself is left out: it is what a Bible already gets without the map.

Each verse kept is one line, its rows in TVTMS's order; the first whose tests are all true wins:

    <book> <chapter>:<verse> | <tests> | <KJV verses>      (one per row; tests joined by " & ")

A test names verses as ``book.chapter:verse``; KJV verses are ``chapter:verse`` in the same book,
``book.chapter:verse`` in another, and ``chapter:0`` for a psalm's title.
"""

from __future__ import annotations

import argparse
import hashlib
import re
import sys
import urllib.request
from collections import defaultdict
from pathlib import Path

COMMIT = "5de0a47f35f0fc13dfe1430d104e5db8a4285f9c"
SHA256 = "c42cdfec1ae82d3e0c7e2f6a89d73bbed28ede4cf3fe18d5582626881e8d5c78"
FILE = (
    "Versification/TVTMS - Translators Versification Traditions with Methodology for "
    "Standardisation for Eng+Heb+Lat+Grk+Others - STEPBible.org CC BY.txt"
)
URL = f"https://raw.githubusercontent.com/STEPBible/STEPBible-Data/{COMMIT}/" + urllib.request.quote(FILE)

ROOT = Path(__file__).resolve().parent.parent.parent
OUT = ROOT / "bible/src/main/resources/versification/tvtms-kjv.txt"
KJV_COUNTS = ROOT / "bible-editor/src/main/resources/versification/kjv.txt"

BOOKS = (
    "Gen Exo Lev Num Deu Jos Jdg Rut 1Sa 2Sa 1Ki 2Ki 1Ch 2Ch Ezr Neh Est Job Psa Pro Ecc Sng Isa Jer "
    "Lam Ezk Dan Hos Jol Amo Oba Jon Mic Nam Hab Zep Hag Zec Mal Mat Mrk Luk Jhn Act Rom 1Co 2Co Gal "
    "Eph Php Col 1Th 2Th 1Ti 2Ti Tit Phm Heb Jas 1Pe 2Pe 1Jn 2Jn 3Jn Jud Rev"
).split()
BOOK_NUMBER = {name.lower(): n for n, name in enumerate(BOOKS, start=1)}
BOOK_NUMBER.update({"1sam": 9, "2sam": 10})

# Rows that move text into or out of another place rather than say what a verse holds.
SKIPPED_ACTIONS = ("CopiedFrom", "MovedFrom", "MergedNext", "MergedPrev")

REF = re.compile(r"([0-9A-Za-z]+)\.(\d+):(\d+|Title)")


def book_number(name: str) -> int | None:
    return BOOK_NUMBER.get(name.lower())


def read_tvtms(path: Path | None) -> list[str]:
    if path is None:
        with urllib.request.urlopen(URL) as response:
            data = response.read()
    else:
        data = path.read_bytes()
    digest = hashlib.sha256(data).hexdigest()
    if digest != SHA256:
        sys.exit(f"TVTMS checksum is {digest}, expected {SHA256}: a different file. Update COMMIT and SHA256 on purpose.")
    return data.decode("utf-8-sig").split("\n")


def kjv_counts() -> dict[int, list[int]]:
    counts = {}
    for line in KJV_COUNTS.read_text().splitlines():
        if line.strip() and not line.startswith("#"):
            numbers = [int(n) for n in line.split()]
            counts[numbers[0]] = numbers[1:]
    return counts


def expanded_rows(lines: list[str]) -> list[list[str]]:
    start = next(i for i, line in enumerate(lines) if line.startswith("#DataStart(Expanded)"))
    end = next(i for i, line in enumerate(lines) if line.startswith("#DataEnd(Expanded)"))
    rows = [line.rstrip("\r").split("\t") for line in lines[start + 1:end]]
    return [r for r in rows if len(r) > 8 and r[1] and r[0] != "SourceType" and not r[0].startswith("'")]


def parse_targets(text: str, book: int, counts: dict[int, list[int]]) -> list[tuple[int, int, int]] | None:
    """The whole verses a StandardRef names: `Gen.2:25`, `Act.19:40-41`, `Gen.5:32; 6:1`, `Gen.2:25-3:1`."""
    text = text.strip()
    m = re.match(r"([0-9A-Za-z]+)\.", text)
    if m:
        book = book_number(m.group(1)) or 0
        text = text[m.end():]
    if not book:
        return None
    verses: list[tuple[int, int, int]] = []
    chapter = None
    for part in re.split(r"[;,]", text):
        part = part.strip()
        prefix = re.match(r"([0-9]?[A-Za-z]+)\.", part)
        if prefix:
            book = book_number(prefix.group(1)) or 0
            if not book:
                return None
            part = part[prefix.end():]
        part = re.sub(r"(!\w+|\*[a-z]-[a-z]|[a-z](-[a-z])?)$", "", part)
        part = re.sub(r"(\d)[a-z]\b", r"\1", part)
        if not part:
            continue
        span = [p.strip() for p in part.split("-")]
        places = []
        for p in span:
            if ":" in p:
                c, v = p.split(":", 1)
                if not c.strip().isdigit():
                    return None
                chapter = int(c)
                places.append((chapter, 0 if v.strip() == "Title" else int(re.sub(r"\D.*", "", v.strip()) or 0)))
            elif chapter is not None and p.isdigit():
                places.append((chapter, int(p)))
            else:
                return None
        if len(places) == 1:
            verses.append((book, *places[0]))
            continue
        (c1, v1), (c2, v2) = places[0], places[-1]
        for c in range(c1, c2 + 1):
            first = v1 if c == c1 else 1
            last = v2 if c == c2 else counts.get(book, [])[c - 1] if c - 1 < len(counts.get(book, [])) else v1
            verses.extend((book, c, v) for v in range(first, last + 1))
    return verses


def convert_test(test: str) -> str | None:
    """One TVTMS test with its book names as numbers; None for a book a .spb cannot hold."""
    def numbered(m: re.Match) -> str:
        n = book_number(m.group(1))
        if n is None:
            raise KeyError(m.group(1))
        return f"{n}.{m.group(2)}:{m.group(3)}"

    try:
        converted = re.sub(r"([0-9A-Za-z]+)\.(\d+):(\d+|TextBeforeV1)", numbered, test.strip())
    except KeyError:
        return None
    # A test on a place a .spb cannot have (Esther's lettered chapters, `Est.A:1`) never holds.
    return None if re.search(r"[A-Za-z]\.", converted.replace("TextBeforeV1", "")) else converted


def build(lines: list[str]) -> list[str]:
    counts = kjv_counts()
    rows = expanded_rows(lines)

    # Standard -> KJV, from the rows of the English-KJV tradition.
    standard_to_kjv: dict[tuple[int, int, int], set[tuple[int, int, int]]] = defaultdict(set)
    seen_kjv = set()
    for r in rows:
        if "Eng-KJV" not in r[0] or "!" in r[1]:
            continue
        m = REF.fullmatch(r[1].strip())
        if not m or not book_number(m.group(1)) or m.group(3) == "Title":
            continue
        source = (book_number(m.group(1)), int(m.group(2)), int(m.group(3)))
        if source in seen_kjv:
            continue
        seen_kjv.add(source)
        for target in parse_targets(r[2], source[0], counts) or []:
            standard_to_kjv[target].add(source)

    def to_kjv(standard: tuple[int, int, int]) -> set[tuple[int, int, int]]:
        if standard[2] == 0:
            return {standard}
        return standard_to_kjv.get(standard) or {standard}

    rules: dict[tuple[int, int, int], list[tuple[str, list[tuple[int, int, int]]]]] = defaultdict(list)
    for r in rows:
        if "!" in r[1] or any(r[3].startswith(a) for a in SKIPPED_ACTIONS):
            continue
        m = REF.fullmatch(r[1].strip())
        if not m or not book_number(m.group(1)) or m.group(3) == "Title":
            continue
        source = (book_number(m.group(1)), int(m.group(2)), int(m.group(3)))
        tests = [convert_test(t) for t in r[8].split("&") if t.strip()]
        if not tests or any(t is None for t in tests):
            continue
        if "Eng-KJV" in r[0]:
            targets = [source]
        else:
            standard = parse_targets(r[2], source[0], counts)
            if not standard:
                continue
            targets = sorted({k for s in standard for k in to_kjv(s)})
        rules[source].append((" & ".join(tests), targets))

    out = []
    for source in sorted(rules):
        options = rules[source]
        if all(targets == [source] for _, targets in options):
            continue
        book, chapter, verse = source
        for tests, targets in options:
            written = " ".join(
                f"{c}:{v}" if b == book else f"{b}.{c}:{v}" for b, c, v in targets
            )
            out.append(f"{book} {chapter}:{verse} | {tests} | {written}")
    return out


def main() -> None:
    parser = argparse.ArgumentParser(description=__doc__.split("\n\n")[0])
    parser.add_argument("--file", type=Path, help="a downloaded copy of the TVTMS file")
    args = parser.parse_args()
    lines = build(read_tvtms(args.file))
    header = [
        "# Verse map for Bibles numbered in other traditions, in KJV numbering (what .spb codes follow).",
        "# Data: TVTMS, STEPBible.org, based on work at Tyndale House Cambridge, CC BY 4.0.",
        "# Source: https://STEPBible.github.io/STEPBible-Data  (Versification folder)",
        f"# Converted from commit {COMMIT}, sha256 {SHA256}",
        "# Changed: cut to the 66 books and whole verses, Standard numbering turned into KJV numbering,",
        "# verses that map to themselves left out. Written by bible/tools/build_versification_map.py.",
        "# Line: <book> <chapter>:<verse> | <tests> | <KJV verses>; the first line of a verse whose tests hold wins.",
    ]
    OUT.parent.mkdir(parents=True, exist_ok=True)
    OUT.write_text("\n".join(header + lines) + "\n", encoding="utf-8")
    print(f"{len(lines)} rows -> {OUT.relative_to(ROOT)} ({OUT.stat().st_size // 1024} KiB)")


if __name__ == "__main__":
    main()
