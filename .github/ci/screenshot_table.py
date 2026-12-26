"""The screenshots part of the tests comment: which screenshots changed, each linked to its delta.

    IMAGES=<url of this run's folder on reg_actions> REPORT=<run url> RENDER=<step outcome> \\
        python3 .github/ci/screenshot_table.py > screenshots.md

Reads the folder reg-actions compared in: `0_diff`, `1_actual` and `2_expected`, each holding a
module's images under its own name and the app's at the root (screenshots.yml, "Gather every module's
screenshots"). A changed image is not a failure, so nothing here is marked as one.
"""
import os
import sys
from collections import Counter
from pathlib import Path
from urllib.parse import quote

from test_table import NAMES, count, in_order, label

COMPARED = "__reg__"
MAX_SHOWN = 20
MAX_UNFOLDED = 5
THUMBNAIL = 160


def images(folder):
    """Every image under [folder], by its path without the extension: a delta is a .webp of a .png."""
    return {path.relative_to(folder).with_suffix("").as_posix()
            for path in Path(folder).rglob("*") if path.suffix in (".png", ".webp")}


def compare(root=COMPARED):
    """The changed, new and removed images and how many there are now, or None when nothing was compared."""
    if not (Path(root) / "1_actual").is_dir():
        return None
    delta, actual, expected = (images(Path(root) / name) for name in ("0_diff", "1_actual", "2_expected"))
    return {"changed": delta, "new": actual - expected, "removed": expected - actual, "total": len(actual)}


def module_of(image):
    first = image.split("/")[0]
    return first if first in NAMES else "composeApp"


def links(kind, name, base):
    """The before, after and difference cells."""
    file = quote(name)
    before = f"[before]({base}/expected/{file}.png)" if kind != "new" else "–"
    after = f"[after]({base}/actual/{file}.png)" if kind != "removed" else "–"
    if kind != "changed":
        return [before, after, kind]
    delta = f"{base}/diff/{file}.webp"
    return [before, after, f'<a href="{delta}"><img src="{delta}?raw=true" width="{THUMBNAIL}" alt="difference"></a>']


def section(found, base, report, rendered=True):
    out = ["### Screenshots", ""]
    if found is None:
        return "\n".join(out + [f":warning: The screenshots were not compared: see [the run]({report})."]) + "\n"
    if not rendered:
        out += [f":warning: Some modules did not render, so this may be incomplete: see [the run]({report}).", ""]
    rows = [(kind, image) for kind in ("changed", "new", "removed") for image in found[kind]]
    if not rows:
        return "\n".join(out + [f"No change in {count(found['total'], 'screenshot')}."]) + "\n"
    parts = [f"{len(found[kind])} {kind}" for kind in ("changed", "new", "removed") if found[kind]]
    out += [f":framed_picture: **{', '.join(parts)}** of {count(found['total'], 'screenshot')}", ""]

    # reg_actions keeps an image under its bare file name, so of two that share one only one is there.
    names = Counter(image.rsplit("/", 1)[-1] for _, image in rows)
    place = {module: index for index, module in enumerate(in_order({module_of(image) for _, image in rows}))}
    rows.sort(key=lambda row: (place[module_of(row[1])], row[1]))
    lines = ["| Module | Screenshot | Before | After | Difference |", "|---|---|---|---|---|"]
    for kind, image in rows[:MAX_SHOWN]:
        name = image.rsplit("/", 1)[-1]
        cells = links(kind, name, base) if names[name] == 1 else ["", "", f"{kind}: in [the run's report]({report})"]
        lines.append(f"| {label(module_of(image))} | `{image.removeprefix(module_of(image) + '/')}` | {' | '.join(cells)} |")
    if len(rows) > MAX_SHOWN:
        lines += ["", f"…and {len(rows) - MAX_SHOWN} more: see [the run's report]({report})."]
    if len(rows) > MAX_UNFOLDED:
        lines = ["<details><summary>Show the screenshots</summary>", "", *lines, "", "</details>"]
    return "\n".join(out + lines) + "\n"


if __name__ == "__main__":
    sys.stdout.write(section(compare(), os.environ["IMAGES"], os.environ["REPORT"],
                             os.environ.get("RENDER", "success") == "success"))
