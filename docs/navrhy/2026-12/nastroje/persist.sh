#!/bin/bash
# Uloží pracovné podklady vedúceho zo scratchpadu na vetvu plan-0.69 (scratchpad sa môže zmazať).
# Použitie: persist.sh "správa commitu"
T="$(cd "$(dirname "$0")" && pwd)"; SP="$(dirname "$T")"; P="$SP/plan-wt"; D="$P/docs/navrhy/2026-12"
mkdir -p "$D/nastroje" "$D/zlucenie" "$D/vysledok" "$D/zadania" "$D/zadania69" "$D/overenie" "$D/audit-069"
mkdir -p "$D/zadania69/kritika" "$D/siglip2" "$D/zamok" "$D/zadaniaH2" "$D/tvare-zamok" "$D/zadaniaZamok" "$D/zadaniaTvare"
cp "$SP"/zadania/*.md "$SP"/zadania/*.json "$D/zadania/" 2>/dev/null
cp "$SP"/zadania69/*.md "$D/zadania69/" 2>/dev/null
cp "$SP"/zadania69/kritika/*.md "$D/zadania69/kritika/" 2>/dev/null
# príprava SigLIP 2: správy prieskumu (<kľúč>/sprava.md → <kľúč>.md), návrh a oponentúra
for f in "$SP"/diag/siglip2/*/sprava.md; do [ -f "$f" ] && cp "$f" "$D/siglip2/$(basename "$(dirname "$f")").md"; done
cp "$SP"/diag/siglip2/*.md "$D/siglip2/" 2>/dev/null
# zadania línie H2 (SigLIP 2) a popis podkladov na testy (bez modelov)
cp "$SP"/zadaniaH2/*.md "$D/zadaniaH2/" 2>/dev/null
[ -f "$SP/h2-files/README.md" ] && cp "$SP/h2-files/README.md" "$D/zadaniaH2/h2-files-README.md"
# tváre a zamknuté priečinky (prieskum), zadania línie „zámok"
cp "$SP"/diag/tvare-zamok/*.md "$D/tvare-zamok/" 2>/dev/null
cp "$SP"/zadaniaZamok/*.md "$D/zadaniaZamok/" 2>/dev/null
# línia „tváre a zámky": doplnkové mapy, zmluva a zadania krokov
cp "$SP"/zadaniaTvare/*.md "$D/zadaniaTvare/" 2>/dev/null
# línia „zámok": mapy, návrh, oponentúry a rozhodnutia vedúceho
cp "$SP"/diag/zamok-podpriecinky/*.md "$D/zamok/" 2>/dev/null
cp "$SP"/merge/*.md "$SP"/merge/*.txt "$SP"/merge/*.html "$D/zlucenie/" 2>/dev/null
cp "$SP"/vysledok/galeria-068.html "$D/vysledok/" 2>/dev/null
cp "$SP"/workflows/*.js "$SP"/workflows/*.json "$D/nastroje/" 2>/dev/null
cp "$SP"/tools/*.sh "$SP"/tools/*.py "$D/nastroje/" 2>/dev/null
for f in "$SP"/tools/gate-*.out "$SP"/tools/ci17-*-fin*.out; do
  [ -f "$f" ] && grep -v -E "JAVA_TOOL_OPTIONS|_JAVA_OPTIONS" "$f" > "$D/overenie/$(basename "$f")"
done
cp "$SP"/diag/ui-069/*.md "$D/audit-069/" 2>/dev/null
# cesty tohto kontajnera nahradiť značkami (podklady sú vo verejnom repozitári a majú byť čitateľné aj inde)
find "$D/nastroje" "$D/zlucenie" "$D/vysledok" "$D/zadania" "$D/zadania69" "$D/overenie" "$D/audit-069" "$D/siglip2" "$D/zamok" "$D/zadaniaH2" "$D/tvare-zamok" "$D/zadaniaZamok" "$D/zadaniaTvare" -type f \
  \( -name '*.md' -o -name '*.json' -o -name '*.js' -o -name '*.sh' -o -name '*.py' -o -name '*.txt' -o -name '*.out' -o -name '*.html' \) -print0 |
  xargs -0 sed -i -E -e "s#$SP#<scratchpad>#g" \
    -e 's#/tmp/claude-0/-home-user-gallery/[0-9a-f-]{36}#<session-tmp>#g' \
    -e 's#/root/\.claude/projects/-home-user-gallery/[0-9a-f-]{36}#<session-dir>#g'
cd "$P" || exit 2
git add -A docs/navrhy/2026-12 >/dev/null 2>&1
if git diff --cached --quiet; then echo "persist: bez zmeny"; exit 0; fi
if git diff --cached -- . ":(exclude)docs/navrhy/2026-12/nastroje/persist.sh" | sed -E 's/[Nn]on[Pp]roxy[Hh]osts//g' | grep -q -i -E "@gmail|proxyHost|SIGNING_.*=.+[A-Za-z0-9]{12}"; then echo "persist: STOP – v zmenách je niečo, čo do verejného repozitára nepatrí"; git reset -q; exit 3; fi
git commit -q -m "$1

Co-Authored-By: Claude Fable 5.2 <noreply@anthropic.com>
Claude-Session: https://claude.ai/code/session_01Thkrk83GD5qsdqS5eb2nne"
for i in 1 2 3 4; do git push -q origin plan-0.69 2>&1 | tail -1; [ "$(git rev-parse HEAD)" = "$(git rev-parse origin/plan-0.69)" ] && break; sleep $((i*4)); done
git log -1 --format='persist: %h %s'; git status -sb | head -1
