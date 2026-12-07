# Línia SERVER PRE PC A WEB — krok 1
Kľúč línie: `server` · vetva: `fix068b-server` · pracovná kópia: <scratchpad>/wt/server (tento krok ju vytvorí).

Oprav nálezy v <scratchpad>/zadania/nalezy-server.json (čísla 8, 31, 32, 33, 34, 35, 36, 37, 38).
- 8 (P2): PIN a odkaz s tokenom sú stále viditeľné na zamknutej obrazovke (oznámenie servera), hoci zoznam zmien
  tvrdí opak. Oznámenie musí byť na zamknutej obrazovke bez citlivého obsahu (verejná verzia bez PIN-u a odkazu).
- 31: text oznámenia „Server beží len kým ho nezastavíš" nie je pravda (server sa sám vypne po nečinnosti) — oprav text.
- 32, 33: nečinnosť počítaj len z overených požiadaviek; prebiehajúca dlhá požiadavka (veľký ZIP, video) nesmie byť
  prerušená vypnutím pre nečinnosť. Logika je v sync/ServerGuard.kt (čisté triedy s testami) a MediaServer.kt.
- 34–37: web (app/src/main/assets/gallery.html; testy app/src/test/js) — podľa poľa `fix`.
- 38: obrazovka „Fotoaparát pre PC" (pccamera/PcCameraActivity.kt) drží displej a kameru bez limitu, keď na ňu
  používateľ zabudne. Po 10 minútach bez záberu a bez požiadavky z PC na živý obraz ju šetrne ukonči
  (uvoľni kameru, zhasni FLAG_KEEP_SCREEN_ON, ukáž vysvetlenie s tlačidlom „Pokračovať"). Čistú logiku času daj
  do testovateľnej triedy (ako IdleClock).
Ku každej oprave test (Kotlin unit test alebo JS test). Na konci: celé unit testy, JS testy, detekt, commit, push.
