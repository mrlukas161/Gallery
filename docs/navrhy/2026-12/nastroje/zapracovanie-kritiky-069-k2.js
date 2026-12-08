export const meta = {
  name: 'zapracovanie-kritiky-069-kolo2',
  description: 'Druhé kolo: rozhodnutia vedúceho po overení nálezov do zadaní 0.69 – dvaja redaktori, dve nezávislé kontroly, doladenie a kontrola doladenia',
  phases: [
    { title: 'Zapracovanie', detail: 'dvaja redaktori: zadania E2a + spoločné pravidlá a rozhodnutia, zadania E1a' },
    { title: 'Kontrola', detail: 'dvaja kontrolóri: oddiely G–H a oddiely I–K; rozdiel, súlad, fakty, vykonateľnosť' },
    { title: 'Doladenie', detail: 'oprava medzier z kontroly' },
    { title: 'Kontrola doladenia', detail: 'overenie opráv a posledné čítanie rozdielu' },
  ],
}

const SP = '<scratchpad>'
const A = args || {}
const DIR = A.dir || SP + '/zadania69/nove'
const ORIG = A.orig || SP + '/zadania69/povodne'
const KDIR = A.kdir || SP + '/zadania69/kritika'
const DEC = A.decisions || KDIR + '/rozhodnutia-veduceho.md'
const CODE = A.code || SP + '/wt69/rel'
const HOT = A.hot || ''

const EDIT = {
  type: 'object',
  properties: {
    items: { type: 'array', items: { type: 'object', properties: {
      id: { type: 'string' },
      status: { type: 'string', enum: ['zapracované', 'už platilo', 'netýka sa mojich súborov', 'nezapracované'] },
      where: { type: 'string' }, note: { type: 'string' },
    }, required: ['id', 'status'] } },
    questions: { type: 'array', items: { type: 'string' } },
    summary: { type: 'string' },
  },
  required: ['items', 'summary'],
}

const CHECK = {
  type: 'object',
  properties: {
    verdict: { type: 'string', enum: ['ok', 'doladiť'] },
    gaps: { type: 'array', items: { type: 'object', properties: {
      id: { type: 'string' }, file: { type: 'string' }, kind: { type: 'string', enum: ['chýba', 'nepresné', 'rozpor', 'strata', 'nepravda', 'nevykonateľné', 'zvyšok starého znenia', 'iné'] },
      problem: { type: 'string' }, fix: { type: 'string' },
    }, required: ['file', 'kind', 'problem', 'fix'] } },
    covered: { type: 'string' },
    summary: { type: 'string' },
  },
  required: ['verdict', 'gaps', 'summary'],
}

const COMMON = `Kontext: appka „Galéria+" (Android, Kotlin, fork Fossify Gallery). Verzia 0.69.0 prestavia hlavnú obrazovku na štyri karty (Fotky · Priečinky · Hľadať · Viac) a zjednotí ovládanie. Prácu robia dve súbežné línie programátorov: E2a (mazanie, potvrdenie pred spracovaním, texty a dialógy; zadania e2a-1.md, e2a-2.md, e2a-3.md) a E1a (štyri karty; zadania e1a-1.md, e1a-2.md, potom po zlúčení E2a e1a-3.md). Spoločné pravidlá sú v SPOLOCNE.md, rozhodnutia vedúceho v rozhodnutia-ui.md. Vedúci dal zadania nezávisle oponovať šiestimi pohľadmi, každý nález dal overiť druhým agentom a ku každému rozhodol.
Súbory:
- pracovné kópie zadaní (jediné, čo sa smie upravovať): ${DIR}/ (SPOLOCNE.md, e2a-1.md, e2a-2.md, e2a-3.md, e1a-1.md, e1a-2.md, e1a-3.md, rozhodnutia-ui.md);
- pôvodné znenie pred oponentúrou na porovnanie (NEMEŇ): ${ORIG}/;
- rozhodnutia vedúceho (ZÁVÄZNÉ, NEMEŇ): ${DEC}. Oddiely A–F sú v pracovných kópiách zapracované z prvého kola (a skontrolované). V TOMTO kole sa zapracúva: oddiel G (pohľad „riziká a železné pravidlá" – v prvom kole sa NEZAPRACOVAL; platí v znení, aké mu dáva H5), oddiely H1–H5 (čo sa po overení nálezov mení – aj na veciach už zapracovaných z A–F), oddiel I (pohľad „očami používateľa"), oddiel J (odpovede na otázky redaktorov) a oddiel K (nové a zmenené rozhodnutia: A25 konečné, A34 prepísané, A38, A39, A40, A41, doplnok A16; A37 je zrušené).
  Poradie platnosti: K > I, J > H1–H5 > A–G. Odrážky v A–G, ktoré majú hneď za číslom nálezu hranatú zátvorku ([NAHRADENÉ …], [ZRUŠENÉ …], [SPRESNENÉ …], [ZMENENÉ …], [PREPÍSANÉ …], [OPRAVENÉ …]), sa riadia novším oddielom;
- nálezy oponentov a ich overenie (podrobnosti: dôkaz z kódu, navrhované znenie; NEMEŇ): ${KDIR}/kritik-*.md a ${KDIR}/overenie-*.md. Kde sa návrh oponenta alebo overovateľa líši od rozhodnutia vedúceho, platí rozhodnutie;
- kód appky na overenie mien funkcií, súborov, id a kľúčov (LEN ČÍTAŤ: grep, sed -n, git -C … show/log): ${CODE} (vetva rel-0.69 po zlúčení prípravnej línie E0′).
Cesty v zadaniach, ktoré ukazujú na ${SP}/zadania69/<súbor>.md, nechaj tak – pracovné kópie sa po kontrole presunú tam.
DÔLEŽITÉ: nenapíš správu bez volania nástroja, kým nie si úplne hotový – správa bez nástroja ukončí tvoju prácu. Nič necommituj, nič nepushuj, mimo ${DIR} nič nemeň.`

const RULES = `Pravidlá redakcie:
1. Každú položku rozhodnutí, ktorá sa týka tvojich súborov, zapracuj NA MIESTO, kam vecne patrí (bod zadania, ktorý tú vec rieši), nie ako dodatok na konci. Položka sa môže týkať viacerých súborov – rob svoju časť a vo výsledku napíš, čo ostáva druhému redaktorovi.
2. Píš ako okolie: slovensky, tykanie, vecne, krátke vety, úvodzovky „…", riadok do 120 znakov, rovnaké značenie odkazov na kód (\`MA:123\`). V zadaní NEPÍŠ, že ide o zmenu po oponentúre ani čísla nálezov – zadanie má byť čisté znenie pre programátora, ktorý oponentúru nevidel. Na rozhodnutia odkazuj číslom (A31…), ako to robí okolie.
3. Minimálne zásahy: nemeň nič, čo rozhodnutia nežiadajú; nič nevypúšťaj; NEPREČÍSLUJ body (na čísla bodov odkazujú iné zadania) – nový bod pridaj ako odrážku do existujúceho bodu alebo na koniec zoznamu s ďalším číslom.
4. Kde rozhodnutie mení vec, ktorá sa opakuje (súhrn „Čo uvidí používateľ", tabuľka, dodatok, Testy, Overenie, Výsledok, zoznam „NESIAHAJ", Podklady), uprav všetky výskyty vo svojich súboroch, aby si dve miesta neodporovali.
5. Kde nový oddiel mení alebo ruší niečo z prvého kola, uprav PÔVODNÉ miesto (zrušené odstráň, zmenené prepíš). Neprilepuj druhú, odporujúcu si vetu. Po úprave si grepom over, že staré znenie nikde vo tvojich súboroch neostalo.
6. Tvrdenia o kóde, ktoré do zadania pridávaš (meno funkcie, súbor, id, kľúč textu), si over v kóde. Čísla riadkov píš tak, ako ich uvádza rozhodnutie alebo nález, a vždy s menom funkcie.
7. Kde je rozhodnutie v rozpore s iným miestom zadania alebo s kódom, nevymýšľaj: zapracuj rozhodnutie, rozpor napíš do questions.
8. Na konci si každý svoj súbor prečítaj celý ešte raz očami programátora, ktorý dostane len zadanie: je jasné, čo má urobiť, čo nesmie a ako to overí? Neodporujú si dve miesta?`
const RESULT_ITEMS = `Vo výsledku uveď KAŽDÚ položku z oddielov G, H1–H5, I, J a K (id = oddiel + označenie položky, napr. „G rizika-pravidla-4", „H2 uplnost-vstupy-3", „I pouzivatel-5", „J beh spracovania", „K A38") so stavom a miestom (súbor + bod).`
const HOTTXT = HOT ? `Miesta z prvého kola, o ktorých vedúci vie, že ich nové oddiely menia (zoznam NIE JE úplný – hľadaj aj ďalšie):\n${HOT}` : ''

const editors = [
  {
    key: 'e2a',
    files: 'e2a-1.md, e2a-2.md, e2a-3.md, SPOLOCNE.md, rozhodnutia-ui.md',
    extra: `Do rozhodnutia-ui.md zapíš oddiel K súboru rozhodnutí: nové riadky A38, A39, A40 a A41 v tabuľke „Rozhodnutia pri písaní zadaní" (štýl a hustota existujúcich riadkov); A34 prepíš v jeho riadku; A25 daj konečné znenie v jeho riadku a v riadku D3 doplň odkaz „spresnené v A25"; A16 doplň; OD-3 daj nové znenie; riadok A21 → „Nahradené A38."; A24 uprav podľa A39. A37 sa NEZAPISUJE. Prejdi aj ostatné riadky tabuliek, ktoré hovoria o poli Hľadať na Priečinkoch, o páse nad Fotkami, o riadku Nastavenia vo Viac, o jednorazovom páse, o riadku stavu a rozpise spracovania alebo o dočasnom zobrazení vylúčených (napr. A13, A28, A32, D12), a uprav ich, aby oddielu K neodporovali. Iné oddiely rozhodnutia-ui.md nemeň. Do SPOLOCNE.md patria len veci, ktoré platia pre obe línie. Zadania e1a-*.md NEUPRAVUJ (súbežne ich upravuje druhý redaktor) – čítaj ich len pre súlad.`,
  },
  {
    key: 'e1a',
    files: 'e1a-1.md, e1a-2.md, e1a-3.md',
    extra: `Zadania e2a-*.md, SPOLOCNE.md a rozhodnutia-ui.md NEUPRAVUJ (súbežne ich upravuje druhý redaktor, ktorý do rozhodnutia-ui.md zapíše oddiel K: nové A38–A41, prepísané A34, konečné A25, A21 „Nahradené A38") – čítaj ich len pre súlad; na rozhodnutia odkazuj číslom z oddielu K. Dodatok „kam ide každý vstup" na konci e1a-1.md udržuj v súlade s textom bodov. Rozsah rozhodnutí v Podkladoch („A1–A36") oprav na A1–A41.`,
  },
]

const short = (o, n) => JSON.stringify(o || {}).slice(0, n)

phase('Zapracovanie')
const edits = await parallel(editors.map(e => () => agent(
  `Si redaktor zadaní pre programátorov. ${COMMON}

Tvoje súbory (upravuj LEN tieto pracovné kópie): ${e.files}.
${e.extra}
${HOTTXT}

Postup: prečítaj celý súbor rozhodnutí (oddiely A–F len pre kontext a kvôli značkám v hranatých zátvorkách; zapracúvaš G, H1–H5, I, J, K), celé svoje súbory, k položkám podrobnosti v nálezoch oponentov a v overeniach, pre súlad ostatné zadania. Potom uprav.
${RULES}
${RESULT_ITEMS}`,
  { label: `redaktor:${e.key}:kolo2`, phase: 'Zapracovanie', schema: EDIT, model: 'claude-opus-5-5', effort: 'high' }
)))

const checkers = [
  {
    key: 'g-h',
    scope: 'oddiel G (v znení H5) a oddiely H1–H5',
    diff: 'e2a-1.md, e2a-2.md, e2a-3.md, SPOLOCNE.md',
    topics: 'mazanie (DeletePolicy, potvrdenie aj pri zapnutom „nepýtať sa", hromadné mazanie priečinkov, Kôš); potvrdenie pred spracovaním (IndexStartFlow, mobilné dáta, „Spustiť bez hľadania predmetov"); dočasné zobrazenie skrytých a vylúčených (hlavná obrazovka aj album – žiadne pole „kto príznak zapol", žiadne A37); riadok Zbierky a čip Sféry (kedy sa čo počíta, zamknutý priečinok cez cestu súboru); riadky FunctionMap a NavigationMap; dĺžka riadkov a Detekt',
  },
  {
    key: 'i-j-k',
    scope: 'oddiely I, J a K',
    diff: 'e1a-1.md, e1a-2.md, e1a-3.md, rozhodnutia-ui.md',
    topics: 'pole Hľadať (A38: nikde nesmie ostať, že pole na Priečinkoch „po novom filtruje", že sa `searchAllFilesByDefault` prestane čítať, že sa riadok `search_all_files` skrýva, ani že odkaz je vidno pri prázdnom texte); pás nad Fotkami a veta o strope (A39); karta Viac – Nastavenia navrchu, spoločný popis odkazov, „Kopírovať adresu", „Exportovať nastavenia" (A40 a oddiel I); jednorazový pás (A41); ťuk na „Spracovanie knižnice" počas behu a spoločný rozpis s tlačidlom „Spracovať všetko" (A34 – kto ho vytiahne, kto len volá, jedna funkcia „spracovanie beží"); úvodná karta v Nastaveniach; povinný obsah zoznamu zmien; čísla rozhodnutí A38–A41 a ich znenie v rozhodnutia-ui.md',
  },
]

phase('Kontrola')
const checks = await parallel(checkers.map(c => () => agent(
  `Si nezávislý kontrolór zadaní pre programátorov. ${COMMON}

Dvaja redaktori práve v druhom kole zapracovali rozhodnutia vedúceho do pracovných kópií. Ty NIČ NEUPRAVUJ, len kontroluj. Tvoj diel: ${c.scope} (druhý kontrolór má zvyšné oddiely tohto kola).
1. ÚPLNOSŤ: pre KAŽDÚ položku z tvojich oddielov nájdi miesto v zadaniach, kde je zapracovaná. Medzera = položka chýba, je zapracovaná len čiastočne, nepresne, na mieste, kde ju programátor príslušného kroku neuvidí, alebo len v jednom z viacerých súborov, ktorých sa týka.
2. ZVYŠKY: pri každej položke, ktorá MENÍ alebo RUŠÍ niečo zo skoršieho oddielu, over grepom vo VŠETKÝCH ôsmich súboroch, že staré znenie naozaj zmizlo a neostali dve odporujúce si vety.
3. ROZDIEL: prečítaj \`diff -u ${ORIG}/<súbor> ${DIR}/<súbor>\` pre súbory ${c.diff}. Nič nesúvisiace sa nesmelo zmeniť ani stratiť; body sa nesmeli prečíslovať; v zadaniach nesmie byť zmienka o oponentúre ani čísla nálezov.
4. SÚLAD: tá istá vec má vo všetkých zadaniach, v SPOLOCNE.md a v rozhodnutia-ui.md rovnaké meno, rovnakého vykonávateľa (línia a krok) a neodporujúce si znenie. Dodatok na konci e1a-1.md sedí s bodmi. Každé číslo rozhodnutia, na ktoré zadanie odkazuje, v rozhodnutia-ui.md existuje a hovorí to isté. Tvoje témy: ${c.topics}.
5. FAKTY: mená funkcií, súborov, id a kľúčov, ktoré úpravy pridali, over v kóde ${CODE}.
6. VYKONATEĽNOSŤ: krok nesmie žiadať niečo, čo na jeho vetve neexistuje (E1a kroky 1–2 bežia bez kódu E2a; E2a nesmie siahať na súbory E1a a naopak – pozri odseky „NESIAHAJ"); overenie kroku pokrýva to, čo krok mení; zadanie si neodporuje.
Každá medzera: súbor, druh, čo je zle (s citátom) a presné znenie opravy. Nehlás štýl ani vkus. Verdikt „ok" len keď nie je žiadna medzera.
Čo ohlásili redaktori (neber ako dôkaz, over si to):
E2a + spoločné: ${short(edits[0], 14000)}
E1a: ${short(edits[1], 14000)}`,
  { label: `kontrola:${c.key}:kolo2`, phase: 'Kontrola', schema: CHECK, model: 'claude-opus-5-5', effort: 'high' }
)))

const gapsOf = cs => (cs || []).filter(Boolean).flatMap(c => (c.gaps || []))
let gaps = gapsOf(checks)
log(`Kontrola 2. kola: ${checks.filter(Boolean).map(c => c.verdict).join(' / ')} – medzier ${gaps.length}`)

let fix = null, recheck = null, fix2 = null
const fixPrompt = (g, again) => `Si redaktor zadaní pre programátorov. ${COMMON}

Rozhodnutia vedúceho už dvaja redaktori zapracovali a nezávislí kontrolóri našli medzery (JSON nižšie)${again ? ' – toto je DRUHÉ doladenie, prvé ich neodstránilo všetky' : ''}. Každú si over (v rozhodnutiach, v zadaní, v kóde) a platné oprav vo VŠETKÝCH dotknutých pracovných kópiách (smieš upravovať všetkých osem súborov). Neplatnú medzeru neopravuj a napíš prečo. Drž pravidlá redakcie.
${RULES}
Vo výsledku uveď KAŽDÚ medzeru (id = jej poradie a označenie položky) so stavom a miestom opravy.
Medzery:
${short(g, 30000)}`

if (gaps.length) {
  phase('Doladenie')
  fix = await agent(fixPrompt(gaps, false),
    { label: 'doladenie:kolo2', phase: 'Doladenie', schema: EDIT, model: 'claude-opus-5-5', effort: 'high' })

  phase('Kontrola doladenia')
  recheck = await agent(
    `Si nezávislý kontrolór zadaní pre programátorov. ${COMMON}

Po druhom kole zapracovania našli kontrolóri medzery a redaktor ich doladil. Ty NIČ NEUPRAVUJ, len kontroluj:
1. Každú medzeru zo zoznamu nižšie over v pracovných kópiách: je opravená presne podľa rozhodnutí vedúceho? (Ak ju redaktor označil za neplatnú, posúď jeho dôvod.)
2. Prečítaj CELÝ \`diff -u ${ORIG}/<súbor> ${DIR}/<súbor>\` všetkých ôsmich súborov ešte raz ako celok: neodporujú si dve miesta (aj medzi súbormi)? Neostal zvyšok starého znenia (pole na Priečinkoch „po novom filtruje", skrytie riadku \`search_all_files\`, veta o strope v páse nad mriežkou, pole „kto príznak zapol", A37, rozpis vytiahnutý v e1a-3)? Neprečíslovali sa body? Nie je v zadaniach zmienka o oponentúre alebo číslo nálezu? Odkazuje každé číslo rozhodnutia na existujúci riadok rozhodnutia-ui.md s tým istým obsahom?
3. Vykonateľnosť: E1a kroky 1–2 nepotrebujú kód E2a; čo E1a krok 3 volá z E2a (IndexStartFlow, DeletePolicy, spoločný rozpis podľa úloh, funkcia „spracovanie beží"), to E2a podľa svojich zadaní naozaj vytvorí, s rovnakým menom a v tom kroku, ktorý zadanie E1a uvádza.
Hlás len skutočné medzery (súbor, druh, citát, presné znenie opravy). Verdikt „ok" len keď nie je žiadna.
Medzery z kontroly:
${short(gaps, 16000)}
Čo ohlásil redaktor doladenia:
${short(fix, 12000)}`,
    { label: 'kontrola-doladenia:kolo2', phase: 'Kontrola doladenia', schema: CHECK, model: 'claude-opus-5-5', effort: 'high' })

  const left = gapsOf([recheck])
  if (left.length) {
    log(`Kontrola doladenia: ostáva ${left.length} medzier – druhé doladenie`)
    fix2 = await agent(fixPrompt(left, true),
      { label: 'doladenie2:kolo2', phase: 'Doladenie', schema: EDIT, model: 'claude-opus-5-5', effort: 'high' })
  } else {
    log(`Kontrola doladenia: ${recheck ? recheck.verdict : 'bez výsledku'}`)
  }
} else {
  log('Kontrola 2. kola bez medzier.')
}

return { round: 2, edits, checks, fix, recheck, fix2 }
