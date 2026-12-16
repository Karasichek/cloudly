#!/bin/sh
# Lint only the Kotlin files that changed: staged ones by default (pre-commit hook),
# or those changed since a git ref: tools/ktlint-changed.sh origin/main
# A hook without arguments skips when ktlint is missing; an explicit run (with a ref) fails.
set -u
here=$(dirname "$0")
ktlint=
for c in "${KTLINT:-}" "$here/ktlint/ktlint" "$(command -v ktlint 2>/dev/null || true)"; do
  if [ -n "$c" ] && [ -x "$c" ]; then ktlint=$c; break; fi
done
if [ -z "$ktlint" ]; then
  echo "ktlint not found (set KTLINT or put it in tools/ktlint/ktlint)" >&2
  [ $# -eq 0 ] && exit 0
  exit 1
fi
if [ $# -gt 0 ]; then
  files=$(git diff --name-only --diff-filter=ACMR "$1" -- '*.kt' '*.kts')
else
  files=$(git diff --cached --name-only --diff-filter=ACMR -- '*.kt' '*.kts')
fi
[ -n "$files" ] || exit 0
echo "$files" | while IFS= read -r f; do [ -f "$f" ] && printf '%s\0' "$f"; done | xargs -0 "$ktlint"
