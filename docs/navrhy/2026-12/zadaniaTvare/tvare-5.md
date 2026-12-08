# Línia „Tváre a zamknuté priečinky" – krok 5 z 8: dopĺňanie údajov
Kľúč línie: `tvare` · vetva: `tvare-zamok` · pracovná kópia:
<scratchpad>/wt69/tvare (vytvoril ju krok 1).

## Cieľ
Dopĺňanie údajov starých tvárí (`FaceMetaBackfill`) dnes číta EXIF, hlavičku aj pixely aj z fotiek v zamknutých
a vylúčených priečinkoch. Po tomto kroku ich preskočí ešte pred `FaceTakenAt.batch` a nič o nich nezapíše (R5).
Nový zámok nespustí celý prechod: uloží sa len odtlačok množiny preskočených ciest (N15, O5). Keď sa niečo vráti
do rozsahu, prechod sa spustí sám pri ďalšom nabíjaní; priebeh neukáže počet preskočených (T13). Priečinok
zamknutý počas behu sa prestane čítať najneskôr po dávke (T16).

## Podklady na prečítanie
Cesty sú v <scratchpad>/.
1. `zadania69/SPOLOCNE.md` a `zadaniaTvare/SPOLOCNE.md` (dodatok línie; pri rozdiele platí dodatok).
2. `diag/tvare-zamok/rozhodnutia-veduceho.md`: oddiel 0 (Z1, Z2), R5, oddiel 3 (N15), oddiel 5 (posledná odrážka
   „nový zámok nespustí celý prechod"), oddiel 9 (P7), oddiel 10 (O1, O2, O5) a oddiel 11 (T13, T14, T15, T16,
   T19, T20). Novší oddiel má prednosť; T13 nahrádza O8.
3. `zadaniaTvare/zmluva.md`: oddiel 1, oddiel 2 (časti „Krok 2", „Krok 4", „Krok 5"), 3.4–3.7, 6.2 a 9. Všetky
   mená tohto zadania v zmluve sú (T4, T14, T15).
4. `diag/tvare-zamok/oponentura-uplnost.md`, N15; `diag/tvare-zamok/mapa-ulohy.md` – časť o `FaceMetaBackfill`.
5. `zadaniaTvare/tvare-2.md`, bod 7 (`markPending`, `face_meta_mark_gen`, `passAtAfterRun`) a `tvare-4.md`,
   body 1 a 2 (`ScopeWork.shownDone`, `ScopeWork.rescoped`, `RefreshFaces.RESCOPE_EVERY`).
Skratky: `K/` = `app/src/main/kotlin/org/fossify/gallery/`, `T/` = `app/src/test/kotlin/org/fossify/gallery/`.

## Východiskový stav
Overené na `rel-0.69` @ `6cde62900` (`faces/FaceMetaBackfill.kt`, `faces/FaceDao.kt`, `faces/FaceTakenAt.kt` a
`services/IndexingService.kt` v častiach `autoTasks` a `runFaceMeta` sú zhodné aj na `fc9e04859` a na
`origin/ui069-e1a`). Čo pridali kroky 1–4, je podľa zmluvy a zadaní – over to v strome.

**`K/faces/FaceMetaBackfill.kt` (object `FaceMetaBackfill`) dnes:**
- prefs `galeria_faces`, súkromná konštanta `KEY_PASS_AT = "face_meta_pass_at"`.
- `isPending(context)`: `passAt == 0L || dao.countNewNeedingMeta(passAt) > 0`, pri výnimke `false`. Jediný
  volajúci: `IndexingService.autoTasks` (pridá `TASK_FACE_META` za `TASK_FACES`).
- `run(context, onWaiting, onProgress, onDone, onError)`: príznak `isRunning`, `ensureBackgroundThread`,
  `BackgroundPriority.run`, `FaceModels(app, HeavySlot(...))`, `startedAt`, `finished = runAll(app, models,
  onProgress)`, vo `finally` `models.close()` a `isRunning = false`; potom `onError(err)` alebo `onDone(finished)`.
  Krok 2 sem pridal `genBefore` a zápis `face_meta_pass_at` cez `ScopeWork.passAtAfterRun` pod `synchronized(this)`.
- súkromná `runAll(app, models, onProgress): Boolean`:
  1. `dao.fillEmbedVersion(...)`, keď nie je `FaceEmbedVersion.isPending` (len DB);
  2. `metaPaths = dao.getPathsNeedingMeta()` (`DISTINCT … box_space = 0 OR taken_at IS NULL`),
     `total = metaPaths.size + dao.getPathsNeedingQuality().size`;
  3. `spaces = FamilyFaces(app, dao, ContentKeyStore(…), family.faceSpaceDao())` – lokálne;
  4. `dates = FaceTakenAt.batch(app, metaPaths.filter { File(it).isFile })` – jeden dotaz do MediaStore, potom
     `ExifInterface` pre zvyšok. **Tu sa dnes číta EXIF aj z fotiek v zámku.**
  5. slučka `fillMeta` (`RelinkData.rawGeometry` = hlavička, `spaces.cachedSpace`);
  6. slučka cez nový `dao.getPathsNeedingQuality()` (`quality IS NULL AND box_space != 0`) → `fillQuality`
     (`UprightDecoder.decode`, `FullResCrop.open`, modely) – pixely;
  7. vráti `isRunning`.
- `done` dnes môže prekročiť `total`: zoznam kvality sa po prvej slučke zväčší (preklopené rámčeky).
- `IndexingService.runFaceMeta`: priebeh `progN("facemeta", d, t)`, `onDone(false)` → `deferred = true`
  (dobehne pri ďalšom nabíjaní), `onError` → `fail("facemeta", …)`.

**Z krokov 1–4 (zmluva, zadania):** `IndexScope.reliable`; `internal object ScopeWork` s `split`, `keysToCompute`,
`passAtAfterRun`, `refreshWork`, `queueWork`, `repairPick`, `shownDone`, `rescoped`; `RefreshFaces.RESCOPE_EVERY`;
`FaceMetaBackfill.markPending` a kľúč `face_meta_mark_gen` (krok 2); statický test `T/conventions/FaceScope*`.
V `KNOWN_GAPS` sú `FaceMetaBackfill.run`, `FaceMetaBackfill.runAll` a `FaceMetaBackfill.isPending` (krok 1
zapísal všetky riadky zmluvy 3.7, ktorých funkcia existuje). `WORK` má `FaceMetaBackfill.runAll` a
`FaceMetaBackfill.isPending`, `RELIABLE` má `FaceMetaBackfill.run` a `FaceMetaBackfill.isPending` (T15).
Kontrola z kroku 2: telo `run` obsahuje `passAtAfterRun(` a neobsahuje `KEY_PASS_AT, startedAt`. Kontrola
3.6 bod 17 (krok 4) je funkcia `FaceScopeAnalyzer`, ktorú tu len zavoláš.

## Body práce
1. **`ScopeWork` – zmluva krok 5 a odtlačok podľa O5** (`K/faces/ScopeWork.kt`, bez Androidu a `java.io.File`):
   - `data class MetaWork(val paths: List<String>, val skipped: Set<String>)` a
     `fun metaWork(paths: List<String>, allows: (String) -> Boolean): MetaWork` – podľa zmluvy. `allows` presne
     raz na RÔZNU cestu (vstup môže mať duplikát, keď sa zlúčia dva zoznamy; druhý výskyt sa už nepýta). `paths`
     = povolené v poradí vstupu bez duplikátov, `skipped` = ostatné. Žiadny stat.
   - `fun skipPrint(paths: Collection<String>): String` (O5, T14) – odtlačok množiny:
     `"<počet>:<súčet>"`. Počet = počet RÔZNYCH ciest. Súčet = súčet (Long, pretečenie sa ignoruje) FNV-1a 64
     z UTF-8 bajtov každej rôznej cesty, zapísaný ako `sum.toULong().toString(16)` (malé písmená, bez núl na
     začiatku). Prázdna množina → `"0:0"`. FNV-1a: `h = 0xcbf29ce484222325` (v Kotline `-0x340d631b7bdddcdbL`),
     pre každý bajt `h = (h xor (b.toLong() and 0xff)) * 0x100000001b3L`. Bajty cez `encodeToByteArray()`.
     Konštanty ako `private const val` (detekt `MagicNumber`). Nijaké `hashCode()` (O5: stabilné medzi
     spusteniami). Cesty sa nikam neukladajú.
   - `enum class MetaDecision { RUN, STORE_SKIPPED, NOTHING }` – podľa zmluvy.
   - `fun metaDecision(reliable: Boolean, passAt: Long, newNeedingMeta: Int, skippedNow: String,
     skippedStored: String?): MetaDecision` (O5, T14). Pravidlá v tomto poradí:
     1. `!reliable` → `NOTHING`;
     2. `passAt == 0L` → `RUN`;
     3. `newNeedingMeta > 0` → `RUN`;
     4. `skippedNow == skippedStored` → `NOTHING`;
     5. `count(skippedNow) > count(skippedStored)` → `STORE_SKIPPED` (N15: pribudol zámok). `count` = číslo pred
        `:`; `null`, prázdny alebo neplatný text = `-1`;
     6. inak → `RUN` (počet klesol = niečo sa vrátilo do rozsahu; alebo rovnaký počet s iným súčtom = výmena
        jedného zámku za iný, O5).
     Zložená zmena (niečo sa vráti a zároveň pribudne aspoň toľko preskočených) vedie na `STORE_SKIPPED` –
     prijaté známe obmedzenie (T14; dodatok SPOLOCNE, „Známe obmedzenia línie", bod 3).
     Prečo pravidlo 5 aj pri `null`: po aktualizácii appky je `face_meta_pass_at` z posledného úplného behu, ktorý
     ešte čítal aj zamknuté fotky. Ich údaje sú doplnené, nový celý prechod netreba.

2. **`FaceMetaBackfill.run`** (R5, `RELIABLE`, P7):
   - V bloku na pozadí, vnútri `try`, ako prvé: `val scope = IndexScope(app)` (lokálna `val`, zmluva 3.4).
     Pri `!scope.reliable`: nič sa nezapíše (ani `fillEmbedVersion`, ani prefs), `finished = false`, beh skončí
     cez `onDone(false)` (`IndexingService` ho odloží na ďalšie nabíjanie). Modely sa nenačítajú.
   - Inak ako dnes po kroku 2: `genBefore`, `startedAt`, potom `val skipped = runAll(app, models, scope,
     onProgress)`; `finished = skipped != null`.
   - Pri `finished` pod `synchronized(this)` (ten istý zámok ako `markPending` a zápis z kroku 2) jedným `edit()`:
     `face_meta_skipped = ScopeWork.skipPrint(skipped)` VŽDY a `face_meta_pass_at` len keď
     `ScopeWork.passAtAfterRun(genBefore, genNow, startedAt)` nie je `null` (krok 2 sa nemení). Odtlačok sa zapíše
     aj pri `null`: popisuje stav na konci behu a `face_meta_pass_at` ostane 0, takže ďalší beh príde aj tak.
   - Nová súkromná konštanta `KEY_SKIPPED = "face_meta_skipped"` (zmluva 9: súkromná v triede, ktorá ju vlastní).
   - Detekt (`NestedBlockDepth` 4, `LongMethod`): zápis na konci daj do súkromnej funkcie, napr.
     `finishPass(app, genBefore, startedAt, skipped)`. Baseline nemeň.

3. **`FaceMetaBackfill.runAll`** (R5, Z1, T13, T15, T16, `WORK`):
   - Nový podpis: `private fun runAll(app: Context, models: FaceModels, scope: IndexScope,
     onProgress: (Int, Int) -> Unit): Set<String>?` – `null` = beh sa zastavil, inak zjednotenie preskočených
     ciest oboch zoznamov. Parameter `IndexScope` je v súkromnej funkcii dovolený (3.4).
   - `fillEmbedVersion` ostáva na začiatku ako dnes (len DB).
   - `val meta = ScopeWork.metaWork(dao.getPathsNeedingMeta(), scope::allows)`.
   - Pre priebeh: `val qStart = ScopeWork.metaWork(dao.getPathsNeedingQuality(), scope::allows)`;
     `total = meta.paths.size + meta.skipped.size + qStart.paths.size + qStart.skipped.size` (menovateľ = všetko)
     a `inScope = meta.paths.size + qStart.paths.size`. `qStart.paths` sa nespracúva. Tretie volanie `metaWork`
     je prijaté (T15, zmluva 6.2).
   - Obnova rozsahu (T16, zmluva 2 „rescoped"): obe slučky idú cez `ScopeWork.rescoped(…, { it },
     RefreshFaces.RESCOPE_EVERY, { IndexScope(app).let { s -> if (s.reliable) s::allows else null } },
     onUnreadable = { … })`. Pri `onUnreadable` beh skončí ako zastavený (`return null`, nič ďalšie sa nezapíše).
   - Prvá slučka: `ScopeWork.rescoped(meta.paths, …).chunked(RefreshFaces.RESCOPE_EVERY)`; pre každý kus
     `FaceTakenAt.batch(app, kus.filter { File(it).isFile })` a potom `fillMeta` pre cesty kusa ako dnes. EXIF a
     MediaStore sa tak čítajú len pre cesty, ktoré práve pustil rozsah starý najviac jednu dávku (dnes
     `FaceTakenAt.batch` pre všetky cesty naraz pred slučkou). `metaPaths` ani `getPathsNeedingMeta` sa v tele
     inde nepoužijú (`WORK`).
   - Potom `val qAfter = ScopeWork.metaWork(dao.getPathsNeedingQuality(), scope::allows)` (až po prvej slučke
     ako dnes) a druhá slučka `ScopeWork.rescoped(qAfter.paths, …)` → `fillQuality` ako dnes.
   - Priebeh (T13): `done` = spracované cesty (obe slučky). Všade, kde sa dnes volá `onProgress(done, total)`:
     `onProgress(ScopeWork.shownDone(done, total, inScope), total)`. Funkcia oreže výsledok do `0..total`, takže
     dnešné prekročenie (`qAfter` väčšie ako `qStart`) zmizne. Na začiatku `onProgress(0, total)`, na konci
     úspešného behu `onProgress(total, total)`.
   - `return null` namiesto `return false` pri `!isRunning` (obe slučky). Na konci
     `if (isRunning) meta.skipped + qAfter.skipped else null`. Cesty, ktoré `rescoped` počas behu preskočil, do
     odtlačku nejdú; `isPending` ich pri ďalšom štarte zachytí ako zmenu odtlačku.
   - `FamilyFaces` ostáva lokálna (O2).
   - Komentár hlavičky objektu doplň: fotky v zamknutých a vylúčených priečinkoch sa preskočia a nič sa o nich
     nezapíše; rozsah sa obnovuje každých `RESCOPE_EVERY` fotiek; dobehnú po návrate do rozsahu; uloží sa len
     odtlačok množiny preskočených (nie cesty).

4. **`FaceMetaBackfill.isPending`** (N15, O5, T19):
   - Nový dotaz `FaceDao.getPathsNewNeedingMeta(since: Long): List<String>` =
     `SELECT DISTINCT media_full_path FROM faces WHERE detected_at > :since AND (quality IS NULL OR taken_at IS
     NULL OR box_space = 0)` (zmluva 6.2; len text dotazu, entita ani verzia faces.db sa nemenia).
     `countNewNeedingMeta` ostáva (môže ho volať iný kód; ak nie, nechaj ho).
   - Postup v jednom `try` (pri výnimke `false` ako dnes):
     `passAt`; `val scope = IndexScope(context)`; ak `scope.reliable`:
     `skippedNow = ScopeWork.skipPrint(ScopeWork.metaWork(dao.getPathsNeedingMeta() + dao.getPathsNeedingQuality(),
     scope::allows).skipped)` a `newNeedingMeta = ScopeWork.metaWork(dao.getPathsNewNeedingMeta(passAt),
     scope::allows).paths.size`; inak `skippedNow = ""`, `newNeedingMeta = 0` (pri nespoľahlivom rozsahu sa
     `metaWork` nevolá – vyšlo by „všetko mimo").
     `skippedStored` čítaj cez `prefs.all[KEY_SKIPPED] as? String` (iný typ pod kľúčom = `null`, nie výnimka).
   - T19: nová tvár MIMO rozsahu (aj s `detectedAt` v budúcnosti po posune hodín) tak `RUN` nespúšťa; sleduje ju
     odtlačok. Tvár V ROZSAHU s `detectedAt` v budúcnosti spúšťa `RUN`, kým má neúplné údaje a kým ju hodiny
     nedobehnú; pri nejasnom rámčeku (`box_space` ostane 0) to platí ako dnes (T31). Doslovné
     `minOf(detectedAt, now)` z T19 nepomôže: `face_meta_pass_at` je začiatok behu, vždy pred „teraz", takže
     `minOf(D, now) > passAt` platí ďalej a `RUN` by sa opakoval. Vedúci to potvrdil (T31).
   - `when (ScopeWork.metaDecision(scope.reliable, passAt, newNeedingMeta, skippedNow, skippedStored))`:
     `RUN` → `true`; `STORE_SKIPPED` → pod `synchronized(this)` zapíš `face_meta_skipped = skippedNow`, vráť
     `false`; `NOTHING` → `false`.
   - Len DB a `allows`, žiadny stat ani čítanie súboru. Cenu troch `DISTINCT` dotazov zmeraj, ak sa dá (pozri
     `not_verified`); `isPending` volá len `autoTasks` pri štarte úloh.
   - `FaceMetaBackfill.isPending` je vo `WORK` → `ScopeWork.metaWork` [`getPathsNeedingMeta`,
     `getPathsNeedingQuality`, `getPathsNewNeedingMeta`] a v `RELIABLE` (T15, zmluva 3.7).

5. **Statický test** (`T/conventions/FaceScopeInventory.kt`, `FaceScopeStaticTest.kt`):
   - Z `KNOWN_GAPS` vymaž `FaceMetaBackfill.run`, `FaceMetaBackfill.runAll` a `FaceMetaBackfill.isPending`.
     Test ťa k tomu donúti („odstráň"). `KNOWN_GAPS_CAP` zníž o počet vymazaných (zmluva 3.6 bod 15).
   - `WORK`/`RELIABLE` podľa zmluvy 3.7 musia prejsť bez medzery; `WORK` pre `isPending` dostane zdroj
     `getPathsNewNeedingMeta`.
   - Zmluva 3.6 bod 17 pre `FaceMetaBackfill.runAll`: obe slučky cez `ScopeWork.rescoped(` s `RESCOPE_EVERY` a
     `IndexScope(` v argumentoch; `fillMeta(`, `fillQuality(` a `FaceTakenAt.batch(` až za prvým
     `ScopeWork.rescoped(`.
   - Kontrola z kroku 2 (`passAtAfterRun(`, nie `KEY_PASS_AT, startedAt`) ostáva. Pridaj: v argumentoch
     `FaceTakenAt.batch(` nie je `getPathsNeedingMeta` ani `meta.paths` priamo (len kus z `rescoped`). Logiku daj
     do `FaceScopeAnalyzer`, hlásenie po slovensky (súbor:riadok).
   - Ak analyzátor zaradí novú súkromnú funkciu (`finishPass`) do inventára, súdi sa podľa volajúcich (3.4).

## Čo NEMENIŤ
- `IndexScope`, `Visibility`, `VisibilityRules` (rozsah = zamknuté a vylúčené; skryté patria do rozsahu – M9).
- `fillMeta`, `uprightV1`, `fillQuality`, `FaceTakenAt`, `FaceBoxSpace`, `RelinkData` – správanie nad povolenou
  cestou je rovnaké ako dnes. `stop`, `isRunning`, `MAX_DECODE`, `MAX_ERROR_LEN`.
- `markPending`, `face_meta_mark_gen`, `ScopeWork.passAtAfterRun` (krok 2) – len sa k nim pridá odtlačok.
- `FaceDao` okrem nového dotazu `getPathsNewNeedingMeta` (len text; bod 4). Room entity, verzie, `app/schemas`,
  `app/detekt-baseline.xml`.
- `IndexingService` (`autoTasks`, `runFaceMeta`, texty priebehu). Nová úloha, spúšťač ani hák na zrušenie zámku
  nevzniká – dobehnutie po zrušení zámku príde cez `autoTasks` pri ďalšom behu úloh.
- `RefreshFaces`, `FaceReembedV2`, `FaceRelinker`, `FamilyFaces`, `FamilySync`, `IndexStatus` (iné kroky).
- Počet preskočených sa nikde neukazuje ani nezapisuje okrem odtlačku v prefs (nie je to text pre používateľa).

## Testy
Každý test musí zlyhať, keď sa pokazí rozhodnutie v zátvorke. Pri každom to napíš do KDoc. `allows` v čistých
testoch skladaj z `helpers/VisibilityRules` ako v kroku 4 (zamknutý `/s/A`, fotka `/s/A/B/x.jpg`, vylúčený
`/s/X`, zahrnutý `/s/X/Y`).

`T/faces/ScopeWorkTest.kt`:
- `metaWork` (R5, Z1): vstup `[/s/A/B/x.jpg, /s/C/c.jpg, /s/X/z.jpg, /s/X/Y/y.jpg, /s/C/c.jpg]` →
  `paths == [/s/C/c.jpg, /s/X/Y/y.jpg]`, `skipped == {/s/A/B/x.jpg, /s/X/z.jpg}`; počítadlo `allows` == 4.
- `skipPrint` (O5): `skipPrint(emptyList()) == "0:0"`; `skipPrint(listOf("")) == "1:cbf29ce484222325"`;
  `skipPrint(listOf("a")) == "1:af63dc4c8601ec8c"`; `skipPrint(listOf("/s/A/x.jpg", "/s/A/y.jpg")) ==
  "2:e53ca046cb498933"` a to isté pre `["/s/A/y.jpg", "/s/A/x.jpg", "/s/A/x.jpg"]` (poradie a duplikát);
  `skipPrint(listOf("/s/A/x.jpg", "/s/B/z.jpg")) == "2:674eeb871e648d3f"` (výmena jednej cesty → iný text);
  `skipPrint(listOf("/s/č.jpg")) == "1:79a5b9b29e4b381e"` (UTF-8, nie znaky). Hodnoty sú spočítané mimo appky
  (Python, FNV-1a 64); ak nesedia, najprv over postup podľa bodu 1, nie test.
- `metaDecision` – tabuľka, jeden riadok na pravidlo:
  - `reliable = false`, `passAt = 0` → `NOTHING` (nespoľahlivý rozsah nič nespustí ani nezapíše);
  - `passAt = 0` → `RUN`; `newNeedingMeta = 1` → `RUN` (aj pri zmenenom odtlačku);
  - `now == stored == "2:aa"` → `NOTHING`;
  - `now = "3:bb"`, `stored = "2:aa"` → `STORE_SKIPPED` (N15: nový zámok nespustí celý prechod);
  - `now = "1:cc"`, `stored = "2:aa"` → `RUN` (zrušenie zámku → dobehne);
  - `now = "2:dd"`, `stored = "2:aa"` → `RUN` (O5: výmena pri rovnakom počte);
  - `stored = null` a `stored = "x"` pri `now = "0:0"` → `STORE_SKIPPED` (po aktualizácii bez celého prechodu);
  - T14, zložená zmena: `now = "3:ee"`, `stored = "2:aa"` (jedna cesta sa vrátila, dve pribudli) →
    `STORE_SKIPPED` (prijaté obmedzenie; test ho drží viditeľné).
- `shownDone` (T13) netreba znova – stráži ho krok 4. Pridaj len prípad kroku 5: `shownDone(12, 20, 10) == 20`
  (dnešné prekročenie po raste zoznamu kvality).

`T/conventions/FaceScopeStaticTest.kt` a `FaceScopeAnalyzerTest.kt`:
- tri medzery vymazané (`run`, `runAll`, `isPending`) a `KNOWN_GAPS_CAP` o 3 nižší, strom bez hlásenia
  (Z1, N4); `WORK`/`RELIABLE` pre `isPending`;
- samotest novej kontroly: umelý `runAll` s `FaceTakenAt.batch(meta.paths…)` pred slučkou → hlásenie; správna
  verzia → nič. Kontrolu 3.6 bod 17 stráži samotest z kroku 4; tu ju len zavolaj pre `runAll`.

`T/ui/FaceMetaPendingTest.kt` (Robolectric, len s `-Pui`; vzor zámku `AlbumExcludedSmokeTest`:
`app.config.addFolderProtection(cesta, "hash", PROTECTION_PIN)`, odomknutie `removeFolderProtection`):
- N15 + R5 (príbeh). Do `FacesDatabase.getInstance(app)` vlož tváre (`FaceEntity`, `detectedAt = 500`):
  `open/a.jpg` úplná (`boxSpace = 2`, `takenAt` aj `quality` vyplnené) a `lock/b.jpg` s `boxSpace = 0`. Cesty sú
  v `TemporaryFolder`, súbory netreba (`isPending` nerobí stat). Prefs `galeria_faces`:
  `face_meta_pass_at = 1000`. Zamkni priečinok `lock`.
  1. `isPending(app) == false` a `face_meta_skipped == ScopeWork.skipPrint(listOf(<cesta lock/b.jpg>))`.
     Dnešný kód vráti `false`, ale kľúč nezapíše → test zlyhá.
  2. Druhé volanie `false`, odtlačok sa nezmení.
  3. Po `removeFolderProtection` → `isPending(app) == true`. Dnešný kód vráti `false` → test zlyhá.
- T19 (povinný): príbeh N15 po bode 2, potom tvár `lock/d.jpg` s `boxSpace = 0` a `detectedAt =
  System.currentTimeMillis() + 1 deň` (hodiny išli dopredu) → `isPending == false` aj pri druhom volaní (dnes:
  `countNewNeedingMeta(1000) > 0` → `true` pri každom štarte). Druhý prípad: tá istá tvár na `open/d.jpg` →
  `true` (nová tvár v rozsahu spustí prechod).
- O5 (samostatný test): tváre `lock/b.jpg` a `lock2/c.jpg`, obe `boxSpace = 0`, `detectedAt = 500`; zamknutý len
  `lock2`; `face_meta_pass_at = 1000`; do prefs priamo `face_meta_skipped = skipPrint(listOf(<lock/b.jpg>))`.
  Teraz je preskočená len `lock2/c.jpg` (rovnaký počet 1, iný súčet) → `isPending == true`. Verzia, ktorá
  porovnáva len počet, vráti `false` → test zlyhá.
- Nespoľahlivý rozsah, POVINNE (oddiel 5 „žiadny zápis hotovo v žiadnej úlohe"): s `unreadableScope(app)`
  (krok 1, `T/ui/ScopeTestContexts.kt`; hádže len pre súbor nastavení `Visibility`) a údajmi príbehu N15:
  (a) `isPending(obal) == false` a `face_meta_skipped` sa nezapíše; (b) `FaceMetaBackfill.run(obal, …)` skončí
  `onDone(false)`, `face_meta_pass_at` ostane `1000`, `face_meta_skipped` sa nezapíše a tvár `lock/b.jpg` ostane
  s `boxSpace = 0` (nič sa nedoplnilo). Čakanie cez `CountDownLatch`. Ak `run` v Robolectric spadne pred
  rozsahom, oprav obal; ak to nejde, napíš presný dôvod do výsledku ako nesplnený bod (nie len do
  `not_verified`) – vedúci rozhodne.
- T16 (povinný), priečinok zamknutý počas behu: 200 tvárí s `boxSpace = 0` na cestách `open/f000.jpg` …
  `open/f199.jpg` (súbory netreba) a ako posledná vložená tvár `late/x.jpg` (skutočný JPEG cez `SmokeFixtures`).
  `late` na začiatku NIE JE zamknutý. `FaceMetaBackfill.run(app, …)` s `onProgress`, ktorý pri prvom volaní
  s `done > 0` zamkne `late`. Očakávané: tvár `late/x.jpg` ostane s `boxSpace = 0` (rozsah obnovený pri indexe
  200 ju nepustil). S jedným rozsahom na celý beh by sa doplnila → test zlyhá. Poradie `DISTINCT` bez `ORDER
  BY` nie je zaručené: over, že `late/x.jpg` je v zozname na indexe ≥ 200, inak napíš presný dôvod ako
  nesplnený bod.
- Ak Room v Robolectric nejde (`FacesDatabase.getInstance`), napíš to do `not_verified` a nechaj čisté testy.

Testy z rozhodnutí, oddiel 5, ktoré tento krok pokrýva: „nový zámok nespustí celý prechod dopĺňania údajov
(N15)" a časť „nespoľahlivý rozsah → žiadny zápis hotovo" pre `FaceMetaBackfill`.

## Overenie
Gradle len cez `<scratchpad>/tools/gw.sh`
na pozadí a blokujúce čakanie podľa SPOLOCNE.md. `<kópia>` = `…/wt69/tvare`. Pred prácou `git -C <kópia> fetch
origin`; ak sa `origin/rel-0.69` pohol, neprebázuj, napíš to.
1. Počas práce: `gw.sh <kópia> :app:compileFossDebugKotlin :app:testFossDebugUnitTest
   --tests 'org.fossify.gallery.faces.*' --tests 'org.fossify.gallery.conventions.*'`.
2. Cielený Robolectric: `gw.sh <kópia> :app:testFossDebugUnitTest -Pui
   --tests 'org.fossify.gallery.ui.FaceMetaPendingTest'`.
3. Na konci: `gw.sh <kópia> :app:testFossDebugUnitTest :app:detekt` (krok 5 nie je v zozname dymových testov).
4. `git -C <kópia> status --short app/schemas` – prázdny.
5. Commity po celkoch (napr. „ScopeWork pre dopĺňanie údajov", „dopĺňanie údajov v rozsahu", „isPending a
   odtlačok preskočených", „statický test"), push `origin tvare-zamok`.

## Čo vrátiť
Podľa dodatku (`zadaniaTvare/SPOLOCNE.md`, posledný oddiel) a navyše:
- `known_gaps` po kroku: má ostať len to, čo zmluva 3.7 dáva krokom 6 a 7, a medzery `mimo línie`;
- `contract_deviations`: každá odchýlka (`skipPrint`, `String` odtlačok, tretie `metaWork`, `isPending` vo
  `WORK`/`RELIABLE`, `getPathsNewNeedingMeta` a `rescoped` v `runAll` už v zmluve sú);
- `not_verified`: cena troch `DISTINCT` v `isPending` na veľkej knižnici; správanie na telefóne (priebeh
  „dopĺňanie údajov" pri zamknutom priečinku, dobehnutie po zrušení zámku pri najbližšom nabíjaní); Robolectric
  časti, ktoré nešli;
- riziká:
  - zložená zmena (T14): známe obmedzenie, dodatok SPOLOCNE, „Známe obmedzenia línie", bod 3;
  - premenovanie alebo presun vnútri zámku zmení súčet pri rovnakom počte → jeden celý prechod navyše (O5,
    vedome);
  - zmazanie zamknutej fotky s neúplnými údajmi zníži počet → jeden celý prechod navyše;
  - priečinok zamknutý počas behu: fotky do konca rozbehnutej dávky (najviac `RESCOPE_EVERY`) sa ešte
    prečítajú (T16, rovnako ako v krokoch 4 a 7);
  - tvár v rozsahu s `detectedAt` v budúcnosti (posun hodín) alebo s nejasným rámčekom (`box_space`
    ostane 0) spúšťa `RUN` opakovane ako dnes (T31, vedome);
- `changelog` (jedna veta): Dopĺňanie údajov tvárí preskočí fotky v zamknutých a vylúčených priečinkoch;
  po zrušení zámku ich doplní samo pri najbližšom nabíjaní.
