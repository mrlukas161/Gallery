# Hosting modelu SigLIP 2 pre Galériu+ – odkiaľ ho telefón stiahne a pod akou licenciou

Kľúč „hosting", 2026-12-08. V /home/user/gallery sa nič nemenilo, nič sa nepushlo ani nezverejnilo.
Strom appky: 796bd5fdc (tree 3682bd09). Všetko je v tomto priečinku:
`<scratchpad>/diag/siglip2/hosting/`.

Značky: **[Z]** = zmerané/overené tu spustením, **[D]** = prečítané v dokumentácii (odkaz), **[O]** = odhad alebo názor.

---

## 0. Zhrnutie a odporúčanie

**Odporúčam:** vlastné odvodené súbory (obraz `model_w4.onnx` 61 MB + text `model_q8row.onnx` 278 MB, spolu 339 MB,
mAP sk 0,912 na ORT 1.20 [Z]) dať ako **prílohy nemenného vydania GitHubu** v repozitári appky s pevným tagom
`siglip2-models-v1`. Vydanie vyrobí **workflow GitHub Actions** z vetvy bez histórie `models/siglip2-v1`, ktorú vývojová relácia
pushne sama. Tá istá vetva potom slúži ako prvá záloha cez `raw.githubusercontent.com` pripnutý na SHA commitu.

**Od používateľa (Lukáš) treba:**
1. Zapnúť GitHub Actions v repozitári (už aj tak čaká v úlohe #11): Settings → Actions → General → „Allow all actions…" → Save. **2–3 kliknutia.**
2. Odporúčané: Settings → General → sekcia „Releases" → zaškrtnúť **Enable release immutability** (zapnúť pred vytvorením vydania). **2 kliknutia.** [D: immutable-releases, prevent-release-changes]
3. Nič viac. Účet na Hugging Face netreba.

**Dve zálohy (v poradí):**
1. Tie isté bajty z vetvy `models/siglip2-v1` cez `https://raw.githubusercontent.com/mrlukas161/gallery/<plné SHA commitu>/…`, text rozdelený na 3 časti pod 100 MiB (SHA-256 každej časti aj celku).
2. Hotové verejné súbory, ktoré existujú bez nás, sú v rovnakom vektorovom priestore (index netreba prestavať) a bežia na ORT 1.20:
   `onnx-community/siglip2-base-patch16-224-ONNX` `onnx/vision_model_q4.onnx` (63 MB) + `onnx/text_model_q4f16.onnx` (443 MB) = 506 MB, mAP sk **0,911** [Z], Apache-2.0.
   Núdzová cesta cez pôvodné súbory immich (372 + 1 129 MB) sa neoplatí – viac v časti 4.

Pred vydaním sa NEDÁ overiť, že telefón (ORT Android 1.20, Oryon) načíta odvodené súbory – tu je to overené len s Python ORT 1.20.0 na x86 [Z].

---

## 1. Hotové verejné ONNX varianty SigLIP 2 base patch16 224

### 1.1 Čo existuje (verejné API Hugging Face) [Z]
Vyhľadávanie: `https://huggingface.co/api/models?search=…` pre 8 výrazov (siglip2, siglip2-base, SigLIP2__webli, ViT-B-16-SigLIP2, „siglip2 onnx"…),
617 unikátnych modelov, z toho ~90 s „base" a 224/onnx v názve. Stromy súborov: `api/tree_*.json` (revízia = `sha` z `api/models/<id>`).

| repozitár @ revízia | licencia (karta) | relevantné súbory (B) | poznámka |
|---|---|---|---|
| **onnx-community/siglip2-base-patch16-224-ONNX** @dedd1e35000301332db9d8d769b3c0f9d5af72ad | apache-2.0 | vision_model_q4 63 267 466 · vision_model_bnb4 57 554 105 · vision_model_q4f16 54 630 849 · vision_model_int8/uint8/quantized 94 553 333 · vision_model fp32 371 807 752 · text_model_int8/uint8/quantized 283 438 275 · text_model_q4f16 442 779 433 · text_model_q4 842 825 868 · text_model_bnb4 837 517 980 · text_model fp32 1 129 469 657 · tokenizer.json 34 363 039 | oficiálny „community" export pre Transformers.js, 40 238 stiahnutí; posledná zmena 2026-12-07 |
| Ishannaik/siglip2-base-onnx @d2c569c2f2e1a060ed47d0d0d4c8702be640bd91 | apache-2.0 (README prázdny, 31 B) | text_encoder_cpu_fc2fp32 369 316 922 · text_encoder_int8 283 988 265 · vision_encoder_cpu_nb8 105 455 050 · vision_encoder_int8 99 932 767 · fp16 a fp32 varianty | súkromný účet, vytvorené 2026-11-18, 0 stiahnutí → riziko zmiznutia |
| Domeusai/siglip2-base-224-int8 @bd8df39421128fda3498b056dd0fd2103d336c8d | apache-2.0 | siglip2_b224_q_l5.onnx 108 769 063 (len obraz) | dynamická int8 okrem `layers.5/mlp/fc2` (README) |
| rx0625/lumina-siglip2-base-onnx @11d4883b… | **bez licencie** | vision.onnx 94 737 653, text.onnx 283 438 275 | obraz má 256 záplat → je to **patch16-256**, nie 224 [Z]; vylúčené |
| immich-app/ViT-B-16-SigLIP2__webli @5f3fc29104ebcf51e9d893af57604badd51a3ea6 | **bez licencie** v repozitári | visual 371 674 292, textual 1 129 435 819 | dnešný zdroj merania; kópie: zzksrv/…, henrylibai/… (rovnaké SHA) |
| upshift/…-224-onnx, opoeci6/…, pompompom/…, SortaPhotos/…, eyepop-ai/…, bopbopbop123/…, Lumilio-Photos/…, AXERA-TECH/…, horrible/…, diegohh/… | rôzne | len fp32 (≥ 1,5 GB spolu) alebo fp16 (≥ 750 MB spolu) | nad limit ~450 MB; nesťahované |
| litert-community/SigLIP2-base-patch16-224, mlboydaisuke/…-LiteRT, …-ExecuTorch, mlx-community/…, keras/… | – | iné formáty než ONNX | nepoužiteľné s ONNX Runtime |

### 1.2 Kandidáti stiahnutí a zmeraní
Postup = `benchmark/bench2.py`: Caltech-256 (3 061 obr.), 60 slovenských dopytov, dekódovanie ako appka (≤ 512 px), **squash** celej fotky
na 224×224 bikubicky, mean = std = 0,5; text: open_clip „canonicalize" (malé písmená, bez interpunkcie), diakritika ponechaná, `<eos>` na konci,
doplnenie `<pad>`=0 na 64. Môj skript `scripts/heval.py` reprodukuje referenciu presne: immich fp32 text × immich fp32 obraz = mAP sk **0,9138**
(benchmark: 0,9138) [Z]. Beh: venv s **onnxruntime 1.20.0** (`venv120`), 2 vlákna, `nice -n 15`.

**Rozdiely exportu Transformers (onnx-community, Ishannaik, Domeusai) oproti immich** [Z]:
- obraz: vstup `pixel_values` (immich `image`), výstup `pooler_output` (Domeusai `emb`; immich `embedding`); predspracovanie v
  `preprocessor_config.json` je squash 224, mean/std 0,5, ale `resample: 2` = **bilineárne** (immich `preprocess_cfg.json`: bikubicky).
  Meral som bikubicky (ako immich a odporúčanie benchmarku); vplyv bilineárneho som nemeral.
- text: vstup `input_ids` **int64** (immich `text` int32), výstup `pooler_output` (Ishannaik `text_features`); tokenizer.json iný súbor
  (SHA-256 cb9140fa… vs immich 220c63d4…), ale po kanonizácii a doplnení na 64 dáva **rovnaké id** na všetkých 123 testovaných reťazcoch
  (rozdiel bol len v zabudovanom doplnení na 64 v HF súbore) [Z]. Model berie posledný token (pozícia 63), takže doplnenie na presne 64 je povinné.
- všetky dobré varianty sú v **rovnakom priestore vnorení** ako immich (krížové páry obraz×text z rôznych zdrojov dávajú 0,908–0,914) → zmena zdroja
  nevyžaduje prestavať index [Z].

### 1.3 Výsledky (Caltech, 60 SK dopytov, ORT 1.20.0, x86, 2 vlákna) [Z]
Obraz × text (mAP sk / sk bez diakritiky / en):

| kandidát (obraz + text) | veľkosť spolu | mAP sk | bez diakr. | en | ORT 1.20 | čo by appka robila inak |
|---|---|---|---|---|---|---|
| **vlastné: immich w4 (61,1 MB) + q8row (277,9 MB)** | **339 MB** | **0,912** | 0,732 | 0,976 | áno | nič navyše (vstupy `image`, `text` int32) |
| onnx-community vision_q4 (63,3) + text_q4f16 (442,8) | 506 MB | **0,911** | 0,735 | 0,977 | áno | `pixel_values`/`pooler_output`, text `input_ids` int64; nad limit 450 MB |
| onnx-community vision_q4 (63,3) + Ishannaik text_cpu_fc2fp32 (369,3) | **432 MB** | **0,913** | 0,716 | 0,978 | áno | dva rôzne zdroje; Ishannaik súkromný účet bez README |
| onnx-community vision_bnb4 (57,6) + text_q4f16 | 500 MB | 0,908 | 0,737 | 0,977 | áno (operátor `MatMulBnb4`) | ako vyššie |
| Domeusai int8 obraz (108,8) + vlastný q8row | 387 MB | 0,911 | 0,730 | 0,976 | áno | obraz **72 ms** namiesto 146 ms (2× rýchlejší, pozri 1.4) |
| onnx-community vision_q4 + **text_int8** (283,4) | 347 MB | **0,429** | 0,281 | 0,972 | áno | nepoužiteľné – slovenčina padá |
| onnx-community **vision_quantized** (uint8 dyn., 94,6) + text_int8 | 378 MB | **0,292** | 0,211 | 0,739 | áno | nepoužiteľné |
| Ishannaik vision_cpu_nb8 (105,5) + text_cpu_fc2fp32 | 475 MB | – | – | – | **nie**: `MatMulNBits … Only 4b quantization is supported` | (na ORT 1.29 sa načíta) |
| onnx-community **vision_int8** (94,6) | – | – | – | – | **nie**: `Could not find an implementation for ConvInteger(10)` | (na ORT 1.29 sa načíta) |

Samotné textové modely so stálym obrazom (immich fp32 vektory z benchmarku): imm_fp32 0,9138; imm_q8row 0,9116; oc_q4f16 0,9108;
ish_fc2fp32 0,9102; oc_int8 0,4068; oc_uint8 0,4059; ish_int8 0,3979. Kosínus voči fp32 (sk dopyty, priemer/min): q8row 0,997/0,991,
oc_q4f16 0,996/0,982, ish_fc2fp32 0,996/0,986, oc_int8 0,888/0,766.
Samotné obrazové: kosínus voči immich fp32 (3 061 fotiek, priemer/min): imm_w4 0,963/0,832; oc_q4 0,966/0,835; oc_bnb4 0,969/0,844;
oc_q4f16 0,966/0,835; Domeusai 0,989/0,920; oc_quantized 0,759/0,390.
Časy (x86, 2 vlákna, zaťažený stroj – orientačné): obraz imm_w4 146 ms, oc_q4 150, oc_bnb4 179, oc_q4f16 181, Domeusai 72, oc_quantized 58;
text na dopyt: q8row 57 ms, oc_q4f16 65, ish_fc2fp32 35, oc_int8 25.

### 1.4 Vedľajšie zistenia (pre iné línie)
- **ORT 1.20 nevie MatMulNBits s 8 bitmi** (`nbits_ == 4 was false`) [Z]. Benchmarkový `model_w8.onnx` (MatMulNBits 8 b) by teda na telefóne s 1.20
  nebežal; `model_w4.onnx` a `model_q8row.onnx` sa na 1.20.0 načítajú a dávajú 0,912 [Z].
- Pád slovenčiny pri dynamickej int8 kvantizácii textu **nespôsobuje tabuľka vnorení**: Ishannaik `text_encoder_cpu_fc2fp32` má vnorenia uint8 (196 MB, rovnako ako
  oc_int8) a podľa počtu operátorov (12 MatMul navyše vo fp32 oproti text_encoder_int8) necháva vo fp32 len `fc2` MatMul – a dáva 0,910 [Z]. Príčina je v kvantizácii aktivácií `fc2`.
  Z toho plynie možné ďalšie zmenšenie textu (vnorenia uint8 + 4-bit MatMul ≈ 240 MB) – **[O], nevyrobené**.
- Domeusai obraz (dynamická int8, `fc2` vrstvy 5 ostáva fp32) je 2× rýchlejší než w4 pri rovnakej kvalite (0,911) [Z na x86]; na ARM nezmerané.
  Ak bude indexovanie na telefóne priťažké, stojí za meranie (109 MB, Apache-2.0).

---

## 2. Vlastné uloženie odvodených súborov

Dokumentácia GitHubu: docs.github.com je z tejto relácie zablokovaná proxy, preto citujem **zdrojové súbory dokumentácie** z repozitára
`github/docs` (vetva main, stiahnuté 2026-12-08 cez raw.githubusercontent.com, kópie v `docs/`); verejné adresy stránok sú uvedené pri každom citáte.
Premenné šablón som rozriešil zo súborov `data/variables/large_files.yml` a `releases.yml` (tiež v `docs/`).

### 2a. Prílohy vydania (GitHub Releases)
- **Limit** [D, https://docs.github.com/en/repositories/releasing-projects-on-github/about-releases]: „Up to 1000 release assets may be associated
  with a single release. Each file included in a release must be under 2 GiB. There is no limit on the total size of a release, nor bandwidth usage."
  To isté [D, https://docs.github.com/en/repositories/working-with-files/managing-large-files/about-large-files-on-github#distributing-large-binaries]:
  „We don't limit the total size of the binary files in the release or the bandwidth used to deliver them."
- **Stálosť adresy**: `https://github.com/<o>/<r>/releases/download/<tag>/<súbor>` [D, linking-to-releases]. Tag sa dá presunúť a príloha zmazať,
  okrem **nemenných vydaní**: „Git tags cannot be moved… Release assets cannot be modified or deleted… you cannot reuse the same tag name"
  [D, https://docs.github.com/en/code-security/concepts/supply-chain-security/immutable-releases]. Zapnutie: Settings → Releases → Enable release
  immutability, platí len pre budúce vydania [D, …/prevent-release-changes].
- **Presmerovanie a Range** [Z] na existujúcej prílohe `gallery-93-foss-release.apk` (71 538 775 B) v repozitári appky (cez API, lebo github.com je tu
  blokovaný): odpoveď **302** na `release-assets.githubusercontent.com/…?…&se=<čas>&sig=…` – podpísaná adresa platí **~1 hodinu** (se = 02:14:30 UTC pri
  požiadavke 01:13:47 UTC). Požiadavka `Range: bytes=0-1023` → **206**, `Accept-Ranges: bytes`, `Content-Range: bytes 0-1023/71538775`;
  `Range: bytes=71538000-` → 206, 775 B. Server Azure Blob za Fastly, ETag `"0x8DF4B9D1BBEDF7B"`.
  Dôsledok: pokračovanie sťahovania funguje, ale appka musí pri každom pokuse začať od adresy github.com (presmerovanie nekešovať) – súčasný
  `ModelDownload.connect()` to robí.
- **Nevyskúšané** [nie Z]: priama adresa `github.com/…/releases/download/…` (github.com je z relácie zablokovaný); obmedzenie počtu požiadaviek
  na sťahovanie príloh (dokumentácia neuvádza).
- **Pozor** [Z]: v repozitári sú 2 návrhy vydaní (`draft: true`) s adresami `…/download/untagged-ceafd6d4…/…` – adresa návrhu je dočasná, vydanie
  musí byť zverejnené.
- **Kto ho vytvorí**: vývojová relácia nie (403). Workflow s `permissions: contents: write` áno – repozitár to už robil: vydania v0.66.0-build104 až
  v0.67.3-build109 má autora `github-actions[bot]` [Z, API], workflow `.github/workflows/build-apk.yml` (`gh release create`) [Z].
  `workflow_dispatch` sa dá spustiť z UI len ak je workflow vo **východzej vetve** [D, https://docs.github.com/en/actions/reference/workflows-and-actions/events-that-trigger-workflows#workflow_dispatch];
  preto navrhujem spúšťač `push` na vetvu `models/siglip2-v1` (GITHUB_SHA = „Tip commit pushed to the ref" [D, tamže #push]) – workflow sa
  berie zo pushnutého commitu, netreba nič mergovať do main. **To, že sa workflow z vetvy bez histórie spustí, som neoveril** (Actions sú vypnuté).
  Návrh: `navrh/models-release.yml` (poskladá časti, `sha256sum -c`, `gh release create … --latest=false`, ak vydanie už existuje, nič nemení).
- **Kliky používateľa**: 2–3 (zapnúť Actions) + 2 (nemenné vydania). Bez Actions ručne: stiahnuť 2 súbory z vetvy (alebo od nás) → Releases →
  Draft a new release → tag → pretiahnuť súbory → Publish: ~8 klikov + prenos 340 MB dole aj hore.
- **Riziká**: zmazanie vydania/repozitára vlastníkom; zmena podmienok GitHubu („Excessive Service Use… throttle your file hosting" [D, Acceptable Use
  Policies §9]); pri jednom používateľovi zanedbateľné [O].
- **Nová verzia modelu**: nový tag (`siglip2-models-v2`), nové SHA-256 v appke; starý tag ostáva pre staré verzie appky.

### 2b. Vetva bez histórie + raw.githubusercontent.com s pevným SHA commitu
- **Limity** [D, about-large-files-on-github]: varovanie nad **50 MiB**, súbor nad **100 MiB** je zablokovaný; cez prehliadač najviac 25 MiB;
  repozitár „ideally less than 1 GB, and less than 5 GB is strongly recommended". Repozitár appky má dnes 307 315 KB ≈ 300 MB (API `size`) [Z].
- **Časti** [Z]: `parts/` – text rozdelený `split -b 95000000` na 3 časti (95 000 000 + 95 000 000 + 87 874 981 B, každá < 100 MiB, ale > 50 MiB → git
  vypíše varovanie, push prejde). Spojenie `cat` dáva presne SHA-256 3dbb2a15… [Z]. Obraz w4 (61 MB) môže ísť v jednom kuse.
  Kompresia gzip-6: w4 61,1 → 56,5 MB, q8row 277,9 → 255,3 MB → repozitár narastie o **≈ 310 MB** na verziu modelu [Z/O].
- **Správanie raw.githubusercontent.com** [Z] (súbory `tesseract-ocr/tessdata/main/chi_tra.traineddata` 59 MB a `mrlukas161/gallery/<SHA 796bd5fdc…>/…/slk.traineddata`):
  HTTP/2 206 na Range, `accept-ranges: bytes`, `cache-control: max-age=300`, Fastly; celé stiahnutie 59 MB = 200, a pokračovanie `Range: bytes=30000000-`
  = 206 s presne zvyšnými 29 025 073 B, spojené SHA-256 sa zhoduje s celým [Z]. Názov repozitára nezáleží na veľkosti písmen (`gallery` aj `Gallery` → 206),
  funguje aj skrátené SHA; neexistujúci súbor → 404 [Z]. ETag **nie je** SHA-256 obsahu (slk: ETag 287af405…, SHA-256 fbcc400a…) – kontrolu robí appka.
- **Pravidlá**: dokumentácia raw.githubusercontent.com spomína len ako miesto na surové súbory [D, repository-limits]; limit počtu požiadaviek ani
  prenosu **nie je zdokumentovaný** (nevyskúšané). Odporúčanie GitHubu: „Store programmatically generated files outside of Git, such as in object storage"
  [D, repository-limits] a „Git is not designed to serve as a backup tool" [D, about-large-files] – binárky v gite sú mimo zámeru.
- **Stálosť**: adresa s plným SHA sa nemení, kým je commit dosiahnuteľný z vetvy/tagu. Po zmazaní vetvy môže commit zmiznúť (GC) – **neoverené, kedy**.
  Preto vetvu nemazať a ideálne na ňu dať aj tag (pushovanie tagov reláciou neoverené).
- **Kliky používateľa**: 0. Vývojová relácia vie pushnúť vetvu sama.
- **Riziká**: nafúknutie repozitára (každý, kto klonuje všetky vetvy, stiahne +310 MB; `git clone --depth`/`--single-branch` nie); prípadný e-mail od
  podpory pri nadmernej záťaži [D, about-large-files]. Alternatíva bez nafúknutia: samostatný verejný repozitár `mrlukas161/galeria-modely` – používateľ ho
  musí vytvoriť (~4 kliky) a relácii pridať prístup.
- **Nová verzia**: nový commit/vetva `models/siglip2-v2`, nové SHA v appke; staré ostávajú.

### 2c. Git LFS
[D, https://docs.github.com/en/billing/concepts/product-billing/git-lfs + data/variables/large_files.yml]: GitHub Free: **10 GiB úložiska a 10 GiB
prenosu mesačne**; súbor do 2 GB (Free/Pro) [D, about-git-large-file-storage]. „When you download a Git LFS file, the bandwidth you use is included in the
repository owner's bandwidth usage." Pri prekročení bez platobnej metódy „Git LFS support is disabled on your account until the next month".
Pri 340 MB na inštaláciu = **~30 stiahnutí mesačne** a každé klonovanie s LFS ide z tej istej kvóty → **nevhodné** [O]. Neoverované (relácia nemá LFS repozitár).

### 2d. Iné bezplatné verejné úložiská
| služba | účet používateľa | stav overenia |
|---|---|---|
| Hugging Face | áno (predpoklad: nemá) | – |
| Zenodo (CERN), Internet Archive | áno (Zenodo sa dá prihlásiť cez GitHub) | hostitelia z relácie **zablokovaní**, limity neoverené |
| jsDelivr `/gh/<o>/<r>@<sha>/<súbor>` (zrkadlí GitHub, bez účtu) | nie | README jsDelivr [D, raw github.com/jsdelivr/jsdelivr README]: „There are no bandwidth limits", súbory sa po prvom prístupe ukladajú natrvalo; **limit veľkosti súboru pre /gh/ README neuvádza** (staršie kópie spomínajú 20 MB – neoverené); cdn.jsdelivr.net z relácie zablokovaný → **neoverené** |
| GitHub Pages | nie (ten istý GitHub) | [D, github-pages-limits]: stránka ≤ 1 GB, „soft bandwidth limit of 100 GB per month"; nasadenie ide cez Actions → neprináša nič navyše oproti 2a/2b |
Rozumná ďalšia možnosť bez účtu teda nie je overená; jsDelivr by mohol byť 3. zrkadlom tej istej vetvy, ak by sa limit overil (časti < 20 MB).

---

## 3. Licencie

- **Váhy SigLIP 2**: karta `google/siglip2-base-patch16-224` @75de2d55ec2d0b4efc50b3e9ad70dba96a7b2fa2: `license: apache-2.0` [Z, README.md];
  `timm/ViT-B-16-SigLIP2` @eee10eff…: apache-2.0, dataset webli [Z, API]; big_vision README: „everything in the big_vision codebase (including models and colabs)
  is released under the Apache2 license" [D, raw github.com/google-research/big_vision/main/README.md]. **Pozor**: `README_siglip2.md` v big_vision hovorí
  „All software is licensed under the Apache License, Version 2.0 … All other materials are licensed under … CC-BY 4.0" [D] – či sú váhy „software" alebo
  „other materials", nie je jednoznačné. Bezpečné je splniť obe (Apache §4 aj CC BY 4.0 vyžadujú uvedenie autora, odkaz na licenciu a vyznačenie zmien) – [O, nie právna rada].
  Súbor NOTICE v google/… ani big_vision neexistuje (strom repozitára, `NOTICE` → 404) [Z].
- **Export immich**: HF repozitár nemá licenciu ani LICENSE súbor (strom: README, config, modely, tokenizér) [Z]; README: „ONNX exports for the associated CLIP
  model by OpenCLIP" [Z]. Kód immich je AGPL-3.0 [Z, LICENSE], open_clip MIT [Z]. Export je mechanický prevod váh Apache-2.0 – že by immich uplatňoval práva
  na samotné ONNX súbory, nie je nikde uvedené [O]. **Ak chceme neistotu odstrániť**: rovnaké odvodené súbory sa dajú vyrobiť z `onnx-community/…-ONNX`
  fp32 exportu (výslovne apache-2.0) – rovnaký priestor vnorení je overený (časť 1.3), kvantizáciu by bolo treba zopakovať a zmerať [O].
- **Čo vyžaduje šírenie UPRAVENÝCH súborov** – Apache 2.0 §4 [D, text v `lic/big_vision_LICENSE`]: (a) dať príjemcom kópiu licencie; (b) „cause any modified
  files to carry prominent notices stating that You changed the files"; (c) zachovať pôvodné oznámenia o autorstve; (d) NOTICE, ak existuje (neexistuje).
  Konkrétne: k vydaniu priložiť `LICENSE-Apache-2.0.txt` a `NOTICE.txt` (návrh v `navrh/NOTICE.txt` – autor Google LLC 2025, zdroj, zoznam zmien:
  4-bit MatMulNBits, vnorenia int8 po riadkoch, prepis tokenizéra), rovnaký text do poznámok vydania a README vetvy; voliteľne aj do `metadata_props` v ONNX.
- **Čo má uviesť appka**: dnes **nikde** neuvádza licencie modelov ani ONNX Runtime, MediaPipe, Tesseract – `launchAbout()` v
  `app/src/main/kotlin/org/fossify/gallery/extensions/Activity.kt:148-150` posiela do `startAboutActivity` len pevné príznaky Fossify (Glide, Picasso, ExoPlayer…)
  [Z, grep]. Návrh: v Nastaveniach pri hľadaní (alebo v O aplikácii) položka „Licencie modelov": „Hľadanie podľa popisu používa model SigLIP 2 (© 2025 Google LLC,
  licencia Apache 2.0). Súbory sú upravené (zmenšené kvantizáciou) – zoznam zmien je pri vydaní siglip2-models-v1." + odkaz na text licencie. Rovnako chýba
  oznámenie pre ONNX Runtime (MIT) – existujúca medzera, nie súčasť tejto línie.

---

## 4. Záloha – poradie zdrojov a správanie appky

### Ako sa appka správa dnes [Z, kód 796bd5fdc]
- `ClipModels.downloadAny` skúša `Source(url, sha256)` po poradí, prijme prvý súbor so zhodným SHA-256 a minimálnou veľkosťou; inak zmaže a skúsi ďalší.
- `ModelDownload.fetch`: presmerovania ručne (max 6, aj relatívne Location), sťahuje do `.part`, SHA-256 počas sťahovania; **pri prerušení, chybe siete
  alebo zastavení sa `.part` zmaže a ďalší pokus začína od nuly – Range/pokračovanie nie je**. Timeout spojenia 30 s, čítania 60 s.
- Mobilné dáta: kontroluje sa len **pred** začiatkom (`IndexingService.modelDownloadOk`, `allTasks`, Nastavenia/SearchScreen pýtajú potvrdenie). Ak Wi-Fi
  počas sťahovania vypadne a telefón prejde na mobilné dáta, sťahovanie pokračuje (v `ModelDownload` sa sieť nekontroluje).
- Už nainštalovaný model sa ďalej nekontroluje (len veľkosť).

### Navrhované poradie (pre obraz aj text zvlášť)
1. **Vydanie GitHub** `https://github.com/mrlukas161/Gallery/releases/download/siglip2-models-v1/siglip2-visual-w4.onnx` (SHA-256 043e6c6f…) a
   `…/siglip2-textual-q8row.onnx` (3dbb2a15…).
2. **raw z vetvy** `https://raw.githubusercontent.com/mrlukas161/gallery/<SHA>/siglip2-visual-w4.onnx` a text po častiach `…part00..02`
   (b622c259…, 779b8e84…, e7ec9dbc…; celok 3dbb2a15…).
3. **onnx-community @dedd1e35** `onnx/vision_model_q4.onnx` (03e61be2…, 63 MB) a `onnx/text_model_q4f16.onnx` (596e6792…, 443 MB) – iné vstupy
   (`pixel_values`/`input_ids` int64/`pooler_output`), mAP 0,911, index ostáva platný. Text je o 165 MB väčší → na mobilných dátach osobitné potvrdenie.
4. **Pôvodné immich @5f3fc291** – **neodporúčam ako automatickú núdzovku**: text 1 129 MB (spolu 1,5 GB), načítanie sessie 1,6–2,5 s a pamäť ~1,1 GB+ (benchmark);
   kvalitou nič nepridá (0,914 vs 0,911). Ak vôbec, len obraz fp32 (372 MB) ako 4. zdroj obrazu a iba na Wi-Fi s potvrdením [O].

### Čo z toho plynie pre kód (návrh pre líniu, nie implementované)
- `Source` rozšíriť o: zoznam častí (url + sha256 + dĺžka) a SHA-256 celku, mená vstupu/výstupu a typ vstupu textu (int32/int64), lebo zdroj 3 má iné.
- Pokračovanie sťahovania: pri existujúcom `.part` najprv dopočítať SHA-256 z disku, poslať `Range: bytes=<dĺžka>-`, prijať len 206 so zhodným začiatkom
  `Content-Range`, inak začať odznova (overené, že GitHub Releases aj raw Range podporujú [Z]; HF tiež: 206 cez `us.aws.cdn.hf.co` [Z]). Pri častiach stačí
  pokračovať po celých častiach. Pri 278 MB na nestabilnej sieti to veľmi pomôže [O].
- Kontrolu mobilných dát robiť aj medzi časťami/blokmi, nielen pred začiatkom.
- Výmena modelu: nový tag + nové SHA v appke; model_id v novom indexe (clip.db je prestaviteľný) zmeniť len ak sa mení priestor vnorení – pri inej kvantizácii
  tých istých váh netreba (krížové páry ~0,91 [Z]).

---

## 5. Príkazy na zopakovanie
```
H=<scratchpad>/diag/siglip2/hosting
python3 -m venv $H/venv120 && $H/venv120/bin/pip install onnxruntime==1.20.0 "numpy<2.3" pillow tokenizers
$H/scripts/fetch_cand.sh $H/scripts/cand.txt          # sťahovanie s pevnou revíziou + SHA-256 = LFS oid z api/tree_*.json
python3 -I $H/scripts/ops.py <model.onnx…>             # operátory, opset
$H/venv120/bin/python -I $H/scripts/inspect.py <…>     # načítanie v ORT 1.20 + vstupy/výstupy
$H/scripts/run_txt.sh ; $H/scripts/run_img.sh          # hodnotenie (výsledky: results/scores.jsonl, run_txt.log, run_img.log)
curl -sS -D - -o /dev/null -r 0-1023 https://raw.githubusercontent.com/tesseract-ocr/tessdata/main/chi_tra.traineddata
cd $H/parts && cat siglip2-textual-q8row.onnx.part0* | sha256sum   # = 3dbb2a15…
```
(Stiahnuté zlé varianty som po meraní zmazal; ich SHA-256 = LFS oid v `api/tree_*.json`, revízie v `scripts/cand.txt`.)

## 6. SHA-256 vyrobených a ponechaných súborov
```
b622c2597c8344f60aa087e61df0f2853a35584fdcb234fae5eeaa992424926c  parts/siglip2-textual-q8row.onnx.part00 (95 000 000 B)
779b8e84e243cb32dfb4180cca203037c516c4d04ae2b0e5976ba0a73aaf506d  parts/siglip2-textual-q8row.onnx.part01 (95 000 000 B)
e7ec9dbca080bdb84a0012776c156aa1c9d84e301bcef0c538473a4724ff1c3f  parts/siglip2-textual-q8row.onnx.part02 (87 874 981 B)
3dbb2a154dde49dbc01b3cc9852b15b6ce4dd92dcdff476c40156b0ee8022390  celok = benchmark/models/siglip2/textual/model_q8row.onnx
043e6c6fa5b0989694c60166dfef236bacb5990c0afaa70b55e3d669e44c5f02  benchmark/models/siglip2/visual/model_w4.onnx
03e61be280fb24114facd87a1e1e6b2b654aad49845686da2f930c72740914aa  dl/onnx-community…/onnx/vision_model_q4.onnx (63 267 466 B)
596e67924c3d4b15d30f7532d892da13cfe26fbc229b4442a911bfce16498154  dl/onnx-community…/onnx/text_model_q4f16.onnx (442 779 433 B)
077c4bac946407e64e7eacd916966c88f4047a3d7412d57281c48ee19f0edba6  dl/Ishannaik…/text_encoder_cpu_fc2fp32.onnx (369 316 922 B)
d83c23d72fb49de7f788c0f6270c4d89d8b90790b85716088425f093e8ec4f24  dl/Domeusai…/siglip2_b224_q_l5.onnx (108 769 063 B)
3f59da10e9be293cbea0c61e1bb20f5ef7aad9d02e9daece2280d25d22288f51  scripts/heval.py
deb34087a8c8eaa537fa953e8e3b3ea0caf4f360140602dbafa78b405e9500b9  navrh/models-release.yml
6b89b268a292a8248f63d56e044c250aa5cd8a01ad8e6fa5709206bfd6a53326  navrh/NOTICE.txt
```
Úplný zoznam: `SHA256_vyrobene_a_ponechane.txt`.

## 7. Čo NEBOLO overené
- Beh na telefóne (ORT Android 1.20, ARM): všetko „beží na 1.20" je Python ORT 1.20.0 na x86.
- Priama adresa `github.com/…/releases/download/…` a jej presmerovanie (github.com blokovaný); overené len cez API → release-assets (302, Range 206).
- Spustenie workflow z vetvy bez histórie pushom (Actions vypnuté); vytvorenie nemenného vydania workflowom; pushovanie tagov reláciou.
- Rate-limit raw.githubusercontent.com a príloh vydaní (nezdokumentované); čo sa stane s commitom po zmazaní vetvy.
- jsDelivr, Zenodo, Internet Archive (hostitelia blokovaní); limity jsDelivr pre /gh/.
- Bilineárne predspracovanie pre exporty Transformers (meral som bikubicky).
- Právny výklad „software" vs „other materials" v README_siglip2 (CC BY 4.0) a postavenie exportu immich – názor, nie právna rada.
- Verzia (commit) dokumentácie github/docs – stiahnutá z vetvy main 2026-12-08, SHA commitu nezistené (api.github.com pre cudzie repozitáre blokované).
