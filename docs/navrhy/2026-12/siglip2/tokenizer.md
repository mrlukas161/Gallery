# SigLIP 2: tokenizér dopytu v čistom Kotline (kľúč „tokenizer")

Dátum: 2026-12-08. V `/home/user/gallery` sa nič nezmenilo ani necommitlo (`git status` je čistý, HEAD 796bd5fdc).
Pracovná kópia: `<scratchpad>/wt69/h2proto`
(vetva `proto-h2` z `origin/rel-0.69` = 796bd5fdc v čase vytvorenia). Nič nie je commitnuté ani pushnuté.
Všetko ostatné je v `<scratchpad>/diag/siglip2/tokenizer/`
(ďalej `K/`).

Značky: **[Z]** = zmerané/overené spustením, **[D]** = prečítané v zdrojákoch alebo dokumentácii (s odkazom), **[O]** = odhad.

## 0. Výsledok v skratke
- Trieda `SiglipTokenizer` (Kotlin, bez knižnice, 398 riadkov vrátane komentárov) + test `SiglipTokenizerTest` (9 testov).
- **Zhoda s referenciou: 9 572 reťazcov, 0 nezhôd** v id tokenov, 0 nezhôd v úprave textu, 0 nezhôd vo vstupe modelu [64].
  Rovnako 0 nezhôd s neorezaným súborom aj s mapou id pre orezanú tabuľku vnorení [Z]
  (Gradle `:app:testFossDebugUnitTest`, JDK 21.0.13.1, `tests="9" skipped="0" failures="0"`; detekt bez nálezov).
- Súbor tokenizéra (formát SGTK v1): **4,81 MB surový, 3,18 MB zip -9, 2,63 MB xz** (bezstratovo orezaný); neorezaný 7,15 MB /
  4,70 MB zip. Pre porovnanie tokenizer.json 34,4 MB / 5,34 MB zip [Z].
- JVM: načítanie cez mmap 0,45–17 ms (zahriaty / studený JVM), halda **+2 až +57 kB**; dopyt 7–10 µs zahriaty, 8 ms úplne prvý [Z].
- Dve zistenia, ktoré menia správanie appky oproti „naivnej" implementácii:
  1. **Rozložená diakritika (NFD) zhodí mAP sk z 0,912 na 0,470 (Caltech) a z 0,596 na 0,416 (COCO)** [Z] → appka má pred úpravou
     textu urobiť NFC. Pre všetky merané dopyty je NFC bez účinku (0 zmenených), takže appka stále robí to, čo bolo zmerané.
  2. **Kotlin/Java `String.lowercase()` sa od Python `str.lower()` líši pri gréckom koncovom sigma** (JVM: „AΣ3e" → „aσ3e",
     Python „aς3e") [Z] → v Kotline je vlastná implementácia podľa CPython `handle_capital_sigma`.

## 1. Referencia: čo presne robilo meranie
### 1.1 Cesta merania (`diag/benchmark/bench2.py`, trieda `Text`, metóda `enc`, vetva `siglip2*`) [D, kód prečítaný]
```python
q = re.sub(r"\s+", " ", q.lower().translate(str.maketrans("", "", string.punctuation))).strip()
ids = self.tk.encode(q).ids[:64]; ids = ids + [self.tk.token_to_id("<pad>")] * (64 - len(ids))
feeds = {"text": np.array([ids], np.int32)}
```
Poradie: (1) `str.lower()` na celom texte (Python, Unicode 15.1, plné mapovanie + koncové sigma), (2) odstránenie 32 znakov
`string.punctuation` (len ASCII; **podčiarkovník sa odstráni, nenahradí medzerou**; „ “ – … ostávajú), (3) behy znakov `\s`
(29 znakov = `str.isspace()`, overené na všetkých kódových bodoch [Z]) → jedna medzera, (4) `strip()`. Diakritika ostáva,
NFC sa nerobí. Potom `tokenizers` 0.23.3 `encode` s `add_special_tokens=True` (šablóna pridá `<eos>`=1), **orezanie `[:64]` až po
pridaní `<eos>`** (pri > 63 tokenoch sa `<eos>` stratí), doplnenie `<pad>`=0, typ int32, vstup `text` [1,64].
`clip_tok.py` sa týka len B/32 (CLIP BPE), pre SigLIP 2 sa nepoužíva. Všetky merané dopyty majú ≤ 10 tokenov [Z].

### 1.2 tokenizer.json (immich-app/ViT-B-16-SigLIP2__webli, SHA-256 220c63d4…9b04) [Z, prečítané skriptom]
- `model`: BPE, `vocab` 256 000 (id 0–255 999 súvislé), `merges` 580 604 (bez duplicít; rank = poradie v zozname),
  `byte_fallback` true, `fuse_unk` true, `unk_token` `<unk>`=3, `dropout` null, `ignore_merges` false, bez prefixov/sufixov.
- `normalizer`: Replace " " → „▁" (U+2581) – **bez** pridania „▁" na začiatok (prvé slovo je „pes", nie „▁pes").
- `pre_tokenizer`: Split na " " (MergedWithPrevious) – po normalizácii už v texte medzera nie je, takže BPE beží na celom úseku;
  žiadny token nemá „▁" vo vnútri (okrem samých „▁▁…"), hranice slov sa preto zachovajú.
- `post_processor`: TemplateProcessing `$A <eos>`; `truncation` a `padding` null. `decoder` sa na hľadanie nepotrebuje.
- `added_tokens` 249 (všetky `normalized: false`): 4 špeciálne (`<pad>` 0, `<eos>` 1, `<bos>` 2, `<unk>` 3) + 245 ďalších
  (`<mask>`, `<unusedN>`, HTML značky, behy `\n`, `\t`, „▁"). Po úprave textu je dosiahnuteľných len **30 behov „▁▁"…„▁×31"**
  (keď používateľ doslova napíše znak U+2581); ostatné obsahujú interpunkciu alebo biele znaky. tokenizers ich hľadá v surovom texte
  ako celok, zľava najdlhšou zhodou (Aho-Corasick `MatchKind::LeftmostLongest`) [D: tokenizers v0.23.3
  `tokenizer/added_vocabulary.rs` r. 406–417, 523–548].
- Bajtové tokeny `<0x00>`–`<0xFF>`: chýba len `<0x09>` (tabulátor má vlastný token „\t" = 226), takže `<unk>` nikdy nenastane.
- `tokenizer_config.json`: `add_bos_token` false, `add_eos_token` true, `pad_token` `<pad>`, GemmaTokenizerFast.

### 1.3 Porovnanie s open_clip a immich [D + Z]
Zdroje (stiahnuté 2026-12-08, vetva main, SHA-256 v §9): open_clip `src/open_clip/tokenizer.py`
(`basic_clean`, `canonicalize_text`, `HFTokenizer.__call__`) a `model_configs/ViT-B-16-SigLIP2.json`
(`context_length` 64, `tokenizer_kwargs.clean = "canonicalize"`, `pool_type "last"`); immich
`machine-learning/immich_ml/models/clip/textual.py` (`OpenClipTextualEncoder`) a `models/transforms.py` (`clean_text`).

| krok | meranie (bench2.py) | open_clip | immich |
|---|---|---|---|
| ftfy.fix_text + 2× html.unescape (vrátane NFC) | nie | **áno** | nie |
| podčiarkovník | odstrániť | **→ medzera** | odstrániť |
| poradie | lower → bez interp. → zlúčiť medzery → strip | „_"→" " → bez interp. → lower → split/join | **zlúčiť medzery → bez interp.** → lower (môžu ostať 2 medzery alebo medzera na okraji: „a - b" → „a▁▁b") |
| dlhý text | `[:64]` → **bez `<eos>`** | truncation=True → `<eos>` na 63. mieste | `enable_truncation(64)` → `<eos>` na 63. mieste |

Spustenie (`K/skripty/compare_pipelines.py`, open_clip emulovaný cez ftfy 6.3.1 + tokenizers s `enable_truncation(64)` namiesto
transformers AutoTokenizer) [Z]: na **592 meraných reťazcoch (dopyty + varianty) sa všetky tri cesty zhodujú (0 rozdielov)**.
Na zlatej sade 9 572 reťazcov sa open_clip líši v 1 288 (NFD, ligatúry ﬁ, „_", koncové sigma – open_clip maže interpunkciu
pred lower, dlhé texty), immich v 342 (dvojité medzery po odstránení interpunkcie, dlhé texty, sigma). Appka robí cestu merania.

### 1.4 Vplyv odchýlok na kvalitu (ZMERANÉ, `K/skripty/nfd_eval.py`, text model_q8row, obraz fp32 nativne, ako bench2 eval)
| vstup | Caltech mAP sk (60) | COCO mAP sk (79) |
|---|---|---|
| dopyt ako v meraní (NFC) | 0,912 | 0,596 |
| ten istý dopyt v NFD (43/46 dopytov sa zmení) | **0,470** | **0,416** |
| medzery nahradené „_" (odstránia sa → slová zlepené) | 0,823 | 0,576 |
Záver: NFC pred úpravou je povinné (NFD vie poslať napr. text skopírovaný z macOS názvu súboru). Podčiarkovník je otvorené
rozhodnutie (§10).

## 2. Formát súboru tokenizéra: SGTK v1
Vyrába ho `K/skripty/build_tok.py` z tokenizer.json (kontroluje, že normalizér, pre-tokenizér, šablóna a parametre BPE sú presne
tie, ktoré Kotlin implementuje – inak skončí chybou). Little-endian, sekcie zarovnané na 8 B, čítané priamo z `ByteBuffer`
(mmap alebo pole bajtov), žiadne mapy objektov:
```
hlavička 64 B: "SGTK", ver=1, ctxLen=64, padId=0, eosId=1, unkId=3, vocabSize, nChars, nMerges, nAdded, nAddedCp,
               nModelIds, flags, crc32(telo), 0, 0
byteIds  i32[256]        id tokenu <0xNN> alebo -1
charCp   i32[nChars]     zoradené kódové body jednoznakových tokenov   } binárne hľadanie
charId   i32[nChars]
mergeKey i64[nMerges]    zoradené: left<<38 | right<<20 | rank (left,right < 2^18, rank < 2^20) } binárne hľadanie páru
mergeNew i32[nMerges]    id výsledku
addedId i32[nAdded], addedLen i32[nAdded], addedCp i32[...]   dosiahnuteľné pridané tokeny („▁▁"…)
modelIds i32[nModelIds]  voliteľné: zoradené pôvodné id ponechané v tabuľke vnorení; id pre model = index
```
**Bezstratové orezanie** [Z]: znak je po úprave dosiahnuteľný, ak `c.lower() == c`, nie je v `string.punctuation` a nie je
`isspace` (overené: `lower()` je idempotentné a nikdy nevyrobí interpunkciu ani biely znak). Token je dosiahnuteľný, ak má len
také znaky; ponechajú sa aj bajtové tokeny a `<unk>`; zlúčenie sa ponechá, ak sú obe časti dosiahnuteľné. Výsledok:
jednoznakových tokenov 20 004/20 722, zlúčení **387 030/580 604**, pridaných 30/249. Bezstratovosť: konštrukciou + zlatá sada
dáva s orezaným aj neorezaným súborom identické id (0 nezhôd) [Z] + 50 000 náhodných reťazcov z kúskov slovníka v Pythonovej
kópii algoritmu (`K/skripty/crosscheck.py`, 0 nezhôd pre oba súbory) [Z].

| súbor | surový | zip -9 | gzip -6 | xz -9 |
|---|---|---|---|---|
| `siglip2_tok.bin` (orezaný, odporúčaný) | 4 807 704 B | 3 180 329 B | 3 175 944 B | 2 634 996 B |
| `siglip2_tok_full.bin` (neorezaný) | 7 147 456 B | 4 699 188 B | 4 693 703 B | 3 903 340 B |
| `siglip2_tok_mid.bin` (orezaný + mapa 178 325 id) | 5 521 008 B | – | – | – |
| tokenizer.json (pôvodný) | 34 362 885 B | 5 343 953 B | 5 465 389 B | 3 454 324 B |
Skúšaná alternatíva delta-varint kódovania zlúčení: 2 968 741 B surových / 2 666 009 B zlib – len o 16 % menej po kompresii, ale
treba dekódovať pri načítaní a nedá sa mapovať → zamietnuté [Z].

**APK vs. stiahnutie s modelom:**
| | v APK (assets) | stiahnuť s modelom (filesDir) |
|---|---|---|
| veľkosť | APK +3,18 MB (deflate) alebo +4,81 MB (noCompress, potom mmap cez AssetFileDescriptor) | +3,18 MB k ~278 MB textového modelu (≈ 1 %) |
| pamäť | komprimovaný asset sa nedá mapovať → 4,8 MB na halde | mmap, halda ~0 |
| väzba na model | tokenizér by bol v APK aj bez modelu; pri orezanej tabuľke vnorení (mapa id) by sa musel meniť spolu s modelom | verzia a SHA-256 spolu s modelom, mapa id patrí k jeho tabuľke vnorení |
**Odporúčanie [názor]: stiahnuť spolu s textovým modelom** (rovnaký mechanizmus ako dnes ModelDownload + ModelChecksum,
pevná SHA-256), uložiť nekomprimovaný a mapovať. Prenos stačí zip/gzip (3,18 MB) alebo xz (2,63 MB).

**Pre agenta „runtime" (mapa id):** `K/out/siglip2_tok.bin.vydatelne_id.bin` = 178 325 zoradených id (int32 LE), ktoré tokenizér
po úprave textu VÔBEC môže vydať (jednoznakové + výsledky zlúčení + bajty + `<pad>`/`<eos>`/`<unk>` + „▁▁…"); je to horná hranica,
teda bezpečná množina riadkov tabuľky vnorení. Orezaním tabuľky 256 000 → 178 325 riadkov (−30,3 %) sa int8 tabuľka 768-dim
zmenší z 196,6 MB na 137,0 MB (+ škály 1,02 → 0,71 MB) – **[O], výpočet, model nevyrobený**. Ak runtime tabuľku oreže na túto
množinu, `build_tok.py … --model-ids <zoznam>` vloží mapu do sekcie `modelIds` a `encode()` vráti rovno indexy pre orezaný model
(test `goldenWithModelIdMap`: 0 nezhôd, max id pre model 178 324) [Z]. Stratové orezanie (napr. len latinka, ~114 tisíc z merania)
by zmenilo výsledky pre iné písma – tento formát ho podporí (nenájdené id → `<unk>`), ale nie je bezstratové.

## 3. Prototyp v Kotline
Súbory (v pracovnej kópii, necommitnuté; diff `K/prototyp.diff`, `git apply` overený obráteným `--check`; kópie v `K/prototyp/`):
- `app/src/main/kotlin/org/fossify/gallery/clip/SiglipTokenizer.kt` – API:
  `SiglipTokenizer.load(file, checkCrc)` (mmap), `fromBytes(bytes, checkCrc)`, `encode(text, nfc = true): IntArray[64]`,
  `tokenize(canon, limit)`, `canonicalize(text)`, `pyLower(cps)`; konštanty `padId`, `eosId`, `contextLength`.
- `app/src/test/kotlin/org/fossify/gallery/clip/SiglipTokenizerTest.kt` – 9 testov (JUnit 4 + org.json, už sú v testImplementation).
- `app/src/test/resources/clip/siglip2_golden.json.gz` – zlaté dáta (386 417 B).

Verné detaily z tokenizers v0.23.3 [D: `models/bpe/model.rs` `merge_word` r. 465–548, `models/bpe/word.rs` `merge_all`
r. 162–240, `Merge::cmp` r. 28–34; rank = index zlúčenia r. 252–275]:
- halda podľa (rank, pozícia); zastaraný záznam sa pozná **len podľa id výsledku** (nie podľa ranku) – implementované rovnako;
- pri byte-fallbacku sa čakajúci `<unk>` nevloží (vloží ho až znak zo slovníka) – implementované rovnako (pri tomto slovníku
  `<unk>` nenastáva);
- úseky medzi pridanými tokenmi sa spracúvajú nezávisle → `tokenize(limit)` môže skončiť po 64 id bez zmeny výsledku.
Vedomé odchýlky (mimo dosahu referencie): osamotené UTF-16 náhradné znaky sa vynechajú (Python/tokenizers ich neprijmú:
`TypeError` [Z]); vstup sa reže na 2^20 kódových bodov (pozícia v halde má 25 bitov). NFC je zapnuté v `encode()` (§1.4);
`encode(text, nfc = false)` je presná cesta merania.

## 4. Test zhody [Z]
Zlaté dáta: `K/skripty/gen_golden.py` (tokenizers 0.23.3, Python 3.13.18, Unicode 15.1; presne úprava z bench2.py).
Pre každý reťazec: kategória, text, upravený text, všetky id s `<eos>` (neorezané) a ak sa NFC(text) líši, aj id pre NFC.
Test overí (a) `canonicalize`, (b) celý zoznam id, (c) vstup modelu [64] bez NFC, (d) vstup modelu s NFC.

| kategória | počet | kategória | počet |
|---|---|---|---|
| slovenské dopyty z queries.py | 140 | heslá sk_en.tsv (kľúče) | 3 181 |
| sk bez diakritiky | 90 | preklady sk_en.tsv | 2 557 |
| anglické / „a photo of a …" | 136 / 142 | vety sk / bez diakritiky / NFD / VEĽKÉ | 22 / 21 / 21 / 22 |
| vety cz / bez diakritiky / NFD | 10 / 10 / 10 | vety en / VEĽKÉ | 13 / 13 |
| čísla (0, 3,14, 1 000 000, ½, ①, ٣, १२३, １２３ …) | 28 | zmes (emoji ZWJ, vlajky, cyrilika, čínština, japončina, kórejčina, arabčina, hebrejčina, hindčina, thajčina, İ, ß, ẞ, ﬁ, K, Å, Ω, plnošírkové, Deseret, matematické písmo, CJK ext-B, Adlam, BOM, ZWSP, NBSP, všetkých 29 bielych znakov, „▁" doslova, súkromné/nepridelené znaky, NUL, …) | 93 |
| koncové sigma v 21×21 kontextoch | 880 | prázdne / samé medzery / samá interpunkcia | 24 |
| dlhé (65 až 20 000 znakov, max 6 376 tokenov) | 26 | náhodné (2 133, 18 skupín znakov vrátane mimo BMP) | 2 133 |
Spolu **9 572** reťazcov (po odstránení duplicít); 233 má viac ako 64 tokenov, 49 má prázdny upravený text, 414 sa mení po NFC.
**Výsledok: 0 nezhôd** vo všetkých štyroch kontrolách pre orezaný súbor (mmap), neorezaný (z bajtov) aj s mapou id.
Ďalšie testy: `lowercaseMatchesPythonForAllCodePoints` (1 114 112 − 2 048 kódových bodov, 0 rozdielov na JDK 21),
`sigmaPropertiesMatchPythonForAllCodePoints` (Case_Ignorable 2 707 a Cased 4 259 odvodené zo správania Python `lower()`,
0 rozdielov), `whitespaceAndPunctuationMatchPython`, `edgeCases`, `corruptedFileIsRejected` (CRC, skrátený súbor), `measureJvm`.

Priebeh: prvý beh 3 testy zhody zlyhali (15 nezhôd, všetky koncové sigma: JVM `String.lowercase`) → vlastná `pyLower` →
0 nezhôd. Pythonová kópia algoritmu (`pytok.py`) na 50 000 náhodných reťazcoch: 0 nezhôd. Naivné BPE (vždy najnižší rank zľava,
ako dnešný `ClipTokenizer`) vs. halda: 0 rozdielov na 1 792 opakujúcich sa reťazcoch (`quirk.py`), rozdiely našlo len v behoch
tabulátorov, ktoré po úprave textu nenastanú – halda je napriek tomu implementovaná presne.

## 5. Merania na JVM a odhad pre telefón
`measureJvm` (JDK 21.0.13.1, x86, stroj zdieľaný s inými zostaveniami, load ~1,9) [Z]:
| | samostatný beh (studený JVM) | beh po ostatných testoch |
|---|---|---|
| načítanie `load()` (mmap, vrátane načítania tried) | 16,8 ms | 0,45–0,57 ms |
| načítanie `fromBytes()` + CRC32 4,8 MB | 7,4 ms | 3,2–3,4 ms |
| prvý dopyt | 8,0 ms | 0,24–0,29 ms |
| dopyt zahriaty (316 sk dopytov × 50) | 10,3 µs | 7,0–10,1 µs |
| text 2 040 znakov (~740 tokenov) | 0,59 ms | 0,56–1,57 ms |
| halda po `load()` (mmap) | +57 kB | +2 kB |
| halda po `fromBytes()` | +5 126 kB | +5 124 kB |
**ODHAD pre Xiaomi 15 [O]:** ART (AOT/JIT) 1–3× pomalší ako HotSpot pri takomto kóde; prvé prístupy do mmap súboru čítajú zo
úložiska niekoľko desiatok až stoviek 4 kB stránok → prvý dopyt po spustení ≈ 5–50 ms, ďalšie < 0,1 ms; halda ~0 (stránky sú
v page cache, systém ich môže uvoľniť). Oproti behu textového modelu (~90–110 ms na x86 podľa merania, načítanie sessie 0,35–0,5 s)
je tokenizér zanedbateľný.
**Návrh:** tokenizér vytvárať lenivo spolu s textovou sessiou (prvé hľadanie alebo otvorenie hľadania – môže sa „predohriať" na
pozadí obrazovky hľadania, nie trvalou úlohou), držať ho rovnako dlho ako sessiu a pri `close()` len zahodiť referenciu.
Pri mmap nie je dôvod uvoľňovať ho skôr; pri `fromBytes` (asset) uvoľniť spolu so sessiou.

## 6. Okrajové prípady v Kotline [Z]
- **Malé písmená:** `pyLower` = `Character.toLowerCase(cp)` + výnimka İ (U+0130 → „i" + U+0307, jediné viacznakové mapovanie
  v Pythone) + koncové sigma podľa CPython `handle_capital_sigma` [D: CPython v3.13.9 `Objects/unicodeobject.c` r. 9592–9629:
  kontext z PÔVODNÉHO textu, `cased (case-ignorable)* Σ !(case-ignorable* cased)`]. Kotlin/JVM `String.lowercase(Locale.ROOT)`
  rieši sigma cez hranice slov („AΣ3e" → σ, Python ς) – preto ho nepoužívame. ß ostáva ß, ẞ → ß, Kelvin K → k, Å → å,
  `Locale.ROOT` sa nepotrebuje (nepoužíva sa lowercase reťazca). Case_Ignorable = Mn, Me, Cf, Lm, Sk + 17 znakov Word_Break
  MidLetter/MidNumLet/Single_Quote; Cased = isLowerCase ∨ isUpperCase ∨ isTitleCase – overené na všetkých kódových bodoch.
- **Verzia Unicode:** JDK 21 (Unicode 15.0) = Python 3.13 (15.1) na všetkých kódových bodoch. JDK 17 (Unicode 13; CI používa 17)
  sa líši v 40 mapovaniach, 296 Case_Ignorable a 118 Cased – všetko znaky z Unicode 14/15, ktoré JDK 17 nepozná, okrem jedného
  (U+1734: Mc → Mn v Unicode 14) (`K/jdkcheck/Dump.java`, rovnaká logika spustená na JDK 17 aj 21). Testy po celých kódových bodoch
  preto preskočia znaky nepridelené v bežiacej JVM a U+1734 pod JDK 21. Na telefóne rozhoduje ICU Androidu (Android 16 má novší
  Unicode ako Python 3.13) – odlišnosť môže nastať len pri znakoch z Unicode 16, ktoré nie sú v slovníku (idú cez bajty).
- **NFC/NFD:** referencia NFC nerobí; appka robí `java.text.Normalizer` NFC pred úpravou (súčasť Androidu od API 9 – PREČÍTANÉ, nie overené na zariadení; bez knižnice).
  Zhoda NFC Java vs. Python unicodedata na 414 reťazcoch, ktoré NFC mení: 0 nezhôd. Bez NFC mAP padá (§1.4).
- **Náhradné páry:** mimo BMP sa pracuje s kódovými bodmi (emoji, 𐐀→𐐨, 𝕏, 𠀀 – v zlatej sade, 0 nezhôd); osamotený náhradný znak
  sa vynechá („a\uD800b" = „ab"), test `edgeCases`.
- **Biele znaky:** množina Python `\s` (29 znakov vrátane U+001C–U+001F, U+0085, U+2028/2029, U+3000) natvrdo, overená na všetkých
  kódových bodoch; Java `\s` bez UNICODE_CHARACTER_CLASS chytí len 6 (zmerané, `K/jdkcheck/Ws.java`).
- Prázdny vstup / samá interpunkcia / samé medzery → `[<eos>, <pad>×63]` (rovnako ako referencia).
- Dlhý text: ako meranie `[:64]` bez `<eos>` (test `edgeCases`); slovenský text ~2,75 znaku/token → 63 tokenov ≈ 173 znakov [Z].

## 7. Čo commitnúť a čo nie (návrh)
- **Commitnúť:** `SiglipTokenizer.kt`, `SiglipTokenizerTest.kt`, `src/test/resources/clip/siglip2_golden.json.gz` (386 kB),
  skripty `build_tok.py` + `gen_golden.py` (napr. do `tools/siglip2/`, aby sa súbor dal vyrobiť znova).
- **Necommitovať:** `siglip2_tok*.bin` (4,8–7,1 MB, vyrába sa z tokenizer.json; v appke sa stiahne s modelom). Testy zhody ho hľadajú
  v `$SIGLIP2_TOK_DIR` (overené: premenná prejde cez gw.sh/Gradle do testov, `skipped="0"`) alebo v `src/test/resources/clip/`;
  bez neho sa 4 testy preskočia (assume), testy Unicode bežia vždy. Ak by sa tokenizér predsa dal do assets, test ho má čítať odtiaľ
  a bežal by aj v CI.

## 8. Príkazy na zopakovanie
```bash
K=<scratchpad>/diag/siglip2/tokenizer
B=<scratchpad>/diag/benchmark
W=<scratchpad>/wt69/h2proto
TJ=$B/models/siglip2/textual/tokenizer.json
cd $K/out && python3 -I $K/skripty/build_tok.py $TJ siglip2_tok.bin && python3 -I $K/skripty/build_tok.py $TJ siglip2_tok_full.bin --full
python3 -I $K/skripty/build_tok.py $TJ siglip2_tok_mid.bin --model-ids siglip2_tok.bin.vydatelne_id.bin
python3 -I $K/skripty/crosscheck.py $TJ $K/out/siglip2_tok.bin $K/out/siglip2_tok_full.bin      # 50 000 náhodných, Python kópia
python3 -I $K/skripty/gen_golden.py $TJ $B/queries.py $W/app/src/main/assets/clip/sk_en.tsv $W/app/src/test/resources/clip/siglip2_golden.json.gz
SIGLIP2_TOK_DIR=$K/out <scratchpad>/tools/gw.sh $W --continue \
  :app:testFossDebugUnitTest --tests 'org.fossify.gallery.clip.SiglipTokenizerTest' :app:detekt
# výsledky: $W/app/build/test-results/testFossDebugUnitTest/TEST-org.fossify.gallery.clip.SiglipTokenizerTest.xml (system-out)
OMP_NUM_THREADS=2 nice -n 15 python3 -I $K/skripty/nfd_eval.py                      # NFD/podčiarkovník → K/out/nfd_eval.json
$K/venv/bin/python -I $K/skripty/compare_pipelines.py $TJ $B/queries.py $W/app/src/test/resources/clip/siglip2_golden.json.gz
cd $K/jdkcheck && /usr/lib/jvm/java-17-openjdk-amd64/bin/java Dump.java dump17.txt     # Unicode JDK 17 vs Python
```
(python3 = /usr/local/bin/python3; venv má navyše ftfy 6.3.1 len na porovnanie s open_clip.)

## 9. SHA-256 vyrobených súborov
```
4f9d63e9c78b68c0b8ffcbdeb55b601f941a38d5cb31dfeaf149a623eb644bab  out/siglip2_tok.bin (4 807 704 B)
ae7dfb3cbe4c3b5f3a9b7ae5d0a8d6a40373a27b7324dfd2ea020c3c6dcbd6d6  out/siglip2_tok_full.bin (7 147 456 B)
2b2d0a006afacdd15e21018d754e90df40801df30ee0ce000ba839cf9ce6b640  out/siglip2_tok_mid.bin (5 521 008 B)
76c20a420c3fac84ae04094963ad5749e3df8d085ec6bb53725a31d40e52b8aa  out/siglip2_tok.bin.vydatelne_id.bin (713 300 B)
f70718f84983961f939f828d76efaadf3802e484251134e9ce09220d6fe2a551  prototyp/SiglipTokenizer.kt
0daca23442f0acd2769dd020ddbef6d2cf55266f8170fbe64016081c15c1bdeb  prototyp/SiglipTokenizerTest.kt
6d3f4f97b75b67507a9c5c3c90ae316e10989552350b94541cccf911857b35a6  prototyp/siglip2_golden.json.gz (386 417 B)
4c36762ee5a520cbd6a7540e1b6bbfb5cbd456e4d33aed1f16144664f9f78478  prototyp.diff (528 364 B; 3 súbory, zlaté dáta ako binárny patch)
ce9225f4cbe2ca6df11156200b1714ae03de8a3fc3b849ec8d18e82078661c70  skripty/build_tok.py
e9e90c3f62ca1fcd62180a4d9ba97e79c8154de55dc976bb4053a527f9a26fe0  skripty/gen_golden.py
8b4f0ef98dc23a84fd91acb216fe9e17188cf0bb1bcec120a0acf85e46c4e1e3  skripty/pytok.py
3247b899afb91c180397f8899c77aa986e62c020fa5f4157768c364ecbd9ee8b  skripty/crosscheck.py
3b756a1f04e83dfbc8141f8d8df3e3c02077edd786a578dd20feddaf82f2f155  skripty/quirk.py
ce9134af93b2b656694677adf3855bffbfbf6d821755a345feffb3cc71b91011  skripty/nfd_eval.py
94e161269125dfbcd116aa7e1794f12d91dfdaad0a8c3ce60ccff7f33172de7b  skripty/compare_pipelines.py
34686769eac4e2421132315410f2fc2e4a4a6cf1f2d6dbff88cf00dfd3dd4d1f  out/nfd_eval.json
```
Stiahnuté zdroje (`K/src_ext/`, len na čítanie): tokenizers tag v0.23.3 (`tk_*.rs`), CPython tag v3.13.9 (`cpython_unicodeobject.c`
77ffa6c7…), open_clip main (`open_clip_tokenizer.py` 6e14c64a…, `open_clip_ViT-B-16-SigLIP2.json` 9e67b3fe…), immich main
(`immich_textual.py` 35c8f764…, `immich_transforms.py` af736a33…). Commit main vetiev nebol zistený (GitHub API pre tieto repozitáre
v tejto relácii nedostupné) – SHA-256 súborov ich identifikuje.

## 10. Otvorené rozhodnutia
1. **Dlhý dopyt (> 63 tokenov ≈ 173 znakov):** meranie reže `[:64]` a stratí `<eos>`; open_clip aj immich nechajú `<eos>` na 63.
   mieste (model má `pool_type "last"` – číta poslednú pozíciu). Nezmerané. Možnosti: nechať (presne meranie), prepnúť na
   `<eos>` na konci (jeden riadok v `encode` + pregenerovať zlaté dáta), alebo obmedziť dĺžku dopytu v UI (napr. 150 znakov),
   čím otázka zmizne.
2. **Podčiarkovník:** meranie ho maže („pes_na_pláži" → „pesnapláži", mAP 0,823 vs 0,912), open_clip ho mení na medzeru. Návrh:
   rovnako ako NFC pridať pred úpravu `_` → medzera (pre merané dopyty bez účinku); zatiaľ neimplementované.
3. Kde tokenizér uložiť (odporúčam stiahnuť s modelom, §2) a či test zhody má bežať aj v CI (vyžaduje súbor v repozitári alebo assets).
4. Či runtime oreže tabuľku vnorení na 178 325 id (bezstratovo) – formát a test sú pripravené.
