#!/usr/bin/env bash
# Stop hook.
#
# Before Claude finishes a turn, checks that the whole stack is still healthy:
#   backend/pom.xml exists        ->  cd backend && ./mvnw test -q
#   frontend/angular.json exists  ->  cd frontend && npx ng build --configuration development
#
# If either fails, prints the failure details to stderr and exits 2, which sends Claude back to fix it.
# When stop_hook_active is true this hook has already blocked once in this turn, so it exits 0 at once
# to avoid an infinite loop.
#
# The backend tests include a context-load test that needs PostgreSQL running on localhost:5432.
#
# Reads the hook event JSON from stdin.

set -u

PAYLOAD="$(cat)"
if [ "$(printf '%s' "$PAYLOAD" | jq -r '.stop_hook_active // false' 2>/dev/null)" = "true" ]; then
  exit 0
fi

ROOT="${CLAUDE_PROJECT_DIR:-$(cd "$(dirname "$0")/../.." && pwd)}"
FAILURES=""

if [ -f "$ROOT/backend/pom.xml" ]; then
  if ! OUTPUT="$(cd "$ROOT/backend" && ./mvnw test -q 2>&1)"; then
    # Maven's own lines carry the verdict; Spring's startup log does not.
    DETAILS="$(printf '%s\n' "$OUTPUT" | grep -E '^\[(ERROR|WARNING)\]|Tests run:|FAIL|Caused by:' | head -n 60)"
    [ -n "$DETAILS" ] || DETAILS="$(printf '%s\n' "$OUTPUT" | tail -n 60)"
    FAILURES="${FAILURES}
==== Backend tests failed: cd backend && ./mvnw test -q ====
${DETAILS}
"
  fi
fi

if [ -f "$ROOT/frontend/angular.json" ]; then
  if ! OUTPUT="$(cd "$ROOT/frontend" && NG_CLI_ANALYTICS=false CI=true npx ng build --configuration development 2>&1)"; then
    FAILURES="${FAILURES}
==== Frontend build failed: cd frontend && npx ng build --configuration development ====
$(printf '%s\n' "$OUTPUT" | tail -n 60)
"
  fi
fi

if [ -n "$FAILURES" ]; then
  {
    echo "NOT READY TO FINISH (final-readiness-check.sh). Fix these before stopping:"
    printf '%s\n' "$FAILURES"
    echo "If a failure is environmental (for example PostgreSQL is not running), say so plainly instead."
  } >&2
  exit 2
fi

exit 0
