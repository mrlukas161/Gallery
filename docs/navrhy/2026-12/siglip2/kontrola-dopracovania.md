# Kontrola dopracovania zadaní SigLIP 2 (8. 12. 2026)

Tretia kontrola zadaní línie H2 – po zapracovaní nálezov prvých dvoch kontrol. Verdikt: **opraviť**.
Rozhodnutia vedúceho k týmto nálezom sú v `rozhodnutia-veduceho.md`, kapitola 11 (R57–R60).

## Zhrnutie kontrolóra

Nie, ešte to nie je hotové. Verdikt je „opraviť“: ostali dva nálezy P2 a šesť P3.

Čo je opravené dobre:
- Všetky platné P1 a P2 z oboch kontrol sú v textoch naozaj opravené, nie len spomenuté (R33–R51).
- Pri `SiglipEncoder` (dva argumenty) a `SelfCheck.record` vždy po `SelfCheck.run` sedia zadania aj ich testy.
- Kódy 14/15/16 sedia. Overil som ich v `android.jar`.
- `detail`, B.4 v H2-5, `SearchIndexAccessTest`, schéma (R34), presun Room testu do `T/ui/` (R44), `offerRedownload` (R47) a vetvy po samokontrole sedia tiež.
- `manualClip` v R40 sedí s kódom v strome `6cde62900`.
- Tri návrhy opráv redaktor nepoužil a právom: K2-5 (podľa R38), K1-17 a (podľa R51 a) a K2-8 (podľa R34).

Čo treba ešte upraviť:
1. **P2, h2-5:** Oprava podľa R42 posunula vytvorenie a zahriatie modelu pred výpočet zoznamu fotiek.
   - Automatická úloha v NEW tak načíta model obrazu pri každom behu, aj keď nie je čo spracovať, a čaká na ťažké úlohy.
   - Dnešný ClipIndexer model pri prázdnom zozname nenačíta vôbec.
2. **P2, viac súborov:** Rozhodnutia R52–R56 (kap. 10) vznikli až po zapracovaní a v zadaniach nie sú.
   - Pri `clipCutoffSec` chýba poistka R52 pre nulový alebo budúci čas súboru. Pri nule by sa mimo nabíjania prepočítala celá knižnica, proti R49.
   - V G.2 chýba R52 aj mechanizmus skúšobnej kópie podľa R56.
   - V h2-4 chýba pravidlo R53: `Log.w` bez ciest.
   - Odkazy „R1–R51“ a zoznam otvorených otázok v navrh-v2 sú zastarané.

Menšie veci (P3):
- SPOLOCNE pripisuje assety samokontroly kroku H2-1, pridáva ich však H2-2.
- Pri návrate (`cancelNow`) môže reťaz služby spustiť nový beh indexera. Následok je malý: ostane malá `search.db`. Pravidlo `busy` je pre dva indexery napísané rozdielne.
- Nadtyp `LoadFailure` je v zmluve A.4 iný ako v h2-2.
- V h2-6 ostala zastaraná veta o súkromnej funkcii `clipIndexed`.
- V Overení h2-6 chýba príkaz s `-Pui` pre test presunutý do `T/ui/`.
- Dva riadky mimo tabuliek majú viac ako 125 znakov. Značky TODO v textoch nie sú.

Kód v `wt69/rel` som len čítal, nič som v ňom nemenil.

## Nálezy

### 1. P2 – zadaniaH2/h2-5.md

- **Kde:** bod 2 SearchIndexer.index, kroky 6–9 (poradie: sessia a zahriatie v kroku 6, zoznam fotiek až v krokoch 8–9a)
- **Problém:** Toto vzniklo pri oprave R42. Krok 6 vytvorí enkodér a pri S hneď spustí `encoder.image(syntheticImage())`. Tým sa načíta model obrazu a zaberie miesto v HeavyGate (`slot.require`). Zoznam fotiek `todo` sa pritom zistí až v krokoch 8–9. Automatický `TASK_CLIP` v NEW (a v TRANSITION bez starého modelu obrazu) beží pri každom automatickom spracovaní, aj keď nie je čo robiť. Pri každom takom behu sa model zbytočne načíta a spustí. Navyše beh čaká na ťažké úlohy (tváre). Dnešný ClipIndexer model pri prázdnom zozname vôbec nenačíta. Na telefóne to nikto nezmeria.
- **Dôkaz:** Kód: `ClipIndexer.index`, komentár „Vizuálny model sa načíta až pri prvej fotke na spracovanie … keď nie je čo spracovať, nenačíta sa“; `loadEncoder` sa volá až v slučke. `ProcessingPolicy.decide`: `batchSize in 0..SMALL_BATCH_MAX -> RUN` a `profile == FULL && !newOnlyFirst -> RUN`, takže úloha s prázdnou dávkou sa spustí. R42 žiada len „Sessiu vytvor a zahrej PRED slučkou cez fotky“, nie pred výpočtom zoznamu. h2-5 bod 2: krok 6 (sessia) stojí pred krokmi 8–9 (`processed`, `candidates`, `todo`).
- **Návrh opravy:** Kroky 8–9a presunúť pred krok 6. Krok 6 doplniť: „Ak `s.inputs.selfCheckOk && todo.isEmpty()`, enkodér sa nevytvorí a pokračuje sa krokom 12. Samokontrola (!S) beží aj pri prázdnom `todo`, lebo bez nej S nevznikne.“ Pravidlo vytiahnuť do čistej funkcie, napr. `internal fun needsEncoder(selfCheckOk: Boolean, todo: Int) = !selfCheckOk || todo > 0`. Do `SearchIndexerRulesTest` pridať tabuľkový test a statický test, že `todo` sa v `index` vypočíta pred prvým `SiglipEncoder(`.

### 2. P2 – zadaniaH2/SPOLOCNE.md, h2-5.md, h2-4.md, navrh-v2.md

- **Kde:** SPOLOCNE „Záväzné podklady“ bod 1 (R1–R51); h2-5 bod 2.9a a `clipCutoffSec` a test R49; h2-4 bod 6.2 `current` krok 3 (Log.w); navrh-v2 hlavička (R1–R51), G.2 (odrážky R15 a R49) a koniec oddielu „Zmeny po kontrole zadaní“
- **Problém:** Rozhodnutia R52–R56 (kap. 10, 8. 12. 09:29) nie sú v žiadnom zadaní. Sú záväzné a odpovedajú na otázky pisateľa. (a) R52: ak sa čas súboru `visual.onnx` nedá prečítať, je nulový alebo v budúcnosti, platí „teraz“. `clipCutoffSec` však berie vždy `sinceMs / 1000`. Pri `lastModified() == 0` (chyba čítania) je hranica 0. Mimo nabíjania sa tak prepočíta celá knižnica, čo je presne to, čomu R49 bráni. (b) R52 žiada zapísať do G.2, že H2-8 povie pravdivo: ručný beh mimo nabíjania spracuje len novšie fotky. V G.2 to nie je. (c) R56 určuje mechanizmus skúšobnej kópie: funkcia vracia v ostrej appke vždy false, v `BuildConfig.DEBUG` hodnotu skrytého prepínača, a stráži ju statický test. G.2 má stále „napr. … neoverené, rozhodne vedúci“. (d) R53: `Log.w` bez ciest a mien súborov. h2-4 hovorí len „s krátkym kódom“. (e) Odkazy R1–R51 a „Otvorené pre vedúceho“ v navrh-v2 sú zastarané (R52–R55 ich uzavreli).
- **Dôkaz:** rozhodnutia-veduceho.md kap. 10, R52–R56. h2-5 r. 222–224: `clipCutoffSec(mode, state, charging, sinceMs)` = `sinceMs / 1000` bez poistky. Test R49 (r. 517–519) nemá prípad 0 ani budúci čas. `grep R52|R56|budúc` v zadaniaH2 nič nenájde. G.2 r. 1420–1423 (R15 „napr. BuildConfig.DEBUG a príznak; neoverené“). SPOLOCNE r. 31 a navrh-v2 r. 4: „R1–R51“. navrh-v2 r. 1503–1505: otázky R49, R47, CancelResult a shape sú stále „otvorené“.
- **Návrh opravy:** SPOLOCNE bod 1 a navrh-v2 r. 4: „R1–R56 (vrátane kap. 10)“. h2-5: `clipCutoffSec(mode, state, charging, sinceMs, nowMs)`, kde `since = if (sinceMs <= 0 || sinceMs > nowMs) nowMs else sinceMs` (R52). Do testu R49 pridať riadky `sinceMs = 0` → `nowMs/1000` a `sinceMs > nowMs` → `nowMs/1000`. h2-4 bod 6.2 krok 3: „`Log.w` len s kódom, bez ciest a mien súborov (R53)“. G.2 R15: nahradiť textom R56 (funkcia zapnutia, `BuildConfig.DEBUG`, skrytý prepínač predvolene vypnutý, statický test). G.2 pridať R52: „pri ručnom behu mimo nabíjania v TRANSITION povedať, že staršie fotky sa spracujú pri nabíjaní“. V navrh-v2 „Otvorené pre vedúceho“ uviesť, že ich uzavreli R52–R55.

### 3. P3 – zadaniaH2/SPOLOCNE.md

- **Kde:** oddiel „Zmeny, ktoré prepínač nevypína“, prvý riadok tabuľky (krok H2-1, assety samokontroly)
- **Problém:** Tabuľka pripisuje `A/clip2/selfcheck.bin` a dva JPEG kroku H2-1 s testom „statický test assetov z H2-1“. Assety však pridáva H2-2 a stráži ich `SelfCheckTest.assetsMatchSums` z H2-2. Programátor H2-1 by mohol assety pridať o krok skôr. Programátor H2-2 by zas hľadal neexistujúci test z H2-1.
- **Dôkaz:** h2-2 bod 1 „Skopíruj bez zmeny: H/golden/selfcheck.bin → A/clip2/…“ a test `assetsMatchSums`. navrh-v2 A.1 r. 116 (stĺpec krok = H2-2) a F.2 r. 1090, 1108. h2-1 assety nepridáva, spomína ich len v `git check-ignore`.
- **Návrh opravy:** V riadku tabuľky zmeniť „H2-1“ na „H2-2“ a test na „`SelfCheckTest.assetsMatchSums` (SHA proti `tools/siglip2/SHA256SUMS.txt`)“.

### 4. P3 – zadaniaH2/h2-6.md

- **Kde:** bod 11 `cancelNow` (kroky 1–4); h2-5 bod 2 krok 2 (`busy = false` vo `finally` pred callbackom) proti h2-6 bod 2 (`busy = false` až po `onDone`/`onError`)
- **Problém:** R41 žiada, aby po návrate do `search.db` nikto nezapisoval. `cancelNow` však zastaví len bežiaci beh. Po `stop()` zavolá indexer `onDone`, ten zavolá `next()` a reťaz služby pokračuje. V TRANSITION je automatický zoznam `[clip, clipup]` a `stopGen` sa nemení. `runClipUpgrade` potom číta snímku z pamäte (`invalidate` volá `cancelNow` až v kroku 4), dostane `RECALC` a spustí nový beh `SearchIndexer`. Ten beh súperí s mazaním. Cez `getInstance` po `closeAndForget` môže znova vytvoriť `search.db` a zapísať meta. Následok je malý (ostane malá `search.db`, súbory modelu sú zmazané), ale test R41 (c) to nezachytí. Pravidlo `busy` je navyše v A.10 a A.11 napísané dvoma spôsobmi. Pri SearchIndexer sa `busy` nuluje pred callbackmi, pri ClipIndexer po nich.
- **Dôkaz:** Kód `IndexingService.launch` / `chain`: reťaz sa zastaví len pri `isStopped(run)` = `halted || run.gen != stopGen.get()`. `runOne` púšťa ďalšiu úlohu, ak `canStart` (`runningMode` už je `null`). h2-6 r. 271–279: `invalidate()` až v kroku 4. h2-5 r. 130–132: `busy = false (posledné)` vo `finally`, callback až po ňom. h2-6 r. 81–82: pri ClipIndexer `busy = false` až po `onDone`/`onError`.
- **Návrh opravy:** V h2-6 bod 11 doplniť: na začiatku `cancelNow` nastaviť `@Volatile` príznak (napr. `SearchTransition.cancelling`) a zrušiť ho vo `finally`. Zároveň hneď na začiatku zavolať `invalidate()`. `SearchIndexer.index` (h2-5 krok 1) pri príznaku skončí cez `onDone(0)` bez I/O. Do `LegacyRoomTest` 2 pridať prípad: počas `cancelNow` sa nový `SearchIndexer.index` nespustí a `search.db` po návrate neexistuje. Pravidlo `busy` zjednotiť pre oba indexery, napr. všade „po callbacku“, a zapísať ho do A.10 aj A.11.

### 5. P3 – zadaniaH2/h2-2.md

- **Kde:** bod 4, blok `class SiglipEncoder` (`class LoadFailure … : IllegalStateException(…)`)
- **Problém:** Zmluva A.4 (po kontrole) má `LoadFailure(…) : Exception(cause)`, h2-2 má `IllegalStateException`. Odchýlka nie je v zozname odchýlok h2-2. `image()` hádže `IllegalStateException` aj pri chybe výstupu. V H2-5 sa `LoadFailure` musí chytať oddelene od chýb jednej fotky (`runLoop`). Spoločný nadtyp s bežnou chybou zvyšuje riziko zlého poradia `catch`.
- **Dôkaz:** navrh-v2 A.4 r. 248: `class LoadFailure(val part: LoadPart, val file: File, cause: Throwable?) : Exception(cause)  // po kontrole`. h2-2 r. 111–112: `IllegalStateException("${file.name}: …", cause)`. h2-2 bod 4 pravidlo 5: `IllegalStateException` pri dĺžke ≠ DIM.
- **Návrh opravy:** Zjednotiť na jeden nadtyp. Navrhujem `Exception("${file.name}: …", cause)` v h2-2 aj v A.4. Ak ostane `IllegalStateException`, zapísať to do zoznamu odchýlok h2-2 a do A.4 a v h2-5 `runLoop` výslovne žiadať `catch (e: SiglipEncoder.LoadFailure)` pred všeobecným `catch`.

### 6. P3 – zadaniaH2/h2-6.md

- **Kde:** „Spoločné pravidlo kroku: šev pre testy“, posledná veta zoznamu („PendingCounter (súkromná clipIndexed z H2-5 dostane s)“)
- **Problém:** Veta ostala zo starého znenia. Po oprave (R43) H2-5 zakladá `internal fun clipIndexed(context, task, s: SearchSnapshot)` už so snímkou. Programátor H2-6 by mohol hľadať súkromnú funkciu, ktorá neexistuje, alebo pridať druhý parameter.
- **Dôkaz:** h2-5 bod 7: `internal fun clipIndexed(context, task, s: SearchSnapshot)` (R43). h2-6 r. 55: „PendingCounter (súkromná clipIndexed z H2-5 dostane s)“.
- **Návrh opravy:** Nahradiť: „`PendingCounter.clipIndexed` (z H2-5 už `internal` so `s`; tu sa mení len vetva LEGACY, bod 1)“.

### 7. P3 – zadaniaH2/h2-6.md

- **Kde:** Overenie bod 2
- **Problém:** Bod 2 hovorí, že presunutý `H2…RoomTest` sa kontroluje „po behu s -Pui“. Overenie H2-6 však taký beh nikde nespúšťa: bod 1 je bez `-Pui` a brána beží až v H2-7. Ak H2-4 test presunul do `T/ui/`, programátor H2-6 nemá príkaz, ktorým by `H2LegacyRoomTest` vôbec spustil.
- **Dôkaz:** h2-6 Overenie 1: `:app:testFossDebugUnitTest --tests …` bez `-Pui`. Overenie 2: „kontroluje sa po behu s -Pui menom org.fossify.gallery.ui.H2…RoomTest“. SPOLOCNE pravidlo 9: testy v `T/ui/` bežia len s `-Pui`.
- **Návrh opravy:** Do Overenia h2-6 doplniť: „Ak je test v `T/ui/`: `:app:testFossDebugUnitTest -Pui --tests 'org.fossify.gallery.ui.H2*RoomTest'` → exit 0, potom python ‚preskočené = 0‘ s menom `org.fossify.gallery.ui.H2LegacyRoomTest` (a `H2SearchIndexRoomTest`)“.

### 8. P3 – zadaniaH2/SPOLOCNE.md, zadaniaH2/h2-2.md

- **Kde:** SPOLOCNE r. 241 (129 znakov); h2-2 r. 278 (173 znakov)
- **Problém:** Dva riadky mimo tabuliek majú viac ako 125 znakov. Riadky tabuliek (h2-1, h2-2, navrh-v2) sú dlhé, lebo ich formát nejde zalomiť; tie nehlásim. Značky TODO, FIXME ani TBD v textoch nie sú (`TODO_FILE` v h2-6 je meno konštanty v kóde).
- **Dôkaz:** Meranie v znakoch (Python): SPOLOCNE.md r. 241 = 129, h2-2.md r. 278 = 173 („`null` → vektor `null` (`compare` …) ; inak `encoder.imageFromBitmap(result.bitmap)` …“).
- **Návrh opravy:** Oba riadky zalomiť pod 120 znakov.

