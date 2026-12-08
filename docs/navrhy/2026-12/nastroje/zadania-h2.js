export const meta = {
  name: 'zadania-h2',
  description: 'Línia H2 (presnejšie hľadanie predmetov, SigLIP 2): zjednotený návrh po oponentúre, zlaté dáta, zadania krokov H2-1 až H2-7, dve nezávislé kontroly a dopracovanie',
  phases: [
    { title: 'Návrh v2 a zlaté dáta', detail: 'redaktor zjednotí návrh, oponentúru a rozhodnutia; druhý agent pripraví súbory a zlaté dáta' },
    { title: 'Zadania', detail: 'traja pisatelia: spoločné pravidlá a kroky H2-1 až H2-7' },
    { title: 'Kontrola', detail: 'úplnosť voči rozhodnutiam a uskutočniteľnosť voči kódu' },
    { title: 'Dopracovanie', detail: 'zapracovanie potvrdených nálezov' },
    { title: 'Kontrola dopracovania', detail: 'nezávislé overenie opráv' },
  ],
}

const SP = '<scratchpad>'
const D = SP + '/diag/siglip2'
const Z = SP + '/zadaniaH2'
const F = SP + '/h2-files'
const TREE = SP + '/wt69/rel'
const OPUS = 'claude-opus-5-5'

const COMMON = `Projekt: Android appka „Galéria+" (Kotlin, fork Fossify Gallery, repo mrlukas161/Gallery). Používateľ Lukáš má Xiaomi 15 (Snapdragon 8 Elite, Android 16). Appka sa tu nedá vyskúšať na telefóne. V appke sú nenahraditeľné dáta (people.db, faces.db, extras.db, family.db – pomenované tváre): žiadna zmena ich Room entít ani verzií.
Línia H2 nahrádza model hľadania predmetov (dnes CLIP ViT-B/32) presnejším, ktorý rozumie slovenčine (SigLIP 2 B/16, 3 súbory spolu 285 MB, sťahujú sa mimo APK). Jadro línie (kroky H2-1 až H2-7) sa robí na vetve h2-siglip2 z origin/rel-0.69 a je vypnuté jedným prepínačom v kóde, UI (H2-8) príde až po vydaní 0.69.0.
Podklady (čítaj celé, v tomto poradí platnosti – pri rozpore platí skorší):
 1. ${D}/rozhodnutia-veduceho.md – rozhodnutia vedúceho (R1–R23, prijaté nálezy oponentúry, rozdelenie na behy A a B).
 2. ${D}/oponent/sprava.md – oponentúra (N1–N15) s dôkazmi v kóde.
 3. ${D}/navrh.md – návrh línie (kap. 2 cieľový stav, 3 prechod, 4 kroky, 5 samokontrola a diagnostika, 7 súbeh s 0.69).
 4. Správy prieskumu: ${D}/runtime/sprava.md, ${D}/tokenizer/sprava.md, ${D}/kod/sprava.md, ${D}/architekt/sprava.md, ${D}/hosting/sprava.md.
Kód na čítanie (NIČ v ňom nemeň): ${TREE} = vetva rel-0.69 @ fc9e04859. Čísla riadkov v podkladoch sú zo stromu 796bd5fdc alebo fc9e04859 a nemusia sedieť: v textoch, ktoré píšeš, odkazuj na SÚBOR a MENO FUNKCIE, číslo riadku len ako pomôcku.
Súbežne bežia línie 0.69 (E2a, E1a), ktoré menia: activities/* (MainActivity, SettingsActivity, SearchScreen, MediaActivity…), adapters/DirectoryAdapter, res/layout, res/menu, existujúce strings*.xml, nové helpers/IndexStartFlow a helpers/DeletePolicy, testy v ui/ a tabuľky FunctionMap/NavigationMap. Jadro H2 sa týchto súborov NESMIE dotknúť; čo potrebuje UI, patrí do H2-8.
Pravidlá písania: po slovensky, vecne, krátke vety, žiadne vymyslené fakty. Čo si neoveril v kóde alebo meraním, označ „neoverené". Riadky najviac ~120 znakov. V /home/user/gallery ani v ${SP}/wt69/* nič nemeň, nič necommituj, nič nepushuj.`

const DOC = {
  type: 'object',
  properties: {
    files: { type: 'array', items: { type: 'string' } },
    summary: { type: 'string' },
    decisions_needed: { type: 'array', items: { type: 'string' } },
    not_verified: { type: 'array', items: { type: 'string' } },
  },
  required: ['files', 'summary'],
}
const CHECK = {
  type: 'object',
  properties: {
    verdict: { type: 'string', enum: ['ok', 'opraviť'] },
    findings: { type: 'array', items: { type: 'object', properties: {
      severity: { type: 'string', enum: ['P1', 'P2', 'P3'] },
      file: { type: 'string' }, where: { type: 'string' },
      problem: { type: 'string' }, evidence: { type: 'string' }, fix: { type: 'string' },
    }, required: ['severity', 'file', 'problem', 'fix'] } },
    summary: { type: 'string' },
  },
  required: ['verdict', 'findings', 'summary'],
}
const short = (o, n) => JSON.stringify(o || {}).slice(0, n)

phase('Návrh v2 a zlaté dáta')
const [navrh2, zlate] = await parallel([
  () => agent(`Si softvérový architekt. ${COMMON}

ÚLOHA: napíš ${Z}/navrh-v2.md – JEDEN súdržný návrh jadra línie H2 (kroky H2-1 až H2-7), v ktorom sú zapracované všetky rozhodnutia vedúceho a všetky prijaté nálezy oponentúry. Z tohto súboru budú traja pisatelia súbežne písať zadania krokov, preto musí byť presný a úplný; nesmie odkazovať „pozri oponentúru", všetko podstatné má byť v ňom.
Povinný obsah:
 A. Zmluva mien: balík, triedy, funkcie a ich podpisy naprieč krokmi (SearchModelSpec vrátane ENABLED a mien súborov na disku, Fp16, ImagePrep, SiglipTokenizer, VectorMath, SiglipEncoder, SelfCheck, LoadGuard, SearchModels, zmeny ModelDownload, SearchIndexDatabase + DAO + schéma, VectorStore, SearchTransition (stav, kritérium prepnutia, plán upratania v dvoch fázach podľa R6, návrat), SearchIndexer, nový TASK_*, FamilyInbox.CLIP2, dve id rodiny…). Pisatelia sa na ne budú odvolávať, takže každé meno len raz a jednoznačne.
 B. Tabuľka stavov (OLD, TRANSITION, NEW, NONE, príznak BROKEN) s presnými definíciami vstupov (N3: „starý index existuje" bez otvorenia Room; N4: „starý model textu je"; R6: po prepnutí ostáva 7 dní starý text + clip.db; ENABLED=false ⇒ vždy správanie 0.68, N7) a so všetkými riadkami, ktoré žiada oponentúra.
 C. Tabuľka „stav × úloha a ponuka" (N1, R19, R22, R23): TASK_CLIP, TASK_CLIP_ML, nová úloha prepočtu, položka „clip" v IndexStatus, ModelMissing/Incomplete v hľadaní, autoTasks/allTasks, obnova zo zálohy.
 D. Životný cyklus súborov a databáz: sťahovanie (Range len pre nové súbory, kontrola siete aj počas sťahovania, miesto, N5), samokontrola (syntetický obraz, 4 + 3 dopyty, 1–2 JPEG cez produkčné dekódovanie – N2a, N11, N12), LoadGuard (N6), kontrola zdravosti indexu pred prepnutím (N2b), prepnutie v jednej transakcii vrátane vyčistenia mimo povoleného rozsahu (N14), upratanie a návrat (R6, N3 poradie zastaviť → zavrieť → zmazať).
 E. Rodina (R12, N7, N8).
 F. Kroky H2-1 až H2-7 v poradí podľa N13 (stav a kritérium prepnutia už v H2-4), pri každom: rozsah, súbory (nové / menené), čo sa NESMIE dotknúť, testy (ktoré by pri rozbitej funkcii naozaj zlyhali – N9, N10), riziká, čo ostáva pre H2-8. Rozdelenie: beh A = H2-1…H2-4, beh B = H2-5…H2-7. Po KAŽDOM kroku sa strom skompiluje a pri ENABLED=false sa appka správa ako 0.68.
 G. Čo sa do repozitára smie a nesmie commitnúť (žiadne .onnx ani súbor tokenizéra; malé zlaté dáta a syntetické JPEG áno) a zoznam vecí pre H2-8 a H2-0, ktoré jadro vedome nerobí.
Každé tvrdenie o existujúcom kóde si over v ${TREE} (súbor + funkcia). Kde návrh alebo oponentúra odkazujú na niečo, čo v strome nie je alebo je inak, napíš to výslovne. Ak nájdeš rozpor medzi podkladmi, ktorý rozhodnutia vedúceho neriešia, vyber bezpečnejšiu možnosť, zapíš ju do návrhu a vráť ju v decisions_needed.
Vráť: files = [cesta k navrh-v2.md], summary, decisions_needed, not_verified.`,
    { label: 'redaktor:navrh2', phase: 'Návrh v2 a zlaté dáta', schema: DOC, model: OPUS, effort: 'high' }),
  () => agent(`Si inžinier strojového učenia so skúsenosťou s ONNX Runtime a tokenizérmi. ${COMMON}

ÚLOHA: priprav priečinok ${F} so všetkým, čo programátori jadra H2 potrebujú na testy, a zlaté dáta v2. Pracuj len v ${F} (a čítaj z ${D}); všetky výpočty cez \`nice -n 15\`, najviac 2 vlákna, naraz jeden proces (na stroji súbežne beží Gradle iných línií).
 1. ${F}/models/: tri súbory pre telefón pod konečnými menami (skopíruj, nemeň): obraz ${D}/runtime/make/out_run1/visual/model_w4.onnx, orezaný text ${D}/runtime/make/out_run1/textual/model_q8row_trim.onnx, tokenizér ${D}/architekt/out/siglip2_tok_rt.bin. Mená súborov zvoľ podľa návrhu (kap. 2.1 v ${D}/navrh.md; ak ich návrh neurčuje jednoznačne, použi visual.onnx, textual.onnx, tokenizer.sgtk) a over SHA-256 proti hodnotám v návrhu/oponentúre (043e6c6f…, ea425c49…, d04589ed…). Zapíš ${F}/SHA256SUMS.txt.
 2. Zlaté dáta v2 do ${F}/golden/ – referenčná implementácia v Pythone (prostredie ${D}/runtime/venv120 s ORT 1.20.0; skripty prieskumu v ${D}/runtime/scripts, ${D}/runtime/golden, ${D}/architekt/scripts, ${D}/tokenizer/skripty):
   a) Kanonizácia a tokenizácia textu so zmenami R11 (podčiarkovník → medzera PRED kanonizáciou) a R10(b) (pri dlhšom vstupe je na 63. mieste <eos>; presné správanie over v podkladoch tokenizer/architekt a zapíš ho jednou vetou do README). Pregeneruj id (v číslovaní ORezaného modelu) aj vektory pre 4 pôvodné dopyty samokontroly.
   b) N11: tri dopyty na ICU – „ĽADOVÝ ĎATEĽ", „pláži" v tvare NFD, „ΟΔΟΣ" – len očakávané id (bez vektora).
   c) Syntetický obraz podľa vzorca z návrhu (5.2) → zlatý vektor (accuracy_level 0).
   d) N2a: vyrob 2 malé SYNTETICKÉ obrázky JPEG (žiadne fotky z datasetov ani z internetu – licencie; napr. farebné tvary a prechody generované skriptom), každý ≤ 20 kB, jeden z nich s EXIF orientáciou 6 (otočenie). Zlatý vektor každého vyrob cestou, ktorá čo najvernejšie napodobní produkčnú cestu appky: dekódovanie → otočenie podľa EXIF → zmenšenie ako UprightDecoder.decode(…, 512) (prečítaj si ${TREE}/app/src/main/kotlin/org/fossify/gallery/…/UprightDecoder.kt a popíš, čo presne robí – inSampleSize, zmenšenie) → squash na 224 bikubicky ako PIL → normalizácia → model. Zmeraj citlivosť: o koľko sa zmení kosínus pri inom dekodéri alebo inom poradí zmenšenia (aspoň 2 varianty), aby sa dal obhájiť prah ≥ 0,99 pre telefón. Výsledok zapíš.
   e) Vektory ulož vo formáte, ktorý sa dá priložiť do appky ako malý asset (návrh: jeden JSON alebo binárny súbor do 20 kB bez JPEG) – presný formát zdokumentuj v ${F}/golden/README.md tak, aby ho Kotlin vedel prečítať bez knižnice navyše.
 3. Veľká zlatá sada tokenizéra (9 572 reťazcov + NFC z prieskumu tokenizer) v číslovaní orezaného modelu, z NEZÁVISLÉHO zdroja (HF tokenizers + mapa token_old2new.i32, nie zo súboru tokenizéra – N9b). Ulož do ${F}/golden/tokenizer_golden.* a over, že súbor ${F}/models/<tokenizér> s referenčným dekodérom dáva 0 nezhôd.
 4. Skripty, ktorými si všetko vyrobil, ulož do ${F}/tools/ (deterministické, s pevnými verziami v requirements.txt) – programátor ich commitne do repozitára pod tools/siglip2/. Do ${F}/README.md napíš: čo je čo, ktoré súbory sa smú commitnúť (zlaté dáta, JPEG, skripty) a ktoré NIE (models/*), a presné hodnoty premenných prostredia pre testy (SIGLIP2_MODEL_DIR=${F}/models, SIGLIP2_TOK_DIR=${F}/models, prípadne ďalšie).
 5. Over, že samokontrola s novými zlatými dátami prejde na JVM s triedami z AAR (postup oponenta: ${D}/oponent/java, ${D}/oponent/sprava.md kap. 4) – kosínusy vypíš.
Vráť: files (zoznam vyrobených súborov s veľkosťami), summary (čo je hotové, namerané hodnoty), decisions_needed, not_verified.`,
    { label: 'zlate:data', phase: 'Návrh v2 a zlaté dáta', schema: DOC, model: OPUS, effort: 'high' }),
])
if (!navrh2) { return { stopped: 'navrh-v2 nevznikol', zlate } }
log('Návrh v2: ' + String(navrh2.summary).slice(0, 400))
log('Zlaté dáta: ' + String(zlate && zlate.summary).slice(0, 400))

phase('Zadania')
const WRITE = `Si vedúci technický pisateľ zadaní. ${COMMON}
Záväzný je ${Z}/navrh-v2.md (zjednotený návrh po oponentúre; mená tried a funkcií ber PRESNE z jeho „zmluvy mien") a ${D}/rozhodnutia-veduceho.md. Podklady na testy pripravil kolega v ${F} (README.md, golden/README.md, tools/). Jeho výsledok: ${short(zlate, 3500)}
Vzor štýlu a úrovne podrobnosti zadania: ${SP}/zadania69/e2a-1.md a spoločné pravidlá ${SP}/zadania69/SPOLOCNE.md (prečítaj si ich).
Zadanie kroku píš pre skúseného Android/Kotlin programátora (model Opus alebo Sonnet), ktorý nepozná históriu: musí z neho a zo spoločných pravidiel vedieť všetko. Štruktúra každého zadania: Cieľ (2–3 vety) · Podklady, ktoré si má prečítať · Východiskový stav (čo už je z predchádzajúcich krokov – mená podľa zmluvy) · Body práce (číslované; pri každom súbor a funkcia, presné správanie, okrajové prípady) · Čo NEMENIŤ · Testy (konkrétne prípady; ktorý test stráži ktoré pravidlo; žiadny test, ktorý prejde aj pri rozbitej funkcii) · Overenie (príkazy cez gw.sh) · Čo vrátiť (not_verified, vety do zoznamu zmien – jadro je pre používateľa neviditeľné, takže väčšinou žiadne). Po kroku sa strom musí skompilovať a pri ENABLED=false sa appka správa ako 0.68.
Kód, na ktorý sa odvolávaš, si over v ${TREE}. Nevymýšľaj API, ktoré v strome nie je.`
const writers = await parallel([
  () => agent(`${WRITE}

ÚLOHA: napíš tri súbory.
 1. ${Z}/SPOLOCNE.md – spoločné pravidlá línie H2. Vyjdi z ${SP}/zadania69/SPOLOCNE.md (železné pravidlá, git, prostredie a overovanie, výsledok kroku prevezmi a uprav): vetva h2-siglip2, pracovná kópia ${SP}/wt69/h2 z origin/rel-0.69 (prvý krok ju vytvorí; ak existuje, použije ju); nepushovať do main, rel-0.68, rel-0.69; záväzné podklady = navrh-v2.md a rozhodnutia vedúceho; zoznam súborov, ktorých sa jadro nesmie dotknúť (línie 0.69); nové texty len do values/strings_h2.xml (jadro texty skoro nepotrebuje); app/schemas: smie pribudnúť LEN nová zložka novej databázy hľadania, existujúce zložky bez zmeny (príkazy na kontrolu); čo sa nesmie commitnúť (.onnx, tokenizér); premenné prostredia pre testy a pravidlo brány „testy tokenizéra a enkodéra: preskočené = 0" s presným príkazom, ako to z výsledkov testov overiť; nová testovacia závislosť (desktopový onnxruntime 1.20.0 len testImplementation – N10) a čo robiť, ak sa nedá; brána na konci behu (testy, detekt, lint, dymové testy -Pui v oboch režimoch ako v 0.69).
 2. ${Z}/h2-1.md – krok H2-1 (čisté jadro: špecifikácia modelu s ENABLED, fp16, príprava obrazu, tokenizér s mapou id, skalárny súčin s kontrolou rozmeru; prevzatie prototypu tokenizéra z ${SP}/wt69/h2proto – súbory app/src/main/kotlin/org/fossify/gallery/clip/SiglipTokenizer.kt a test – s úpravami R10, R11, N9, N11; skripty z ${F}/tools do tools/siglip2/).
 3. ${Z}/h2-2.md – krok H2-2 (enkodér, samokontrola vrátane JPEG cez produkčné dekódovanie, LoadGuard podľa N6, integračné testy na JVM podľa N10).
Vráť files, summary, decisions_needed, not_verified.`,
    { label: 'zadania:spolocne+h2-1+h2-2', phase: 'Zadania', schema: DOC, model: OPUS, effort: 'high' }),
  () => agent(`${WRITE}

ÚLOHA: napíš dva súbory (spoločné pravidlá línie píše kolega do ${Z}/SPOLOCNE.md – odvolávaj sa na ne, neopakuj ich).
 1. ${Z}/h2-3.md – krok H2-3 (sťahovanie: zdroje a časti so SHA-256 ako údaje v špecifikácii – adresy zatiaľ ako konštanty, ktoré sa doplnia po rozhodnutí o hostingu R1, a sťahovanie je do H2-8 nedosiahnuteľné; pokračovanie cez Range len pre nové súbory, správanie starých modelov bez zmeny – N7, R21; kontrola mobilných dát aj počas sťahovania; kontrola miesta R17; opätovné sťahovanie podľa N5; presun isMeteredNetwork do neutrálneho pomocníka bez zmeny správania).
 2. ${Z}/h2-4.md – krok H2-4 (nová databáza hľadania s exportovanou schémou, úložisko vektorov fp16, poradie a prah, denné upratanie, RecycleBinRules; a podľa N13 už tu čistá funkcia stavu prechodu a kritérium prepnutia vrátane definícií N3, N4, R6 a ENABLED – N7).
Vráť files, summary, decisions_needed, not_verified.`,
    { label: 'zadania:h2-3+h2-4', phase: 'Zadania', schema: DOC, model: OPUS, effort: 'high' }),
  () => agent(`${WRITE}

ÚLOHA: napíš tri súbory (spoločné pravidlá línie píše kolega do ${Z}/SPOLOCNE.md – odvolávaj sa na ne, neopakuj ich). Tieto kroky tvoria beh B a zasahujú do služby spracovania, preto buď pri okrajových prípadoch zvlášť presný.
 1. ${Z}/h2-5.md – krok H2-5 (úloha prepočtu: nový TASK_* a jeho zapojenie do VŠETKÝCH zoznamov a prepínačov služby – statický test úplnosti podľa N9c; pravidlá batérie a Ľahkého profilu; poradie ťažkých úloh; počítadlá; FamilyInbox.CLIP2 podľa N8; ustupovanie Serveru pre PC; nič z toho nebeží pri ENABLED=false).
 2. ${Z}/h2-6.md – krok H2-6 (smerovanie úloh a ponúk podľa stavu – tabuľka C z návrhu v2, N1; výber indexu a prahu v hľadaní a v „Nájsť podobné"; prepnutie v jednej transakcii s kontrolou zdravosti a vyčistením mimo povoleného rozsahu – N2b, N14; upratanie v dvoch fázach a návrat podľa R6; clip.db podľa N3; test konvencie, že staré sťahovanie je dosiahnuteľné len v OLD/TRANSITION; regresie z oponentúry).
 3. ${Z}/h2-7.md – krok H2-7 (rodina: dve id podľa aktívneho indexu, nový kľúč meta, dĺžka podľa id, v TRANSITION sa nové vektory neposielajú, zápis prevzatých do nového indexu; schéma family.db sa nemení; dokument špecifikácie rodiny).
Vráť files, summary, decisions_needed, not_verified.`,
    { label: 'zadania:h2-5+h2-6+h2-7', phase: 'Zadania', schema: DOC, model: OPUS, effort: 'high' }),
])
const ALL = `${Z}/SPOLOCNE.md, ${Z}/h2-1.md, ${Z}/h2-2.md, ${Z}/h2-3.md, ${Z}/h2-4.md, ${Z}/h2-5.md, ${Z}/h2-6.md, ${Z}/h2-7.md`

phase('Kontrola')
const CHK = `Si nezávislý oponent zadaní. ${COMMON}
Posudzuješ zadania jadra línie H2: ${ALL} a zjednotený návrh ${Z}/navrh-v2.md (podklady na testy: ${F}/README.md). Zadania pôjdu programátorom, ktorí ich vykonajú doslova; chyba v zadaní = chyba v appke, ktorú nikto nevyskúša na telefóne. Nič neopravuj, len nájdi problémy. Každý nález: súbor zadania, miesto, problém, dôkaz (v kóde ${TREE} alebo v podklade), návrh úpravy textu. Nehlás štýl. Verdikt „ok" len ak nemáš P1 ani P2.`
const checks = await parallel([
  () => agent(`${CHK}

TVOJ UHOL: úplnosť a súdržnosť. (1) Urob si tabuľku: každé rozhodnutie R1–R23 a každý nález N1–N15 z ${D}/rozhodnutia-veduceho.md a ${D}/oponent/sprava.md → v ktorom zadaní a bode je pokrytý. Čo chýba, je nález. (2) Súlad mien medzi krokmi a so „zmluvou mien" v návrhu v2 (trieda alebo funkcia použitá v neskoršom kroku, ktorú skorší krok nevytvára; rozdielny podpis). (3) Rozpory medzi zadaniami navzájom a so SPOLOCNE.md. (4) Testy: nájdi tie, ktoré by prešli aj pri rozbitej funkcii, a pravidlá bez testu. (5) Tvrdenie „pri ENABLED=false sa appka správa ako 0.68" – prejdi každý krok a nájdi zmenu, ktorú prepínač nevypína. (6) Čo jadro vedome necháva na H2-8 a H2-0: je to niekde zapísané, aby sa to nestratilo?`,
    { label: 'kontrola:uplnost', phase: 'Kontrola', schema: CHECK, model: OPUS, effort: 'high' }),
  () => agent(`${CHK}

TVOJ UHOL: uskutočniteľnosť voči kódu. (1) Každý súbor, trieda a funkcia, na ktorú sa zadania odvolávajú ako na existujúcu, naozaj v ${TREE} existuje a robí to, čo zadanie tvrdí (IndexingService – všetky zoznamy úloh, dispatch, taskName; ProcessingPolicy; IndexOrder; PendingCounter; IndexStatus; ClipModels, ClipMlModels, ClipModelPolicy, ModelDownload; ClipSearch, DescriptionSearch, DescribedPlan, SimilarPhotos, SmartSearch; ClipDatabase; family/*; RecycleBinRules; UprightDecoder; OrtOptions; safety/DbFiles). (2) Poradie krokov: dá sa každý krok skompilovať a otestovať len s tým, čo vytvorili predchádzajúce? (3) Železné pravidlá: schémy people/faces/extras/family bez zmeny, nová schéma len pre novú databázu; nič trvalo na pozadí; žiadna nová knižnica v appke (testovacia závislosť podľa N10 je povolená); zamknuté a vylúčené priečinky (IndexScope) v každej novej ceste. (4) Zrážky s líniami 0.69: zoznam súborov, ktoré zadania menia, porovnaj so zoznamom zakázaných (activities/*, DirectoryAdapter, layouty, existujúce strings, IndexStartFlow, DeletePolicy, ui testy, FunctionMap/NavigationMap) – pozri si aj, čo E2a naozaj mení: \`git -C ${SP}/wt69/e2a diff --stat fc9e04859\` a \`git -C ${SP}/wt69/e2a status --short\`, podobne ${SP}/wt69/e1a (len čítaj). (5) Príkazy overovania: existujú úlohy Gradle a cesty, ktoré zadania uvádzajú? Sú premenné prostredia a súbory v ${F} také, ako zadania tvrdia? (6) Vlákna a životný cyklus: sťahovanie, prepočet, prepnutie a upratanie – kto ich volá, na akom vlákne, čo pri zabití procesu uprostred (každá operácia musí byť idempotentná).`,
    { label: 'kontrola:kod', phase: 'Kontrola', schema: CHECK, model: OPUS, effort: 'high' }),
])
const findings = checks.filter(Boolean).flatMap(c => (c.findings || []))
log(`Kontrola zadaní: ${checks.filter(Boolean).map(c => c.verdict).join(' / ')}, nálezov ${findings.length}`)

phase('Dopracovanie')
let fix = null, recheck = null
if (findings.length > 0) {
  fix = await agent(`Si vedúci technický pisateľ zadaní. ${COMMON}
Zadania jadra línie H2 (${ALL}) a návrh ${Z}/navrh-v2.md prešli dvoma nezávislými kontrolami. Zapracuj nálezy.
 1. Každý nález si najprv OVER (v kóde ${TREE} alebo v podkladoch). Platné P1 a P2 zapracuj všetky, P3 ak je úprava malá. Neplatný nález nezapracuj a napíš dôvod.
 2. Upravuj priamo súbory v ${Z} (zadania aj navrh-v2.md, aby ostali v súlade; mená podľa zmluvy mien drž jednotné vo všetkých súboroch). Nemeň nič mimo ${Z}.
 3. Na koniec ${Z}/navrh-v2.md pridaj oddiel „Zmeny po kontrole zadaní" (nález → čo sa zmenilo, alebo prečo neplatí).
Vráť files (zmenené súbory), summary (počty: zapracované / neplatné s dôvodom), decisions_needed (čo musí rozhodnúť vedúci), not_verified.
Nálezy:
${short(checks, 30000)}`,
    { label: 'dopracovanie:zadania', phase: 'Dopracovanie', schema: DOC, model: OPUS, effort: 'high' })
  phase('Kontrola dopracovania')
  recheck = await agent(`${CHK}

TVOJ UHOL: kontrola dopracovania. Dve predchádzajúce kontroly našli nálezy (JSON nižšie) a pisateľ ich zapracoval (jeho správa nižšie; oddiel „Zmeny po kontrole zadaní" na konci ${Z}/navrh-v2.md). Over: (a) každý platný P1 a P2 je v textoch naozaj opravený, nie len spomenutý; (b) nálezy odmietnuté ako neplatné sú odmietnuté právom; (c) úpravy nevytvorili nový rozpor medzi zadaniami, so zmluvou mien alebo so SPOLOCNE.md; (d) riadky dlhšie ako 125 znakov a zabudnuté značky typu TODO. Hlás len to, čo ešte treba upraviť.
Nálezy kontrol:
${short(checks, 16000)}
Správa pisateľa:
${short(fix, 6000)}`,
    { label: 'kontrola:dopracovanie', phase: 'Kontrola dopracovania', schema: CHECK, model: OPUS, effort: 'high' })
}
return { navrh2, zlate, writers, checks, fix, recheck }
