# Koncept „Hľadanie v strede“: jedno pole, jedna mriežka výsledkov

Rel-0.68 (0.68.0, nevydaná). Len návrh, v repozitári sa nič nemenilo. Počty ťuknutí rátajú rovnako ako mapa: štart na Priečinkoch, písanie sa neráta.

## 0. Najprv zvuk Sféry (Lukášova sťažnosť, nezávislé od konceptu)

Overené znova: `sphere/SphereCaptureActivity.kt` r. 564–571 `feedback()` sa volá z `onCaptureStarted()` (r. 547) pri **každom** automaticky zachytenom bode a hrá `MediaActionSound.SHUTTER_CLICK` bez kontroly režimu zvonenia. To isté robí `pccamera/PcCameraActivity.kt` r. 384–388. Je to etapa E0 nižšie a dá sa vydať samostatne, ešte pred čímkoľvek ďalším.

## 1. Princíp

Väčšina špeciálnych obrazoviek appky robí to isté: vezme nejakú množinu fotiek (osoba, dokumenty, panorámy, spomienka, klaster z mapy, výsledok hľadania) a ukáže ju v mriežke. Dnes na to existuje 6 obrazoviek s 3 rôznymi adaptérmi a 7 kľúčmi pre počet stĺpcov.

Koncept: **jedna obrazovka „Hľadanie“** (dnešná `SearchActivity`) je univerzálna mriežka výsledkov. Čo hľadáš, určuje **dopyt = text + čipy**:

| Druh čipu | Príklad | Zdroj dát (existuje dnes) |
|---|---|---|
| Osoba | „Osoba: Peter“ | `PeopleDatabase` + `PeopleIndex.photoPersons` (už v `SmartSearch`) |
| Text na fotke / QR | „Text: faktúra“, „QR“ | `OcrDatabase`, `QrDatabase` (už v `SmartSearch`) |
| Predmet | „Predmet: mikroskop“ | `ClipSearch` (dnes len záloha, čip ho vynúti) |
| Druh | Dokumenty, Doklady, Preukazy, Snímky obrazovky, Videá, Pohyblivé fotky, Panorámy, Sféry, HDR, RAW | `DocClassifier`, `isVideoFast`, `SpecialPhoto` + `ScanCache` |
| Dátum | „2024“, „jún 2024“, „Pred rokom“, „Tento mesiac“, rozsah | dátum snímky z MediaStore (rovnako ako `Memories.loadShots`) |
| Kontext (len vstupný) | „Spomienka: Výlet 3. 8. 2025“, „Oblasť z mapy“, „Obľúbené“ | zoznam ciest cez `PathTransfer` |

Čipy sa kombinujú prienikom (osoba + 2024 + text „pas“). Prázdne pole = **návrhy hľadania** (dnešné Preskúmať): osoby, spomienky, druhy s počtami, dátumy. Pod výsledkami fotiek sú dve malé sekcie: **Priečinky** (názov sedí → náhrada dnešného filtra priečinkov lupou) a **Akcie** (napíšeš „server“, „záloha“, „kôš“, „sféra“, „aktualiz“ → riadok, ktorý otvorí príslušnú funkciu alebo vyfiltrované Nastavenia).

Výsledok: Preskúmať, Dokumenty, Špeciálne fotky, Hľadanie osôb, mriežka Spomienok/Miest a zoznam Spomienok zaniknú ako samostatné obrazovky. Ostávajú len obrazovky, ktoré nie sú „zoznam fotiek“: Ľudia a karta osoby (správa osôb a tvárí), Mapa (výber oblasti), Podobné a duplikáty + porovnávač (pracovný postup), Sféra, prehliadač, Nastavenia.

### Overené v kóde (východiská)

- `MainActivity.setupOptionsMenu()` r. 1464–1492: otvorenie lupy prepne na Priečinky (r. 1477–1482) a text filtruje len priečinky (r. 1488–1491). Pri `searchAllFilesByDefault` (Config r. 616) lupa už dnes otvára `SearchActivity` (r. 1483–1485, `launchSearchActivity()` r. 1640). Prepnutie správania je teda malá zmena.
- `SearchActivity.textChanged()` r. 131–171: názov súboru + `SmartSearch.extraPaths()` (osoba → OCR → QR → až potom CLIP), všetko cez `Visibility.isVisible()`. Jadro „hľadaj všetko“ teda už existuje, chýbajú čipy, dátumy a druhy.
- `SearchActivity` používa `MediaAdapter` + `cab_media` + `tryDeleteFiles(skipRecycleBin)` (r. 318–341), teda mazanie s možnosťou obísť Kôš. Ostatné mriežky (`MainActivity` r. 1042, `PeopleSearchActivity` r. 311, `PhotoGridActivity` r. 44, `DocsActivity` r. 140, `SpecialActivity` r. 202, `PersonActivity` r. 263) používajú `PhotoPathsAdapter` (Kôš + ConfirmationDialog, podľa pravidla appky). Univerzálna mriežka preto bude `PhotoPathsAdapter`.
- `cab_photo_paths.xml` oproti `cab_media.xml` nemá `cab_send_family`, `cab_create_shortcut`, `cab_resize`, `cab_restore_recycle_bin_files`. „Zmenšiť“ chýba zámerne (komentár v `PhotoPathsAdapter` r. 63–65: prepíše originál a zneplatní rámčeky tvárí a OCR).
- `MainPagesAdapter`: stránky 0–3 (Domov, Priečinky, Posledné, Preskúmať). `start_page` je v SharedPreferences `galeria_faces` (MainActivity r. 485–487, SettingsActivity r. 1385) – nie je to databáza, mapovanie 3 → 0 sa dá urobiť pri čítaní.
- `GeoEntity` má len `path, lat, lon, has_geo`. **Názvy miest nikde nie sú** (žiadny `Geocoder`). Hľadať „Tatry“ textom sa nedá – miesto ostane výberom na mape.
- `SpecialPhoto.Kind` = PANORAMA, MOTION, HDR, RAW; panoráma podľa XMP `GPano:` alebo pomeru strán (r. 29–32). Sféru (equirectangular) by bolo treba rozlíšiť podľa `GPano:ProjectionType` – jednoduchá úprava detektora, výsledok ide do súborovej cache `ScanCache`, nie do databázy.
- `SettingsActivity.filterSettings()` r. 909: hľadanie v Nastaveniach filtruje riadky podľa textu. Dá sa spustiť cez extra v intente → sekcia Akcie nepotrebuje vlastnú obrazovku.
- `PathTransfer.forGrid / forMap / forViewer` už rieši prenos veľkých zoznamov ciest (Spomienky, Mapa → mriežka).
- `Memories.build()` vracia `Memory(title, subtitle, paths, rank)` – karta spomienky sa dá rovno premeniť na kontextový čip.

## 2. Navigácia po zmene (cieľový stav po E5)

```
MainActivity
├─ Horná lišta (všetky stránky): pole „Hľadať fotky, osoby, text…“ → Hľadanie
│     ⋮: Sféra 360°, Nový priečinok, Otvoriť kôš, Zobraziť vylúčené…, Nastavenia, O aplikácii (ako dnes)
├─ [BN] Domov = návrhy hľadania
│     ├─ Ľudia: rad tvárí (top 8) → Hľadanie[Osoba]; „Všetci“ → Ľudia
│     ├─ Spomienky: vodorovný pás kariet → Hľadanie[Spomienka]
│     ├─ Druhy (čipy s počtom): Dokumenty, Videá, Pohyblivé fotky, Panorámy, Sféry, Snímky obrazovky → Hľadanie[Druh]
│     ├─ Kedy: Pred rokom, Tento mesiac, roky → Hľadanie[Dátum]
│     ├─ Karta „Podobné a duplikáty“ → CompareListActivity (bez zmeny)
│     ├─ Rýchlo: Fotoaparát, Sféra, Miesta (mapa), Obľúbené, Kôš
│     └─ Riadok stavu spracovania knižnice (ako dnes)
├─ [BN] Priečinky (bez zmeny)
└─ [BN] Posledné (bez zmeny; neskôr môže byť Hľadanie bez čipov, pozri slabiny)

Hľadanie (SearchActivity) – šípka späť vľavo hore, pole, rad čipov, jedna mriežka PhotoPathsAdapter
├─ prázdne pole a žiadny čip → tie isté návrhy ako Domov (jeden kód, dva miesta)
├─ výsledky: [Priečinky] riadky (len viditeľné, nezamknuté) → MediaActivity
│            [Fotky] mriežka → ViewPagerActivity (listuje len vo výsledkoch, PathTransfer.forViewer)
│            [Akcie] Server pre PC, Fotoaparát pre PC, Prepojiť telefón, Zálohovať osoby, Kôš, Sféra,
│                    Skontrolovať aktualizácie, „Nastavenia: <slovo>“ → SettingsActivity s vyfiltrovaným zoznamom
├─ ⋮: Zobraziť na mape (výsledky → MapActivity), Zoradiť, Zobraziť názvy súborov
└─ podrž = výber, CAB cab_photo_paths (doplnený o Poslať do prepojeného telefónu a Vytvoriť odkaz)

Ľudia → osoba → karta osoby (správa tvárí ostáva); ikona „Hľadať osoby“ → Hľadanie[Osoba?]
Mapa → klaster → Hľadanie[Oblasť z mapy] (namiesto PhotoGridActivity); 1 fotka → prehliadač
```

## 3. Etapy

Každá etapa je samostatne vydateľná. Pravidlo: staré vstupy sa najprv **presmerujú**, až o etapu neskôr sa staré obrazovky zmažú. Žiadna etapa nemení schému Room databáz (faces, ocr, qr, geo, clip, gallery). Nové hodnoty sú len v SharedPreferences alebo v súborovej cache.

Overovanie tu (bez telefónu): `./gradlew :app:compileFossDebugKotlin` (ak je v prostredí Android SDK, pozri úlohu „Lokálna kompilácia v cloude“), `./gradlew :app:testFossDebugUnitTest`, `./gradlew :app:lintFossDebug` (chýbajúce reťazce, layouty, nepoužité zdroje), grep kontroly (žiadne `AlertDialog.Builder(` mimo vzoru, každá nová activity volá `setupEdgeToEdge` a `updateTextColors`, každé `startActivity` na zmazanú triedu zmizlo z kódu aj manifestu).

### E0 – Zvuk spúšte rešpektuje tichý režim (U1) – S, riziko nízke

- **Zmena:** nový pomocník `helpers/ShutterSound.kt` s čistou funkciou `shouldPlay(ringerMode, mustPlayBySystem, userEnabled, isAutoPoint)`. Zvuk len pri `RINGER_MODE_NORMAL` a zapnutom prepínači, alebo vždy, keď `MediaActionSound.mustPlayShutterSound()` (API 33+) vráti true. Pri automatických bodoch Sféry len haptika. Cvaknutie ostane pri prvej spúšti a pri „Hotovo“. Nový prepínač „Zvuk spúšte“ v Nastaveniach → Galéria+ (predvolene zapnutý, ale stále podlieha tichému režimu).
- **Súbory:** `sphere/SphereCaptureActivity.kt` (`feedback()`), `pccamera/PcCameraActivity.kt` (`onShutter()`), `helpers/ShutterSound.kt`, `helpers/Config.kt`, `SettingsActivity.kt` + `activity_settings.xml`, `values*/strings*.xml`.
- **Overiteľné tu:** kompilácia, unit test `ShutterSoundTest` (tabuľka režim × povinnosť × prepínač × automatický bod).
- **Až na telefóne:** Xiaomi 15 a POCO F8 v tichom aj vibračnom režime: Sféra necvaká pri bodoch, Fotoaparát pre PC necvaká, v normálnom režime cvaká.

### E1 – Jadro dopytu bez zmeny UI – M, riziko nízke

- **Zmena:** nový balík `search/`. Čisté triedy bez Androidu: `SearchQuery` (text + zoznam čipov), `QueryParser` (rozpozná „2024“, „jún 2024“, „pred rokom“, „dnes“, „včera“, „video“, „dokument“, „doklad“, „preukaz“, „screenshot“, „panoráma“, „sféra“, „pohyblivá“ a navrhne čipy), `ResultCombiner` (prienik množín, poradie podľa dátumu), `ActionRegistry` (kľúčové slová → akcia, napr. „server“ → Server pre PC). Androidová vrstva `SearchSources` len obalí existujúce `SmartSearch`, `DocClassifier`, `SpecialPhoto.ScanCache`, MediaStore a `Visibility`. `SmartSearch.extraPaths()` ostáva nezmenený, nové hľadanie ho volá.
- **Súbory:** nové `app/src/main/kotlin/org/fossify/gallery/search/*.kt`, testy `app/src/test/kotlin/org/fossify/gallery/search/*Test.kt`. Detektor sféry: `helpers/SpecialPhoto.kt` (nový druh `SPHERE` podľa `GPano:ProjectionType` = equirectangular, uloží sa do súborovej cache).
- **Overiteľné tu:** všetko. Unit testy parsera (slovenské tvary mesiacov, „pes a mačka“ nesmie vyrobiť čip osoby – nadväzuje na `SearchTermsTest`), kombinácie čipov, registra akcií, a že výsledok vždy prechádza filtrom viditeľnosti (`VisibilityRules` sú testovateľné, `VisibilityRulesTest` existuje).
- **Až na telefóne:** nič viditeľné, len rýchlosť zdrojov na reálnej knižnici (meria sa v E2).

### E2 – Hľadanie s čipmi a jednou mriežkou – L, riziko stredné

- **Zmena:** `SearchActivity` dostane rad čipov pod poľom (Material `Chip`, knižnica je už v projekte cez Fossify commons) a návrhy pri prázdnom poli. Mriežka prejde z `MediaAdapter` na `PhotoPathsAdapter`, takže mazanie ide do Koša s ConfirmationDialog ako všade inde. Aby nič nezmizlo, do `cab_photo_paths.xml` a `PhotoPathsAdapter` pribudne **Poslať do prepojeného telefónu** a **Vytvoriť odkaz** (tým ich získajú aj Posledné, Dokumenty, karta osoby, U4). „Zmenšiť“ a „Obnoviť z koša“ v tejto mriežke nebudú (Zmenšiť je v prehliadači ⋮, Kôš je samostatný priečinok). Pod mriežkou budú sekcie Priečinky a Akcie. Akcia „Nastavenia: <slovo>“ otvorí `SettingsActivity` s extra `settings_query`, ktoré predvyplní existujúce `filterSettings()`. Jeden kľúč stĺpcov `search_columns` (už ho používa PeopleSearch). Druhy Pohyblivé fotky, Panorámy, Sféry, HDR a RAW čítajú cache `SpecialPhoto`. Ak cache nie je úplná, čip ukáže „Kontrolujem N/M“ a doskenuje len kým je obrazovka otvorená (rovnako ako dnes `SpecialActivity`, nič nebeží na pozadí).
- **Súbory:** `activities/SearchActivity.kt`, `layout/activity_search.xml`, nový `layout/item_search_section.xml`, `menu/menu_search.xml`, `menu/cab_photo_paths.xml`, `adapters/PhotoPathsAdapter.kt`, `SettingsActivity.kt` (čítanie extra), `values*/strings*.xml`.
- **Vstupy sa nemenia:** do Hľadania sa ide tými istými cestami ako dnes, len vie viac.
- **Overiteľné tu:** kompilácia, lint layoutov, unit testy z E1, grep, že `SearchActivity` už nevolá `tryDeleteFiles(..., skipRecycleBin)`.
- **Až na telefóne:** rýchlosť písania pri ~50 tis. fotkách (debounce 150 ms, generácia dopytu už existuje), vzhľad čipov v svetlej aj tmavej téme, CAB v novej mriežke, prehliadač listuje len vo výsledkoch, zamknutý priečinok sa neukáže ani v sekcii Priečinky.

### E3 – Všetky hľadania vedú do jedného – M, riziko stredné (mení zvyk)

- **Zmena:**
  - Lupa v hornej lište MainActivity na **všetkých** stránkach otvorí Hľadanie a už nepreskakuje na Priečinky. Filter priečinkov nahradí sekcia Priečinky vo výsledkoch. Riadok `searchAllFilesByDefault` v Nastaveniach sa obráti na „Lupa na Priečinkoch len filtruje priečinky“ (predvolene vypnuté). Kto si zvykol filtrovať, zapne si ho a nič nestratí.
  - Pole na Domove a karta „Hľadať čokoľvek“ → Hľadanie (už dnes).
  - Ikona „Hľadať osoby“ v Ľuďoch → Hľadanie s otvoreným výberom osôb.
  - Dlaždica a karta Dokumenty → Hľadanie[Druh: Dokumenty] s podčipmi Doklady, Preukazy, Snímky obrazovky (náhrada filtra `DocsActivity`).
  - Karta Špeciálne fotky → Hľadanie[Druhy: Pohyblivé fotky, Panorámy, Sféry, HDR, RAW].
  - PeopleSearch mal prepínač „A / ALEBO“ medzi menami a rozsah dátumov: v Hľadaní je viac čipov osôb predvolene „všetci spolu“, ťuknutím na čip sa dá prepnúť na „ktokoľvek z nich“. Dátum od–do je čip „Dátum“ s dialógom cez `getAlertDialogBuilder` + `setupDialogStuff` (nie systémový DatePickerDialog, U9). Prepínač „len s QR“ = čip QR. „Zobraziť na mape“ = ⋮ v Hľadaní.
  - Staré `DocsActivity`, `SpecialActivity`, `PeopleSearchActivity` ostávajú v kóde a manifeste, len na ne nič neodkazuje (záchrana na jedno vydanie).
- **Súbory:** `MainActivity.kt` (`setupOptionsMenu`, `setupHomePage`, `setupExplorePage`), `PeopleActivity.kt`, `menu/menu_main.xml` (text nápovedy), `SettingsActivity.kt` + `activity_settings.xml`, `strings*.xml`.
- **Overiteľné tu:** kompilácia, grep, že `DocsActivity::class`, `SpecialActivity::class` a `PeopleSearchActivity::class` sa už nikde nespúšťajú.
- **Až na telefóne:** že Lukáš nájde dokumenty, panorámy a hľadanie osôb tam, kde ich čaká (Domov a Ľudia). Nápoveda v poli.

### E4 – Spomienky a Mapa ukazujú výsledky v Hľadaní – M, riziko nízke až stredné

- **Zmena:** ťuk na spomienku (karta Domova aj zoznam Spomienok) → Hľadanie s kontextovým čipom „Spomienka: <názov> · <podtitul>“. Tým sa opraví „Fotiek: N“ bez názvu. Klaster na Mape → Hľadanie[Oblasť z mapy] cez `PathTransfer.forGrid`. Kontextový čip sa dá kombinovať s textom alebo osobou („Výlet 2025“ + „Peter“). ⋮ Zobraziť na mape vo výsledkoch → `MapActivity` cez `PathTransfer.forMap` (rovnako ako dnes PeopleSearch). `PhotoGridActivity` ostáva v kóde nepoužitá.
- **Súbory:** `MemoriesActivity.kt`/`MemoriesAdapter.kt`, `MainActivity.kt` (karta spomienky), `MapActivity.kt`, `SearchActivity.kt`, `AndroidManifest.xml` (parent `MapActivity` = MainActivity, U18).
- **Overiteľné tu:** kompilácia, unit test kontextového čipu (prienik so zoznamom ciest, prázdny kontext = žiadne fotky, nie všetky).
- **Až na telefóne:** klaster so ~4800 fotkami (predtým pád `TransactionTooLargeException`, preto `PathTransfer`), šípka späť vráti na mapu.

### E5 – Domov = návrhy hľadania, Preskúmať zaniká – L, riziko stredné až vysoké

- **Zmena:** `page_home.xml` sa prestaví podľa kap. 2 (pole, Ľudia, Spomienky ako pás, Druhy s počtami z dnešného `refreshExploreCounts()`, Kedy, Podobné a duplikáty, Rýchlo, riadok stavu). Návrhy v Hľadaní pri prázdnom poli používajú ten istý komponent. Zoznam priečinkov a vlastné zoradenie FolderSort z Domova zmiznú (Priečinky sú na vlastnej karte, jedno zoradenie, U3). Spodná lišta bude mať 3 položky: Domov, Priečinky, Posledné. `start_page` = 3 (Preskúmať) sa pri čítaní mapuje na 0 (Domov), uložená hodnota sa neprepisuje. Voľba obrazovky po spustení bude mať 3 položky. Emoji na Domove nahradia vektorové ikony (U20). `MemoriesActivity` ostane v kóde ešte jedno vydanie, ale nič na ňu neodkazuje (všetky spomienky sú v páse na Domove, je ich najviac ~15).
- **Súbory:** `layout/page_home.xml`, `layout/page_explore.xml` (prestane sa používať), `layout/activity_main.xml`, `menu/menu_bottom_nav.xml`, `adapters/MainPagesAdapter.kt`, `MainActivity.kt` (`setupPages`, `setupHomePage`, `setupExplorePage`, `refreshHome`, `refreshExploreCounts`, `onPageSelected`, r. 408–500 a 546–940), `SettingsActivity.kt` (`setupStartPage` r. 1381–1410), nový `views/SearchSuggestionsView.kt` (zdieľaný s SearchActivity), `strings*.xml`.
- **Overiteľné tu:** kompilácia (view-binding odhalí každú stratenú referenciu `binding.pageExplore.*`), lint layoutov, unit test mapovania `start_page` 0..3 → 0..2.
- **Až na telefóne:** prvé spustenie po aktualizácii s uloženým `start_page` = 3, plynulosť Domova pri počítaní počtov, výber súboru pre inú appku (`mIsThirdPartyIntent`, bez spodnej lišty) funguje ako predtým.

### E6 – Upratanie zbytočných obrazoviek – M, riziko nízke

- **Zmena:** zmazať `DocsActivity`, `SpecialActivity`, `PeopleSearchActivity`, `PhotoGridActivity`, `MemoriesActivity` (vrátane `MemoriesAdapter`, ak ho nepoužije pás na Domove), `page_explore.xml`, `activity_docs.xml`, `activity_people_search.xml`, `activity_photo_grid.xml`, `menu_docs.xml`, `menu_people_search.xml`, záznamy v manifeste, nepoužité reťazce. Kľúče `docs_columns`, `special_columns`, `grid_columns` sa prestanú čítať, ostanú v prefs ako mŕtve hodnoty bez vplyvu. Sú to neexportované aktivity, žiadny odkaz na ploche ani widget na ne nemieri (widget a odkazy vedú na `MediaActivity` a `ViewPagerActivity`).
- **Overiteľné tu:** kompilácia, `lintFossDebug` (UnusedResources), grep na názvy tried v `res/` a manifeste.
- **Až na telefóne:** rýchly prechod všetkých vstupov z kap. 2.

## 4. Tabuľka ťuknutí pred a po (cieľový stav po E5, štart na Priečinkoch)

| Úloha | Pred | Po | Ako po |
|---|---|---|---|
| Fotky osoby X | 3 | 1 | pole v lište + meno, výsledky hneď (SmartSearch osoby) |
| Doklad / text na fotke | 2 | 1 | pole + text (alebo Domov → čip Dokumenty = 2) |
| Predmet „mikroskop“ | 2 | 1 | pole + slovo; ak presná zhoda prebije predmet, ťuk na čip „Predmet“ = 2 |
| Fotky z miesta na mape | 4 | 4 | Domov → Miesta → klaster → fotka (bez zisku, mapa ostáva) |
| Spomienky | 3 | 2 | Domov → karta v páse (výsledky už s názvom spomienky) |
| Nájsť a zmazať duplikáty | 5 | 5 | Domov → Podobné a duplikáty → podrž → Ponechať najlepšiu → potvrdiť (bez zmeny) |
| Označiť neznáme tváre | 7 | 7 | koncept sa jej nedotýka (Ľudia → Označiť tváre …) |
| Obnoviť fotku z Koša | 5 | 5 | Domov → Rýchlo: Kôš → podrž → ⋮ → Obnoviť (alebo pole + „kôš“ → akcia …); cez priečinok Kôš 4 ako dnes |
| Obľúbené | 2 | 2 | Domov → Rýchlo: Obľúbené; priečinok Obľúbené 1 ako dnes |
| Poslať do prepojeného telefónu | 4 | 4 | priečinok → fotka → ⋮ → Poslať; nové: aj z výberu vo výsledkoch, v Posledných a na karte osoby. Párovanie 6–8 → 3 (pole + „prepojiť“ → akcia → QR) |
| Spustiť Server pre PC | 3 | 2 | pole + „server“ → akcia |
| Spustiť Fotoaparát pre PC | 4 | 3 | pole + „fotoaparát pre pc“ → akcia → Spustiť server |
| Spracovanie knižnice a stav | 2 | 2 | Domov → riadok stavu (bez zmeny) |
| Odfotiť Sféru a pozrieť ju | 5 | 5 | ⋮ alebo Domov → Sféra → spúšť → Hotovo → Zobraziť; neskôr Domov → čip Sféry → fotka → ikona = 4 (dnes cez priečinok 3) |
| Záloha osôb | 4 | 3 | pole + „záloha“ → akcia „Nastavenia: záloha“ → Zálohovať teraz |
| Zamknúť priečinok | 4 | 4 | bez zmeny |
| Vylúčiť priečinok | 4 | 4 | bez zmeny |
| Zoradenie / veľkosť mriežky | 3 | 3 | bez zmeny, ale už jedno zoradenie priečinkov a jeden kľúč stĺpcov pre všetky výsledky |
| Skontrolovať aktualizáciu | 4 | 3 | pole + „aktualiz“ → akcia → potvrdiť |

Súčet 19 úloh: 70 → 61. Zisk je sústredený v hľadaní a v „schovaných“ funkciách. Pri správe (zamykanie, tváre, duplikáty) koncept nič neskracuje.

## 5. Obrazovky a prvky, ktoré zaniknú alebo sa zlúčia

| Dnes | Po | Etapa |
|---|---|---|
| Stránka Preskúmať (`page_explore`) | návrhy na Domove a v prázdnom Hľadaní | E5 |
| `DocsActivity` (Dokumenty, vlastné pole a filter) | Hľadanie[Dokumenty] + podčipy | E3 → zmazanie E6 |
| `SpecialActivity` (Špeciálne fotky) | Hľadanie[Pohyblivé fotky / Panorámy / Sféry / HDR / RAW] | E3 → E6 |
| `PeopleSearchActivity` (Hľadanie osôb) | Hľadanie s čipmi osôb, dátumu a QR | E3 → E6 |
| `PhotoGridActivity` (mriežka Spomienok a Miest) | Hľadanie s kontextovým čipom | E4 → E6 |
| `MemoriesActivity` (zoznam Spomienok) | pás Spomienok na Domove | E5 → E6 |
| Lupa v MainActivity ako filter priečinkov | sekcia Priečinky vo výsledkoch (voliteľne starý filter) | E3 |
| Pole na Domove (tlačidlo), karta „Hľadať čokoľvek“, odkaz „Prepnúť na vyhľadávanie súborov…“ | jedno pole | E3, E5 |
| Zoznam priečinkov a FolderSort na Domove | stránka Priečinky | E5 |
| 4 → 3 položky spodnej lišty | Domov, Priečinky, Posledné | E5 |
| Kľúče stĺpcov `docs_columns`, `special_columns`, `grid_columns`, `search_columns` | jeden `search_columns` | E2–E6 |

Počet obrazoviek: 36 → 31 aktivít plus o jednu stránku hlavnej obrazovky menej. Ostáva: Ľudia, karta osoby, Označiť tváre, Mapa, Podobné a duplikáty, porovnávač, Sféra (snímanie a prezeranie), prehliadače, Nastavenia a ostatné.

## 6. Slabiny konceptu (úprimne)

1. **Miesta textom nenájdeš.** `geo.db` má len súradnice. Hľadať „Tatry“ by vyžadovalo reverzné geokódovanie (`Geocoder` ide na väčšine telefónov cez sieť a Google, to je proti duchu appky) alebo veľkú offline databázu obcí. Miesta preto ostávajú mapou, teda samostatnou obrazovkou, a úloha „fotky z miesta“ sa neskráti.
2. **Stojí to na kvalite hľadania.** Keď je hľadanie stredobod appky, každé zlyhanie bolí viac. Hľadanie predmetov (CLIP) dnes nenájde „mikroskop“ (samostatná úloha). Prázdny výsledok musí jasne povedať, či nič nie je, alebo sa knižnica ešte nespracovala (U16). Inak koncept zhorší dojem.
3. **Prekliky sa menia na písanie.** Pre Lukáša je to rýchlejšie. Manželka, ktorá skôr ťuká než píše, sa spolieha na návrhy a čipy. Ak sú zlé, je na tom horšie než dnes s dlaždicami.
4. **Nie všetko je hľadanie.** Duplikáty, tváre, Kôš, zamykanie, Server pre PC či zálohy sa do mriežky výsledkov nezmestia. Sekcia „Akcie“ je pomôcka v štýle spúšťača appiek, nie skutočné zjednotenie. Nastavenia ostávajú dlhým zvitkom (U6), mazanie má stále štyri cesty (U5), tváre majú stále štyri názvy (U10) a prehliadač má akcie trikrát (U12). Treba to doplniť iným konceptom (napr. „Minimálny zásah“, etapy E3, E5, E7, E8).
5. **Strata špecifických ovládaní.** Prepínač A/ALEBO z Hľadania osôb sa mení na skrytejšie ťuknutie na čip. Filter druhov v Dokumentoch sa mení na podčipy. Výsledky hľadania prídu o delenie podľa dátumu, ktoré dnes robí `MediaFetcher.groupMedia()` v `MediaAdapter` (`PhotoPathsAdapter` ho nemá, dalo by sa doplniť len ako hlavičky). Vo výbere vo výsledkoch prestane byť „Zmenšiť“ (ostane v prehliadači).
6. **Výkon.** `SearchActivity` dnes načíta všetky médiá (`GetMediaAsynctask showAll`) a pri každom písmene volá štyri databázy. Filtre dátumov a druhov k tomu pridajú MediaStore a cache `SpecialPhoto`. Kým nie je cache úplná, čip Panorámy alebo Sféry musí skenovať, kým je obrazovka otvorená. Pri prvom použití to môže trvať minúty (ako dnes v Špeciálnych).
7. **E5 je drahá a riziková.** `MainActivity` má 2776 riadkov a stránky sú napevno v `activity_main.xml` (komentár v `MainPagesAdapter`). Prestavba Domova a odobratie stránky zasahuje do `setupPages`, `onPageSelected`, menu a štartovacej stránky naraz. Bez telefónu sa overí len to, že sa to skompiluje.
8. **Zmena zvyku pri lupe.** Kto lupou filtroval priečinky, dostane novú obrazovku. Náhrada (sekcia Priečinky a voliteľný starý režim) existuje, ale prvé stretnutie zaskočí.
9. **Jedna obrazovka, veľa režimov.** Hľadanie s kontextom spomienky, oblasti z mapy, druhu a osoby je jedna trieda. Riziko je, že sa z nej stane ďalší „MainActivity“ s mnohými vetvami. Preto treba logiku dopytu (E1) držať mimo activity a pokryť testami.
10. **Posledné ostávajú zvlášť.** Konceptuálne sú to „Hľadanie bez dopytu, zoradené podľa dátumu“, ale majú vlastnú cache a obnovovanie potiahnutím (`invalidateRecent`). Zlúčenie som do etáp nedal, lebo by zmenilo spodnú lištu ešte viac.
