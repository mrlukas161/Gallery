# Línia „Tváre a zamknuté priečinky" – krok 6 z 8: mená z prepojeného telefónu a obnova
Kľúč línie: `tvare` · vetva: `tvare-zamok` · pracovná kópia:
<scratchpad>/wt69/tvare (vytvoril ju krok 1).

## Cieľ
Operácia z prepojeného telefónu alebo zo zálohy hľadá tvár cez `FamilyFaces.findFace`. Dnes pri tom číta
súbor aj v zamknutom a vylúčenom priečinku (`keys.keyFor`, `localBoxes` → hlavička a EXIF). Po tomto kroku:
- cesta mimo rozsahu sa nečíta (R9, Z1); hľadanie vráti jeden z troch stavov: našla sa / nie je tu / mimo rozsahu;
- operácia, ktorá čaká LEN na rozsah, čaká bez časového limitu a po zrušení zámku sa použije sama (R9a, M2, M8);
- obnova zo zálohy, ktorá niečo vynechala pre rozsah, to povie jednou vetou bez počtu (R9b, M3, M10).
Počet čakajúcich na rozsah sa nikde neukazuje. Žiadna zmena entity, stĺpca ani verzie family.db.

## Podklady na prečítanie
Cesty sú v <scratchpad>/.
1. `zadania69/SPOLOCNE.md` a `zadaniaTvare/SPOLOCNE.md` (dodatok línie; pri rozdiele platí dodatok).
2. `diag/tvare-zamok/rozhodnutia-veduceho.md`: oddiel 0 (Z1, Z2), R2, R8, R9 (R9a, R9b), oddiel 5 (testy
   „operácia … staršia ako 90 dní" a „obnova zo zálohy so zámkom"), oddiel 8 (M2, M3, M4, M8, M10) a
   oddiel 10 (O2, O6, O7, O10) a oddiel 11 (T3, T21–T26, T30). Novší oddiel má prednosť.
3. `zadaniaTvare/zmluva.md`: oddiel 2 („Krok 6"), 3.2, 3.4, 3.6 (aj bod 16), 3.7 (riadok kroku 6 a `WORK`), 7,
   10, 11. Všetky mená tohto zadania v zmluve sú (T4).
4. `zadaniaTvare/mapa-mena.md`, oddiely 2 a 3 (cesta operácie, mechanizmus A, obnova).
5. `zadaniaTvare/tvare-2.md`, bod 9 (riziko „obnova počas zámku") a `tvare-5.md` (vzor testu Robolectric).
Skratky: `K/` = `app/src/main/kotlin/org/fossify/gallery/`, `T/` = `app/src/test/kotlin/org/fossify/gallery/`.

## Východiskový stav
Overené na `rel-0.69` @ `6cde62900`. `K/family/*` a `K/faces/*` sú zhodné s `fc9e04859`; `origin/ui069-e1a`
ich nemení. Čo pridali kroky 1–5 (`ScopeWork`, statický test, `prepareFaceKeys` s rozsahom), over v strome.

**`K/family/FamilyFaces.kt`** – `class FamilyFaces(context, faceDao, keys: ContentKeyStore, spaces, aliases,
verifier, clock)`, vlastnosť `private val scope = IndexScope(context)`. `findFace(ref)`:
1. `exact = keys.pathsFor(ref.contentKey)`; pre každú cestu `keys.keyFor(path) != ref.contentKey → continue`,
   potom `FaceMatch.best(ref.boxes, localBoxes(path), MIN_IOU_EXACT)` – BEZ kontroly rozsahu;
2. `aliases(ref.contentKey)` (cesty z `bundle_inbox.applied_path`, D4): preskočí `path in exact`,
   `!scope.allows(path)` a `!File(path).isFile`, potom `FaceMatch.best(…, MIN_IOU)`;
3. inak `null`.
`localBoxes` → `geometryOf` → `readPhotoGeometry` (`BitmapFactory` hlavička + `ExifInterface`) = čítanie obsahu.
Inštancie vznikajú lokálne: `LocalFamilyState` (vlastnosť), `PeopleBackup.create`, `BundleApplier`,
`FamilyRecorder`, `BundleBuilder` (vlastnosť `by lazy` v triede), `FaceMetaBackfill`. `LocalFamilyState` drží
`FamilyLocal` („jedna inštancia na jeden príjem") a `PeopleBackup.restoreExtras` (lokálna `val`). Rozsah teda
žije najviac jeden príjem alebo jednu obnovu (O2). Krok 6 ho preto NEPRESÚVA do `lookupFace` (zmluva 7).
Jediný volajúci `FamilyFaces.findFace` v `K/`: `LocalFamilyState.findFace`.

**`K/family/OpApplier.kt`** – `interface FamilyState` (`findFace(ref): Long?` bez predvolenej implementácie),
`enum class Reason` (8 hodnôt), `Decision.Defer(reason, waitKey)`, `interface OpStore` (`deferred` predvolene
nič), `data class ApplyReport(applied, skipped, deferred, duplicates, proposals, failed)`.
`OpApplier.process`: `store.pending().sortedWith(LoggedOp.ORDER)`, každá cez `applyOne`; `Defer` →
`store.deferred(op, waitKey)` a `deferred + 1`. Výber nemá limit. `FaceRules.assign` / `unassign`: najprv
`localPersonId` (inak `missingPerson`), potom `state.findFace(op.face) ?: return waitForPhoto(op.face)`;
`waitForPhoto = Defer(FACE_NOT_HERE, ref.contentKey)`. `decide` nepozná vek operácie ani `deferred_at` – stará
operácia sa po odparkovaní rieši rovnakými pravidlami ako čerstvá (M8 overené).

**`K/family/FamilyDaos.kt`, `OpDao`** (rozhranie): `READY` = `applied_at IS NULL AND parked_at IS NULL AND
(wait_key IS NULL OR wait_key = :modelWait OR kľúč v content_keys OR kľúč v bundle_inbox so stavom applied)`;
`getPendingOps` / `countPendingOps` s `READY`; `countFaceOpsWaiting` (neaplikované, nezaparkované
`assign_face` / `unassign_face`); `deferOp` = `wait_key = :waitKey, deferred_at = COALESCE(deferred_at, :now)`;
`parkStale` = `parked_at = :now` pre `wait_key IS NOT NULL AND wait_key NOT LIKE 'model:%' AND deferred_at <
:cutoff`; `parkFromDevice` (zrušenie prepojenia: odloží VŠETKY neaplikované operácie telefónu) a
`unparkFromDevice` (nové spárovanie).

**`K/family/FamilyLocalState.kt`, `LocalOpStore`**: `pending()` = `parkStale(now - PARK_AFTER_MS, now)`, potom
`getPendingOps`; cache `deferredWith[opId] = waitKey` len pri `deferredAt != null`. `deferred()` zapíše
`deferOp`, len keď sa kľúč zmenil. `PARK_AFTER_MS` = 90 dní.

**`K/family/FamilySync.kt`**: `retryPending(withKeys)` – pri `countFaceOpsWaiting() > 0` najprv
`prepareFaceKeys()`, potom `OpApplier.process(emptyList(), …)` nad novým `FamilyLocal`.
`hasPendingOps()` = `countPendingOps(modelWait) > 0`; volá ho len `FamilyAutoSync.retryPendingIfDue`
(najviac raz za `RETRY_PENDING_INTERVAL_MS` = 30 min, aj bez spárovaného telefónu pri `onAppResumed`).

**Obnova:** `PeopleBackup.restore` → `prepareFaceKeys(force = true)` → `PeopleRestore.restore` cez
`RestoreState(base) : FamilyState by base` a `RestoreOpStore` (filtruje `base.pending()` na zariadenie zálohy,
`deferred` neprekrýva → odložené operácie zálohy ostanú s `wait_key = NULL`; odloží ich až bežné opakovanie cez
`LocalOpStore`). Potom `restoreExtras`: anonymný `ExtrasTarget` s `findFace = state.findFace(ref)` a
`PeopleBackupExtras.plan` (poradie `cannot`, `ignored`, `auto`; `face == null || person == null → missing()`).
Priama časť sa neopakuje. `PeopleBackupUi.restore`: `base = fb_restore_done(…, r.deferred, …)`; `extras` =
`""`, keď `e.auto + e.cannot + e.ignored + e.missing + e.kept == 0`, inak `"\n\n" + ta1_restore_extras(…)`;
`message(base + extras)`.

**`K/family/ContentKey.kt`**: kľúč = SHA-256 v malých hex znakoch (64 znakov). Lokálny kľúč nikdy nezačína
`scope:` ani `model:` (O10). Kľúč z druhého telefónu (`OpCodec`, pole `ck`) sa NEOVERUJE – pozri riziká.

## Body práce
1. **`ScopeWork.findFacePaths` – zmluva, krok 6** (`K/faces/ScopeWork.kt`, bez Androidu a `java.io.File`):
   - `data class FacePaths(val inScope: List<String>, val outOfScopeExists: Boolean)` a
     `fun findFacePaths(exact: List<String>, allows: (String) -> Boolean, exists: (String) -> Boolean): FacePaths`.
   - `inScope` = povolené cesty v poradí vstupu, bez duplikátov. `allows` raz na RÔZNU cestu.
   - `exists` len pre cesty mimo rozsahu (stat na „chýba", R1) a len kým nie je `true` (po prvom `true` sa už
     nevolá). Nič iné sa nevolá.

2. **`FaceLookup`, `Reason.OUT_OF_SCOPE`, `ApplyReport.outOfScope`** (`K/family/OpApplier.kt`, zmluva 7):
   - `sealed interface FaceLookup { Found(id); object NotHere; object OutOfScope }` a predvolená metóda
     `FamilyState.lookupFace(ref) = findFace(ref)?.let { Found(it) } ?: NotHere` – presne podľa zmluvy.
   - `Reason.OUT_OF_SCOPE` (koniec enumu; v DB sa neukladá) a `const val SCOPE_WAIT_PREFIX = "scope:"`
     v `companion` vedľa `MODEL_WAIT_PREFIX`.
   - `FaceRules.assign` a `unassign`: poradie ostáva – najprv `localPersonId`, potom
     `when (val l = state.lookupFace(op.face))`: `Found` → `l.id` a ďalej ako dnes; `NotHere` →
     `waitForPhoto(op.face)`; `OutOfScope` → `Decision.Defer(Reason.OUT_OF_SCOPE, SCOPE_WAIT_PREFIX +
     op.face.contentKey)`. `state.findFace` sa vo `FaceRules` už nevolá.
   - `ApplyReport.outOfScope: Int = 0` (posledné pole, predvolená hodnota → staré volania sa nemenia).
     `applyOne` pri `Defer` s `reason == OUT_OF_SCOPE`: `store.deferred(op, waitKey)` ako dnes, ale
     `outOfScope + 1` NAMIESTO `deferred + 1` (M3). Pole sa nikde neukazuje.

3. **`FamilyFaces.lookupFace`** (R9, R2, Z1; zmluva 7):
   - `fun lookupFace(ref: FaceRef): FaceLookup`:
     1. `val exact = ScopeWork.findFacePaths(keys.pathsFor(ref.contentKey), scope::allows) { File(it).exists() }`;
     2. pre `path in exact.inScope`: `keys.keyFor(path) != ref.contentKey → continue`, potom `FaceMatch.best(…,
        localBoxes(path), MIN_IOU_EXACT)` → `Found`;
     3. aliasy: `val alias = ScopeWork.findFacePaths(aliases(ref.contentKey).filter { it !in exact.inScope },
        scope::allows) { File(it).exists() }`; pre `path in alias.inScope`: `!File(path).isFile → continue`,
        potom `FaceMatch.best(…, localBoxes(path), MIN_IOU)` → `Found`;
     4. `exact.outOfScopeExists || alias.outOfScopeExists` → `OutOfScope`; inak `NotHere`.
   - Mimo rozsahu sa nevolá `keyFor` ani `localBoxes` (ani nepriamo). `Found` z rozsahu má vždy prednosť (R2).
     Cesta mimo rozsahu, ktorá neexistuje, je `NotHere` (bežná 90-dňová lehota).
   - Aliasy mimo rozsahu → `OutOfScope` (T21, zmluva 7). Alias je kópia fotky z balíka s INÝM lokálnym kľúčom.
     Operácia čakajúca na alias je `READY` cez `bundle_inbox`, po 90 dňoch by sa zaparkovala a `unparkNewKeys`
     ju nevráti (jej kľúč nie je v `content_keys`). Meno by sa po zrušení zámku samo nevrátilo (Z2). Druhé
     volanie `findFacePaths` to rieši bez čítania.
   - `findFace(ref) = (lookupFace(ref) as? FaceLookup.Found)?.id` (obal bez čítania; vypadne z inventára).
   - `scope` ostáva vlastnosťou (O2). Komentár nad ňou: inštancia žije najviac jeden príjem alebo jednu obnovu.

4. **Kto volá `lookupFace`**:
   - `LocalFamilyState`: `override fun lookupFace(ref) = faces.lookupFace(ref)`; `findFace` ostáva
     (`faces.findFace`). `RestoreState` (`by base`) ho prepošle sám – stráži to test.
   - `K/family/PeopleBackupExtras.kt`: `ExtrasTarget.lookupFace(ref)` s predvolenou implementáciou podľa zmluvy;
     `ExtrasReport.outOfScope: Int = 0` (posledné pole). V `Planner` sa `target.findFace` nahradí
     `target.lookupFace`. Poradie v `cannot` a `auto` (T25): `person == null` → `missing()` (ako dnes; opakovaná
     obnova by nepomohla); `OutOfScope` → nové `outOfScope()`; `NotHere` → `missing()`; `Found` → ďalej ako dnes.
     V `ignore`: `OutOfScope` → `outOfScope()`, `NotHere` → `missing()`. Pri `OutOfScope` žiadna akcia.
   - `K/family/PeopleBackup.kt`, `restoreExtras`: anonymný `ExtrasTarget` dostane
     `override fun lookupFace(ref: FaceRef): FaceLookup = state.lookupFace(ref)`. Bez toho by predvolená metóda
     volala `findFace` a `e.outOfScope` by bol vždy 0. Stráži to statický test (bod 8).

5. **`OpDao` – len texty dotazov** (M2, M8, O7; zmluva 7). Žiadna zmena `OpEntity`, stĺpca, indexu ani verzie:
   - `deferOpScope(opId, waitKey)`, `getScopeWaitingOps()`, `countScopeWaitingOps()` – presne podľa zmluvy.
   - `parkStale`: pribudne `AND wait_key NOT LIKE 'scope:%'`.
   - `countFaceOpsWaiting`: pribudne `AND (wait_key IS NULL OR wait_key NOT LIKE 'scope:%')`.
   - `unparkNewKeys(): Int` =
     `UPDATE ops SET parked_at = NULL, deferred_at = NULL WHERE applied_at IS NULL AND parked_at IS NOT NULL
     AND EXISTS (SELECT 1 FROM content_keys c WHERE c.content_key = ops.wait_key AND c.computed_at >
     ops.parked_at) AND (device_id LIKE 'backup:%' OR device_id IN (SELECT device_id FROM peers))`.
     Posledná podmienka je T22. `parkFromDevice` pri zrušení prepojenia odloží aj
     operácie čakajúce na kľúč. Bez nej by ich `unparkNewKeys` vrátil a operácie odpojeného telefónu by sa
     použili. Zariadenie zálohy (`PeopleBackupFormat.DEVICE_PREFIX` = `backup:`) v `peers` nie je – preto `LIKE`.
     Over, či `ops` môže mať neaplikovanú operáciu vlastného zariadenia; ak áno, napíš to (podmienka ju vynechá).
   - `countUnparkableOps(): Int` (T23) – `SELECT COUNT(*)` s tou istou podmienkou ako `unparkNewKeys`. Dôvod
     pri `FamilySync` nižšie.
   - `READY`, `getPendingOps`, `countPendingOps`, `parkFromDevice`, `unparkFromDevice`, `deferOp` sa nemenia.

6. **`LocalOpStore`** (M2, O7):
   - `pending()`: `dao.unparkNewKeys()` → `dao.parkStale(…)` → `getPendingOps` a ZA nimi `getScopeWaitingOps`.
     Výsledok = bežné, potom čakajúce na rozsah, bez duplikátu (`distinctBy { it.opId }` – množiny sa
     nepretínajú, je to poistka). `OpApplier` ich potom zoradí podľa `LoggedOp.ORDER`; výber nemá limit, takže
     čakajúce na rozsah bežnú operáciu nevytlačia (M2).
   - Cache `deferredWith`: naplní sa pri `deferredAt != null` ALEBO pri `waitKey` s predponou `scope:`.
   - `deferred(op, waitKey)`: rovnaký kľúč ako v cache → nič. Predpona `scope:` → `dao.deferOpScope`, inak
     `dao.deferOp` ako dnes. Prechod `scope:k` → `k` (zámok zrušený, fotka zmizla) zapíše cez `deferOp`
     `deferred_at = now` (lehota začne odznova – správne, meria len čas, keď fotka naozaj chýba).
   - Komentár nad `pending()` doplň: čakanie na rozsah nemá lehotu; operácie sa skúšajú pri každom opakovaní
     a skúška číta len DB, rozsah a stat.

7. **`FamilySync.hasPendingOps`** (O6): `countPendingOps(modelWait) + countScopeWaitingOps() +
   countUnparkableOps() > 0`. Tretí sčítanec je T23: bez spárovaného telefónu (len obnova zo zálohy)
   nič iné `retryPending` nespustí a zaparkovaná operácia, ktorej kľúč pribudol, by ostala zaparkovaná.
   Prechod nevolá sieť ani oznámenie; interval `retryPendingIfDue` sa nemení. `countFaceOpsWaiting` čakajúce na
   rozsah neráta → kvôli nim sa nespustí `prepareFaceKeys`. Žiadna slučka: `retryPending` sa sám nevolá znova.
   `countScopeWaitingOps` a `countUnparkableOps` volá len `hasPendingOps` (statický test, bod 8).

8. **Statický test** (`T/conventions/FaceScopeInventory.kt`, `FaceScopeStaticTest.kt`, `FaceScopeAnalyzerTest.kt`):
   - zmluva 3.7: `FamilyFaces.findFace` z `KNOWN_GAPS` aj `ENTRIES` preč; `ENTRIES["FamilyFaces.lookupFace"]` =
     `GATED`; `WORK["FamilyFaces.lookupFace"]` = `ScopeWork.findFacePaths` [`pathsFor`, `aliases`] (T21).
     `KNOWN_GAPS_CAP` zníž o 1. Strom bez hlásenia.
   - `ExtrasTarget.lookupFace` a `PeopleBackupExtras.plan` sú od kroku 1 v `SCANNED` (T30); ak sa ich zaradenie
     po zmene volania (`findFace` → `lookupFace`) zmení, uprav záznam a napíš to.
   - nové kontroly (O2, T24, O6, R9b), každá so samotestom na umelom zdroji (zlá verzia → hlásenie, správna → nič):
     1. Zmluva 3.6 bod 16: `IndexScope(`, `FamilyFaces(`, `LocalFamilyState(`, `FamilyLocal(` a `OpRecorder(`
        sa v `K/**/*.kt` vyskytujú len v tele funkcie alebo v inicializácii vlastnosti `class` (aj `by lazy`),
        nie vo vlastnosti `object`, `companion object` ani na úrovni súboru. Taký rozsah by zastaral. Dnešný strom
        má prejsť (`BundleBuilder.familyFaces` je `by lazy` v triede; `BundleApplier.scope`, `BundleBuilder.scope`
        a `FamilyFaces.scope` sú vlastnosti `class`). Ak nájde `IndexScope(` v `object`, zastav a napíš miesto.
        Samotest: tri zlé prípady (`object`, `companion object`, úroveň súboru) a tri dobré (vlastnosť `class`,
        `by lazy` v `class`, telo funkcie).
     2. `countScopeWaitingOps(` a `countUnparkableOps(` sú v `K/` mimo `FamilyDaos.kt` len v `FamilySync.kt`
        (v tele `hasPendingOps`). Nič z `K/` neukazuje ich hodnotu.
     3. `PeopleBackup.kt` obsahuje `override fun lookupFace(` a `FaceRules` v `OpApplier.kt` neobsahuje
        `state.findFace(`.
     4. Telo `PeopleBackupUi.restore` volá `restoreMessage(` (bod 9).

9. **R9b – veta po obnove** (`K/family/PeopleBackupUi.kt`, M10, T25):
   - čistá funkcia na úrovni súboru `internal fun restoreMessage(base: String, extras: String, scopeNote: String,
     outOfScope: Int): String` = `base + extras`, a keď `outOfScope > 0`, navyše `"\n\n" + scopeNote`. Bez počtu.
     Pri `extras == ""` sa veta pridá tiež.
   - `PeopleBackupUi.restore`: `message(restoreMessage(base, extras, getString(R.string.tz_restore_scope_note),
     r.outOfScope + e.outOfScope))`.
   - text do `app/src/main/res/values/strings_tvare_zamok.xml` presne podľa zmluvy 10. Ak ho
     `T/texty/SlovakTextsTest.kt` odmietne, zastav a napíš prečo.
   - `fb_restore_done` a `ta1_restore_extras` sa nemenia. Po M3 už `r.deferred` a `e.missing` tváre mimo rozsahu
     nerátajú. Medzistav kroku 2 („obnova počas zámku") sa k používateľovi nedostane (T2, T3).

## Čo NEMENIŤ
- `IndexScope`, `Visibility`, `VisibilityRules` (rozsah = zamknuté a vylúčené; skryté patria do rozsahu – M9).
- `OpEntity`, `ContentKeyEntity`, `FamilyDatabase.SCHEMA_VERSION`, `app/schemas`, `app/detekt-baseline.xml`.
- `READY`, `deferOp`, `parkFromDevice`, `unparkFromDevice`, `PARK_AFTER_MS`, `FamilySchedule` (intervaly),
  `OpCodec` a formát operácií (M4: žiadny nový typ operácie), `PeopleBackupFormat`, `RestoreOpStore`.
- `FaceMatch` a prahy `MIN_IOU_EXACT`, `MIN_IOU`; `FamilyFaces.refFor`, `localBoxes`, `geometryOf`.
- `FamilySync.prepareFaceKeys` (krok 2), `KEY_PASS_INTERVAL`. Nová úloha, spúšťač ani hák na zrušenie zámku
  nevzniká: návrat po zrušení zámku príde cez bežné `retryPendingIfDue` alebo príjem.
- `BundleApplier` (`apply` začína `scope.allows(path)`, `takeNames` volá len ona; stráži to statický test od
  kroku 1, T30).
- `OpCodec` (T26: kľúč z druhého telefónu sa neoveruje – prijaté riziko).
- `FaceReembedV2`, `EmbedVersionRules` (krok 7), `IndexStatus` (krok 8).

## Testy
Každý test musí zlyhať, keď sa pokazí rozhodnutie v zátvorke. Pri každom to napíš do KDoc.

`T/faces/ScopeWorkTest.kt` – `findFacePaths` (Z1, R1); `allows` = zamknutý `/s/A`:
- `[/s/C/c.jpg, /s/A/x.jpg, /s/C/c.jpg, /s/A/y.jpg]`, `exists` vždy `true` → `inScope == [/s/C/c.jpg]`,
  `outOfScopeExists == true`; `exists` volané raz (zastaví sa po prvom `true`) a nikdy pre `/s/C/c.jpg`;
  `allows` volané 3-krát;
- `exists` vždy `false` → `outOfScopeExists == false`, `exists` volané 2-krát (`/s/A/x.jpg`, `/s/A/y.jpg`);
- prázdny vstup → `FacePaths(emptyList(), false)`, nič sa nevolá.

`T/family/OpApplierTest.kt` (`FakeWorld` dostane množinu `outOfScope: Set<String>` kľúčov a prekryje `lookupFace`):
- R9: `AssignFace` na kľúč mimo rozsahu → `Defer(OUT_OF_SCOPE, "scope:<kľúč>")`, `store.deferred` s tým
  kľúčom, `report.outOfScope == 1`, `report.deferred == 0` (M3);
- po presune kľúča z `outOfScope` do `faces` → druhý `process` priradí, `applied == 1`;
- to isté pre `UnassignFace`;
- neznáma osoba a tvár mimo rozsahu → `Defer(UNKNOWN_PERSON …)` ako dnes (poradie: najprv osoba);
- `RestoreState(base, …)` nad `FakeWorld` s kľúčom mimo rozsahu → `lookupFace == OutOfScope` (delegácia);
- predvolená `lookupFace` (fake len s `findFace`) → `Found` / `NotHere`.

`T/family/PeopleBackupExtrasTest.kt` (fake `ExtrasTarget` prekryje `lookupFace`):
- `cannot`, `ignored`, `auto` na tvár mimo rozsahu → žiadna akcia, `outOfScope == 3`, `missing == 0` (M3);
- `auto` s neznámou osobou a tvárou mimo rozsahu → `missing == 1`, `outOfScope == 0`.

`T/family/PeopleBackupUiTest.kt` – `restoreMessage` (R9b, T25): `outOfScope = 0` → presne `base + extras`;
`outOfScope = 1` a `5` → končí `"\n\n" + scopeNote` a neobsahuje číslo `5` (bez počtu); `extras = ""` a
`outOfScope = 1` → `base + "\n\n" + scopeNote`. Ak súbor `PeopleBackupUi.kt` nejde načítať v JVM teste (statická
inicializácia), presuň funkciu do `PeopleBackupExtras.kt` a napíš to ako odchýlku.

`T/family/ContentKeyTest.kt` (O10): `ContentKey.compute(size, head, tail)` pre aspoň tri vstupy (prázdne pole,
64 kB, rôzne veľkosti) zodpovedá `^[0-9a-f]{64}$` a nezačína `scope:` ani `model:`.

`T/ui/FamilyScopeWaitTest.kt` (Robolectric, len s `-Pui`). Databáza:
`Room.inMemoryDatabaseBuilder(app, FamilyDatabase::class.java).allowMainThreadQueries().build()`; hodiny ako
`var now`. `LocalOpStore(db.opDao(), { now }, MODEL_ID)` a `OpApplier` nad fake stavom, ktorý vráti
`OutOfScope`, kým je kľúč „zamknutý". Operácie vkladaj cez `LocalOpStore.store` (napr. z `FamilyTestPhone`).
- R9a, test z oddielu 5: operácia odložená ako `OutOfScope` v čase `t0`; `now = t0 + 100 dní`; `pending()` ju
  vráti, `parked_at` je `NULL`, `deferred_at` je `NULL`. Po „odomknutí" ju ďalší `process` použije.
  Dnešný kód ju zaparkuje → test zlyhá.
- M2 poistka: 500 operácií čakajúcich na rozsah + 1 bežná pripravená → bežná je `applied` v PRVOM `process`.
- žiadna slučka a žiadny zbytočný zápis: druhá inštancia `LocalOpStore` (obal `object : OpDao by real`, ktorý
  počíta `deferOpScope`) a druhý `process` bez zmeny rozsahu → 0 volaní `deferOpScope`, 0 volaní `deferOp`.
- `countFaceOpsWaiting` čakajúcu na rozsah neráta; `countScopeWaitingOps` ju ráta.
- O7, obe vetvy: zaparkovaná operácia s kľúčom `k` (`parked_at = P`, zariadenie v `peers`); riadok
  `content_keys` s `computed_at = P + 1` → po `pending()` je `parked_at` aj `deferred_at` `NULL` a operácia sa
  použije; s `computed_at = P` → ostane zaparkovaná. Hneď po vrátení ju `parkStale` znova neodloží.
- odpojený telefón: rovnaká operácia, ale `device_id` nie je v `peers` → `unparkNewKeys` ju NEVRÁTI.
  Zariadenie `backup:x` mimo `peers` → vráti.
- O6 (a): len čakajúce na rozsah a stále zamknuté → `process` nič neaplikuje, nič nezaparkuje, `failed == 0`;
  `hasPendingOps`-podmienka (súčet troch počtov) je `true`. O6 (b): po odomknutí sa použijú, v `peers` nie je
  žiadny telefón.
- `FamilyFaces.lookupFace` (Z1): `FacesDatabase.getInstance(app)` s tvárou na `<TemporaryFolder>/lock/a.jpg`
  (súbor existuje, obsah ľubovoľný), `ContentKeyStore` nad počítajúcim obalom `ContentKeyDao` s riadkom
  `a.jpg` → `k`. `app.config.addFolderProtection(<lock>, "hash", PROTECTION_PIN)` (vzor
  `AlbumExcludedSmokeTest`). Výsledok `OutOfScope`, 0 volaní `get(<a.jpg>)` (teda žiadny `keyFor`). Súbor
  zmazaný → `NotHere`. Po `removeFolderProtection` (nová inštancia `FamilyFaces`) → `get` sa zavolá (kľúč
  odpadu ≠ `k` → `NotHere`). Alias v zámku (`aliases = { listOf(<lock>/b.jpg) }`, presná cesta žiadna) →
  `OutOfScope` (bod 3).
- Ak Room v Robolectric nejde (`inMemoryDatabaseBuilder` alebo `FacesDatabase.getInstance`), napíš to do
  `not_verified`, nechaj čisté testy a pravidlá `LocalOpStore` over aspoň fake `OpDao` v `T/family/`.

`T/conventions/FaceScopeStaticTest.kt` a `FaceScopeAnalyzerTest.kt`: bod 8.

Testy z rozhodnutí, oddiel 5, ktoré tento krok pokrýva: „operácia z prepojeného telefónu pre fotku v zámku
staršia ako 90 dní → neodložená nabok, po zrušení zámku sa použije" a „obnova zo zálohy so zámkom → veta
v hlásení, nič sa nečíta". Druhý pokrývajú počty `outOfScope` (OpApplier, Extras), `lookupFace` bez `keyFor`,
test `restoreMessage` a statická kontrola 4 (volanie v `PeopleBackupUi.restore`).

## Overenie
Gradle len cez `<scratchpad>/tools/gw.sh`
na pozadí a blokujúce čakanie podľa SPOLOCNE.md. `<kópia>` = `…/wt69/tvare`. Pred prácou `git -C <kópia> fetch
origin`; ak sa `origin/rel-0.69` pohol, neprebázuj, napíš to.
1. Počas práce: `gw.sh <kópia> :app:compileFossDebugKotlin :app:testFossDebugUnitTest
   --tests 'org.fossify.gallery.faces.*' --tests 'org.fossify.gallery.family.*'
   --tests 'org.fossify.gallery.conventions.*'`.
2. Cielený Robolectric: `gw.sh <kópia> :app:testFossDebugUnitTest -Pui
   --tests 'org.fossify.gallery.ui.FamilyScopeWaitTest'`.
3. Na konci: `gw.sh <kópia> :app:testFossDebugUnitTest :app:detekt` a dymové testy v oboch režimoch
   (krok 6 je v zozname): `:app:testFossDebugUnitTest -Pui --tests 'org.fossify.gallery.ui.*'` a
   `:app:testFossReleaseUnitTest -Pui -Pandroid.onlyEnableUnitTestForTheTestedBuildType=false
   --tests 'org.fossify.gallery.ui.*'`. Všetko `exit=0`.
4. `git -C <kópia> status --short app/schemas` – prázdny (Room exportuje schému, nie texty dotazov).
5. Detekt: `TooManyFunctions` na `FamilyState` alebo `OpDao` rieš `@Suppress` s dôvodom ako pri
   `LocalFamilyState`; baseline nemeň.
6. Commity po celkoch (napr. „findFacePaths", „lookupFace a FaceLookup", „čakanie na rozsah v op-logu",
   „veta po obnove", „statický test"), push `origin tvare-zamok`. Každý commit sa skompiluje.

## Čo vrátiť
Podľa dodatku (`zadaniaTvare/SPOLOCNE.md`, posledný oddiel) a navyše:
- `known_gaps` po kroku: `FamilyFaces.findFace` preč, strop o 1 nižší; ostanú len medzery kroku 7 (zmluva 3.7)
  a medzery `mimo línie` (T30);
- `contract_deviations`: každé meno mimo zmluvy (aliasy, `peers`, `countUnparkableOps`, `restoreMessage` a
  kontroly bodu 8 už v zmluve sú);
- `not_verified`: časti Robolectric, ktoré nešli; vzhľad dialógu po obnove; správanie na telefóne
  (operácia z telefónu pre fotku v zámku, zrušenie zámku, použitie pri najbližšom otvorení appky);
- riziká:
  - fotka sa dostala do zámku skôr, než mala obsahový kľúč: `pathsFor` ju nepozná → `NotHere`, ráta sa do
    `r.deferred` / `e.missing` (bez čítania sa to rozlíšiť nedá). Operácia po 90 dňoch zaparkuje a vráti ju až
    `unparkNewKeys`, keď kľúč po zrušení zámku dopočíta `precomputeKeys` (M8). Priama časť obnovy sa stratí;
    veta sa neukáže;
  - kľúč z druhého telefónu sa neoveruje (T26, prijaté riziko): kľúč začínajúci `scope:` by čakal bez lehoty a
    bez parkovania (lacné opakovanie raz za 30 min, nič sa nestratí ani neprezradí). `OpCodec` sa nemení;
  - kým existuje operácia čakajúca na rozsah, `retryPendingIfDue` beží pri každej príležitosti (najviac raz za
    30 min). Prechod číta len DB, rozsah a stat;
  - priečinok zamknutý POČAS jedného príjmu sa zistí až pri ďalšom (rozsah je vlastnosť inštancie, O2);
- `found_outside`: čo nájdeš mimo línie; záloha vynecháva mená zo zámku je už zapísaná (dodatok, „Zistené mimo
  línie");
- `changelog`: Mená z prepojeného telefónu a ručné priradenia zo zálohy k fotkám v zamknutých a vylúčených
  priečinkoch počkajú a priradia sa samy po zrušení zámku. Hlásenie po obnove zálohy povie, keď sa časť údajov
  obnoví až po odomknutí a zopakovaní obnovy.
