"""Posts a comment on a pull request, or updates the one posted before.

    python3 .github/ci/pr_comment.py --marker coverage-table coverage.md
    python3 .github/ci/pr_comment.py --marker test-table --part tests tests.md
    python3 .github/ci/pr_comment.py --marker test-table --part screenshots screenshots.md

The comment is found by the marker on its first line. With `--part` the file is one part of a comment
two workflows write, in whichever order they finish: the other part stays when it is about the same
commit, and goes when it is about an older one. Reads GITHUB_REPOSITORY, PR and, for a part, HEAD_SHA.
"""
import argparse
import json
import os
import re
import subprocess

PARTS = ("tests", "screenshots")


def part_of(body, name, sha):
    """The part [name] of [body] if it is about [sha], markers included, or an empty string."""
    found = re.search(rf"<!-- part:{name} {re.escape(sha)} -->\n.*?<!-- /part:{name} -->\n", body, re.DOTALL)
    return found.group(0) if found else ""


def merged(existing, marker, name, text, sha):
    """[existing] with [text] as its part [name], beside what the other part says about the same commit."""
    text = text.removeprefix(f"<!-- {marker} -->\n").rstrip("\n")
    written = {name: f"<!-- part:{name} {sha} -->\n{text}\n<!-- /part:{name} -->\n"}
    parts = [written.get(part) or part_of(existing, part, sha) for part in PARTS]
    return f"<!-- {marker} -->\n" + "\n".join(part for part in parts if part)


def gh(*args, body=None):
    return subprocess.run(["gh", "api", *args], input=body, text=True, check=True, capture_output=True).stdout


def main():
    parser = argparse.ArgumentParser()
    parser.add_argument("--marker", required=True)
    parser.add_argument("--part", choices=PARTS)
    parser.add_argument("file")
    args = parser.parse_args()

    comments = f"repos/{os.environ['GITHUB_REPOSITORY']}/issues"
    # One JSON object a line, whatever the page: `--paginate` alone runs the pages' arrays together.
    listed = gh(f"{comments}/{os.environ['PR']}/comments", "--paginate", "--jq", ".[] | {id, body} | tojson")
    ours = [c for c in map(json.loads, listed.splitlines()) if c["body"].startswith(f"<!-- {args.marker} -->")]
    with open(args.file) as f:
        body = f.read()
    if args.part:
        body = merged(ours[0]["body"].replace("\r\n", "\n") if ours else "", args.marker, args.part, body, os.environ["HEAD_SHA"])
    if ours:
        gh("-X", "PATCH", f"{comments}/comments/{ours[0]['id']}", "--input", "-", body=json.dumps({"body": body}))
    else:
        gh("-X", "POST", f"{comments}/{os.environ['PR']}/comments", "--input", "-", body=json.dumps({"body": body}))


if __name__ == "__main__":
    main()
