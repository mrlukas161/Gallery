# Línia „Tváre a zamknuté priečinky" – krok 7 z 8: prepočet v2 a dobehnutie (POSLEDNÝ)
Kľúč línie: `tvare` · vetva: `tvare-zamok` · pracovná kópia:
<scratchpad>/wt69/tvare (vytvoril ju krok 1).

## Cieľ
Prepočet odtlačkov na v2 (`FaceReembedV2`) dnes číta každú fotku, aj v zamknutom a vylúčenom priečinku, a bez
nej sa neprepne. Po tomto kroku:
- prepočet fotku mimo rozsahu nečíta, nezapíše o nej nič a nespotrebuje na ňu pokus (R3, Z1);
- tvár mimo rozsahu sa pri sčítaní ráta ako vybavená (`outOfScope`), BEZ stropu; strop ostáva len pre naozaj
  chýbajúce súbory (R3). Nespoľahlivý rozsah = neprepínať;
- `finalizeSwitch` sa nemení: v1 ide do zálohy, stĺpec na `NULL` (R3 bod 5);
- po prepnutí úloha tvárí dobehne odtlačky tvárí, ktoré sa vrátili do rozsahu (R13, M5, M6);
- priebeh v Nastaveniach má jeden menovateľ (všetky tváre), čitateľ nikdy nad ním a číslo nezvýši zamknutie
  priečinka o počet tvárí v ňom (N12, T13: `ScopeWork.shownDone`, nahrádza M7);
- osoba celá v zámku ostane po prepnutí skrytá (T29, povinný test).
**Krok sa nedelí.** Prepnutie s `outOfScope` bez dobehnutia sa nesmie dostať do `origin/tvare-zamok`.

## Podklady na prečítanie
Cesty sú v <scratchpad>/.
1. `zadania69/SPOLOCNE.md` a `zadaniaTvare/SPOLOCNE.md` (dodatok línie; pri rozdiele platí dodatok).
2. `diag/tvare-zamok/rozhodnutia-veduceho.md`: oddiel 0 (Z1, Z2), R3 (vrátane „Strop … NEZAVÁDZAM"), R13,
   oddiel 5 (testy prepnutia), oddiel 8 (M5, M6), oddiel 9 (P1, odrážka „N3 v `tallyOf`"), oddiel 10 (O9) a
   oddiel 11 (T13, T16, T27, T28, T29, T30). Novší oddiel má prednosť; T13 nahrádza M7 aj O8.
3. `zadaniaTvare/zmluva.md`: oddiel 2 („Krok 7"), 3.4–3.8 (bod 9 a 14 v 3.6; riadok kroku 7 v 3.7; posledný
   riadok 3.8), 8 a 11.
4. `zadaniaTvare/mapa-mena.md`, oddiely 4 a 5.
5. `zadaniaTvare/tvare-4.md`, body 1, 2, 4 a 6 (`shownDone`, `rescoped`, `RESCOPE_EVERY`, `REPAIR_SAMPLE`,
   kontrola 3.6 bod 17); `tvare-1.md` (`unreadableScope`, `PeopleIndexScopeTest`).
Skratky: `K/` = `app/src/main/kotlin/org/fossify/gallery/`, `T/` = `app/src/test/kotlin/org/fossify/gallery/`.

## Východiskový stav
Overené na `rel-0.69` @ `6cde62900` (`K/faces/*` zhodné s `fc9e04859`; `services/IndexingService.kt` a
`activities/SettingsActivity.kt` sa líšia len zmenami E2a mimo časti v2; `origin/ui069-e1a` časť v2 nemení).
Čo pridali kroky 1–6, over v strome.

**`K/faces/FaceReembedV2.kt`** (`object`): `isRunning`, `progressDone`, `progressTotal`, `MAX_ROUNDS = 4`.
- `run(context, …)`: `FaceModels(appCtx, slot)` (modely sa načítajú až pri prvej tvári); `!isPending` → `true`;
  `isFinalizing` → `finalizeSwitch`; inak `migrate`. Volá ho len `IndexingService.runFaceV2`.
- `progress(context)`: počas behu `[progressDone, progressTotal]`, inak `[staging.doneCount() ≤ total,
  getFaceCount()]` – `doneCount` ráta aj riadky zmazaných tvárí.
- `migrate`: najviac 4× `runRound`, potom `readyToSwitch(tally(dao.getFaceRefs(), staging.entries()))` →
  `markSwitchStarted` → `finalizeSwitch`. Rozsah nepozná.
- `runRound(dao, staging, models, attempts, onProgress)`: `faces = getFaceRefs()`, `todo` podľa
  `needsAttempt`; `progressTotal = faces.size`, `progressDone` = počet `DONE` vo VŠETKÝCH riadkoch staging;
  slučka `todo.groupBy(cesta)`: `ServerYield.SHARED.pause(TASK_FACE_V2 …)`, `processPhoto`, `attempts++`,
  `progressDone += ok`.
- `processPhoto(dao, staging, path, candidates, models): Pair<Int, List<Long>>`: `current = getFacesForPath`;
  bez tvárí alebo bez súboru → `staging.putFailed(ids, MISSING alebo FAILED)`; inak dekódovanie, zhoda
  s detekciou (`detectionsById` → `RefreshFaces.matchOldFaces`), inak uložený rámček; `FaceAligner.embedDetected`;
  `staging.putDone(List<Triple<id, v2, v1>>)` a `staging.putFailed(List<Pair<id, v1>>, FAILED)` – v1 sa
  zálohuje pri prvom zápise riadku.
- súkromná `tally`: bez riadku staging → neráta sa; `DONE`; `MISSING` a súbor chýba → `missing`, pri
  nepripojenom úložisku `transient`; `FAILED` a `tries ≥ MAX_TRIES` → `exhausted`.
- `finalizeSwitch`: v2 z staging do faces.db; ostatné tváre s odtlačkom → `staging.backupV1` (riadok `FAILED`,
  `tries = 0`, len keď riadok nie je) a `embedding = NULL`; vzory v1 záporné `person_id`; `markSwitchFinished`.

**`K/faces/EmbedVersionRules.kt`**: `STATE_DONE/MISSING/FAILED`, `MAX_TRIES = 3`, `MAX_MISSING_FRACTION = 0.5`,
`needsAttempt`, `class Tally(total, done, missing, failedExhausted, transientMissing)` (test ho volá pozične),
`readyToSwitch` (transient > 0 → nie; súčet < total → nie; `missing > total · 0,5` → nie).

**`K/faces/FaceV2Staging.kt`**: `SQLiteOpenHelper` nad `faces_v2.db` (`DB_NAME` súkromné), tabuľka `staged`;
`putDone`, `putFailed` (upsert, `tries + 1`, zlyhanie neprepíše `DONE`), `backupV1`, `entries()`,
`doneVectors()`, `doneCount()`; `class Entry(state, tries)`. `get(context)` súbor nevytvorí, prvý dotaz áno.

**`K/faces/FaceIndexer.kt`**, `index`: po slučke fotiek `cancelNotification` → `if (active())
maybeRepairUnembedded(appCtx, dao, models, active)`; `HeavyGate.Stopped` prepúšťa. **`K/faces/FaceDao.kt`**:
`getFaceRefs` (id, cesta), `getFacesForPath` (index na ceste), `getPathsWithUnembeddedFaces(limit)` (`DISTINCT`,
`ORDER BY RANDOM()`), `updateEmbedding(id, v, version)`, `FaceEntity.detectedAt`.
**`K/faces/RelinkData.kt`**: `loadReferencedIds(app): Set<Long>?` (`null` pri chybe),
`queryImagesWithSize(app, sizes): List<Pair<id, cesta>>` (riadok s `NULL` veľkosťou prejde; veľkosť riadku
nevracia), rozpočet `if (IndexPerf.battery(app).charging) Int.MAX_VALUE else …`.
**Nastavenia:** `SettingsActivity.updateFaceV2Summary` volá na pozadí `FaceReembedV2.progress(this)`,
`pollFaceV2Summary` číta `progressDone` / `progressTotal`. Tento krok `SettingsActivity` nemení – oba zdroje
dostanú to isté číslo z `FaceReembedV2`.

## Body práce
1. **`ScopeWork` – zmluva, krok 7** (`K/faces/ScopeWork.kt`, bez Androidu a `java.io.File`):
   - `fun <T> v2Todo(faces, pathOf, needs, allows): Map<String, List<T>>` – zoskupenie podľa cesty v poradí
     prvého výskytu (ako `groupBy`). `allows` raz na RÔZNU cestu; `needs` sa pre tvár mimo rozsahu NEVOLÁ.
     Cesta bez tváre, ktorá `needs`, v mape nie je.
   - `fun v2CatchUp(sample, allows, needs, referenced, budget): List<String>` – poradie `allows` → `needs` →
     najprv `referenced` (stabilne, inak poradie vzorky) → `take(budget)`. `needs` a `referenced` len pre
     povolené; `referenced` len pre tie, ktoré `needs`. Duplikát vo vzorke sa vynechá. `budget <= 0` → prázdne.

2. **`EmbedVersionRules` – zmluva 8** (`K/faces/EmbedVersionRules.kt`, ostáva bez Android tried):
   - `class Tally(/* dnešných päť */, val outOfScope: Int = 0, val scopeReliable: Boolean = true)` – pozičné
     volanie s piatimi argumentmi ostáva platné.
   - `tallyOf(faces, entries, allows: ((String) -> Boolean)?, exists, mounted, twinOutOfScope): Tally`. Pre
     každú tvár v tomto poradí:
     1. riadok `DONE` → `done` (hotová spred zámku dostane v2 zo zálohy, súbor sa nečíta);
     2. `allows == null` → dnešné pravidlá a na konci `scopeReliable = false`;
     3. `!allows(path)` → `outOfScope` (bez riadku aj s riadkom; `exists`, `mounted` ani `twinOutOfScope` sa
        nevolajú);
     4. bez riadku → neráta sa (ako dnes);
     5. `MISSING` a `!exists(path)`: `!mounted(path)` → `transient`; inak `twinOutOfScope(path)` → `outOfScope`
        (N3, len počítanie); inak `missing`;
     6. `FAILED` a `tries ≥ MAX_TRIES` → `failedExhausted`.
     `allows` raz na rôznu cestu (cache v tele), `exists` a `mounted` len v kroku 5.
   - `readyToSwitch(t)`: `!scopeReliable` → `false`; `transientMissing > 0` → `false`;
     `done + missing + failedExhausted + outOfScope < total` → `false`; `total > 0 && missing > total ·
     MAX_MISSING_FRACTION` → `false`; inak `true`. Na `outOfScope` strop NIE JE (R3).
   - `data class V2Progress(val done: Int, val inScope: Int, val total: Int) { val shown: Int get() =
     ScopeWork.shownDone(done, total, inScope) }` a `progressOf(faces, entries, allows?): V2Progress` (T13,
     zmluva 8): `total` = `faces.size`; `inScope` = tváre v rozsahu; `done` = tváre v rozsahu s riadkom `DONE`;
     `allows == null` → `V2Progress(DONE všetkých tvárí, total, total)`. Riadky staging bez tváre sa nerátajú.
     Zobrazené číslo je VŽDY `shown` (nikdy nad `total`, na začiatku 0, pri všetkých v rozsahu hotových `total`).
   - `catchUpNeeded(state: Int?, tries, detectedAt, switchedAt)` (M5): `MISSING` → áno; `FAILED` a
     `tries < MAX_TRIES` → áno (aj `tries = 0` zo `backupV1`); `state == null` a `detectedAt < switchedAt` →
     áno; inak nie (`DONE`, vyčerpané, novšia tvár bez riadku).
   - `FaceV2Staging.Entry` v teste JVM: ak sa nedá načítať, použi čistý typ so `state` a `tries` (zmluva 8) a
     napíš to do `contract_deviations`.

3. **`FaceV2Staging.exists(context)`** = `context.getDatabasePath(DB_NAME).exists()`. DB nevytvorí. Schéma,
   `DB_NAME`, `upsert` a ostatné metódy sa nemenia. `faces_v2.db` sa nikde nemaže (3.6 bod 14).

4. **`processPhoto` so zápisom cez sink** (zmluva 8, O9 – ostáva `private`):
   - `private fun processPhoto(dao, path, candidates, models, accept: (FaceEntity) -> Boolean, sink: V2Sink)`.
     Tváre = `current.filter { it.id in candidates && accept(it) }`. Inak správanie ako dnes (`MISSING` /
     `FAILED` pri chýbajúcom alebo nedekódovateľnom súbore, zhoda s detekciou, inak uložený rámček).
   - `V2Sink` po dávkach s v1 (T27, zmluva 8):
     `private interface V2Sink { fun done(items: List<Triple<Long, ByteArray, ByteArray?>>);
     fun failed(items: List<Pair<Long, ByteArray?>>, state: Int) }`. V1 sa zálohuje do staging; po dávkach
     ostáva jedna transakcia staging na fotku ako dnes.
   - sink prepočtu = `staging.putDone(items)` a `staging.putFailed(items, state)` – bez zmeny správania.
   - sink dobehnutia (bod 7): `done` = v jednej transakcii faces.db `updateEmbedding(id, v2, PIPELINE_VERSION)`
     pre každú položku, AŽ POTOM `staging.putDone(items)`; `failed` = `staging.putFailed(items, state)`.
     Poradie je zámer: pád medzi zápismi nechá tvár s odtlačkom (riadok bez `DONE` ju už nevyberie, lebo
     `embedding != null`). Opačné poradie by nechalo `DONE` bez odtlačku a dobehnutie by ju už nevzalo.

5. **`runRound` s rozsahom** (R3, Z1; `WORK` → `ScopeWork.v2Todo` [`getFaceRefs`]):
   - podpis `private fun runRound(context, dao, staging, models, attempts, onProgress): Boolean`.
   - `val scope = IndexScope(context)`; `!scope.reliable` → `return false` (nič sa nezapíše).
   - `val todo = ScopeWork.v2Todo(dao.getFaceRefs(), { it.mediaFullPath }, { needsAttempt(…) }, scope::allows)`.
     `getFaceRefs` sa v tele `runRound` inde nevolá (statický test). Prázdne → `return false`.
   - priebeh (T13): `val p = progressNow(dao, staging, scope::allows)` (bod 6); `progressTotal = p.total`,
     `progressDone = p.shown`; počas slučky `doneIn = p.done + ok` (súčet úspešných) a
     `progressDone = ScopeWork.shownDone(doneIn, p.total, p.inScope)`.
   - slučka cez `ScopeWork.rescoped(todo.entries.toList(), { it.key }, RefreshFaces.RESCOPE_EVERY, { IndexScope(
     context).let { s -> if (s.reliable) s::allows else null } }, onUnreadable = { … })` (T16, zmluva 2). Pri
     `onUnreadable` → `return false`. Pre cestu: `!isRunning` → `return false`; inak ako dnes (`pause`,
     `processPhoto(…, accept = { true }, sink = prepočet)`, `attempts++`). Cesta, ktorú nová inštancia rozsahu
     nepustí, sa preskočí bez zápisu a bez pokusu.
   - Tvár mimo rozsahu nedostane riadok staging ani pokus. Riadok, ktorý mala spred zámku, ostáva.

6. **Jeden menovateľ priebehu** (N12, T13):
   - `private fun progressNow(dao, staging, allows: ((String) -> Boolean)?): EmbedVersionRules.V2Progress =
     EmbedVersionRules.progressOf(dao.getFaceRefs(), staging.entries(), allows)`.
   - `progress(context)` mimo behu: `val scope = IndexScope(context)`;
     `progressNow(dao, staging, if (scope.reliable) scope::allows else null).let { intArrayOf(it.shown, it.total) }`
     (tvar návratu ako dnes); pri chybe `[0, 0]` ako dnes. `doneCount()` a `getFaceCount()` tu už nie sú. Počas
     behu `[progressDone, progressTotal]` ako dnes. `SettingsActivity.updateFaceV2Summary` aj
     `pollFaceV2Summary` tak dostanú to isté pravidlo.
   - Počet tvárí mimo rozsahu sa nikde neukazuje ani nezapisuje; ukazuje sa len `shown`.

7. **`catchUp` – dobehnutie R13** (`internal fun catchUp(context, dao, models, active)`; `WORK` →
   `ScopeWork.v2CatchUp` [`getPathsWithUnembeddedFaces`]; `RELIABLE`):
   - `internal const val CATCH_UP_SAMPLE = 5000`, `internal const val CATCH_UP_BUDGET = 300`.
   - brány v tomto poradí, každá → `return` bez zápisu: `FaceEmbedVersion.isPending(context)`;
     `FaceEmbedVersion.switchedAt(context) ?: return`; `!FaceV2Staging.exists(context)` (nová inštalácia,
     prepnutie nebolo; DB sa nevytvorí); `val scope = IndexScope(context)` a `!scope.reliable`.
   - príprava: `staging = FaceV2Staging.get(context)`, `entries = staging.entries()`,
     `referenced = RelinkData.loadReferencedIds(context).orEmpty()` (pri `null` bez prednosti),
     `budget = if (IndexPerf.battery(context).charging) Int.MAX_VALUE else CATCH_UP_BUDGET` (M6). Tváre cesty sa
     čítajú raz (`HashMap<String, List<FaceEntity>>` s `getFacesForPath`). `wanted(f)` = `f.id != null &&
     f.embedding == null && catchUpNeeded(entries[id]?.state, entries[id]?.tries ?: 0, f.detectedAt, switchedAt)`.
   - výber: `ScopeWork.v2CatchUp(dao.getPathsWithUnembeddedFaces(CATCH_UP_SAMPLE), scope::allows,
     needs = { p -> tváre(p).any(::wanted) && File(p).isFile }, referenced = { p -> tváre(p).any { wanted(it) &&
     it.id in referenced } }, budget)`. Stat je až po `allows` (Z1) a za dotazom DB; chýbajúci súbor rozpočet
     nemíňa.
   - slučka cez `ScopeWork.rescoped(výber, { it }, RefreshFaces.RESCOPE_EVERY, { IndexScope(context).let { s ->
     if (s.reliable) s::allows else null } }, onUnreadable = { … })` (T16); pri `onUnreadable` → `return`. Pre
     cestu: `!active()` → `return`; tesne pred `processPhoto` `File(p).exists()`, inak sa pokus NEZAPÍŠE;
     `ServerYield.SHARED.pause(IndexingService.TASK_FACES, active) { models.close() }`;
     `processPhoto(dao, p, ids, models, accept = { it.embedding == null }, sink = dobehnutie)`, `ids` = `wanted` tváre cesty.
   - chyba jednej fotky (okrem `HeavyGate.Stopped`, ten sa prepustí):
     `staging.putFailed(ids.map { it to null }, STATE_FAILED)` a ďalej (pokus sa zaráta, `MAX_TRIES` ohraničí
     aj fotku, ktorá vždy padne – T28). Celé telo v `try` ako `maybeRepairUnembedded`; `Stopped`
     prepustiť, ostatné potichu.
   - priebeh sa neukazuje, oznámenie nevzniká. Žiadny nový kľúč prefs, žiadna nová úloha ani spúšťač.
   - **`FaceIndexer.index`**: `if (active()) FaceReembedV2.catchUp(appCtx, dao, models, active)` hneď PRED
     `if (active()) maybeRepairUnembedded(…)`, s tými istými `models` a `active`. Iný volajúci nie je
     (`TASK_ENTRIES`). Denná oprava (`repairUnembedded`, N14) sa nemení. `catchUp` beží pri každom behu úlohy
     tvárí bez intervalu (T28).

8. **`migrate` so sčítaním podľa rozsahu** (R3, N3; `WORK` → `EmbedVersionRules.tallyOf` [`getFaceRefs`];
   `RELIABLE`):
   - kolá ako dnes, `runRound(context, …)`. Po nich `if (!isRunning) return false`.
   - až TERAZ `val scope = IndexScope(context)` (čerstvý pre sčítanie); `!scope.reliable` → `return false` pred
     `tallyOf` (nič sa nezapíše, neprepne).
   - prvé sčítanie: `EmbedVersionRules.tallyOf(dao.getFaceRefs(), entries, scope::allows, exists, mounted,
     twinOutOfScope = { asked.add(it); false })`. `exists` = `File(it).exists()`, `mounted` = dnešné
     `volumeMounted` s cache.
   - druhé sčítanie (T28) len keď `!readyToSwitch(prvé) && prvé.missing > 0` (zámena `missing` → `outOfScope`
     výsledok len zlepší): `val twins = outOfScopeTwins(context, scope, asked)` a `tallyOf(…, { it in twins })`.
   - **`private fun outOfScopeTwins(context, scope: IndexScope, missing: Set<String>): Set<String>`** (N3, P1):
     veľkosť starej cesty z `FamilyDatabase.getInstance(context).contentKeyDao().get(path)?.size` (bez riadku
     dvojča nie je); `RelinkData.queryImagesWithSize(context, veľkosti)`; ponechať riadky s `!scope.allows(r)`;
     dvojča = riadok s rovnakým `File(…).name` a `File(r).length() == veľkosť` (stat na „presunulo sa", R1).
     Obsah sa nečíta, nič sa nezapisuje. Výnimka → prázdna množina.
   - `readyToSwitch(výsledok)` → `markSwitchStarted` → `finalizeSwitch` ako dnes.

9. **`finalizeSwitch` sa NEMENÍ.** Stráž 3.6 bod 9 ostáva: telo má `embedding = NULL` a nemá `allows`,
   `IndexScope`, `outOfScope` ani `reliable`.

10. **Statický test** (`FaceScopeInventory.kt`, `FaceScopeStaticTest.kt`, `FaceScopeAnalyzerTest.kt`):
    - `KNOWN_GAPS` bez `FaceReembedV2.run`, `.migrate`, `.runRound`; `KNOWN_GAPS_CAP` zníž o 3. Po kroku 7
      v ňom nesmie ostať medzera s `krok N:`; čo ostane (len `mimo línie:`, T30), vypíš doslova.
    - `WORK`: `migrate` → `EmbedVersionRules.tallyOf` [`getFaceRefs`], `runRound` → `ScopeWork.v2Todo`
      [`getFaceRefs`], `catchUp` → `ScopeWork.v2CatchUp` [`getPathsWithUnembeddedFaces`]. `RELIABLE` +
      `FaceReembedV2.catchUp`. `ENTRIES["FaceReembedV2.catchUp"]` = `GATED`. `TASK_ENTRIES` podľa 3.8.
    - 3.6 bod 17 (T16) pre `FaceReembedV2.runRound` a `FaceReembedV2.catchUp` (funkcia analyzátora z kroku 4):
      `ScopeWork.rescoped(` s `RESCOPE_EVERY`, `IndexScope(` v argumentoch, `processPhoto(` až za ním.
    - 3.6 bod 14: v `K/` nie je `deleteDatabase(` s `faces_v2`, `DELETE FROM staged` ani `DROP TABLE staged`.
    - kontrola kroku (N12, T13): telá `runRound` a `progress` volajú `progressNow(`; `progress` neobsahuje
      `doneCount(` ani `getFaceCount(`; telo `progress` obsahuje `.shown`.
    - samotesty: umelý `finalizeSwitch` s `outOfScope` → hlásenie (R3 bod 5); umelý `runRound` s
      `dao.getFaceRefs()` mimo argumentov `v2Todo` → hlásenie; umelý kód s `deleteDatabase("faces_v2.db")` →
      hlásenie; správne verzie → nič.

## Čo NEMENIŤ
- `IndexScope`, `Visibility`, `VisibilityRules` (rozsah = zamknuté a vylúčené; skryté patria do rozsahu – M9).
- `finalizeSwitch`, `FaceEmbedVersion` (stavy, `switchedAt`, `markSwitch*`), `needsAttempt`, `MAX_TRIES`,
  `MAX_MISSING_FRACTION`, `volumeRoot`, `MAX_ROUNDS`, `MAX_DECODE`, zhoda s detekciou v `processPhoto`.
- `FaceV2Staging`: schéma, `DB_NAME`, `upsert`, `backupV1`; `faces_v2.db` sa nemaže ani nečistí.
- `FaceDao` (dotazy aj podpisy; krok 5 pridal `getPathsNewNeedingMeta`), Room entity, verzie, `app/schemas`,
  `app/detekt-baseline.xml`.
- `PersonGrouper`, `PeopleIndex`, `FaceVisibility` (R10a z kroku 1; tu len test T29).
- `RefreshFaces.repairUnembedded`, `FaceIndexer.maybeRepairUnembedded`, `RelinkData.queryImagesWithSize`,
  `loadReferencedIds`.
- `IndexingService` (`autoTasks`, `runFaceV2`, texty priebehu) a `SettingsActivity` (časť v2). Texty
  `tb_face_v2_*` sa nemenia. Nová úloha, spúšťač ani hák na zrušenie zámku nevzniká.
- Nič z R12 (P1): N3 je len počítanie v `tallyOf`, žiadny zápis ani preklopenie cesty.

## Testy
Každý test musí zlyhať, keď sa pokazí rozhodnutie v zátvorke. Pri každom to napíš do KDoc. `allows` v čistých
testoch skladaj z `helpers/VisibilityRules` ako v kroku 4 (zamknutý `/s/A`, vylúčený `/s/X`).

`T/faces/ScopeWorkTest.kt`:
- `v2Todo` (Z1): tváre na `/s/A/a.jpg` (2), `/s/C/c.jpg` (2, jedna `needs = false`), `/s/D/d.jpg` (1,
  `needs = false`) → `{"/s/C/c.jpg": [jedna]}`; `needs` sa pre tváre na `/s/A` nezavolá (počítadlo); poradie
  kľúčov = poradie prvého výskytu.
- `v2CatchUp` (R13, M6): vzorka `[/s/A/a, /s/C/1, /s/C/2, /s/C/3, /s/C/2]`, `referenced = {/s/C/3}`,
  `needs` všade `true` okrem `/s/C/1`, `budget = 2` → `[/s/C/3, /s/C/2]`; `needs` ani `referenced` sa pre
  `/s/A/a` nezavolá; `budget = 0` → `[]`; `budget = Int.MAX_VALUE` → všetky povolené, ktoré `needs`.

`T/faces/EmbedVersionRulesTest.kt` (tabuľka, `FaceRef(id, cesta)`):
- `tallyOf` – každé pravidlo bodu 2 jedným riadkom, s počítadlami `exists` / `mounted` / `twinOutOfScope`:
  tvár mimo rozsahu bez riadku → `outOfScope`, 0 volaní `exists` (Z1); `DONE` mimo rozsahu → `done`; `MISSING`
  v rozsahu, súbor chýba, dvojča → `outOfScope`; bez dvojčaťa → `missing`; nepripojené → `transient`
  (dvojča sa nepýta); `allows == null` → `scopeReliable == false` a čísla podľa dnešných pravidiel.
- `readyToSwitch` (R3, „strop NEZAVÁDZAM"): 300 tvárí, 270 `done` + 30 `outOfScope` → `true`; 300
  `outOfScope` → `true`; 149 `done` + 151 `missing` → `false`; 100 `missing` + 200 `outOfScope` → `true`;
  `scopeReliable = false` pri inak úplnom súčte → `false`; `transient = 1` → `false`; súčet o 1 menší →
  `false`. Starý pozičný `Tally(5 argumentov)` sa správa ako dnes.
- `progressOf` (T13, N12): 6 tvárí – 2 `DONE` v rozsahu, 1 bez riadku v rozsahu, 1 `DONE` mimo, 2 bez riadku
  mimo – + riadok `DONE` zmazanej tváre → `V2Progress(done = 2, inScope = 3, total = 6)`, `shown == 4`;
  `allows == null` → `V2Progress(3, 6, 6)`, `shown == 3`; `shown ≤ total` aj pri 10 riadkoch `DONE` bez tvárí.
  T13: 100 tvárí v rozsahu, 40 `DONE` → `shown == 40`; zamknú sa 20 tvárí bez `DONE` → `shown == 50`, NIE 60
  (doslovné M7 by pripočítalo K = 20). Test zlyhá, keď `progressOf` pripočíta mimo rozsahu k hotovým.
- `catchUpNeeded` (M5): `MISSING` → áno; `FAILED` s `tries` 0, 2 → áno, 3 → nie; `DONE` → nie; bez riadku
  `detectedAt < switchedAt` → áno, `==` aj `>` → nie.

`T/ui/FaceV2ScopeTest.kt` (Robolectric, len s `-Pui`; zámok ako `AlbumExcludedSmokeTest`;
`FacesDatabase.getInstance(app)`, `FaceV2Staging.get(app)`, stav v2 v prefs podľa `FaceEmbedVersion`):
- R3, príbeh bez modelov: 300 tvárí s v1 odtlačkom, 270 s riadkom `DONE` (v2) a 30 v zamknutom priečinku bez
  riadku; `FaceReembedV2.run(app, …)` čaká na `onDone` (`CountDownLatch`). Očakávané: `onDone(true)`, 270 tvárí
  má v2, 30 má `embedding = NULL` a v staging riadok `FAILED`, `tries = 0` so zálohou v1; `face_assignments`
  nezmenené (mená ostali); modely sa nenačítali (`todo` je prázdne). Dnešný kód sa neprepne → test zlyhá.
  Variant 300 z 300 v zámku → tiež `true`.
- R3 bod 1, POVINNE (T20): to isté s `unreadableScope(app)` (krok 1, `T/ui/ScopeTestContexts.kt`; hádže len
  pre súbor nastavení `Visibility`) → `onDone(false)`, žiadna zmena faces.db ani staging, stav v2 ostáva
  „čaká". Ak `run` spadne pred rozsahom, oprav obal; inak napíš presný dôvod ako nesplnený bod.
- T29, POVINNE: po prepnutí z príbehu R3 (30 tvárí v zámku má `embedding = NULL`) – osoba „Ján" s priradenými
  len tými tvárami v zámku. 30 súborov v zamknutom priečinku existuje (obsah ľubovoľný, ako
  `PeopleIndexScopeTest`). `PeopleIndex.invalidate()`, `PeopleIndex.get(app)` →
  `FaceVisibility(app).filterPersons(s.persons)` → Ján v zozname NIE JE. Po `removeFolderProtection`,
  `invalidate()` a novej `FaceVisibility` → Ján JE (riadok 4, `photosMissing == false`). Ten istý scenár ako
  `PeopleIndexScopeTest` z kroku 1; test musí zlyhať, keď sa `PersonGrouper.visiblePerson` rozbije.
- N12, T13: `progress(app)` mimo behu pred zámkom a po ňom má rovnaký menovateľ; čitateľ ≤ menovateľ; zamknutie
  priečinka s K tvárami bez `DONE` nezvýši čitateľa o K; riadok `DONE` zmazanej tváre sa neráta (dnešný
  `doneCount` ho ráta → test zlyhá).
- T16 „test pre každý beh" pre `runRound` a `catchUp` = čistý test `rescoped` (krok 4) + kontrola 3.6 bod 17.
  Beh so skutočným spracovaním potrebuje modely (neoverené v Robolectric); ak modely idú, pridaj vzor z kroku 5,
  inak napíš presný dôvod ako nesplnený bod.
- R13 brány, bez modelov: po prepnutí (`switchedAt` nastavené) tvár v zámku s riadkom `FAILED`, `tries = 0` →
  `catchUp` nechá `tries == 0` (tvár mimo rozsahu nespotrebuje pokus); zmazaný súbor v rozsahu → tiež bez
  zmeny; bez súboru `faces_v2.db` → `catchUp` skončí a `FaceV2Staging.exists(app)` ostane `false`.
  Navyše nespoľahlivý rozsah: `catchUp(unreadableScope(app), …)` po prepnutí s tvárou V ROZSAHU, ktorá má
  riadok `FAILED`, `tries = 0` a existujúci súbor → `tries` ostane 0, `embedding` ostane NULL a staging sa
  nezmení (s bežným kontextom by sa pokus zapísal).
- Ak Room alebo `run` v Robolectric nejde, napíš to do `not_verified` a nechaj čisté testy.

`T/conventions/*`: bod 10.

Testy z rozhodnutí, oddiel 5, ktoré tento krok pokrýva: „prepnutie v2 s tvárami mimo rozsahu → prepne, mená
ostanú" (bez časti „dobehnutie z uloženého rámčeka" – potrebuje modely, `not_verified`), „nespoľahlivý rozsah →
žiadne prepnutie, žiadny zápis" (pre `FaceReembedV2`), „30 a 300 tvárí mimo rozsahu z 300 → prepnutie
prebehne".

## Overenie
Gradle len cez `<scratchpad>/tools/gw.sh`
na pozadí a blokujúce čakanie podľa SPOLOCNE.md. `<kópia>` = `…/wt69/tvare`. Pred prácou `git -C <kópia> fetch
origin`; ak sa `origin/rel-0.69` pohol, neprebázuj, napíš to.
1. Počas práce: `gw.sh <kópia> :app:compileFossDebugKotlin :app:testFossDebugUnitTest
   --tests 'org.fossify.gallery.faces.*' --tests 'org.fossify.gallery.conventions.*'`.
2. Cielený Robolectric: `gw.sh <kópia> :app:testFossDebugUnitTest -Pui
   --tests 'org.fossify.gallery.ui.FaceV2ScopeTest'`.
3. **Krok 7 je posledný krok línie – celá brána raz:** `:app:testFossDebugUnitTest :app:detekt
   :app:lintFossDebug`, potom dymové testy v oboch režimoch: `:app:testFossDebugUnitTest -Pui
   --tests 'org.fossify.gallery.ui.*'` a `:app:testFossReleaseUnitTest -Pui
   -Pandroid.onlyEnableUnitTestForTheTestedBuildType=false --tests 'org.fossify.gallery.ui.*'`. Všetko
   `exit=0`; do výsledku počty testov z oboch dymových behov. Ak krok 8 ešte nie je na vetve, napíš to.
4. `git -C <kópia> status --short app/schemas` – prázdny.
5. Detekt: `LongMethod`, `NestedBlockDepth`, `ReturnCount` rieš súkromnými pomocníkmi (napr. výber dobehnutia
   a slučka dobehnutia zvlášť); baseline nemeň.
6. Commity po celkoch: „ScopeWork a EmbedVersionRules pre v2", „dobehnutie odtlačkov" (bod 3, 4, 7),
   „prepočet v rozsahu a priebeh" (bod 5, 6), „sčítanie podľa rozsahu" (bod 8), „statický test". Commit so
   sčítaním (bod 8) ide až PO commite s dobehnutím. Push `origin tvare-zamok` až po celom kroku a celej bráne.

## Čo vrátiť
Podľa dodatku (`zadaniaTvare/SPOLOCNE.md`, posledný oddiel) a navyše:
- `known_gaps` po kroku (celý obsah) a čo krok vymazal;
- `contract_deviations`: návrat `processPhoto` (`List` alebo `Set`); čistý typ namiesto `FaceV2Staging.Entry`,
  ak bol treba; každé iné meno mimo zmluvy (`V2Sink`, `V2Progress`, `rescoped`, `putFailed` pri výnimke a dve
  sčítania už v zmluve sú);
- `not_verified`: dobehnutie odtlačku z uloženého rámčeka a zhoda s detekciou (potrebuje modely); správanie na
  telefóne (prepnutie so zamknutým priečinkom, zrušenie zámku, dobehnutie pri najbližšom behu úlohy tvárí);
  presnosť dvojčaťa podľa MediaStore; časti Robolectric, ktoré nešli;
- riziká:
  - cena `catchUp` pri KAŽDOM behu úlohy tvárí (T28: bez intervalu, obmedzenie až podľa merania): dotaz na
    5 000 ciest, `getFacesForPath` a stat pre každú povolenú cestu, aj keď nie je čo dobehnúť. Zmeraj na veľkej
    knižnici a napíš číslo;
  - 300 fotiek na batérii za beh (M6) predĺži beh úlohy tvárí;
  - dvojča N3 len podľa mena a veľkosti: náhodná zhoda prepne skôr (len počítanie, mená ani záznamy sa nemenia;
    tvár ostane bez odtlačku do dobehnutia alebo dennej opravy);
  - súbeh `catchUp` s `RefreshFaces` („Prepracovať tváre"): `updateEmbedding` na zmazané id nič nezapíše,
    riadok staging ostane navyše (neškodí);
  - tváre v zámku po prepnutí vypadnú z rozpoznávania až do odomknutia a dobehnutia (R3 + R13, zámer);
- `changelog` (jedna veta): Prechod na nové odtlačky tvárí už nečaká na fotky v zamknutých a vylúčených
  priečinkoch; ich odtlačky sa doplnia samy po zrušení zámku. Známe obmedzenia línie (dodatok SPOLOCNE) do
  zoznamu zmien neprepisuj; prenesie ich vedúci.
