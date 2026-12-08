export const meta = {
  name: 'zadania-zamok',
  description: 'Línia „zámok" (zamknutý priečinok chráni aj podpriečinky): prieskum povrchov na strome 0.69, zmluva mien, zadania krokov 1–4, dve nezávislé kontroly a dopracovanie',
  phases: [
    { title: 'Povrchy na novom strome', detail: 'kde všade sa po 0.69 ukazuje priečinok, fotka, náhľad alebo počet; výber priečinka z knižnice' },
    { title: 'Zadania', detail: 'zmluva mien a krok 1, potom súbežne kroky 2 až 4' },
    { title: 'Kontrola', detail: 'regresie a železné pravidlá; úplnosť voči rozhodnutiam' },
    { title: 'Dopracovanie', detail: 'zapracovanie potvrdených nálezov' },
    { title: 'Kontrola dopracovania', detail: 'nezávislé overenie opráv' },
  ],
}

// args: { tree: '<pracovná kópia na čítanie>', treeDesc: '<čo je to za strom>', base: '<vetva, z ktorej línia vyjde>' }
const SP = '<scratchpad>'
const D = SP + '/diag/zamok-podpriecinky'
const Z = SP + '/zadaniaZamok'
const TREE = args.tree
const OPUS = 'claude-opus-5-5'

const COMMON = `Projekt: Android appka „Galéria+" (Kotlin, fork Fossify Gallery, repo mrlukas161/Gallery). Appka sa tu nedá vyskúšať na telefóne. V appke sú nenahraditeľné dáta (people.db, faces.db, extras.db, family.db): žiadna zmena Room entít ani verzií, nič sa z nich nemaže.
Línia „zámok": dnes zamknutý priečinok A nechráni podpriečinok A/B v zdedených častiach appky (mriežka Priečinkov, otvorenie albumu a fotky, widget, skratky, výber pre inú appku…), kým novšia vrstva (Visibility, IndexScope, FaceVisibility) podpriečinky chráni. Línia zavedie JEDNO pravidlo a JEDNU bránu.
Podklady (čítaj celé; pri rozpore platí skorší):
 1. ${D}/rozhodnutia-veduceho.md – ZÁVÄZNÉ rozhodnutia vedúceho: pravidlo, výnimka pre staré zámky (1.1), D1–D18, prijaté opravy, texty, štyri kroky.
 2. ${D}/oponentura-regresie.md (N1–N17) a ${D}/oponentura-uplnost.md (F1–F20) – nálezy s dôkazmi.
 3. ${D}/navrh.md – návrh (pravidlo P1–P5, tabuľka povrchov, zoznam zmien Z1–Z21, testy, kroky). Kde sa líši od rozhodnutí vedúceho, neplatí.
 4. ${D}/mapa-kod.md a ${D}/mapa-povrchy.md – mapy pôvodného stromu.
Kód na čítanie (NIČ v ňom nemeň): ${TREE} = ${args.treeDesc}. Podklady vznikli nad starším stromom (fc9e04859, pred štyrmi kartami a novým mazaním): čísla riadkov NEPLATIA, obrazovky sa presunuli. Všetko si nájdi nanovo podľa mien funkcií a v textoch, ktoré píšeš, odkazuj na SÚBOR a MENO FUNKCIE.
Spoločné pravidlá projektu (železné pravidlá, git, prostredie, overovanie, výsledok kroku): ${SP}/zadania69/SPOLOCNE.md – platia aj pre túto líniu, ak zadanie nepovie inak.
Pravidlá písania: po slovensky, vecne, krátke vety, žiadne vymyslené fakty; čo si neoveril v kóde, označ „neoverené". Riadky najviac ~120 znakov. V /home/user/gallery ani v ${SP}/wt69/* nič nemeň, nič necommituj, nič nepushuj.`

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

phase('Povrchy na novom strome')
const maps = await parallel([
  () => agent(`Si skúsený Android/Kotlin vývojár, robíš prieskum len na čítanie. ${COMMON}

ÚLOHA: napíš ${Z}/povrchy-069.md – aktuálnu mapu pre líniu „zámok" nad stromom ${TREE}.
 1. Všetky volania commons \`handleLockedFolderOpening\`, všetky kontroly \`isFolderProtected\` / \`getFolderProtectionType\` / \`getFolderProtectionHash\` / \`addFolderProtection\` / \`removeFolderProtection\`, všetci odosielatelia a príjemcovia \`SKIP_AUTHENTICATION\` a \`IS_FROM_GALLERY\`: súbor, funkcia, čo stráži. Porovnaj s návrhom (15 volaní, 7 kontrol, 10 odosielateľov) a povedz, čo pribudlo, zmizlo alebo sa presunulo.
 2. Všetky povrchy, ktoré ukazujú priečinok, fotku, náhľad, názov alebo počet: štyri karty (Fotky · Priečinky · Hľadať · Viac), Zbierky, hľadanie, album, prehliadač, Kôš (dlaždica aj obsah), Obľúbené, výber pre inú appku (PICK, GET_CONTENT, tapeta), vstupy z iných appiek (VIEW, REVIEW, EDIT), widget a jeho nastavenie, skratky priečinka aj fotky, výber priečinka a obalu, hromadné akcie nad priečinkami (vrátane nového pravidla mazania helpers/DeletePolicy a dialógov z línie E2a), premenovanie, oznámenia (aj Sféra). Pri každom: súbor a funkcia, odkiaľ berie zoznam, ktorý filter používa (Visibility / presná zhoda / žiadny) a čo sa stane s podpriečinkom A/B zamknutého A dnes. Tabuľku z návrhu (kap. 2) prepíš na tento strom; nové riadky výslovne označ.
 3. Miesta, kde línie 0.69 pridali vlastné posudzovanie „je priečinok zamknutý" (DeletePolicy, nové karty, potvrdenia) – tie musia po línii používať spoločné pravidlo.
 4. Kde sa po 0.69 kreslí dlaždica priečinka (adaptér, layouty) a kde sa načítava jej náhľad; kde sa volá updateWidgets a getShortcutImage; ako vyzerá premenovanie priečinka (jedného aj viacerých).
 5. Čo z nálezov N1–N17 a F1–F20 na tomto strome už neplatí alebo platí inak (so zdôvodnením).
Vráť files, summary (hlavné rozdiely oproti návrhu), decisions_needed, not_verified.`,
    { label: 'povrchy:karty', phase: 'Povrchy na novom strome', schema: DOC, model: OPUS, effort: 'high' }),
  () => agent(`Si skúsený Android/Kotlin vývojár, robíš prieskum len na čítanie. ${COMMON}

ÚLOHA: napíš ${Z}/vyber-priecinka.md – podklad pre krok 4 (rozhodnutie D14: vlastný jednoduchý výber priečinka bez súborov a náhľadov) a pre krok 3 (Kôš, jednorazová značka namiesto skip_authentication).
 1. Inventár všetkých použití commons \`FilePickerDialog\` v ${TREE} (aj nepriamych cez PickDirectoryDialog, SaveAsDialog, ResizeWithPathDialog, ExportFavoritesDialog, správu skrytých, vylúčených a zahrnutých priečinkov, „Vytvoriť nový priečinok", import a export nastavení a obľúbených): súbor, funkcia, parametre (pickFile, showHidden, showFAB…), čo používateľ vyberá (priečinok / súbor), čo sa deje po výbere (SAF, SD karta, OTG).
 2. Z bajtkódu commons (rozbalené triedy sú v ${D}/commons-aar a ${D}/_commons; použi javap) popíš, čo FilePickerDialog robí: zoznam súborov a náhľady (FilepickerItemsAdapter), prepínanie úložísk (StoragePickerDialog), tvorba priečinka (CreateNewFolderDialog), obľúbené cesty, obmedzenia Androidu 11+ (Android/data, koreň SD), OTG. Čo z toho appka naozaj potrebuje.
 3. Navrhni najmenší vlastný výber priečinka: obrazovka alebo dialóg (pravidlá projektu: dialógy len cez getAlertDialogBuilder + setupDialogStuff; RecyclerView vo fast-scrolleri má app:layoutManager v XML), čo ukazuje (len priečinky, zamknuté so zámkom, vstup do zamknutého až po bráne), koreňové úložiská, „Nový priečinok" (dá sa znovu použiť commons CreateNewFolderDialog?), správanie pre SD kartu a OTG (ak sa OTG nedá bez veľkej práce, navrhni bezpečný ústup a povedz ho výslovne), skryté priečinky. Pre každé miesto z bodu 1 povedz, čím sa nahradí. Výber SÚBORU (import nastavení, obal albumu): systémový výber (ACTION_OPEN_DOCUMENT) alebo náš výber fotky po bráne – navrhni a over, že sa to dá bez novej knižnice.
 4. Kôš (D3 c): kde sa na tomto strome kreslia položky Koša a ich náhľady, kde sa otvárajú a obnovujú (po línii E2a), ako z cesty v Koši zistiť pôvodnú cestu (vzor sync/PcDeleter). Čo treba zmeniť, aby položky zo zamknutého stromu boli bez náhľadu a otvorenie aj obnovenie išlo až po bráne.
 5. Jednorazová značka (D9 b, N11, F16): prečítaj si vzor PathTransfer (forViewer / takeForViewer) a všetkých odosielateľov a príjemcov; navrhni presný životný cyklus (spotrebovať raz pri vzniku obrazovky, držať v poli a v uloženom stave, deťom vydať novú), aby návrat z prehliadača, otočenie ani obnova procesu nepýtali zámok znova a cudzia appka sa cez extra nedostala.
Vráť files, summary, decisions_needed (čo musí rozhodnúť vedúci), not_verified.`,
    { label: 'povrchy:vyber', phase: 'Povrchy na novom strome', schema: DOC, model: OPUS, effort: 'high' }),
])
log('Povrchy: ' + maps.filter(Boolean).map(m => String(m.summary).slice(0, 300)).join(' | '))

phase('Zadania')
const WRITE = `Si vedúci technický pisateľ zadaní. ${COMMON}
Nové podklady nad aktuálnym stromom: ${Z}/povrchy-069.md a ${Z}/vyber-priecinka.md (ich súhrny: ${short(maps, 5000)}).
Vzor štýlu a úrovne podrobnosti zadania: ${SP}/zadania69/e2a-1.md.
Línia: vetva zamok-podpriecinky, pracovná kópia ${SP}/wt69/zamok, vychádza z ${args.base}. Zadanie kroku píš pre skúseného Android/Kotlin programátora, ktorý nepozná históriu. Štruktúra: Cieľ · Podklady na prečítanie · Východiskový stav · Body práce (číslované; súbor a funkcia, presné správanie, okrajové prípady) · Čo NEMENIŤ · Testy (konkrétne prípady; ktorý test stráži ktoré pravidlo; žiadny test, ktorý prejde aj pri rozbitej funkcii) · Overenie (cez gw.sh) · Čo vrátiť (not_verified, vety do zoznamu zmien po slovensky pre používateľa). Texty pre používateľa ber z rozhodnutí vedúceho (kap. 5), do vlastného súboru values/strings_zamok.xml; prepisy textov knižnice do values-sk/strings_commons_sk.xml. Slovník: „Uzamknúť priečinok", „Odomknúť priečinok", „zámok", typy „vzor, PIN alebo odtlačok".
Kód, na ktorý sa odvolávaš, si over v ${TREE}. Nevymýšľaj API, ktoré v strome nie je.`
const w1 = await agent(`${WRITE}

ÚLOHA: napíš tri súbory.
 1. ${Z}/zmluva.md – zmluva mien pre všetky štyri kroky: helpers/FolderLocks (lockOf, isLocked, lockOfFile, protectedOnlyByParent, lockedDescendantsOf, of(context), FAILED; výnimka pre staré zámky – množina a príznak, kde sa ukladajú a ako sa volajú; poradie presná zhoda → normalizácia), brána Activity.handleLockedTreeOpening, pamätanie odomknutia v albume, mená textov, mená testov (FolderLocksTest, FolderLockSmokeTest, FolderLockCallsTest) a pravidlo statického testu (povolené miesta = súbor + funkcia). Každé meno raz a jednoznačne; kolegovia píšu kroky 2–4 súbežne podľa nej.
 2. ${Z}/SPOLOCNE.md – krátky doplnok k ${SP}/zadania69/SPOLOCNE.md pre túto líniu: vetva a pracovná kópia, záväzné podklady (rozhodnutia vedúceho, zmluva, povrchy-069), čo je mimo línie (päť úloh spracovania tvárí, zoznam zámkov v Nastaveniach, export a import nastavení), brána na konci línie.
 3. ${Z}/zamok-1.md – krok 1 „jadro": FolderLocks s výnimkou pre staré zámky a jej naplnením pri prvom spustení, brána, nahradenie VŠETKÝCH otvorení a filtrov zo zoznamu v povrchy-069.md, D15 (vlastný zámok pod zamknutým až po bráne), D18 (album si pamätá odomknutie), N2 (typ, nie hash), N3 (prehliadač v režime všetkých priečinkov), N6 a N13 (hromadné akcie; mazanie cez DeletePolicy používa to isté pravidlo), N10 (výkon), N16; testy čisté (aj staré zámky, odtlačok s prázdnym hashom, dva zápisy cesty, vnorenie), dymové a statický.
Vráť files, summary, decisions_needed, not_verified.`,
  { label: 'zadania:zmluva+zamok-1', phase: 'Zadania', schema: DOC, model: OPUS, effort: 'high' })
const w23 = await parallel([
  () => agent(`${WRITE}
Zmluvu mien a krok 1 už napísal kolega: ${Z}/zmluva.md, ${Z}/SPOLOCNE.md, ${Z}/zamok-1.md – prečítaj ich a drž sa mien.

ÚLOHA: napíš ${Z}/zamok-2.md – krok 2 „dlaždice, plocha, texty": D1 a D12 (dlaždica so zámkom bez náhľadu; strážca náhľadu aj pre nezamknutý priečinok s náhľadom zo zamknutého stromu, vrátane dlaždice Kôš – F4; vyčistenie obrázka – N8, F15), prepočet po zamknutí a odomknutí (N5), D4 (text oznámenia a potvrdenie pri zamykaní priečinka s podpriečinkami), D5 (odomknutie na dlaždici zamknutej nadradeným priečinkom, len jedna dlaždica – F17), ponuka pre staré zámky (D6 v novom znení: spoločná funkcia, aj v režime všetkých priečinkov, najviac raz, nie pri zatváranej obrazovke, hláška po zapnutí), D7 (widget bez obrázka, vždy prekresliť, updateWidgets po zamknutí a odomknutí, predvolený výber preskočí zamknuté; skratka priečinka aj fotky; obal – N14, N15, F5, F10, F14), D16 (premenovanie: prenos zámku aj príznaku starého zámku; odmietnutie pri zamknutom potomkovi), texty F11–F13, F19. Testy ku každému.
Vráť files, summary, decisions_needed, not_verified.`,
    { label: 'zadania:zamok-2', phase: 'Zadania', schema: DOC, model: OPUS, effort: 'high' }),
  () => agent(`${WRITE}
Zmluvu mien a krok 1 už napísal kolega: ${Z}/zmluva.md, ${Z}/SPOLOCNE.md, ${Z}/zamok-1.md – prečítaj ich a drž sa mien.

ÚLOHA: napíš dva súbory.
 1. ${Z}/zamok-3.md – krok 3 „Kôš a značka": D3 (c) položky Koša zo zamknutého stromu bez náhľadu, otvorenie a obnovenie po bráne zámku pôvodného priečinka; D9 (b) jednorazová značka namiesto skip_authentication podľa ${Z}/vyber-priecinka.md bod 5 (N11, F16), statický test povolených odosielateľov; oznámenie Sféry cez bránu; F20 zapísať ako známe obmedzenie do dokumentácie.
 2. ${Z}/zamok-4.md – krok 4 „vlastný výber priečinka" podľa ${Z}/vyber-priecinka.md body 1–3 (D14): nový výber, nahradenie každého miesta z inventára, výber súboru cez systémový výber alebo náš výber fotky po bráne, testy (zamknutý priečinok so zámkom, vstup po bráne, súbory sa nikdy nevypíšu), čo ostáva na knižnici a prečo.
Vráť files, summary, decisions_needed, not_verified.`,
    { label: 'zadania:zamok-3+4', phase: 'Zadania', schema: DOC, model: OPUS, effort: 'high' }),
])
const ALL = `${Z}/zmluva.md, ${Z}/SPOLOCNE.md, ${Z}/zamok-1.md, ${Z}/zamok-2.md, ${Z}/zamok-3.md, ${Z}/zamok-4.md`

phase('Kontrola')
const CHK = `Si nezávislý oponent zadaní. ${COMMON}
Posudzuješ zadania línie „zámok": ${ALL} (podklady nad aktuálnym stromom: ${Z}/povrchy-069.md, ${Z}/vyber-priecinka.md). Zadania pôjdu programátorom, ktorí ich vykonajú doslova; chyba v zadaní = diera v súkromí alebo strata prístupu k fotkám, ktorú nikto nevyskúša na telefóne. Nič neopravuj, len nájdi problémy. Každý nález: súbor zadania, miesto, problém, dôkaz (v kóde ${TREE} alebo v podklade), návrh úpravy textu. Nehlás štýl. Verdikt „ok" len ak nemáš P1 ani P2.`
const checks = await parallel([
  () => agent(`${CHK}

TVOJ UHOL: cesty okolo zámku a regresie. (1) Prejdi každý povrch z ${Z}/povrchy-069.md a over, že ho niektoré zadanie pokrýva; hľadaj cestu, ktorou sa po všetkých štyroch krokoch dá dostať k fotke, náhľadu alebo názvu súboru zo zamknutého stromu bez overenia. (2) Hľadaj, kde zmena vezme používateľovi prístup, ktorý dnes má (výnimka pre staré zámky musí platiť vo VŠETKÝCH nových kontrolách; odtlačok s prázdnym hashom; režim všetkých priečinkov; predvolený priečinok; widget). (3) Vlákna a životný cyklus: brána na hlavnom vlákne, čítanie nastavení, otočenie, obnova procesu, viac dialógov naraz. (4) Železné pravidlá a pravidlá projektu (žiadna zmena Room, žiadna knižnica, dialógy cez getAlertDialogBuilder, nič na pozadí). (5) Nálezy N1–N17: je každý prijatý nález v zadaniach naozaj vyriešený tak, ako rozhodol vedúci?`,
    { label: 'kontrola:regresie', phase: 'Kontrola', schema: CHECK, model: OPUS, effort: 'high' }),
  () => agent(`${CHK}

TVOJ UHOL: úplnosť, súdržnosť a používateľ. (1) Tabuľka: každé rozhodnutie D1–D18, každý bod kap. 4 rozhodnutí vedúceho a každý nález F1–F20 → zadanie a bod, ktorý ho pokrýva. Čo chýba, je nález. (2) Súlad mien medzi krokmi a so zmluvou (${Z}/zmluva.md); krok, ktorý používa niečo, čo skorší krok nevytvára. (3) Testy, ktoré by prešli aj pri rozbitej funkcii; pravidlá bez testu; statický test, ktorý sa dá obísť. (4) Texty pre používateľa: slovenčina, tykanie, slovník, pravdivosť (sľubuje text niečo, čo sa nestane?), dĺžka. (5) Dá sa každý krok skompilovať a otestovať len s tým, čo vytvorili predchádzajúce? Je po každom kroku appka v stave, ktorý sa dá vydať (žiadny rozpracovaný polostav, ktorý by bol horší ako dnes)?`,
    { label: 'kontrola:uplnost', phase: 'Kontrola', schema: CHECK, model: OPUS, effort: 'high' }),
])
const findings = checks.filter(Boolean).flatMap(c => (c.findings || []))
log(`Kontrola zadaní: ${checks.filter(Boolean).map(c => c.verdict).join(' / ')}, nálezov ${findings.length}`)

phase('Dopracovanie')
let fix = null, recheck = null
if (findings.length > 0) {
  fix = await agent(`Si vedúci technický pisateľ zadaní. ${COMMON}
Zadania línie „zámok" (${ALL}) prešli dvoma nezávislými kontrolami. Zapracuj nálezy.
 1. Každý nález si najprv OVER (v kóde ${TREE} alebo v podkladoch). Platné P1 a P2 zapracuj všetky, P3 ak je úprava malá. Neplatný nález nezapracuj a napíš dôvod. Rozhodnutia vedúceho nemeň; ak nález žiada iné rozhodnutie, vráť ho v decisions_needed.
 2. Upravuj priamo súbory v ${Z}; mená drž jednotné so zmluvou. Nemeň nič mimo ${Z}.
 3. Na koniec ${Z}/zmluva.md pridaj oddiel „Zmeny po kontrole zadaní" (nález → čo sa zmenilo, alebo prečo neplatí).
Vráť files, summary (počty: zapracované / neplatné), decisions_needed, not_verified.
Nálezy:
${short(checks, 30000)}`,
    { label: 'dopracovanie:zadania', phase: 'Dopracovanie', schema: DOC, model: OPUS, effort: 'high' })
  phase('Kontrola dopracovania')
  recheck = await agent(`${CHK}

TVOJ UHOL: kontrola dopracovania. Dve kontroly našli nálezy (JSON nižšie) a pisateľ ich zapracoval (jeho správa nižšie; oddiel „Zmeny po kontrole zadaní" na konci ${Z}/zmluva.md). Over: (a) každý platný P1 a P2 je v textoch naozaj opravený; (b) odmietnuté nálezy sú odmietnuté právom; (c) úpravy nevytvorili nový rozpor; (d) riadky dlhšie ako 125 znakov a zabudnuté značky typu TODO. Hlás len to, čo ešte treba upraviť.
Nálezy kontrol:
${short(checks, 16000)}
Správa pisateľa:
${short(fix, 6000)}`,
    { label: 'kontrola:dopracovanie', phase: 'Kontrola dopracovania', schema: CHECK, model: OPUS, effort: 'high' })
}
return { maps, w1, w23, checks, fix, recheck }
