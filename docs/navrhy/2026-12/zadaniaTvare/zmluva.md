# Línia „Tváre a zamknuté priečinky" – zmluva mien (kroky 1–8)

Záväzná pre všetky zadania `tvare-1.md` … `tvare-8.md`. Každé meno tu má krok, v ktorom vzniká, a kroky, ktoré
ho používajú. Programátor kroku meno nemení. Ak meno v kóde nejde (konflikt, detekt), použije najbližšie
podobné, napíše to do výsledku a vedúci zmluvu opraví. Nové verejné API mimo zmluvy nepridávaj; súkromné
pomocné funkcie áno.

Skratky: `K/` = `app/src/main/kotlin/org/fossify/gallery/`, `T/` = `app/src/test/kotlin/org/fossify/gallery/`.
Strom: `rel-0.69` @ `fc9e04859`. Súbory `faces/`, `family/` a `helpers/Visibility*` sú zhodné aj na
`6cde62900` (zlúčená E2a). Čísla riadkov nepíšem, hľadaj podľa mena funkcie.
Podklady: `diag/tvare-zamok/rozhodnutia-veduceho.md` (R1–R13, oddiel 8 = M1–M10, oddiel 9 = P1–P7),
`zadaniaTvare/mapa-mena.md`, `zadaniaTvare/mapa-presuny.md`. Pri rozpore platí rozhodnutie vedúceho.

## 0. Prehľad krokov

| Krok | Obsah | Rozhodnutia |
|---|---|---|
| 1 | základ, rohatka, osoba bez odtlačkov | N4, N5, N8, R10a, M1 |
| 2 | preklopenie a kľúče | R1, R2, R8, nález 4, nález 5, N11, P6, P7 |
| 3 | presun a premenovanie v appke | R11, P3, P4, P5, D16 |
| 4 | prepracovanie, fronta, denná oprava | R6, R7, N10, N14 |
| 5 | dopĺňanie údajov | R5, N15 |
| 6 | mená z prepojeného telefónu a obnova | R9, R9a, R9b, M2, M3, M4, M8, M10 |
| 7 | prepočet v2 a dobehnutie – POSLEDNÝ | R3, R13, N3, N12, M5, M6, M7 |
| 8 | počítadlo „Tváre" | R10 |

R12 sa NEROBÍ (P1): žiadne `NewKey.Verify`, žiadny druhý prechod relinkera, žiadne prefs
`faces_relink_unverified` ani `faces_relink_rejected`. Kontrola zadaní overí, že R12 nie je v žiadnom kroku.

## 1. Rozsah a jeho spoľahlivosť (krok 1)

- `Visibility.loaded: Boolean` v `K/helpers/Visibility.kt`: `get() = rules != null` (nastavenia sa dali
  prečítať). Používa `IndexScope.reliable`.
- `IndexScope.reliable: Boolean` v `K/faces/IndexScope.kt`: `get() = visibility.loaded`. Používajú kroky 4, 5, 7
  a zoznam `RELIABLE` statického testu (3.6).
- `allows`, `isVisible`, `isLocked` sa nemenia. Pri `!reliable` je `allows` vždy `false` (dnešné `?: false`).
- Pravidlo pre úlohy: kto zapisuje značku „hotovo" alebo prepína (prechod dopĺňania, prepnutie v2, čas dennej
  opravy, koniec prepracovania), najprv overí `scope.reliable`. Pri `false` nezapíše nič a skončí. Prepracovanie
  skončí chybou `tz_scope_unreadable`, ostatné ticho.
- `helpers/Visibility.kt` mení aj línia zámkov (zamok-1…4). Táto línia v ňom pridá len `loaded`.

## 2. Čisté funkcie `ScopeWork`

Súbor `K/faces/ScopeWork.kt`, `internal object ScopeWork`. Bez `import android.*`, bez `java.io.File`, bez
databáz. Každá funkcia volá `allows` najviac raz na cestu a zachová poradie vstupu. Stat (lambdy `exists`,
`stale`) volá až po `allows`. Výnimka je `queueWork`: stat na zistenie „chýba" (R1). Slučky v úlohách idú len
cez výsledok (N4). Argument `allows` je vždy `scope::allows` z `IndexScope` (3.4), nikdy `{ true }`.

### Krok 1
```kotlin
data class Split<T>(val inScope: List<T>, val outOfScope: List<T>)
fun <T> split(items: Iterable<T>, pathOf: (T) -> String, allows: (String) -> Boolean): Split<T>
```
`allows` presne raz na položku. Volajúci od kroku 2: `FaceRelinker.findCandidates`.

### Krok 2
```kotlin
fun keysToCompute(
    paths: Iterable<String>, allows: (String) -> Boolean, stale: (String) -> Boolean, budget: Int,
): Sequence<String>
fun passAtAfterRun(genBefore: Long, genNow: Long, startedAt: Long): Long?
```
- `keysToCompute`: lenivá postupnosť ciest na `keyFor`. `stale` sa nevolá pre cestu mimo rozsahu. Cesta mimo
  rozsahu neminie rozpočet. Po `budget` nájdených sa `stale` už nevolá. Volajúci: `RelinkData.precomputeKeys`
  (`stale = isFile && known != (length, mtime)`, rozpočet 300, pri nabíjaní `Int.MAX_VALUE` ako dnes) a
  `FamilySync.prepareFaceKeys` (`stale = isFile`, `Int.MAX_VALUE`).
- `passAtAfterRun`: vráti `startedAt`, keď `genBefore == genNow`, inak `null` (nezapisovať). Volajúci:
  `FaceMetaBackfill.run`. Generácia `face_meta_mark_gen` (oddiel 9) sa zvýši pri každom `markPending`.
  Porovnanie samotného `face_meta_pass_at` nestačí: `markPending` zapisuje 0 a beh mohol začať tiež s 0 (P7).

### Krok 4
```kotlin
data class RefreshWork(val paths: List<String>, val total: Int)
fun refreshWork(processed: List<String>, allows: (String) -> Boolean): RefreshWork
data class QueueWork(val process: List<String>, val settled: Set<String>)
fun queueWork(queued: Collection<String>, allows: (String) -> Boolean, exists: (String) -> Boolean): QueueWork
fun repairPick(sample: List<String>, allows: (String) -> Boolean, max: Int): List<String>
```
- `refreshWork`: cesty v rozsahu; `total = processed.size`. Preskočené sa v priebehu rátajú ako vybavené, aby
  z čísla nebolo vidno počet fotiek v zámku (rovnaká úvaha ako M7). Volajúci: `RefreshFaces.run`.
- `queueWork`: chýbajúca cesta → `settled` (v rozsahu aj mimo); v rozsahu a existuje → `process`; mimo rozsahu a
  existuje → ani jedno, ostane vo fronte (R7). Volajúci: `RefreshFaces.refreshAll`.
- `repairPick`: prvých `max` povolených zo vzorky, v poradí vzorky. Volajúci: `RefreshFaces.repairUnembedded`.

### Krok 5
```kotlin
data class MetaWork(val paths: List<String>, val skipped: Set<String>)
fun metaWork(paths: List<String>, allows: (String) -> Boolean): MetaWork
enum class MetaDecision { RUN, STORE_SKIPPED, NOTHING }
fun metaDecision(
    reliable: Boolean, passAt: Long, newNeedingMeta: Int, skippedNow: Int, skippedStored: Int,
): MetaDecision
```
Volajúci: `FaceMetaBackfill.runAll` (dvakrát) a `FaceMetaBackfill.isPending`. Pravidlá v 6.2.

### Krok 6
```kotlin
data class FacePaths(val inScope: List<String>, val outOfScopeExists: Boolean)
fun findFacePaths(exact: List<String>, allows: (String) -> Boolean, exists: (String) -> Boolean): FacePaths
```
`exists` sa volá len pre cesty mimo rozsahu (stat na „chýba", R1). Volajúci: `FamilyFaces.lookupFace`.

### Krok 7
```kotlin
fun <T> v2Todo(
    faces: List<T>, pathOf: (T) -> String, needs: (T) -> Boolean, allows: (String) -> Boolean,
): Map<String, List<T>>
fun v2CatchUp(
    sample: List<String>, allows: (String) -> Boolean, needs: (String) -> Boolean,
    referenced: (String) -> Boolean, budget: Int,
): List<String>
```
- `v2Todo`: tváre na pokus zoskupené podľa cesty, len v rozsahu. `needs` sa pre tvár mimo rozsahu nevolá.
  Volajúci: `FaceReembedV2.runRound`.
- `v2CatchUp`: poradie `allows` → `needs` → najprv `referenced` → `take(budget)`. `needs(path)` = cesta má tvár
  bez odtlačku, ktorú pustí `EmbedVersionRules.catchUpNeeded` (oddiel 8). Volajúci: `FaceReembedV2.catchUp`.

### Krok 8
```kotlin
fun processedInScope(processed: Collection<String>, allowed: Set<String>): Int
```
Počet spracovaných ciest, ktoré sú v `allowed`. Volajúci: `IndexStatus.all` (riadok „faces").

## 3. Statický test rozsahu (krok 1, rastie v každom kroku)

### 3.1 Súbory
- `T/conventions/KotlinSource.kt` – spoločné pomocné funkcie:
  - `blankComments(text): String` – komentáre `//` a `/* */` nahradí medzerami, posuny a riadky ostanú;
    `//` hneď za `:` nie je komentár (`http://`);
  - `functions(text): List<KtFunction>`, kde
    `data class KtFunction(val name: String, val visibility: String, val bodyRange: IntRange, val line: Int)`;
    telo od `{` po párovú `}`, pri tele výrazom po ďalšiu deklaráciu na tej istej úrovni odsadenia; lokálne
    funkcie patria rodičovi; prekrytia s rovnakým menom sa zlúčia;
  - `closing(text, open, left, right): Int`, `topLevelArgs(args): List<String>` – presunuté zo súkromných
    funkcií `IndexingFailRunTest`, ktorý ich odteraz volá; jeho správanie sa nemení.
- `T/conventions/FaceScopeAnalyzer.kt` – analýza (inventár, brány, pevný bod, `WORK`, `RELIABLE`). Bez JUnit.
- `T/conventions/FaceScopeInventory.kt` – dáta: `READS`, `ENTRIES`, `TASK_ENTRIES`, `WORK`, `RELIABLE`,
  `KNOWN_GAPS`; od kroku 3 aj `MOVE_SITES`, `MOVE_GAPS`.
- `T/conventions/FaceScopeStaticTest.kt` – testy nad skutočným stromom.
- `T/conventions/FaceScopeAnalyzerTest.kt` – samotesty analyzátora nad umelými zdrojmi (reťazce v teste).

### 3.2 Skenované súbory a `READS`
`SCANNED` = `K/faces/*.kt` + `K/family/FamilySync.kt` + `K/family/FamilyFaces.kt`.
`READS` (text volania; vlastná deklarácia `fun x(` sa nepočíta):
`UprightDecoder.decode(`, `UprightDecoder.uprightSize(`, `UprightDecoder.isTransformed(`, `FullResCrop.open(`,
`rawGeometry(`, `readPhotoGeometry(`, `geometryOf(`, `verifyNow(`, `FaceTakenAt.of(`, `FaceTakenAt.batch(`,
`keyFor(`, `ContentKey.compute(`, `extraFaces(`, `detectAndInsert(`, `ExifInterface(`, `BitmapFactory.decode`,
`BitmapRegionDecoder`, `ImageDecoder.`, `FileInputStream(`, `RandomAccessFile(`, `openInputStream(`,
`MediaMetadataRetriever`, `ZipFile(`, `.inputStream()`, `.readBytes()`, `.verify(`, `uprightBox(`,
`localBoxes(`, `refFor(`, `findFace(`. `lookupFace(` do `READS` nepatrí: `findFace` sa v kroku 6 stane obalom
bez čítania a z inventára vypadne, inventárom je `lookupFace` (obsahuje `keyFor(`, `localBoxes(`).
Inventár = funkcie so slovom z `READS` + funkcie, ktoré v tom istom súbore volajú súkromnú funkciu inventára.
Dnes má inventár asi 70 funkcií (zoznam v `tvare-1.md`, príloha A).

### 3.3 Dátový model (`FaceScopeInventory.kt`)
```kotlin
enum class Kind { PRIMITIVE, UI_FILTERED, USER_ACTION, GATED, NOT_PHOTO }
data class Entry(
    val kind: Kind, val reason: String = "", val callers: Set<String>? = null, val pattern: String? = null,
)
data class TaskEntry(val pattern: String, val callers: Set<String>)
data class Work(val fn: String, val sources: List<String>)
val ENTRIES: Map<String, Entry>      // kľúč "Súbor.funkcia"; každá NEsúkromná funkcia inventára (+ výnimky)
val TASK_ENTRIES: Map<String, TaskEntry>
val WORK: Map<String, Work>          // kľúč "Súbor.funkcia"; aj súkromná, aj mimo inventára
val RELIABLE: Set<String>            // funkcie, ktoré musia čítať <scope>.reliable
val KNOWN_GAPS: Map<String, String>  // kľúč → "krok N: dôvod"; smie sa len zmenšovať
```
`callers` sú cesty relatívne k `K/` (napr. `"extensions/Activity.kt"`).
Súkromná funkcia smie mať vlastný záznam len vtedy, keď ju volá kód mimo funkcie (inicializácia vlastnosti,
`init`). Dnes jediný prípad: `FaceEmbedder.loadModel` (`NOT_PHOTO`, súbor modelu).

### 3.4 Brána a identifikátor rozsahu
- Identifikátor rozsahu `<id>` v tele funkcie je jedno z: lokálna `val x = IndexScope(…)`; vlastnosť triedy
  inicializovaná `IndexScope(…)` (dnes `FamilyFaces.scope`); parameter typu `IndexScope`, ale LEN v súkromnej
  funkcii. Nesúkromná funkcia v `SCANNED` s parametrom typu `IndexScope` = chyba testu (N4: rozsah vzniká vo
  vstupe a súkromným pomocníkom sa len podáva).
- Brána = telo obsahuje `<id>.allows(` alebo `<id>::allows`. Lambda s menom `allows` bránou nie je.
- Stav OK je najmenší pevný bod týchto pravidiel:
  1. funkcia je brána;
  2. súkromná funkcia, ktorej všetci volajúci v súbore sú OK alebo majú v `ENTRIES` druh iný než `GATED`;
  3. funkcia bez priameho slova z `READS`, ktorej všetky volané súkromné funkcie inventára sú OK.
- Volanie z kódu mimo funkcie (inicializácia vlastnosti, `init`) nie je OK volajúci. Súkromná funkcia bez
  vlastného záznamu, ktorú tak niekto volá, test zhodí.
- Súkromná funkcia inventára bez volajúceho = chyba (mŕtve čítanie).
- Záznam `GATED` musí byť OK. Ostatné druhy sa podľa brány nesúdia.

### 3.5 Druhy
- `PRIMITIVE`: samotné čítanie. Smie ho mať funkcia, ktorej meno je v `READS`, alebo záznam s neprázdnym
  `reason` (inštančná výnimka: `FullResCrop.crop`, inštancia vzniká len cez `FullResCrop.open`).
- `UI_FILTERED`: rozsah rieši volajúci (obrazovka filtruje viditeľnosť, alebo volajúci posiela len povolené
  fotky). Povinné `reason`, `pattern` a `callers` = PRESNÁ množina súborov mimo vlastného súboru, v ktorých je
  `pattern`. Prázdna množina = dnes nikto nevolá; nový volajúci test zhodí.
- `USER_ACTION`: akcia používateľa nad otvorenou fotkou (Z1, nález 4). Povinné to isté ako pri `UI_FILTERED`.
- `GATED`: musí byť OK (3.4).
- `NOT_PHOTO`: nečíta fotku používateľa (súbor modelu, zip importu). Povinné `reason`.

### 3.6 Ďalšie kontroly testu
1. Každá nesúkromná funkcia inventára je v `ENTRIES`; každý kľúč `ENTRIES` je v inventári (nič zastarané).
2. `KNOWN_GAPS` ⊆ kľúče `ENTRIES` ∪ `WORK` ∪ `RELIABLE`. Každá medzera MUSÍ niektorú kontrolu zlyhať. Keď
   prejde, test padne s „odstráň z KNOWN_GAPS". Každý kľúč mimo `KNOWN_GAPS` musí prejsť všetkým.
3. `WORK[f]`: telo `f` volá `<Work.fn>(` a argumenty toho volania obsahujú `<id>::allows` (aj v podmienke
   s `.reliable`). Žiadny text zo `Work.sources` nie je v tele mimo argumentov volaní `Work.fn`. Zdroj môže byť
   aj meno parametra (hľadá sa ako celé slovo).
4. `RELIABLE[f]`: telo `f` obsahuje `<id>.reliable`.
5. `TASK_ENTRIES`: množina súborov v `K/` (okrem vlastného), v ktorých je `pattern`, sa rovná `callers`.
6. V `SCANNED` nie je `{ true }` ani `{ _ -> true }` ako argument `allows` volania `ScopeWork.*` ani
   `EmbedVersionRules.tallyOf` / `progressOf`.
7. Import čítačky (`BitmapFactory`, `ExifInterface`, `FileInputStream`, `RandomAccessFile`, `ImageDecoder`,
   `MediaMetadataRetriever`, `ZipFile`) je len v súbore, ktorý má aspoň jeden kľúč v `ENTRIES`.
8. `K/faces/ScopeWork.kt` neobsahuje `import android` ani `java.io.File`.
9. Stráž `FaceReembedV2.finalizeSwitch`: telo obsahuje `embedding = NULL` a neobsahuje `allows`, `IndexScope`,
   `outOfScope` ani `reliable` (R3 bod 5).
10. `Visibility.loaded` je `rules != null`; `IndexScope.reliable` je `visibility.loaded`.
11. `PeopleIndex.build` volá `withUnembedded(` pred prvým `Snapshot(` (R10a, skorý návrat).
12. Od kroku 2: `FaceRotation.onRewritten` volá `keyFor(` po `forgetCaches(` a pred `FaceRefreshQueue.add(`.
13. Od kroku 3: `MOVE_SITES` a `MOVE_GAPS` (5.4).
14. Od kroku 7: v `K/` nie je `deleteDatabase(` s `faces_v2`, `DELETE FROM staged` ani `DROP TABLE staged`.

### 3.7 `KNOWN_GAPS`, `WORK` a `RELIABLE` po krokoch
Krok 1 zapíše všetky riadky, ktorých funkcia dnes existuje. Každý krok vymaže medzery, ktoré zavrel.

| Krok | Medzery, ktoré zavrie |
|---|---|
| 2 | `FaceRelinker.relink`, `FaceRelinker.findCandidates`, `RelinkData.precomputeKeys`, `FamilySync.prepareFaceKeys` |
| 4 | `RefreshFaces.run`, `.refreshPaths`, `.refreshAll`, `.repairUnembedded`, `FaceIndexer.maybeRepairUnembedded` |
| 5 | `FaceMetaBackfill.run`, `FaceMetaBackfill.runAll` |
| 6 | `FamilyFaces.findFace` (dnes je brána len pre aliasy; zlyhá na `WORK`) |
| 7 | `FaceReembedV2.run`, `FaceReembedV2.migrate`, `FaceReembedV2.runRound` |

`WORK` (funkcia → čistá funkcia [zdroje]):
- `FaceRelinker.findCandidates` → `ScopeWork.split` [`queryImagesWithSize`, `hiddenTwin`];
- `RelinkData.precomputeKeys` → `ScopeWork.keysToCompute` [`paths`];
- `FamilySync.prepareFaceKeys` → `ScopeWork.keysToCompute` [`getPathsWithFaces`];
- `RefreshFaces.run` → `ScopeWork.refreshWork` [`getProcessedPaths`];
- `RefreshFaces.refreshAll` → `ScopeWork.queueWork` [`paths`];
- `RefreshFaces.repairUnembedded` → `ScopeWork.repairPick` [`getPathsWithUnembeddedFaces`];
- `FaceMetaBackfill.runAll` → `ScopeWork.metaWork` [`getPathsNeedingMeta`, `getPathsNeedingQuality`];
- `FamilyFaces.findFace` → `ScopeWork.findFacePaths` [`pathsFor`]; krok 6 presunie kľúč v `WORK`, `ENTRIES` aj
  `KNOWN_GAPS` na `FamilyFaces.lookupFace` a `findFace` z `ENTRIES` vymaže (už nie je v inventári);
- `FaceReembedV2.migrate` → `EmbedVersionRules.tallyOf` [`getFaceRefs`];
- `FaceReembedV2.runRound` → `ScopeWork.v2Todo` [`getFaceRefs`];
- krok 7 pridá `FaceReembedV2.catchUp` → `ScopeWork.v2CatchUp` [`getPathsWithUnembeddedFaces`].

`RELIABLE`: `RefreshFaces.run`, `FaceIndexer.maybeRepairUnembedded`, `FaceMetaBackfill.run`,
`FaceReembedV2.migrate`; krok 7 pridá `FaceReembedV2.catchUp`.

Brány `FaceIndexer.index`, `GeoIndexer.index`, `OcrIndexer.index`, `QrIndexer.index` a `FamilyFaces.refFor`
línia nemení a `WORK` nedostanú. N4 platí pre brány, ktoré línia píše alebo mení.

### 3.8 `TASK_ENTRIES` (N5)
Formát: kľúč – `pattern` – `callers` (krok vzniku).
- `FaceIndexer.index` – `FaceIndexer.index(` – `services/IndexingService.kt` (1)
- `RefreshFaces.run` – `RefreshFaces.run(` – `services/IndexingService.kt` (1)
- `RefreshFaces.refreshPaths` – `refreshPaths(` – `faces/FaceRefreshQueue.kt` (1)
- `RefreshFaces.repairUnembedded` – `repairUnembedded(` – `faces/FaceIndexer.kt` (1)
- `FaceReembedV2.run` – `FaceReembedV2.run(` – `services/IndexingService.kt` (1)
- `FaceMetaBackfill.run` – `FaceMetaBackfill.run(` – `services/IndexingService.kt` (1)
- `FaceRefreshQueue.add` – `FaceRefreshQueue.add(` – `faces/FaceRotation.kt` (1)
- `FaceRefreshQueue.processAsync` – `FaceRefreshQueue.processAsync(` – `faces/FaceRelinker.kt` (1)
- `FamilySync.prepareFaceKeys` – `.prepareFaceKeys(` – `family/PeopleBackup.kt` (1)
- `FaceRelinker.relink` – `FaceRelinker.relink(` – `faces/FaceIndexer.kt` (1)
- `RelinkData.precomputeKeys` – `precomputeKeys(` – `faces/FaceRelinker.kt` (1)
- `FaceRefreshQueue.rename` – `FaceRefreshQueue.rename(` – `faces/FaceRelinker.kt` (2)
- `FaceMetaBackfill.markPending` – `FaceMetaBackfill.markPending(` – `faces/FaceRelinker.kt` (2)
- `FaceRelinker.followMoves` – `FaceRelinker.followMoves(` – `extensions/Activity.kt`, `extensions/Context.kt`,
  `sync/PcDeleter.kt` (3)
- `FaceRelinker.followFolderRename` – `FaceRelinker.followFolderRename(` – `adapters/DirectoryAdapter.kt` (3)
- `FaceReembedV2.catchUp` – `FaceReembedV2.catchUp(` – `faces/FaceIndexer.kt` (7)

Nepriamych volajúcich stráži iný záznam: `FaceRefreshQueue.add` volá len `FaceRotation`, ktorej vstupy sú
`USER_ACTION` s volajúcimi `extensions/Activity.kt` a `activities/EditActivity.kt`; `prepareFaceKeys` volá
v súbore `FamilySync.retryPending` (← `FamilySyncJob`, `FamilyAutoSync`).

## 4. Osoba bez odtlačkov (R10a, krok 1)

- `Person.unembeddedPaths: List<String> = emptyList()` – `K/faces/Person.kt`, posledný parameter. Rôzne cesty
  priradených tvárí bez odtlačku. Nejde do `faces`, `cover`, `faceCount` ani `photoPaths`.
- `PersonGrouper.unembeddedIds(assignments: List<FaceAssignmentEntity>, embedded: List<FaceEntity>): List<Long>`
  – id priradení, ktoré v `embedded` nie sú; vzostupne, bez opakovania.
- `PersonGrouper.withUnembedded(persons: List<Person>, assignments: List<FaceAssignmentEntity>,
  unembedded: List<FaceEntity>): List<Person>` – doplní pole podľa `personId` z priradení; tvár s odtlačkom
  preskočí; poradie osôb a ostatné polia nemení.
- `PersonGrouper.visiblePerson` – podpis bez zmeny, nová logika podľa tabuľky R10a (`tvare-1.md`, bod 5).
- `PeopleIndex.build` volá `withUnembedded` hneď po `confirmedPersons`, pred skorým návratom. `classify` pole
  prenesie cez `copy`. `FaceVisibility.filterPersons` a odberatelia (`PeopleActivity`, `PersonActivity`, E1a
  `SearchTab`, `PeopleAdapter`) sa nemenia.

## 5. Relinker a presuny (kroky 2 a 3)

### 5.1 Krok 2 – rozsah v relinkeri a kľúčoch
- `FaceRelinker.relink(context, dao, running)`: podpis bez zmeny, vnútri `val scope = IndexScope(app)`.
- `findCandidates(…, scope)` (súkromná): riadky `queryImagesWithSize` a `hiddenTwin` idú cez
  `ScopeWork.split(…, scope::allows)` PRED `candidate` (stat, `keyFor`). Kandidát mimo rozsahu sa nečíta a do
  `RelinkPlanner.plan` nevstúpi, takže zhodu nerobí nejednoznačnou (R2).
- `apply(…, scope)` (súkromná): pred `keyFor(new)` aj pred `rawGeometry(new)` znova `scope.allows(new)`, inak
  `SKIPPED`. Pri `Outcome.MOVED` po úspešnom `move` volá `FaceRefreshQueue.rename` (nález 5) a N11.
- `RelinkData.precomputeKeys(app, keys, paths, running)`: podpis bez zmeny; vnútri `IndexScope(app)` a
  `ScopeWork.keysToCompute`.
- `FamilySync.prepareFaceKeys(force)`: vnútri `IndexScope(app)` a `ScopeWork.keysToCompute`, aj pri `force` (R8).
- `FaceRefreshQueue.rename(context: Context, oldPath: String, newPath: String)`: pod tým istým `lock` ako
  `update`. Keď `oldPath` vo fronte nie je, nespraví nič (P6).
- `FaceMetaBackfill.markPending(context: Context)`: zapíše `face_meta_pass_at = 0` a zvýši
  `face_meta_mark_gen`, pod zámkom objektu `FaceMetaBackfill`. Volá sa pri `MOVED`, keď niektorá stará tvár má
  `quality == null || takenAt == null || boxSpace == FaceBoxSpace.UNKNOWN` a `scope.allows(new)` (N11).
- `FaceMetaBackfill.run`: na začiatku prečíta `face_meta_mark_gen`, na konci zapíše cez
  `ScopeWork.passAtAfterRun` pod tým istým zámkom (P7).
- `FaceRotation.onRewritten`: po `forgetCaches` a pri `faceCount > 0` `ContentKeyStore(…).keyFor(path)` v `try`,
  potom `FaceRefreshQueue.add` (nález 4). Druh `USER_ACTION`.
- Voliteľne, len ako jedna podmienka s testom: `transferAssignments` pri `rawGeometry == null` vráti `SKIPPED`
  namiesto `TRANSFERRED`. Inak do rizík (rozhodnutia, oddiel 9, posledný odsek).
- Voliteľne (P6): `refreshAll` berie chýbajúcu cestu za vybavenú, len keď na nej nie sú tváre. Len s dôkazom,
  že nevznikne trvalá položka fronty. Inak len opis súbehu v rizikách.

### 5.2 Krok 3 – známa dvojica stará → nová (R11)
V `K/faces/RelinkPlanner.kt` (čisté):
```kotlin
data class MovedFile(val old: String, val new: String, val sizeBefore: Long? = null)
data class MoveFacts(
    val oldExists: Boolean, val newIsFile: Boolean, val newLength: Long, val oldHasFaces: Boolean,
    val keySize: Long?,
)
fun acceptKnownMove(move: MovedFile, facts: MoveFacts): Boolean
fun folderPairs(oldDir: String, newDir: String, paths: Collection<String>): List<MovedFile>
```
- `acceptKnownMove`: `old != new`, `!oldExists`, `newIsFile`, `oldHasFaces`. Veľkosť: porovná `newLength`
  so `sizeBefore`, ak je; inak s `keySize` (riadok `content_keys` starej cesty), ak je; inak bez porovnania.
  Konflikt „ponechať obe" vzniká len pri presune a tam je `sizeBefore` vždy.
- `folderPairs`: cesty s predponou `"$oldDir/"` (aj podpriečinky); `"/a/bc/x"` nie je pod `"/a/b"`.

V `K/faces/FaceRelinker.kt`:
```kotlin
private sealed interface NewKey { object Compute : NewKey; data class Carry(val row: ContentKeyEntity?) : NewKey }
private fun apply(/* dnešné */, newKey: NewKey, mayTransfer: Boolean, scope: IndexScope): Outcome
fun followMoves(context: Context, moves: List<RelinkPlanner.MovedFile>)
fun followFolderRename(context: Context, oldDir: String, newDir: String)
```
- `Compute` = dnešné `keyFor(new)`. `Carry` = riadok starej cesty so statom novej (`length`, `lastModified`),
  súbor sa nečíta. Bez riadku sa nový riadok nevytvorí (dopočíta ho `precomputeKeys` v rozsahu).
- `Transfer` pri `!mayTransfer` → `SKIPPED` bez zápisu do `faces_relink_transferred`.
- `followMoves`: vlastný `IndexScope`, len `Move` s `Carry`, `mayTransfer = false`, nikdy nevyhodí výnimku.
  Volať z pozadia. Idempotentná: druhé volanie pre ten istý pár nič nespraví (`acceptKnownMove` zlyhá).
  `Carry` platí aj pre cestu mimo rozsahu (Z1 dovoľuje zmenu ciest v DB); `markPending` len pri `allows(new)`.
- `followFolderRename`: `getPathsWithFaces` → `folderPairs` → `followMoves`.
- Spoločný súkromný zámok len okolo `apply` (nie okolo `precomputeKeys`).
- Druh: obe sú `GATED` (vlastný `IndexScope`) a sú v `TASK_ENTRIES`.

### 5.3 Miesta volania (P3, P4)
- `extensions/Context.kt` `updateDBMediaPath` → `followMoves(listOf(MovedFile(old, new)))`. Premenovanie
  jedného súboru, skrytie a odkrytie (dnes 5 volajúcich).
- `extensions/Activity.kt` `tryCopyMoveFilesTo` → pri PRESUNE (nie kópii) stat zdrojov pred dialógom, po
  callbacku `followMoves` so `sizeBefore`. Pokryje aj `DirectoryAdapter.copyMoveTo`.
- `extensions/Activity.kt` `restoreRecycleBinPaths` → `followMoves`, len keď cieľ ≠ pôvodná cesta (P4).
- `sync/PcDeleter.kt` `restoreOne` (cez `restore`) → to isté (P4).
- `adapters/DirectoryAdapter.kt` `renameDir` (jeden priečinok) → `followFolderRename` v tom istom callbacku ako
  presun zámku (D16).

### 5.4 `MOVE_SITES` a `MOVE_GAPS` (statický test, krok 3)
- `MOVE_SITES`: „súbor + funkcia → povinné volanie" podľa 5.3. Test: telo funkcie volanie obsahuje.
- `MOVE_GAPS` (s dôvodom, smie sa len zmenšovať): hromadné premenovanie súborov (`RenameDialog(` v
  `MediaAdapter.renameFile`) a priečinkov (`RenameItemsDialog(` v `DirectoryAdapter.renameDir`) – P5, callback
  nevracia cesty; presun do Koša (`movePathsInRecycleBin`) – zámerne, cesta v Koši je súkromná.
- Test: každý výskyt `RenameDialog(` a `RenameItemsDialog(` v `K/` je vo funkcii z `MOVE_GAPS`.

## 6. Prepracovanie, fronta, dopĺňanie (kroky 4 a 5)

### 6.1 Krok 4 – `RefreshFaces`
- `run`: `val scope = IndexScope(appCtx)`; pri `!scope.reliable` →
  `onError(appCtx.getString(R.string.tz_scope_unreadable))` a koniec. Zoznam =
  `ScopeWork.refreshWork(dao.getProcessedPaths(), scope::allows)`.
- N10: `RefreshFaces.RESCOPE_EVERY = 200`. Každých 200 fotiek nový `IndexScope`. Tesne pred `refreshPhoto`
  `scope.allows(path)`; inak preskočiť a rátať ako vybavené.
- `refreshPaths(context, paths)`: vlastný `IndexScope`; `refreshAll(…, scope)` cez `ScopeWork.queueWork`.
  Cesta mimo rozsahu ostane vo fronte (R7). Chýbajúca je vybavená ako dnes.
- `repairUnembedded(context: Context, dao, models, maxPhotos, active)` – pribudne `context` (N4). Vzorka
  `dao.getPathsWithUnembeddedFaces(RefreshFaces.REPAIR_SAMPLE)`, `REPAIR_SAMPLE = 5000`, výber
  `ScopeWork.repairPick(…, scope::allows, maxPhotos)` (N14).
- `FaceIndexer.maybeRepairUnembedded`: pred zápisom `faces_embed_repair_at` overí `IndexScope(context).reliable`.
- R6: veta do `reembed_confirm` (oddiel 10).

### 6.2 Krok 5 – `FaceMetaBackfill`
- `run` vytvorí `IndexScope`. Pri `!reliable` nezapíše nič a skončí cez `onDone(false)`.
- `runAll(app, models, scope, onProgress)`: `ScopeWork.metaWork` pre `getPathsNeedingMeta()` aj pre
  `getPathsNeedingQuality()` (to sa volá až po prvej slučke, ako dnes). `FaceTakenAt.batch` len nad cestami
  v rozsahu. Priebeh: `total` = všetky cesty oboch zoznamov, preskočené sa rátajú ako vybavené.
- Po dokončení: `face_meta_skipped` = veľkosť zjednotenia `skipped` oboch volaní; `face_meta_pass_at` cez
  `passAtAfterRun`.
- `isPending`: `metaDecision(reliable, passAt, countNewNeedingMeta(passAt), skippedNow, skippedStored)`, kde
  `skippedNow` = `metaWork(getPathsNeedingMeta() + getPathsNeedingQuality(), scope::allows).skipped.size` (len
  DB a `allows`, bez stat). Pri `STORE_SKIPPED` uloží `skippedNow`. `isPending` vráti `true` len pri `RUN`.
- `metaDecision`: `!reliable` → `NOTHING`; `passAt == 0` → `RUN`; `newNeedingMeta > 0` → `RUN`;
  `skippedNow < skippedStored` → `RUN` (niečo sa vrátilo do rozsahu); `skippedNow > skippedStored` →
  `STORE_SKIPPED` (N15); inak `NOTHING`.
- Známe obmedzenie: výmena jedného zámku za iný s rovnakým počtom preskočených ciest sa nezistí. Cesty dobehne
  najbližší prechod spustený z iného dôvodu. Patrí do rizík kroku 5.

## 7. Prepojený telefón a obnova (krok 6)

V `K/family/OpApplier.kt`:
```kotlin
sealed interface FaceLookup {
    data class Found(val id: Long) : FaceLookup
    object NotHere : FaceLookup
    object OutOfScope : FaceLookup
}
// v FamilyState, predvolená metóda:
fun lookupFace(ref: FaceRef): FaceLookup = findFace(ref)?.let { FaceLookup.Found(it) } ?: FaceLookup.NotHere
```
- `Reason.OUT_OF_SCOPE` (enum v kóde, nie v DB).
- `OpApplier.SCOPE_WAIT_PREFIX = "scope:"`; `FaceRules.assign` / `unassign` pri `OutOfScope` vrátia
  `Defer(Reason.OUT_OF_SCOPE, SCOPE_WAIT_PREFIX + contentKey)`.
- `ApplyReport.outOfScope: Int = 0` – zvyšuje sa pri `OUT_OF_SCOPE` namiesto `deferred`; nikde sa neukazuje.
- `FaceRef` je tu `family.FaceRef(contentKey, boxes)`, nie `faces.FaceRef(id, mediaFullPath)`.

V `K/family/PeopleBackupExtras.kt`:
- `ExtrasTarget.lookupFace(ref: FaceRef): FaceLookup` – predvolená metóda ako pri `FamilyState`.
- `ExtrasReport.outOfScope: Int = 0` – `plan` pri `OutOfScope` zvýši toto, nie `missing` (M3).

V `K/family/FamilyFaces.kt`:
- `lookupFace(ref): FaceLookup` – presné cesty cez `ScopeWork.findFacePaths(…, scope::allows, …)`. Mimo rozsahu
  sa nevolá `keyFor` ani `localBoxes`. `Found` pri zhode v rozsahu (aj cez alias); inak `OutOfScope`, keď
  `outOfScopeExists`; inak `NotHere`. Cesta mimo rozsahu, ktorá neexistuje, je `NotHere`.
- `findFace(ref)` = `(lookupFace(ref) as? FaceLookup.Found)?.id`.
- Rozsah je dnes vlastnosť inštancie (`scope`). Či inštancia žije cez viac opakovaní, je neoverené. Krok 6 to
  overí a pri dlhom živote vytvorí `IndexScope` v `lookupFace`.

V `K/family/FamilyDaos.kt` (`OpDao`, len texty dotazov):
- `deferOpScope(opId: String, waitKey: String)` =
  `UPDATE ops SET wait_key = :waitKey, deferred_at = NULL WHERE op_id = :opId`.
- `getScopeWaitingOps(): List<OpEntity>` = `applied_at IS NULL AND parked_at IS NULL AND
  wait_key LIKE 'scope:%'`, `ORDER BY lamport, device_id, op_id`. `countScopeWaitingOps(): Int` – tá istá podmienka.
- `unparkNewKeys(): Int` – `parked_at = NULL, deferred_at = NULL` pre neaplikované operácie, ktorých `wait_key`
  je v `content_keys` s `computed_at > parked_at` (M8). Kľúč spočítaný pred zaparkovaním operáciu nevráti, takže
  nevznikne kolobeh park → unpark.
- `parkStale`: pribudne `AND wait_key NOT LIKE 'scope:%'`.
- `countFaceOpsWaiting`: pribudne `AND (wait_key IS NULL OR wait_key NOT LIKE 'scope:%')`.
- `READY` sa nemení. Kľúč `scope:…` READY nesplní (nie je v `content_keys` ani `bundle_inbox`).

V `K/family/FamilyLocalState.kt` a `FamilySync.kt`:
- `LocalOpStore.pending()`: `unparkNewKeys()` → `parkStale` → `getPendingOps` a ZA nimi `getScopeWaitingOps`
  (M2: bežné idú prvé; výber nemá limit).
- `LocalOpStore.deferred`: pri predpone `scope:` volá `deferOpScope`. Cache `deferredWith` sa naplní aj pre
  čakajúce na rozsah, takže zápis je len pri zmene kľúča.
- `FamilySync.hasPendingOps()` = `countPendingOps(…) + countScopeWaitingOps() > 0`. Inak by sa čakajúce po
  odomknutí bez spárovaného telefónu nikdy neskúsili.

R9b: `PeopleBackupUi.restore` pridá za `base + extras` vetu `tz_restore_scope_note`, keď
`r.outOfScope + e.outOfScope > 0` (M10). Bez počtu. Žiadna zmena entity `OpEntity`, stĺpcov ani verzie
family.db. Room exportuje schému, nie texty dotazov.

## 8. Prepočet v2 a dobehnutie (krok 7, posledný)

V `K/faces/EmbedVersionRules.kt`:
```kotlin
class Tally(/* dnešné */, val outOfScope: Int = 0, val scopeReliable: Boolean = true)
fun tallyOf(
    faces: List<FaceRef>, entries: Map<Long, FaceV2Staging.Entry>, allows: ((String) -> Boolean)?,
    exists: (String) -> Boolean, mounted: (String) -> Boolean, twinOutOfScope: (String) -> Boolean,
): Tally
fun progressOf(
    faces: List<FaceRef>, entries: Map<Long, FaceV2Staging.Entry>, allows: ((String) -> Boolean)?,
): Pair<Int, Int>
fun catchUpNeeded(state: Int?, tries: Int, detectedAt: Long, switchedAt: Long): Boolean
```
- `readyToSwitch(t)`: `!scopeReliable` → `false`; `done + missing + failedExhausted + outOfScope < total` →
  `false`; strop `missing > total * MAX_MISSING_FRACTION` bez zmeny. Ráta len `missing`, na `outOfScope` strop
  nie je.
- `tallyOf` nahradí súkromné `FaceReembedV2.tally`. Poradie pre tvár: `STATE_DONE` → `done`; inak
  `allows == null` → dnešné pravidlá a `scopeReliable = false`; inak `!allows(path)` → `outOfScope` (bez
  `exists`, `mounted`); inak dnešné pravidlá; chýbajúci súbor s `twinOutOfScope(path)` → `outOfScope` (N3, len
  počítanie, nič sa nezapíše).
- `twinOutOfScope` zostaví `FaceReembedV2` z `RelinkData.queryImagesWithSize` (meno súboru a veľkosť riadku
  mimo rozsahu) a veľkosti starej cesty z `content_keys`. Bez riadku `content_keys` dvojča nie je.
- `progressOf`: menovateľ = všetky tváre; čitateľ = `DONE` existujúcich tvárí + tváre mimo rozsahu bez `DONE`;
  `allows == null` → len `DONE`; čitateľ ≤ menovateľ (M7, N12). Volajú ju `FaceReembedV2.runRound`,
  `FaceReembedV2.progress` aj cesta `SettingsActivity.pollFaceV2Summary` – všetky dávajú rovnaké číslo.
- `catchUpNeeded` (M5): `STATE_MISSING` → áno; `STATE_FAILED` a `tries < MAX_TRIES` → áno (aj `tries = 0` zo
  zálohy v1); bez riadku a `detectedAt < switchedAt` → áno; inak nie.
- Ak `FaceV2Staging.Entry` v teste JVM nejde načítať, krok 7 použije čistý typ so `state` a `tries` a napíše to.

V `K/faces/FaceV2Staging.kt`: `fun exists(context: Context): Boolean` = `getDatabasePath(DB_NAME).exists()`.
DB nevytvorí.

V `K/faces/FaceReembedV2.kt`:
```kotlin
private interface V2Sink { fun done(id: Long, v2: ByteArray); fun failed(id: Long, state: Int) }
private fun processPhoto(/* dnešné */, accept: (FaceEntity) -> Boolean, sink: V2Sink): Pair<Int, Set<Long>>
internal fun catchUp(context: Context, dao: FaceDao, models: FaceModels, active: () -> Boolean)
const val CATCH_UP_SAMPLE = 5000
const val CATCH_UP_BUDGET = 300
```
- `processPhoto` ostáva súkromná: prepočet aj dobehnutie sú v tom istom súbore (mapa navrhovala `internal`;
  nesúkromná funkcia s čítaním by v statickom teste potrebovala vlastný druh).
- Prepočet: `accept = { true }`, sink zapisuje do staging ako dnes (test: bez zmeny správania).
- Dobehnutie: `accept = { it.embedding == null }`; sink zapíše `updateEmbedding(id, v2, PIPELINE_VERSION)` a
  stav do staging (pokus sa ráta, `MAX_TRIES` platí).
- `catchUp` volá `FaceIndexer.index` pred `maybeRepairUnembedded`, s tými istými `models` a `active`. Beží len
  pri `!FaceEmbedVersion.isPending`, `switchedAt != null`, `FaceV2Staging.exists` a `scope.reliable`. Rozpočet
  `CATCH_UP_BUDGET`, pri nabíjaní bez limitu (M6). Tesne pred `processPhoto` znova `allows(path)` a
  `File(path).exists()`; inak sa pokus nezapíše. Priebeh sa neukazuje.
- `migrate`: `val scope = IndexScope(context)`; pri `!scope.reliable` `return false` pred `tallyOf`.
- `finalizeSwitch` sa NEMENÍ (3.6 bod 9). `faces_v2.db` sa nikde nemaže (3.6 bod 14).
- Krok 7 sa nezlučuje bez `catchUp` (R13).

## 9. Kľúče SharedPreferences (súbor `galeria_faces`)

| Kľúč | Typ | Krok | Píše | Číta |
|---|---|---|---|---|
| `face_meta_mark_gen` (nový) | Long | 2 | `FaceMetaBackfill.markPending` | `FaceMetaBackfill.run` |
| `face_meta_skipped` (nový) | Int | 5 | `FaceMetaBackfill.run`, `isPending` | `FaceMetaBackfill.isPending` |
| `face_meta_pass_at` | Long | 2 | `run` cez `passAtAfterRun`, `markPending` | `isPending` |
| `faces_refresh_pending` | Set | 2, 4 | `add`, `rename`, `processAsync` | `processAsync` |
| `faces_embed_repair_at` | Long | 4 | `maybeRepairUnembedded`, len pri `reliable` | tamže |
| `faces_relink_transferred` | Set | – | `relinkMissing` pri `TRANSFERRED`; R11 nikdy | `relinkMissing` |

Konštanty kľúčov ostávajú súkromné v triede, ktorá ich vlastní.

## 10. Texty

Nové texty v `app/src/main/res/values/strings_tvare_zamok.xml`, predpona `tz_`. Existujúce sa upravujú na mieste.
- `reembed_confirm` (krok 4, úprava vo `values/strings.xml`): pred záverečné „Spustiť?" vložiť vetu
  „Fotky v zamknutých a vylúčených priečinkoch sa preskočia. Po zrušení zámku spusti prepracovanie znova."
- `tz_scope_unreadable` (krok 4): „Nastavenia priečinkov sa nedali prečítať. Prepracovanie tvárí sa nespustilo."
- `tz_restore_scope_note` (krok 6): „Údaje k fotkám v zamknutých a vylúčených priečinkoch sa obnovia až po ich
  odomknutí a zopakovaní obnovy."

`tz_scope_unreadable` ide cez `onError` z `RefreshFaces.run`. Kde a ako ho appka ukáže, je neoverené
(`IndexingService`, obsluha chyby úlohy prepracovania). Krok 4 to zistí a napíše.

## 11. Čo zmluva zakazuje vo všetkých krokoch
- Zmenu Room entít, stĺpcov a verzií people.db, faces.db, extras.db, family.db. `git status --short app/schemas`
  ostáva prázdny. `faces_v2.db` nie je Room, ale ani tam sa schéma nemení.
- Novú úlohu na pozadí, nový spúšťač, hák na zrušenie zámku. Dobehnutie je krok úlohy tvárí.
- Čítanie obsahu cesty mimo rozsahu na pozadí (Z1). Stat a MediaStore len na „chýba" a „presunulo sa".
- Číslo, z ktorého sa dá vyčítať počet tvárí alebo fotiek v zámku.
- Mazanie riadkov `faces`, priradení, odložených, „nie je to on" alebo operácií kvôli zámku.
- `allows`, ktoré nepochádza z `IndexScope` (`{ true }`, vlastné pravidlá).
- R12 (P1) a čokoľvek z T3/T5 (mená vo výberoch, model z tvárí v zámku).
