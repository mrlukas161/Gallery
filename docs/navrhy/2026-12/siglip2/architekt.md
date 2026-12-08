# Architekt – správa k návrhu línie H2 (SigLIP 2)

Dátum 2026-12-08. Výsledok: `diag/siglip2/navrh.md`. V `/home/user/gallery` sa nič nemenilo (len čítanie: `sed`, `grep`,
`git rev-parse` = 796bd5fdc). Nič sa nepushlo ani nezverejnilo. Modely v `diag/benchmark/models` ani súbory prieskumov
sa nemenili (len čítali). Ťažké výpočty: `nice -n 15`, `OMP_NUM_THREADS=2`, vždy jeden proces.
Pozn.: stroj sa počas práce reštartoval. Prvý beh `resample_eval.py` prerušil reštart, beh bol spustený znova od začiatku.

Skratky: `S=<scratchpad>/diag`,
`A=$S/siglip2/architekt`, `RT=$S/siglip2/runtime`, `TK=$S/siglip2/tokenizer`, `TJ=$S/benchmark/models/siglip2/textual/tokenizer.json`.

## 1. Čo som overil a zmeral (ZMERANÉ)

### 1.1 Tokenizér proti orezanému modelu (integračná chyba medzi prieskumami)
- `token_old2new.i32` (runtime) ponecháva **178 405** id, monotónne. `runtime_kept_ids.i32` = id s mapou ≥ 0 (zhoda overená).
- Množina vydateľných id tokenizéra (`siglip2_tok.bin.vydatelne_id.bin`, **178 325**) je podmnožinou. 80 id model
  ponecháva navyše. Index v `siglip2_tok_mid.bin` (178 325) sa preto **nezhoduje** s riadkami `model_q8row_trim.onnx`.
- `siglip2_tok_rt.bin` = `build_tok.py TJ … --model-ids runtime_kept_ids.i32` (5 521 328 B).
- Kontrola (`scripts/check_tok_map.py`, Pythonová kópia algoritmu `TK/skripty/pytok.py` vs `tokenizers` + mapa runtime):
  - korpus runtime (`RT/trim/corpus.json`): 3 164 reťazcov, 40 096 tokenov, **0 nezhôd, 0 nenamapovaných**,
  - zlatá sada tokenizéra (9 572 reťazcov + 414 v NFC = 9 986): 86 052 tokenov, **0 nezhôd, 0 nenamapovaných**.

### 1.2 fp16 index a prahy telefónnej konfigurácie (`scripts/fp16_thresholds.py`, vstup `RT/out/v120_phone.npz` = w4 + q8row na ORT 1.20)
- Caltech 3 061 obr., 60 SK dopytov:
  - mAP sk fp32 0,9124, s obrazovými vektormi vo fp16 **0,9124**,
  - max. chyba zložky 2,4e-4, max. rozdiel skóre 4,7e-5, max. rozdiel AP dopytu 2,4e-5.
- Skóre relevantných p10/p50/p90: 0,092 / 0,124 / 0,147. Nerelevantných p50/p99/p99,9: 0,025 / 0,081 / 0,102.
- Prahy (presnosť = priemer cez dopyty s aspoň 1 výsledkom; úplnosť = priemer):

| prah | presnosť | úplnosť | priem. výsledkov | dopytov bez výsledku |
|---|---|---|---|---|
| 0,05 | 0,060 | 0,991 | 413,6 | 0 |
| 0,065 | 0,171 | 0,981 | 142,1 | 0 |
| 0,08 | 0,388 | 0,959 | 45,1 | 0 |
| 0,089 | 0,564 | 0,931 | 24,2 | 0 |
| 0,10 | 0,754 | 0,879 | 14,5 | 0 |

### 1.3 Zmenšenie obrázka pri squash 224 (`scripts/resample_eval.py`, ORT 1.20 z `RT/venv120`, obraz w4, text q8row)
Caltech 3 061 obr., dekódovanie `decode_like_app` (≤ 512 px), squash 224, normalizácia 0,5/0,5; text q8row z `v120_phone.npz`.
Kontrola: bikubické tu vs. `v120_phone.npz` na 50 obr. kos min 0,99999988 (rovnaká cesta ako runtime).

| zmenšenie | mAP sk | sk bez diakr. | en | kos k bikubickému priemer / min |
|---|---|---|---|---|
| PIL BICUBIC (referencia) | 0,9124 | 0,7323 | 0,9761 | – |
| PIL BILINEAR | 0,9099 | 0,7324 | 0,9746 | 0,9929 / 0,9289 |
| bilineárne 2×2 bez vyhladenia (emulácia `createScaledBitmap(filter=true)`, ODHAD správania Skia) | 0,9054 | 0,7288 | 0,9761 | 0,9905 / 0,9210 |
| PIL BOX | 0,9024 | 0,7283 | 0,9731 | 0,9765 / 0,7847 |

Beh trval 1 690 s (load stroja 2–6). Predtým bol skúšobný beh na 20 obr. (`out/resample_eval_n20.json`, len kontrola skriptu).

### 1.4 Časti orezaného textu pre záložný zdroj (raw < 100 MiB)
`dd bs=1000000 skip=0/95/190 count=95 | sha256sum` nad `RT/make/out_run1/textual/model_q8row_trim.onnx`:
```
6c1aff8ef529abd4a86512120fb94e03d031f2210cabdcce0192e0e27553d0af  part00 (95 000 000 B)
1f3f91f49e9d9cd24b7d0d1e15e2ace371ca147d099aa579f213a70fe75726cf  part01 (95 000 000 B)
40e3ff4cd778b064423cc7267423ecc9ac1a5817c209904df6b10ba0c8348890  part02 (27 971 640 B)
ea425c4995c38da4036f242ce7c0f7d1eb870a372a115476499f44281eec4cda  celok
```
(Súbory častí sa nevyrábali, len sa prepočítali odtlačky.)

### 1.5 Overené v kóde 796bd5fdc (PREČÍTANÉ V KÓDE)
- `SmartSearch.kt:34` `CLIP_MIN_COS = 0.23f`, `DescriptionSearch.kt:65-70` (filter pred radením),
  `DescribedPlan.kt:34-51` (0,28 / 12 / 0,25 / 40), `DescriptionSearch.kt:113-114` (tolerancia max(20, 1 %)).
- `ClipDatabase.kt:21` `fallbackToDestructiveMigration()`, v1; `ClipSearch.kt:76-85` index ako `List<Pair<String,FloatArray>>`.
- `PhotoBundle.kt:43-65` `CLIP_MODEL_ID`, `canSendClip` (pasca pri uloženom starom id), `BundleApplier.kt:249,254`
  (`f4_clip_model`, `512*4`).
- `ProcessingPolicy.kt:45-62` (`CHARGING_ONLY` pred Ľahkým profilom), `IndexOrder.kt:13`, `RecycleBinRules.kt:22`.
- `ClipEncoder.kt:166-202` (stredový štvorec, `createScaledBitmap(…, true)`, CLIP mean/std); `OrtOptions.kt` (CPU EP, vlákna).
- `ClipModels.kt` (immich B/32, `isMeteredNetwork`, min. veľkosti); `ModelDownload.kt:10,35` (`.part` sa pri prerušení maže).
- `app/build.gradle.kts:249` `onnxruntime-android:1.20.0`; Room 2.8.4; minSdk 26; bez `largeHeap`.
- `backup_rules.xml` / `data_extraction_rules.xml`: DB len people/extras/family, všetky predvoľby okrem 4 súborov;
  `filesDir` sa nezálohuje.
- `.github/workflows/room-schemas.yml` generuje schémy všetkých DB (KSP); `app/schemas` má dnes 10 DB.
- Zadania 0.69: `IndexStartFlow` (e2a-2), odstránenie „CLIP" z textov (e2a-3 r. 24, A27), presun do karty Viac (e1a-1, e1a-3),
  poradie vydaní (`zadania69/nove/rozhodnutia-ui.md` r. 48-56: 0.69.1 E5 + E1b, 0.70.x E4 po rozhodnutí o modeli).

## 2. Príkazy na zopakovanie
```
# 1.1 mapa id
$TK/venv/bin/python -I $TK/skripty/build_tok.py $TJ $A/out/siglip2_tok_rt.bin --model-ids $A/out/runtime_kept_ids.i32
nice -n 15 $TK/venv/bin/python -I $A/scripts/check_tok_map.py $TJ $A/out/siglip2_tok_rt.bin \
  $RT/make/out_run1/textual/token_old2new.i32 $RT/trim/corpus.json $TK/skripty
nice -n 15 $TK/venv/bin/python -I $A/scripts/check_tok_map.py $TJ $A/out/siglip2_tok_rt.bin \
  $RT/make/out_run1/textual/token_old2new.i32 $A/out/golden_texts.json $TK/skripty
# (runtime_kept_ids.i32 = np.nonzero(np.fromfile(token_old2new.i32,'<i4')>=0)[0].astype('<i4');
#  golden_texts.json = texty z TK/prototyp/siglip2_golden.json.gz "cases" + ich NFC, ak sa líši)
# 1.2
/usr/local/bin/python3 -I $A/scripts/fp16_thresholds.py $A/out
# 1.3 (~35 min na zdieľanom stroji)
cd $A/scripts && OMP_NUM_THREADS=2 nice -n 15 $RT/venv120/bin/python -I $A/scripts/resample_eval.py $A/out 3061
```

## 3. SHA-256 vyrobených súborov
Relatívne k `A/`. SHA-256 súboru `navrh.md` je vo štruktúrovanom výsledku (súbor sa môže ešte upraviť).
```
228f91f09cc987292fd5eb85569ccd610ae033f602127a790a985a5f02de957a  scripts/check_tok_map.py
75dbbb333bd7c1c9d8931a6f11ce70f63d03e54439135e82d20852dcc6d17332  scripts/fp16_thresholds.py
17609a0808909d229afdab30061fe3cf825a51b5c2397a1ff0377eec8dd57016  scripts/resample_eval.py
d04589ed00a758884c07f11acc9cf28e8c0107cbf5e0f622e1ee5546f5974711  out/siglip2_tok_rt.bin (5 521 328 B; prebudovaný 2×, zhodný)
76c20a420c3fac84ae04094963ad5749e3df8d085ec6bb53725a31d40e52b8aa  out/siglip2_tok_rt.bin.vydatelne_id.bin (= tokenizer/out/…vydatelne_id.bin)
c3fdcebedb44fc110d428b92e05a2d523fbe8efd51c8aa1dd313012e7c9e4dfe  out/runtime_kept_ids.i32 (178 405 × int32 LE)
35cbd9748fc3dd04add950a8748c87a3a98055185eb2b7ab07c7fc17e80c4b84  out/fp16_thresholds.json
ed208d9819bdc956c596faa37a711c646ea3aeb8d932cdbfad6ef44142ea7714  out/resample_eval.json
d345951fd4cd96cbce314e63b78d85b96ce9039d68755cdb9b4e6e2e77547185  out/resample_vectors.npz (vektory 3 variantov)
bb72c7711a01f282ecc59479dbd20a1b8978b1a0d6c8de9744a7c81832029bf1  out/resample_eval_n20.json (skúšobný beh)
72168b470d88bc194707864dd510cf5f7c80538429455dfe6d55a881d1edc3b5  out/text_trim_parts_sha256.txt
b6956458d9993cd741865fdd34d08ad66f1c37b1c7cef71495fa740cae6b16f4  out/golden_texts.json (9 986 reťazcov)
8b163cb6ad5bb6357087434a9430d3d4675820fedd5d91ab7dec093264271e06  out/queries444.json (pomocný zoznam 444 dopytov)
```

## 4. Neoverené
- Emulácia `Bitmap.createScaledBitmap(filter=true)` (bilineárne 2×2 bez vyhladenia, stred pixla) je ODHAD správania Skia.
  Na Androide sa nespúšťala.
- Všetko na telefóne (pozri `navrh.md` kap. 5.1 a 9).
