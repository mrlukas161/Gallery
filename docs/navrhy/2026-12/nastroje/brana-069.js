export const meta = {
  name: 'brana-069',
  description: 'Záverečná kontrola 0.69.0 naprieč líniami: každý pohľad hľadá chyby v zlúčenej vetve, každý nález sa nezávisle overí',
  phases: [
    { title: 'Hľadanie', detail: 'jeden recenzent na pohľad, číta zlúčený kód', model: 'claude-opus-5-5' },
    { title: 'Overenie', detail: 'nezávislé vyvrátenie alebo potvrdenie každého nálezu', model: 'claude-opus-5-5' },
  ],
}

// args: { wt, base, head, keys: [..], extra?: [{key,title,prompt}], note?, overview?, shots? }
const SP = '<scratchpad>'
const A = args
const WT = A.wt
const BASE = A.base
const HEAD = A.head
const Z = SP + '/zadania69'
const OVERVIEW = A.overview || (SP + '/merge/prehlad-linii-069.md')
const SHOTS = A.shots ? `\nSnímky štyroch kariet a ďalších obrazoviek z dymových testov (PNG, 1200×2670): ${A.shots} – pozri si ich nástrojom na čítanie obrázkov, keď sa tvoj pohľad týka toho, čo je vidno.` : ''

const FINDINGS = {
  type: 'object',
  properties: {
    findings: { type: 'array', items: { type: 'object', properties: {
      severity: { type: 'string', enum: ['P1', 'P2', 'P3'] },
      title: { type: 'string' },
      file: { type: 'string' },
      line: { type: 'integer' },
      scenario: { type: 'string' },
      evidence: { type: 'string' },
      fix: { type: 'string' },
    }, required: ['severity', 'title', 'file', 'scenario', 'evidence', 'fix'] } },
    checked: { type: 'string' },
    not_checked: { type: 'string' },
  },
  required: ['findings', 'checked'],
}

const VERDICT = {
  type: 'object',
  properties: {
    real: { type: 'boolean' },
    severity: { type: 'string', enum: ['P1', 'P2', 'P3', 'žiadna'] },
    evidence: { type: 'string' },
    fix: { type: 'string' },
    fix_size: { type: 'string', enum: ['malá', 'stredná', 'veľká'] },
  },
  required: ['real', 'severity', 'evidence'],
}

const COMMON = `Appka „Galéria+" (Android, Kotlin, fork Fossify Gallery). Používateľ Lukáš: Xiaomi 15 (Android 16, HyperOS 3), manželka POCO F8, ktorá môže ostať dlhšie na 0.67.x. V appke sú NENAHRADITEĽNÉ dáta (pomenované tváre: people.db, faces.db, extras.db, family.db). Appku nevieme vyskúšať na telefóne ani v emulátore – čítanie kódu je posledná poistka pred vydaním. Downgrade bez odinštalovania nejde a odinštalovanie by dáta zmazalo, takže pád pri štarte, strata fotiek alebo poškodenie dát je najhorší možný výsledok.
Verzia 0.69.0 prestavala hlavnú obrazovku zo stránok Domov · Priečinky · Posledné · Preskúmať na štyri karty dole Fotky · Priečinky · Hľadať · Viac a zjednotila ovládanie (mazanie cez Kôš a potvrdenie, potvrdenie pred ručným spracovaním knižnice, slová a dialógy). Robili ju tri línie: E0′ (príprava: MainTab, Destinations, mapy vstupov), E2a (mazanie, potvrdenie spracovania, texty) a E1a (štyri karty, Zbierky, Viac).
Pracovná kópia so zlúčenou verziou 0.69.0: ${WT} (len na čítanie – NIČ nemeň, necommituj, nespúšťaj Gradle). Posledná overená verzia 0.68.0 = commit ${BASE}; kontrolovaný stav = ${HEAD}. Lukáš má v telefóne 0.67.4 alebo 0.68.0 – aktualizácia ide z jednej z nich.
Užitočné: \`git -C ${WT} diff ${BASE}..${HEAD} --stat\`, \`git -C ${WT} diff ${BASE}..${HEAD} -- <súbor>\`, \`git -C ${WT} log --oneline --merges ${BASE}..${HEAD}\`.
Pravidlá projektu: ${Z}/SPOLOCNE.md (prečítaj celé). Zadania línií: ${Z}/e2a-1.md, e2a-2.md, e2a-3.md, e1a-1.md (na konci dodatok „kam ide každý vstup"), e1a-2.md, e1a-3.md. Rozhodnutia vedúceho: ${SP}/plan-wt/docs/navrhy/2026-12/ux/rozhodnutia-ui.md. Audit starej hlavnej obrazovky (62 vstupov a externé vstupy): ${SP}/diag/ui-069/audit-1-mapa.md. Prehľad, čo ktorá línia zmenila, čo už našli a opravili jej recenzenti a čo ostalo neoverené: ${OVERVIEW} (prečítaj celé; to, čo je tam uvedené ako opravené, znova nehlás, pokiaľ oprava nie je chybná).${SHOTS}`

const ALL = [
  {
    key: 'nic-sa-nestratilo',
    title: 'Nič sa nestratilo: každý vstup starej hlavnej obrazovky má miesto',
    prompt: `Vezmi tabuľku 62 vstupov starej hlavnej obrazovky a externé vstupy X1–X23 z auditu a dodatok na konci e1a-1.md. Pre KAŽDÝ riadok over V KÓDE (nie v testoch ani v mapách), že sa k funkcii používateľ po prestavbe naozaj dostane a že robí to isté: nájdi view alebo položku menu, jej poslucháča a cieľ. Prejdi to pre bežný režim, pre výber pre inú appku (PICK, GET_CONTENT, nastavenie tapety – \`mIsThirdPartyIntent\` a príbuzné príznaky), pre núdzový režim (zlyhanie \`bind()\` kariet) a pre skúšobnú kópiu. Hľadaj: vstup, ktorý zmizol alebo je len na karte, kde ho nikto nehľadá; položku ⋮, ktorá je na karte viditeľná, ale nič nerobí (alebo robí vec inej karty); vstup dvakrát; odkaz z Viac do Nastavení na riadok, ktorý neexistuje, je skrytý alebo v zbalenej časti; widgety, skratky a deep linky, ktoré mieria na starú stránku. Porovnaj NavigationMap a FunctionMap so skutočnosťou – riadok mapy, ktorý tvrdí niečo iné než kód, je nález.`,
  },
  {
    key: 'mazanie',
    title: 'Mazanie: Kôš, potvrdenie, priečinky',
    prompt: `Prejdi KAŽDÚ cestu, ktorou appka maže alebo presúva do Koša: MediaAdapter, ViewPagerActivity, PhotoPathsAdapter (Fotky, Podobné a duplikáty, výsledky hľadania), DirectoryAdapter a MainActivity.deleteFolders, SearchActivity, vyprázdnenie Koša, obnovenie z Koša, mazanie z Dokumentov, Špeciálnych fotiek, Osôb a zo Servera pre PC. Pre každú: (a) rozhoduje o „Kôš / natrvalo" jedna spoločná funkcia (DeletePolicy) a text potvrdenia hovorí presne to, čo sa stane (počty, „pôjdu do Koša" vs „natrvalo"); (b) potvrdenie sa ukáže VŽDY, aj keď mal používateľ z 0.67/0.68 uložené „nepýtať sa" (\`skipDeleteConfirmation\`, \`tempSkipDeleteConfirmation\`, \`tempSkipRecycleBin\`) – nájdi cestu, ktorá zmaže bez opýtania; (c) pri vypnutom Koši, pri súboroch na SD karte, v zamknutom priečinku a na Androide 11+ (systémové potvrdenie MediaStore) sa nestane nič iné, než text sľúbil; (d) mazanie priečinka zmaže len to, čo text hovorí (len fotky a videá priamo v priečinku? podpriečinky? súbory skryté filtrom médií?), a „Obľúbené", „Kôš" a zamknuté priečinky sa nedajú zmazať omylom; (e) zrušenie dialógu, otočenie počas neho a dvojité ťuknutie nezmažú nič navyše; (f) po mazaní sa zoznamy a počty obnovia (Fotky, čipy Zbierok, Kôš). Porovnaj s 0.68.0: cesta, ktorá predtým išla do Koša a teraz maže natrvalo (alebo naopak), je P1.`,
  },
  {
    key: 'viditelnost',
    title: 'Viditeľnosť: zamknuté, vylúčené a skryté priečinky v nových zoznamoch',
    prompt: `Zamknuté a vylúčené priečinky sa NIKDY nezobrazujú, nespracúvajú ani neposielajú; skryté len keď to používateľ zapne. Prejdi každý zoznam, počet a náhľad, ktorý 0.69.0 pridala alebo presunula: mriežka Fotky (RecentPaths a jej cache), pás nad ňou (Spomienka – názov, náhľad, počet), riadok Zbierky na Priečinkoch (čipy Dokumenty, Špeciálne fotky, Obľúbené, Kôš, Sféry – kedy sa ukážu a čo po ťuknutí otvoria), karta Hľadať a Viac (počty, bodka stavu), dočasné karty. Pre každý: prechádza spoločným filtrom (helpers/Visibility, VisibilityRules) PRED výberom a počítaním? Čo sa stane, keď používateľ priečinok zamkne, vylúči alebo skryje a vráti sa na kartu – zmizne obsah hneď, alebo až po vypršaní cache (\`visibilityChanged()\`, brzdy)? „Dočasne zobraziť skryté" a „Dočasne zobraziť vylúčené": kde sa zapínajú, čo všetko ovplyvnia, a KEDY sa vypnú (odchod z appky, nový proces, album v režime „Zobraziť všetko", otočenie) – nájdi cestu, po ktorej ostanú zapnuté natrvalo alebo po ktorej sa zamknutý obsah ukáže. Výber pre inú appku nesmie ponúknuť zamknuté ani vylúčené. Nič z toho sa nesmie dostať do Servera pre PC ani do rodinného prepojenia inou cestou než doteraz.`,
  },
  {
    key: 'hlavna-obrazovka',
    title: 'Hlavná obrazovka: karty, stav, otočenie, studený štart, výber pre inú appku',
    prompt: `Prejdi MainActivity a triedy kariet (activities/main/*) krok po kroku ako stavový automat: studený štart po aktualizácii z 0.67.4 a z 0.68.0 (migrácia \`start_page\` → \`start_tab\`: Domov a Preskúmať → Hľadať; chýbajúce aj neplatné hodnoty; export a import nastavení zo staršej verzie), prvé spustenie bez oprávnení a ich udelenie (\`tryLoadGallery\`), návrat z inej obrazovky, otočenie (\`onSaveInstanceState\` – karta, predvolený priečinok sa neotvorí druhýkrát), zabitie procesu a obnova, prepínanie kariet (\`onShown\`/\`onHidden\`, zatvorenie poľa hľadania, výber viacerých položiek rozrobený na jednej karte), tlačidlo Späť (hľadanie → podpriečinky → úvodná karta → zavrieť a zamknúť), pole hľadania na každej karte pri zapnutom aj vypnutom nastavení „hľadať v celej knižnici", ⋮ na každej karte, núdzový režim pri zlyhaní kariet, jednorazový pás po aktualizácii. Výber pre inú appku (PICK, GET_CONTENT, viac položiek, tapeta): lišta kariet, pole, riadok Zbierky a ⋮ sa správajú podľa zadania a výsledok sa vráti volajúcej appke. Hľadaj: pád (lateinit, null binding po zničení, index karty mimo rozsahu), prácu na hlavnom vlákne (disk, MediaStore), dvojité načítanie alebo slučku obnovovania, tikanie stavu, ktoré beží aj mimo viditeľnej karty alebo po \`onPause\`, únik Handlera alebo poslucháča, odsadenie obsahu pod spodnou lištou a pri klávesnici (posledný riadok mriežky je schovaný?), rozdiel medzi telefónom s gestami a s tlačidlami.`,
  },
  {
    key: 'spracovanie',
    title: 'Spustenie spracovania knižnice: potvrdenie, mobilné dáta, rozpis, zastavenie',
    prompt: `Prejdi KAŽDÉ miesto, ktoré ručne spúšťa spracovanie knižnice alebo jednu úlohu (Nastavenia – riadok aj rozpis podľa úloh a jeho tlačidlá, karta Viac – riadok stavu, Podobné a duplikáty bez indexu, karta Hľadať, uvítanie, výsledky hľadania „chýba model", oznámenia) a over, že ide cez spoločné potvrdenie (IndexStartFlow) so správnym druhom štartu a že každá vetva dialógu robí, čo jej text hovorí: chýbajúci model a jeho veľkosť, mobilné dáta (súhlas so sťahovaním sa dá dať LEN výslovným tlačidlom; „Spustiť" bez neho nesmie sťahovať cez mobilné dáta), ľahký a plný profil, „Spustiť bez hľadania predmetov". Počas behu: ťuk na riadok neukáže „Spustiť?", ukáže rozpis; „Spracovať všetko" doplní len to, čo nebeží; „Zastaviť spracovanie" je vidno len počas behu, pýta sa a naozaj zastaví (a mimo behu nespustí službu na popredí len preto, aby ju zastavila). Automatické behy (\`startAutoOnce\`, \`autoScanIfStale\`, nabíjanie) sa NEPÝTAJÚ a nezmenili sa. Android 12+: služba na popredí sa štartuje len z popredia; výnimka pri štarte je ošetrená. Riadok stavu a bodka na Viac hovoria pravdu v každom stave (nič nebeží, beží, čiastočne hotové, chyba, zastavené, denný limit). Nič nebeží trvalo na pozadí.`,
  },
  {
    key: 'texty',
    title: 'Texty, formátovacie parametre, prepisy textov knižnice a pravdivosť',
    prompt: `Prejdi VŠETKY texty pridané alebo zmenené od 0.68.0: app/src/main/res/values/strings*.xml, values-sk/*.xml (vrátane prepisov textov knižnice commons vo values-sk/strings_commons_sk.xml), texty skladané v kóde a zoznam zmien. Over: (a) formátovacie parametre – pre každý zmenený alebo nový reťazec s %s/%d/%1$s nájdi VŠETKY volania (aj v knižnici commons, ak ide o prepis jej kľúča: počet a typy parametrov prepisu musia sedieť s tým, čo commons volá – inak pád MissingFormatArgumentException alebo IllegalFormatConversionException); množné čísla (\`plurals\`) majú všetky tvary, ktoré slovenčina potrebuje (one, few, many, other); neescapované apostrofy a percentá. (b) Slovenčina: tykanie, slovník projektu (spracovanie knižnice, Ľudia/osoba/tvár, Dokumenty, Pohyblivé fotky, Spomienky, Miesta, Podobné a duplikáty, Kôš, Server pre PC, Sféra, Prepojený telefón; karty Fotky, Priečinky, Hľadať, Viac), úvodzovky „…", preklepy, zvyšky angličtiny, zvyšky starých názvov (Domov, Preskúmať, Posledné, Na upratanie) na obrazovke. (c) Pravdivosť: každý nový popis, potvrdenie a veta v zozname zmien tvrdí presne to, čo kód robí (kam ťuk vedie, čo sa zmaže, čo sa stiahne, „Otvorí sa v Nastaveniach"). (d) Tá istá vec sa všade volá rovnako (názov riadku vo Viac = názov riadku v Nastaveniach; text spodnej lišty = voľby úvodnej karty). (e) Duplicitné názvy reťazcov medzi súbormi, kľúč použitý v kóde a chýbajúci v predvolenom values/.`,
  },
  {
    key: 'pravidla',
    title: 'Železné pravidlá, nenahraditeľné dáta a prechod z 0.67.4 / 0.68.0',
    prompt: `Over v CELOM rozdiele oproti 0.68.0: (a) Room – žiadna zmena entít, verzií ani schém (\`git diff BASE..HEAD -- app/schemas\` je prázdny; žiadna nová entita ani DAO dopyt, ktorý mení dáta nečakane). (b) Do APK nepribudla knižnica (app/build.gradle.kts, gradle/libs.versions.toml), isMinifyEnabled a isShrinkResources sú false, android.nonTransitiveRClass ostáva, zdroje knižnice cez org.fossify.commons.R. (c) Každý RecyclerView vo fast-scrolleri má \`app:layoutManager\` v XML – prejdi všetky nové a zmenené layouty (page_*.xml, activity_main.xml a ďalšie). (d) Jednotné ovládanie: podržanie = výber, mazanie cez Kôš a ConfirmationDialog, šípka späť, setupEdgeToEdge, updateTextColors, dialógy len cez getAlertDialogBuilder + setupDialogStuff – nájdi nové dialógy a obrazovky, ktoré to porušujú. (e) Nič nebeží trvalo na pozadí: nové Handlery, tickery, observery, statické držiaky stavu (dočasné prepínače, cache kariet) – každý má koniec a neunikne Activity. (f) Zamknuté a vylúčené priečinky – pozri, či nová cesta nečíta súbory mimo filtra. (g) Prechod: preferencie, ktoré 0.69.0 číta inak než 0.67.4/0.68.0 (typ, význam, predvolená hodnota), nové kľúče a ich správanie pri exporte a importe nastavení zo staršej verzie, notifikačné kanály, zálohy. (h) Súbory, ktoré sa meniť nemali: .github, gradle.properties (okrem verzie), detekt-baseline.xml a lint-baseline.xml (pribudli výnimky?), podpisovanie.`,
  },
  {
    key: 'suhra',
    title: 'Súhra línií E0′, E2a a E1a a zlúčenia',
    prompt: `Línie E2a a E1a pracovali súbežne, E1a krok 3 nadviazal na zlúčenú E2a; hľadaj SÉMANTICKÉ konflikty. (a) \`git log --merges BASE..HEAD\` a pre súbory zmenené viac než jednou líniou (typicky MainActivity, SettingsActivity, DirectoryAdapter, PhotoPathsAdapter, MediaActivity, Config, FunctionMap, NavigationMap, strings) prečítaj výsledný stav celý: jedna línia zmenila kontrakt funkcie alebo význam preferencie a druhá pridala volanie podľa starého; dve línie riešia to isté dvoma spôsobmi (dva pomocníky na rozpis úloh, dve funkcie „spracovanie beží", dve rozhodovania Kôš/natrvalo); mŕtvy alebo zdvojený kód po presune z MainActivity do kariet (stará funkcia ostala a volá sa popri novej). (b) Kolízie identifikátorov: rovnaký kľúč SharedPreferences s iným významom, rovnaké android:id v layoutoch tej istej obrazovky, rovnaké ID oznámenia alebo request code. (c) E2a opravila niečo v kóde, ktorý E1a medzitým presunula do karty – dostala sa oprava aj do presunutého kódu? Porovnaj každú zmenu E2a v MainActivity a v page_*.xml s výsledným stavom. (d) Menu a nastavenia: položka pridaná jednou líniou a skrytá alebo prepísaná druhou; riadok nastavení bez obsluhy; odkaz z Viac na riadok, ktorý E2a premenovala alebo presunula. (e) Texty: kľúč, ktorý E2a prepísala, a E1a ho používa v inom význame.`,
  },
  {
    key: 'testy',
    title: 'Testy testujú to, čo tvrdia',
    prompt: `Prejdi testy pridané alebo zmenené od 0.68.0 (app/src/test: balíky ui, conventions, texty a testy pri triedach DeletePolicy, IndexStartFlow, MainTab, čisté funkcie kariet). Pre každý dôležitý sľub zadaní (dodatok e1a-1.md, body „Testy" v zadaniach) nájdi test a polož si otázku: ZLYHAL by, keby sa funkcia pokazila? Hľadaj: test, ktorý overuje len to, že sa obrazovka spustí; tvrdenie nad hodnotou, ktorú test sám nastavil; statický test, ktorý hľadá reťazec, čo sa v kóde už nevyskytuje (prejde vždy); riadok NavigationMap alebo FunctionMap, ktorého kontrola sa preskočí (\`assumeTrue\`, prázdny zoznam, podmienka režimu); dymový test, ktorý v jednom z dvoch režimov (skúšobná kópia fossDebug, ostrá appka fossRelease) nič neoverí; test viazaný na poradie alebo na statický stav z iného testu (držiak dočasných prepínačov sa medzi testami nuluje?); zakázané vzory v DeletePatternTest, ktoré sa dajú obísť iným zápisom. Smieš si prečítať výsledky posledného behu v app/build/test-results (ak existujú), ale Gradle nespúšťaj. Nález = konkrétna chyba appky, ktorú by test mal chytiť a nechytí, s návrhom tvrdenia.`,
  },
  {
    key: 'ocami-lukasa',
    title: 'Očami Lukáša: cesta k najčastejším úlohám a počet ťuknutí',
    prompt: `Lukáš sa sťažoval na nejednotnosť a veľa preklikávania. Pre každú z týchto úloh spočítaj z KÓDU (a zo snímok, ak sú) ťuknutia od studeného štartu na predvolenej úvodnej karte v 0.68.0 (\`git show ${BASE}:<súbor>\`) a v 0.69.0: (1) nájsť fotku podľa predmetu alebo textu; (2) otvoriť konkrétny priečinok; (3) pozrieť najnovšie fotky; (4) otvoriť osobu; (5) otvoriť Miesta; (6) otvoriť Kôš a obnoviť fotku; (7) Obľúbené; (8) Dokumenty; (9) Podobné a duplikáty; (10) spustiť a zastaviť spracovanie knižnice; (11) nasnímať Sféru a nájsť hotové gule; (12) Server pre PC – zapnúť a skopírovať adresu; (13) Nastavenia; (14) Spomienky; (15) zálohovať osoby. Nález je: úloha, ktorá má v 0.69.0 VIAC ťuknutí než v 0.68.0 bez dôvodu uvedeného v rozhodnutiach; úloha, ku ktorej sa bez znalosti appky nedá dopracovať (vstup je schovaný, volá sa inak než vec, na ktorú vedie, alebo je na karte, kde ho nikto nehľadá); miesto, kde tá istá akcia robí na dvoch obrazovkách niečo iné (ťuk vs podržanie, Kôš vs natrvalo, späť); slepá ulička (obrazovka bez cesty späť alebo odkaz, ktorý otvorí Nastavenia na nesprávnom mieste). Do checked daj tabuľku úloha · ťuknutia 0.68.0 · ťuknutia 0.69.0 · cesta.`,
  },
]
const NOTE = A.note ? '\n' + A.note : ''
const dims = [...ALL.filter(d => (A.keys || []).includes(d.key)), ...(A.extra || [])]

const results = await pipeline(
  dims,
  d => agent(
    `${COMMON}

Si recenzent s jedným pohľadom: **${d.title}**.
${d.prompt}${NOTE}

Postup: (1) prečítaj pravidlá a prehľad línií; (2) nájdi dotknuté súbory cez diff a prečítaj ich CELÉ v aktuálnom stave vrátane volajúcich; (3) hľadaj skutočné chyby s konkrétnym scenárom (vstup alebo stav → zlý výsledok na telefóne). Zameraj sa na to, čo jednotliví recenzenti línií vidieť nemohli: súhru zmien z viacerých línií, prechod z 0.67.4 a 0.68.0 a miesta, ktoré nikto nekontroloval.
Každý nález: súbor:riadok v aktuálnom stave, scenár, dôkaz (citát kódu alebo výstup príkazu) a návrh opravy. Závažnosť: P1 = pád pri bežnom použití, strata alebo únik dát, zmazanie bez opýtania, porušenie železného pravidla; P2 = funkcia nefunguje, je nedosiahnuteľná alebo klame; P3 = drobnosť. Nehlás štýl, vkus ani to, čo si neoveril v kóde. Radšej 3 isté nálezy než 15 domnienok. Ak nenájdeš nič, vráť prázdny zoznam a v checked presne napíš, čo si prešiel. Do not_checked napíš, čo si nestihol alebo sa nedá overiť čítaním.
DÔLEŽITÉ: nenapíš správu bez volania nástroja, kým nie si úplne hotový – správa bez nástroja ukončí tvoju prácu.`,
    { label: `hľadá:${d.key}`, phase: 'Hľadanie', schema: FINDINGS, model: 'claude-opus-5-5', effort: 'high' }
  ),
  (found, d) => {
    const list = (found && found.findings) || []
    if (!list.length) return { key: d.key, checked: found && found.checked, not_checked: found && found.not_checked, confirmed: [], rejected: [], no_result: !found }
    return parallel(list.map((f, i) => () =>
      agent(
        `${COMMON}

Iný recenzent (pohľad „${d.title}") nahlásil nález. Tvoja úloha je pokúsiť sa ho VYVRÁTIŤ čítaním skutočného kódu v ${WT}: sleduj volania, podmienky, vlákna a životný cyklus až po miesto, kde by sa chyba prejavila. Nález potvrď (real=true) len vtedy, keď vieš z kódu ukázať, že opísaný scenár naozaj nastane; ak scenár nenastane, je ošetrený inde, je to zámer zapísaný v rozhodnutiach vedúceho, alebo to nevieš z kódu dokázať, vráť real=false a napíš prečo. Ak je nález skutočný, ale závažnosť je iná, uprav ju. Pri skutočnom náleze navrhni najmenšiu bezpečnú opravu (súbor, funkcia, čo zmeniť, aký test pridať) a odhadni jej veľkosť.${NOTE}
DÔLEŽITÉ: nenapíš správu bez volania nástroja, kým nie si úplne hotový.
Nález:
${JSON.stringify(f, null, 1).slice(0, 6000)}`,
        { label: `overuje:${d.key}:${i + 1}`, phase: 'Overenie', schema: VERDICT, model: 'claude-opus-5-5', effort: 'high' }
      ).then(v => ({ ...f, verdict: v }))
    )).then(vs => {
      const ok = vs.filter(Boolean)
      return {
        key: d.key,
        checked: found.checked,
        not_checked: found.not_checked,
        confirmed: ok.filter(x => x.verdict && x.verdict.real),
        rejected: ok.filter(x => !x.verdict || !x.verdict.real).map(x => ({ title: x.title, file: x.file, why: x.verdict ? x.verdict.evidence : 'bez výsledku overenia' })),
        lost: list.length - ok.length,
      }
    })
  }
)

const out = results.filter(Boolean)
const n = out.reduce((a, r) => a + r.confirmed.length, 0)
const missing = dims.filter(d => !out.find(r => r.key === d.key) || (out.find(r => r.key === d.key) || {}).no_result).map(d => d.key)
if (missing.length) log(`Brána 0.69: pohľady BEZ výsledku – ${missing.join(', ')} (treba pustiť znova)`)
log(`Brána 0.69 (${dims.map(d => d.key).join(', ')}): potvrdených nálezov ${n}, zamietnutých ${out.reduce((a, r) => a + r.rejected.length, 0)}`)
return { dims: out, missing }
