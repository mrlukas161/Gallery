export const meta = {
  name: 'zadania-h2-kolo5',
  description: 'Zadania SigLIP 2: zapracovať rozhodnutia R64–R66 (tri nálezy kontroly štvrtého kola), potom nezávisle overiť',
  phases: [
    { title: 'Dopracovanie', detail: 'redaktor zapracuje R64–R66' },
    { title: 'Kontrola', detail: 'nezávislá kontrola' },
  ],
}

// args: { findings: [...nálezy poslednej kontroly (môže byť prázdne)], note?: string }
const SP = '<scratchpad>'
const D = SP + '/diag/siglip2'
const Z = SP + '/zadaniaH2'
const TREE = SP + '/wt69/rel'
const OPUS = 'claude-opus-5-5'
const A = args || {}
const OPEN = A.findings || []
const NOTE = A.note ? `\nPoznámka vedúceho: ${A.note}` : ''
const ALL = `${Z}/SPOLOCNE.md, ${Z}/h2-1.md, ${Z}/h2-2.md, ${Z}/h2-3.md, ${Z}/h2-4.md, ${Z}/h2-5.md, ${Z}/h2-6.md, ${Z}/h2-7.md`

const COMMON = `Projekt: Android appka „Galéria+" (Kotlin, fork Fossify Gallery, repo mrlukas161/Gallery). Appka sa tu nedá vyskúšať na telefóne. V appke sú nenahraditeľné dáta (people.db, faces.db, extras.db, family.db – pomenované tváre): žiadna zmena ich Room entít ani verzií.
Línia H2 nahrádza model hľadania predmetov (dnes CLIP ViT-B/32) presnejším, ktorý rozumie slovenčine (SigLIP 2 B/16, 3 súbory spolu 285 MB, sťahujú sa mimo APK). Jadro línie (kroky H2-1 až H2-7) sa bude programovať na vetve h2-siglip2 a je vypnuté jedným prepínačom v kóde; UI (H2-8) príde neskôr. Teraz sa NEPROGRAMUJE – dolaďujú sa len texty zadaní, podľa ktorých budú programátori (iné modely, bez tohto kontextu) pracovať. Čo v zadaní nie je, to programátor nevie.
Texty zadaní: ${ALL} a zmluva mien s návrhom ${Z}/navrh-v2.md (časti A.* mená a správanie, B.* stavy, F.* testy, G.* čo patrí do H2-8; na konci oddiel „Zmeny po kontrole zadaní" s pododdielom „Tretie kolo (8. 12. 2026)" a zoznamom „Otvorené pre vedúceho").
Záväzné rozhodnutia vedúceho: ${D}/rozhodnutia-veduceho.md (R1–R66). Kapitoly 11–13 (R57–R66) prečítaj celé; kapitola 13 (R64–R66 a spresnenie R65) je nová a v zadaniach ešte nie je. Kapitoly 1–10 už v zadaniach sú – čítaj z nich len to, na čo narazíš. Pri rozpore platí NOVŠIE rozhodnutie pred starším a rozhodnutie vedúceho pred návrhom opravy v náleze.
Kód na čítanie (NIČ v ňom nemeň): ${TREE} = vetva rel-0.69 @ 6cde62900. V textoch odkazuj na SÚBOR a MENO FUNKCIE, číslo riadku len ako pomôcku.
Pravidlá písania: po slovensky, vecne, krátke vety, žiadne vymyslené fakty. Čo si neoveril v kóde, označ „neoverené". Riadky mimo tabuliek a blokov kódu najviac 120 znakov. Meníš len súbory v ${Z}. V /home/user/gallery ani v ${SP}/wt69/* nič nemeň, nič necommituj, nič nepushuj, nespúšťaj gradle.${NOTE}`

const DOC = {
  type: 'object',
  properties: {
    files: { type: 'array', items: { type: 'string' } },
    summary: { type: 'string' },
    applied: { type: 'array', items: { type: 'object', properties: {
      item: { type: 'string' }, where: { type: 'string' }, note: { type: 'string' },
    }, required: ['item', 'where'] } },
    decisions_needed: { type: 'array', items: { type: 'string' } },
    not_verified: { type: 'array', items: { type: 'string' } },
  },
  required: ['files', 'summary', 'applied'],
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

const MUST = `Čo má byť v textoch po tomto kole (kapitola 13 rozhodnutí; úplné znenie troch nálezov kontroly štvrtého kola je v ${D}/kontrola-kolo4.json):
 a) R64 – \`SearchIndexDatabase.getInstance\` lieči len OTVORENÚ inštanciu: podmienka \`uložená.isOpen && !súbor.exists()\` (v rýchlej ceste aj pod zámkom, ak má funkcia obe). Čerstvá, ešte neotvorená inštancia sa vracia bez zmeny. Rovnaké znenie v h2-2 bod 3, h2-4 bod 1, zmluve A.6 a B.6. Room test \`T/ui/H2SearchIndexHealRoomTest.kt\` má výslovne rozpísané prípady: (2a) dve \`getInstance\` po sebe BEZ dotazu → ten istý objekt (\`===\`) a prvá inštancia nie je zavretá, hoci súbor ešte neexistuje; (2b) po zápise (napr. \`putMeta\`) bez zmazania → ten istý objekt; (3) po dotaze a \`context.deleteDatabase\` pod otvorenou inštanciou → INÝ objekt, zápis a čítanie fungujú, súbor existuje. Veta pre programátora: ak sa \`isOpen\` v teste správa inak, test neoslabuj a nahlás to; náhradné riešenie je vlastný príznak nastavený v \`RoomDatabase.Callback.onOpen\` a zrušený pri zatvorení. Do „overené“ možno uviesť: Room 2.8.4, \`isOpen\` = \`supportDatabase?.isOpen ?: false\`, \`supportDatabase\` sa nastaví až pri otvorení.
 b) R65 (so spresnením na konci kapitoly 13) – počas návratu služba úlohy hľadania nespúšťa: v \`runClip\`, \`runClipMl\` a \`runClipUpgrade\` (a v každej ďalšej vstupnej funkcii služby pre úlohu hľadania, ktorú H2-5 zakladá) je \`if (SearchTransition.cancelling) { next(); return }\` prvá vec vo vetve \`if (SearchModelSpec.ENABLED)\`, pred \`SearchTransition.current\`; bez hlásenia chyby a bez oznámenia. V \`autoTasks\` sa pri \`cancelling\` (tiež len vo vetve \`ENABLED\`) celá časť hľadania preskočí – žiadna úloha hľadania a žiadne siahnutie na \`ClipDatabase\`, \`ClipModels\`, \`ClipMlModels\`. Mimo vetvy \`ENABLED\` sa nič nepridáva. Statický test (v teste, ktorý už stráži smerovanie služby v H2-5): kontrola \`cancelling\` stojí v týchto funkciách pred \`SearchTransition.current\`, \`ClipIndexer.index(\`, \`ClipMlModels.download(\`, \`modelDownloadOk(\`, v \`autoTasks\` pred \`ClipDatabase.getInstance(\`. Riziko do h2-5: úloha preskočená v okne návratu (sekundy) sa spustí pri ďalšom behu. Veta v Cieli h2-5 o N1 tým platí aj počas návratu – over jej znenie.
 c) R66 – h2-5 bod 2 krok 4: \`STOPPED\` zo sťahovania (\`ensure\`) je zastavenie, nie chyba: \`count = 0\`, \`error\` ostane \`null\`, koniec cez jediné spätné volanie za \`finally\` (\`onDone(0)\`), krok 12 sa nevolá. Veta „služba ho podľa \`run.gen\` nehlási ako chybu“ zmizne. Statický test v \`SearchIndexerRulesTest\`: vetva \`STOPPED\` kroku 4 neobsahuje \`error =\`. To isté v zmluve A.11 a F.5. Ak text \`q1_stopped\` po tejto zmene nemá iné použitie, napíš to do decisions_needed (reťazec nemaž naslepo).
 d) Odkazy „R1–R63 (vrátane kap. 10–12)“ → „R1–R66 (vrátane kap. 10–13)“. V navrh-v2.md: zoznam „Otvorené pre vedúceho po štvrtom kole“ nahradiť vetou, že obe veci uzavreli R64 a R65 (a tretí nález kontroly R66), a do oddielu „Zmeny po kontrole zadaní“ doplniť pododdiel „Piate kolo (8. 12. 2026)“ (položka → čo sa kde zmenilo).`

phase('Dopracovanie')
const fix = await agent(`Si vedúci technický redaktor zadaní. ${COMMON}

ÚLOHA: zapracuj rozhodnutia R64–R66 (a prípadné ďalšie nálezy v JSON nižšie; môže byť prázdny) do textov tak, aby zadania krokov, SPOLOCNE.md a zmluva v navrh-v2.md hovorili to isté.
${MUST}

Postup:
 1. Prečítaj kapitoly 11–13 rozhodnutí, ${D}/kontrola-kolo4.json a dotknuté miesta textov (hľadaj podľa obsahu, čísla riadkov sa posúvajú). Je to MALÉ kolo: nemeň nič, čo s R64–R66 nesúvisí.
 2. Každú zmenu urob na VŠETKÝCH miestach, kde sa vec spomína (zadanie kroku, SPOLOCNE.md, zmluva A.*, B.*, zoznam testov F.*, G.2). Po úprave si grepom over, že nikde neostalo staré znenie.
 3. Test, ktorý zadanie pomenuje, musí mať v tom istom kroku aj súbor a miesto, kde vznikne. Krok, ktorý niečo používa, to musí mať od skoršieho kroku alebo si to zakladá sám.
 4. Nález poslednej kontroly si najprv over v texte. Platný oprav, neplatný neopravuj a napíš dôvod.
 5. Ak niečo nejde zapracovať bez rozporu s iným rozhodnutím alebo s kódom, nezapracuj to potichu inak – napíš to do decisions_needed s dôkazom.
Vráť: files (zmenené súbory), summary (krátko), applied (pre R64, R65, R66 a pre každý ďalší nález jedna položka: item, where = súbor a oddiel, note), decisions_needed, not_verified.
Zvyšné nálezy poslednej kontroly:
${short(OPEN, 24000)}`,
  { label: 'dopracovanie:kolo5', phase: 'Dopracovanie', schema: DOC, model: OPUS, effort: 'high' })

phase('Kontrola')
const check = await agent(`Si nezávislý oponent zadaní. ${COMMON}

ÚLOHA: redaktor mal do textov zapracovať rozhodnutia R64–R66 (tri nálezy kontroly štvrtého kola). Je to MALÉ kolo – over len toto a to, čo sa tým mohlo rozbiť; staršie rozhodnutia už prešli štyrmi kontrolami. Jeho správa je nižšie – ber ju ako tvrdenie, nie ako dôkaz. Over v samotných textoch:
 1. R64, R65 a R66 sú naozaj zapracované (nie len spomenuté v zozname zmien) a na VŠETKÝCH miestach rovnako: zadanie kroku, SPOLOCNE.md, zmluva A.*, B.*, testy F.*, G.2.
${MUST}
 2. Úpravy nevytvorili nový rozpor: podpisy a mená sú všade rovnaké; test pomenovaný v zadaní má krok, súbor a miesto vzniku; krok nepoužíva nič, čo vznikne až neskôr (\`SearchTransition.cancelling\` zakladá H2-4 a služba ho číta v H2-5). Prečítaj \`getInstance\` v h2-2 a h2-4, smerovanie služby (bod 8) a krok 4 behu v h2-5 ako programátor, ktorý nič iné nevie. Over v ${TREE}, že funkcie služby, ktoré texty menujú (\`runClip\`, \`runClipMl\`, \`autoTasks\`), existujú, a že \`runClipUpgrade\` je buď v kóde, alebo ju zakladá niektorý krok H2.
 3. Kde sa texty v tomto kole odvolávajú na dnešný kód, over to v ${TREE}.
 4. Zmeraj pythonom všetky súbory v ${Z}: riadky mimo tabuliek a blokov kódu dlhšie ako 125 znakov; zastarané odkazy („R1–R60", „R1–R63" mimo historických tabuliek), vety „otvorené pre vedúceho" k veciam, ktoré R64–R66 uzavreli, a značky TODO/FIXME/TBD.
Hlás LEN to, čo ešte treba upraviť pred programovaním (P1 = programátor by spravil chybu s následkom pre dáta alebo správanie, P2 = rozpor alebo medzera, ktorá vedie k chybe alebo k hádaniu, P3 = drobnosť). Verdikt „ok" daj, ak neostal žiadny P1 ani P2. Nič v súboroch nemeň.
Zvyšné nálezy poslednej kontroly, ktoré mal redaktor tiež vyriešiť:
${short(OPEN.map(f => ({ s: f.severity, f: f.file, p: f.problem })), 8000)}
Správa redaktora:
${short(fix, 14000)}`,
  { label: 'kontrola:kolo5', phase: 'Kontrola', schema: CHECK, model: OPUS, effort: 'high' })

log(`Kontrola piateho kola: ${check ? check.verdict : 'bez výsledku'}, nálezov ${check && check.findings ? check.findings.length : 0}`)
return { fix, check }
