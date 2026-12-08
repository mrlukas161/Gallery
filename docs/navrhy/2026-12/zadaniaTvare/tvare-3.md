# Línia „Tváre a zamknuté priečinky" – krok 3 z 8: presun a premenovanie v appke (R11)
Kľúč línie: `tvare` · vetva: `tvare-zamok` · pracovná kópia:
<scratchpad>/wt69/tvare (vytvoril ju krok 1).

## Cieľ
Keď appka sama presunie, premenuje, skryje, odkryje alebo obnoví z Koša fotku, alebo premenuje priečinok,
záznamy tvárí idú za súborom hneď a len v databázach. Súbor sa nečíta, lebo appka vie, že je to ten istý súbor.
Platí pre každú cestu, aj do zamknutého a vylúčeného priečinka: osoba s fotkami presunutými do zámku sa tak
neukáže sivo, ale ostane skrytá, a po zrušení zámku sa vráti s menom (R11, Z2).

## Podklady na prečítanie
Cesty sú v <scratchpad>/.
1. `zadania69/SPOLOCNE.md` a `zadaniaTvare/SPOLOCNE.md` (dodatok línie; pri rozdiele platí dodatok).
2. `zadaniaTvare/zmluva.md` – 3.1, 3.2, 3.6 bod 13, 3.8, celý oddiel 5 (5.2–5.4), 9. Mená odtiaľ nemeň.
3. `diag/tvare-zamok/rozhodnutia-veduceho.md` – Z1, Z2, R11, oddiel 9 (P1, P3, P4, P5 a posledný odsek),
   oddiel 10 (O3, O7), oddiel 11 (T1, T2, T5, T6, T7, T9, T11, T12).
4. `zadaniaTvare/mapa-presuny.md` – 1.4, 1.5, 1.6, celá časť 2 a 3 (tabuľka 17 akcií). Časť 4 (R12) neplatí.
5. `diag/zamok-podpriecinky/rozhodnutia-veduceho.md` – D16 (premenovanie zamknutého priečinka presúva zámok).
Skratky: `K/` = `app/src/main/kotlin/org/fossify/gallery/`, `T/` = `app/src/test/kotlin/org/fossify/gallery/`.

## Východiskový stav
Overené na `rel-0.69` @ `6cde62900`; `extensions/Activity.kt`, `extensions/Context.kt`, `sync/PcDeleter.kt`,
`faces/` a `family/` sú zhodné s `fc9e04859` aj s `origin/ui069-e1a`. Línie E2a a E1a menia v adaptéroch a
aktivitách len mazanie a hlavnú obrazovku; funkcie nižšie nemenia (`git diff fc9e04859 origin/ui069-e1a`).
Z krokov 1 a 2 (mená podľa zmluvy):
- `IndexScope.reliable`, `ScopeWork.split`, `keysToCompute`, `passAtAfterRun`; statický test `FaceScope*`.
- `FaceRelinker.relink` s vlastným `IndexScope`; súkromné `apply(…, scope)` začína
  `if (!scope.allows(newPath)) return Outcome.SKIPPED`; pri `Move` po úspechu volá
  `FaceRefreshQueue.rename`, `keys.forget(old)`, `keys.keyFor(new)` a pri potrebe `FaceMetaBackfill.markPending`
  (podmienka `RelinkPlanner.needsMeta(oldFaces)` a `scope.allows(new)`).
- `FaceRefreshQueue.rename(context, oldPath, newPath)`, `FaceMetaBackfill.markPending(context)`.
- Medzistav po kroku 2: fotka presunutá do zámku sa nepreklopí, osoba je sivo. Tento krok to opraví pre všetky
  akcie v appke. Presun mimo appky ostáva známym obmedzením (dodatok, „Známe obmedzenia línie", bod 1). Línia
  sa zlučuje len celá (T2); tento krok nadväzuje hneď na krok 2.
- Línia „zámok" je v strome skôr (T11): D16 (zámok sa pri premenovaní priečinka presunie s ním) je v
  `DirectoryAdapter.renameDir`.
Kód, ktorý tento krok mení alebo volá:
- `K/extensions/Context.kt` `updateDBMediaPath(oldPath, newPath)`: mení len `mediaDB` a `favoritesDB`. Volajú ju
  (vždy z vlákna na pozadí): `ViewPagerActivity.renameFile`, `MediaAdapter.renameFile` (jedna fotka),
  `PhotoPathsAdapter.renameFile` (všetky po `RenameItemDialog`, callback len pri úspechu – mapa, bajtkód),
  `extensions/Activity.kt` `toggleFileVisibility` (AJ pri neúspešnom premenovaní) a `updateFavoritePaths`.
- `K/extensions/Activity.kt` `updateFavoritePaths(fileDirItems, destination)`: po PRESUNE skladá novú cestu ako
  `"$destination/${it.name}"` – pri konflikte „ponechať obe" je to cesta INÉHO súboru. Volajú ju
  `ViewPagerActivity.copyMoveTo`, `MediaAdapter.copyMoveTo`, `PhotoPathsAdapter` (presun výberu).
  `DirectoryAdapter.copyMoveTo` ju nevolá.
- `K/extensions/Activity.kt` `tryCopyMoveFilesTo(fileDirItems, isCopyOperation, callback)`: `PickDirectoryDialog`
  → `handleSAFDialog` → commons `copyMoveFilesTo(…, callback)`. Callback dostane len cieľový priečinok, raz na
  dávku, na UI vlákne, aj pri čiastočnom úspechu (mapa, bajtkód). Všetci štyria volajúci skladajú `FileDirItem`
  ako `FileDirItem(path, path.getFilenameFromPath())`, teda bez veľkosti.
- `K/extensions/Activity.kt` `restoreRecycleBinPaths(paths, callback)`: na pozadí; pôvodná cesta =
  `source.removePrefix(recycleBinPath)`; nezapisovateľný priečinok → Obrázky; obsadená cesta →
  `getAlternativeFile`; po kópii overí `File(source).length() == copiedSize`.
- `K/sync/PcDeleter.kt`, `object PcBin` (nie `PcDeleter`): `restore(context, items)` → súkromné
  `restoreOne(context, item)` vráti cieľ (`target` = pôvodný priečinok alebo Obrázky, `AltName.free`) alebo
  `null`. Beží vo vlákne servera. `list` už púšťa len `scope.allows(orig)`.
- `K/adapters/DirectoryAdapter.kt` `renameDir`: jeden priečinok po `handleLockedFolderOpening` →
  `RenameItemDialog` → `runOnUiThread` → `ensureBackgroundThread { directoryDB.updateDirectoryAfterRename … }`.
  Viac priečinkov → `RenameItemsDialog` (zamknuté s presnou zhodou cesty vynechá, cesty nevracia).

## Body práce
1. **Príprava.** `git -C <kópia> fetch origin`. Ak sa `origin/rel-0.69` pohol, neprebázuj; napíš to.
   Over, že v strome je D16 (prenos zámku v `DirectoryAdapter.renameDir`, T11). Výsledok zapíš (bod 7).

2. **Čistá logika** – `K/faces/RelinkPlanner.kt` (zmluva 5.2; O3, T6, T7, T12):
   - `enum class MoveOrigin { RENAME, FOLDER_RENAME, MOVE }` a `data class MovedFile(val old: String,
     val new: String, val origin: MoveOrigin, val sizeBefore: Long? = null, val mtimeBefore: Long? = null)`.
     `sizeBefore` a `mtimeBefore` = jeden stat ZDROJA pred presunom (T7).
   - `data class MoveFacts(val oldExists: Boolean, val newIsFile: Boolean, val newLength: Long,
     val newMtime: Long, val oldHasFaces: Boolean, val keySize: Long?, val keyMtime: Long?)` – `keySize` a
     `keyMtime` sú `size` a `mtime` riadku `content_keys` starej cesty (alebo `null`).
   - `fun acceptKnownMove(move: MovedFile, facts: MoveFacts): Boolean` – `true` len keď platí všetko:
     `old != new`, `!oldExists`, `newIsFile`, `oldHasFaces`, a veľkosť:
     `sizeBefore != null` → `newLength == sizeBefore`; inak `keySize != null` → `newLength == keySize`;
     inak len pri `origin != MOVE`. Pri `RENAME` a `FOLDER_RENAME` (vlastné premenovanie na tom istom úložisku)
     je pár presný z povahy veci (O3, T6). `MOVE` bez merania a bez riadku `content_keys` sa NENASLEDUJE.
   - `fun carryKey(move: MovedFile, facts: MoveFacts): Boolean` (T7 – platnosť riadku sa overuje voči ZDROJU):
     1. `keySize == null || keyMtime == null` → `false`;
     2. `sizeBefore != null && mtimeBefore != null` → `keySize == sizeBefore && keyMtime == mtimeBefore &&
        newLength == sizeBefore` (čas cieľa sa neporovnáva: karta ho zaokrúhli, iné úložisko ho zmení);
     3. inak pri `origin != MOVE` → `keySize == newLength && keyMtime == newMtime`;
     4. inak `false`.
   - `fun folderPairs(oldDir: String, newDir: String, paths: Collection<String>): List<MovedFile>` – oba
     priečinky bez koncovej `/`; prázdny `oldDir` (koreň) alebo `oldDir == newDir` → prázdny zoznam; cesty
     s predponou `"$oldDir/"` (aj podpriečinky) → `MovedFile(p, newDir + p.removePrefix(oldDir), FOLDER_RENAME)`.
     `"/a/bc/x"` nie je pod `"/a/b"`. Poradie vstupu ostáva.
   - `fun needsMeta(...)` z kroku 2 sa nemení.
   - `fun movesInto(sources: List<String>, destination: String, exists: (String) -> Boolean,
     sizeOf: (String) -> Long?, mtimeOf: (String) -> Long?): List<MovedFile>` – plán presunu PRED presunom
     (T12, P3: cesta sa nikdy neháda). Cieľ = `destination.trimEnd('/') + "/" + meno súboru zo zdroja`.
     Pár vznikne len vtedy, keď:
     1. zdroj sa nerovná cieľu;
     2. cieľ je v dávke jedinečný (porovnanie `lowercase()` – úložisko telefónu nerozlišuje veľkosť písmen).
        `DirectoryAdapter.copyMoveTo` berie súbory z VIACERÝCH priečinkov a mená ako `IMG_0001.jpg` sa
        opakujú. Pri kolízii sa vynechajú VŠETKY kolidujúce zdroje, nie len druhý;
     3. cieľ pred presunom neexistoval (`exists`).
     Inak `MovedFile(src, cieľ, MOVE, sizeOf(src), mtimeOf(src))`. Podmienku (c) z T12 („po presune cieľ
     existuje a má `length == sizeBefore`") stráži `acceptKnownMove` vo `followMoves`. `exists`, `sizeOf` a
     `mtimeOf` najviac raz na zdroj; pre zdroj vynechaný podľa 1. alebo 2. sa nevolajú. Kolidujúce páry dobehne
     bežný relinker podľa kľúča v rozsahu; v zámku ostanú sivo (dodatok, „Známe obmedzenia línie", bod 1).

3. **Spoločná cesta zápisu** – `K/faces/FaceRelinker.kt` (zmluva 5.2):
   - `private sealed interface NewKey { object Compute : NewKey; data class Carry(val row: ContentKeyEntity?) :
     NewKey }` a `apply(…, newKey: NewKey, mayTransfer: Boolean, scope: IndexScope)`. `apply` potrebuje aj
     `ContentKeyDao` (zápis riadku pri `Carry`); `ContentKeyStore` nerozširuj.
   - Začiatok `apply`: `if (newKey is NewKey.Compute && !scope.allows(newPath)) return SKIPPED`
     (statická kontrola z kroku 2 – `scope.allows(` pred `keyFor(` a `transferAssignments(` – musí prejsť ďalej).
   - `Move` po úspešnom `move`: `FaceRefreshQueue.rename` (ako v kroku 2), potom kľúč:
     `Compute` → ako dnes `forget(old)` a `keyFor(new)`;
     `Carry(row)` → keď `row != null && RelinkPlanner.carryKey(move, facts)`,
     `keyDao.upsert(row.copy(path = newPath, size = facts.newLength, mtime = facts.newMtime))` – `content_key`
     aj `computed_at` ostávajú (O7), stat je NOVÉHO súboru (T7). Inak sa nový riadok nevytvorí. Potom
     `forget(old)`. Súbor sa NEČÍTA. `apply` preto potrebuje aj `MovedFile` a `MoveFacts` (súkromné parametre
     alebo pole `Carry`; voľba je tvoja, napíš ju).
     Bez preneseného riadku kľúč v rozsahu dopočíta `precomputeKeys`. Mimo rozsahu fotka ostane bez kľúča – známe
     obmedzenie (dodatok, „Známe obmedzenia línie", bod 2). Potom `markPending` ako v kroku 2 (len pri
     `scope.allows(new)`).
   - `Transfer`: `!mayTransfer || !scope.allows(newPath)` → `SKIPPED` bez zápisu (ani `faces_relink_transferred`).
     Inak ako dnes.
   - `relinkMissing` volá `apply(…, NewKey.Compute, mayTransfer = true, scope)` – správanie bez zmeny.
   - `private val applyLock = Any()`: každé volanie `apply` (z `relinkMissing` aj z R11) ide cez
     `synchronized(applyLock)`. Nie okolo `precomputeKeys`.

4. **Vstupy R11** – `K/faces/FaceRelinker.kt`:
   - `fun followMoves(context: Context, moves: List<RelinkPlanner.MovedFile>)`: prázdny zoznam → nič. Na
     hlavnom vlákne sa prácu presunie na pozadie (`ensureBackgroundThread`, rovnako ako
     `FaceRotation.runOffMain`), inak beží hneď. Nikdy nevyhodí výnimku: celé telo v `try`, každý pár vo
     vlastnom `try`. Vlastný `val scope = IndexScope(app)` (v súkromnom pomocníkovi alebo priamo).
     Pre každý pár: `row = keyDao.get(old)`, fakty (`File(old).exists()`, `File(new).isFile`, `length`,
     `lastModified`, `dao.getFaceCountForPath(old) > 0`, `row?.size`, `row?.mtime`) → `acceptKnownMove`; pri
     `false` nič. Pri `true`:
     `RelinkData.loadReferencedIds` raz na volanie (lenivo, až pri prvom prijatom páre),
     `Match(Missing(old, row?.size ?: length, row?.contentKey.orEmpty()), Candidate(new, length,
     row?.contentKey.orEmpty(), RelinkData.KEEP_STORE_ID))` a `apply(…, NewKey.Carry(row), mayTransfer = false,
     scope)`. Kľúč kandidáta `apply` nepoužíva. `Move` funguje aj pre cestu mimo rozsahu (Z1 dovoľuje zmenu
     ciest v DB). `faces_relink_transferred` sa nepíše. `processAsync` sa nevolá (žiadny nový spúšťač).
   - Idempotencia: druhé volanie pre ten istý pár nič nespraví (`oldHasFaces` = false alebo `oldExists`).
   - Súbeh s relinkerom úlohy tvárí: `applyLock` + kontrola v `move` (tváre na novej ceste) + `apply` číta
     `oldFaces` znova pod zámkom → druhý dostane `SKIPPED`.
   - `fun followFolderRename(context: Context, oldDir: String, newDir: String)`: tiež mimo hlavného vlákna a
     bez výnimky; `dao.getPathsWithFaces()` → `RelinkPlanner.folderPairs` → `followMoves`.

5. **Miesta volania** (zmluva 5.3, P3, P4; všetko mimo hlavného vlákna, pri chybe ostane dnešný stav):
   1. `K/extensions/Context.kt` `updateDBMediaPath(oldPath, newPath, followFaces: Boolean = true)` – nový
      parameter (zmluva 5.3). Po zápise `mediaDB`/`favoritesDB` (aj keď ten zlyhá):
      `if (followFaces) FaceRelinker.followMoves(this, listOf(MovedFile(oldPath, newPath, RENAME)))`.
      Pokryje premenovanie jednej fotky (3 miesta) a skrytie / odkrytie (`toggleFileVisibility`; pri
      neúspechu stará cesta existuje a `acceptKnownMove` pár odmietne).
   2. `K/extensions/Activity.kt` `updateFavoritePaths`: volá `updateDBMediaPath(it.path, newPath,
      followFaces = false)`. Dôvod: jej cesta je pri konflikte uhádnutá a bez zmeranej veľkosti; presun
      nasleduje len obal z bodu 3. Bez toho by ten istý presun išiel do `followMoves` dvakrát a druhé volanie
      by mohlo preklopiť mená na iný súbor s rovnakým menom.
   3. `K/extensions/Activity.kt` `tryCopyMoveFilesTo`: pri `!isCopyOperation`, po výbere priečinka a SAF a PRED
      `copyMoveFilesTo`: `val planned = RelinkPlanner.movesInto(fileDirItems.map { it.path }, destination,
      { File(it).exists() }, { File(it).takeIf { f -> f.isFile }?.length() },
      { File(it).takeIf { f -> f.isFile }?.lastModified() })`. Callback obaľ: najprv pôvodný
      `callback(dest)`, potom, keď `planned` nie je prázdny a `dest.trimEnd('/') == destination.trimEnd('/')`,
      `FaceRelinker.followMoves(applicationContext, planned)` (presunie sa na pozadie sám). Pri kópii sa nič
      nemení. Stat (3 na súbor) beží na UI vlákne tesne pred presunom; `DirectoryAdapter.copyMoveTo` už dnes
      statuje každý súbor na UI vlákne (`listFiles`, `isDirectory`). Pokryje všetkých štyroch volajúcich vrátane
      `DirectoryAdapter.copyMoveTo`.
   4. `K/extensions/Activity.kt` `restoreRecycleBinPaths`: pôvodnú cestu a `File(source).lastModified()` si
      zapamätaj PRED kópiou. Po overenej kópii (`File(source).length() == copiedSize`) a len keď
      `destination != pôvodná` pridaj `MovedFile(pôvodná, destination, MOVE, copiedSize, mtimeKoša)`. Po
      slučke, pred `runOnUiThread { callback() }`, `FaceRelinker.followMoves(applicationContext, páry)` (P4).
      Obnova na pôvodnú cestu = nič. Funkcia má predčasné `return@ensureBackgroundThread` (SAF dialóg); pred každým zavolaj `followMoves` s doteraz
      zozbieranými pármi (tie fotky sú už obnovené).
   5. `K/sync/PcDeleter.kt` `PcBin.restore` (T5): pred `restoreOne` zapamätaj `item.binFile.lastModified()`;
      pri `dest != null && dest != item.origPath` pridaj `MovedFile(item.origPath, dest, MOVE, item.size,
      mtimeKoša)`; po slučke `FaceRelinker.followMoves(context, páry)` (P4). `restoreOne` sa nemení.
      Či presun do Koša (appka aj Server pre PC) zachová čas súboru, je neoverené; keď nie, `carryKey` riadok
      neprenesie (bod 2) a platí známe obmedzenie 2.
   6. `K/adapters/DirectoryAdapter.kt` `renameDir`, vetva jedného priečinka: na začiatku callbacku
      `RenameItemDialog` si ulož `val newPath = it` (vnorené lambdy). V existujúcom `ensureBackgroundThread`
      ako POSLEDNÝ príkaz (po `updateDirectoryAfterRename`, mimo jeho `try`, aby chyba adresára nezastavila
      tváre) `FaceRelinker.followFolderRename(activity, sourcePath, newPath)`.
      Poradie s D16 (je v strome, T11) je záväzné: zámok musí byť na novej ceste SKÔR, než tam prídu tváre.
      Inak by na chvíľu ležali v nezamknutom priečinku a úloha tvárí by ich mohla spracovať. Ak D16 zapisuje
      zámok vo vlákne na pozadí, `followFolderRename` ide za ním v tom istom vlákne.
   Presun DO Koša (`movePathsInRecycleBin`) sa NENASLEDUJE: cesta v Koši je súkromná, `allows` by ju pustil a
   Ľudia by ukázali tváre zmazanej fotky. Tváre čakajú na pôvodnej ceste.

6. **Statický test** (`T/conventions/FaceScopeInventory.kt`, `FaceScopeStaticTest.kt`, zmluva 3.6 bod 13 a 5.4):
   - `KNOWN_GAPS`: krok 3 žiadnu medzeru nezatvára; `KNOWN_GAPS_CAP` sa nemení.
   - Inventár (zmluva 3.2, T9): analyzátor pridá do inventára funkcie v `SCANNED`, ktoré volajú
     `followMoves(` (vstupy, ktoré menia cesty tvárí). Samotest: funkcia s `followMoves(` bez záznamu →
     hlásenie.
   - `ENTRIES`: `FaceRelinker.followMoves` a `FaceRelinker.followFolderRename` – obe `GATED` (T9; musia byť OK:
     `apply` je brána, `followFolderRename` volá len `followMoves`).
   - `TASK_ENTRIES` (zmluva 3.8): `FaceRelinker.followMoves` – `FaceRelinker.followMoves(` –
     `extensions/Activity.kt`, `extensions/Context.kt`, `sync/PcDeleter.kt`;
     `FaceRelinker.followFolderRename` – `FaceRelinker.followFolderRename(` – `adapters/DirectoryAdapter.kt`.
   - `MOVE_SITES` (súbor, funkcia → povinný text v tele): `extensions/Context.kt` `updateDBMediaPath`,
     `extensions/Activity.kt` `tryCopyMoveFilesTo` a `restoreRecycleBinPaths`, `sync/PcDeleter.kt` `restore` →
     `FaceRelinker.followMoves(`; `adapters/DirectoryAdapter.kt` `renameDir` → `FaceRelinker.followFolderRename(`.
     Navyše: telo `updateFavoritePaths` obsahuje `followFaces = false`; telo `tryCopyMoveFilesTo` obsahuje
     `RelinkPlanner.movesInto(`.
   - `MOVE_GAPS` (kľúč súbor + funkcia → dôvod; smie sa len zmenšovať): `adapters/MediaAdapter.kt` `renameFile`
     (P5: `RenameDialog` nevracia cesty), `adapters/DirectoryAdapter.kt` `renameDir` (P5: `RenameItemsDialog`
     nevracia cesty), `extensions/Activity.kt` `movePathsInRecycleBin` (zámerne: cesta v Koši je súkromná).
     Medzera, ktorej vzor (`RenameDialog(`, `RenameItemsDialog(`, telo funkcie) už neexistuje → „odstráň".
   - Každý výskyt `RenameDialog(` a `RenameItemsDialog(` v `K/` je vo funkcii z `MOVE_GAPS`.
   - T12, záložná stráž: telo `tryCopyMoveFilesTo` volá `RelinkPlanner.movesInto(` PRED `copyMoveFilesTo(`. Každý výskyt
     `RenameItemDialog(` je vo funkcii, ktorej telo obsahuje `updateDBMediaPath(` alebo
     `FaceRelinker.followFolderRename(`. `copyMoveFilesTo(` je v `K/` len v `tryCopyMoveFilesTo`. Nové miesto,
     kde appka mení cestu, tak test nepustí bez rozhodnutia.

7. **Koordinácia s líniou „zámok" (D16, T11).** Línia „zámok" je v strome skôr; over poradie z bodu 5.6 a
   napíš ho. Ak by D16 v strome nebol (nemá sa stať):
   zapíš do výsledku presné miesto (`DirectoryAdapter.renameDir`, vetva jedného priečinka, posledný príkaz
   v `ensureBackgroundThread`) a vetu pre zadanie `zamok-2`: „Prenos zámku zapíš pred volaním
   `FaceRelinker.followFolderRename`; volanie nepresúvaj ani nevynechávaj." Bez D16 je premenovanie zamknutého
   priečinka v appke dnešný stav (zámok ostane na starej ceste); tento krok to nezhoršuje.

## Čo krok vedome nepokrýva (do výsledku a do dokumentácie línie)
Formát: prípad – prečo – čo sa stane s menami.
- Hromadné premenovanie fotiek (`RenameDialog`) a priečinkov (`RenameItemsDialog`) – P5, dialógy knižnice
  nevracajú cesty – v rozsahu ich preklopí relinker podľa kľúča; v zámku ostanú na starých cestách
  v zamknutom priečinku, osoba je skrytá; po zrušení zámku ich preklopí relinker.
- Presun do Koša – cesta v Koši je súkromná – čakajú na pôvodnej ceste; po obnove sa vrátia.
- Presun s konfliktom (cieľ už existoval) – cesta sa nehádá (P3, T12) – v rozsahu relinker podľa kľúča; pri
  presune do zámku sivo do zrušenia zámku.
- Obnova z Koša na obsadenú pôvodnú cestu (`getAlternativeFile`, `AltName.free`) – stará cesta existuje (iný
  súbor) – ako dnes, ostanú na pôvodnej ceste.
- Presun bez zmeranej veľkosti a bez riadku `content_keys` – O3 – relinker podľa kľúča, keď je v rozsahu.
- Dva zdroje s rovnakým menom súboru v jednej dávke, aj líšiacim sa len veľkosťou písmen (T12) – cieľ sa nedá
  určiť – nepreklopí sa žiadny z nich; v rozsahu relinker podľa kľúča, pri presune do zámku sivo do zrušenia
  zámku.
- Fotka, ktorá pred presunom do zámku ešte nemala obsahový kľúč (rozpočet 300 na batérii) – nie je čo
  preniesť – mená sa preklopia; ak ju potom počas zámku niekto presunie zo zámku INOU appkou, relinker ju
  nenájde a mená ostanú na starej ceste (nestratia sa, samy sa nevrátia). Rovnaké riziko ako v kroku 2, bod 9.
- Prenos kľúča, keď sa čas zmeny pri presune zmenil (iné úložisko, karta) – POKRYTÉ, ak riadok platil pre
  zdroj (T7, `carryKey` bod 2): riadok sa prenesie so statom nového súboru. Keď riadok pre zdroj neplatil
  (zastaraný), neprenesie sa: v rozsahu ho dopočíta `precomputeKeys`, v zámku platí známe obmedzenie 2.
- Presun a premenovanie mimo appky (správca súborov, PC cez kábel) – P1, T1, R12 sa nerobí – sivo „fotky sa
  nenašli" do zrušenia zámku, potom relinker; nič sa nestratí (známe obmedzenie 1).
- Dva zápisy tej istej cesty (`/sdcard/…` a `/storage/emulated/0/…`) pri premenovaní priečinka – predpona
  nesedí – nič sa nepreklopí, ďalej relinker podľa kľúča (či appka zápisy mieša, je neoverené).

## Verdikt pre 17 akcií z mapy presunov (časť 3)
| # | Akcia | Verdikt |
|---|---|---|
| 1 | Premenovať 1 fotku (prehliadač, album, zoznam ciest) | pokryté: `updateDBMediaPath` (RENAME) |
| 2 | Premenovať viac fotiek | `MOVE_GAPS` `MediaAdapter.renameFile` (P5) |
| 3 | Skryť / odkryť fotku | pokryté: `updateDBMediaPath`; neúspech odmietne `acceptKnownMove` |
| 4 | Presunúť fotky (4 volajúci) | pokryté: `tryCopyMoveFilesTo` + `movesInto`; `updateFavoritePaths` nenasleduje |
| 5 | Kopírovať | netýka sa (stará cesta ostáva) |
| 6 | Premenovať 1 priečinok | pokryté: `renameDir` → `followFolderRename`, za D16 |
| 7 | Premenovať viac priečinkov | `MOVE_GAPS` `DirectoryAdapter.renameDir` (P5) |
| 8 | Skryť / odkryť priečinok | netýka sa (cesty sa nemenia, `.nomedia`) |
| 9 | Do Koša (appka aj Server pre PC) | `MOVE_GAPS` `movePathsInRecycleBin`, zámerne |
| 10 | Obnoviť z Koša | pokryté len pri inom cieli: `restoreRecycleBinPaths` (P4) |
| 11 | Vysypať Kôš | netýka sa |
| 12 | Zmazať natrvalo | netýka sa |
| 13 | Otočiť | netýka sa (`FaceRotation.rotateFaces`, kľúč hneď) |
| 14 | Uložiť ako / editor | netýka sa (nález 4 v kroku 2) |
| 15 | Server pre PC | obnova pokrytá: `PcBin.restore` (P4); mazanie = 9; nahratie = nový súbor |
| 16 | Prepojený telefón | netýka sa (nový súbor) |
| 17 | Sféra | netýka sa (nový súbor) |

## Čo NEMENIŤ
- `RelinkPlanner.plan`, `decide`, `FaceRelinker.move`, `transferAssignments` (po kroku 2),
  `IndexStatus.reallyMissingTester`.
  R11 robí len `Move`; `Transfer` nikdy (P3, posledný odsek oddielu 9).
- `movePathsInRecycleBin`, `emptyTheRecycleBin`, `PcBin.restoreOne`, `PcDeleter.delete`, commons dialógy.
- `IndexScope.allows`, `Visibility*` (mení línia zámkov), `FaceVisibility`, `PersonGrouper`.
- `bundle_inbox.applied_path` (alias pre prepojený telefón) – relinker ho nemení ani dnes.
- `RefreshFaces`, `FaceMetaBackfill` (okrem volania `markPending`), `FamilyFaces`, `FaceReembedV2`.
- Nič z R12 (P1). Žiadna nová úloha ani spúšťač; `followMoves` nevolá `processAsync`.
- Room entity, stĺpce, verzie; `app/schemas`. Žiadne nové texty.

## Testy
Každý test musí zlyhať, keď sa rozhodnutie, ktoré stráži, pokazí. V KDoc napíš, čo stráži.
- `T/faces/RelinkPlannerTest.kt`, `acceptKnownMove` (každý riadok len s jednou zmenou oproti platnému páru):
  - platný pár so `sizeBefore` → `true`; `old == new`, `oldExists`, `!newIsFile`, `!oldHasFaces` → `false`
    (stráži neúspešné skrytie a čiastočný presun);
  - `sizeBefore = 100`, `newLength = 90`, `keySize = 90` → `false` (meranie má prednosť pred riadkom kľúča);
  - bez `sizeBefore`, `keySize = 100`, `newLength = 90` → `false`; `newLength = 100` → `true`;
  - O3, T6: bez `sizeBefore` a bez `keySize` → `MOVE` `false`, `RENAME` `true`, `FOLDER_RENAME` `true`.
- `T/faces/RelinkPlannerTest.kt`, `carryKey` – tabuľkový test (T7), jeden riadok = jedna zmena:
  - presun s meraním, riadok = zdroj (`keySize == sizeBefore`, `keyMtime == mtimeBefore`), `newLength ==
    sizeBefore`, `newMtime == mtimeBefore` → `true`;
  - to isté, ale `newMtime` zaokrúhlený na 2 s (karta) alebo iný (iné úložisko) → `true`;
  - iná veľkosť riadku → `false`; iný čas riadku oproti zdroju (zastaraný riadok) → `false`;
  - `newLength != sizeBefore` (čiastočná kópia) → `false`;
  - bez riadku (`keySize = null`) → `false`;
  - `RENAME` bez merania, riadok = nový súbor → `true`; riadok s iným časom → `false`;
  - `MOVE` bez merania → `false` aj pri zhode s novým súborom.
- `T/faces/RelinkPlannerTest.kt`, `folderPairs`: priama fotka aj podpriečinok; `"/a/bc/x"` pre `"/a/b"` nie;
  koncová `/` v `oldDir` aj `newDir`; `oldDir = "/"` a `oldDir == newDir` → prázdne; pôvod `FOLDER_RENAME`.
- `T/faces/RelinkPlannerTest.kt`, `movesInto` (T12, tri povinné prípady sú označené *):
  - *cieľ existoval už pred presunom → vynechaný;
  - zdroj už v cieľovom priečinku → vynechaný; `sizeOf = null` → `sizeBefore = null`; `mtimeOf` sa prenesie do
    `mtimeBefore`; koncová `/` v `destination`; poradie; počítadlá `exists`, `sizeOf` a `mtimeOf` najviac raz
    na zdroj.
  *Dva zdroje s rovnakým menom z rôznych priečinkov: `/a/x.jpg`, `/b/x.jpg`, `/b/y.jpg` do `/c` → výsledok len
  `[/b/y.jpg → /c/y.jpg]` pri rovnakej aj pri rôznej veľkosti oboch `x.jpg`; *`/a/X.JPG` a `/b/x.jpg` → oba
  vynechané (veľkosť písmen);
  pre vynechané `x.jpg` sa `exists` ani `sizeOf` nezavolá. Stráži, že žiadny pár neukazuje na súbor iného
  zdroja (žiadny `Carry`, žiadny `acceptKnownMove`).
- `T/ui/FaceFollowMoveTest.kt` (Robolectric, len s `-Pui`; vzor zámku `AlbumExcludedSmokeTest`:
  `config.addFolderProtection(cesta, "hash", PROTECTION_PIN)`; skutočné JPEG cez `SmokeFixtures`; tváre,
  osoba a priradenie cez `FaceDao.insertFaces`, `PeopleDao.insertPerson`, `upsertAssignment`; riadok kľúča cez
  `contentKeyDao().upsert` so skutočnou veľkosťou a časom súboru; značka cez `FaceDao.insertIndexedPhoto`).
  `followMoves` volaj z iného vlákna (`Thread { … }.join()`), aby bežala hneď. Osobu zostav cez
  `PersonGrouper.confirmedPersons` z údajov DB a viditeľnosť over cez `FaceVisibility(app).filterPersons`
  (nová inštancia po každej zmene zámku).
  1. R11 + R10a (oddiel 5): fotka s menom v `Fotky/`, `File.renameTo` do zamknutého `Sukromne/`, `followMoves`
     s `MOVE` a `sizeBefore` → tváre na novej ceste s tými istými id, na starej žiadne, značka `indexed_photos`
     prešla, riadok kľúča na novej ceste s tým istým kľúčom; osoba sa NEUKÁŽE (`null`); po
     `removeFolderProtection` sa ukáže s menom a tvárou. Priradenie sa nezmenilo.
  2. Premenovanie zamknutého priečinka (oddiel 5): `Tajne/x.jpg` a `Tajne/sub/y.jpg`, zámok na novom
     `Tajne2` (ako po D16), `File.renameTo` priečinka, `followFolderRename` → obe fotky preklopené, osoba skrytá;
     po zrušení zámku viditeľná.
  3. Idempotencia: druhé `followMoves` s tým istým párom nezmení nič (id, cesty, riadky kľúča).
  4. Neúspešné skrytie: súbor sa nepremenoval (stará cesta existuje) → nič sa nezmenilo.
  5. Na novej ceste je tvár s priradením (rozhodnutie `Transfer`) → nič sa nezapísalo, prefs
     `faces_relink_transferred` sa nezmenili, tváre ostali na starej ceste.
  6. Prenos kľúča (T7): riadok kľúča starej cesty so skutočným statom; presun do zamknutého `Sukromne/`
     s `sizeBefore` a `mtimeBefore` zmeranými pred presunom; po presune `File.setLastModified` cieľa na inú
     hodnotu (ako na karte alebo inom úložisku) → tváre preklopené; riadok pre novú cestu EXISTUJE s pôvodným
     kľúčom a `computed_at`, `size` a `mtime` = nový súbor; riadok starej cesty je preč. Potom presun zo zámku
     INOU appkou (`File.renameTo` do `Fotky2/`, bez `followMoves`): čistý `RelinkPlanner.plan` pre
     `Missing(<cesta v zámku>, row.size, row.contentKey)` a kandidáta `Candidate(<Fotky2 cesta>, …,
     ContentKeyStore(…).keyFor(<Fotky2 cesta>), …)` vráti jednu zhodu (mená sa vrátia, súbor v zámku sa
     nečítal). Ak sa dá cez `AlbumExcludedSmokeTest.FakeMediaStore`, over to celým `FaceRelinker.relink`
     (tváre na `Fotky2/`); inak napíš do `not_verified`.
     Druhý prípad: riadok starej cesty má iný `mtime` než zdroj (zastaraný) → tváre preklopené, riadok pre
     novú cestu NEVZNIKNE (v zámku sa kľúč nepočíta), riadok starej cesty je preč.
  7. Fronta a dopĺňanie: stará cesta vo `faces_refresh_pending` → po presune je tam nová; tvár s
     `takenAt = null` presunutá do rozsahu → `face_meta_pass_at = 0`; presunutá do zámku → nezmenené.
  8. O3: `MOVE` bez `sizeBefore` a bez riadku kľúča → nič; `RENAME` bez oboch → preklopené.
- `T/conventions/FaceScopeStaticTest.kt`: kontroly z bodu 6; samotesty v `FaceScopeAnalyzerTest` pre
  `MOVE_SITES` (chýbajúce volanie → hlásenie) a `MOVE_GAPS` (medzera, ktorá už neexistuje → „odstráň";
  `RenameDialog(` mimo medzery → hlásenie).
- Testy z rozhodnutí, oddiel 5, ktoré pokrýva tento krok: „presun fotky s menom do zámku v appke" (1),
  „premenovanie zamknutého priečinka" (2), „otočenie v zámku, presun von" – fronta ide za fotkou (7).

## Overenie
Gradle len cez `<scratchpad>/tools/gw.sh`
na pozadí a blokujúce čakanie podľa SPOLOCNE.md. `<kópia>` = `…/wt69/tvare`.
1. Počas práce: `gw.sh <kópia> :app:compileFossDebugKotlin :app:testFossDebugUnitTest
   --tests 'org.fossify.gallery.faces.*' --tests 'org.fossify.gallery.conventions.*'`.
2. Robolectric: `gw.sh <kópia> :app:testFossDebugUnitTest -Pui --tests 'org.fossify.gallery.ui.FaceFollowMoveTest'
   --tests 'org.fossify.gallery.ui.FaceQueueMarkTest'`.
3. Na konci: `gw.sh <kópia> :app:testFossDebugUnitTest :app:detekt`.
4. `git -C <kópia> status --short app/schemas` – prázdny.
5. Commit po celkoch (napr. „R11: čistá logika", „R11: zápis a vstupy", „R11: miesta volania", „statický test
   presunov"), push `origin tvare-zamok`.

## Čo vrátiť
Podľa dodatku (`zadaniaTvare/SPOLOCNE.md`, posledný oddiel) a navyše:
- `known_gaps`: `KNOWN_GAPS` (strop bez zmeny) a `MOVE_GAPS` po kroku;
- `contract_deviations`: každé meno mimo zmluvy (všetky mená tohto zadania v zmluve 5.2 a 5.3 sú, T4); ako
  `apply` dostane `MovedFile` a `MoveFacts` (bod 3);
- stav D16 (bod 7);
- tabuľku 17 akcií s výsledkom po tebe a zoznam „čo krok nepokrýva" (ak sa niečo zmenilo, prečo);
- `found_outside`: `fixDateTaken` po presune číta EXIF presunutých fotiek aj v zamknutom priečinku (nie tváre);
- `not_verified`: commons `renameFile` na Androide 11+ (MediaStore alebo `File.renameTo`, zachová čas?); či
  presun do Koša zachová čas súboru (bod 5.4, 5.5); čo commons urobí pri kolízii mien v dávke; či
  commons volá callback presunu aj pri čiastočnom zlyhaní; `File.setLastModified` cez FUSE pri presune na iné
  úložisko; trvanie statu na UI vlákne pri presune tisícov fotiek; správanie na telefóne celkovo;
- `changelog`: „Keď fotku s menami presunieš, premenuješ alebo obnovíš z Koša v Galérii+, mená idú s ňou hneď,
  aj do zamknutého priečinka." a veta z T1 (dodatok, „Známe obmedzenia línie", bod 1): „Fotky presúvaj do
  zamknutého priečinka v Galérii+; po presune iným správcom súborov sa osoba ukáže sivo, kým zámok nezrušíš."
