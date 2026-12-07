export const meta = {
  name: 'brana-068',
  description: 'Záverečná kontrola 0.68.0 naprieč líniami: každý pohľad hľadá chyby v zlúčenej vetve, každý nález sa nezávisle overí',
  phases: [
    { title: 'Hľadanie', detail: 'jeden recenzent na pohľad, číta zlúčený kód', model: 'claude-opus-5-5' },
    { title: 'Overenie', detail: 'nezávislé vyvrátenie alebo potvrdenie každého nálezu', model: 'claude-opus-5-5' },
  ],
}

const SP = '/tmp/claude-0/-home-user-gallery/6d7318b2-1902-5f16-a88a-0102b2846012/scratchpad'
const A = args
const WT = A.wt
const BASE = A.base
const HEAD = A.head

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

const COMMON = `Appka „Galéria+" (Android, Kotlin, fork Fossify Gallery). Používateľ Lukáš: Xiaomi 15 (Android 16, HyperOS 3), manželka POCO F8, ktorá môže ostať dlhšie na 0.67.x (telefóny sú prepojené „rodinou"). V appke sú NENAHRADITEĽNÉ dáta (pomenované tváre: people.db, faces.db, extras.db, family.db). Appku nevieme vyskúšať na telefóne ani v emulátore – čítanie kódu je posledná poistka pred vydaním. Downgrade bez odinštalovania nejde a odinštalovanie by dáta zmazalo, takže pád pri štarte alebo poškodenie dát je najhorší možný výsledok.
Pracovná kópia so zlúčenou verziou 0.68.0: ${WT} (len na čítanie – NIČ nemeň, necommituj, nespúšťaj Gradle). Vydaná verzia 0.67.4 = commit ${BASE}; kontrolovaný stav = ${HEAD}.
Užitočné: \`git -C ${WT} diff ${BASE}..${HEAD} --stat\`, \`git -C ${WT} diff ${BASE}..${HEAD} -- <súbor>\`, \`git -C ${WT} log --oneline --merges ${BASE}..${HEAD}\`.
Pravidlá projektu: ${SP}/zadania/SPOLOCNE.md (prečítaj celé). Prehľad, čo ktorá línia zmenila, čo už našli a opravili jej recenzenti a čo ostalo neoverené: ${SP}/merge/prehlad-linii.md (prečítaj celé; to, čo je tam uvedené ako opravené, znova nehlás, pokiaľ oprava nie je chybná).`

const dims = A.dims

const results = await pipeline(
  dims,
  d => agent(
    `${COMMON}

Si recenzent s jedným pohľadom: **${d.title}**.
${d.prompt}

Postup: (1) prečítaj pravidlá a prehľad línií; (2) nájdi dotknuté súbory cez diff a prečítaj ich CELÉ v aktuálnom stave vrátane volajúcich; (3) hľadaj skutočné chyby s konkrétnym scenárom (vstup alebo stav → zlý výsledok na telefóne). Zameraj sa na to, čo jednotliví recenzenti línií vidieť nemohli: súhru zmien z viacerých línií, prechod z 0.67.4, a miesta, ktoré nikto nekontroloval.
Každý nález: súbor:riadok v aktuálnom stave, scenár, dôkaz (citát kódu alebo výstup príkazu) a návrh opravy. Závažnosť: P1 = pád pri bežnom použití, strata alebo únik dát, porušenie železného pravidla; P2 = funkcia nefunguje alebo klame; P3 = drobnosť. Nehlás štýl, vkus ani to, čo si neoveril v kóde. Radšej 3 isté nálezy než 15 domnienok. Ak nenájdeš nič, vráť prázdny zoznam a v checked presne napíš, čo si prešiel. Do not_checked napíš, čo si nestihol alebo sa nedá overiť čítaním.`,
    { label: `hľadá:${d.key}`, phase: 'Hľadanie', schema: FINDINGS, model: 'claude-opus-5-5', effort: 'high' }
  ),
  (found, d) => {
    const list = (found && found.findings) || []
    if (!list.length) return { key: d.key, checked: found && found.checked, not_checked: found && found.not_checked, confirmed: [], rejected: [] }
    return parallel(list.map((f, i) => () =>
      agent(
        `${COMMON}

Iný recenzent (pohľad „${d.title}") nahlásil nález. Tvoja úloha je pokúsiť sa ho VYVRÁTIŤ čítaním skutočného kódu v ${WT}: sleduj volania, podmienky, vlákna a životný cyklus až po miesto, kde by sa chyba prejavila. Nález potvrď (real=true) len vtedy, keď vieš z kódu ukázať, že opísaný scenár naozaj nastane; ak scenár nenastane, je ošetrený inde, alebo to nevieš z kódu dokázať, vráť real=false a napíš prečo. Ak je nález skutočný, ale závažnosť je iná, uprav ju. Pri skutočnom náleze navrhni najmenšiu bezpečnú opravu (súbor, funkcia, čo zmeniť, aký test pridať) a odhadni jej veľkosť.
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
      }
    })
  }
)

const out = results.filter(Boolean)
const n = out.reduce((a, r) => a + r.confirmed.length, 0)
log(`Brána 0.68 (${dims.map(d => d.key).join(', ')}): potvrdených nálezov ${n}, zamietnutých ${out.reduce((a, r) => a + r.rejected.length, 0)}`)
return { dims: out }
