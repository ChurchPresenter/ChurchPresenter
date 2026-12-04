#!/usr/bin/env python3
"""PreToolUse guard for the repo rules that have no exceptions (see AGENT.md).

Reads the hook payload on stdin and answers with a permission decision:
  deny - the action is never wanted (detekt baselines, agent attribution in commits and PRs)
  ask  - the action needs the person's say-so (allowlists, non-English strings)
Anything else passes untouched.
"""
import json
import re
import sys

ATTRIBUTION = re.compile(r"co-authored-by|generated with \[?claude|noreply@anthropic", re.IGNORECASE)
PUBLISHING = re.compile(r"\bgit\s+(commit|merge|tag)\b|\bgh\s+(pr|release|issue)\b")
BASELINE_TASK = re.compile(r"detektBaseline", re.IGNORECASE)
BASELINE_FILE = re.compile(r"(^|/)[^/]*baseline[^/]*\.xml$", re.IGNORECASE)
ALLOWLISTS = ("config/architecture/allowed-edges.txt", "config/architecture/live-safe-allowed.txt")
NON_ENGLISH_STRINGS = re.compile(r"/composeResources/values-[^/]+/")


def answer(decision, reason):
    print(json.dumps({"hookSpecificOutput": {
        "hookEventName": "PreToolUse",
        "permissionDecision": decision,
        "permissionDecisionReason": reason,
    }}))
    sys.exit(0)


def check_command(command):
    if BASELINE_TASK.search(command):
        answer("deny", "detekt baselines are never created: fix the finding in code (AGENT.md, Detekt).")
    if PUBLISHING.search(command) and ATTRIBUTION.search(command):
        answer("deny", "Commits and PRs carry no agent attribution line or trailer (AGENT.md, Commits).")


def check_path(path):
    normalized = path.replace("\\", "/")
    if BASELINE_FILE.search(normalized):
        answer("deny", "detekt baselines are never created: fix the finding in code (AGENT.md, Detekt).")
    if normalized.endswith(ALLOWLISTS):
        answer("ask", "This allowlist only shrinks. Adding a line needs the person's approval (AGENT.md).")
    if NON_ENGLISH_STRINGS.search(normalized):
        answer("ask", "Non-English strings are managed separately; edit them only when asked to translate (AGENT.md).")


def main():
    try:
        payload = json.load(sys.stdin)
    except ValueError:
        return
    tool_input = payload.get("tool_input") or {}
    if payload.get("tool_name") == "Bash":
        check_command(str(tool_input.get("command", "")))
    else:
        check_path(str(tool_input.get("file_path", "")))


main()
