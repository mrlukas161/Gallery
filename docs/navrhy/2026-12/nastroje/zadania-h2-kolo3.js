export const meta = {
  name: 'zadania-h2-kolo3',
  description: 'Zadania SigLIP 2: zapracovať nálezy tretej kontroly a rozhodnutia R52–R60, potom nezávisle overiť',
  phases: [
    { title: 'Dopracovanie', detail: 'redaktor zapracuje 8 nálezov a rozhodnutia R52–R60' },
    { title: 'Kontrola', detail: 'nezávislá kontrola; pri nálezoch ešte jedno kolo' },
  ],
}

const SP = '<scratchpad>'
const D = SP + '/diag/siglip2'
const Z = SP + '/zadaniaH2'
const TREE = SP + '/wt69/rel'
const OPUS = 'claude-opus-5-5'
const ALL = `${Z}/SPOLOCNE.md, ${Z}/h2-1.md, ${Z}/h2-2.md, ${Z}/h2-3.md, ${Z}/h2-4.md, ${Z}/h2-5.md, ${Z}/h2-6.md, ${Z}/h2-7.md`

const COMMON = `Projekt: Android appka „Galéria+" (Kotlin, fork Fossify Gallery, repo mrlukas161/Gallery). Appka sa tu nedá vyskúšať na telefóne. V appke sú nenahraditeľné dáta (people.db, faces.db, extras.db, family.db – pomenované tváre): žiadna zmena ich Room entít ani verzií.
Línia H2 nahrádza model hľadania predmetov (dnes CLIP ViT-B/32) presnejším, ktorý rozumie slovenčine (SigLIP 2 B/16, 3 súbory spolu 285 MB, sťahujú sa mimo APK). Jadro línie (kroky H2-1 až H2-7) sa bude programovať na vetve h2-siglip2 a je vypnuté jedným prepínačom v kóde; UI (H2-8) príde neskôr. Teraz sa NEPROGRAMUJE – dolaďujú sa len texty zadaní, podľa ktorých budú programátori (iné modely, bez tohto kontextu) pracovať. Čo v zadaní nie je, to programátor nevie.
Texty zadaní: ${ALL} a zmluva mien s návrhom ${Z}/navrh-v2.md (časti A.* mená a správanie, F.* testy, G.* čo patrí do H2-8; na konci oddiel „Zmeny po kontrole zadaní").
Záväzné rozhodnutia vedúceho: ${D}/rozhodnutia-veduceho.md (R1–R60). Kapitoly 8–11 (R40–R60) prečítaj celé. Pri rozpore platí NOVŠIE rozhodnutie pred starším a rozhodnutie vedúceho pred návrhom opravy v náleze.
Nálezy tretej kontroly: ${D}/kontrola-dopracovania.md (8 nálezov: 2× P2, 6× P3; prečítaj celý súbor).
Kód na čítanie (NIČ v ňom nemeň): ${TREE} = vetva rel-0.69 @ 6cde62900. V textoch odkazuj na SÚBOR a MENO FUNKCIE, číslo riadku len ako pomôcku.
Pravidlá písania: po slovensky, vecne, krátke vety, žiadne vymyslené fakty. Čo si neoveril v kóde, označ „neoverené". Riadky mimo tabuliek a blokov kódu najviac 120 znakov. Meníš len súbory v ${Z}. V /home/user/gallery ani v ${SP}/wt69/* nič nemeň, nič necommituj, nič nepushuj, nespúšťaj gradle.`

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

const MUST = `Záväzné spresnenia vedúceho (platia pred návrhom opravy v náleze):
 a) Nález 1 → R60. V h2-5 (SearchIndexer.index) sa zoznam fotiek na spracovanie zistí PRED vytvorením enkodéra. Čistá funkcia \`internal fun needsEncoder(selfCheckOk: Boolean, todo: Int) = !selfCheckOk || todo > 0\`. Samokontrola beží aj pri prázdnom zozname (bez nej by sa nikdy neprepli). Do testov: tabuľkový test \`needsEncoder\` a statický test poradia (zoznam sa v \`index\` počíta pred prvým \`SiglipEncoder(\`). Rovnako upraviť zmluvu v navrh-v2.md.
 b) Nález 2 → R52–R56 (kap. 10). \`clipCutoffSec(mode, state, charging, sinceMs, nowMs)\` s poistkou: nulový, záporný alebo budúci \`sinceMs\` = „teraz" (\`nowMs\`); hranica je \`lastModified\` súboru \`visual.onnx\`, čas fotky \`DATE_ADDED\`; platí aj pre ručný beh mimo nabíjania. Test R49 doplniť o riadky 0 a budúci čas. R53: \`SearchMeta.LOAD_LIMIT_STAMP\`, jeden \`Log.w\` len s kódom, bez ciest a mien súborov; \`clearBroken\` značku maže. R54: \`CancelResult\` (DONE, NOT_ALLOWED, ALREADY_SWITCHED, TRY_AGAIN, DISABLED) – jednotne vo všetkých súboroch. R55: \`shape\` sa správa ako ostatné zlyhania samokontroly. R56: do G.2 presný mechanizmus skúšobnej kópie (funkcia zapnutia vracia v ostrej appke vždy false; v \`BuildConfig.DEBUG\` hodnotu skrytého prepínača v Nastaveniach, predvolene vypnutý; statický test). Do G.2 aj R52: H2-8 musí pravdivo povedať, že ručný beh mimo nabíjania v TRANSITION spracuje len novšie fotky a staršie prídu pri nabíjaní.
 c) Nález 3: v SPOLOCNE.md riadok tabuľky o assetoch samokontroly patrí kroku H2-2 a testu \`SelfCheckTest.assetsMatchSums\`.
 d) Nález 4 → R57 a R58. POZOR, nález navrhuje „všade po callbacku" – vedúci rozhodol OPAČNE: pre VŠETKY indexery \`busy = false\` vo \`finally\` PRED volaním \`onDone\`/\`onError\`, presne ako dnešný kód (over: ${TREE}/app/src/main/kotlin/org/fossify/gallery/clip/ClipIndexer.kt – vo \`finally\` je \`isRunning = false\`, až za blokom \`if (err != null) onError(err) else onDone(...)\`). Dôvod: spätné volanie môže hneď spustiť ďalšiu úlohu toho istého indexera (reťaz služby). Zapísať ROVNAKO do A.10 aj A.11 zmluvy a do h2-5 aj h2-6. R58: \`SearchTransition.cancelling\` (\`@Volatile\`) sa nastaví na začiatku \`cancelNow\` a zruší vo \`finally\`; hneď na začiatku \`cancelNow\` sa volá aj \`invalidate()\`; \`SearchIndexer.index\` pri nastavenom príznaku skončí cez \`onDone(0)\` bez akéhokoľvek čítania či zápisu (ani \`getInstance\`). Test: počas \`cancelNow\` sa nový beh nespustí a \`search.db\` po návrate neexistuje.
 e) Nález 5 → R59. \`SiglipEncoder.LoadFailure\` dedí z \`Exception\` (nie \`IllegalStateException\`) v h2-2 aj v zmluve A.4. V h2-5 \`runLoop\` sa \`LoadFailure\` chytá výslovne a PRED všeobecným zachytením chyby jednej fotky.
 f) Nález 6: v h2-6 nahradiť zastaranú vetu o „súkromnej clipIndexed".
 g) Nález 7: do Overenia h2-6 doplniť príkaz s \`-Pui\` pre \`org.fossify.gallery.ui.H2*RoomTest\` a kontrolu „preskočené = 0".
 h) Nález 8: zalomiť dlhé riadky. Zmeraj pythonom VŠETKY súbory v ${Z} (riadky mimo tabuliek a blokov kódu nad 125 znakov), nie len dva hlásené.
 i) Odkazy „R1–R51" (SPOLOCNE.md, navrh-v2.md a inde) → „R1–R60 (vrátane kap. 10 a 11)". V navrh-v2.md v zozname „Otvorené pre vedúceho" uviesť, ktoré rozhodnutie otázku uzavrelo (R52–R55).
 j) Na koniec navrh-v2.md do oddielu „Zmeny po kontrole zadaní" pridať pododdiel „Tretie kolo (8. 12. 2026)": položka (nález 1–8, R52–R60) → čo sa kde zmenilo.`

phase('Dopracovanie')
const fix = await agent(`Si vedúci technický redaktor zadaní. ${COMMON}

ÚLOHA: zapracuj VŠETKÝCH 8 nálezov tretej kontroly a rozhodnutia R52–R60 do textov tak, aby zadania krokov, SPOLOCNE.md a zmluva v navrh-v2.md hovorili to isté.
${MUST}

Postup:
 1. Prečítaj nálezy, kapitoly 8–11 rozhodnutí a dotknuté miesta textov (čísla riadkov v nálezoch sa mohli posunúť – hľadaj podľa obsahu).
 2. Každú zmenu urob na VŠETKÝCH miestach, kde sa vec spomína (zadanie kroku, SPOLOCNE.md, zmluva A.*, zoznam testov F.*, G.2). Po úprave si pythonom alebo grepom over, že nikde neostalo staré znenie (napr. starý podpis \`clipCutoffSec\` so štyrmi parametrami, \`IllegalStateException\` pri LoadFailure, „po callbacku", „R1–R51").
 3. Test, ktorý zadanie pomenuje, musí mať v tom istom kroku aj súbor a miesto, kde vznikne. Krok, ktorý niečo používa, to musí mať od skoršieho kroku alebo si to zakladá sám.
 4. Ak rozhodnutie nejde zapracovať bez rozporu s iným rozhodnutím alebo s kódom, nezapracuj ho potichu inak – napíš to do decisions_needed s dôkazom.
Vráť: files (zmenené súbory), summary (krátko), applied (pre KAŽDÝ nález 1–8 a KAŽDÉ rozhodnutie R52–R60 jedna položka: item, where = súbor a oddiel, note), decisions_needed, not_verified.`,
  { label: 'dopracovanie:kolo3', phase: 'Dopracovanie', schema: DOC, model: OPUS, effort: 'high' })

const CHK = (round, report) => `Si nezávislý oponent zadaní. ${COMMON}

ÚLOHA (${round}): redaktor mal do textov zapracovať 8 nálezov tretej kontroly a rozhodnutia R52–R60. Jeho správa je nižšie – ber ju ako tvrdenie, nie ako dôkaz. Over v samotných textoch:
 1. Každý z 8 nálezov a každé z rozhodnutí R52–R60 je naozaj zapracované (nie len spomenuté v zozname zmien) a na VŠETKÝCH miestach rovnako: zadanie kroku, SPOLOCNE.md, zmluva A.*, testy F.*, G.2.
 2. Spresnenia vedúceho sú dodržané:
${MUST}
 3. Úpravy nevytvorili nový rozpor: podpisy funkcií a mená (\`clipCutoffSec\`, \`needsEncoder\`, \`CancelResult\`, \`LoadFailure\`, \`SearchTransition.cancelling\`, \`LOAD_LIMIT_STAMP\`) sú všade rovnaké; pravidlo \`busy\` je všade „vo finally PRED spätným volaním"; test pomenovaný v zadaní má krok, súbor a miesto vzniku; krok nepoužíva nič, čo vznikne až neskôr; poradie krokov v h2-5 \`index\` dáva zmysel od začiatku do konca (prečítaj ho celé ako programátor, ktorý nič iné nevie).
 4. Kde sa texty v tomto kole odvolávajú na dnešný kód, over to v ${TREE}.
 5. Zmeraj pythonom všetky súbory v ${Z}: riadky mimo tabuliek a blokov kódu dlhšie ako 125 znakov; zastarané odkazy („R1–R51"), staré znenia a značky TODO/FIXME/TBD.
Hlás LEN to, čo ešte treba upraviť pred programovaním (P1 = programátor by spravil chybu s následkom pre dáta alebo správanie, P2 = rozpor alebo medzera, ktorá vedie k chybe alebo k hádaniu, P3 = drobnosť). Verdikt „ok" daj, ak neostal žiadny P1 ani P2. Nič v súboroch nemeň.
Správa redaktora:
${report}`

phase('Kontrola')
const check = await agent(CHK('kontrola tretieho kola', short(fix, 14000)),
  { label: 'kontrola:kolo3', phase: 'Kontrola', schema: CHECK, model: OPUS, effort: 'high' })

let fix2 = null, check2 = null
const open = (check && check.findings) || []
if (check && check.verdict !== 'ok' && open.length > 0) {
  log(`Kontrola tretieho kola: ${check.verdict}, nálezov ${open.length} – ešte jedno kolo`)
  fix2 = await agent(`Si vedúci technický redaktor zadaní. ${COMMON}

ÚLOHA: nezávislá kontrola po treťom kole našla ešte tieto veci (JSON nižšie). Každú si over v texte a platné oprav na VŠETKÝCH miestach, kde sa vec spomína. Neplatnú neopravuj a napíš dôvod. Spresnenia vedúceho ostávajú záväzné:
${MUST}
Doplň pododdiel „Tretie kolo (8. 12. 2026)" v navrh-v2.md o to, čo si teraz zmenil.
Vráť: files, summary, applied (pre každý nález jedna položka: item, where, note – pri neplatnom dôvod), decisions_needed, not_verified.
Nálezy:
${short(open, 24000)}`,
    { label: 'dopracovanie:kolo3b', phase: 'Dopracovanie', schema: DOC, model: OPUS, effort: 'high' })
  check2 = await agent(CHK('kontrola po druhej oprave; predošlá kontrola našla: ' + short(open.map(f => ({ s: f.severity, f: f.file, p: f.problem })), 6000), short(fix2, 12000)),
    { label: 'kontrola:kolo3b', phase: 'Kontrola', schema: CHECK, model: OPUS, effort: 'high' })
} else if (check) {
  log(`Kontrola tretieho kola: ${check.verdict}, nálezov ${open.length}`)
}
return { fix, check, fix2, check2 }