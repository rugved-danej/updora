#!/usr/bin/env bash
set -euo pipefail

# Computes the next SemVer version from Conventional Commits since the last tag.
# Usage: shared/scripts/semver.sh <current-version> [commit-range]

CURRENT="${1:-1.0.0}"
RANGE="${2:-HEAD~1..HEAD}"

# Strip optional leading v and any prerelease/build suffix for clean arithmetic
BASE="${CURRENT#v}"
BASE="${BASE%%-*}"
BASE="${BASE%%+*}"
IFS='.' read -r MAJOR MINOR PATCH <<< "$BASE"
MAJOR="${MAJOR:-0}"
MINOR="${MINOR:-0}"
PATCH="${PATCH:-0}"

MESSAGES="$(git log --format=%B "$RANGE" 2>/dev/null || true)"
if [ -z "$MESSAGES" ]; then
  echo "NONE $CURRENT"
  exit 0
fi

BUMP="NONE"
if echo "$MESSAGES" | grep -qE 'BREAKING CHANGE:|^[a-z]+(\([^)]+\))?!:'; then
  BUMP="MAJOR"
elif echo "$MESSAGES" | grep -qE '^feat(\([^)]+\))?:'; then
  BUMP="MINOR"
elif echo "$MESSAGES" | grep -qE '^(fix|perf|refactor|revert)(\([^)]+\))?:'; then
  BUMP="PATCH"
fi

case "$BUMP" in
  MAJOR) NEXT="$((MAJOR + 1)).0.0" ;;
  MINOR) NEXT="${MAJOR}.$((MINOR + 1)).0" ;;
  PATCH) NEXT="${MAJOR}.${MINOR}.$((PATCH + 1))" ;;
  NONE)  NEXT="$CURRENT" ;;
esac

echo "$BUMP $NEXT"
