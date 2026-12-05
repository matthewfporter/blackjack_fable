#!/usr/bin/env bash
# PostToolUse hook (matcher: Edit|Write).
#
# After a file is edited, compiles the side of the stack it belongs to:
#   backend/**/*.java          ->  cd backend && ./mvnw test-compile -q
#   frontend/**/*.ts | *.html  ->  cd frontend && npx ng build --configuration development
#
# On failure, prints the compiler or build errors to stderr and exits 2 so the error is fed back and can
# be fixed straight away. Any other file exits 0 without doing anything.
#
# Reads the hook event JSON from stdin.

set -u

ROOT="${CLAUDE_PROJECT_DIR:-$(cd "$(dirname "$0")/../.." && pwd)}"
FILE="$(jq -r '.tool_input.file_path // empty' 2>/dev/null)"

[ -n "$FILE" ] || exit 0
case "$FILE" in
  /*) ;;
  *) FILE="$ROOT/$FILE" ;;
esac

fail() { # fail <what ran> <output>
  {
    echo "BUILD FAILED after editing ${FILE#"$ROOT"/}"
    echo "Command: $1"
    echo "Fix the errors below before continuing."
    echo "----"
    printf '%s\n' "$2" | tail -n 80
  } >&2
  exit 2
}

case "$FILE" in
  "$ROOT"/backend/*.java)
    [ -x "$ROOT/backend/mvnw" ] || exit 0
    OUTPUT="$(cd "$ROOT/backend" && ./mvnw test-compile -q 2>&1)" \
      || fail "cd backend && ./mvnw test-compile -q" "$OUTPUT"
    ;;
  "$ROOT"/frontend/*.ts | "$ROOT"/frontend/*.html)
    [ -f "$ROOT/frontend/angular.json" ] || exit 0
    OUTPUT="$(cd "$ROOT/frontend" && NG_CLI_ANALYTICS=false CI=true npx ng build --configuration development 2>&1)" \
      || fail "cd frontend && npx ng build --configuration development" "$OUTPUT"
    ;;
esac

exit 0
