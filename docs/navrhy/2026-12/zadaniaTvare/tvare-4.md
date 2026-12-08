# Línia „Tváre a zamknuté priečinky" – krok 4 z 8: prepracovanie, fronta, denná oprava
Kľúč línie: `tvare` · vetva: `tvare-zamok` · pracovná kópia:
<scratchpad>/wt69/tvare (vytvoril ju krok 1).

## Cieľ
„Prepracovať tváre", fronta po otočení a denná oprava odtlačkov dnes otvárajú aj fotky v zamknutých a vylúčených
priečinkoch. Po tomto kroku ich preskočia bez zápisu: prepracovanie s obnovou rozsahu počas dlhého behu (N10),
fronta cestu mimo rozsahu podrží až do návratu do rozsahu (R7) a denná oprava vyberá z väčšej vzorky len povolené
cesty (N14). Používateľ sa pred spustením dozvie, že zamknuté a vylúčené sa preskočia (R6).

## Podklady na prečítanie
Cesty sú v <scratchpad>/.
1. `zadania69/SPOLOCNE.md` a `zadaniaTvare/SPOLOCNE.md` (dodatok línie; pri rozdiele platí dodatok).
2. `diag/tvare-zamok/rozhodnutia-veduceho.md`: oddiel 0 (Z1, Z2), R1, R6, R7, R13 (posledné dve odrážky o dennej
   oprave), oddiel 3 (nález 5, nález 8, N10, N14), oddiel 9 (P6), oddiel 10 (O2) a oddiel 11 (T8, T13, T16, T18,
   T20). Novší oddiel má prednosť; T13 nahrádza O8.
3. `zadaniaTvare/zmluva.md`: oddiel 1, oddiel 2 (časti „Krok 1" a „Krok 4"), 3.4–3.7, 6.1, 9 a 10.
4. `diag/tvare-zamok/mapa-ulohy.md`, kap. 4 (4a, 4b, 4c) – dnešné správanie troch vstupov `RefreshFaces`.
5. `zadaniaTvare/mapa-presuny.md`, oddiel 5 „Nález 5" (premenovanie položky fronty, súbeh).
Skratky: `K/` = `app/src/main/kotlin/org/fossify/gallery/`, `T/` = `app/src/test/kotlin/org/fossify/gallery/`.

## Východiskový stav
Overené na `rel-0.69` @ `6cde62900` (súbory `faces/`, `services/IndexingService.kt` v časti `runReembed`,
`activities/SettingsActivity.kt` v časti `setupReembed` a `reembed_confirm` sú zhodné aj na `fc9e04859` a na
`origin/ui069-e1a`; E2a ani E1a ich nemenia). Čo pridali kroky 1–3, je podľa zmluvy – over to v strome.

**`K/faces/RefreshFaces.kt` (object `RefreshFaces`) dnes:**
- `run(context, onWaiting, onProgress, onDone, onError)`: pri `FaceEmbedVersion.isPending` hneď
  `onError(tb_refresh_wait_v2)`; potom `owner.compareAndSet`; na vlákne na pozadí `ensureIdsAboveReferences`,
  `paths = dao.getProcessedPaths()` (všetky riadky `indexed_photos`), `total = paths.size`, slučka
  `refreshPhoto(dao, path, models)` (`UprightDecoder.decode`, `FullResCrop.open`, detekcia, zápis na mieste).
  Priebeh `onProgress(done, total)` každých 5 fotiek a cez `HeavySlot(onResume = …)`. Rozsah nikde.
- `refreshPaths(context, paths)` (`internal`): vlastník `owner`, `FaceModels`, súkromná `refreshAll(appCtx, paths,
  models, active, done)`. Tá volá `ensureIdsAboveReferences`, `FaceV2Staging.get` pri `isPending` a pre každú cestu
  `if (!File(path).exists() || refreshOne(…)) done.add(path)`. Rozsah nikde.
- `repairUnembedded(dao, models, maxPhotos, running)` (`internal`): `dao.getPathsWithUnembeddedFaces(maxPhotos)`
  (`SELECT DISTINCT … WHERE embedding IS NULL ORDER BY RANDOM() LIMIT :limit`) → `repairPhoto` → `repairDecoded`.
- Detekt baseline má pre `run` záznam `CyclomaticComplexMethod` viazaný na podpis. Baseline sa nemení.

**`K/faces/FaceIndexer.kt`, súkromná `maybeRepairUnembedded(context, dao, models, active)` (v `object
FaceIndexer`, `FaceModels(context, slot)` modely načítava lenivo):** pri
`FaceEmbedVersion.isPending` koniec; raz za `REPAIR_INTERVAL_MS` (24 h, kľúč `faces_embed_repair_at`); čas sa
zapíše PRED opravou; potom `RefreshFaces.repairUnembedded(dao, models, REPAIR_MAX_PHOTOS /* 100 */, active)`.

**`K/faces/FaceRefreshQueue.kt`:** prefs `galeria_faces` / `faces_refresh_pending`. `add` → `processAsync`.
`processAsync` (volá ho aj každý `FaceRelinker.relink`) → `RefreshFaces.refreshPaths(app, pending)` →
`update { it.removeAll(done) }`. Krok 2 pridal `rename(context, oldPath, newPath)` pod tým istým `lock` (nález 5,
P6) a volá ho `FaceRelinker.apply` pri `MOVED`; krok 3 ide cez `apply` tiež (`followMoves`).
Sprísnenie P6 v `refreshAll` sa nerobí (T8); krok 2 ho nezaviedol a tento krok ho nepridáva.

**`K/services/IndexingService.kt`, `runReembed`:** `onError = { fail("reembed", it); next() }`. `fail` zapíše
`lastError = "reembed: <text>"` aj do prefs (`index_last_error`). Overené čítaním: text sa ukáže v Nastaveniach
v prehľade spracovania ako `index_overview_error` („Chyba: %1$s — ťuknutím skúsiš znova"), na Domove
(`MainActivity`, na E1a karta Viac `MoreTab.refreshStatus`) cez `IndexingService.lastError`. Na telefóne neoverené.

**`app/src/main/res/values/strings.xml`, `reembed_confirm`:** „Znova prejdem … Trvá to dlhšie — najlepšie pri
nabíjaní. Spustiť?" Potvrdenie ukazuje `SettingsActivity.setupReembed` (`ConfirmationDialog`).

**Z krokov 1–3 (zmluva):** `IndexScope.reliable`; `internal object ScopeWork` so `split`, `keysToCompute`,
`passAtAfterRun`; statický test `T/conventions/FaceScope*` s `KNOWN_GAPS`, kde sú (okrem iných) `RefreshFaces.run`,
`RefreshFaces.refreshPaths`, `RefreshFaces.refreshAll`, `RefreshFaces.repairUnembedded`,
`FaceIndexer.maybeRepairUnembedded`; `WORK` a `RELIABLE` majú riadky tohto kroku podľa zmluvy 3.7.
Súbor `app/src/main/res/values/strings_tvare_zamok.xml` ešte nemusí existovať (kroky 1–3 texty nemajú).

**Ako sa správa rozsah (dôležité pre N10):** `IndexScope` → `Visibility` → `VisibilityRules`. Nová inštancia
znova načíta zamknuté, vylúčené aj zahrnuté priečinky. V rámci JEDNEJ inštancie si `VisibilityRules` pamätá
rozhodnutie po priečinkoch (`scopeByFolder`, `lockedByFolder`). Priečinok, ktorý už inštancia raz posúdila,
sa v nej nezmení ani po zamknutí. Preto obnova rozsahu = NOVÁ inštancia, nie opakované `allows` na starej.

## Body práce
1. **`ScopeWork` – päť funkcií zo zmluvy** (`K/faces/ScopeWork.kt`, bez Androidu; zmluva 2, „Krok 4"):
   - `data class RefreshWork(val paths: List<String>, val total: Int)` a
     `fun refreshWork(processed: List<String>, allows: (String) -> Boolean): RefreshWork` – `paths` = cesty
     v rozsahu v poradí vstupu, `total = processed.size`. `allows` presne raz na cestu.
   - `data class QueueWork(val process: List<String>, val settled: Set<String>)` a
     `fun queueWork(queued: Collection<String>, allows: (String) -> Boolean, exists: (String) -> Boolean): QueueWork`
     – pre každú cestu najprv `allows`, potom `exists` (oboje presne raz, aj pre cestu mimo rozsahu – to je stat na
     „chýba", R1). Neexistuje → `settled` (v rozsahu aj mimo). Existuje a v rozsahu → `process` (poradie vstupu).
     Existuje a mimo rozsahu → ani jedno, ostane vo fronte (R7).
   - `fun repairPick(sample: List<String>, allows: (String) -> Boolean, max: Int): List<String>` – prvých `max`
     povolených v poradí vzorky. Po nájdení `max` sa `allows` už nevolá. `max <= 0` → prázdny zoznam.
   - `fun shownDone(done: Int, total: Int, inScope: Int): Int` (T13 – jedno pravidlo pre všetky ukazovatele
     priebehu línie, nahrádza O8): `inScope <= 0` → `total`; inak `(done.toLong() * total / inScope)` orezané do
     `0..total`. Na začiatku `0`, pri `done == inScope` `total`. Pevné číslo „hotové + mimo rozsahu" by v prvom
     oznámení prezradilo počet fotiek v zámku; pomerné číslo nezvýši čitateľa o počet v zámku (zvyšok rizika
     je prijatý, T32). Použijú ju aj kroky 5 a 7.
   - `fun <T> rescoped(items: List<T>, pathOf: (T) -> String, every: Int, newScope: () -> ((String) -> Boolean)?,
     onUnreadable: () -> Unit): Sequence<T>` (T16 – obnova rozsahu po dávkach, tá istá pre kroky 4, 5 a 7):
     lenivá postupnosť. Pred položkou s indexom 0, `every`, 2·`every`, … zavolá `newScope()`. `null` →
     `onUnreadable()` raz a postupnosť skončí. Inak vydá položky, ktorých cestu pustí aktuálny `allows` (presne
     raz na položku); ostatné preskočí. `every <= 0` → `IllegalArgumentException`. Nič sa nevyhodnotí, kým
     volajúci postupnosť nečíta.

2. **`RefreshFaces.run` – „Prepracovať tváre"** (R6, N10, Z1):
   - Kontrola `FaceEmbedVersion.isPending` a `owner` ostávajú, ako sú, a v tom istom poradí.
   - Na vlákne na pozadí, pred `ensureIdsAboveReferences` a pred prvým čítaním: `val scope = IndexScope(appCtx)`.
     Pri `!scope.reliable` sa nič nespracuje a beh skončí chybou
     `appCtx.getString(R.string.tz_scope_unreadable)` cez `onError` (raz). `owner` sa uvoľní ako dnes vo `finally`,
     modely sa nenačítajú, `lastResult` sa nemení.
   - Zoznam práce: `val work = ScopeWork.refreshWork(dao.getProcessedPaths(), scope::allows)`. Statický test
     (`WORK`) dovolí `getProcessedPaths` len v argumentoch tohto volania. `total = work.total`.
   - N10, T16: `internal const val RESCOPE_EVERY = 200` v `RefreshFaces` (krok 5 a 7 ju použijú tiež). Slučka
     ide v súkromnej funkcii `refreshInScope(appCtx, dao, models, work, active, progress)` cez
     `ScopeWork.rescoped(work.paths, { it }, RESCOPE_EVERY, { IndexScope(appCtx).let { s -> if (s.reliable)
     s::allows else null } }, onUnreadable = { unreadable = true })`. Obnova = NOVÁ inštancia `IndexScope` na
     začiatku každej dávky (rozhodnutie sa v inštancii pamätá po priečinkoch). Pri `unreadable` beh skončí
     chybou `tz_scope_unreadable` ako vyššie (doterajšie opravy ostávajú, sú na mieste). Fotka, ktorú nová
     inštancia nepustí, sa preskočí bez zápisu.
   - Priebeh (T13): `done` = počet spracovaných ciest z `work.paths`. Všade, kde sa dnes volá
     `onProgress(done, total)` (aj `HeavySlot(onResume = …)`), sa volá
     `onProgress(ScopeWork.shownDone(done, work.total, work.paths.size), work.total)`. Na konci úspešného behu
     (aj keď `rescoped` niečo preskočilo) `onProgress(work.total, work.total)`. Keď je `work.paths` prázdne, beh
     pošle `onProgress(total, total)` a skončí `onDone(0, 0)`.
   - Detekt: `NestedBlockDepth` a dĺžka. `refreshInScope` vráti počty `updated`, `added` a príznak „rozsah sa
     nedal prečítať". `refreshPhoto` musí ostať volaná LEN z nej. Baseline nemeň.
   - Hlavičkový komentár objektu doplň: fotky v zamknutých a vylúčených priečinkoch sa preskočia; rozsah sa
     obnovuje každých `RESCOPE_EVERY` fotiek novou inštanciou `IndexScope` (v rámci inštancie sa rozhodnutie pamätá
     po priečinkoch). Nepíš „snímka na beh" (nález 8).

3. **`RefreshFaces.refreshPaths` a `refreshAll` – fronta po otočení** (R7, R1, nález 5):
   - `refreshPaths`: po získaní `owner` `val scope = IndexScope(appCtx)` a odovzdať ho `refreshAll`. Podpis
     `refreshPaths(context, paths)` ostáva (`internal`, bez parametra `IndexScope` – zmluva 3.4).
   - `refreshAll(appCtx, paths, models, active, done, scope: IndexScope)` (súkromná, parameter `IndexScope` je tu
     dovolený). Prvý riadok práce: `val work = ScopeWork.queueWork(paths, scope::allows) { File(it).exists() }`.
     Parameter `paths` sa v tele inde nepoužije (`WORK`, zdroj `paths`). Potom `done.addAll(work.settled)`.
     Keď je `work.process` prázdne, koniec – bez `ensureIdsAboveReferences`, bez `FaceV2Staging.get`, bez modelov.
     Inak ako dnes: `ensureIdsAboveReferences` (pri `false` koniec), `staging`, slučka cez `work.process`
     s `takeWhile { active() }`, `if (refreshOne(…)) done.add(path)`.
   - Zmena oproti dnešku: chýbajúca cesta sa vybaví aj vtedy, keď `ensureIdsAboveReferences` zlyhá. Nič sa tým
     nezapíše do DB, len vypadne z fronty – rovnaký výsledok ako dnes o beh neskôr.
   - P6 sa nerobí (T8): lambda `exists` je len `File(it).exists()`.
   - `FaceRefreshQueue` sa nemení. Výsledok: cesta mimo rozsahu, ktorej súbor existuje, ostane v
     `faces_refresh_pending`. Spracuje sa pri prvom `processAsync` po návrate do rozsahu (zrušenie zámku alebo
     vylúčenia), alebo po presune von (krok 2/3: `rename` prepíše položku na novú cestu).
   - Komentár nad `refreshPaths` oprav: vráti spracované a neexistujúce cesty; cesty mimo rozsahu nevráti.

4. **`RefreshFaces.repairUnembedded` a `FaceIndexer.maybeRepairUnembedded` – denná oprava** (N14, R13, O2):
   - `RefreshFaces`: `internal const val REPAIR_SAMPLE = 5000`.
   - Nový podpis `internal fun repairUnembedded(context: Context, dao: FaceDao, models: FaceModels, maxPhotos: Int,
     running: () -> Boolean): Int` (O2: nový parameter `context` je v poriadku). Vnútri
     `val scope = IndexScope(context)` a zoznam
     `ScopeWork.repairPick(dao.getPathsWithUnembeddedFaces(REPAIR_SAMPLE), scope::allows, maxPhotos)`.
     `getPathsWithUnembeddedFaces` sa inde v tele nevolá. Slučka `repairPhoto` ostáva bez zmeny. Dotaz v `FaceDao`
     sa nemení, mení sa len hodnota limitu.
   - `FaceIndexer.maybeRepairUnembedded`: poradie `isPending` → 24 h → **`val scope = IndexScope(context)`;
     `if (!scope.reliable) return`** → zápis `faces_embed_repair_at` → `RefreshFaces.repairUnembedded(context, dao,
     models, REPAIR_MAX_PHOTOS, active)`. Pri nespoľahlivom rozsahu sa čas nezapíše, oprava sa skúsi pri ďalšom
     behu úlohy tvárí (nič trvalé na pozadí nevzniká). Viditeľnosť `@VisibleForTesting internal` (T20: stráž
     musí mať test; zmluva 6.1).
   - `REPAIR_MAX_PHOTOS` ostáva 100. Krok 7 neskôr pridá pred `maybeRepairUnembedded` dobehnutie (`catchUp`) –
     tu ho nepridávaj.

5. **Texty** (zmluva, oddiel 10; znenie nemeň):
   - `app/src/main/res/values/strings_tvare_zamok.xml` (vytvor, ak neexistuje; hlavička ako ostatné
     `strings_*.xml`): `tz_scope_unreadable` = „Nastavenia priečinkov sa nedali prečítať. Prepracovanie tvárí sa
     nespustilo."
   - `values/strings.xml`, `reembed_confirm` (T18): pred záverečné „Spustiť?" vlož vety „Fotky v zamknutých a
     vylúčených priečinkoch sa nespracujú. Keď zámok alebo vylúčenie zrušíš, spusti prepracovanie znova."
     Výsledok končí: „… najlepšie pri nabíjaní. Fotky v zamknutých a vylúčených priečinkoch sa nespracujú. Keď
     zámok alebo vylúčenie zrušíš, spusti prepracovanie znova. Spustiť?" Ak `T/texty/SlovakTextsTest.kt` text
     odmietne, zastav a napíš prečo.

6. **Statický test** (`T/conventions/FaceScopeInventory.kt`, `FaceScopeStaticTest.kt`):
   - Z `KNOWN_GAPS` vymaž `RefreshFaces.run`, `RefreshFaces.refreshPaths`, `RefreshFaces.refreshAll`,
     `RefreshFaces.repairUnembedded`, `FaceIndexer.maybeRepairUnembedded`. Test ťa k tomu donúti („odstráň").
   - `WORK` a `RELIABLE` majú riadky podľa zmluvy 3.7 už od kroku 1 – over, že prejdú bez medzery:
     `RefreshFaces.run` → `ScopeWork.refreshWork` [`getProcessedPaths`]; `RefreshFaces.refreshAll` →
     `ScopeWork.queueWork` [`paths`]; `RefreshFaces.repairUnembedded` → `ScopeWork.repairPick`
     [`getPathsWithUnembeddedFaces`]; `RELIABLE`: `RefreshFaces.run`, `FaceIndexer.maybeRepairUnembedded`.
   - Zmluva 3.6 bod 17 (N10, T16) od tohto kroku: `RefreshFaces.refreshInScope` (alebo funkcia, v ktorej je
     slučka) volá `ScopeWork.rescoped(` s argumentom `RESCOPE_EVERY` a `IndexScope(` v jeho argumentoch;
     `refreshPhoto(` je v tele až za `ScopeWork.rescoped(` a v súbore sa volá len z tejto funkcie. Logiku napíš
     ako funkciu v `FaceScopeAnalyzer` (vstup: text súboru, meno funkcie, čítačka; výstup: porušenia so
     `SourceTree.where`), aby ju kroky 5 a 7 len zavolali pre svoje funkcie. Hlásenie po slovensky (súbor:riadok).
   - Ak nová súkromná funkcia z bodu 2 vstúpi do inventára (volá `refreshPhoto`), nemá vlastný záznam – súdi sa
     podľa volajúcich (zmluva 3.4). Nová nesúkromná funkcia s čítaním nesmie vzniknúť.
   - `KNOWN_GAPS_CAP` zníž o 5 (zmluva 3.6 bod 15, T30).
   - Stráž poradia v `FaceIndexer.maybeRepairUnembedded` (nad zmluvu; `RELIABLE` stráži len to, že sa
     `.reliable` číta): v tele bez komentárov je `!<id>.reliable) return` PRED prvým `KEY_REPAIR_AT` aj pred
     `repairUnembedded(`. Samotest: verzia, ktorá `reliable` číta až po zápise času alebo bez `return` →
     hlásenie; správna verzia → nič. Správanie stráži navyše povinný Robolectric test (Testy, T20).

## Čo NEMENIŤ
- `IndexScope`, `Visibility`, `VisibilityRules` (rozsah = zamknuté a vylúčené, skryté patria do rozsahu – M9).
- `matchOldFaces`, `matchAndStore`, `refreshPhoto`, `refreshOne`, `repairPhoto`, `repairDecoded` – správanie nad
  povolenou cestou je rovnaké ako dnes. `RefreshFaces.stop`, `isRunning`, `lastResult` (texty výsledku).
- `FaceRefreshQueue` (`add`, `processAsync`, `rename`, kľúč `faces_refresh_pending`). Fronta je prefs, nie Room.
- `FaceIndexer.index` a jeho výber nových fotiek; `REPAIR_INTERVAL_MS`, `REPAIR_MAX_PHOTOS`, `KEY_REPAIR_AT`.
  `maybeRepairUnembedded` mení len viditeľnosť a stráž rozsahu (bod 4).
- `IndexingService` (`runReembed`, `fail`), `SettingsActivity.setupReembed`, `T/ui/FunctionMap.kt` (riadok S7
  ostáva platný – mení sa len text dialógu).
- `FaceDao` (dotazy ani podpisy), Room entity, verzie, `app/schemas`. `app/detekt-baseline.xml`.
- `FaceMetaBackfill`, `FaceReembedV2`, `FaceRelinker`, `RelinkData`, `FamilySync`, `FamilyFaces` (iné kroky).
- Nijaká nová úloha, spúšťač ani hák na zrušenie zámku. Počet preskočených sa nikde neukazuje ani nezapisuje.

## Testy
Každý test musí zlyhať, keď sa pokazí rozhodnutie v zátvorke. Pri každom to napíš do KDoc. `allows` v čistých
testoch skladaj z `helpers/VisibilityRules` (zamknutý `/s/A`, fotka v podpriečinku `/s/A/B/x.jpg`, vylúčený
`/s/X`, zahrnutý `/s/X/Y`), nie z ručnej lambdy – overí sa tým aj podpriečinok zámku a zahrnutý podpriečinok.

`T/faces/ScopeWorkTest.kt`:
- `refreshWork`: vstup so striedaním v rozsahu a mimo (`/s/A/B/x.jpg`, `/s/X/Y/y.jpg`, `/s/X/z.jpg`, `/s/C/c.jpg`)
  → `paths == [/s/X/Y/y.jpg, /s/C/c.jpg]`, `total == 4`; počítadlo volaní `allows` = 4 (Z1, R6, O8 menovateľ).
- `queueWork` (R7, R1): štyri cesty – zamknutá existujúca, zamknutá chýbajúca, povolená existujúca, povolená
  chýbajúca → `process == [povolená existujúca]`, `settled == {zamknutá chýbajúca, povolená chýbajúca}`;
  zamknutá existujúca nie je v žiadnom. Počítadlá: `allows` aj `exists` presne raz na cestu. Test zlyhá, keď
  funkcia zamknutú existujúcu vybaví (stratil by sa R7) alebo spracuje (Z1).
- `repairPick` (N14): vzorka 5 000 ciest, prvých 4 900 v zámku, posledných 100 povolených, `max = 100` → vráti
  všetkých 100 povolených v poradí vzorky. Druhý prípad: 300 povolených na začiatku vzorky, `max = 100` →
  prvých 100 a počítadlo `allows` == 100 (po naplnení sa nevolá). `max = 0` → prázdne.
- `shownDone(done, total, inScope)` (T13, bez úniku počtu): `shownDone(0, 100, 70) == 0` (na začiatku sa počet
  preskočených neukáže); `shownDone(70, 100, 70) == 100`; `shownDone(35, 100, 70) == 50`;
  `shownDone(80, 100, 70) == 100` (nikdy nad menovateľom); `shownDone(0, 100, 0) == 100`; pre `done` 0..70 je
  rad neklesajúci. T13: „zamknutie K nehotových nezmení číslo o K" – `total = 100`, `inScope = 100`, `done = 40`
  → 40; potom sa zamkne K = 20 nehotových (`inScope = 80`, `done = 40`) → 50, nie 60 (= 40 + K, doslovné O8).
- `rescoped` (T16): 7 položiek, `every = 3`, `newScope` vráti najprv „všetko", od druhého volania „bez `/s/A`";
  položka `/s/A/b.jpg` na indexe 1 sa vydá (prvá dávka), `/s/A/c.jpg` na indexe 4 sa už nevydá (cesta zamknutá
  uprostred behu sa po hranici dávky nečíta). Počítadlo `newScope` = 3 pri úplnom prečítaní, 1 po prečítaní
  prvých 3 položiek (lenivosť). `newScope` vráti `null` pri druhej dávke → `onUnreadable` práve raz, vydané len
  položky prvej dávky. `every = 0` → výnimka.
- T16 „test pre každý beh" pre `RefreshFaces.run` = čistý test `rescoped` (správanie) + kontrola 3.6 bod 17
  (napojenie v `refreshInScope`). Robolectric beh `run` so skutočným spracovaním potrebuje modely tvárí; či
  v Robolectric idú, je neoverené. Skús vzor z kroku 5 (200 ciest bez súboru v `indexed_photos`, za nimi
  `late/x.jpg`, zámok pri prvom `onProgress` s `done > 0`, tvár na `late/x.jpg` sa nezmení). Keď modely nejdú,
  napíš presný dôvod ako nesplnený bod.

`T/conventions/FaceScopeStaticTest.kt` a `FaceScopeAnalyzerTest.kt`:
- päť medzier vymazaných, strom bez hlásenia (Z1, N4);
- kontrola 3.6 bod 17 z bodu 6 nad stromom; v `FaceScopeAnalyzerTest` samotest tej istej funkcie nad umelým
  zdrojom: verzia bez `ScopeWork.rescoped(` (jedna inštancia na celý beh), verzia s `IndexScope(` mimo argumentov
  `rescoped`, verzia s `refreshPhoto(` pred `rescoped(` alebo volaným aj z inej funkcie → hlásenie; správna
  verzia → nič;
- `KNOWN_GAPS_CAP` znížený o 5.

`T/texty/SlovakTextsTest.kt`:
- do `NAMED` pridaj `tz_scope_unreadable` s presným textom; pre `reembed_confirm` over, že obsahuje obe nové vety
  z T18 (aj slovo „vylúčenie") a končí „Spustiť?" (R6, N13, T18). Ak `all()` kľúče z `values/strings.xml`
  nenačíta, over ho v teste priamo z toho súboru.

`T/ui/FaceQueueScopeTest.kt` (Robolectric, beží len s `-Pui`; vzor zámku `AlbumExcludedSmokeTest`:
`app.config.addFolderProtection(cesta, "hash", PROTECTION_PIN)`, súbory v `TemporaryFolder`):
- R7: priečinok `A` zamknutý, `A/x.jpg` existuje (pár bajtov), `A/gone.jpg` a `B/gone.jpg` neexistujú. Tri cesty
  vlož do prefs `galeria_faces` / `faces_refresh_pending`, zavolaj `FaceRefreshQueue.processAsync(app)` a
  `SmokeEnv.settle()`. Vo fronte ostane len `A/x.jpg`. Priamo aj `RefreshFaces.refreshPaths(app, tri cesty)` →
  `{A/gone.jpg, B/gone.jpg}`. Dnes test padne: `A/x.jpg` by sa pokúsil prepracovať.
- R7 + nález 5 (časť fronty): `A/x.jpg` vo fronte, `FaceRefreshQueue.rename(app, A/x.jpg, C/x.jpg)` so súborom
  `C/x.jpg` v nezamknutom `C` → po `processAsync` a `settle` vo fronte nie je `A/x.jpg`. `C/x.jpg` sa nevybaví ako
  „chýba" (súbor existuje): ostane vo fronte, alebo z nej vypadne len po úspešnom spracovaní (falošný JPEG sa
  nedekóduje, takže ostane). Ak Robolectric pri `ensureIdsAboveReferences` alebo modeloch spadne, napíš to do
  `not_verified` a túto časť nechaj len ako čistý test `queueWork`.
- POVINNE (R3 bod 1, oddiel 5 „nespoľahlivý rozsah → žiadny zápis hotovo"): `RefreshFaces.run(unreadableScope(
  app), …)` (pomocník z kroku 1, `T/ui/ScopeTestContexts.kt`; hádže len pre súbor nastavení `Visibility`) →
  `onError` s textom `tz_scope_unreadable` práve raz, `onDone` sa nezavolá, `RefreshFaces.isRunning == false`
  po skončení, `faces` aj `indexed_photos` bez zmeny (vložená tvár ostane s tým istým rámčekom). Čakanie cez
  `CountDownLatch` na `onError`. Ak `run` v Robolectric spadne skôr (napr. `FaceEmbedVersion.isPending`), oprav
  obal, nie test; ak to nejde ani po úprave obalu, napíš presný dôvod do výsledku ako nesplnený bod (nie len do
  `not_verified`) – vedúci rozhodne.
- POVINNE (T20) – denná oprava pri nespoľahlivom rozsahu: `faces_embed_repair_at` nezapísané (0),
  `FaceEmbedVersion` nie je `isPending`; `FaceIndexer.maybeRepairUnembedded(unreadableScope(app), dao,
  FaceModels(app, slot), { true })` (modely sa načítavajú lenivo, pred `return` sa nepoužijú; `HeavySlot` zostav
  ako v existujúcich testoch) → `faces_embed_repair_at` ostane 0 a tvár bez odtlačku v DB sa nezmení. S bežným
  kontextom appky a prázdnou DB → `faces_embed_repair_at > 0` (test meria rozdiel). Dnešný kód zapíše čas aj pri
  nespoľahlivom rozsahu → test zlyhá. Ak sa `FaceModels` alebo `HeavySlot` v Robolectric nedá zostaviť, napíš
  presný dôvod ako nesplnený bod.
- `repairPick` s `allows = { false }` → prázdny zoznam (čistý test v `ScopeWorkTest`).

Testy z rozhodnutí, oddiel 5, ktoré tento krok pokrýva: časť „otočenie fotky v zámku po PIN-e" (fronta drží
cestu, po premenovaní ide za fotkou). Rámčeky a kľúč stráži krok 2. Ostatné scenáre patria krokom 2, 3, 5–7.

## Overenie
Gradle len cez `<scratchpad>/tools/gw.sh`
na pozadí a blokujúce čakanie podľa SPOLOCNE.md. `<kópia>` = `…/wt69/tvare`. Pred prácou `git -C <kópia> fetch
origin`; ak sa `origin/rel-0.69` pohol, neprebázuj, napíš to.
1. Počas práce: `gw.sh <kópia> :app:compileFossDebugKotlin :app:testFossDebugUnitTest
   --tests 'org.fossify.gallery.faces.*' --tests 'org.fossify.gallery.conventions.*'
   --tests 'org.fossify.gallery.texty.*'`.
2. Na konci: `gw.sh <kópia> :app:testFossDebugUnitTest :app:detekt`.
3. Dymové v oboch režimoch (krok 4 je v zozname dodatku): `gw.sh <kópia> :app:testFossDebugUnitTest -Pui
   --tests 'org.fossify.gallery.ui.*'` a `gw.sh <kópia> :app:testFossReleaseUnitTest -Pui
   -Pandroid.onlyEnableUnitTestForTheTestedBuildType=false --tests 'org.fossify.gallery.ui.*'`.
4. `git -C <kópia> status --short app/schemas` – prázdny.
5. Commity po celkoch (napr. „ScopeWork pre prepracovanie a frontu", „Prepracovať tváre: rozsah a N10",
   „fronta a denná oprava v rozsahu", „texty a statický test"), push `origin tvare-zamok`.

## Čo vrátiť
Podľa dodatku (`zadaniaTvare/SPOLOCNE.md`, posledný oddiel) a navyše:
- `known_gaps` po kroku: má ostať len to, čo zmluva 3.7 dáva krokom 5, 6 a 7 (a čo kroky 1–3 zapísali navyše
  s krokom > 4);
- `contract_deviations`: každá odchýlka (`shownDone`, `rescoped`, `RESCOPE_EVERY` a viditeľnosť
  `maybeRepairUnembedded` už v zmluve sú);
- kde sa `tz_scope_unreadable` naozaj ukáže (podľa kódu; telefón neoverený);
- `not_verified`: správanie na telefóne (oznámenie počas „Prepracovať" pri zamknutom priečinku, text chyby);
  cena `ORDER BY RANDOM() LIMIT 5000` na veľkej knižnici; či zámok zadaný počas dlhého behu skutočne zastaví
  spracovanie do ďalších 200 fotiek; Robolectric časti, ktoré nešli;
- riziká: súbeh `processAsync` a `rename` (P6, dnešný stav); `refreshPaths` drží `owner` aj pri fronte len so
  zamknutými cestami – krátko, ručné „Prepracovať" spustené presne vtedy sa potichu nespustí (dnes rovnako);
- `changelog` (dve vety):
  1. Prepracovanie tvárí a denná oprava tvárí nespracujú fotky v zamknutých a vylúčených priečinkoch; keď zámok
     alebo vylúčenie zrušíš, spusti prepracovanie znova.
  2. Otočená fotka v zamknutom priečinku sa prepracuje až po zrušení zámku alebo po presunutí z neho.
