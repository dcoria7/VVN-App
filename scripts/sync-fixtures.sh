#!/usr/bin/env bash
# Copy data fixtures into each app's resources.
#
# Keep `rules.json` out of the app bundles. Only shared golden tests use it.
set -euo pipefail
root="$(cd "$(dirname "${BASH_SOURCE[0]}")/.." && pwd)"

android="$root/androidApp/src/main/assets/fixtures"
ios="$root/iosApp/VVN/Fixtures"
mkdir -p "$android" "$ios"

for dest in "$android" "$ios"; do
  rm -f "$dest"/*.json
  for f in "$root"/fixtures/*.json; do
    [ "$(basename "$f")" = "rules.json" ] && continue
    cp "$f" "$dest/"
  done
  echo "→ $(ls "$dest" | wc -l | tr -d ' ') fixtures en ${dest#"$root/"}"
done
