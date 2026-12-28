#!/usr/bin/env bash
# Run from a synced APP checkout with Android SDK 36. No phone, GPS or network providers.
set -euo pipefail
ROOT="$(git rev-parse --show-toplevel)"
BASE=d7434bdcf92a564b13a64e6fc53e504fdc995829
OUT="${1:-$ROOT/app/build/reports/midnight-comparison}"
mkdir -p "$OUT"
OUT="$(cd "$OUT" && pwd)"
TEMP="$(mktemp -d)"
cleanup() { git -C "$ROOT" worktree remove --force "$TEMP/before" 2>/dev/null || true; rm -rf "$TEMP"; }
trap cleanup EXIT
git -C "$ROOT" worktree add --detach "$TEMP/before" "$BASE"
TEST=app/src/test/java/com/gust4av033/appcopilotomoto/MidnightCockpitCaptureTest.kt
cp "$ROOT/$TEST" "$TEMP/before/$TEST"
if [ -f "$ROOT/local.properties" ]; then cp "$ROOT/local.properties" "$TEMP/before/local.properties"; fi
for stage in before after; do
  if [ "$stage" = before ]; then dir="$TEMP/before"; else dir="$ROOT"; fi
  (cd "$dir" && bash gradlew :app:testFullDebugUnitTest --tests '*MidnightCockpitCaptureTest' --max-workers=2 --console=plain --rerun-tasks)
  mkdir -p "$OUT/$stage"
  cp "$dir"/app/build/reports/midnight-cockpit/*.png "$OUT/$stage/"
done
printf 'Comparación: %s\n' "$OUT"
