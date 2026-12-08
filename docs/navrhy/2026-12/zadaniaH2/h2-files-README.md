# h2-files – podklady pre testy jadra H2 (SigLIP 2) a zlaté dáta v2

Stav 2026-12-08. Priečinok:
`<scratchpad>/h2-files` (ďalej `H`).
Scratchpad môže zmiznúť pri reštarte alebo upratovaní stroja. Súbory modelov sa potom vyrobia znova (kap. 5).
V `/home/user/gallery` ani vo `wt69/*` sa nič nemenilo. Nič nie je commitnuté ani pushnuté.

## 1. Čo je čo

| cesta | obsah | commitnúť? |
|---|---|---|
| `models/visual.onnx` | obraz 4-bit, 61 139 871 B, `043e6c6f…` (kópia `…/out_run1/visual/model_w4.onnx`) | **NIE** |
| `models/textual.onnx` | orezaný text, 217 971 640 B, `ea425c49…` (kópia `…/textual/model_q8row_trim.onnx`) | **NIE** |
| `models/tokenizer.sgtk` | SGTK v1 + modelIds, 5 521 328 B, `d04589ed…` (kópia `architekt/out/siglip2_tok_rt.bin`) | **NIE** |
| `golden/` | zlaté dáta v2, ich formát a merania v `golden/README.md` | áno |
| `golden/selfcheck.bin`, `golden/images/*.jpg` | asset samokontroly (11 242 + 16 226 + 18 444 B) | áno, assets |
| `golden/tokenizer_golden.json.gz` | veľká zlatá sada tokenizéra v2 (429 420 B) | áno, test resources |
| `golden/imageprep/*.png` | zlatý vstup a výstup `ImagePrep` | áno, test resources |
| `golden/selfcheck_v2.json` | úplná referencia samokontroly (float32) | áno, test resources |
| `golden/image_sensitivity.json`, `golden/README.md` | meranie citlivosti, popis formátov | áno, k skriptom |
| `tools/` | skripty výroby a overenia, `requirements.txt` s pevnými verziami | áno, `tools/siglip2/` |
| `tools/make/` | nezmenené kópie výroby modelov a tokenizéra z prieskumu (kap. 5) | áno, `tools/siglip2/make/` |
| `overenie/` | výpisy posledného behu (`run_all.log`, `check_sgtk.txt`, `jvm_selfcheck.txt`) | nie, len doklad |
| `SHA256SUMS.txt` | SHA-256 všetkých súborov okrem seba samého (relatívne k `H`) | podľa potreby |

Mená súborov modelov sú podľa návrhu (kap. 2.1): `filesDir/clip2/{visual.onnx, textual.onnx, tokenizer.sgtk}`.
SHA-256 všetkých troch sa zhoduje s návrhom aj oponentúrou (plné hodnoty v `SHA256SUMS.txt`).

**Necommitovať nikdy:** `models/*` (285 MB, `.onnx` a `.sgtk` do vetvy appky nepatria – navrh 4.1).
Pracovné súbory (čistý venv, kontrolná kópia, triedy Java) boli v `.tmp/` a sú zmazané.

Návrh umiestnenia v repozitári (rozhodne programátor H2-1/H2-2):
- `app/src/main/assets/clip2/selfcheck.bin`, `selfcheck_a.jpg`, `selfcheck_b.jpg` (APK +46 kB),
- `app/src/test/resources/clip2/tokenizer_golden.json.gz`, `selfcheck_v2.json`, `imageprep/*.png`,
- `tools/siglip2/` = obsah `tools/` + `golden/README.md` a `golden/image_sensitivity.json`.

## 2. Premenné prostredia pre testy

```sh
export SIGLIP2_MODEL_DIR=<scratchpad>/h2-files/models
export SIGLIP2_TOK_DIR=<scratchpad>/h2-files/models
```
- Testy čakajú v `SIGLIP2_MODEL_DIR` súbory `visual.onnx` a `textual.onnx`, v `SIGLIP2_TOK_DIR` súbor `tokenizer.sgtk`.
- Pred použitím odporúčam overiť SHA-256: `cd $H && sha256sum -c SHA256SUMS.txt`.
- Pre skripty v `tools/` (nie pre Gradle):
  - `PY` = Python s `tools/requirements.txt`;
  - `ORT_AAR_CLASSES` = `…/diag/siglip2/runtime/aar/classes.jar`;
  - `ORT_JAR` = `…/diag/siglip2/runtime/jar/onnxruntime-1.20.0.jar`.
- Výpočty: `nice -n 15`, `OMP_NUM_THREADS=2` (nastavuje `run_all.sh`).

## 3. Čo je hotové a overené

1. **Modely:** tri súbory skopírované bez zmeny pod konečnými menami. SHA-256 sedí s návrhom:
   `043e6c6f…5f02`, `ea425c49…4cda`, `d04589ed…4711`.
2. **Zlaté dáta v2** (`golden/`, podrobne `golden/README.md`):
   - (a) 4 dopyty samokontroly: id v číslach orezaného modelu (R11, R10b) a vektory. Zhodujú sa s `golden_v120.json`.
   - (b) N11: „ĽADOVÝ ĎATEĽ", „pláži" v NFD, „ΟΔΟΣ" – len id.
   - (c) syntetický obraz → zlatý vektor, `accuracy_level` 0.
   - (d) 2 syntetické JPEG (16,2 kB a 18,4 kB, druhý s EXIF 6), zlaté vektory cestou ako `UprightDecoder.decode(…, 512)`.
     Meranie citlivosti podporuje prah 0,99: prijateľné varianty dekodéra a poradia ≥ 0,998586, chyby ≤ 0,984436.
     Zrkadlenie (0,993–0,994) prah nezachytí.
   - (e) asset `selfcheck.bin` (11 242 B, fp16, CRC32, SHA-256 modelov a JPEG). Formát je v `golden/README.md` kap. 3.
3. **Veľká zlatá sada tokenizéra:** 9 572 reťazcov v1 + 10 nových = 9 582, 415 s NFC.
   - Zdroj je nezávislý: HF tokenizers + `token_old2new.i32`.
   - `tokenizer.sgtk` s referenčným dekodérom (`tools/check_sgtk.py`): **0 nezhôd**.
   - Množina modelIds = id s mapou ≥ 0 (178 405).
   - Kontrolný beh so zlým `siglip2_tok_mid.bin`: 28 606 nezhôd.
   - R10b sa zhoduje s HF `enable_truncation(64)` na všetkých reťazcoch.
4. **Opakovateľnosť:** `tools/run_all.sh` v čistom venv z `tools/requirements.txt` vyrobil všetkých 10 súborov
   v `golden/` (vrátane JPEG) bajtovo zhodne.
5. **JVM s triedami z AAR** (`classes.jar` z `onnxruntime-android-1.20.0.aar` prvý na classpath, natívna knižnica
   z desktopového JAR 1.20.0, postup oponenta kap. 4), `tools/jvm/SelfCheckJvm.java`, výpis `overenie/jvm_selfcheck.txt`:

| kontrola | kosínus k zlatému vektoru (fp16) |
|---|---|
| syntetický obraz | 0,999999975 |
| selfcheck_a.jpg: bitmapa z PIL → Java bikubicky (0 rozdielov voči PIL 224) → model | 0,999999989 |
| selfcheck_b.jpg (EXIF 6): to isté | 0,999999987 |
| selfcheck_a.jpg cez javax.imageio (iný dekodér, bez DCT zmenšenia) | 0,999594625 |
| selfcheck_b.jpg cez javax.imageio, EXIF 6 prečítané v Jave | 0,999234376 |
| „pes na pláži" / „Mikroskop!" / „ďalekohľad" / „🐶 dog" | 0,999999982 / 0,999999990 / 0,999999979 / 0,999999988 |

   - `OrtEnvironment` sa načítal z AAR `classes.jar`, `getVersion()` = 1.20.0.
   - SHA-256 troch modelov aj dvoch JPEG v `selfcheck.bin` sa zhoduje so súbormi.
   - Id 3 textov N11 sa na JVM len vypíšu. Ich správnosť overuje `check_sgtk.py` a overí ju test tokenizéra v Kotline.

## 4. Pre programátorov (čo z toho plynie)

- `SiglipTokenizer` (H2-1): pridať `_` → medzera pred kanonizáciou (R11) a R10b do `encode`.
  Test čítať z `tokenizer_golden.json.gz`: stĺpce v2 sú iné ako v1 (`golden/README.md` kap. 4).
  Prototyp `edgeCases` čaká správanie v1.
  - Test proti `tokenizer.sgtk` musí porovnávať čísla modelu priamo, nie späť cez zoznam id (N9b).
- `ImagePrep` (H2-1): vstup `imageprep/*_upright.png` ako `IntArray` ARGB, výstup porovnať s `*_224.png`.
  Java `SelfCheckJvm.resizeBicubic` dáva 0 rozdielov, takže tolerancia ±1/255 má rezervu.
- `SelfCheck` (H2-2):
  - čítať `assets/clip2/selfcheck.bin`;
  - overiť CRC32 a SHA-256 modelov;
  - JPEG skopírovať do súboru a pustiť cez `UprightDecoder.decode(path, 512)` → `ImagePrep` → model;
  - prahy: syntetický obraz a 4 texty ≥ 0,999, JPEG ≥ 0,99, id presne. Prahy dať do `SearchModelSpec`, nie do súboru.
- Integračný test na JVM (N10): `SelfCheckJvm` ukazuje presne, čo test nad `SIGLIP2_MODEL_DIR` má urobiť.
  Na Gradle (`testImplementation onnxruntime:1.20.0` popri AAR) sa to **neoverovalo**.

## 5. Ako zopakovať

```sh
H=<scratchpad>/h2-files
D=<scratchpad>/diag
python3 -m venv venv && venv/bin/pip install -r $H/tools/requirements.txt
PY=$PWD/venv/bin/python ORT_AAR_CLASSES=$D/siglip2/runtime/aar/classes.jar \
  ORT_JAR=$D/siglip2/runtime/jar/onnxruntime-1.20.0.jar \
  sh $H/tools/run_all.sh $H/models $D/benchmark/models/siglip2/textual/tokenizer.json \
  $D/siglip2/runtime/make/out_run1/textual/token_old2new.i32 \
  $D/siglip2/tokenizer/prototyp/siglip2_golden.json.gz <výstupný priečinok>
```
- Do nového priečinka sa JPEG vyrobia znova. Do `golden/` sa ponechajú existujúce.
- Jednotlivé kroky trvali sekundy (2 vlákna). Čas celého behu som presne nemeral.

Výroba modelov, ak zmiznú (nezmenené kópie z prieskumu v `tools/make/`):
```sh
# obraz + orezaný text + mapa id (onnxruntime 1.29.0 podľa tools/make/requirements.txt; ~3,4 GB RAM, ~16 s)
OMP_NUM_THREADS=2 nice -n 15 venv_make/bin/python -I tools/make/make_phone_models.py \
  --src <zdroje> --out <out> --trim [--download]
# tokenizér s mapou id orezaného modelu
python3 -c "import numpy as n; m=n.fromfile('<out>/textual/token_old2new.i32','<i4'); \
  n.nonzero(m>=0)[0].astype('<i4').tofile('kept.i32')"
python3 -I tools/make/build_tok.py <tokenizer.json> tokenizer.sgtk --model-ids kept.i32
```
- Výsledné SHA-256 musia sedieť so `SHA256SUMS.txt`.
- Tento postup som znova nespúšťal. Overený je z prieskumov runtime (3 behy zhodné) a architekt
  (`siglip2_tok_rt.bin` 2× zhodný).
- Kópie v `tools/make/` majú rovnaké SHA-256 ako originály v prieskumoch.

## 6. Neoverené

- Beh na telefóne a ARM: dekodér JPEG v Androide (DCT zmenšenie pri `inSampleSize`, IDCT, farebné zložky),
  `createBitmap` s otočením, ICU Androidu 16, numerická zhoda ARM.
- HEIC a iné formáty: samokontrola pokrýva len JPEG.
- Gradle: `testImplementation` desktopového ORT popri AAR (N10). Overené len samostatným `javac`/`java`.
- Zrkadliace EXIF orientácie (2, 4, 5, 7): samokontrola ich nepokrýva a zrkadlenie prah 0,99 nezachytí.
- Kotlinový `SiglipTokenizer` v2 ešte neexistuje. Zlatá sada je overená Pythonovou kópiou jeho algoritmu.
