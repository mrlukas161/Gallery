# Návrh línie H2 – presnejšie hľadanie predmetov (SigLIP 2)

Dátum 2026-12-08, architekt. Pre vedúceho vývoja ako podklad na zadania programátorom.
Strom appky: `/home/user/gallery` @ 796bd5fdc (0.68.0). V repozitári sa nič nemenilo.

Podklady (všetky prečítané celé):
- `diag/benchmark/vysledky.md` (meranie, východisko),
- `diag/siglip2/runtime/sprava.md` (ORT 1.20, výroba súborov, orezanie textu),
- `diag/siglip2/tokenizer/sprava.md` + prototyp (`wt69/h2proto`, `tokenizer/prototyp.diff`),
- `diag/siglip2/hosting/sprava.md` + `navrh/models-release.yml`, `navrh/NOTICE.txt`,
- `diag/siglip2/kod/sprava.md` (mapa kódu so súbor:riadok),
- zadania 0.69 v `scratchpad/zadania69/` (SPOLOCNE, e0, e1a-1..3, e2a-1..3, `nove/rozhodnutia-ui.md`).

Značky: **[Z]** zmerané (prieskum alebo architekt), **[Z-A]** zmerané/overené architektom pri písaní tohto návrhu
(príkazy v `diag/siglip2/architekt/sprava.md`), **[D]** prečítané v dokumentácii/zdrojákoch (odkaz je v správe prieskumu),
**[K]** prečítané v kóde 796bd5fdc, **[O]** odhad alebo názor. Cesty `K/` = `app/src/main/kotlin/org/fossify/gallery/`.

---------------------------------------------------------------------------------------------------------------------
## 0. Zhrnutie

- **Verdikt: ÁNO S PODMIENKOU.** Závislosti sa nemenia (onnxruntime-android 1.20.0 vie všetko, čo treba). Bez telefónu
  je overené všetko okrem rýchlosti, pamäte a numerickej zhody na ARM. Podmienka: appka musí mať zabudovanú samokontrolu,
  automatický návrat k starému hľadaniu a lokálnu diagnostiku (kap. 5). Starý index sa nesmie dotknúť, kým nový neprejde
  kontrolou a nepokryje knižnicu (kap. 3). Druhá podmienka je mimo kódu: rozhodnúť, kde budú súbory uložené (rozhodnutie R1).
- **Do telefónu idú 3 súbory, spolu 284,6 MB** (dnes 606 MB pre B/32): obraz 4-bit 61,1 MB, text 4-bit s orezaným
  slovníkom 218,0 MB a tokenizér 5,5 MB. Všetky sa vyrábajú deterministicky skriptami z prieskumov.
- **Kvalita [Z]:** mAP Caltech sk **0,912** s telefónnymi súbormi na ORT 1.20 (dnes appka 0,149).
  COCO sk 0,596 (dnes 0,334) je zmerané len s komprimovaným textom a obrazom fp32 na ORT 1.29. Obraz w4 na COCO
  nikto nezmeral.
- **Prechod:** nová Room databáza `search.db` vedľa `clip.db`. Starý index slúži hľadaniu, kým nový nedobehne.
  Potom sa naraz prepne a starý model aj index sa zmažú. Prepočet beží automaticky len pri nabíjaní, za OCR,
  v Ľahkom profile vôbec nie.
- **Línia má 9 krokov.** Kroky H2-1 až H2-7 sú jadro bez UI a dajú sa robiť súbežne s 0.69. Krok H2-8 (UI a texty)
  ide až na strom po zlúčení celej 0.69.0. Krok H2-0 (súbory a hosting) čaká na rozhodnutie R1.
- **Dve integračné chyby, ktoré prieskumy každý zvlášť neodhalili, sú vyriešené a overené [Z-A]:**
  1. Tokenizér (`siglip2_tok_mid.bin`, 178 325 id) a orezaný model (`model_q8row_trim.onnx`, 178 405 riadkov) majú
     **rozdielne číslovanie**. Správny súbor tokenizéra je `siglip2_tok_rt.bin`, postavený na zozname id orezaného modelu.
     Overené: 9 986 reťazcov, 0 nezhôd s `token_old2new.i32`.
  2. Hosting počíta s neorezaným textom (278 MB, 3 časti), runtime odporúča orezaný (218 MB). Návrh preberá orezaný.
     Časti pre záložný zdroj sú prepočítané (kap. 2.1).

---------------------------------------------------------------------------------------------------------------------
## 1. Verdikt: ÁNO S PODMIENKOU

### 1.1 Čo je overené bez telefónu (dôkazy)

| tvrdenie | dôkaz | zdroj |
|---|---|---|
| Knižnica appky (AAR 1.20.0) vie 4-bitový MatMulNBits | arm64 `libonnxruntime.so` je plné zostavenie (nie minimal), jadrá `MatMulNBits<float>`, `<MLFloat16>` | [Z] runtime §1 |
| Oba súbory sa na 1.20.0 načítajú a dávajú správne výsledky | Python 1.20.0 aj Java JAR 1.20.0 (ten istý commit `c4fb724e81` ako AAR) so SessionOptions z `OrtOptions.kt`; zhoda s 1.29: 1−kos ≤ 1,8e-7; mAP sk 0,9124 | [Z] runtime §3, §4 |
| Závislosť sa nemení | `app/build.gradle.kts:249` `onnxruntime-android:1.20.0`; žiadny nový operátor mimo AAR | [K] + [Z] |
| Tokenizér v Kotline bez knižnice zodpovedá referencii | 9 572 reťazcov, 0 nezhôd; celé kódové body pre `lower` (JDK 21) | [Z] tokenizer §4 |
| Orezanie textu je bezstratové | všetkých 1 112 064 kódových bodov × 4 tvary, 0 nenamapovaných; 3 608 vektorov bitovo zhodných | [Z] runtime §6 |
| Tokenizér s mapou id sedí na orezaný model | `siglip2_tok_rt.bin` (modelIds = 178 405 id z `token_old2new.i32`): 3 164 + 9 986 reťazcov, 0 nezhôd, 0 nenamapovaných | **[Z-A]** |
| Výroba súborov je opakovateľná | 3 behy v čistom venv, bajtovo zhodné; 15 s, 3,4 GB RAM | [Z] runtime §5 |
| Uloženie vektorov vo fp16 nemení výsledky | mAP sk 0,9124 → 0,9124; najväčší rozdiel skóre 4,7e-5; najväčší rozdiel AP dopytu 2,4e-5 | **[Z-A]** `architekt/out/fp16_thresholds.json` |
| Pamäť textu nevybuchne rozbalením tabuľky | tabuľka ostáva int8, orezaný text: VmHWM 413 MB, trvalo 317 MB (z toho JVM ~54 MB) | [Z] runtime §4 (JVM na Linuxe) |
| Hosting zvládne pokračovanie sťahovania | prílohy vydania aj raw.githubusercontent.com vracajú 206 na Range | [Z] hosting §2 |

### 1.2 Čo overené nie je a prečo to nebráni
- Rýchlosť na Snapdragon 8 Elite [O: 0,2–0,45 s na fotku], RSS pod ART, numerická zhoda ARM proti x86, ICU Androidu 16.
  Rieši to samokontrola pri prvom spustení (zlaté vektory, prah kos ≥ 0,999), meranie v appke a návrat k starému hľadaniu.
  Starý index sa až do prepnutia nemení, takže zlyhanie nového modelu nezhorší dnešný stav (kap. 3, 5).
- Hosting: Actions sú vypnuté (úloha #11), workflow vydania nebol spustený a vytvorenie vydania nie je overené.
  Bez rozhodnutia R1 nie je odkiaľ sťahovať. Preto „s podmienkou".

### 1.3 Prečo nie „áno" bez podmienky
- Pri rýchlosti je 2× neistota (0,2–0,45 s na fotku je odhad) a na telefóne sa nedá vopred zmerať.
- Prahy sú z Caltech/COCO, nie z fotiek z telefónu (vysledky.md kap. 5).
- Natívny pád ORT (SIGSEGV, OOM killer) sa nedá zachytiť v `try/catch`. Treba značku „načítavam" v súbore (kap. 5.3).

---------------------------------------------------------------------------------------------------------------------
## 2. Cieľový stav

### 2.1 Súbory modelu

| súbor v telefóne (`filesDir/clip2/`) | zdroj (vyrobený) | bajty | SHA-256 |
|---|---|---|---|
| `visual.onnx` | `runtime/make/out_run1/visual/model_w4.onnx` | 61 139 871 | `043e6c6fa5b0989694c60166dfef236bacb5990c0afaa70b55e3d669e44c5f02` |
| `textual.onnx` | `runtime/make/out_run1/textual/model_q8row_trim.onnx` | 217 971 640 | `ea425c4995c38da4036f242ce7c0f7d1eb870a372a115476499f44281eec4cda` |
| `tokenizer.sgtk` | `architekt/out/siglip2_tok_rt.bin` (SGTK v1 + modelIds) | 5 521 328 | `d04589ed00a758884c07f11acc9cf28e8c0107cbf5e0f622e1ee5546f5974711` |
| spolu | | **284 632 839 (≈ 285 MB)** | |

- **Pôvod:** váhy `immich-app/ViT-B-16-SigLIP2__webli` @ `5f3fc29104ebcf51e9d893af57604badd51a3ea6`
  (visual `fee10c72…`, textual `fc9991b4…`, tokenizer.json `220c63d4…`).
  - Obraz a text: `runtime/make/make_phone_models.py --trim` + `requirements.txt` (onnxruntime 1.29.0, onnx 1.23.2, …).
  - Tokenizér: `tokenizer/skripty/build_tok.py tokenizer.json siglip2_tok_rt.bin --model-ids <id s o2n ≥ 0>`.
    Zoznam id `architekt/out/runtime_kept_ids.i32` je odvodený z `token_old2new.i32` a overený [Z-A].
- **Nepoužiť:**
  - `tokenizer/out/siglip2_tok_mid.bin`: iné číslovanie, 178 325 id. Všetkých 178 325 je podmnožinou 178 405 [Z-A],
    ale indexy sa líšia.
  - `model_w8.onnx`: na 1.20 nebeží [Z].
  - Dynamická int8 kvantizácia: slovenčina padá na 0,29–0,43 [Z].
- **Vstupy a výstupy [Z runtime §2]:**
  - obraz: `image` FLOAT [1,3,224,224] → `embedding` [1,768],
  - text: `text` INT32 [1,64] → `embedding` [1,768].
  - Kód ich má hľadať podľa mena a overiť tvar. Dnešný `ClipEncoder` berie prvý vstup podľa poradia [K].
- **Na záložný zdroj (raw, súbor < 100 MiB) sa text delí na 3 časti [Z-A]:**
  - 95 000 000 B `6c1aff8ef529abd4a86512120fb94e03d031f2210cabdcce0192e0e27553d0af`,
  - 95 000 000 B `1f3f91f49e9d9cd24b7d0d1e15e2ace371ca147d099aa579f213a70fe75726cf`,
  - 27 971 640 B `40e3ff4cd778b064423cc7267423ecc9ac1a5817c209904df6b10ba0c8348890`,
  - spojením vznikne `ea425c49…`.
  - Obraz aj tokenizér idú v jednom kuse.
  - Časti neorezaného textu z hostingu (`b622c259…`, `779b8e84…`, `e7ec9dbc…`) pre orezaný text NEPLATIA.
- **Odkiaľ:** pozri rozhodnutie R1. Návrh hostingu: nemenné vydanie `siglip2-models-v1` v `mrlukas161/Gallery`,
  záloha raw z vetvy `models/siglip2-v1` s plným SHA commitu. Treťou zálohou môžu byť hotové súbory onnx-community
  (R1c). Workflow `hosting/navrh/models-release.yml` treba upraviť na orezaný text a `tokenizer.sgtk`.
- **Licencia:** k vydaniu priložiť `LICENSE-Apache-2.0.txt` a `NOTICE.txt` (návrh `hosting/navrh/NOTICE.txt`; doplniť
  orezanie slovníka a mapu id). V appke položka „Licencie modelov" (krok H2-8). Licenciu tokenizéra (Gemma)
  žiadny prieskum zvlášť neoveril (riziko RZ6).
- **Do repozitára appky** (napr. `tools/siglip2/`): `make_phone_models.py`, `requirements.txt`, `build_tok.py`,
  `gen_golden.py`, skript na zlaté vektory samokontroly a `manifest.json` s SHA-256. Modely ani `.bin` do gitu vetvy
  appky nepatria.

### 2.2 Tokenizér
- Formát SGTK v1 (little-endian, sekcie zarovnané na 8 B, CRC32 tela).
  - Číta sa cez mmap (`SiglipTokenizer.load`), halda ~0. JVM: načítanie 0,5–17 ms, dopyt 7–10 µs [Z].
  - Sekcia `modelIds` (178 405 id) → `encode()` vráti rovno indexy riadkov orezaného modelu.
- **Uloženie:** sťahuje sa s textovým modelom do `filesDir/clip2/tokenizer.sgtk` s pevnou SHA-256, nie do APK
  (odporúčanie tokenizer §2). Väzba na tabuľku vnorení je tesná: nová verzia modelu = nový tokenizér.
- **Úprava dopytu (poradie):**
  1. NFC (`java.text.Normalizer`). Bez nej mAP pri rozloženej diakritike padá z 0,912 na 0,470 [Z].
  2. `pyLower` podľa CPython (nie `String.lowercase` – koncové sigma) [Z].
  3. Odstrániť 32 znakov `string.punctuation`.
  4. Zlúčiť 29 bielych znakov Pythonu na medzeru a orezať okraje.
  5. Gemma BPE (halda podľa ranku, byte-fallback).
  6. Pridať `<eos>`=1, orezať na 64, doplniť `<pad>`=0, typ int32.
  - Diakritika ostáva (bez nej 0,914 → 0,739 [Z]).
  - Šablónu „a photo of" nepoužívať [Z].
- Prototyp `SiglipTokenizer.kt` + `SiglipTokenizerTest.kt` + `siglip2_golden.json.gz` (386 kB) sa prevezmú
  z `tokenizer/prototyp.diff`. Zlaté dáta treba rozšíriť o indexy pre `tokenizer.sgtk` (mapa id).
- Otvorené: dlhý dopyt nad 63 tokenov (R10) a podčiarkovník (R11).

### 2.3 Predspracovanie obrazu
- Dekódovanie ako dnes: `UprightDecoder.decode(path, 512)` (EXIF, mocnina 2, dlhšia strana ≤ 512) [K].
  Benchmark ho emuloval verne [Z].
- Potom **squash celej fotky na 224×224 bez výrezu**. Dnes appka robí stredový štvorec (`ClipEncoder.kt:166-202`) [K].
  SigLIP 2 squash vs. výrez: 0,606 vs. 0,589 mAP (coco1k) [Z].
- Normalizácia `(x/255 − 0.5)/0.5`, RGB, CHW, float32 [1,3,224,224]. Výstup → L2.
- **Zmenšenie:** benchmark meral PIL BICUBIC. Appka dnes používa `Bitmap.createScaledBitmap(filter = true)`, ktorého
  presné správanie (Skia) na JVM nevieme overiť. Vplyv zmeral architekt (kap. 2.3a). Odporúčanie: **zmenšenie
  v čistom Kotline nad `IntArray` ARGB**. Je to deterministické, testovateľné na JVM proti zlatému tenzoru z Pythonu
  a nezávisí od verzie Skia.

#### 2.3a Vplyv spôsobu zmenšenia [Z-A]
Podmienky: Caltech 3 061 obr., 60 dopytov, obraz w4 + text q8row, ORT 1.20, dekódovanie ako appka (≤ 512 px),
squash 224. Skript `architekt/scripts/resample_eval.py`, výsledok `architekt/out/resample_eval.json`.

| zmenšenie | mAP sk | sk bez diakr. | en | kos k bikubickému (priemer / min) |
|---|---|---|---|---|
| PIL BICUBIC (benchmark, referencia) | **0,9124** | 0,7323 | 0,9761 | 1 / 1 |
| PIL BILINEAR (s vyhladením) | 0,9099 | 0,7324 | 0,9746 | 0,993 / 0,929 |
| bilineárne 2×2 bez vyhladenia (**emulácia** `createScaledBitmap(filter=true)`, ODHAD správania Skia) | 0,9054 | 0,7288 | 0,9761 | 0,991 / 0,921 |
| BOX (priemer plochy) | 0,9024 | 0,7283 | 0,9731 | 0,977 / 0,785 |

- Rozdiely sú malé (≤ 0,010 mAP sk). Najlepšie je bikubické zmenšenie ako v benchmarku.
- **Odporúčanie:** bikubické zmenšenie s vyhladením ako PIL (jadro a = −0,5, šírka podľa pomeru, dva priechody,
  zaokrúhlenie na 8 bitov) v čistom Kotline nad `IntArray`. Rozsah [O] ~80 riadkov.
- Test: zlatý tenzor z Pythonu (PIL) pre 2–3 malé obrázky s toleranciou ±1/255 na zložku a kosínus vektora ≥ 0,999
  (v Pythone).
- `createScaledBitmap` je prijateľná náhrada (−0,007 podľa emulácie), ale nedá sa otestovať na JVM. Výsledok
  emulácie nie je meranie na Androide.

### 2.4 Index
- **Room databáza `search.db`**, trieda napr. `SearchIndexDatabase` v1, exportovaná schéma
  `app/schemas/org.fossify.gallery.clip2.SearchIndexDatabase/1.json`.
  - Tabuľka `vec_index(path TEXT PK, embedding BLOB, indexed_at INTEGER, model_id TEXT)`.
  - Tabuľka `meta(key TEXT PK, value TEXT)`: aktívny model po prepnutí, stav samokontroly, počty pádov, výsledky merania.
  - `fallbackToDestructiveMigration` je tu prijateľné (index je prestaviteľný), ale v1 migráciu nepotrebuje.
- `embedding` = 768 × fp16 little-endian = **1 536 B na fotku**; 20 000 fotiek ≈ 31 MB [Z benchmark].
  Vplyv fp16 na výsledky je zanedbateľný [Z-A].
- V pamäti pri hľadaní jedno súvislé pole fp16 (`ShortArray` N×768) a pole ciest, nie `List<Pair<String,FloatArray>>`
  (`ClipSearch.kt:76-85` [K]). Pri 20 000 fotkách 31 MB namiesto ~61 MB + réžie. Appka nemá `largeHeap` [K].
  Skalárny súčin cez tabuľku fp16 → fp32 (65 536 hodnôt). Pri nezhode rozmeru výnimka, nie tiché porovnanie prvých
  512 (`dot` po `minOf`, kod §1.1).
- `clip.db` ostáva do prepnutia nedotknutá, potom `deleteDatabase("clip.db")`.
- Ani `search.db`, ani modely sa nezálohujú: `backup_rules.xml` vymenúva len people/extras/family.db a predvoľby [K].
- Rozsah fotiek je ten istý ako dnes: `IndexScope.keepAllowed` / `Visibility` (zamknuté a vylúčené sa nespracúvajú).

### 2.5 Prahy a radenie
Všetky čísla patria do jedného objektu modelu (napr. `SearchModelSpec`), nie do `SmartSearch`/`DescribedPlan`.

| prvok | B/32 dnes [K] | SigLIP 2 (návrh) | podklad |
|---|---|---|---|
| predfilter (dnes `CLIP_MIN_COS`) | 0,23 | **0,05** | COCO 0,052 → ~160 výsledkov, úplnosť 0,62 [Z benchmark]; Caltech (w4+q8row, ORT 1.20) 0,05 → ~414 výsledkov [Z-A] |
| „isté" (dnes `SURE_COS`) | 0,28 | **0,08** | COCO 0,079 → presnosť 0,75 / úplnosť 0,41 [Z benchmark]; Caltech 0,08 → 0,39 / 0,96 / ~45, 0,10 → 0,75 / 0,88 / ~15 [Z-A, presnosť = priemer cez dopyty] |
| doplniť „Menej isté" do | 12 (≥ 0,25) | **20** najlepších pod prahom „isté" (≥ predfilter) | odporúčanie benchmarku „vždy aspoň top 20" |
| dávka | 40 | 40 | nezávislé od modelu |
| radenie | kosínus zostupne | kosínus zostupne | – |
| „Nájsť podobné" | top 60 bez prahu | top 60 bez prahu, len z aktívneho indexu | – |

- Absolútny prah 0,23 by s SigLIP 2 zahodil všetko (kosínusy 0,0–0,17; `SmartSearch.kt:34`) [K + Z].
  Test musí strážiť, že sa prah B/32 nikdy neuplatní na skóre SigLIP 2.
- Prahy sú z dátových sád, nie z fotiek z telefónu. Doladia sa podľa diagnostiky (R8).

### 2.6 Texty pre používateľa (po slovensky, tykanie, bez názvu modelu, bez slov „CLIP", „index", „indexovanie")
Funkcia sa volá „hľadanie predmetov" (rozhodnutie A27 v 0.69). Návrh nových textov do `values/strings_h2.xml`:

| kde | text |
|---|---|
| ponuka v riadku stavu hľadania a v Nastaveniach (model nie je stiahnutý) | „Presnejšie hľadanie predmetov rozumie slovenčine. Stiahnuť (asi 285 MB)?" |
| názov úlohy v oznámení a v rozpise Spracovania knižnice | „Presnejšie hľadanie predmetov" |
| priebeh (oznámenie, Nastavenia, rozpis) | „Presnejšie hľadanie predmetov: %1$d z %2$d fotiek" |
| riadok stavu v hľadaní počas prepočtu | „Pripravujem presnejšie hľadanie: %1$d z %2$d fotiek. Dovtedy hľadám ako doteraz." |
| čaká na nabíjanie | „Pokračuje, keď bude telefón na nabíjačke." |
| málo miesta | „Na presnejšie hľadanie treba ešte %1$s voľného miesta." |
| mobilné dáta (otázka) | „Si na mobilných dátach. Stiahnuť asi 285 MB aj tak?" |
| po prepnutí (raz, v riadku stavu) | „Hľadanie predmetov je presnejšie a rozumie slovenčine." |
| návrat (zlyhanie na telefóne) | „Presnejšie hľadanie sa na tomto telefóne nepodarilo spustiť. Hľadám ako doteraz. Podrobnosti sú v Diagnostike hľadania." |
| zrušenie prechodu (Nastavenia) | „Zrušiť presnejšie hľadanie a uvoľniť miesto" |
| Diagnostika | „Diagnostika hľadania" · „Kopírovať" · „Údaje ostávajú v telefóne, kým ich sám neskopíruješ." |
| licencie | „Licencie modelov: hľadanie predmetov používa model © 2025 Google LLC, licencia Apache 2.0. Súbory sú upravené (zmenšené)." |

Texty o veľkosti (285 MB) strážiť testom ako dnes `ModelSizeTextsTest`. Slovo „model" sa smie objaviť
(dnes ho appka používa), názov modelu nie. V licenciách je uvedenie autora povinné (Apache §4).

---------------------------------------------------------------------------------------------------------------------
## 3. Prechod zo starého modelu – odporúčaný variant (V1: nová DB vedľa starej)

### 3.1 Stavy (jedna čistá funkcia `SearchTransition.state(...)`, vstupy len z DB a súborov, nie z predvolieb)
Predvoľby `galeria_faces` sa zálohujú do cloudu Androidu a obnovujú na novom telefóne (`backup_rules.xml:16` [K]).
Stav uložený len v nich by po obnove tvrdil hotový prechod nad prázdnym indexom.

| stav | podmienka | hľadá sa v | prepočet |
|---|---|---|---|
| **OLD** | starý model a `clip.db` sú, nový model nie je stiahnutý, alebo je zakázaný (BROKEN) | `clip.db` (0.68 bez zmeny) | nie |
| **TRANSITION** | starý index existuje, nový model je stiahnutý a overený (SHA-256) a nie je BROKEN | `clip.db` | áno, do `search.db` |
| **NEW** | `meta.active = <model_id>` v `search.db`, alebo starý index neexistuje (nová inštalácia, hľadanie predmetov nikdy nepoužité) a nový model je | `search.db` (aj čiastočný, s dnešným hlásením „X z N") | áno, kým nie je všetko |
| **NONE** | žiadny model | – | – (ponuka stiahnuť nový, starý sa už nikdy nesťahuje) |
| **BROKEN** (príznak k TRANSITION) | samokontrola zlyhala, 2× pád pri načítaní, alebo sa session nedá vytvoriť ani po novom stiahnutí | ako OLD | nie |

**Prepnutie TRANSITION → NEW naraz.** Musia platiť všetky podmienky:
1. Nový index pokrýva povolené fotky s dnešnou toleranciou: chýba najviac max(20, 1 %)
   (`DescriptionSearch.kt:113-114` [K]).
2. Samokontrola prešla (obraz aj text, kap. 5.2).
3. Textová session sa aspoň raz načítala v appke a vrátila vektor dĺžky 768.

Prepnutie zapíše `meta.active` v jednej transakcii a zneplatní cache hľadania. Potom nasleduje upratanie (3.3).

### 3.2 Krok po kroku pre používateľa, ktorý dnes hľadanie predmetov používa
1. **Po aktualizácii:** stav OLD, hľadanie funguje ako v 0.68. V riadku stavu hľadania a v Nastaveniach je ponuka
   stiahnuť presnejšie hľadanie. Automatické stiahnutie na Wi-Fi je rozhodnutie R4.
2. **Stiahnutie** (úloha Spracovania knižnice, fáza „1/3, 2/3, 3/3"):
   - pred začiatkom kontrola voľného miesta (3.4),
   - zdroje v poradí podľa R1, pre každý súbor SHA-256 celku, pri častiach aj každej časti,
   - pokračovanie cez Range (206 + kontrola `Content-Range`, inak od začiatku),
   - mobilné dáta sa kontrolujú aj **počas** sťahovania (dnes len pred začiatkom, hosting §4 [K]).
3. **Po stiahnutí:** samokontrola (kap. 5.2). Pri neúspechu BROKEN a návrat. Pri úspechu TRANSITION.
4. **Prepočet:**
   - nová ťažká úloha za OCR (`IndexOrder.HEAVY = …, clip, ocr, <nová>`), fotky od najnovších (`NEWEST_FIRST`),
   - rozsah cez `IndexScope`, preskočí fotky dodané z rodiny (`FamilyInbox`), ustupuje Serveru pre PC (`ServerYield`),
   - automaticky **len pri nabíjaní**, v Ľahkom profile vôbec (nové pravidlo PRED vetvou `CHARGING_ONLY`,
     `ProcessingPolicy.kt:54-55` [K]), ručne kedykoľvek (okrem Ľahkého profilu).
   - Čas [O]: 0,2–0,45 s na fotku → 20 000 fotiek = 1,2–2,7 h CPU, teda 1–3 nabíjania.
5. **Počas prepočtu:**
   - hľadanie a „Nájsť podobné" idú zo **starého** indexu, nové fotky ďalej pribúdajú aj do starého (`TASK_CLIP`, lacné),
   - riadok stavu hľadania ukáže „Pripravujem presnejšie hľadanie: X z N fotiek. Dovtedy hľadám ako doteraz.",
   - X = riadky `search.db` ∩ povolené fotky, N = `IndexStatus.allowedPhotos` (kumulatívne, nie len tento beh).
6. **Prepnutie** (3.1). Riadok stavu raz povie „Hľadanie predmetov je presnejšie a rozumie slovenčine."
7. **Upratanie** (3.3), hneď po prepnutí a idempotentne pri každom ďalšom spustení, kým nie je hotové.

Nová inštalácia alebo používateľ, ktorý hľadanie predmetov nikdy nepoužil: rovno stav NEW. Starý model sa nesťahuje
nikdy. Index sa plní bežnou úlohou hľadania predmetov a hľadanie funguje od prvej fotky (s hlásením „X z N").

### 3.3 Kedy sa maže starý model a index
- **Hneď po prepnutí** (odporúčanie, R6). Kritérium prepnutia už zahŕňa samokontrolu a úspešné načítanie textu
  v appke, takže prípad „nový funguje horšie ako starý" sa zachytí pred zmazaním.
- Poradie, každé zvlášť a idempotentne:
  1. `filesDir/clip_ml/*` (540 MB, ak je),
  2. `filesDir/clip/{visual,textual}.onnx` (606 MB),
  3. `deleteDatabase("clip.db")`,
  4. `filesDir/clip_upright_todo.txt`,
  5. kľúče `clip_upright_*` a `clip_ml` v `galeria_faces`.
- Plán mazania je čistá funkcia nad zoznamom ciest. Test overí, že:
  - nikdy nezasiahne koreň `filesDir` (Kôš),
  - nikdy nezasiahne `DbFiles.PROTECTED` (people/faces/extras/family.db),
  - nikdy nezasiahne `clip2/`.
- Do `RecycleBinRules.APP_DATA` pribudne `clip2` (`RecycleBinRules.kt:22` [K]).
- **Kód** starej cesty (SkEnDict, ClipMl*, BertTokenizer, ClipTokenizer, `assets/clip`) sa v tejto línii **nemaže**.
  Ostáva pre používateľov v stave OLD a ako návrat pri BROKEN. Zmaže ho samostatná línia H3 po rozhodnutí R5.

### 3.4 „Čo ak"

| situácia | správanie |
|---|---|
| model sa nestiahne (používateľ odmietne, nie je Wi-Fi) | stav OLD natrvalo, 0.68 bez zmeny, ponuka ostáva v Nastaveniach; riadok stavu ju ukáže najviac raz za čas (R4) |
| mobilné dáta pred začiatkom | otázka s veľkosťou (cez `IndexStartFlow` z E2a, druh „chýba len model"); automatický beh na mobilných dátach nesťahuje |
| prepnutie na mobilné dáta počas sťahovania | automatický beh sa zastaví, `.part` ostane, pokračuje na Wi-Fi cez Range; ručne povolené sťahovanie pokračuje |
| málo miesta | pred začiatkom: voľné ≥ ostávajúce bajty sťahovania + rezerva (R17, návrh 300 MB) [O]. Inak sa nezačne a riadok stavu povie, koľko treba. Ak je viacjazyčný model (540 MB), ponúkne jeho zmazanie (ponuka, nie automaticky). Počas prepočtu pri chybe zápisu do DB úloha skončí chybou a pokračuje ďalší beh |
| prerušenie denným limitom, „Zastaviť", odpojenie nabíjačky | sťahovanie: `.part` ostane, Range pokračuje. Prepočet: každá hotová fotka je riadok v DB, ďalší beh hotové preskočí (vzor `ClipIndexer`). X z N počíta z DB. Oznámenie limitu: „pokračuje pri nabíjaní" (`resumesOnBattery = false`) |
| zmazaný súbor modelu v stave TRANSITION | nový model chýba → späť na ponuku stiahnutia; čiastočný `search.db` sa ponechá (vektory platia) |
| zmazaný súbor modelu v stave NEW | hľadanie hlási chýbajúci model ako dnes (ModelMissing) s ponukou stiahnuť; vektory v `search.db` ostávajú platné |
| zmazaná alebo poškodená `search.db` | TRANSITION: starý index slúži, prepočet začne odznova. NEW (starý už zmazaný): index sa stavia odznova, hľadanie hlási „X z N" |
| poškodený súbor (zlá SHA-256 pri sťahovaní) | `.part` sa zahodí, skúsi sa ďalší zdroj; keď zlyhajú všetky, chyba v riadku stavu a ďalší pokus pri ďalšom behu |
| poškodený súbor neskôr (session sa nevytvorí, výnimka) | súbor sa zmaže a raz automaticky stiahne znova. Pri druhom zlyhaní BROKEN, návrat a záznam v diagnostike |
| natívny pád pri načítaní alebo behu (SIGSEGV, OOM killer) | značka `clip2/.loading_<visual\|text>` pred `createSession` a prvým `run()`, zmaže sa po úspechu. Ak pri štarte existuje, pripočíta sa pád. Po 2 pádoch BROKEN a návrat (kap. 5.3) |
| samokontrola nesedí (kos < 0,999 alebo iné id tokenov) | BROKEN hneď, prepočet sa nespustí, diagnostika ukáže čo nesedí |
| obnova appky na nový telefón (záloha Androidu) | `search.db` ani modely v zálohe nie sú; stav sa odvodí znova (NONE/OLD) |
| rodina: druhý telefón je na 0.68 | nový telefón posiela len vektory aktívneho modelu s novým id; 0.68 ich zahodí (iné id) a počíta sám. Bez straty, len práca navyše |
| používateľ chce späť (TRANSITION) | Nastavenia → „Zrušiť presnejšie hľadanie a uvoľniť miesto": zmaže `clip2/` a `search.db`, stav OLD |
| používateľ chce späť (NEW) | starý model ani index už nie sú. Návrat = znova stiahnuť B/32 a prepočítať. Nenavrhujem ako funkciu, v NEW je B/32 kód len návrat pre BROKEN pred prepnutím |

---------------------------------------------------------------------------------------------------------------------
## 4. Kroky línie H2

Pravidlá pre všetky kroky:
- vetva `h2-siglip2` vo vlastnej pracovnej kópii,
- každý krok skompiluje (`:app:compileFossDebugKotlin`) a prejde cielenými testami + detekt,
- čistá logika je oddelená od Androidu a ORT,
- texty len vo `values/strings_h2.xml`,
- `git status --short app/schemas` smie ukázať LEN novú zložku `SearchIndexDatabase` (people/faces/extras/family bez zmeny).

Do H2-8 je nové hľadanie **vypnuté jedným prepínačom v kóde** (`SearchModelSpec.ENABLED = false`). Strom sa tak dá
kedykoľvek zlúčiť bez viditeľnej zmeny.

| krok | rozsah | súbory | testy (JVM, čisté) | riziko |
|---|---|---|---|---|
| **H2-0 Súbory a hosting** (mimo kódu appky, po R1, R2) | vyrobiť súbory skriptami (kap. 2.1), overiť SHA-256 s týmto návrhom, upraviť `models-release.yml` (orezaný text, `tokenizer.sgtk`, NOTICE), pushnúť vetvu modelov, overiť stiahnutie z oboch adries s Range; `tools/siglip2/` do repozitára appky | `tools/siglip2/*`, vetva `models/siglip2-v1` | `sha256sum -c`; skúšobné stiahnutie s prerušením | Actions vypnuté; push vetvy z relácie neoverený |
| **H2-1 Čisté jadro** | `SearchModelSpec`: model_id, mená vstupov a výstupov, rozmer 768, dĺžka 64, veľkosti, SHA-256, prahy, `ENABLED`. `Fp16` (tam a späť). `ImagePrep` (squash 224 bikubicky ako PIL z `IntArray` ARGB + normalizácia). Prevzatie `SiglipTokenizer` s mapou id. `VectorMath.dot` s kontrolou rozmeru | nový balík `K/clip2/` | tokenizér: zlatá sada (9 572 + NFC) s `tokenizer.sgtk` cez `SIGLIP2_TOK_DIR`, testy Unicode bežia vždy. `ImagePrep`: zlatý tenzor z Pythonu pre 2–3 malé obrázky (tolerancia ±1/255). fp16: ±0, subnormálne, max. chyba. `dot`: 512 vs 768 → výnimka | JDK 17 v CI pozná menej Unicode (tokenizer §6), testy to už riešia |
| **H2-2 Enkodér a samokontrola** | `SiglipEncoder`: sessie cez `OrtOptions`, vstupy a výstupy podľa mena, kontrola tvaru, L2. `SelfCheck`: syntetický obraz (vzorec z `golden_v120.json`) a 4 dopyty, porovnanie id a kosínusu ≥ 0,999. Zlaté hodnoty ako malý asset (5 × 768 čísel, ~15 kB binárne). `LoadGuard`: značka načítania a počet pádov | `K/clip2/SiglipEncoder.kt`, `SelfCheck.kt`, `LoadGuard.kt`, `assets/clip2/selfcheck.json` | `SelfCheck.compare` (čisté); syntetický vstup Kotlin = Python (zlatý tenzor); `LoadGuard`: stav po 0/1/2 pádoch, zmazanie značky po úspechu | ORT sa v JVM teste nespustí (natívna knižnica AAR je pre Android). Reťaz ORT overil runtime cez JAR 1.20.0 |
| **H2-3 Sťahovanie** | `SearchModels` (zdroje podľa R1, časti, SHA-256 celku a častí, min. veľkosti). `ModelDownload` s pokračovaním cez Range (dnes `.part` maže, `ModelDownload.kt:10,35` [K]). Kontrola mobilných dát aj počas sťahovania. Kontrola voľného miesta. `isMeteredNetwork` presunúť z `ClipModels` do neutrálneho pomocníka (používa ho aj `FamilySyncJob.kt:204`) | `K/clip2/SearchModels.kt`, `K/clip/ModelDownload.kt`, `K/clip/ClipModels.kt`, nový `K/helpers/NetworkInfo.kt`, `K/jobs/FamilySyncJob.kt` | čisté: plán pokračovania (dĺžka `.part`, hlavička, prijatie len 206 so zhodným začiatkom), plán častí, rozhodnutie o mieste, metered počas sťahovania; `ModelChecksumTest` rozšíriť | zmena `ModelDownload` sa týka aj starého CLIP a ML: test, že bez `.part` je správanie rovnaké |
| **H2-4 Nový index** | `SearchIndexDatabase` v1 (`vec_index`, `meta`), DAO, exportovaná schéma. `VectorStore`: načítanie po dávkach do súvislého fp16 poľa, rank, similar. Denné upratanie v `IndexStatus.cleanupIndexes` aj pre `vec_index`. `RecycleBinRules.APP_DATA += "clip2"` | `K/clip2/SearchIndex*.kt`, `VectorStore.kt`, `K/helpers/IndexStatus.kt`, `K/helpers/RecycleBinRules.kt`, `app/schemas/...SearchIndexDatabase/1.json` | `VectorStore` rank, poradie, prah, rozmer; `RecycleBinRulesTest` (clip2); schéma exportovaná (KSP) | čas načítania 20 000 × 1 536 B z Room na telefóne nemeraný (diagnostika ho zmeria) |
| **H2-5 Úloha prepočtu** | nový `TASK_*` (napr. `"clip2"`) a `Indexer.CLIP_UPGRADE`. `ProcessingPolicy`: Ľahký profil SKIP pred vetvou nabíjania, auto len pri nabíjaní, ručne RUN, `resumesOnBattery = false`. `IndexOrder.HEAVY` za `ocr`. `IndexingService`: 7 zoznamov úloh, `autoTasks`, `allTasks`, `runX`. `PendingCounter`, `FamilyInbox`, `ServerYield`. Priebeh kumulatívne X z N | `K/services/IndexingService.kt`, `K/helpers/ProcessingPolicy.kt`, `IndexOrder.kt`, `PendingCounter.kt`, `ClipModelPolicy.kt`, `K/family/FamilyInbox.kt`, `K/clip2/SearchIndexer.kt` | `ProcessingPolicyTest`: nový druh v Ľahkom profile SKIP aj pri nabíjaní. `IndexOrderTest`. Statický test, že každý `TASK_*` je v `stopTask`, `kindOf`, `isTaskRunning`, `runningTasks`, `AUTO_COVERED`. `IndexingFailRunTest` pre nové `runX` | `IndexingService` je veľký; E2a/E1a ho nemenia, ale IndexStartFlow naň odkazuje (kap. 7) |
| **H2-6 Stav prechodu a výber indexu** | `SearchTransition.state(...)` (kap. 3.1), atómové prepnutie (`meta.active`), plán upratania (3.3). `ClipSearch` vyberá index a prah podľa stavu. `DescriptionSearch`/`DescribedPlan` s parametrami modelu namiesto `english: Boolean`. `SmartSearch.kt:34` prah z modelu. `SimilarPhotos` z aktívneho indexu. Nový `DescriptionNotice` „prepočet X z N" | `K/clip2/SearchTransition.kt`, `K/clip/ClipSearch.kt`, `DescriptionSearch.kt`, `DescribedPlan.kt`, `SimilarPhotos.kt`, `K/helpers/SmartSearch.kt` | tabuľka stavov (OLD, TRANSITION, NEW, NONE, BROKEN, nová inštalácia, obnova zo zálohy, zmazané súbory). Kritérium prepnutia (tolerancia). Plán upratania (nikdy PROTECTED, koreň `filesDir`, `clip2`). `DescribedPlan` SigLIP (isté ≥ 0,08, doplnenie do 20, dávky 40). Regresia: prah 0,23/0,28 sa na SigLIP skóre neuplatní. `SmartSearchResultTest` | najväčší logický krok; chyba = hľadanie bez výsledkov. Pomáhajú testy stavov a `ENABLED` |
| **H2-7 Rodina** | `FamilyModels.CLIP_MODEL_ID` nové id (napr. `siglip2-b16-224-v1`), dĺžka 768 × 2 B, nový kľúč meta (napr. `f4_clip_model_v2`) namiesto `f4_clip_model`. Posielať a prijímať len vektory aktívneho indexu; zápis prijatých do `search.db` | `K/family/PhotoBundle.kt`, `BundleBuilder.kt`, `BundleApplier.kt`, `BundleRules.kt`, `docs/specs/2026-10-19-rodinne-prepojenie-navrh.md` | staré id sa neprevezme; `canSendClip` s novým kľúčom aj pri `f4_clip_model = clip-vit-b32-openai-512` (pasca z kod §0.2); dĺžka; v stave TRANSITION sa neposiela nič | schéma family.db sa nemení (len riadok v meta), ale prepojenie dvoch verzií appky sa na telefóne neoverí |
| **H2-8 UI, texty, diagnostika** (až po zlúčení 0.69.0) | ponuka a stav v hľadaní (`SearchScreen`), riadok hľadania predmetov a rozpis v Nastaveniach, druh „chýba len model" v `IndexStartFlow` pre nový model a veľkosť, riadok Spracovanie knižnice (karta Viac), „Diagnostika hľadania" (kap. 5) s kopírovaním, „Zrušiť presnejšie hľadanie", „Licencie modelov", `FunctionMap`/`NavigationMap`, dymové testy, `ENABLED = true` | `K/activities/SearchScreen.kt`, `SettingsActivity.kt`, `K/helpers/IndexStartFlow.kt`, karta Viac (E1a), `values/strings_h2.xml`, `T/ui/*` | `ModelSizeTextsTest` pre nový model; `SlovakTextsTest` (bez „CLIP"); `IndexStartFlowTest` pre nový druh; dymové `-Pui` v oboch režimoch: riadok stavu OLD/TRANSITION/NEW/BROKEN | zrážky s E5 + E1b (0.69.1), kap. 7 |

Poradie: H2-1 → H2-2 → H2-3 → H2-4 → H2-5 → H2-6 → H2-7 → H2-8. Kroky H2-3 a H2-4 nezávisia jeden od druhého.
Na konci H2-8 celá brána podľa `SPOLOCNE.md`: testy, detekt, lint, dymové testy v oboch režimoch.

### 4.1 Čo NEROBIŤ (mimo rozsahu línie)
- Nemeniť verziu ani druh závislosti ORT a nepridávať knižnicu (ani na tokenizér, fp16, zmenšenie obrázka).
- Nepoužiť NNAPI ani XNNPACK EP (MatMulNBits je v doméne com.microsoft, runtime §1). Ostáva CPU EP z `OrtOptions`.
- Nedávať modely ani tokenizér do APK. Necommitovať `.onnx`/`.bin` do vetvy appky.
- Nemazať starú cestu kódu (SkEnDict, ClipMl*, BertTokenizer, ClipTokenizer, `assets/clip`, `clip.db` trieda). To je H3.
- Nemeniť schému people/faces/extras/family.db. family.db dostane len nový riadok v existujúcej tabuľke meta.
- Nemiešať skóre dvoch modelov v jednom zozname (hybrid) a nedržať dve textové sessie naraz.
- Nepridávať výrezy (2×2) ani šablónu „a photo of" (benchmark D: pri SigLIP 2 bez zisku).
- Nerobiť hľadanie podľa popisu vo webovej galérii ani v Serveri pre PC (dnes ho nemajú, `gallery.html:313` [K]).
- Nerobiť jednotné hľadanie s čipmi (E4, 0.70.x) ani značky „Predmety" z vektorov.
- Nemeniť poradie ostatných ťažkých úloh ani denný limit.
- Neposielať diagnostiku nikam. Len zobraziť a skopírovať, posiela používateľ sám.
- Nepridávať 8-bitový obraz, `accuracy_level 4` ani alternatívne modely (Domeusai, XLM-R) do vydania. Ak vôbec,
  len do skúšobnej kópie (R9).

---------------------------------------------------------------------------------------------------------------------
## 5. Čo sa bez telefónu overiť nedá a ako to appka zmeria sama

### 5.1 Neoveriteľné tu
1. Rýchlosť obrazu na Oryon [O: 0,2–0,45 s na fotku, x86 w4 127–162 ms] a textu [x86 83–98 ms].
   Či sa použije rýchle jadro (dotprod) [D: MLAS ho zapne len s dotprod].
2. Pamäť pod ART [Z JVM: text trvalo ~263 MB natívne, špička ~360 MB; obraz ~123 MB] a limit haldy (index 31 MB).
3. Numerická zhoda ARM proti x86 [O: ~1e-5].
4. ICU Androidu 16 pri `lower`, NFC a vlastnostiach znakov (len znaky z Unicode 16, tokenizer §6).
5. Skutočné správanie `ModelDownload` s GitHubom z telefónu (presmerovanie na podpísanú adresu, ~1 h platnosť).
6. Prahy na fotkách z telefónu.
7. Trvanie prepočtu v reálnych oknách nabíjania a denného limitu.
8. Čas načítania 20 000 vektorov z Room.

### 5.2 Samokontrola (automaticky po stiahnutí a po každej zmene súborov)
- **Obraz:** syntetický vstup `x[c,y,x] = sin(0.05·(y+1)·(c+1))·cos(0.03·(x+1))` (bez assetu) → vektor
  vs. `golden_v120.json:image_w4`. Podmienka kos ≥ 0,999.
- **Text:** 4 dopyty z `golden_v120.json` („pes na pláži", „Mikroskop!", „ďalekohľad", „🐶 dog").
  - id tokenov sa musia zhodovať presne (`ids_trim`),
  - vektor kos ≥ 0,999.
  - Zlyhanie id = chyba tokenizéra alebo ICU, zlyhanie vektora = chyba ORT alebo súboru.
- Prah 0,999 je odhad runtime [O]. Ak by sa ukázal prísny, diagnostika ukáže skutočné hodnoty a prah sa zmení
  v jednom mieste. Na x86 je zhoda 1 − 1e-7 [Z].
- Výsledok sa zapíše do `search.db/meta` (čas, hodnoty kosínusov, verzia ORT, model_id).

### 5.3 Ochrana pred pádom a návrat (automaticky)

| udalosť | reakcia appky | návrat k starému? |
|---|---|---|
| samokontrola nesedí | BROKEN, prepočet sa nespustí, nové súbory sa zmažú (uvoľní sa miesto), záznam v diagnostike | **áno, automaticky** (starý index je nedotknutý) |
| výnimka pri vytvorení session | zmazať súbor, raz automaticky stiahnuť znova; druhé zlyhanie = BROKEN | áno, automaticky |
| natívny pád (značka `.loading_*` pri ďalšom štarte) | 1. pád: zapísať, skúsiť znova pri ďalšom behu. 2. pád: BROKEN | áno, automaticky |
| OOM pri hľadaní (`onTrimMemory`, pád) | rovnako cez značku pri `run()` textu; `ClipSearch.release()` pri `onTrimMemory` ostáva | áno po 2 pádoch |
| pomalé spracovanie (medián > R18, návrh 3 s na fotku) | prepočet ostáva len pri nabíjaní a pokračuje. Rozpis ukáže odhad zostávajúceho času. Diagnostika upozorní | **nie automaticky.** Pomalosť nezhoršuje hľadanie, starý index slúži, kým nový nedobehne. Používateľ môže prechod zrušiť (3.4) |
| pomalé hľadanie (text > 1 s) | len záznam v diagnostike | nie |
| po prepnutí (NEW) zlyhá text session | ako dnes ModelMissing/chyba v riadku stavu; súbor sa raz stiahne znova | nie (starý je zmazaný); preto prepnutie vyžaduje úspešné načítanie textu |

BROKEN platí pre danú verziu súborov (model_id + SHA). Nová verzia appky s inými súbormi ho zruší.
Ručne sa dá zrušiť v Diagnostike tlačidlom „Skúsiť znova".

### 5.4 Diagnostika hľadania (lokálna, zobrazí sa a skopíruje, nič sa neposiela)
Miesto: Nastavenia → hľadanie predmetov → „Diagnostika hľadania" (dialóg cez `getAlertDialogBuilder`, tlačidlo
„Kopírovať" cez `ClipboardManager`, vzor `TextSelectActivity.kt:200` [K]). Obsah bez ciest fotiek a bez textu dopytov:
1. verzia appky, `OrtEnvironment.getVersion()`, model_id, SHA-256 a veľkosti súborov, stav (OLD/TRANSITION/NEW/BROKEN)
   a dôvod BROKEN,
2. samokontrola: kosínus obrazu, 4 kosínusy textu, zhoda id (áno/nie), čas,
3. načítanie session (ms) pre obraz a text, VmRSS/VmHWM z `/proc/self/status` pred a po,
   `Runtime.maxMemory()` (limit haldy), počet pádov podľa značky,
4. prvých 20 fotiek prepočtu: dekódovanie a `run()` zvlášť (prvý beh, medián, p90), počet vlákien,
   `PowerManager.currentThermalStatus` a nabíjanie na začiatku a na konci,
5. text: čas tokenizéra a `run()` (prvý, medián) za posledných 20 hľadaní,
6. index: počet vektorov, čas načítania do pamäte (ms), veľkosť v pamäti, X z N, kedy prepnuté,
7. voliteľne (R13): skóre 1., 10., 20. a 40. výsledku za posledných 20 hľadaní, bez textu dopytu.
   Slúži na doladenie prahov.

---------------------------------------------------------------------------------------------------------------------
## 6. Rozhodnutia pre vedúceho a používateľa

| # | otázka | možnosti | odporúčanie | kto |
|---|---|---|---|---|
| **R1** | **Kde budú súbory uložené** (bez toho appka nemá odkiaľ sťahovať) | (a) prílohy nemenného vydania `siglip2-models-v1` v `mrlukas161/Gallery`, vytvorené workflowom; treba zapnúť Actions (2–3 kliky) a nemenné vydania (2 kliky). (b) len vetva `models/siglip2-v1` cez raw s plným SHA (0 klikov, repozitár +~260 MB [O], súbory v gite proti odporúčaniu GitHubu). (c) navyše hotové onnx-community `vision_model_q4` + `text_model_q4f16` (506 MB, iné vstupy, int64; index ostáva platný) ako tretí zdroj. (d) samostatný verejný repozitár na modely (~4 kliky Lukáša) | **(a) + (b) ako záloha**. (c) nie v prvej verzii: iné mená vstupov a typ textu = ďalšia cesta kódu bez testu na telefóne. Ak Actions ostanú vypnuté, Lukáš vytvorí vydanie ručne (~8 klikov + prenos) alebo ostane len (b) | Lukáš (kliky), vedúci |
| **R2** | Z ktorého exportu vyrábať (licencia) | (a) immich export (bez licencie v repozitári; váhy Apache-2.0 od Google; všetko zmerané). (b) prerobiť z onnx-community fp32 (výslovne apache-2.0): nová kvantizácia, orezanie, mená vstupov, nové zlaté dáta a meranie | **(a)** pre v1 s NOTICE (Google LLC, Apache-2.0, zoznam zmien). (b) len ak vedúci vyhodnotí riziko licencie ako neprijateľné. Priestor vnorení je rovnaký, neskorší prechod nevyžaduje prestavať index [Z hosting]. Nie je to právna rada | vedúci |
| R3 | Orezaný text (218 MB) alebo neorezaný (278 MB) | – | **orezaný** (bezstratový [Z], −60 MB na stiahnutie aj v pamäti) | vedúci |
| **R4** | Smie automatický beh na Wi-Fi sám stiahnuť 285 MB, keď používateľ hľadanie predmetov už používa? | (a) áno (ako dnes `ClipModelPolicy` pri B/32). (b) len ponuka v riadku stavu a v Nastaveniach. (c) jednorazové oznámenie s tlačidlom | **(b)** v prvom vydaní: nová vec bez skúšky na telefóne, 285 MB. Používateľov je málo. Po overenej diagnostike (a) | vedúci |
| R5 | Kedy odstrániť starú cestu kódu B/32 (SkEnDict, ML, `assets/clip` 1,6 MB) | (a) v nasledujúcom vydaní po H2 (línia H3). (b) nikdy (B/32 natrvalo pre tých, čo nestiahnu). (c) hneď v H2 | **(a)**, keď diagnostika od Lukáša potvrdí NEW bez BROKEN. Dovtedy je B/32 návrat pre BROKEN | vedúci |
| R6 | Kedy zmazať starý model a `clip.db` | (a) hneď po prepnutí. (b) po 7 dňoch. (c) ručne „Uvoľniť miesto" | **(a)**: prepnutie už vyžaduje samokontrolu a úspešné načítanie textu; 0,6–1,1 GB miesta | vedúci |
| R7 | Prepnúť pri úplnom pokrytí, alebo skôr (napr. 80 % + najnovšie) | – | **úplné pokrytie s toleranciou max(20, 1 %)**; s čiastočným by staré fotky chvíľu „zmizli" z hľadania | vedúci |
| R8 | Prahy | (a) 0,05 / 0,08 / doplniť do 20 ako východisko. (b) prísnejšie „isté" 0,10 (Caltech presnosť 0,75) | **(a)** v jednej konštante; doladiť podľa R13 a skúsenosti Lukáša | vedúci + Lukáš |
| R9 | `accuracy_level` 0 alebo 4 pre obraz | (a) len acc 0 vo vydaní. (b) obe a appka si vyberie rýchlejšiu (+61 MB) | **(a)**; acc 4 zmerať len v skúšobnej kópii, ak bude obraz pomalý (x86: acc 4 o 14 % pomalší [Z]) | vedúci |
| R10 | Dopyt dlhší ako 63 tokenov (~173 znakov) | (a) ako meranie `[:64]` bez `<eos>`. (b) `<eos>` na 63. miesto (open_clip, immich). (c) obmedziť dĺžku poľa hľadania na 150 znakov | **(c)** + (b) v kóde pre istotu. Nezmerané; (c) problém odstráni | vedúci |
| R11 | Podčiarkovník | (a) odstrániť (meranie). (b) nahradiť medzerou (open_clip) | **(b)** pred kanonizáciou (pri meraných dopytoch bez účinku [Z]); pregenerovať zlaté dáta | vedúci |
| R12 | Rodina počas prechodu a po ňom | posielať len vektory aktívneho modelu s novým id a novým kľúčom meta | **áno**. V TRANSITION nič, po prepnutí nové | vedúci |
| R13 | Diagnostika so štatistikou skóre (bez textu dopytu) | áno / nie | **áno** (jediný zdroj na doladenie prahov bez cloudu) | vedúci (súkromie) |
| R14 | Zaradenie do vydania | kap. 7 | **samostatné vydanie hneď po 0.69.0, pred E5 + E1b** | vedúci |
| R15 | Smie Lukáš pred ostrým vydaním dostať skúšobnú kópiu (`sk.havrila.galeria.debug`, vlastné dáta) s H2 na meranie? | áno / nie | **áno, ak to proces dovolí**: jediná cesta k telefónnym číslam pred ostrou appkou. Inak meria prvé vydanie a návrat ho chráni | vedúci + Lukáš |
| R16 | Zmenšenie obrázka | (a) bikubicky ako PIL v čistom Kotline (0,9124). (b) `createScaledBitmap` (emulácia 0,9054). (c) BOX (0,9024) | **(a)**: najlepšie a jediné testovateľné na JVM proti Pythonu (2.3a) | vedúci |
| R17 | Rezerva voľného miesta pred sťahovaním | 300 MB [O] / iná | 300 MB + ostávajúce bajty | vedúci |
| R18 | Hranica „pomalé" v diagnostike | 3 s na fotku (≈ 17 h na 20 000) [O] | len upozornenie, bez automatického návratu | vedúci |

---------------------------------------------------------------------------------------------------------------------
## 7. Nadväznosť na 0.69.0 a zaradenie do vydania

### 7.1 Zrážky súborov (zadania `scratchpad/zadania69/*.md`, mapa kod §5)

| súbor / oblasť | 0.69 (kto) | H2 krok | zrážka | riešenie |
|---|---|---|---|---|
| `K/helpers/IndexStartFlow.kt` (nový) | E2a krok 2 zakladá: druhy „všetko / jedna úloha / chýba len model", veľkosti `a3_clip_size_*`, Ľahký profil bez reči o modeli | H2-8 (nový model a veľkosť) | logická | H2-8 až po zlúčení E2a; rozšíriť druh „chýba len model" o nový model, podpis nemeniť |
| `K/activities/SettingsActivity.kt` (riadky CLIP/ML, prehľad, `confirmClipDownloadOnMetered`) | E2a krok 2 prerába cez IndexStartFlow; E1a krok 3 posúva | H2-8 | priama | H2-8 na strome po 0.69.0 |
| `K/activities/SearchScreen.kt` (`downloadClip`, `confirmOnMetered`, notice) | E2a krok 2 zlučuje otázku na dáta (podpis `downloadClip` ostáva) | H2-6 (notice v logike), H2-8 (UI) | priama | H2-6 mení len `DescriptionSearch` (logika); `SearchScreen` až H2-8 |
| `K/activities/MainActivity.kt` / karta Viac (riadok Spracovanie knižnice, `homeClipModelMissing`) | E1a kroky 1 a 3 | H2-8 | priama | po 0.69.0 |
| texty `strings*.xml` | E2a krok 3 odstraňuje „CLIP" (A27), `SlovakTextsTest` | H2-8 (`strings_h2.xml`) | áno | nové texty len vo vlastnom súbore, existujúce až po 0.69.0 |
| `T/ui/FunctionMap.kt`, `NavigationMap`, dymové testy | E0′/E2a/E1a | H2-8 | áno | po 0.69.0 |
| `K/services/IndexingService.kt` | E2a ani E1a ho nemenia (zakázané), IndexStartFlow naň odkazuje | H2-5 | nízka | H2-5 môže ísť súbežne; pri zlúčení skontrolovať odkazy IndexStartFlow na `TASK_*` |
| `K/clip/*`, `SmartSearch.kt`, `ProcessingPolicy.kt`, `IndexOrder.kt`, `family/*`, `RecycleBinRules.kt`, `ModelDownload.kt` | 0.69 nemení (family/* E1a výslovne zakazuje) | H2-1 až H2-7 | nie | súbežne |
| `app/schemas` | 0.69: `git status --short app/schemas` musí byť prázdny | H2-4 pridá novú zložku | nie (iná vetva) | H2 sa nesmie zlúčiť do `rel-0.69` pred vydaním 0.69.0 |
| 0.69.1 E5 + E1b (Nastavenia len voľby, obrazovka „Spracovanie knižnice") | nasleduje | H2-8 (riadky stavu a ponuky v Nastaveniach a v Spracovaní knižnice) | **áno** | rozhoduje poradie (7.2) |
| 0.70.x E4 (jedno hľadanie s čipmi „po rozhodnutí o modeli hľadania") | neskôr | H2 je to rozhodnutie | – | E4 až po H2 |

### 7.2 Odporúčané zaradenie
1. **Teraz, súbežne s dokončovaním 0.69.0:** H2-0 (po R1, R2) a H2-1 až H2-7 na vetve `h2-siglip2` z `origin/rel-0.69`
   (jadro bez UI, `ENABLED = false`).
   - Zaťaženie stroja: jeden Gradle naraz cez `gw.sh`; H2 čaká vo fronte za E2a/E1a.
2. **Po vydaní 0.69.0:** rebase alebo zlúčenie `rel-0.69` do `h2-siglip2`, potom H2-8 (UI, texty, `ENABLED = true`)
   a celá brána.
3. **Vydanie:** **samostatné vydanie s H2 hneď po 0.69.0, pred E5 + E1b.** Napr. 0.69.1 s posunom E5 + E1b na 0.69.2,
   alebo vlastné číslo podľa zvyklostí vedúceho. Dôvody:
   - (a) zmena modelu potrebuje diagnostiku z telefónu čím skôr a nemá sa miešať s veľkou zmenou Nastavení,
   - (b) E1b zakladá obrazovku „Spracovanie knižnice", ktorá potom prevezme riadok prepočtu ako hotový stav;
     opačné poradie by H2-8 písalo do práve prerábaných Nastavení,
   - (c) E4 (0.70.x) na rozhodnutí o modeli stojí.
   - Alternatíva: H2 až po E5 + E1b. Menej zrážok v H2-8 (pisalo by sa rovno do novej obrazovky), ale lepšie hľadanie
     príde o 1–2 vydania neskôr.
4. Línia H3 (odstránenie B/32 cesty: SkEnDict + SkStemmer + `sk_en.tsv`, ClipMl* + BertTokenizer, ClipTokenizer +
   ClipByteEncoder, `assets/clip`, ich testy; kod §1.1, §2.4) po prvej diagnostike s výsledkom NEW.

---------------------------------------------------------------------------------------------------------------------
## 8. Riziká

| # | riziko | dopad | zmiernenie |
|---|---|---|---|
| RZ1 | obraz na telefóne výrazne pomalší ako 0,45 s na fotku | prepočet trvá viac nabíjaní | len pri nabíjaní, starý index slúži, diagnostika, R9 (acc 4) v skúšobnej kópii |
| RZ2 | numerická odchýlka ARM nad 0,001 alebo iné ICU | BROKEN, nový model sa nepoužije | automatický návrat; diagnostika ukáže hodnoty; prah v jednom mieste |
| RZ3 | pamäť: text (~260 MB natívne) + obraz (~120 MB) + index 31 MB v jednom procese, ak hľadanie beží počas prepočtu | OOM | `IdleCloser` 2 min, `onTrimMemory`, značka pádu → BROKEN; čísla z JVM, nie z ART |
| RZ4 | hosting: Actions vypnuté, vydanie neexistuje, raw bez zdokumentovaných limitov | appka nemá odkiaľ stiahnuť | R1; dva zdroje; Range; `ENABLED` do H2-8 |
| RZ5 | prahy z Caltech/COCO nesedia na fotky z telefónu | priveľa alebo primálo „istých" | radenie podľa skóre ostáva správne; R8 + R13 |
| RZ6 | licencia: export immich bez licencie; README_siglip2 spomína CC BY 4.0; licencia tokenizéra (Gemma) neoverená | právna neistota | NOTICE + licencie v appke; R2 |
| RZ7 | zmena `ModelDownload` (Range) rozbije sťahovanie starého CLIP/ML | staré hľadanie sa nestiahne | testy, správanie bez `.part` sa nemení |
| RZ8 | `IndexingService` – 7 zoznamov úloh, ľahko na niečo zabudnúť | úloha sa nezastaví, nezapočíta do limitu | statický test úplnosti zoznamov (H2-5) |
| RZ9 | rodina: dve verzie appky naraz | vektory sa zahodia | len práca navyše, nová pasca `canSendClip` vyriešená novým kľúčom |
| RZ10 | rozdiel zmenšenia obrázka (Skia vs. PIL) | mierne horšia kvalita | čistý Kotlin + zlatý tenzor (2.3a) |
| RZ11 | JDK 17 v CI pozná menej Unicode | testy tokenizéra preskočia nové znaky | ošetrené v prototype (tokenizer §6) |
| RZ12 | disk počas prechodu ~1,0 GB (bez ML) – 1,55 GB (s ML) [O] | sťahovanie sa nezačne | kontrola miesta, ponuka zmazať ML, mazanie hneď po prepnutí |

## 9. Neoverené (zhrnutie)
- Všetko na telefóne (5.1).
- Spustenie workflow vydania a nemenné vydanie, priama adresa `github.com/…/releases/download` (github.com bol z relácie
  blokovaný), rate-limity raw.
- Správanie `Bitmap.createScaledBitmap` (Skia). Emulácia v 2.3a je odhad správania, nie meranie na Androide.
- Kvalita pri `<eos>` na 63. mieste a pri podčiarkovníku → medzera na reálnych dopytoch.
- Licencia tokenizéra Gemma, právne postavenie exportu immich.
- Room `fallbackToDestructiveMigration()` pri downgrade (kod §8). V1 to nepotrebuje.
- Že Android bez odinštalovania nedovolí nižší versionCode (kod §8, z pamäti).
- Čas a pamäť načítania indexu z Room na telefóne.
