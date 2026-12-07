#!/bin/bash
# Brána 0.68: kompilácia, unit testy, dymové testy obrazoviek (Robolectric, -Pui), jadro Sféry, schémy Room, detekt, lint – po krokoch (zámok sa medzi krokmi uvoľní)
T="$(cd "$(dirname "$0")" && pwd)"; R="${1:-/home/user/gallery}"; OUT="$T/gate-$(basename "$R").out"; : > "$OUT"
step() { name="$1"; shift; echo "=== $name: $* ($(date +%H:%M:%S))" >> "$OUT"; "$T/gw.sh" "$R" "$@" >> "$OUT" 2>&1; echo "--- $name exit=$? ($(date +%H:%M:%S))" >> "$OUT"; }
step compile :app:compileFossDebugKotlin
step unit :app:testFossDebugUnitTest
step ui :app:testFossDebugUnitTest -Pui --tests 'org.fossify.gallery.ui.*'
step sphere :spherecore:test
( cd "$R" && git status --short app/schemas | head -20 ) >> "$OUT" 2>&1; echo "--- schemas (prázdne = bez zmeny) ---" >> "$OUT"
step detekt :app:detekt
step lint :app:lintFossDebug
echo "=== HOTOVO $(date +%H:%M:%S)" >> "$OUT"
