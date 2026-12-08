# Línia „Tváre a zamknuté priečinky" – zmluva mien (kroky 1–8)

Záväzná pre všetky zadania `tvare-1.md` … `tvare-8.md`. Každé meno tu má krok, v ktorom vzniká, a kroky, ktoré
ho používajú. Programátor kroku meno nemení. Ak meno v kóde nejde (konflikt, detekt), použije najbližšie
podobné, napíše to do výsledku a vedúci zmluvu opraví. Nové verejné API mimo zmluvy nepridávaj; súkromné
pomocné funkcie áno. Zmluva a zadania hovoria to isté (T4): meno, ktoré zadanie používa, je tu.

Skratky: `K/` = `app/src/main/kotlin/org/fossify/gallery/`, `T/` = `app/src/test/kotlin/org/fossify/gallery/`.
Strom: `rel-0.69` @ `fc9e04859`. Súbory `faces/`, `family/` a `helpers/Visibility*` sú zhodné aj na
`6cde62900` (zlúčená E2a). Čísla riadkov nepíšem, hľadaj podľa mena funkcie.
Podklady: `diag/tvare-zamok/rozhodnutia-veduceho.md` (R1–R13, oddiel 8 = M1–M10, oddiel 9 = P1–P7,
oddiel 10 = O1–O10, oddiel 11 = T1–T30), `zadaniaTvare/mapa-mena.md`, `zadaniaTvare/mapa-presuny.md`.
Pri rozpore platí rozhodnutie vedúceho; novší oddiel rozhodnutí má prednosť pred starším.

## 0. Prehľad krokov

| Krok | Obsah | Rozhodnutia |
|---|---|---|
| 1 | základ, rohatka, osoba bez odtlačkov | N4, N5, N8, R10a, M1, O4, T29, T30 |
| 2 | preklopenie a kľúče | R1, R2, R8, nález 4, nález 5, N11, P6, P7, T8, T10 |
| 3 | presun a premenovanie v appke | R11, P3, P4, P5, D16, O3, T6, T7, T9, T11, T12 |
| 4 | prepracovanie, fronta, denná oprava | R6, R7, N10, N14, T13, T16, T18, T20 |
| 5 | dopĺňanie údajov | R5, N15, O5, T13, T14, T15, T16, T19, T20 |
| 6 | mená z prepojeného telefónu a obnova | R9, R9a, R9b, M2, M3, M4, M8, M10, T21–T26 |
| 7 | prepočet v2 a dobehnutie – POSLEDNÝ | R3, R13, N3, N12, M5, M6, T13, T16, T27–T29 |
| 8 | počítadlo „Tváre" | R10, T17 |

R12 sa NEROBÍ (P1, T1): žiadne `NewKey.Verify`, žiadny druhý prechod relinkera, žiadne prefs
`faces_relink_unverified` ani `faces_relink_rejected`. Prečo, hovorí dodatok `SPOLOCNE.md`, oddiel „Známe
obmedzenia línie".
Línia sa do vydávanej vetvy zlučuje len celá: všetkých 8 krokov a kontrola línie (T2). Medzistav medzi
commitmi krokov 2 a 3 je povolená výnimka; krok 2 ju uvedie vo výsledku.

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
- Testovací pomocník (krok 1): `T/ui/ScopeTestContexts.kt`, `fun unreadableScope(app: Application): Context` –
  obal kontextu, ktorý hádže LEN pri čítaní súboru nastavení `Visibility` (commons). Ostatné prefs a databázy
  prepúšťa. Používajú ho testy nespoľahlivého rozsahu v krokoch 1, 4, 5 a 7 (T20).

## 2. Čisté funkcie `ScopeWork`

Súbor `K/faces/ScopeWork.kt`, `internal object ScopeWork`. Bez `import android.*`, bez `java.io.File`, bez
databáz. Každá funkcia volá `allows` najviac raz na cestu a zachová poradie vstupu. Stat (lambdy `exists`,
`stale`) volá až po `allows`. Výnimka sú `queueWork` a `findFacePaths`: stat na zistenie „chýba" (R1). Slučky
v úlohách idú len cez výsledok (N4). Argument `allows` je vždy `scope::allows` z `IndexScope` (3.4), nikdy
`{ true }`.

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
fun shownDone(done: Int, total: Int, inScope: Int): Int
fun <T> rescoped(
    items: List<T>, pathOf: (T) -> String, every: Int,
    newScope: () -> ((String) -> Boolean)?, onUnreadable: () -> Unit,
): Sequence<T>
```
- `refreshWork`: cesty v rozsahu; `total = processed.size`. Volajúci: `RefreshFaces.run`.
- `queueWork`: chýbajúca cesta → `settled` (v rozsahu aj mimo); v rozsahu a existuje → `process`; mimo rozsahu a
  existuje → ani jedno, ostane vo fronte (R7). Volajúci: `RefreshFaces.refreshAll`.
- `repairPick`: prvých `max` povolených zo vzorky, v poradí vzorky. Volajúci: `RefreshFaces.repairUnembedded`.
- `shownDone` (T13 – jedno pravidlo pre VŠETKY ukazovatele priebehu línie, nahrádza doslovné O8 a M7):
  `inScope <= 0` → `total`; inak `done.toLong() * total / inScope` orezané do `0..total`. Menovateľ sú všetky
  položky, na začiatku 0, na konci plné číslo. Volajúci: `RefreshFaces.run`, `FaceMetaBackfill.runAll`,
  `EmbedVersionRules.V2Progress.shown` (krok 7).
- `rescoped` (T16 – obnova rozsahu po dávkach vo všetkých dlhých behoch, tá istá konštanta
  `RefreshFaces.RESCOPE_EVERY = 200`): lenivá postupnosť. Pred položkou s indexom 0, `every`, 2·`every`, …
  zavolá `newScope()`. `null` (rozsah sa nedal prečítať) → `onUnreadable()` raz a postupnosť skončí. Inak vydá
  položky, ktorých cestu pustí aktuálny `allows` (raz na položku); ostatné preskočí. `every > 0` (inak
  `IllegalArgumentException`). Volajúci: `RefreshFaces.run` (cez súkromnú `refreshInScope`),
  `FaceMetaBackfill.runAll` (obe slučky), `FaceReembedV2.runRound`, `FaceReembedV2.catchUp`. `newScope` je vždy
  `{ IndexScope(ctx).let { s -> if (s.reliable) s::allows else null } }`.

### Krok 5
```kotlin
data class MetaWork(val paths: List<String>, val skipped: Set<String>)
fun metaWork(paths: List<String>, allows: (String) -> Boolean): MetaWork
fun skipPrint(paths: Collection<String>): String
enum class MetaDecision { RUN, STORE_SKIPPED, NOTHING }
fun metaDecision(
    reliable: Boolean, passAt: Long, newNeedingMeta: Int, skippedNow: String, skippedStored: String?,
): MetaDecision
```
Volajúci: `FaceMetaBackfill.runAll` (trikrát, T15: tretie volanie len pre menovateľ) a
`FaceMetaBackfill.isPending` (dvakrát, oddiel 6.2). `skipPrint` = odtlačok množiny podľa O5 („počet:súčet",
FNV-1a 64). Pravidlá v 6.2.

### Krok 6
```kotlin
data class FacePaths(val inScope: List<String>, val outOfScopeExists: Boolean)
fun findFacePaths(exact: List<String>, allows: (String) -> Boolean, exists: (String) -> Boolean): FacePaths
```
`exists` sa volá len pre cesty mimo rozsahu (stat na „chýba", R1) a len kým nie je `true`. Volajúci:
`FamilyFaces.lookupFace` – dvakrát, pre presné cesty a pre aliasy (T21).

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
Počet spracovaných ciest, ktoré sú v `allowed`. Volajúci: `IndexStatus.all` (riadok „faces") cez súkromnú
`IndexStatus.facesDone`. K tomu v `K/helpers/IndexStatus.kt` (T17): cache `facesDoneCache` s
`FACES_DONE_TTL_MS = 5_000L` a `@VisibleForTesting internal fun resetCaches()` (len pre testy).
Krok 8 navyše len preverí `SettingsActivity.updateFaceIndexingSummary` (rozhodnutia, oddiel 11, mimo línie).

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
- `T/conventions/FaceScopeStaticTest.kt` – testy nad skutočným stromom; konštanta `KNOWN_GAPS_CAP` (3.6 bod 15).
- `T/conventions/FaceScopeAnalyzerTest.kt` – samotesty analyzátora nad umelými zdrojmi (reťazce v teste).

### 3.2 Skenované súbory a `READS`
`SCANNED` = `K/faces/*.kt` + `K/family/FamilySync.kt` + `K/family/FamilyFaces.kt` + (T30) `K/family/BundleApplier.kt`,
`K/family/FamilyInbox.kt`, `K/family/FamilySend.kt`, `K/family/BundleBuilder.kt`, `K/family/PeopleBackup*.kt`
(dnes `PeopleBackup.kt`, `PeopleBackupExtras.kt`, `PeopleBackupFormat.kt`, `PeopleBackupUi.kt`).
`READS` (text volania; vlastná deklarácia `fun x(` sa nepočíta):
`UprightDecoder.decode(`, `UprightDecoder.uprightSize(`, `UprightDecoder.isTransformed(`, `FullResCrop.open(`,
`rawGeometry(`, `readPhotoGeometry(`, `geometryOf(`, `verifyNow(`, `FaceTakenAt.of(`, `FaceTakenAt.batch(`,
`keyFor(`, `ContentKey.compute(`, `extraFaces(`, `detectAndInsert(`, `ExifInterface(`, `BitmapFactory.decode`,
`BitmapRegionDecoder`, `ImageDecoder.`, `FileInputStream(`, `RandomAccessFile(`, `openInputStream(`,
`MediaMetadataRetriever`, `ZipFile(`, `.inputStream()`, `.readBytes()`, `.verify(`, `uprightBox(`,
`localBoxes(`, `refFor(`, `findFace(`. `lookupFace(` do `READS` nepatrí: `findFace` sa v kroku 6 stane obalom
bez čítania a z inventára vypadne, inventárom je `lookupFace` (obsahuje `keyFor(`, `localBoxes(`).
Inventár = funkcie so slovom z `READS` + funkcie, ktoré v tom istom súbore volajú súkromnú funkciu inventára +
(od kroku 3, T9) funkcie, ktoré volajú `FaceRelinker.followMoves(` (vstupy, ktoré menia cesty tvárí).
Dnes má inventár asi 70 funkcií v `K/faces/` a dvoch súboroch `family/` (zoznam v `tvare-1.md`, príloha A);
súbory pridané podľa T30 ho zväčšia – krok 1 ich zaradí.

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
val KNOWN_GAPS: Map<String, String>  // kľúč → "krok N: dôvod" alebo "mimo línie: dôvod"; len zmenšovať
```
`callers` sú cesty relatívne k `K/` (napr. `"extensions/Activity.kt"`).
Súkromná funkcia smie mať vlastný záznam len vtedy, keď ju volá kód mimo funkcie (inicializácia vlastnosti,
`init`). Dnes jediný prípad: `FaceEmbedder.loadModel` (`NOT_PHOTO`, súbor modelu).
`KNOWN_GAPS` sú LEN medzery statického testu. Známe obmedzenia správania (T1, T7, T14, O4) do nich nepatria;
sú v dodatku `SPOLOCNE.md`, oddiel „Známe obmedzenia línie" (T30).

### 3.4 Brána a identifikátor rozsahu
- Identifikátor rozsahu `<id>` v tele funkcie je jedno z: lokálna `val x = IndexScope(…)`; vlastnosť `class`
  inicializovaná `IndexScope(…)` (dnes `FamilyFaces.scope`, `BundleApplier.scope`, `BundleBuilder.scope`) –
  NIKDY vlastnosť `object`, `companion object` ani vlastnosť na úrovni súboru (T24, 3.6 bod 16); parameter typu
  `IndexScope`, ale LEN v súkromnej funkcii. Nesúkromná funkcia v `SCANNED` s parametrom typu `IndexScope` =
  chyba testu (N4: rozsah vzniká vo vstupe a súkromným pomocníkom sa len podáva).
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
15. Od kroku 1 (T30): `KNOWN_GAPS.size == KNOWN_GAPS_CAP` (konštanta v `FaceScopeStaticTest`). Krok, ktorý
    medzeru zavrie, ju vymaže a strop zníži o toľko, koľko vymazal. Pridanie medzery bez zvýšenia stropu test
    zhodí; zvýšenie stropu musí krok vo výsledku zdôvodniť.
16. Od kroku 6 (T24, O2): `IndexScope(`, `FamilyFaces(`, `LocalFamilyState(`, `FamilyLocal(` a `OpRecorder(` sú
    v `K/**/*.kt` len v tele funkcie alebo v inicializácii vlastnosti `class` (aj `by lazy`), nie v `object`,
    `companion object` ani na úrovni súboru.
17. Od kroku 4 (T16): každá funkcia z oddielu 2 („`rescoped`", zoznam volajúcich) volá `ScopeWork.rescoped(`
    s argumentom `RESCOPE_EVERY` a `IndexScope(` v jeho argumentoch; čítačka slučky (`refreshPhoto(`,
    `fillMeta(`, `fillQuality(`, `processPhoto(`) je v tele až za `ScopeWork.rescoped(`. Krok 4 pridá kontrolu
    pre `RefreshFaces`, kroky 5 a 7 pre svoje funkcie.

### 3.7 `KNOWN_GAPS`, `WORK` a `RELIABLE` po krokoch
Krok 1 zapíše všetky riadky, ktorých funkcia dnes existuje, a `KNOWN_GAPS_CAP` = ich počet. Každý krok vymaže
medzery, ktoré zavrel, a strop zníži.

| Krok | Medzery, ktoré zavrie |
|---|---|
| 2 | `FaceRelinker.relink`, `FaceRelinker.findCandidates`, `RelinkData.precomputeKeys`, `FamilySync.prepareFaceKeys` |
| 4 | `RefreshFaces.run`, `.refreshPaths`, `.refreshAll`, `.repairUnembedded`, `FaceIndexer.maybeRepairUnembedded` |
| 5 | `FaceMetaBackfill.run`, `FaceMetaBackfill.runAll`, `FaceMetaBackfill.isPending` (krok 1 ho zapíše vždy) |
| 6 | `FamilyFaces.findFace` (dnes je brána len pre aliasy; zlyhá na `WORK`) |
| 7 | `FaceReembedV2.run`, `FaceReembedV2.migrate`, `FaceReembedV2.runRound` |

Medzery v súboroch pridaných podľa T30, ktoré línia nezavrie, majú hodnotu `mimo línie: dôvod` a idú aj do
`found_outside`. Po kroku 7 v `KNOWN_GAPS` ostanú LEN také.

`WORK` (funkcia → čistá funkcia [zdroje]):
- `FaceRelinker.findCandidates` → `ScopeWork.split` [`queryImagesWithSize`, `hiddenTwin`];
- `RelinkData.precomputeKeys` → `ScopeWork.keysToCompute` [`paths`];
- `FamilySync.prepareFaceKeys` → `ScopeWork.keysToCompute` [`getPathsWithFaces`];
- `RefreshFaces.run` → `ScopeWork.refreshWork` [`getProcessedPaths`];
- `RefreshFaces.refreshAll` → `ScopeWork.queueWork` [`paths`];
- `RefreshFaces.repairUnembedded` → `ScopeWork.repairPick` [`getPathsWithUnembeddedFaces`];
- `FaceMetaBackfill.runAll` → `ScopeWork.metaWork` [`getPathsNeedingMeta`, `getPathsNeedingQuality`];
- `FaceMetaBackfill.isPending` → `ScopeWork.metaWork` [`getPathsNeedingMeta`, `getPathsNeedingQuality`]
  už od kroku 1 (krok 1 ho zapíše aj do `RELIABLE` a do `KNOWN_GAPS` ako „krok 5: …"); krok 5 pridá zdroj
  `getPathsNewNeedingMeta` (T15, T19);
- `FamilyFaces.findFace` → `ScopeWork.findFacePaths` [`pathsFor`]; krok 6 presunie kľúč vo `WORK` a v `ENTRIES`
  na `FamilyFaces.lookupFace` so zdrojmi [`pathsFor`, `aliases`] (T21) a `findFace` z `ENTRIES` vymaže (už nie
  je v inventári); medzeru `FamilyFaces.findFace` z `KNOWN_GAPS` vymaže a `KNOWN_GAPS_CAP` zníži o 1
  (`lookupFace` v `KNOWN_GAPS` nie je);
- `FaceReembedV2.migrate` → `EmbedVersionRules.tallyOf` [`getFaceRefs`];
- `FaceReembedV2.runRound` → `ScopeWork.v2Todo` [`getFaceRefs`];
- krok 7 pridá `FaceReembedV2.catchUp` → `ScopeWork.v2CatchUp` [`getPathsWithUnembeddedFaces`].

`RELIABLE`: `RefreshFaces.run`, `FaceIndexer.maybeRepairUnembedded`, `FaceMetaBackfill.run`,
`FaceMetaBackfill.isPending` (od kroku 1), `FaceReembedV2.migrate`; krok 7 pridá `FaceReembedV2.catchUp`.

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
Krok 3 pridá do `ENTRIES` `FaceRelinker.followMoves` aj `FaceRelinker.followFolderRename`, obe `GATED` (T9).

## 4. Osoba bez odtlačkov (R10a, krok 1)

- `Person.unembeddedPaths: List<String> = emptyList()` – `K/faces/Person.kt`, posledný parameter. Rôzne cesty
  priradených tvárí bez odtlačku. Nejde do `faces`, `cover`, `faceCount` ani `photoPaths`.
- `PersonGrouper.unembeddedIds(assignments: List<FaceAssignmentEntity>, embedded: List<FaceEntity>): List<Long>`
  – id priradení, ktoré v `embedded` nie sú; vzostupne, bez opakovania.
- `PersonGrouper.withUnembedded(persons: List<Person>, assignments: List<FaceAssignmentEntity>,
  unembedded: List<FaceEntity>): List<Person>` – doplní pole podľa `personId` z priradení; tvár s odtlačkom
  preskočí; poradie osôb a ostatné polia nemení.
- `PersonGrouper.visiblePerson` – podpis bez zmeny, nová logika podľa tabuľky R10a (`tvare-1.md`, bod 5).
  Poradie O4: riadok 2 (zámok) má prednosť pred riadkom 4.
- `PeopleIndex.build` volá `withUnembedded` hneď po `confirmedPersons`, pred skorým návratom. `classify` pole
  prenesie cez `copy`. `FaceVisibility.filterPersons` a odberatelia (`PeopleActivity`, `PersonActivity`, E1a
  `SearchTab`, `PeopleAdapter`) sa nemenia.
- Povinný test celej cesty `PeopleIndex.get` → `withUnembedded` → `FaceVisibility.filterPersons` (T29): v kroku 1
  pred prepnutím (`T/ui/PeopleIndexScopeTest.kt`), v kroku 7 po prepnutí na v2 (`T/ui/FaceV2ScopeTest.kt`).

## 5. Relinker a presuny (kroky 2 a 3)

### 5.1 Krok 2 – rozsah v relinkeri a kľúčoch
- `FaceRelinker.relink(context, dao, running)`: podpis bez zmeny, vnútri `val scope = IndexScope(app)`.
- `findCandidates(…, scope)` (súkromná): riadky `queryImagesWithSize` a `hiddenTwin` idú cez
  `ScopeWork.split(…, scope::allows)` PRED `candidate` (stat, `keyFor`). Kandidát mimo rozsahu sa nečíta a do
  `RelinkPlanner.plan` nevstúpi, takže zhodu nerobí nejednoznačnou (R2).
- `apply(…, scope)` (súkromná): pred `keyFor(new)` aj pred `rawGeometry(new)` znova `scope.allows(new)`, inak
  `SKIPPED`. Pri `Outcome.MOVED` po úspešnom `move` volá `FaceRefreshQueue.rename` (nález 5) a N11.
- T10: `transferAssignments` vracia `Boolean` (`false`, keď `RelinkData.rawGeometry(new)` je `null` a nič sa
  nezapísalo); `apply` vtedy vráti `Outcome.SKIPPED` namiesto `TRANSFERRED`, takže `relinkMissing` pár do
  `faces_relink_transferred` nezapíše a ďalší beh ho skúsi znova. (T10 funkciu menuje `relinkOne`; v strome
  `6cde62900` je to `FaceRelinker.apply`.)
- `RelinkPlanner.needsMeta(faces: List<FaceEntity>): Boolean` – podmienka N11 zhodná s dotazom
  `FaceDao.countNewNeedingMeta` (`quality == null || takenAt == null || boxSpace == FaceBoxSpace.UNKNOWN`) (T4).
- `RelinkData.precomputeKeys(app, keys, paths, running)`: podpis bez zmeny; vnútri `IndexScope(app)` a
  `ScopeWork.keysToCompute`.
- `FamilySync.prepareFaceKeys(force)`: vnútri `IndexScope(app)` a `ScopeWork.keysToCompute`, aj pri `force` (R8).
- `FaceRefreshQueue.rename(context: Context, oldPath: String, newPath: String)`: pod tým istým `lock` ako
  `update`. Keď `oldPath` vo fronte nie je, nespraví nič (P6).
- `FaceMetaBackfill.markPending(context: Context)`: zapíše `face_meta_pass_at = 0` a zvýši
  `face_meta_mark_gen`, pod zámkom objektu `FaceMetaBackfill`. Volá sa pri `MOVED`, keď
  `RelinkPlanner.needsMeta(staré tváre)` a `scope.allows(new)` (N11).
- `FaceMetaBackfill.run`: na začiatku prečíta `face_meta_mark_gen`, na konci zapíše cez
  `ScopeWork.passAtAfterRun` pod tým istým zámkom (P7).
- `FaceRotation.onRewritten`: po `forgetCaches` a pri `faceCount > 0` `ContentKeyStore(…).keyFor(path)` v `try`,
  potom `FaceRefreshQueue.add` (nález 4). Druh `USER_ACTION`.
- P6 sprísnenie `RefreshFaces.refreshAll` sa NEROBÍ (T8): zmazaná fotka s tvárami by ostala vo fronte natrvalo.
  Súbeh fronty ide do rizík.

### 5.2 Krok 3 – známa dvojica stará → nová (R11)
V `K/faces/RelinkPlanner.kt` (čisté):
```kotlin
enum class MoveOrigin { RENAME, FOLDER_RENAME, MOVE }
data class MovedFile(
    val old: String, val new: String, val origin: MoveOrigin,
    val sizeBefore: Long? = null, val mtimeBefore: Long? = null,
)
data class MoveFacts(
    val oldExists: Boolean, val newIsFile: Boolean, val newLength: Long, val newMtime: Long,
    val oldHasFaces: Boolean, val keySize: Long?, val keyMtime: Long?,
)
fun acceptKnownMove(move: MovedFile, facts: MoveFacts): Boolean
fun carryKey(move: MovedFile, facts: MoveFacts): Boolean
fun folderPairs(oldDir: String, newDir: String, paths: Collection<String>): List<MovedFile>
fun movesInto(
    sources: List<String>, destination: String, exists: (String) -> Boolean,
    sizeOf: (String) -> Long?, mtimeOf: (String) -> Long?,
): List<MovedFile>
```
- `acceptKnownMove` (O3, T6): `old != new`, `!oldExists`, `newIsFile`, `oldHasFaces`. Veľkosť: `sizeBefore != null`
  → `newLength == sizeBefore`; inak `keySize != null` → `newLength == keySize`; inak `true` len pri
  `origin != MOVE` (vlastné premenovanie súboru alebo priečinka na tom istom úložisku – pár je presný z povahy
  veci). `MOVE` bez merania a bez riadku `content_keys` sa NENASLEDUJE.
- `carryKey` (T7 – platnosť riadku `content_keys` sa overuje voči ZDROJU): `keySize == null || keyMtime == null`
  → `false`. (a) `sizeBefore != null && mtimeBefore != null` → `keySize == sizeBefore && keyMtime == mtimeBefore
  && newLength == sizeBefore`. (b) inak pri `origin != MOVE` → `keySize == newLength && keyMtime == newMtime`.
  (c) inak `false`.
- `folderPairs`: cesty s predponou `"$oldDir/"` (aj podpriečinky) → `MovedFile(p, nová, FOLDER_RENAME)`;
  `"/a/bc/x"` nie je pod `"/a/b"`; koreň alebo `oldDir == newDir` → prázdne.
- `movesInto` (T12, P3 – cesta sa nikdy neháda): cieľ = `destination.trimEnd('/') + "/" + meno zdroja`. Pár len
  keď (a) zdroj ≠ cieľ, (b) cieľ je v dávke jedinečný (porovnanie `lowercase()`; pri kolízii sa vynechajú VŠETKY
  kolidujúce zdroje), (c) cieľ pred presunom neexistoval (`exists`). Inak `MovedFile(src, cieľ, MOVE,
  sizeOf(src), mtimeOf(src))`. Podmienku „po presune cieľ existuje a má `length == sizeBefore`" stráži
  `acceptKnownMove`.

V `K/faces/FaceRelinker.kt`:
```kotlin
private sealed interface NewKey { object Compute : NewKey; data class Carry(val row: ContentKeyEntity?) : NewKey }
private fun apply(/* dnešné */, newKey: NewKey, mayTransfer: Boolean, scope: IndexScope): Outcome
fun followMoves(context: Context, moves: List<RelinkPlanner.MovedFile>)
fun followFolderRename(context: Context, oldDir: String, newDir: String)
```
- `Compute` = dnešné `keyFor(new)`. `Carry(row)`: keď `row != null && carryKey(move, facts)`,
  `upsert(row.copy(path = new, size = newLength, mtime = newMtime))` – `content_key` aj `computed_at` ostávajú
  (O7). Inak sa nový riadok nevytvorí: v rozsahu ho dopočíta `precomputeKeys`, mimo rozsahu fotka ostane bez
  kľúča (známe obmedzenie T7). Potom `forget(old)`. Súbor sa nečíta.
- `Transfer` pri `!mayTransfer` → `SKIPPED` bez zápisu do `faces_relink_transferred`.
- `followMoves`: vlastný `IndexScope`, len `Move` s `Carry`, `mayTransfer = false`, nikdy nevyhodí výnimku.
  Volať z pozadia. Idempotentná: druhé volanie pre ten istý pár nič nespraví (`acceptKnownMove` zlyhá).
  `Carry` platí aj pre cestu mimo rozsahu (Z1 dovoľuje zmenu ciest v DB); `markPending` len pri `allows(new)`.
- `followFolderRename`: `getPathsWithFaces` → `folderPairs` → `followMoves`.
- Spoločný súkromný zámok `applyLock` len okolo `apply` (nie okolo `precomputeKeys`).
- Druh: obe sú `GATED`, obe v `ENTRIES` (T9) aj v `TASK_ENTRIES`.

### 5.3 Miesta volania (P3, P4)
- `extensions/Context.kt` `updateDBMediaPath(oldPath, newPath, followFaces: Boolean = true)` →
  pri `followFaces` `followMoves(listOf(MovedFile(old, new, RENAME)))`. Premenovanie jedného súboru, skrytie a
  odkrytie (dnes 5 volajúcich).
- `extensions/Activity.kt` `updateFavoritePaths` → `updateDBMediaPath(…, followFaces = false)` (cesta pri
  konflikte je uhádnutá; presun nasleduje len obal v `tryCopyMoveFilesTo`).
- `extensions/Activity.kt` `tryCopyMoveFilesTo` → pri PRESUNE (nie kópii) pred `copyMoveFilesTo`
  `RelinkPlanner.movesInto` (stat veľkosti a času zdrojov), po callbacku `followMoves`. Pokryje aj
  `DirectoryAdapter.copyMoveTo`.
- `extensions/Activity.kt` `restoreRecycleBinPaths` → `followMoves`, len keď cieľ ≠ pôvodná cesta (P4);
  `sizeBefore` = overená veľkosť kópie, `mtimeBefore` = čas súboru v Koši pred kópiou.
- `sync/PcDeleter.kt` `PcBin.restore` (súkromnú `restoreOne` nemení, T5) → to isté (P4); `sizeBefore` =
  `item.size`, `mtimeBefore` = `item.binFile.lastModified()` pred obnovou.
- `adapters/DirectoryAdapter.kt` `renameDir` (jeden priečinok) → `followFolderRename` v tom istom callbacku ako
  presun zámku (D16). Línia „zámok" je v strome skôr (T11).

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
- N10, T16: `RefreshFaces.RESCOPE_EVERY = 200` (`internal const`). Slučka cez `ScopeWork.rescoped` v súkromnej
  `refreshInScope`; pri `onUnreadable` beh skončí chybou `tz_scope_unreadable`.
- Priebeh (T13): `onProgress(ScopeWork.shownDone(done, work.total, work.paths.size), work.total)`; na konci
  úspešného behu `onProgress(total, total)`.
- `refreshPaths(context, paths)`: vlastný `IndexScope`; `refreshAll(…, scope)` cez `ScopeWork.queueWork`.
  Cesta mimo rozsahu ostane vo fronte (R7). Chýbajúca je vybavená ako dnes.
- `repairUnembedded(context: Context, dao, models, maxPhotos, active)` – pribudne `context` (N4, O2). Vzorka
  `dao.getPathsWithUnembeddedFaces(RefreshFaces.REPAIR_SAMPLE)`, `REPAIR_SAMPLE = 5000`, výber
  `ScopeWork.repairPick(…, scope::allows, maxPhotos)` (N14).
- `FaceIndexer.maybeRepairUnembedded`: pred zápisom `faces_embed_repair_at` overí `IndexScope(context).reliable`.
  Viditeľnosť `@VisibleForTesting internal` (T20: stráž musí mať test).
- R6, T18: veta do `reembed_confirm` (oddiel 10).

### 6.2 Krok 5 – `FaceMetaBackfill`
- `run` vytvorí `IndexScope`. Pri `!reliable` nezapíše nič a skončí cez `onDone(false)`.
- `runAll(app, models, scope, onProgress): Set<String>?` (`null` = beh sa zastavil, inak preskočené cesty):
  `ScopeWork.metaWork` pre `getPathsNeedingMeta()`, pre `getPathsNeedingQuality()` na menovateľ a znova pre
  `getPathsNeedingQuality()` po prvej slučke (T15). `FaceTakenAt.batch` len nad cestami v rozsahu. Obe slučky
  cez `ScopeWork.rescoped` (T16). Priebeh `ScopeWork.shownDone` (T13).
- Po dokončení: `face_meta_skipped = ScopeWork.skipPrint(skipped)` (text „počet:súčet", O5);
  `face_meta_pass_at` cez `passAtAfterRun`.
- `isPending`: `metaDecision(reliable, passAt, newNeedingMeta, skippedNow, skippedStored)`, kde
  `skippedNow = skipPrint(metaWork(getPathsNeedingMeta() + getPathsNeedingQuality(), scope::allows).skipped)` a
  `newNeedingMeta = metaWork(getPathsNewNeedingMeta(passAt), scope::allows).paths.size` (T19, pozri nižšie).
  Len DB a `allows`, bez stat. Pri `STORE_SKIPPED` uloží `skippedNow`. `isPending` vráti `true` len pri `RUN`.
- `metaDecision` (O5, T14): `!reliable` → `NOTHING`; `passAt == 0` → `RUN`; `newNeedingMeta > 0` → `RUN`;
  `skippedNow == skippedStored` → `NOTHING`; počet pred `:` v `skippedNow` > počet v `skippedStored` (`null` alebo
  neplatný text = `-1`) → `STORE_SKIPPED` (N15); inak → `RUN` (niečo sa vrátilo do rozsahu, alebo rovnaký počet
  s iným súčtom = výmena zámku).
- T19 – nové tváre sa rátajú len v rozsahu: `FaceDao.getPathsNewNeedingMeta(since: Long): List<String>` =
  `SELECT DISTINCT media_full_path FROM faces WHERE detected_at > :since AND (quality IS NULL OR taken_at IS NULL
  OR box_space = 0)` (nový dotaz, len text; entita, stĺpce ani verzia faces.db sa nemenia). Tvár mimo rozsahu
  (aj s `detectedAt` v budúcnosti) tak `RUN` nespúšťa; sleduje ju odtlačok `face_meta_skipped`. Tvár v rozsahu
  s `detectedAt` v budúcnosti spúšťa `RUN`, kým má neúplné údaje a kým ju hodiny nedobehnú; pri nejasnom
  rámčeku (`box_space` ostane 0) to platí ako dnes (T31). `countNewNeedingMeta` sa nemaže. Odchýlka od
  doslovného znenia T19 (`minOf(detectedAt, now)`) – dôvod v oddiele 12.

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
  `Defer(Reason.OUT_OF_SCOPE, SCOPE_WAIT_PREFIX + contentKey)`. Poradie: najprv osoba, potom tvár (T25).
- `ApplyReport.outOfScope: Int = 0` – zvyšuje sa pri `OUT_OF_SCOPE` namiesto `deferred`; nikde sa neukazuje.
- `FaceRef` je tu `family.FaceRef(contentKey, boxes)`, nie `faces.FaceRef(id, mediaFullPath)`.

V `K/family/PeopleBackupExtras.kt`:
- `ExtrasTarget.lookupFace(ref: FaceRef): FaceLookup` – predvolená metóda ako pri `FamilyState`.
- `ExtrasReport.outOfScope: Int = 0` – `plan` pri `OutOfScope` zvýši toto, nie `missing` (M3). Neznáma osoba →
  `missing` pred kontrolou rozsahu (T25).

V `K/family/FamilyFaces.kt`:
- `lookupFace(ref): FaceLookup` – presné cesty cez `ScopeWork.findFacePaths(…, scope::allows, …)` a aliasy cez
  druhé volanie `findFacePaths` (T21). Mimo rozsahu sa nevolá `keyFor` ani `localBoxes`. `Found` pri zhode
  v rozsahu (aj cez alias); inak `OutOfScope`, keď `outOfScopeExists` pri presných cestách alebo aliasoch; inak
  `NotHere`. Cesta mimo rozsahu, ktorá neexistuje, je `NotHere`.
- `findFace(ref)` = `(lookupFace(ref) as? FaceLookup.Found)?.id`.
- Rozsah ostáva vlastnosťou inštancie (`scope`, O2): inštancia žije najviac jeden príjem alebo jednu obnovu.

V `K/family/FamilyDaos.kt` (`OpDao`, len texty dotazov):
- `deferOpScope(opId: String, waitKey: String)` =
  `UPDATE ops SET wait_key = :waitKey, deferred_at = NULL WHERE op_id = :opId`.
- `getScopeWaitingOps(): List<OpEntity>` = `applied_at IS NULL AND parked_at IS NULL AND
  wait_key LIKE 'scope:%'`, `ORDER BY lamport, device_id, op_id`. `countScopeWaitingOps(): Int` – tá istá podmienka.
- `unparkNewKeys(): Int` – `parked_at = NULL, deferred_at = NULL` pre neaplikované operácie, ktorých `wait_key`
  je v `content_keys` s `computed_at > parked_at` (M8, O7) a ktorých `device_id LIKE 'backup:%' OR device_id IN
  (SELECT device_id FROM peers)` (T22). Kľúč spočítaný pred zaparkovaním operáciu nevráti (žiadny kolobeh).
- `countUnparkableOps(): Int` – `SELECT COUNT(*)` s tou istou podmienkou ako `unparkNewKeys` (T23).
- `parkStale`: pribudne `AND wait_key NOT LIKE 'scope:%'`.
- `countFaceOpsWaiting`: pribudne `AND (wait_key IS NULL OR wait_key NOT LIKE 'scope:%')`.
- `READY` sa nemení. Kľúč `scope:…` READY nesplní (nie je v `content_keys` ani `bundle_inbox`).

V `K/family/FamilyLocalState.kt` a `FamilySync.kt`:
- `LocalOpStore.pending()`: `unparkNewKeys()` → `parkStale` → `getPendingOps` a ZA nimi `getScopeWaitingOps`
  (M2: bežné idú prvé; výber nemá limit).
- `LocalOpStore.deferred`: pri predpone `scope:` volá `deferOpScope`. Cache `deferredWith` sa naplní aj pre
  čakajúce na rozsah, takže zápis je len pri zmene kľúča.
- `FamilySync.hasPendingOps()` = `countPendingOps(…) + countScopeWaitingOps() + countUnparkableOps() > 0` (O6, T23).

R9b: `PeopleBackupUi.restore` skladá hlásenie cez čistú funkciu (T25)
`internal fun restoreMessage(base: String, extras: String, scopeNote: String, outOfScope: Int): String` na úrovni
súboru `K/family/PeopleBackupUi.kt`: `base + extras`, a keď `outOfScope > 0`, navyše `"\n\n" + scopeNote`.
Volajúci podá `r.outOfScope + e.outOfScope` a `getString(R.string.tz_restore_scope_note)` (M10). Bez počtu.
Žiadna zmena entity `OpEntity`, stĺpcov ani verzie family.db. Room exportuje schému, nie texty dotazov.

## 8. Prepočet v2 a dobehnutie (krok 7, posledný)

V `K/faces/EmbedVersionRules.kt`:
```kotlin
class Tally(/* dnešné */, val outOfScope: Int = 0, val scopeReliable: Boolean = true)
data class V2Progress(val done: Int, val inScope: Int, val total: Int) {
    val shown: Int get() = ScopeWork.shownDone(done, total, inScope)
}
fun tallyOf(
    faces: List<FaceRef>, entries: Map<Long, FaceV2Staging.Entry>, allows: ((String) -> Boolean)?,
    exists: (String) -> Boolean, mounted: (String) -> Boolean, twinOutOfScope: (String) -> Boolean,
): Tally
fun progressOf(
    faces: List<FaceRef>, entries: Map<Long, FaceV2Staging.Entry>, allows: ((String) -> Boolean)?,
): V2Progress
fun catchUpNeeded(state: Int?, tries: Int, detectedAt: Long, switchedAt: Long): Boolean
```
- `readyToSwitch(t)`: `!scopeReliable` → `false`; `done + missing + failedExhausted + outOfScope < total` →
  `false`; strop `missing > total * MAX_MISSING_FRACTION` bez zmeny. Ráta len `missing`, na `outOfScope` strop
  nie je.
- `tallyOf` nahradí súkromné `FaceReembedV2.tally`. Poradie pre tvár: `STATE_DONE` → `done`; inak
  `allows == null` → dnešné pravidlá a `scopeReliable = false`; inak `!allows(path)` → `outOfScope` (bez
  `exists`, `mounted`); inak dnešné pravidlá; chýbajúci súbor s `twinOutOfScope(path)` → `outOfScope` (N3, len
  počítanie, nič sa nezapíše). `FaceReembedV2.migrate` sčíta dvakrát: druhé sčítanie s dvojčatami len keď prvé
  neprepne a má `missing > 0` (T28).
- `twinOutOfScope` zostaví súkromná `FaceReembedV2.outOfScopeTwins` z `RelinkData.queryImagesWithSize` (meno
  súboru) a statu dĺžky riadku mimo rozsahu voči veľkosti starej cesty z `content_keys`. Bez riadku
  `content_keys` dvojča nie je.
- `progressOf` (T13 – nahrádza doslovné M7): `total` = všetky tváre; `inScope` = tváre v rozsahu; `done` = tváre
  v rozsahu s riadkom `DONE`; `allows == null` → `V2Progress(DONE všetkých tvárí, total, total)`. Riadky staging
  bez tváre sa nerátajú. Zobrazené číslo je `shown`; nikdy nad `total`. Volajú ju `FaceReembedV2.runRound`,
  `FaceReembedV2.progress` aj cesta `SettingsActivity.pollFaceV2Summary` – všetky dávajú rovnaké číslo.
- `catchUpNeeded` (M5): `STATE_MISSING` → áno; `STATE_FAILED` a `tries < MAX_TRIES` → áno (aj `tries = 0` zo
  zálohy v1); bez riadku a `detectedAt < switchedAt` → áno; inak nie.
- Ak `FaceV2Staging.Entry` v teste JVM nejde načítať, krok 7 použije čistý typ so `state` a `tries` a napíše to.

V `K/faces/FaceV2Staging.kt`: `fun exists(context: Context): Boolean` = `getDatabasePath(DB_NAME).exists()`.
DB nevytvorí.

V `K/faces/FaceReembedV2.kt`:
```kotlin
private interface V2Sink {
    fun done(items: List<Triple<Long, ByteArray, ByteArray?>>)
    fun failed(items: List<Pair<Long, ByteArray?>>, state: Int)
}
private fun processPhoto(
    dao, path, candidates, models, accept: (FaceEntity) -> Boolean, sink: V2Sink,
): Pair<Int, Set<Long>>
internal fun catchUp(context: Context, dao: FaceDao, models: FaceModels, active: () -> Boolean)
internal const val CATCH_UP_SAMPLE = 5000
internal const val CATCH_UP_BUDGET = 300
```
- `processPhoto` ostáva súkromná a bez parametra `staging` (O9, T27); zápis ide cez `V2Sink` po dávkach s v1
  (jedna transakcia staging na fotku ako dnes).
- Prepočet: `accept = { true }`, sink zapisuje do staging ako dnes (test: bez zmeny správania).
- Dobehnutie: `accept = { it.embedding == null }`; sink zapíše `updateEmbedding(id, v2, PIPELINE_VERSION)` a
  potom stav do staging (pokus sa ráta, `MAX_TRIES` platí). Výnimka jednej fotky → `putFailed` (T28).
- `catchUp` volá `FaceIndexer.index` pred `maybeRepairUnembedded`, s tými istými `models` a `active`, pri každom
  behu úlohy tvárí bez intervalu (T28). Beží len pri `!FaceEmbedVersion.isPending`, `switchedAt != null`,
  `FaceV2Staging.exists` a `scope.reliable`. Rozpočet `CATCH_UP_BUDGET`, pri nabíjaní bez limitu (M6). Slučka
  cez `ScopeWork.rescoped` (T16); tesne pred `processPhoto` `File(path).exists()`, inak sa pokus nezapíše.
  Priebeh sa neukazuje.
- `runRound(context, dao, staging, models, attempts, onProgress)` (súkromná): rozsah, `v2Todo`, slučka cez
  `ScopeWork.rescoped` (T16), priebeh cez `progressOf(…).shown` a `ScopeWork.shownDone` (T13).
- `migrate`: `val scope = IndexScope(context)`; pri `!scope.reliable` `return false` pred `tallyOf`.
- `finalizeSwitch` sa NEMENÍ (3.6 bod 9). `faces_v2.db` sa nikde nemaže (3.6 bod 14).
- Krok 7 bez `catchUp` je neúplný (R13).

## 9. Kľúče SharedPreferences (súbor `galeria_faces`)

| Kľúč | Typ | Krok | Píše | Číta |
|---|---|---|---|---|
| `face_meta_mark_gen` (nový) | Long | 2 | `FaceMetaBackfill.markPending` | `FaceMetaBackfill.run` |
| `face_meta_skipped` (nový) | String „počet:súčet" (O5) | 5 | `run`, `isPending` | `isPending` |
| `face_meta_pass_at` | Long | 2 | `run` cez `passAtAfterRun`, `markPending` | `isPending` |
| `faces_refresh_pending` | Set | 2, 4 | `add`, `rename`, `processAsync` | `processAsync` |
| `faces_embed_repair_at` | Long | 4 | `maybeRepairUnembedded`, len pri `reliable` | tamže |
| `faces_relink_transferred` | Set | – | `relinkMissing` len pri `TRANSFERRED` (R11 nikdy, T10) | `relinkMissing` |

Konštanty kľúčov ostávajú súkromné v triede, ktorá ich vlastní. `face_meta_skipped` sa číta cez
`prefs.all[KEY] as? String` (iný typ = `null`, nie výnimka).

## 10. Texty

Nové texty v `app/src/main/res/values/strings_tvare_zamok.xml`, predpona `tz_`. Existujúce sa upravujú na mieste.
- `reembed_confirm` (krok 4, úprava vo `values/strings.xml`, T18): pred záverečné „Spustiť?" vložiť vety
  „Fotky v zamknutých a vylúčených priečinkoch sa nespracujú. Keď zámok alebo vylúčenie zrušíš, spusti
  prepracovanie znova."
- `tz_scope_unreadable` (krok 4): „Nastavenia priečinkov sa nedali prečítať. Prepracovanie tvárí sa nespustilo."
- `tz_restore_scope_note` (krok 6): „Údaje k fotkám v zamknutých a vylúčených priečinkoch sa obnovia až po ich
  odomknutí a zopakovaní obnovy."

`tz_scope_unreadable` ide cez `onError` z `RefreshFaces.run`. Kde a ako ho appka ukáže, je neoverené
(`IndexingService`, obsluha chyby úlohy prepracovania). Krok 4 to zistí a napíše.

## 11. Čo zmluva zakazuje vo všetkých krokoch
- Zmenu Room entít, stĺpcov a verzií people.db, faces.db, extras.db, family.db. `git status --short app/schemas`
  ostáva prázdny. `faces_v2.db` nie je Room, ale ani tam sa schéma nemení. Texty dotazov DAO meniť smieš.
- Novú úlohu na pozadí, nový spúšťač, hák na zrušenie zámku. Dobehnutie je krok úlohy tvárí.
- Čítanie obsahu cesty mimo rozsahu na pozadí (Z1). Stat a MediaStore len na „chýba" a „presunulo sa".
- Číslo, z ktorého sa dá vyčítať počet tvárí alebo fotiek v zámku. Ukazovatele priebehu len cez `shownDone`
  (T13); pomer pred zamknutím a po ňom je prijaté zvyškové riziko (T32).
- Mazanie riadkov `faces`, priradení, odložených, „nie je to on" alebo operácií kvôli zámku.
- `allows`, ktoré nepochádza z `IndexScope` (`{ true }`, vlastné pravidlá).
- R12 (P1, T1) a čokoľvek z T3/T5 (mená vo výberoch, model z tvárí v zámku).
- Zlúčenie časti línie do vydávanej vetvy (T2).

## 12. Zmeny po kontrole zadaní

Dve nezávislé kontroly zadaní (kontrola údajov 7 nálezov, kontrola úplnosti 9 nálezov). Vedúci ich prijal
všetky a rozhodol v oddiele 11 rozhodnutí (T1–T30); zmluva a zadania sú s ním zosúladené. Každý nález bol
overený v strome `rel-0.69` @ `6cde62900` (worktree `wt69/rel`) alebo v podkladoch.

Formát: nález (kontrola, závažnosť, súbor) → čo sa zmenilo, alebo prečo neplatí. Spolu 16 nálezov:
15 platných a zapracovaných, 1 neplatný v tvrdení (R12), dôvod pri ňom; jeho platná časť je zapracovaná.

### Kontrola údajov (7)
1. P2 `tvare-7` – `progressOf` pripočíta tváre mimo rozsahu; zamknutie zvýši číslo v Nastaveniach o ich počet.
   Overené: `SettingsActivity.updateFaceV2Summary` ukazuje `FaceReembedV2.progress` (`tb_face_v2_pending`).
   → T13: všetky ukazovatele cez `ScopeWork.shownDone`; `progressOf` vracia `V2Progress`, ukazuje sa `shown`
   (oddiel 8, `tvare-7` body 2, 5, 6). Test: zamknutie K nehotových nezmení číslo o K.
2. P2 `tvare-3` – `movesInto` pustí dva zdroje s rovnakým menom do toho istého cieľa. Overené:
   `DirectoryAdapter.copyMoveTo` berie súbory z viacerých priečinkov. → T12: vynechajú sa VŠETKY zdroje
   s opakovaným cieľom (bez ohľadu na veľkosť písmen) aj cieľ, ktorý existoval; tri testy (5.2, `tvare-3`).
3. P2 `tvare-2` – medzistav po kroku 2 (sivá osoba ponúka zmazanie). Overené logikou relinkera. → T2: línia
   sa zlučuje len celá; `SPOLOCNE.md` („Línia") a `tvare-2` to píšu záväzne; krok 2 uvedie výnimku vo výsledku.
4. P3 `tvare-3` – kľúč sa pri `Carry` stratí, keď sa zmení `mtime`. → T7: platnosť riadku sa overuje voči
   zdroju (`mtimeBefore`), prenesený riadok dostane stat nového súboru; `RelinkPlanner.carryKey` s tabuľkovým
   testom (5.2). Zvyšok je známe obmedzenie 2 v `SPOLOCNE.md`.
5. P3 `zmluva` – medzery statického testu (`IndexScope(` v `object`, `KNOWN_GAPS` bez stráže, čítačky mimo
   `SCANNED`). → T24: 3.6 bod 16 (od kroku 6). T30: strop `KNOWN_GAPS_CAP` (3.6 bod 15) a `SCANNED` rozšírený
   o `BundleApplier`, `FamilyInbox`, `FamilySend`, `BundleBuilder`, `PeopleBackup*` (3.2, `tvare-1` príloha B).
6. P3 `tvare-5` – `detectedAt` v budúcnosti opakuje `RUN`. → T19 rozhodlo opraviť. Doslovné
   `minOf(detectedAt, now)` nepomôže: `face_meta_pass_at` je začiatok behu, vždy pred „teraz", takže
   `minOf(D, now) > passAt` platí ďalej. Zadanie preto ráta nové tváre len v rozsahu
   (`FaceDao.getPathsNewNeedingMeta` + `metaWork`, 6.2) – výsledok, ktorý T19 chcelo. Vedúci to potvrdil (T31).
7. P3 `SPOLOCNE` – záloha vynecháva mená zo zámku a hlási ich počet. Overené: `PeopleBackup.links` vynechá
   tvár bez `refFor`; `ta1_backup_omitted` a `ta1_auto_backup_omitted` ukazujú počet. → Vedúci to dal medzi
   otázky pre Lukáša (oddiel 11, „Zistené mimo línie"); `SPOLOCNE.md` to zapisuje v oddiele „Zistené mimo
   línie", kroky to nemenia.

### Kontrola úplnosti (9)
1. P2 `tvare-3` – duplicitný cieľ v `movesInto`. → Ako údaje 2 (T12).
2. P2 `tvare-7` – M7 prezradí počet tvárí v zámku. → Ako údaje 1 (T13).
3. P2 `tvare-7` – chýba test „osoba celá v zámku je skrytá" cez `PeopleIndex.build`. → T29: povinný
   Robolectric test `PeopleIndex.get` → `filterPersons` v kroku 1 (`PeopleIndexScopeTest`) aj v kroku 7 po
   prepnutí (`FaceV2ScopeTest`); oddiel 4.
4. P3 `tvare-1` – obmedzenie O4 nikde nie je. → T30: obmedzenia nie sú v `KNOWN_GAPS`, ale v `SPOLOCNE.md`,
   „Známe obmedzenia línie" (O4, T1, T7, T14, P5). Odkazy v `tvare-1`, `tvare-6`, `tvare-7` opravené.
5. P3 `tvare-4`, `tvare-5` – test nespoľahlivého rozsahu je voliteľný. → T20: povinný v oboch krokoch, aj pre
   `maybeRepairUnembedded` (`@VisibleForTesting internal`). Spoločný obal `unreadableScope` z kroku 1 (oddiel 1).
6. P3 `tvare-6` – zobrazenie vety po obnove je len `not_verified`. → T25: čistá `restoreMessage` s testom a
   statická kontrola volania (oddiel 7, `tvare-6` bod 9).
7. P3 `tvare-2` – nález 4 stráži len poradie v texte. → Test správania vo `FaceQueueMarkTest`: po
   `onRewritten` je riadok `content_keys` so statom súboru, bez tvárí nevznikne (`tvare-2`, testy).
8. P3 `zmluva` – zmluva nezodpovedá zadaniam (O3, O5, `V2Sink`, aliasy, `peers`, `countUnparkableOps`).
   → T4, T5, T14, T21–T23, T27: oddiely 2, 3, 5, 6, 7, 8 a 9 prepísané; zmluva obsahuje každé meno zo zadaní.
9. P3 – R12 nemá zadanie ani vysvetlenie. NEPLATÍ v tvrdení „nikde nevysvetlené": R12 je vylúčené s dôvodom
   P1 v oddiele 0 zmluvy, v `SPOLOCNE.md` („Čo do línie nepatrí") a v `tvare-2`, `tvare-3`, `tvare-7`. Platná
   časť (dôvod nie je na jednom mieste) je zapracovaná podľa T1: `SPOLOCNE.md`, „Známe obmedzenia línie", bod 1.

### Ďalšie zosúladenia s T1–T30 (nie nálezy kontrol)
T5 (`PcBin.restore`), T6 (`FOLDER_RENAME` bez veľkosti), T8 (P6 sa nerobí), T9 (`followFolderRename` v inventári
a `ENTRIES`), T10 (`transferAssignments` → `SKIPPED`), T11 (línia „zámok" skôr), T16 (`rescoped` vo všetkých
dlhých behoch, 3.6 bod 17), T17 (`resetCaches`, `facesDoneCache`), T18 (text `reembed_confirm`), T20 (povinné
testy nespoľahlivého rozsahu, `maybeRepairUnembedded` internal), T26–T28. Zmenené zadania: `SPOLOCNE.md` (nové
oddiely „Známe obmedzenia línie" a „Zistené mimo línie", pravidlo zlúčenia celej línie, poradie línií) a
`tvare-1.md` až `tvare-8.md`. Zálohy pôvodnej zmluvy a dodatku sú v `zadaniaTvare/tmp/`.
