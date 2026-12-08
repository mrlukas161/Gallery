# SigLIP 2 namiesto CLIP B/32 – mapa zmien v kóde appky (kľúč „kod")

Dátum 2026-12-08. Strom: `/home/user/gallery` @ 796bd5fdc (vetva rel-0.68, 0.68.0, VERSION_CODE 94). V repozitári sa nič
nemenilo; spúšťal som len `grep`/`sed`/`cat`/`git show`/`git diff --stat` (čítanie) a jednu verejnú stránku dokumentácie Room.
Rel-0.69 (E0′, fc9e04859) som čítal len cez `git show rel-0.69:…` (FunctionMap). Zadania 0.69: `scratchpad/zadania69/nove/*.md`
(novšie než súbory v koreni `zadania69/`, všetky sa líšia – čítal som `nove/`).

Značky: **[K]** = prečítané v kóde (súbor:riadok platí pre 796bd5fdc), **[D]** = prečítané v dokumentácii (odkaz),
**[O]** = odhad / návrh. Čísla o modeli (mAP, prahy, časy) sú z `diag/benchmark/vysledky.md` a `results/prahy.txt`
(ZMERANÉ iným agentom, tu len citované). Cesty `K/` = `app/src/main/kotlin/org/fossify/gallery/`, `T/` = `app/src/test/kotlin/org/fossify/gallery/`.

---------------------------------------------------------------------------------------------------------------------
## 0. Najdôležitejšie zistenia (skratka)

1. **Absolútny prah 0,23 by s SigLIP 2 vypol hľadanie úplne.** `K/helpers/SmartSearch.kt:34` `CLIP_MIN_COS = 0.23f` ide do
   `ClipSearch.search` → `DescriptionLogic.rank(..., minCos)` (`K/clip/DescriptionSearch.kt:65-70`), ktorá zahodí všetko pod
   prahom ešte pred plánom zobrazenia. SigLIP 2 dáva kosínusy 0,0–0,17 (relevantné p90 0,147 Caltech / 0,108 COCO) → 0 výsledkov.
   Prah musí byť vlastnosťou modelu, nie konštantou SmartSearch. [K]+[ZMERANÉ benchmark]
2. **Rodinné prepojenie CLIP vektory POSIELA** (zámerne, F4, telefón → telefón, nie cloud): `K/family/BundleBuilder.kt:119-123`
   pridá do balíka `BundleClip(FamilyModels.CLIP_MODEL_ID, vektor)`; prijímateľ ho zapíše do clip.db
   (`K/family/BundleApplier.kt:207-219`) len pri zhode id modelu (`K/family/BundleRules.kt:89`) a dĺžke 512×4 B
   (`BundleApplier.kt:252-255`). Pri výmene modelu: nové `CLIP_MODEL_ID`, nová dĺžka, a **pasca**: `FamilyModels.canSendClip`
   (`K/family/PhotoBundle.kt:63-64`) povolí posielať len ak meta `f4_clip_model` v family.db je null alebo == aktuálne id. Telefón,
   ktorý kedy prijal B/32 vektory, má tam uložené `clip-vit-b32-openai-512` → po prepnutí na nové id by **nový index nikdy
   neposlal**. Riešenie bez zmeny schémy family.db: nový kľúč meta (napr. `f4_clip_model_v2`) len pre nový index. [K]
3. **ClipDatabase má `.fallbackToDestructiveMigration()`** (`K/clip/ClipDatabase.kt:21`): každá chýbajúca/chybná migrácia clip.db
   ticho zmaže index. Pre variant „nová verzia clip.db s migráciou" to znamená, že chyba = prázdny index = hľadanie nefunguje
   počas celého prepočtu. Dokumentácia Room 2.8 (deprecated od 2.7) [D: developer.android.com/reference/kotlin/androidx/room/RoomDatabase.Builder]
   nehovorí jednoznačne, či bezparametrická verzia pokrýva aj downgrade – **neoverené**.
4. **Pamäť pri hľadaní:** `ClipSearch.vectors` (`K/clip/ClipSearch.kt:76-85`) drží celý index v halde ako `List<Pair<String,FloatArray>>`.
   Dnes 512×4 B × 20 000 ≈ 41 MB; pri 768 × fp32 ≈ 61 MB (+ réžia objektov). Appka nemá `largeHeap` (AndroidManifest – grep
   bez výsledku). Odporúčam v pamäti fp16 (`ShortArray`, 30,7 MB) alebo jedno súvislé pole. [K]+[O]
5. **Ľahký profil vs. prepočet na nabíjačke:** v `ProcessingPolicy.decide` (`K/helpers/ProcessingPolicy.kt:54-55`) sa
   `CHARGING_ONLY` vyhodnocuje PRED pravidlom Ľahkého profilu. Ak by sa prepočet indexu zaradil do `CHARGING_ONLY` ako FACE_V2,
   bežal by aj v Ľahkom profile, kde hľadanie predmetov inak nebeží (`SKIP_PROFILE`). Nový druh potrebuje vlastné pravidlo. [K]
6. **Nastavenia (SharedPreferences `galeria_faces`) sa zálohujú do cloudu Androidu aj pri prenose na nový telefón**
   (`app/src/main/res/xml/data_extraction_rules.xml`, `backup_rules.xml`: `<include domain="sharedpref" path="." />`), clip.db
   a modely nie. Stav prechodu (napr. „prepnuté na nový model") NESMIE byť len v `galeria_faces` – po obnove by tvrdil hotový
   prechod nad prázdnym indexom. Stav odvodzovať z DB/súborov, alebo dať do súboru predvolieb vylúčeného zo zálohy. [K]
7. **Nič v appke dnes modely nemaže.** „Vymazať cache" maže len `cacheDir` (`K/activities/SettingsActivity.kt:1969-1985`), Kôš
   chráni `filesDir/clip`, `clip_ml` (`K/helpers/RecycleBinRules.kt:22`, `K/extensions/Activity.kt:528`). Zmazanie starého
   modelu (≈ 606 MB + 540 MB viacjazyčný) treba napísať nanovo. [K]
8. **Web galéria a Server pre PC podľa popisu nehľadajú** (`app/src/main/assets/gallery.html:313` – „Hľadať názov / priečinok…";
   v `K/sync/*.kt` ani `K/services/HttpSyncService.kt` nie je CLIP/SmartSearch, len zoznam bežiacich úloh v diagnostike
   `K/sync/ServerDiag.kt:71`). Zálohy appky (A2/A3) clip.db ani modely neobsahujú (`K/safety/DbFiles.kt:15-23`). [K]

---------------------------------------------------------------------------------------------------------------------
## 1. Úplná mapa dotknutých miest

Stĺpce: miesto | čo robí dnes | čo sa musí zmeniť pre SigLIP 2 B/16-224 (768 rozmerov; obraz celá fotka squash 224×224,
mean = std = 0,5; text slovensky priamo, Gemma BPE, 64 tokenov int32, `<eos>`=1, `<pad>`=0, bez `<bos>`; kosínusy 0,0–0,17).

### 1.1 Balík `K/clip/` (2 216 riadkov)

| miesto | dnes [K] | zmena [O] |
|---|---|---|
| `ClipModels.kt:13-31` | zdroj immich ViT-B-32 @a857c8de, `visual.onnx`/`textual.onnx` v `filesDir/clip`, SHA-256, min. veľkosti 60/40 MB | nový objekt (napr. `SearchModels`) s vlastným priečinkom (napr. `filesDir/clip2`), 3 súbory: `visual.onnx` (w4, 61 MB), `textual.onnx` (q8row, 278 MB), kompaktný tokenizér; nové URL (hosting – iný agent), SHA-256, min. veľkosti; `ensure` 3 fázy („1/3"…). Starý `ClipModels` ostáva, kým existuje starý index. |
| `ClipModels.kt:36-42` `isMeteredNetwork` | spoločné pre CLIP, CLIP ML aj `K/jobs/FamilySyncJob.kt:204` | presunúť do neutrálneho pomocníka (nie je o CLIP), inak závislosť na triede, ktorá raz zanikne |
| `ClipModels.kt:44-70` `ensure`/`downloadAny` | sťahuje bez kontroly voľného miesta | pridať kontrolu voľného miesta (špička počas prechodu ≈ 0,95–1,5 GB, pozri 3.4) |
| `ModelDownload.kt:19-105`, `ModelChecksum.kt` | sťahovanie do `.part`, SHA-256 za behu, presmerovania ručne | **bez zmeny**, použiteľné aj pre GitHub Release (presmerovanie na CDN rieši `connect`, `:42-54`) |
| `ClipMlModels.kt` (86 r.) + `ClipMlEncoder.kt` (84) + `BertTokenizer.kt` (156) | voliteľný viacjazyčný text (540 MB) do B/32 priestoru | po prepnutí **zbytočné** (SigLIP 2 rozumie slovensky); ostávajú len kým beží starý index; potom zmazať súbory `filesDir/clip_ml` a kód |
| `ClipEncoder.kt:29-32` sessie | vizuál `OrtOptions.createVisual`, text `createText` | nový enkodér (vlastná trieda) – iné vstupy/výstupy |
| `ClipEncoder.kt:60-75` `encodeImage` | tvar `[1,3,224,224]`, vstup `inputNames.first()`, výstup `Array<FloatArray>[0]` → L2 | vstup `image`, výstup `embedding` [1,768] → L2; ideálne vyberať vstup/výstup podľa mena, nie pozície |
| `ClipEncoder.kt:166-202` `preprocess` | CLIP mean/std, **stredový štvorec**, `createScaledBitmap(..., filter=true)` (bilineárne) | **bez výrezu: squash celej fotky** na 224×224, mean = std = 0,5 (`(x/255-0.5)/0.5`), RGB, CHW. Benchmark meral natívne bikubicky; bilineárne `createScaledBitmap` nemerané → overiť (čistá funkcia + zlatý vektor) |
| `ClipEncoder.kt:78-105` `encodeText` | `IntBuffer` `[1,77]`, druhý vstup maska, ak model má 2 vstupy | `[1,64]` int32, jediný vstup `text` (podľa vysledky.md), bez masky |
| `ClipEncoder.kt:118-133` `tokenize` | BOS 49406 + BPE + EOS 49407, pad 0 na 77 | Gemma BPE: bez `<bos>`, `<eos>`=1 na koniec, `<pad>`=0 do 64, orez na 64 (aj s `<eos>`) |
| `ClipEncoder.kt:135-163` vocab/merges z `assets/clip` | 1,6 MB v APK | nový tokenizér (vocab 256 000, 580 604 merges) – **nie do APK** v plnej veľkosti (34 MB JSON); kompaktný súbor sťahovať s modelom + SHA-256 (rozhodnutie hostingu/tokenizéra) |
| `ClipEncoder.kt:231-240` `cleanClipText` | NFD → **zahodí diakritiku**, mimo `[a-z0-9 ]` → medzera | NOVÁ normalizácia: malé písmená, odstrániť interpunkciu (string.punctuation), zlúčiť medzery, **diakritiku ponechať** (bez nej mAP 0,914 → 0,739) |
| `ClipEncoder.kt:50-56` `knowsWord` | „je slovo celé v anglickom vocab" pre SkEnDict | zaniká spolu so SkEnDict |
| `ClipEncoder.kt:211-227` `toBytes/toFloats/cosine` | fp32, `ByteOrder.nativeOrder()` | fp16 (2 B/hodnota, 1 536 B/fotku) – čistá konverzia (minSdk 26 má `android.util.Half`, ale v JVM testoch nie je → vlastná funkcia s testom) |
| `ClipTokenizer.kt` (74) + `ClipByteEncoder.kt` (269) | BPE s bajtovou mapou GPT-2 | nový tokenizér (bez bajtovej mapy, „▁", byte-fallback `<0xNN>`) – iný agent („tokenizer") |
| `OrtOptions.kt:17-35` | vizuál 2 vlákna, text 1 vlákno bez arény | použiteľné; MatMulNBits na ORT 1.20 Android = práca agenta „runtime" |
| `ClipIndexer.kt:37-125` `index` | modely → `IndexScope.keepAllowed` → MediaStore `NEWEST_FIRST` → `FamilyInbox.withoutSupplied(…, CLIP)` → + `ClipUprightRedo` → enkóduj → `insert` | parametrizovať cieľ (index + enkodér) alebo nový `SearchIndexer`; poradie a filter rozsahu ponechať; hlásiť priebeh ako „X z N knižnice" (dnes `done/total` = len tento beh, `:78,100-103`) |
| `ClipIndexer.kt:28` `MAX_DECODE = 512`, `:203-204` `UprightDecoder.decode(path, 512)` | vzpriamenie podľa EXIF, mocnina 2 ⇒ dlhšia strana 257–512 px | ponechať (benchmark: dekódovanie ≤ 512 stačí) |
| `ClipIndexer.kt:82-86` `ServerYield.SHARED.pause(TASK_CLIP …)` | ustúpi Serveru pre PC | aj nová úloha musí ustupovať (vlastný kľúč úlohy) |
| `ClipUprightRedo.kt` (79) | jednorazový prepočet otočených B/32 vektorov; stav v `galeria_faces` (`clip_upright_*`) + `filesDir/clip_upright_todo.txt` | nový index sa počíta vzpriamene od začiatku → po prepnutí zaniká; zmazať súbor a kľúče pri upratovaní starého indexu |
| `ClipDatabase.kt:9-28` | Room `clip.db` v1, `fallbackToDestructiveMigration()` | podľa variantu prechodu (kap. 3) |
| `ClipDao.kt:8-33` | insert REPLACE, getIndexedPaths, getByPath, deletePaths, getPathsIndexedBefore, getAll, count | nový DAO rovnakého tvaru (+ prípadne `model_id`); `getAll` nahradiť čítaním po dávkach do súvislého poľa |
| `ClipEntity.kt:8-16` | `clip_index(path PK, embedding BLOB, indexed_at)` | nová entita; odporúčam stĺpec `model_id` (rieši „clip.db neeviduje model pri vektore", `BundleApplier.kt:207`) |
| `app/schemas/org.fossify.gallery.clip.ClipDatabase/1.json` | exportovaná schéma v1 | pri V1 nová zložka schémy novej DB; pri V2 `2.json` (a `3.json`) |
| `ClipSearch.kt:59-63` `mlAllowed` | `clip_ml` (predvolene true) && ML model prítomný | zaniká po prepnutí |
| `ClipSearch.kt:90-107` `search` | stav MODEL_MISSING, ak chýba EN text aj ML | „aktívny index" (starý / nový / prechod) určí, ktorý text model a prah |
| `ClipSearch.kt:111-143` `searchIn` | SkEnDict preklad → poradie modelov → vektor dopytu → všetky vektory → rank(minCos) → pokrytie X z N | nová vetva: dopyt priamo → SigLIP text → rank s prahom modelu; `unknownWords` prázdne; nový stav „prepočet beží" |
| `ClipSearch.kt:153-165` `similar` | vektor fotky z clip.db vs. všetky; bez prahu | rovnaká logika, ale **z toho istého indexu** (fotka a korpus v jednom priestore); počas prechodu z aktívneho indexu |
| `ClipSearch.kt:13,51-57` `IdleCloser` 2 min | uvoľní sessie aj cache | ponechať; nový text model 278 MB natívne – po hľadaní sa uvoľní |
| `DescriptionSearch.kt:9` `TextModel {ENGLISH, MULTILINGUAL}` | ktorý text model použitý | pridať `SIGLIP2` (alebo nahradiť „model indexu") – od neho závisí plán zobrazenia |
| `DescriptionSearch.kt:13-28` `DescriptionStatus` | `unknownWords`, `multilingual` | nové pole „model"/„prepočet X z N" |
| `DescriptionSearch.kt:31-40,96-121` `DescriptionNotice`, `notice` | ModelMissing, UnknownWords(offerMultilingual), Incomplete | UnknownWords pri SigLIP 2 nenastane; pribudne „Prepočítavam knižnicu pre presnejšie hľadanie: X z N" |
| `DescriptionSearch.kt:56-62` `modelOrder` | EN pri úplnom preklade, inak ML | zaniká po prepnutí |
| `DescriptionSearch.kt:65-92` `rank/select/coverage/inScope/similarTo` | čisté, nezávislé od rozmeru (`dot` po `minOf(a.size,b.size)`) | použiteľné; pozor, `dot` pri zmiešaní 512 a 768 **ticho** porovná prvých 512 – pridať kontrolu rozmeru |
| `DescribedPlan.kt:34-51` | EN: isté ≥ 0,28, doplniť do 12 ≥ 0,25, dávka 40; ML: prvých 40 bez oddeľovača | nová vetva pre SigLIP 2 (kap. 2.3) |
| `SimilarPhotos.kt:21-30` `available` | položka v ponuke len ak vektor v clip.db a fotka nie je zamknutá/vylúčená | dotaz do aktívneho indexu |
| `SkEnDict.kt` (194) + `assets/clip/sk_en.tsv` (3 358 riadkov, 59 746 B) + `SkStemmer.kt` (88) | SK → EN preklad | po prepnutí zbytočné (kap. 2.4) |
| `app/src/main/assets/clip/{vocab.json, merges.txt}` | BPE CLIP, 1,58 MB v APK | po odstránení starej cesty zmazať |

### 1.2 Hľadanie (volajúci mimo balíka)

| miesto | dnes [K] | zmena [O] |
|---|---|---|
| `K/helpers/SmartSearch.kt:34` | `CLIP_MIN_COS = 0.23f` | prah podľa modelu (SigLIP 2 ≈ 0,08 „isté"; predfilter nižšie, kap. 2.3) |
| `SmartSearch.kt:37-74` `search` | presné zhody (osoba, OCR, QR) → ak dopyt nie je meno osoby, `ClipSearch.search`; výsledok cez `Visibility.isVisible` + scope | logika ostáva; len prah/model |
| `SmartSearch.kt:63-67` | pri mene osoby CLIP nebeží | ostáva |
| `SmartSearch.kt:156-171` `splitForGrid` | podľa popisu len cesty z mriežky (`byPath` = zoznam médií obrazovky), bez duplicít s presnými; `DescribedPlan.of(..., english = !multilingual)` | odovzdať model namiesto `english` |
| `SmartSearch.kt:177-183` `notice` | potlačí UnknownWords pri presných zhodách | ostáva; nová správa o prepočte |
| `K/activities/SearchScreen.kt:46-66` `gridItems` | oddiel „Podobné podľa popisu", „Menej isté", „Zobraziť ďalšie" | bez zmeny (číta plán) |
| `SearchScreen.kt:70-71` `notice` | `ClipMlModels.present` | po prepnutí bez ML |
| `SearchScreen.kt:137-156` `content` | ModelMissing → `downloadClip`; UnknownWords → ponuka ML; Incomplete → `downloadClip` | nová vetva „prepočet" (ťuk = spustiť prepočet ručne cez IndexStartFlow?) |
| `SearchScreen.kt:186-196` `downloadClip` | TASK_CLIP, na mobilných dátach otázka s `a3_clip_size_main` (~600 MB) | veľkosť nového modelu (~340–375 MB podľa tokenizéra) a nová úloha; **E2a mení okolie** (kap. 5) |
| `SearchScreen.kt:199-206` `downloadMultilingual` | TASK_CLIP_ML | zaniká po prepnutí |
| `SearchScreen.kt:209-224` `confirmOnMetered` | otázka na mobilné dáta | E2a ju zlučuje so Settings (kap. 5) |
| `K/activities/SearchActivity.kt:162,195-202` | `SmartSearch.search`, mriežka len z viditeľných (`Visibility.isVisible`) | bez zmeny |
| `K/activities/MediaActivity.kt:491-493,530-540` | hľadanie v priečinku (scope = cesty priečinka) | bez zmeny |
| `K/activities/ViewPagerActivity.kt:371,427` | „Nájsť podobné fotky" (`SimilarPhotos.available/open`) | bez zmeny (rieši SimilarPhotos) |
| `K/App.kt:90` | `ClipSearch.release()` pri `onTrimMemory` | ostáva |
| `SmartSearch.lastQuery` (`SearchActivity.kt:102`, `PeopleSearchActivity.kt:130,221`, `DocsActivity.kt:55`, `ViewPagerActivity.kt:1699`) | zvýraznenie slov OCR | netýka sa modelu |

### 1.3 Spracovanie knižnice

| miesto | dnes [K] | zmena [O] |
|---|---|---|
| `K/helpers/IndexOrder.kt:13` `HEAVY` | `facev2, faces, reembed, facemeta, clip, ocr` (pevné poradie ťažkých úloh) | pridať úlohu prepočtu **za `ocr`** (kap. 4) |
| `IndexOrder.kt:16` `NEWEST_FIRST` | `date_added DESC, _id DESC` | použiť aj pre prepočet |
| `K/services/IndexingService.kt:208-234` `autoTasks` | CLIP v automatickom behu, ak `clip_ml` alebo clip.db má riadky; ML obnova | pridať úlohu prepočtu, keď je nový model k dispozícii a nový index neúplný; `clipInUse` počítať aj z nového indexu |
| `IndexingService.kt:236-252` `allTasks` | „Spracovať všetko": CLIP okrem Ľahkého profilu; na mobilných dátach bez modelu `fail(a3_clip_metered_skipped)` | rozhodnúť, či „všetko" spúšťa aj prepočet (návrh: áno, ručne kedykoľvek) |
| `IndexingService.kt:262-300` `applyPolicy` | `PendingCounter` + `ProcessingPolicy.decide` | nový druh úlohy (kap. 4) |
| `IndexingService.kt:408-422` `launch` | ľahké paralelne, ťažké `IndexOrder.heavyChain` | bez zmeny |
| `IndexingService.kt:569-586` `runClip` | `modelDownloadOk` tesne pred sťahovaním; `ClipIndexer.index`; `ClipSearch.invalidate` po dobehnutí | analogicky `runClipUpgrade`; po dobehnutí vyhodnotiť prepnutie |
| `IndexingService.kt:588-601` `runClipMl` | sťahovanie ML | zaniká po prepnutí |
| `IndexingService.kt:658-672` `modelDownloadOk`, `skipMetered` | spoločné pre modely | použiteľné |
| `IndexingService.kt:693-694` `clipMlEnabled` | `clip_ml` predvolene **false** (v ClipSearch/Settings predvolene **true** – zámerne rôzne významy) | zaniká |
| `IndexingService.kt:755-768` `taskName` | názvy úloh do oznámenia | nový text „Prepočítavam knižnicu pre presnejšie hľadanie" |
| `IndexingService.kt:772-796` `describe` | „Meno: X z N (p %) · zostáva ~" (`nt_progress`, `nt_with_eta`) | X/N podáva indexer (kap. 4.3) |
| `IndexingService.kt:879-897` `onTimeout` | denný limit ~6 h (dataSync, Android 15+) → zastaví, `IndexLimitNotice` | nová úloha musí byť v `AUTO_COVERED` a mať správny `kindOf` |
| `IndexingService.kt:914-927` `stopTask`; `:1040-1046` TASK_*; `:1053` HEAVY_TASKS; `:1059-1062` `AUTO_COVERED`; `:1064-1075` `kindOf`; `:1076-1089` `isTaskRunning`; `:1091-1094` `runningTasks` | zoznamy úloh | doplniť novú úlohu na všetkých 7 miestach |
| `K/helpers/ProcessingPolicy.kt:20` `Indexer`, `:36-39` `LIGHT_INDEXERS`/`CHARGING_ONLY`, `:45-62` `decide`, `:131-142` `autoCovers`/`resumesOnBattery` | pravidlá profilu/batérie | nový druh (napr. `CLIP_UPGRADE`): Ľahký profil → SKIP_PROFILE; automaticky len pri nabíjaní; ručne vždy. Pozor na poradie vetiev (zistenie 5) |
| `K/helpers/ClipModelPolicy.kt:10-23` | kedy CLIP auto-spustiť a sťahovať (len Wi-Fi bez potvrdenia) | nové pravidlo „smie automatický beh stiahnuť nový model?" (otázka pre vedúceho) |
| `K/helpers/PendingCounter.kt:39-48` | dávka pre „Nové fotky hneď" (TASK_CLIP → clip.db) | pridať novú úlohu → počet bez nového vektora |
| `K/helpers/HeavyGate.kt` | najviac 1 ťažká úloha naraz | bez zmeny |
| `K/family/FamilyInbox.kt:20,52-58` | indexer preskočí fotky, ktorých výsledok dodal balík | nová časť (napr. `CLIP2`) alebo `CLIP` presmerovať na aktívny index |
| `K/faces/IndexScope.kt:13-35` | rozsah spracovania = `Visibility.allows` (bez zamknutých/vylúčených); `keepAllowed` zmaže riadky mimo rozsahu | **použiť bez zmeny** (spoločný filter – železné pravidlo) |

### 1.4 Stav, Domov, Nastavenia

| miesto | dnes [K] | zmena [O] |
|---|---|---|
| `K/helpers/IndexStatus.kt:119-136` položka „clip" | `ClipModels.bothPresent` + `clip.db count()`; `modelMissing` | podľa aktívneho indexu; počas prechodu samostatná položka „Prepočet pre presnejšie hľadanie X z N" (vzor: rozpis FACE_V2 v Nastaveniach `SettingsActivity.kt:1239-1259`) |
| `IndexStatus.kt:139-153` `overallPercent`, `Summary.DONE_WITHOUT_CLIP_MODEL` | „Hotovo" len s modelom | definovať, či chýbajúci NOVÝ model pri funkčnom starom je „hotovo" (návrh: áno, prepočet ako ponuka) |
| `IndexStatus.kt:157-164` `clipRow` | riadok Nastavení | rozšíriť o stav prechodu |
| `IndexStatus.kt:226-243` `cleanupIndexes` | denné upratanie zmiznutých fotiek, aj `clip_index`; posun v prefs `index_cleanup_off_<tabuľka>` | pridať novú tabuľku (iné meno tabuľky ⇒ vlastný posun) |
| `IndexStatus.kt:49-64` `allowedPhotos` | povolené fotky (IndexScope), cache 60 s | N pre „X z N" |
| `K/activities/MainActivity.kt:704-714, 881, 884-921` | Domov: riadok stavu, `homeClipModelMissing` → `SearchScreen.downloadClip` | **E1a presúva do karty Viac** (kap. 5) |
| `K/activities/SettingsActivity.kt:1428-1456` `setupIndexOverview` (+ `:57,1481` `overviewClipModelOnly`) | ťuk: chýba len model → `downloadClip`, inak TASK_ALL s otázkou na dáta | **E2a prerába cez IndexStartFlow** |
| `SettingsActivity.kt:1537-1554` `confirmClipDownloadOnMetered` | otázka s veľkosťou | **E2a zlučuje so SearchScreen** |
| `SettingsActivity.kt:1558-1570` `advancedHolders` | `settingsClipHolder`, `settingsClipMlHolder` pod „Pokročilé nástroje" | riadok ML po prepnutí skryť/zmazať |
| `SettingsActivity.kt:1614-1656` `setupClip`/`updateClipSummary` | štart/stop TASK_CLIP, súhrn | **E2a: ide cez IndexStartFlow**; text podľa nového stavu |
| `SettingsActivity.kt:1658-1703` `setupClipMl`/`updateClipMlSummary` | stiahnuť/prepínať `clip_ml` | **E2a mení vetvu „model chýba"**; po prepnutí zaniká |
| `SettingsActivity.kt:1969-1985` „Vymazať cache" | maže len `cacheDir` (modely sú v `filesDir`) | netreba meniť (E2a pridáva potvrdenie) |
| Nastavenia – mazanie modelov | **neexistuje** (grep `deleteModel`, `filesDir…clip` bez výsledku) | nová funkcia upratovania (kap. 3.4); prípadne riadok „Uvoľniť miesto (starý model)" |
| Nastavenia – veľkosti | len texty `a3_clip_size_main` „~600 MB", `a3_clip_size_ml` „~540 MB" (`res/values/strings_a3.xml:10-11`) | nová veľkosť; `T/texty/ModelSizeTextsTest.kt` stráži jednotnosť veľkosti ML – rozšíriť na nový model |

### 1.5 Kôš, ochrana súborov, zálohy, rodina, server, diagnostika

| miesto | dnes [K] | zmena [O] |
|---|---|---|
| `K/helpers/RecycleBinRules.kt:21-22` `APP_DATA = {clip, clip_ml, tessdata, picasa_crops}`; `:48-55` `entryOf`; `:58-63` `isInsideBin` | Kôš (koreň `filesDir`) nikdy nezmaže tieto priečinky; neznáme priečinky v koreni tiež ostávajú (`:16`) | pridať nový priečinok modelu (poistka pre záznam Koša s cestou `recycle_bin/clip2/...`); test `T/helpers/RecycleBinRulesTest.kt:56-58` rozšíriť |
| `K/extensions/Activity.kt:525-560` `emptyTheRecycleBin`/`deleteRecycleBinCopies` | maže podľa `RecycleBinRules.plan` | bez zmeny |
| `res/xml/backup_rules.xml`, `data_extraction_rules.xml` | zálohuje len people/extras/family.db a **všetky** prefs okrem 4 súborov | nová DB a modely sa nezálohujú automaticky (správne); stav prechodu nie v `galeria_faces` (zistenie 6) |
| `K/safety/DbFiles.kt:15-23`, `DbVersionGuard.kt:27-32` | chránené/zálohované DB: people, extras, family (+faces chránená) | clip DB sem nepatria; **netreba meniť** |
| `K/family/PhotoBundle.kt:43,47-65` `BundleClip`, `FamilyModels.CLIP_MODEL_ID = "clip-vit-b32-openai-512"`, `mergeClipModel`, `canSendClip` | id modelu vektora v balíku | nové id (napr. `siglip2-b16-224-w4-768`); pasca `canSendClip` (zistenie 2) |
| `K/family/BundleBuilder.kt:39-42, 119-123` | posiela vektor z clip.db, ak `canSendClip` | čítať z aktívneho indexu; nové id; počas prechodu posielať **len nové** vektory (staré by prijímateľ s novou appkou zahodil) |
| `K/family/BundleApplier.kt:89` (`localClipModel = CLIP_MODEL_ID`), `:125` (`has` v clip.db), `:207-219` `writeClip`, `:249` `KEY_CLIP_MODEL = "f4_clip_model"`, `:252-255` `CLIP_BYTES = 512*4` | zápis prijatého vektora do clip.db + meta v family.db | zapisovať do nového indexu, nová dĺžka, nový meta kľúč (riadok v existujúcej tabuľke meta – schéma family.db sa nemení) |
| `K/family/BundleRules.kt:64-89` `plan` | CLIP len pri rovnakom id, nie pri otočenej fotke (`ClipUprightRedo`) | podmienka `!rotated` je kvôli B/32 prepočtu; pre nový index (vždy vzpriamene) by mohla odpadnúť – ale odosielateľ so starou appkou… nové id to rieši |
| `docs/specs/2026-10-19-rodinne-prepojenie-navrh.md:47-51,91` | spec: vektor s `clipModelId`, iný model sa nezapíše | aktualizovať spec |
| `T/family/PhotoBundleTest.kt:25,94`, `T/family/BundleRulesTest.kt` | testujú `CLIP_MODEL_ID` a pravidlo | doplniť: staré id po prepnutí sa neprevezme; `canSendClip` s novým kľúčom |
| `app/src/main/assets/gallery.html:313` | web hľadá len názov/priečinok | **bez zmeny** (nehľadá podľa popisu) |
| `K/sync/ServerDiag.kt:71` | `/api/stats` → `IndexingService.runningTasks()` | nový kľúč úlohy sa objaví automaticky; `docs/api/server-pre-pc.md:481,547` spomína CLIP – aktualizovať |
| `ServerYield` (v `K/helpers/ServerActivity.kt`), `ClipIndexer.kt:82` | ustúpenie Serveru pre PC | nová úloha volá `pause` s vlastným kľúčom |
| `K/jobs/FamilySyncJob.kt:204` | `ClipModels.isMeteredNetwork` | presun pomocníka (1.1) |
| Diagnostika v appke | rozpis spracovania `SettingsActivity.kt:1510-1531` `showIndexDetail` (z `IndexStatus.all`) | doplní sa cez IndexStatus |
| `app/src/main/assets/changelog.html` | spomína CLIP (riadky 165, 194, 280-291) | nový záznam v zozname zmien |
| Texty `res/values/strings.xml:98,114-124`, `strings_hladanie.xml:4-24`, `strings_a3.xml:7-12`, `strings_q1.xml:13-45`, `strings_lahkost.xml:7`, `strings_notif.xml:18` | „CLIP", ~600 MB, ~540 MB, „Hľadanie po slovensky", „Slovo … nepoznám" | **E2a r. 24 odstraňuje slovo „CLIP" z textov** (kap. 5); po prepnutí zaniknú texty ML a „nepoznám slovo"; nové texty prechodu (po slovensky, tykanie) |

---------------------------------------------------------------------------------------------------------------------
## 2. Logika výsledkov 0.68 – na čom stojí a čo je viazané na starý model

### 2.1 Tok jedného dopytu [K]
1. `SmartSearch.search` (`SmartSearch.kt:37`): normalizácia (`TextNormalizer`), významové slová (`SearchTerms.meaningful`);
   prázdne → nič.
2. Presné zhody: osoba (celé slovo mena alebo tvar, `:78-94`), OCR (prienik všetkých slov, `:97-103`), QR (`:106-111`);
   každá cez `Visibility.isVisible` + scope (`:49-53`).
3. Ak dopyt sedí na meno osoby → CLIP sa **nespúšťa** (`:63-64`), riadok stavu nič nehlási (`:177-179`).
4. Inak `ClipSearch.search(query, 0.23, scope)`:
   - `SkEnDict.translate` (3 325 hesiel + frázy ≤ 3 slová, `SkStemmer`, kľúče s diakritikou, `keepsEnglish` pre anglické
     dopyty, `ENGLISH_HOMOGRAPHS`, `FUNCTION_WORDS`; `SkEnDict.kt:66-146`) → anglický text + zoznam nepreložených slov;
   - `modelOrder` (`DescriptionSearch.kt:56-62`): všetko preložené → anglický CLIP text; inak viacjazyčný (ak stiahnutý
     a nie vypnutý `clip_ml`); inak anglický s nepreloženými slovami;
   - **šablóna vety: žiadna** – do modelu ide holý preklad („dog on beach"), nie „a photo of …" (overené čítaním
     `ClipEncoder.encodeText` / `tokenize`); benchmark potvrdil, že „a photo of" je pri SigLIP 2 mierne horšie;
   - `rank`: všetky vektory, skalárny súčin, **filter ≥ 0,23**, zostupne (`DescriptionSearch.kt:65-70`);
   - pokrytie „X z N" = vektory ∩ povolené fotky (`IndexStatus.allowedPhotos`, scope priečinka).
5. `splitForGrid` (`SmartSearch.kt:156-171`): presné (názov súboru alebo presná zhoda) navrch, podľa popisu len cesty
   z mriežky obrazovky, bez duplicít; `DescribedPlan.of(scores, english = !multilingual)`.
6. `DescribedPlan.of` (`DescribedPlan.kt:41-51`):
   - **anglický model**: isté = skóre ≥ **0,28** (max 40 v prvej dávke); ak istých < **12**, doplní do 12 fotkami ≥ **0,25**
     pod oddeľovač „Menej isté"; zvyšok (≥ 0,23) za „Zobraziť ďalšie (N)", po 40;
   - **viacjazyčný model**: prvých 40 bez oddeľovača (prahy pre neho zmerané nie sú), zvyšok ≥ 0,23 za „Zobraziť ďalšie".
7. `DescribedPage.lead` (`DescribedPlan.kt:62-66`): prázdna prvá dávka → „Nič isté som nenašiel." alebo pri presných
   zhodách „Podľa popisu som nič isté nenašiel." + „Zobraziť ďalšie (N)".
8. Riadok stavu (`DescriptionLogic.notice`, `DescriptionSearch.kt:96-121`; `SearchScreen.bindNotice`): poradie
   chýbajúci model → nepreložené slová (ak ich nespracoval ML; potlačené pri presných zhodách) → neúplný index (len ak chýba
   > max(20, 1 %) fotiek). Ťuk: stiahnuť model / ponuka ML / spracovať zvyšok.
9. Poradie na obrazovke: presné zhody zoskupené podľa dátumu (nastavenia), oddiel „Podobné podľa popisu" v poradí
   podobnosti bez delenia podľa dátumu (`SmartSearch.kt:127-139`).

### 2.2 Čo je viazané na starý model
| prvok | viazanosť |
|---|---|
| `CLIP_MIN_COS 0,23`, `SURE_COS 0,28`, `FILL_COS 0,25` | **úplne** – mierka B/32 (SigLIP 2: 0,0–0,17) |
| `FILL_TO 12`, `BATCH 40`, logika „isté / Menej isté / Zobraziť ďalšie", `lead` | nezávislé od modelu (počty a UI) – ponechať |
| `SkEnDict` + `sk_en.tsv` + `SkStemmer` + `knowsWord` + `keepsEnglish` | **úplne** (existuje len pre anglický text model) |
| `ClipMlModels`/`ClipMlEncoder`/`BertTokenizer`, pref `clip_ml`, `TASK_CLIP_ML`, `TextModel.MULTILINGUAL`, `DescriptionNotice.UnknownWords(offerMultilingual)` | **úplne** (projekcia do B/32 priestoru) |
| `cleanClipText` (zahadzuje diakritiku) | **úplne**; pre SigLIP 2 škodlivé |
| zhoda textu OCR/QR/mena, potlačenie CLIP pri mene osoby, filter viditeľnosti, top-N po filtri | nezávislé – ponechať |
| „X z N" pokrytie, `incompleteWorthTelling` | nezávislé – ponechať (N z povolených fotiek) |
| „Nájsť podobné" (`similarTo` bez prahu, top 60) | nezávislé od mierky; len z jedného priestoru |

### 2.3 Návrh plánu zobrazenia pre SigLIP 2 [O, opiera sa o ZMERANÉ prahy]
Z `results/prahy.txt` (sk dopyt): Caltech prah 0,089 → presnosť 0,60 / úplnosť 0,93 / ~24 výsledkov; 0,101 → 0,81 / 0,85 / ~13;
COCO 0,079 → 0,75 / 0,41 / ~40; 0,065 → 0,62 / 0,51 / ~75; 0,052 → 0,44 / 0,62 / ~160.
- isté = skóre ≥ **0,08** (odporúčanie benchmarku); max 40 v prvej dávke;
- „Menej isté": ak istých < 20, doplniť do **20** najlepších pod prahom (benchmark: „vždy ukázať aspoň top 20");
- predfilter (náhrada 0,23) ≈ **0,05** (COCO ~160 výsledkov, úplnosť 0,62) – za „Zobraziť ďalšie";
- čísla sú z Caltech/COCO, nie z fotiek z telefónu (vysledky.md kap. 5) → prahy dať do jednej konštanty modelu
  (`SearchModelSpec`), aby sa dali po skúške na telefóne zmeniť na jednom mieste.

### 2.4 Čo so SkEnDict a ClipMlModels [O]
- **Po prepnutí indexu na SigLIP 2 obe nepotrebné**: slovenčina 0,914 mAP priamo vs. 0,149 cez slovník (Caltech); ML text
  patrí do B/32 priestoru, s 768-rozmerným indexom ho nemožno použiť vôbec.
- **Počas prechodu a pre používateľa, ktorý nový model nestiahne**, sú stále potrebné (starý index). Teda zmazať ich až
  vtedy, keď appka starú cestu (B/32) už nepodporuje – návrh: o 1–2 vydania neskôr, alebo hneď, ak vedúci rozhodne,
  že nový model je povinný (kap. 7, otázky 1–2).
- SkEnDict by mohol prežiť ako zdroj **návrhov dopytov** (EN→SK nie je treba) – nevidím použitie, odporúčam zmazať
  (−60 kB assetu, −~450 riadkov kódu + 436 riadkov testu `SkEnDictTest`).
- ML model (540 MB) na disku: po prepnutí zmazať automaticky (je to dáta appky, prestaviteľné).

---------------------------------------------------------------------------------------------------------------------
## 3. Prechod zo starého indexu na nový

Spoločné pre všetky varianty [O]:
- **Hľadanie počas prepočtu**: skóre B/32 a SigLIP 2 sa nedajú miešať (iná mierka aj priestor). Odporúčam
  **„starý slúži, kým nový nedobehne, potom atómové prepnutie"** (vzor FaceReembedV2 – `K/faces/FaceReembedV2.kt:12-24`:
  v2 vektory bokom, prepnutie naraz). Kritérium prepnutia: nový index pokrýva povolené fotky s toleranciou
  `incompleteWorthTelling` (chýba ≤ max(20, 1 %)) **a** nový text model sa raz úspešne načítal a vrátil 768-rozmerný vektor.
  Alternatíva „hybrid" (každá fotka podľa toho, aký vektor má, dva text modely naraz, zlučovanie rôznych mierok)
  – neodporúčam: 2 text sessie (~254 + 278 MB), neoveriteľná kalibrácia, viac kódu.
- **Nové fotky počas prechodu**: starý `TASK_CLIP` ich ďalej indexuje do starého indexu (lacné, ~60 ms/fotku), aby
  ich hľadanie našlo; prepočet ich (najnovšie prvé) dá aj do nového.
- **Ak používateľ nový model nestiahne** (mobilné dáta, málo miesta, odmietne): ostáva 0.68 správanie bez obmedzenia;
  ponuka v Nastaveniach/riadku stavu; automatický beh sťahuje len na Wi-Fi (dnešné `ClipModelPolicy`) a len ak vedúci
  povolí automatické sťahovanie novej verzie (otázka 3). Pred sťahovaním kontrola voľného miesta.
- **Prerušenie denným limitom / Zastaviť / batériou**: prepočet je pokračovateľný z DB (riadok = hotová fotka, vzor
  `ClipUprightRedo`/`ClipIndexer`); stav prechodu sa **odvodzuje z DB** (počet nových vektorov ∩ povolené), nie z prefs.
- **Nová inštalácia / nikdy nepoužité hľadanie predmetov**: rovno nový model, starý sa nesťahuje nikdy.
- **Návrat na staršiu verziu**: bežný používateľ nemôže nainštalovať nižší versionCode bez odinštalovania (to zmaže
  dáta appky) – [O, neoverené v dokumentácii v tejto úlohe]. `AppUpdater` ponúka len vyšší versionCode
  (`K/helpers/AppUpdater.kt:65`). Skúšobná kópia je iný balík (`sk.havrila.galeria.debug`) s vlastnými dátami.
  Pre súbory teda: (a) po downgrade cez odinštalovanie nie je čo riešiť; (b) jediná reálna cesta je ladiaca inštalácia
  s `adb install -d` – vtedy V1 je bezpečný (stará appka novú DB ignoruje a starú clip.db nájde, ak ešte nebola zmazaná,
  inak indexuje nanovo), V2 závisí od nepotvrdeného správania Room pri downgrade (zistenie 3). `DbVersionGuard`
  (`K/safety/DbVersionGuard.kt:27-32`) clip DB nestráži – a nemá (prestaviteľná).

### 3.1 Variant V1 – nová Room DB vedľa starej (odporúčaný)
Nová DB (napr. `search.db`, trieda `SearchIndexDatabase` v1, tabuľka `vec_index(path PK, embedding BLOB fp16, indexed_at,
model_id TEXT)`), exportovaná schéma `app/schemas/<trieda>/1.json`. clip.db ostáva nedotknutá až do prepnutia; potom
`context.deleteDatabase("clip.db")` (prestaviteľná – povolené).
- Dotknuté súbory: nový `K/clip2/` (Models, Encoder, Tokenizer, Database/Dao/Entity, Indexer, Transition), `ClipSearch.kt`
  (výber aktívneho indexu), `DescriptionSearch.kt`, `DescribedPlan.kt`, `SmartSearch.kt:34,169`, `SimilarPhotos.kt:26`,
  `IndexingService.kt` (7 zoznamov úloh + `autoTasks`/`allTasks`/`runX`), `IndexOrder.kt:13`, `ProcessingPolicy.kt`,
  `ClipModelPolicy.kt`, `PendingCounter.kt:46`, `IndexStatus.kt:119-164,237`, `SettingsActivity.kt` (riadky CLIP/ML),
  `SearchScreen.kt` (notice, sťahovanie), `MainActivity.kt` (stav – po E1a karta Viac), `RecycleBinRules.kt:22`,
  `family/PhotoBundle.kt`, `BundleBuilder.kt`, `BundleApplier.kt`, `BundleRules.kt` (komentár), texty, `app/schemas/…`,
  `.github/workflows/room-schemas.yml` (netreba meniť – berie všetky schémy).
- Riziká: dočasne dve DB a dve cesty kódu (viac testov); denné upratanie a PendingCounter musia vedieť o oboch;
  špička disku (kap. 3.4).
- Železné pravidlá: zoznam fotiek cez `IndexScope`/`Visibility` (ten istý ako dnes) ✔; nič trvalo na pozadí – prepočet
  je úloha IndexingService (foreground s oznámením, dá sa zastaviť, len pri nabíjaní automaticky) ✔; people/faces/extras/
  family.db bez zmeny schémy (family.db len nový riadok v meta) ✔; nič do cloudu (zálohy nezahrnú novú DB) ✔.

### 3.2 Variant V2 – nová verzia clip.db s migráciou
- V2a „migrácia vyprázdni index" (1 → 2, `DELETE`/nová tabuľka 768): **hľadanie počas prepočtu nefunguje** (starý index
  je preč) → nespĺňa požiadavku. Jednoduché, ale 1,2–2,7 h CPU + čakanie na nabíjačku = dni bez hľadania.
- V2b „migrácia pridá tabuľku" (1 → 2 `CREATE TABLE clip_index_v2`, stará ostáva; po prepnutí 2 → 3 `DROP TABLE clip_index`):
  hľadanie funguje. Exportovať `2.json`, `3.json`; `ClipDatabase.entities` obe entity.
- Dotknuté súbory: ako V1, ale namiesto novej DB `ClipDatabase.kt` (verzia, `addMigrations`), `ClipEntity` + nová entita,
  `ClipDao`, `app/schemas/org.fossify.gallery.clip.ClipDatabase/{2,3}.json`.
- Riziká: `fallbackToDestructiveMigration()` (`ClipDatabase.kt:21`) – chyba migrácie = tichý wipe oboch tabuliek;
  downgrade neoverený; dve verzie schémy v dvoch vydaniach (3 musí prísť v ďalšom vydaní); denné upratanie
  (`IndexStatus.kt:237`) iná tabuľka v tej istej DB.
- Železné pravidlá: rovnako ✔ (clip.db nie je nenahraditeľná; migrácia tu nie je povinnosť, ale je to čistejšie).

### 3.3 Variant V3 – súbor mimo Room
Napr. `filesDir/clip2/index.bin` (hlavička: model_id, rozmer, počet; záznamy fp16) + zoznam ciest, alebo `SQLiteOpenHelper`
ako `FaceV2Staging` (`K/faces/FaceV2Staging.kt:8-12`: „obyčajný SQLiteOpenHelper, dáta sa dajú kedykoľvek prestavať").
- Výhody: rýchle načítanie celého indexu do jedného poľa (mmap), menej pamäte pri hľadaní; žiadna schéma Room.
- Dotknuté súbory: ako V1, ale namiesto Room vlastný zapisovač/čítač; `IndexStatus.cleanupIndexes` (berie `RoomDatabase`,
  `IndexStatus.kt:201-206`) treba rozšíriť o iný typ cieľa; `BundleApplier`/`Builder` vlastné API.
- Riziká: vlastná odolnosť voči pádu uprostred zápisu (atómové premenovanie, žurnál), vlastné súbežné čítanie/zápis
  (indexer píše, hľadanie číta), menej testovateľné bez Androidu; pri SQLiteOpenHelper chýba kontrola schémy v CI.
- Železné pravidlá ✔ (rovnako ako V1).

### 3.4 Kedy zmazať starý model a index [O]
- Špička disku počas prechodu: starý B/32 351,6 + 254,2 MB (+ ML 540 MB, ak ho používateľ má) + nový 61 + 278 MB +
  tokenizér (kompaktný, veľkosť rieši iný agent; plný JSON 34 MB) + indexy 41 + 31 MB ≈ **1,0 GB (bez ML) – 1,55 GB (s ML)**.
- Poradie mazania po prepnutí (v jednom kroku „upratanie starého hľadania", idempotentne, pri ďalšom štarte appky alebo
  hneď po prepnutí): `filesDir/clip_ml/*` → `filesDir/clip/*.onnx` → `deleteDatabase("clip.db")` →
  `filesDir/clip_upright_todo.txt` + kľúče `clip_upright_*`, `clip_ml` v `galeria_faces`.
- Ak je málo miesta už pri sťahovaní: možnosť „zmazať najprv viacjazyčný model" (540 MB) – ponuka, nie automaticky
  (počas prechodu zlepšuje slovenské hľadanie v starom indexe, mAP 0,41 vs 0,15).
- Zmazanie nesmie zasiahnuť `filesDir` koreň (Kôš) – mazať len menované súbory/priečinky, vzor `RecycleBinRules.isInsideBin`.

### 3.5 Odporúčanie
**V1** (nová Room DB s exportovanou schémou a stĺpcom `model_id`, starý index slúži do atómového prepnutia, stav
odvodený z DB). Dôvody: spĺňa „hľadanie funguje počas prepočtu", chyba v novej ceste nezničí starý index, schéma je
strážená CI (room-schemas.yml), model_id pri vektore rieši zmiešanie z rodiny natrvalo, a po prepnutí sa stará DB
zmaže jedným volaním. V3 zvážiť len ak meranie na telefóne ukáže, že načítanie 20 000 × 768 cez Room do pamäte je
pomalé (dnes neoverené; benchmark meral len násobenie 9 ms).

---------------------------------------------------------------------------------------------------------------------
## 4. Čas a poradie spracovania

### 4.1 Kde sa určuje poradie a limit [K]
- Pevné poradie ťažkých úloh: `IndexOrder.HEAVY` (`IndexOrder.kt:13`), reťaz `heavyChain` (`:21`), spúšťanie
  `IndexingService.launch` (`:408-422`) + `TaskChain`; najviac 1 ťažká naraz `HeavyGate`.
- Výber úloh: `autoTasks` (`:208-234`), `allTasks` (`:236-252`), pravidlá `applyPolicy` (`:262-300`) →
  `ProcessingPolicy.decide` (`ProcessingPolicy.kt:45-62`); dávka `PendingCounter`.
- Poradie fotiek v rámci úlohy: MediaStore `IndexOrder.NEWEST_FIRST` (`ClipIndexer.kt:189`).
- Denný limit: `onTimeout` (`IndexingService.kt:879-897`, dataSync ~6 h/24 h na Android 15+ podľa komentára v kóde),
  `onForegroundDenied` (`:902-912`), pokračovanie `autoScanIfStale` (`:1116-1130`), oznámenie `IndexLimitNotice`
  s textom podľa `ProcessingPolicy.Interruption.limitResume`.

### 4.2 Návrh zaradenia prepočtu [O]
- Nová úloha (napr. `TASK_CLIP_UPGRADE = "clipup"`) ako ťažká, **za `ocr`**: `HEAVY = facev2, faces, reembed, facemeta, clip, ocr, clipup`.
  Tváre a text tak nikdy nečakajú na hodiny prepočtu; `clip` (nové fotky do starého indexu) ostáva rýchly.
- `ProcessingPolicy`: nový `Indexer.CLIP_UPGRADE`; pravidlo **Ľahký profil → SKIP_PROFILE** (pred vetvou nabíjania!),
  automaticky len pri nabíjaní (ako FACE_V2), ručne vždy; sledovať batériu (`needsWatching`) – odpojenie nabíjačky ho
  zastaví (len automatický beh). `resumesOnBattery` → false ⇒ oznámenie limitu povie „pokračuje sa pri nabíjaní".
- Čas: 0,2–0,45 s/fotku (ODHAD benchmarku) × 20 000 = 1,2–2,7 h CPU ⇒ 1–3 nabíjania (s tvárami a OCR v tom istom 6 h okne).
- **Novšie fotky prvé**: áno (NEWEST_FIRST) – nemení výsledok prepnutia (prepína sa až na konci), ale ak vedúci zvolí
  hybrid alebo prepnutie pri čiastočnom pokrytí (otázka 5), novšie fotky sú tie, ktoré ľudia hľadajú najčastejšie [O].
- `FamilyInbox` a `IndexScope.keepAllowed` použiť rovnako ako `ClipIndexer.kt:70-74`.

### 4.3 Pravdivý stav „Prepočítavam knižnicu pre presnejšie hľadanie: X z N" [O]
- X = počet riadkov nového indexu ∩ povolené fotky (`IndexStatus.allowedPhotos`), N = počet povolených fotiek – nie
  `done/total` jedného behu (dnes `ClipIndexer.kt:78,100-103` po prerušení začína „0 z ostatku").
  Indexer posiela `onProgress(phase, X0 + done, N)`, kde X0 = už hotové.
- Miesta: oznámenie (`IndexingService.describe` – formát `nt_progress` „%1$s: %2$d z %3$d (%4$d %%)" + ETA), riadok
  v Nastaveniach (vzor `tb_face_v2_running`), riadok stavu v hľadaní (nový `DescriptionNotice`), riadok Spracovanie
  knižnice (Domov → po E1a karta Viac).
- Text nesmie sľubovať čas, ktorý nevieme (`IndexProgress.remainingMs` počíta z reálneho tempa – to je v poriadku).

---------------------------------------------------------------------------------------------------------------------
## 5. Závislosti na prestavbe 0.69.0 – zrážky súborov

Zo zadaní `zadania69/nove/` [K čítaním zadaní]:
| súbor | E2a | E1a | línia hľadania | zrážka |
|---|---|---|---|---|
| `K/activities/SettingsActivity.kt` (setupIndexOverview, setupClip, setupClipMl, confirmClipDownloadOnMetered, Vymazať cache) | krok 2 prerába všetky tieto riadky cez `IndexStartFlow` | krok 1 len úvodná stránka | mení texty a stav riadkov CLIP/ML, sťahovanie | **áno, priama** |
| `K/activities/SearchScreen.kt` (`downloadClip`, `confirmOnMetered`) | krok 2 zlučuje otázku na dáta, podpis `downloadClip` ostáva | smie len volať | nová veľkosť, nová úloha, nová správa o prepočte | **áno** |
| nový `K/helpers/IndexStartFlow.kt` | zakladá (druh štartu × model × sieť × profil, veľkosti `a3_clip_size_*`) | krok 3 zapája | „chýba model" musí poznať nový model a jeho veľkosť | **áno (logická)** |
| `K/activities/MainActivity.kt` (`refreshHomeStatus`, `homeClipModelMissing`) | nie | krok 1 presúva do karty Viac, krok 3 zapája IndexStartFlow | nový stav prechodu na riadku | **áno** |
| `K/services/IndexingService.kt` | len čítanie/odkazy (`IS:193, 239, 244-250`), zmenu zakazuje | zmenu zakazuje (e1a-3:116) | 7 zoznamov úloh, nové runX | nie súbežne – ale línia hľadania mení kód, na ktorý IndexStartFlow odkazuje |
| `res/values/strings*.xml`, `values-sk/*` | krok 3 r. 24 odstraňuje „CLIP" z textov (`clip_title`, `indexing_clip`, `clip_running`…), `SlovakTextsTest` začne zakazovať „CLIP" | nové len `strings_e1a.xml` | mení tie isté texty (veľkosti, ML) | **áno** |
| `T/ui/FunctionMap.kt` (rel-0.69 riadky 139-145, 214-224, 255-260: Domov r. 33b, prehľad, S13, S14) | upravuje (účinok „najprv dialóg") | upravuje (presun) | mení účinky riadkov CLIP/ML | **áno** |
| `T/ui/*SmokeTest` (reflexia na `homeClipModelMissing`) | | prepisuje | | áno |
| `app/src/main/assets/gallery.html` | r. 22-23 len slová | | netreba | nie |
| `K/helpers/SmartSearch.kt`, `K/clip/*`, `ProcessingPolicy.kt`, `IndexOrder.kt`, `family/*` | nie (family/* E1a zakazuje) | nie | áno | nie |

Záver pre poradie [O]: línia hľadania má **začať až po zlúčení E2a a E1a kroku 3** (celé 0.69.0). Súbežne bez zrážky
sa dá robiť len jadro bez UI: `K/clip2/*` (enkodér, tokenizér, predspracovanie, DB, prepočet), `DescribedPlan`/
`DescriptionSearch` prahy, `ProcessingPolicy`/`IndexOrder`, `family/*`, `RecycleBinRules` + ich testy. UI časť
(Settings, SearchScreen, IndexStartFlow, karta Viac, texty, FunctionMap) až na strome po 0.69.0.

---------------------------------------------------------------------------------------------------------------------
## 6. Testy

### 6.1 Čo dnes kryje clip/ [K]
| test | riadkov | čo kryje |
|---|---|---|
| `T/clip/DescriptionSearchTest.kt` | 131 | modelOrder, rank, select, coverage, inScope, similarTo, notice |
| `T/clip/DescribedPlanTest.kt` | 100 | isté/doplnenie/dávky, page, lead |
| `T/clip/SkEnDictTest.kt` | 436 | preklad, frázy, diakritika, keepsEnglish |
| `T/clip/SkStemmerTest.kt` | 77 | kandidáti stemmera |
| `T/clip/ModelChecksumTest.kt` | 27 | hex, zhoda SHA-256 |
| `T/clip/ClipUprightRedoTest.kt` | 41 | select, remaining |
| `T/helpers/SmartSearchResultTest.kt` | 166 | splitForGrid, compose, notice |
| `T/helpers/ClipModelPolicyTest.kt` | 37 | autoClip, modelDownloadOk, autoRestoreMl |
| `T/helpers/IndexOrderTest.kt` | 58 | poradie ťažkých |
| `T/helpers/IndexStatusSummaryTest.kt` | 30 | summary/clipRow |
| `T/helpers/ProcessingPolicyTest.kt` (riadky 187-295) | – | clip/clipml v limite, autoCovers |
| `T/helpers/TaskChainTest.kt`, `T/helpers/RecycleBinRulesTest.kt:56-58` | – | reťaz, ochrana `clip/` |
| `T/family/BundleRulesTest.kt`, `T/family/PhotoBundleTest.kt:25,94` | – | CLIP id v balíku |
| `T/conventions/IndexingFailRunTest.kt:32` | – | `runClip`/`runClipMl`/`skipMetered` volajú `fail` |
| `T/texty/ModelSizeTextsTest.kt` | – | jednotná veľkosť ML modelu v textoch |
| **nekryté** | | `ClipEncoder` (predspracovanie, tokenizácia, l2, toBytes), `ClipTokenizer`, `BertTokenizer`, `ClipIndexer`, `ClipSearch`, `ModelDownload`, `ClipModels` (žiadny test – Android/ORT) |

### 6.2 Nové testy (čisté JVM, bez telefónu) [O]
1. **Predspracovanie obrazu**: vyčleniť `pixelsToTensor(IntArray ARGB, w, h)` (bez `Bitmap`) a `squashIndex` – test na
   známych pixeloch (0 → −1, 255 → +1, poradie CHW, R/G/B), rozmer 3×224×224; zlatý tenzor z Pythonu pre 1–2 malé
   obrázky (bikubicky vs. bilineárne – tolerancia, ktorú stanoví agent runtime).
2. **Úprava textu**: canonicalize (malé písmená, interpunkcia preč, medzery zlúčené, **diakritika ostáva**), tabuľka
   ~30 dopytov (ľ, ä, ô, ŕ, úvodzovky „", spojovníky, čísla, emoji).
3. **Tokenizér**: zhoda id s `tokenizers` na ~1 000 dopytoch (súbor očakávaní vyrobený v Pythone, v teste len porovnanie);
   `<eos>`=1 na konci, `<pad>`=0, dĺžka 64, orez dlhého dopytu, byte-fallback pre neznámy znak.
4. **fp16 konverzia**: tam a späť, ±0, subnormálne, max chyba < 1e-3 pre |x| ≤ 1; L2 po návrate ≈ 1.
5. **Prahy a plán**: `DescribedPlan.of` pre SigLIP 2 (isté ≥ prah, doplnenie do 20, dávky 40, predfilter); kontrola, že
   žiadny prah B/32 sa neuplatní na SigLIP skóre (regresia na zistenie 1).
6. **Výber modelu/stav prechodu**: čistá funkcia `activeIndex(oldModel, oldRows, newModel, newCoverage, allowed, textOk)`
   → OLD / TRANSITION / NEW / NONE; tolerancia pokrytia; nová inštalácia → NEW; bez nového modelu → OLD navždy.
7. **Prechod a upratanie**: plán mazania (zoznam súborov/DB/kľúčov) idempotentný, nikdy nie koreň `filesDir`, nikdy
   people/faces/extras/family.db (test proti `DbFiles.PROTECTED`).
8. **Rozmer vektora**: `rank`/`similarTo` odmietne zmiešanie 512 a 768 (dnes ticho porovná prvých 512).
9. **ProcessingPolicy**: nový druh – Ľahký profil SKIP aj pri nabíjaní; auto len pri nabíjaní; ručne RUN;
   `limitResume` → AT_CHARGING; `IndexOrder` – prepočet za OCR.
10. **Rodina**: nové `CLIP_MODEL_ID`; staré id sa neprevezme; `canSendClip` s novým meta kľúčom aj pri starom
    `f4_clip_model = clip-vit-b32-openai-512` (regresia na zistenie 2); dĺžka 768×2.
11. **RecycleBinRules**: nový priečinok modelu v `APP_DATA`.
12. **Konvencie**: `IndexingFailRunTest` rozšíriť o novú `runX`; zoznamy úloh v IndexingService úplné (statický test:
    každý `TASK_*` je v `stopTask`, `kindOf`, `isTaskRunning`, `runningTasks`, `AUTO_COVERED` alebo výslovne vynechaný).
13. **Texty**: `ModelSizeTextsTest` aj pre nový model; po 0.69 `SlovakTextsTest` bez „CLIP".
14. **Room schéma** (V1/V2): exportovaná schéma v `app/schemas` (CI room-schemas.yml); pri V2 migračný test
    (`androidTest`, `MigrationTestHelper` ako `FacesMigrationTest`) – beží len na emulátore.
15. **Dymové (-Pui)**: SearchActivity s falošným indexom (Robolectric bez ORT) – stav „prepočet X z N" v riadku stavu;
    Nastavenia – riadok hľadania predmetov v stavoch OLD/TRANSITION/NEW.

Na telefóne aj tak ostane: rýchlosť a pamäť ORT 1.20 + MatMulNBits na Snapdragon 8 Elite, skutočné prahy na fotkách
z telefónu, čas načítania indexu, správanie pri dennom limite.

---------------------------------------------------------------------------------------------------------------------
## 7. Otázky pre vedúceho
1. Je nový model povinný (staré hľadanie sa o X vydaní odstráni), alebo B/32 ostáva natrvalo pre tých, čo nový model
   nestiahnu? Od toho závisí, kedy zmazať SkEnDict, ML model, `assets/clip` a starú cestu kódu.
2. Prepnúť až pri úplnom pokrytí (odporúčam), alebo skôr (napr. 80 % + najnovšie fotky) s rizikom, že staré fotky
   chvíľu nenájde?
3. Smie automatický beh na Wi-Fi sám stiahnuť nový model (~340–375 MB), keď používateľ hľadanie predmetov už používa?
   Alebo len ponuka (riadok stavu / Nastavenia / jednorazové oznámenie)?
4. Zmazať starý model a index hneď po prepnutí, alebo počkať (napr. 7 dní / ďalšie spustenie) pre prípad problému?
   A viacjazyčný model zmazať automaticky?
5. Prepočet automaticky len pri nabíjaní (návrh) – aj v Plnom profile bez voľby „Nové fotky hneď…"?
6. Variant úložiska: V1 (nová Room DB, odporúčam), V2b, alebo V3?
7. Rodina: po prepnutí posielať len nové vektory a staré id zahadzovať? Čo ak je jeden telefón v rodine na 0.68 –
   oba si budú CLIP počítať sami (bez straty, len práca navyše). Súhlas?
8. Prahy z Caltech/COCO (isté ≥ 0,08, doplniť do 20) prijať ako východisko s tým, že sa doladia po skúške Lukáša?
9. Kde má byť tokenizér: v APK (veľkosť po skomprimovaní?) alebo sťahovaný s modelom (odporúčam)?
10. Začať jadro (bez UI) súbežne s 0.69 a UI až po zlúčení 0.69.0 (kap. 5) – súhlas?

---------------------------------------------------------------------------------------------------------------------
## 8. Čo som neoveril
- Či `RoomDatabase.Builder.fallbackToDestructiveMigration()` (bez parametra, Room 2.8.4) pokrýva aj downgrade –
  dokumentácia to nehovorí, zdroják som nečítal (android.googlesource.com v tejto relácii nedostupný, GitHub repo androidx
  nepripojené); bajtkód som nerozbaľoval (zadanie: len čítanie).
- Že Android nedovolí bežne nainštalovať nižší versionCode bez odinštalovania – len z pamäti, nie z dokumentácie.
- Že bilineárne `Bitmap.createScaledBitmap` dá s SigLIP 2 rovnakú kvalitu ako bikubické squash z benchmarku.
- Či ONNX modely SigLIP 2 majú presne mená `image`/`text`/`embedding` – preberám z vysledky.md, model som neotváral.
- Pamäť/čas načítania 20 000 × 768 z Room na telefóne; limit haldy Xiaomi 15.
- Skutočná veľkosť kompaktného tokenizéra (iný agent).
- Čísla riadkov po zlúčení 0.69 (E0′ už posunula MainActivity o 37 a SettingsActivity o 6 riadkov; E2a/E1a ďalej).
- Prahy na fotkách z telefónu; časy 0,2–0,45 s/fotku sú ODHAD benchmarku.

---------------------------------------------------------------------------------------------------------------------
## 9. Príkazy na zopakovanie (len čítanie)
```
cd /home/user/gallery
git rev-parse HEAD                                    # 796bd5fdc…
wc -l app/src/main/kotlin/org/fossify/gallery/clip/*.kt
grep -rn --include=*.kt -E "ClipSearch|ClipIndexer|ClipModels|ClipMlModels|ClipDatabase|ClipDao|ClipEncoder|DescriptionLogic|DescribedPlan|SimilarPhotos|SkEnDict|ClipUprightRedo|clip_ml|CLIP_MIN_COS|FamilyInbox.CLIP|TASK_CLIP" app/src/main | grep -v /clip/
grep -n "CLIP_MIN_COS" app/src/main/kotlin/org/fossify/gallery/helpers/SmartSearch.kt
sed -n 41,51p app/src/main/kotlin/org/fossify/gallery/clip/DescribedPlan.kt
sed -n 43,65p app/src/main/kotlin/org/fossify/gallery/family/PhotoBundle.kt
sed -n 205,255p app/src/main/kotlin/org/fossify/gallery/family/BundleApplier.kt
grep -n "fallbackToDestructiveMigration" app/src/main/kotlin/org/fossify/gallery/clip/ClipDatabase.kt
sed -n 45,62p app/src/main/kotlin/org/fossify/gallery/helpers/ProcessingPolicy.kt
grep -n "sharedpref" app/src/main/res/xml/data_extraction_rules.xml
grep -n "APP_DATA" app/src/main/kotlin/org/fossify/gallery/helpers/RecycleBinRules.kt
grep -n "largeHeap" app/src/main/AndroidManifest.xml      # nič
grep -n -i "hľadať\|search" app/src/main/assets/gallery.html | head
git show rel-0.69:app/src/test/kotlin/org/fossify/gallery/ui/FunctionMap.kt | grep -n -i clip
grep -n -i "clip\|IndexStartFlow\|SearchScreen" <scratchpad>/zadania69/nove/*.md
```
Vyrobený súbor: len táto správa (SHA-256 v štruktúrovanom výsledku – súbor nemôže niesť vlastný odtlačok).
