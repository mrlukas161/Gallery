# Línia „Tváre a zamknuté priečinky" – krok 5 z 8: dopĺňanie údajov
Kľúč línie: `tvare` · vetva: `tvare-zamok` · pracovná kópia:
<scratchpad>/wt69/tvare (vytvoril ju krok 1).

## Cieľ
Dopĺňanie údajov starých tvárí (`FaceMetaBackfill`) dnes číta EXIF, hlavičku aj pixely aj z fotiek v zamknutých
a vylúčených priečinkoch. Po tomto kroku ich preskočí ešte pred `FaceTakenAt.batch` a nič o nich nezapíše (R5).
Nový zámok nespustí celý prechod: uloží sa len odtlačok množiny preskočených ciest (N15, O5). Keď sa niečo vráti
do rozsahu, prechod sa spustí sám pri ďalšom nabíjaní; priebeh neukáže počet preskočených (O8).

## Podklady na prečítanie
Cesty sú v <scratchpad>/.
1. `zadania69/SPOLOCNE.md` a `zadaniaTvare/SPOLOCNE.md` (dodatok línie; pri rozdiele platí dodatok).
2. `diag/tvare-zamok/rozhodnutia-veduceho.md`: oddiel 0 (Z1, Z2), R5, oddiel 3 (N15), oddiel 5 (posledná odrážka
   „nový zámok nespustí celý prechod"), oddiel 9 (P7) a oddiel 10 (O1, O2, O5, O8). Oddiely 8–10 majú prednosť.
3. `zadaniaTvare/zmluva.md`: oddiel 1, oddiel 2 (časti „Krok 2", „Krok 4", „Krok 5"), 3.4–3.7, 6.2 a 9.
   Zmluva je od kontroly zadaní zosúladená s O5 (text „počet:súčet", `String`, pravidlo 6). Ostatné návrhy
   tohto kroku sú v zmluve, oddiel 12; vráť ich v `contract_deviations` (zoznam v „Čo vrátiť").
4. `diag/tvare-zamok/oponentura-uplnost.md`, N15; `diag/tvare-zamok/mapa-ulohy.md` – časť o `FaceMetaBackfill`.
5. `zadaniaTvare/tvare-2.md`, bod 7 (`markPending`, `face_meta_mark_gen`, `passAtAfterRun`) a `tvare-4.md`,
   bod 1 (`ScopeWork.shownDone`).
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
`passAtAfterRun`, `refreshWork`, `queueWork`, `repairPick` a (ak ju vedúci prijal) `shownDone`;
`FaceMetaBackfill.markPending` a kľúč `face_meta_mark_gen` (krok 2); statický test `T/conventions/FaceScope*`.
V `KNOWN_GAPS` sú `FaceMetaBackfill.run` a `FaceMetaBackfill.runAll`. `WORK` má `FaceMetaBackfill.runAll` →
`ScopeWork.metaWork` [`getPathsNeedingMeta`, `getPathsNeedingQuality`], `RELIABLE` má `FaceMetaBackfill.run`.
Kontrola z kroku 2: telo `run` obsahuje `passAtAfterRun(` a neobsahuje `KEY_PASS_AT, startedAt`.
**Over:** či krok 4 zaviedol `ScopeWork.shownDone`. Ak ho vedúci nahradil iným pravidlom, použi to isté ako krok 4.

## Body práce
1. **`ScopeWork` – zmluva krok 5 a odtlačok podľa O5** (`K/faces/ScopeWork.kt`, bez Androidu a `java.io.File`):
   - `data class MetaWork(val paths: List<String>, val skipped: Set<String>)` a
     `fun metaWork(paths: List<String>, allows: (String) -> Boolean): MetaWork` – podľa zmluvy. `allows` presne
     raz na RÔZNU cestu (vstup môže mať duplikát, keď sa zlúčia dva zoznamy; druhý výskyt sa už nepýta). `paths`
     = povolené v poradí vstupu bez duplikátov, `skipped` = ostatné. Žiadny stat.
   - **Navrhnuté (O5, mimo zmluvy):** `fun skipPrint(paths: Collection<String>): String` – odtlačok množiny:
     `"<počet>:<súčet>"`. Počet = počet RÔZNYCH ciest. Súčet = súčet (Long, pretečenie sa ignoruje) FNV-1a 64
     z UTF-8 bajtov každej rôznej cesty, zapísaný ako `sum.toULong().toString(16)` (malé písmená, bez núl na
     začiatku). Prázdna množina → `"0:0"`. FNV-1a: `h = 0xcbf29ce484222325` (v Kotline `-0x340d631b7bdddcdbL`),
     pre každý bajt `h = (h xor (b.toLong() and 0xff)) * 0x100000001b3L`. Bajty cez `encodeToByteArray()`.
     Konštanty ako `private const val` (detekt `MagicNumber`). Nijaké `hashCode()` (O5: stabilné medzi
     spusteniami). Cesty sa nikam neukladajú.
   - `enum class MetaDecision { RUN, STORE_SKIPPED, NOTHING }` – podľa zmluvy.
   - `fun metaDecision(reliable: Boolean, passAt: Long, newNeedingMeta: Int, skippedNow: String,
     skippedStored: String?): MetaDecision` – **typy `String` a `String?` namiesto `Int` (O5)**. Pravidlá
     v tomto poradí:
     1. `!reliable` → `NOTHING`;
     2. `passAt == 0L` → `RUN`;
     3. `newNeedingMeta > 0` → `RUN`;
     4. `skippedNow == skippedStored` → `NOTHING`;
     5. `count(skippedNow) > count(skippedStored)` → `STORE_SKIPPED` (N15: pribudol zámok). `count` = číslo pred
        `:`; `null`, prázdny alebo neplatný text = `-1`;
     6. inak → `RUN` (počet klesol = niečo sa vrátilo do rozsahu; alebo rovnaký počet s iným súčtom = výmena
        jedného zámku za iný, O5).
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

3. **`FaceMetaBackfill.runAll`** (R5, Z1, O8, `WORK`):
   - Nový podpis: `private fun runAll(app: Context, models: FaceModels, scope: IndexScope,
     onProgress: (Int, Int) -> Unit): Set<String>?` – `null` = beh sa zastavil, inak zjednotenie preskočených
     ciest oboch zoznamov. Parameter `IndexScope` je v súkromnej funkcii dovolený (3.4).
   - `fillEmbedVersion` ostáva na začiatku ako dnes (len DB).
   - `val meta = ScopeWork.metaWork(dao.getPathsNeedingMeta(), scope::allows)`.
   - Pre priebeh: `val qStart = ScopeWork.metaWork(dao.getPathsNeedingQuality(), scope::allows)`;
     `total = meta.paths.size + meta.skipped.size + qStart.paths.size + qStart.skipped.size` (menovateľ = všetko,
     O8) a `inScope = meta.paths.size + qStart.paths.size`. `qStart.paths` sa nespracúva. Je to tretie volanie
     `metaWork` (zmluva hovorí „dvakrát") – vráť v `contract_deviations`.
   - `FaceTakenAt.batch(app, meta.paths.filter { File(it).isFile })` – stat aj MediaStore len nad cestami v
     rozsahu. `metaPaths` ani `getPathsNeedingMeta` sa v tele inde nepoužijú (`WORK`).
   - Prvá slučka cez `meta.paths` (`fillMeta` ako dnes). Potom
     `val qAfter = ScopeWork.metaWork(dao.getPathsNeedingQuality(), scope::allows)` (až po prvej slučke ako dnes)
     a druhá slučka cez `qAfter.paths` (`fillQuality` ako dnes).
   - `done` = vybavené cesty v rozsahu (obe slučky). Všade, kde sa dnes volá `onProgress(done, total)`:
     `onProgress(ScopeWork.shownDone(done, inScope, total), total)`. Funkcia oreže výsledok do `0..total`, takže
     dnešné prekročenie (`qAfter` väčšie ako `qStart`) zmizne. Na začiatku `onProgress(0, total)`.
   - `return null` namiesto `return false` pri `!isRunning` (obe slučky). Na konci
     `if (isRunning) meta.skipped + qAfter.skipped else null`.
   - `FamilyFaces` ostáva lokálna (O2). Živú kontrolu zámku počas behu (ako N10 v kroku 4) tento krok NEPRIDÁVA –
     zmluva ju nežiada; riziko je v „Čo vrátiť".
   - Komentár hlavičky objektu doplň: fotky v zamknutých a vylúčených priečinkoch sa preskočia a nič sa o nich
     nezapíše; dobehnú po návrate do rozsahu; uloží sa len odtlačok množiny preskočených (nie cesty).

4. **`FaceMetaBackfill.isPending`** (N15, O5):
   - Postup v jednom `try` (pri výnimke `false` ako dnes):
     `passAt`; `val scope = IndexScope(context)`; ak `scope.reliable`:
     `skippedNow = ScopeWork.skipPrint(ScopeWork.metaWork(dao.getPathsNeedingMeta() + dao.getPathsNeedingQuality(),
     scope::allows).skipped)`, inak `""` (pri nespoľahlivom rozsahu sa `metaWork` nevolá – vyšlo by „všetko mimo").
     `skippedStored` čítaj cez `prefs.all[KEY_SKIPPED] as? String` (iný typ pod kľúčom = `null`, nie výnimka).
     `newNeedingMeta = dao.countNewNeedingMeta(passAt)`.
   - `when (ScopeWork.metaDecision(scope.reliable, passAt, newNeedingMeta, skippedNow, skippedStored))`:
     `RUN` → `true`; `STORE_SKIPPED` → pod `synchronized(this)` zapíš `face_meta_skipped = skippedNow`, vráť
     `false`; `NOTHING` → `false`.
   - Len DB a `allows`, žiadny stat ani čítanie súboru. Cenu dvoch `DISTINCT` dotazov zmeraj, ak sa dá (pozri
     `not_verified`); `isPending` volá len `autoTasks` pri štarte úloh.
   - **Navrhnuté (mimo zmluvy):** `FaceMetaBackfill.isPending` pridaj do `WORK` →
     `ScopeWork.metaWork` [`getPathsNeedingMeta`, `getPathsNeedingQuality`] a do `RELIABLE`. Stráži, že sa
     zoznamy neprejdú mimo `metaWork` a že nespoľahlivý rozsah nezapíše odtlačok. Vráť v `contract_deviations`.

5. **Statický test** (`T/conventions/FaceScopeInventory.kt`, `FaceScopeStaticTest.kt`):
   - Z `KNOWN_GAPS` vymaž `FaceMetaBackfill.run` a `FaceMetaBackfill.runAll`. Test ťa k tomu donúti („odstráň").
     `DONE_STEPS` doplň o `5` (zmluva 3.6 bod 17).
   - `WORK`/`RELIABLE` podľa zmluvy 3.7 musia prejsť bez medzery; pribudne riadok `isPending` z bodu 4.
   - Kontrola z kroku 2 (`passAtAfterRun(`, nie `KEY_PASS_AT, startedAt`) ostáva. Pridaj: v tele `runAll` je
     `FaceTakenAt.batch(` až za prvým `ScopeWork.metaWork(` (poradie podľa posunu v texte bez komentárov) a v
     argumentoch `FaceTakenAt.batch(` je `meta.paths` (alebo meno, ktoré si dal výsledku). Logiku daj do
     `FaceScopeAnalyzer`, hlásenie po slovensky (súbor:riadok).
   - Ak analyzátor zaradí novú súkromnú funkciu (`finishPass`) do inventára, súdi sa podľa volajúcich (3.4).

## Čo NEMENIŤ
- `IndexScope`, `Visibility`, `VisibilityRules` (rozsah = zamknuté a vylúčené; skryté patria do rozsahu – M9).
- `fillMeta`, `uprightV1`, `fillQuality`, `FaceTakenAt`, `FaceBoxSpace`, `RelinkData` – správanie nad povolenou
  cestou je rovnaké ako dnes. `stop`, `isRunning`, `MAX_DECODE`, `MAX_ERROR_LEN`.
- `markPending`, `face_meta_mark_gen`, `ScopeWork.passAtAfterRun` (krok 2) – len sa k nim pridá odtlačok.
- `FaceDao` (dotazy ani podpisy), Room entity, verzie, `app/schemas`, `app/detekt-baseline.xml`.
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
  - `stored = null` a `stored = "x"` pri `now = "0:0"` → `STORE_SKIPPED` (po aktualizácii bez celého prechodu).
- `shownDone` (O8) netreba znova – stráži ho krok 4. Pridaj len prípad kroku 5: `shownDone(12, 10, 20) == 20`
  (dnešné prekročenie po raste zoznamu kvality).

`T/conventions/FaceScopeStaticTest.kt` a `FaceScopeAnalyzerTest.kt`:
- dve medzery vymazané, strom bez hlásenia (Z1, N4); `WORK`/`RELIABLE` pre `isPending`;
- samotest novej kontroly poradia: umelý `runAll` s `FaceTakenAt.batch(` pred `metaWork(` alebo s
  `metaPaths.filter` v argumente → hlásenie; správna verzia → nič.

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
- `known_gaps` po kroku: má ostať len to, čo zmluva 3.7 dáva krokom 6 a 7 (a čo kroky 1–4 zapísali s krokom > 5);
- `contract_deviations`: `face_meta_skipped` je `String` „počet:súčet" (zmluva 9: `Int`; O5);
  `metaDecision(…, skippedNow: String, skippedStored: String?)` (zmluva: `Int`, `Int`); nová
  `ScopeWork.skipPrint`; pravidlo 6 v `metaDecision` (zmluva 6.2: „inak `NOTHING`"; O5 to mení na `RUN` pri
  rovnakom počte a inom súčte); tretie volanie `metaWork` v `runAll`; `isPending` vo `WORK` a `RELIABLE`;
- `not_verified`: cena dvoch `DISTINCT` v `isPending` na veľkej knižnici; správanie na telefóne (priebeh
  „dopĺňanie údajov" pri zamknutom priečinku, dobehnutie po zrušení zámku pri najbližšom nabíjaní); Robolectric
  časti, ktoré nešli;
- riziká:
  - priečinok zamknutý POČAS behu sa do konca behu nezistí (rozsah sa neobnovuje, na rozdiel od kroku 4/N10);
    fotky v ňom sa ešte prečítajú. Návrh: obnova rozsahu po dávkach ako v kroku 4 – rozhodne vedúci;
  - zložená zmena: niečo sa vráti do rozsahu a zároveň pribudne aspoň toľko preskočených ciest → `STORE_SKIPPED`,
    vrátené cesty dobehne až najbližší prechod spustený z iného dôvodu (nová tvár, `markPending`);
  - premenovanie alebo presun vnútri zámku zmení súčet pri rovnakom počte → jeden celý prechod navyše (O5,
    vedome);
  - zmazanie zamknutej fotky s neúplnými údajmi zníži počet → jeden celý prechod navyše;
  - čas detekcie v budúcnosti (hodiny telefónu išli dopredu a vrátili sa): `countNewNeedingMeta(passAt)` ráta
    `detected_at > passAt`. Tvár mimo rozsahu s takým `detectedAt` sa nedoplní, ostane „nová" a `isPending`
    vráti `RUN` pri každom štarte úloh, kým čas telefónu `detectedAt` nedobehne. Nič sa nečíta (prechod
    preskočí cesty mimo rozsahu), stojí to len prechod cez cesty v rozsahu, ktoré ešte údaje nemajú. To isté
    robí dnes nedoplniteľná tvár v rozsahu. Oprava (orezať `detected_at` na teraz) by menila dotaz `FaceDao`,
    ktorý tento krok nemení. Do kódu nič nepridávaj, len do rizík;
- `changelog` (jedna veta): Dopĺňanie údajov tvárí preskočí fotky v zamknutých a vylúčených priečinkoch;
  po zrušení zámku ich doplní samo pri najbližšom nabíjaní.
