# Diagnóza: hľadanie podľa predmetu/popisu („mikroskop") — kľúč hladanie-cesta

Repo /home/user/gallery, vetva rel-0.68 (HEAD f5b23b4e3), porovnané s tagom v0.67.4-build110. Repo som nemenil.
Cesty súborov sú relatívne k app/src/main/kotlin/org/fossify/gallery/, ak nie je uvedené inak.
Pomocné skripty: scripts/clip_tok.py (BPE ako ClipTokenizer.kt), scripts/clip_ref.py (referenčná reprodukcia
predspracovania, prekladu, tokenizácie a behu ONNX mimo appky).

Poznámka: relayovaná správa používateľa v harnesse („aplikácia aj pri vypnutom zvuku vydávala zvuk, keď sa
zachytávala tie body") sa týka zvuku pri snímaní bodov (Sféra), nie hľadania. Túto diagnózu som urobil podľa
zadania kroku; zvuk Sféry tu riešený nie je.

## 1. Cesta dopytu „mikroskop"

### Vstupy do hľadania (koľko hľadaní appka má)
| # | Obrazovka | Vstup | Zdroje |
|---|---|---|---|
| A | SearchActivity (hlavné hľadanie) | Domov → pole „Hľadať osobu, text, miesto alebo predmet…" (activities/MainActivity.kt:680, res values/strings.xml:589); Preskúmať → „Hľadať čokoľvek" (MainActivity.kt:566-569, strings.xml:131-132); lupa v hlavnom menu (MainActivity.kt:394, 1640-1648) | názov súboru + SmartSearch (osoby, OCR, QR, CLIP) |
| B | MediaActivity (hľadanie v otvorenom priečinku) | lupa v priečinku (MediaActivity.kt:455-498) | to isté SmartSearch, ale výsledky len z médií priečinka |
| C | PeopleSearchActivity | Ľudia → menu „hľadať" (PeopleActivity.kt:97-99) | mená osôb (podreťazec) ALEBO OCR text, A/ALEBO, dátumy, filter QR, mapa. **Bez CLIP** (PeopleSearchActivity.kt:247-252, 277-305) |
| D | DocsActivity (Dokumenty) | pole hľadania v albume | len OCR text dokumentov (DocsActivity.kt:126-135). **Bez CLIP** |
Miesta (mapa) textovo hľadať nemožno: geo index má len lat/lon (faces/GeoEntity.kt:10-13), hoci hint na Domove sľubuje „miesto".

### Krok za krokom (obrazovka A)
1. Písanie: onSearchTextChangedListener → scheduleSearch, debounce 150 ms, generácia (SearchActivity.kt:38, 102-130). Spustí sa pre každý medzistav („mi", „mik"…), platí posledný.
2. textChanged → na pozadí `SmartSearch.extraPaths(ctx, text)` (SearchActivity.kt:137).
3. SmartSearch.extraPaths (helpers/SmartSearch.kt:27-89):
   - normalizácia malé písmená + bez diakritiky (helpers/TextNormalizer.kt:9-13), rozdelenie na slová, vyhodenie spojok/predložiek (SearchTerms.kt:111-115, 142).
   - (1) Osoby: celé slovo mena alebo slovenský tvar (SearchTerms.nameMatches, SearchTerms.kt:149-155). Ak sa nájde osoba → namedPersonQuery (SmartSearch.kt:46-56). V 0.67.4 to bol podreťazec oboma smermi `n.contains(t) || t.contains(n)` → osoba s krátkym menom/skratkou obsiahnutou v „mikroskop" (napr. „M", „Mik", „Ko") zablokovala CLIP.
   - (2) OCR: `norm_text LIKE '%mikroskop%'` (faces/OcrDao.kt:27-28), prienik pre všetky slová (SmartSearch.kt:61-68).
   - (3) QR: `qr_text LIKE '%mikroskop%'` (faces/QrDao.kt:35-36), slová ≥ 2 znaky, nie mesiace (SearchTerms.kt:145-146).
   - Ak je akákoľvek presná zhoda (osoba/OCR/QR) → vráti LEN tie, **CLIP sa nespustí** (SmartSearch.kt:77-78). Ak dopyt sedel na meno, ale nič nenašiel → prázdne, CLIP sa nespustí (SmartSearch.kt:81).
   - (4) CLIP: `ClipSearch.search(ctx, query, topN=40, minCos=0.23)` (SmartSearch.kt:24-25, 84-85). Posiela sa **pôvodný** dopyt (nie normalizovaný).
4. ClipSearch.search (clip/ClipSearch.kt:90-123):
   - dopyt < 2 znaky → prázdne (:92).
   - ML režim len ak pref `galeria_faces/clip_ml`=true A model clip_ml stiahnutý (:62-64). Inak ak chýba filesDir/clip/textual.onnx (≥ 40 MB) → **ticho prázdne** (:94, ClipModels.kt:23, 30).
   - ML: dopyt priamo do ClipMlEncoder (:105-108); ak zlyhá alebo je vypnutý → SkEnDict.translate(q) → ClipEncoder.encodeText (:109-112).
   - Vektory všetkých fotiek z clip.db sa raz načítajú do pamäte (cache, platná kým sa nezmení COUNT) (:77-87). 20 000 fotiek × 512 × 4 B ≈ 41 MB.
   - skóre = skalárny súčin (vektory sú L2-normalizované → kosínus) (ClipEncoder.kt:212-217), filter ≥ 0.23, zoradenie zostupne, prvých 40 (:116-122).
5. Preklad „mikroskop": SkEnDict má 345 kľúčov (zmerané skriptom), „mikroskop" ani „mikroskopom" tam nie je → slovo ostane (SkEnDict.kt:32).
6. Tokenizácia: `lowercase`, všetko mimo [a-z0-9 ] → medzera (ClipEncoder.kt:110), BPE (ClipTokenizer.kt). Zmerané (scripts/clip_tok.py, vocab/merges z assets):
   - „mikroskop" → [49406, 15096, 532, 909, 3691, 49407] = `mik|ro|sk|op` (4 kúsky bez významu)
   - „microscope" → [49406, 29114, 49407] = jeden token `microscope`
   - „fotky s mikroskopom" → `fo|t|ky|s|mik|ro|sko|pom`
   - „ďalekohľad" → `ale|koh|ad` (diakritika zničená, „ď" a „ľ" sa stali medzerami)
7. Textový vektor: ONNX text session (1 vlákno, OrtOptions.kt:26-35), výstup [0][0] → L2 (ClipEncoder.kt:68-95).
8. Zlúčenie (SearchActivity.kt:144-151): z mAllMedia (všetky médiá, GetMediaAsynctask showAll) sa vezmú tie, ktorých **názov súboru obsahuje text** ALEBO cesta je v `extra`; filter Visibility (zamknuté/vylúčené/skryté); `sortBy { !name.startsWith(text) }` — stabilné triedenie, takže **poradie podľa podobnosti CLIP sa stratí**, ostane poradie mriežky (dátum) a potom groupMedia podľa dátumu (MediaFetcher.kt:805-830).
9. Prázdny výsledok → „no_items_found" (SearchActivity.kt:158-160). Žiadna informácia o stave CLIP.
Obrazovka B rovnako, ale filter je `mMedia` priečinka (MediaActivity.kt:466-467) — CLIP top 40 sa berie z celej knižnice PRED zúžením na priečinok.

## 2. Prečo sa fotka s mikroskopom nenájde (podľa pravdepodobnosti u Lukáša, verzia 0.67.4)
1. **Dopyt sa nepreloží a model ho nepochopí** (istota pre dopyt „mikroskop"): slovník nemá slovo, CLIP dostane `mik ro sk op`. Či to ViT-B/32 aspoň čiastočne spojí s mikroskopom, som nezmeral (huggingface.co je z kontajnera blokovaný) — odhad: slabo, skóre sa bude motať okolo prahu 0.23 a vyhrajú náhodné fotky alebo nič. Slovo „microscope" je v slovníku CLIP jeden token, takže anglický dopyt by mal výrazne lepšiu šancu (odhad, overiť meraním).
2. **Model chýba (Kôš v 0.67.4)**: 0.67.4 Activity.kt:518 `recycleBin.deleteRecursively()`, kde `recycleBin = filesDir` (extensions/Context.kt:150) → zmaže filesDir/clip aj filesDir/clip_ml. clip.db (v databases/) ostane. Potom ClipSearch vráti ticho prázdne (ClipSearch.kt:94); automatické spracovanie model znova nestiahne (IndexingService.kt:176-180 vyžaduje bothPresent); Nastavenia → CLIP riadok stále hlási „Spracované fotky: N — predmety hľadaj cez lupu" (SettingsActivity.kt:1612 — počet riadkov má prednosť pred kontrolou modelu); Domov hlási „Hotovo ✓" (MainActivity.kt:894, overallPercent CLIP bez modelu nepočíta, IndexStatus.kt:106-110). V rel-0.68 je Kôš opravený (helpers/RecycleBinRules.kt:22 APP_DATA), ale **už zmazaný model sa sám nevráti**.
3. **Index neúplný**: CLIP je ťažká úloha a HeavyGate pustí naraz len jednu (helpers/HeavyGate.kt:7-9), poradie FIFO; CLIP si miesto pýta až po stiahnutí modelu a pri prvej fotke (ClipIndexer.kt:86, 131-139), takže v praxi čaká za tvárami a OCR. Pri prerušení denným limitom Androidu je to úloha, ktorá najskôr ostane nedokončená (odhad na základe poradia; rieši iný agent). Ľahký profil CLIP vôbec nespúšťa (IndexingService.kt:186-187, ProcessingPolicy.kt:36, 56). Index obsahuje len MediaStore.Images (ClipIndexer.kt:182-198) — videá nikdy.
   Kde to používateľ vidí: Nastavenia → „Spracovanie knižnice" (len celkové %, CLIP je 1/6 priemeru), **podržanie** ukáže rozpis „Hľadanie predmetov (CLIP) — X % (done / total)" (SettingsActivity.kt:1478-1484); riadok CLIP je skrytý pod „Pokročilé nástroje" (SettingsActivity.kt:1521-1535) a ukazuje len počet bez celku (strings.xml:118). V hľadaní nič.
4. **OCR/QR zhoda zablokuje CLIP**: ak čo i len jedna fotka má v OCR texte podreťazec „mikroskop" (krabica, návod, dokument, „mikroskopia"), alebo QR obsahuje „mikroskop" (URL e-shopu), vrátia sa len tie a CLIP sa nespustí (SmartSearch.kt:77-78). Pravdepodobnosť stredná (u človeka, ktorý fotí mikroskopy).
5. **Malý predmet / výrez**: dekódovanie na ≤ 512 px mocninou dvoch (faces/UprightDecoder.kt:32-37), výrez stredového štvorca, zmenšenie na 224 (ClipEncoder.kt:161-176). Fotka 4096×3072 → 512×384 → štvorec 384 → 224; zo šírky sa zahodí 25 % (4:3), pri 16:9 44 %, pri 20:9 55 %. Predmet široký 10 % šírky fotky (410 px) má vo vstupe ≈ 30 px ≈ jedna dlaždica 32×32 z mriežky 7×7 ViT-B/32. Mikroskop na okraji alebo v pozadí sa stratí.
6. **Slabý model a kvantizácia**: OpenAI ViT-B/32 je najslabší bežný CLIP (ImageNet zero-shot ≈ 63 % podľa literatúry, odhad z pamäti), prvá voľba je int8 kvantovaná verzia (ClipModels.kt:14-21). Vplyv kvantizácie nezmeraný.
7. **Prah 0.23 a strop 40**: prah je absolútny (SmartSearch.kt:24). Pre jedno anglické slovo bez šablóny „a photo of …" bývajú skóre správnych dvojíc okolo 0.25–0.32 (odhad), takže časť správnych fotiek môže padnúť pod prah. Strop 40 sa berie PRED filtrom viditeľnosti a priečinka (SearchActivity.kt:145-147, MediaActivity.kt:466-467).
8. **Poradie výsledkov**: aj keď sa mikroskop nájde, nie je navrchu — poradie relevancie sa zahodí (SearchActivity.kt:149), 40 fotiek rozhádzaných podľa dátumu pôsobí ako „nefunguje".
9. **Neotočené fotky v 0.67.4**: vektory fotiek na výšku počítané bez EXIF otočenia (0.67.4 ClipIndexer.decode bez EXIF); rel-0.68 prepočíta (ClipUprightRedo.kt). Vplyv závisí od toho, či Xiaomi ukladá orientáciu do EXIF (neoverené).
10. Vylúčené/zamknuté priečinky sa zámerne neindexujú (ClipIndexer.kt:68-71) a výsledky sa filtrujú (SearchActivity.kt:144-147) — správne podľa pravidiel.
11. Osoba s krátkym menom v 0.67.4 (podreťazec, pozri 1.3) — nízka pravdepodobnosť.

## 3. Čo vidí používateľ, keď hľadanie podľa popisu nemôže fungovať
- Žiadny model / model zmazaný / text session sa nenačíta / prázdny index: ClipSearch vráti prázdne bez dôvodu (ClipSearch.kt:94, 113, 115; výnimky pohltené :97-99). SearchActivity ukáže len „Nenašli sa žiadne položky" (SearchActivity.kt:159). Toast „Hľadanie zlyhalo" len pri výnimke mimo SmartSearch (SearchActivity.kt:168-174) — CLIP chyby sa sem nedostanú.
- `ClipSearch.available()` existuje (ClipSearch.kt:58-59), ale nikto ho nevolá (grep).
- Sťahovanie zlyhalo: chyba ide do priebehu spracovania (ClipIndexer.kt:62-63, IndexingService fail) — v hľadaní nič.
- Nastavenia CLIP riadok pri zmazanom modeli klame (SettingsActivity.kt:1610-1615), Domov hlási „Hotovo" (MainActivity.kt:894).
**Návrh UI** (nad výsledkami, jeden riadok, tykanie):
- model chýba: „Hľadanie podľa popisu je vypnuté — chýba model (~150 MB). Ťukni a stiahni ho (Wi-Fi)."
- index neúplný: „Podľa popisu: spracovaných 3 200 z 18 000 fotiek. Zvyšok dobehne pri spracovaní knižnice."
- dopyt nepreložený: „Slovo „mikroskop" nepoznám — skús po anglicky („microscope") alebo zapni hľadanie po slovensky."
- presná zhoda zablokovala CLIP: sekcia „Text na fotke (2)" + sekcia „Podobné podľa popisu" s tlačidlom.
- výsledky CLIP zoradené podľa podobnosti, bez delenia podľa dátumu.
Celok pre „z N" počítať len z povolených priečinkov (IndexScope), nie z celého MediaStore (IndexStatus.kt:41-47, 100-101 — teraz CLIP pri vylúčených priečinkoch nikdy nedosiahne 100 %).

## 4. Presný formát pre beh mimo appky
### Modely (ClipModels.kt:14-21, 22-27)
- vizuál: 1. https://huggingface.co/IacobIonut01/Gallery/resolve/main/clip/visual_quant.onnx ; 2. https://huggingface.co/immich-app/ViT-B-32__openai/resolve/main/visual/model.onnx → filesDir/clip/visual.onnx, platný ak ≥ 60 000 000 B.
- text: 1. https://huggingface.co/IacobIonut01/Gallery/resolve/main/clip/textual_quant.onnx ; 2. https://huggingface.co/immich-app/ViT-B-32__openai/resolve/main/textual/model.onnx → filesDir/clip/textual.onnx, ≥ 40 000 000 B.
- Prvá URL, ktorá sa stiahne a má min. veľkosť, vyhráva (ClipModels.kt:56-69); bez SHA-256, bez pevnej revízie (`main`), bez skúšobného načítania. Vizuál a text môžu teoreticky pochádzať z rôznych repozitárov.
- multilingválny text (voliteľný): https://huggingface.co/ajaleksa/clip-onnx-models/resolve/main/text-multilingual/model.onnx (≥ 120 MB) + .../text-multilingual/tokenizer.json (≥ 1 MB) → filesDir/clip_ml/ (ClipMlModels.kt:16-31).
- Názvy vstupov/výstupov ONNX appka NEPOUŽÍVA podľa mena: vizuál = `inputNames.first()`, výstup index 0 (ClipEncoder.kt:54-58); text = vstup[0] ids, vstup[1] (ak existuje) maska, výstup index 0 (:72-86). Skutočné mená som neoveril (huggingface.co blokovaný proxy). Odhad: immich vizuál `image`→`embedding`, immich text `text`→`embedding` (1 vstup); kvantované (export HF/optimum) `pixel_values`→`image_embeds`, `input_ids`+`attention_mask`→`text_embeds`. Ďalší agent nech to overí cez onnx.load / InferenceSession.get_inputs().
### Obrázok (UprightDecoder.decode(path, 512) + ClipEncoder.preprocess)
1. Rozmery z hlavičky; `sample` = najmenšia mocnina 2, pre ktorú `w/sample ≤ 512` a `h/sample ≤ 512` (celočíselné delenie) (UprightDecoder.kt:32-33).
2. BitmapFactory.decodeFile s inSampleSize=sample, ARGB_8888 (:34-37) — pri JPEG je to škálovanie v DCT (≈ priemer blokov); v Pythone ≈ `Image.draft` alebo BOX.
3. EXIF orientácia: zrkadlenie (postScale −1,1) PRED otočením; ROTATE_90/180/270, TRANSPOSE = zrkadlo+270°, TRANSVERSE = zrkadlo+90°; createBitmap s filter=true (:39-82). ≈ `ImageOps.exif_transpose`.
4. Výrez stredového štvorca: ak w ≥ h: x = w/2 − h/2 (celočíselne), y = 0, strana = h; inak x = 0, y = h/2 − w/2, strana = w (ClipEncoder.kt:162-174).
5. Zmenšenie štvorca na 224×224 `createScaledBitmap(..., filter=true)` = bilineárne, bez antialiasu (:175). (OpenAI používa bicubic resize kratšej strany + center crop — geometricky to isté, interpolácia iná.)
6. Pixely ARGB → R,G,B /255; (x − mean)/std, mean = [0.48145466, 0.4578275, 0.40821073], std = [0.26862954, 0.26130258, 0.27577711]; poradie RGB, layout CHW, float32, tvar [1,3,224,224], dávka 1 (:156-158, 177-191).
7. Výstup [1,512] → L2 normalizácia (norma max(‖v‖,1e-9)) (:194-199).
### Text (ClipEncoder.tokenize + ClipTokenizer)
1. (bez ML) SkEnDict.translate: slová podľa `\s+`, kľúč = malé písmená bez diakritiky (NFD, odstránenie \p{Mn}); greedy frázy 3, 2, potom slovo; neznáme slovo sa vráti **pôvodné** (s diakritikou) (SkEnDict.kt:9-41). 345 kľúčov.
2. `lowercase()`, `[^a-z0-9 ]` → medzera, trim, zlúčenie medzier (ClipEncoder.kt:110).
3. Regex `<\|startoftext\|>|<\|endoftext\|>|'s|'t|'re|'ve|'m|'ll|'d|[\p{L}]+|[\p{N}]|[^\s\p{L}\p{N}]+`, byte→unicode mapa GPT-2 (ClipByteEncoder.kt), BPE s merges z assets/clip/merges.txt (prvý riadok `#version` sa preskočí, poradie = rank), `</w>` nahradené medzerou; slovník assets/clip/vocab.json (49 408 položiek, 48 894 merges, max id 49407 — zmerané) (ClipEncoder.kt:125-153, ClipTokenizer.kt).
4. [49406 BOS] + tokeny + [49407 EOS], dĺžka kontextu 77, doplnenie 0; viac ako 77 sa oreže (EOS sa stratí); maska 1 pre prvých min(len,77), inak 0; typ **int32** (IntBuffer), tvar [1,77] (ClipEncoder.kt:72-81, 108-123).
5. Výstup [1,512] → L2.
6. Šablóna typu „a photo of a …" sa NEPOUŽÍVA.
### Multilingválny text (ClipMlEncoder + BertTokenizer)
BERT WordPiece cased (bez lowercase, s diakritikou), čistenie riadiacich znakov, medzery okolo CJK, delenie na interpunkcii, `##` pokračovania, slovo > 100 znakov alebo nerozložiteľné → [UNK]; [CLS] … [SEP], max 128; vocab z tokenizer.json → model.vocab; input_ids a attention_mask (samé 1) **int64**, tvar [1,len] bez paddingu; vstupy hľadané podľa mena „input_ids" / „mask"; výstup index 0 riadok 0 → L2 (BertTokenizer.kt, ClipMlEncoder.kt:39-67). Zhoda priestoru s ViT-B/32 je v kóde označená „<over sa až testom>" (ClipMlModels.kt:13).
### Uloženie a porovnanie
- clip.db (Room v1, fallbackToDestructiveMigration — prestaviteľný index) tabuľka `clip_index(path TEXT PK, embedding BLOB, indexed_at INTEGER ms)` (ClipEntity.kt, ClipDatabase.kt:9-22).
- embedding = 512 × float32, ByteOrder.nativeOrder (na ARM aj x86 little-endian) = 2048 B (ClipEncoder.kt:201-210). Python: `np.frombuffer(blob, '<f4')`.
- podobnosť = Σ a_i·b_i cez min(len) (ClipEncoder.kt:212-217); prah 0.23, top 40 (SmartSearch.kt:24-25); defaulty ClipSearch 0.20/60 sa nepoužívajú (ClipSearch.kt:90).
- Reprodukcia: scripts/clip_ref.py (`tok`, `img`, `text`).

## 5. Možnosti zlepšenia
Pozri proposals H1–H12 vo výstupe; zhrnutie:
- H1 stav hľadania podľa popisu priamo v hľadaní; H2 „Nájdi podobné fotky" z prehliadača cez existujúce obrázkové vektory (pre konkrétny predmet funguje lepšie než text a nevyžaduje preklad); H3 nebrániť CLIP presnými OCR/QR zhodami a radiť podľa podobnosti; H4 viacjazyčný/lepší model namiesto slovníka (merať kandidátov: aktuálny kvant. B/32, fp32 B/32, multilingválny text B/32, SigLIP2 multilingválny, MobileCLIP2 + slovník); H5 viac výrezov na fotku (celá fotka s okrajmi + 3 výrezy pozdĺž dlhšej strany), max cez vektory; H6 verzia modelu v DB a paralelný nový index; H7 rýchlosť (vlákna 2→4 pri nabíjaní, XNNPACK EP, dekódovanie v predstihu, MediaStore miniatúry); H8 SHA-256 + pevná revízia + skúšobné načítanie; H9 opraviť diakritiku a spojky v texte pre CLIP; H10 opraviť stavové texty (Domov, Nastavenia, celok z povolených priečinkov); H11 automaticky obnoviť zmazaný model na Wi-Fi; H12 top-N až po filtri priečinka/viditeľnosti.

## Neoverené
- Mená a typy vstupov/výstupov ONNX a reálne skóre (huggingface.co: 403 z proxy agenta).
- Či „mik ro sk op" dá v ViT-B/32 použiteľný vektor; skutočné rozloženie skóre voči prahu 0.23.
- Či má Lukáš zmazaný model (Kôš) a koľko % CLIP indexu má (treba podržať prehľad v Nastaveniach).
- Či Xiaomi ukladá orientáciu do EXIF; vplyv kvantizácie.
- Výstup multilingválneho modelu (512 vs 768, pooling).
