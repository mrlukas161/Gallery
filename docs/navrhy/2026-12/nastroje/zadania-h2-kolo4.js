export const meta = {
  name: 'zadania-h2-kolo4',
  description: 'Zadania SigLIP 2: zapracovať rozhodnutia R61–R63 a zvyšné nálezy poslednej kontroly, potom nezávisle overiť',
  phases: [
    { title: 'Dopracovanie', detail: 'redaktor zapracuje R61–R63 a zvyšné nálezy' },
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
Záväzné rozhodnutia vedúceho: ${D}/rozhodnutia-veduceho.md (R1–R63). Kapitoly 8–12 (R40–R63) prečítaj celé; kapitola 12 (R61–R63) je nová a v zadaniach ešte nie je. Pri rozpore platí NOVŠIE rozhodnutie pred starším a rozhodnutie vedúceho pred návrhom opravy v náleze.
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

const MUST = `Čo má byť v textoch po tomto kole (kapitola 12 rozhodnutí):
 a) R61 – \`ClipMlModels.download\` (h2-6 a zmluva A.10): \`busy = false\` tesne PRED každým volaním \`onDone\`/\`onError\` a ešte raz vo \`finally\`; poradie spätných volaní a \`isRunning\` ostáva ako v 0.69 (R51). Všeobecné znenie R57 všade, kde sa cituje: „\`busy = false\` najneskôr tesne pred spätným volaním; kde kód volá spätné volanie až za \`finally\`, stačí \`finally\`". Statický test: pred každým \`onDone(\`/\`onError(\` v \`download\` stojí \`busy = false\`. Formulácie „potvrdiť ako nové R" a „otvorené pre vedúceho" k tejto veci zmiznú (uzavrel R61).
 b) R62 – dve poistky proti súbehu čítania stavu s návratom:
    (1) \`SearchTransition.current\` (zakladá H2-4): hneď za kontrolou \`ENABLED\` stojí \`if (cancelling)\` → vráti tú istú snímku ako pri vypnutom prepínači (stav OLD podľa B.2 pravidlo 0), bez akéhokoľvek čítania (\`LoadGuard\`, \`readInputs\`, \`existsOnDisk\`, \`getInstance\`) a bez uloženia do pamäte. POZOR na poradie krokov: príznak \`SearchTransition.cancelling\` podľa doterajších textov zakladá H2-5 a nastavuje ho H2-6. Keďže ho teraz číta už \`current\` z H2-4, over, ktorý krok ho má založiť, aby žiadny krok nepoužíval nič, čo vznikne až neskôr (najjednoduchšie: pole \`@Volatile internal var cancelling = false\` založí už H2-4 spolu s \`current\`; H2-5 ho číta v \`index\`, H2-6 ho nastavuje v \`cancelNow\`). Uprav všetky miesta, ktoré hovoria, kto príznak zakladá.
    (2) \`SearchIndexDatabase.getInstance\` (krok, ktorý databázu zakladá) sa lieči sama: ak má uloženú inštanciu a súbor databázy na disku neexistuje, inštanciu zavrie, zabudne a vytvorí novú (pod tým istým zámkom, pod ktorým inštanciu vytvára).
    Druhé \`closeAndForget\` v \`cancelNow\` sa NEPRIDÁVA. Zvyškové riziko (čítanie, ktoré prešlo kontrolou príznaku tesne pred začiatkom návratu, vytvorí po zmazaní prázdnu \`search.db\`) zapísať ako známe a prijaté: prázdna databáza nemá \`ACTIVE\` ani iné značky a stav vyjde rovnako ako bez súboru. Test R41/R58 „po návrate \`search.db\` neexistuje" tým ostáva platný (v teste žiadne súbežné čítanie nebeží).
    Testy: statický (v \`current\` stojí kontrola \`cancelling\` pred \`LoadGuard.evaluate(\` aj \`readInputs(\`), tabuľkový alebo jednotkový (snímka pri \`cancelling\` = snímka pri \`!ENABLED\` a nič sa neuloží do pamäte), Room test v \`T/ui/\` (súbor zmazaný pod otvorenou inštanciou cez \`context.deleteDatabase\` bez \`closeAndForget\` → ďalšie \`getInstance\` vráti novú inštanciu, zápis a čítanie fungujú, súbor existuje). Každý test má krok, súbor a miesto vzniku. Veta „známy súbeh, nerieš, uveď v not_verified" z h2-6 zmizne; v „Otvorené pre vedúceho" uviesť, že vec uzavrel R62.
 c) R63 – hranica R49/R52 sa počíta zo \`s.state\` z kroku 3 a \`s\` sa po stiahnutí nečíta znova (zapísaný zámer platí). Ručný beh, ktorý nový model práve stiahol, spracuje celú knižnicu aj mimo nabíjania. Do G.2: H2-8 túto výnimku povie pravdivo („po stiahnutí sa hneď spracuje celá knižnica; ak beh zastavíš, staršie fotky sa dokončia pri nabíjaní"). V h2-5 a zmluve nahradiť „treba potvrdiť" odkazom na R63.
 d) Odkazy „R1–R60" → „R1–R63 (vrátane kap. 10–12)". Do pododdielu „Tretie kolo (8. 12. 2026)" v navrh-v2.md doplniť R61–R63 (položka → čo sa kde zmenilo) a zoznam „Otvorené pre vedúceho" nechať len s tým, čo je naozaj otvorené (ak nič, napísať „nič").`

phase('Dopracovanie')
const fix = await agent(`Si vedúci technický redaktor zadaní. ${COMMON}

ÚLOHA: zapracuj rozhodnutia R61–R63 a zvyšné nálezy poslednej kontroly (JSON nižšie; môže byť prázdny) do textov tak, aby zadania krokov, SPOLOCNE.md a zmluva v navrh-v2.md hovorili to isté.
${MUST}

Postup:
 1. Prečítaj kapitoly 8–12 rozhodnutí a dotknuté miesta textov (hľadaj podľa obsahu, čísla riadkov sa posúvajú).
 2. Každú zmenu urob na VŠETKÝCH miestach, kde sa vec spomína (zadanie kroku, SPOLOCNE.md, zmluva A.*, B.*, zoznam testov F.*, G.2). Po úprave si grepom over, že nikde neostalo staré znenie.
 3. Test, ktorý zadanie pomenuje, musí mať v tom istom kroku aj súbor a miesto, kde vznikne. Krok, ktorý niečo používa, to musí mať od skoršieho kroku alebo si to zakladá sám.
 4. Nález poslednej kontroly si najprv over v texte. Platný oprav, neplatný neopravuj a napíš dôvod.
 5. Ak niečo nejde zapracovať bez rozporu s iným rozhodnutím alebo s kódom, nezapracuj to potichu inak – napíš to do decisions_needed s dôkazom.
Vráť: files (zmenené súbory), summary (krátko), applied (pre R61, R62, R63 a pre každý nález jedna položka: item, where = súbor a oddiel, note), decisions_needed, not_verified.
Zvyšné nálezy poslednej kontroly:
${short(OPEN, 24000)}`,
  { label: 'dopracovanie:kolo4', phase: 'Dopracovanie', schema: DOC, model: OPUS, effort: 'high' })

phase('Kontrola')
const check = await agent(`Si nezávislý oponent zadaní. ${COMMON}

ÚLOHA: redaktor mal do textov zapracovať rozhodnutia R61–R63 a zvyšné nálezy poslednej kontroly. Jeho správa je nižšie – ber ju ako tvrdenie, nie ako dôkaz. Over v samotných textoch:
 1. R61, R62 a R63 sú naozaj zapracované (nie len spomenuté v zozname zmien) a na VŠETKÝCH miestach rovnako: zadanie kroku, SPOLOCNE.md, zmluva A.*, B.*, testy F.*, G.2.
${MUST}
 2. Úpravy nevytvorili nový rozpor: poradie krokov (kto zakladá \`cancelling\`, \`SearchIndexDatabase.getInstance\`, \`current\`), podpisy a mená sú všade rovnaké; test pomenovaný v zadaní má krok, súbor a miesto vzniku; krok nepoužíva nič, čo vznikne až neskôr. Prečítaj celé \`current\` v h2-4, \`index\` v h2-5 a \`cancelNow\` v h2-6 ako programátor, ktorý nič iné nevie.
 3. Kde sa texty v tomto kole odvolávajú na dnešný kód, over to v ${TREE}.
 4. Zmeraj pythonom všetky súbory v ${Z}: riadky mimo tabuliek a blokov kódu dlhšie ako 125 znakov; zastarané odkazy („R1–R51", „R1–R60"), vety „otvorené pre vedúceho" k veciam, ktoré R61–R63 uzavreli, a značky TODO/FIXME/TBD.
Hlás LEN to, čo ešte treba upraviť pred programovaním (P1 = programátor by spravil chybu s následkom pre dáta alebo správanie, P2 = rozpor alebo medzera, ktorá vedie k chybe alebo k hádaniu, P3 = drobnosť). Verdikt „ok" daj, ak neostal žiadny P1 ani P2. Nič v súboroch nemeň.
Zvyšné nálezy poslednej kontroly, ktoré mal redaktor tiež vyriešiť:
${short(OPEN.map(f => ({ s: f.severity, f: f.file, p: f.problem })), 8000)}
Správa redaktora:
${short(fix, 14000)}`,
  { label: 'kontrola:kolo4', phase: 'Kontrola', schema: CHECK, model: OPUS, effort: 'high' })

log(`Kontrola štvrtého kola: ${check ? check.verdict : 'bez výsledku'}, nálezov ${check && check.findings ? check.findings.length : 0}`)
return { fix, check }
