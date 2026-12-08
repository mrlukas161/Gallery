export const meta = {
  name: 'linia',
  description: 'Jedna línia práce na Galérii+: implementácia po krokoch na jednej vetve, nezávislá kontrola diffu, dopracovanie nálezov',
  phases: [
    { title: 'Implementácia', detail: 'kroky línie za sebou na jednej vetve' },
    { title: 'Kontrola', detail: 'nezávislý recenzent číta diff vetvy', model: 'claude-opus-5-5' },
    { title: 'Dopracovanie', detail: 'oprava nálezov recenzenta a záverečné overenie' },
    { title: 'Kontrola dopracovania', detail: 'druhý nezávislý recenzent číta len opravy', model: 'claude-opus-5-5' },
  ],
}

// args: { key, branch, wt?, zdir?, rules?, base?, reviewBase?, version?, lint?, ui?, fixModel?, extraVerify?,
//         context?, steps: [{ file, model, effort? }] }
const SP = '<scratchpad>'
const A = args
const Z = A.zdir || (SP + '/zadania')
const RULES = A.rules || (Z + '/SPOLOCNE.md')
const WT = A.wt || (SP + '/wt/' + A.key)
const BASE = A.base || 'origin/rel-0.68'
const RBASE = A.reviewBase || BASE
const VER = A.version || '0.68.0'
const CTX = A.context ? `\nDoplnok vedúceho k tejto línii:\n${A.context}\n` : ''
const GATE = ':app:testFossDebugUnitTest a :app:detekt' + (A.lint ? ' a :app:lintFossDebug' : '') +
  (A.ui ? " a potom zvlášť :app:testFossDebugUnitTest -Pui --tests 'org.fossify.gallery.ui.*'" : '') +
  (A.extraVerify ? ' a ' + A.extraVerify : '')

const RESULT = {
  type: 'object',
  properties: {
    branch: { type: 'string' },
    commit: { type: 'string' },
    pushed: { type: 'boolean' },
    done: { type: 'array', items: { type: 'object', properties: {
      item: { type: 'string' }, what: { type: 'string' }, files: { type: 'string' }, tests: { type: 'string' },
    }, required: ['item', 'what'] } },
    not_done: { type: 'array', items: { type: 'object', properties: {
      item: { type: 'string' }, why: { type: 'string' },
    }, required: ['item', 'why'] } },
    verification: { type: 'array', items: { type: 'object', properties: {
      command: { type: 'string' }, exit: { type: 'string' }, note: { type: 'string' },
    }, required: ['command', 'exit'] } },
    not_verified: { type: 'array', items: { type: 'string' } },
    risks: { type: 'array', items: { type: 'string' } },
    changelog: { type: 'array', items: { type: 'string' } },
    summary: { type: 'string' },
  },
  required: ['branch', 'commit', 'pushed', 'done', 'verification', 'summary'],
}

const REVIEW = {
  type: 'object',
  properties: {
    verdict: { type: 'string', enum: ['ok', 'opraviť', 'nezlúčiť'] },
    findings: { type: 'array', items: { type: 'object', properties: {
      severity: { type: 'string', enum: ['P1', 'P2', 'P3'] },
      title: { type: 'string' }, file: { type: 'string' }, line: { type: 'integer' },
      scenario: { type: 'string' }, fix: { type: 'string' },
    }, required: ['severity', 'title', 'file', 'scenario', 'fix'] } },
    assignment_gaps: { type: 'array', items: { type: 'string' } },
    rules_checked: { type: 'string' },
    summary: { type: 'string' },
  },
  required: ['verdict', 'findings', 'summary'],
}

const short = (o, n) => JSON.stringify(o || {}).slice(0, n)
const files = A.steps.map(s => Z + '/' + s.file).join(', ')

phase('Implementácia')
const steps = []
for (let i = 0; i < A.steps.length; i++) {
  const s = A.steps[i]
  const prev = steps.length
    ? `\n\nVýsledok predchádzajúceho kroku tejto línie (nadväzuješ naň, vetva aj pracovná kópia už existujú):\n${short(steps[steps.length - 1], 7000)}`
    : ''
  const last = i === A.steps.length - 1
  const r = await agent(
    `Si skúsený Android/Kotlin programátor v tíme, ktorý pracuje na verzii ${VER} appky „Galéria+". Vedúci vývoja ti zadal krok ${i + 1} z ${A.steps.length} línie „${A.key}" (vetva ${A.branch}, pracovná kópia ${WT}, základ ${BASE}).
1. Prečítaj CELÉ ${RULES} – záväzné pravidlá projektu, gitu a overovania.
2. Prečítaj CELÉ zadanie kroku ${Z}/${s.file} a podklady, na ktoré odkazuje.
3. Najprv si prečítaj dotknutý kód a existujúce testy, až potom meň. Rob malé, cielené zmeny v štýle okolitého kódu; ku každej zmene logiky test. Nerob nič, čo zadanie nežiada (žiadne refaktory navyše, žiadne „vylepšenia" mimo zadania).
4. Vykonaj zadanie CELÉ. Ak niektorý bod po prečítaní kódu neplatí alebo sa nedá bezpečne spraviť bez telefónu, nevymýšľaj – nechaj ho a zdôvodni v not_done.
5. Overuj podľa pravidiel (gw.sh na pozadí, čakaj na výsledok).${last ? ' Toto je POSLEDNÝ krok línie: na konci spusti celé ' + GATE + ' – všetko musí skončiť exit=0; `git status --short app/schemas` musí byť prázdny.' : ''}
6. Commitni a pushni vetvu ${A.branch}. Vráť štruktúrovaný výsledok (commit = plné SHA po pushi).${CTX}${prev}`,
    { label: `${A.key}:krok${i + 1}`, phase: 'Implementácia', schema: RESULT, model: s.model, effort: s.effort || 'high' }
  )
  if (!r) {
    log(`Línia ${A.key}: krok ${i + 1} (${s.file}) skončil bez výsledku – línia sa zastavuje, treba ju obnoviť.`)
    return { key: A.key, branch: A.branch, steps, review: null, fix: null, stopped_at: s.file }
  }
  steps.push(r)
  log(`Línia ${A.key}: krok ${i + 1}/${A.steps.length} hotový – ${String(r.summary).slice(0, 300)}`)
}

phase('Kontrola')
const review = await agent(
  `Si nezávislý recenzent kódu Android appky „Galéria+" (Kotlin). Línia „${A.key}" práve dokončila prácu na vetve ${A.branch} v pracovnej kópii ${WT}. Tvoja úloha je nájsť chyby SKÔR, než sa vetva zlúči do vydania ${VER} – používateľ má v appke nenahraditeľné dáta (pomenované tváre) a nedá sa to vyskúšať na telefóne, takže kontrola čítaním je posledná poistka.
1. Prečítaj ${RULES} (pravidlá) a zadania línie: ${files} vrátane podkladov, na ktoré odkazujú.
2. Prejdi CELÝ diff: \`git -C ${WT} diff ${RBASE}...HEAD\` (a \`git -C ${WT} log --oneline ${RBASE}..HEAD\`). Ku každej zmenenej funkcii si prečítaj aj jej okolie a volajúcich.
3. Hľadaj: (a) skutočné chyby a regresie (nesprávna logika, súbeh, životný cyklus, otočenie a obnova procesu, null, výnimky, úniky, API úroveň, správanie na Androide 16 / HyperOS, vstupy z iných appiek a notifikácií); (b) porušenie železných pravidiel – zmena Room entít alebo schém (\`git -C ${WT} status --short app/schemas\` a diff app/schemas musia byť prázdne), zoznam, počet alebo pás fotiek bez filtra viditeľnosti, niečo trvalo na pozadí, nová knižnica, zmena gradle.properties / changelog.html / detekt-baseline.xml / lint-baseline.xml / .github; (c) body zadania, ktoré chýbajú alebo sú spravené len naoko; funkcie alebo vstupy, ktoré sa zmenou STRATILI; (d) testy, ktoré nič netestujú; (e) texty: slovenčina, tykanie, slovník projektu, pravdivosť tvrdení.
4. Každý nález musí mať súbor:riadok, konkrétny scenár zlyhania (vstup/stav → zlý výsledok) a návrh opravy. Nehlás štýl ani vkus. Čo si neoveril v kóde, nehlás. Smieš spustiť cielené testy cez ${SP}/tools/gw.sh ${WT} … (na pozadí, čakaj), ale kód NEMEŇ a nič necommituj.${CTX}
Výsledok implementácie, ako ho ohlásili programátori (neber ho ako dôkaz, over si to):
${short(steps, 9000)}
Vráť verdikt: „ok" (dá sa zlúčiť), „opraviť" (zlúčiť až po oprave nálezov) alebo „nezlúčiť" (zásadný problém).`,
  { label: `${A.key}:kontrola`, phase: 'Kontrola', schema: REVIEW, model: 'claude-opus-5-5', effort: 'high' }
)

phase('Dopracovanie')
let fix = null
const need = review && review.findings && review.findings.length > 0
if (need) {
  fix = await agent(
    `Si skúsený Android/Kotlin programátor. Línia „${A.key}" (vetva ${A.branch}, pracovná kópia ${WT}, základ ${BASE}) prešla nezávislou kontrolou a recenzent našiel nálezy. Dopracuj ich.
1. Prečítaj ${RULES} a zadania línie: ${files}.
2. Nálezy recenzenta (JSON nižšie): každý si najprv OVER v kóde. Platné P1 a P2 oprav všetky; P3 oprav, ak je oprava malá a bezpečná. Ak nález neplatí, neopravuj ho a napíš dôkaz do not_done. Chýbajúce body zadania (assignment_gaps) doplň.
3. Ku každej oprave logiky test. Potom záverečné overenie: celé ${GATE} cez gw.sh (na pozadí, čakaj) – všetko exit=0; \`git status --short app/schemas\` prázdny.
4. Commitni, pushni ${A.branch} a vráť štruktúrovaný výsledok (commit = plné SHA po pushi; v changelog daj vety pre používateľa za CELÚ líniu, nielen za dopracovanie).${CTX}
Nálezy recenzenta:
${short(review, 14000)}
Súhrn predchádzajúcich krokov línie:
${short(steps.map(s => ({ summary: s.summary, changelog: s.changelog, not_done: s.not_done, not_verified: s.not_verified })), 6000)}`,
    { label: `${A.key}:dopracovanie`, phase: 'Dopracovanie', schema: RESULT, model: A.fixModel || 'claude-opus-5-5', effort: 'high' }
  )
} else {
  log(`Línia ${A.key}: recenzent nenašiel nálezy (${review ? review.verdict : 'bez výsledku kontroly'}).`)
}

// Opravy z dopracovania číta druhý nezávislý recenzent (inak by išli do zlúčenia nepreverené).
let recheck = null
const lastStep = steps[steps.length - 1]
if (fix && fix.commit && lastStep && lastStep.commit && fix.commit !== lastStep.commit) {
  phase('Kontrola dopracovania')
  recheck = await agent(
    `Si nezávislý recenzent kódu Android appky „Galéria+" (Kotlin). Línia „${A.key}" (vetva ${A.branch}, pracovná kópia ${WT}) po prvej kontrole opravovala nálezy. Tvoja úloha je preveriť LEN tieto opravy, skôr než sa vetva zlúči do vydania ${VER}. Appka sa nedá vyskúšať na telefóne a používateľ v nej má nenahraditeľné dáta.
1. Prečítaj ${RULES} (pravidlá) a zadania línie: ${files}.
2. Prejdi diff opráv: \`git -C ${WT} diff ${lastStep.commit}..HEAD\` (a \`git -C ${WT} log --oneline ${lastStep.commit}..HEAD\`). Ku každej zmenenej funkcii si prečítaj okolie a volajúcich.
3. Over: (a) každý nález prvej kontroly (JSON nižšie) je naozaj opravený, nie len zamaskovaný, a oprava má test, ktorý by bez nej zlyhal; (b) opravy nezaviedli novú chybu ani regresiu (súbeh, životný cyklus, otočenie, null, vstupy z iných appiek); (c) železné pravidlá: \`git -C ${WT} status --short app/schemas\` prázdny, žiadna zmena gradle.properties / changelog.html / detekt-baseline.xml / lint-baseline.xml / .github, žiadny zoznam ani počet bez filtra viditeľnosti; (d) nálezy, ktoré programátor odmietol ako neplatné (not_done), sú odmietnuté právom.
4. Každý nález musí mať súbor:riadok, konkrétny scenár a návrh opravy. Nehlás štýl ani vkus, nehlás to, čo si neoveril v kóde. Kód NEMEŇ a nič necommituj; cielené testy smieš spustiť cez ${SP}/tools/gw.sh ${WT} … (na pozadí, čakaj).${CTX}
Nálezy prvej kontroly:
${short(review, 12000)}
Čo o opravách ohlásil programátor (neber to ako dôkaz):
${short({ done: fix.done, not_done: fix.not_done, verification: fix.verification, not_verified: fix.not_verified, summary: fix.summary }, 8000)}
Vráť verdikt: „ok" (dá sa zlúčiť), „opraviť" (ešte treba opravu) alebo „nezlúčiť".`,
    { label: `${A.key}:kontrola2`, phase: 'Kontrola dopracovania', schema: REVIEW, model: 'claude-opus-5-5', effort: 'high' }
  )
  log(`Línia ${A.key}: kontrola dopracovania – ${recheck ? recheck.verdict + ', nálezov ' + (recheck.findings || []).length : 'bez výsledku'}.`)
}

return { key: A.key, branch: A.branch, steps, review, fix, recheck }
