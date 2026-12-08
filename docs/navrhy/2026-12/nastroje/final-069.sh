#!/bin/bash
# Záverečné overenie stromu 0.69.0: brána po krokoch s počtami testov, zostavenia na Jave 17 (vydanie aj skúšobná
# kópia) a snímky obrazoviek. Všetko za sebou (Gradle beží vždy len jeden).
# Použitie: final-069.sh <pracovná kópia> <priečinok na snímky>
T="$(cd "$(dirname "$0")" && pwd)"; R="$1"; SHOTS="$2"
B="$(basename "$R")"; OUT="$T/final-$B.out"; : > "$OUT"
say() { echo "$*" >> "$OUT"; }
step() { name="$1"; shift; say "=== $name: $* ($(date +%H:%M:%S))"; "$T/gw.sh" "$R" "$@" >> "$OUT" 2>&1; rc=$?; say "--- $name exit=$rc ($(date +%H:%M:%S))"; return $rc; }
count() { # count <priečinok výsledkov> <meno> → riadok „počty <meno>: testov=N zlyhaní=N chýb=N preskočených=N“
  python3 - "$R/app/build/test-results/$1" "$2" >> "$OUT" 2>&1 <<'PY'
import glob, sys, xml.etree.ElementTree as ET
t = f = e = s = 0
for p in glob.glob(sys.argv[1] + "/*.xml"):
    r = ET.parse(p).getroot()
    t += int(r.get("tests", 0)); f += int(r.get("failures", 0)); e += int(r.get("errors", 0)); s += int(r.get("skipped", 0))
print(f"počty {sys.argv[2]}: testov={t} zlyhaní={f} chýb={e} preskočených={s}")
PY
}
say "strom: $(git -C "$R" rev-parse HEAD) $(git -C "$R" status --short | wc -l) neuložených zmien; $(grep -E '^VERSION_(NAME|CODE)' "$R/gradle.properties" | tr '\n' ' ')"
step compile :app:compileFossDebugKotlin
step unit :app:testFossDebugUnitTest --rerun; count testFossDebugUnitTest unit
step ui :app:testFossDebugUnitTest -Pui --tests 'org.fossify.gallery.ui.*'; count testFossDebugUnitTest ui
step ui-ostra :app:testFossReleaseUnitTest -Pui -Pandroid.onlyEnableUnitTestForTheTestedBuildType=false --tests 'org.fossify.gallery.ui.*'; count testFossReleaseUnitTest ui-ostra
step sphere :spherecore:test
python3 - "$R/app/spherecore/build/test-results/test" >> "$OUT" 2>&1 <<'PY'
import glob, sys, xml.etree.ElementTree as ET
t = f = 0
for p in glob.glob(sys.argv[1] + "/*.xml"):
    r = ET.parse(p).getroot(); t += int(r.get("tests", 0)); f += int(r.get("failures", 0)) + int(r.get("errors", 0))
print(f"počty sphere: testov={t} zlyhaní={f}")
PY
( cd "$R" && git status --short app/schemas | head -20 ) >> "$OUT" 2>&1; say "--- schemas (prázdne = bez zmeny) ---"
step detekt :app:detekt
step lint :app:lintFossDebug
# snímky obrazoviek z konečného stromu
rm -rf "$R/app/build/snimky"
step snimky :app:testFossDebugUnitTest -Pui -Psnimky --tests 'org.fossify.gallery.ui.ScreenshotsTest'
mkdir -p "$SHOTS" && cp "$R"/app/build/snimky/*.png "$SHOTS"/ 2>/dev/null; say "snímok: $(ls "$SHOTS" 2>/dev/null | wc -l) v $SHOTS"
# zostavenia ako na GitHube (Java 17): vydanie (nepodpísané) a skúšobná kópia
say "=== java17-vydanie ($(date +%H:%M:%S))"; "$T/ci17.sh" "$R" assembleFossRelease >> "$OUT" 2>&1; say "--- java17-vydanie exit=$? ($(date +%H:%M:%S))"
say "=== java17-kopia ($(date +%H:%M:%S))"; "$T/ci17.sh" "$R" :app:assembleFossDebug >> "$OUT" 2>&1; say "--- java17-kopia exit=$? ($(date +%H:%M:%S))"
ls -la "$R"/app/build/outputs/apk/foss/debug/*.apk >> "$OUT" 2>&1
say "=== HOTOVO $(date +%H:%M:%S)"
