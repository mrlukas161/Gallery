#!/usr/bin/env python3
"""Opravy viet v bloku 0.69.0 zoznamu zmien po záverečnej kontrole (R1–R7).

Použitie: python3 changelog-069-opravy.py <changelog.html> [--write]
Každý starý text sa musí v bloku 0.69.0 nachádzať práve raz, inak skript skončí chybou a nič nezapíše.
"""
import re
import sys

path = sys.argv[1]
write = "--write" in sys.argv[2:]
src = open(path, encoding="utf-8").read()

m = re.search(r'<div class="ver">\s*<h2><span class="v">0\.69\.0</span>.*?</div>\s*</div>', src, re.S)
assert m, "blok 0.69.0 sa nenašiel"
block = m.group(0)

R = [
    # R1 – pás po aktualizácii sa neukáže „raz“, ale kým naň človek neťukne
    ("Po aktualizácii sa raz nad lištou ukáže krátke vysvetlenie s tlačidlom „Čo je nové“.",
     "Po aktualizácii sa nad lištou ukáže krátke vysvetlenie s tlačidlami „Rozumiem“ a „Čo je nové“; "
     "po ťuknutí na ktorékoľvek z nich zmizne natrvalo."),
    # R2 – „Otvoriť Kôš“ v ⋮ albumu ostáva
    ("Kôš sa už neotvára z ponuky ⋮. Ponuka ⋮ ukazuje",
     "Na hlavnej obrazovke sa Kôš už neotvára z ponuky ⋮ (v albume v nej „Otvoriť Kôš“ ostáva). Ponuka ⋮ ukazuje"),
    # R3 – karta Hľadať, Obľúbené a pole hore
    ("<b>Karta Hľadať</b> má pole, do ktorého napíšeš osobu, miesto, text alebo predmet, a pod ním Ľudí a Miesta. "
     "Dokumenty, Špeciálne fotky a Obľúbené sú v riadku Zbierky na karte Priečinky. Pole „Hľadať v knižnici“ hore "
     "otvorí hľadanie z každej karty a po návrate ostaneš na karte, kde si bol.",
     "<b>Karta Hľadať</b> ukazuje Ľudí a Miesta; pole hore na nej napovie, čo sa dá hľadať: osoba, miesto, text "
     "alebo predmet. Dokumenty a Špeciálne fotky sú v riadku Zbierky na karte Priečinky; Obľúbené nájdeš na tej "
     "istej karte ako priečinok v mriežke, a keď v mriežke nie sú, v riadku Zbierky. Pole hore otvorí hľadanie "
     "v knižnici z každej karty a po návrate ostaneš na karte, kde si bol. Na Priečinkoch môže pole namiesto toho "
     "filtrovať priečinky – nastavíš to v Nastaveniach riadkom „Na karte Priečinky hľadať v knižnici“."),
    # R7 – úvodná karta nie je novinka, nové sú voľby, prevod a otočenie
    ("<li><span class=\"tag t-new\">NOVÉ</span> <b>Úvodná karta:</b> v Nastaveniach (riadok „Obrazovka po "
     "spustení“) si vyberieš, na ktorej karte sa appka otvorí. Kto mal ako úvodnú obrazovku Domov alebo Preskúmať, "
     "otvorí sa mu karta Hľadať. Späť ťa z inej karty najprv vráti na úvodnú kartu, až potom appka skončí. Po "
     "otočení telefónu ostane otvorená tá istá karta.</li>",
     "<li><span class=\"tag t-fix\">ZMENA</span> <b>Úvodná karta:</b> riadok „Obrazovka po spustení“ "
     "v Nastaveniach ponúka teraz karty Fotky, Priečinky, Hľadať a Viac. Kto mal ako úvodnú obrazovku Domov alebo "
     "Preskúmať, otvorí sa mu karta Hľadať; kto mal Posledné, karta Fotky. Späť ťa ako doteraz najprv vráti na "
     "úvodnú kartu, až potom appka skončí. Po otočení telefónu ostane otvorená tá istá karta (predtým skočila na "
     "úvodnú).</li>"),
    # R4 – čo povie potvrdenie pri mazaní priečinka
    ("<b>Mazanie priečinka povie presne, čo sa stane:</b> fotky a videá priamo v priečinku pôjdu do Koša, "
     "podpriečinky ostanú a zamknuté priečinky sa pri hromadnom mazaní vynechajú.",
     "<b>Mazanie priečinka maže len to, čo je priamo v ňom:</b> fotky a videá priamo v priečinku pôjdu do Koša "
     "a potvrdenie to tak aj povie (pri vypnutom Koši sa vymažú natrvalo). Podpriečinky ostanú a zamknuté "
     "priečinky sa pri hromadnom mazaní vynechajú."),
    # R5 – starý zoznam po zmene viditeľnosti (znenie podľa toho, čo naozaj robí oprava z línie brana069)
    ("Po zamknutí priečinka alebo vypnutí skrytých sa na kartách neukáže starý zoznam, ani keď sa ešte načítaval.",
     "__R5__"),
    # R6 – Vyskúšaj: Kôš je pri plnom Koši priečinkom v mriežke
    ("na Priečinkoch posuň riadok Zbierky do strán a otvor z neho Kôš;",
     "na Priečinkoch posuň riadok Zbierky do strán a otvor Kôš (je v mriežke priečinkov, a keď je prázdny, "
     "v riadku Zbierky);"),
]

R5 = None
for a in sys.argv[2:]:
    if a.startswith("--r5="):
        R5 = a[len("--r5="):]

out = block
for old, new in R:
    n = out.count(old)
    assert n == 1, f"starý text sa v bloku nachádza {n}×: {old[:70]}…"
    if new == "__R5__":
        if R5 is None:
            print("R5: znenie nezadané (--r5=…), veta ostáva bez zmeny")
            continue
        new = R5
    out = out.replace(old, new)

# kontrola párových značiek v bloku
for tag in ("li", "b", "span", "div", "ul", "h2"):
    o = len(re.findall(rf"<{tag}[ >]", out))
    c = out.count(f"</{tag}>")
    assert o == c, f"<{tag}> {o}× vs </{tag}> {c}×"

res = src[:m.start()] + out + src[m.end():]
print(f"blok: {len(block)} → {len(out)} znakov; súbor: {len(src)} → {len(res)}")
if write:
    open(path, "w", encoding="utf-8").write(res)
    print("zapísané")
else:
    sys.stdout.write("\n".join(l for l in out.splitlines() if l.strip()) + "\n")
