# Zamknutý priečinok A a jeho podpriečinok A/B: mapa podľa obrazoviek a vstupov

Strom: `wt69/rel`, vetva rel-0.69, commit fc9e04859. Všetko som zistil len čítaním kódu. Nič som nespúšťal a v strome som nič nemenil.
Cesty sú relatívne k `app/src/main/kotlin/org/fossify/gallery/`, ak nie je uvedené inak.
Commons 6.1.6 som čítal z `~/.gradle/.../commons-6.1.6.aar` (javap + res).

**Situácia:** zamknutý je LEN priečinok A (`protected_folder_type_A`). Podpriečinok A/B zámok nemá.
**Tri otázky:** (1) Vidno B, teda názov, náhľad a počet? (2) Dá sa otvoriť bez PIN-u? (3) Objavia sa fotky z A/B v zmiešaných zoznamoch?
**Typ rozhodnutia:**
- **presná zhoda**: `Config.isFolderProtected(path)` alebo commons `handleLockedFolderOpening(path)`, ktorá sama volá `BaseConfig.isFolderProtected(path)` = `getFolderProtectionType(path) != -1`, teda len presný kľúč (javap `ActivityKt.handleLockedFolderOpening`, `BaseConfig.isFolderProtected`);
- **predok**: `helpers/Visibility.kt` / `helpers/VisibilityRules.kt:115-134` (`isLocked`, `lockedFolderOf`, `lockedFolder` prechádza predkov), `faces/IndexScope.kt:17` (`allows` → `VisibilityRules.allowsFolder:147-158`) a `faces/FaceVisibility.kt:60-74`;
- **bez kontroly**: zámok sa nekontroluje vôbec (ani pri A).

Dôležitá vlastnosť commons: PIN sa NEPAMÄTÁ. Každé `handleLockedFolderOpening` sa pýta znova a appka nemá stav „A je teraz odomknuté“. „Odomknúť“ v appke znamená len odstrániť zámok (`DirectoryAdapter.unlockFolder`, `DirectoryAdapter.kt:527-541`).

---

## 1. Tabuľka povrchov

| # | Povrch | (1) vidno B | (2) otvorí sa bez PIN-u | (3) fotky A/B v zmiešaných zoznamoch | Rozhoduje | Dôkaz (súbor:riadok, funkcia) |
|---|---|---|---|---|---|---|
| 1 | Mriežka Priečinkov, **bez zoskupenia** | **áno**: dlaždica A/B s náhľadom, názvom a počtom. Ikonu zámku dostane len dlaždica A | **áno** | netýka sa | presná zhoda | Ikona zámku `adapters/DirectoryAdapter.kt:875-880`, zoznam zámkov `fillLockedFolders:807-811`. Ťuk `activities/MainActivity.kt:2499-2501` → `itemClicked:2059-2069` → `handleLockedFolderOpening(path)` (presná zhoda). Zoznam z `extensions/Context.kt:836-924 getCachedDirectories` sa o zámok nestará |
| 2 | Mriežka Priečinkov, **so zoskupením priamych podpriečinkov** | **áno**. Navrchu je dlaždica A so zámkom a počtom `[n]`, ktorý zahŕňa aj A/B (`updateSubfolderCounts`, `Context.kt:455-492`). Po ťuku na A sa ukáže A/B s náhľadom | **áno**. Ťuk na skupinu A vojde do A **bez PIN-u**, PIN sa nepýta ani pri A/B | netýka sa | presná zhoda (pri vojdení do skupiny žiadna kontrola) | `MainActivity.kt:2499-2507` (`subfoldersCount > 1` → `mCurrentPathPrefix = path` bez `handleLockedFolderOpening`), `Context.kt:264-298 getDirsToShow`, `363-453 getDirectParentSubfolders`, rodič bez médií `300-340 addParentWithoutMediaFiles` |
| 3 | Domov, zoznam „Priečinky“ | **áno**: názov · počet | **áno** | netýka sa | presná zhoda | `MainActivity.kt:925-953 refreshHomeFolders` (z `mDirs`, `2403`) → `itemClicked(dir.path)` |
| 4 | Režim „Zobraziť obsah všetkých priečinkov“ (MediaActivity `DIRECTORY=""`) | netýka sa | **áno**: fotky z A/B sa otvoria | **áno**: A/B je primiešané, vynechá sa len presne A | presná zhoda | `asynctasks/GetMediaAsynctask.kt:41`, cache `extensions/Context.kt:963 getCachedMedia`. Otvorenie `activities/MediaActivity.kt:1093-1103 openInViewPager` (`SKIP_AUTHENTICATION=false`) → `ViewPagerActivity.kt:540-547` `handleLockedFolderOpening(parent)` |
| 4a | To isté + hľadanie v albume | — | áno | **áno**: uzavretý zoznam výsledkov nejde cez Visibility (bez SKIP sa `continueWithoutAuthentication` nevolá) | presná zhoda | `MediaActivity.kt:1087-1091 searchResultsToBrowse`, `ViewPagerActivity.kt:537-547` |
| 5 | Album (MediaActivity) z mriežky alebo Domova | — | **áno** (A/B) | netýka sa (len A/B, nerekurzívne) | presná zhoda | `MainActivity.kt:2059-2069` (PIN len pri presnej zhode, potom `SKIP_AUTHENTICATION=true`), `MediaActivity.kt:283-292` |
| 5b | Album z iného miesta: widget, odkaz na priečinok, predvolený priečinok | — | **áno** (A/B). A pýta PIN | — | presná zhoda | `MediaActivity.kt:283-292 handleLockedFolderOpening(mPath)`. Widget `helpers/MyWidgetProvider.kt:27-31`, odkaz `adapters/DirectoryAdapter.kt:627-645`, predvolený `MainActivity.kt:2414-2429` |
| 6 | Prehliadač z appky: mriežka/album | — | **áno** | posúvanie ostáva v A/B (pri `config.showAll` v celej knižnici bez presne A) | presná zhoda | `MediaActivity.kt:1095-1101` (SKIP z albumu), `ViewPagerActivity.kt:499-501, 1458` |
| 6b | Prehliadač z uzavretých zoznamov (Ľudia, osoba, hľadanie osôb, Posledné, mapa, Dokumenty, Špeciálne, PhotoGrid) | — | **nie**: ak sa cesta z A/B do zoznamu dostane, appka si vypýta PIN **pre A** (`lockedFolderOf`) a ukáže len tú fotku | nie: zoznam sa prefiltruje | predok | `ViewPagerActivity.kt:555-587 continueWithoutAuthentication` |
| 7 | Prehliadač z inej appky (VIEW → PhotoActivity/VideoActivity → PhotoVideoActivity; REVIEW priamo) | — | **áno** pre A/B. Pre A sa PIN pýta | pri `config.showAll` posúvanie cez celú knižnicu vrátane A/B | presná zhoda | `PhotoVideoActivity.kt:307-319 openViewPager` → `ViewPagerActivity.kt:537-547`. `mShowAll` `ViewPagerActivity.kt:499-501`. Pozri aj únik U10 |
| 8 | Karta Posledné (Fotky) | nie | nie (z karty sa k nemu nedostaneš) | **nie** | predok | `MainActivity.kt:1131-1134` (`Visibility.isVisible` → `helpers/RecentPaths.kt:15`), prehliadač `1150-1158` (uzavretý zoznam) |
| 9 | Hľadanie (SearchActivity), **výsledky po zadaní textu** (názov, osoba, text OCR, QR, popis CLIP, „Zobraziť ďalšie“) | nie | nie z výsledkov | **nie** | predok | `activities/SearchActivity.kt:199-202` (`SearchScreen.gridItems` s `visibility.isVisible`), `helpers/SmartSearch.kt:49-53, 70-71` |
| 9a | Hľadanie, **mriežka pred zadaním textu** (hneď po otvorení) | netýka sa | **áno**: ťuk → prehliadač bez SKIP → presná zhoda | **áno**: počiatočná mriežka je `mAllMedia` z `getCachedMedia("")` bez Visibility (A/B áno, presne A nie) | presná zhoda | `SearchActivity.kt:78 getAllMedia`, `346-355`, `234-244 setupAdapter` (`MediaAdapter(…, mAllMedia…)`). Filter sa spustí až pri `onSearchTextChangedListener` (`121-124`). Commons `MySearchMenu.focusView` robí len `requestFocus` (javap) |
| 10 | Ľudia (PeopleActivity) | nie: tváre z A/B sa nerátajú. Osoba len so zamknutými tvárami sa neukáže | nie | **nie** | predok | `activities/PeopleActivity.kt:253`, `faces/FaceVisibility.kt:60-82`, `faces/PersonGrouper.kt:344-350` |
| 11 | Osoba (PersonActivity), Označiť osoby, Návrhy, Hľadať osobu | nie | nie (prehliadač 6b) | **nie** | predok | `PersonActivity.kt:142, 163, 209, 596-606`, `FaceTaggingActivity.kt:346, 386`, `dialogs/DecideFacesDialog.kt:66`, `PeopleSearchActivity.kt:202, 237, 264` |
| 12 | Miesta a mapa (MapActivity) + zhluk → PhotoGrid | nie | nie | **nie** | predok (dvakrát: IndexScope + Visibility) | `activities/MapActivity.kt:198-212`, `PhotoGridActivity.kt:56-57`, prehliadač `MapActivity.kt:504-508` |
| 13 | Dokumenty (DocsActivity, aj Preukazy) | nie | nie | **nie** | predok | `activities/DocsActivity.kt:95-97`, prehliadač `180-188` |
| 14 | Špeciálne fotky (panorámy, pohyblivé, HDR, RAW) | nie | nie | **nie** | predok | `activities/SpecialActivity.kt:157-169 queryImages`, prehliadač `236-244` |
| 15 | Pohyblivé fotky | nie v Špeciálnych ani na PC | v prehliadači sa prehrá, ak fotku otvoríš z mriežky (r. 1/6) | nie | predok (Špeciálne, PC) / presná zhoda (prehliadač) | `SpecialActivity.kt:159-168`, PC `/api/motion` cez `MediaServer.kt:212, 541-545 itemOf` |
| 16 | QR | nie: A/B sa neindexuje | — | **nie** (hľadanie, hľadanie osôb s filtrom QR) | predok | `faces/QrIndexer.kt:50-52`, `SmartSearch.kt:107`, `PeopleSearchActivity.kt:240, 264` |
| 17 | Spomienky (Domov karta, MemoriesActivity → PhotoGrid) | nie | nie | **nie** | predok | `helpers/Memories.kt:163-165`, `PhotoGridActivity.kt:56-57`, `MemoriesActivity.kt:70` |
| 18 | Podobné a duplikáty (CompareList, Comparator, karta Na upratanie, HomeStats) | nie | nie | **nie** | predok | `helpers/CompareRepository.kt:43-46, 64-67, 121-122` |
| 18a | „Podobné fotky“ z prehliadača | — | pre fotku z A/B: „nič sa nenašlo“, aj keď je fotka otvorená | výsledky bez A/B | predok | `clip/SimilarPhotos.kt:21-25, 35-39` |
| 19 | Obľúbené (dlaždica Domov, virtuálny priečinok v mriežke, album) | nie: náhľad aj obsah idú cez filter | nie | **nie** | predok | `helpers/MediaFetcher.kt:310`, `extensions/Context.kt:941-945`, tile `MainActivity.kt:2151-2161` (obsah cez `getFilesFrom(FAVORITES)`) |
| 19a | Export obľúbených (Nastavenia) | **áno**: do súboru idú cesty aj z A a A/B | netýka sa | netýka sa | bez kontroly | `activities/SettingsActivity.kt:2020-2033` (`favoritesDB.getValidFavoritePaths()`) |
| 20 | Kôš v appke | **áno**: zmazané fotky z A/B (aj z A) s náhľadom | **áno**, ak samotný Kôš nie je zamknutý | netýka sa | bez kontroly pôvodu (len zámok Koša) | `helpers/MediaFetcher.kt:312`, `extensions/Context.kt:1096-1107 getUpdatedDeletedMedia`, `extensions/Activity.kt:1028-1033 openRecycleBin` |
| 21 | Výber pre inú appku: PICK / GET_CONTENT, viacnásobný výber, tapeta (SET_WALLPAPER → PICK) | **áno** (mriežka r. 1/2) | **áno**: fotku z A/B vrátiš bez PIN-u | **áno**, ak je zapnuté „Zobraziť všetko“ (`MainActivity.kt:1608-1609` → `showAllMedia:1666-1679` → `handleMediaIntent`) | presná zhoda | `MainActivity.kt:297-304, 2059-2088`, `MediaActivity.kt:1034-1074 itemClicked` (výsledok/tapeta), `SetWallpaperActivity.kt:49-54` |
| 22 | Widget: nastavenie (WidgetConfigureActivity) | **áno**: výber cez PickDirectoryDialog (r. 23). Úvodný náhľad = prvý priečinok z cache **bez kontroly** (môže to byť aj A) | výber A/B bez PIN-u | netýka sa | presná zhoda (výber), bez kontroly (úvodný náhľad) | `activities/WidgetConfigureActivity.kt:67-73, 164-185`, `PickDirectoryDialog.kt:243` |
| 22a | Widget na ploche | **áno**: náhľad a názov A/B trvalo na ploche (aj pri A, ak ho používateľ po PIN-e vybral) | ťuk → MediaActivity: A/B bez PIN-u, A s PIN-om | netýka sa | bez kontroly (náhľad), presná zhoda (otvorenie) | `helpers/MyWidgetProvider.kt:27-31, 45-70` |
| 23 | Výber priečinka pri kopírovaní/presune (PickDirectoryDialog) | **áno**: náhľad, názov, počet; so zoskupením vojdeš do skupiny A bez PIN-u | **áno**: A/B ako cieľ bez PIN-u (zápis do zamknutého podstromu) | netýka sa | presná zhoda | `dialogs/PickDirectoryDialog.kt:185, 226-252` (PIN `243`, skupina `251`), „Iný priečinok“ `210` |
| 23a | Akcie nad dlaždicou A/B v mriežke (kopírovať obsah, presunúť, premenovať, vlastnosti, obal, skryť, odkaz, zmazať) | — | **áno**: všetky bez PIN-u | — | presná zhoda | `DirectoryAdapter.kt:292-306, 309-345, 575-587, 741-753 handleLockedFolderOpeningForFolders` |
| 24 | Server pre PC: zoznam, náhľady, sťahovanie, ZIP, meta, obľúbené, pohyblivé, skupiny, kvalita, mazanie | nie | nie | **nie**: id mimo indexu = 404/„unknown id“ | predok | `sync/MediaServer.kt:708-714 rebuildIndex`, `780-794 collect` (`scope.allows`), `541-545 itemOf`, `676 indexOne`. Mazanie `sync/ServerSync.kt:155-161`. Obľúbené `ServerExtras.kt:85-89` |
| 24a | Server pre PC: Kôš z PC | nie | nie | nie | predok + presná zhoda pre zámok Koša | `sync/PcDeleter.kt:179-200` |
| 24b | Server pre PC: výzva „označené na PC“ v appke | nie | — | nie | predok | `sync/PcMarkedPrompt.kt:59` |
| 25 | Fotoaparát pre PC | netýka sa (záber ide do `DCIM/Camera`) | — | ak je `DCIM` (alebo predok) zamknutý, nový záber sa do indexu PC nedostane a PC dostane `item: null` | predok | `pccamera/PcCameraActivity.kt:404`, `PcCameraLogic.kt:141`, `MediaServer.kt:184-187, 668-679`, `ServerCamera.kt:79-83`. Čo s `null` urobí stránka PC: **neoverené** |
| 26 | Prepojený telefón: čo sa posiela | nie | — | **nie**: balík, tváre, kotvy ani výsledky z A/B neodídu, ani pri ručnom „Poslať“ | predok | `family/BundleBuilder.kt:51-56 isAllowed/build`, `FamilyFaces.kt:37, 67`, `AnchorOutbox.kt:65-76`, `FamilyRecorder.kt:87, 197`, príjem `BundleApplier.kt:40`, `LocalPhotoFinder.kt:16` |
| 27 | Spracovanie knižnice (tváre, OCR, QR, poloha, pHash, CLIP) | — | — | **nie**: A/B sa nespracuje a staré riadky sa zmažú (tváre nie) | predok | `faces/FaceIndexer.kt:81-82`, `OcrIndexer.kt:66-70, 234`, `GeoIndexer.kt:37-43`, `QrIndexer.kt:50-52`, `PhashIndexer.kt:52-54`, `clip/ClipIndexer.kt:70-72`, počty `helpers/IndexStatus.kt:56`, `PendingCounter.kt:23` |
| 28 | Zálohy osôb (.galeria-family, ručná aj automatická) | nie | — | tváre z A/B sa vynechajú (`omitted`) | predok | `family/PeopleBackup.kt:57-79` (cez `FamilyFaces`) |
| 28a | Automatická záloha: ZIP s people.db, extras.db, family.db + obľúbené | — | — | obľúbené z A/B sa vynechajú. Surové kópie DB sa nefiltrujú (`family.db.content_keys` má stĺpec `path`) | predok (obľúbené) / bez kontroly (DB) | `safety/AutoBackupFavorites.kt:28-29`, `safety/AutoBackup.kt:20, 166-176`, `family/FamilyEntities.kt:24-31`. Či v `content_keys` môžu ostať cesty z A/B z čias pred zamknutím: **neoverené** |
| 29 | Notifikácie | nikde žiadny náhľad (`setLargeIcon`/`BigPictureStyle` sa v kóde nevyskytuje) | Sféra: ťuk na „Guľa je hotová“ otvorí prehliadač gule **bez kontroly** | — | bez kontroly (Sféra) | `sphere/SphereStitchService.kt:376-390, 551-552`. Ostatné notifikácie obsahujú len text a počty: `HttpSyncService.kt:234, 312-320`, `FamilySend.kt:199-237`, indexery |
| 30 | Sféra (výstup `Pictures/Sfera`) | ak je zamknutý `Pictures` (A), Sfera je A/B: **áno** v mriežke | **áno**: mriežka bez PIN-u, notifikácia bez akejkoľvek kontroly | nie (Posledné, hľadanie…) | presná zhoda (mriežka) / bez kontroly (SphereViewerActivity) | `SphereStitchService.kt:249-287`, `SphereViewerActivity.kt:89` (žiadny zámok), `fragments/PhotoFragment.kt:729-735 openPanorama` |

---

## 2. Úniky: obsah A/B dostupný bez PIN-u

- **U1 Mriežka Priečinkov bez zoskupenia:** A/B má náhľad, názov a počet a otvorí sa bez PIN-u. Dôkaz: `DirectoryAdapter.kt:875-880`, `MainActivity.kt:2059-2069`.
- **U2 Mriežka so zoskupením:** ťuk na skupinu A vojde dnu **bez PIN-u** (`MainActivity.kt:2503-2506`). Uvidíš A/B s náhľadom a otvoríš ho bez PIN-u. Počet `[n]` a súčet médií na dlaždici A prezradia obsah podstromu (`Context.kt:455-492`).
- **U3 Domov, zoznam Priečinky:** A/B je tam s počtom a otvorí sa bez PIN-u (`MainActivity.kt:945-951`).
- **U4 „Zobraziť obsah všetkých priečinkov“:** fotky z A/B sú primiešané, otvoria sa a dá sa cez ne listovať (`GetMediaAsynctask.kt:41`, `Context.kt:963`). Platí aj pre hľadanie v albume v tomto režime (`MediaActivity.kt:1087-1091`).
- **U5 Hľadanie pred zadaním textu:** počiatočná mriežka SearchActivity je nefiltrovaná (`SearchActivity.kt:234-244, 346-355`). Ťuk otvorí fotku z A/B bez PIN-u (`SearchActivity.kt:290-300` → `ViewPagerActivity.kt:540-547`). Po napísaní textu už A/B nevidno, takže samotné Hľadanie je nejednotné.
- **U6 Album a prehliadač otvorený z widgetu, odkazu, predvoleného priečinka alebo z inej appky (VIEW/REVIEW):** pre A/B sa PIN nepýta (`MediaActivity.kt:283-292`, `ViewPagerActivity.kt:540-547`, `PhotoVideoActivity.kt:307-319`). Pri `config.showAll` môžeš z jednej fotky listovať aj do A/B (`ViewPagerActivity.kt:499-501, 1458`).
- **U7 Výber pre inú appku (PICK, GET_CONTENT, viacnásobný, tapeta):** fotku z A/B vrátiš inej appke bez PIN-u. V režime „Zobraziť všetko“ je A/B primiešané (`MainActivity.kt:1608-1609, 1666-1679`, `MediaActivity.kt:1034-1074`).
- **U8 Widget:** náhľad A/B (a pri výbere po PIN-e aj náhľad A) visí trvalo na ploche a otvorí sa bez PIN-u (`MyWidgetProvider.kt:27-70`). Úvodný náhľad v nastavení widgetu je prvý priečinok bez kontroly zámku (`WidgetConfigureActivity.kt:67-73, 177-183`).
- **U9 Kopírovanie/presun:** PickDirectoryDialog ukazuje náhľad A/B. Do A/B sa dá kopírovať a presúvať bez PIN-u a so zoskupením sa dá vojsť do A bez PIN-u (`PickDirectoryDialog.kt:226-252`). Obsah A/B sa dá skopírovať alebo presunúť z mriežky bez PIN-u (`DirectoryAdapter.kt:574-587`).
- **U10 Kôš v appke:** zmazané fotky z A/B (aj z A) sú v Koši s náhľadom. Pôvod sa nekontroluje (`MediaFetcher.kt:312`, `Context.kt:1096-1107`). Na PC je ten istý Kôš filtrovaný predkom (`PcDeleter.kt:198`), takže medzi appkou a PC je nesúlad.
- **U11 Sféra:** ak je zamknutý `Pictures`, výsledná guľa v `Pictures/Sfera` sa ukáže v mriežke. Notifikácia „Guľa je hotová“ otvorí prehliadač gule bez akejkoľvek kontroly (`SphereStitchService.kt:376-390`).
- **U12 Export obľúbených:** do súboru idú aj cesty z A a A/B (`SettingsActivity.kt:2027-2031`). Unikne len zoznam ciest.
- **Vedľajší nález (týka sa aj samotného A, nielen A/B), U13:** ViewPagerActivity je exportovaná (`AndroidManifest.xml:127-131`) a PhotoVideoActivity prepošle extra `skip_authentication` z cudzieho intentu (`PhotoVideoActivity.kt:313`). Ak extra príde a `PathTransfer.forViewer` je prázdny, `continueWithoutAuthentication` rovno zavolá `initContinue` bez akejkoľvek kontroly (`ViewPagerActivity.kt:537-538, 555-560`). Cudzia appka tak môže otvoriť fotku zo zamknutého A aj s listovaním v priečinku. Že to Android prepustí (exported + extras), vyplýva z manifestu a kódu. Na telefóne to vyskúšané nie je: **neoverené**.

## 3. Opačný problém: A/B je skryté a používateľ sa k nemu nedostane

- **S1 Zámok „sirota“ bez spôsobu odstránenia.** Zámok sa dá zrušiť LEN cez `cab_unlock` na dlaždici presne zamknutého priečinka (`DirectoryAdapter.kt:184-185, 527-541`). V Nastaveniach zoznam zamknutých priečinkov nie je: `Visibility.lockedFolders` používa len Visibility a `removeFolderProtection` je len v `DirectoryAdapter.kt:536`. Ak A prestane byť v mriežke, napríklad preto, že všetky fotky z A presunieš do A/B, A sa v mriežke neukáže:
  - pri vypnutom zoskupení vôbec;
  - pri zapnutom zoskupení len vtedy, keď má A aspoň dva podpriečinky s médiami (`Context.kt:343-361 fillWithSharedDirectParents`, `childCounts > 1`).
  Kľúč `protected_folder_type_A` vtedy ostane natrvalo. A/B je v mriežke bez zámku (U1), ale navždy chýba v Posledných, Hľadaní, Ľuďoch, Miestach, Dokumentoch, Spomienkach, Podobných a na PC. Nespracuje sa a neodošle druhému telefónu a appka nemá kde zámok zrušiť. Obnovu z Nastavení cez import nastavení som neoveril.
- **S2 Po zadaní PIN-u pre A sa nič neodomkne trvalo.** PIN sa nepamätá, každé otvorenie sa pýta znova (commons `handleLockedFolderOpening`). Fotky z A/B (aj z A) teda nikdy neuvidíš v Posledných, Hľadaní, Ľuďoch, na Mape, v Dokumentoch, Spomienkach ani v Podobných, kým zámok neodstrániš úplne. Projektové pravidlo to tak chce, ale zároveň to znamená, že A/B je v týchto povrchoch prísnejšie skryté než v mriežke, kde je voľne prístupné. To je jadro nejednotnosti.
- **S3 Ponuky, ktoré na fotke z A/B ticho nefungujú,** hoci je fotka otvorená bez PIN-u z mriežky:
  - „Podobné fotky“ hlási „nič“ (`SimilarPhotos.kt:24`);
  - „Poslať do prepojeného telefónu“ fotku z A/B vynechá (`BundleBuilder.kt:51-56`, toast `family_send_nothing`, `FamilySendUi.kt:45`);
  - OCR, QR a poloha fotky sa neindexujú.
- **S4 Fotoaparát pre PC a nahrávanie z PC:** ak záber alebo nahraný súbor skončí v zamknutom podstrome, PC ho nedostane do zoznamu (`MediaServer.kt:668-679`). Čo ukáže stránka PC: **neoverené**.
- **S5 Súkromný zoznam z prehliadača:** keď sa cesta z A/B dostane do uzavretého zoznamu, prehliadač si vypýta PIN pre **A**, nie pre A/B (`ViewPagerActivity.kt:567, 576`). To je správne podľa pravidla predka, ale pre používateľa, ktorý A/B v mriežke otvára bez PIN-u, je to nečakané.

## 4. Čo dnes uvidí používateľ, ktorý zamyká priečinok s podpriečinkami

1. Podrží A v mriežke a zvolí ⋮ „Uzamknúť priečinok“ (`res/menu/cab_directories.xml:89-91`). Text `lock_folder` pochádza z commons `values-sk`: „Uzamknúť priečinok“.
2. Len **prvýkrát** sa ukáže `FolderLockingNoticeDialog` (`DirectoryAdapter.kt:503-511`, `wasFolderLockingNoticeShown`). Text `lock_folder_notice` appka prepisuje v `res/values-sk/strings_commons_sk.xml:105`: **„Táto ochrana funguje len v tejto appke a nenahrádza šifrovanie priečinkov v celom systéme.“** (pôvodný commons: „Táto ochrana funguje iba v tejto aplikácii, nemá za cieľ nahradiť šifrovanie fungujúce po celom systéme.“). Tlačidlá sú OK a Zrušiť (javap `FolderLockingNoticeDialog`).
3. Potom sa zobrazí `SecurityDialog` (vzor, PIN alebo odtlačok) a uloží sa zámok **len pre vybrané cesty** (`DirectoryAdapter.kt:513-524`, `config.addFolderProtection(it, …)`).
4. **O podpriečinkoch appka nepovie nič.** V `values-sk` ani v commons nie je text o tom, že zámok podpriečinky chráni alebo nechráni. Pre porovnanie: skrytie (`hide_folder_description`, `res/values-sk/strings.xml:45`) aj vylúčenie (`exclude_folder_description`, `:259`, `excluded_activity_placeholder`, `:260`) výslovne hovoria „aj s podpriečinkami“.
5. Hneď potom v mriežke: A má ikonu zámku namiesto náhľadu. A/B ostáva s náhľadom, počtom a otvorí sa bez PIN-u (U1, U2). V Posledných, Hľadaní, Ľuďoch a ďalších povrchoch A/B zmizne a pri ďalšom spracovaní sa vyčistia indexy OCR, QR, polohy, pHash a CLIP pre A/B (`IndexScope.keepAllowed`, `faces/IndexScope.kt:22-35`). Používateľ teda dostane protichodný signál: v mriežke vyzerá A/B nechránené, inde je chránené.

## 5. Neoverené

- Či import nastavení (Nastavenia → Importovať) prenáša kľúče `protected_folder_*`, a tým vytvára alebo ruší zámky sirôt (S1).
- Čo stránka Servera pre PC ukáže pri zábere alebo nahratí, ktoré skončí v zamknutom podstrome (`item: null`, S4).
- Či `family.db.content_keys` v ZIP-e automatickej zálohy môže obsahovať cesty z A/B zapísané pred zamknutím (28a).
- Praktická zneužiteľnosť U13 (cudzí intent so `skip_authentication`): kód to dovoľuje, na zariadení to vyskúšané nie je.
- Obrazovka výsledku Sféry v `SphereCaptureActivity` (EXTRA_SHOW_RESULT): či ukazuje náhľad výslednej gule, som nečítal podrobne.
- Správanie pri rozdielnej veľkosti písmen a pri aliasoch `/sdcard` som overil len v kóde: Visibility normalizuje (`VisibilityRules.kt:209-220`), `Config.isFolderProtected` porovnáva presný reťazec. Na zariadení to vyskúšané nie je.
- Nič som nespúšťal (Gradle ani testy). Všetko je z čítania kódu.
