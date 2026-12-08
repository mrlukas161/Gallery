# Audit 3: čo plán predpokladá a už neplatí, a kde sa čítajú kľúčové voľby

Kód: vetva `ui069-e0` = 0.68.0, commit `2c765834b` (pracovná kópia `wt69/e0`, len čítanie).
Cesty sú relatívne ku koreňu repozitára. Čísla riadkov sú z tohto commitu. Gradle som nespúšťal a v kóde som nič nemenil.

**Ako som postupoval:**
- Prečítal som SPOLOCNE.md, rozhodnutia-ui.md, plan-kritika.md, plan-etapy.md (kap. 0, 1.1–1.4, 2.2, 3, E1, E2) a zadania e0-1 (časť B), e1a-1, e1a-2 a e2a-1.
- Prešiel som `git log 322f702dd..HEAD` (83 commitov) a posledný záznam v `app/src/main/assets/changelog.html`.
- Každý bod som overil v `app/src/main` a `app/src/test` (grep a čítanie funkcií).
- Texty commons som porovnal s AAR `commons-6.1.6` v Gradle cache.

Stav v tabuľkách:
- **platí**: predpoklad sedí s dnešným kódom.
- **hotové v 0.68**: už to urobila niektorá línia 0.68.
- **zmenené**: kód je iný, než plán alebo zadanie predpokladá.
- **chýba miesto**: bod nemá vykonávateľa v 0.69.0.

---

## A. Body etáp E0, E1, E2 a zadaní proti kódu

### A1. Čo priniesli línie 0.68 (osobitné overenie)

| Téma | Stav v kóde | Dopad na plán / zadania |
|---|---|---|
| `RecentPaths.visible` | `app/src/main/kotlin/org/fossify/gallery/helpers/RecentPaths.kt:6-19` (strop `LIMIT = 3000` na r. 8). Posledné ho volajú v `activities/MainActivity.kt:1131-1133` s `Visibility::isVisible`. | Plán kap. 0 („Posledné filtrujú vlastným kódom, r. 1103–1131“) a E6 „prejdú na Visibility“ **neplatia, je to hotové**. Strop 3000 je teraz konštanta `RecentPaths.LIMIT`, nie číslo v MainActivity. |
| Vylúčené na Posledných | `helpers/Visibility.kt:46` (`excludedFolders` sa berie vždy) a `:48` (skryté len pri `showHiddenMedia \|\| temporarilyShowHidden`). Komentár `RecentPaths.kt:3-4`: vylúčené „aj pri dočasne zobraziť vylúčené“. | **zmenené:** „Dočasne zobraziť vylúčené“ na Fotkách nič nezmení, „Dočasne zobraziť skryté“ áno. Zadanie e1a-1 bod 4 (d7: „mení obsah … Fotky“) to platí len pre skryté. |
| `PhotoGridState` | `helpers/PhotoGridState.kt:6-15`, volá ho `activities/PhotoGridActivity.kt:83,104`. | Týka sa len E3 (CollectionActivity). V E1a/E2a bez dopadu. |
| `IndexLimitNotice` | `services/IndexLimitNotice.kt:13-74`. Ukazuje sa cez `IndexingService.kt:890-891` s rovnakým `openAppIntent()` (`IndexingService.kt:843-848`, `NEW_TASK \| RESET_TASK_IF_NEEDED`). `pausedByLimit` číta Domov (`MainActivity.kt:900,910`). | Riadok stavu na Domove má v 0.68 nový stav „pozastavené limitom“. MoreTab ho musí preniesť. Notifikácia ostáva na E5 (Z3). |
| `TaskChain` a „Zastaviť“ | `helpers/TaskChain.kt:13-38`. Zastaviť je v UI **len akcia notifikácie**: `IndexingService.kt:837` (addAction) → `stopIntent()` `:850-855` → `TASK_STOP` v `onStartCommand` `:153-161` (zastaví celú reťaz). Companion nemá funkciu `stop()` (`IndexingService.kt:1091-1175`). **Ale** `TASK_STOP` je verejná konštanta (`const val TASK_STOP = "stop"`, `IndexingService.kt:1044`) a verejné `start(context, task)` (`:1154-1165`) ju pošle ako `EXTRA_TASK`, takže `IndexingService.start(ctx, IndexingService.TASK_STOP)` dnes spustí tú istú vetvu `:153-161`. Vedľajší účinok: `onStartCommand` pred touto vetvou volá `startForegroundCompat(buildInitial())` (`:148`), pri nebežiacej službe teda krátko vznikne služba v popredí a hneď skončí (`finish()`, `:160`). | Zadanie e1a-2 bod 2 („Zastaviť s potvrdením“ vo Viac) **dá sa zapojiť bez zmeny `IndexingService`** cez `start(ctx, TASK_STOP)`. Vlastná funkcia `stop()` by bola pohodlnejšia, ale nie je nutná. Či krátky štart služby v popredí pri nebežiacom spracovaní niečo ukáže, **neoverené** (zariadenie). V appke dnes nie je nijaké UI tlačidlo Zastaviť mimo notifikácie. |
| `ProcessingPolicy` | `helpers/ProcessingPolicy.kt:17`. `IndexingService.kt:179` (AUTO), `:193` (MANUAL), `applyPolicy` `:262-306`. Batériu kontroluje len pri automatických behoch (strážené v `conventions/IndexingFailRunTest.kt:39-48`). | Ručné spustenie zo Spustiť (IndexStartFlow) ide ako MANUAL, pravidlá batérie ho nezastavia. Text potvrdenia to nesmie sľubovať opačne. |
| `PcCameraIdle` | `pccamera/PcCameraIdle.kt:6`, `pccamera/PcCameraActivity.kt:88-90,190`. Rodič v manifeste je SettingsActivity (`AndroidManifest.xml:758-762`). | Na E1a/E2a bez dopadu. Rodič patrí E5 (D9). |
| Hľadanie (línia „hľadanie“) | Nové `activities/SearchScreen.kt` (spoločné pre SearchActivity a hľadanie v priečinku). Oddiel „Podobné podľa popisu“, „Menej isté“, „Zobraziť ďalšie (N)“ (`res/values/strings_hladanie.xml:4,12-13`). Riadok stavu s ponukami: stiahnuť model (`SearchScreen.kt:139-140`), spracovať zvyšok (`:151-155`), viacjazyčný model (`:143-147`). SearchActivity: výsledky cez `Visibility` (`SearchActivity.kt:194-197`), rozbalenie sa ukladá (`:74-76,82-86`), stále `MediaAdapter` + `cab_media` (`:236-241`), zoznamový režim (`:257,304,342`) a `toggle_filename` (`:128`). Nová položka prehliadača „Nájsť podobné fotky“ (`res/menu/menu_viewpager.xml:30`, `ViewPagerActivity.kt:371,427`) otvára `PhotoGridActivity` (`clip/SimilarPhotos.kt:33-51`). | D5 a OD-9 (zoznamový režim, názvy súborov) platia ďalej. **Nové spúšťače spracovania mimo zadania E2a:** `SearchScreen.downloadClip` (`SearchScreen.kt:186-196`) a `downloadMultilingual` (`:199-206`, súkromná, volá ju len riadok stavu v hľadaní `:144`) spustia `TASK_CLIP` alebo `TASK_CLIP_ML` bez IndexStartFlow. Volajú ich Domov (`MainActivity.kt:705-708`), Nastavenia (`SettingsActivity.kt:1431-1436`) a ponuky v hľadaní (`SearchActivity.kt:212`, `MediaActivity.kt:540`). SearchActivity nečíta žiadne extras na režim, takže `Destinations.search` nemá „režim“. |
| Sféra: dialógy | `sphere/SphereCaptureActivity.kt:331-350` (`showSferaDialog` cez `getAlertDialogBuilder` + `setupDialogStuff`). V `sphere/` nie je ani jeden `AlertDialog.Builder(` (grep). Tlačidlo zavretia je stále X (`res/layout/activity_sphere_capture.xml:51-57`, `ic_sfera_close`). Späť aj X sa pri rozbehnutom snímaní pýta (`SphereCaptureActivity.kt:232-233,285,370-390`). | Plán E2 a 1.4 r. 63 („5× surový AlertDialog.Builder“): **hotové v 0.68**. Zmena X → šípka (plán E2) nie je v zadaní e2a-1, takže **nemá miesto**. `DialogPatternTest.DEBT` má pre Sféru stále 6, dá sa vymazať. |
| Prepojený telefón, DataSafetyUi | `family/PairingUi.kt:86-125` (`showFamilyMessageDialog`, `showFamilyChoiceDialog` cez `getAlertDialogBuilder`), `family/PairingActivity.kt:133-136`, `safety/DataSafetyUi.kt:204-206`. „Ručná adresa (ladenie)“ je len pri `BuildConfig.DEBUG`: `family/PairingSections.kt:260,265`, `family/FamilyLocator.kt:11`, v layoute `visibility="gone"` (`res/layout/activity_pairing.xml:124-129`). | Zadanie e2a-1 bod 7 (Pairing, DataSafetyUi, ručná adresa): **hotové v 0.68**. Zo surových dialógov ostal v `app/src/main` jediný: `DatePickerDialog(` v `activities/PeopleSearchActivity.kt:154`. |
| Skúšobná kópia (`safety/TestCopy.kt`) | Rozlišuje ju `isLive` (`:10`, balík `sk.havrila.galeria`). Vypína: upozornenie namiesto uvítania (`showsIntro` `:18`, `TestCopyNotice.kt:37-42`, volá sa z `MainActivity.kt:406`), rodinné prepojenie (`allowsFamily` `:23`, `family/FamilyNet.kt:19`), aktualizácie z GitHubu (`allowsSelfUpdate` `:28`, `helpers/AppUpdater.kt:37,106`, `SettingsActivity.kt:840,896`), automatické spracovanie predvolene (`shouldDisableAutoIndex` `:33-34`, `TestCopyNotice.kt:29`). Má aj vlastný priečinok záloh (`safety/AutoBackupNames.kt:33`). | Viac v E1a musí v kópii skryť alebo vypnúť „Skontrolovať aktualizácie“ (vzor `SettingsActivity.kt:896`). Prepojený telefón tam ukáže len vysvetlenie. Uvítanie (jediné „potvrdenie“ štartu spracovania) v kópii nie je. Pás „Domov a Preskúmať sme rozdelili“ (e1a-1 bod 11) v čerstvej kópii podľa zadania nemá byť, test to musí riešiť cez `Assume`. |
| Poistka | Statické testy: `app/src/test/kotlin/org/fossify/gallery/conventions/` (6 testov pravidiel + `IndexingFailRunTest`). Dymové: `.../ui/` (6 dymových testov + `SmokeEnvTest`, ktorý skúša samotné prostredie, + `ScreenshotsTest` za `-Psnimky`). `LaunchTable.kt`, popis `docs/testy/poistka.md`. Vylúčenie `ui/**` je len pri behu (`app/build.gradle.kts:143-153`), nie pri kompilácii. | Pozri kap. C. `NavigationMap.kt` a `FunctionMap.kt` zatiaľ **neexistujú** (vzniknú v E0′ B). |
| Texty commons po slovensky (d2) | `res/values-sk/strings_commons_sk.xml` (237 r.): prepisuje texty commons na tykanie, napr. `deletion_confirmation` (`:21`) a `move_to_recycle_bin_confirmation` (`:22`). Stráži ich `app/src/test/kotlin/org/fossify/gallery/texty/SlovakTextsTest.kt` (tykanie, slovník, `NAMED` pevné texty `:105-119`). | d2 a „StringsSlovakTest“ z plánu sú **z veľkej časti hotové v 0.68** pod iným menom (`SlovakTextsTest`). `deletion_confirmation` = „Naozaj chceš vymazať %s?“ nemá slovo „natrvalo“, ktoré žiada OD-12. Zmena textov mazania musí upraviť `NAMED` v `SlovakTextsTest.kt:105-119`. |

### A2. Hlavná tabuľka: body plánu (E0, E1, E2) a zadaní e0-1 B, e1a-1, e1a-2, e2a-1

| # | Zdroj | Predpoklad plánu / zadania | Stav | Dnešný kód (súbor:riadok) a poznámka |
|---|---|---|---|---|
| 1 | Plán 3.1 / E0 | Snímky cez Robolectric + Roborazzi, PNG v `app/src/test/screenshots/` | zmenené (hotové inak) | Bez Roborazzi: vlastné `ui/ScreenCapture.kt`, `ScreenshotsTest` za `-Pui -Psnimky`, PNG v `app/build/snimky` (`app/build.gradle.kts:128-131,148-153`), do gitu nejdú (OD-8). |
| 2 | Plán 3.1, D7 | `isIncludeAndroidResources` len pri `-Pui` | hotové v 0.68 | `app/build.gradle.kts:132`. |
| 3 | Plán 3.2 testy 1–2 | Lišta má 4 položky a ťuk prepne kartu | hotové v 0.68 | `ui/MainScreenSmokeTest.kt:37-55`. Neoveruje skrytie Zoradiť/Filter mimo Priečinkov (`refreshMenuItems`). |
| 4 | Plán 3.2 test 3, 4, 7 | Späť → úvodná karta; `recreate` zachová kartu; štart podľa `start_page` | chýba | Takéto testy nie sú. `ui/ActivityLaunchSmokeTest.kt` robí `recreate()` všetkých aktivít, ale kartu ani obsah nekontroluje. Zadanie e1a-1 ich žiada. |
| 5 | Plán 3.2 test 5, d1 | PICK, GET_CONTENT, SET_WALLPAPER skryjú lištu | hotové čiastočne | `ui/MainScreenSmokeTest.kt:58-75` (PICK a GET_CONTENT, bez SET_WALLPAPER). Porovnáva s `MainPagesAdapter.PAGE_FOLDERS` (`:69`). |
| 6 | Plán 3.2 test 6, 8–10; e0-1 B3 | `NavigationMap`, `FunctionMap`, externé vstupy, widget | chýba | Súbory neexistujú (E0′ B). Nastavenia pokrýva `ui/SettingsSmokeTest.kt` (ťuk na každý viditeľný `…_holder`) a `ui/ModeSmokeTest.kt`. |
| 7 | Plán 3.3 | `FastScrollerLayoutTest`, `DialogPatternTest`, `ManifestTargetsTest`, `MenuHandlersTest` | hotové v 0.68 | `conventions/*.kt`. Navyše `ForegroundServiceTest`, `LayoutBindingIdsTest`, `IndexingFailRunTest`. |
| 8 | Plán 3.3 | `ActivityPatternTest`, `DeletePatternTest` | chýba | Neexistujú. `DeletePatternTest` je v zadaní e2a-1 bod 8, `ActivityPatternTest` v žiadnom zadaní 0.69.0. |
| 9 | Plán 3.3; e2a-1 b. 8 | `StringsSlovakTest` (nový) | hotové inak | Existuje `texty/SlovakTextsTest.kt` (tykanie bez výnimiek `:101`, slovník `:103`, `NAMED` `:105-119`). Nový test by z veľkej časti zdvojil tento. |
| 10 | Plán 3.1 riziko, D7 | `App` je `final`, TestApp by vyžadoval zmenu kódu | platí, obídené | `App.kt:21` je `class App : FossifyApp()`. Poistka používa skutočnú `App` (`ui/AppStartSmokeTest.kt`, `docs/testy/poistka.md`). |
| 11 | Plán 3.4; e0-1 B1–B2 | `MainTab.kt`, `Destinations.kt` | chýba | `activities/main/` ani `helpers/Destinations.kt` neexistujú. Hodnoty pre `migrateStartPage`: `PAGE_HOME=0`, `PAGE_FOLDERS=1`, `PAGE_RECENT=2`, `PAGE_EXPLORE=3` (`adapters/MainPagesAdapter.kt:22-25`) sedia s plánom. |
| 12 | e0-1 B2 | `similar(tab?)` s „rovnakými extras“ | zmenené | Podobné sa dnes otvárajú dvoma spôsobmi: z Preskúmať bez záložky (`MainActivity.kt:566-568`) a z Domova `CompareListActivity.intent(this, stats.preferredTab)` (`MainActivity.kt:821`, extra `EXTRA_TAB = "compare_tab"` v `CompareListActivity.kt:454,465`). Meno `EXTRA_TAB` už v appke existuje, pozor na kolíziu s plánovaným `MainActivity.EXTRA_TAB`. `CompareListActivity.EXTRA_TAB` používa aj poistka (`app/src/test/kotlin/org/fossify/gallery/ui/LaunchTable.kt:53`). |
| 13 | Plán kap. 0, E1 | Kostra: `MyViewPager`, `offscreenPageLimit = 3`, `setupPages` | platí | `setupPages` `MainActivity.kt:411-504`, `offscreenPageLimit` `:419`, poistka try/catch `:313-324`. |
| 14 | Plán E1 (menu_bottom_nav) | Nové `nav_photos/…` | platí | Dnes `nav_home`, `nav_folders`, `nav_recent`, `nav_explore` (`res/menu/menu_bottom_nav.xml:6-20`). |
| 15 | Plán E1; e1a-1 b. 1 | Konštanty `PAGE_*` na miestach „r. 320, 420–499, 937…“ | zmenené (čísla) | 30 riadkov s `PAGE_*` v MainActivity (`git grep`, 30 výskytov) a 4 definície. Úplný zoznam je v kap. B. V testoch `ui/MainScreenSmokeTest.kt:69`. |
| 16 | Plán 2.2; e1a-1 b. 2 | Funkcie na presun (čísla r. 546–900, 1012–1165, 1284–1302) | zmenené (čísla) | `setupExplorePage` 549-574, `refreshExploreCounts` 579-667, `exploreCardSubtitle` 669-674, `setupHomePage` 676-724, `updatePageColors` 726, `refreshHome` 765-774, `refreshHomeCleanup` 778-834, `refreshHomeMemories` 836-878, `refreshHomeStatus` 884-922, `refreshHomeFolders` 924-969, `setupBottomNavPadding` 971-999, `applyBottomNavPadding` 1001, `loadRecentPage` 1034, `setupRecentGrid` 1085, `queryRecentPaths` 1098-1134, `invalidateRecent` 1138-1147, `openRecentPhoto` 1149-1157, `scheduleHomeStatusTick` 1276-1294. |
| 17 | D11 | Spoločná cache `mLastHomeStats`, `mHomeMemories` | platí | Polia `MainActivity.kt:259,263-265`. Zapisujú `:803,814` a `:857`, číta ich Preskúmať `:591-592`. Brzdy `HOME_CLEANUP_MIN_INTERVAL` `:194`, `HOME_MEMORIES_MIN_INTERVAL` `:197`, `RECENT_CACHE_MAX_AGE` `:200`, `HOME_STATUS_TICK` `:203`. |
| 18 | Plán E1 (page_explore) | Emoji v kartách, hack `exploreCardSubtitle` | platí | Emoji: `res/layout/page_explore.xml:39,85,132,178,224,270,315` (všetkých 7 kariet vrátane Podobné a Hľadať čokoľvek). Hack `MainActivity.kt:669-674`. |
| 19 | Plán 1.1 pravidlo 4, E1 | Počet Pohyblivých fotiek z `SpecialPhoto.ScanCache` | zmenené | Preskúmať berie počet z prefs `galeria_faces/special_count` (`MainActivity.kt:612-617`). Zapisuje ho `SpecialActivity.kt:149-153`. `ScanCache` (`helpers/SpecialPhoto.kt:58`) dnes čítajú len SpecialActivity a server. |
| 20 | Plán E1 R6, d4 | Počty osôb, dokumentov a miest bez Visibility | platí | Osoby `MainActivity.kt:594-599`, `OcrDao.countWithText` `:601-605`, `countGeotagged` `:606-610`. Spomienky cez Visibility (`helpers/Memories.kt:164-165`). |
| 21 | Plán E1 (page_home → Viac) | Riadok stavu: ťuk = `TASK_ALL` | zmenené | Ťuk má v 0.68 dve vetvy: pri `DONE_WITHOUT_CLIP_MODEL` volá `SearchScreen.downloadClip` (stiahnuť len model), inak `TASK_ALL` (`MainActivity.kt:704-714`). Stav má aj „pozastavené limitom“ a chybu (`:898-918`). IndexStartFlow zo zadania e2a-1 b. 6 tú prvú vetvu nepozná. |
| 22 | Plán E1; e2a-1 b. 6 | Karta „Na upratanie“ bez indexu spustí `TASK_PHASH` | platí | `MainActivity.kt:818-828` (spustenie `:824-826`). Je v MainActivity, ktorej sa E2a nesmie dotknúť, a `CompareListActivity` ani `compare/` spracovanie nespúšťajú (grep `IndexingService` = 0). Zadanie e2a-1 („v Podobných a duplikátoch (karta bez indexu)“) tak nemá kde zapojiť. Zapojenie ostáva na E1a (e1a-2 b. 3). |
| 23 | Plán E1, kap. 0 | Spúšťače bez potvrdenia: Uvítanie, riadok stavu, Na upratanie | zmenené (pribudli) | Uvítanie `MainActivity.kt:509-521`. Nastavenia `SettingsActivity.kt:1017,1180,1216,1273,1312,1329,1359,1439,1622,1672,1916`. Navyše `SearchScreen.kt:188,203` (cez ponuky v hľadaní). |
| 24 | Plán E1; e2a-1 b. 6 | `confirmClipDownloadOnMetered` „Settings r. 1502“ sa presunie do IndexStartFlow | zmenené | `SettingsActivity.kt:1537`, volania `:1449,1629,1670`. Druhá, samostatná kópia tejto logiky je `SearchScreen.confirmOnMetered` (`SearchScreen.kt:209`). |
| 25 | Plán E1 | `PcServerControl` z `setupPcServer` (r. 1666–1696, 1785–1865) | zmenené (čísla) | `setupPcServer` `SettingsActivity.kt:1705-1736`, dlhé podržanie `:1725-1728`, `copyServerLink` `:1824`, Pomoc s batériou `setupPcServerBattery` `:1737`. Podľa rozhodnutí patrí E1b. V E2a je len tlačidlo Kopírovať odkaz v Nastaveniach. |
| 26 | Plán E1; e1a-1 b. 10 | Ticker stavu → bodka na Viac | platí | `scheduleHomeStatusTick` `MainActivity.kt:1276-1294`, volá sa v `onResume` `:1256`, ruší v `onPause` `:1303`. |
| 27 | Plán E1; e1a-1 b. 4 | ⋮: preč `sphere_capture`, `open_recycle_bin`, `settings`, `about`, `more_apps_from_us` | platí (čiastočne bez miesta) | `res/menu/menu_main.xml:12,66,76,81,86`, obsluha `MainActivity.kt:1491-1507`. **„Viac appiek“ (`more_apps_from_us`) nemá v e1a-1 ani e1a-2 cieľ vo Viac** (plán 1.4 r. 11: Viac → Aplikácia). Viditeľnosť `!hide_google_relations` (`MainActivity.kt:1441-1442`). Vo flavore foss je `hide_google_relations = true` (`app/src/foss/res/values/bools.xml:4`) a vydáva sa `assembleFossRelease` (`.github/workflows/build-apk.yml:40`), takže Lukáš túto položku **dnes nevidí**. Stratou funkcie teda nie je, ale ostáva v `menu_main.xml` a stráži ju `MenuHandlersTest` aj `MainMenuSmokeTest` (bežia vo foss). |
| 28 | Plán E1 (`show_all`) | `show_all` → `never`, len na Fotkách | zmenené rozhodnutím | Dnes je ikona v lište (`menu_main.xml:16-19`, `showAsAction="always"`) na všetkých stránkach (`refreshMenuItems` ju neskrýva, `MainActivity.kt:1426-1454`). OD-5: v E1a bez zmeny. Zadanie neurčuje, na ktorých kartách bude. |
| 29 | Plán E1; e1a-1 (OD-3) | Lupa: na Priečinkoch filtruje, inde potichu prepne na Priečinky | zmenené | `searchAllFilesByDefault` má **predvolenú hodnotu true** (`helpers/Config.kt:616-620`, komentár „Galéria+: default TRUE“). Dnes lupa pri predvolenom nastavení na **každej** stránke prepne na Priečinky a otvorí SearchActivity (`MainActivity.kt:1467-1478`). Filter priečinkov má len ten, kto voľbu vypol. Po E1a sa na Priečinkoch pre Lukáša (predvolené) zmení správanie: pole bude filtrovať, hľadanie bude až cez odkaz pod filtrom. Plán 1.4 r. 1 („Lupa: filtruje priečinky“) opisuje len stav pri vypnutej voľbe. |
| 30 | Plán E1; e1a-1 b. 8; d3 | Odkaz „Prepnúť na vyhľadávanie súborov“ v PICK otvorí hľadanie bez výberu | platí | Obsluha `MainActivity.kt:395-397`, viditeľnosť `:1484` (aj v PICK). `launchSearchActivity` `:1634-1643`. |
| 31 | Plán E1 R7; e1a-1 b. 8 | PICK: lišta skrytá, Priečinky, Domov a Preskúmať sa nenastavujú | platí | `mIsThirdPartyIntent` `MainActivity.kt:296-308`, `setupPages` `:482-485`, `setupHomePage` `:677-679`, `refreshExploreCounts` `:580-582`, ticker `:1278-1280`. |
| 32 | Plán E1 R5, D1; e1a-1 b. 6 | MainActivity sa pri otočení vytvára nanovo, `STATE_TAB` neexistuje | platí | `AndroidManifest.xml:85` (`configChanges="orientation"`, bez `screenSize`). V MainActivity nie je `onSaveInstanceState`. Úvodná karta sa nastavuje pri každom `onCreate` (`MainActivity.kt:486-503`). |
| 33 | e1a-1 b. 2 (start_tab) | Nastavenia zapíšu `start_tab` aj `start_page` | platí | `setupStartPage` `SettingsActivity.kt:1395-1411`, `updateStartPageSummary` `:1414-1425`. `start_page` nemá getter v `Config` (surové prefs `galeria_faces`) a nie je v exporte ani importe nastavení. E2a sa ho nesmie dotknúť (e2a-1). |
| 34 | e1a-1 b. 3 (Hľadať) | „vstupy na hľadanie osôb a označovanie tvárí, ak dnes na hlavnej obrazovke sú“ | zmenené (nie sú) | Hlavná obrazovka nevolá `PeopleSearchActivity` ani `FaceTaggingActivity` (grep v `MainActivity.kt` = 0). Preskúmať má Spomienky, Ľudia, Miesta, Dokumenty, Špeciálne, Podobné a Hľadať čokoľvek (`MainActivity.kt:549-574`). |
| 35 | e1a-1 b. 3 (Viac) | Viac = **z Domova**: stav, Podobné, „nástroje (Sféra, Server pre PC, Fotoaparát pre PC, Prepojený telefón…)“ | zmenené | Na Domove tieto nástroje nie sú. Domov má pole hľadania, Na upratanie, Spomienku, 6 dlaždíc (Ľudia, Dokumenty, Miesta, Spomienky, Fotoaparát, Obľúbené), riadok stavu a priečinky (`MainActivity.kt:676-724`). Sféra je v ⋮ (`:1492-1494`). Server pre PC, Fotoaparát pre PC a Prepojený telefón sú len v Nastaveniach (`SettingsActivity.kt:1705,1731,1763`). Vo Viac to budú odkazy alebo nová obsluha, nie presun z Domova. |
| 36 | e1a-1 b. 9 | Štartové dialógy ostávajú v MainActivity | platí | `blockIfNewerData` `MainActivity.kt:278`, „Čo je nové“ `:341`, aktualizácia `:342-344`, chyba stránok `:381-394`, upozornenie kópie / Uvítanie `:406`, PC dialóg `onResume` `:1178` → `:1379-1385`, `DataSafetyUi.onResume` `:1270`. |
| 37 | e1a-1 b. 12 | Odsadenia pod spodnou lištou | platí | `setupEdgeToEdge(padBottomImeAndSystem = directoriesGrid, recentGrid)` `MainActivity.kt:330-332`, `setupBottomNavPadding` `:333-337,971-1033`. |
| 38 | e1a-2 b. 1 (D2) | Obľúbené a Kôš sú pripnuté v mriežke | platí | Jednorazové pripnutie `MainActivity.kt:347-355`. ⋮ Kôš len pri `useRecycleBin && !showRecycleBinAtFolders` (`:1439-1440`). Prázdny Kôš sa z mriežky vyradí (`:2583-2590`). |
| 39 | e1a-2 b. 1 (D3) | Sféry: `Pictures/Sfera` | platí | `sphere/SphereStitchService.kt:255,267`. `itemClicked` `MainActivity.kt:2062` rieši len zámok. |
| 40 | e1a-2 b. 2 | Riadky úloh z `IndexStatus` | platí | `IndexStatus.all` `MainActivity.kt:893`. Detail v Nastaveniach `showIndexDetail` `SettingsActivity.kt:1510`, len dlhým podržaním (`:1452-1455`). |
| 41 | e1a-2 b. 2 | Aplikácia: Skontrolovať aktualizácie, Čo je nové | platí | `SettingsActivity.kt:840` (v kópii vypnuté, `:896`), Changelog `:1591`. `EXTRA_FOCUS_ROW` neexistuje. |
| 42 | Plán E2 | `DeletePolicy.kt` | chýba | Neexistuje. |
| 43 | Plán E2; e2a-1 b. 2 | MediaAdapter r. 549–596: heslo ako prvý krok, potom MANAGE_MEDIA | zmenené | `checkDeleteConfirmation` `adapters/MediaAdapter.kt:548-560`: **najprv** `handleMediaManagementPrompt` (`:549`), až potom heslo (`:550-552`). Pri hesle sa dialóg vynechá úplne (`:551-553`). `askConfirmDelete` + `DeleteWithRememberDialog` `:562-599`. Zadanie e2a-1 („Poradie krokov ostáva: heslo → MANAGE_MEDIA → potvrdenie“) opisuje opačné poradie, než je v kóde. |
| 44 | Plán E2; e2a-1 b. 2 | ViewPagerActivity r. 1278–1315 | zmenené (čísla) | `checkDeleteConfirmation` `activities/ViewPagerActivity.kt:1293-1309` (rovnaké poradie: MANAGE_MEDIA `:1298`, heslo `:1299-1302`, skip `:1303-1304`), `askConfirmDelete` `:1311-1337`, `deleteConfirmed` `:1338`. Volá sa z menu `:419` a zo spodnej lišty `:1099`. |
| 45 | e2a-1 b. 2 | PhotoPathsAdapter je vzor | zmenené | `adapters/PhotoPathsAdapter.kt:347-371`: heslo → `ConfirmationDialog`. Pri mazaní **bez** `handleMediaManagementPrompt` (na rozdiel od MediaAdapter a ViewPagerActivity; pri kopírovaní, presune a premenovaní ho má, `:182`, `:303`). Nečíta `skipDeleteConfirmation` ani `temp*`, potvrdenie je vždy a pri vypnutom Koši text `deletion_confirmation` bez „natrvalo“. Mazanie `:376`. |
| 46 | Plán E2; e2a-1 b. 3; D4 | DirectoryAdapter r. 650–694, vetva skip r. 657 | platí | `askConfirmDelete` `adapters/DirectoryAdapter.kt:651-692`, skip `:657`, heslo bez potvrdenia `:653-655`. Navyše: **Vyprázdniť Kôš** (`:660-669`) sa pri hesle aj pri `skipDeleteConfirmation` vykoná bez potvrdenia. `deleteEmptyFolders` `MainActivity.kt:1817`. |
| 47 | Plán E2; e2a-1 b. 4 | SearchActivity `tryDeleteFiles` | platí | `SearchActivity.kt:375-397`. Volá ho `MediaAdapter` cez listener, potvrdenie je teda to z MediaAdapter (`DeleteWithRememberDialog`). Zmena v MediaAdapter pokryje aj Hľadanie aj hľadanie v priečinku. |
| 48 | Plán E2; e2a-1 b. 5 | Skryť „Preskočiť potvrdenie mazania“, Vyčistiť cache bez potvrdenia | platí | `setupSkipDeleteConfirmation` `SettingsActivity.kt:716-722`, export `:2146`, import `:2292`. `setupClearCache` `:1969-1985` (ťuk hneď maže). |
| 49 | Plán E2 (U18) | Šípka MediaActivity pri SHOW_ALL, `switchToFolderView`, `onDestroy` | platí, v E1c | Šípka len pri `!mShowAll` `MediaActivity.kt:581-586`. `switchToFolderView` `:722-727`. `onDestroy` `:323-331`. Späť `:338-348`. Vyňaté zo zadania e2a-1 („Nerob“). |
| 50 | Plán E2 (U18) | `SearchActivity.onNavigateBackClickListener` → vždy `finish()` | platí, **chýba miesto** | `SearchActivity.kt:113-119` (pri neprázdnom dopyte prvé ťuknutie len zavrie pole). Nie je v e2a-1 ani v E1c (OD-5 menuje len SHOW_ALL). |
| 51 | Plán E2 | Rodičia v manifeste Map a PhotoGrid → MainActivity | platí, v E1c/E5 | `AndroidManifest.xml:725-728` (Map → PeopleActivity), `:731-734` (PhotoGrid → MapActivity), `:196-200` (Changelog → Settings), `:247-252` (Pairing → Settings), `:758-762` (PcCamera → Settings). |
| 52 | Plán E2 | Sféra: 5× `AlertDialog.Builder`, X → šípka | hotové v 0.68 / X chýba miesto | Pozri A1 (Sféra). |
| 53 | Plán E2; e2a-1 b. 7 | Pairing, DataSafetyUi, ručná adresa len v DEBUG | hotové v 0.68 | Pozri A1. Zostáva `PeopleSearchActivity.kt:154` (`DatePickerDialog`). |
| 54 | Plán E2 | Porovnávač: lišta Späť jednotne 10 s | platí, **chýba miesto** | `ComparatorActivity.kt:611` (`UNDO_MS = 8000L`), `CompareListActivity.kt:480` (`10_000L`). V zadaní e2a-1 nie je. |
| 55 | Plán E2; e2a-1 b. 9 (U13) | ⋮ MediaActivity „Dočasne zobraziť vylúčené“ chýba | platí | `res/menu/menu_media.xml` má len `temporarily_show_hidden` (`:32`) a `stop_showing_hidden` (`:37`). V `MediaActivity.kt` nie je `temporarilyShowExcluded` (grep = 0). |
| 56 | Plán E2; e2a-1 b. 8 | Texty commons vykajú (d2) | hotové v 0.68 (čiastočne) | Pozri A1. Ostáva „natrvalo“ (OD-12) a premenovanie textov, ktoré stráži `SlovakTextsTest.NAMED`. „Filter media“ a ďalšie slová (U15) som neoveroval (iná časť auditu). |
| 57 | Plán E2; e2a-1 b. 7 | Zoznam výnimiek v `DialogPatternTest` skrátiť | platí | `DEBT` `conventions/DialogPatternTest.kt:36-41`: Sféra 6 (skutočne 0), PeopleSearch 1 (skutočne 1). Pozri C. |
| 58 | e2a-1 b. 2 / OD-12 | `tempSkipDeleteConfirmation`, `tempSkipRecycleBin` sa prestanú nastavovať | platí | Zapisujú ich `MediaAdapter.kt:589,592` a `ViewPagerActivity.kt:1328,1331`. Nulujú `MainActivity.kt:285-286,1309-1316,1326-1327` a `MediaActivity.kt:312-317,327-328`. Čítania sú v kap. B. |
| 59 | Kritika Z1 | SHOW_ALL sa nečíta z intentu | platí | V `app/src/main` nie je `getBooleanExtra(SHOW_ALL` (grep = 0). `MediaActivity.kt:460` aj `ViewPagerActivity.kt:501` berú `config.showAll`. Prázdny priečinok → `isDirEmpty` (`MediaActivity.kt:601-602,823`). |
| 60 | Kritika Z3; 1.4 r. 81 | Notifikácia spracovania → úvodná karta | platí, v E5 | `IndexingService.kt:836,843-848,864`. Rovnaký intent má aj `IndexLimitNotice` (`:891`). |
| 61 | Plán E2 R6 | Zamknutý priečinok pri mazaní stále pýta heslo cez `handleLockedFolderOpening` | zmenené (čiastočne) | `adapters/DirectoryAdapter.kt:734-751`: pri **jednom** priečinku `handleLockedFolderOpening` (`:742-747`), pri **viacerých** sa zamknuté priečinky **potichu vynechajú** (`:749`, `filter { !config.isFolderProtected(it) }`) bez hlásenia. Doplnené pri kontrole. |
| 62 | Plán E2 (Obľúbené, Kôš); e2a-1 b. 3 | Virtuálne priečinky Obľúbené a Kôš pri mazaní | platí (doplnené) | `adapters/DirectoryAdapter.kt:715-728`: Kôš → `tryEmptyRecycleBin(false)` (`:717`), Obľúbené → vymaže len zoznam obľúbených v DB (`mediaDB.clearFavorites()`, `favoritesDB.clearFavorites()`, `:720-721`), súbory sa nemažú. Text potvrdenia pri Obľúbených je `deletion_confirmation` (`:681`). DeletePolicy musí tieto dva prípady rozlíšiť. |
| 63 | Plán E1, kap. 0 (spúšťače) | Automatické spúšťače spracovania z hlavnej obrazovky | platí (doplnené) | `IndexingService.startAutoOnce` v `onCreate` (`MainActivity.kt:374-375`, pri `auto_index`) a `autoScanIfStale` v `onResume` (`MainActivity.kt:1258-1262`). Mimo hlavnej obrazovky `jobs/FamilySyncJob.kt:90` (`TASK_AUTO`). Bežia ako AUTO (pravidlá batérie), nepatria do IndexStartFlow, ale E1a ich pri presune z MainActivity nesmie stratiť. Riadok 23 ich neuvádzal. |

Počet riadkov hlavnej tabuľky A2: **63** (60 pôvodných + 3 doplnené pri nezávislej kontrole).

---

## B. Kde sa čítajú a zapisujú kľúčové voľby (`app/src/main`)

Konštanty: `SHOW_ALL = "show_all"` (`helpers/Constants.kt:43`), `TEMP_SKIP_DELETE_CONFIRMATION` (`:63`), `TEMP_SKIP_RECYCLE_BIN` (`:64`), `USE_RECYCLE_BIN` (`:70`), `SEARCH_ALL_FILES_BY_DEFAULT` (`:105`). Gettery a settery: `Config.kt:113-115` (showAll), `:418-420`, `:422-424`, `:442-444` (useRecycleBin, predvolene true), `:616-620` (searchAllFilesByDefault, predvolene **true**). `skipDeleteConfirmation` a `isDeletePasswordProtectionOn` sú z commons `BaseConfig` (v appke nie sú definované, neoverené v AAR). `start_page` nemá getter ani konštantu (surové prefs `galeria_faces`).

Všetky cesty sú pod `app/src/main/kotlin/org/fossify/gallery/`.

| Kľúč | súbor:riadok | Číta / zapisuje | V akej situácii |
|---|---|---|---|
| config.showAll | activities/MainActivity.kt:1332 | číta | `onDestroy` (nie pri otočení): pri `!showAll` zastaví fetcher a zavrie `GalleryDatabase` |
| config.showAll | activities/MainActivity.kt:1609 | číta | `tryLoadGallery`: `showAll` → `showAllMedia()` (trvalý režim pri štarte), inak `getDirectories()` |
| config.showAll | activities/MainActivity.kt:1670 | zapisuje true | `showAllMedia()` (⋮ `show_all`, `:1495`). Potom MediaActivity(DIRECTORY="") a `finish()` (`:1678-1680`), v PICK `handleMediaIntent` (`:1675`) |
| config.showAll | activities/MediaActivity.kt:325 | číta | `onDestroy`: vynuluje dočasné príznaky a zavrie `GalleryDatabase` |
| config.showAll | activities/MediaActivity.kt:343 | číta | `onBackPressedCompat`: zamkne appku (`appLockManager.lock()`) |
| config.showAll | activities/MediaActivity.kt:460 | číta | `storeStateVariables` → `mShowAll` (okrem Koša a smart albumov) |
| config.showAll | activities/MediaActivity.kt:724 | zapisuje false | `switchToFolderView` (⋮ `folder_view`, viditeľné len pri `mShowAll`, `:372,412`) → nová MainActivity + `finish()` |
| config.showAll | activities/ViewPagerActivity.kt:501 | číta | inicializácia `mShowAll` (listovanie vo všetkých médiách) |
| config.showAll | activities/ViewPagerActivity.kt:1016 | číta | `createShortcut`: extra `SHOW_ALL` odkazu na ploche (nikto ho nečíta) |
| config.showAll | adapters/MediaAdapter.kt:116, :138 | číta | kľúč pre typ zobrazenia a zoradenie (`SHOW_ALL` vs. cesta) |
| config.showAll | adapters/MediaAdapter.kt:521 | číta | `createShortcut` (CAB), extra `SHOW_ALL` |
| config.showAll | dialogs/PickMediumDialog.kt:28 | číta | typ zobrazenia v dialógu výberu média |
| config.showAll | activities/SettingsActivity.kt:2161 | číta | export nastavení |
| config.showAll | activities/SettingsActivity.kt:2307 | zapisuje | import nastavení (obíde migráciu z E1c, Z2) |
| (extra SHOW_ALL, nie config) | MainActivity.kt:1154, PeopleSearchActivity.kt:359, PhotoGridActivity.kt:120, MapActivity.kt:508, DocsActivity.kt:188, SpecialActivity.kt:244, SearchActivity.kt:298, PersonActivity.kt:605 (false); MediaActivity.kt:438, :1098 (`mShowAll`) | zapisuje do intentu | otvorenie prehliadača. Extra sa nikde nečíta (grep `getBooleanExtra(SHOW_ALL` = 0) |
| start_page | activities/MainActivity.kt:488-490 | číta (pref `galeria_faces`, predvolene `PAGE_FOLDERS`, coerce 0..3) | `setupPages`: úvodná stránka pri každom `onCreate` (mimo PICK) |
| start_page | activities/MainActivity.kt:1343-1345 | číta | `onBackPressedCompat`: Späť na inej stránke → úvodná |
| start_page | activities/SettingsActivity.kt:1399 | číta (predvolene 1) | ťuk na „Obrazovka po spustení“ (`settings_start_page_holder`, `res/layout/activity_settings.xml:1025`) |
| start_page | activities/SettingsActivity.kt:1408 | zapisuje | výber v `RadioGroupDialog` (0 Domov, 1 Priečinky, 2 Posledné, 3 Preskúmať, `:1401-1406`). Popisky volieb aj súhrnu berú texty `nav_home`, `nav_folders`, `nav_recent`, `nav_explore` (`:1402-1405`, `:1420-1423`) – ak E1a tieto reťazce premenuje alebo zmaže, Nastavenia neskompilujú |
| start_page | activities/SettingsActivity.kt:1416-1417 | číta | `updateStartPageSummary` (súhrn riadku) |
| PAGE_* (definície) | adapters/MainPagesAdapter.kt:22-25 | – | HOME=0, FOLDERS=1, RECENT=2, EXPLORE=3 |
| PAGE_FOLDERS | activities/MainActivity.kt:322 | číta | poistka: pri zlyhaní stránok skry lištu, nastav Priečinky |
| PAGE_* | activities/MainActivity.kt:423-426 | číta | lišta → index stránky (`setOnItemSelectedListener`) |
| PAGE_* | activities/MainActivity.kt:447-449 | číta | `onPageSelected`: index → položka lišty |
| PAGE_RECENT/HOME/EXPLORE | activities/MainActivity.kt:463, :468, :473 | číta | `onPageSelected`: lenivé načítanie (Posledné, Domov, počty Preskúmať) |
| PAGE_FOLDERS | activities/MainActivity.kt:484 | číta | PICK: zamknúť na Priečinkoch |
| PAGE_* | activities/MainActivity.kt:489-490, :493-495, :500-501 | číta | úvodná stránka podľa `start_page` + prvé načítanie |
| PAGE_FOLDERS | activities/MainActivity.kt:959 | číta | „Zobraziť všetky priečinky“ na Domove |
| PAGE_RECENT | activities/MainActivity.kt:1142 | číta | `invalidateRecent`: prenačítať, ak sú Posledné na obrazovke |
| PAGE_HOME, PAGE_RECENT | activities/MainActivity.kt:1243, :1248 | číta | `onResume`: obnova Domova, zneplatnenie cache Posledných |
| PAGE_HOME | activities/MainActivity.kt:1287 | číta | ticker stavu (len keď je Domov na obrazovke) |
| PAGE_FOLDERS, PAGE_EXPLORE | activities/MainActivity.kt:1344-1348 | číta | `onBackPressedCompat` (úvodná stránka, podpriečinky) |
| PAGE_FOLDERS | activities/MainActivity.kt:1430 | číta | `refreshMenuItems`: Zoradiť, Filter, Zobrazenie, Stĺpce, Nový priečinok len na Priečinkoch |
| PAGE_FOLDERS | activities/MainActivity.kt:1471, :1473 | číta | `onSearchOpenListener`: lupa prepne na Priečinky |
| PAGE_FOLDERS (test) | app/src/test/kotlin/org/fossify/gallery/ui/MainScreenSmokeTest.kt:69 | číta | dymový test PICK |
| searchAllFilesByDefault | activities/MainActivity.kt:1236 | číta | `onResume`: nápoveda lupy („Hľadať“ vs. „Hľadať priečinky“) |
| searchAllFilesByDefault | activities/MainActivity.kt:1475 | číta | `onSearchOpenListener`: otvor SearchActivity (predvolene áno) |
| searchAllFilesByDefault | activities/SettingsActivity.kt:329, :332 | číta / zapisuje | riadok „Hľadať vo všetkých súboroch“ (`settings_search_all_files_holder`, `activity_settings.xml:227`) |
| searchAllFilesByDefault | activities/SettingsActivity.kt:2185, :2330 | číta / zapisuje | export / import nastavení |
| skipDeleteConfirmation | activities/ViewPagerActivity.kt:1303 | číta | prehliadač: Zmazať bez dialógu |
| skipDeleteConfirmation | adapters/MediaAdapter.kt:554 | číta | album, Hľadanie, hľadanie v priečinku: Zmazať bez dialógu |
| skipDeleteConfirmation | adapters/DirectoryAdapter.kt:657 | číta | Priečinky: zmazať priečinky (aj Vyprázdniť Kôš) bez potvrdenia |
| skipDeleteConfirmation | activities/SettingsActivity.kt:717, :720 | číta / zapisuje | riadok „Preskočiť potvrdenie mazania“ |
| skipDeleteConfirmation | activities/SettingsActivity.kt:2146, :2292 | číta / zapisuje | export / import |
| skipDeleteConfirmation | commons AAR `org/fossify/commons/helpers/BaseConfig.class` (`getSkipDeleteConfirmation`, javap) | definícia: číta / zapisuje | kľúč `skip_delete_confirmation`, predvolene `false`. Iná trieda commons ho nečíta (grep v rozbalenom `classes/`) |
| tempSkipDeleteConfirmation | activities/MainActivity.kt:285 | zapisuje false | `onCreate` (prvé spustenie, `savedInstanceState == null`) |
| tempSkipDeleteConfirmation | activities/MainActivity.kt:1309, :1313 | číta / zapisuje false | `onStop` → o `SHOW_TEMP_HIDDEN_DURATION` vynulovať |
| tempSkipDeleteConfirmation | activities/MainActivity.kt:1326 | zapisuje false | `onDestroy` |
| tempSkipDeleteConfirmation | activities/MediaActivity.kt:312, :315, :327 | číta / zapisuje false | `onStop` (odložené), `onDestroy` pri `showAll` |
| tempSkipDeleteConfirmation | adapters/MediaAdapter.kt:554 / :589 | číta / zapisuje | preskočiť dialóg / „nepýtať sa znova“ v `DeleteWithRememberDialog` |
| tempSkipDeleteConfirmation | activities/ViewPagerActivity.kt:1303 / :1328 | číta / zapisuje | to isté v prehliadači |
| tempSkipRecycleBin | activities/MainActivity.kt:286, :1314, :1327 | zapisuje false | `onCreate`, `onStop` (odložené), `onDestroy` |
| tempSkipRecycleBin | activities/MainActivity.kt:1756, :1786 | číta | mazanie priečinkov: text toastu a či ísť do Koša |
| tempSkipRecycleBin | activities/MediaActivity.kt:316, :328 | zapisuje false | `onStop`, `onDestroy` pri `showAll` |
| tempSkipRecycleBin | adapters/MediaAdapter.kt:552, :555, :584 / :592 | číta / zapisuje | mazanie po hesle, bez dialógu, text dialógu / zapamätanie „preskočiť Kôš“ |
| tempSkipRecycleBin | activities/ViewPagerActivity.kt:1301, :1304, :1318 / :1331 | číta / zapisuje | to isté v prehliadači |
| tempSkipRecycleBin | adapters/DirectoryAdapter.kt:681 | číta | text potvrdenia mazania priečinka |
| useRecycleBin | extensions/Activity.kt:561 | zapisuje false | „Vyprázdniť a vypnúť Kôš“ (`emptyAndDisableTheRecycleBin`, ⋮ v Koši `MediaActivity.kt:369,408`) |
| useRecycleBin | activities/SettingsActivity.kt:772, :775, :801-803 | číta / zapisuje | riadok „Kôš“ a viditeľnosť súvisiacich riadkov |
| useRecycleBin | activities/SettingsActivity.kt:2149, :2295 | číta / zapisuje | export / import |
| useRecycleBin | activities/MainActivity.kt:1440 | číta | ⋮ „Otvoriť kôš“ (len keď nie je pripnutý v mriežke) |
| useRecycleBin | activities/MainActivity.kt:1756, :1786 | číta | mazanie priečinkov (`deleteFolders` → Kôš alebo natrvalo) |
| useRecycleBin | activities/MainActivity.kt:2583, :2642 | číta | vyradenie prázdneho Koša z mriežky; denná kontrola starých položiek v Koši |
| useRecycleBin | activities/MediaActivity.kt:377 | číta | ⋮ „Otvoriť kôš“ v priečinku |
| useRecycleBin | activities/MediaActivity.kt:1157, :1200 | číta | `tryDeleteFiles` (Kôš alebo natrvalo), mazanie záznamov DB |
| useRecycleBin | activities/SearchActivity.kt:381, :409 | číta | `tryDeleteFiles` v Hľadaní |
| useRecycleBin | activities/ViewPagerActivity.kt:1318, :1325, :1346 | číta | text dialógu, ponuka „preskočiť Kôš“, samotné mazanie |
| useRecycleBin | adapters/MediaAdapter.kt:584, :586 | číta | text dialógu, ponuka „preskočiť Kôš“ |
| useRecycleBin | adapters/DirectoryAdapter.kt:681 | číta | text potvrdenia mazania priečinka |
| useRecycleBin | adapters/PhotoPathsAdapter.kt:366, :377 | číta | text `ConfirmationDialog`, Kôš alebo natrvalo (Posledné, Dokumenty, Špeciálne, PhotoGrid, osoba, hľadanie osôb) |
| useRecycleBin | compare/CompareTrash.kt:34 | číta | Podobné a duplikáty: mazanie |
| useRecycleBin | sync/PcMarkedPrompt.kt:84, :132, :158 | číta | dialóg z PC pri `onResume` (označené na mazanie) |
| useRecycleBin | sync/PcDeleter.kt:34; sync/MediaServer.kt:559; sync/ServerSync.kt:164, :214 | číta | Server pre PC (mazanie z webu, stav pre web) |
| DeleteWithRememberDialog | dialogs/DeleteWithRememberDialog.kt:10 | – (trieda) | definícia |
| DeleteWithRememberDialog | adapters/MediaAdapter.kt:588 | volá | CAB Zmazať v albume, Hľadaní, hľadaní v priečinku, Obľúbených a Koši |
| DeleteWithRememberDialog | activities/ViewPagerActivity.kt:1327 | volá | Zmazať v prehliadači (horná ponuka `:419`, spodná lišta `:1099`) |
| DeleteWithRememberDialog (test) | app/src/test/kotlin/org/fossify/gallery/ui/ScreenshotsTest.kt:23, :154 | volá | snímka „20-potvrdenie-mazania“. Pri zmazaní triedy test **neskompiluje** |
| isDeletePasswordProtectionOn | adapters/MediaAdapter.kt:550 | číta | mazanie v albume, po hesle **bez** dialógu |
| isDeletePasswordProtectionOn | activities/ViewPagerActivity.kt:1299 | číta | mazanie v prehliadači, po hesle bez dialógu |
| isDeletePasswordProtectionOn | adapters/DirectoryAdapter.kt:653 | číta | mazanie priečinkov a Vyprázdniť Kôš, po hesle bez potvrdenia |
| isDeletePasswordProtectionOn | adapters/PhotoPathsAdapter.kt:348 | číta | mazanie v zoznamoch, po hesle **s** `ConfirmationDialog` |
| isDeletePasswordProtectionOn | commons AAR `org/fossify/commons/extensions/ActivityKt.class` (`handleDeletePasswordProtection`, javap) | číta | **každé** volanie `handleDeletePasswordProtection` (aj pri Presunúť do, nižšie) samo číta príznak: zapnutý → `SecurityDialog`, vypnutý → callback hneď. Definícia príznaku je v `BaseConfig` (commons) |
| isDeletePasswordProtectionOn | activities/SettingsActivity.kt:525, :527, :530, :532, :536 | číta / zapisuje | riadok „Heslo na mazanie súborov“ (`SecurityDialog`) |
| handleDeletePasswordProtection | adapters/MediaAdapter.kt:468 | volá | Presunúť do (CAB) |
| handleDeletePasswordProtection | adapters/MediaAdapter.kt:551 | volá | Zmazať (CAB) |
| handleDeletePasswordProtection | activities/ViewPagerActivity.kt:900, :1300 | volá | Presunúť do; Zmazať |
| handleDeletePasswordProtection | adapters/DirectoryAdapter.kt:582, :653 | volá | Presunúť priečinky; Zmazať priečinky |
| handleDeletePasswordProtection | adapters/PhotoPathsAdapter.kt:175, :349 | volá | Presunúť do; Zmazať |

---

## C. Stav poistky: čo budú E1a a E2a musieť upraviť

### C1. Statické testy (`app/src/test/kotlin/org/fossify/gallery/conventions/`, bežia vždy)

| Test | Čo stráži | Zoznam výnimiek a dĺžka dnes | Dopad E1a / E2a |
|---|---|---|---|
| `DialogPatternTest` (`DialogPatternTest.kt:9-27`) | `AlertDialog.Builder(` a `DatePickerDialog(` v `src/main/kotlin` | `DEBT` (`:36-41`): **2 záznamy**. `sphere/SphereCaptureActivity.kt` → 6 (skutočne 0), `activities/PeopleSearchActivity.kt` → 1 (skutočne 1, `:154`). | E2a skráti: záznam Sféry sa dá hneď vymazať. PeopleSearch ostane, kým sa DatePicker nenahradí (E4). Nové karty E1a nesmú pridať výskyt. `MaterialAlertDialogBuilder` a `TimePickerDialog` test nekontroluje (regex `:33`). |
| `FastScrollerLayoutTest` | `RecyclerView` vo fast-scrolleri má `app:layoutManager` | `DEBT = emptySet()` (`:35`), 0 | E1a: zmena `page_recent.xml` (Spomienka nad mriežkou) musí `recent_grid` nechať s `app:layoutManager`. |
| `MenuHandlersTest` | každé `android:id` v `res/menu/*.xml` má v kóde `R.id.<id>` | `DEBT = emptyMap()` (`:29`), 0 | E1a: `nav_photos`, `nav_search`, `nav_more` (a ponechané `nav_folders`) musia mať `R.id` v kóde. Zmazanie obsluhy položky, ktorá v `menu_main.xml` ostane (napr. `more_apps_from_us`), test zhodí. |
| `ManifestTargetsTest` | `Intent(…, X::class.java)` a ďalšie ciele sú v manifeste, a opačne | `DEBT = emptySet()` (`:84`), 0 | `Destinations` a nové karty bez dopadu, ak sa nevolajú neexistujúce triedy. |
| `LayoutBindingIdsTest` | `findViewById(R.id.x)` v `src/main/kotlin` mieri na id z niektorého `res/layout*/*.xml` (`LayoutBindingIdsTest.kt:10-26`, zdroje len `SourceTree.kotlinFiles` = `src/main/kotlin`, `SourceTree.kt:18,29-30`) | bez zoznamu | E1a: odstránené id z `page_home`/`page_explore` nesmú ostať vo `findViewById` v kóde appky. Testy v `ui/` (napr. `R.id.main_bottom_nav`, `R.id.main_pager`, `R.id.nav_*`) tento test **nekontroluje** – tie zlyhajú až pri kompilácii alebo behu. |
| `ForegroundServiceTest` | služby v popredí majú typ a oprávnenie | `NO_PERMISSION_TYPES` (`:72`), nie je to dlh | bez dopadu |
| `IndexingFailRunTest` | `IndexingService`: zlyhanie behu, pravidlá batérie len pre automatické behy (`:39-48`) | kontroluje text kódu | E1a: ak pridá vlastné `stop()` (nie je nutné, pozri A1), nesmie meniť `chain` ani `onBatteryChanged`; texty, ktoré test hľadá (`:43-47`), musia ostať. |
| (chýba) `DeletePatternTest` | – | – | E2a ho vytvorí: `DeleteWithRememberDialog(` v `src/main` = 0 (dnes 2: `MediaAdapter.kt:588`, `ViewPagerActivity.kt:1327`). |
| (chýba) `ActivityPatternTest` | – | – | V zadaniach 0.69.0 nie je. |

### C2. Ostatné testy, ktoré stoja na dnešných textoch

| Test | Čo stráži | Výnimky a dĺžka | Dopad |
|---|---|---|---|
| `texty/SlovakTextsTest` | tykanie (`FORMAL` `:91-98`), slovník (`FORBIDDEN` `:103`), prekrytia commons (`:60-71`), pevné texty `NAMED` (`:105-119`, 13 textov vrátane `move_to_recycle_bin_confirmation`, `deletion_confirmation`, `skip_the_recycle_bin`, `search_files` = „Hľadať“) | `FORMAL_EXCEPTIONS = emptySet()` (`:101`), 0 | E2a: každá zmena textov mazania („natrvalo“, zánik „Vynechať Kôš…“) musí upraviť `NAMED`. Nový `StringsSlovakTest` z e2a-1 b. 8 by zdvojil `noFormalAddress` a `projectVocabulary`. E1a: nápoveda polí cez `search_files` je pevná. |

### C3. Dymové testy (`app/src/test/kotlin/org/fossify/gallery/ui/`, `-Pui`) a tabuľky

Testy sa kompilujú vždy (vylúčenie `ui/**` je len pri behu, `app/build.gradle.kts:143-153`). Zmena id alebo zmazanie triedy preto zhodí aj kompiláciu bežných unit testov.

| Test / tabuľka | Dnešný stav | Čo musí E1a / E2a upraviť |
|---|---|---|
| `MainScreenSmokeTest` | ťuk na 4 položky lišty (`:37-55`). PICK a GET_CONTENT: lišta skrytá, `currentItem == MainPagesAdapter.PAGE_FOLDERS` (`:58-75`) | E1a: `PAGE_FOLDERS` → `MainTab.FOLDERS`, inak test neskompiluje. Doplniť testy z e1a-1 (štart na 4 kartách, `recreate` s obsahom, Späť, pole v lište). |
| `MainMenuSmokeTest` | parametrizovaný cez všetky id v `menu_main.xml` (`:63-66`). Každé `performIdentifierAction` musí vrátiť true | E1a: položky skryté cez `prepareMenu` zostávajú v menu, test na ne ťuká naďalej (neoverené, či `performIdentifierAction` na skrytej položke vráti true). Zmazané položky test sám vynechá. |
| `ScreenshotsTest` (len `-Psnimky`) | `R.id.nav_home`, `nav_folders`, `nav_recent`, `nav_explore` (`:74-77,84`). `DeleteWithRememberDialog` (`:23,154`) | E1a: id kariet, inak test neskompiluje. E2a: snímka potvrdenia mazania → `ConfirmationDialog`, inak test pri zmazaní triedy neskompiluje. |
| `ModeSmokeTest` | ostrá appka a kópia: párovanie, uvítanie / upozornenie, Skontrolovať aktualizácie (`settings_check_updates_holder`, `settings_auto_update_check_holder`, `settings_search`) | Ak sa vo Viac objaví „Skontrolovať aktualizácie“, treba podľa vzoru dvojicu testov s `Assume`. |
| `SettingsSmokeTest` | ťuk na každý viditeľný `…_holder` (`:85-96`), dialógy zavrie | E2a: skryté riadky (`settings_skip_delete_confirmation_holder`) test len vypíše. IndexStartFlow → dialóg sa zavrie bez potvrdenia, služba sa nesmie spustiť (nový test podľa e2a-1 b. 6). |
| `ActivityLaunchSmokeTest` | všetky aktivity zo zlúčeného manifestu: štart, `recreate`, zavretie | bez zmeny v 0.69.0 (nová aktivita nevzniká) |
| `AppStartSmokeTest` | skutočná `App` z manifestu prejde štartom (`ui/AppStartSmokeTest.kt:21-22`) | bez zmeny (doplnené pri kontrole) |
| `SmokeEnvTest` | skúša samotné prostredie poistky (`SmokeEnv.settle`, výnimky na pozadí, `ui/SmokeEnvTest.kt:39-73`) | bez zmeny (doplnené pri kontrole) |
| `LaunchTable` | `entries` (`LaunchTable.kt:40-79`): **14 riadkov**, z toho **1 skip** (`EditActivity`, `:71-72`, natívna knižnica) | E1a/E2a nové aktivity nemajú. Ak MediaActivity dostane extra na SHOW_ALL, až v E1c. |
| `NavigationMap`, `FunctionMap` | **neexistujú** | E0′ ich vytvorí. E1a podľa e1a-1 prepíše každý riadok. |
| `docs/testy/poistka.md` | tabuľka A uvádza 6 statických testov, `IndexingFailRunTest` v nej chýba | pri pridaní `DeletePatternTest` a máp doplniť tabuľky A a B |

---

## Najdôležitejšie zistenia

1. **„Zastaviť“ spracovanie nemá v appke tlačidlo ani vlastnú funkciu, volanie však existuje.** V UI je len akcia notifikácie (`services/IndexingService.kt:837`, `:850-855`, `:153-161`). Viac v E1a (e1a-2 b. 2) môže zavolať `IndexingService.start(ctx, IndexingService.TASK_STOP)` (verejné `TASK_STOP` `:1044`, `start` `:1154-1165`) bez zmeny `IndexingService`; pri nebežiacej službe sa krátko spustí služba v popredí (`:148`, `:160`).
2. **Línia hľadania pridala spúšťače spracovania mimo IndexStartFlow:** `SearchScreen.downloadClip` a `downloadMultilingual` (`activities/SearchScreen.kt:186-205`). Volá ich riadok stavu Domova (`MainActivity.kt:705-708`), Nastavenia (`SettingsActivity.kt:1431-1436`) a ponuky v hľadaní (`SearchActivity.kt:212`, `MediaActivity.kt:540`). Zadanie e2a-1 b. 6 s nimi nepočíta a riadok stavu má teraz dve vetvy.
3. **Karta „Na upratanie“ bez indexu je v MainActivity** (`MainActivity.kt:818-828`), nie v Podobných a duplikátoch. CompareListActivity spracovanie nespúšťa. Zapojenie IndexStartFlow tam teda môže urobiť len E1a, nie E2a.
4. **Poradie krokov mazania v zadaní e2a-1 nesedí s kódom.** Dnes je najprv MANAGE_MEDIA, potom heslo (`adapters/MediaAdapter.kt:549-552`, `activities/ViewPagerActivity.kt:1298-1300`). Po hesle sa potvrdenie vynechá. PhotoPathsAdapter výzvu MANAGE_MEDIA pri mazaní nemá (`adapters/PhotoPathsAdapter.kt:347-355`), má ju len pri kopírovaní, presune a premenovaní (`:182`, `:303`). Vyprázdniť Kôš na Priečinkoch sa pri hesle aj pri „Preskočiť potvrdenie“ vykoná bez potvrdenia (`adapters/DirectoryAdapter.kt:653-669`).
5. **`searchAllFilesByDefault` je predvolene true** (`helpers/Config.kt:616-620`). Lupa dnes na každej stránke otvára SearchActivity (`MainActivity.kt:1467-1478`), takže po E1a sa Lukášovi zmení správanie poľa na Priečinkoch (filter namiesto hľadania). Zoznam zmien to musí povedať.
6. **Väčšina bodov E2 o dialógoch a textoch je hotová v 0.68:** Sféra (`sphere/SphereCaptureActivity.kt:331-350`), Pairing (`family/PairingUi.kt:86-125`), DataSafetyUi (`safety/DataSafetyUi.kt:204-206`), ručná adresa len v DEBUG (`family/PairingSections.kt:260`), tykanie commons (`res/values-sk/strings_commons_sk.xml`, `texty/SlovakTextsTest.kt`). `DialogPatternTest.DEBT` má pre Sféru stále 6 (`DialogPatternTest.kt:36-41`), hoci skutočne je 0.
7. **Zadanie e1a-1 b. 3 počíta s nástrojmi na Domove, ktoré tam nie sú.** Server pre PC, Fotoaparát pre PC a Prepojený telefón sú len v Nastaveniach (`SettingsActivity.kt:1705,1731,1763`), Sféra v ⋮ (`MainActivity.kt:1492`). „Viac appiek“ (`res/menu/menu_main.xml:86`, `MainActivity.kt:1505`) nemá vo Viac miesto ani v jednom kroku E1a; vo vydávanom flavore foss je však skrytá (`app/src/foss/res/values/bools.xml:4`), takže Lukáš o ňu nepríde.
8. **Poistka sa pri E1a/E2a rozbije už pri kompilácii,** ak sa neupravia testy: `MainScreenSmokeTest.kt:69` (`PAGE_FOLDERS`), `ScreenshotsTest.kt:74-77` (`nav_home/recent/explore`) a `:23,154` (`DeleteWithRememberDialog`). `SlovakTextsTest.NAMED` (`texty/SlovakTextsTest.kt:105-119`) pevne drží dnešné texty mazania. `NavigationMap` a `FunctionMap` ešte neexistujú.

Ďalšie zistenia (bez miesta v 0.69.0):
- Šípka v Hľadaní zatvára na dvakrát (`SearchActivity.kt:113-119`).
- Sféra má X namiesto šípky (`res/layout/activity_sphere_capture.xml:51-57`).
- Lišta Späť v porovnávači má 8 s, v zozname 10 s (`ComparatorActivity.kt:611`, `CompareListActivity.kt:480`).
- „Dočasne zobraziť vylúčené“ na Fotkách nič nezmení (`helpers/Visibility.kt:46`, `RecentPaths.kt:3-4`).

## Neoverené

- ~~Definície v commons AAR~~ – **overené pri kontrole** (javap na `commons-aar/classes`): `BaseConfig.getSkipDeleteConfirmation` (kľúč `skip_delete_confirmation`, predvolene false), `ActivityKt.handleDeletePasswordProtection` sám číta `isDeletePasswordProtectionOn`. Pozri kap. B.
- Že `performIdentifierAction` na položke skrytej cez `isVisible = false` vráti true (dopad na `MainMenuSmokeTest` po E1a).
- Že zmazanie `DeleteWithRememberDialog` alebo `nav_*` zhodí kompiláciu testov. Vyvodzujem to z `app/build.gradle.kts:143-153` (vylúčenie len vo filtri behu), Gradle som nespúšťal.
- ~~Hodnota `hide_google_relations` vo foss~~ – **overené pri kontrole:** `true` (`app/src/foss/res/values/bools.xml:4`), „Viac appiek“ je vo vydanej appke skrytá.
- `BuildConfig.DEBUG` vo `fossDebug`: build typ `debug` nemá prepísané `DEBUG` (`app/build.gradle.kts:79-81`, len `applicationIdSuffix`), podľa štandardu AGP je true. Beh som neoveroval (neoverené behom).
- ~~Záloha `galeria_faces`~~ – **overené pri kontrole:** `res/xml/backup_rules.xml` aj `data_extraction_rules.xml` majú `<include domain="sharedpref" path="." />` a `galeria_faces` nevylučujú, takže `start_page` (a budúce `start_tab`) sa zálohujú a po obnove vrátia.
- Texty mimo mazania (U15: „Filter media“, „Mapa (výber)“ atď.) som v tejto časti neprechádzal.
- Správanie na telefóne (Xiaomi 15, POCO F8) som neoveroval. Všetko je len z čítania kódu.

---

## Zmeny po nezávislej kontrole

Kontrolór prešiel každý kľúč z kap. B vlastným `git grep -nw` v `app/src` (a v rozbalenom commons AAR cez `javap`), všetky verdikty „hotové v 0.68“ a „zmenené“ a 30 verdiktov „platí“ čítaním kódu na commite `2c765834b`, a zoznam testov proti priečinkom `conventions/` a `ui/`. Tabuľka B je úplná: každé miesto zo `git grep` v nej je a žiadne navyše (riadky `Config.kt` gettery/settery sú v úvode kapitoly).

**Opravené (vecne):**
| Kde | Predtým | Teraz |
|---|---|---|
| A1 „TaskChain a Zastaviť“, Najdôležitejšie 1, C1 `IndexingFailRunTest` | „Zastaviť nemá v appke API, E1a ho musí pridať do `IndexingService`“ | `TASK_STOP` je verejná konštanta (`IndexingService.kt:1044`) a verejné `start()` (`:1154-1165`) ju doručí do vetvy `:153-161`. E1a ho môže zavolať bez zmeny `IndexingService`; vedľajší účinok krátkeho štartu služby v popredí (`:148`, `:160`) neoverený na zariadení. |
| A2 r. 27, Najdôležitejšie 7, Neoverené | „Viac appiek“ sa stratí; hodnota `hide_google_relations` vo foss neoverená | Vo foss je `true` (`app/src/foss/res/values/bools.xml:4`), vydáva sa `assembleFossRelease` (`.github/workflows/build-apk.yml:40`): Lukáš položku nevidí. |
| A2 r. 15 | 33 použití `PAGE_*` v MainActivity | 30 (git grep, 30 riadkov aj výskytov) |
| A2 r. 18 | emoji na 5 riadkoch `page_explore.xml` | 7 riadkov (`:270`, `:315` chýbali) |
| A2 r. 45, Najdôležitejšie 4 | PhotoPathsAdapter MANAGE_MEDIA „nemá vôbec“ | nemá len pri mazaní; pri kopírovaní, presune, premenovaní áno (`PhotoPathsAdapter.kt:182,303`) |
| A1 „Poistka“ | `ui/` = 6 testov + ScreenshotsTest | 6 dymových + `SmokeEnvTest` + ScreenshotsTest |
| C1 `LayoutBindingIdsTest` | „testy používajú `R.id.main_bottom_nav`…“ (ako keby ich test strážil) | test číta len `src/main/kotlin` (`SourceTree.kt:18,29-30`), `findViewById` v `ui/` testoch nestráži |

**Opravené čísla riadkov:** `IndexLimitNotice.kt:13-60` → `13-74`; `SearchScreen.kt:141` → `139-140`; `downloadClip :186-195` → `186-196`; `downloadMultilingual :198-205` → `199-206`; `SearchActivity.kt:112-118` → `113-119` (A2 r. 50 aj „Ďalšie zistenia“); `toggle_filename :125-127` → `:128`; `menu_viewpager.xml:31` → `:30`; `setupPages :410-504` → `411-504`; Podobné z Preskúmať `:565-567` → `566-568`; z Domova `:818-819` → `:821`; Na upratanie `:816-827` → `818-828` (A2 r. 22 aj Najdôležitejšie 3); šípka MediaActivity `:582-587` → `581-586`; `switchToFolderView :721-726` → `722-727`; B `PAGE_*` `:447-450` → `:447-449`.

**Doplnené:**
- A2 r. 61: zamknuté priečinky pri hromadnom mazaní sa potichu vynechajú (`DirectoryAdapter.kt:741-751`), plán E2 R6 to opisuje inak.
- A2 r. 62: Obľúbené a Kôš v `deleteFolders` (`DirectoryAdapter.kt:715-728`), vstup pre DeletePolicy.
- A2 r. 63: automatické spúšťače `startAutoOnce` (`MainActivity.kt:375`), `autoScanIfStale` (`:1260`), `FamilySyncJob.kt:90`.
- A2 r. 12: `CompareListActivity.EXTRA_TAB` používa aj `ui/LaunchTable.kt:53`.
- B: riadky commons pre `skipDeleteConfirmation` (`BaseConfig`) a `isDeletePasswordProtectionOn` (čítané vnútri `handleDeletePasswordProtection`).
- B `start_page`: Nastavenia používajú reťazce `nav_home/nav_folders/nav_recent/nav_explore` (`SettingsActivity.kt:1402-1405,1420-1423`).
- C3: riadky `AppStartSmokeTest` a `SmokeEnvTest`.
- Neoverené: tri body uzavreté (commons, `hide_google_relations`, záloha `galeria_faces`), `BuildConfig.DEBUG` doplnený o build súbor.

**Ostáva neoverené:** `performIdentifierAction` na skrytej položke (MainMenuSmokeTest po E1a), zhodenie kompilácie testov (Gradle sa nespúšťal), správanie `start(ctx, TASK_STOP)` pri nebežiacej službe na zariadení, `BuildConfig.DEBUG` behom, texty mimo mazania (U15), telefón.
