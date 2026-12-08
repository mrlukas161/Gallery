# Zamknutý priečinok a jeho podpriečinky – mapa podľa kódu

Strom: `wt69/rel` (vetva rel-0.69, commit fc9e04859). Cesty v tabuľkách sú relatívne k
`app/src/main/kotlin/org/fossify/gallery/`, ak nie je uvedené inak. Všetko je zistené čítaním kódu
(a bajtkódu commons), nič sa nespúšťalo. Príklad v celej správe: zamknutý je LEN priečinok `A`,
súbor je `A/B/x.jpg`, `A/B` vlastný zámok nemá.

## 1. Zhrnutie

- V appke sú dve pravidlá zamknutia, ktoré sa navzájom nepoznajú:
  - **Presná zhoda** (zdedený kód Fossify + commons): `config.isFolderProtected(cesta)` a
    `handleLockedFolderOpening(cesta)` sa pozerajú len na kľúč `protected_folder_type_<presne táto cesta>`.
    `A/B` pre ne nie je zamknutý.
  - **Zamknutý predok** (nová vrstva `helpers/Visibility.kt` + `helpers/VisibilityRules.kt`, `faces/IndexScope.kt`,
    `faces/FaceVisibility.kt`): `A/B/x.jpg` je zamknutý, lebo zamknutý je predok `A`.
- Presnú zhodu používajú všetky obrazovky priečinkov a vstupy „zvonka" (mriežka Priečinkov, zlúčené podpriečinky,
  „Zobraziť obsah všetkých priečinkov", Domov – zoznam priečinkov, výber priečinka, widget, skratky, prehliadač otvorený
  cez cestu, PICK/GET_CONTENT, hromadné akcie). Predka používajú všetky novšie zoznamy (Posledné/Fotky, hľadanie,
  Ľudia, Spomienky, mapa, Dokumenty, Špeciálne, Obľúbené, Podobné a duplikáty), všetky indexery, Server pre PC
  a Prepojený telefón.
- Výsledok: `A/B/x.jpg` je skrytý na karte Fotky (Posledné), v hľadaní, v Ľuďoch, na mape a nespracúva sa, ale
  v mriežke Priečinkov a v „Zobraziť obsah všetkých priečinkov" sa ukáže aj otvorí bez PIN-u. Našlo sa **12 únikov**
  (kapitola 4) a **9 ďalších nálezov**, ktoré nie sú len o podpriečinkoch (kapitola 5) – najvážnejšie: Kôš ukazuje
  fotky zmazané zo zamknutého priečinka bez PIN-u a niekoľko úloh spracovania tvárí číta súbory zo zamknutých
  priečinkov bez kontroly.
- Stav „odomknuté na teraz" v appke nie je. Jediný nosič odomknutia je extra `SKIP_AUTHENTICATION` v intente
  (MainActivity.kt:2063, MediaActivity.kt:1186-1188, ViewPagerActivity.kt:538). `config.tempFolderPath` so zámkom
  nesúvisí – je to práve vytvorený prázdny priečinok (MainActivity.kt:1897, Context.kt:643-666).

## 2. Ako to robí knižnica commons (6.1.6) – overené v bajtkóde

Zdroják knižnice v Gradle cache nie je (je tam len `commons-6.1.6.aar` v
`~/.gradle/caches/modules-2/files-2.1/org.fossify/commons/6.1.6/.../commons-6.1.6.aar`). Rozbalil som `classes.jar`
do `diag/zamok-podpriecinky/commons-aar/cls` a prečítal `javap -c`:

- `BaseConfig.getFolderProtectionType(path)` = `prefs.getInt("protected_folder_type_" + path, -1)`;
  `getFolderProtectionHash(path)` = `prefs.getString("protected_folder_hash_" + path, "")`;
  `isFolderProtected(path)` = `getFolderProtectionType(path) != -1`. Žiadna normalizácia, žiadni predkovia,
  záleží aj na veľkosti písmen a na tvare cesty (`/sdcard/...` ≠ `/storage/emulated/0/...`).
- `addFolderProtection(path, hash, type)` zapíše oba kľúče pre presnú cestu; `removeFolderProtection(path)` ich zmaže.
- `ActivityKt.handleLockedFolderOpening(path, callback)`: ak `isFolderProtected(path)`, otvorí
  `SecurityDialog(activity, getFolderProtectionHash(path), getFolderProtectionType(path), …)`, inak hneď
  `callback(true)`. **Pýta sa teda len podľa presnej cesty a overuje hash presne tej cesty**, ktorú dostane.
  Pre `A/B` vráti `true` bez dialógu.
- Konštanty: `PROTECTED_FOLDER_TYPE = "protected_folder_type_"`, `PROTECTED_FOLDER_HASH = "protected_folder_hash_"`,
  `PROTECTION_NONE = -1`.
- V commons tieto metódy nevolá nik iný (v triedach sa vyskytujú len v `BaseConfig` a `ActivityKt`) – teda ani
  commons `RenameItemDialog` zámok pri premenovaní nepresúva.

## 3. Nová vrstva (predok)

- `helpers/Visibility.kt:55-63` `lockedFolders()` prejde všetky kľúče `protected_folder_type_*` s hodnotou ≠ -1.
  `:50` pridáva presnú kontrolu `config.isFolderProtected` ako poistku.
- `helpers/VisibilityRules.kt:115-134` `isLocked` / `lockedFolderOf` / `lockedFolder` idú od priečinka fotky nahor
  a vrátia **najbližší** zamknutý priečinok v pôvodnom zápise (PIN sa potom pýta pre neho). Normalizácia:
  malé písmená, `/sdcard` = `/storage/emulated/0` (`:209-220`). Pri chybe nastavení: `isLocked = true`,
  `isVisible/allows = false` (`Visibility.kt:19-33`).
- `allows()` = zamknuté + vylúčené (rozsah spracovania), `isVisible()` = `allows` + skryté (zobrazenie).
- Testy: `app/src/test/.../helpers/VisibilityRulesTest.kt:79` (`lockedFolderIncludesSubfoldersAndIgnoresCaseAndAliases`),
  `:93`, `RecentPathsTest.kt:20`, `safety/AutoBackupHealthTest.kt:441`.

## 4. Úniky – obsah `A/B` sa ukáže, otvorí alebo odošle bez PIN-u (zamknutý je len `A`)

| # | Kde | Reťaz v kóde | Čo sa stane s `A/B/x.jpg` |
|---|-----|--------------|----------------------------|
| U1 | Mriežka Priečinkov (bez „Zlúčiť priame podpriečinky") | `Context.kt:836-924` (žiadny filter zámku) → `MainActivity.kt:2469-2508` → `DirectoryAdapter.kt:807-811` (zámková ikonka len pre presnú cestu) a `:875-907` (inak náhľad) → ťuk `MainActivity.kt:2499-2502` → `itemClicked` `:2059-2068` → commons presná zhoda | Dlaždica `A/B` s náhľadom `x.jpg` a počtom; ťuk otvorí `MediaActivity` s `SKIP_AUTHENTICATION=true` bez PIN-u. |
| U2 | Mriežka Priečinkov so „Zlúčiť priame podpriečinky" | `Context.kt:264-297` `getDirsToShow`, `:300-341` `addParentWithoutMediaFiles`, `:455-492` `updateSubfolderCounts` → ťuk na skupinu `MainActivity.kt:2503-2507` (`mCurrentPathPrefix = path` bez akejkoľvek kontroly) | Dlaždica `A` má zámok (bez náhľadu), ale počet `subfoldersMediaCount` (`DirectoryAdapter.kt:917-933`) zahŕňa `A/B`. Ťuk na `A` vojde do skupiny bez PIN-u, ukáže `A` (so zámkom) a `A/B` s náhľadom; `A/B` sa otvorí bez PIN-u (U1). Ak `A` nemá vlastné fotky, `A` je virtuálna dlaždica (`containsMediaFilesDirectly=false`). |
| U3 | „Zobraziť obsah všetkých priečinkov" | `MainActivity.kt:1666-1679` (`DIRECTORY=""`) → `MediaActivity.kt:283-292` `handleLockedFolderOpening("")` = nič → `Context.kt:962-968` a `GetMediaAsynctask.kt:41` filtrujú `!isFolderProtected(it)` (presná) | Fotky z `A` vypadnú, fotky z `A/B` sú v mriežke. Ťuk → `MediaActivity.kt:1093-1103` → `ViewPagerActivity.kt:538-547` `handleLockedFolderOpening(mPath.getParentPath())` = `A/B` → bez PIN-u. Listovanie `ViewPagerActivity.kt:1452-1461` (showAll), prezentácia `MediaActivity.kt:430-441`, hľadanie v tomto režime podľa názvu (`MediaActivity.kt:476-500` + `activities/SearchScreen.kt:46-66`, `accept` predvolene `true`). |
| U4 | Domov – krátky zoznam priečinkov | `MainActivity.kt:925-951` (z `mDirs`, `:2104`, `:2403`) → `itemClicked` | Riadok „B · počet"; ťuk otvorí bez PIN-u. (Pre `A` sa ukáže meno a počet bez PIN-u, otvorenie pýta PIN.) |
| U5 | Výber pre inú appku (PICK / GET_CONTENT), aj v režime „všetky priečinky" | `MainActivity.kt:2059-2069` + `:2071-2085` `handleMediaIntent` → výsledok `:2032-2057` `fillPickedPaths` / `fillIntentPath` | Používateľ vyberie `A/B/x.jpg` bez PIN-u a appka ju **odošle** volajúcej appke (URI s právom čítania). |
| U6 | Widget priečinka | `WidgetConfigureActivity.kt:164-168` → `PickDirectoryDialog.kt:235-247` (presná, `:243`) → `helpers/MyWidgetProvider.kt:48` náhľad z `directoryDB` bez kontroly → klik `:27-34` → `MediaActivity.kt:283-292` presná | `A/B` sa dá vybrať bez PIN-u, náhľad `x.jpg` je trvalo na ploche, ťuk otvorí `A/B` bez PIN-u. |
| U7 | Skratka na plochu – priečinok aj fotka | `DirectoryAdapter.kt:619-651` (presná), ikona z náhľadu `extensions/Activity.kt:969-990`; skratka fotky `ViewPagerActivity.kt:1007-1031` → otvorenie `:538-547` (rodič presne) | Skratka `A/B` sa vytvorí bez PIN-u, ikona ukazuje náhľad, otvorí sa bez PIN-u. Skratka na `A/B/x.jpg` otvorí fotku bez PIN-u. |
| U8 | Obal albumu – „Iný priečinok" | `DirectoryAdapter.kt:754-785` → `dialogs/PickMediumDialog.kt:63-68` → `PickDirectoryDialog.kt:243` (presná) → `PickMediumDialog.kt:50-60` (`getCachedMedia` + `GetMediaAsynctask` bez kontroly) | Fotky `A/B` sa ukážu v dialógu bez PIN-u a `x.jpg` sa môže stať obalom iného, nezamknutého priečinka (náhľad v mriežke). |
| U9 | Hromadné akcie v mriežke Priečinkov | `DirectoryAdapter.kt:741-752` `handleLockedFolderOpeningForFolders` (pri viacerých filtruje len presnú zhodu), použité v kopírovaní/presune `:575-617`, mazaní `:696-739`; vlastnosti `:302-304`; premenovanie viacerých `:342`; odkrytie `:374` | Pri výbere `A/B` (aj spolu s `A`) sa `A/B` skopíruje/presunie inam, zmaže, premenuje, ukážu sa vlastnosti – bez PIN-u. |
| U10 | Prehliadač otvorený cestou zvonka (VIEW z inej appky, REVIEW, skratka) | `PhotoVideoActivity.kt:194-235, 306-320` → `ViewPagerActivity.kt:538-547` (rodič presne) | `A/B/x.jpg` sa otvorí bez PIN-u (pre `A/x.jpg` sa PIN pýta). |
| U11 | Predvolený priečinok | `MainActivity.kt:2414-2430` → `MediaActivity.kt:283-292` presná | Ak je predvolený `A/B`, otvorí sa pri štarte bez PIN-u. |
| U12 | Kopírovanie/presun – výber cieľa | `extensions/Activity.kt:345-357` → `PickDirectoryDialog.kt:184-197, 218-254` | V zozname cieľov je `A/B` s náhľadom (bez zámkovej ikony), so zlúčením sa dá vojsť do `A` bez PIN-u (`:251`). Ukladať do `A/B` sa dá bez PIN-u (to samo osebe nie je únik obsahu). |

## 5. Ďalšie nálezy (nie sú len o podpriečinkoch)

| # | Nález | Kód | Dôsledok |
|---|-------|-----|----------|
| N1 | **Kôš** nefiltruje pôvodný priečinok | `Context.kt:1096-1107` `getUpdatedDeletedMedia`, `MediaFetcher.kt:312`, `Context.kt:946-948`; otvorenie `Activity.kt:1028` → `MediaActivity.kt:283-292` (presná zhoda na `RECYCLE_BIN`) | Fotka zmazaná z `A` aj z `A/B` je v Koši viditeľná a otvoriteľná bez PIN-u priečinka (pokiaľ nie je zamknutý samotný Kôš). Server pre PC to robí inak – `sync/PcDeleter.kt:186-203` filtruje položky Koša cez `IndexScope` (predok). |
| N2 | Spracovanie tvárí bez kontroly zámku | `faces/FaceRelinker.kt:39-55, 213-242` (kandidáti z celého MediaStore, číta súbor kvôli kľúču obsahu), `faces/RelinkData.kt:103-120` `precomputeKeys`, `faces/RefreshFaces.kt:44-…` („Prepracovať tváre") a `:206-223` `repairUnembedded` (volá `FaceIndexer.kt:186`), `faces/FaceReembedV2.kt:139-196`, `faces/FaceMetaBackfill.kt:104-116, 170` | Súbory v `A` aj `A/B` sa dekódujú a spracúvajú (tváre, odtlačky, kľúče obsahu do family.db), ak tam boli tváre ešte pred zamknutím alebo ak sa tam fotka s tvárou presunula. Porušuje pravidlo „zamknuté sa nespracúvajú". Zobrazenie to skryje (`FaceVisibility`). |
| N3 | `ViewPagerActivity` je exportovaná (`com.android.camera.action.REVIEW`, `AndroidManifest.xml:135, 145`) a číta `skip_authentication` z cudzieho intentu | `ViewPagerActivity.kt:538`; `PhotoVideoActivity.kt:313` extra preposiela | Iná appka môže otvoriť aj `A/x.jpg` bez PIN-u (zdedené z Fossify). |
| N4 | Widget a skratka trvalo ukazujú náhľad aj zo zamknutého `A` | `MyWidgetProvider.kt:48-72`, `DirectoryAdapter.kt:627-651` | PIN sa pýta len raz pri nastavení; náhľad potom visí na ploche. |
| N5 | Premenovanie/presun zamknutého priečinka zámok stratí | `DirectoryAdapter.kt:309-347` (po `RenameItemDialog` sa kľúč nepresunie), commons nikde inde `addFolderProtection` nevolá | Po premenovaní `A` → `A2` je `A2` aj s podpriečinkami odomknutý všade; v nastaveniach ostane mŕtvy kľúč pre `A`. To isté pri premenovaní rodiča `A`. |
| N6 | Export/import nastavení zámky neprenáša | `activities/SettingsActivity.kt:2096-2188` (žiadny `protected_folder_*`), import `:2214-…` | Po obnove nastavení na novom telefóne sú priečinky odomknuté. Exportuje sa však `ALBUM_COVERS` (`:2179`) – môže obsahovať cestu fotky zo zamknutého priečinka (len cesta, nie obsah). |
| N7 | Veľkosť písmen a tvar cesty | commons (kap. 2) vs `VisibilityRules.kt:209-220` | Ak sa cesta v `directoryDB`/MediaStore líši od zapísaného kľúča (napr. `/sdcard/...`), presná zhoda zámok nenájde, nová vrstva áno. |
| N8 | Text oznámenia o zamknutí mlčí o podpriečinkoch | `app/src/main/res/values-sk/strings_commons_sk.xml:105` `lock_folder_notice`; menu `res/menu/cab_directories.xml:88-97` | Pri skrytí a vylúčení texty hovoria „aj s podpriečinkami" (`values-sk/strings.xml:45, 259, 260`), pri zámku nie. |
| N9 | Hľadanie v odomknutom `A` neukáže zhody z OCR/osôb/popisu | `MediaActivity.kt:490-492` → `helpers/SmartSearch.kt:49-50` (`Visibility.isVisible` = false pre `A`) | Nie je únik, len nejednotnosť: po PIN-e sa v `A` hľadá len podľa názvu. (Fotky z `A` sa ani neindexujú – `IndexScope`.) |

## 6. Úplná tabuľka miest

Druh zhody: **presná** = `isFolderProtected` / `handleLockedFolderOpening` na presnej ceste; **predok** = `Visibility`,
`VisibilityRules`, `IndexScope`, `FaceVisibility`; **bez kontroly** = o zamknutí sa nerozhoduje, hoci by malo;
**iné** = súvisí, ale nejde o rozhodnutie o zámku.

### 6.1 Commons a nová vrstva

| Súbor:riadok | Funkcia | Zhoda | Čo riadi | `A/B/x.jpg` (zamknutý len `A`) |
|---|---|---|---|---|
| commons `BaseConfig` (bajtkód) | `isFolderProtected`, `getFolderProtectionType/Hash` | presná | kľúče `protected_folder_*_<cesta>` | `A/B` nie je chránený |
| commons `ActivityKt` (bajtkód) | `handleLockedFolderOpening` | presná | PIN pri otvorení | pre `A/B` callback(true) bez dialógu |
| commons `BaseConfig` | `addFolderProtection` / `removeFolderProtection` | presná | zápis/zmazanie zámku | zámok sa zapíše len pre vybraný priečinok |
| helpers/Visibility.kt:18-63 | `Visibility`, `lockedFolders` | predok | spoločný filter zobrazenia | skrytý |
| helpers/VisibilityRules.kt:115-134 | `isLocked`, `lockedFolderOf`, `lockedFolder` | predok (najbližší) | zámok + PIN pre predka | zamknutý, PIN pre `A` |
| helpers/VisibilityRules.kt:145-173 | `allows`, `allowsFolder`, `isVisible` | predok | rozsah spracovania / zobrazenie | nie |
| faces/IndexScope.kt:13-35 | `allows`, `keepAllowed` | predok | spracovanie, mazanie prestavateľných indexov | nespracuje sa, riadky sa zmažú |
| faces/FaceVisibility.kt:52-89 | `isVisible`, `isLocked`, `filterPersons` | predok | tváre/osoby v UI | skryté; osoba len so zamknutými fotkami sa neukáže |

### 6.2 Priečinky, otvorenie, intenty (Fossify vrstva)

| Súbor:riadok | Funkcia | Zhoda | Čo riadi | `A/B/x.jpg` |
|---|---|---|---|---|
| extensions/Context.kt:836-924 | `getCachedDirectories` | bez kontroly | zoznam priečinkov z `directoryDB` | `A/B` v zozname |
| helpers/MediaFetcher.kt:84-137 | `getFoldersToScan` | bez kontroly | priečinky na skenovanie | `A/B` aj `A` v zozname |
| activities/MainActivity.kt:2087-2412 | `gotDirectories` | bez kontroly | sken + zápis `directoryDB`/`mediaDB` (vnútorná cache) | `A/B` sa naskenuje a zapíše (nie únik sám osebe) |
| extensions/Context.kt:264-297 | `getDirsToShow` | bez kontroly | zlúčené podpriečinky | `A` ako skupina, `A/B` vnútri |
| extensions/Context.kt:300-341, 343-361, 363-453 | `addParentWithoutMediaFiles`, `fillWithSharedDirectParents`, `getDirectParentSubfolders` | bez kontroly | virtuálne rodičovské dlaždice | náhľad virtuálnej `A` = náhľad podpriečinka (pri zámku `A` sa ale nekreslí) |
| extensions/Context.kt:455-492 | `updateSubfolderCounts` | bez kontroly | počty na dlaždici | počet `A` obsahuje fotky `A/B` |
| activities/MainActivity.kt:2469-2508 | `setupAdapter` (klik) | bez kontroly / presná | vstup do skupiny / otvorenie | vstup do `A` bez PIN-u; `A/B` cez `itemClicked` |
| activities/MainActivity.kt:2059-2069 | `itemClicked` | presná | otvorenie priečinka | bez PIN-u |
| activities/MainActivity.kt:925-951 | `refreshHomeFolders` | presná (cez `itemClicked`) | Domov – zoznam priečinkov | zobrazí, otvorí bez PIN-u |
| activities/MainActivity.kt:703 | Obľúbené na Domove | presná (`FAVORITES`) | otvorenie Obľúbených | obsah filtruje predok (6.3) |
| activities/MainActivity.kt:2414-2430 | `openDefaultFolder` | presná (v MediaActivity) | predvolený priečinok | bez PIN-u |
| activities/MainActivity.kt:1666-1679 | `showAllMedia` | bez kontroly | režim všetkých priečinkov | v mriežke |
| activities/MainActivity.kt:2032-2057, 2071-2085 | `fillPickedPaths`, `fillIntentPath`, `handleMediaIntent` | bez kontroly (spolieha sa na presnú pri otvorení) | odoslanie výberu inej appke, tapeta | odošle sa bez PIN-u |
| activities/MainActivity.kt:1530-1556 | `removeTempFolder` | iné | prázdny nový priečinok | – |
| activities/MediaActivity.kt:283-292 | `onResume` → `handleLockedFolderOpening(mPath)` | presná | otvorenie priečinka (widget, skratka, predvolený, Kôš) | bez PIN-u |
| activities/MediaActivity.kt:1186-1188 | `shouldSkipAuthentication` | iné | nosič „už odomknuté" | – |
| activities/MediaActivity.kt:759-806 | `getMedia`, `startAsyncTask` → `getCachedMedia` + `GetMediaAsynctask` | presná (len showAll) | zoznam fotiek | v showAll áno |
| activities/MediaActivity.kt:1093-1103, 430-441 | `openInViewPager`, `startSlideshow` | presná (v prehliadači) | otvorenie, prezentácia | bez PIN-u |
| activities/MediaActivity.kt:476-500 | `searchQueryChanged` | predok (inteligentné zhody) + bez kontroly (názov) | hľadanie v priečinku / v showAll | v showAll zhoda podľa názvu áno |
| extensions/Context.kt:926-1020 (963) | `getCachedMedia` | presná | zoznam fotiek z cache | v showAll áno |
| asynctasks/GetMediaAsynctask.kt:40-52 (41) | `doInBackground` showAll | presná | zoznam fotiek všetkých priečinkov | áno |
| asynctasks/GetMediaAsynctask.kt:53-58 | `doInBackground` jeden priečinok | bez kontroly (kontroluje volajúci) | zoznam fotiek | podľa volajúceho |
| helpers/MediaFetcher.kt:29-82 | `getFilesFrom` | bez kontroly (kontroluje volajúci) | čítanie priečinka | podľa volajúceho |
| activities/ViewPagerActivity.kt:492-547 | `initViewPager` | presná (rodič fotky) | otvorenie fotky cestou | bez PIN-u |
| activities/ViewPagerActivity.kt:553-588 | `continueWithoutAuthentication` | predok | uzavreté zoznamy (Ľudia, hľadanie, Posledné…) | vyradí sa; ak je to otváraná fotka, PIN pre `A` |
| activities/ViewPagerActivity.kt:1452-1461 | `refreshViewPager` | presná (showAll) | listovanie | v showAll áno |
| activities/ViewPagerActivity.kt:1007-1031 | `createShortcut` (fotka) | bez kontroly | skratka fotky | skratka otvorí bez PIN-u |
| activities/PhotoVideoActivity.kt:166-235, 306-320 | `checkIntent`, `openViewPager` | presná (v ViewPager) | VIEW z inej appky | bez PIN-u |
| AndroidManifest.xml:135, 145 + ViewPagerActivity.kt:538 | REVIEW + `skip_authentication` | iné | vstup zvonka | aj `A/x.jpg` bez PIN-u (N3) |
| adapters/DirectoryAdapter.kt:184-185 | `prepareActionMode` | presná | ponuka Zamknúť/Odomknúť | pri `A/B` ponúkne Zamknúť |
| adapters/DirectoryAdapter.kt:292-307 | `showProperties` | presná | vlastnosti | bez PIN-u |
| adapters/DirectoryAdapter.kt:309-347 | `renameDir` | presná | premenovanie | bez PIN-u; zámok sa nepresúva (N5) |
| adapters/DirectoryAdapter.kt:349-404 | `toggleFoldersVisibility`, `hideFolders` | presná | skryť/odkryť | bez PIN-u |
| adapters/DirectoryAdapter.kt:416-434 | `emptyRecycleBin`, `emptyAndDisableRecycleBin` | presná (`RECYCLE_BIN`) | vyprázdnenie Koša | – |
| adapters/DirectoryAdapter.kt:503-525 | `tryLockFolder`, `lockFolder` | presná | zamknutie | zamkne sa len vybraný priečinok |
| adapters/DirectoryAdapter.kt:527-542 | `unlockFolder` | presná | odomknutie | – |
| adapters/DirectoryAdapter.kt:575-617 | `copyFilesTo`, `moveFilesTo`, `copyMoveTo` | presná | kopírovanie/presun z priečinka | bez PIN-u (U9) |
| adapters/DirectoryAdapter.kt:619-651 | `tryCreateShortcut`, `createShortcut` | presná | skratka priečinka s náhľadom | bez PIN-u (U7) |
| adapters/DirectoryAdapter.kt:696-739 | `deleteFolders` | presná | mazanie priečinka (do Koša) | bez PIN-u |
| adapters/DirectoryAdapter.kt:741-752 | `handleLockedFolderOpeningForFolders` | presná | hromadné akcie | `A/B` prejde |
| adapters/DirectoryAdapter.kt:754-785 | `tryChangeAlbumCover`, `pickMediumFrom` | presná | obal albumu | bez PIN-u (U8) |
| adapters/DirectoryAdapter.kt:807-811, 875-907 | `fillLockedFolders`, kreslenie dlaždice | presná | zámková ikonka vs. náhľad | náhľad sa kreslí |
| adapters/DirectoryAdapter.kt:917-933 | počty na dlaždici | bez kontroly | počet fotiek | počet `A` zahŕňa `A/B` |
| dialogs/PickDirectoryDialog.kt:184-197 | `fetchDirectories` | bez kontroly | zoznam cieľov | `A/B` v zozname |
| dialogs/PickDirectoryDialog.kt:218-254 (243, 251) | `gotDirectories` (klik) | presná / bez kontroly (skupina) | výber priečinka (cieľ, widget, obal) | bez PIN-u |
| dialogs/PickDirectoryDialog.kt:199-216 (210) | `showOtherFolder` | presná | výber cez súborový dialóg | bez PIN-u |
| dialogs/PickMediumDialog.kt:50-68 | načítanie fotiek, `showOtherFolder` | bez kontroly / presná | výber fotky | ukáže fotky `A/B` |
| activities/WidgetConfigureActivity.kt:164-185 | `changeSelectedFolder`, `updateFolderImage` | presná | priečinok widgetu | bez PIN-u |
| helpers/MyWidgetProvider.kt:27-34, 36-80 | `setupAppOpenIntent`, `onUpdate` | bez kontroly | náhľad na ploche, otvorenie | náhľad ukáže, otvorí bez PIN-u |
| extensions/Activity.kt:345-357 | `tryCopyMoveFilesTo` | presná (v dialógu) | cieľ kopírovania | do `A/B` bez PIN-u |
| extensions/Activity.kt:1015-1025 | `handleExcludedFolderPasswordProtection` | iné | heslo na zoznam vylúčených | – |
| extensions/Activity.kt:1028-… | `openRecycleBin` | presná (`RECYCLE_BIN`) | Kôš | obsah nefiltrovaný (N1) |
| extensions/Context.kt:154-182 | `movePinnedDirectoriesToFront` (`tempFolderPath`) | iné | poradie dlaždíc | – |
| extensions/Context.kt:643-666 | `addTempFolderIfNeeded` | iné | nový prázdny priečinok | – |
| extensions/Context.kt:1096-1107; helpers/MediaFetcher.kt:312; Context.kt:946-948 | `getUpdatedDeletedMedia`, Kôš | bez kontroly | obsah Koša | po zmazaní viditeľný v Koši (N1) |
| jobs/NewPhotoFetcher.kt:61-… | `onStartJob` → `addPathToDB` | iné | vnútorná cache `mediaDB` | zapíše sa do cache (neukazuje) |
| activities/SettingsActivity.kt:2096-2188, 2214-… | export/import nastavení | iné | prenos nastavení | zámky sa neprenášajú (N6) |
| activities/SettingsActivity.kt:461-541 | `SecurityDialog` pre skryté/vylúčené/appku/mazanie | iné | iné ochrany | – |
| res/values-sk/strings_commons_sk.xml:105; res/menu/cab_directories.xml:88-97 | `lock_folder_notice`, `cab_lock/cab_unlock` | iné | text | o podpriečinkoch mlčí (N8) |

### 6.3 Novšie zoznamy (predok)

| Súbor:riadok | Funkcia | Zhoda | Čo riadi | `A/B/x.jpg` |
|---|---|---|---|---|
| activities/MainActivity.kt:1099-1134, 1150-1157 | `queryRecentPaths`, `openRecentPhoto` (Posledné = budúca karta Fotky) | predok | zoznam fotiek | skrytý |
| helpers/RecentPaths.kt:9-17 | `visible` | predok | Posledné | skrytý |
| helpers/MediaFetcher.kt:307-311 | Obľúbené (album) | predok | zoznam fotiek | skrytý |
| extensions/Context.kt:940-945 | Obľúbené z cache | predok | zoznam fotiek | skrytý |
| helpers/Memories.kt:162-165 | Spomienky | predok | zoznam fotiek | skrytý |
| helpers/SmartSearch.kt:49-50; activities/SearchActivity.kt:196-202 | hľadanie | predok | výsledky | skrytý |
| activities/MapActivity.kt:198-212 | Miesta | predok | mapa, počty | skrytý |
| activities/DocsActivity.kt:95-97 | Dokumenty | predok | zoznam | skrytý |
| activities/SpecialActivity.kt:159-168 | Špeciálne | predok | zoznam | skrytý |
| activities/PhotoGridActivity.kt:57 | mriežka z odovzdaných ciest | predok | zoznam | skrytý |
| activities/PeopleActivity.kt:67; PersonActivity.kt:72; PeopleSearchActivity.kt:202, 237, 264; FaceTaggingActivity.kt:346, 386; dialogs/DecideFacesDialog.kt:66; faces/PersonGrouper.kt:340-… | Ľudia | predok | tváre a osoby | skryté |
| clip/SimilarPhotos.kt:20-38 | Podobné fotky | predok | ponuka + výsledky | skrytý |
| helpers/CompareRepository.kt:43-67, 121-122; helpers/HomeStats.kt:26-36 | Podobné a duplikáty, „Na upratanie" | predok (`allows`) | skupiny | vyradený |
| helpers/PendingCounter.kt:23-29; helpers/IndexStatus.kt:56-59 | počty na spracovanie | predok | počty | nezaráta sa |
| clip/ClipIndexer.kt:70-76; faces/OcrIndexer.kt:66-70, 234; faces/QrIndexer.kt:50-52; faces/PhashIndexer.kt:52-54; faces/GeoIndexer.kt:37-43; faces/FaceIndexer.kt:81-82 | indexery | predok | spracovanie | nespracuje sa; staré riadky (okrem tvárí) sa zmažú |
| faces/FaceRelinker.kt:39-55, 213-242; faces/RelinkData.kt:103-120 | preklopenie tvárí | bez kontroly | spracovanie | súbor sa číta (N2) |
| faces/RefreshFaces.kt:44-…, 206-223 | Prepracovať tváre, oprava odtlačkov | bez kontroly | spracovanie | súbor sa číta (N2) |
| faces/FaceReembedV2.kt:139-196; faces/FaceMetaBackfill.kt:104-116, 170 | prepočet v2, doplnenie metadát | bez kontroly | spracovanie | súbor sa číta (N2) |
| faces/FaceRefreshQueue.kt:17-29 (z faces/FaceRotation.kt:60, 82) | po otočení v prehliadači | bez kontroly | spracovanie | len fotka, ktorú používateľ práve otočil (mal ju otvorenú) |
| sync/MediaServer.kt:706-716, 780-797, 668-677 | index Servera pre PC | predok | odoslanie na PC | PC ju nevidí |
| sync/MediaServer.kt:268-278, 893-896 | prestavba indexu pri zmene `protected_folder_*` | iné | aktuálnosť rozsahu | po zamknutí zmizne z PC |
| sync/PcDeleter.kt:180-203 | Kôš pre PC | presná (Kôš) + predok (položky) | odoslanie na PC | nezobrazí sa |
| sync/PcMarkedPrompt.kt:59 | označené z PC | predok | výzva | vyradí sa |
| family/BundleBuilder.kt:53; family/BundleApplier.kt:59; family/FamilyFaces.kt:37, 67; family/AnchorOutbox.kt:76; family/FamilyRecorder.kt:197; family/LocalPhotoFinder.kt:34, 73 | Prepojený telefón | predok | odoslanie/príjem | neodošle sa |
| safety/AutoBackupFavorites.kt:28-29 | obľúbené v automatickej zálohe | predok (`allows`) | záloha do Documents | nezálohuje sa |

## 7. Obrazovky (len čo som spoľahlivo zistil)

| Obrazovka | Priečinok `A/B` viditeľný | Otvorí sa bez PIN-u | Fotky `A/B` v zmiešaných zoznamoch |
|---|---|---|---|
| Priečinky (bez zlúčenia) | áno | áno | netýka sa |
| Priečinky so zlúčením podpriečinkov | áno (vo vnútri skupiny `A`, do ktorej sa vojde bez PIN-u) | áno | netýka sa |
| Zobraziť obsah všetkých priečinkov | netýka sa | áno | áno |
| Domov – zoznam priečinkov | áno | áno | netýka sa |
| Posledné (budúca karta Fotky) | netýka sa | nie | nie |
| Hľadanie (SearchActivity) | netýka sa | nie | nie |
| Ľudia / Osoba / Označiť osoby | netýka sa | nie | nie |
| Spomienky, Miesta, Dokumenty, Špeciálne, Obľúbené | netýka sa | nie | nie |
| Podobné a duplikáty | netýka sa | nie | nie |
| Výber priečinka (kopírovať/presunúť, widget, obal) | áno | áno | netýka sa |
| Widget | áno (náhľad) | áno | netýka sa |
| Skratka na plochu | áno (ikona s náhľadom) | áno | netýka sa |
| Výber pre inú appku (PICK/GET_CONTENT) | áno | áno (a odošle sa) | áno v režime všetkých priečinkov |
| Prehliadač otvorený zvonka (VIEW/REVIEW) | netýka sa | áno | netýka sa |
| Kôš (po zmazaní z `A/B`) | netýka sa | áno, ak Kôš nie je zamknutý | áno |
| Server pre PC | netýka sa | nie | nie |
| Prepojený telefón | netýka sa | netýka sa | nie (neodošle sa) |
| Notifikácie s náhľadom | netýka sa – v kóde nie je `BigPictureStyle` ani `setLargeIcon` | netýka sa | netýka sa |

## 8. Čo som neoveril

- Vnútro commons `SecurityDialog` (ako porovnáva hash, ako sa správa odtlačok) – len signatúry a volanie.
- Či sa správanie appky na skutočnom zariadení zhoduje s kódom (appka sa nedá spustiť; nič som nespúšťal).
- Či záloha `ZIP` s `family.db` (`safety/AutoBackup.kt`, tabuľka `content_keys`) obsahuje cesty fotiek zo zamknutých
  priečinkov – podľa `RelinkData.precomputeKeys` je to pravdepodobné, ale obsah zálohy som nečítal.
- Presné správanie `SmartSearchResult.splitForGrid` pri zhode podľa názvu v režime všetkých priečinkov (U3) – vidím
  len, že filter `accept` je predvolene `true` (`SearchScreen.kt:53`).
- Či MediaStore/`directoryDB` v praxi vracia cesty s inou veľkosťou písmen než zapísaný kľúč zámku (N7).
- Karta Fotky a nová štruktúra kariet (E1a) v tomto strome ešte nie sú (`activities/main/MainTab.kt` sa v UI
  nepoužíva) – hodnotil som dnešnú stránku Posledné.
- Celý balík `sphere/` a `pccamera/` som prešiel len grepom (vlastné výstupy, o zámku nerozhodujú).
