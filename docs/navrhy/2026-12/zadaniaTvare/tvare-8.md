# Línia „Tváre a zamknuté priečinky" – krok 8 z 8: počítadlo „Tváre"
Kľúč línie: `tvare` · vetva: `tvare-zamok` · pracovná kópia:
<scratchpad>/wt69/tvare (vytvoril ju krok 1).

## Cieľ
Stav spracovania ukazuje pri „Tvárach" čitateľ `getProcessedCount` – rátajú sa v ňom aj spracované fotky
v zamknutých a vylúčených priečinkoch, menovateľ má len povolené. Percento je preto nadsadené a z rozdielu sa dá
vyčítať počet fotiek v zámku (T4). Po tomto kroku sa do čitateľa rátajú len spracované cesty, ktoré sú medzi
povolenými fotkami (R10), takže číslo nič o zámku neprezradí.

## Podklady na prečítanie
Cesty sú v <scratchpad>/.
1. `zadania69/SPOLOCNE.md` a `zadaniaTvare/SPOLOCNE.md` (dodatok línie; pri rozdiele platí dodatok).
2. `diag/tvare-zamok/rozhodnutia-veduceho.md`: oddiel 0 (Z1, Z2), R10 (tam ešte „krok 6"; poradie krokov podľa
   oddielu 4 a zmluvy je krok 8), oddiel 11 (T13 – počet mimo rozsahu sa nikde neukazuje; T17; „Zistené mimo
   línie", bod 2).
3. `zadaniaTvare/zmluva.md`: oddiel 0, oddiel 2 (úvod a „Krok 8"), oddiel 11 („číslo, z ktorého sa dá vyčítať
   počet tvárí alebo fotiek v zámku").
4. `diag/tvare-zamok/navrh.md`, odsek „Mimo piatich úloh, ale súvisí (T4)"; `diag/tvare-zamok/mapa-viditelnost.md`,
   riadky tabuľky „Stav spracovania – tváre X z N" a odrážka „T4 – počty".
Skratky: `K/` = `app/src/main/kotlin/org/fossify/gallery/`, `T/` = `app/src/test/kotlin/org/fossify/gallery/`.

## Východiskový stav
Overené na `rel-0.69` @ `6cde62900`; `helpers/IndexStatus.kt` je zhodný na `fc9e04859` aj na `origin/ui069-e1a`.
Krok 8 smie ísť kedykoľvek po kroku 1 (nezávisí od krokov 2–7).

**`K/helpers/IndexStatus.kt` (object `IndexStatus`):**
- `photoCount(context) = allowedPhotos(context).size` – menovateľ všetkých položiek.
- `allowedPhotos(context): Set<String>` – cesty z `MediaStore.Images` (stĺpec `DATA`), ktoré pustí
  `IndexScope(context).allows`. Výsledok je v `@Volatile allowedSnapshot` najviac `ALLOWED_TTL_MS = 60_000`
  (`SystemClock.elapsedRealtime`). Pri výnimke vráti čiastočnú množinu a NIČ neuloží (každé volanie novú množinu).
  Pri nespoľahlivom rozsahu (`allows` = `false`) je množina prázdna.
- `all(context, totalPhotos): List<Item>` – `maybeCleanup`, lokálna `clamp(done)` (len pri `totalPhotos > 0`)
  a šesť položiek. Položka `"faces"`:
  `clamp(safe { FacesDatabase.getInstance(context).FaceDao().getProcessedCount() })` – `SELECT COUNT(*) FROM
  indexed_photos`, aj zamknuté a vylúčené. Ostatné položky (`ocr`, `geo`, `qr`, `phash`, `clip`) tento krok nemení.
- `safe { }` vráti pri výnimke 0.

**Volajúci `IndexStatus.all` (podpis sa nemení, volajúci tiež nie):**
- `activities/SettingsActivity.refreshIndexOverview` – každých ~1,5 s, `total` z `photoCount` v cache 30 s;
- Domov: na `rel-0.69` `activities/MainActivity` (~r. 892), na E1a `activities/main/MoreTab.refreshStatus`;
- `dialogs/IndexDetailDialog.show` – ukáže aj čísla: `index_detail_line` „%1$s — %2$d %% (%3$d / %4$d)".
  Tu je únik najviditeľnejší: „Tváre — 100 % (1000 / 1000)", hoci 100 povolených fotiek čaká.

**`K/faces/FaceDao.kt`:** `getProcessedPaths()` = `SELECT path FROM indexed_photos` (stĺpec `path` je kľúč, bez
duplikátov), `getProcessedCount()`. `FaceIndexer` a `FaceRelinker` zapisujú do `indexed_photos` absolútnu cestu
ako v `MediaStore` `DATA`.

**Z kroku 1:** `internal object ScopeWork` v `K/faces/ScopeWork.kt` (bez Androidu). Statický test
`T/conventions/FaceScope*` súbor `helpers/IndexStatus.kt` neskenuje (`SCANNED` je `K/faces/*` a súbory
`family/` podľa zmluvy 3.2). Strop `KNOWN_GAPS_CAP` sa v tomto kroku nemení.

**`activities/SettingsActivity.updateFaceIndexingSummary`** (overené čítaním): „N tvárí na M fotkách" cez
`FaceDao.getFaceCount()` (`SELECT COUNT(*) FROM faces`) a `getPhotosWithFacesCount()` (`indexed_photos` s
`face_count > 0`). Obe rátajú aj zamknuté a vylúčené. Rovnaké počty má `FaceIndexer` (okolo riadku 208–210).

## Body práce
1. **`ScopeWork.processedInScope`** (zmluva, krok 8; `K/faces/ScopeWork.kt`):
   `fun processedInScope(processed: Collection<String>, allowed: Set<String>): Int` – počet RÔZNYCH ciest
   z `processed`, ktoré sú v `allowed`. Výsledok je vždy `<= allowed.size`. Prázdne `allowed` → 0. Bez `allows`,
   bez stat – rozsah je už v `allowed` (vznikol cez `IndexScope` v `allowedPhotos`).

2. **`IndexStatus` – čitateľ položky „faces"** (`K/helpers/IndexStatus.kt`):
   - Nová súkromná funkcia `facesDone(context: Context): Int`:
     1. `val allowed = allowedPhotos(context)` – tá istá cache 60 s ako menovateľ (`photoCount`).
     2. `allowed.isEmpty()` → 0, bez dotazu do DB (nespoľahlivý rozsah, chýbajúce povolenie).
     3. `val count = dao.getProcessedCount()` (lacný `COUNT(*)`).
     4. Cache `@Volatile private var facesDoneCache: FacesDoneCache?`, kde
        `private class FacesDoneCache(val allowed: Set<String>, val count: Int, val at: Long, val done: Int)`.
        Použi uložené `done`, keď `cache.allowed === allowed` (tá istá snímka) a zároveň
        (`cache.count == count` alebo `now - cache.at < FACES_DONE_TTL_MS`). Inak spočítaj
        `ScopeWork.processedInScope(dao.getProcessedPaths(), allowed)` a ulož. `now` =
        `SystemClock.elapsedRealtime()` ako pri `allowedSnapshot`.
     5. `private const val FACES_DONE_TTL_MS = 5_000L` – počas indexovania sa `count` mení každú fotku a obrazovky
        sa pýtajú každé ~1,5–2 s; celý zoznam ciest sa tak číta najviac raz za 5 s. Čitateľ smie zaostať o 5 s.
   - Položka `"faces"` v `all`: `clamp(safe { facesDone(context) })`. `clamp` ostáva (`total` volajúceho môže byť
     zo staršej snímky ako `allowed`). Nič iné sa v `all` nemení; `getProcessedCount(` v tele `all` už nebude.
   - Prečo bez úniku: čitateľ aj menovateľ pochádzajú z tej istej množiny povolených ciest. Zamknutá alebo
     vylúčená fotka nie je v žiadnom z nich, takže z čísel „X / N" ani z percenta sa jej počet vyčítať nedá.
     Po zrušení zámku sa vráti do oboch (najneskôr po 60 s, keď sa obnoví `allowedSnapshot`).
   - Komentár nad položkou: čitateľ = spracované cesty medzi povolenými fotkami (zamknuté a vylúčené sa nerátajú,
     R10); cache 5 s.
   - Pre testy: `@VisibleForTesting internal fun resetCaches()` – nastaví `allowedSnapshot` aj `facesDoneCache`
     na `null`. Iný kód ju nevolá. Mená `resetCaches`, `facesDoneCache`, `FACES_DONE_TTL_MS` sú prijaté (T17,
     zmluva 2 „Krok 8").

3. **Preveriť `updateFaceIndexingSummary`** (rozhodnutia, oddiel 11, „Zistené mimo línie", bod 2; R10). Nemeň.
   Zisti a napíš do výsledku (`found_outside`): kde presne sa veta „N tvárí na M fotkách" ukáže (Nastavenia,
   prípadne oznámenie `FaceIndexer`), či je obrazovka za PIN-om, a o koľko by číslo kleslo na skúšobnej
   knižnici so zámkom (ak ju máš). Ak sa z čísla pred a po zamknutí dá vyčítať počet tvárí v zámku, napíš to
   jednou vetou a navrhni riešenie (napr. to isté pravidlo ako bod 2). Rozhodne vedúci.

## Čo NEMENIŤ
- Podpis `IndexStatus.all`, `Item`, `overallPercent`, `photoCount`, `allowedPhotos` (ani `ALLOWED_TTL_MS`),
  `maybeCleanup`, `cleanupIndexes`, `reallyMissingTester`.
- Položky `ocr`, `geo`, `qr`, `phash`, `clip` – ich čitateľ sa opiera o výber pri indexovaní; ak nájdeš rovnaký
  únik, len ho zapíš do `found_outside`.
- `SettingsActivity` (`refreshIndexOverview`, `updateFaceIndexingSummary` – len preveriť, bod 3), `MainActivity` /
  `MoreTab`,
  `IndexDetailDialog`, texty `index_detail_line` a `indexing_faces`.
- `FaceDao` (dotazy ani podpisy), Room entity, verzie, `app/schemas`, `app/detekt-baseline.xml`.
- `IndexScope`, `Visibility`, `VisibilityRules`. Nijaká nová úloha ani spúšťač. Nič sa nemaže.

## Testy
Každý test musí zlyhať, keď sa pokazí rozhodnutie v zátvorke. Pri každom to napíš do KDoc.

`T/faces/ScopeWorkTest.kt`:
- `processedInScope` (R10): `processed = [/s/a.jpg, /s/b.jpg, /s/L/1.jpg, /s/L/2.jpg]`,
  `allowed = {/s/a.jpg, /s/b.jpg, /s/c.jpg}` → 2 (dnešný čitateľ by dal 4).
- duplikát: `processed = [/s/a.jpg, /s/a.jpg]`, `allowed = {/s/a.jpg}` → 1 (nikdy nad `allowed.size`).
- prázdne `allowed` → 0.

`T/conventions/FaceScopeStaticTest.kt` (alebo vlastný test v `T/conventions/`, ak sa tam nehodí):
- v `K/helpers/IndexStatus.kt` telo funkcie `all` (cez `KotlinSource.functions` a `blankComments`) neobsahuje
  `getProcessedCount(`; súbor obsahuje `ScopeWork.processedInScope(` aj `allowedPhotos(` (R10). Hlásenie po
  slovensky (súbor:riadok). Samotest nad umelým zdrojom s dnešnou podobou položky → hlásenie.

`T/ui/IndexStatusFacesTest.kt` (Robolectric, len s `-Pui`; vzor `AlbumExcludedSmokeTest`):
- Príprava: `IndexStatus.resetCaches()`; prefs `galeria_faces` `index_cleanup_at = System.currentTimeMillis()`
  (inak `maybeCleanup` spustí upratovanie na pozadí). `AlbumExcludedSmokeTest.FakeMediaStore.paths =
  [<tmp>/open/a.jpg, <tmp>/lock/b.jpg]` a `Robolectric.setupContentProvider(AlbumExcludedSmokeTest.FakeMediaStore
  ::class.java, MediaStore.AUTHORITY)`. Zamkni `<tmp>/lock` (`app.config.addFolderProtection(…, "hash",
  PROTECTION_PIN)`). Do `indexed_photos` vlož len `<tmp>/lock/b.jpg` (`FaceDao.insertIndexedPhoto`).
- R10 + zmluva 11: `val total = IndexStatus.photoCount(app)` == 1; položka `"faces"` z `IndexStatus.all(app,
  total)` má `done == 0` a `total == 1`. Dnešný kód dá `done == 1` (spracovaná zamknutá fotka sa zaráta) → test
  zlyhá.
- Po `removeFolderProtection` a `resetCaches()`: `photoCount == 2`, `"faces"` `done == 1` (po zrušení zámku sa
  fotka vráti do čitateľa aj menovateľa).
- Ak Room v Robolectric nejde (`FacesDatabase.getInstance`), napíš to do `not_verified` a nechaj čistý test
  a statický test.

## Overenie
Gradle len cez `<scratchpad>/tools/gw.sh`
na pozadí a blokujúce čakanie podľa SPOLOCNE.md. `<kópia>` = `…/wt69/tvare`. Pred prácou `git -C <kópia> fetch
origin`; ak sa `origin/rel-0.69` pohol, neprebázuj, napíš to.
1. Počas práce: `gw.sh <kópia> :app:compileFossDebugKotlin :app:testFossDebugUnitTest
   --tests 'org.fossify.gallery.faces.*' --tests 'org.fossify.gallery.conventions.*'`.
2. Cielený Robolectric: `gw.sh <kópia> :app:testFossDebugUnitTest -Pui
   --tests 'org.fossify.gallery.ui.IndexStatusFacesTest'`.
3. Na konci kroku: `gw.sh <kópia> :app:testFossDebugUnitTest :app:detekt`.
4. Ak je krok 8 POSLEDNÝ spracovaný krok línie (ostatné už sú na vetve), navyše celá brána zo SPOLOCNE.md:
   `:app:lintFossDebug` a dymové v oboch režimoch – `gw.sh <kópia> :app:testFossDebugUnitTest -Pui
   --tests 'org.fossify.gallery.ui.*'` a `gw.sh <kópia> :app:testFossReleaseUnitTest -Pui
   -Pandroid.onlyEnableUnitTestForTheTestedBuildType=false --tests 'org.fossify.gallery.ui.*'`; do výsledku
   počty testov z oboch dymových behov.
5. `git -C <kópia> status --short app/schemas` – prázdny.
6. Commity (napr. „ScopeWork.processedInScope", „počítadlo Tváre len z povolených ciest"), push
   `origin tvare-zamok`.

## Čo vrátiť
Podľa dodatku (`zadaniaTvare/SPOLOCNE.md`, posledný oddiel) a navyše:
- `known_gaps` po kroku (krok 8 nič nevymazáva, len over, že sa nič nepridalo);
- `contract_deviations`: každá odchýlka od zmluvy (mená z T17 v zmluve sú);
- `found_outside` (len zapísať): výsledok bodu 3 (`updateFaceIndexingSummary` a `FaceIndexer`, kde sa ukáže, či
  prezradí počet v zámku, návrh); čo si zistil o čitateľoch `ocr`, `geo`, `qr`, `phash`, `clip`;
- `not_verified`: správanie na telefóne (percento „Tváre" pri zamknutom priečinku s fotkami ľudí; po zrušení
  zámku do 60 s); cena `getProcessedPaths` raz za 5 s počas indexovania na veľkej knižnici; Robolectric časti,
  ktoré nešli;
- riziká: percento „Tváre" môže po kroku klesnúť pod 100 % tam, kde ho dnes dopĺňali riadky `indexed_photos`
  ciest mimo `MediaStore` (skryté `.nomedia`, zmazané fotky pred denným upratovaním). Je to pravdivejšie číslo,
  ale používateľ uvidí zmenu – opíš, ako sa správa na tvojej skúšobnej knižnici, ak ju máš;
- `changelog` (jedna veta): Percento spracovania tvárí už nezapočítava fotky v zamknutých a vylúčených
  priečinkoch.
