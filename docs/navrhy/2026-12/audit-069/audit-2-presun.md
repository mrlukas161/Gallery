# Audit 0.69 – časť 2: funkcie MainActivity na presun do kariet a riziká E1a

Stav kódu: vetva `ui069-e0`, commit `2c765834b` (hotová 0.68.0), len čítanie. Gradle ani git operácie okrem čítania som nespúšťal.
Cesty sú relatívne ku koreňu repozitára. `MA` = `app/src/main/kotlin/org/fossify/gallery/activities/MainActivity.kt` (2770 riadkov).

**Čo som prešiel:** celý `MA` (rozsahy funkcií som spočítal skriptom podľa zátvoriek a ručne skontroloval), `res/layout/activity_main.xml`,
`page_recent.xml`, korene `page_home.xml` a `page_explore.xml`, `res/menu/menu_main.xml`, `menu_main_intent.xml`, `menu_bottom_nav.xml`,
`adapters/MainPagesAdapter.kt`, `adapters/PhotoPathsAdapter.kt` (výber), `helpers/RecentPaths.kt`, `PhotoGridState.kt`, `PathTransfer.kt`,
`Visibility.kt`, `Config.kt` (dočasné príznaky), `safety/TestCopyNotice.kt`, `safety/DataSafetyUi.kt` (`onResume`), manifest (MainActivity),
`app/detekt-baseline.xml`, `detekt.yml`, `app/src/test/kotlin/org/fossify/gallery/ui/MainScreenSmokeTest.kt`. Z commons 6.1.6 (AAR v Gradle cache) som cez
`javap` čítal `MyViewPager`, `MySearchMenu`, `EdgeToEdgeActivity`, `MyRecyclerViewAdapter`. Zmeny 0.68 v `MA`: `git diff 322f702dd..HEAD` (+34/−40).

**Čo sa v 0.68 zmenilo v mojej časti (plán to ešte nemá):**
- Posledné filtrujú cez spoločný `Visibility` a `RecentPaths.visible` so stropom `RecentPaths.LIMIT = 3000` (`MA:1131-1133`, `app/src/main/kotlin/org/fossify/gallery/helpers/RecentPaths.kt:8-18`). Vlastný filter z plánu („MA r. 1103–1131“) už neexistuje.
- Riadok stavu na Domove má nové vetvy: denný limit Androidu (`pausedByLimit`, `MA:900, 910`) a „spracované, chýba model“, keď ťuk stiahne model CLIP namiesto spustenia spracovania (`homeClipModelMissing`, `MA:704-712, 880-881, 906, 913-914`).
- Uvítanie ide cez `TestCopyNotice.showThen` (skúšobná kópia ukáže upozornenie namiesto uvítania, `MA:406`).
- `PhotoGridState` existuje (`helpers/PhotoGridState.kt:6-15`), používa ho len `PhotoGridActivity` (r. 83, 104). Hlavná obrazovka ho nepoužíva.

Pri plánovaných kartách sa riadim `plan-etapy.md` kap. 2.2 a rozhodnutiami OD-1 (Priečinky sa nepresúvajú), D11 (E1a = čistý presun), D12 (Spomienka ako pevný riadok nad Fotkami)
a zadaním `zadania69/e1a-1.md` bod 3 (Fotky = Posledné + Spomienka, Hľadať = Ľudia + Miesta, Viac = obsah Domova). Nový dizajn nenavrhujem.

---

## 1. Funkcie MainActivity podľa budúcich kariet (hlavná tabuľka)

Stĺpec „polia“: **Č** = číta, **Z** = zapisuje. „Pohľady“ sú `binding.*`. Riadky sú zoradené podľa karty.

| # | Karta | Funkcia | `MA` od–do | Polia a cache (Č/Z) | Odkiaľ sa volá | Poznámka k presunu |
|---|---|---|---|---|---|---|
| 1 | Fotky | `loadRecentPage()` | 1034–1081 | Č/Z `mRecentPaths`, `mRecentLoading`, `mRecentLoadedAt`; pohľady `pageRecent.*` | `onPageSelected(PAGE_RECENT)` 463-465; štart na Posledných 500; `invalidateRecent` 1144 | Pri každom načítaní vytvorí NOVÝ `PhotoPathsAdapter` (1064). Výber starého adaptéra sa pritom neukončí (riziko B5). `onDeleted` volá `refreshHome(force = true)` (1073), čo je ťažký prepočet Domova. Po E1a to musí ísť cez spoločný držiak (kap. 3). Riadok 1062 je v detekt baseline (`MaxLineLength`, baseline r. 1000), po presune ho treba zalomiť. |
| 2 | Fotky | `setupRecentGrid()` | 1085–1094 | prefs `galeria_faces`/`recent_columns`; `GridZoom.setup`; farba fast-scrollera | `loadRecentPage` 1041 | Presun 1:1. `app:layoutManager` v `page_recent.xml:31` musí ostať (pravidlo 5). |
| 3 | Fotky | `queryRecentPaths()` | 1098–1134 | MediaStore, `Visibility(this)`, `RecentPaths.visible` | `loadRecentPage` 1046 (vlákno na pozadí) | Presun 1:1. V baseline má `CyclomaticComplexMethod` (baseline r. 63), ktorý v novom súbore neplatí (B11). |
| 4 | Fotky | `invalidateRecent()` | 1138–1146 | Z `mRecentPaths`, `mRecentLoadedAt`; Č `mainPager.currentItem` | potiahnutie nadol 400; `onResume` 1248-1253; `onDeleted`/`onChanged` adaptéra 1072, 1077; **`checkLastMediaChanged` 2631** (kód Priečinkov) | Volá ho aj kód, ktorý ostáva v MainActivity (2631). PhotosTab preto musí ponúknuť verejné „knižnica sa zmenila“, prípadne cez držiak. Podmienka „som na obrazovke“ sa mení z `PAGE_RECENT` na „karta Fotky je aktívna“. |
| 5 | Fotky | `openRecentPhoto(path)` | 1149–1157 | Č `mRecentPaths`; Z `PathTransfer.forViewer` | `onClick` adaptéra 1068 | Presun 1:1 (`SHOW_ALL=false`, `SKIP_AUTHENTICATION=true`). |
| 6 | Fotky | `refreshHomeMemories(force)` (karta Spomienka) | 836–877 | Č/Z `mHomeMemories`, `mHomeMemoriesComputedAt`, `mHomeMemoriesRunning`; pohľady `pageHome.homeMemories*` | `refreshHome` 771 | D12: pevný riadok nad mriežkou Fotiek. Brzda `HOME_MEMORIES_MIN_INTERVAL` (30 min, 197) sa prenesie. `mHomeMemories` dnes číta aj Preskúmať (592), kap. 3. Prázdne spomienky kartu skryjú (864). |
| 7 | Fotky | obsluha potiahnutia nadol (lambda) | 400 | – | `onCreate` | Do `PhotosTab.bind()`. |
| 8 | Fotky | opätovný ťuk na kartu = hore | 435 | – | `setOnItemReselectedListener` 433-440 | Do `onReselected()`. |
| 9 | Fotky | časti `onResume` | 1215, 1217, 1225, 1247-1253 | Č `mRecentPaths`, `mRecentLoadedAt`; `config.enablePullToRefresh` | `onResume` | Farba fast-scrollera, zapnutie potiahnutia, farba prázdneho stavu a vek cache `RECENT_CACHE_MAX_AGE` (2 min, 200) do `PhotosTab.onResume()`. |
| 10 | Fotky | časť `onPause` | 1299 | – | `onPause` | `recentRefreshLayout.isRefreshing = false` do `PhotosTab.onPause()`. |
| 11 | Fotky | odsadenie mriežky | 331, 1020 | – | `onCreate`, `applyBottomNavPadding` | `recentGrid` je v oboch zoznamoch odsadenia (B6). Pri novom koreni karty treba zoznamy zachovať. |
| 12 | Fotky | farba karty Spomienka | 738 | – | `updatePageColors` (`onResume`) | Do `PhotosTab` (farba karty). |
| 13 | Hľadať | `setupExplorePage()` | 549–575 | – | `onCreate` 315 (v poistke try/catch) | Kliky 7 kariet. Na Hľadať ostanú Ľudia (554-556) a Miesta (557-559). Spomienky (551) idú na Fotky, Dokumenty a Špeciálne (560-565) do Zbierok na Priečinkoch (krok 2), Podobné (566-568) do Viac, Hľadať čokoľvek (569-572) zaniká. **Na r. 574 volá `refreshExploreCounts()` pri KAŽDOM `onCreate`, aj keď stránka nie je na obrazovke** (B9). |
| 14 | Hľadať | `refreshExploreCounts()` | 579–664 | Č/Z `mExploreCountsAt`; Č `mLastHomeStats`, `mHomeMemories`, `mIsThirdPartyIntent`; DB `PeopleDao.getPersons`, `OcrDao.countWithText`, `GeoDao.countGeotagged`; prefs `special_count` | `setupExplorePage` 574; `onPageSelected(PAGE_EXPLORE)` 473-475 | Funkciu treba rozdeliť: počet osôb a miest → SearchTab; dokumenty a špeciálne → čipy Zbierok (krok 2); Podobné → MoreTab; spomienky → PhotosTab. Spoločná brzda je jedna (`HOME_CLEANUP_MIN_INTERVAL`, 585). Po rozdelení ju treba mať po častiach. Baseline: `CyclomaticComplexMethod` (r. 64). |
| 15 | Hľadať | `exploreCardSubtitle(card)` | 669–673 | – | `refreshExploreCounts` | Podtitulok sa hľadá podľa poradia detí. Plán ho nahrádza `android:id`. |
| 16 | Hľadať | opätovný ťuk = hore | 438 | – | 433-440 | Do `onReselected()`. |
| 17 | Hľadať | farby kariet | 733, 739-745 | – | `updatePageColors` | Do SearchTab (len Ľudia, Miesta). |
| 18 | Hľadať | odsadenie koreňa | 1022 | – | `applyBottomNavPadding` | Koreň `NestedScrollView` (`page_explore.xml:2-4`) musí ostať v zozname. |
| 19 | Viac | `setupHomePage()` | 676–721 | Č `homeClipModelMissing`, `mIsThirdPartyIntent` | `onCreate` 316 (v poistke) | Pole `home_search` (682) zaniká. Dlaždice Ľudia, Dokumenty, Miesta, Spomienky, Fotoaparát a Obľúbené (685-703) idú podľa tabuľky 1.4 na iné karty. Na Viac ostane **riadok stavu** (704-714: `IndexingService.start(TASK_ALL)` ALEBO `SearchScreen.downloadClip`, z 0.68). Hlavička priečinkov (715-717) zaniká. |
| 20 | Viac | `refreshHome(force)` | 765–774 | – | `onPageSelected(PAGE_HOME)` 468-470; štart na Domove 501 (`force=true`); `onResume` 1243-1245; **`onDeleted` z Posledných 1073 (bez ohľadu na stránku)** | Rozdeliť: cleanup a stav → MoreTab, spomienky → PhotosTab, priečinky zanikajú. Volanie z 1073 nahradiť zneplatnením v držiaku (kap. 3). |
| 21 | Viac | `refreshHomeCleanup(force)` | 778–831 | Č/Z `mHomeCleanupRunning`, `mHomeCleanupComputedAt`, `mLastHomeStats`; `HomeStats.compute` | `refreshHome` 770 | Obsluha ťuku na kartu sa nastaví až po výpočte (818-828). Bez indexu spustí `TASK_PHASH` bez potvrdenia (824-826, krok 2 → `IndexStartFlow`). Brzda `HOME_CLEANUP_MIN_INTERVAL` (194). Riadok 794 má `catch (e: Throwable)`, čo je baseline `TooGenericExceptionCaught` (r. 1398) (B11). |
| 22 | Viac | `refreshHomeStatus()` | 884–921 | Z `homeClipModelMissing` (`@Volatile`, 880-881); Č `IndexingService.liveProgress`, `lastError`, `pausedByLimit` | `refreshHome` 772; ťuk na stav 713; ticker 1290 | Bez brzdy, beží na pozadí. Texty z 0.68 (limit, chýba model) treba preniesť všetky (907-918). |
| 23 | Viac | `scheduleHomeStatusTick()` | 1276–1294 | Č/Z `mHomeStatusHandler`; Č `mainPager.currentItem`, `liveProgress` | `onResume` 1256; sám seba 1292; zastaví `onPause` 1303 | Tik beží každé 2 s na **každej** stránke. Dopyt pustí len na Domove (1287-1288). Bodka na „Viac“ (e1a-1 bod 10) sa má meniť práve vtedy, keď Viac NIE JE na obrazovke. Ticker preto patrí MainActivity alebo držiaku, nie `MoreTab.onShown` (B10). |
| 24 | Viac | `refreshHomeFolders()` | 924–965 | Č `mDirs` | `refreshHome` 773; dialóg FolderSort 716; **`gotDirectories` 2409 (pri každom načítaní priečinkov)** | Zaniká (tabuľka 1.4 r. 22-23). Volanie na r. 2409 v kóde Priečinkov treba odstrániť, inak by siahalo na zrušené pohľady. `FolderSort.kt` ostáva. |
| 25 | Viac | opätovný ťuk = hore | 437 | – | 433-440 | Do `onReselected()`. |
| 26 | Viac | farby | 732, 737 | – | `updatePageColors` | Do MoreTab. Riadky, ktoré sa nafukujú dynamicky, potrebujú `updateTextColors` hneď (vzor 964). |
| 27 | Viac | odsadenie koreňa | 1021 | – | `applyBottomNavPadding` | Koreň `NestedScrollView` (`page_home.xml:2-4`) musí ostať v zozname. |
| 28 | Priečinky (tenký obal) | výber položiek ⋮ podľa stránky | 1430-1437 | Č `mainPager.currentItem`, `config.viewTypeFolders` | `refreshMenuItems` | Do `FoldersTab.prepareMenu()`. Kód dialógov ostáva v MA. |
| 29 | Priečinky | pole hľadania = filter | 1467-1485 | Č/Z `mDirsIgnoringSearch`; `config.searchAllFilesByDefault` | `MySearchMenu` | `searchMode() = FILTER`. Prepnutie na Priečinky (1470-1474) sa po OD-3 ruší. Pozri B4. |
| 30 | Priečinky | odkaz „Prepnúť na vyhľadávanie súborov“ | 395-397 | – | `onCreate` | Ostáva pod filtrom (`directories_switch_searching`). V PICK skryť (d3). |
| 31 | Priečinky | Späť v podpriečinkoch | 1348-1350, 1360-1369 | Č/Z `mCurrentPathPrefix`, `mOpenedSubfolders` | `onBackPressedCompat` | Kód ostáva v MA, FoldersTab ho len volá („má čo vrátiť“). |
| 32 | Priečinky | opätovný ťuk = hore | 436 | – | 433-440 | `onReselected()`. |
| 33 | Priečinky | ukončenie výberu pri prepnutí | – (dnes chýba) | `getRecyclerAdapter()?.finishActMode()` (vzor 1881, 1888) | – | `FoldersTab.onHidden()` (R4). Dnes `onPageSelected` 445-476 výber neukončí. |

Hlavná tabuľka má **33 riadkov**. Kód Priečinkov (`getDirectories`, `gotDirectories`, `setupAdapter`, dialógy zoradenia/filtra/zobrazenia, stĺpce, zoom,
`deleteFolders`, `checkInvalidDirectories`, `checkLastMediaChanged` a ďalšie) sa podľa OD-1 nepresúva. Je v tabuľke 2.

## 2. Ostáva v MainActivity (nepatrí žiadnej karte)

| Funkcia | `MA` od–do | Účel | Poznámka pre E1a |
|---|---|---|---|
| `onCreate` | 275–407 | `DataSafetyUi.blockIfNewerData` 278; pri `savedInstanceState == null` zrušenie dočasných príznakov, priečinok tmp, Kôš, `NewPhotoFetcher`, `FamilyAutoSync.onAppStarted`, `DataSafetyUi.onAppStarted` (282-294); príznaky intentu 296-308; poistka 313-325; menu 327-328; edge-to-edge 330-337; Čo je nové 341; aktualizácie 342-344; migrácie pripnutia a filtra 347-368; widgety, sledovanie súborov 370-371; auto spracovanie 374-378; hlásenie chyby štartu 381-393; povolenia + upozornenie/uvítanie 406 | Poistka musí obaliť aj `bind()` nových kariet a `mStartupError` (216) ohlásiť chybu. |
| `setupPages` | 411–505 | pager, lišta, `onPageSelected`, PICK, úvodná stránka | Prepísať na `MainTab` (+ `@SuppressLint` 410 pre 485). |
| `maybeShowIntro` | 509–522 | prvé spustenie, `TASK_ALL` po „Spustiť“ | Uvítanie je samo potvrdením (e2a-1 bod 6). |
| `showThemedMessageDialog` | 526–546 | dialóg cez `getAlertDialogBuilder` + `setupDialogStuff` | Uvítanie a chyba štartu. |
| `updatePageColors` (časť lišty) | 726–762 (748-758 lišta) | farby spodnej lišty | Časť stránok rozdeliť do kariet (riadky 12, 17, 26). |
| `setupBottomNavPadding`, `applyBottomNavPadding` | 971–999, 1001–1029 | odsadenie pod lištou | Zoznam pohľadov (1018-1023) brať z `paddedScrollViews()` kariet (B6). |
| `handleMediaPermissions` | 1159–1167 | povolenia + MANAGE_MEDIA | – |
| `onStart`/`onResume`/`onPause`/`onStop`/`onDestroy` | 1169–1172, 1174–1271, 1296–1304, 1306–1319, 1321–1337 | životný cyklus | `onResume`: PC dialóg 1178, `autoScanIfStale` 1259-1262, rodina 1265-1267, `DataSafetyUi.onResume` 1270 ostávajú. Časti kariet rozoslať cez `onResume()`/`onPause()` kariet. |
| `onBackPressedCompat` | 1339–1374 | Späť: filter → podpriečinky → úvodná stránka → zavrieť | `start_page` (1343-1345) → `start_tab`. |
| `checkPcMarkedDeletions` | 1379–1389 | dialóg z PC pri `onResume` (v PICK nie) | Na každej karte (pravidlo 8). Po zmazaní obnoví len priečinky (1386-1387), Fotky nie (B5). |
| `onActivityResult` | 1391–1424 | výsledok PICK/GET_CONTENT/tapety | Neodsúvať. |
| `refreshMenuItems` (spoločná časť) | 1426–1454 | ⋮ | Časť podľa stránky do `prepareMenu()`. |
| `setupOptionsMenu`, `updateMenuColors` | 1456–1512, 1514–1516 | menu a `MySearchMenu` | B4. |
| `storeStateVariables` | 1520–1529 | porovnanie nastavení v `onResume` | Priečinky. |
| `getRecyclerAdapter` *(doplnené po kontrole)* | 1518 | `binding.directoriesGrid.adapter as? DirectoryAdapter` (kód Priečinkov) | Volajú ho `onResume` 1186, 1190, 1200, 1205, 1218; `showSortingDialog` 1656; `changeViewType` 1689; zoom 1881, 1888; `columnCountChanged` 1946; `getCurrentlyDisplayedDirs` 2605. Cez neho pôjde `finishActMode` vo `FoldersTab.onHidden()` (hlavná tabuľka r. 33), preto ho FoldersTab potrebuje cez MainActivity. |
| `startNewPhotoFetcher`, `removeTempFolder`, `checkOTGPath`, `checkDefaultSpamFolders` | 1531–1590 | štart | – |
| `tryLoadGallery` | 1592–1617 | povolenia → predvolený priečinok → `showAll`/priečinky | OD-5: `showAll` sa nemení. B2 (predvolený priečinok po otočení). |
| `launchSearchActivity` | 1634–1643 | SearchActivity + zavretie poľa | Volá ho odkaz Priečinkov aj pole na iných kartách (OD-3). |
| `showAllMedia` | 1669–1682 | trvalý režim (OD-5) | Bez zmeny. |
| Rozpoznanie intentu `is*Intent`, `has*Data`, `is*Type`, `anyExtraMimeTypeStartingWith` | 1951–2012 | PICK, GET_CONTENT, tapeta | Bez zmeny. |
| `fillExtraOutput`, `fillPickedPaths`, `fillIntentPath` | 2014–2060 | výsledok výberu | Bez zmeny. |
| `itemClicked`, `handleMediaIntent` | 2062–2072, 2074–2088 | otvorenie priečinka cez `startActivityForResult(PICK_MEDIA)` | Volajú ho aj Obľúbené z Domova (702), budúce čipy Zbierok a Sféry. Karta ho musí volať cez MainActivity (kód žiadosti 186 a `onActivityResult`). |
| `openDefaultFolder`, `setAsDefaultFolder` | 2417–2433, 2412–2415 | predvolený priečinok | B2. |
| `checkRecycleBinItems` | 2641–2660 | čistenie Koša po 30 dňoch | – |
| `checkWhatsNewDialog`, `checkForAppUpdate` | 2747–2751, 2753–2769 | Čo je nové, aktualizácie (nie v PICK) | – |
| Celý kód Priečinkov | 1619–1632, 1645–1667, 1684–1949, 2090–2410, 2435–2640, 2665–2745 | `DirectoryOperationsListener` (`refreshItems`, `recheckPinnedFolders`, `updateDirectories`, `deleteFolders`) | OD-1. `checkLastMediaChanged` (2616-2639) volá `invalidateRecent` (2631). Treba ho prepojiť s Fotkami. |

## 3. Členské polia MainActivity a ich používatelia

Typy sú z deklarácií. „Budúca karta“ určuje, kam pole patrí po E1a. Používatelia sú vypísaní ako funkcia:riadok.

| Pole | Typ | `MA` r. | Používatelia | Budúca karta |
|---|---|---|---|---|
| `isSearchBarEnabled` (override) | `Boolean` | 183 | `EdgeToEdgeActivity` (commons, farby hornej lišty) | MainActivity |
| `mIsPickImageIntent` | `Boolean` | 206 | onCreate 296,303; getDirectories 1626; handleMediaIntent 2081; gotDirectories 2120 | MainActivity (PICK) |
| `mIsPickVideoIntent` | `Boolean` | 207 | onCreate 297,304; getDirectories 1627; handleMediaIntent 2082; gotDirectories 2121 | MainActivity |
| `mIsGetImageContentIntent` | `Boolean` | 208 | onCreate 298,305; getDirectories 1626; handleMediaIntent 2081; gotDirectories 2120 | MainActivity |
| `mIsGetVideoContentIntent` | `Boolean` | 209 | onCreate 299,306; getDirectories 1627; handleMediaIntent 2082; gotDirectories 2121 | MainActivity |
| `mIsGetAnyContentIntent` | `Boolean` | 210 | onCreate 300,307; handleMediaIntent 2083 | MainActivity |
| `mIsSetWallpaperIntent` | `Boolean` | 211 | onCreate 301,308; handleMediaIntent 2077 | MainActivity |
| `mAllowPickingMultiple` | `Boolean` | 212 | onCreate 302; handleMediaIntent 2084 | MainActivity |
| `mIsThirdPartyIntent` | `Boolean` | 213 | onCreate 303,342; setupPages 482; maybeShowIntro 510; **refreshExploreCounts 580; setupHomePage 677; updatePageColors 727; refreshHome 766; refreshHomeFolders 925**; setupBottomNavPadding 972; onResume 1265; **scheduleHomeStatusTick 1278**; onBackPressedCompat 1342; checkPcMarkedDeletions 1381; onActivityResult 1396; refreshMenuItems 1427; setupOptionsMenu 1457,1470; showAllMedia 1674 | **zdieľané (všetky karty, len čítanie)** |
| `mStartupError` | `String?` | 216 | onCreate 318,381,382 | MainActivity (poistka) |
| `mIsGettingDirs` | `Boolean` | 217 | onPause 1300; getDirectories 1620,1625; gotDirectories 2091 | Priečinky (ostáva v MA) |
| `mLoadedInitialPhotos` | `Boolean` | 218 | onResume 1194; checkPcMarkedDeletions 1386; toggleTemporarilyShowHidden 1708; toggleTemporarilyShowExcluded 1726; gotDirectories 2371; checkPlaceholderVisibility 2436-2437 | Priečinky |
| `mShouldStopFetching` | `Boolean` | 219 | getDirectories 1624; showFilterMediaDialog 1662; gotDirectories 2092,2177,2304 | Priečinky |
| `mWasDefaultFolderChecked` | `Boolean` | 220 | tryLoadGallery 1601,1603 | MainActivity (B2) |
| `mWasMediaManagementPromptShown` | `Boolean` | 221 | handleMediaPermissions 1162,1163 | MainActivity |
| `mLatestMediaId` | `Long` | 222 | setupLatestMediaId 2610; checkLastMediaChanged 2625,2626 | Priečinky (spúšťa aj zneplatnenie Fotiek) |
| `mLatestMediaDateId` | `Long` | 223 | setupLatestMediaId 2611; checkLastMediaChanged 2625,2627 | Priečinky |
| `mCurrentPathPrefix` | `String` | 226 | onBackPressedCompat 1350,1361,1366; setupAdapter 2486,2507 | Priečinky |
| `mOpenedSubfolders` | `ArrayList<String>` | 229 | onBackPressedCompat 1365,1366; setupAdapter 2508 | Priečinky |
| `mDateFormat` | `String` | 231 | len zápis onResume 1180, **nikde sa nečíta** | – (mŕtve pole, nechať) |
| `mTimeFormat` | `String` | 232 | len zápis onResume 1181, **nikde sa nečíta** | – (mŕtve pole, nechať) |
| `mLastMediaHandler` | `Handler` | 233 | onPause 1302; checkLastMediaChanged 2621,2634 | Priečinky |
| `mTempShowHiddenHandler` | `Handler` | 234 | onStart 1171; onStop 1310,1317; onDestroy 1328 | MainActivity |
| `mZoomListener` | `MyRecyclerView.MyZoomListener?` | 235 | setupListLayoutManager 1871; initZoomListener 1877,1893; setupAdapter 2512 | Priečinky |
| `mLastMediaFetcher` | `MediaFetcher?` | 236 | onDestroy 1333; gotDirectories 2118-2320 | Priečinky |
| `mDirs` | `ArrayList<Directory>` | 237 | **refreshHomeFolders 937 (Domov)**; onResume 1211; onBackPressedCompat 1367; changeViewType 1689; gotDirectories 2107,2382,2406; setupAdapter 2485,2509; excludeSpamFolders 2671 | Priečinky (Domov zaniká, tým zdieľanie končí) |
| `mDirsIgnoringSearch` | `ArrayList<Directory>` | 238 | setupOptionsMenu 1481; setupAdapter 2490 | Priečinky |
| `mRecentPaths` | `ArrayList<String>` | 241 | loadRecentPage 1035,1060,1066; invalidateRecent 1139; openRecentPhoto 1150; onResume 1249 | Fotky |
| `mRecentLoading` | `Boolean` | 242 | loadRecentPage 1035,1040,1054 | Fotky |
| `mRecentLoadedAt` | `Long` | 243 | loadRecentPage 1061; invalidateRecent 1140; onResume 1250 | Fotky |
| `mHomeStatusHandler` | `Handler` | 246 | scheduleHomeStatusTick 1277,1282; onPause 1303 | **zdieľané: stav na Viac + bodka na lište** (B10) |
| `mExploreCountsAt` | `Long` | 249 | refreshExploreCounts 585,589 | brzda pre počty Hľadať (rozdeliť, riadok 14) |
| `mBottomNavPaddingApplied` | `Boolean` | 252 | setupBottomNavPadding 993; applyBottomNavPadding 1002,1012 | MainActivity |
| `mHomeCleanupComputedAt` | `Long` | 255 | refreshHomeCleanup 784,800 | Viac (držiak) |
| `mHomeCleanupRunning` | `Boolean` | 256 | refreshHomeCleanup 779,788,799 | Viac (držiak) |
| `mLastHomeStats` | `HomeStats.Result?` | 259 | Z refreshHomeCleanup 803,814 (Domov); Č **refreshExploreCounts 591 (Preskúmať)** | **dnes zdieľané Domov ↔ Preskúmať**; po E1a len Viac (karta Podobné ide z Preskúmať do Viac, 1.4 r. 35) |
| `mHomeMemories` | `List<Memories.Memory>?` | 263 | Z refreshHomeMemories 857 (Domov); Č **refreshExploreCounts 592 (Preskúmať)** | **dnes zdieľané Domov ↔ Preskúmať**; po E1a obe použitia na Fotkách (1.4 r. 14, 30) |
| `mHomeMemoriesComputedAt` | `Long` | 264 | refreshHomeMemories 842,856 | Fotky (držiak) |
| `mHomeMemoriesRunning` | `Boolean` | 265 | refreshHomeMemories 837,846,855 | Fotky (držiak) |
| `mStoredAnimateGifs` | `Boolean` | 267 | onResume 1185; storeStateVariables 1524 | Priečinky |
| `mStoredCropThumbnails` | `Boolean` | 268 | onResume 1189; storeStateVariables 1525 | Priečinky |
| `mStoredScrollHorizontally` | `Boolean` | 269 | onResume 1193; storeStateVariables 1526 | Priečinky |
| `mStoredTextColor` | `Int` | 270 | onResume 1199; storeStateVariables 1521 | Priečinky |
| `mStoredPrimaryColor` | `Int` | 271 | onResume 1204; storeStateVariables 1522 | Priečinky |
| `mStoredStyleString` | `String` | 272 | onResume 1210; storeStateVariables 1527 | Priečinky |
| `binding` | `ActivityMainBinding` (lazy) | 273 | všade | MainActivity. Karty dostanú svoj podstrom (`pageRecent`, `pageExplore`, `pageHome`, `directoriesHolder`). |
| `homeClipModelMissing` (`@Volatile`) | `Boolean` | 880–881 | setupHomePage 705; refreshHomeStatus 906 | Viac |

Konštanty v `companion object` (185–204): `PICK_MEDIA` 186 a `PICK_WALLPAPER` 187 → MainActivity; `LAST_MEDIA_CHECK_PERIOD` 188 → Priečinky;
`HOME_FOLDERS_COUNT` 191 → zaniká; `HOME_CLEANUP_MIN_INTERVAL` 194 → Viac **aj** brzda počtov na Hľadať (585); `HOME_MEMORIES_MIN_INTERVAL` 197 → Fotky;
`RECENT_CACHE_MAX_AGE` 200 → Fotky; `HOME_STATUS_TICK` 203 → ticker (B10).

### 3.1 Stav zdieľaný medzi budúcimi kartami

| Zdieľaný stav / udalosť | Kto zapisuje (dnes) | Kto číta / koho sa týka (po E1a) | Miesto v kóde |
|---|---|---|---|
| `mLastHomeStats` | Viac (`refreshHomeCleanup`) | Viac. Dnes aj Preskúmať, po presune karty Podobné do Viac len Viac | `MA:259, 591, 803, 814` |
| `mHomeMemories` | Fotky (`refreshHomeMemories`) | Fotky. Dnes aj Preskúmať (počet), po presune len Fotky | `MA:263, 592, 857` |
| Zmazanie na Fotkách → prepočet „Na upratanie“ a Spomienok | Fotky (`onDeleted`) | Viac (štatistiky), Fotky (Spomienka) | `MA:1069-1074` → `refreshHome(force)` 765-774 |
| Zmena knižnice → zneplatnenie Fotiek | Priečinky/MA (`checkLastMediaChanged`) | Fotky | `MA:2625-2632` |
| Dočasne zobraziť **skryté** → obsah Fotiek a Spomienok | Priečinky ⋮ (`toggleTemporarilyShowHidden`) | Fotky a Spomienka (`Visibility` číta `temporarilyShowHidden`, `helpers/Visibility.kt:48`) | `MA:1707-1713`. **Dnes cache Posledných nezneplatní** (B7). *Oprava po kontrole:* „Dočasne zobraziť vylúčené“ (`MA:1725-1731`) obsah Fotiek ani Spomienok nemení: `Visibility` číta len `config.excludedFolders`, príznak `temporarilyShowExcluded` nečíta (`helpers/Visibility.kt:42-50`), vylúčené sú na Posledných skryté zámerne (`helpers/RecentPaths.kt:3-5`). |
| Živý stav spracovania | `IndexingService.liveProgress` (statické) | Viac (riadok stavu) + lišta (bodka) | `MA:1276-1294, 898` |
| Režim výberu pre inú appku | `onCreate` 303-308 | všetky karty (nič nenaväzovať) | `MA:213` |
| `MySearchMenu` (nápoveda, poslucháči, skrývanie pri zvitku) | MA | všetky karty | `MA:1236-1240, 1464, 1467-1485` (B4) |
| Brzda počtov `mExploreCountsAt` | Hľadať | po rozdelení Hľadať (osoby, miesta) a Priečinky/Zbierky (dokumenty, špeciálne) | `MA:249, 585-589` |

### 3.2 Návrh spoločného držiaka stavu (D11)

Ide len o to, čo dnes leží v poliach MainActivity a čo musí ostať spoločné. Správanie sa nemení.
- **Vlastník:** MainActivity vytvorí jeden objekt (pracovný názov `MainScreenState`) a odovzdá ho kartám v konštruktore. Dnes tento stav otočenie neprežije
  (všetky polia sa pri `recreate` vynulujú, kap. 4 B3). Čistý presun to môže zachovať. Prežitie otočenia je samostatné rozhodnutie.
- **Obsah (presne dnešné polia):** `homeStats` + `homeStatsAt` + `homeStatsRunning` (`MA:255-259`); `memories` + `memoriesAt` + `memoriesRunning` (`MA:263-265`);
  `clipModelMissing` (`@Volatile`, `MA:880-881`); `isPickMode` (len čítanie, `MA:213`); brzdy počtov po kartách (z `mExploreCountsAt`, `MA:249`).
  `mRecentPaths`, `mRecentLoading` a `mRecentLoadedAt` (`MA:241-243`) môžu ostať súkromné vo `PhotosTab`, ale potrebujú verejné zneplatnenie.
- **Udalosti (dnes priame volania naprieč stránkami):**
  - `libraryChanged()` z `checkLastMediaChanged` (`MA:2631`), z `onDeleted` Fotiek (`MA:1069-1074`) a z dialógu z PC (`MA:1385-1388`, dnes neobnoví Fotky).
  - `visibilityChanged()` z `toggleTemporarilyShowHidden` (`MA:1707-1713`). `toggleTemporarilyShowExcluded` (`MA:1725-1731`) obsah Fotiek ani Spomienok nemení (`helpers/Visibility.kt:42-50`), naň udalosť netreba (oprava po kontrole).
  - Udalosť len **označí** cache za neplatnú (vek 0). Ťažký výpočet (`HomeStats.compute`, `Memories.build`) beží až v `onShown` karty a s pôvodnou brzdou (pravidlo 3).
    Dnes `onDeleted` počíta hneď (`refreshHome(force = true)`, 1073), aj keď je Domov skrytý.
- **Brzdy bez zmeny:** `HOME_CLEANUP_MIN_INTERVAL` 30 s, `HOME_MEMORIES_MIN_INTERVAL` 30 min, `RECENT_CACHE_MAX_AGE` 2 min, `HOME_STATUS_TICK` 2 s (`MA:194-203`).

---

## 4. Riziká pre E1a, ktoré plán ani oponentúra nemajú

| # | Riziko | Miesto v kóde | Čo má E1a spraviť |
|---|---|---|---|
| **B1** | **Pager drží stránky ako pevné deti XML.** `offscreenPageLimit = 3` je nutnosť, nie optimalizácia. `destroyItem` nerobí nič, pohľady sú v `activity_main.xml` priamo v `MyViewPager`. Pri limite nižšom ako počet kariet − 1 by ViewPager zrušil `ItemInfo` stránky, ktorá by ostala v hierarchii bez polohy (dôsledok neoverený). | `MA:419`; `adapters/MainPagesAdapter.kt:16-19`; `res/layout/activity_main.xml:14-99` | `offscreenPageLimit = MainTab.entries.size - 1` a poradie zoznamu pohľadov presne podľa `MainTab`. Lenivé načítanie viazať na `onPageSelected` a explicitné `onShown`, nikdy na `instantiateItem`. |
| **B2** | **Po otočení sa znova otvorí predvolený priečinok.** `mWasDefaultFolderChecked` sa neukladá. Po `recreate` ho `tryLoadGallery` v `onResume` nájde `false` a `openDefaultFolder()` otvorí MediaActivity nad hlavnou obrazovkou (neoverené na telefóne). Netýka sa len studeného štartu z notifikácie (Z3), ale každého otočenia. | `MA:220, 1601-1604, 2417-2433`; manifest `configChanges="orientation"` (`AndroidManifest.xml:86`) – bez `screenSize` otočeniu pri `targetSdk = 36` (`gradle/libs.versions.toml:54`) nezabráni, aktivita sa vytvorí nanovo (podľa dokumentácie Androidu, neoverené spustením; doplnené po kontrole) | Pri `STATE_TAB` ukladať aj „predvolený priečinok už bol otvorený“ (alebo ho otvárať len pri `savedInstanceState == null`). Dymový test: `recreate()` s nastaveným `defaultFolder` nespustí MediaActivity. |
| **B3** | **MainActivity neukladá nič.** Nemá `onSaveInstanceState` ani `onRestoreInstanceState`. Sama sa obnoví len stavová hierarchia pohľadov: stránka pagera (ViewPager SavedState), výber lišty, zvitok RecyclerView a NestedScrollView. Stratí sa: podpriečinky (`mCurrentPathPrefix`, `mOpenedSubfolders`), všetky cache a brzdy. Po každom otočení na Domove sa preto znova počíta `HomeStats` aj `Memories.build` (celý MediaStore), 30-minútová cache neprežije. | `MA` grep `SaveInstanceState` = 0 výskytov; polia 226-229, 241-265 | Pridať `onSaveInstanceState` (`STATE_TAB` + B2). Do zadania doplniť vetu „brzdy neprežijú otočenie, ako dnes“, alebo rozhodnúť, že držiak prežije zmenu konfigurácie. Podpriečinky po otočení sú dnešné správanie, nemeniť. *Doplnené po kontrole:* ručné spustenie stránky v `setupPages` (`MA:488-503`) sa riadi `start_page`, nie obnovenou stránkou. ViewPager obnoví stránku až v `onRestoreInstanceState` (po `onCreate`) a `onPageSelected` pustí len pri inej stránke. Pri `start_page` = Domov sa preto po KAŽDOM otočení spustí `refreshHome(force = true)` (HomeStats + Spomienky), aj keď je na obrazovke iná stránka (odvodené z kódu ViewPager, neoverené spustením). V E1a volať `onShown(first = true)` až pre kartu po obnove (D1), nie pre úvodnú kartu z `onCreate`. |
| **B4** | **`MySearchMenu` je jeden pre všetky stránky a viaže sa len na Priečinky.** (a) Otvorené pole s filtrom ostane otvorené aj po potiahnutí na inú stránku. Pager sa dá ťahať aj s otvoreným hľadaním a nič ho nezavrie. (b) `onResume` prepíše nápovedu podľa `searchAllFilesByDefault` bez ohľadu na stránku. (c) Pri `searchAllFilesByDefault` otvorí pole SearchActivity **aj v režime výberu pre inú appku** (1475 nemá podmienku PICK), takže sa nič nevráti (rovnaká chyba ako d3, iné miesto). (d) `onResume` neobnoví priečinky, kým je pole otvorené (1231-1234). (e) `toggleHideOnScroll` skrýva hornú lištu pri zvitku spoločne pre všetky stránky. Po prepnutí karty môže lišta ostať skrytá (neoverené). | `MA:1236-1240, 1231-1234, 1464, 1467-1485, 1342, 1357-1359`; `activity_main.xml:8-18` | `FoldersTab.onHidden()` → `closeSearch()`. Nápovedu nastavovať v `onShown` karty a riadky 1236-1240 z `onResume` odstrániť (e1a-1 aj tak ruší `searchAllFilesByDefault`). Pole na iných kartách v PICK neotvára SearchActivity (karty sa v PICK nezobrazujú, ale `onSearchOpenListener` treba stráži `mIsThirdPartyIntent`). Dymový test: otvoriť filter na Priečinkoch, prepnúť na Fotky, pole je zavreté. |
| **B5** | **Výber viacerých (CAB) na Fotkách visí nad novým adaptérom.** `invalidateRecent` → `loadRecentPage` nasadí nový `PhotoPathsAdapter` (1064) bez `finishActMode` starého. Spustí to aj `checkLastMediaChanged` každé 3 s pri zmene knižnice (2631), napríklad pri novej fotke z fotoaparátu počas výberu. `updateItems` (`PhotoPathsAdapter.kt:102-118`) by výber ukončil, ale nepoužíva sa. Plán (R4) rieši len prepnutie karty. Výber nezastaví ani lišta, ani potiahnutie pagera. Dnes `onPageSelected` (445-476) žiadny `finishActMode` nemá. | `MA:1034-1081, 1138-1146, 2621-2638`; `adapters/PhotoPathsAdapter.kt:102-118` | Pri prenačítaní Fotiek pri existujúcom adaptéri použiť `updateItems` (alebo najprv `finishActMode`). `onHidden()` ukončí výber na Fotkách aj Priečinkoch. Volať ho z `onPageSelected`, ktoré pokryje ťuk aj potiahnutie. |
| **B6** | **Odsadenie pod spodnou lištou sa nastavuje na dvoch miestach a iba raz.** (1) `setupEdgeToEdge(padBottomImeAndSystem = [directoriesGrid, recentGrid])` prepočíta odsadenie pri každej zmene okrajov (klávesnica). (2) `applyBottomNavPadding` raz pripočíta výšku lišty do „základu“ štyroch pohľadov (`directoriesGrid`, `recentGrid`, `pageHome.root`, `pageExplore.root`). Domov a Preskúmať nie sú v zozname (1), takže reagujú len na prvý výpočet. Rámik fast-scrollera (`*_fastscroller`) odsadený nie je a jeho dráha siaha pod lištu (neoverené na snímke). Horné odsadenie si rieši `MySearchMenu` sám (neoverené). | `MA:330-337, 971-1029`; `page_recent.xml:14-32`; commons `EdgeToEdgeActivity.setupEdgeToEdge` (javap) | Oba zoznamy skladať z `paddedScrollViews()` kariet: Fotky = `recentGrid` (nie nový koreň `LinearLayout` so Spomienkou), Hľadať a Viac = koreň `NestedScrollView`. Riadok Spomienky nad mriežkou nepotrebuje spodné odsadenie. Fast-scroller Fotiek overiť snímkou (e1a-1 bod 12). |
| **B7** | **„Dočasne zobraziť skryté“ nezneplatní Fotky ani Spomienky.** Prepínač znova načíta len priečinky. Cache Posledných (aj 30-min cache Spomienok) ostane so starým obsahom, kým neprejdú 2 min mimo appky alebo sa nezmení knižnica. `Visibility` pritom `temporarilyShowHidden` číta. Ak bude ⋮ aj na Fotkách (e1a-1 bod 4, d7), používateľ zmenu neuvidí. *Oprava po kontrole:* „Dočasne zobraziť vylúčené“ (`MA:1725-1731`) sa Fotiek a Spomienok netýka – `Visibility` príznak `temporarilyShowExcluded` nečíta (`helpers/Visibility.kt:42-50`, vylúčené zámerne skryté podľa `helpers/RecentPaths.kt:3-5`). Tvrdenie oponentúry d7, že obe položky menia obsah Fotiek, platí len pre skryté. | `MA:1707-1713`; `helpers/Visibility.kt:48` | Prepínač volá `visibilityChanged()` držiaka (kap. 3.2). Fotky sa prenačítajú pri ďalšom `onShown`, Spomienka tiež. |
| **B8** | **Prvé zobrazenie karty na indexe 0 neprebehne samo.** ViewPager pri prvom `setCurrentItem(0)` nevolá `onPageSelected`. Dnes to pre Domov (index 0) rieši ručné volanie (499-503). Posledné (index 2) sa načítajú dvakrát: cez `onPageSelected` aj ručne (chráni ich `mRecentLoading`). Po E1a sú na indexe 0 Fotky. Studený štart s `start_tab = PHOTOS` bez ručného `onShown` ukáže prázdne Fotky. D1 rieši len otočenie. | `MA:482-503` | Po nastavení úvodnej karty VŽDY zavolať `currentTab.onShown(first = true)`, aj pri studenom štarte. `onShown` musí byť idempotentné (vzor `mRecentLoading`). |
| **B9** | **Počty Preskúmať sa počítajú pri každom štarte a brzda potom zablokuje správne čísla.** `setupExplorePage` volá `refreshExploreCounts()` už v `onCreate` (DB dopyty, aj keď stránka nie je na obrazovke). V tej chvíli sú `mLastHomeStats` a `mHomeMemories` ešte `null`. Nastaví sa `mExploreCountsAt` a prvé otvorenie Preskúmať do 30 s počty Podobné a Spomienky nedoplní. | `MA:574, 585-592` | V SearchTab počítať len v `onShown` (pravidlo 3). Volanie z `bind()` vynechať. |
| **B10** | **Ticker stavu a bodka na „Viac“ sú v protiklade so zadaním.** e1a-1 bod 10 hovorí „ticker presuň do MoreTab“. Bodka má však ukazovať beh práve vtedy, keď Viac nie je na obrazovke. Dnešný ticker beží pri `resumed` na každej stránke a dopyt robí len na Domove. | `MA:1276-1294, 1256, 1303` | Ticker nechať v MainActivity (alebo v držiaku): pri každom tiku nastaviť bodku podľa `liveProgress` (lacné) a `MoreTab.refreshStatus()` volať len pri aktívnej karte Viac. |
| **B11** | **Detekt baseline je viazaná na súbor.** Kľúče majú tvar `MainActivity.kt$MainActivity$…`. Presunutý kód ich stratí a v nových súboroch detekt zlyhá. Úprava baseline je zakázaná (pravidlo 6). Týka sa presúvaného kódu: `CyclomaticComplexMethod` pre `queryRecentPaths` a `refreshExploreCounts`, `MaxLineLength` (r. 1062) a `TooGenericExceptionCaught`/`SwallowedException` pre `catch (e: Throwable)` (794, 895, 1047). Výnimky pomenované `ignored` povoľuje predvolené pravidlo. Predvolené pravidlá detektu sú zapnuté (`buildUponDefaultConfig = true`). | `app/detekt-baseline.xml:63-64, 1000, 1312-1313, 1397-1398`; `detekt.yml:25-42`; `app/build.gradle.kts:206-208` | Pri presune rovno upraviť: pomenovať výnimky `ignored` alebo zúžiť, zalomiť dlhý riadok, dlhé funkcie (`refreshExploreCounts` 86 r.) rozdeliť podľa kariet. Rátať s tým v odhade E1a. *Doplnené po kontrole:* baseline kryje aj `MagicNumber:MainActivity.kt$MainActivity$3` (`app/detekt-baseline.xml:630`), ktorý zachytáva aj `getInt("recent_columns", 3)` v `setupRecentGrid` (`MA:1087`) – po presune do PhotosTab zlyhá (`detekt.yml:33-37`, `3` nie je v `ignoreNumbers`). Brzdy (`MA:194-203`) nechať ako `const` v `companion object`, inak ich MagicNumber tiež zachytí (predvolené `ignoreCompanionObjectPropertyDeclaration`, neoverené v konfigurácii). `catch (e: Throwable)` je aj v `updatePageColors` (`MA:759`), ak sa jeho časť kariet presunie s try/catch. |
| **B12** | **Režim výberu pre inú appku skryje lištu a zamkne pager, ale nie všetko.** Skryté a vypnuté v PICK: lišta (483), potiahnutie (485, `OnTouchListener`), Domov (677), počty (580), farby stránok (727), `refreshHome` (766), odsadenie pod lištou (972), uvítanie (510), aktualizácie (342), rodina pri `onResume` (1265), dialóg z PC (1381), ticker (1278), položky ⋮ (`menu_main_intent.xml`, 1427). **NIE JE vypnuté:** štartový blok pri `savedInstanceState == null` (Kôš, `NewPhotoFetcher`, `FamilyAutoSync.onAppStarted`, `DataSafetyUi.onAppStarted`, 282-294; doplnené po kontrole), `IndexingService.autoScanIfStale` v `onResume` (1259-1262; doplnené po kontrole), sledovanie knižnice `setupLatestMediaId`/`checkLastMediaChanged` → `invalidateRecent` (345, 2372-2374, 2631; neškodné, stránka nie je na obrazovke), `setupExplorePage` nastaví kliky (549-575), Čo je nové (341), upozornenie skúšobnej kópie (406), `DataSafetyUi.onResume` (1270), `startAutoOnce` spracovania (374-378), odkaz na hľadanie súborov (395-397, d3), `onSearchOpenListener` (1475, B4). Zámok potiahnutia cez `OnTouchListener` neblokuje `onInterceptTouchEvent` pagera. Či sa stránka dá pohnúť, je neoverené. | `MA:282-294, 303-308, 341-344, 374-378, 395-397, 406, 482-486, 1259-1262, 1270`; `res/menu/menu_main_intent.xml`; `safety/TestCopyNotice.kt:36-57` (bez podmienky PICK) | V PICK nevolať `bind()` ani `onShown()` žiadnej karty okrem tenkého FoldersTab, zámok potiahnutia ponechať. Dialógy, ktoré dnes v PICK vyskočia (Čo je nové, skúšobná kópia, DataSafety), nechať ako dnes (správanie mimo zadania sa nemení). Do dymového testu PICK pridať overenie, že sa nespustí SearchActivity z poľa. |
| **B13** | **Po zániku procesu ostanú dočasne zobrazené skryté a vylúčené priečinky.** Príznaky `temporarilyShow*` sú v SharedPreferences. Nulujú sa len pri `savedInstanceState == null` (282-286), v `onDestroy` (1324-1327) a oneskorene v `onStop` (Handler, 1309-1315, zanikne s procesom). Pri obnove úlohy po zabití procesu sa nevynulujú (neoverené na telefóne). Ide o dnešné správanie, týka sa však pravidla 2. | `MA:282-286, 1306-1319, 1321-1328`; `helpers/Config.kt:97-103` | Blok `savedInstanceState == null` v E1a presúvať nesmie. Ostáva v `MainActivity.onCreate`. Nález pre vedúceho, či ho riešiť mimo E1a. |
| **B14** | **Poradie inicializácie: menu vzniká až po stránkach.** `setupPages` (314) beží pred `setupOptionsMenu` (327). `onPageSelected` preto pri prvom nastavení stránky menu preskočí (strážené `menu.size() > 0`, 458) a `refreshMenuItems` sa volá až na r. 328. | `MA:313-328, 456-460` | `prepareMenu()` karty volať až po `setupOptionsMenu`, alebo zachovať rovnakú stráž. |
| **B15** | **`refreshHomeFolders` sa volá z kódu Priečinkov pri každom načítaní.** Volanie `runOnUiThread { refreshHomeFolders() }` je na konci `gotDirectories`. Po zrušení zoznamu priečinkov na Domove ho treba odstrániť, inak skončí na neexistujúcich pohľadoch. | `MA:2408-2409, 924-965` | Odstrániť spolu s `refreshHomeFolders` a `HOME_FOLDERS_COUNT`. |
| **B16** | **Gestá v pageri:** potiahnutie medzi stránkami je dnes zapnuté (mimo PICK). Konfliktné miesta: vodorovne posuvná mriežka priečinkov pri `config.scrollHorizontally`, štipnutie stĺpcov na Posledných (`GridZoom`) a budúci vodorovný riadok Zbierok (čipy) na Priečinkoch. `MyViewPager` dedí z `RtlViewPager`, vypínač potiahnutia nemá (javap). Plán nehovorí, či potiahnutie medzi kartami ostáva. | `MA:485, 2542-2546, 1092`; commons `MyViewPager` (javap) | Čistý presun: nechať ako dnes. Rozhodnutie o potiahnutí pri štyroch kartách patrí vedúcemu. Dymový test aspoň pre `onShown` po zmene stránky cez `setCurrentItem` bez lišty (simulácia potiahnutia). |

## 5. Čo načíta `onResume` a čo až zobrazenie stránky (brzdy)

| Údaj | Pri `onResume` | Pri zobrazení stránky | Brzda | Miesto |
|---|---|---|---|---|
| Priečinky (`getDirectories`) | áno, ak nie je otvorené pole (`tryLoadGallery`) | – | `mIsGettingDirs` | `MA:1231-1234, 1592-1632` |
| Posledné (mriežka) | len zneplatnenie, ak je stránka aktívna a cache je staršia ako 2 min | `onPageSelected(PAGE_RECENT)`, ale len ak je cache prázdna | `RECENT_CACHE_MAX_AGE`; `mRecentLoading` | `MA:1247-1253, 463-465, 1035` |
| Posledné po zmene knižnice | – | `checkLastMediaChanged` každé 3 s počas `resumed`, len pri `appRunCount > 1` (2372-2374), zastaví `onPause` 1302 | `LAST_MEDIA_CHECK_PERIOD` | `MA:2616-2639` |
| Na upratanie (`HomeStats.compute`) | áno, ak je Domov aktívny | `onPageSelected(PAGE_HOME)`; štart na Domove s `force` | 30 s, `mHomeCleanupRunning` | `MA:1243-1245, 468-470, 784` |
| Spomienky (`Memories.build`) | áno, ak je Domov aktívny | to isté | 30 min | `MA:842` |
| Riadok stavu | áno, ak je Domov aktívny | to isté + ticker 2 s počas behu | bez brzdy (lacné) | `MA:884-921, 1276-1294` |
| Zoznam priečinkov na Domove | – | `refreshHome` + **každé `gotDirectories`** | žiadna | `MA:773, 2409` |
| Počty Preskúmať | **nie** (po návrate z Ľudí sa neobnovia) | `onPageSelected(PAGE_EXPLORE)` + **`onCreate`** (B9) | 30 s (`HOME_CLEANUP_MIN_INTERVAL`) | `MA:473-475, 574, 585` |
| Farby stránok a lišty | áno | – | – | `MA:1177, 726-762` |
| Dialóg z PC | áno (nie v PICK) | – | – | `MA:1178, 1379-1389` |
| `IndexingService.autoScanIfStale`, `FamilyAutoSync.onAppResumed`, `DataSafetyUi.onResume` | áno | – | vlastné | `MA:1259-1270` |

---

## Najdôležitejšie zistenia

1. Pager drží stránky ako pevné deti XML. `offscreenPageLimit` musí byť počet kariet − 1 a lenivé načítanie musí ísť cez `onPageSelected` a explicitné `onShown` (`MA:419`, `MainPagesAdapter.kt:16-19`).
2. MainActivity neukladá žiadny stav (`onSaveInstanceState` chýba). Po otočení sa znova otvorí predvolený priečinok (`MA:1601-1604`). Cache a brzdy sa stratia; Domov (HomeStats aj 30-minútová cache Spomienok) sa prepočíta, ak je Domov na obrazovke alebo je úvodnou stránkou (`MA:499-503`, B3), počty Preskúmať pri každom `onCreate` (`MA:574`).
3. Zdieľané cache `mLastHomeStats` a `mHomeMemories` (`MA:259, 263`) po presune podľa tabuľky 1.4 prestanú byť zdieľané medzi kartami. Zdieľané ostanú **udalosti**: zmazanie na Fotkách (`MA:1069-1074`), zmena knižnice (`MA:2631`) a dočasné zobrazenie skrytých (`MA:1707-1713`; „Dočasne zobraziť vylúčené“ 1725-1731 obsah Fotiek nemení, `helpers/Visibility.kt:42-50`). Na ne treba držiak (kap. 3.2).
4. Ticker stavu a bodka na Viac nemôžu ísť do `MoreTab.onShown`, ako hovorí e1a-1 bod 10. Bodka potrebuje tik na každej karte (`MA:1276-1294`).
5. Výber (CAB) na Fotkách visí, keď sa adaptér vymení pri zmene knižnice (`MA:1064, 2631`). R4 v pláne rieši len prepnutie karty.
6. `MySearchMenu`: otvorený filter prežije prepnutie stránky, `onResume` prepisuje nápovedu (`MA:1236-1240`) a v PICK pole otvorí SearchActivity bez výsledku (`MA:1475`).
7. Detekt baseline je viazaná na `MainActivity.kt`, takže presunutý kód zlyhá na `catch (e: Throwable)`, dĺžke riadku a zložitosti (`app/detekt-baseline.xml:63-64, 1000, 1397-1398`). Úprava baseline je zakázaná.
8. Riadok stavu z 0.68 má vetvu „chýba model → stiahnuť CLIP“ a „denný limit“ (`MA:704-712, 906-918`). Pri presune do Viac a zapojení `IndexStartFlow` (krok 2) sa nesmie stratiť.

## Neoverené

- Dôsledok nižšieho `offscreenPageLimit` (stránka bez `ItemInfo`) som odvodil z kódu ViewPager, nespustil som ho.
- Že po otočení naozaj vyskočí predvolený priečinok (B2): logika je v kóde jednoznačná, ale na telefóne ani v Robolectricu som to neskúšal.
- Či `MySearchMenu` (EditText) po otočení obnoví text a spustí filter. Či horná lišta po prepnutí karty ostane skrytá (B4e).
- Či zámok potiahnutia v PICK cez `OnTouchListener` naozaj zabráni pohybu stránky (B12).
- Či dráha fast-scrollera Posledných a Priečinkov siaha pod spodnú lištu. Ako `MySearchMenu` rieši horné systémové odsadenie (B6).
- Či obnova po zabití procesu nechá zapnuté dočasné zobrazenie skrytých a vylúčených (B13).
- Či obnova zvitku RecyclerView po otočení funguje pri adaptéri nastavenom asynchrónne.
- Správanie `RtlViewPager` v jazykoch sprava doľava (appka je slovenská, netestoval som).
- Commons som čítal len cez `javap` (podpisy a bajtkód), nie zdroják.
- *(doplnené po kontrole)* Zavolanie `refreshHome(force = true)` po otočení pri `start_page` = Domov, aj keď je na obrazovke iná stránka (B3). Odvodené z poradia `onCreate` → `onRestoreInstanceState` a z kódu ViewPager, nespustené.
- *(doplnené po kontrole)* Že `configChanges="orientation"` bez `screenSize` otočeniu nezabráni (B2). Platí podľa dokumentácie Androidu, nespustené.
- *(doplnené po kontrole)* Či detekt v `detekt.yml` nevypína `ignoreCompanionObjectPropertyDeclaration` (B11). V `detekt.yml:33-37` nie je uvedené, platí predvolená hodnota, nespustené.

## Zmeny po nezávislej kontrole

Kontrolór prešiel celý `MA` (2770 riadkov) a overil všetky polia grepom (47 polí vrátane `homeClipModelMissing` a `isSearchBarEnabled`: riadky deklarácií aj zoznamy používateľov v kap. 3 sedia), rozsahy 50+ funkcií z tabuliek 1 a 2, citované riadky v `activity_main.xml`, `page_recent.xml`, `MainPagesAdapter.kt`, `PhotoPathsAdapter.kt`, `Visibility.kt`, `RecentPaths.kt`, `PhotoGridState.kt`, `Config.kt`, manifeste, `detekt-baseline.xml`, `detekt.yml`, `build.gradle.kts` a `TestCopyNotice.kt`. Priečinok `activities/main` v dnešnom kóde neexistuje.

**Opravené:**
1. **„Dočasne zobraziť vylúčené“ nemení obsah Fotiek ani Spomienok** (kap. 3.1, kap. 3.2 udalosť `visibilityChanged`, B7, zistenie 3). Audit tvrdil, že obe položky (`MA:1707-1731`) menia obsah Fotiek a Spomienok. `Visibility` číta len `temporarilyShowHidden` (`helpers/Visibility.kt:48`), `temporarilyShowExcluded` nie (`helpers/Visibility.kt:42-50`). Vylúčené priečinky sú na Posledných a v Spomienkach skryté zámerne (`helpers/RecentPaths.kt:3-5`). Udalosť pre držiak sa týka len `toggleTemporarilyShowHidden` (`MA:1707-1713`). Rovnakú nepresnosť má oponentúra d7.
2. **Zistenie 2** – „prepočíta sa všetko vrátane 30-minútovej cache Spomienok“ bolo príliš všeobecné. Domov sa po otočení prepočíta len vtedy, keď je na obrazovke alebo je úvodnou stránkou (`MA:499-503`, `1243-1245`). Počty Preskúmať sa počítajú pri každom `onCreate` (`MA:574`).

**Doplnené:**
3. Tabuľka 2: chýbal `getRecyclerAdapter` (`MA:1518`) – jediná funkcia `MA`, ktorá nebola v žiadnej tabuľke ani v rozsahoch „Celý kód Priečinkov“.
4. B3: ručné spustenie úvodnej stránky (`MA:488-503`) sa riadi `start_page`, nie obnovenou stránkou. Pri `start_page` = Domov sa po každom otočení spustí `refreshHome(force = true)` nad skrytým Domovom. E1a má volať `onShown` pre obnovenú kartu, nie pre úvodnú.
5. B2: `configChanges="orientation"` (`AndroidManifest.xml:86`) bez `screenSize` otočeniu pri targetSdk 36 nezabráni. Preto sa aktivita naozaj vytvára nanovo.
6. B11: baseline `MagicNumber ... $3` (`app/detekt-baseline.xml:630`) zachytáva aj `getInt("recent_columns", 3)` (`MA:1087`), ktorý ide do PhotosTab. Konštanty bŕzd treba nechať v `companion object`. `catch (e: Throwable)` je aj v `updatePageColors` (`MA:759`).
7. B12: v PICK nie je vypnutý ani štartový blok `savedInstanceState == null` (`MA:282-294`), `IndexingService.autoScanIfStale` (`MA:1259-1262`) a sledovanie knižnice (`MA:345, 2372-2374, 2631`). `TestCopyNotice.showThen` nemá podmienku PICK (`safety/TestCopyNotice.kt:36-57`).

**Overené bez nálezu (výber):** B1 (`MA:419`, `MainPagesAdapter.kt:16-19`, `activity_main.xml:14-99`), B4 a–d (`MA:1231-1240, 1342, 1357-1359, 1464-1485`), B5 (`MA:1064, 1138-1146, 2621-2638`, `PhotoPathsAdapter.kt:102-118`, `updateItems` sa na Posledných nevolá), B6 (`MA:330-337, 1001-1029`), B8 (`MA:482-503`), B9 (`MA:574, 585-592`), B10 (`MA:1276-1294`; e1a-1 bod 10 naozaj hovorí „presuň ho do MoreTab“), B13 (`MA:282-286, 1306-1328`, `Config.kt:97-103`), B14 (`MA:313-328, 456-460`), B15 (`MA:2408-2409`), B16 (`MA:485, 1092, 2542-2546`). Zdieľaný stav: `mLastHomeStats` zapisuje len Domov (803, 814) a číta len Preskúmať (591). `mHomeMemories` zapisuje Domov (857) a číta Preskúmať (592). Tvrdenie „dnes zdieľané, po 1.4 r. 13/35 a 14/30 už nie“ sedí s tabuľkou 1.4.
