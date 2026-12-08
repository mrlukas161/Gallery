#!/bin/bash
# Overenie drobnosti vedúceho (updateDirectories → syncVisibility): najprv s úpravou (má prejsť), potom s pôvodným
# MainActivity.kt (nové testy majú zlyhať), nakoniec sa úprava vráti. Použitie: veduci-overenie.sh <pracovná kópia>
T="$(cd "$(dirname "$0")" && pwd)"; R="$1"; OUT="$T/veduci-overenie.out"; : > "$OUT"
M=app/src/main/kotlin/org/fossify/gallery/activities/MainActivity.kt
res() { python3 - "$R/app/build/test-results/testFossDebugUnitTest" "$1" >> "$OUT" 2>&1 <<'PY'
import glob, sys, xml.etree.ElementTree as ET
t = 0; bad = []
for p in sorted(glob.glob(sys.argv[1] + "/*.xml")):
    r = ET.parse(p).getroot()
    for c in r.iter("testcase"):
        t += 1
        if c.find("failure") is not None or c.find("error") is not None:
            msg = (c.find("failure") if c.find("failure") is not None else c.find("error")).get("message") or ""
            bad.append(c.get("classname").split(".")[-1] + "." + c.get("name") + " :: " + msg[:160])
print("výsledok %s: testov=%d zlyhalo=%d" % (sys.argv[2], t, len(bad)))
for b in bad: print("   ZLYHAL " + b)
PY
}
run() { "$T/gw.sh" "$R" :app:testFossDebugUnitTest -Pui --tests 'org.fossify.gallery.ui.VisibilityChangeSmokeTest' --tests 'org.fossify.gallery.conventions.MainStateThreadTest' >> "$OUT" 2>&1; echo "--- $1 exit=$? ($(date +%H:%M:%S))" >> "$OUT"; res "$1"; }
echo "=== s úpravou ($(date +%H:%M:%S))" >> "$OUT"; run s-upravou
cp "$R/$M" "$T/MainActivity.kt.veduci"
( cd "$R" && git checkout -q -- "$M" )
echo "=== bez úpravy v MainActivity (nové testy majú zlyhať) ($(date +%H:%M:%S))" >> "$OUT"; run bez-upravy
cp "$T/MainActivity.kt.veduci" "$R/$M"
( cd "$R" && git status --short ) >> "$OUT" 2>&1
echo "=== HOTOVO $(date +%H:%M:%S)" >> "$OUT"
