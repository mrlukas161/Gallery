# Benchmark: hľadanie fotiek podľa SLOVENSKÉHO dopytu (Galéria+ rel-0.68)

Dátum 2026-12-07, agent „benchmark". V /home/user/gallery sa nič nemenilo. Všetko v tomto priečinku.
Prístup na huggingface.co: pokusy 1–2 kód 000, pokus 3 kód 429, od 17:50 UTC kód 200 (`wait_hf.log`) → **meranie prebehlo**.

## 0. Zdroje a postup
- Obrázky: **Caltech-256** test split, `ilee0022/Caltech-256` @6adfe4dc (3 061 obr., 257 tried; licencia v karte neuvedená,
  originál CaltechDATA – CC BY 4.0, over). **COCO val2017**, `LibreYOLO/coco-val2017` @e0158b74 (prvých 3 000 obr. podľa mena,
  YOLO rámčeky; COCO anotácie CC BY 4.0, obrázky Flickr licencie). Podmnožina `coco1k` = prvých 1 000 (pre drahé výrezy).
- Dopyty (`queries.py`, preklad môj): 60 slovenských názvov predmetov Caltech (mikroskop, ďalekohľad, kalkulačka …),
  79 kategórií COCO (pes, vidlička, semafor …), 8 fráz (pes na pláži, mačka na posteli …). Každý dopyt v 4–5 variantoch:
  `sk_appka_SkEnDict` (presne cesta appky), `sk` (priamo), `sk_bez_diakritiky`, `en` (horná hranica), `en_foto` („a photo of a …").
- Metriky: mAP, R@10, P@10, R@50 (priemer cez dopyty); COCO: R-precision podľa veľkosti predmetu (malý < 32², stredný < 96²,
  veľký; plocha rámčeka v pôvodnom rozlíšení, najväčší výskyt kategórie na obrázku); podiel nerelevantných fotiek so skóre ≥ 0,23.
- Predspracovanie appky verne: dekódovanie na ≤ 512 px (mocnina 2), EXIF, stredový štvorec, bilineárne 224, CLIP mean/std
  (`bench2.py: decode_like_app, views 'app'`; podľa clip/ClipEncoder.kt, faces/UprightDecoder.kt). Text appky: BPE z
  app/src/main/assets/clip + SkEnDict z clip/SkEnDict.kt (`clip_tok.py`, `clip_ref.py`).
- Skripty: `fetch.sh` (pevné revízie + SHA-256), `prep_data.py`, `bench2.py` (img/eval), `table.py`, `thresholds.py`,
  `emb_rowq.py` (kvantizácia vnorení po riadkoch), `real_timing.py`, `vit_timing.py`, `dict_coverage.py`. Celá tabuľka: `results/tabulka.md`.

## 1. Kľúčové zistenie o súčasnom stave
- **Prvá URL modelu appky je mŕtva**: `https://huggingface.co/IacobIonut01/Gallery/resolve/main/clip/visual_quant.onnx` aj
  `textual_quant.onnx` aj API → HTTP **401** (repozitár neexistuje/je súkromný). Appka (clip/ClipModels.kt:14-31) teda reálne sťahuje
  zálohu `immich-app/ViT-B-32__openai` (fp32, visual 351 613 724 B, textual 254 193 396 B, commit a857c8de). Konfigurácia A_q sa
  zmerať nedá; ako náhrada je zmeraný int8 dynamicky kvantovaný immich B/32 (`vitb32_q8`) – kvalita rovnaká ako fp32.
- Slovník SkEnDict preloží celý dopyt len pri 7/60 (12 %) predmetov Caltech, 33/80 (41 %) kategórií COCO a 0/8 fráz (`dict_coverage.tsv`).

## 2. Hlavná tabuľka (ZMERANÉ; obraz natívne predspracovanie modelu, appka = jej predspracovanie)

### Caltech-256 (3 061 obr., 60 SK dopytov, ~12 relevantných na dopyt)
| konfigurácia | dopyt | mAP | R@10 | P@10 | R@50 |
|---|---|---|---|---|---|
| **A appka dnes** (immich B/32 fp32 + SkEnDict) | sk cez SkEnDict | **0.149** | 0.145 | 0.128 | 0.182 |
| A appka | sk priamo (bez slovníka) | 0.036 | 0.031 | 0.028 | 0.054 |
| A appka | en (horná hranica B/32) | 0.838 | 0.856 | 0.787 | 0.938 |
| A, obraz int8 dyn. (≈ visual_quant) | sk SkEnDict / en | 0.150 / 0.834 | 0.147 / 0.850 | | |
| **B** ajaleksa text-multilingual + B/32 (bez preindexovania) | sk | 0.410 | 0.433 | 0.388 | 0.571 |
| B | en | 0.784 | 0.810 | 0.743 | 0.916 |
| **C1 XLM-R base + ViT-B/32 (LAION-5B)** | sk | 0.788 | 0.819 | 0.748 | 0.891 |
| C1 | en | 0.914 | 0.921 | 0.843 | 0.971 |
| C1 komprim. (obraz int8 dyn. 95 MB, text 4-bit + vnorenia int8 248 MB) | sk | 0.790 | 0.814 | 0.743 | 0.897 |
| **C2 SigLIP 2 B/16-224 (immich, fp32)** | sk | **0.914** | 0.917 | 0.840 | 0.966 |
| C2 | sk bez diakritiky | 0.739 | 0.745 | 0.678 | 0.819 |
| C2 | en | 0.981 | 0.982 | 0.900 | 0.996 |
| **C2 komprim.: obraz 4-bit MatMulNBits (61 MB) + text 4-bit + vnorenia int8 (278 MB)** | sk | **0.912** | 0.912 | 0.835 | 0.961 |
| C2: obraz 8-bit MatMulNBits (107 MB) + text ako vyššie | sk | 0.911 | 0.914 | 0.837 | 0.961 |
| E: C2 obraz int8 **dynamicky** (96 MB) | sk / en | 0.685 / 0.753 | 0.728 | | |
| E: C2 text int8 dynamicky (283 MB) | sk / en | 0.433 / 0.972 | 0.449 | | |
| E: C2 text len MatMul int8 dyn. (vnorenia fp32) | sk | 0.415 | | | |

„Mikroskop" (10 fotiek mikroskopu medzi 3 061): appka – prvý mikroskop až na **30. mieste**, AP 0.01, a 15,6 % nerelevantných fotiek
má skóre ≥ 0,23 (pri 20 000 fotkách ≈ 3 100 kandidátov, appka ukáže 40). B: 1. miesto, AP 0.77. C2: 1. miesto, AP 1.00 (R@10 = 1.0).
„Ďalekohľad": appka 128. miesto; B 38. miesto; C2 1. miesto.

### COCO val2017 (3 000 obr., 79 kategórií + 8 fráz; scény s viacerými predmetmi)
| konfigurácia | dopyt | mAP | R@10 | P@10 | R@50 | frázy mAP | R-prec. malé | stredné | veľké |
|---|---|---|---|---|---|---|---|---|---|
| A appka dnes | sk SkEnDict | 0.334 | 0.447 | 0.447 | 0.383 | 0.298 | 0.132 | 0.198 | 0.498 |
| A | sk priamo | 0.143 | 0.181 | 0.181 | 0.162 | 0.084 | 0.098 | 0.143 | 0.262 |
| A | en | 0.523 | 0.766 | 0.765 | 0.629 | 0.417 | 0.208 | 0.331 | 0.652 |
| B ml + B/32 | sk | 0.404 | 0.605 | 0.604 | 0.486 | 0.396 | 0.147 | 0.272 | 0.557 |
| C1 XLM-R B/32 | sk | 0.503 | 0.779 | 0.778 | 0.597 | 0.403 | 0.167 | 0.318 | 0.626 |
| C1 | en | 0.542 | 0.805 | 0.804 | 0.648 | 0.417 | 0.198 | 0.344 | 0.665 |
| **C2 SigLIP 2 B/16** | sk | **0.598** | 0.835 | 0.833 | 0.683 | 0.493 | **0.229** | 0.410 | 0.669 |
| C2 text komprim. (4-bit + emb int8) | sk | 0.596 | 0.841 | 0.839 | 0.684 | 0.478 | 0.227 | 0.412 | 0.670 |
| C2 | en | 0.701 | 0.923 | 0.922 | 0.788 | 0.540 | 0.271 | 0.501 | 0.836 |

### D – výrezy (coco1k, 1 000 obr.)
| konfigurácia | mAP | R@50 | R-prec. malé | stredné | veľké | nerel. ≥0,23 | čas obrazu |
|---|---|---|---|---|---|---|---|
| B/32 en, stredový štvorec (appka) | 0.526 | 0.647 | 0.186 | 0.341 | 0.648 | 0.028 | 1× |
| B/32 en, celá fotka (letterbox) | 0.509 | 0.617 | 0.206 | 0.325 | 0.635 | 0.029 | 1× |
| B/32 en, celok + 2×2 (max) | 0.573 | 0.685 | 0.190 | 0.375 | 0.702 | **0.091** | 5× |
| B/32 sk SkEnDict: appka → 2×2 | 0.345 → 0.359 | 0.409 → 0.421 | 0.117 → 0.119 | | | | 5× |
| SigLIP 2 sk, stredový štvorec | 0.589 | 0.664 | 0.248 | 0.390 | 0.667 | | 1× |
| SigLIP 2 sk, squash celej fotky (natívne) | **0.606** | 0.684 | 0.243 | 0.420 | 0.685 | | 1× |
| SigLIP 2 sk, celok + 2×2 | 0.603 | 0.686 | 0.216 | 0.392 | 0.693 | | 5× |
Záver D: výrezy pomôžu len slabému B/32 (+0,05 mAP en) a malým predmetom takmer nič; pri SigLIP 2 nič. 5× čas a miesto sa neoplatí.

### Prahy podobnosti (`results/prahy.txt`, sk dopyt)
| model / sada | relevantné p10/p50/p90 | nerelevantné p50/p99/p99,9 | prah → presnosť / úplnosť / priem. výsledkov |
|---|---|---|---|
| appka B/32 SkEnDict / COCO | 0.187 / 0.209 / 0.262 | 0.195 / 0.239 / 0.261 | 0.231 → 0.26 / 0.34 / 94 (relevantné a nerelevantné sa prekrývajú) |
| SigLIP 2 / Caltech | 0.093 / 0.124 / 0.147 | 0.021 / 0.080 / 0.100 | 0.089 → 0.60 / 0.93 / 24; 0.101 → 0.81 / 0.85 / 13 |
| SigLIP 2 / COCO | 0.009 / 0.050 / 0.108 | 0.010 / 0.068 / 0.092 | 0.079 → 0.75 / 0.41 / 40; 0.065 → 0.62 / 0.51 / 75 |
Absolútny prah 0,23 z appky je pre SigLIP 2 nepoužiteľný (kosínusy sú 0,0–0,17).

### Čas a veľkosť (ZMERANÉ na tomto CPU, `results/real_timing.tsv`; CPU zdieľané s inými agentmi, load ~9 → orientačné)
| model | súbor | 1 vlákno | 2 vlákna | načítanie sessie |
|---|---|---|---|---|
| B/32 obraz fp32 (appka dnes) | 352 MB | 85 ms | 62 ms | 0,5 s |
| B/32 obraz int8 dyn. | 96 MB | 24 ms | 20 ms | 0,2 s |
| XLM-R B/32 obraz int8 dyn. (v behu 3 061 obr.) | 95 MB | – | 27 ms | |
| SigLIP 2 obraz fp32 | 372 MB | 264 ms | 190 ms | 0,5 s |
| SigLIP 2 obraz 4-bit (MatMulNBits) | 61 MB | 284 ms | 206 ms | 0,15 s |
| SigLIP 2 obraz 8-bit (MatMulNBits) | 107 MB | 498 ms | 341 ms | 0,1 s |
| SigLIP 2 obraz int8 dyn. (kvalita padá) | 96 MB | 74 ms | 76 ms | 0,15 s |
| SigLIP 2 text fp32 | 1 129 MB | 100 ms | 109 ms | 1,6–2,5 s |
| SigLIP 2 text 4-bit + vnorenia int8 | 278 MB | 103 ms | 90 ms | 0,35–0,48 s |
| CLIP text fp32 (appka) | 254 MB | 59 ms | 58 ms | 0,4 s |
| ml text fp32 | 541 MB | 51 ms | 38 ms | 0,7–1,0 s |
Syntetické ViT s náhodnými váhami na nezaťaženom CPU (`vit_timing.tsv`): B/32 fp32 55 ms, B/16 fp32 172 ms, B/16-384 476 ms (2 vlákna);
4 vlákna nepomohli oproti 2. Index: 20 000 × 768 × fp16 = 30,7 MB (dnes 20 000 × 512 × fp32 = 41 MB); hľadanie hrubou silou
30 000 × 768 ≈ 9 ms (1 vlákno, x86).

## 3. Odporúčanie
**Model: SigLIP 2 B/16-224, `immich-app/ViT-B-16-SigLIP2__webli` @ commit 5f3fc29104ebcf51e9d893af57604badd51a3ea6**
- zdroj: `visual/model.onnx` SHA-256 fee10c729875dd203d94f396ac3d664e301d39c977ef6d92e7f467a2a716f0b0 (371 674 292 B),
  `textual/model.onnx` fc9991b415d7d0fac7ed540e875fd08a647c8a1abba99f12542531b004c4b68f (1 129 435 819 B),
  `textual/tokenizer.json` 220c63d496e0c14e63eb656c91e0215e926202e4c74b1f089e09f1920d779b04 (34 362 885 B).
- do telefónu odvodené súbory (vyrobené tu, ORT 1.29 kvantizér, opset 19, IR 9; **na Androide/ORT 1.20 neoverené**):
  `siglip2/visual/model_w4.onnx` 61 MB SHA-256 043e6c6fa5b0989694c60166dfef236bacb5990c0afaa70b55e3d669e44c5f02 (MatMulNBits 4 b, blok 32, symetr.),
  `siglip2/textual/model_q8row.onnx` 278 MB SHA-256 3dbb2a154dde49dbc01b3cc9852b15b6ce4dd92dcdff476c40156b0ee8022390
  (MatMulNBits 4 b + tabuľka vnorení int8 so škálou po riadkoch, `emb_rowq.py`). Strata kvality: mAP sk 0.914 → 0.912 (Caltech), 0.598 → 0.596 (COCO text).
  **Nepoužiť dynamickú int8 kvantizáciu** (quantize_dynamic) – pri SigLIP 2 zhodí slovenčinu (obraz 0.685, text 0.433).
  Odvodené súbory treba hostovať samostatne (napr. GitHub Release) s pevnou SHA-256; licenciu SigLIP 2 (Apache-2.0 podľa Google) over.
- Ďalšie zmenšenie textu (ODHAD, nevyrobené): v slovníku 256 000 tokenov je 114 353 latinkových malými písmenami + bajty;
  orezanie na ne → ~88 MB vnorení + ~45 MB zvyšok ≈ 135 MB; všetky tokeny mojich 148 dopytov do tejto podmnožiny patria (overené).
- Predspracovanie: celá fotka **squash** na 224×224 (bez výrezu, bikubicky), mean = std = 0,5, RGB, CHW, float32 [1,3,224,224];
  vstup `image`, výstup `embedding` [1,768] → L2. Dekódovanie ≤ 512 px ako dnes stačí.
- Text: open_clip „canonicalize" = malé písmená, odstrániť interpunkciu (string.punctuation), zlúčiť medzery; **diakritiku ponechať**
  (bez nej mAP 0.914 → 0.739); tokenizácia Gemma BPE (normalizér: medzera → „▁", split na medzere, 580 604 merges, byte-fallback
  `<0xNN>`), na koniec `<eos>`(1), bez `<bos>`, doplniť `<pad>`(0) na 64, typ int32, vstup `text` [1,64], výstup `embedding` [1,768] → L2.
  V Kotline bez novej knižnice: upraviť BPE z clip/ClipTokenizer.kt (bez bajtovej mapy GPT-2, so „▁" a byte-fallback), merges/vocab
  predkonvertovať z 34 MB tokenizer.json do kompaktného súboru. Odhad ~150 riadkov. Overiť zhodu id s `tokenizers` na ~1 000 dopytoch v teste.
- Radenie: podľa kosínusu zostupne (nie podľa názvu/dátumu). Prah: kosínus ≥ **0,08** (COCO: presnosť 0,75/úplnosť 0,41;
  Caltech pri 0,089: 0,60/0,93) a vždy ukázať aspoň top 20 aj pod prahom ako „menej isté"; top-N až po filtri priečinka/viditeľnosti.
  Šablónu „a photo of" nepoužívať (en_foto bola všade mierne horšia).
- Index: nový prestaviteľný index (napr. clip2.db, model_id = SigLIP2-B16-224-w4, 768 × fp16 = 1 536 B/fotku → 20 000 fotiek ≈ 31 MB);
  starý B/32 index ponechať, kým nový nedobehne.
- Čas indexovania 20 000 fotiek na Xiaomi 15 (ODHAD): tu 190–206 ms/obr. na 2 vláknach x86; Oryon podľa FLOP/jadro podobne až 2× pomalšie
  → 0,2–0,45 s/obr. + dekódovanie ~20–40 ms → **≈ 1,2–2,7 h čistého CPU** (dnes B/32 fp32 ≈ 0,4–0,7 h). Rozložiť do viacerých
  okien spracovania; overiť na telefóne (MatMulNBits accuracy_level=4 = int8 výpočet môže na ARM s i8mm zrýchliť; tu na x86 nezrýchlil: 217 ms).
- Slovenský dopyt priamo: **áno**, SK dosahuje 93 % (Caltech) a 85 % (COCO) mAP anglického dopytu; slovník SkEnDict netreba.

**Rýchla záloha, ak je SigLIP 2 na telefóne priťažký: XLM-R base + ViT-B/32** (`immich-app/XLM-Roberta-Base-ViT-B-32__laion5b_s13b_b90k`
@111f6ddc; obraz int8 dyn. 95 MB SHA-256 84c67d55…cbca, 27 ms/obr. ≈ 3× rýchlejší než SigLIP 2; text 4-bit+emb8 248 MB fb66971d…b387).
mAP sk 0.79 (Caltech) / 0.50 (COCO) – výrazne lepší než dnes (0.15 / 0.33), horší než SigLIP 2 (0.91 / 0.60). Tokenizér Unigram
(SentencePiece) – v Kotline treba Viterbi (~100 riadkov navyše), `<s>…</s>`, pad 1 na 77.

**Okamžitá oprava bez preindexovania (0.68): B – ajaleksa text-multilingual** k existujúcim B/32 vektorom: mAP sk 0.41 / 0.40
(dnes 0.15 / 0.33), mikroskop na 1. mieste. Text 541 MB fp32 (už je v appke ako voliteľný, clip/ClipMlModels.kt) – zapnúť ako predvolený
pre SK dopyty; zahodiť absolútny prah 0,23.

## 4. Alternatívy mimo CLIP (literatúra, NEOVERENÉ; názor)
| prístup | veľkosť | cena/fotku na telefóne (odhad) | verdikt |
|---|---|---|---|
| Florence-2-base popisky | 0,23 B | 1–3 s (autoregresívne generovanie) | nie: 20 000 fotiek = 6–17 h, EN text, malé predmety vynechá |
| SmolVLM-256M | 0,26 B | 1–4 s | nie |
| Moondream 2 | 1,9 B | > 5 s | nie |
| RAM++ (4 585 značiek, Swin-L 384) | ~0,45 B | ≈ 10× B/32 | nie: ťažký, uzavretý zoznam značiek |
| zero-shot značky z uložených vektorov SigLIP 2 (napr. 1 000 SK pojmov) | 0 | ~0 (skalárny súčin) | áno: „Predmety", našepkávanie |
Názor: VLM stoja 20–100× viac výpočtu než vektor a porušujú „nič nesmie bežať trvalo na pozadí"; zisk pri malých predmetoch nemajú
istý. Lepšie: silnejší viacjazyčný vektorový model (merané vyššie) + značky odvodené z vektorov.

## 5. Čo NEBOLO overené
- Beh na telefóne (ORT Android 1.20: podpora MatMulNBits a skutočná rýchlosť Oryon); časy telefónu sú odhad.
- `IacobIonut01/Gallery` *_quant modely (401) – len náhrada int8 immich.
- nllb-clip-base-siglip (384 px: syntetický čas 10× B/32, text 1,66 GB) a jina-clip-v2 – vynechané pre cenu, kvalita nezmeraná.
- Fotky z telefónu (20:9, nočné, dokumenty) – COCO/Caltech sú iné rozdelenie; poradie modelov odhadom platí, absolútne čísla nie.
- Orezaný slovník SigLIP 2 (len výpočet veľkosti), w4 obraz SigLIP 2 na COCO (len Caltech), accuracy_level=4 kvalita.
