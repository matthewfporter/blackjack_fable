#!/usr/bin/env bash
# PreToolUse hook (matcher: Bash|Edit|Write).
#
# Blocks, with exit code 2 and an explanation on stderr:
#   1. Destructive SQL (DROP TABLE, DROP DATABASE, TRUNCATE, dropdb) aimed at the blackjack database or
#      the game_records table, in a Bash command or in text being written to a file.
#   2. Setting Hibernate's ddl-auto to create or create-drop, which wipes game history on startup:
#      in a Spring config file (application*.yml / .yaml / .properties) or anywhere in a Bash command.
#   3. Writing the blackjack_admin username unquoted into a Spring config file.
#
# Edits to files under .claude/ are exempt from check 1 so that this script and the project's skills can
# name the statements they guard against. Bash commands are never exempt.
#
# Reads the hook event JSON from stdin. Exit 0 allows the tool call.

set -u

PAYLOAD="$(cat)" python3 - <<'PY'
import json
import os
import re
import sys

try:
    event = json.loads(os.environ.get("PAYLOAD") or "{}")
except ValueError:
    sys.exit(0)  # Not a payload we understand; do not block.

tool = event.get("tool_name", "")
tool_input = event.get("tool_input") or {}
path = tool_input.get("file_path") or ""

if tool == "Bash":
    text = tool_input.get("command") or ""
elif tool == "Write":
    text = tool_input.get("content") or ""
elif tool == "Edit":
    text = tool_input.get("new_string") or ""
else:
    sys.exit(0)

is_bash = tool == "Bash"
in_claude_dir = "/.claude/" in path or path.startswith(".claude/")
is_spring_config = bool(
    re.fullmatch(r"application(-[\w.-]+)?\.(ya?ml|properties)", os.path.basename(path))
)

problems = []

# 1. Destructive SQL against the game's database or history table.
destructive_sql = re.compile(
    r"\b(drop\s+table|drop\s+database|truncate)\b[^;]*?(blackjack|game_record)"
    r"|\bdropdb\b[^;&|\n]*blackjack",
    re.IGNORECASE,
)
if is_bash or not in_claude_dir:
    match = destructive_sql.search(text)
    if match:
        statement = " ".join(match.group(0).split())[:120]
        problems.append(
            f'Destructive SQL against the Blackjack database: "{statement}".\n'
            "  This would delete game history and reset the player's balance. Do not run or write it.\n"
            "  If the user explicitly asked for this, stop and tell them the exact statement so they can\n"
            "  run it themselves; follow .claude/skills/postgres-blackjack-db/SKILL.md (back up first)."
        )

# 2. ddl-auto set to a value that drops and recreates the schema.
destructive_ddl = re.compile(
    r"ddl[-_.]?auto[\"']?\s*[:=]\s*[\"']?(create-drop|create)\b", re.IGNORECASE
)
if is_bash or is_spring_config:
    match = destructive_ddl.search(text)
    if match:
        problems.append(
            f"ddl-auto would be set to '{match.group(1)}'.\n"
            "  That makes Hibernate drop and recreate game_records on startup, erasing all history.\n"
            "  CLAUDE.md requires spring.jpa.hibernate.ddl-auto=update. Keep it at 'update'."
        )

# 3. Unquoted admin username in Spring config.
unquoted_username = re.compile(r"username\s*[:=]\s*blackjack[_-]?admin\b", re.IGNORECASE)
if is_spring_config and not is_bash:
    match = unquoted_username.search(text)
    if match:
        problems.append(
            f'Unquoted database username in {os.path.basename(path)}: "{match.group(0)}".\n'
            '  Quote the value, for example:  username: "blackjack_admin"\n'
            "  (Use application.yml for this; in a .properties file the quotes would become part of the\n"
            "  value and the login would fail.)"
        )

if problems:
    print("BLOCKED by guard-postgres-history.sh:", file=sys.stderr)
    for problem in problems:
        print(f"- {problem}", file=sys.stderr)
    sys.exit(2)

sys.exit(0)
PY
exit $?
