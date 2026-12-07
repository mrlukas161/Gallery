# Línia SKÚŠKA — skúšobná kópia appky nesmie siahnuť na dáta ostrej appky
Kľúč línie: `skuska` · vetva: `fix068b-skuska` · pracovná kópia: /tmp/claude-0/-home-user-gallery/6d7318b2-1902-5f16-a88a-0102b2846012/scratchpad/wt/skuska (tento krok ju vytvorí z origin/rel-0.68).

Prečo: ladiaca zostava (`fossDebug`) má iné ID balíka (`sk.havrila.galeria.debug`), takže sa dá nainštalovať VEDĽA
ostrej appky a má vlastné databázy. Vedúci ju chce dať Lukášovi ako skúšobnú kópiu, aby si nové veci (Sféra,
ovládanie) vyskúšal bez rizika pre ostrú appku. Problém: automatické zálohy idú do spoločného priečinka
`Documents/Galeria+/zalohy/` (safety/AutoBackupNames.kt, AutoBackupStore.kt) a appka má prístup ku všetkým súborom.
Skúšobná kópia s prázdnymi databázami by tak čítala, dopĺňala a rotovala (mazala) zálohy OSTREJ appky — jediné
zálohy nenahraditeľných dát. To isté hrozí pri každej ladiacej zostave spustenej z Android Studia.

## Urob
1. **Vlastný priečinok záloh pre každú zostavu, ktorá nie je ostrá appka.** Ostrá appka = ID balíka presne
   `sk.havrila.galeria`. Pre ňu sa NESMIE zmeniť nič: cesta ostáva doslova `Documents/Galeria+/zalohy/` (pripni to
   testom s doslovným reťazcom). Každé iné ID balíka (napr. s príponou `.debug`) používa
   `Documents/Galeria+ skuska/zalohy/`. Čistú časť (ID balíka → názov priečinka a relatívna cesta) daj do
   AutoBackupNames (alebo vedľa) s testom; AutoBackupStore ju použije na všetkých troch miestach (dopyt do
   MediaStore, priamy priečinok, zápis). Prejdi VŠETKY miesta v balíku `safety` (AutoBackup, AutoBackupLegacy,
   AutoBackupMeta, AutoBackupHealth, AutoBackupSettings, DataSafetyUi, DbRestore, FavoritesBackup…) a over, že
   žiadne nečíta ani nezapisuje spoločný priečinok inou cestou. Texty v Nastaveniach, ktoré cestu ukazujú
   používateľovi, musia ukazovať skutočnú cestu danej zostavy.
2. **Meno ikony** ladiacej zostavy: `app/src/debug/res/values/strings.xml` `app_launcher_name` → „Galéria+ skúška"
   (over, či debug nemá ďalšie prekrytia mena v iných jazykoch alebo v manifeste).
3. **Jednorazové upozornenie v skúšobnej kópii** (len keď ID balíka nie je ostré; ostrá appka ho nikdy neuvidí):
   pri prvom otvorení hlavnej obrazovky dialóg cez `getAlertDialogBuilder` + `setupDialogStuff`, titulok
   „Skúšobná kópia", text (tykanie):
   „Toto je skúšobná kópia Galérie+. Má vlastné osoby, obľúbené, Kôš, nastavenia aj zálohy – ostrej appky sa
   nedotkne. Fotky sú však tie isté: čo tu zmažeš, zmažeš naozaj, a Kôš tejto kópie zanikne, keď ju odinštaluješ.
   Zamknuté a vylúčené priečinky tu nie sú nastavené. Spracovanie celej knižnice tu nespúšťaj, zbytočne by míňalo
   batériu – na vyskúšanie Sféry a ovládania ho netreba."
   Tlačidlo „Rozumiem", zapamätať v prefs. Logiku (ukázať / neukázať) v čistej funkcii s testom. V MainActivity
   pridaj LEN jedno volanie (súbor menia aj iné línie) tak, aby sa nebilo s uvítaním pri prvom spustení
   (najprv toto upozornenie, uvítanie až po ňom, alebo naopak — vyber, čo je v kóde jednoduchšie, a napíš to).
4. Nič iné nemeň. Žiadne zmeny správania ostrej appky — over to: `git diff` nesmie zmeniť žiadnu vetvu kódu,
   ktorá sa vykoná pri ID balíka `sk.havrila.galeria`, okrem výpočtu cesty, ktorý pre ňu vracia tú istú hodnotu.

## Overenie na konci
`:app:compileFossDebugKotlin :app:testFossDebugUnitTest :app:detekt :app:lintFossDebug` — exit=0;
`git status --short app/schemas` prázdny. Vo výsledku vypíš všetky miesta, kde appka zapisuje do spoločného
úložiska mimo fotiek (zálohy, exporty, diagnostika), a pri každom, či ho skúšobná kópia zdieľa s ostrou appkou.
