export const meta = {
  name: 'priprava-h2-siglip2',
  description: 'Príprava línie „presnejšie hľadanie" (SigLIP 2) pre Galériu+: overenie behu na ONNX Runtime 1.20, tokenizér v Kotline, odkiaľ sťahovať súbory, mapa zmien v appke, návrh a jeho oponentúra',
  phases: [
    { title: 'Overenie', detail: 'štyri nezávislé prieskumy: runtime, tokenizér, hosting, kód appky', model: 'claude-opus-5-5' },
    { title: 'Návrh', detail: 'syntéza do návrhu línie a zoznamu rozhodnutí', model: 'claude-opus-5-5' },
    { title: 'Oponentúra', detail: 'nezávislá kontrola návrhu proti kódu a meraniam', model: 'claude-opus-5-5' },
  ],
}

const SP = '<scratchpad>'
const B = SP + '/diag/benchmark'
const OUT = SP + '/diag/siglip2'
const AAR = '/root/.gradle/caches/modules-2/files-2.1/com.microsoft.onnxruntime/onnxruntime-android/1.20.0/3da954a75c5ef76db740648067831b1c4cdb29b9/onnxruntime-android-1.20.0.aar'

const COMMON = `Appka „Galéria+" (Android, Kotlin, fork Fossify Gallery; kód /home/user/gallery, strom 796bd5fdc) hľadá fotky podľa popisu modelom CLIP ViT-B/32 cez ONNX Runtime (závislosť com.microsoft.onnxruntime:onnxruntime-android:1.20.0, kód v app/src/main/kotlin/org/fossify/gallery/clip/). Slovenský dopyt sa dnes prekladá slovníkom do angličtiny. Meranie (${B}/vysledky.md – PREČÍTAJ CELÉ, je to východisko) ukázalo, že model SigLIP 2 B/16-224 rozumie slovenčine priamo a je výrazne presnejší (mAP sk 0,91 oproti 0,15). Vedúci vývoja chce výmenu modelu pripraviť ako samostatnú líniu po vydaní 0.69.0. Používateľ Lukáš má Xiaomi 15 (Snapdragon 8 Elite, Android 16); appka sa pred vydaním NEDÁ vyskúšať na telefóne, takže všetko, čo sa dá overiť tu, sa musí overiť tu.

Čo už existuje v ${B}: skripty merania (bench2.py, queries.py, clip_tok.py, clip_ref.py, emb_rowq.py, fetch.sh, prep_data.py, table.py, thresholds.py), dáta (data/: Caltech-256 a COCO), výsledky (results/), modely (models/siglip2/visual/model.onnx fp32, model_w4.onnx 61 MB = MatMulNBits 4 bity, model_w8.onnx, model_q8.onnx; models/siglip2/textual/model.onnx fp32 1,1 GB, model_q8row.onnx 278 MB = MatMulNBits 4 bity + tabuľka vnorení int8 so škálou po riadkoch, tokenizer.json 34 MB). Python: /usr/local/bin/python3 s onnxruntime 1.29, onnx 1.23, numpy 2.5, tokenizers 0.23.

Železné pravidlá projektu: všetko lokálne v telefóne, žiadny cloud; žiadna nová ťažká knižnica v APK; nič nesmie bežať trvalo na pozadí; zamknuté a vylúčené priečinky sa nikdy nespracúvajú, nezobrazujú ani neposielajú; databázy people.db, faces.db, extras.db a family.db sú nenahraditeľné (zmena len s Room migráciou a exportovanou schémou v app/schemas) – index CLIP (clip.db) je naopak prestaviteľný a smie sa postaviť nanovo; isMinifyEnabled ostáva false; texty appky po slovensky, tykanie.

Pravidlá práce: v /home/user/gallery NIČ nemeň a nič necommituj; do ${SP}/wt69/e0, ${SP}/wt69/e2a a ${SP}/wt69/e1a nesiahaj (pracujú tam iní). Nič nepushuj, nič nezverejňuj, nikam neposielaj nič o používateľovi ani o projekte (verejné sťahovanie modelov a dokumentácie je v poriadku). Všetko, čo vyrobíš, ukladaj do ${OUT}/<tvoj kľúč>/ (vytvor si ho); modely z ${B}/models nemaž ani neprepisuj. Stroj má 4 jadrá a 15 GB RAM a súčasne na ňom bežia zostavenia Gradle iných agentov: ťažké výpočty púšťaj cez \`nice -n 15\`, najviac 2 vlákna (intra_op_num_threads=2, OMP_NUM_THREADS=2), vždy len jeden ťažký proces naraz, pred načítaním 1 GB modelu pozri \`free -g\`. Dlhé príkazy púšťaj na pozadí a čakaj na výsledok.
Poctivosť: rozlišuj ZMERANÉ / PREČÍTANÉ V DOKUMENTÁCII (s odkazom) / ODHAD. Na pamäť sa nespoliehaj – čo sa týka ONNX Runtime, kvantizácie a formátov, vždy si to over spustením alebo v dokumentácii a zdrojákoch. Čo si neoveril, napíš do not_verified. Správu napíš po slovensky do ${OUT}/<kľúč>/sprava.md (fakty, čísla, príkazy na zopakovanie, SHA-256 vyrobených súborov) a vráť štruktúrovaný výsledok.`

const REPORT = {
  type: 'object',
  properties: {
    report_path: { type: 'string' },
    measured: { type: 'array', items: { type: 'string' } },
    documented: { type: 'array', items: { type: 'string' } },
    estimates: { type: 'array', items: { type: 'string' } },
    not_verified: { type: 'array', items: { type: 'string' } },
    artifacts: { type: 'array', items: { type: 'object', properties: {
      path: { type: 'string' }, what: { type: 'string' }, sha256: { type: 'string' }, bytes: { type: 'string' },
    }, required: ['path', 'what'] } },
    recommendations: { type: 'array', items: { type: 'string' } },
    open_decisions: { type: 'array', items: { type: 'string' } },
    summary: { type: 'string' },
  },
  required: ['report_path', 'measured', 'not_verified', 'recommendations', 'summary'],
}

const TOPICS = [
  {
    key: 'runtime',
    prompt: `TVOJ PRIESKUM (kľúč „runtime"): pobežia odvodené súbory modelu na ONNX Runtime 1.20.0, ktorý má appka, a ako ich vyrobiť opakovateľne?
1. Knižnica appky: rozbaľ ${AAR} do svojho priečinka a zisti, čo obsahuje (jni/arm64-v8a/libonnxruntime.so – je to plné zostavenie? nájdi v ňom reťazce operátorov MatMulNBits, DequantizeLinear, Gather, com.microsoft; ktoré execution providery obsahuje – XNNPACK, NNAPI?). V dokumentácii a poznámkach k vydaniam ONNX Runtime dohľadaj, od ktorej verzie je MatMulNBits a s akými atribútmi (bits, block_size, accuracy_level, verzia operátora) a čo z toho vie 1.20.0.
2. Rozbor súborov: onnx-om vypíš pre models/siglip2/visual/model_w4.onnx a textual/model_q8row.onnx IR verziu, opsety, histogram operátorov, atribúty uzlov MatMulNBits, ako je spravená tabuľka vnorení (Gather nad int8 a až potom škálovanie, alebo dekvantizácia celej tabuľky?), vstupy a výstupy s typmi a tvarmi.
3. Beh na 1.20.0: vytvor venv (python3 -m venv) s onnxruntime==1.20.0 a over, že sa oba súbory načítajú a dávajú rovnaké vektory ako fp32 referencia pod 1.29 (aspoň 200 obrázkov z data/ a všetkých 148 dopytov z queries.py; kosínus min / priemer). Spusti pod 1.20.0 meranie Caltech pre telefónnu konfiguráciu (obraz w4 + text q8row, slovenský dopyt) – mAP má sedieť s 0,912 z vysledky.md. Nastavenia relácie daj rovnaké ako appka (prečítaj app/src/main/kotlin/org/fossify/gallery/clip/OrtOptions.kt, ClipEncoder.kt, ClipByteEncoder.kt).
4. Java API: stiahni z Maven Central com.microsoft.onnxruntime:onnxruntime:1.20.0 (JAR pre JVM) a krátkym programom v Jave (javac/java sú na stroji, JDK 21) načítaj oba súbory cez rovnaké API, aké volá appka (OrtEnvironment, SessionOptions z OrtOptions.kt), spusti jeden obrázok a jeden dopyt a porovnaj s Pythonom. Zmeraj čas načítania relácie a špičkovú pamäť procesu (RSS) pre obraz aj text – text má 256 000 × 768 vnorení, zaujíma nás, či sa pri načítaní nerozbalí na fp32 (≈ 790 MB).
5. Opakovateľná výroba: nájdi v ${B} presný postup, ktorým vznikli model_w4.onnx a model_q8row.onnx (skripty, parametre kvantizéra). Napíš jeden skript make_phone_models.py s pevnými verziami balíkov (requirements.txt), ktorý z pôvodných súborov immich (pevná revízia a SHA-256 z fetch.sh) vyrobí oba telefónne súbory a vypíše ich SHA-256. Spusti ho DVAKRÁT v čistom venv a porovnaj SHA-256 výstupov medzi behmi aj s existujúcimi súbormi (je výroba deterministická?). Zmeraj čas a špičkovú pamäť výroby (aby bolo jasné, či sa dá pustiť v bežnom CI stroji so 7 GB RAM).
6. Zmenšenie textového modelu BEZ straty: dopyt sa pred tokenizáciou prevádza na malé písmená a ASCII interpunkcia sa odstraňuje (over v bench2.py / clip_tok.py, ako presne). Tokeny slovníka, ktoré obsahujú veľké písmeno alebo odstraňovaný znak, teda nikdy nevzniknú. Spočítaj, koľko z 256 000 tokenov je dosiahnuteľných (plus špeciálne tokeny a bajtové <0xNN>), vyrob variant textového modelu s tabuľkou vnorení len pre dosiahnuteľné tokeny (nové číslovanie; mapu staré id → nové id ulož) a over na 148 dopytoch + aspoň 2 000 ďalších reťazcoch (slovenčina s diakritikou, čeština, angličtina, čísla, emoji, cyrilika), že vektory sú zhodné s neorezaným modelom (kosínus ≥ 0,9999). Uveď veľkosť súboru. Ak to nevyjde bezstratovo, napíš prečo.
7. Rýchlosť obrazu: porovnaj na tomto stroji (2 vlákna, nice) obraz fp32, w4, w4 s accuracy_level=4 a fp16 (ak sa dá vyrobiť) – ms na obrázok a kvalitu na 500 obrázkoch Caltech. Čo z toho sa dá čakať na ARM, daj len ako ODHAD s odôvodnením; navrhni, čo má appka zmerať sama na telefóne pri prvých fotkách (diagnostika), aby sme to vedeli.
Výsledok: jasné ÁNO/NIE, či telefónna konfigurácia beží na ORT 1.20.0 bez zmeny závislosti, s dôkazom; finálne odporúčané súbory s SHA-256 a veľkosťou; skript výroby.`,
  },
  {
    key: 'tokenizer',
    prompt: `TVOJ PRIESKUM (kľúč „tokenizer"): prevod dopytu na tokeny pre SigLIP 2 v čistom Kotline, bez novej knižnice, overený na zhodu s referenciou.
1. Referencia: zisti PRESNE, ako meranie pripravovalo text pre SigLIP 2 (${B}/bench2.py, clip_tok.py a súvisiace): úprava textu („canonicalize" – malé písmená, odstránenie interpunkcie, medzery, čo s podčiarkovníkom, diakritika ostáva), tokenizér z models/siglip2/textual/tokenizer.json (prečítaj jeho štruktúru: model BPE, vocab, merges, byte_fallback, normalizer, pre_tokenizer, post_processor, added_tokens, špeciálne tokeny), <eos>, dĺžka 64, doplnenie, typ vstupu. Porovnaj so zdrojákmi open_clip (canonicalize_text, HFTokenizer) a s tým, čo robí immich (machine-learning, textový enkodér pre SigLIP) – stiahni si príslušné zdrojové súbory z verejných repozitárov a čítaj ich, nespoliehaj sa na pamäť. Ak sa meranie od open_clip/immich v niečom líši, napíš to – appka musí robiť to, čo bolo ZMERANÉ.
2. Formát do appky: tokenizer.json má 34 MB. Navrhni kompaktný súbor (alebo dva), z ktorého Kotlin načíta slovník a pravidlá zlučovania rýchlo a s malou pamäťou (napr. primitívne polia, hašovanie párov do Long, nie mapy objektov). Zváž aj bezstratové orezanie na tokeny dosiahnuteľné po úprave textu (bez veľkých písmen a odstraňovanej interpunkcie) – iný agent („runtime") skúma zodpovedajúce orezanie tabuľky vnorení v modeli; navrhni formát tak, aby vedel niesť mapu id (napíš svoj návrh do správy, nečakaj naňho). Uveď veľkosť surovú a po zip kompresii (tak sa uloží v APK, alebo sa stiahne s modelom – porovnaj obe možnosti).
3. Prototyp v Kotline: vytvor si pracovnú kópiu \`git -C /home/user/gallery worktree add ${SP}/wt69/h2proto -b proto-h2 origin/rel-0.69\` (vetvu NEPUSHUJ) a v nej napíš triedu tokenizéra (v balíku org.fossify.gallery.clip, štýlom podľa existujúceho ClipTokenizer.kt a BertTokenizer.kt) a JVM unit test, ktorý načíta „zlaté" vektory vyrobené Pythonom (knižnica tokenizers + rovnaká úprava textu ako v meraní) pre ≥ 3 000 reťazcov: slovenské dopyty z queries.py a heslá z app/src/main/assets/clip/sk_en.tsv, vety s diakritikou aj bez, čeština, angličtina, čísla, zmiešané písmo, emoji, cyrilika, čínština, veľmi dlhý text (> 64 tokenov – orezanie), prázdny reťazec, samé medzery, samá interpunkcia, tabulátory a nové riadky, znaky mimo BMP. Zhoda id musí byť 100 %. Testy púšťaj cez ${SP}/tools/gw.sh ${SP}/wt69/h2proto :app:testFossDebugUnitTest --tests '<trieda testu>' (skript drží zámok – naraz beží len jedno zostavenie; púšťaj na pozadí a čakaj; prvé zostavenie novej pracovnej kópie trvá niekoľko minút). Veľké testovacie dáta drž mimo repozitára alebo malé (zlaté vektory zip do pár stoviek kB v app/src/test/resources) – napíš, čo navrhuješ commitnúť a čo nie.
4. Zmeraj na JVM čas načítania tokenizéra, čas na jeden dopyt a pamäť (heap pred a po). Daj ODHAD pre telefón a návrh, kedy tokenizér načítať a kedy uvoľniť.
5. Okrajové prípady v Kotline: malé písmená podľa Pythonu vs. Kotlin (Locale.ROOT; znaky ako İ, ß, grécke koncové sigma), normalizácia Unicode (NFC/NFD – používateľ môže vložiť text s rozloženou diakritikou; čo robí referencia a čo má robiť appka?), náhradné páry. Každý rozdiel doluž testom.
Výsledok: súbory prototypu (cesta v pracovnej kópii + diff uložený do ${OUT}/tokenizer/prototyp.diff), formát a veľkosť súboru tokenizéra, výsledok testu zhody (počet reťazcov, počet nezhôd), merania.`,
  },
  {
    key: 'hosting',
    prompt: `TVOJ PRIESKUM (kľúč „hosting"): odkiaľ si telefón stiahne súbory modelu a s akou licenciou.
Stav: pôvodné súbory sú verejne na Hugging Face (immich-app/ViT-B-16-SigLIP2__webli, pevná revízia v ${B}/fetch.sh), ale sú veľké (obraz 372 MB, text 1 129 MB). Meranie odporúča odvodené súbory (obraz 61 MB, text 278 MB), ktoré treba niekde verejne uložiť s pevnou adresou a SHA-256. Appka dnes sťahuje modely priamo z Hugging Face s pevnou revíziou a kontrolou SHA-256 (clip/ClipModels.kt, ModelDownload.kt, ModelChecksum.kt – prečítaj, vrátane toho, ako sa správa pri prerušení, na mobilných dátach a pri chybe). Repozitár appky je verejný na GitHube (mrlukas161/Gallery). Vývojová relácia NEMÔŽE vytvárať vydania GitHubu (403) a GitHub Actions sú v repozitári momentálne vypnuté; vetvy pushovať vie. Používateľ nemá účet na Hugging Face (ber to ako predpoklad).
1. Hotové verejné alternatívy: cez verejné API Hugging Face (https://huggingface.co/api/models/<id>/tree/<rev>?recursive=1) zisti, aké ONNX varianty SigLIP 2 base patch16 224 existujú inde (napr. onnx-community/siglip2-base-patch16-224-ONNX a podobné; hľadaj aj cez https://huggingface.co/api/models?search=siglip2) – súbory, veľkosti, revízie, licencie. Vyber kandidátov s celkovou veľkosťou do ~450 MB, stiahni ich do svojho priečinka (pozor na miesto: voľných je ~30 GB, drž sa pod 6 GB a po zmeraní nepotrebné zmaž) a zmeraj slovenskú kvalitu na Caltech rovnakým postupom ako ${B}/bench2.py (60 slovenských dopytov; pozor, že export z transformers môže mať iné vstupy, výstupy, predspracovanie obrazu a tokenizáciu než export immich – zisti a dodrž). Over, že bežia na onnxruntime 1.20.0 (venv s onnxruntime==1.20.0). Výsledok: tabuľka kandidát → veľkosť, mAP sk, beží na 1.20 áno/nie, čo by sa muselo v appke spraviť inak.
2. Vlastné uloženie odvodených súborov – zisti z dokumentácie GitHubu (cituj odkazy) a over, čo sa overiť dá: (a) prílohy vydania (limit veľkosti súboru, stálosť adresy, podpora Range a pokračovania sťahovania, limity prenosu); (b) samostatná vetva bez histórie s modelom rozdeleným na časti pod 100 MB a sťahovanie cez raw.githubusercontent.com s pevným SHA commitu (limity veľkosti súboru a repozitára, pravidlá používania, obmedzenia prenosu, podpora Range; over správanie na ľubovoľnom existujúcom veľkom verejnom súbore: hlavičky, Range požiadavka); (c) Git LFS (kvóty zdarma); (d) iné bezplatné a trvalé verejné úložisko bez účtu používateľa, ak existuje rozumné. Pre každú možnosť: čo musí spraviť používateľ (koľko klikov), čo vie spraviť vývojová relácia sama, riziká (zmiznutie súboru, limity, nafúknutie repozitára), ako sa vymení model za novú verziu.
3. Licencie: licencia váh SigLIP 2 (karta modelu google/siglip2-base-patch16-224), licencia exportu immich, čo vyžaduje šírenie UPRAVENÝCH súborov (text licencie, oznámenie o zmenách) a čo má appka uviesť (kde dnes uvádza licencie tretích strán – nájdi v kóde).
4. Záloha: čo ak adresa prestane fungovať – appka má dnes zoznam adries po poradí (ClipModels.downloadAny). Navrhni poradie zdrojov (vlastný odvodený súbor → …?) a či je rozumná núdzová cesta cez pôvodné veľké súbory immich.
Výsledok: odporúčaná možnosť s presnými krokmi, čo treba od používateľa, a dve zálohy; všetko, čo je len z dokumentácie a nie overené, označ.`,
  },
  {
    key: 'kod',
    prompt: `TVOJ PRIESKUM (kľúč „kod"): mapa zmien v appke pri výmene modelu hľadania. Len čítaj kód (nič nespúšťaj okrem grep/čítania).
1. Zmapuj všetko, čo sa dotýka CLIP: balík clip/ (ClipModels, ClipMlModels, ModelDownload, ModelChecksum, ClipEncoder, ClipByteEncoder, ClipMlEncoder, ClipTokenizer, BertTokenizer, OrtOptions, ClipIndexer, ClipUprightRedo, ClipDatabase/Dao/Entity + app/schemas/org.fossify.gallery.clip.ClipDatabase, ClipSearch, DescriptionSearch, DescribedPlan, SimilarPhotos, SkEnDict, SkStemmer, assets/clip), a všetkých volajúcich mimo balíka: hľadanie (SearchActivity, SearchScreen a spol.), „Nájsť podobné fotky" v prehliadači, spracovanie knižnice (IndexingService – úlohy, poradie tváre → CLIP → OCR, denný limit 6 h, stav IndexStatus, HomeStats), Nastavenia (sťahovanie, mazanie modelov, „Vymazať cache", veľkosti), Server pre PC a webová galéria (assets/gallery.html – hľadá aj web podľa popisu?), zálohy a rodinné prepojenie (posiela sa niečo z indexu? nemalo by), ochrana súborov modelu pred čistením/Košom, diagnostika. Pre každé miesto: súbor:riadok, čo robí dnes, čo sa musí zmeniť pre model so 768 rozmermi, iným predspracovaním (celá fotka zmenšená na 224×224 bez výrezu, mean = std = 0,5), iným textom (slovenčina priamo, 64 tokenov) a inými prahmi (kosínusy 0,0–0,17 namiesto ~0,2–0,3).
2. Dnešná logika výsledkov z 0.68 (isté / „Menej isté" / „Zobraziť ďalšie", slovník 3 325 hesiel, riadok stavu v hľadaní, zhoda textu OCR/QR/mena, poradie): popíš presne, na čom stojí (prahy, slovník, šablóna vety), a čo z toho je viazané na starý model. Čo so slovníkom SkEnDict a viacjazyčným textovým modelom (ClipMlModels), keď nový model rozumie slovensky priamo?
3. Prechod: index CLIP je prestaviteľný. Navrhni 2–3 varianty, ako prejsť zo starého indexu na nový tak, aby hľadanie fungovalo aj počas prepočtu (nová databáza vedľa starej s exportovanou schémou vs. nová verzia existujúcej databázy s migráciou, ktorá index vyprázdni, vs. súbor mimo Room), kedy zmazať starý model (≈ 600 MB) a starý index, čo ak používateľ nový model nestiahne (mobilné dáta, málo miesta), čo ak sa prepočet preruší denným limitom, čo ak sa appka vráti na staršiu verziu (nedá sa – over, či to niečo znamená pre súbory). Pre každý variant zoznam dotknutých súborov a riziká. Pri každom variante over železné pravidlá (zoznam fotiek len cez spoločný filter viditeľnosti; nič trvalo na pozadí; nenahraditeľné databázy bez zmeny).
4. Čas a poradie spracovania: nový model je na fotku 3–5× pomalší (odhad 0,2–0,45 s na fotku na telefóne; 20 000 fotiek ≈ 1,2–2,7 h). Kde v IndexingService sa určuje poradie a limit, a ako zaradiť prepočet tak, aby neblokoval tváre a text a aby používateľ videl pravdivý stav („Prepočítavam knižnicu pre presnejšie hľadanie: X z N")? Novšie fotky prvé?
5. Závislosti na práve prebiehajúcej prestavbe 0.69.0 (zadania v ${SP}/zadania69/: e2a-2.md zavádza jeden spoločný dialóg spustenia spracovania „IndexStartFlow" a mení miesta, ktoré volajú sťahovanie modelu; e1a-*.md presúva hlavnú obrazovku do štyroch kariet). Ktoré súbory by sa zrazili, keby línia hľadania bežala súbežne, a čo z toho vyplýva pre poradie?
6. Testy: aké testy dnes kryjú clip/ (app/src/test/kotlin/org/fossify/gallery/clip a okolie) a aké nové bude treba (čisté funkcie: predspracovanie obrazu, úprava textu, prahy, výber modelu, prechod indexu), aby sa bez telefónu chytilo čo najviac.
Výsledok: úplná mapa dotknutých miest so súbor:riadok, varianty prechodu s odporúčaním, zoznam otázok pre vedúceho.`,
  },
]

phase('Overenie')
const reports = await parallel(TOPICS.map(t => () =>
  agent(`${COMMON}\n\n${t.prompt}`, { label: `prieskum:${t.key}`, phase: 'Overenie', schema: REPORT, model: 'claude-opus-5-5', effort: 'high' })
    .then(r => ({ key: t.key, r }))
))
const got = reports.filter(Boolean).filter(x => x.r)
log(`Prieskumy hotové: ${got.map(x => x.key).join(', ')}${got.length < TOPICS.length ? ' – CHÝBA ' + TOPICS.filter(t => !got.find(x => x.key === t.key)).map(t => t.key).join(', ') : ''}`)

const DESIGN = {
  type: 'object',
  properties: {
    design_path: { type: 'string' },
    go: { type: 'string', enum: ['áno', 'áno s podmienkou', 'nie'] },
    files: { type: 'array', items: { type: 'string' } },
    steps: { type: 'array', items: { type: 'object', properties: {
      name: { type: 'string' }, scope: { type: 'string' }, files: { type: 'string' }, tests: { type: 'string' }, risk: { type: 'string' },
    }, required: ['name', 'scope'] } },
    decisions_needed: { type: 'array', items: { type: 'object', properties: {
      question: { type: 'string' }, options: { type: 'string' }, recommendation: { type: 'string' }, who: { type: 'string' },
    }, required: ['question', 'recommendation'] } },
    phone_only: { type: 'array', items: { type: 'string' } },
    risks: { type: 'array', items: { type: 'string' } },
    summary: { type: 'string' },
  },
  required: ['design_path', 'go', 'steps', 'decisions_needed', 'summary'],
}

phase('Návrh')
const design = await agent(
  `${COMMON}\n\nSi architekt. Štyri nezávislé prieskumy (runtime, tokenizer, hosting, kod) dokončili prácu; ich správy sú v ${OUT}/<kľúč>/sprava.md – PREČÍTAJ VŠETKY CELÉ (aj prototyp tokenizéra a skript výroby modelov) a tvrdenia, na ktorých návrh stojí, si over v kóde a v súboroch. Ich štruktúrované výsledky:\n${JSON.stringify(got).slice(0, 45000)}\n\nNapíš návrh línie „H2 – presnejšie hľadanie (SigLIP 2)" do ${OUT}/navrh.md (po slovensky, vecne, pre vedúceho, ktorý z neho napíše zadania programátorom):
1. Verdikt: dá sa to spraviť bez zmeny závislostí a bez telefónu dostatočne bezpečne? (áno / áno s podmienkou / nie) – s dôkazmi z prieskumov.
2. Cieľový stav: súbory modelu (mená, veľkosti, SHA-256, odkiaľ), tokenizér (formát, kde je uložený), predspracovanie, index (formát, kde, veľkosť), prahy a radenie, texty stavu pre používateľa (po slovensky, tykanie, slovník projektu: „spracovanie knižnice", nie „indexovanie"; názov modelu používateľovi neukazuj).
3. Prechod zo starého modelu: jeden odporúčaný variant krok po kroku vrátane všetkých „čo ak" (nestiahnutý model, mobilné dáta, málo miesta, prerušenie limitom, zmazaný súbor, poškodený súbor), kedy sa maže starý model a index, čo vidí používateľ v hľadaní počas prepočtu.
4. Rozdelenie na kroky jednej línie (každý krok samostatne skompilovateľný a otestovateľný, s testami; čo najviac čistých funkcií): pre každý krok rozsah, súbory, testy, riziko. Uveď, čo NEROBIŤ (zoznam vecí mimo rozsahu).
5. Čo sa bez telefónu overiť nedá a ako to appka sama zmeria a ukáže (diagnostika, ktorú používateľ pošle), vrátane núdzového správania, keby bol model na telefóne priveľmi pomalý alebo by sa nenačítal (návrat k starému modelu? automaticky?).
6. Rozhodnutia, ktoré musí spraviť vedúci alebo používateľ (uloženie súborov!), každé s možnosťami a odporúčaním.
7. Nadväznosť na 0.69.0 (kolízie so zadaniami v ${SP}/zadania69) a odporúčané zaradenie do vydania.
Nevymýšľaj fakty, ktoré prieskumy nepriniesli – kde chýbajú, napíš to medzi rozhodnutia alebo riziká.`,
  { label: 'navrh:h2', phase: 'Návrh', schema: DESIGN, model: 'claude-opus-5-5', effort: 'high' }
)

const REVIEW = {
  type: 'object',
  properties: {
    verdict: { type: 'string', enum: ['ok', 'opraviť', 'prepracovať'] },
    findings: { type: 'array', items: { type: 'object', properties: {
      severity: { type: 'string', enum: ['P1', 'P2', 'P3'] },
      where: { type: 'string' }, problem: { type: 'string' }, evidence: { type: 'string' }, proposed_edit: { type: 'string' },
    }, required: ['severity', 'where', 'problem', 'evidence', 'proposed_edit'] } },
    checked: { type: 'string' },
    summary: { type: 'string' },
  },
  required: ['verdict', 'findings', 'summary'],
}

phase('Oponentúra')
const review = design ? await agent(
  `${COMMON}\n\nSi nezávislý oponent. Architekt napísal návrh línie „H2 – presnejšie hľadanie (SigLIP 2)": ${OUT}/navrh.md (prečítaj celý) na základe prieskumov v ${OUT}/runtime, ${OUT}/tokenizer, ${OUT}/hosting, ${OUT}/kod (prečítaj správy). Tvoja úloha je nájsť chyby návrhu skôr, než sa podľa neho napíšu zadania: (1) tvrdenia, ktoré prieskumy nepodporujú alebo ktoré odporujú kódu appky (over v /home/user/gallery – súbor:riadok); (2) cesty, ktorými by používateľ prišiel o fungujúce hľadanie (počas prepočtu, pri nestiahnutom modeli, po prerušení, pri poškodenom súbore) alebo by sa mu bez opýtania stiahlo niečo veľké cez mobilné dáta; (3) porušenie železných pravidiel (filter viditeľnosti pri každom zozname fotiek a pri výbere fotiek na prepočet, nič trvalo na pozadí, žiadna zmena nenahraditeľných databáz, žiadna nová knižnica); (4) pamäť a čas na telefóne – čo ak odhady nevyjdú, má návrh pravdivý stav a núdzovú cestu?; (5) kroky, ktoré sa nedajú samostatne skompilovať alebo otestovať, alebo testy, ktoré by prešli aj pri rozbitej funkcii; (6) chýbajúce rozhodnutia. Smieš spustiť malé overenie v Pythone (nice, 2 vlákna), nič nemeň v cudzích priečinkoch. Každý nález: miesto v návrhu, problém, dôkaz, konkrétna úprava textu návrhu. Štýl a vkus nehlás.\nŠtruktúrovaný výsledok architekta:\n${JSON.stringify(design).slice(0, 20000)}`,
  { label: 'oponent:h2', phase: 'Oponentúra', schema: REVIEW, model: 'claude-opus-5-5', effort: 'high' }
) : null

return { reports: got, design, review }
