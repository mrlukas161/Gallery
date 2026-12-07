#!/bin/bash
# gw.sh — spoločný Gradle pre všetkých agentov v tomto kontajneri.
#  • vždy len JEDEN beh naraz (flock) — stroj má 4 jadrá a 15 GB RAM;
#  • pri chybe sťahovania závislostí (Maven Central vracia HTTP 429 pri veľa požiadavkách) beh zopakuje;
#  • výstup ide do súboru (posledný riadok skriptu vypíše cestu a výsledok), nie do kontextu agenta.
# Použitie: gw.sh <adresár repozitára/worktree> <úlohy a prepínače gradle…>
#   napr.:  gw.sh /home/user/gallery :app:compileFossDebugKotlin
#           gw.sh "$PWD" :app:testFossDebugUnitTest --tests 'org.fossify.gallery.sync.*'
T="$(cd "$(dirname "$0")" && pwd)"
dir="$1"; shift
[ -d "$dir" ] || { echo "gw.sh: adresár $dir neexistuje"; exit 2; }
mkdir -p "$T/logs"
log="$T/logs/$(basename "$dir")-$(date +%H%M%S)-$$.log"
exec 9>"$T/gradle.lock"
echo "gw.sh: čakám na zámok (iný agent práve stavia)…" >&2
flock 9
cd "$dir" || exit 2
[ -f local.properties ] || echo "sdk.dir=/opt/android-sdk" > local.properties
rc=1
for i in 1 2 3 4 5 6 7 8; do
  ./gradlew --console=plain "$@" > "$log" 2>&1; rc=$?
  [ $rc -eq 0 ] && break
  if grep -q -E "HTTP 429|Could not (GET|HEAD)|Could not resolve|Could not download|Read timed out|Connection reset|was not found in any of the following sources" "$log"; then
    echo "gw.sh: pokus $i – chyba sťahovania závislostí, opakujem…" >&2
    sleep $((i * 15))
    continue
  fi
  break
done
grep -v -E "JAVA_TOOL_OPTIONS|_JAVA_OPTIONS" "$log" | grep -E "^e: |^w: .*deprecat|error:|FAILED|BUILD|Tests? (run|completed)|tests completed|> Task .*FAILED|What went wrong" | tail -60
echo "gw.sh: exit=$rc log=$log"
exit $rc
