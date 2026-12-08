# Tváre a zámky – mapa presunov (podklad pre kroky 2 a 3)

Strom: `rel-0.69` @ `fc9e04859`. Cesty sú relatívne k `app/src/main/kotlin/org/fossify/gallery`.
Odkaz = súbor + funkcia, číslo riadku je len pomôcka. Nič som nemenil ani nespúšťal. Telefón: nič.
Knižnica commons 6.1.6 je v projekte len ako binárka (aar). Jej správanie som čítal z bajtkódu (`javap`),
zdrojáky nemám. Čo je správanie Androidu (MediaStore, FUSE), je označené „neoverené".
Týka sa: R2, R7, R11, R12, nálezy 3, 4, 5, N2, N3, N11.

## 0. Zhrnutie

- Relinker číta kandidáta len na **overenie** zhody (stat, kľúč). Na **zápis** pri `Move` netreba z nového
  súboru nič: kľúč sa dá preniesť, MediaStore id sa dá ponechať (`KEEP_STORE_ID`), rozmery sa nečítajú ani dnes.
  Rozmery (`RelinkData.rawGeometry`) potrebuje len vetva `Transfer`.
- Švík pre R11 a R12 je malý: `FaceRelinker.apply` dostane režim kľúča (počítať / preniesť / nechať na overenie)
  a príznak „smie Transfer". `Transfer` mimo rozsahu = čakať (`SKIPPED`), nie zapísať.
- `updateDBMediaPath` (5 volaní) nepokryje všetko: chýba presun z dlaždíc priečinkov
  (`DirectoryAdapter.copyMoveTo`), premenovanie priečinka, obnova z Koša na inú cestu, hromadné premenovania.
- **R12: upraviť.** Našiel som prípad, keď trojica názov + veľkosť + čas spojí dva rôzne súbory a zápis bez
  rozmerov pokazí rámčeky (otočenie JPEG cez EXIF so zachovaným časom + staršia kópia v zámku, časť 4c).
  Navrhujem R12 ponechať s piatimi podmienkami (časť 4, záver). Bez nich platí náhradný plán.
- Rozpor v podkladoch: Z1 radí skryté fotky a `.nomedia` „mimo rozsahu", ale `IndexScope.allows` ich púšťa
  (časť 6). Pre R12 to rozhoduje, či treba riešiť aj skryté priečinky.

## 1. Relinker dnes – krok za krokom

Vstup: `faces/FaceIndexer.index` (vlákno úlohy tvárí, `ensureBackgroundThread`) volá
`FaceRelinker.relink(appCtx, dao, active)` ešte **pred** vytvorením `IndexScope`. Iné volanie nie je.

### 1.1 `FaceRelinker.relink`

| Krok | Číta | Zapisuje |
|---|---|---|
| `dao.getPathsWithFaces()` | faces.db `SELECT DISTINCT media_full_path FROM faces` | – |
| `IndexStatus.reallyMissingTester` | pozri 1.2 | – |
| `relinkMissing(...)` | pozri 1.3 | pozri 1.5 |
| `RelinkData.precomputeKeys` | family.db `SELECT path, size, mtime FROM content_keys`; stat každej cesty s tvárami; bajty (128 kB) zastaraných, rozpočet 300 / pri nabíjaní bez limitu | `content_keys` UPSERT |
| `FaceRefreshQueue.processAsync` | prefs `faces_refresh_pending` | spustí `RefreshFaces.refreshPaths` (iné vlákno) |

Celé telo je v `try … catch (Throwable)`. Relinker nikdy nezastaví indexovanie.

### 1.2 `IndexStatus.reallyMissingTester` (helpers/IndexStatus.kt)

- `null` (= nerob nič), keď chýba prístup ku všetkým médiám (`canReadAllMedia`), MediaStore sa nedá prečítať
  alebo je prázdny, alebo sonda `fileApiReliable` (≤ 40 ciest z MediaStore, `File.exists`) ukáže > 10 % chýbajúcich.
- Inak test cesty: nie je v MediaStore (Images + Video, stĺpec `DATA`) **a** `!File(path).exists()` **a**
  úložisko rodiča je pripojené (`StorageManager.getStorageVolume(...).state`, pamäť po priečinkoch).
- Číta len MediaStore a stat. Sonda statuje aj ľubovoľné cesty z MediaStore, teda aj v zámku. Je to stat na
  zistenie „chýba", R1 ho povoľuje.

### 1.3 `relinkMissing` → `findCandidates` → `RelinkPlanner.plan`

1. Pre každú chýbajúcu cestu `ContentKeyDao.get(path)` (family.db). Bez riadku sa cesta vynechá.
   Vznikne `RelinkPlanner.Missing(path, size, contentKey)`. Čas zmeny (`mtime`) sa dnes do `Missing` nenesie.
2. Prefs `galeria_faces` / `faces_relink_transferred` (páry „stará\u0000nová" už prenesené cez `Transfer`).
3. `findCandidates`:
   - `RelinkData.queryImagesWithSize`: MediaStore Images `_ID, DATA, SIZE`, **všetky** riadky, ponechá
     `SIZE ∈ veľkosti chýbajúcich` alebo `SIZE IS NULL` (zastaraná veľkosť v MediaStore sa toleruje).
   - `RelinkData.hiddenTwin`: čistý reťazec „.meno" ↔ „meno" v tom istom priečinku, len ak ho MediaStore
     nevrátil; id = `KEEP_STORE_ID` (-1).
   - `candidate`: `File.isFile` + `length` (stat) musí byť v množine veľkostí; potom `ContentKeyStore.keyFor`:
     stat (`isFile`, `length`, `lastModified`), riadok z `content_keys`; ak sa veľkosť alebo čas líšia,
     `ContentKey.compute` (prvých a posledných 64 kB) a **UPSERT** riadku (aj pre kandidáta, ktorý sa
     nakoniec nepreklopí).
4. `RelinkPlanner.plan` (čisté): kandidáti bez chýbajúcich ciest, zoskupení podľa kľúča, filter veľkosti.
   Zhoda len `olds.size == 1 && matches.size == 1`. Inak nič. Výsledok zoradený podľa starej cesty.
5. Odfiltrujú sa páry z `faces_relink_transferred`.
6. `RelinkData.loadReferencedIds` (raz pre všetky páry): people.db `face_assignments.face_id`,
   `cannot_links.face_id`; extras.db `ignored_faces`; family.db `SELECT payload_json FROM proposals`
   (pole `face_id`). Akákoľvek chyba → `null` = „nič nemazať".
7. Pre každý pár `apply` v `try`; výnimka = `SKIPPED`.

### 1.4 `apply` a `RelinkPlanner.decide` – kolízia na novej ceste

- `oldFaces = getFacesForPath(old)`; prázdne → `SKIPPED`. `newFaces = getFacesForPath(new)`.
- `decide(slots(old), slots(new), referenced)`:
  - nová cesta bez tvárí → `Move(emptyList())`;
  - `referenced == null` → `Transfer`;
  - nejaká nová tvár má odkaz → `Transfer`;
  - žiadna nemá odkaz, ale `face_index` by kolidoval s unikátnym indexom (`media_full_path, face_index`) →
    `Transfer` (prakticky nenastane, lebo zmazateľné sú všetky);
  - inak `Move(deleteIds = všetky nové tváre)` = nepomenované duplikáty z indexera sa zmažú.

### 1.5 Zápisy podľa výsledku

**`Move`** (`apply` → `move`):
- `storeId = candidate.mediaStoreId`, pri `KEEP_STORE_ID` id prvej starej tváre.
  Poznámka: `faces.media_store_id` nikto nečíta (grep), len relinker a `RefreshFaces` ho zapisujú.
- `move`: pri `deleteIds` znova `loadReferencedIds` (odkaz mohol medzitým pribudnúť → `false`).
  Jedna transakcia faces.db: kontrola, že tváre na novej ceste sú tie isté ako pri pláne;
  `deleteUnreferencedDuplicates(new, ids)` (počet musí sedieť, inak rollback);
  `relinkPath(old, new, storeId)` = `UPDATE faces SET media_full_path, media_store_id`;
  `insertIndexedPhoto(new, getFaceCountForPath(new), indexedAt zo starej značky alebo teraz)`;
  `deleteIndexedPhoto(old)`, ak značka bola.
- Po úspechu: `keys.forget(old)` (family.db `DELETE FROM content_keys WHERE path = old`) a `keys.keyFor(new)`.
  `keyFor(new)` dnes súbor znova nečíta: riadok vznikol pred chvíľou v `candidate` a stat sa nezmenil.
- `Outcome.MOVED`, `moved++`.

**`Transfer`** (`transferAssignments`, `transferIgnored`):
- `RelinkData.rawGeometry(new)`: `BitmapFactory.decodeFile` s `inJustDecodeBounds` (hlavička) a
  `ExifInterface` (orientácia). Bez nich sa nedá porovnať prekryv rámčekov → `return` (aj tak `TRANSFERRED`!).
- `FaceMatch.relBoxes` pre staré (dve hypotézy pri `box_space = 0`) aj nové (len prvá), `transferPairs`.
- people.db v transakcii: `upsertAssignment` (len keď nová tvár ešte nemá priradenie), `insertCannotLink`;
  extras.db `insertIgnored` (stará odložená, žiadna z dvojice nemá osobu).
- faces.db, indexed_photos ani content_keys sa nemenia. Pár ide do `faces_relink_transferred` → už nikdy.
- Pozor: aj pri `rawGeometry == null` alebo prázdnych pároch je výsledok `TRANSFERRED`, teda pár sa
  zapíše ako vybavený bez prenosu. Dnešné správanie, nie predmet línie, ale R11/R12 to nesmú zdediť.

**`SKIPPED`**: nič sa nezapíše, skúsi sa pri ďalšom behu.

**Čo relinker dnes NEmení:** `faces_refresh_pending` (nález 5), `face_meta_pass_at` (N11), `face_space`
(kľúč je `face_id`, `Move` ho zachová), `faces_v2.db` `staged` (kľúč `face_id`), `bundle_inbox.applied_path`
(alias pre `FamilyFaces.findFace`), `mediaDB`/obľúbené galérie. Odkazy vo family.db na tvár sú cez
`face_id` (`proposals`, `remote_assignment`, `face_space`), takže `Move` ich nerozbije. Jediná cesta
vo family.db, ktorú relinker mení, je `content_keys.path`.

### 1.6 Ktoré čítanie kandidáta slúži na čo

| Čítanie novej cesty | Overenie zhody | Zápis | Dá sa nahradiť bez obsahu? |
|---|---|---|---|
| MediaStore `DATA`, `SIZE` | áno (zúženie) | – | je to metadáta |
| MediaStore `_ID` | – | `media_store_id` | áno, `KEEP_STORE_ID` (nikto ho nečíta) |
| stat `isFile`, `length` | áno | – | je to metadáta |
| `keyFor` → `ContentKey.compute` (bajty) | **áno** | vedľajší účinok: riadok `content_keys` | zhoda: nie; riadok: preniesť starý kľúč |
| `getFacesForPath(new)` | – | rozhodnutie `Move`/`Transfer` | je to DB |
| `keyFor(new)` po `Move` | – | riadok `content_keys` | áno, preniesť |
| `rawGeometry(new)` (hlavička, EXIF) | – | **len `Transfer`** (IoU) | nie; mimo rozsahu = čakať |

## 2. Švík pre R11 a R12

### 2.1 Najmenšia zmena

Rozhodovanie (`RelinkPlanner.decide`) a zápis (`move`, `transferAssignments`) ostávajú. Mení sa len to, čo
`apply` robí s kľúčom a či smie `Transfer`. Návrh (mená sú návrh, nie kód):

```kotlin
// FaceRelinker
private sealed interface NewKey {
    data object Compute : NewKey                       // dnes: keyFor(new), kandidát v rozsahu
    data class Carry(val old: ContentKeyEntity) : NewKey // R11: starý kľúč + stat novej cesty
    data object Verify : NewKey                        // R12: nový riadok nevznikne, starý ostane do overenia
}
private fun apply(app, dao, keys, match, referenced, newKey: NewKey, mayTransfer: Boolean, scope: IndexScope)
```

- `Move` po úspešnom `move`:
  - `Compute`: ako dnes (`forget(old)`, `keyFor(new)`).
  - `Carry`: stat novej cesty (`length`, `lastModified`) → `ContentKeyDao.upsert(ContentKeyEntity(new, len,
    mtime, old.contentKey, old.computedAt))`, potom `forget(old)`. Súbor sa nečíta.
  - `Verify`: `content_keys` sa nemení; pár ide do prefs (časť 4d).
  - Vo všetkých režimoch: `FaceRefreshQueue.rename(old, new)` (nález 5) a N11 (časť 5).
- `Transfer`: `mayTransfer == false` → `SKIPPED` (bez zápisu, bez `faces_relink_transferred`). Neskôr to
  dorobí bežný relinker podľa kľúča, keď je nová cesta v rozsahu (riadok starej cesty v `content_keys` ostal).
- Dnešné volanie z `relinkMissing`: `NewKey.Compute`, `mayTransfer = true`. Správanie bez zmeny.

Verejné vstupy (R11), oba „mimo hlavného vlákna, nikdy nevyhodí výnimku":

```kotlin
fun followMoves(context: Context, pairs: List<Pair<String, String>>)    // súbory
fun followFolderRename(context: Context, oldDir: String, newDir: String) // priečinok (prefix)
```

- `followFolderRename`: dvojice z `dao.getPathsWithFaces()` s prefixom `"$oldDir/"` (aj podpriečinky),
  potom `followMoves`.
- Stráž pre každý pár (všetko DB a stat): `old != new`; `!File(old).exists()`; `File(new).isFile`;
  stará cesta má tváre; ak je riadok `content_keys` starej cesty, `File(new).length() == row.size`.
  Dôvody: `toggleFileVisibility` volá `updateDBMediaPath` aj pri neúspechu; presun s konfliktom
  „ponechať obe" dá súboru iný názov, ale volajúci počíta `"$destination/${name}"` (časť 3, riadok 4).
- `Match` sa poskladá bez čítania: `Missing(old, row?.size ?: len, row?.contentKey ?: "")`,
  `Candidate(new, len, row?.contentKey ?: "", KEEP_STORE_ID)`. `apply` kľúč kandidáta nepoužíva.
- `NewKey.Carry(row)`, ak riadok je; inak bez kľúča (žiadny riadok, `precomputeKeys` ho dopočíta, keď bude
  cesta v rozsahu). `mayTransfer = false` (R11: „bez čítania rozmerov").
- Súbeh: `apply` z R11 môže bežať naraz s relinkerom v úlohe tvárí. `move` je transakcia s kontrolou, druhý
  dostane `SKIPPED`. Odporúčam aj spoločný zámok len okolo `apply` (nie okolo `precomputeKeys`).
  `faces_relink_transferred` R11 nepíše, takže súbeh na prefs nevznikne.
- Indexer v tom istom čase: jeho zoznam `todo` mohol novú cestu obsahovať. `indexPhoto` chytí každú chybu
  (kolízia `face_index` = nič sa nevloží, bez značky); ďalší beh len doplní značku (`withFaces`). Neškodí.

### 2.2 Čo `apply` potrebuje o kandidátovi a odkiaľ

| Údaj | Dnes | R11 / R12 bez čítania obsahu |
|---|---|---|
| nová cesta | MediaStore / dvojička | R11: volajúci; R12: MediaStore |
| existuje, veľkosť | stat | stat (R1 povoľuje na „presunulo sa") |
| čas zmeny | v `keyFor` | stat (R11 len do riadku kľúča; R12 aj na zhodu) |
| MediaStore id | dotaz | R12: z dotazu; R11: `KEEP_STORE_ID` (MediaStore sa po presune obnoví neskôr) |
| tváre na novej ceste, odkazy | DB | DB (bez zmeny) |
| kľúč | `ContentKey.compute` | R11 `Carry`, R12 `Verify` |
| rozmery, EXIF | `rawGeometry` pri `Transfer` | netreba; `Transfer` mimo rozsahu = čakať |

### 2.3 Rámčeky a rozmery

- Rámček (`bbox_*`) je v pixeloch zmenšenej **vzpriamenej** bitmapy (`box_space` 2 = UPRIGHT_V2, 1 = V1,
  0 = neznámy: surový alebo upright; `faces/FaceBoxSpace.kt`). Závisí teda od rozmerov a EXIF orientácie súboru.
- `Move` rámčeky nemení a rozmery nečíta ani dnes. Pre ten istý súbor (bajt po bajte) ostávajú platné.
- Rozmery treba len na `Transfer` (párovanie starých a nových tvárí cez IoU). Bez čítania sa `Transfer`
  nesmie robiť. Odvodiť rozmery zo starých riadkov sa nedá (faces.db rozmery fotky neukladá).
- Riziko je len vtedy, keď „ten istý súbor" nie je ten istý (R12, časť 4c). Pri R11 appka súbor presunula
  sama; jediné riziko je zlá cesta (konflikt názvu), stráž veľkosti ho zachytí.

## 3. Kde appka sama mení cestu alebo maže súbor

Spoločné pre všetky riadky: **záznamy tvárí dnes hneď nerobia nič.** Až najbližší `TASK_FACES`
(`FaceIndexer.index` → relinker) preklopí fotku podľa kľúča, ak je nová cesta v MediaStore alebo je to
skrytá dvojička, a stará cesta má riadok v `content_keys`. Inak tváre ostanú na chýbajúcej ceste
(osoba sivo „fotky sa nenašli"), nič sa nezmaže. `updateDBMediaPath` mení len `mediaDB` a obľúbené galérie.

Línie E2a a E1a: `extensions/Activity.kt` ani `extensions/Context.kt` nemenia. V `git diff fc9e04859
origin/ui069-e2a` a `… origin/ui069-e1a` nie je žiadny pridaný ani odobraný riadok s `updateDBMediaPath`,
`tryCopyMoveFilesTo`, `renameDir`, `RenameItemDialog`, `RenameDialog`, `toggleFileVisibility`,
`movePathsInRecycleBin`, `restoreRecycleBinPaths`, `emptyTheRecycleBin`, `updateFavoritePaths`,
`copyMoveTo`, `FaceRotation`, `addNoMedia`, `hideFolder`. Počet týchto volaní je na všetkých troch stromoch 25.
E2a prepisuje mazanie (`DeletePolicy`, `DirectoryAdapter.deleteRealFolders`), ale stále končí v
`MainActivity.deleteFolders` → `movePathsInRecycleBin`. E1a presúva kód `MainActivity`, `deleteFolders` ostáva.
Zadanie preto môže odkazovať na mená funkcií; čísla riadkov v `MainActivity` a adaptéroch sa posunú.

| # | Akcia | Súbor.funkcia | Dvojica stará → nová | Vlákno | Názov / veľkosť / čas | R11 |
|---|---|---|---|---|---|---|
| 1 | Premenovať 1 súbor | `ViewPagerActivity.renameFile`, `MediaAdapter.renameFile` (1 vybraný), `PhotoPathsAdapter.renameFile` → commons `RenameItemDialog` | v callbacku (len pri úspechu – bajtkód), → `updateDBMediaPath` | `ensureBackgroundThread` | názov iný; veľkosť rovnaká; čas: rename zachová (cesta cez MediaStore na Androide 11+ neoverená) | áno (`updateDBMediaPath`) |
| 2 | Premenovať viac súborov | `MediaAdapter.renameFile` → commons `RenameDialog` | **nie** (callback bez ciest) | – | ako 1 | nie; R12 nepomôže (iný názov) |
| 3 | Skryť / odkryť súbor | `extensions/Activity.kt` `toggleFileVisibility` ← `ViewPagerActivity`, `MediaAdapter`, `PhotoPathsAdapter` | áno, → `updateDBMediaPath` **aj pri neúspechu** | `ensureBackgroundThread` | bodka v názve; veľkosť a čas ostanú (rename) | áno, so strážou na disku |
| 4 | Presunúť súbory | `tryCopyMoveFilesTo` ← `ViewPagerActivity.copyMoveTo`, `MediaAdapter.copyMoveTo`, `PhotoPathsAdapter` (presun výberu), `DirectoryAdapter.copyMoveTo` | callback dá len cieľový priečinok, raz na dávku; volajúci skladá `"$dest/${name}"` → `updateFavoritePaths` → `updateDBMediaPath`. **`DirectoryAdapter.copyMoveTo` `updateFavoritePaths` nevolá** | callback na UI vlákne, `updateFavoritePaths` v pozadí | commons `copyMoveFilesTo`: rovnaké interné úložisko + súbor → `File.renameTo` (pri `keepLastModified = false` nastaví čas na teraz; predvolene `true`); SD/OTG/SAF/priečinok → `CopyMoveTask` (kópia + zmazanie zdroja, pri `keepLastModified` čas zdroja). Konflikt: prepísať / preskočiť / ponechať obe (`getAlternativeFile` = **iný názov**) | áno pre 3 volajúcich; `DirectoryAdapter.copyMoveTo` treba doplniť |
| 5 | Kopírovať | to isté s `isCopyOperation` | stará ostáva | ako 4 | kópia, pri `keepLastModified` rovnaký čas | netýka sa |
| 6 | Premenovať priečinok | `DirectoryAdapter.renameDir` (1 priečinok, po `handleLockedFolderOpening`) → `RenameItemDialog` → `directoryDB.updateDirectoryAfterRename` | stará a nová cesta priečinka v callbacku | callback → `runOnUiThread` → `ensureBackgroundThread` | súbory nezmenené (názov, veľkosť, čas); MediaStore deti neoverené | áno (`followFolderRename`), v tom istom callbacku ako D16 |
| 7 | Premenovať viac priečinkov | `DirectoryAdapter.renameDir` → `RenameItemsDialog` (zamknuté vynechá) | nie | – | ako 6 | nie (známa medzera) |
| 8 | Skryť / odkryť priečinok | `DirectoryAdapter.hideFolder` → `addNoMedia` (+ `addNoMediaIntoMediaStore`); `removeNoMedia` | cesty sa nemenia | UI / pozadie | – | netýka sa |
| 9 | Do Koša | `movePathsInRecycleBin` ← `MainActivity.deleteFolders`, `MediaActivity`, `SearchActivity`, `ViewPagerActivity`, `CompareTrash`, `PcMarkedPrompt`; `PcDeleter.delete` | kópia do `"$recycleBinPath/<pôvodná cesta>"` (filesDir appky), originál zmaže volajúci | `ensureBackgroundThread`; `PcDeleter` vo vlákne servera | `copyRecursively`; čas pri `keepLastModified` | **nie, zámerne** (cesta v Koši je súkromná, nie je v MediaStore; tváre majú čakať na pôvodnej ceste) |
| 10 | Obnoviť z Koša | `restoreRecycleBinPaths` (aj `CompareTrash`); `PcDeleter.restore` → `restoreOne` | pôvodná cesta; obsadená → `getAlternativeFile` / `AltName.free`; nezapisovateľná → Obrázky | pozadie | kópia streamom; čas pri `keepLastModified` | áno, **len keď cieľ ≠ pôvodná cesta** |
| 11 | Vysypať Kôš | `emptyTheRecycleBin` → `deleteRecycleBinCopies`; staré položky v `MainActivity` (~2648) | – | pozadie | – | netýka sa; tváre ostanú na pôvodnej ceste, mená tiež |
| 12 | Zmazať natrvalo | `deleteFiles`, `tryDeleteFileDirItem`, `deleteDBPath` | – | – | – | netýka sa |
| 13 | Otočiť | `saveRotatedImageToFile`, `tryRotateByExif` → `FaceRotation.onRotated` | rovnaká cesta | pozadie (`runOffMain`) | `fileRotatedSuccessfully` vráti pôvodný čas pri `keepLastModified`; veľkosť pri EXIF otočení JPEG často rovnaká | netýka sa (časť 4c) |
| 14 | Uložiť ako / editor | `saveRotatedImageToFile` (iná cesta) → `onRewritten(new)`; `EditActivity.saveBitmapToFile` → `onRewritten(file)` | nový súbor, originál ostáva; alebo prepis existujúceho | pozadie | nový obsah | netýka sa (nález 4) |
| 15 | Server pre PC | `PcDeleter.delete` (9), `PcDeleter.restore` (10), `ServerUpload` (nový súbor do „Galéria" cez MediaStore) | – / pri obnove áno | vlákno servera | – | len obnova (10) |
| 16 | Prepojený telefón | `BundleReceiver.save` (nový súbor do „Galéria", tváre cez `BundleApplier` s `allows`) | – | vlákno príjmu | – | netýka sa; fotky používateľa nemaže ani nepresúva (grep `delete`, `renameTo` vo `family/`) |
| 17 | Sféra | `SphereStitchService` → `publishMediaStore` / `Pictures/Sfera` | nový súbor | služba | – | netýka sa |

Poznámky k tabuľke:
- Riadok 4: commons volá callback aj pri čiastočnom úspechu (`copySucceeded` s `copiedAll = false`, z bajtkódu).
  Preto stráž v `followMoves` na disku, nie dôvera volajúcemu.
- Riadok 4, voľba miesta háčika: (a) `updateDBMediaPath` + nové volanie v `DirectoryAdapter.copyMoveTo`;
  alebo (b) jeden obal v `tryCopyMoveFilesTo` (všetci štyria volajúci), ktorý pred dialógom uloží stat
  zdrojov a po callbacku porovná veľkosť. (b) chytí aj konflikt „ponechať obe" bez riadku `content_keys`.
  Rozhodnutie v `decisions_needed`.
- Riadok 9: presun **do** Koša nesmie ísť za súborom. `allows` cestu v Koši pustí (nie je zamknutá ani
  vylúčená), úlohy by ju spracovali a Ľudia by ukázali tváre zmazanej fotky.
- Po presunoch volajúci volajú `fixDateTaken(newPaths)`, ktorý číta EXIF presunutých súborov aj v zámku.
  To nie sú tváre; len zapisujem pre úplnosť (mimo línie).

## 4. R12 – preverenie (skepticky)

### (a) Čo je uložené pre starú cestu

- `content_keys` (family.db, `family/FamilyEntities.kt`): `path` (PK), `size`, `mtime`, `content_key`,
  `computed_at`. Zapisuje len `ContentKeyStore.keyFor` (UPSERT).
- `mtime` = `File.lastModified()` v ms v čase výpočtu kľúča. Presnosť závisí od súborového systému: vnútorné
  úložisko cez FUSE ms (neoverené), FAT/exFAT na SD kartách 2 s / 10 ms (neoverené). Presun medzi úložiskami
  preto čas zaokrúhli a R12 nesadne (bezpečný smer: čaká).
- Riadok môže byť zastaraný: ak sa súbor zmenil a presunul skôr, než `precomputeKeys` stihol prepočet. Vtedy
  trojica nesadne (bezpečný smer).
- Mazanie riadku: len `FaceRelinker.apply` po `Move` (`forget(old)`) a `FaceRotation.forgetCaches`
  (`rotateFaces`, `onRewritten`). Nič iné (grep `forget(`, `DELETE FROM content_keys`). Po `onRewritten`
  riadok chýba, kým ho niečo nedopočíta (nález 4) → R12 aj kľúčový prechod sú pre takú fotku slepé.

### (b) Čo vie MediaStore

- Zámok aj vylúčenie sú len nastavenia appky (`Config.addFolderProtection`, `excludedFolders`; súbory ani
  `.nomedia` sa nemenia – overené v `DirectoryAdapter`). MediaStore tieto súbory pozná ako hocijaké iné.
- Skrytý súbor (bodka) a priečinok s `.nomedia`: Android 11+ ich do MediaStore nedáva (neoverené, správanie
  OS; komentár pri `RelinkData.hiddenTwin` to predpokladá). Dnešný relinker ich nájde len ako dvojičku
  v tom istom priečinku. Súbor presunutý správcom súborov do `.nomedia` priečinka nenájde ani dnes.
- Oneskorenie: presun cez FUSE (appky na Androide 11+) a cez MTP MediaProvider zapíše hneď; zápis mimo FUSE
  (root, adb) až po skenovaní. Neoverené. R12 pri neskorom MediaStore len čaká na ďalší beh.
- `MediaStore.SIZE` môže byť zastaraný (`readImages` preto berie aj NULL a rozhoduje stat).
  `DATE_MODIFIED` je v sekundách, na zhodu s `content_keys.mtime` (ms) nestačí → stat kandidáta treba.
- Vypisovať priečinky netreba: pre zamknuté a vylúčené stačí MediaStore (`DATA`, `SIZE`) + porovnanie názvu
  + stat len tých kandidátov, ktorým sedí názov a veľkosť. Výpis priečinka (metadáta) by bol potrebný len
  pre skryté a `.nomedia` cieľe – tie však dnes podľa `IndexScope.allows` nie sú mimo rozsahu (časť 6).

### (c) Kde trojica zlyhá

**Prípad 1 – dva rôzne súbory, rovnaká trojica, zlé rámčeky (našiel som):**
1. Fotka `DCIM/X.jpg` s pomenovanými tvárami. Používateľ ju v appke skopíruje do zamknutého `Súkromné/`
   (commons `CopyMoveTask`, `keepLastModified` predvolene zapnuté → rovnaký názov, veľkosť aj čas v ms).
2. Potom `DCIM/X.jpg` otočí (`tryRotateByExif` → `saveImageRotation` mení len EXIF tag, veľkosť JPEG sa
   spravidla nezmení – neoverené; `fileRotatedSuccessfully` vráti pôvodný čas). `FaceRotation.rotateFaces`
   otočí rámčeky v DB a zapíše nový kľúč s **rovnakou** veľkosťou a časom.
3. Potom `DCIM/X.jpg` zmaže (Kôš alebo natrvalo).
4. Stará cesta chýba, trojica (X.jpg, veľkosť, čas) sedí na neotočenú kópiu v zámku, kandidát je jediný.
   R12 preklopí mená na kópiu. Rámčeky sú otočené o 90° voči kópii. Kľúčový prechod by to nespojil (iný kľúč).
Rovnaký vzor nastane pri každej úprave „na mieste", ktorá zachová veľkosť a čas (iné appky, neoverené).

**Prípad 2 – zmazanie do Koša nie je presun:** kópia v zámku + originál do Koša → R12 preklopí mená na kópiu
a presunie aj značku `indexed_photos`. Po obnove z Koša je originál nespracovaný → indexer ho deteguje
nanovo (nepomenované duplikáty), mená ostanú na kópii v zámku. Kľúčový prechod to dnes robí rovnako s kópiou
v rozsahu, ale R12 by to rozšíril na zámok. Riešenie: R12 vynechá starú cestu, ktorej kópia je v Koši
(`File(recycleBinPath, old).exists()` – stat vlastného súboru appky).

**Prípad 3 – nespoľahlivý rozsah:** pri `!scope.reliable` je `allows = false` pre všetko. Kľúčový prechod by
neuvidel žiadneho kandidáta a R12 by párovala podľa metadát celú knižnicu. R12 musí bežať len pri `reliable`.

**Rámčeky bez čítania rozmerov** sa pokazia len v prípade 1 (iný obsah). Pre bajtovo rovnaký súbor nie.

### (d) Dá sa nesprávna zhoda po návrate do rozsahu zistiť a napraviť?

- Dnes nie. Relinker skúma len chýbajúce cesty; nová cesta existuje, nikto ju neoverí.
- Keby R12 prenieslo kľúč (`Carry`), `precomputeKeys` by ho nikdy neprepočítal (veľkosť a čas sedia) →
  nesprávny kľúč natrvalo. To ohrozuje aj Prepojený telefón (`FamilyFaces.findFace` páruje podľa kľúča).
- Dá sa, ak R12 kľúč **neprenesie** (`NewKey.Verify`): riadok starej cesty ostane, pár sa zapíše do prefs
  (napr. `faces_relink_unverified`, „stará\u0000nová\u0000id,id"). Na začiatku `relink`: pre pár, ktorého
  nová cesta je už v rozsahu, `keyFor(new)` (smie, je v rozsahu) a porovnať so `content_keys[old]`:
  - rovnaký → `forget(old)`, pár preč;
  - iný → vrátiť: v transakcii `relinkPath(new, old, storeId)` a značku `indexed_photos` späť, len ak sú na novej
    ceste presne uložené id; pár do `faces_relink_rejected` (inak by ho R12 po ďalšom zamknutí zopakovalo);
  - riadok starej cesty chýba alebo používateľ fotku medzitým upravil (`FaceRotation` na novej ceste) → prijať.
- Kým zámok trvá, nesprávna zhoda nie je vidno (tváre v zámku sa neukazujú, úlohy ich podľa Z1 nečítajú).
  Po zrušení zámku do najbližšieho `TASK_FACES` môžu Ľudia ukázať zlý výrez tejto tváre. Návrat do „sivej"
  osoby po oprave = stav náhradného plánu. Nič sa nestratí.

### (e) Kópia (nie presun) do zámku

- Originál ostal: nič sa nedeje (stará cesta nechýba). Kópia v zámku nemá tváre. Po zrušení zámku ju indexer
  spracuje ako novú fotku (nepomenované tváre) – dnes rovnako pre každú kópiu.
- Originál neskôr zmazaný natrvalo: R12 preklopí mená na kópiu v zámku (ak sedí trojica; pri
  `keepLastModified` áno). Osoba celá v zámku sa skryje. To isté dnes robí kľúčový prechod s kópiou v rozsahu.
- Originál zmazaný do Koša: pozri prípad 2 – R12 nemá ísť ďalej.

### Záver k R12

**R12 upraviť:** ponechať zhodu názov + veľkosť + čas len pri spoľahlivom rozsahu, bez kópie starej cesty
v Koši, s jednoznačnosťou rátanou cez všetkých kandidátov s rovnakou trojicou (v rozsahu aj mimo) a bez vlastného
kľúča kandidáta odlišného od starého, a nový kľúč neprenášať, ale overiť a pri nezhode vrátiť po návrate do
rozsahu (`NewKey.Verify`); ak to vedúci považuje za priveľa, R12 padá a platí náhradný plán.

Pre zadanie kroku 2 (R12 ako druhý prechod v `relinkMissing`):
- vstup: chýbajúce cesty, pre ktoré kľúčový prechod nenašiel **žiadneho** kandidáta s rovnakým kľúčom;
- `RelinkPlanner.Missing` potrebuje aj `mtime` (z `ContentKeyEntity`); nová čistá funkcia napr.
  `RelinkPlanner.planByMeta(missing, candidates)` s testami v `RelinkPlannerTest`;
- kandidáti: tie isté riadky `queryImagesWithSize`, rovnaký názov súboru, potom stat (`isFile`, `length`,
  `lastModified`); kandidát mimo rozsahu sa **nikdy** nečíta (`keyFor` ani `rawGeometry`);
- zápis: `apply(..., NewKey.Verify, mayTransfer = false)`.

## 5. Nálezy 4, 5 a N11 – presné miesta a najmenšie zmeny

### Nález 4 – `faces/FaceRotation.kt`

- `onRewritten`: `forgetCaches(app, path)` (`ContentKeyStore.forget`, `FaceCropLoader.invalidate`,
  `FaceContextLoader.invalidate`) → `getFaceCountForPath` → pri `> 0` `FaceRefreshQueue.add`. Kľúč sa
  nepočíta. `rotateFaces` ho na konci počíta (`ContentKeyStore(...).keyFor(path)` v `try`).
- Volajúci: `extensions/Activity.kt` `saveRotatedImageToFile` (vetva „Uložiť ako" cez existujúci súbor, po
  `fileRotatedSuccessfully`, teda čas je už konečný) a `EditActivity.saveBitmapToFile` (po `writeExif`).
  Súbor je pri volaní dopísaný. Obe volania idú cez `runOffMain`.
- Zmena: v `onRewritten` po `forgetCaches` a pri `faceCount > 0` najprv `keyFor(path)` (v `try`), potom
  `FaceRefreshQueue.add`. Pri fotke bez tvárí kľúč netreba (nový súbor z editora by zbytočne pribudol).
  Ak sa výpočet vytiahne do spoločnej pomocnej funkcie, statický test (nález 4) musí hľadať jej meno
  v `onRewritten` aj `rotateFaces`, nie len `keyFor(`.

### Nález 5 – fronta po otočení pri `Outcome.MOVED`

- Miesto: `FaceRelinker.apply`, vetva `is RelinkPlanner.Action.Move`, po `move(...) == true`
  (vedľa `keys.forget` / `keys.keyFor`). Rovnako v novej ceste R11/R12, keďže idú cez `apply`.
- `faces/FaceRefreshQueue.kt`: `update` je súkromná. Pridať
  `fun rename(context, oldPath, newPath)` = `update(app) { it.remove(oldPath) && it.add(newPath) }`.
  Prefs, nie Room. Netreba `processAsync` (relinker ho volá na konci; R11 ho môže zavolať tiež).
- Súbeh: bežiaci `processAsync` mohol vziať zoznam ešte so starou cestou; `refreshAll` ju vyhodnotí ako
  „neexistuje = vybavené" a `removeAll(done)` ju zmaže. Ak `rename` prebehne pred `removeAll`, nová cesta
  ostane; ak po ňom, `rename` nič nenájde a položka sa stratí. Okno je krátke (dve úlohy na pozadí naraz).
  Dôsledok straty = dnešný stav (nesprávne rámčeky). Ak to má byť tesné: v `refreshAll` brať chýbajúcu
  cestu za vybavenú len vtedy, keď na nej už nie sú tváre (`getFaceCountForPath == 0`). Rozhodnutie nižšie.

### N11 – `face_meta_pass_at` po `Move`

- `FaceMetaBackfill.isPending` = `passAt == 0 || countNewNeedingMeta(passAt) > 0`; dotaz ráta len tváre
  s `detected_at > passAt`. `Move` `detected_at` nemení. `runAll` cestu bez súboru preskočí (`File.isFile`)
  a na konci zapíše `passAt`. Presunutá fotka s chýbajúcimi údajmi tak vypadne zo sledovania.
- Miesto: `FaceRelinker.apply`, vetva `Move`, po úspechu. Podmienka nad `oldFaces` (sú v pamäti):
  `quality == null || takenAt == null || boxSpace == FaceBoxSpace.UNKNOWN` (zhodné s `countNewNeedingMeta`)
  **a** nová cesta je v rozsahu (inak ju pokryje R5/`face_meta_skipped` a N15 a beh by bol zbytočný).
- Zmena: `FaceMetaBackfill` dostane `fun markPending(context)` = `putLong(KEY_PASS_AT, 0L)` (kľúč je súkromný).
- Súbeh: ak `FaceMetaBackfill.run` práve beží, na konci zapíše `passAt = startedAt` a nulu prepíše.
  Najmenšia oprava: `run` si na začiatku zapamätá pôvodnú hodnotu a na konci zapíše len vtedy, keď sa
  medzitým nezmenila (pod zámkom objektu). Inak N11 v súbehu nefunguje.
- Cena: `passAt = 0` spustí pri nabíjaní celý prechod (N15). Pri dokončenom E1 sa podmienka splní zriedka.

## 6. Rozpory a nejasnosti v podkladoch

- **Z1 vs. kód:** Z1 hovorí, že mimo rozsahu je aj „skrytá fotka, priečinok s `.nomedia`". `IndexScope.allows`
  → `VisibilityRules.allows` skrytie nerieši (komentár v `faces/IndexScope.kt`, test
  `scopeForIndexingIgnoresHidden…`). Ak platí kód: skryté sa spracúvajú ako dnes, `hiddenTwin` ide cez kľúč,
  R11 pre skrytie (riadok 3) je len zrýchlenie. Ak platí Z1: treba zmeniť `allows` (dotkne sa aj OCR, CLIP,
  polohy – `keepAllowed` by zmazal ich indexy skrytých fotiek) a skrytá dvojička by potrebovala R12 cez stat.
- **R11 „jedno miesto `updateDBMediaPath`"** nestačí (časť 3, riadky 4, 6, 10). Hromadné premenovania
  (riadky 2, 7) nepokryje nič, ani R12 (mení sa názov).
- **R11 „bez výpočtu kľúča"**: pri `Carry` sa kľúč prenesie. Ak stará cesta riadok nemá (napr. po
  `onRewritten` pred opravou nálezu 4), nová cesta ho nedostane, kým nie je v rozsahu. Po návrate do rozsahu ho
  dopočíta `precomputeKeys`. Mená sú už presunuté, takže to nevadí.

## 7. Neoverené

- Správanie commons mimo bajtkódu, ktorý som čítal: presný priebeh `renameFile` na Androide 11+ (MediaStore
  vs. `File.renameTo`) a či zachová čas; `CopyMoveTask` pri konflikte názvov.
- Či `File.setLastModified` cez FUSE uspeje pre cudzie súbory (od toho závisí `keepLastModified` aj R12).
- MediaStore: skryté a `.nomedia` súbory na Androide 11+, oneskorenie po presune cez FUSE, MTP a mimo FUSE,
  či premenovanie priečinka prepíše cesty detí.
- Presnosť `lastModified` na vnútornom úložisku a SD karte telefónov Lukáša.
- Či EXIF otočenie JPEG (`saveImageRotation`) naozaj zachová veľkosť súboru (prípad 1 v 4c). Komentár
  v `FaceRotation` („veľkosť/mtime často nie") to podporuje, telefón nie.
- Či commons volá callback presunu aj pri čiastočnom zlyhaní – z bajtkódu sa zdá, že áno.
- Telefón: nič.
