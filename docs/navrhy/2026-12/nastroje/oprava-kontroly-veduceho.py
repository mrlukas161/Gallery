import sys
R = sys.argv[1]; W = 'app/src/main/kotlin/org/fossify/gallery/'
E = [
 (W+'activities/MainActivity.kt',
  """    // Zamknutie, vylúčenie, zahrnutie či skrytie priečinka mimo hlavnej obrazovky (Nastavenia, album, skrytie na
    // Priečinkoch) nikto neohlási: podpis viditeľnosti sa porovná pri návrate a pri prepnutí karty. Vypnuté
""",
  """    // Zamknutie, vylúčenie, zahrnutie či skrytie priečinka mimo hlavnej obrazovky (Nastavenia, album) nikto
    // neohlási: podpis viditeľnosti sa porovná pri návrate a pri prepnutí karty. Skrytie priečinka na Priečinkoch
    // ohlási DirectoryAdapter cez updateDirectories a podpis sa porovná hneď. Vypnuté
"""),
 (W+'activities/main/MainScreenState.kt', "(Nastavenia, album, skrytie priečinka) nikto iný neohlási.",
  "(Nastavenia, album) nikto iný neohlási; skrytie na Priečinkoch ohlási `updateDirectories`."),
 (W+'helpers/Visibility.kt', "porovná pri návrate a pri\n         * prepnutí karty – zmenu",
  "porovná pri návrate, pri\n         * prepnutí karty a po skrytí priečinka na Priečinkoch – zmenu"),
 ('app/src/main/assets/changelog.html', "Keď priečinok zamkneš, vylúčiš alebo skryješ – aj v Nastaveniach alebo v albume – jeho fotky",
  "Keď priečinok na karte Priečinky zamkneš, vylúčiš alebo skryješ, alebo ho vylúčiš či skryješ v Nastaveniach, jeho fotky"),
 ('app/src/main/assets/changelog.html', " Po otočení telefónu ostane otvorená tá istá karta (predtým skočila na úvodnú).",
  " Po otočení telefónu ostane otvorená tá istá karta."),
 ('app/src/main/assets/changelog.html', "„Zmazať“ na priečinku Obľúbené", "„Vymazať“ (ikona koša hore) na priečinku Obľúbené"),
 ('app/src/main/assets/changelog.html', "a daj Zmazať – Kôš ostane plný", "a ťukni na kôš hore (Vymazať) – Kôš ostane plný"),
 ('app/src/main/assets/changelog.html', "nastavíš to v Nastaveniach riadkom „Na karte Priečinky hľadať v knižnici“.",
  "stačí v Nastaveniach vypnúť prepínač „Na karte Priečinky hľadať v knižnici (inak pole filtruje priečinky)“."),
]
T = {}
for p, o, n in E:
    s = T.get(p) or open(R+'/'+p, encoding='utf-8').read()
    c = s.count(o)
    if c != 1: sys.exit(f'CHYBA {p}: {c}× {o[:60]!r}')
    T[p] = s.replace(o, n)
for p, s in T.items():
    for _, _, nw in [e for e in E if e[0] == p]:
        for l in nw.split('\n'):
            if p.endswith('.kt') and len(l) > 120: sys.exit('dlhý riadok: ' + l[:60])
    open(R+'/'+p, 'w', encoding='utf-8').write(s); print('OK', p)
