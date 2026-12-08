export const meta = {
  name: 'zamok-podpriecinky',
  description: 'Prieskum len na čítanie: kde všade Galéria+ rozhoduje o zamknutom priečinku (presná zhoda vs. predok), návrh jedného pravidla a dve nezávislé oponentúry',
  phases: [
    { title: 'Prieskum', detail: 'dvaja čitatelia: podľa kódu a podľa obrazoviek' },
    { title: 'Návrh', detail: 'jedno pravidlo, zoznam zmien, otázky pre vedúceho' },
    { title: 'Oponentúra', detail: 'dve nezávislé oponentúry návrhu' },
  ],
}

const SP = '<scratchpad>'
const WT = SP + '/wt69/rel'
const OUT = SP + '/diag/zamok-podpriecinky'
const K = WT + '/app/src/main/kotlin/org/fossify/gallery'

const COMMON = `Pracuješ pre vedúceho vývoja Android appky „Galéria+" (Kotlin, fork Fossify Gallery; zdrojáky ${K}, testy ${WT}/app/src/test/kotlin/org/fossify/gallery). Strom na čítanie: ${WT} (vetva rel-0.69, commit fc9e04859).
PRAVIDLÁ PRÁCE: v strome ${WT} NIČ nemeň, nič necommituj a NESPÚŠŤAJ Gradle ani testy (na stroji bežia iné línie). Výstupné súbory píš LEN do ${OUT} (priečinok si vytvor). Píš po slovensky, vecne, s odkazmi súbor:riadok overenými v kóde. Čo si neoveril čítaním kódu, označ „neoverené". Tvoj záverečný výstup je štruktúrovaný výsledok – nekonči správou bez neho.

SÚVISLOSTI: Používateľ môže priečinok zamknúť (PIN, heslo alebo odtlačok; knižnica commons ukladá nastavenie pod kľúčom protected_folder_type_<cesta> a protected_folder_hash_<cesta>). Železné pravidlo projektu: zamknuté a vylúčené priečinky sa nikdy nespracúvajú, neukazujú a neposielajú, kým ich používateľ neodomkne tam, kde to appka ponúka. Pri oponentúre verzie 0.69 sa zistilo: kód zdedený z Fossify berie zámok PRESNOU zhodou cesty (Config.isFolderProtected(path) – napr. asynctasks/GetMediaAsynctask.kt:41, adapters/DirectoryAdapter.kt:184-809, extensions/Context.kt:963), kým novšia vrstva helpers/Visibility.kt + helpers/VisibilityRules.kt (isLocked, lockedFolderOf, lockedFolder – hľadá zamknutého predka) chráni aj PODPRIEČINKY zamknutého priečinka. Dôsledok: podpriečinok A/B zamknutého priečinka A sa v mriežke Priečinkov a v režime „Zobraziť obsah všetkých priečinkov" pravdepodobne ukazuje a otvára bez PIN-u, ale na karte Fotky, v hľadaní a pri spracovaní je skrytý. Je to nejednotné a je to medzera v súkromí. CIEĽ: jedno pravidlo v celej appke – „zamknutý priečinok chráni aj svoje podpriečinky" – ako samostatná línia po verzii 0.69.0. Appka sa nedá vyskúšať na telefóne; všetko sa zisťuje čítaním kódu.
ĎALŠIE ŽELEZNÉ PRAVIDLÁ, ktoré návrh nesmie porušiť: databázy people.db, faces.db, extras.db a family.db sú nenahraditeľné (žiadna zmena Room entít ani verzií); nič nesmie bežať trvalo na pozadí; žiadna nová knižnica; texty po slovensky s tykaním (slovník: Kôš, Ľudia, Miesta, Dokumenty, Spomienky, Server pre PC, Prepojený telefón, spracovanie knižnice).`

const MAPA = {
  type: 'object',
  properties: {
    report_path: { type: 'string' },
    places: { type: 'array', items: { type: 'object', properties: {
      file: { type: 'string' }, line: { type: 'integer' }, function: { type: 'string' },
      match: { type: 'string', enum: ['presná zhoda', 'predok', 'bez kontroly', 'iné'] },
      controls: { type: 'string' }, subfolder_effect: { type: 'string' },
    }, required: ['file', 'function', 'match', 'controls', 'subfolder_effect'] } },
    surfaces: { type: 'array', items: { type: 'object', properties: {
      surface: { type: 'string' },
      folder_visible: { type: 'string', enum: ['áno', 'nie', 'po PIN', 'netýka sa', 'neoverené'] },
      opens_without_pin: { type: 'string', enum: ['áno', 'nie', 'netýka sa', 'neoverené'] },
      photos_in_mixed_lists: { type: 'string', enum: ['áno', 'nie', 'netýka sa', 'neoverené'] },
      evidence: { type: 'string' },
    }, required: ['surface', 'folder_visible', 'opens_without_pin', 'photos_in_mixed_lists', 'evidence'] } },
    leaks: { type: 'array', items: { type: 'string' } },
    not_verified: { type: 'array', items: { type: 'string' } },
    summary: { type: 'string' },
  },
  required: ['report_path', 'places', 'surfaces', 'leaks', 'summary'],
}

const NAVRH = {
  type: 'object',
  properties: {
    report_path: { type: 'string' },
    rule: { type: 'string' },
    changes: { type: 'array', items: { type: 'object', properties: {
      file: { type: 'string' }, what: { type: 'string' }, risk: { type: 'string' },
    }, required: ['file', 'what'] } },
    keep_exact: { type: 'array', items: { type: 'string' } },
    decisions: { type: 'array', items: { type: 'object', properties: {
      question: { type: 'string' }, options: { type: 'array', items: { type: 'string' } }, recommend: { type: 'string' }, why: { type: 'string' },
    }, required: ['question', 'options', 'recommend', 'why'] } },
    tests: { type: 'array', items: { type: 'string' } },
    risks: { type: 'array', items: { type: 'string' } },
    steps: { type: 'array', items: { type: 'string' } },
    summary: { type: 'string' },
  },
  required: ['report_path', 'rule', 'changes', 'decisions', 'tests', 'risks', 'steps', 'summary'],
}

const KRITIKA = {
  type: 'object',
  properties: {
    report_path: { type: 'string' },
    verdict: { type: 'string', enum: ['dá sa zadať', 'zadať po úpravách', 'prepracovať'] },
    findings: { type: 'array', items: { type: 'object', properties: {
      severity: { type: 'string', enum: ['P1', 'P2', 'P3'] },
      title: { type: 'string' }, where: { type: 'string' }, scenario: { type: 'string' }, fix: { type: 'string' },
      verified_in_code: { type: 'boolean' },
    }, required: ['severity', 'title', 'where', 'scenario', 'fix', 'verified_in_code'] } },
    missing_surfaces: { type: 'array', items: { type: 'string' } },
    summary: { type: 'string' },
  },
  required: ['report_path', 'verdict', 'findings', 'summary'],
}

const short = (o, n) => JSON.stringify(o || {}).slice(0, n)

phase('Prieskum')
const [kod, povrchy] = await parallel([
  () => agent(`${COMMON}

TVOJA ÚLOHA – mapa PODĽA KÓDU. Nájdi VŠETKY miesta v ${K} (a v ${WT}/app/src/main/res, kde je to podstatné), kde sa rozhoduje o zamknutom priečinku alebo kde by sa o ňom rozhodovať MALO a nerozhoduje sa. Hľadaj grepom aj čítaním volajúcich:
- priame: isFolderProtected, getFolderProtectionType, getFolderProtectionHash, addFolderProtection, removeFolderProtection, handleLockedFolderOpening, wasProtectionHandled, tempFolderPath a podobné stavy „odomknuté na teraz", FolderLockingNoticeDialog, SecurityDialog, PROTECTED_FOLDER, protected_folder_;
- nová vrstva: Visibility, VisibilityRules (isLocked, lockedFolderOf, lockedFolder, allows, isVisible), FaceVisibility, IndexScope a všetci ich volajúci;
- nepriame cesty, ktorými sa priečinky a fotky dostanú na obrazovku alebo von: MediaFetcher.getFoldersToScan, getCachedDirectories, getCachedMedia, GetMediaAsynctask, getDirsToShow, updateSubfolderCounts, directoryDB a mediaDB (aj Kôš a obľúbené), MediaStore dopyty, cesty z intentov (VIEW, PICK, GET_CONTENT, SEND, tapeta), widget, skratky na plochu, PickDirectoryDialog, kopírovanie/presun/premenovanie do a zo zamknutého priečinka, export/import nastavení (prenášajú sa zámky?), balík sync/ (Server pre PC), prepojený telefón (rodina), IndexingService a všetky indexy (clip, ocr, geo, phash, qr, tváre), Spomienky, Podobné a duplikáty, notifikácie s náhľadom.
Ku každému miestu: súbor:riadok, funkcia, druh zhody (presná zhoda / predok / bez kontroly / iné), čo riadi (zobrazenie priečinka, otvorenie, hromadnú akciu, zoznam fotiek, spracovanie, odoslanie) a čo sa stane so súborom A/B/x.jpg, keď je zamknutý LEN priečinok A. Zvlášť vypíš „úniky": miesta, kde sa obsah podpriečinka zamknutého priečinka ukáže, otvorí alebo odošle bez PIN-u. Zisti aj, ako commons robí handleLockedFolderOpening (zdroják knižnice nájdeš v Gradle cache: find ~/.gradle -name "commons*sources*" alebo rozbaľ AAR/JAR triedy a prečítaj signatúry; ak sa nedá, napíš „neoverené") – najmä či sa pýta podľa presnej cesty a ktorý hash použije.
Správu napíš do ${OUT}/mapa-kod.md (úplná tabuľka + úniky + čo si neoveril) a vráť štruktúrovaný výsledok (v places všetky miesta; surfaces vyplň len tým, čo si pri čítaní spoľahlivo zistil).`,
    { label: 'mapa:kod', phase: 'Prieskum', schema: MAPA, model: 'claude-opus-5-5', effort: 'high' }),
  () => agent(`${COMMON}

TVOJA ÚLOHA – mapa PODĽA OBRAZOVIEK A VSTUPOV. Zober zoznam všetkých povrchov appky: manifest ${WT}/app/src/main/AndroidManifest.xml (aktivity, služby, providery, receivery, widget), mapy vstupov v ${WT}/app/src/test/kotlin/org/fossify/gallery/ui/NavigationMap.kt a FunctionMap.kt a helpers/Destinations.kt. Pre KAŽDÝ povrch, ktorý ukazuje, otvára, spracúva alebo posiela fotky či priečinky, zisti čítaním kódu, čo sa stane s podpriečinkom A/B zamknutého priečinka A (zamknutý je LEN A) a odpovedz na tri otázky: (1) vidno priečinok B – názov, náhľad, počet? (2) dá sa otvoriť bez PIN-u? (3) objavia sa jeho fotky v zmiešaných zoznamoch?
Povrchy, ktoré nesmieš vynechať: mriežka Priečinkov (aj so zoskupením priamych podpriečinkov a bez neho), režim „Zobraziť obsah všetkých priečinkov", album (MediaActivity) otvorený priamo aj z iného miesta, prehliadač (ViewPagerActivity) otvorený z appky aj z inej appky cez VIEW, karta Fotky/Posledné, Hľadanie (SearchActivity – všetky druhy výsledkov), Ľudia a osoba, Miesta a mapa, Dokumenty, Špeciálne fotky, Pohyblivé fotky, QR, Spomienky, Podobné a duplikáty, Obľúbené, Kôš, výber pre inú appku (PICK, GET_CONTENT, viacnásobný výber, tapeta), widget a jeho nastavenie, výber priečinka pri kopírovaní/presune, Server pre PC (zoznamy, náhľady, sťahovanie, mazanie z PC), Fotoaparát pre PC, Prepojený telefón (čo sa posiela druhému telefónu), spracovanie knižnice (čo sa indexuje), zálohy osôb, notifikácie s náhľadom, Sféra (priečinok Pictures/Sfera).
Pri každom uveď dôkaz súbor:riadok (funkcia, ktorá rozhoduje) a či rozhoduje presná zhoda (Config.isFolderProtected) alebo predok (Visibility). Zvlášť vypíš „úniky" (obsah A/B dostupný bez PIN-u) a naopak miesta, kde je dnes A/B skryté úplne a používateľ sa k nemu nedostane ani po odomknutí A (ak také sú). Opíš aj, čo dnes uvidí používateľ, ktorý zamkne priečinok, ktorý MÁ podpriečinky (upozorní ho appka na niečo? text dialógu zamknutia – nájdi v res/values-sk a v commons).
Správu napíš do ${OUT}/mapa-povrchy.md (tabuľka povrch × tri otázky × dôkaz, úniky, neoverené) a vráť štruktúrovaný výsledok (surfaces = všetky povrchy; places len to podstatné).`,
    { label: 'mapa:povrchy', phase: 'Prieskum', schema: MAPA, model: 'claude-opus-5-5', effort: 'high' }),
])
log(`Prieskum: podľa kódu ${kod ? (kod.places || []).length + ' miest, únikov ' + (kod.leaks || []).length : 'BEZ VÝSLEDKU'}; podľa obrazoviek ${povrchy ? (povrchy.surfaces || []).length + ' povrchov, únikov ' + (povrchy.leaks || []).length : 'BEZ VÝSLEDKU'}.`)
if (!kod && !povrchy) return { kod, povrchy, navrh: null, oponentury: [] }

phase('Návrh')
const navrh = await agent(`${COMMON}

TVOJA ÚLOHA – NÁVRH jedného pravidla. Dvaja čitatelia zmapovali dnešný stav: ${OUT}/mapa-kod.md a ${OUT}/mapa-povrchy.md – prečítaj OBE správy celé a každé tvrdenie, na ktorom staviaš, si over v kóde (správy môžu obsahovať chyby; kde si protirečia, rozhodni čítaním kódu a napíš, kto mal pravdu).
Napíš návrh do ${OUT}/navrh.md:
1. PRAVIDLO presne: čo znamená „zamknutý" (priečinok sám alebo jeho najbližší zamknutý predok), ktorý PIN/heslo platí pre podpriečinok, čo ak má podpriečinok VLASTNÝ zámok (iný typ alebo iný PIN), čo znamená „odomknuté" (na ako dlho a pre čo – drž sa toho, čo appka robí dnes, nič nové nevymýšľaj, ak to netreba).
2. Tabuľka „povrch: dnes → po zmene" pre všetky povrchy z mapy (aj tie, kde sa nič nemení – nech je vidno úplnosť).
3. ZOZNAM ZMIEN po súboroch a funkciách, čo najmenší: ideálne jedna spoločná funkcia (pri Visibility/VisibilityRules), ktorú zdedený kód zavolá tam, kde ide o OCHRANU obsahu; a zoznam miest, kde presná zhoda MUSÍ ostať (napr. položky Zamknúť/Odomknúť vo výbere, zápis a zmazanie zámku). Ku každej zmene riziko.
4. OTVORENÉ ROZHODNUTIA pre vedúceho, každé s možnosťami, odporúčaním a dôvodom – najmä: ukázať podpriečinok zamknutého priečinka v mriežke so značkou zámku a pýtať PIN rodiča pri otvorení, alebo ho úplne skryť, kým rodič nie je odomknutý; čo s už uloženými riadkami v databáze priečinkov a médií (zmiznú samy pri najbližšom načítaní?); čo s fotkami zamknutého priečinka v Koši a v Obľúbených; či pri zamykaní priečinka s podpriečinkami povedať používateľovi, že zámok platí aj pre ne; čo so vstupmi z iných appiek (VIEW na súbor v zamknutom podpriečinku); čo má vidieť Server pre PC a Prepojený telefón.
5. ČO SA NESMIE POKAZIŤ: železné pravidlá, výkon (mriežka má stovky priečinkov a tisíce fotiek – kontrola predkov musí byť lacná a nesmie čítať nastavenia v slučke; pozri, ako to rieši VisibilityRules pamäťou), vlákna (Visibility číta nastavenia – kde sa smie volať), používateľ, ktorý má dnes zamknutý nadradený priečinok (napr. DCIM alebo Pictures) a po aktualizácii by zrazu mal „zamknuté všetko" – ako mu to appka povie raz a zrozumiteľne.
6. TESTY: čisté funkcie (tabuľka prípadov vrátane vnorených zámkov, koreňa úložiska, SD karty, veľkých/malých písmen a lomky na konci), dymové testy (Robolectric, vzor v ${WT}/app/src/test/kotlin/org/fossify/gallery/ui/) a statický test, ktorý zakáže NOVÉ priame volania isFolderProtected mimo vymenovaných miest (vzor v ${WT}/app/src/test/kotlin/org/fossify/gallery/conventions/).
7. KROKY línie (1–3 kroky, čo v ktorom) a čo do tejto línie NEPATRÍ.
Buď konkrétny: mená funkcií, súbor:riadok, presné znenie textov, ktoré by používateľ videl (slovensky, tykanie). Vráť štruktúrovaný výsledok.

Výťah z mapy podľa kódu: ${short(kod && { leaks: kod.leaks, summary: kod.summary, not_verified: kod.not_verified }, 6000)}
Výťah z mapy podľa obrazoviek: ${short(povrchy && { leaks: povrchy.leaks, summary: povrchy.summary, not_verified: povrchy.not_verified }, 6000)}`,
  { label: 'navrh:zamok', phase: 'Návrh', schema: NAVRH, model: 'claude-opus-5-5', effort: 'high' })
if (!navrh) return { kod, povrchy, navrh: null, oponentury: [] }

phase('Oponentúra')
const LENSES = [
  { key: 'regresie', text: `POHĽAD „regresie a železné pravidlá". Skús návrh VYVRÁTIŤ: nájdi, kde by zmena rozbila dnešné správanie alebo pravidlá. Over v kóde každé miesto zo zoznamu zmien (existuje? robí to, čo návrh tvrdí? kto ho volá a z akého vlákna?). Hľadaj najmä: (a) cesty, kde by sa po zmene pýtal PIN v slučke, dvakrát, alebo vôbec (používateľ sa k vlastným fotkám nedostane); (b) životný cyklus a vlákna – čítanie nastavení na hlavnom vlákne v slučke, zastarané pamäte po zamknutí/odomknutí, otočenie obrazovky; (c) výkon v mriežke a v načítaní médií; (d) vstupy z iných appiek, widget, výber pre inú appku; (e) hromadné akcie (mazanie, presun, skrytie, vylúčenie) nad výberom, v ktorom je podpriečinok zamknutého priečinka; (f) Kôš, Obľúbené, kopírovanie do zamknutého; (g) spracovanie knižnice a indexy – nesmie sa nič zmazať z indexov ani z people.db/faces.db len preto, že sa priečinok stal „zamknutým cez predka"; (h) statický test a zoznam výnimiek – dá sa obísť?` },
  { key: 'uplnost', text: `POHĽAD „úplnosť a používateľ". Skontroluj, či návrh pokrýva VŠETKY povrchy – porovnaj jeho tabuľku s manifestom a s mapami vstupov (NavigationMap.kt, FunctionMap.kt, Destinations.kt) a sám prejdi aspoň päť povrchov, ktoré mapy nespomínajú alebo označili „neoverené". Hľadaj: (a) úniky, ktoré po zmene OSTANÚ (obsah podpriečinka zamknutého priečinka dostupný bez PIN-u – aj náhľad, názov, počet, výsledok hľadania, položka na PC, položka u prepojeného telefónu); (b) miesta, kde by bol obsah po zmene skrytý, ale používateľ nemá ako ho odomknúť; (c) nejednotnosť – tá istá vec sa na dvoch miestach správa inak; (d) čo uvidí Lukáš po aktualizácii, ak má zamknutý nadradený priečinok: je oznámenie pravdivé, krátke a príde raz? (e) texty: slovenčina, tykanie, slovník projektu; (f) sú otvorené rozhodnutia pre vedúceho položené tak, aby sa dali rozhodnúť, a nechýba medzi nimi niečo podstatné?` },
]
const oponentury = (await parallel(LENSES.map(l => () => agent(`${COMMON}

TVOJA ÚLOHA – nezávislá OPONENTÚRA návrhu ${OUT}/navrh.md (prečítaj ho celý; podklady: ${OUT}/mapa-kod.md a ${OUT}/mapa-povrchy.md). ${l.text}
Každý nález: závažnosť (P1 = únik súkromia, strata prístupu k fotkám alebo porušenie železného pravidla; P2 = chyba alebo podstatná medzera; P3 = drobnosť), kde (súbor:riadok alebo bod návrhu), konkrétny scenár a návrh opravy; verified_in_code = true len ak si to overil čítaním kódu. Nehlás štýl ani vkus. Správu napíš do ${OUT}/oponentura-${l.key}.md a vráť štruktúrovaný výsledok.
Výťah z návrhu: ${short({ rule: navrh.rule, changes: navrh.changes, decisions: navrh.decisions, steps: navrh.steps }, 9000)}`,
  { label: `oponentura:${l.key}`, phase: 'Oponentúra', schema: KRITIKA, model: 'claude-opus-5-5', effort: 'high' })))).map((r, i) => ({ key: LENSES[i].key, ...(r || { no_result: true }) }))

return { kod, povrchy, navrh, oponentury }
