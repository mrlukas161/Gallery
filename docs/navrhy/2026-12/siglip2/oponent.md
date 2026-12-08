# Oponentúra návrhu línie H2 (SigLIP 2) – kľúč „oponent"

Dátum 2026-12-08. Posudzovaný súbor: `diag/siglip2/navrh.md`, SHA-256 `469d70f8ccd734bd9f9766cec5feb35ab96ae66e26e8bdbc7c9d62abd870d1ce`
(overené, súbor sa počas oponentúry nezmenil). Strom appky `/home/user/gallery` @ 796bd5fdc. V ňom som nič nemenil
(len `sed`, `grep`, `git rev-parse`). Do `wt69/*` ani do cudzích priečinkov som nezasahoval. Nič som nepushol ani nezverejnil.
Všetky výpočty bežali cez `nice -n 15`, najviac 2 vlákna, vždy len jeden proces.

Značky: **[Z]** zmerané/overené tu spustením, **[K]** prečítané v kóde 796bd5fdc (súbor:riadok), **[D]** dokumentácia,
**[O]** odhad alebo názor. Cesty `K/` = `app/src/main/kotlin/org/fossify/gallery/`.

## Verdikt: OPRAVIŤ

Smer návrhu je dobrý: nová DB vedľa starej, prepnutie naraz, stav odvodený z DB, prah viazaný na model, samokontrola.
Čísla aj SHA-256 som overil a sedia. Návrh má však dieru: **nerieši staré cesty kódu, ktoré po prepnutí (a pri obnove
zo zálohy) znova stiahnu starý model.** Je to 606 MB, po ťuku na „Spracovať všetko" s potvrdením aj cez mobilné dáta.
Takisto nehovorí, čo v stave NEW indexuje nové fotky. Ďalej chýba niekoľko presných definícií (čo je „starý index
existuje", životný cyklus clip.db, LoadGuard). Niektoré navrhnuté testy by prešli aj pri rozbitej funkcii. Všetko sa dá
opraviť úpravou textu návrhu. Prepracovanie netreba.

## 1. Čo som overil a sedí [Z]

- SHA-256 a veľkosti troch súborov pre telefón:
  - `043e6c6f…` 61 139 871 B,
  - `ea425c49…` 217 971 640 B,
  - `d04589ed…` 5 521 328 B,
  - súčet 284 632 839 B.
- SHA-256 troch častí orezaného textu (`dd bs=1000000 skip=0/95/190 count=95`): `6c1aff8e…`, `1f3f91f4…`, `40e3ff4c…`.
  Všetky sa zhodujú s návrhom.
- Id samokontroly (`golden_v120.json` → `ids_trim`) som overil nezávislou cestou (`scripts/check_golden_map.py`):
  - `tokenizers` + `token_old2new.i32` = index v sekcii modelIds súboru `siglip2_tok_rt.bin`, 4/4 dopyty zhodné,
  - množina modelIds (178 405) = id s mapou ≥ 0.
  - Pre porovnanie: so `siglip2_tok_mid.bin` nesedí ani jeden zo 4 dopytov. Samokontrola na telefóne by zlý tokenizér
    teda zachytila (`out/golden_map_tok_mid.txt`).
- **Samokontrola beží na obyčajnom JVM s triedami appky** (`java/JvmSelfCheck.java`, `java/JvmTextCheck.java`, `out/jvm_selfcheck.txt`):
  - zostava: `classes.jar` z AAR 1.20.0 PRVÝ na classpath + desktopový `onnxruntime-1.20.0.jar` len kvôli natívnej knižnici,
  - `OrtEnvironment` sa načíta z AAR `classes.jar`, `getVersion()` = 1.20.0, vstup `image`, výstup `embedding`,
  - syntetický obraz cez w4: kos k zlatému vektoru 1,000000004,
  - 4 dopyty cez orezaný text s `ids_trim`: kos 0,999999994 až 1,000000007,
  - variant `accuracy_level=4`: kos k zlatému (acc 0) len **0,999430**. Rezerva voči prahu 0,999 je 4,3·10⁻⁴.
- Odkazy na kód z návrhu, ktoré som overil [K]:
  - `SmartSearch.kt:34`,
  - `ProcessingPolicy.kt:54-55` (CHARGING_ONLY pred Ľahkým profilom),
  - `DescriptionSearch.kt:113-114`, `ClipSearch.kt:76-85`, `ModelDownload.kt:10,35`, `RecycleBinRules.kt:22`,
  - `backup_rules.xml:16`, `data_extraction_rules.xml` (cloud aj device-transfer: len 3 DB + predvoľby),
  - `app/build.gradle.kts:249`, `TextSelectActivity.kt:200`, `PhotoBundle.kt:47-65`, `BundleApplier.kt:249,254`.

## 2. Nálezy

### N1 [P1] Staré cesty sťahovania a indexovania B/32 ostávajú živé v stave NEW/NONE. Chýba, čo indexuje nové fotky v NEW

**Miesto v návrhu:**
- 3.2 („Starý model sa nesťahuje nikdy"),
- 3.1 riadok NONE („starý sa už nikdy nesťahuje"),
- 3.3 (upratanie),
- kroky H2-5, H2-6, H2-8.

**Problém.** Návrh mení len nové miesta. Existujúce vstupy do `TASK_CLIP` / `ClipModels.ensure` / `ClipMlModels.download`
ostávajú. Po prepnutí a zmazaní starého modelu ho znova stiahnu (606 MB) a postavia nový clip.db. Rovnako sa to stane
po obnove zo zálohy. Návrh tiež nehovorí, ktorá úloha a s akým pravidlom v stave NEW (aj pri novej inštalácii) dáva
nové fotky do search.db. CLIP_UPGRADE je „len pri nabíjaní", takže nové fotky by boli v NEW nevyhľadateľné až do nabíjačky.

**Dôkaz [K]:**
- `IndexingService.kt:236-252` `allTasks`: TASK_CLIP vždy (okrem Ľahkého profilu), ak je model, alebo `allowMetered`,
  alebo Wi-Fi.
- `SettingsActivity.kt:1438-1440` spúšťa TASK_ALL s `allowMetered = true` → po potvrdení sťahuje aj na mobilných dátach.
- `ClipIndexer.kt:59` `ClipModels.ensure` je prvý krok TASK_CLIP.
- `IndexingService.kt:224-232` `autoTasks`: `clipInUse = clipMlEnabled() || clip.db count > 0`.
  - `clip_ml` je v `galeria_faces`, ktoré sa zálohujú (`backup_rules.xml:16`).
  - Na obnovenom telefóne preto automatický beh na Wi-Fi stiahne B/32 (606 MB) aj ML (540 MB) (`ClipModelPolicy.autoClip`, `autoRestoreMl`).
- `IndexStatus.kt:121-134` položka „clip" = `ClipModels.bothPresent`. Bez starého modelu je `modelMissing` →
  `DONE_WITHOUT_CLIP_MODEL`. Ťuk na stav vtedy volá `SearchScreen.downloadClip` (`MainActivity.kt:707`,
  `SettingsActivity.kt:1434`).
- `SearchScreen.kt:140,155` (ModelMissing, Incomplete → `downloadClip`), `SettingsActivity.kt:1622,1672`.

**Úprava návrhu.** Do H2-6 pridať odsek „Smerovanie úloh a ponúk podľa stavu" s tabuľkou stav × {TASK_CLIP, TASK_CLIP_ML,
CLIP_UPGRADE, položka „clip" v IndexStatus, ModelMissing/Incomplete v hľadaní}:
- **OLD:** dnes.
- **TRANSITION:**
  - TASK_CLIP ide do clip.db,
  - CLIP_UPGRADE ide do search.db, len pri nabíjaní,
  - TASK_CLIP_ML nesťahuje (len ak už je).
- **NEW a NONE:**
  - `ClipModels.ensure` ani `ClipMlModels.download` sa nevolajú nikdy,
  - TASK_CLIP spúšťa `SearchIndexer` do search.db s pravidlom `Indexer.CLIP` (nové fotky ako dnes, nie len pri nabíjaní),
  - položka „clip" počíta search.db a `modelMissing` = chýba nový model,
  - `downloadClip` ponúka nový model.

Do testov H2-6:
- čistá funkcia `tasksFor(state, …)`,
- test konvencie: `ClipModels.ensure` / `ClipMlModels.download` sú dosiahnuteľné len pri stave OLD/TRANSITION,
- regresia: obnovené `clip_ml = true` bez modelov v NONE nespustí TASK_CLIP_ML.

Do 3.4 riadok „obnova zo zálohy" doplniť: „`clip_ml` z obnovených predvolieb sa v NONE/NEW ignoruje".

### N2 [P2] Samokontrola nepokrýva cestu obrazu v telefóne. Pritom prepnutie hneď maže jediný návrat (R6)

**Miesto v návrhu:** 5.2, 3.1 (kritérium prepnutia), 3.3, R6.

**Problém.** Samokontrola obrazu dáva do modelu syntetický tenzor. Obíde teda `UprightDecoder` → `Bitmap.getPixels`
→ `ImagePrep`. Chyba, ktorá sa prejaví len na Androide, prejde samokontrolou. Napríklad poradie kanálov, iná konfigurácia
bitmapy, dekódovanie HEIC alebo inSampleSize. Index sa potom celý prepočíta zle, prepne sa a starý model aj clip.db
sa hneď zmažú. Návrat potom neexistuje (5.3, posledný riadok).

**Dôkaz:** 5.2 (vzorec x[c,y,x] bez assetu); 3.1 podmienky 1–3; H2-1 testuje `ImagePrep` len z `IntArray` na JVM.

**Úprava návrhu:**
- (a) Do samokontroly pridať 1–2 malé zakódované JPEG (assets, ~10–20 kB, jeden s EXIF otočením). Prejdú presne
  produkčnou cestou `UprightDecoder.decode(…, 512)` → `ImagePrep` → model. Zlatý vektor vyrobí Python z tej istej
  emulácie dekódovania. Prah kos ≥ 0,99 [O: dekodér JPEG na Androide nie je bitovo zhodný s PIL; prah doladiť diagnostikou].
- (b) Pred prepnutím kontrola zdravosti indexu, napr. priemerný kosínus 200 náhodných dvojíc nových vektorov
  pod hranicou z dát [O]. Zachytí hrubé chyby.
- (c) Do R6 pridať možnosť (d): „obraz B/32 a ML zmazať hneď (≈ 890 MB), starý text + clip.db (≈ 295 MB) ponechať,
  kým v NEW neprebehne N úspešných hľadaní / 7 dní". Do 5.3 doplniť návrat aj po prepnutí, kým tieto súbory existujú.

### N3 [P2] „Starý index existuje" nie je definované a clip.db sa po zmazaní sama znova vytvorí

**Miesto v návrhu:** 3.1 (podmienky OLD/TRANSITION/NEW), 3.3 bod 3 (`deleteDatabase("clip.db")`), 3.4 „Zrušiť presnejšie hľadanie".

**Problém.** Room vytvorí prázdnu clip.db pri prvom prístupe. Viaceré bežné cesty ju otvárajú aj v NEW a pri novej
inštalácii. Ak sa „existuje" vyhodnotí ako „súbor existuje", nová inštalácia skončí v TRANSITION namiesto NEW.
`ClipDatabase` nemá zatvorenie: `deleteDatabase` pri otvorenom singletone necháva spojenie na odpojenom súbore
a zápisy idú do prázdna. Ide napríklad o `BundleApplier.writeClip` alebo denné upratanie.

**Dôkaz [K]:**
- otvárania: `IndexStatus.kt:124` a `:237` (denné upratanie, writable), `IndexingService.kt:225`, `PendingCounter.kt:46`,
  `BundleApplier.kt:125,211`, `BundleBuilder.kt:121`, `SimilarPhotos.kt:26`, `ClipSearch.kt:77,154`, `SettingsActivity.kt:1638`,
- `ClipDatabase.kt` má len `getInstance`, bez `close`/reset.

**Úprava návrhu.** Do 3.1 doplniť definíciu: „starý index existuje = `getDatabasePath("clip.db").exists()` (bez otvorenia
Room) a počet riadkov > 0". Do H2-6 pridať:
- `ClipDatabase.closeAndForget()`,
- poradie upratania: zastaviť a počkať na TASK_CLIP → zavrieť → `deleteDatabase`,
- odstránenie clip.db z `cleanupIndexes`, `PendingCounter`, `IndexStatus`, `BundleApplier/Builder` v stave NEW/NONE,
- test „po upratovaní žiadna cesta nevytvorí clip.db" (zoznam volajúcich riadený stavom),
- rovnako pre „Zrušiť presnejšie hľadanie": zastaviť CLIP_UPGRADE a zavrieť `SearchIndexDatabase`, až potom mazať.

### N4 [P2] Tabuľka stavov nemá prípad „clip.db má riadky, starý model chýba"

**Miesto v návrhu:** 3.1 (tabuľka stavov), 3.4.

**Problém.** OLD vyžaduje starý model aj clip.db. TRANSITION vyžaduje len „starý index existuje". Model zmazaný Košom
vo verzii 0.67.4 je reálny precedens (komentár `IndexingService.kt:221`). Takýto používateľ s novým modelom je v TRANSITION
a hľadá v clip.db bez textového modelu B/32. Výsledok je MODEL_MISSING (`ClipSearch.kt:97-98`) a ponuka stiahnuť STARÝ
model. Bez nového modelu nespadá do žiadneho riadku.

**Úprava návrhu.** Do 3.1 pridať vstup „starý textový model je" a riadky:
- starý index bez starého modelu a s novým modelom → hľadať v search.db (čiastočne, „X z N"), starý model nesťahovať,
- bez nového modelu → NONE s ponukou nového modelu.

Doplniť test do tabuľky stavov H2-6.

### N5 [P2] Automatické opätovné sťahovanie neprechádza kontrolou mobilných dát, miesta ani R4

**Miesto v návrhu:**
- 3.4 („poškodený súbor neskôr … raz automaticky stiahne znova"),
- 5.3 („výnimka pri vytvorení session: zmazať súbor, raz automaticky stiahnuť znova", posledný riadok „súbor sa raz stiahne znova"),
- 5.3 „Skúsiť znova" (BROKEN zmazal súbory).

**Problém.** 218 MB (text) alebo 285 MB sa môže stiahnuť bez otázky aj na mobilných dátach. Takisto to odporuje R4(b)
(len ponuka). Text návrhu podmienku siete pri týchto riadkoch nespomína.

**Úprava návrhu.** Do 3.4 a 5.3 doplniť: „Každé opätovné stiahnutie ide cez `ClipModelPolicy.modelDownloadOk(metered)`,
kontrolu miesta (R17) a pravidlo R4. Automatický beh na mobilných dátach len odloží. Ručné „Skúsiť znova" a ponuka
sa pýtajú s veľkosťou." Test v H2-3: plán opätovného stiahnutia pri metered = odložiť.

### N6 [P2] LoadGuard: nie je určené, či sa pády počítajú za sebou, ani čo robí v stave NEW. Bežné zabitie procesu sa ráta ako pád

**Miesto v návrhu:** 3.4 (natívny pád), 5.3 (1. a 2. pád → BROKEN), H2-2 (LoadGuard).

**Problém.**
- Značka sa zmaže po úspechu, ale počítadlo pádov sa nenuluje. Dva náhodné zabitia procesu systémom počas načítania
  za celý čas teda označia model natrvalo ako BROKEN pre danú verziu súborov. Rovnako sa ráta zabitie na pozadí
  alebo LMK, ktoré nesúvisí s ORT.
- V stave NEW „BROKEN → hľadá sa ako OLD" nemá kam ísť (starý je zmazaný). Hľadanie by úplne prestalo.

**Úprava návrhu.** Do 5.3 doplniť:
- počítajú sa len pády **za sebou**, úspešné načítanie a beh počítadlo vynuluje,
- príčinu zabitia rozlíšiť cez `ActivityManager.getHistoricalProcessExitReasons` (API 30+; [neoverené v dokumentácii]),
  ak je k dispozícii,
- BROKEN sa smie nastaviť len pred prepnutím,
- v NEW pád len zapíše diagnostiku a ponúkne opätovné stiahnutie (pozri N5).

Test LoadGuard: 1 pád + úspech + 1 pád ≠ BROKEN; v NEW nikdy BROKEN.

### N7 [P2] `ENABLED = false` nevypína zmeny v krokoch H2-3, H2-4, H2-5 a H2-7. Tvrdenie „zlúčiť bez viditeľnej zmeny" neplatí

**Miesto v návrhu:** kap. 4 („Do H2-8 je nové hľadanie vypnuté jedným prepínačom … bez viditeľnej zmeny"), H2-3, H2-4, H2-5, H2-7.

**Problém a dôkaz:**
- **H2-7:** nahradenie konštanty `FamilyModels.CLIP_MODEL_ID` (`PhotoBundle.kt:51`) a dĺžky. Výsledok:
  - `BundleBuilder.kt:122` by označil vektor B/32 novým id,
  - `BundleApplier.kt:89,210` by vektory B/32 odmietal (512×4 ≠ 768×2),
  - výmena B/32 medzi dvoma telefónmi v OLD by prestala aj pri vypnutom prepínači.
- **H2-3:** Range zmení správanie aj pre starý model. Dnes sa `.part` pri prerušení maže (`ModelDownload.kt:34-35`),
  odteraz ostane až 606 MB nedokončeného súboru.
- **H2-4/H2-5:** pridanie vec_index do `cleanupIndexes` a novej úlohy do `autoTasks` vytvorí search.db a spúšťa úlohu
  aj pri vypnutom prepínači.

**Úprava návrhu:**
- `ENABLED` vyhodnocovať vo vnútri `SearchTransition.state` (vypnuté ⇒ vždy správanie 0.68) a pri každom novom vstupe
  (autoTasks, cleanup, BundleBuilder),
- H2-7 prepísať na **dve id** podľa aktívneho indexu: B/32 id a `f4_clip_model` ostávajú pre OLD/TRANSITION, nové id
  a `f4_clip_model_v2` pre NEW; dĺžka podľa id,
- v H2-3 rozhodnúť, či `.part` starých modelov ostáva (miesto na disku), a otestovať,
- do kap. 4 pridať test „ENABLED=false ⇒ autoTasks/allTasks/BundleBuilder/IndexStatus ako 0.68".

### N8 [P2] Rodina: časť `FamilyInbox.CLIP` znamená vektor B/32. Nový indexer by takéto fotky preskočil navždy

**Miesto v návrhu:** 3.2 bod 4 („preskočí fotky dodané z rodiny (FamilyInbox)"), H2-5 (súbory FamilyInbox), H2-7.

**Problém.** Časť `CLIP` hlási `FamilyInbox` pri prevzatí vektora B/32 (`FamilyInbox.kt` `partsOf`: `if (plan.clip) add(CLIP)`;
`BundleRules.kt:89` porovnáva s `CLIP_MODEL_ID`). Ak `SearchIndexer` použije rovnakú časť ako `ClipIndexer.kt:74`,
fotky s vektorom B/32 z rodiny do search.db nikdy nepribudnú. Partner na 0.68 SigLIP neposiela. Pokrytie potom nedosiahne
prah prepnutia, alebo tieto fotky po prepnutí z hľadania zmiznú.

**Úprava návrhu.** Do H2-5 a H2-7: „nová časť `FamilyInbox.CLIP2`, hlásená len pri prevzatí vektora s id SigLIP; SearchIndexer
preskakuje len `CLIP2`". Test: fotka s prevzatým vektorom B/32 sa do search.db prepočíta.

### N9 [P2] Navrhnuté testy, ktoré by prešli aj pri rozbitej funkcii

**Miesto v návrhu:** H2-1 (tokenizér), H2-5 (statický test zoznamov úloh).

**Problém a dôkaz:**
- (a) Testy zhody tokenizéra sa bez súboru tichým `assumeTrue` preskočia. Prototyp `SiglipTokenizerTest.kt` riadky 95,
  109, 121, 195, 228, 241. Súbor sa necommituje, takže v CI a u programátora bez `SIGLIP2_TOK_DIR` prejde aj rozbitý tokenizér.
- (b) `goldenWithModelIdMap` (prototyp, riadky 118–130) je kruhový. Prevádza indexy späť zoznamom `vydatelne_id.bin`
  z tej istej výroby ako súbor tokenizéra. Preto prešiel aj so `siglip2_tok_mid.bin`, ktorý na orezaný model nesedí
  (presne integračná chyba z návrhu 0.2).
- (c) Statický test zoznamov úloh (H2-5) vynecháva:
  - `dispatch` (`IndexingService.kt:486-499`, `else -> done()`), kde zabudnutá úloha ticho nič nerobí,
  - `taskName` (`:755-768`),
  - `IndexOrder.HEAVY`,
  - `PendingCounter.indexedPaths` (`PendingCounter.kt:39-48`).

**Úprava návrhu:**
- (a) do brány H2 dať podmienku „`SiglipTokenizerTest` skipped = 0" (kontrola XML výsledku), alebo commitnúť `tokenizer.sgtk.xz`
  (2,6 MB) do test resources,
- (b) očakávané indexy pre model brať z nezávislého zdroja (`ids_trim` = `token_old2new.i32[ids]` v zlatých dátach)
  a testovať práve `tokenizer.sgtk` s pevnou SHA-256,
- (c) doplniť do statického testu `dispatch`, `taskName`, `IndexOrder.HEAVY` a `PendingCounter`.

### N10 [P2] H2-2 tvrdí, že ORT sa v JVM teste nespustí. Zmerané je opak

**Miesto v návrhu:** H2-2 stĺpec „riziko"; zhrnutie (krok H2-2).

**Dôkaz [Z]:** pozri časť 1:
- triedy z `classes.jar` AAR + natívna knižnica z desktopového JAR 1.20.0 (ten istý commit),
- obraz kos 1,000000004, 4 dopyty kos ≥ 0,999999994.

**Úprava návrhu.** Do H2-2 dať integračné testy `SiglipEncoder` + `SelfCheck` na JVM nad skutočnými súbormi
(`SIGLIP2_MODEL_DIR`, v bráne H2 povinné, inde skip). Vyžaduje `testImplementation("com.microsoft.onnxruntime:onnxruntime:1.20.0")`.
Ide len o testy, do APK sa nedostane. Je to však nová závislosť v build súbore, preto rozhodnutie vedúceho.
Správanie v Gradle (poradie classpath, duplicitné triedy) som neoveril [O].

### N11 [P3] Samokontrola textu nestráži ICU (veľké písmená s diakritikou, NFD, sigma)

**Miesto v návrhu:** 5.2 (4 dopyty).

**Dôkaz:** 4 dopyty majú len ASCII veľké písmená („Mikroskop!"). Slovenské veľké písmená s diakritikou ani NFD v nich
nie sú (`golden_v120.json`). Návrh pritom uvádza ICU Androidu 16 ako riziko (5.1/4).

**Úprava návrhu.** Pridať napr. „ĽADOVÝ ĎATEĽ", NFD tvar „pláži" a „ΟΔΟΣ" s kontrolou id (bez ďalšieho vektora).
Zlaté id vyrobí Python rovnako ako `golden_v120.json`.

### N12 [P3] Rezerva prahu 0,999 je pri int8 výpočte malá. Variant acc 4 potrebuje vlastné zlaté dáta

**Miesto v návrhu:** 5.2 (prah 0,999), R9.

**Dôkaz [Z]:** `visual_w4_acc4.onnx` proti zlatému vektoru acc 0: kos 0,999430 (x86, JVM).

**Úprava návrhu.** Do R9 doplniť: „skúšobná kópia s acc 4 nesie vlastný zlatý vektor, vektory acc 0 a acc 4 sa nemiešajú
v jednom indexe bez merania". Do 5.2: „ak diagnostika ukáže kos 0,999–0,9995, prah neuvoľňovať bez zmerania mAP".

### N13 [P3] Kroky H2-5 a H2-6 sa nedajú dokončiť v uvedenom poradí

**Miesto v návrhu:** kap. 4 poradie, H2-5, H2-6.

**Problém.** Pre `autoTasks` v H2-5 a pre rozhodnutie „spustiť CLIP_UPGRADE len v TRANSITION" treba `SearchTransition.state`,
ktorý vzniká až v H2-6. To isté platí pre orchestráciu „stiahnuť → samokontrola → TRANSITION".

**Úprava návrhu.** Čistú funkciu `SearchTransition.state` a kritérium prepnutia presunúť do H2-4 (alebo na začiatok H2-5).
H2-6 nechať na zapojenie hľadania a upratania.

### N14 [P3] Zamknutý priečinok počas TRANSITION

**Miesto v návrhu:** 2.4, 3.1 (prepnutie).

**Problém.** `keepAllowed` beží len na začiatku behu indexera (vzor `ClipIndexer.kt:71`). CLIP_UPGRADE beží len pri
nabíjaní, takže vektory fotiek z práve zamknutého priečinka ostanú v search.db do ďalšieho nabíjania. Nezobrazia sa
(filter viditeľnosti), ale ostávajú uložené.

**Úprava návrhu.** Do 3.1: „prepnutie v tej istej transakcii zavolá `IndexScope.keepAllowed` nad vec_index". Do testov
H2-6: po zamknutí priečinka a prepnutí nie sú v search.db riadky z neho.

### N15 [P3] Chýbajúce rozhodnutia

**Miesto v návrhu:** kap. 6.

Chýbajú tieto rozhodnutia:
- (a) Spustí „Spracovať všetko" v OLD aj stiahnutie nového modelu? Ak áno, otázka na mobilné dáta musí sčítať veľkosti.
- (b) Ako často sa ponuka vráti po odmietnutí („najviac raz za čas" v 3.4 nie je číslo)? Kde sa odmietnutie uloží
  (predvoľby sa zálohujú)?
- (c) Čo s `.part` starých modelov po zavedení Range (N7)?
- (d) Čo hlási súhrn spracovania (`IndexStatus.summary`) v NONE: „Hotovo bez modelu", alebo ponuku nového?
- (e) Ktorá úloha indexuje nové fotky v NEW a s akým pravidlom (N1).

Doplniť ich ako R19–R23.

## 3. Čo som NEOVERIL
- Beh čohokoľvek na telefóne alebo ARM. JVM zostava (AAR classes + desktop JAR) beží len na x86 Linuxe.
- Či Gradle unit testy appky zvládnu `testImplementation onnxruntime:1.20.0` popri AAR (duplicitné triedy, poradie classpath).
- `ApplicationExitInfo` / `getHistoricalProcessExitReasons` (API, dostupnosť, dôvody): len z pamäti, v dokumentácii neoverené.
- Prah kos ≥ 0,99 pre samokontrolu so zakódovaným JPEG (N2a): odhad. Dekodér Androidu nie je bitovo zhodný s PIL.
- Správanie SQLite/Room pri `deleteDatabase` nad otvoreným singletonom (N3): odvodené z čítania kódu a zo všeobecného
  správania unlinku v Linuxe, nespúšťané.
- Hosting (vydanie, raw, workflow), licencia: nad rámec prieskumu hosting som nič neoveroval.
- Kvalita pri chybných variantoch cesty obrazu (napr. prehodené kanály) – nemerané. N2 stojí na tom, že samokontrola
  túto cestu nespúšťa, nie na veľkosti dopadu.

## 4. Príkazy na zopakovanie
```
S=<scratchpad>/diag
O=$S/siglip2/oponent
CP=$S/siglip2/runtime/aar/classes.jar:$S/siglip2/runtime/jar/onnxruntime-1.20.0.jar
# SHA-256 súborov a častí
for i in 0 1 2; do dd if=$S/siglip2/runtime/make/out_run1/textual/model_q8row_trim.onnx bs=1000000 skip=$((i*95)) count=95 status=none | sha256sum; done
sha256sum $S/siglip2/runtime/make/out_run1/{visual/model_w4.onnx,textual/model_q8row_trim.onnx} $S/siglip2/architekt/out/siglip2_tok_rt.bin
# id samokontroly vs mapa id (tok_rt = 0 nezhôd, tok_mid = 4 nezhody)
nice -n 15 /usr/local/bin/python3 -I $O/scripts/check_golden_map.py $S/siglip2/runtime/golden/golden_v120.json \
  $S/siglip2/architekt/out/siglip2_tok_rt.bin $S/siglip2/runtime/make/out_run1/textual/token_old2new.i32 \
  $S/benchmark/models/siglip2/textual/tokenizer.json
# samokontrola na JVM s triedami z AAR
cd $O/java && javac -cp $CP JvmSelfCheck.java JvmTextCheck.java
OMP_NUM_THREADS=2 nice -n 15 java -Xmx256m -cp $CP:. JvmSelfCheck $S/siglip2/runtime/make/out_run1/visual/model_w4.onnx $S/siglip2/runtime/golden/golden_v120.json
OMP_NUM_THREADS=2 nice -n 15 java -Xmx256m -cp $CP:. JvmSelfCheck $S/siglip2/runtime/speed/visual_w4_acc4.onnx $S/siglip2/runtime/golden/golden_v120.json
nice -n 15 java -Xmx256m -cp $CP:. JvmTextCheck $S/siglip2/runtime/make/out_run1/textual/model_q8row_trim.onnx $S/siglip2/runtime/golden/golden_v120.json
# kód (len čítanie)
cd /home/user/gallery && sed -n 205,252p app/src/main/kotlin/org/fossify/gallery/services/IndexingService.kt
grep -rn --include=*.kt -E "TASK_CLIP\b|downloadClip\(|ClipModels\.ensure|ClipDatabase\.getInstance" app/src/main
sed -n 486,499p app/src/main/kotlin/org/fossify/gallery/services/IndexingService.kt
grep -n "assumeTrue\|vydatelne" $S/siglip2/tokenizer/prototyp/SiglipTokenizerTest.kt
```

## 5. SHA-256 vyrobených súborov (relatívne k `diag/siglip2/oponent/`)
Zoznam je v `SHA256SUMS.txt` vedľa tejto správy (súbor nemôže niesť vlastný odtlačok).
