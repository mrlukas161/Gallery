export const meta = {
  name: 'zapracovanie-kritiky-069',
  description: 'Zapracovanie rozhodnutí vedúceho k oponentúre do zadaní 0.69 (pracovné kópie) a nezávislá kontrola zapracovania',
  phases: [
    { title: 'Zapracovanie', detail: 'dvaja redaktori: zadania E2a + spoločné pravidlá a rozhodnutia, zadania E1a' },
    { title: 'Kontrola', detail: 'nezávislá kontrola: každé rozhodnutie má miesto, žiadny rozpor, nič sa nestratilo' },
    { title: 'Doladenie', detail: 'oprava medzier z kontroly' },
  ],
}

const SP = '<scratchpad>'
const A = args
const DIR = A.dir || SP + '/zadania69/nove'
const ORIG = A.orig || SP + '/zadania69/povodne'
const KDIR = A.kdir || SP + '/zadania69/kritika'
const DEC = A.decisions || KDIR + '/rozhodnutia-veduceho.md'
const CODE = A.code || SP + '/wt69/rel'
const SECTIONS = A.sections
const ROUND = A.round || 1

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
      id: { type: 'string' }, file: { type: 'string' }, kind: { type: 'string', enum: ['chýba', 'nepresné', 'rozpor', 'strata', 'nepravda', 'nevykonateľné', 'iné'] },
      problem: { type: 'string' }, fix: { type: 'string' },
    }, required: ['file', 'kind', 'problem', 'fix'] } },
    covered: { type: 'string' },
    summary: { type: 'string' },
  },
  required: ['verdict', 'gaps', 'summary'],
}

const COMMON = `Kontext: appka „Galéria+" (Android, Kotlin, fork Fossify Gallery). Verzia 0.69.0 prestavia hlavnú obrazovku na štyri karty (Fotky · Priečinky · Hľadať · Viac) a zjednotí ovládanie. Prácu robia dve súbežné línie programátorov: E2a (mazanie, potvrdenie pred spracovaním, texty a dialógy; zadania e2a-1.md, e2a-2.md, e2a-3.md) a E1a (štyri karty; zadania e1a-1.md, e1a-2.md, potom po zlúčení E2a e1a-3.md). Spoločné pravidlá sú v SPOLOCNE.md, rozhodnutia vedúceho v rozhodnutia-ui.md. Vedúci dal zadania nezávisle oponovať a ku každému nálezu rozhodol.
Súbory:
- pracovné kópie zadaní (jediné, čo sa smie upravovať): ${DIR}/ (SPOLOCNE.md, e2a-1.md, e2a-2.md, e2a-3.md, e1a-1.md, e1a-2.md, e1a-3.md, rozhodnutia-ui.md);
- pôvodné znenie na porovnanie (NEMEŇ): ${ORIG}/;
- rozhodnutia vedúceho (ZÁVÄZNÉ, NEMEŇ): ${DEC} – v tomto kole platia oddiely: ${SECTIONS};
- nálezy oponentov a ich overenie (podrobnosti: dôkaz z kódu, navrhované znenie; NEMEŇ): ${KDIR}/kritik-*.md a ${KDIR}/overenie-*.md (ak existujú). Kde sa návrh oponenta líši od rozhodnutia vedúceho, platí rozhodnutie;
- kód appky na overenie mien funkcií, súborov, id a kľúčov (LEN ČÍTAŤ: grep, sed -n, git -C … show/log): ${CODE} (vetva rel-0.69 po zlúčení prípravnej línie E0′).
Cesty v zadaniach, ktoré ukazujú na ${SP}/zadania69/<súbor>.md, nechaj tak – pracovné kópie sa po kontrole presunú tam.
DÔLEŽITÉ: nenapíš správu bez volania nástroja, kým nie si úplne hotový – správa bez nástroja ukončí tvoju prácu. Nič necommituj, nič nepushuj, mimo ${DIR} nič nemeň.`

const RULES = `Pravidlá redakcie:
1. Každú položku rozhodnutí, ktorá sa týka tvojich súborov, zapracuj NA MIESTO, kam vecne patrí (bod zadania, ktorý tú vec rieši), nie ako dodatok na konci. Položka sa môže týkať viacerých súborov – rob svoju časť a vo výsledku napíš, čo ostáva druhému redaktorovi.
2. Píš ako okolie: slovensky, tykanie, vecne, krátke vety, úvodzovky „…", riadok do 120 znakov, rovnaké značenie odkazov na kód (\`MA:123\`). V zadaní NEPÍŠ, že ide o zmenu po oponentúre ani čísla nálezov – zadanie má byť čisté znenie pre programátora, ktorý oponentúru nevidel. Na rozhodnutia odkazuj číslom (A31…), ako to robí okolie.
3. Minimálne zásahy: nemeň nič, čo rozhodnutia nežiadajú; nič nevypúšťaj; NEPREČÍSLUJ body (na čísla bodov odkazujú iné zadania) – nový bod pridaj ako odrážku do existujúceho bodu alebo na koniec zoznamu s ďalším číslom.
4. Kde rozhodnutie mení vec, ktorá sa opakuje (súhrn „Čo uvidí používateľ", tabuľka, dodatok, Testy, Overenie, Výsledok, zoznam „NESIAHAJ"), uprav všetky výskyty vo svojich súboroch, aby si dve miesta neodporovali.
5. Tvrdenia o kóde, ktoré do zadania pridávaš (meno funkcie, súbor, id, kľúč textu), si over v kóde. Čísla riadkov v zadaniach sú zo stromu 796bd5fdc; nové čísla riadkov píš tak, ako ich uvádza rozhodnutie alebo nález (rovnaký strom), a vždy s menom funkcie.
6. Kde je rozhodnutie v rozpore s iným miestom zadania alebo s kódom, nevymýšľaj: zapracuj rozhodnutie, rozpor napíš do questions.
7. Na konci si každý svoj súbor prečítaj celý ešte raz očami programátora, ktorý dostane len zadanie: je jasné, čo má urobiť, čo nesmie a ako to overí? Neodporujú si dve miesta?`
const RESULT_ITEMS = `Vo výsledku uveď KAŽDÚ položku rozhodnutí z oddielov tohto kola (id = označenie položky, napr. „A31", „uplnost-audit-3", „fakty-kod-7") so stavom a miestom (súbor + bod).`

const editors = [
  {
    key: 'e2a',
    files: 'e2a-1.md, e2a-2.md, e2a-3.md, SPOLOCNE.md, rozhodnutia-ui.md',
    extra: `Do rozhodnutia-ui.md zapíš rozhodnutia z oddielu A súboru rozhodnutí (nové čísla A31 a ďalšie ako nové riadky tabuľky v oddiele „Rozhodnutia pri písaní zadaní", v štýle a hustote existujúcich riadkov; opravy a spresnenia starších rozhodnutí urob priamo v ich riadku). Iné oddiely rozhodnutia-ui.md nemeň. Do SPOLOCNE.md patria len veci, ktoré platia pre obe línie. Zadania e1a-*.md NEUPRAVUJ (súbežne ich upravuje druhý redaktor) – čítaj ich len pre súlad.`,
  },
  {
    key: 'e1a',
    files: 'e1a-1.md, e1a-2.md, e1a-3.md',
    extra: `Zadania e2a-*.md, SPOLOCNE.md a rozhodnutia-ui.md NEUPRAVUJ (súbežne ich upravuje druhý redaktor, ktorý do rozhodnutia-ui.md zapíše nové rozhodnutia z oddielu A) – čítaj ich len pre súlad; na nové rozhodnutia odkazuj číslom z oddielu A súboru rozhodnutí. Dodatok „kam ide každý vstup" na konci e1a-1.md udržuj v súlade s textom bodov.`,
  },
]

phase('Zapracovanie')
const edits = await parallel(editors.map(e => () => agent(
  `Si redaktor zadaní pre programátorov. ${COMMON}

Tvoje súbory (upravuj LEN tieto pracovné kópie): ${e.files}.
${e.extra}
${ROUND > 1 ? 'Toto je DRUHÉ kolo: pracovné kópie už obsahujú zapracované skoršie oddiely rozhodnutí. Zapracuj len oddiely tohto kola; kde nový oddiel mení alebo ruší niečo zo skoršieho kola, uprav to miesto (neprilepuj druhú, odporujúcu si vetu).' : 'Posledné dva pohľady oponentúry a overenie nálezov ešte bežia – prídu v druhom kole, nerieš ich.'}

Postup: prečítaj celé rozhodnutia (oddiely tohto kola), celé svoje súbory, k položkám podrobnosti v nálezoch oponentov, pre súlad ostatné zadania. Potom uprav.
${RULES}
${RESULT_ITEMS}`,
  { label: `redaktor:${e.key}:kolo${ROUND}`, phase: 'Zapracovanie', schema: EDIT, model: 'claude-opus-5-5', effort: 'high' }
)))

const short = (o, n) => JSON.stringify(o || {}).slice(0, n)

phase('Kontrola')
const check = await agent(
  `Si nezávislý kontrolór zadaní pre programátorov. ${COMMON}

Dvaja redaktori práve zapracovali rozhodnutia vedúceho (oddiely tohto kola) do pracovných kópií. Ty NIČ NEUPRAVUJ, len kontroluj:
1. ÚPLNOSŤ: pre KAŽDÚ položku rozhodnutí z oddielov tohto kola nájdi miesto v zadaniach, kde je zapracovaná. Medzera = položka chýba, je zapracovaná len čiastočne, nepresne, na mieste, kde ju programátor príslušného kroku neuvidí, alebo len v jednom z viacerých súborov, ktorých sa týka.
2. ROZDIEL: prečítaj \`diff -u ${ORIG}/<súbor> ${DIR}/<súbor>\` pre všetkých osem súborov. Nič nesúvisiace sa nesmelo zmeniť ani stratiť; body sa nesmeli prečíslovať; v zadaniach nesmie byť zmienka o oponentúre ani čísla nálezov.
3. SÚLAD: tá istá vec má vo všetkých zadaniach, v SPOLOCNE.md a v rozhodnutia-ui.md rovnaké meno, rovnakého vykonávateľa (línia a krok) a neodporujúce si znenie. Dodatok na konci e1a-1.md sedí s bodmi. Každé číslo rozhodnutia, na ktoré zadanie odkazuje (A31…), v rozhodnutia-ui.md existuje a hovorí to isté.
4. FAKTY: mená funkcií, súborov, id a kľúčov, ktoré úpravy pridali, over v kóde ${CODE}.
5. VYKONATEĽNOSŤ: krok nesmie žiadať niečo, čo na jeho vetve neexistuje (E1a kroky 1–2 bežia bez kódu E2a; E2a nesmie siahať na súbory E1a a naopak – pozri odseky „NESIAHAJ"); overenie kroku pokrýva to, čo krok mení.
Každá medzera: súbor, druh, čo je zle (s citátom) a presné znenie opravy. Nehlás štýl ani vkus. Verdikt „ok" len keď nie je žiadna medzera.
Čo ohlásili redaktori (neber ako dôkaz, over si to):
${short(edits, 16000)}`,
  { label: `kontrola-zapracovania:kolo${ROUND}`, phase: 'Kontrola', schema: CHECK, model: 'claude-opus-5-5', effort: 'high' }
)

phase('Doladenie')
let fix = null
if (check && check.gaps && check.gaps.length) {
  fix = await agent(
    `Si redaktor zadaní pre programátorov. ${COMMON}

Rozhodnutia vedúceho už dvaja redaktori zapracovali a nezávislý kontrolór našiel medzery (JSON nižšie). Každú si over (v rozhodnutiach, v zadaní, v kóde) a platné oprav vo VŠETKÝCH dotknutých pracovných kópiách (smieš upravovať všetkých osem súborov). Neplatnú medzeru neopravuj a napíš prečo. Drž pravidlá redakcie.
${RULES}
Vo výsledku uveď KAŽDÚ medzeru (id = jej poradie a označenie položky) so stavom a miestom opravy.
Medzery:
${short(check, 20000)}`,
    { label: `doladenie:kolo${ROUND}`, phase: 'Doladenie', schema: EDIT, model: 'claude-opus-5-5', effort: 'high' }
  )
} else {
  log(`Kontrola zapracovania (kolo ${ROUND}): ${check ? check.verdict : 'bez výsledku'}`)
}

return { round: ROUND, edits, check, fix }
