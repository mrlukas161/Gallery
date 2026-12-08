export const meta = {
  name: 'zadania-tvare-kolo2',
  description: 'Zadania línie „tváre a zámky": zapracovať rozhodnutia vedúceho T1–T30 a zvyšné nálezy poslednej kontroly, potom nezávisle overiť',
  phases: [
    { title: 'Dopracovanie', detail: 'redaktor zapracuje T1–T30 a zvyšné nálezy' },
    { title: 'Kontrola', detail: 'nezávislá kontrola' },
  ],
}

// args: { findings: [...nálezy poslednej kontroly (môže byť prázdne)], note?: string }
const SP = '<scratchpad>'
const D = SP + '/diag/tvare-zamok'
const DZ = SP + '/diag/zamok-podpriecinky'
const Z = SP + '/zadaniaTvare'
const TREE = SP + '/wt69/rel'
const OPUS = 'claude-opus-5-5'
const A = args || {}
const OPEN = A.findings || []
const NOTE = A.note ? `\nPoznámka vedúceho: ${A.note}` : ''
const ALL = `${Z}/zmluva.md, ${Z}/SPOLOCNE.md, ${Z}/tvare-1.md, ${Z}/tvare-2.md, ${Z}/tvare-3.md, ${Z}/tvare-4.md, ${Z}/tvare-5.md, ${Z}/tvare-6.md, ${Z}/tvare-7.md, ${Z}/tvare-8.md`

const COMMON = `Projekt: Android appka „Galéria+" (Kotlin, fork Fossify Gallery, repo mrlukas161/Gallery). Appka sa tu nedá vyskúšať na telefóne. V appke sú nenahraditeľné dáta (people.db, faces.db, extras.db, family.db – pomenované tváre): žiadna zmena Room entít, stĺpcov ani verzií týchto databáz; \`git status --short app/schemas\` musí ostať prázdny.
Línia „tváre a zámky": úlohy spracovania tvárí (preklopenie presunutých fotiek, dopočítanie kľúčov, „Prepracovať tváre", fronta po otočení, denná oprava odtlačkov, dopĺňanie údajov, prepočet odtlačkov na v2) a mená z prepojeného telefónu dnes čítajú aj súbory v zamknutých a vylúčených priečinkoch. Línia to odstráni tak, aby sa pritom nestratilo žiadne meno a aby sa osoba, ktorá je celá v zamknutom priečinku, neukázala. Teraz sa NEPROGRAMUJE – dolaďujú sa len texty zadaní, podľa ktorých budú programátori (iné modely, bez tohto kontextu) pracovať doslova. Čo v zadaní nie je, to programátor nevie.
Texty zadaní: ${ALL} (podklady nad kódom: ${Z}/mapa-presuny.md, ${Z}/mapa-mena.md).
ZÁVÄZNÉ rozhodnutia vedúceho: ${D}/rozhodnutia-veduceho.md. Prečítaj celé; oddiely 9 (P1–P7), 10 (O1–O10) a 11 (T1–T30) sú najnovšie. Oddiel 11 je NOVÝ a v zadaniach ešte nie je. Pri rozpore platí NOVŠIE rozhodnutie pred starším (T pred O, O pred P, P pred R) a rozhodnutie vedúceho pred návrhom opravy v náleze.
Susedná línia „zámok" (len kvôli koordinácii, D10 a D16): ${DZ}/rozhodnutia-veduceho.md.
Kód na čítanie (NIČ v ňom nemeň): ${TREE} = vetva rel-0.69 @ 6cde62900 (sú v nej zlúčené línie E0′ a E2a; línia E1a – štyri karty – pribudne pred vydaním 0.69.0 a balíky faces/ a family/ nemení). V textoch odkazuj na SÚBOR a MENO FUNKCIE, číslo riadku len ako pomôcku.
Spoločné pravidlá projektu: ${SP}/zadania69/SPOLOCNE.md – platia aj pre túto líniu, ak zadanie nepovie inak.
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

const MUST = `Čo má byť v textoch po tomto kole – celý oddiel 11 rozhodnutí (T1–T30). Najľahšie sa pokazia tieto body, over ich zvlášť:
 a) T13 – JEDNO pravidlo priebehu pre kroky 4, 5 a 7: \`ScopeWork.shownDone(done, total, inScope)\` = \`done * total / inScope\` orezané do \`0..total\` (pri \`inScope == 0\` → \`total\`). Nikde nesmie ostať doslovné O8 ani M7 („položky mimo rozsahu sa pripočítajú k hotovým") – ani v kroku 7 (\`progressOf\`, súhrn v Nastaveniach), ani v zmluve. Test: zamknutie priečinka s K nehotovými položkami nezmení zobrazené číslo o K.
 b) T12 – \`RelinkPlanner.movesInto\` vráti pár len keď cieľ pred presunom NEEXISTOVAL, je v dávke jedinečný (porovnanie bez ohľadu na veľkosť písmen) a po presune existuje s \`length == sizeBefore\`. Pri kolízii sa nenasleduje žiadny z kolidujúcich párov. Tri testy (rovnaké mená z rôznych priečinkov; mená líšiace sa len veľkosťou písmen; cieľ existoval).
 c) T7 – prenos riadku \`content_keys\` pri \`Carry\`: platnosť sa overuje voči ZDROJU. \`MoveFacts\` má \`sizeBefore\` aj \`mtimeBefore\`. (a) presun s nameranými údajmi: \`row.size == sizeBefore && row.mtime == mtimeBefore\` a nový súbor má \`length == sizeBefore\`; (b) vlastné premenovanie bez merania: \`row.size == nový.length && row.mtime == nový.lastModified\`. Prenesený riadok dostane \`size\` a \`mtime\` NOVÉHO súboru; \`content_key\` a \`computed_at\` ostávajú. Tabuľkový test čistej funkcie vrátane prípadu „karta so zaokrúhleným časom cieľa pri platnom zdroji → prenesie".
 d) T2 – kroky 2 a 3 sa nikdy nezlučujú ani nevydávajú oddelene; línia sa zlučuje len celá. SPOLOCNE.md to má ako pravidlo línie a krok 2 uvádza medzistav vo výsledku.
 e) T10 – krok 2: \`FaceRelinker.transferAssignments\` vracia \`Boolean\`; pri \`false\` vráti \`relinkOne\` \`Outcome.SKIPPED\`. Over v ${TREE}/app/src/main/kotlin/org/fossify/gallery/faces/FaceRelinker.kt, ako sa dnes volá a čo vracia, a zadanie napíš presne podľa kódu. Test.
 f) T14 – \`metaDecision\`: rovnaký text → \`NOTHING\`; počet stúpol (aj pri \`null\` alebo neplatnom uloženom texte) → \`STORE_SKIPPED\`; inak → \`RUN\`. Zložená zmena je známe obmedzenie.
 g) T16 – obnova rozsahu po dávkach (\`RESCOPE_EVERY\`, tá istá konštanta) v krokoch 4, 5 a 7, s testom pre každý beh.
 h) T20, T29 – testy sú POVINNÉ (nespoľahlivý rozsah v krokoch 4 a 5; „osoba celá v zámku je skrytá" cez \`PeopleIndex.build\` v kroku 7 a test diery R10a v kroku 1).
 i) T1, T30 – SPOLOCNE.md má nový oddiel „Známe obmedzenia línie" (T1, T7, T14, O4) s vetou do zoznamu zmien pri T1; tieto veci NIE sú v \`KNOWN_GAPS\`. Statický test má strop na \`KNOWN_GAPS\`, odmieta \`IndexScope(\` uložený v \`object\`/\`companion\`/na úrovni súboru (T24) a \`SCANNED\` pokrýva vymenované čítačky mimo \`faces/\`.
 j) T4, T5, T14, T27 – \`zmluva.md\` obsahuje každé meno, ktoré zadania používajú, a nehovorí nič, čo zadania menia. Na jej konci je oddiel „Zmeny po kontrole zadaní"; doplň doň pododdiel „Rozhodnutia T1–T30" (položka → čo sa kde zmenilo).
 k) T11 – poradie línií: najprv „zámok", potom „tváre a zámky"; krok 3 ráta s D16 v strome a nič nedomýšľa, ak tam nie je.
 l) T18 – text \`reembed_confirm\` presne podľa rozhodnutia.`

phase('Dopracovanie')
const fix = await agent(`Si vedúci technický redaktor zadaní. ${COMMON}

ÚLOHA: zapracuj oddiel 11 rozhodnutí (T1–T30) a zvyšné nálezy poslednej kontroly (JSON nižšie; môže byť prázdny) do textov tak, aby zadania krokov, SPOLOCNE.md a zmluva hovorili to isté.
${MUST}

Postup:
 1. Prečítaj oddiely 9–11 rozhodnutí celé, potom všetky texty zadaní. Texty už prešli jedným dopracovaním po dvoch kontrolách (oddiel „Zmeny po kontrole zadaní" na konci zmluvy) – časť bodov T v nich preto už môže byť. Pri každom T over stav v texte: ak sedí, nechaj; ak chýba alebo je inak, uprav.
 2. Každú zmenu urob na VŠETKÝCH miestach, kde sa vec spomína (zadanie kroku, SPOLOCNE.md, zmluva, zoznamy testov). Po úprave si grepom over, že nikde neostalo staré znenie.
 3. Test, ktorý zadanie pomenuje, musí mať v tom istom kroku aj súbor a miesto, kde vznikne. Krok, ktorý niečo používa, to musí mať od skoršieho kroku alebo si to zakladá sám (výnimka T2: kroky 2 a 3 tvoria dvojicu).
 4. Kde rozhodnutie T hovorí o dnešnom kóde, over to v ${TREE} a zadanie napíš podľa kódu (mená funkcií, návratové typy, miesta volania).
 5. Nález poslednej kontroly si najprv over v texte. Platný oprav, neplatný neopravuj a napíš dôvod.
 6. Ak niečo nejde zapracovať bez rozporu s iným rozhodnutím alebo s kódom, nezapracuj to potichu inak – napíš to do decisions_needed s dôkazom a v zadaní nechaj platné rozhodnutie.
Vráť: files (zmenené súbory), summary (krátko), applied (pre KAŽDÉ T1–T30 a pre každý nález jedna položka: item, where = súbor a oddiel, note = „už bolo" / „doplnené" / „zmenené"), decisions_needed, not_verified.
Zvyšné nálezy poslednej kontroly:
${short(OPEN, 24000)}`,
  { label: 'dopracovanie:kolo2', phase: 'Dopracovanie', schema: DOC, model: OPUS, effort: 'high' })

phase('Kontrola')
const check = await agent(`Si nezávislý oponent zadaní. ${COMMON}

ÚLOHA: redaktor mal do textov zapracovať oddiel 11 rozhodnutí (T1–T30) a zvyšné nálezy poslednej kontroly. Jeho správa je nižšie – ber ju ako tvrdenie, nie ako dôkaz. Zadania pôjdu programátorom, ktorí ich vykonajú doslova; chyba v zadaní = stratené meno, únik zo zamknutého priečinka alebo čítanie zamknutého súboru, ktoré nikto nevyskúša na telefóne. Over v samotných textoch:
 1. Každé T1–T30 je naozaj zapracované (nie len spomenuté v zozname zmien) a na VŠETKÝCH miestach rovnako: zadanie kroku, SPOLOCNE.md, zmluva, testy.
${MUST}
 2. Úpravy nevytvorili nový rozpor: mená, podpisy a poradie krokov sú všade rovnaké a zhodné so zmluvou; test pomenovaný v zadaní má krok, súbor a miesto vzniku; krok nepoužíva nič, čo vznikne až neskôr (okrem dvojice krokov 2 a 3 podľa T2). Prečítaj kroky 2, 3, 5 a 7 celé ako programátor, ktorý nič iné nevie.
 3. Strata mien a súkromie po úpravách: nájdi postupnosť udalostí (zamknutie, presun v appke, premenovanie priečinka, obnova zo zálohy, operácia z prepojeného telefónu, prepnutie v2, zrušenie zámku, pád uprostred zápisu), po ktorej sa podľa textov meno alebo priradenie stratí, priradí k nesprávnej fotke, alebo úloha otvorí súbor mimo rozsahu, alebo číslo či hlásenie prezradí obsah zámku. Hlás len to, čo vyplýva z textov po tomto kole (nie veci, ktoré oddiel 11 výslovne prijal ako známe obmedzenie: T1, T7, T14, T26).
 4. Kde sa texty odvolávajú na dnešný kód (najmä T5 \`PcBin\`, T10 \`transferAssignments\`/\`relinkOne\`, T17, T22 tabuľka \`peers\`), over to v ${TREE}.
 5. Zmeraj pythonom všetky súbory v ${Z}: riadky mimo tabuliek a blokov kódu dlhšie ako 125 znakov; značky TODO/FIXME/TBD; vety „otvorené pre vedúceho" alebo „treba rozhodnúť" k veciam, ktoré T1–T30 uzavreli.
Hlás LEN to, čo ešte treba upraviť pred programovaním (P1 = programátor by spravil chybu s následkom pre dáta alebo súkromie, P2 = rozpor alebo medzera, ktorá vedie k chybe alebo k hádaniu, P3 = drobnosť). Verdikt „ok" daj, ak neostal žiadny P1 ani P2. Nič v súboroch nemeň.
Zvyšné nálezy poslednej kontroly, ktoré mal redaktor tiež vyriešiť:
${short(OPEN.map(f => ({ s: f.severity, f: f.file, p: f.problem })), 8000)}
Správa redaktora:
${short(fix, 16000)}`,
  { label: 'kontrola:kolo2', phase: 'Kontrola', schema: CHECK, model: OPUS, effort: 'high' })

log(`Kontrola druhého kola: ${check ? check.verdict : 'bez výsledku'}, nálezov ${check && check.findings ? check.findings.length : 0}`)
return { fix, check }
