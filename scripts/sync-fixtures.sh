#!/usr/bin/env bash
# Copia los fixtures de datos a los recursos de cada app.
#
# `rules.json` se queda fuera a propósito: es solo para los golden tests del
# núcleo y no tiene por qué viajar en el binario de nadie.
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
