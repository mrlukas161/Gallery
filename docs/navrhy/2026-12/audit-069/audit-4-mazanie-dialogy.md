# Audit 0.69 – časť 4: Mazanie, dialógy a dlhé podržanie (0.68.0, `ui069-e0` @ `2c765834b`)

**Čo som prešiel:** všetky volania mazania a Koša v `app/src/main` (`git grep` na `DeleteWithRememberDialog`,
`ConfirmDeleteFolderDialog`, `movePathsInRecycleBin`, `deleteFiles(`, `tryDeleteFileDirItem`, `emptyTheRecycleBin`,
`restoreRecycleBinPaths`, `handleDeletePasswordProtection`, `skipDeleteConfirmation`, `tempSkip*`), adaptéry
`MediaAdapter`, `DirectoryAdapter`, `PhotoPathsAdapter`, `PeopleAdapter`, `PersonFacesAdapter`, `FaceTagAdapter`,
`CompareGroupsAdapter`, `CompareStripAdapter`, `CompareGridAdapter`, `MemoriesAdapter`, aktivity `MediaActivity`,
`SearchActivity`, `ViewPagerActivity`, `MainActivity` (mazanie priečinkov, Kôš, PC výzva), `ComparatorActivity`,
`CompareListActivity`, `PeopleActivity`, `PersonActivity`, `FaceTaggingActivity`, `SphereCaptureActivity`,
`EditActivity`, `PhotoVideoActivity`, `SettingsActivity` (Kôš, heslo, preskočenie potvrdenia, cache), `MyWidgetProvider`,
web servera (`sync/MediaServer.kt`, `ServerSync.kt`, `PcDeleter.kt`, `PcMarkedPrompt.kt`), statický test
`DialogPatternTest` a `ScreenshotsTest`. Texty: slovenské prekrytia appky `app/src/main/res/values-sk/strings_commons_sk.xml`
(línia „Texty" v 0.68), texty appky `values/strings*.xml` a slovenský preklad commons 6.1.6 z Gradle cache (tam, kde appka
kľúč neprekrýva). Správanie dlhého podržania v commons (`MyRecyclerViewAdapter.ViewHolder.viewLongClicked` →
`startActionMode` + `toggleItemSelection`) som overil v bajtkóde AAR (`javap`). Gradle som nespúšťal, kód som nemenil.

**Skratky ciest** (relatívne ku koreňu repozitára, `K/` = `app/src/main/kotlin/org/fossify/gallery/`):
`MAd` = K/adapters/MediaAdapter.kt · `DA` = K/adapters/DirectoryAdapter.kt · `PPA` = K/adapters/PhotoPathsAdapter.kt ·
`MA` = K/activities/MainActivity.kt · `MedA` = K/activities/MediaActivity.kt · `VPA` = K/activities/ViewPagerActivity.kt ·
`SrA` = K/activities/SearchActivity.kt · `SA` = K/activities/SettingsActivity.kt · `ACT` = K/extensions/Activity.kt ·
`CT` = K/compare/CompareTrash.kt · `CBK` = K/compare/CompareBulkKeep.kt · `PMP` = K/sync/PcMarkedPrompt.kt ·
`CSK` = app/src/main/res/values-sk/strings_commons_sk.xml · `DWR` = K/dialogs/DeleteWithRememberDialog.kt ·
`CDF` = K/dialogs/ConfirmDeleteFolderDialog.kt.

**Spoločné fakty, na ktoré sa tabuľka odvoláva:**
- **F1 – texty potvrdenia (sk):** `move_to_recycle_bin_confirmation` = „Naozaj chceš presunúť %s do Koša?" (CSK:22),
  `deletion_confirmation` = „Naozaj chceš vymazať %s?" (CSK:21; **slovo „natrvalo" v ňom nie je**),
  `skip_the_recycle_bin` = „Vynechať Kôš a vymazať natrvalo" (CSK:24), `do_not_ask_again` = „Nepýtať sa už v tomto
  spustení" (commons sk, appka neprekrýva), `delete_warning` = „UPOZORNENIE: Chystáš sa vymazať %d priečinok/priečinky/
  priečinkov" (CSK:13-18), `empty_recycle_bin_confirmation` = „Naozaj chceš vysypať Kôš? Súbory sa stratia natrvalo."
  (CSK:28), `delete_items` = „%d položku/položky/položiek" (commons sk), tlačidlá `yes`/`no` = „Áno"/„Nie" (commons sk).
  Plán d2 („texty z commons vykajú") je pre tieto kľúče **už hotový** v 0.68 (CSK:6-39).
- **F2 – „nepýtať sa znova":** zaškrtnutie v `DeleteWithRememberDialog` (DWR:20-36, layout
  `res/layout/dialog_delete_with_remember.xml:20-31`) nastaví `config.tempSkipDeleteConfirmation` (MAd:589, VPA:1328)
  a pri zaškrtnutom „Vynechať Kôš" aj `config.tempSkipRecycleBin` (MAd:591-593, VPA:1330-1332) – **len keď je zaškrtnuté
  aj „Nepýtať sa"** (`if (remember)`); samotné „Vynechať Kôš" platí len pre toto jedno mazanie (MAd:595, VPA:1334).
  Zaškrtnutie „Nepýtať sa" v Koši nastaví `tempSkipRecycleBin = false` (začiarknutie je skryté, MAd:586, VPA:1325).
  Ide o prefs (Config.kt:418-424), teda platí **naprieč obrazovkami**: `tempSkipDeleteConfirmation` číta MediaAdapter
  (MediaActivity, Hľadanie) a prehliadač (MAd:554, VPA:1303); **Priečinky ho nečítajú** (DA:657 číta len
  `skipDeleteConfirmation`), PhotoPathsAdapter nečíta ani jedno `tempSkip*` (PPA:347-374). `tempSkipRecycleBin` mení
  v Priečinkoch text dialógu (DA:681), text toastu (MA:1756) a rozhodnutie Kôš/natrvalo (MA:1786)
  až do resetu: `MA` onCreate (MA:285-286), `onStop` + 5 min (MA:1309-1319, MedA:312-320, `SHOW_TEMP_HIDDEN_DURATION`
  = 300000 v K/helpers/Constants.kt:136), `onDestroy` (MA:1323-1327; MedA:325-329 len pri `showAll`).
- **F3 – poradie krokov dnes (MediaAdapter, prehliadač):** najprv výzva MANAGE_MEDIA (`handleMediaManagementPrompt`,
  MAd:549, VPA:1298, definícia ACT:190), **potom** heslo (MAd:550-551, VPA:1299-1300). Po zadaní hesla sa **dialóg
  potvrdenia nezobrazí** a maže sa hneď (MAd:552, VPA:1301). PhotoPathsAdapter: heslo → potvrdenie (PPA:347-355), bez
  výzvy MANAGE_MEDIA. DirectoryAdapter: heslo → maže bez potvrdenia (DA:653-655), bez výzvy MANAGE_MEDIA.
- **F4 – heslo na mazanie** chráni len `cab_delete`/`menu_delete` v MediaAdapter, prehliadači, PhotoPathsAdapter,
  DirectoryAdapter (+ presun súborov MAd:467-470, DA:581-587, PPA:175-177, VPA:899-903). **Nechráni**: vysypanie Koša
  (MedA:689-703, DA:406-436, SA:826-835), porovnávač a „Ponechať najlepšiu" (CT, CBK – žiadne volanie hesla), výzvu
  z PC (PMP), web servera.

## A. Cesty mazania – hlavná tabuľka

Stĺpce: **Miesto** · **Spúšťač** · **Dialóg (trieda, kľúč → text)** · **Do Koša?** · **Heslo na mazanie zapnuté** ·
**Kôš vypnutý** · **Obľúbené / Kôš (virtuálne)** · **„Nepýtať sa znova" / „Preskočiť Kôš" / Nastavenie „Stále preskočiť"** ·
**Po E2a podľa OD-12**.

| # | Miesto (súbor:riadok) | Spúšťač | Dialóg | Do Koša? | Heslo zapnuté | Kôš vypnutý | Obľúbené / Kôš | Nepýtať / preskočiť | Po E2a (OD-12) |
|---|---|---|---|---|---|---|---|---|---|
| 1 | MAd:249 → `checkDeleteConfirmation` MAd:548-560 → `askConfirmDelete` MAd:562-597 → `deleteFiles` MAd:599-635 → `MedA.tryDeleteFiles` MedA:1149-1184 | MediaActivity (priečinok, Zobraziť všetko) – výber podržaním → CAB `cab_media` „Zmazať" | `DeleteWithRememberDialog` (DWR:10-37): `move_to_recycle_bin_confirmation` s „„meno“ (veľkosť)" alebo „N položiek (veľkosť)" (MAd:568-597), 2 začiarknutia `do_not_ask_again`, `skip_the_recycle_bin`; tlačidlá Áno/Nie | áno, ak `useRecycleBin && !skipRecycleBin` (MedA:1155-1172): toast `moving_items_into_bin`, `movePathsInRecycleBin` (ACT:380), potom originály `deleteFiles` (MedA:1190-1213) | MANAGE_MEDIA → heslo → **maže bez potvrdenia** (MAd:549-553); Kôš sa obíde, ak je nastavený `tempSkipRecycleBin` | text `deletion_confirmation` „Naozaj chceš vymazať …?" (MAd:583-584), **bez slova „natrvalo"**; začiarknutie „Vynechať Kôš" skryté (MAd:586); maže natrvalo (MedA:1175-1182) | pozri r. 2 a 3 | `tempSkipDeleteConfirmation` alebo nastavenie `skipDeleteConfirmation` → maže bez dialógu (MAd:554-555); „Vynechať Kôš" → natrvalo (MAd:595) | `ConfirmationDialog` + DeletePolicy: do Koša s počtom a veľkosťou; bez začiarknutí; po hesle tiež potvrdenie; pri vypnutom Koši text so slovom „natrvalo" |
| 2 | ten istý kód (MAd:549-635), `MedA` s `mPath == FAVORITES` (MedA:569, 808, 830) | MediaActivity „Obľúbené" – CAB „Zmazať" | ako r. 1 (`DeleteWithRememberDialog`, ponúka aj „Vynechať Kôš", MAd:586) | áno – cesty sú skutočné súbory, idú do Koša ako r. 1 (MedA:1155-1172) | ako r. 1 | ako r. 1 | maže **súbory**, nie len označenie Obľúbené | ako r. 1 | ako r. 1 (DeletePolicy: `isFavoritesVirtual` pri fotkách = bežné mazanie do Koša) |
| 3 | MAd:249 → MAd:548-597 → `MedA.tryDeleteFiles` vetva „v Koši" MedA:1175-1182 → `deleteDBPath` MedA:1199-1206 | MediaActivity „Kôš" – CAB „Zmazať" | `DeleteWithRememberDialog`: `deletion_confirmation` (MAd:582-584), „Vynechať Kôš" skryté (MAd:586), **„Nepýtať sa už v tomto spustení" viditeľné** | nie – natrvalo (správne, je v Koši) | heslo → natrvalo **bez potvrdenia** (MAd:550-553) | Kôš sa dá otvoriť aj pri vypnutom Koši, kým v ňom sú položky: priečinok Kôš sa v Priečinkoch ukazuje podľa `showRecycleBinAtFolders` (predvolene true, K/helpers/Config.kt:502-503) a počtu položiek (MA:2135-2149), nie podľa `useRecycleBin`; vypnutie Koša ho nevysype (r. 26). Mazanie tu = natrvalo, rovnaké správanie | Kôš | `skipDeleteConfirmation`/`tempSkip…` → **natrvalo bez dialógu** (MAd:554-555) | `ConfirmationDialog` so slovom „natrvalo" (jediné miesto natrvalo pri zapnutom Koši); po hesle tiež potvrdenie |
| 4 | MAd:236 → `restoreFiles` MAd:407-423 → `restoreRecycleBinPaths` ACT:447 | MediaActivity „Kôš" – CAB „Obnoviť" | pri >1 položke `ConfirmationDialog` `restore_confirmation` „Naozaj chceš obnoviť %d súbory?" (ACT:579-588; values-sk/strings.xml:245); pri 1 bez dialógu | – (obnova) | heslo sa nepýta | – | Kôš | – | bez zmeny (nie je mazanie) |
| 5 | MedA:407 → `emptyRecycleBin` MedA:689-695 → `emptyTheRecycleBin` ACT:525-541 | MediaActivity „Kôš" – ⋮ „Vysypať Kôš" (`empty_recycle_bin` „Vysypať Kôš", CSK:26) | `ConfirmationDialog` `empty_recycle_bin_confirmation` (ACT:567-576) | natrvalo (vysypanie) | **heslo sa nepýta** (F4) | ⋮ položka len v Koši (MedA:368) | Kôš | – | ostáva (je to „natrvalo v Koši" s potvrdením, slovo „natrvalo" v texte je) |
| 6 | MedA:408 → `emptyAndDisableRecycleBin` MedA:697-703 → ACT:558-565 | MediaActivity „Kôš" – ⋮ „Vysypať a vypnúť Kôš" (CSK:27) | ako r. 5 | natrvalo + `useRecycleBin = false` (ACT:561) | heslo sa nepýta | – | Kôš | – | ostáva; po vypnutí platí riadok „Kôš vypnutý" všade inde |
| 7 | MedA:409 → `restoreAllFiles` MedA:705-715 | MediaActivity „Kôš" – ⋮ „Obnoviť všetky súbory" | `ConfirmationDialog` `restore_confirmation` (ACT:579) | – | – | – | Kôš | – | bez zmeny |
| 8 | SrA:237 (`MediaAdapter`) → MAd:548-635 → `SrA.tryDeleteFiles` SrA:375-397 → SrA:399-418 | Hľadanie (SearchActivity) – CAB „Zmazať" | ako r. 1 (`DeleteWithRememberDialog` z MediaAdapter; SearchActivity vlastný dialóg nemá) | áno, ak `useRecycleBin && !skipRecycleBin` a prvá cesta nie je v Koši (SrA:381) | ako r. 1 (bez potvrdenia) | ako r. 1 (`deletion_confirmation`, bez „natrvalo") | výsledky v Koši: rozhoduje len prvá cesta (SrA:381) – neoverené, či hľadanie vracia položky Koša | ako r. 1 | rieši sa zmenou v MediaAdapter (r. 1); e2a-1 bod 4 nemusí meniť SrA okrem `skipRecycleBin` parametra |
| 9 | VPA:419 (⋮ `menu_delete`) a VPA:1096-1100 (spodné tlačidlo) → `checkDeleteConfirmation` VPA:1293-1309 → `askConfirmDelete` VPA:1311-1336 → `deleteConfirmed` VPA:1338-1381 | Prehliadač fotky – ⋮ „Zmazať" alebo spodná ikona Zmazať | `DeleteWithRememberDialog`: `move_to_recycle_bin_confirmation` „„meno“ (veľkosť)" (VPA:1313-1327) | áno: `movePathsInRecycleBin` + `tryDeleteFileDirItem` originálu (VPA:1364-1374) | MANAGE_MEDIA → heslo → **bez potvrdenia** (VPA:1298-1302) | `deletion_confirmation` bez „natrvalo" (VPA:1318-1322); `handleDeletion` natrvalo (VPA:1383-1409) | Obľúbené: ako bežná fotka | `tempSkipDeleteConfirmation`/`skipDeleteConfirmation` → bez dialógu (VPA:1303-1304); „Vynechať Kôš" → natrvalo (VPA:1334) | ako r. 1 |
| 10 | VPA:1316-1322, `deleteConfirmed` vetva `else` VPA:1376-1378 → `handleDeletion` VPA:1383-1409 | Prehliadač otvorený z Koša – „Zmazať" | `DeleteWithRememberDialog`: `deletion_confirmation`, „Vynechať Kôš" skryté (VPA:1325), „nepýtať sa" viditeľné | nie – natrvalo | heslo → natrvalo bez potvrdenia | – | Kôš | `skip…` → natrvalo bez dialógu | ako r. 3 |
| 11 | VPA:445 → `restoreFile` VPA:1274-1278 | Prehliadač z Koša – ⋮ „Obnoviť tento súbor" | žiadny | – | – | – | Kôš | – | bez zmeny |
| 12 | DA:221 → `askConfirmDelete` DA:651-694 → `deleteFolders` DA:696-739 → `MA.deleteFolders` MA:1733-1800 → `deleteFilteredFileDirItems` MA:1802-1829 | Priečinky – podržanie priečinka → CAB `cab_directories` „Zmazať" | `ConfirmDeleteFolderDialog` (CDF:9-31): otázka `move_to_recycle_bin_confirmation` s „„priečinok“" alebo „N položiek" (DA:675-688) + varovanie `delete_warning` „UPOZORNENIE: Chystáš sa vymazať 1 priečinok" (DA:688); Áno/Nie | áno, ak `useRecycleBin && !tempSkipRecycleBin` (MA:1786-1795); presúva len **mediálne súbory priamo v priečinku** podľa filtra médií a skrytých (MA:1771-1784); priečinok sa zmaže len pri `deleteEmptyFolders` a prázdnom (MA:1817-1824) | **heslo → maže bez potvrdenia** (DA:653-655) | `deletion_confirmation` + `delete_warning` (DA:681-684), bez „natrvalo"; maže natrvalo (MA:1796-1798) | pozri r. 13-15 | nastavenie `skipDeleteConfirmation` → bez dialógu (DA:657); **`tempSkipRecycleBin` z dialógu fotiek (F2) prepne aj mazanie priečinka na natrvalo** (MA:1756, 1786, DA:681) | `ConfirmationDialog` s presným textom „Fotky a videá z „X" (N) pôjdu do Koša." + veta o prázdnom priečinku len pri `deleteEmptyFolders`; po hesle tiež potvrdenie; pri vypnutom Koši „…sa zmažú natrvalo". Pozor: rozhodnutie Kôš/natrvalo je v `MA.deleteFolders` (MA:1756, 1786) – súbor, na ktorý E2a nesmie siahať |
| 13 | DA:660-671 (`isRecycleBin`) → `ConfirmationDialog` → `deleteFolders` DA:715-717 → `tryEmptyRecycleBin(false)` DA:406-424 | Priečinky – podržanie virtuálneho priečinka „Kôš" → „Zmazať" (len 1 vybraný) | `ConfirmationDialog` `empty_recycle_bin_confirmation` „Naozaj chceš vysypať Kôš? Súbory sa stratia natrvalo." (DA:661-670) | natrvalo (vysypanie) | **heslo → vysype bez potvrdenia** (DA:653-655 → DA:717) | priečinok Kôš ostáva viditeľný, kým má položky (MA:2135-2149, podmienka `showRecycleBinAtFolders`, nie `useRecycleBin`); vysypanie funguje rovnako; automatické čistenie (r. 29) vtedy nebeží (MA:2642) | Kôš | `skipDeleteConfirmation` → vysype bez potvrdenia (DA:657) | ConfirmationDialog „natrvalo" (len v Koši – OK); po hesle tiež potvrdenie |
| 14 | DA:680-689 (`areFavorites`) → `deleteFolders` DA:715-722 (`mediaDB.clearFavorites()`, `favoritesDB.clearFavorites()`) | Priečinky – podržanie virtuálneho priečinka „Obľúbené" → „Zmazať" | `ConfirmDeleteFolderDialog`: `deletion_confirmation` „Naozaj chceš vymazať „favorites“?" (názov z cesty `FAVORITES` = "favorites", DA:673-674; konštanta v commons `ConstantsKt.FAVORITES`) + „UPOZORNENIE: Chystáš sa vymazať 1 priečinok" | **nemaže súbory** – zruší všetky označenia Obľúbené (DA:720-721) | heslo → zruší bez potvrdenia | rovnaké | Obľúbené | `skipDeleteConfirmation` → bez dialógu | **text klame** (sľubuje vymazanie priečinka). Funkcia „zrušiť všetky Obľúbené" nemá v pláne miesto ani text – DeletePolicy ju musí vrátiť ako zvláštny prípad (nie TO_BIN/PERMANENT) |
| 15 | DA:675-690 pri viacerých vybraných vrátane Koša/Obľúbených → DA:715-730 | Priečinky – výber viacerých (napr. Kôš + bežný priečinok) → „Zmazať" | `ConfirmDeleteFolderDialog`: „Naozaj chceš presunúť N položiek do Koša?" (vetva `areFavorites` platí len pri 1 vybranom, DA:681) | bežné priečinky do Koša; **Kôš sa vysype natrvalo** (DA:716-717, `tryEmptyRecycleBin(false)` bez ďalšieho dialógu); Obľúbené sa vyčistia | ako r. 12 | ako r. 12 | zmes | ako r. 12 | DeletePolicy musí pokryť zmiešaný výber (Kôš/Obľúbené vo výbere) – text dnes nepovie, že sa vysype Kôš |
| 16 | DA:210 → `tryEmptyRecycleBin(true)` DA:406-414 → `emptyRecycleBin` DA:416-424 (`handleLockedFolderOpening`) | Priečinky – CAB na „Kôš" → „Vysypať Kôš" | `ConfirmationDialog` `empty_recycle_bin_confirmation` (ACT:567) | natrvalo | heslo sa nepýta (F4); zámok priečinka Kôš áno (DA:417) | – | Kôš | – | ostáva |
| 17 | DA:211 → `emptyAndDisableRecycleBin` DA:426-436 | Priečinky – CAB na „Kôš" → „Vysypať a vypnúť Kôš" | zámok priečinka → `ConfirmationDialog` `empty_recycle_bin_confirmation` | natrvalo + vypne Kôš | heslo sa nepýta | – | Kôš | – | ostáva |
| 18 | PPA:172 → `checkDeleteConfirmation` PPA:347-355 → `confirmDelete` PPA:357-374 → `deleteSelection` PPA:376-418 | **Posledné** (MA:1064), **Dokumenty** (K/activities/DocsActivity.kt:140), **Pohyblivé fotky** (K/activities/SpecialActivity.kt:202), **Osoba** – fotky (K/activities/PersonActivity.kt:263), **Hľadanie osôb** (K/activities/PeopleSearchActivity.kt:311), **PhotoGridActivity** (K/activities/PhotoGridActivity.kt:49) = **Spomienka** (K/activities/MemoriesActivity.kt:70), **klaster z Miest** (K/activities/MapActivity.kt:500), **Nájsť podobné fotky** (K/clip/SimilarPhotos.kt:50) – CAB `cab_photo_paths` „Zmazať" | `ConfirmationDialog` (commons, predvolené tlačidlá): `move_to_recycle_bin_confirmation` s „„meno“" alebo „N položiek", **bez veľkosti** (PPA:359-373) | áno: `movePathsInRecycleBin` → `deleteFiles` originálov (PPA:377-403) | heslo → **potom potvrdenie** (PPA:348-351) – vzor D4 | `deletion_confirmation` bez „natrvalo" (PPA:367-371); `tryDeleteFileDirItem` natrvalo (PPA:404-416) | Obľúbené: fotky do Koša; položky Koša: neoverené (výber ich rozlišuje len pre premenovanie, PPA:139) | žiadne | vzor ostáva; text podľa DeletePolicy (pri vypnutom Koši „natrvalo"); doplniť veľkosť (e2a-1 bod 2) a výzvu MANAGE_MEDIA, ak sa poradie zjednocuje |
| 19 | K/activities/ComparatorActivity.kt:185 (`compareDelete`), :604 (Enter) → `trashMarked` :492-496 → `CT.confirm` CT:36-49 → `run`/`moveOrDelete`/`deleteOriginals` CT:57-103 | Porovnávač – tlačidlo „Zmazať označené" / Enter | `ConfirmationDialog`: `pa_confirm_bin` „Presunúť do Koša %1$s (%2$s)? Miesto sa uvoľní až po vysypaní Koša." (strings_porovnavac_a.xml:93), tlačidlo `pa_confirm_bin_button` „Do Koša"; Zrušiť | áno (CT:76-85) + lišta „Späť" (ComparatorActivity.kt:186, 537-542) | **heslo sa nepýta** (F4) | `pa_confirm_permanent` „Natrvalo vymazať %1$s (%2$s)? Kôš je vypnutý – fotky sa už nebudú dať vrátiť." (strings_porovnavac_a.xml:94), tlačidlo „Vymazať natrvalo" | – | žiadne | už spĺňa OD-12 (Kôš + 1 potvrdenie, „natrvalo"); chýba len heslo na mazanie |
| 20 | ComparatorActivity.kt:184 → `keepBest` :499-504 → `CT.confirm` | Porovnávač – „Ponechať ★, ostatné do Koša" | ako r. 19 | ako r. 19 | heslo sa nepýta | ako r. 19 | – | – | ako r. 19 |
| 21 | K/adapters/CompareGroupsAdapter.kt:88 a K/activities/CompareListActivity.kt:196 → CompareListActivity.kt:399-407 → `CBK.keepBest/cleanExact` CBK:73-78 → `confirm` CBK:198-242 → `CT.trashConfirmed` CT:53-55 | Podobné a duplikáty (zoznam skupín) – CAB „Ponechať najlepšiu" / ⋮ „Upratať presné kópie" | priebeh (`getAlertDialogBuilder`, CBK:250-299) → `ConfirmationDialog` s titulkom `pw_keep_best_title`/`pw_clean_exact_title`: `pw_summary_bin` „%1$s %2$s (%3$s, miesto sa uvoľní po vysypaní Koša)." s `pw_to_bin` „Do Koša pôjdu %d fotky" (strings_porovnavac_w2.xml:26, 45) | áno + lišta „Späť" (CompareListActivity.kt:112, 429-432) | heslo sa nepýta | `pw_summary_permanent` + `pw_to_delete` „Natrvalo sa vymažú %d fotky" (strings_porovnavac_w2.xml:32, 46) | – | – | už spĺňa OD-12; chýba heslo |
| 22 | MA:1178 (`onResume`) → `checkPcMarkedDeletions` MA:1379-1389 (nie pri výbere pre inú appku, MA:1381) → `PMP.check` PMP:62-77 → `show` PMP:79-107 → `confirm` PMP:129-148 → `delete` PMP:150-175 → `deleteOriginals` PMP:178-201 | Fotky označené na zmazanie v PC – dialóg pri otvorení hlavnej obrazovky | **2 dialógy za sebou**: (1) `getAlertDialogBuilder` + náhľady, `pcc_marked_message` + `pcc_marked_to_bin`/`pcc_marked_permanent` („Kôš je vypnutý – súbory sa zmažú NATRVALO…"), tlačidlá „Presunúť do Koša"/„Zmazať natrvalo", „Neskôr", „Zrušiť označenia" (strings_porovnavac_c.xml:10-14; `pc_marked_later`/`pc_marked_clear` values/strings.xml:177-178); (2) `ConfirmationDialog` `move_to_recycle_bin_confirmation`/`deletion_confirmation` (PMP:131-139) | áno (PMP:158-172) | heslo sa nepýta | 1. dialóg „NATRVALO", 2. dialóg bez „natrvalo" | – | – | OD-12 „jedno potvrdenie": dnes dve; text 2. dialógu bez „natrvalo". V pláne bez zmeny (r. 86 tab. 1.4 rieši len, že musí vyskočiť na každej karte) |
| 23 | K/sync/MediaServer.kt:200 `/api/delete` → K/sync/ServerSync.kt:155-192 → K/sync/PcDeleter.kt:33 | **Web servera pre PC** – mazanie z PC porovnávača | v mobile žiadny; potvrdenie len na PC (`dryRun`, ServerSync.kt:162-167) | áno podľa `useRecycleBin` (PcDeleter.kt:34, 48-72), dávka s „Vrátiť" na webe (ServerSync.kt:177-183) | heslo na mazanie sa nepýta; požiadavku chráni len PIN servera (`routes` mimo `openRoutes`, K/sync/MediaServer.kt:372-381, `authorized` :443) | natrvalo | zamknutý Kôš sa na webe neukáže (PcDeleter.kt:179-184 – týka sa zoznamu Koša na webe, nie mazania) | – | **cez web mazať ide** (zadanie predpokladalo opak); plán ho nerieši. Len s „Prístupom ku všetkým súborom" (ServerSync.kt:168) |
| 24 | MediaServer.kt:208-209 `/api/bin`, `/api/restore` → ServerSync.kt:194-237 → `PcBin` PcDeleter.kt:164+ | Web – Kôš (zoznam, obnova) | – | – | – | – | Kôš | – | mimo rozsahu |
| 25 | SA:826-835 → `showRecycleBinEmptyingDialog` ACT:567 → `emptyTheRecycleBin` ACT:525 | Nastavenia – riadok „Vysypať Kôš" | `ConfirmationDialog` `empty_recycle_bin_confirmation` | natrvalo | heslo sa nepýta | riadok skrytý (SA:802) | Kôš | – | ostáva (Nastavenia sa v E2a nemenia okrem bodu 5) |
| 26 | SA:770-778 `setupUseRecycleBin` | Nastavenia – „Namiesto vymazania presúvať položky do Koša" (CSK:32) | žiadny | – (vypnutie nevysype Kôš) | – | po vypnutí všetko vyššie maže natrvalo | – | – | OD-12: voľba ostáva |
| 27 | SA:716-722 `setupSkipDeleteConfirmation`; export/import SA:2146, SA:2292 | Nastavenia – „Stále preskočiť potvrdenie vymazania súborov" (`skip_delete_confirmation`, commons sk; riadok res/layout/activity_settings.xml:879-889) | – | – | – | – | – | zapne bez dialógu r. 1, 2, 3, 8, 9, 10 (MAd:554, VPA:1303) a r. 12, 13, 14, 15 (DA:657 – celé mazanie priečinkov vrátane Obľúbených a zmiešaného výberu); r. 18 (PPA), 19-22 neovplyvní | riadok skryť, kľúč v exporte/importe ostáva (e2a-1 bod 5) |
| 28 | SA:524-544 `setupFileDeletionPasswordProtection` | Nastavenia – „Uzamknúť heslom mazanie a presúvanie súborov" (`password_protect_file_deletion`, commons sk; activity_settings.xml:823-833) | `SecurityDialog` (commons) | – | – | – | – | – | ostáva; po hesle vždy potvrdenie (D4) |
| 29 | MA:288 → `checkRecycleBinItems` MA:2641-2660 | Automaticky pri štarte hlavnej obrazovky (1× denne) | žiadny | natrvalo maže položky Koša staršie ako mesiac (MA:2647-2653) | – | nebeží | Kôš | – | mimo pravidla, upstream; plán nespomína – nesmie sa stratiť pri presune `onCreate` do kariet (E1a) |
| 30 | K/activities/PeopleActivity.kt:244 (`PeopleAdapter` CAB `cab_delete` K/adapters/PeopleAdapter.kt:75, res/menu/cab_people.xml:7) → `deletePersons` PeopleActivity.kt:471-509 | Ľudia – CAB „Odstrániť osobu" | `ConfirmationDialog` (OK/Zrušiť): `delete_person_confirm` „Odstrániť túto osobu? Tváre sa vrátia medzi návrhy." (values/strings.xml:33) / `c2_delete_persons_confirm` (strings_c2.xml:11) | **nie sú to fotky** – maže osobu v people.db (`deletePersonsCompletely`), tváre ostanú ako návrhy | heslo sa nepýta | – | – | – | mimo OD-12 (nie sú to súbory) |
| 31 | PeopleActivity.kt:626-630 → `deleteGroup` :654-668 | Ľudia – skupina → „Odstrániť skupinu" | `ConfirmationDialog` `c2_group_delete_confirm` „Odstrániť skupinu „%1$s“? Osoby v nej ostanú zachované." (strings_c2.xml:24) | nie sú fotky | – | – | – | – | mimo OD-12 |
| 32 | K/activities/PersonActivity.kt:290 → `confirmRejectFaces` :451-462; extra akcia fotiek :268-270 → `confirmNotThisPersonPhotos` :479-489 | Osoba – CAB tvárí „Toto nie je táto osoba"; CAB fotiek (extra akcia) | `ConfirmationDialog`: `c2_reject_faces_confirm` „Odstrániť %1$d tvár od osoby „%2$s“? (už sa nebude navrhovať)" (strings_c2.xml:35) / `not_this_person_confirm` (values/strings.xml:144) | nie sú fotky (priradenie tváre) | – | – | – | – | mimo OD-12; E7 |
| 33 | K/activities/FaceTaggingActivity.kt:194-198 → `ignoreSelected` :492-501 | Označiť tváre – spodné tlačidlo „Ignorovať" (`ignore_faces`, values/strings.xml:79) | **žiadny** (vratné cez ⋮ „Zobraziť ignorované" → „Vrátiť", :163-166, :503-511) | nie sú fotky | – | – | – | – | mimo OD-12 |
| 34 | FaceTaggingActivity.kt:189 → `rejectSelected` :420-440 | Označiť tváre (Návrhy) – „Toto nie je" | `ConfirmationDialog` `c2_reject_suggestions_confirm` (strings_c2.xml:27) | nie sú fotky | – | – | – | – | mimo OD-12 |
| 35 | K/sphere/SphereCaptureActivity.kt:370-390 (`onClosePressed`) | Sféra – X počas snímania | `showSferaDialog` (getAlertDialogBuilder, :334-350): `sfera_c_discard_title` „Zahodiť rozrobenú guľu?" + „Nasnímané zábery (%1$d) sa zmažú." (strings_sfera_capture.xml:49-50); Zahodiť / Pokračovať / Zložiť, čo mám | nie – súkromné zábery appky, nie fotky galérie | – | – | – | – | mimo OD-12 (nie sú to fotky v galérii) |
| 36 | SphereCaptureActivity.kt:411-425 (`onUndo`) | Sféra – „Späť" (posledný záber) | žiadny | maže 1 záber relácie | – | – | – | – | mimo OD-12 |
| 37 | SphereCaptureActivity.kt:495-511 | Sféra – obnova rozrobenej relácie → „Zahodiť" (`sfera_c_resume_discard`) | dialóg obnovy (showSferaDialog) | maže reláciu | – | – | – | – | mimo OD-12 |
| 38 | SphereCaptureActivity.kt:291-294 (⋮ PopupMenu) → `showSourcesDialog` :1352-1371 → `confirmDeleteSources` :1374-1389 | Sféra – ⋮ „Zdrojové zábery" → „Vymazať všetko" | 2 dialógy: prehľad, potom `sfera_c_sources_confirm` „Naozaj vymazať všetky zdrojové zábery (%1$s)? Už zložené guľové fotky ostanú." (strings_sfera_capture.xml:96) | natrvalo (zdrojové zábery, nie fotky) | – | – | – | – | mimo OD-12 |
| 39 | K/activities/EditActivity.kt:175 → `startSaveFlow(true)` :378-386 → `saveBitmap` :869-885 (`ensureWritablePath(confirmOverwrite = false)`) | Editor – ⋮ „Prepísať originál" (values-sk/strings.xml:266) | **žiadny** | originál sa prepíše, kópia do Koša nejde | heslo sa nepýta | – | – | – | nie je to mazanie; plán ho nerieši (nevratná zmena bez potvrdenia – len na vedomie) |
| 40 | K/activities/PhotoVideoActivity.kt:366-382 | Prehliadač pre cudzie súbory (VIEW) | – | spodné Zmazať je natvrdo skryté (`beGone`) | – | – | – | – | bez zmeny |
| 41 | K/helpers/MyWidgetProvider.kt:91-95 | Widget – odstránenie widgetu z plochy | – | maže len záznam widgetu v DB, nie fotky | – | – | – | – | bez zmeny |
| 42 | SA:1977-1984 | Nastavenia – „Vyčistiť cache" | **žiadny** (`cacheDir.deleteRecursively()`) | nie sú fotky | – | – | – | – | e2a-1 bod 5: ConfirmationDialog |
| 43 *(doplnené)* | MedA:181 (`EXTRA_ALLOW_MULTIPLE`), MedA:609-614 (`isAGetIntent`, `allowMultiplePicks`) → MAd:171 (podržanie povolené) → MAd:249 `cab_delete` (viditeľnosť sa pri `isAGetIntent` neskrýva, MAd:199-218) → tok r. 1 | MediaActivity otvorená inou appkou na **výber viacerých** fotiek (GET_CONTENT/PICK s EXTRA_ALLOW_MULTIPLE) – podržanie → CAB „Zmazať" | ako r. 1 (`DeleteWithRememberDialog`) | ako r. 1 | ako r. 1 (bez potvrdenia) | ako r. 1 | ako r. 1 | ako r. 1 | rovnaký tok ako r. 1; plán ani zadania tento režim nespomínajú. Či niektorá appka takýto výber naozaj otvorí na Priečinkoch → album: neoverené na zariadení |
| 44 *(doplnené)* | MedA:746-756 `deleteDirectoryIfEmpty` volané po zmazaní poslednej fotky (MedA:1209) a pri otvorení prázdneho priečinka (`isDirEmpty` MedA:823-827); VPA:1545-1556 volané po zmazaní poslednej fotky (VPA:1369, 1404, 1413) | Automaticky – vedľajší účinok mazania fotiek | **žiadny** | zmaže **prázdny priečinok** (`getProperFileCount(…, true) == 0`, nie Stiahnuté) len pri `config.deleteEmptyFolders`, natrvalo (`tryDeleteFileDirItem(…, true, true)`) | – (následok r. 1, 9) | rovnako | Obľúbené/Kôš vylúčené (MedA:825) | – | text „Prázdny priečinok sa potom zmaže" z e2a-1 bod 3 platí aj pre tieto miesta (album, prehliadač), nielen pre Priečinky (MA:1817-1824) |
| 45 *(doplnené)* | MA:287 a MA:1329 → `removeTempFolder` MA:1538-1556 | Automaticky pri štarte / zatvorení hlavnej obrazovky | žiadny (toast `deleting_folder`) | zmaže **prázdny** dočasný priečinok vytvorený cez „Vytvoriť nový priečinok" (`config.tempFolderPath`), len ak je prázdny | – | – | – | – | mimo OD-12 (nie sú to fotky); E1a pri presune `onCreate`/`onDestroy` nesmie stratiť |

Poznámky k tabuľke:
- **PickMediumDialog / PickDirectoryDialog** nemazú: MediaAdapter s `isAGetIntent = true` a bez viacnásobného výberu
  nepovolí podržanie (K/dialogs/PickMediumDialog.kt:75, MAd:171), DirectoryAdapter s `isPickIntent = true` tiež nie
  (K/dialogs/PickDirectoryDialog.kt:232, DA:162). Výber pre inú appku na hlavnej obrazovke rovnako (MA:2492-2498).
  **Výnimka (doplnené):** album pri výbere **viacerých** fotiek pre inú appku podržanie povolí a CAB má aj „Zmazať" (r. 43).
- *(doplnené)* Odkrytie priečinka (`removeNoMedia`, ACT:298-305) maže len súbor `.nomedia`, nie fotky – mimo OD-12.
- **Obnova z Koša** (r. 4, 7, 11) nie je mazanie, sú tu len kvôli úplnosti Koša.
- `ScreenshotsTest` priamo vytvára `DeleteWithRememberDialog` (app/src/test/kotlin/org/fossify/gallery/ui/ScreenshotsTest.kt:23, :154,
  snímka „20-potvrdenie-mazania"). Ak E2a triedu zmaže alebo `DeletePatternTest` zakáže jej volanie aj v testoch, treba
  upraviť aj tento test.

### A2. Priradenie k plánu (stav bodov E2 a nálezov oponentúry)

| Bod plánu / oponentúry | Stav v dnešnom kóde | Dôkaz |
|---|---|---|
| plan-etapy E2: MediaAdapter „r. 549–596" a ViewPager „r. 1278–1315" `DeleteWithRememberDialog` | **platí**, čísla sa posunuli: MAd:548-597, VPA:1293-1336 | tab. r. 1, 9 |
| E2: DirectoryAdapter „r. 650–694", vetva `skipDeleteConfirmation` „r. 657" | **platí**: DA:651-694, vetva DA:657 | r. 12 |
| E2: SearchActivity `tryDeleteFiles` „vždy cez Kôš" | **platí** – SrA:375-397; dialóg pochádza z MediaAdapter, SearchActivity vlastný nemá | r. 8 |
| E2: skryť `settings_skip_delete_confirmation_holder` (export/import „r. 2101, 2247") | **platí**, čísla: SA:716-722, export SA:2146, import SA:2292 | r. 27 |
| E2: „Vyčistiť cache" (r. 1924) dostane ConfirmationDialog | **platí**, dnes SA:1977-1984 bez potvrdenia | r. 42 |
| Oponentúra D4: heslo v DirectoryAdapter maže bez potvrdenia | **platí** (DA:653-655) – a **rovnako** v MediaAdapter (MAd:550-553) a prehliadači (VPA:1299-1302); D4 to pri nich nespomína | r. 1, 9, 12 |
| D4: „preskočiť Kôš" zaniká bez rozhodnutia | **rozhodnuté OD-12** – zaniká; treba do zoznamu zmien | r. 1, 9 |
| D4: `handleMediaManagementPrompt` musí ostať pred dialógom | **platí** (MAd:549, VPA:1298); e2a-1 bod 2 však uvádza poradie „heslo → MANAGE_MEDIA → potvrdenie", dnes je **MANAGE_MEDIA → heslo** (F3) | F3 |
| d2: texty potvrdenia z commons vykajú | **už hotové v 0.68** (CSK:6-39). Ostáva: `deletion_confirmation` nemá „natrvalo"; `delete_warning` hovorí „vymazať priečinok" aj keď ide do Koša | F1 |
| Plán 1.2 / E2: „vzor PhotoPathsAdapter r. 371" | platí, dnes PPA:347-374 | r. 18 |
| Tab. 1.4 r. 26 „CAB Zmazať … pri skipDeleteConfirmation bez potvrdenia" | platí + nový prípad: heslo, zmiešaný výber s Košom (r. 15), Obľúbené (r. 14) | r. 12-15 |
| e2a-1 bod 2 „`tempSkip*` sa už nenastavujú ani nečítajú" | čítania a resety sú aj v `MainActivity` (MA:285-286, 1309-1327, 1756, 1786), na ktorú E2a nesmie siahať (e2a-1, „NESIAHAJ") | F2, r. 12 |
| e2a-1 bod 3 „Virtuálne Obľúbené a Kôš (Vyprázdniť) pokry testom" | Obľúbené v Priečinkoch = **zrušenie označení**, nie mazanie súborov (DA:720-721); zmiešaný výber vysype Kôš (DA:716-717) | r. 14, 15 |

## B. Dialógy mimo pravidla

Hľadal som `AlertDialog.Builder(`, `MaterialAlertDialogBuilder(`, `DatePickerDialog(`, `TimePickerDialog(`, `Dialog(`,
`AppCompatDialog`, `BottomSheetDialog`, `DialogFragment`, `ProgressDialog`, `PopupMenu(` v `app/src/main` a pri každom
`getAlertDialogBuilder()` som overil, že do 30 riadkov nasleduje `setupDialogStuff` (žiadny `.show()`/`.create()` mimo neho).

### B1. Nálezy mimo vzoru

| Miesto | Čo | Ide cez getAlertDialogBuilder + setupDialogStuff? | Stráži ho DialogPatternTest? | Poznámka / plán |
|---|---|---|---|---|
| K/activities/PeopleSearchActivity.kt:154 | `DatePickerDialog(` (systémový, téma `getDatePickerDialogTheme()`) – výber dátumu od/do v Hľadaní osôb | nie | áno – výnimka `DEBT` = 1 (app/src/test/kotlin/org/fossify/gallery/conventions/DialogPatternTest.kt:40) | plán E4 (čip Dátum dialógom appky); e2a-1 bod 7 dovoľuje nechať, ak commons nemá náhradu |
| VPA:1930-1933 | `com.google.android.material.bottomsheet.BottomSheetDialog(this, R.style.CustomBottomSheetDialogTheme)` – Info panel fotky (poloha, osoby, `showInfoSheet`) | nie (vlastný spodný panel, pozadie podľa témy VPA:1924-1928) | **nie** – regex testu pozná len `AlertDialog.Builder` a `DatePickerDialog` | v pláne nie je; vzor je rovnaký ako `PlaybackSpeedFragment` |
| K/fragments/PlaybackSpeedFragment.kt:21 | `BottomSheetDialogFragment` – rýchlosť prehrávania (volá K/fragments/VideoFragment.kt:675, K/activities/VideoPlayerActivity.kt:692) | nie (upstream Fossify) | nie | jediný vlastný DialogFragment v appke |
| K/sphere/SphereCaptureActivity.kt:291 | `PopupMenu` (⋮ „Zdrojové zábery") | – (ponuka, nie dialóg) | nie | len na vedomie |
| K/adapters/ManageFoldersAdapter.kt:89, K/adapters/ManageHiddenFoldersAdapter.kt:93 | `PopupMenu` pri riadku priečinka (upstream) | – | nie | len na vedomie |

Výskyty `AlertDialog.Builder(`, `MaterialAlertDialogBuilder(`, `TimePickerDialog(`, `Dialog(`, `AppCompatDialog`,
`ProgressDialog`: **0** v `app/src/main/kotlin` (zvyšné zhody `AlertDialog.Builder` sú len komentáre a typ parametra
`AlertDialog.Builder.() -> Unit` v MA:529, SphereCaptureActivity.kt:338 a K/safety/DataSafetyUi.kt:195).

### B2. Stav DialogPatternTest

- Test: app/src/test/kotlin/org/fossify/gallery/conventions/DialogPatternTest.kt:7-43, regex `\b(?:AlertDialog\.Builder|DatePickerDialog)\(`
  (:33), prechádza `SourceTree.kotlinFiles` = `app/src/main/kotlin` (app/src/test/kotlin/org/fossify/gallery/conventions/SourceTree.kt:18, 29-31).
- Zoznam výnimiek `DEBT` (:36-41): `sphere/SphereCaptureActivity.kt` → 6, `activities/PeopleSearchActivity.kt` → 1.
- **Výnimka pre Sféru je zastaraná:** SphereCaptureActivity má 0 výskytov (všetky dialógy idú cez `showSferaDialog`
  → `getAlertDialogBuilder` + `setupDialogStuff`, SphereCaptureActivity.kt:334-350; prechod v commite `efe1404c2`).
  Riadok :38 sa dá zmazať (skrátenie zoznamu je povolené).
- Test **nestráži**: `MaterialAlertDialogBuilder(`, `TimePickerDialog(`, `BottomSheetDialog(`, `DialogFragment`,
  `getAlertDialogBuilder()` bez `setupDialogStuff` (dnes 0 prípadov, ale test by ich nezachytil).

### B3. Body plánu o dialógoch, ktoré už neplatia (D13)

| Bod | Plán / mapa | Dnes |
|---|---|---|
| U9 / tab. 1.4 r. 63: „Sféra 5× surový `AlertDialog.Builder`" | E2 to má prerobiť | **hotové v 0.68** – SphereCaptureActivity.kt:334-350 (`getAlertDialogBuilder`), DEBT nesedí |
| U9: Pairing `showFamily*Dialog` | E2 | dialógy prepojenia idú cez `getAlertDialogBuilder` + `setupDialogStuff`: K/family/PairingUi.kt:98, :120, :142; K/family/PairingActivity.kt:133 |
| U9: `safety/DataSafetyUi.kt` messageDialog | E2 | K/safety/DataSafetyUi.kt:204 (`setupDialogStuff`), K/safety/TestCopyNotice.kt:51 |
| U19: „Ručná adresa (ladenie)" len v `BuildConfig.DEBUG` | e2a-1 bod 7 | **hotové** – K/family/PairingSections.kt:260, :265; K/family/FamilyLocator.kt:11 |
| U9: „PeopleSearch systémový DatePickerDialog" | E4 | **platí** (PeopleSearchActivity.kt:154) |

### B4. Všetky `getAlertDialogBuilder()` (vzor dodržaný – `setupDialogStuff` nasleduje)

K/activities/FaceTaggingActivity.kt:524 · MA:543 (`showThemedMessageDialog`, MA:526-546) · K/activities/MapActivity.kt:294 ·
K/activities/PeopleActivity.kt:303, :543, :690 · K/activities/PersonActivity.kt:535, :623 · K/activities/SearchScreen.kt:220 ·
SA:1526, :1548, :1846 · VPA:1719 (text OCR) · CBK:268 · K/compare/CompareOptions.kt:45 · K/dialogs/*: AllFilesPermission:19,
ChangeFileThumbnailStyle:50, ChangeFolderThumbnailStyle:26, ChangeGrouping:27, ChangeSorting:65, ChangeViewType:47,
ConfirmDeleteFolder:17, CustomAspectRatio:21, DecideFaces:121, DeleteWithRemember:23, ExcludeFolder:35, ExportFavorites:41,
FamilyProposals:56 a :113, FilterMedia:25, GrantAllFiles:16, ManageBottomActions:33, ManageExtendedDetails:27,
OtherAspectRatio:60, PickDirectory:71, PickMedium:39, Resize:50, ResizeMultipleImages:37, ResizeWithPath:71, SaveAs:73,
Slideshow:74, StoragePermissionRequired:18 · K/family/PairingActivity.kt:133 · K/family/PairingUi.kt:98, :120, :142 ·
K/pccamera/PcCameraActivity.kt:197, :241 · K/safety/DataSafetyUi.kt:204 · K/safety/TestCopyNotice.kt:51 ·
K/sphere/SphereCaptureActivity.kt:348 · PMP:99. Okrem toho appka používa dialógy commons (`ConfirmationDialog`,
`RadioGroupDialog`, `SecurityDialog`, `RenameItemDialog`…); ich vnútro som nečítal (neoverené).

## C. Dlhé podržanie na zoznamoch a mriežkach

Commons: `bindView(any, allowSingleClick, allowLongClick, …)`; pri `allowLongClick = true` podržanie spustí výberový
režim (`viewLongClicked` → `startActionMode` + `toggleItemSelection`, overené v bajtkóde commons 6.1.6). `setupDragListener(true)`
pridáva ťahový výber.

| Obrazovka / zoznam | Miesto | Dlhé podržanie dnes | Ťuk dnes | Sedí s „podržanie = výber"? | Plán |
|---|---|---|---|---|---|
| Priečinky (hlavná obrazovka) | DA:144, :162 (`!isPickIntent`), MA:2492-2498 | výber, CAB `cab_directories` (+ ťahanie) | otvorí priečinok | áno | E1a bez zmeny |
| Priečinky pri výbere pre inú appku / PickDirectoryDialog | DA:162, PickDirectoryDialog.kt:232 | nič | vyberie | áno (výber pre inú appku) | – |
| Posledné (budúce Fotky) | PPA:96, :218, MA:1064 | výber, CAB `cab_photo_paths` | otvorí fotku | áno | E1a: presun 1:1 |
| Domov (dlaždice, karty, riadky) | MA – žiadny `setOnLongClickListener` v súbore | nič | otvorí cieľ | áno (nie je to zoznam médií) | E1a |
| Preskúmať (karty) | MA – žiadny listener | nič | otvorí cieľ | áno | E1a |
| Album priečinka / Zobraziť všetko / Obľúbené / Kôš | MAd:143, :171-172; MedA:609 | výber, CAB `cab_media` | otvorí prehliadač | áno | – |
| Album pri GET bez viacnásobného výberu, PickMediumDialog | MAd:171 (`!isAGetIntent || allowMultiplePicks`), PickMediumDialog.kt:75 | nič | vyberie | áno | – |
| *(doplnené)* Album pri výbere viacerých pre inú appku | MAd:171, MedA:609-614 | výber, CAB `cab_media` vrátane „Zmazať" a „Potvrdiť výber" (MAd:211) | vyberie | áno | – (pozri tab. A r. 43) |
| Hľadanie (SearchActivity) | SrA:237 (MediaAdapter) | výber, CAB `cab_media` | otvorí fotku | áno | E4 spoločná mriežka |
| Dokumenty, Pohyblivé fotky, Hľadanie osôb, Osoba (fotky), mriežka fotiek (Spomienka, klaster Miest, Podobné fotky) | PPA:218; DocsActivity.kt:140, SpecialActivity.kt:202, PeopleSearchActivity.kt:311, PersonActivity.kt:263, PhotoGridActivity.kt:49 | výber, CAB `cab_photo_paths` | otvorí fotku | áno | E3/E4 |
| Spomienky (zoznam spomienok) | K/adapters/MemoriesAdapter.kt:13-17 (bez listenera), MemoriesActivity.kt:57 | nič | otvorí mriežku spomienky | áno (zoznam udalostí, nie médií) | D12 |
| Mapa (Miesta) | K/activities/MapActivity.kt – žiadny long-click listener | nič | ťuk na klaster → PhotoGridActivity (MapActivity.kt:500) | áno | – |
| Ľudia | K/adapters/PeopleAdapter.kt:30, :99 | výber, CAB `cab_people` | otvorí osobu | áno | – |
| Osoba – tváre | K/adapters/PersonFacesAdapter.kt:35, :101; PersonActivity.kt:285-292 | výber (Presunúť, Toto nie je) | otvorí fotku | áno | E7 |
| Osoba – sekcia „Potvrď" | PersonActivity.kt:316-326 (`confirmMode`) | výber (Áno / Nie je) | **ťuk hneď potvrdí tvár** („Áno", PersonActivity.kt:319, :331-352) | áno (podržanie), ťuk = akcia | E7 |
| **Označiť tváre** | K/adapters/FaceTagAdapter.kt:119-128; FaceTaggingActivity.kt:291, :300-303 | označí tvár a spustí ťahový výber | **ťuk = označiť/odznačiť** (vždy, bez režimu výberu) | čiastočne – podržanie vyberá, ale ťuk tiež; OD-11 chce ťuk mimo výberu inak (plán r. 499: ťuk v režime výberu pridá/odoberie) | OD-11 → E7 (0.71), nie 0.69 |
| Podobné a duplikáty (zoznam skupín) | K/adapters/CompareGroupsAdapter.kt:48, :126 | výber, CAB (Otvoriť, Ponechať najlepšiu, Skryť) | otvorí porovnávač | áno | – |
| Porovnávač – pás náhľadov | K/adapters/CompareStripAdapter.kt:64-67 → ComparatorActivity.kt:377-384 | zapne vlastný výber + označí (bez CAB) | zobrazí v paneli / v režime výberu označí (:365-371) | áno (vlastný výber) | E8 |
| Porovnávač – mriežka | K/compare/CompareGridAdapter.kt:80-85 → ComparatorActivity.kt:447, :461-464 | **otvorí fotku v paneli** | **označí** (`toggleMark`) | **nie** – opačne | plán nespomína |
| Zahrnuté / Vylúčené / Skryté priečinky | K/adapters/ManageFoldersAdapter.kt:23, :54; ManageHiddenFoldersAdapter.kt:27, :58 | výber (upstream CAB) | – | áno | – |
| Prehliadač – fotka | K/fragments/ViewPagerFragment.kt:168-192 (`LIVE_TEXT_LONG_PRESS_MS`) | Live Text (text na fotke) | skryje/ukáže lišty | nie (iný význam) | tab. 1.4 r. 44: ostáva ako skratka + ikona „Text" (E8) |
| Prehliadač – video | K/fragments/VideoFragment.kt:134-142; K/helpers/VideoGestureHelper.kt:34-41 | 2× rýchlosť počas držania (upstream) | – | nie je zoznam | – |
| Prehliadač – spodné tlačidlá | VPA:1079-1178 | toast s názvom tlačidla (nápoveda) | akcia | nie je zoznam | – |
| Nastavenia – „Spracovanie knižnice" | SA:1452-1455 | **otvorí detail spracovania** (`showIndexDetail`) | spustí spracovanie | nie | E1b/E5 (Viac, obrazovka Spracovanie knižnice, OD-10) |
| Nastavenia – „Server pre PC" | SA:1725-1728 | **skopíruje odkaz** (len keď beží) | spustí/zastaví server | nie | e2a-1 bod 5: viditeľné „Kopírovať odkaz", podržanie môže ostať ako skratka |
| Editor – filtre, PortraitPhotosAdapter | K/adapters/FiltersAdapter.kt:13, K/adapters/PortraitPhotosAdapter.kt:18 | nič | vyberie filter / portrét | áno | – |
| *(doplnené)* Editor – tlačidlá nástrojov | K/activities/EditActivity.kt:525, :594 → `showContentDescriptionOnLongClick` K/extensions/View.kt:16-24 | toast s popisom (nápoveda) | akcia | nie je zoznam | – |

## Najdôležitejšie zistenia

1. **Heslo na mazanie vypína potvrdenie** vo všetkých troch hlavných cestách: MediaAdapter (MAd:550-553), prehliadač
   (VPA:1299-1302) aj Priečinky (DA:653-655). Pri vypnutom Koši to znamená **trvalé zmazanie bez jediného potvrdenia**
   (MedA:1175-1182, VPA:1376-1378, MA:1796-1798). Oponentúra D4 spomína len Priečinky. Len PhotoPathsAdapter
   robí heslo → potvrdenie (PPA:347-355).
2. **V Koši sa maže natrvalo bez dialógu**, keď je zapnuté „Stále preskočiť potvrdenie" alebo zaškrtnuté „Nepýtať sa už
   v tomto spustení" (MAd:554-555, VPA:1303-1304); začiarknutie „nepýtať sa" je v dialógu aj v Koši (MAd:586-589).
3. **„Nepýtať sa" a „Vynechať Kôš" platia naprieč obrazovkami** (prefs `tempSkip*`, Config.kt:418-424): zaškrtnutie
   pri fotke prepne aj mazanie priečinkov na natrvalo (MA:1756, MA:1786, DA:681) až do `onStop` + 5 min. Čítania
   a resety sú v `MainActivity` (MA:285-286, 1309-1327, 1756, 1786), ktorú E2a nesmie meniť.
4. **„Zmazať" na virtuálnom priečinku Obľúbené nemaže súbory**, len zruší všetky označenia (DA:720-721), ale dialóg
   hovorí „Naozaj chceš vymazať „favorites“?" + „Chystáš sa vymazať 1 priečinok" (DA:673-689). Pri výbere viacerých
   priečinkov s Košom sa Kôš **vysype natrvalo** pod textom „presunúť … do Koša" (DA:675-690, 716-717).
5. **Text pri trvalom mazaní nemá slovo „natrvalo"**: `deletion_confirmation` = „Naozaj chceš vymazať %s?" (CSK:21) –
   používajú ho MediaAdapter, prehliadač, Priečinky, PhotoPathsAdapter, PcMarkedPrompt. Vzorom pre OD-12 sú porovnávač
   a „Ponechať najlepšiu" (`pa_confirm_permanent`, `pw_to_delete`, CT:41-47, CBK:222-241).
6. **Heslo na mazanie nechráni** vysypanie Koša (MedA:689-703, DA:406-436, SA:826-835), porovnávač a hromadné
   upratovanie (CT, CBK), výzvu z PC (PMP) ani web. **Cez web servera mazať ide** (`/api/delete`, MediaServer.kt:200 →
   ServerSync.kt:155-192 → PcDeleter.kt:33), s potvrdením len na PC; chráni ju PIN servera (MediaServer.kt:372-381).
7. **Dialógy sú takmer zjednotené už v 0.68**: 0× `AlertDialog.Builder(`; Sféra, Pairing, DataSafetyUi idú cez
   `getAlertDialogBuilder` (SphereCaptureActivity.kt:348, PairingUi.kt:98/120/142, DataSafetyUi.kt:204). Zvyšok:
   `DatePickerDialog` v Hľadaní osôb (PeopleSearchActivity.kt:154) a dva bottom sheety (VPA:1930, PlaybackSpeedFragment.kt:21).
   Výnimka `DEBT` pre Sféru (DialogPatternTest.kt:38) je zastaraná.
8. **Poradie v zadaní e2a-1 bod 2 nesedí s kódom**: dnes MANAGE_MEDIA → heslo (MAd:549-551, VPA:1298-1300), nie
   heslo → MANAGE_MEDIA. Dlhé podržanie je mimo pravidla v Nastaveniach (SA:1452, SA:1725), v prehliadači (Live Text)
   a obrátene v mriežke porovnávača (CompareGridAdapter.kt:80-85: ťuk = označiť, podržanie = otvoriť).

## Neoverené

- Správanie na zariadení (Android 16 / HyperOS): či `deleteFiles` bez predchádzajúcej výzvy MANAGE_MEDIA v PhotoPathsAdapter
  a DirectoryAdapter ukáže systémový dialóg potvrdenia pre každý súbor.
- Či hľadanie (SearchActivity) môže vrátiť položky z Koša (SrA:381 rozhoduje len podľa prvej cesty). *(Zobrazenie
  priečinka Kôš pri `useRecycleBin = false` je z kódu rozhodnuté – ukazuje sa, kým má položky, MA:2135-2149; na
  zariadení neoverené.)*
- Či zoznamy PhotoPathsAdapter (Posledné, Dokumenty, …) môžu obsahovať cesty v Koši.
- Vnútro dialógov commons (`ConfirmationDialog`, `RadioGroupDialog`, `SecurityDialog`) – či idú cez `getAlertDialogBuilder`;
  predvolené tlačidlá `ConfirmationDialog` (Áno/Nie) beriem z upstreamu, zdroj commons som nečítal.
- Zobrazené meno virtuálneho priečinka Obľúbené v dialógu (r. 14) som odvodil z kódu (`getFilenameFromPath` na `"favorites"`),
  na zariadení som ho nevidel.
- Presné texty `sfera_c_*` mimo uvedených riadkov a anglické (predvolené) znenia kľúčov commons pri inom jazyku zariadenia.
- Správanie `useRecycleBin` pri prepnutí počas behu mazania (súbeh) – nečítal som.

## Zmeny po nezávislej kontrole

Kontrola nad `ui069-e0` @ `2c765834b`, len čítaním kódu (`git grep` všetkých volaní `deleteFiles(`, `tryDeleteFiles(`,
`tryDeleteFileDirItem(`, `deleteFolders(`, `movePathsInRecycleBin(`, `emptyTheRecycleBin(`, `deleteDBPath(`,
`DeleteWithRememberDialog(`, `ConfirmDeleteFolderDialog(`, `contentResolver.delete(`, `.delete()`, `deleteRecursively(`
a všetkých konštruktorov dialógov v `app/src/main`). Stĺpce „Do Koša", „Heslo" a „Kôš vypnutý" som prečítal v kóde pri
r. 1-30 a 43-45; vecne sedia. Hlavné zistenia autora (heslo ruší potvrdenie v MAd/VPA/DA, natrvalo bez dialógu v Koši,
`tempSkip*` v prefs, Obľúbené v Priečinkoch = zrušenie označení, zmiešaný výber vysype Kôš, `deletion_confirmation` bez
„natrvalo", 0× `AlertDialog.Builder(`, zastaraná výnimka DEBT pre Sféru, poradie MANAGE_MEDIA → heslo) **potvrdzujem**.

**Opravené:**
- F2: spresnené, že `tempSkipRecycleBin` sa nastaví len spolu s „Nepýtať sa" (MAd:591-593); že Priečinky
  `tempSkipDeleteConfirmation` nečítajú (DA:657) a PhotoPathsAdapter nečíta `tempSkip*` vôbec; MA:1756 je len text toastu,
  rozhodnutie je MA:1786.
- F4: presun v Priečinkoch chránený heslom je DA:581-587 (nie 586-591).
- r. 3 a r. 13, stĺpec „Kôš vypnutý": namiesto „Kôš sa nezobrazuje (neoverené)" – z kódu: priečinok Kôš sa ukazuje podľa
  `showRecycleBinAtFolders` (predvolene true) a počtu položiek (MA:2135-2149), nie podľa `useRecycleBin`; po vypnutí Koša
  bez vysypania ostáva, automatické čistenie vtedy nebeží (MA:2642).
- r. 19: riadky CompareTrash CT:36-49 a CT:57-103 (boli 35-48 a 56-99).
- r. 22: spúšťač je `onResume` na MA:1178 → `checkPcMarkedDeletions` MA:1379-1389 (MA:1385 je len volanie `PMP.check`);
  riadky PMP opravené (check 62-77, show 79-107, confirm 129-148, delete 150-175, deleteOriginals 178-201, Kôš 158-172);
  doplnené kľúče tlačidiel `pc_marked_later`/`pc_marked_clear` (values/strings.xml:177-178).
- r. 23: ServerSync.kt:155-192 (nie 154-191), PcDeleter.kt:33 (nie 32), `useBin` PcDeleter.kt:34, kopírovanie do Koša
  48-72, dryRun 162-167, dávka 177-183, zámok Koša PcDeleter.kt:179-184 (a týka sa len zoznamu Koša na webe); doplnené,
  že `/api/delete` chráni PIN servera (MediaServer.kt:372-381), nie heslo na mazanie.
- r. 24: `PcBin` začína na PcDeleter.kt:164 (nie 159).
- r. 27: „Stále preskočiť potvrdenie" ovplyvní r. 1, 2, 3, 8, 9, 10, 12, 13, 14, 15 (pôvodne chýbali 2, 8, 14, 15);
  r. 18-22 neovplyvní.
- r. 36: `onUndo` začína na SphereCaptureActivity.kt:411 (nie 413).
- B1: typ `AlertDialog.Builder.() -> Unit` je aj v K/safety/DataSafetyUi.kt:195 (nie je to porušenie).
- B2: `SourceTree.kotlinFiles` je SourceTree.kt:29-31 (nie 30-32).
- Najdôležitejšie zistenie 4: vysypanie Koša pri zmiešanom výbere je DA:716-717 (v texte bolo 714-715, v tabuľke správne).
- Neoverené: bod o zobrazení Koša pri vypnutom Koši rozhodnutý z kódu (ostáva len overenie na zariadení).

**Doplnené:**
- Tab. A r. 43: mazanie v albume pri výbere **viacerých** fotiek pre inú appku (EXTRA_ALLOW_MULTIPLE) – podržanie je
  povolené (MAd:171) a `cab_delete` sa pri `isAGetIntent` neskrýva, tok je rovnaký ako r. 1. Pôvodná poznámka tvrdila,
  že výber pre inú appku nemaže, platí to len bez viacnásobného výberu.
- Tab. A r. 44: automatické zmazanie prázdneho priečinka po zmazaní poslednej fotky v albume a v prehliadači
  (MedA:746-756, 1209; VPA:1545-1556, 1369, 1404, 1413) a pri otvorení prázdneho priečinka (MedA:823-827), bez dialógu,
  len pri `deleteEmptyFolders`.
- Tab. A r. 45: `removeTempFolder` (MA:1538-1556, volané MA:287 a MA:1329) – prázdny dočasný priečinok.
- Poznámka: `removeNoMedia` (ACT:298-305) maže len `.nomedia`.
- Tab. C: album pri výbere viacerých pre inú appku (výber + CAB so „Zmazať"); tlačidlá nástrojov editora (podržanie =
  toast s popisom, EditActivity.kt:525, :594).

**Prešiel som a mimo tabuľky ponechal (nie sú to fotky používateľa ani cesta z UI):** ClipModels.kt:65, ClipUprightRedo.kt:43,
ModelDownload.kt:99-109, OcrEngine.kt:90, PicasaImportService.kt:166/243, InboundParts.kt:47-53, PairingActivity.kt:113,
PairingUi.kt:62, SpecialPhoto.kt:116 (súbor cache), SphereStore.kt:47-59/120, SphereStitchService.kt:143/174,
SphereCaptureActivity.kt:416/849/883/925, AutoBackup.kt:161/183, AutoBackupStore.kt:63-66/145/166, DbRestore.kt:53-58,
ServerCaches.kt:207-255, PcDeleter.kt:257-262 (obnova z Koša cez web), PhotoGridActivity.kt:91 (stav mriežky),
ACT:777 (dočasný súbor), Context.kt:557/1001 (čistenie DB od neexistujúcich súborov), MedA:812 (čistenie DB).
