# Oponentúra realizačného plánu UI (koncept B) – `ui-etapy.md`

Stav kódu: `rel-0.68` @ `01f3d025c`, len čítanie. Gradle som nespúšťal a v `/home/user/gallery` som nič nezmenil. Kde to pomohlo, pozrel som aj diffy bežiacich línií opráv v `scratchpad/wt/*`, zatiaľ nezlúčené. Čísla riadkov sú orientačné, rovnako ako v pláne.

**Verdikt: realizovateľné po úprave.** Kostra plánu je dobrá: jedna MainActivity, karty ako radiče, poistka v try/catch, tabuľka „dnes → potom“ a ochranné testy. Plán však v dvoch miestach rozbije existujúce funkcie hneď v prvom vydaní (E1 „Zobraziť obsah všetkých priečinkov“, E5 notifikácie). Etapy E1 a E2 nie sú navzájom nezávislé, ako plán tvrdí. Sedem funkcií sa stratí bez náhrady alebo bez rozhodnutia. Poradie etáp prináša Lukášovi upratané Nastavenia zbytočne neskoro.

---

## A. Zásadné (blokujú vydanie etapy)

### Z1 – E1 rozbije „Zobraziť obsah všetkých priečinkov“ aj prehliadač, ktorý sa z neho otvorí
- Plán (kap. 1.4 r. 75, E1 posledná odrážka): `showAll = false` sa nastaví natrvalo a Fotky otvoria `MediaActivity` „s extra SHOW_ALL“ bez `finish()`.
- V kóde sa SHOW_ALL nečíta z intentu, ale z `config.showAll`:
  - `MediaActivity.kt:440` `mShowAll = showAll && mPath != RECYCLE_BIN …` (v `storeStateVariables`, zdroj je `config`). `MainActivity.showAllMedia()` posiela len `DIRECTORY=""` (`MainActivity.kt:1677-1690`).
  - Pri `mShowAll == false` a ceste `""` platí `setupAdapter()` → `isDirEmpty()` (`MediaActivity.kt:538, 759-781`). Ak je zoznam prázdny, zavolá `deleteDBDirectory()` pre cestu `""` a `finish()`. Obrazovka sa teda otvorí a hneď zavrie, alebo ukáže nezmysel.
  - `ViewPagerActivity.kt:481` `mShowAll = config.showAll && …`. Prehliadač otvorený z mriežky „všetko“ by po obnovení (`GetMediaAsynctask … showAll = mShowAll`, r. 1437) listoval len v priečinku danej fotky.
  - `MediaActivity.onBackPressedCompat` (r. 323) a `onDestroy` (r. 305) sa tiež riadia `config.showAll`.
- E1 v zozname súborov nemá MediaActivity, ViewPagerActivity ani `GetMediaAsynctask`. MediaActivity a ViewPager navyše práve menia línie *hladanie* a *data*.
- **Úprava:** V E1 na `config.showAll` vôbec nesiahať a trvalý režim nechať ako dnes. Prechod „showAll z intentu“ dať do samostatnej etapy (E1c, pozri kap. F). Zahŕňa MediaActivity (`mShowAll` z `intent.getBooleanExtra(SHOW_ALL)`), ViewPagerActivity (r. 481 a odkaz r. 995), `onDestroy` a `onBackPressed`, migráciu a test „MediaActivity(SHOW_ALL) pri `config.showAll=false` ukáže médiá a prehliadač lista vo všetkých“.

### Z2 – E2 nie je nezávislá od E1 a `finish()` v „Prepnúť na zobrazenie priečinkov“ zavrie appku
- Plán, E2: „Nezávisí od E1… alebo skôr“ a `switchToFolderView()` r. 658 → `finish()`.
- V dnešnom trvalom režime `showAllMedia()` volá `finish()` na MainActivity (`MainActivity.kt:1687`). MediaActivity je potom koreň úlohy a `finish()` zavrie celú appku, z ktorej sa používateľ už nedostane k priečinkom. Rovnako to dopadne, keď MediaActivity otvorí widget (`MyWidgetProvider.kt:27-33`) alebo odkaz na priečinok na ploche (`DirectoryAdapter.kt:635`).
- Jednorazovú migráciu `showAll → start_tab` z E1 obíde **Import nastavení**: `SettingsActivity.kt:2262` `SHOW_ALL -> config.showAll = value.toBoolean()`, export na r. 2116. Starý exportovaný súbor trvalý režim znovu zapne.
- **Úprava:** `switchToFolderView()` volá `if (isTaskRoot) startActivity(MainActivity) ; finish()`. Import mapuje `show_all=true` na `start_tab=PHOTOS` a `showAll` nezapisuje. Časť U18 z E2 (šípka pri SHOW_ALL, `switchToFolderView`, `onDestroy`) presunúť za etapu, ktorá urobí Z1.

### Z3 – E5: notifikácia s `CLEAR_TOP` zničí rozpracovanú obrazovku
- Plán, kap. 2.2: „Notifikácie použijú `FLAG_ACTIVITY_NEW_TASK | CLEAR_TOP | SINGLE_TOP`“.
- Dnes `IndexingService.openAppIntent()` (`IndexingService.kt:692-697`) používa launch intent s `RESET_TASK_IF_NEEDED`, ktorý úlohu len prenesie dopredu. S `CLEAR_TOP` sa zničí všetko nad MainActivity: `EditActivity` s neuloženou úpravou, `SphereCaptureActivity` počas snímania, `ComparatorActivity` uprostred rozhodovania aj prehliadač. Pri spracovaní, ktoré beží hodiny, je ťuk na notifikáciu bežný.
- Pri studenom štarte z notifikácie `tryLoadGallery()` → `openDefaultFolder()` (`MainActivity.kt:1609-1612, 2425-2440`) otvorí predvolený priečinok **nad** kartou Viac. Pri obnove procesu Android doručí pôvodný intent znova, takže `EXTRA_TAB` prebije uloženú kartu.
- K tej istej `openAppIntent()` pribudla v línii *spracovanie* notifikácia `IndexLimitNotice` (wt/spracovanie, `IndexingService` +221). Plán ju neuvádza.
- **Úprava:** Bez `CLEAR_TOP`. Notifikácia otvorí samostatnú obrazovku „Spracovanie knižnice“ (už ju navrhuje OD-10) cez `TaskStackBuilder` s rodičom MainActivity. Prípadne MainActivity s `REORDER_TO_FRONT`, ale bez rušenia zásobníka. `EXTRA_TAB` čítať len pri `savedInstanceState == null` a pri ňom preskočiť `openDefaultFolder`. Do tabuľky 1.4 doplniť `IndexLimitNotice`.

---

## B. Dôležité

### D1 – E1, R5: po otočení ostane karta Fotky prázdna
- Dnes `setupPages()` pri každom `onCreate` nastaví úvodnú stránku (`MainActivity.kt:484-500`). Potom `ViewPager.onRestoreInstanceState` presunie stránku na uloženú a zavolá `onPageSelected`, pretože sa index zmenil. Lenivé načítanie preto beží.
- Po E1 sú Fotky na indexe 0 a plán „pri `savedInstanceState != null` nenastavuje úvodnú kartu“. Pager teda štartuje na 0, obnoví sa tiež na 0, `onPageSelected` neprebehne a `onShown()` sa nezavolá. Fotky ostanú prázdne. To isté platí po zabití procesu.
- **Úprava:** V `onPostCreate` alebo `onRestoreInstanceState` vždy zavolať `currentTab.onShown(first=true)` a zosynchronizovať `selectedItemId`. Dymový test 4 musí overovať aj obsah, napríklad nastavený adaptér `recent_grid`, nielen `currentItem`.

### D2 – Porušené záväzné pravidlo „každý cieľ má jedno miesto“
- Obľúbené a Kôš sú pripnuté virtuálne priečinky v mriežke Priečinkov (`MainActivity.kt:344-352`, predvolene pripnuté). Plán ich pridáva aj do riadku Zbierky na **tej istej** karte (r. 25: „navyše sú v Zbierkach“).
- Import z Picasa má dve miesta: pás v Ľuďoch a Viac → Zálohy (r. 54).
- **Úprava:** Buď Zbierky bez Obľúbených a Koša, keď sú v mriežke (`config.showRecycleBinAtFolders`, pripnutie), alebo pri E1 odopnúť virtuálne priečinky. Picasa nechať len vo Viac a pás v Ľuďoch nechať len ako dočasnú výzvu.

### D3 – E1, súkromie: čip Sféry otvorí aj vylúčený alebo skrytý priečinok
- Plán: „Sféry `itemClicked(Pictures/Sfera)` (ak priečinok existuje)“. `itemClicked` (`MainActivity.kt:2070-2079`) rieši len zámok cez `handleLockedFolderOpening`. Vylúčenie ani `.nomedia` nerieši.
- **Úprava:** Čip ukázať len pri `Visibility(this).isVisible` pre `Pictures/Sfera` a pri `!config.excludedFolders.contains(…)`. Rovnaké pravidlo pridať do statického testu Zbierok.

### D4 – E2 mazanie: stráca sa funkcia a dve vetvy ostanú mimo pravidla
- `DeleteWithRememberDialog` má začiarknutie „preskočiť Kôš“ (`MediaAdapter.kt:583-596`, `showSkipRecycleBinOption`). Plán ho ruší bez záznamu v strate a bez rozhodnutia vedúceho. OD-12 rieši len vypnutý Kôš.
- `DirectoryAdapter.kt:651-653`: pri zapnutom hesle pre mazanie `handleDeletePasswordProtection { deleteFolders() }` maže **bez** potvrdenia. Plán ruší len vetvu `skipDeleteConfirmation` (r. 657).
- `MediaAdapter.kt:549` `handleMediaManagementPrompt` (výzva MANAGE_MEDIA na Androide 12+) musí ostať pred novým dialógom. Plán ju nespomína.
- Text „Prázdny priečinok sa potom zmaže“ platí len pri `config.deleteEmptyFolders` (`MainActivity.kt:1824-1833`). Mimo filtra médií ostanú v priečinku aj ostatné súbory (r. 1780-1791).
- **Úprava:** Zaradiť do OD „Zmazať natrvalo hneď“ (napríklad položka v ⋮ Koša alebo dlhé podržanie). `DeletePolicy` aplikovať aj po hesle. Text skladať podľa `deleteEmptyFolders`.

### D5 – E3: Hľadanie na `PhotoPathsAdapter` stratí viac než hlavičky dní
- `menu_search.xml` má len `toggle_filename` (Zobraziť názvy súborov). Ten má zmysel pri hľadaní podľa názvu súboru, ktoré `SearchActivity.kt:146` robí (`it.name.contains(text)`).
- SearchActivity podporuje zoznamový režim (`config.getFolderViewType(SHOW_ALL)`, r. 249-287) a CAB `cab_media` so Zmenšiť a Obnoviť z Koša. Nič z toho `PhotoPathsAdapter` nemá (`PhotoPathsAdapter.kt:59-66`, porovnanie `cab_media` a `cab_photo_paths`). OD-9 rieši len hlavičky.
- **Úprava:** Prechod Hľadania na spoločnú mriežku presunúť z E3 do E4, kde sa SearchActivity aj tak prerába. Do `PhotoGridController` doplniť zobrazenie názvov, alebo Hľadanie výslovne vyňať z „jednej mriežky“ s rozhodnutím vedúceho.

### D6 – E4: zhoda mien sa zhorší a filter dokumentov zanikne
- PeopleSearch hľadá **podreťazcom** (`PeopleSearchActivity.kt:279-282`: `normalize(name).contains(t)`), takže „Mar“ nájde Mareka, Máriu aj Martu. `SearchTerms.nameMatches` (`SearchTerms.kt:59-65`) berie celé slovo alebo skloňovaný tvar a predpony nenájde. Plán „Mená len cez `SearchTerms.nameMatches`“ teda zhorší hľadanie osôb pri písaní.
- Dokumenty hľadajú text v rámci zvoleného druhu, napríklad bločky s textom „Lidl“ (`DocsActivity.kt:127-134`). Čip Text v Hľadaní druh nefiltruje.
- E4 mení `SmartSearch` a `SearchActivity`, ktoré prepisuje línia *hladanie* (wt/hladanie: SmartSearch +166/−, ClipSearch +152). Zároveň beží rozhodnutie o modeli hľadania (úlohy #3, #9). Plán túto závislosť neuvádza.
- **Úprava:** V čipe Osoby ponúknuť výber osôb zo zoznamu (ťuk na tvár) a predponu povoliť aspoň pre mená. Pod čipom Text nechať podfilter „Druh dokumentu“. E4 naplánovať až po zlúčení línie *hladanie* a po rozhodnutí o modeli.

### D7 – E0: snímky a dymové testy nebudú automatická brána a plán podcenil zásahy
- CI beží na **JDK 17** (`.github/workflows/tvare-e-ci.yml:26-29`, `build-apk.yml:25-26`). `pr.yml` deleguje na `FossifyOrg/.github`, kde JDK nemáme pod kontrolou. Robolectric pre SDK 35 a 36 potrebuje JDK 21. Testy za `-Pui` sa preto v CI nespustia vôbec, hoci plán ich volá „brána“.
- `isIncludeAndroidResources = true` platí pre **všetky** unit testy, nielen pre `-Pui`. Tvrdenie „preto sú za -Pui“ si protirečí. Riešenie: `isIncludeAndroidResources = providers.gradleProperty("ui").isPresent`.
- `class App : FossifyApp()` je `final` (`App.kt:21`), takže `TestApp : App` vyžaduje zmenu produkčného kódu. Tvrdenie „všetko je len `testImplementation`“ neplatí úplne.
- Verzie som overil v Maven Central a Google Maven: Robolectric 4.18.1, android-all-instrumented `16-robolectric-13921718-2-i7`, Roborazzi 1.79.0 (1.80 a 1.81 existujú), androidx.test core-ktx 1.7.0, junit-ktx 1.3.0, espresso 3.7.0 a Paparazzi 2.0.0-alpha05 existujú. Názov vlastnosti `roborazzi.output.dir` bez pluginu treba overiť prvým behom.
- **Plán prehliada existujúci emulátor v CI:** `tvare-e-ci.yml:75-92` (KVM, `reactivecircus/android-emulator-runner`, API 34, výsledky sa pushujú do vetvy). Dymové testy navigácie ako inštrumentované testy na tomto emulátore by bežali na skutočnom Androide so skutočným MediaStore, PICK a notifikáciami. Odpadne riziko `App.onCreate` v Robolectricu aj problém s JDK.
- **Úprava:** Bránu tvoria statické testy (vždy zapnuté) a inštrumentované dymové testy na emulátore v CI s kópiou workflow tvare-e. Robolectric a Roborazzi sú doplnok bez nároku na bránu. Rozsah E0 prehodnotiť z S/M na M/L.

### D8 – `NavigationMap` nestráži „nič sa nestratí“, len štart aktivít z hlavnej obrazovky
- Test 6 overuje `nextStartedActivity` po kliku. Funkcie bez novej aktivity tým nie sú pokryté: Spustiť alebo Zastaviť spracovanie, server štart a stop, Kopírovať odkaz, zálohy a obnova cez SAF, Picasa import, Skontrolovať aktualizácie, prepínače. Nepokrýva ani vstupy z iných obrazoviek (ikony v Ľuďoch, Nastavenia).
- `SettingsSectionsTest` (E5) overuje len to, že id existuje v `page_home.xml`, nie že je zapojený handler.
- **Úprava:** K `NavigationMap` pridať `FunctionMap` (funkcia → id → očakávaný účinok: spustená služba alebo intent, `ConfirmationDialog`, schránka) a rovnaké tabuľky pre PeopleActivity a SettingsActivity.

### D9 – E5: zoznam „11 spúšťačov“ je zle roztriedený a jedna voľba nemá miesto
- `advancedHolders()` (`SettingsActivity.kt:1523-1535`) neobsahuje 11 spúšťačov:
  - Spúšťače: face_indexing, picasa_import, reembed, ocr, qr, phash, clip.
  - Voľby: **face_auto** (RadioGroup prahu, r. 1031-1053) a auto_ocr.
  - Výpočet: **face_accuracy** (ťuk prepočíta, `refreshWhileCharging`, r. 1060-1077).
  - Hybrid: clip_ml (voľba aj sťahovanie ~500 MB, r. 1621-1647).
  - Plán face_auto nikam nezaraďuje a face_accuracy chybne volá voľbou.
- „Zálohovať teraz“ je položka v dialógu intervalu automatickej zálohy (`AutoBackupSettings.kt:67-89`, `OPTION_NOW`). Rozdeliť ju na voľbu v Nastaveniach a akciu vo Viac znamená refaktor súboru, ktorý práve mení línia *data* (wt/data `AutoBackupSettings.kt` +25).
- `PcCameraActivity` a `ChangelogActivity` majú v manifeste rodiča `SettingsActivity` (Manifest r. 196-200, 758-762). Plán mení rodiča len pri Pairing.
- **Úprava:** V E5 tabuľka všetkých 11 riadkov s triedou (voľba, spúšťač, výpočet, hybrid) a cieľom. Rodiča PcCamera a Changelog zmeniť na MainActivity.

### D10 – Poradie: Nastavenia prídu zbytočne neskoro a duplicita trvá tri vydania
- Podľa plánu „E4 pred E5“, ale E5 (Nastavenia len voľby) od hľadania vôbec nezávisí, iba od karty Viac z E1. Nastavenia sú pritom jadro Lukášovej sťažnosti (U6, ~90 riadkov).
- Okno duplicity Nastavenia + Viac podľa harmonogramu trvá od 0.69.0 cez 0.69.1 a 0.70.0 po 0.70.1, teda tri vydania, nie „jedno až dve“.
- 0.69.0 = E1 + E2 je veľký balík naraz (L + M, zmena navigácie aj zvyku pri mazaní) bez možnosti skúšky na telefóne v cloude.
- **Úprava:** Pozri kap. F.

### D11 – E1: rozsah je podcenený
- MainActivity má 2778 riadkov. Domov a Preskúmať zdieľajú cache: `mLastHomeStats` a `mHomeMemories` (`MainActivity.kt:253-263`), ktoré číta `refreshExploreCounts` (r. 587-588). Po rozdelení na `MoreTab`, `PhotosTab` a `SearchTab` treba spoločný držiak stavu. Plán ho nemá.
- Okrem kariet E1 robí aj `PcServerControl` (vytiahnutie ~120 r. zo Settings), `IndexStartFlow`, `EXTRA_FOCUS_ROW`, `start_tab` a `showAll`. `lint.xml` má ako error `StaticFieldLeak` a `ClickableViewAccessibility`. `setupPages` dnes potrebuje `@SuppressLint`, čo sa prenesie do nových tried.
- **Úprava:** Rozdeliť E1 na E1a (karty, čistý presun 1:1, Viac s odkazmi do Nastavení) a E1b (živé ovládanie vo Viac). Odhad E1a je L, E1b M.

### D12 – E6: vnorený CoordinatorLayout v strane pageru nie je „nízke riziko“
- `activity_main.xml:2-18`: vonkajší `CoordinatorLayout` s `MySearchMenu`, ktorý sa skrýva pri zvitku (`toggleHideOnScroll`), a `MyViewPager` s `appbar_scrolling_view_behavior`. Plán v E6 vkladá do strany ďalší `CoordinatorLayout + AppBarLayout`. Pod ním je `SwipeRefreshLayout` a `RecyclerViewFastScroller`, ktorý s posunom vnútorného app baru nepočíta. Vznikne konflikt vnoreného zvitku (dvojité skrývanie, posuvník mimo).
- **Úprava:** Kartu Spomienka z E1 ponechať a pás robiť ako pevný riadok nad mriežkou. Prípadne E6 vypustiť, kým sa Fotky neprerobia na vlastnú hlavičku v adaptéri.

### D13 – Plán stojí na stave pred líniami opráv a časť je už vyriešená alebo v kolízii
- Posledné už filtrujú cez `Visibility` (wt/data: `RecentPaths.visible` + `Visibility::isVisible` v `queryRecentPaths`). Bod E6 „prejdú na Visibility“ aj `RecentFilterTest` sú teda duplicitné. Pozor aj na zmenu správania: vylúčené sa už neukážu ani pri „dočasne zobraziť vylúčené“.
- wt/spracovanie pridáva `PhotoGridState` (stav zoznamu PhotoGrid cez otočenie a zabitie procesu). E3 má na ňom stavať, nie vymýšľať stavový súbor nanovo.
- wt/sfera mení `SphereCaptureActivity` (+354 r.) a E2 v nej mení 5 dialógov. wt/server mení `PcCameraActivity` a `HttpSyncService`, kde E5 pridáva content intent.
- **Úprava:** Pred E0 urobiť audit po zlúčení všetkých línií (plán ho spomína len pri riadkoch) a vyškrtnúť hotové body.

### D14 – E7: lišta „Späť“ po priradení tváre narazí na op-log rodiny
- Plán: „Výber osoby rovno priradí a ukáže lištu Späť (10 s)“ a zároveň „logika priradenia sa nesmie zmeniť“.
- Dnes vo FaceTagging, PersonActivity ani DecideFacesDialog nie je žiadne „Späť“ (grep `undo|Snackbar` = 0). Op-log rodiny pozná `facesAssigned` a `facesRejected` (`FamilyRecorder.kt:41-46`), nie „zrušiť priradenie“. Vrátenie priradenia predtým nepriradenej tváre sa preto na druhý telefón nedostane a dáta sa rozídu. Nový typ op mení protokol a možno aj `family.db` (Room migrácia).
- **Úprava:** V E7 ponechať potvrdenie bez lišty Späť. Späť pre tváre riešiť ako samostatnú úlohu s návrhom op, testom `OpApplier` a prípadnou migráciou.

---

## C. Drobné

- **d1 – Externé vstupy, ktoré v tabuľke 1.4 a v teste 8 chýbajú:** `com.android.camera.action.REVIEW` a `android.provider.action.REVIEW` → ViewPagerActivity (Manifest r. 135, 145). Plán ich mení v E2 (mazanie) a E8 (menu). SET_WALLPAPER v skutočnosti ide do SetWallpaperActivity, ktorá spustí MainActivity s `ACTION_PICK image/*` (`SetWallpaperActivity.kt:50-53`). Test 5 teda simuluje tok, ktorý nenastáva.
- **d2 – Jazyk:** Texty Galéria+ sú v `values/strings_*.xml` (589 položiek, slovensky ako predvolené), nie v `values-sk/strings.xml` (271 r. upstream). Texty potvrdenia mazania pochádzajú z commons AAR (`org.fossify.commons.R.string.move_to_recycle_bin_confirmation`, `delete_warning`, použité v `MediaAdapter.kt:582`, `DirectoryAdapter.kt:678-684`) a vykajú. `StringsSlovakTest` ich nevidí. Treba ich prepísať rovnakým názvom v appke a test rozšíriť.
- **d3 – PICK:** Odkaz pod filtrom (`MainActivity.kt:389-391` → `launchSearchActivity` r. 1642) v režime výberu otvorí SearchActivity bez extra výberu, takže sa nič nevráti. Ide o dnešnú chybu, ale E1 ten odkaz premenúva. V PICK ho treba skryť (R7).
- **d4 – Počty mimo Visibility:** okrem `countGeotagged` aj `OcrDao.countWithText` (`MainActivity.kt:597-600`, Dokumenty) a počet osôb (r. 590-593). Pre riadok tvárí v E4 použiť existujúce `FaceVisibility.filterPersons` (`faces/FaceVisibility.kt`) namiesto nového `TopPeople`. „Označiť tváre (N)“ cez `FaceVisibility.isVisible` robí `File.exists` na každú tvár (r. 24-31), preto brzdu a strop treba určiť číslom.
- **d5 – Bilancia obrazoviek:** 36 → 33 nesedí s OD-10 (nová obrazovka „Spracovanie knižnice“), správne je 34.
- **d6 – Studený štart z notifikácie priamo do MainActivity** obíde `SplashActivity` (`syncGlobalConfig`, migrácia obľúbených, `SplashActivity.kt:22-60`). Riziko je nízke, ale treba ho uviesť.
- **d7 – ⋮ Dočasne zobraziť skryté a vylúčené** majú byť len na Priečinkoch (r. 8), hoci menia aj obsah Fotiek a Zbierok (globálne `config.temporarilyShow*`).
- **d8 – U17 len čiastočne:** notifikácie hotových indexerov (`ClipIndexer.kt:160`, `OcrIndexer.kt:281`, `FaceIndexer.kt:223`, `QrIndexer.kt:118`, `PhashIndexer.kt:147`) nemajú cieľ ťuku a plán ich neuvádza.

---

## D. Stratené funkcie (bez nového miesta alebo bez rozhodnutia)

1. „Zmazať natrvalo bez Koša“ a „nepýtať sa znova v tejto relácii“ v albume a v prehliadači (`DeleteWithRememberDialog`, `MediaAdapter.kt:583-596`), zaniká v E2.
2. Trvalý režim „Zobraziť obsah všetkých priečinkov“ ako úvodná obrazovka a ako výber pre inú appku so zoskupením po dňoch (`MainActivity.kt:1617-1618, 1677-1690`). E1 ho nahrádza kartou Fotky so stropom 3000 a bez zoskupenia.
3. Hľadanie osoby podľa časti mena (`PeopleSearchActivity.kt:279-282`), stratí sa v E4.
4. Hľadanie textu len v dokumentoch zvoleného druhu (`DocsActivity.kt:127-134`), stratí sa v E4.
5. V Hľadaní: zoznamový režim, „Zobraziť názvy súborov“ (`menu_search.xml`), zoskupenie po dňoch, Zmenšiť a Obnoviť z Koša v CAB. Stratí sa v E3.
6. Voľba „Automatické priraďovanie tvárí“ (`settings_face_auto`, `SettingsActivity.kt:1031`) nemá miesto v E5.
7. Odhad presnosti tvárí s prepočtom (`settings_face_accuracy`, `SettingsActivity.kt:1060-1077`) nie je zaradený.

## E. Externé vstupy: čo prežije

| Vstup | Výsledok po pláne |
|---|---|
| PICK, GET_CONTENT (MainActivity) | Prežije. Pri `config.showAll=true` sa však zmení na výber z priečinkov (Z1, D-2). |
| SET_WALLPAPER (cez SetWallpaperActivity → PICK) | Prežije. Test 5 treba opraviť (d1). |
| VIEW (PhotoActivity, VideoActivity), EDIT/CROP, ATTACH_DATA | Prežijú. |
| REVIEW (ViewPagerActivity) | V pláne chýba (d1). |
| Widget, odkaz na priečinok | Prežije, ale `finish()` z E2 zavrie appku (Z2). |
| Odkaz na fotku (ViewPager s `SHOW_ALL=config.showAll`, r. 995) | Prežije, prehliadač extra ignoruje (Z1). |
| Notifikácia Spracovania, IndexLimitNotice | Riziko `CLEAR_TOP` (Z3). |
| Notifikácia Servera pre PC (akcie Zastaviť a Fotoaparát) | Prežije. Content intent riskuje to isté ako Z3. |
| `galeriaplus://family/pair`, notifikácia zlyhanej synchronizácie | Prežije. |
| Notifikácie Sféry | Prežijú. |
| Dialóg z PC (PcMarkedPrompt v `MainActivity.onResume`) | Prežije, ak `onResume` ostane v MainActivity. |
| APPLICATION_PREFERENCES, RefreshMediaReceiver, BootCompleted, aliasy ikony (SplashActivity.*) | Bez zmeny. |

## F. Navrhované poradie (viac skôr, menšie riziko)

1. **E0′ (po zlúčení línií):** statické testy, `MainTab` a `Destinations`, inštrumentované dymové testy na emulátore v CI podľa `tvare-e-ci.yml`. Robolectric a snímky ako doplnok.
2. **E2a → 0.68.x alebo 0.69.0:** dialógy (Sféra, Pairing, DataSafety), slovník a tykanie vrátane prepísaných textov z commons, `IndexStartFlow` (potvrdenie spustenia, U22), Kopírovať odkaz ako tlačidlo, potvrdenie pri Vyčistiť cache, mazanie Kôš + potvrdenie (s rozhodnutím o „natrvalo“, D4). **Bez U18.** Je to malé, rýchlo viditeľné a nemení navigáciu.
3. **E1a → 0.69.0:** štyri karty ako čistý presun, Zbierky (D2, D3), Viac s odkazmi. `showAll` bez zmeny.
4. **E5 hneď potom (spolu s E1b) → 0.69.1:** Viac naplno, Nastavenia len voľby (D9), notifikácie bez `CLEAR_TOP` (Z3). Druhá polovica Lukášovej sťažnosti príde o dve vydania skôr a duplicita trvá jedno vydanie.
5. **E1c → 0.69.2:** showAll z intentu, U18, migrácia importu (Z1, Z2).
6. **E3 (bez Hľadania) → 0.70.0:** CollectionActivity pre Docs, Special a PhotoGrid nad `PhotoGridState`.
7. **E4 (vrátane Hľadania na spoločnej mriežke):** až po línii *hladanie* a po rozhodnutí o modeli (D5, D6).
8. **E6 (alebo vypustiť), E7 bez lišty Späť (D14), E8.**
