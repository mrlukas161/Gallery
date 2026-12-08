# SigLIP 2 na ONNX Runtime 1.20.0 – prieskum „runtime"

Dátum 2026-12-08. Agent „runtime". V `/home/user/gallery` sa nič nemenilo, nič sa necommitovalo ani nepushovalo.
Všetko je v `<scratchpad>/diag/siglip2/runtime/` (ďalej `RT/`).
Modely v `diag/benchmark/models` ostali nedotknuté, iba sa čítali.
Ťažké výpočty bežali cez `nice -n 15`, najviac s 2 vláknami a vždy len jeden naraz.

Značky: **[Z]** = zmerané tu, **[D]** = prečítané v dokumentácii alebo zdrojákoch (s odkazom), **[O]** = odhad.

## Výsledok

**ÁNO. Telefónna konfigurácia beží na ORT 1.20.0 bez zmeny závislosti.** Telefónna konfigurácia je obraz `model_w4.onnx` (MatMulNBits 4 b) a text `model_q8row.onnx` (4 b + vnorenia int8).

Dôkazy:
- [Z] Knižnica `onnxruntime-android-1.20.0.aar`, ktorú appka už má, je plné zostavenie. Obsahuje jadro `contrib::MatMulNBits<float>` aj `<MLFloat16>`.
- [Z] Python `onnxruntime==1.20.0` aj Java API `onnxruntime-1.20.0.jar` (Maven Central) načítajú oba súbory. JAR je ten istý git commit `c4fb724e81` ako AAR.
- [Z] Výsledky sú rovnaké ako pod ORT 1.29 pre ten istý súbor. Na 200 obrázkoch a 444 dopytoch je 1−kos ≤ 1,8·10⁻⁷.
- [Z] Java a Python pod 1.20 sa zhodujú na 8 platných číslic.
- [Z] mAP Caltech (sk) pod 1.20 = **0,9124**. V `vysledky.md` je 0,912.

Pozor, jedna vec z `vysledky.md` na 1.20 NEBEŽÍ. Obraz 8-bit `model_w8.onnx` zlyhá pri vytvorení session hláškou „Only 4b quantization is supported for MatMulNBits op“ [Z]. Platí to pre ORT 1.17 až 1.21 [D].

**Odporúčané súbory** (vyrobí ich skript `RT/make/make_phone_models.py`; výroba je deterministická):

| súbor | bajty | SHA-256 |
|---|---|---|
| `visual/model_w4.onnx` | 61 139 871 | `043e6c6fa5b0989694c60166dfef236bacb5990c0afaa70b55e3d669e44c5f02` |
| `textual/model_q8row_trim.onnx` (**odporúčaný text**, bezstratovo orezaný) | 217 971 640 | `ea425c4995c38da4036f242ce7c0f7d1eb870a372a115476499f44281eec4cda` |
| `textual/token_old2new.i32` (mapa id tokenizéra → nové id, int32 LE, −1 = nedosiahnuteľný) | 1 024 000 | `d773ebc34e4c04c835edb3e908f0300bab763c6087008ad275dc1fd24d9d8946` |
| `textual/model_q8row.onnx` (neorezaný, záloha) | 277 874 981 | `3dbb2a154dde49dbc01b3cc9852b15b6ce4dd92dcdff476c40156b0ee8022390` |

Súbory sú v `RT/make/out_run1/`. SHA-256 obrazu aj neorezaného textu je **zhodná** so súbormi z benchmarku.
Na stiahnutie spolu: 61 + 218 MB = **279 MB** (doteraz 61 + 278 = 339 MB).

---

## 1. Knižnica appky (AAR 1.20.0)

[Z] AAR: SHA-256 `07a8f71ef890afed8c6087a56220e6d558a492804276ee2dd7cb7f6262242027`, rozbalený v `RT/aar/`.
`jni/arm64-v8a/libonnxruntime.so` má 17 571 160 B, ELF aarch64, stripped. Sú tam aj armeabi-v7a, x86 a x86_64.

Reťazec zostavenia: `ORT Build Info: git-branch=HEAD, git-commit-id=c4fb724e81, build type=Release`.

Je to **plné (nie minimálne) zostavenie**. Dôkazy:
- reťazce `ORT_MINIMAL` / `ort_minimal` sa nevyskytujú (0×),
- sú tam dokumentačné reťazce schém contrib operátorov, napr. celý popis atribútu `accuracy_level`. Minimálne zostavenie schémy nemá a nevie načítať `.onnx`, iba `.ort`.

Počty výskytov reťazcov (`strings`):

| reťazec | výskytov |
|---|---|
| `MatMulNBits` | 16 |
| `DequantizeLinear` | 42 |
| `com.microsoft` | 19 |
| `GatherBlockQuantized` | 38 |
| `MatMulIntegerToFloat` | 11 |
| `FusedMatMul` | 8 |
| `BiasGelu` | 11 |

Ďalšie dôležité reťazce:
- Jadrá: `onnxruntime::contrib::MatMulNBits<float>`, `MatMulNBits<MLFloat16>`, `ComputeBUnpacked`.
- Fúzie: `DQMatMulToMatMulNBits`, `MatMulNBitsFusion`.
- Kontroly: „MatMulNBits accuracy level must be between 0 and 4“, „Only 4b quantization is supported for MatMulNBits op“.

Execution providery:
- CPU (151 zdrojových ciest `core/providers/cpu`),
- **NNAPI** (38 ciest, `NnapiExecutionProvider`),
- **XNNPACK** (11 ciest: conv, pool, softmax, matmul, resize).

Pre QNN a CoreML je v knižnici len po 1 reťazci s menom providera a žiadne zdrojové cesty (`core/providers/qnn`, `core/providers/coreml`). Ich jadrá v AAR teda nie sú [Z]. Appka používa len CPU EP (OrtOptions.kt).
- [O] NNAPI ani XNNPACK by MatMulNBits (doména com.microsoft) nespracovali. Graf by sa rozdelil a pribudli by kopírovania. CPU EP treba ponechať.

**MatMulNBits v dokumentácii** [D]:
- `OperatorKernels.md` v1.16.0: len `MatMulFpQ4`.
- **Od v1.17.0** je `MatMulNBits` (com.microsoft, verzia operátora 1; T1 = float, T2 = uint8). Poznámky k vydaniu 1.17.0: „Added initial support for 4bit quantization on ARM64“.
- v1.18: pribudol vstup `g_idx` a zero_points typu float.
- v1.19: pribudol vstup `bias`.
- v1.20 CPU: T1 = float a float16. Poznámky k vydaniu 1.20.0: „FP16 support for MatMulNbits“ a „INT4 quantized embedding support on CPU“ (to je GatherBlockQuantized).

Odkazy:
- https://raw.githubusercontent.com/microsoft/onnxruntime/v1.20.0/docs/ContribOperators.md
- …/v1.20.0/docs/OperatorKernels.md
- https://github.com/microsoft/onnxruntime/releases/tag/v1.17.0 a …/v1.20.0
- kópie sú v `RT/docs/`.

**Atribúty MatMulNBits v 1.20** [D: ContribOperators.md v1.20.0]:
- `K` a `N` (povinné),
- `bits` (povinný; popis hovorí 2–8),
- `block_size` (povinný; mocnina 2, ≥ 16),
- `accuracy_level` (0 = nenastavené, 1 = fp32, 2 = fp16, 3 = bf16, 4 = int8).
- Vstupy: A, B (uint8 [N][n_blocks][blob]), scales, voliteľne zero_points / g_idx / bias.

Čo z toho vie CPU jadro 1.20 [D: `onnxruntime/contrib_ops/cpu/quantization/matmul_nbits.cc` @v1.20.0, riadok 92]:
- **iba bits = 4** (`ORT_ENFORCE(nbits_ == 4, "Only 4b …")`); rovnaké obmedzenie je v 1.17 až 1.21,
- `accuracy_level` sa zníži na najbližšiu dostupnú úroveň (`GetAccuracyLevel`).

Na ARM64 [D: `core/mlas/lib/platform.cpp` @v1.20.0, riadky 556–566]:
- MLAS zapne rýchle 4-bitové jadrá (`MlasSQNBitGemmDispatchNeon`) **len ak CPU má dot-product (sdot)**,
- inak beží záložná cesta: dekvantizácia a SGEMM,
- k dispozícii sú CompFp32 a **CompInt8** (`sqnbitgemm_kernel_neon_int8.cpp`: 24× `vdotq_s32`, 0× `vmmlaq`, teda bez i8mm),
- i8mm v 1.20 zrýchľuje len klasické int8 GEMM, nie MatMulNBits.

[O] Snapdragon 8 Elite (Oryon, ARMv8.7+/v9) dotprod má, takže na telefóne sa použijú rýchle NEON jadrá.

## 2. Rozbor súborov (onnx 1.23, `RT/scripts/inspect_model.py`, výstup `RT/inspect_phone.txt`)

[Z] **Obraz `model_w4.onnx`** (61 139 871 B):
- IR 9, opset ai.onnx 19 + com.microsoft 1, producer pytorch 2.6.0.
- Vstup `image` FLOAT [1,3,224,224], výstup `embedding` FLOAT [1,768].
- Operátory: Constant 166, Add 92, Mul 53, **MatMulNBits 53**, Transpose 41, Sqrt 39, Squeeze 38, Reshape 28, Div 27, LayerNormalization 26, Cast 26, MatMul 26 (len aktivácia×aktivácia v pozornosti), Shape 15, Slice 14, Split 13, Softmax 13, Erf 13, Conv 1, Gather 1, ReduceL2 1, Clip 1 a iné.
- Všetkých 53 MatMulNBits má **bits = 4, block_size = 32, bez accuracy_level, bez zero_points** (symetricky, implicitný nulový bod 8).
- Tvary (K, N): (768,768)×14, (768,2304)×12, (768,3072)×13, (3072,768)×13, (768,1536)×1.
- Príklad: B uint8 [768,24,16], scales float [768,24].
- Inicializátory: 46,0 MB uint8 + 15,0 MB float32.

[Z] **Text `model_q8row.onnx`** (277 874 981 B):
- IR 9, opset 19 + com.microsoft 1.
- Vstup `text` **INT32 [1,64]**, výstup `embedding` FLOAT [1,768].
- **MatMulNBits 36** (bits 4, block 32; (768,2304), (768,3072), (3072,768) po 12×).
- Ostáva **13 Gemm vo fp32** (výstupná projekcia pozornosti 768×768 a záverečná projekcia; kvantizér 1.29 berie len MatMul) a 24 MatMul aktivácií.
- Inicializátory: 196,6 MB int8 + 38,9 MB uint8 + 42,1 MB float32.

**Tabuľka vnorení:**
- Pôvodný `Gather(text.token_embedding.weight fp32 [256000,768], text)` je nahradený takto: `Gather(weight_q INT8 [256000,768], text)` → `Cast(float)` → `Mul` s `Gather(weight_s FLOAT [256000,1], text)`.
- Teda **najprv Gather nad int8 (64 riadkov), až potom škálovanie**. Celá tabuľka sa nedekvantizuje.
- `text` číta len tento pár Gather (overené: žiadny ArgMax/Equal nad id).
- [Z] Po optimalizácii grafu pod ORT 1.20 (`optimized_model_filepath`, ORT_ENABLE_ALL) ostáva `weight_q` **INT8 [256000,768]**, 3× Gather a 1× Cast. Optimalizátor tabuľku na fp32 neprekonvertuje.

## 3. Beh na ORT 1.20.0 (venv `RT/venv120`: onnxruntime 1.20.0, numpy 2.2.6, tokenizers 0.23.3)

Nastavenia session sú ako v appke (`OrtOptions.kt`), implementované v `RT/scripts/phone_common.py`:
- obraz: intra 2, inter 1, SEQUENTIAL, `session.intra_op.allow_spinning=0`,
- text: intra 1, inter 1, SEQUENTIAL, bez spinningu, bez CPU arény, bez mem pattern.

Predspracovanie je `bench2.py native`: ≤ 512 px, mocnina 2 + EXIF, squash bicubic 224, mean = std = 0,5.
Text: lower, bez `string.punctuation`, `\s+` → medzera, Gemma BPE, `<eos>`, pad 0 na 64, int32.

Dopyty: 148 z `queries.py` × (sk, sk bez diakritiky, en) = 444 reťazcov.

[Z] Výsledky (`RT/out/step3_compare.json`):

| porovnanie | n | kosínus min | kosínus priemer |
|---|---|---|---|
| obraz w4 @1.20 vs **w4 @1.29** | 200 (100 Caltech + 100 COCO) | 1,000000 (1−kos ≤ 1,8e-7) | 1,000000 |
| obraz w4 @1.20 vs w4 @1.29 z benchmarku | 3 061 Caltech | 1,000000 | 1,000000 |
| text q8row @1.20 vs **q8row @1.29** | 444 | 1,000000 (1−kos ≤ 1,2e-7) | 1,000000 |
| obraz w4 @1.20 vs **fp32 @1.29** | 200 | 0,8905 | 0,9639 |
| obraz w4 @1.20 vs fp32 @1.29 z benchmarku | 3 061 | 0,8317 | 0,9632 |
| text q8row @1.20 vs **fp32 @1.29** | 444 | 0,9802 | 0,9967 |
| – z toho sk / en | 148 / 148 | 0,9802 / 0,9936 | 0,9967 / 0,9984 |

Rozdiel medzi 1.20 a 1.29 je teda na úrovni zaokrúhlenia. Odchýlka od fp32 je strata kvantizácie (rovnaká pod 1.29), nie behového prostredia.

[Z] **mAP Caltech pod 1.20** (3 061 obr. w4 @1.20, 60 dopytov, text q8row @1.20):

| dopyt | mAP |
|---|---|
| **sk** | **0,9124** (vysledky.md: 0,912) |
| sk bez diakritiky | 0,7323 (0,732) |
| en | 0,9761 (0,976) |

Kontrola s fp32 textom: sk 0,9121.

[Z] Čas na tomto stroji pod 1.20: obraz 162 ms/obr. (priemer 3 161 obr., 2 vlákna), text 98 ms/dopyt (1 vlákno).
Načítanie session: obraz 0,15 s, text 0,46 s.

Zopakovanie:
```
cd RT/scripts && OMP_NUM_THREADS=2 nice -n 15 ../venv120/bin/python -I run_vectors.py ../out/v120_phone.npz --img <w4> --txt <q8row> --ncal 3061 --ncoco 100
nice -n 15 /usr/local/bin/python3 -I run_vectors.py ../out/v129_fp32.npz --img <visual fp32> --txt <text fp32> --ncal 100 --ncoco 100
nice -n 15 /usr/local/bin/python3 -I run_vectors.py ../out/v129_phone.npz --img <w4> --txt <q8row> --ncal 100 --ncoco 100
../venv120/bin/python -I compare_step3.py
```
(celé v `RT/scripts/chain_step3.sh`)

## 4. Java API (JAR 1.20.0 z Maven Central, JDK 21)

[Z] `com.microsoft.onnxruntime:onnxruntime:1.20.0`:
- `RT/jar/onnxruntime-1.20.0.jar`, SHA-1 overená súborom `.sha1` z Maven Central,
- SHA-256 `c46608681692b3693914defb42fa3119ad7cb6146870581ece247e0ed5793fe8`,
- natívna knižnica linux-x64 má git commit `c4fb724e81` (ten istý ako AAR aj Python wheel).

Program `RT/java/PhoneCheck.java` volá rovnaké API ako appka:
- `OrtEnvironment.getEnvironment()`,
- `SessionOptions` presne podľa OrtOptions.kt: `setIntraOpNumThreads`, `setInterOpNumThreads(1)`, `ExecutionMode.SEQUENTIAL`, `addConfigEntry(allow_spinning,0)`; pre text aj `setCPUArenaAllocator(false)` a `setMemoryPatternOptimization(false)`,
- `env.createSession(path, o)`, `OnnxTensor.createTensor(FloatBuffer/IntBuffer)`, `run(singletonMap)`.

Pamäť: VmRSS a VmHWM z `/proc/self/status`. Prázdne JVM má ≈ 54 MB.

| model | load | VmHWM po načítaní | VmRSS po načítaní / po behu | beh (po zahriatí) | zhoda s Pythonom 1.20 |
|---|---|---|---|---|---|
| obraz w4 (61 MB) | 0,143 s | 177 MB | 177 / 206 MB | 127–131 ms | kos 1,0000000, max\|Δ\| 3e-8 |
| obraz fp32 (372 MB, na porovnanie) | 0,741 s | 802 MB | 802 / 811 MB | 120–126 ms | kos 1,0000000 |
| text q8row (278 MB), „pes na pláži“ | 0,498 s | **530 MB** | **374 / 375 MB** | 87–89 ms | kos 1,0000001, max\|Δ\| 6e-8 |
| text q8row, „mikroskop“ | 0,418 s | 530 MB | 374 / 375 MB | 83–84 ms | kos 1,0000000 |
| text **orezaný** (218 MB), „pes na pláži“ | 0,407 s | **413 MB** | **317 / 319 MB** | 84–92 ms | rovnaký vektor ako neorezaný |

Zhoda max\|Δ\| ≈ 3–6·10⁻⁸ je presnosť výpisu (`%.9e`).

**Tabuľka vnorení sa pri načítaní NErozbalí na fp32** [Z]:
- Text trvalo zaberá 374 − 54 = **≈ 320 MB** (súbor 278 MB + aktivácie a réžia).
- Rozbalená tabuľka by sama mala 256 000 × 768 × 4 = 786 MB.
- Špička 530 MB je prechodná: počas načítania existuje zároveň buffer protobufu aj tenzory.
- Orezaný text: trvalo ≈ 263 MB, špička 413 MB.

[O] Na Androide môžu byť čísla RSS iné (iný alokátor, mmap, žiadne JVM), poradie veľkostí by však malo platiť.

Pozorovanie: obraz fp32 drží po načítaní 2× veľkosť súboru (802 MB). Ide o predbalenie váh MLAS. Obraz w4 drží 177 MB.

Zopakovanie:
```
cd RT/java && javac -cp ../jar/onnxruntime-1.20.0.jar PhoneCheck.java
java -Xmx256m -cp ../jar/onnxruntime-1.20.0.jar:. PhoneCheck visual <w4.onnx> img0.bin out_img0.txt
java -Xmx256m -cp ../jar/onnxruntime-1.20.0.jar:. PhoneCheck text <q8row.onnx> txt_pes.bin out_pes.txt
```
Porovnanie je v `RT/java/java_vs_python.json`.

## 5. Opakovateľná výroba

**Pôvodný postup** [Z: prečítaný z prepisu agenta benchmark; v `diag/benchmark` je zachovaný len `emb_rowq.py`]:
- Obraz: `MatMulNBitsQuantizer(onnx.load(visual/model.onnx), bits=4, block_size=32, is_symmetric=True); q.process(); q.model.save_model_to_file(model_w4.onnx, use_external_data_format=False)`. Systémový Python má onnxruntime 1.29.0, onnx 1.23.2 a onnx-ir 1.2.0; kvantizér 1.29 bez `onnx_ir` nejde.
- Text: ten istý kvantizér na `textual/model.onnx` → `model_trim.onnx` (pozor, názov je zavádzajúci: je to len 4-bitový MatMul) → `emb_rowq.py model_trim.onnx model_q8row.onnx`.
- `model_w4a8.onnx` = to isté s `accuracy_level=4`.

**Skript** `RT/make/make_phone_models.py` a `RT/make/requirements.txt`:
- pevné verzie: onnxruntime 1.29.0, onnx 1.23.2, onnx-ir 1.2.0, numpy 2.5.3, ml_dtypes 0.7.0, protobuf 7.36.1, flatbuffers 25.12.19, packaging 26.3, sympy 1.14.0, mpmath 1.3.0, typing_extensions 4.16.0;
- zdroje: `immich-app/ViT-B-16-SigLIP2__webli` @`5f3fc29104ebcf51e9d893af57604badd51a3ea6` s SHA-256 a veľkosťou z fetch.sh / vysledky.md;
- ak súbor chýba a je zadané `--download`, stiahne ho z pevnej revízie; vždy overí SHA-256;
- vyrobí w4 obraz, q8row text, voliteľne (`--trim`) orezaný text a mapu id; zapíše `manifest.json` a vypíše SHA-256.

Spustenie:
```
python3 -m venv venv_make && venv_make/bin/pip install -r requirements.txt
OMP_NUM_THREADS=2 nice -n 15 venv_make/bin/python -I make_phone_models.py --src <dir so zdrojmi> --out out_run1 --trim [--download]
```

[Z] Tri behy v čistom venv `RT/make/venv_make` (log `RT/make/run_twice.log`):

| beh | zdroje | čas | špičková RSS | SHA-256 výstupov |
|---|---|---|---|---|
| 1 | lokálne | 15,8 s | 3 379 MB | 043e6c6f… / 3dbb2a15… / d773ebc3… / ea425c49… |
| 2 | lokálne | 15,2 s | 3 383 MB | **identické** |
| 3 | `--download` (tokenizer.json stiahnutý z HF) | 15,6 s | 3 386 MB | **identické** |

- **Výroba je deterministická.** Výstupy sú bajtovo zhodné medzi behmi aj s existujúcimi súbormi z benchmarku: `model_w4.onnx`, `model_q8row.onnx` a `model_w4a8.onnx` (`87a1f1a4…`).
- Špička 3,4 GB nastáva pri kvantizácii 1,1 GB textu (onnx.load + kópie v kvantizéri).
- **Zmestí sa do CI so 7 GB RAM**. [O] Na GitHub runneri s 2 jadrami to bude skôr minúty ako sekundy. Treba pripočítať stiahnutie 1,5 GB zdrojov.
- Kvantizácia beží v natívnom kóde onnxruntime. Pri zmene verzie onnxruntime/onnx treba SHA-256 nanovo overiť. Skript ich vypisuje a zapisuje do `manifest.json`.

## 6. Bezstratové zmenšenie textového modelu

Kanonizácia [Z: `bench2.py` riadok s `string.punctuation`, prenesené do `phone_common.canon`]:
`re.sub(r"\s+", " ", q.lower().translate(str.maketrans("", "", string.punctuation))).strip()`.
To znamená: Python `lower()`, odstrániť 32 ASCII znakov `string.punctuation`, zlúčiť biele znaky na jednu medzeru, orezať okraje.

`clip_tok.py` je tokenizér starého CLIP (iná kanonizácia `[^a-z0-9 ]`), pre SigLIP 2 neplatí.

Tokenizér [Z: tokenizer.json]:
- normalizer = len `Replace(" " → "▁")`,
- pre_tokenizer = Split(" ") (po normalizéri už nič nerozdelí),
- BPE s `byte_fallback`, 256 000 tokenov, 580 604 merges,
- 249 pridaných tokenov (`normalized=false`, hľadajú sa v texte pred normalizérom; obsahujú `<…>`, `\n`, `\t`, `▁▁…`),
- post-processor pridá `<eos>`.

**Pravidlo dosiahnuteľnosti** (nadmnožina, dôkaz): výstup BPE aj pridané tokeny sú podreťazce kanonizovaného textu. Token preto nemôže vzniknúť, ak obsahuje:
- (a) znak zo `string.punctuation`,
- (b) ASCII biely znak (medzeru normalizér mení na „▁“; ostatné zlúči kanonizácia, rovnako v Pythone aj v Jave/Kotline),
- (c) znak, ktorý nevznikne z `lower()` žiadneho znaku.

Pri (c) je množina výstupov `lower()` v Pythone 3.13 (Unicode 15.1) a v Jave 21 `String.toLowerCase(Locale.ROOT)` **zhodná** (1 110 631 kódových bodov, rozdiel 0) [Z, `RT/java/LowerSet.java`]. Vyradených je len 1 433 kódových bodov (veľké písmená s malým tvarom).

Vždy sa ponechajú `<pad>`, `<eos>`, `<bos>`, `<unk>`, `<mask>` a všetkých 256 `<0xNN>`. „▁▁…“ ostávajú (používateľ môže napísať U+2581). Unicode biele znaky mimo ASCII sa zámerne nevyraďujú, lebo Kotlin `\s` ich nezlučuje.

[Z] Počty tokenov:

| skupina | počet |
|---|---|
| **ponechané spolu** | **178 405 zo 256 000 (69,7 %)** |
| – špeciálne a bajtové | 260 |
| vyradené: ASCII interpunkcia / biely znak | 5 050 |
| vyradené: znak mimo výstupu lower() | 72 545 |

Nové id sú monotónne: 0 → 0 (`<pad>`), 1 → 1 (`<eos>`).
Merges, ktorých výsledok je ponechaný: 387 112 z 580 604. [O] Kotlinový tokenizér si môže predkonvertovaný slovník a merges orezať rovnako.

Variant `textual/model_q8row_trim.onnx`: tabuľky `weight_q` [178405,768] int8 a `weight_s` [178405,1]; graf je inak nezmenený. **217 971 640 B (−59,9 MB, −21,6 %).**
Mapa `token_old2new.i32`. Zoznam ponechaných id je v `RT/trim/kept_old_ids.txt` (odvodený z mapy). Rovnaké pravidlo, doplnené o kontrolu cez Javu, implementuje aj `RT/scripts/trim_vocab.py`.

[Z] Overenie (`RT/scripts/verify_trim.py`, ORT 1.20, nastavenia appky; výsledok `RT/trim/verify_trim.json`):
- **Vyčerpávajúco**: všetkých 1 112 064 kódových bodov v 4 tvaroch (`c`, `pes{c}mačka`, `cc`, `A{c} {c}Z`) po kanonizácii a tokenizácii → **0** nenamapovaných id.
- **Vektory**: 444 dopytov a **3 164** ďalších reťazcov (`RT/trim/corpus.json`, seed 0).
  - Zdroje korpusu: texty appky v sk, cs, en, ru, uk, bg, sr, el, zh, ja, ar, hi, th, de, pl, hu; slovník sk_en.tsv; čísla a dátumy; emoji vrátane ZWJ, vlajok a odtieňov; veľké písmená rôznych písiem (Σ, İ, Ǆ, ẞ, plnoširoké, matematické); NBSP, tabulátory, U+2581; 400 náhodných reťazcov kódových bodov; 300 viet z náhodných slov.
  - Výsledok: 3 608 reťazcov, 41 690 tokenov, **0** nenamapovaných, **kosínus min 0,99999982, max\|Δ\| = 0, všetkých 3 608 vektorov bitovo zhodných** s neorezaným modelom.
- **Orezanie je bezstratové.** Odhad 135 MB vo `vysledky.md` počítal len s latinkou, a to by bezstratové nebolo (cyrilika, CJK a emoji by vypadli).

Kotlin musí dodržať tieto podmienky (inak sa niektorý ponechaný token nemusí dať dosiahnuť alebo nedosiahnuteľný vznikne):
- kanonizáciu robiť rovnako (lowercase, presne 32 ASCII znakov interpunkcie, zlučovanie bielych znakov),
- tokenizovať pôvodným slovníkom a id previesť mapou (alebo dodať predkonvertovaný slovník už s novými id),
- id = −1 nesmie nastať (overené vyčerpávajúco); v kóde ho ošetriť ako `<unk>` a otestovať.

Zopakovanie:
```
make_phone_models.py --trim …
RAYON_NUM_THREADS=2 nice -n 15 ../venv120/bin/python -I verify_trim.py <q8row> <q8row_trim> <token_old2new.i32> ../trim/corpus.json ../trim/verify_trim.json
```
Korpus: `make_corpus.py ../trim/corpus.json`.

## 7. Rýchlosť obrazu

[Z] `RT/scripts/speed_quality.py`, ORT 1.20, 2 vlákna, nice 15, nastavenia appky.
- 500 obrázkov Caltech (náhodný výber, seed 0); varianty sa striedajú na každom obrázku.
- CPU Intel Xeon @ 2,3 GHz s AVX-512/VNNI/AMX, zdieľané s inými agentmi (load ~1).
- Kvalita: kosínus k fp32 v tom istom behu; mAP na 500 obrázkoch (53 dopytov s relevantným obrázkom v podmnožine), text q8row @1.20.
- Výsledok: `RT/speed/speed120_eval.json`.

| variant | súbor | load | ms/obr. medián (p90) | kos. k fp32 min / priemer | mAP500 sk | mAP500 en |
|---|---|---|---|---|---|---|
| fp32 | 371,7 MB | 0,79 s | **143** (172) | 1 / 1 | 0,954 | 0,987 |
| **w4** (accuracy_level 0) | 61,1 MB | 0,17 s | **148** (171) | 0,875 / 0,964 | 0,953 | 0,966 |
| w4, accuracy_level = 4 (int8 výpočet) | 61,1 MB | 0,21 s | 168 (189) | 0,874 / 0,963 | 0,953 | 0,967 |
| fp16 (`onnxruntime.transformers.float16`, keep_io_types) | 186,0 MB | 0,36 s | 265 (300) | 0,9999 / 1,0000 | 0,955 | 0,988 |

Súbory:
- `RT/speed/visual_w4_acc4.onnx`, SHA-256 `87a1f1a4…dd28`, zhodný s `model_w4a8.onnx`,
- `RT/speed/visual_fp16.onnx`, SHA-256 `23a04871…fe2a`, 185 959 968 B.

Pozorovania [Z]:
- Na x86 nie je w4 rýchlejší než fp32. Pri M = 197 tokenoch beží dekvantizácia blokov a SGEMM.
- accuracy_level = 4 je tu o ~14 % pomalší.
- fp16 je na x86 v 1.20 1,85× pomalší: CPU EP nemá fp16 jadrá MatMul a ORT vkladá Cast. Pri načítaní sú varovania „Could not find a CPU kernel … MatMul/Sqrt“.
- w4 má proti fp32 citeľnú odchýlku vektora (kos. priemer 0,964). mAP sk sa nemení (0,954 → 0,953), mAP en klesá o 0,02 (aj na celom Caltechu: 0,981 → 0,976).

Na ARM (Snapdragon 8 Elite) je toto len **ODHAD** s odôvodnením:
- w4 (acc 0): použije NEON jadro CompFp32. Pri ViT (M = 197) to je „dekvantizuj blok B → SGEMM“, výpočet ako fp32, ale z 6× menšieho súboru a s menším pásmom pamäte. [O] Rovnako rýchly až o 20 % rýchlejší ako fp32.
- w4 acc = 4: CompInt8 so `sdot` (dotprod Oryon má). Int8 dot dáva na NEON 4× viac MAC na inštrukciu ako fp32 FMA, ale pribúda kvantizácia A po blokoch 32. [O] 0,8–1,6× času w4. Na x86 bol pomalší, preto to bez merania na telefóne nemožno sľúbiť. Kvalita je rovnaká (merané tu).
- fp16: [O] Bez overenia jadier fp16 v ARM MLAS 1.20 neodporúčam. Súbor je 3× väčší a na x86 2× pomalší.
- Odhad 0,2–0,45 s/obr. z `vysledky.md` [O] nemením. Tu w4 vyšiel 148–162 ms (pri menšej záťaži stroja než v benchmarku, kde bolo 206–249 ms).

**Diagnostika v appke pri prvých fotkách** (návrh; lokálne, nič sa neposiela, zobrazí sa v Nastaveniach s možnosťou skopírovať):
1. Verzia ORT (`OrtEnvironment.getVersion()`), model_id, SHA-256 súborov (už overené pri stiahnutí).
2. Čas vytvorenia session (obraz, text) a VmHWM/VmRSS z `/proc/self/status` pred a po načítaní. Cieľ: text ≲ 350 MB trvalo.
3. Pri prvých 20 fotkách zvlášť čas dekódovania a čas `run()` (prvý beh osobitne, potom medián a p90), počet vlákien.
4. Tepelný stav (`PowerManager.currentThermalStatus`) a nabíjanie na začiatku a na konci, aby sa dalo rozlíšiť škrtenie.
5. **Samokontrola správnosti**: syntetický vstup bez assetu `x[c,y,x] = sin(0.05·(y+1)·(c+1))·cos(0.03·(x+1))` a 4 dopyty s očakávanými id a vektormi v `RT/golden/golden_v120.json` (ORT 1.20, orezaný text). Na telefóne vyžadovať kosínus ≥ 0,999 [O: rozdiely ARM a x86 jadier čakám rádovo 1e-5]. Tým sa odhalí aj chyba tokenizéra v Kotline.
6. Voliteľne (len ladiaca kópia): ten istý syntetický obraz cez `model_w4.onnx` a `visual_w4_acc4.onnx`, po 10 behov. Medián oboch → rozhodnutie o accuracy_level na ARM.

## Čo NEBOLO overené
- Beh na skutočnom telefóne alebo ARM64 (rýchlosť, pamäť, numerická zhoda). Overený bol ten istý git commit 1.20.0 na x86_64 (Python aj Java); arm64 `.so` z AAR sa len staticky prezrel.
- Rýchlosť accuracy_level 4 a fp16 na ARM a využitie dotprod na Oryon (z dokumentácie a zdrojákov MLAS, nie meraním).
- RSS na Androide (alokátor, mmap, ART). Merané len JVM na Linuxe.
- Kotlinová kanonizácia a tokenizér (ešte neexistujú). Orezanie je bezstratové len pri kanonizácii zhodnej s Pythonom. Unicode verzia ICU na Androide 16 sa môže líšiť od 15.1 (pre nové znaky).
- Text pre COCO pod 1.20 (zmeraný len Caltech; vektory sú však zhodné s 1.29, takže COCO výsledky z vysledky.md platia).
- Poznámky k vydaniam sú prečítané cez WebFetch (súhrn stránky). Priamy prístup na github.com/api.github.com bol zablokovaný (403), zdrojáky a docs sú z raw.githubusercontent.com.

## SHA-256 vyrobených súborov
Úplný zoznam je v `RT/SHA256SUMS.txt` (relatívne k `RT/`). Hlavné:
```
043e6c6fa5b0989694c60166dfef236bacb5990c0afaa70b55e3d669e44c5f02  make/out_run1/visual/model_w4.onnx
ea425c4995c38da4036f242ce7c0f7d1eb870a372a115476499f44281eec4cda  make/out_run1/textual/model_q8row_trim.onnx
d773ebc34e4c04c835edb3e908f0300bab763c6087008ad275dc1fd24d9d8946  make/out_run1/textual/token_old2new.i32
3dbb2a154dde49dbc01b3cc9852b15b6ce4dd92dcdff476c40156b0ee8022390  make/out_run1/textual/model_q8row.onnx
87a1f1a47c21fc41414f2d25c0dc3c40693433537f79bf6b3902e79eedc5dd28  speed/visual_w4_acc4.onnx
23a0487162e012a760362e07bf7164739546dee8e5b5a8b0d347a132851efe2a  speed/visual_fp16.onnx
10145b67e45e95807fb68d72dad5cabb9303dee63638e85a101bf8276eb9179e  make/make_phone_models.py
70923aea87316ffaa2989e1319ba9c5d652af879e8588bac2ad33461dbcc30ab  make/requirements.txt
54f5ac12f4b9c84b65a2bf68f0db0546b12ac36d64a3c278434e88a1c75601ef  golden/golden_v120.json
c46608681692b3693914defb42fa3119ad7cb6146870581ece247e0ed5793fe8  jar/onnxruntime-1.20.0.jar
```
Priečinky `make/out_run2` a `make/out_run3` obsahujú len `manifest.json`. Ich modely boli overené ako bajtovo zhodné (`cmp`, SHA-256) a zmazané kvôli miestu.
