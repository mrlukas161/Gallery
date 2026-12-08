# Audit 0.69 – časť 1: Mapa hlavnej obrazovky dnes (0.68.0, `ui069-e0` @ `2c765834b`)

**Čo som prešiel:** `MainActivity` (celá, 2 770 r.), `MainPagesAdapter`, layouty `activity_main.xml`, `page_home.xml`,
`page_recent.xml`, `page_explore.xml`, menu `menu_main.xml`, `menu_main_intent.xml`, `menu_bottom_nav.xml`, výberové menu
`cab_directories.xml` a `cab_photo_paths.xml`, `AndroidManifest.xml`, všetky `setContentIntent`/`PendingIntent` v `app/src/main`,
`SplashActivity`, `SetWallpaperActivity`, `PhotoVideoActivity`, `MyWidgetProvider`, `PairingActivity` (odkaz) a všetky
spúšťače v `SettingsActivity`. Zmeny od `322f702dd` som overil cez `git log`/`git diff` (MainActivity +/−74 r., Settings +/−70 r.).
Texty v stĺpci „vstup“ sú slovenské hodnoty z `values-sk/`, `values/strings_*.xml`, prípadne `values-sk` z commons 6.1.6
(Gradle cache). Gradle som nespúšťal, kód som nemenil. Plán = `plan-etapy.md` (tab. 1.4, r. = riadok tabuľky), OD/D =
`rozhodnutia-ui.md`, d = `plan-kritika.md`, e1a-1/e1a-2/e2a-1 = zadania línií.

**Skratky ciest (relatívne ku koreňu repozitára):**
`MA` = app/src/main/kotlin/org/fossify/gallery/activities/MainActivity.kt ·
`SA` = …/activities/SettingsActivity.kt · `ACT` = …/extensions/Activity.kt · `DA` = …/adapters/DirectoryAdapter.kt ·
`PPA` = …/adapters/PhotoPathsAdapter.kt · `MPA` = …/adapters/MainPagesAdapter.kt · `IS` = …/services/IndexingService.kt ·
`MAN` = app/src/main/AndroidManifest.xml · `L/` = app/src/main/res/layout/ · `M/` = app/src/main/res/menu/
(`…` = app/src/main/kotlin/org/fossify/gallery).

## 0. Stránky pageru a menu, ktoré MainActivity nafukuje

| Stránka (text v lište) | Konštanta (MPA) | Pohľad v pageri | Položka lišty | Lenivé načítanie |
|---|---|---|---|---|
| Domov | `PAGE_HOME = 0` (MPA:22) | `page_home` include (L/activity_main.xml:20-22) | `nav_home` (M/menu_bottom_nav.xml:6) | `refreshHome()` pri výbere (MA:468-470), štart MA:501 |
| Priečinky | `PAGE_FOLDERS = 1` (MPA:23) | `directories_holder` (L/activity_main.xml:24-89) | `nav_folders` (:10) | `tryLoadGallery` v onResume (MA:1231-1234) |
| Posledné | `PAGE_RECENT = 2` (MPA:24) | `page_recent` (L/activity_main.xml:91-93) | `nav_recent` (:14) | `loadRecentPage()` (MA:463-465, štart MA:500) |
| Preskúmať | `PAGE_EXPLORE = 3` (MPA:25) | `page_explore` (L/activity_main.xml:95-97) | `nav_explore` (:18) | `refreshExploreCounts()` (MA:473-475; aj v `setupExplorePage` MA:574) |

- Predvolená úvodná stránka = Priečinky: `start_page` v prefs `galeria_faces`, predvolene `PAGE_FOLDERS`, `coerceIn(0, 3)`
  (MA:488-491; Späť MA:1343-1345; Nastavenia SA:1397-1410, predvolene 1). Hodnoty 0–3 zodpovedajú mapovaniu
  `migrateStartPage` zo zadania e0-1 (0 → Hľadať, 1 → Priečinky, 2 → Fotky, 3 → Hľadať). `start_page` nie je v exporte
  ani importe nastavení (v SA je len na r. 1399-1417).
- Nafukované menu: `menu_main` bežne, `menu_main_intent` pri výbere pre inú appku (MA:1457-1463); spodná lišta cez
  `app:menu="@menu/menu_bottom_nav"` (L/activity_main.xml:106). Výberové menu: `cab_directories` (DA:148),
  `cab_photo_paths` (PPA:134). Iné menu hlavná obrazovka nemá. Plávajúce tlačidlo ani dlhé podržanie na Domove a
  Preskúmať neexistuje (v MA ani v `page_*.xml` nie je `setOnLongClickListener` ani FAB).
- `MainActivity` nemá `onSaveInstanceState`, `onRestoreInstanceState`, `onNewIntent` ani `onPostCreate` (grep MA bez
  výsledku). Karta sa po otočení obnovuje len stavom `ViewPager`.
- Poistka: `setupPages/setupExplorePage/setupHomePage` v try/catch, pri chybe len Priečinky a skrytá lišta (MA:313-325).
- Hlavná obrazovka dnes **nemá** vstup na Hľadanie osôb ani na Označiť tváre (oba len cez PeopleActivity) – k bodu 3 v e1a-1.

## 1. Hlavná tabuľka – vstupy hlavnej obrazovky

Stĺpec „po E1a“: miesto podľa tab. 1.4 plánu, OD/D a zadaní e1a-1/e1a-2. **CHÝBA** = nemá miesto ani v pláne, ani
v rozhodnutiach. **Upresniť** = miesto je, ale zadanie a plán sa líšia alebo správanie nie je určené.

| # | Stránka | Vstup (text) | id (súbor:riadok) | Obslúži (súbor:riadok) | Cieľ / účinok | Podmienka viditeľnosti | Po E1a |
|---|---|---|---|---|---|---|---|
| 1 | Horná lišta | Pole hľadania, nápoveda „Vyhľadať priečinky“ (pri `searchAllFilesByDefault` „Hľadať“) | `main_menu` L/activity_main.xml:9; nápoveda MA:1236-1240 | `onSearchOpenListener` MA:1467-1478; `onSearchTextChangedListener` MA:1480-1485 | Otvorenie poľa prepne pager na Priečinky (MA:1470-1474); pri `config.searchAllFilesByDefault` hneď SearchActivity bez extras (MA:1475-1477 → MA:1634-1643). Písanie filtruje priečinky podľa názvu (MA:2524-2528) | Vždy, aj v PICK. *(doplnené)* V PICK pri `searchAllFilesByDefault` otvorenie poľa tiež spustí SearchActivity – volanie MA:1475-1477 nekontroluje `mIsThirdPartyIntent` | Priečinky: filter; Fotky, Hľadať, Viac: otvorí SearchActivity bez prepnutia karty (r. 1, OD-3). `searchAllFilesByDefault` sa prestane čítať (e1a-1) |
| 2 | Horná lišta / Priečinky | Odkaz „Prepnúť na vyhľadávanie súborov vo všetkých viditeľných priečinkoch“ | `directories_switch_searching` L/activity_main.xml:30 | MA:395-397 → `launchSearchActivity` MA:1634-1643 | SearchActivity bez extras, pole sa po 500 ms zavrie | Len pri neprázdnom texte filtra (MA:1484), **aj v PICK** (bez podmienky) | Priečinky pod filtrom, text „Hľadať v celej knižnici“ (r. 2); v PICK skryť (e1a-1 b. 8, d3) |
| 3 | Horná lišta | Ikona „Otvoriť fotoaparát“ | `open_camera` M/menu_main.xml:7 (always) | MA:1491 → `launchCamera` ACT:107-118 | Systémový `INTENT_ACTION_STILL_IMAGE_CAMERA`; pri SecurityException vyžiada CAMERA a zopakuje (ACT:120-139) | Všetky 4 stránky; v PICK nie (nie je v `menu_main_intent`) | Ikona na Fotkách a Priečinkoch (r. 3) |
| 4 | Horná lišta | Ikona „Zobraziť obsah všetkých priečinkov“ | `show_all` M/menu_main.xml:16 (always) | MA:1495 → `showAllMedia` MA:1669-1682 | `config.showAll = true`, MediaActivity(`DIRECTORY=""`) + `finish()` MainActivity. Pri ďalšom štarte s `config.showAll` presmeruje hneď (MA:1609-1610) | Všetky 4 stránky, vždy (`refreshMenuItems` sa jej nedotýka, MA:1426-1454); v PICK nie – `menu_main_intent` ju nemá (M/menu_main_intent.xml:6-25) | OD-5: správanie bez zmeny. **Upresniť**: plán E1 „⋮, len na Fotkách“, zadanie e1a-1 len „položka ⋮“ bez karty |
| 5 | Horná lišta | „Zoradiť“ | `sort` M/menu_main.xml:21 | MA:1489 → MA:1645-1658 | ChangeSortingDialog → `config.directorySorting`, prenačíta priečinky | Len na Priečinkoch (MA:1432) | Priečinky (r. 5) |
| 6 | Horná lišta | „Filter médií“ | `filter` M/menu_main.xml:26 | MA:1490 → MA:1660-1667 | FilterMediaDialog → `config.filterMedia` | Len Priečinky (MA:1433) | Priečinky (r. 5) |
| 7 | Horná lišta | „Zmeniť typ zobrazenia“ | `change_view_type` M/menu_main.xml:31 | MA:1496 → MA:1684-1691 | ChangeViewTypeDialog → `viewTypeFolders` | Len Priečinky (MA:1434) | Priečinky (r. 5) |
| 8 | Horná lišta | „Počet stĺpcov“ | `column_count` M/menu_main.xml:71 | MA:1503 → MA:1908-1930 | RadioGroupDialog → `config.dirColumnCnt` | Priečinky a mriežka (MA:1436-1437) | Priečinky (r. 5) |
| 9 | Horná lišta | „Vytvoriť nový priečinok“ | `create_new_folder` M/menu_main.xml:61 | MA:1501 → MA:1897-1906 | FilePickerDialog → CreateNewFolderDialog → `config.tempFolderPath` | Len Priečinky (MA:1435) | Priečinky (r. 5) |
| 10 | Horná lišta | „Guľová fotka 360° (Sféra)“ | `sphere_capture` M/menu_main.xml:12 (never) | MA:1492-1494 | SphereCaptureActivity bez extras | Všetky stránky, vždy; v PICK nie (nie je v `menu_main_intent`) | Viac → Fotenie → Sféra (r. 7) |
| 11 | Horná lišta | „Dočasne zobraziť skryté“ | `temporarily_show_hidden` M/menu_main.xml:36; M/menu_main_intent.xml:7 | MA:1497 → MA:1693-1705 | Android 11+ bez prístupu ku všetkým súborom GrantAllFilesDialog, inak heslo skrytých → `temporarilyShowHidden = true` a prenačíta len priečinky (MA:1707-1713) | `!config.shouldShowHidden` (MA:1447), všetky stránky aj PICK | ⋮ Priečinky (r. 8) + Fotky (e1a-1 b. 4, d7). Fotky ho ovplyvní cez `Visibility` (…/helpers/Visibility.kt:48), ale cache Posledných sa pri prepnutí neobnoví (MA:1707-1713) |
| 12 | Horná lišta | „Ukončiť zobrazovanie skrytých médií“ | `stop_showing_hidden` M/menu_main.xml:41; menu_main_intent:12 | MA:1498 → MA:1694-1695 | `temporarilyShowHidden = false` | `(!R ∨ allFiles) ∧ temporarilyShowHidden` (MA:1448-1449) | ako r. 11 |
| 13 | Horná lišta | „Dočasne zobraziť vylúčené“ | `temporarily_show_excluded` M/menu_main.xml:46; menu_main_intent:17 | MA:1499 → MA:1715-1731 | Heslo vylúčených → `temporarilyShowExcluded = true`, prenačíta priečinky | `!temporarilyShowExcluded` (MA:1451) | ⋮ Priečinky (r. 8). **Upresniť** e1a-1 b. 4: na Fotky nemá účinok – `Visibility` berie `excludedFolders` vždy (…/helpers/Visibility.kt:46), Posledné to robia zámerne (…/helpers/RecentPaths.kt:3-5) |
| 14 | Horná lišta | „Ukončiť zobrazovanie vylúčených“ | `stop_showing_excluded` M/menu_main.xml:51; menu_main_intent:22 | MA:1500 → MA:1716-1717 | `temporarilyShowExcluded = false` | `temporarilyShowExcluded` (MA:1452) | ako r. 13 |
| 15 | Horná lišta | „Nastaviť ako predvolený priečinok“ (v skutočnosti ho **zruší**) | `set_as_default_folder` M/menu_main.xml:56, titulok :58 | MA:1504 → MA:2412-2415 | `config.defaultFolder = ""` | Len keď je predvolený priečinok nastavený (MA:1438), všetky stránky | ⋮ Priečinky (r. 9). Titulok je zlý kľúč: existuje `unset_as_default_folder` „Odobrať predvolený priečinok“ (app/src/main/res/values-sk/strings.xml:32) |
| 16 | Horná lišta | „Otvoriť Kôš“ | `open_recycle_bin` M/menu_main.xml:66 | MA:1502 → `openRecycleBin` ACT:1028-1033 | MediaActivity(`DIRECTORY=RECYCLE_BIN`) | `useRecycleBin ∧ !showRecycleBinAtFolders` (MA:1439-1440), všetky stránky | Priečinky → Zbierky → Kôš (r. 10, D2); z ⋮ až keď čip existuje (e1a-2 b. 1) |
| 17 | Horná lišta | „Nastavenia“ | `settings` M/menu_main.xml:76 (ifRoom) | MA:1506 → `launchSettings` ACT:143-146 | SettingsActivity cez `applicationContext`, bez extras | Vždy (nie v PICK) | Viac → Aplikácia (r. 6) |
| 18 | Horná lišta | „O aplikácii“ | `about` M/menu_main.xml:81 | MA:1507 → `launchAbout` ACT:148-188 | commons AboutActivity s FAQ | Vždy (nie v PICK) | Viac → Aplikácia (r. 6) |
| 19 | Horná lišta | „Ďalšie aplikácie Fossify“ | `more_apps_from_us` M/menu_main.xml:86 | MA:1505 → commons `launchMoreAppsFromUsIntent` | Obchod/odkaz (neoverené, commons) | `!hide_google_relations` (MA:1441-1442); flavor foss = `true` (app/src/foss/res/values/bools.xml:4) → v ostrej appke nikdy | Viac → Aplikácia, len gplay (r. 11) |
| 20 | Spodná lišta | „Domov · Priečinky · Posledné · Preskúmať“ | `main_bottom_nav` L/activity_main.xml:102; M/menu_bottom_nav.xml:6-18 | MA:421-430; synchronizácia MA:445-455 | `setCurrentItem`, lenivé načítanie MA:462-475 | Skrytá v PICK (MA:482-485) a po chybe nastavenia (MA:321) | „Fotky · Priečinky · Hľadať · Viac“ (E1, e1a-1 b. 1) |
| 21 | Spodná lišta | Opätovné ťuknutie na aktívnu položku | ten istý | MA:433-440 | Posun stránky na začiatok | ako r. 20 | `onReselected` (plán 2.2) |
| 22 | Pager | Potiahnutie medzi stránkami | `main_pager` L/activity_main.xml:15 | commons `MyViewPager` | Zmena stránky | Vypnuté v PICK (MA:485) | Mechanizmus ostáva (OD-1). Plán ani zadanie potiahnutie výslovne nespomínajú → **upresniť** |
| 23 | Celá obrazovka | Späť | – | `onBackPressedCompat` MA:1339-1374 | Poradie: otvorené hľadanie → zavrie ho (MA:1357-1359; blok návratu na úvodnú stránku sa pri otvorenom hľadaní preskočí, MA:1342) → na Priečinkoch pri `groupDirectSubfolders` o úroveň podpriečinkov vyššie (MA:1348-1350, 1364-1368) → návrat na úvodnú stránku `start_page` (MA:1343-1353) → `appLockManager.lock()` a zavrieť (MA:1360-1363, 1371-1372). *(opravené po kontrole: hľadanie sa zatvára ako prvé)* | Návrat na úvodnú stránku len mimo PICK a mimo otvoreného hľadania (MA:1342); zatvorenie hľadania a návrat z podpriečinkov platia aj v PICK | e1a-1 b. 5 (rovnaké poradie, `MainTab`) |
| 24 | Domov | „🔍 Hľadať osobu, text, miesto alebo predmet…“ | `home_search` L/page_home.xml:19 | MA:682-684 | SearchActivity bez extras | Domov sa v PICK nenastavuje (MA:677-679) | Zaniká, nahrádza ho pole v hornej lište (r. 12, e1a-1 b. 3) |
| 25 | Domov | Karta „🧹 Na upratanie“ + súhrn | `home_cleanup` L/page_home.xml:32 | Listener sa nastaví až po výpočte: MA:818-828 (`refreshHomeCleanup` MA:778-831, brzda 30 s MA:784) | S pHash indexom `CompareListActivity.intent(preferredTab)` → `EXTRA_TAB` (…/activities/CompareListActivity.kt:464-465); bez indexu `IndexingService.start(TASK_PHASH)` **bez potvrdenia** (MA:824-826) | Karta vždy; do dobehnutia prvého výpočtu ťuk nerobí nič. Poslucháč sa nastavuje len pri úspechu (MA:818); po zlyhaní (MA:808-810) ostáva poslucháč z predošlého úspešného výpočtu s vtedajšími `stats`, ak taký bol *(spresnené)* | Viac → Upratovanie → Podobné a duplikáty; bez indexu ConfirmationDialog cez `IndexStartFlow` (r. 13, e1a-2 b. 3) |
| 26 | Domov | Karta „🕰️ Spomienky“ + „názov · podtitul“ | `home_memories` L/page_home.xml:80 (gone) | MA:870-872 (`refreshHomeMemories` MA:836-877, brzda 30 min MA:842) | MemoriesActivity bez extras | Len ak `Memories.build` niečo nájde (MA:863-874); filtruje `Visibility` (…/helpers/Memories.kt:164-165) | Fotky: karta navrchu (r. 14, D12) |
| 27 | Domov | Dlaždica „Ľudia“ | `home_tile_people` L/page_home.xml:134 | MA:685-687 | PeopleActivity | Vždy (mimo PICK) | Hľadať → karta Ľudia (r. 15) |
| 28 | Domov | Dlaždica „Dokumenty“ | `home_tile_docs` L/page_home.xml:139 | MA:688-690 | DocsActivity | Vždy | Priečinky → Zbierky → Dokumenty (r. 16, e1a-2 b. 1) |
| 29 | Domov | Dlaždica „Miesta“ | `home_tile_places` L/page_home.xml:144 | MA:691-693 | MapActivity | Vždy | Hľadať → Miesta (r. 17) |
| 30 | Domov | Dlaždica „Spomienky“ | `home_tile_memories` L/page_home.xml:149 | MA:694-696 | MemoriesActivity | **Vždy**, aj bez spomienok | Fotky → „Všetky spomienky ›“ (r. 18). **Upresniť**: e1a-1 dáva odkaz ku karte Spomienka, ktorá je len pri nájdenej spomienke (r. 26) – bez nej by vstup do MemoriesActivity zmizol |
| 31 | Domov | Dlaždica „Fotoaparát“ | `home_tile_camera` L/page_home.xml:162 | MA:697-699 → ACT:107-118 | Systémový fotoaparát | Vždy | Ikona v lište (r. 19) |
| 32 | Domov | Dlaždica „Obľúbené“ | `home_tile_favorites` L/page_home.xml:167 | MA:700-703 → `itemClicked(FAVORITES)` MA:2062-2072 → `handleMediaIntent` MA:2074-2088 | MediaActivity(`DIRECTORY=FAVORITES`, `SKIP_AUTHENTICATION`) cez `startActivityForResult(PICK_MEDIA)` s `GET_*=false` | Vždy, aj pri 0 obľúbených (virtuálny priečinok v mriežke je len pri počte > 0, MA:2154-2163) | Priečinky → Zbierky → Obľúbené; čip sa neukáže, kým je Obľúbené v mriežke (r. 20, D2) |
| 33 | Domov | Riadok stavu spracovania („Spracovaných N % fotiek — ťuknutím sa dokončí zvyšok…“, „Hotovo“, „chýba model“, „pozastavené limitom“, chyba) | `home_status` L/page_home.xml:174 | MA:704-714; text MA:884-921; tik 2 s len na Domove pri živom behu MA:1276-1294 | Pri `DONE_WITHOUT_CLIP_MODEL` volá `SearchScreen.downloadClip` (…/activities/SearchScreen.kt:186-196), ktorý spustí `IndexingService.start(TASK_CLIP)` – stiahne chýbajúci model **a spracuje fotky CLIPom**; otázka len na mobilných dátach a len keď model chýba (:191-195) *(opravené po kontrole: nie „len stiahne model“)*. Inak `IndexingService.start(TASK_ALL)` **bez potvrdenia** a s `allowMetered=false` (MA:709-711; predvolené IS:1154) | Vždy (mimo PICK) | Viac → Spracovanie knižnice: stav, riadky úloh, Spustiť cez `IndexStartFlow` (r. 21, e1a-2 b. 2-3), bodka na Viac (e1a-1 b. 10). Vetva „chýba model → `TASK_CLIP`“ → **CHÝBA** (plán ani IndexStartFlow v e2a-1 b. 6 s ňou nepočítajú; rovnakú vetvu majú Nastavenia, S1) |
| 34 | Domov | Hlavička „Priečinky · <zoradenie> (ťuknutím zmeníš)“ | `home_folders_header` L/page_home.xml:185 | MA:715-717 → `FolderSort.showDialog` (…/helpers/FolderSort.kt:36) | Vlastné zoradenie len pre zoznam na Domove | Vždy | Zaniká spolu so zoznamom (r. 22); `FolderSort.kt` ostáva (e1a-1) |
| 35 | Domov | Riadky 6 priečinkov „Názov · N“ | `home_folders_list` L/page_home.xml:195 (riadky z `item_home_folder`) | `refreshHomeFolders` MA:924-965, klik MA:950 → `itemClicked` MA:2062 | MediaActivity; zamknutý priečinok cez SecurityDialog (`handleLockedFolderOpening`) | Z `mDirs` = ten istý zoznam ako mriežka Priečinkov (MA:937, 2406-2409) | Zaniká, nahrádza karta Priečinky (r. 23) |
| 36 | Domov | „Zobraziť všetky priečinky“ | dynamický riadok MA:954-961 | MA:958-960 | Prepne pager na Priečinky | Vždy pod zoznamom | Zaniká (r. 23) |
| 37 | Priečinky | Ťuk na priečinok | `directories_grid` L/activity_main.xml:79 (DirectoryAdapter) | `setupAdapter` MA:2499-2510 → `itemClicked` MA:2062-2072 → `handleMediaIntent` MA:2074-2088 | MediaActivity(`DIRECTORY`, `SKIP_AUTHENTICATION=true`) cez `startActivityForResult(PICK_MEDIA)` + `GET_IMAGE/VIDEO/ANY_INTENT`, `EXTRA_ALLOW_MULTIPLE`; pri tapete `SET_WALLPAPER_INTENT` + `PICK_WALLPAPER`. Pri `groupDirectSubfolders` vnorenie (MA:2506-2509) | Zamknutý: SecurityDialog pred otvorením; vylúčené a skryté v mriežke nie sú (filter MediaFetcher, detail neoverený). *(doplnené)* Ťuk na dočasný priečinok z „Vytvoriť nový priečinok“ (`config.tempFolderPath`) nerobí nič (MA:2503) | Bez zmeny (r. 24, OD-1) |
| 38 | Priečinky | Virtuálne priečinky „Obľúbené“ a „Kôš“ v mriežke | `gotDirectories` MA:2135-2163 | ako r. 37 | MediaActivity(`FAVORITES` / `RECYCLE_BIN`) | Kôš: `showRecycleBinAtFolders ∧ !showRecycleBinLast ∧ počet > 0` (MA:2135-2152; na konci …/extensions/Context.kt:174); Obľúbené: v zozname a počet > 0 (MA:2154-2163); *(doplnené)* pri `!shouldShowHidden` sa vyradia, ak je ich miniatúra skrytý súbor (MA:2095-2103). Predvolene pripnuté (MA:347-356) | Ostávajú (r. 25); podľa D2 vtedy nie sú v Zbierkach |
| 39 | Priečinky | Dlhé podržanie → výber „cab_directories“: Zmazať, Vlastnosti, Pripnúť/Odopnúť, Presunúť hore/dole, Zmeniť poradie, Premenovať, Skryť/Odkryť priečinok, Kopírovať/Presunúť do, Vytvoriť odkaz, Vysypať Kôš, Vysypať a vypnúť Kôš, Vylúčiť, Zamknúť/Odomknúť, Zmeniť obálku, Označiť všetko | M/cab_directories.xml:7-115 | DA:170-223 | Dialógy, odkaz na plochu DA:619-649. *(doplnené)* Zmazať (`askConfirmDelete` DA:651-694): pri hesle na mazanie po zadaní hesla **bez potvrdenia** (DA:653-655), pri `skipDeleteConfirmation` **bez potvrdenia** (DA:657), samotný Kôš → ConfirmationDialog vyprázdnenia (DA:660-670), inak ConfirmDeleteFolderDialog (DA:689) | Podržanie vypína parameter `isPickIntent` (DA:117, 162), ktorý MainActivity plní `isPickIntent(intent)` alebo `isGetAnyContentIntent(intent)` (MA:2497): vypnuté len pri PICK a GET_CONTENT `*/*`; pri GET_CONTENT `image/*`/`video/*` je podržanie s celým menu (aj Zmazať) **zapnuté** *(opravené po kontrole)*; viditeľnosť položiek DA:178-193 | Bez zmeny navigácie (r. 26-27); mazanie mení E2a |
| 40 | Priečinky | Potiahnutie na obnovenie | `directories_refresh_layout` L/activity_main.xml:67 | MA:339 → `getDirectories` MA:1619-1632 | Prenačíta priečinky | `config.enablePullToRefresh` (MA:1216), vypnuté pri texte filtra (MA:1482-1483) | Ostáva (kód Priečinkov sa nepresúva, OD-1) |
| 41 | Priečinky | Roztiahnutie/stiahnutie prstami | – | `initZoomListener` MA:1874-1895 | `config.dirColumnCnt` ±1 | Len mriežka | Ostáva (OD-1) |
| 42 | Priečinky | Prázdny stav „Pridať priečinok“ / „Zmeniť filtre“ | `directories_empty_placeholder_2` L/activity_main.xml:55 | `checkPlaceholderVisibility` MA:2435-2470 | `showAddIncludedFolderDialog` alebo FilterMediaDialog | Prázdna mriežka po načítaní (MA:2436-2437). *(doplnené)* Pri otvorenom hľadaní len text „žiadne položky“ bez odkazu (MA:2439-2442); na Androide 11+ bez prístupu ku všetkým súborom pri predvolenom filtri tiež bez odkazu (MA:2444-2447) | Ostáva (OD-1) |
| 43 | Posledné | Ťuk na fotku/video | `recent_grid` L/page_recent.xml:25 | MA:1064-1068 → `openRecentPhoto` MA:1149-1157 | ViewPagerActivity(`PATH`, `SKIP_AUTHENTICATION=true`, `SHOW_ALL=false`) + `PathTransfer.forViewer = mRecentPaths` | Najnovších 3 000 (…/helpers/RecentPaths.kt:8) po `Visibility.isVisible` (MA:1131-1133): bez zamknutých, vylúčených (aj pri dočasnom zobrazení), skryté podľa `showHiddenMedia ∨ temporarilyShowHidden` (…/helpers/Visibility.kt:46-48) | Fotky (r. 28) |
| 44 | Posledné | Dlhé podržanie → výber „cab_photo_paths“: Zmazať, Zdieľať, Označiť všetko, Pridať/Odobrať obľúbené, Vlastnosti, Otočiť, Premenovať, Skryť/Odkryť, Opraviť dátum, Kopírovať/Presunúť do, Otvoriť v, Upraviť, Nastaviť ako, extra akcia (na Posledných vždy skrytá – MA:1064-1078 `extraAction` neodovzdáva, PPA:143-146) | M/cab_photo_paths.xml:7-118 | PPA:136-216; po zmazaní MA:1069-1074, po zmene MA:1077 | Zmazať: heslo na mazanie (ak je zapnuté) → ConfirmationDialog → Kôš, pri vypnutom Koši natrvalo s textom `deletion_confirmation` (PPA:347-374); prenačítanie Posledných a Domova | Vždy (PPA:218 `bindView(path, true, true)`) | Fotky (r. 28); Poslať/Odkaz pribudnú v E3 (r. 29) |
| 45 | Posledné | Potiahnutie na obnovenie | `recent_refresh_layout` L/page_recent.xml:10 | MA:400 → `invalidateRecent` MA:1138-1146 | Zneplatní cache a načíta | `config.enablePullToRefresh` (MA:1217) | Fotky (plán 1.1) |
| 46 | Posledné | Roztiahnutie/stiahnutie prstami | – | `GridZoom.setup` MA:1092 | pref `recent_columns` | Vždy | Fotky (presun 1 : 1) |
| 47 | Preskúmať | Karta „🕰️ Spomienky“ (+ počet) | `explore_memories` L/page_explore.xml:19 | MA:551-553; počet MA:649-654 z cache Domova `mHomeMemories` (MA:592) | MemoriesActivity | Vždy | Fotky (r. 30) |
| 48 | Preskúmať | Karta „👤 Ľudia“ (+ počet) | `explore_people` L/page_explore.xml:65 | MA:554-556; počet MA:594-599 | PeopleActivity | Vždy. Počet = všetky pomenované osoby **bez** `FaceVisibility` (MA:595-596) | Hľadať → Ľudia (r. 31); počet cez filter (pravidlo 2, d4) |
| 49 | Preskúmať | Karta „🗺️ Miesta“ (+ počet) | `explore_places` L/page_explore.xml:112 | MA:557-559; počet MA:606-610 | MapActivity | Vždy. `countGeotagged()` **bez** `Visibility` (MA:607) | Hľadať → Miesta (r. 32); v E1 bez počtu (plán E1 R6) |
| 50 | Preskúmať | Karta „📄 Dokumenty“ (+ počet) | `explore_docs` L/page_explore.xml:158 | MA:560-562; počet MA:601-605 | DocsActivity | Vždy. `countWithText()` **bez** `Visibility` (MA:602) | Priečinky → Zbierky → Dokumenty (r. 33) |
| 51 | Preskúmať | Karta „✨ Špeciálne fotky – Panorámy, pohyblivé fotky, HDR a RAW“ (+ počet) | `explore_special` L/page_explore.xml:204 | MA:563-565; počet z pref `special_count` MA:612-617 | SpecialActivity | Vždy | Zbierky → „Pohyblivé fotky a panorámy“ (r. 34, OD-13). **Upresniť** názov: cieľ ukazuje aj HDR a RAW (`special_sub`) |
| 52 | Preskúmať | Karta „🔁 Podobné a duplikáty“ (+ počty) | `explore_similar` L/page_explore.xml:250 | MA:566-568; počty z `mLastHomeStats` MA:638-647 | CompareListActivity **bez** `EXTRA_TAB` → otvorí naposledy uloženú záložku `PREF_TAB` (…/activities/CompareListActivity.kt:91-95, overené pri kontrole); bez indexu nič nespustí | Vždy | Viac → Podobné a duplikáty (r. 35). **Upresniť**: zlučuje sa s r. 25, ktorý ide s `preferredTab` a bez indexu spúšťa TASK_PHASH |
| 53 | Preskúmať | Karta „🔎 Hľadať čokoľvek“ | `explore_search` L/page_explore.xml:296 | MA:569-572 | SearchActivity bez extras | Vždy | Zaniká, nahrádza ju pole v lište (r. 36) |
| 54 | Celá obrazovka | Uvítanie „Vitaj v Galérii+“ → „Spustiť spracovanie“ / „Neskôr“ | dialóg | `maybeShowIntro` MA:509-522, volá sa po oprávneniach cez `TestCopyNotice.showThen` (MA:406) | `IndexingService.start(TASK_ALL)` (MA:516-518) | Raz (`intro_shown`), nie v PICK (MA:510); v skúšobnej kópii namiesto neho upozornenie (…/safety/TestCopyNotice.kt:36-42) | Ostáva, je samo potvrdením (r. 85, e1a-1 b. 9) |
| 55 | Celá obrazovka | Hláška „Nová navigácia sa nespustila“ → „Kopírovať“ | dialóg | MA:381-393 | Chyba do schránky | Len po výnimke v nastavení stránok (MA:313-325) | Musí pokryť aj nové karty (plán kap. 0, poistka) |
| 56 | Celá obrazovka | Dialóg „Je dostupná aktualizácia“ → „Aktualizovať teraz“ | ConfirmationDialog | `checkForAppUpdate` MA:2753-2769 (volá MA:342-344) | `AppUpdater.downloadAndInstall` | Nie v PICK; skúšobná kópia nie (…/helpers/AppUpdater.kt:37) | Ostáva v MainActivity (e1a-1 b. 9) |
| 57 | Celá obrazovka | Dialóg z PC „fotky označené na zmazanie“ | dialóg | `checkPcMarkedDeletions` MA:1379-1389 (z `onResume` MA:1178) → …/sync/PcMarkedPrompt.kt:62-77 | Zmazanie do Koša, potom `getDirectories` | Každé `onResume`, nie v PICK (MA:1381); *(spresnené)* dialóg len keď sú označené fotky a ich počet sa od poslednej výzvy zmenil (…/sync/PcMarkedPrompt.kt:66) | Na každej karte (r. 86, e1a-1 b. 9) |
| 58 | Celá obrazovka | Hlásenia o obnove a poškodení databázy | dialóg | `DataSafetyUi.onResume` (MA:1270 → …/safety/DataSafetyUi.kt:64-80) | Dialóg a ponuka obnovy | Každé `onResume`, aj v PICK (MA:1270 bez kontroly `mIsThirdPartyIntent`) | Ostáva v MainActivity (r. 86) |
| 59 | Celá obrazovka | Dáta z novšej verzie | – | MA:278 → …/safety/DataSafetyUi.kt:38-52 | NewerDataActivity + `finish()` | Pri novšej DB | Ostáva (r. 86) |
| 60 | Celá obrazovka | Výzva na správu médií (Android 11+) | dialóg | `handleMediaPermissions` MA:1159-1167 | `handleMediaManagementPrompt` (ACT:190+) | Raz za beh, po oprávneniach | Ostáva |
| 61 | Celá obrazovka | Dialóg „Čo je nové“ z commons *(doplnené po kontrole)* | dialóg | `checkWhatsNewDialog` MA:341 → MA:2747-2751 | commons `checkWhatsNew` s prázdnym zoznamom vydaní – či niečo ukáže, **neoverené** (kód commons som nečítal) | Každý `onCreate`, aj v PICK (volanie MA:341 bez podmienky) | Ostáva v MainActivity; plán ho nespomína. Vlastný zoznam zmien appky je ChangelogActivity (S26) |
| 62 | Celá obrazovka | Automatické akcie pri štarte a návrate (bez ovládacieho prvku) *(doplnené po kontrole)* | – | onCreate: `FamilyAutoSync.onAppStarted` a `DataSafetyUi.onAppStarted` (MA:290-293, len pri `savedInstanceState == null`), `IndexingService.startAutoOnce` a `OcrCleanup.runIfNeeded` pri `auto_index` (MA:374-378, aj v PICK); onResume: `IndexingService.autoScanIfStale` (MA:1259-1262, aj v PICK), `FamilyAutoSync.onAppResumed` (MA:1265-1267, nie v PICK) | Služba spracovania (TASK_AUTO), rodinná synchronizácia, záloha | Podľa volieb `auto_index` (…/services/IndexingService.kt:1119) a rodinného prepojenia | Musia ostať v `MainActivity.onCreate`/`onResume`, nie v `onShown` karty (X12, e1a-1 b. 9). Plán to výslovne nemenuje (len dialógy, r. 86) |

**Počet riadkov hlavnej tabuľky: 62** (60 pôvodných + r. 61, 62 doplnené po kontrole).

## 2. Externé vstupy do appky (pravidlo 8)

| # | Vstup | Kde sa spracuje (manifest + kód) | Čo otvorí dnes | Čo musí prechod na štyri karty zachovať |
|---|---|---|---|---|
| X1 | PICK `image/*`, `video/*`, `vnd.android.cursor.dir/image`, `vnd.android.cursor.dir/video` | MAN:90-98 (MainActivity); príznaky MA:296-308 | MainActivity len s Priečinkami: lišta skrytá, pager zamknutý (MA:482-485), `menu_main_intent` (MA:1457-1458), Domov a počty Preskúmať sa nenastavujú (MA:677-679, 580-582). Priečinok → MediaActivity s `GET_*` (MA:2081-2085). Výsledok MA:1391-1417 (`fillExtraOutput` 2014, `fillPickedPaths` 2035, `fillIntentPath` 2053). Pri `config.showAll` rovno MediaActivity("") s výberom (MA:1609-1610, 1674-1675) | Skrytá lišta, žiadne karty, žiadne Zbierky, žiadny dialóg z PC (MA:1381) ani aktualizácia (MA:342); odkaz do Hľadania skryť (r. 2, d3); podržanie v priečinkoch vypnuté (DA:162) |
| X2 | GET_CONTENT (OPENABLE) `image/*`, `video/*`, cursor typy | MAN:100-110; `isGetContentIntent` MA:1963-1984; `*/*` MA:1986-1988 (filter v manifeste `*/*` neuvádza – či ho systém doručí, neoverené) | ako X1, **okrem podržania**: podržanie a výberové menu priečinkov (Zmazať, Skryť, Vylúčiť, Zamknúť…) je pri `image/*`/`video/*` **zapnuté**, vypína ho len PICK a `*/*` (MA:2497 → DA:162) *(opravené po kontrole)* | ako X1; rozhodnúť, či sa má podržanie v GET_CONTENT zachovať (dnešné správanie), alebo zjednotiť s PICK |
| X3 | Viacnásobný výber (`EXTRA_ALLOW_MULTIPLE`) | MA:302, posiela sa ďalej MA:2084; výsledok `PICKED_PATHS` → ClipData MA:2035-2051 | ako X1 | Prenos extra cez `handleMediaIntent` |
| X4 | SET_WALLPAPER, ATTACH_DATA | MAN:342-360 (SetWallpaperActivity) | Bez dát spustí MainActivity s `ACTION_PICK image/*` (…/activities/SetWallpaperActivity.kt:49-54), výsledok `handleImage` (:65-73). Vetva `mIsSetWallpaperIntent` v MainActivity (MA:1990-1992, 2077-2079, 1418-1420) sa systémovým výberom nespustí – MainActivity nemá filter SET_WALLPAPER (MAN:84-111); MainActivity je však `exported="true"` (MAN:87), takže explicitný intent s komponentom MainActivity a akciou SET_WALLPAPER ju spustiť môže (či to niektorá appka robí, **neoverené**) *(spresnené)* | PICK režim ako X1 (d1) |
| X5 | VIEW `image/*` (aj `.jxl` cez content), `video/*` | MAN:274-312 (PhotoActivity, VideoActivity → PhotoVideoActivity) | PhotoVideoActivity → ViewPager (…/activities/PhotoVideoActivity.kt:306-321). VIEW **bez dát** spustí MainActivity bez extras a príznakov (:167-172) → úvodná stránka | Úvodná karta po migrácii `start_tab` |
| X6 | EDIT, `com.android.camera.action.CROP` | MAN:314-340 (EditActivity), …/activities/EditActivity.kt:185-191 | EditActivity | Hlavnej obrazovky sa netýka |
| X7 | REVIEW (`com.android.camera.action.REVIEW`, `android.provider.action.REVIEW`) | MAN:127-153 (ViewPagerActivity, parent MediaActivity MAN:131); …/activities/ViewPagerActivity.kt:657-670 (zápis do DB) | ViewPagerActivity | Hlavnej obrazovky sa netýka (d1) |
| X8 | Widget (konfigurácia + ťuk) | Konfigurácia MAN:362-370; ťuk …/helpers/MyWidgetProvider.kt:27-34 | MediaActivity(`DIRECTORY=folderPath`), bez príznakov a bez `SKIP_AUTHENTICATION` → MediaActivity je koreň úlohy (parent MainActivity MAN:117) | Nesmie mieriť na rušené triedy; Z2 (finish v MediaActivity) |
| X9 | Odkaz na priečinok na ploche | Vytvorenie DA:619-649 (len po odomknutí DA:620) | MediaActivity `ACTION_VIEW`, `NEW_TASK + CLEAR_TASK`, `DIRECTORY` (DA:635-638) | ako X8 |
| X10 | Odkaz na fotku na ploche | …/adapters/MediaAdapter.kt:513-534, …/activities/ViewPagerActivity.kt:1014-1029 | ViewPagerActivity `ACTION_VIEW`, `NEW_TASK + CLEAR_TASK`, `SHOW_ALL=config.showAll` | Z1 (extra ignorované, mimo E1a) |
| X11 | Notifikácia Spracovanie knižnice (ťuk) + „Zastaviť“ | IS:829-840, 857-865; `openAppIntent` IS:843-848; Zastaviť IS:850-855 (`TASK_STOP`) | Launch intent appky (SplashActivity alias MAN:436-698) s `NEW_TASK + RESET_TASK_IF_NEEDED`: bežiacu úlohu prenesie dopredu; studený štart → Splash → MainActivity na úvodnej stránke | V E1a sa nemení (R3); E5: bez `CLEAR_TOP` (Z3) |
| X12 | Notifikácia „Spracovanie knižnice je pozastavené“ (denný limit) | …/services/IndexLimitNotice.kt:49-73, volá IS:891 s `openAppIntent` | ako X11 (auto-cancel). Pokračovanie po otvorení robí `IndexingService.autoScanIfStale` z `MainActivity.onResume` (MA:1260 → IS:1116-1124) | Volanie v `onResume` MainActivity nesmie odísť do karty (inak sa po ťuknutí nepokračuje) |
| X13 | Notifikácie priebehu indexerov (CLIP, tváre, OCR, pHash, QR) | …/clip/ClipIndexer.kt:161-168, …/faces/FaceIndexer.kt:224, OcrIndexer.kt:283, PhashIndexer.kt:148, QrIndexer.kt:119 | Bez content intentu – ťuk nič (d8) | – (E5/d8) |
| X14 | Notifikácia „Server pre PC beží“ + „Zastaviť“, „Fotoaparát“ | …/services/HttpSyncService.kt:278-328; hláška bez intentu :230-242 | Ťuk nič (bez `setContentIntent`); Zastaviť → `ACTION_STOP` (:279-283); Fotoaparát → PcCameraActivity (:285-293) | V E1a bez zmeny; E5 content intent (r. 82) |
| X15 | Notifikácia „Fotky sa nepodarilo poslať“ (rodina) | …/family/FamilySend.kt:199-228; „odoslané“ bez intentu :230-245 | PairingActivity s `NEW_TASK` | Bez zmeny |
| X16 | Notifikácie Sféry (priebeh, hotovo, zlyhanie, Zrušiť) | …/sphere/SphereStitchService.kt:348-375, 377-395, 398-420; `viewerIntent` :551-552 | SphereCaptureActivity(`EXTRA_SHOW_RESULT`, `NEW_TASK + CLEAR_TOP + SINGLE_TOP`) / SphereViewerActivity(`path`, `NEW_TASK`) | Bez zmeny (r. 83) |
| X17 | `galeriaplus://family/pair` | MAN:246-265 (PairingActivity, singleTop, parent SettingsActivity); …/family/PairingActivity.kt:69, 72-75, 159-165 | PairingActivity, potvrdenie párovania | Bez zmeny; E5 parent → MainActivity (r. 80) |
| X18 | Dialóg z PC pri `onResume` | MA:1178 → MA:1379-1389 | Dialóg nad aktuálnou stránkou | Na každej karte (r. 57 vyššie) |
| X19 | Ikona appky (launcher) | Aliasy SplashActivity MAN:436-698 → …/activities/SplashActivity.kt:64-67 | MainActivity bez extras; predvolený priečinok `openDefaultFolder` MA:2417-2433 otvorí MediaActivity nad ňou | `syncGlobalConfig` a migrácia obľúbených (SplashActivity.kt:22-62) – d6 |
| X20 | APPLICATION_PREFERENCES | MAN:169-180 (SettingsActivity) | Nastavenia | Bez zmeny (r. 84) |
| X21 | Skratky launchera | `shortcuts.xml` neexistuje (app/src/main/res/xml/ má len backup_rules, data_extraction_rules, provider_paths, searchable, widget_info); dynamické skratky sa nevytvárajú (len `requestPinShortcut` DA:646, MediaAdapter.kt:534, ViewPagerActivity.kt:1029) | – | Nič |
| X22 | `RefreshMediaReceiver`, `BootCompletedReceiver`, joby | MAN:382-435 | Bez UI | Bez zmeny |
| X23 | Návrat z režimu „Zobraziť obsah všetkých priečinkov“ (interný vstup do MainActivity) *(doplnené po kontrole)* | ⋮ `folder_view` v MediaActivity, viditeľné len pri `mShowAll` (…/activities/MediaActivity.kt:372, 412) → `switchToFolderView` (:722-727) | `config.showAll = false`, nová MainActivity bez extras a príznakov, `finish()` MediaActivity → úvodná stránka | Plán r. 39 (`finish()`) je podľa Z2 a e2a-1 („Nerob“) až v E1c. V E1a musí ostať spustenie novej MainActivity: `showAllMedia` MainActivity ukončil (MA:1679), samotný `finish()` by zavrel appku |

## 3. Vstupy v SettingsActivity, ktoré niečo spúšťajú

V E1a sa Nastavenia nemenia okrem riadku „Obrazovka po spustení“ (e1a-1). Stĺpec „Plán“ uvádza miesto vo Viac.
Riadky s voľbou bez spustenia (farby, Pridané/Vylúčené/Skryté priečinky SA:210, 267-300 a ďalšie prepínače) neuvádzam.

| # | Riadok (text) | id (L/activity_settings.xml:r.) | Funkcia (SA:r.) | Účinok | Plán |
|---|---|---|---|---|---|
| S1 | „Spracovanie knižnice (tváre, text, poloha…)“ – ťuk | `settings_index_overview_holder` :1048 | `setupIndexOverview` 1428-1451 | Ak chýba len model: `SearchScreen.downloadClip` (1431-1436). Inak (bez CLIP modelu najprv `confirmClipDownloadOnMetered` 1537-1554) `start(TASK_ALL, allowMetered = true)` **bez potvrdenia** (1438-1444) | Viac → Spracovanie knižnice (E1a); z Nastavení preč v E5 (r. 67) |
| S2 | to isté – podržanie | ten istý | 1452-1455 → `showIndexDetail` 1510-1533 | Dialóg s rozpisom po úlohách | Viac: riadky z `IndexStatus` (plán E1) |
| S3 | „Pokročilé nástroje“ | `settings_adv_toggle_holder` :1173 | 1572-1587 | Rozbalí 11 riadkov `advancedHolders` (1558-1570) | E5 → Spracovanie knižnice → Pokročilé |
| S4 | „Rozpoznávanie tvárí (beta)“ | `settings_face_indexing_holder` :1196 | 1010-1021 | Beží: `FaceIndexer.stop()`; inak `start(TASK_FACES)` bez potvrdenia | E5 (spúšťač, D9) |
| S5 | „Odhad presnosti“ | `settings_face_accuracy_holder` :1243 | 1074-1092 | Ťuk prepočíta `FaceAccuracy.compute` na pozadí; pri nabíjaní sám (1089-1091) | E5 → Spracovanie knižnice (D9: výpočet) |
| S6 | „Import tvárí z Picasy“ | `settings_picasa_import_holder` :1266 | 1103-1113 → 1040-1043 → `startPicasaImport` 1115+ | SAF OpenDocument → `PicasaImportService` | Viac → Zálohy (D2: jediné miesto) |
| S7 | „Prepracovať tváre (oprava otočenia…)“ | `settings_reembed_holder` :1289 | 1172-1185 | Stop, alebo ConfirmationDialog → `TASK_REEMBED` | E5 Pokročilé |
| S8 | „Nová verzia rozpoznávania tvárí“ | `settings_face_v2_holder` :1312 | 1201-1231, viditeľnosť 1243 | Stop, alebo ConfirmationDialog → `TASK_FACE_V2`, alebo výber súboru Picasy | **CHÝBA** v pláne (nie je medzi 11 spúšťačmi ani v D9) |
| S9 | „Rozpoznávanie textu (OCR, beta)“ | `settings_ocr_holder` :1335 | 1266-1277 | Stop / `TASK_OCR` bez potvrdenia | E5 |
| S10 | „Rozpoznávanie textu automaticky“ | `settings_auto_ocr_holder` :1358 | 1304-1315 | Prepne `auto_ocr`; pri zapnutí `TASK_OCR` | Voľba ostáva (r. 68) |
| S11 | „QR a čiarové kódy (beta)“ | `settings_qr_holder` :1381 | 1322-1333 | Stop / `TASK_QR` | E5 |
| S12 | „Podobné a duplikáty“ | `settings_phash_holder` :1404 | 1352-1363 | Stop / `TASK_PHASH` | E5 |
| S13 | „Hľadanie predmetov (CLIP, beta)“ | `settings_clip_holder` :1427 | 1614-1633 | Stop / (bez modelu potvrdenie na mob. dátach) `TASK_CLIP` | E5 |
| S14 | „Hľadanie po slovensky (AI model)“ | `settings_clip_ml_holder` :1450 | 1658-1684 | Stop / stiahnuť + `TASK_CLIP_ML` / prepnúť `clip_ml` | E5 (hybrid, D9) |
| S15 | „Automatické spracovanie“ | `settings_auto_index_holder` :1104 | 1906-1921 | Prepne `auto_index`; zapnutie `startAutoNow`, vypnutie `AutoIndexSwitch.notifyOff` | Voľba ostáva (r. 67) |
| S16 | „Server pre PC (Wi-Fi)“ – ťuk | `settings_pc_server_holder` :1473 | 1705-1723 | Štart/stop `HttpSyncService`; po štarte kopíruje odkaz (1718-1721 → 1824-1832); bez Wi-Fi návod USB (1839-1856) | Viac → Prepojenia (E1a odkaz, živé ovládanie E1b) |
| S17 | to isté – podržanie | ten istý | 1725-1728 | Odkaz do schránky | Tlačidlo „Kopírovať odkaz“ (e2a-1 b. 5) |
| S18 | „Fotoaparát pre PC“ | `settings_pc_camera_holder` :1497 | 1730-1731 → …/pccamera/PcCameraActivity.kt:484-486 | PcCameraActivity; len s kamerou | Viac → Prepojenia |
| S19 | „Pre rýchly prenos povoľ Galérii+ beh bez obmedzení“ | `settings_pc_server_battery_holder` :1521 | 1737-1758 | Systémové nastavenia batérie; riadok len pri obmedzení | Viac → Prepojenia |
| S20 | „Prepojiť telefón“ | `settings_family_pairing_holder` :1546 | 1761-1764 | PairingActivity | Viac → Prepojený telefón |
| S21 | „Zálohovať osoby“ | `settings_people_backup_holder` :1569 | 1799-1806 (1786-1792) | SAF CreateDocument → `PeopleBackupUi.export` | Viac → Zálohy (E1a odkaz `EXTRA_FOCUS_ROW`) |
| S22 | „Obnoviť osoby“ | `settings_people_restore_holder` :1592 | 1807, 1816-1822 | SAF OpenDocument → `confirmRestore` | Viac → Zálohy |
| S23 | „Automatická záloha osôb“ | `settings_auto_backup_holder` :1615 | 1809-1813 → …/safety/AutoBackupSettings.kt:35, 79-99 | Dialóg: interval + „Zálohovať teraz“ (`backupNow` :101) | Voľba ostáva; „Zálohovať teraz“ Viac v E5 (D9) |
| S24 | „Obnoviť zo zálohy“ | `settings_auto_restore_holder` :1638 | …/safety/AutoBackupSettings.kt:36, 129+ | Výber automatickej zálohy → obnova | Viac → Zálohy |
| S25 | „Skontrolovať aktualizácie“ | `settings_check_updates_holder` :1661 | 839-890 | `AppUpdater.checkForUpdate(force)` → ConfirmationDialog → stiahnuť a nainštalovať; skúšobná kópia nekliknuteľné (840-846) | Viac → Aplikácia (E1a odkaz) |
| S26 | „Čo je nové (história zmien)“ | `settings_changelog_holder` :1699 | 1589-1593 | ChangelogActivity | Viac → Aplikácia |
| S27 | „Vysypať Kôš“ | `settings_empty_recycle_bin_holder` :991 | 806-837 | `showRecycleBinEmptyingDialog` → `emptyTheRecycleBin` | Ostáva (r. 65) |
| S28 | „Vymazať cache“ | `settings_clear_cache_holder` :1733 | 1969-1985 | `cacheDir.deleteRecursively()` bez potvrdenia | Ostáva + potvrdenie (E2a) |
| S29 | „Exportovať obľúbené“ / „Importovať obľúbené“ | :1756 / :1771 | 1987-2018 / 2047-2067 | CREATE_DOCUMENT / GET_CONTENT | Ostáva (r. 73) |
| S30 | „Exportovať nastavenia“ / „Importovať nastavenia“ | :1786 / :1801 | 2096-2190 / 2192+, načítanie 196-200; `SHOW_ALL` sa importuje (2307) | Súbor nastavení | Ostáva (OD-7) |

## Najdôležitejšie zistenia

1. **Riadok stavu na Domove má od 0.68 dve vetvy** (MA:704-714, 906): pri „spracované, chýba model“ spustí
   `SearchScreen.downloadClip` = `TASK_CLIP` (stiahne model a spracuje fotky, SearchScreen.kt:186-196), inak `TASK_ALL` bez potvrdenia a s `allowMetered=false`. Nastavenia spúšťajú `TASK_ALL`
   s `allowMetered=true` (SA:1438-1451). Vetvu „chýba model → TASK_CLIP“ plán ani `IndexStartFlow` (e2a-1 b. 6) nemajú → CHÝBA.
   Rozdiel v `allowMetered` treba v `IndexStartFlow` zjednotiť.
2. **Pokračovanie po dennom limite visí na `MainActivity.onResume`** → `IndexingService.autoScanIfStale` (MA:1260). Ťuk na
   obe notifikácie spracovania otvára launch intent (IS:843-848, 891). Pri presune do kariet musí volanie ostať v aktivite.
3. **`MainActivity` nemá `onSaveInstanceState` ani `onNewIntent`** (grep). `STATE_TAB` aj `EXTRA_TAB` sú úplne nové. Úvodná
   stránka sa nastavuje pri každom `onCreate` (MA:486-503), takže D1 platí presne, ako ho opísala oponentúra.
4. **„Dočasne zobraziť vylúčené“ Fotky neovplyvní** (`Visibility` berie `excludedFolders` vždy, …/helpers/Visibility.kt:46;
   RecentPaths.kt:3-5). „Dočasne zobraziť skryté“ áno, ale prepnutie neobnoví cache Posledných (MA:1707-1713). Bod 4
   zadania e1a-1 (d7) treba upresniť.
5. **Počty na Preskúmať idú mimo filtra súkromia:** osoby (MA:595-596), dokumenty `countWithText` (MA:602), miesta
   `countGeotagged` (MA:607). Presun 1 : 1 na kartu Hľadať by tento únik počtov preniesol (pravidlo 2, d4).
6. **Dva vstupy na Podobné a duplikáty sa správajú rôzne:** Domov s `preferredTab` a bez indexu spustí `TASK_PHASH`
   bez potvrdenia (MA:818-828), Preskúmať bez záložky a bez spustenia (MA:566-568). Pri zlúčení do jedného riadku vo Viac
   treba určiť správanie.
7. **Dlaždica Spomienky je vždy viditeľná** (MA:694-696, karta Preskúmať MA:551-553). Plánovaný odkaz „Všetky spomienky ›“
   pri karte Spomienka, ktorá sa ukáže len s nájdenou spomienkou (MA:863-874), by bez spomienok vstup do MemoriesActivity
   stratil.
8. **⋮ „Nastaviť ako predvolený priečinok“ predvolený priečinok ruší** (MA:1504 → 2412-2415). Titulok
   (M/menu_main.xml:58) má byť `unset_as_default_folder` („Odobrať predvolený priečinok“). Ďalej: „Ďalšie aplikácie Fossify“ sa
   vo foss nikdy neukáže (app/src/foss/res/values/bools.xml:4), odkaz do Hľadania je aj v PICK (MA:395-397, 1484; d3) a
   vetva SET_WALLPAPER v MainActivity sa systémovým výberom nespustí (MAN:84-111; explicitným intentom áno, MAN:87).
9. *(doplnené po kontrole)* **Mazanie priečinkov z hlavnej obrazovky dnes môže prebehnúť bez potvrdenia:** po hesle na mazanie
   (DA:653-655) aj pri `skipDeleteConfirmation` (DA:657). Platí aj pri výbere pre inú appku cez GET_CONTENT `image/*`/`video/*`,
   kde je podržanie zapnuté (MA:2497). E2a (e2a-1 b. 3) to rieši v DirectoryAdapter; E1a nesmie podržanie v GET_CONTENT potichu zmeniť.
10. *(doplnené po kontrole)* **Vstup späť z „Zobraziť všetko“** (MediaActivity.kt:722-727) spúšťa novú MainActivity – v hlavnej
   tabuľke chýbal; po E1a musí naďalej viesť na úvodnú kartu (X23).

## Neoverené

- Ktoré priečinky (vylúčené, skryté) MediaFetcher a `getCachedDirectories` vynechajú z mriežky Priečinkov (r. 37). Čítal som len
  `gotDirectories`, nie celý MediaFetcher.
- Presná podmienka, za ktorej je virtuálny priečinok Obľúbené v mriežke, keď ho používateľ odopne (r. 38, D2). Overil som len
  MA:2154-2163 a pripnutie MA:347-350.
- ~~Ktorú záložku otvorí CompareListActivity bez `EXTRA_TAB` (r. 52).~~ Overené pri kontrole: uloženú `PREF_TAB` (…/activities/CompareListActivity.kt:91-95).
- Čo robí `IndexingService` s CLIP pri `allowMetered=false` na mobilných dátach (r. 33).
- `launchMoreAppsFromUsIntent` a `checkWhatsNew` s prázdnym zoznamom (MA:2747-2751) sú v commons. Ich správanie som nečítal.
- Či systém doručí GET_CONTENT `*/*` do MainActivity, keď filter (MAN:100-110) `*/*` neuvádza (X2).
- Či MediaActivity bez `SKIP_AUTHENTICATION` (widget X8) pýta PIN pri zamknutom priečinku.
- Správanie `RESET_TASK_IF_NEEDED` pri bežiacej úlohe (X11) som len odvodil z príznakov, na zariadení som ho neskúšal.

## Zmeny po nezávislej kontrole

Kontrolór prešiel nezávisle: `menu_main.xml`, `menu_main_intent.xml`, `menu_bottom_nav.xml`, `cab_directories.xml`,
`cab_photo_paths.xml`, všetky vetvy `setOnMenuItemClickListener` (MA:1487-1511) a `refreshMenuItems` (MA:1426-1454), všetky
`setOnClickListener`/`setOnRefreshListener`/poslucháče lišty a pagera v MA (grep), `DirectoryAdapter` (konštruktor, CAB,
mazanie, odkaz na plochu), `PhotoPathsAdapter` (CAB, mazanie), všetky intent-filtre v `AndroidManifest.xml`, miesta, kde MA
číta intent (MA:296-308, 1391-1424, 1955-2012), všetky `PendingIntent`/`setContentIntent` v `app/src/main`, všetky
`MainActivity::class` mimo MA a spúšťače v `SettingsActivity`. Ostatné riadky sedia s kódom (cieľ, extras, podmienka).

**Opravené (nesprávne v pôvodnej verzii):**
1. r. 23 Späť – poradie: otvorené hľadanie sa zatvára **prvé** (blok návratu na úvodnú stránku sa pri ňom preskočí, MA:1342,
   1357-1359), nie tretie; zatvorenie hľadania a podpriečinky platia aj v PICK.
2. r. 33 Riadok stavu – vetva „chýba model“ nevolá „len stiahnutie modelu“, ale `SearchScreen.downloadClip` = `TASK_CLIP`
   (stiahne model a spracuje fotky; SearchScreen.kt:186-196). Rovnako v zisteniach č. 1. Verdikt **CHÝBA** ostáva.
3. r. 39 a X2 – podržanie v Priečinkoch nie je vypnuté pri každom výbere pre inú appku: vypína ho len PICK a GET_CONTENT `*/*`
   (MA:2497 → DA:117, 162). Pri GET_CONTENT `image/*`/`video/*` je podržanie s menu vrátane Zmazať zapnuté.
4. r. 52 – CompareListActivity bez `EXTRA_TAB` otvorí uloženú záložku `PREF_TAB` (CompareListActivity.kt:91-95); presunuté
   z „Neoverené“ medzi overené.
5. X4 – „vetva SET_WALLPAPER sa zvonka nespustí“ platí len pre systémový výber; MainActivity je exportovaná (MAN:87),
   explicitný intent ju spustiť môže (či to niekto robí, neoverené). Rovnako v zisteniach č. 8.

**Spresnené:**
6. r. 1 – v PICK pri `searchAllFilesByDefault` otvorenie poľa spustí SearchActivity (MA:1475-1477 bez kontroly PICK).
7. r. 4, r. 10 – `show_all` a Sféra nie sú v PICK (`menu_main_intent` ich nemá).
8. r. 25 – po zlyhaní výpočtu ostáva poslucháč z predošlého úspechu (poslucháč sa nastavuje len pri úspechu, MA:818).
9. r. 37 – ťuk na dočasný priečinok (`tempFolderPath`) nerobí nič (MA:2503).
10. r. 38 – Obľúbené sa vyradia aj pri skrytej miniatúre a `!shouldShowHidden` (MA:2095-2103).
11. r. 39 – mazanie priečinka: po hesle na mazanie a pri `skipDeleteConfirmation` **bez potvrdenia** (DA:653-657); Kôš
    má vlastné potvrdenie vyprázdnenia (DA:660-670).
12. r. 42 – prázdny stav bez odkazu pri otvorenom hľadaní (MA:2439-2442) a na Androide 11+ bez prístupu ku všetkým súborom
    (MA:2444-2447).
13. r. 44 – „extra akcia“ je na Posledných vždy skrytá (MA:1064-1078, PPA:143-146); mazanie = heslo → ConfirmationDialog →
    Kôš / natrvalo (PPA:347-374).
14. r. 57 – dialóg z PC len pri zmene počtu označených (PcMarkedPrompt.kt:66). r. 58 – DataSafetyUi aj v PICK (MA:1270).

**Doplnené riadky:**
15. r. 61 – dialóg „Čo je nové“ z commons (`checkWhatsNewDialog` MA:341, 2747-2751); účinok neoverený.
16. r. 62 – automatické akcie pri štarte a návrate (MA:290-293, 374-378, 1259-1267), ktoré musia ostať v aktivite.
17. X23 – návrat z „Zobraziť všetko“ cez `switchToFolderView` (MediaActivity.kt:722-727) – jediný ďalší interný
    `startActivity(MainActivity)` mimo Splash, SetWallpaper a PhotoVideo; v E1a musí ostať.
18. Zistenia č. 9 (mazanie priečinkov bez potvrdenia, aj v GET_CONTENT) a č. 10 (X23).

**Overené bez zmeny (výber):** konštanty `PAGE_*` (MPA:22-25), `start_page` (MA:488-491, SA:1397-1426, nie v exporte),
viditeľnosť všetkých položiek ⋮ (MA:1432-1452), ciele všetkých dlaždíc a kariet Domova a Preskúmať (MA:551-572, 682-717),
počty bez filtra súkromia (MA:594-610), `openRecentPhoto` (MA:1149-1157), `Visibility` a `RecentPaths` (r. 11, 13, 43),
`showAllMedia` (MA:1669-1682), `itemClicked`/`handleMediaIntent` (MA:2062-2088), `setAsDefaultFolder` (MA:2412-2415) a titulok
(M/menu_main.xml:58, values-sk/strings.xml:31-32), notifikácie X11-X16 (IS:829-865, 891; IndexLimitNotice.kt:49-73;
FamilySend.kt:199-228; HttpSyncService.kt:278-293; SphereStitchService.kt:349-417), `shortcuts.xml` neexistuje, X17-X20,
tabuľka 3 S1-S30 (najmä S1, S4, S7-S9, S11-S14, S16, S20, S28 čítaním obsluhy), `advancedHolders` = 11 riadkov bez `face_v2`
(SA:1558-1570), takže **CHÝBA** pri S8 platí.

**Formát:** znak `|` vnútri kódu v riadkoch r. 39, X1, X9, X10, X11, X16 rozbíjal stĺpce tabuliek; príznaky intentov sú teraz
zapísané `A + B` (napr. `NEW_TASK + CLEAR_TASK`), obsah sa nemenil.
