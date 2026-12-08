export const meta = {
  name: 'linia-pokracovanie',
  description: 'Pokračovanie prerušenej línie práce na Galérii+: zvyšné kroky, nezávislá kontrola diffu, dopracovanie nálezov (hotové kroky sa nespúšťajú znova)',
  phases: [
    { title: 'Implementácia', detail: 'kroky línie za sebou na jednej vetve' },
    { title: 'Kontrola', detail: 'nezávislý recenzent číta diff vetvy', model: 'claude-opus-5-5' },
    { title: 'Dopracovanie', detail: 'oprava nálezov recenzenta a záverečné overenie' },
    { title: 'Kontrola dopracovania', detail: 'druhý nezávislý recenzent číta len opravy', model: 'claude-opus-5-5' },
    { title: 'Druhé kolo', detail: 'oprava nálezov druhej kontroly a jej overenie' },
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
const files = (A.allFiles || A.steps.map(s => s.file)).map(f => Z + '/' + f).join(', ')
// Pokračovanie: hotové kroky sa nespúšťajú; ich výsledky sú v súbore A.doneFile, minimálne záznamy v A.doneSteps.
const DONE_STEPS = A.doneSteps || []
const OFFSET = DONE_STEPS.length
const TOTAL = OFFSET + A.steps.length
const DONE_NOTE = A.doneFile ? `\nVýsledky už hotových krokov línie (JSON, ako ich ohlásili programátori) sú v súbore ${A.doneFile} – prečítaj si ho celý.` : ''
const REVIEW_NOTE = A.reviewFile ? `\nÚplné znenie nálezov prvej kontroly (JSON) je v súbore ${A.reviewFile} – prečítaj ho celý.` : ''

// Poistka: agent, ktorý vráti výsledok skôr, než dobehne overenie (napr. skončí správou „čakám na oznámenie"),
// nechá zmeny necommitnuté. Vtedy jeho prácu dokončí ďalší agent; bez pushnutého commitu sa nepokračuje.
const NOWAIT = `DÔLEŽITÉ o čakaní: dlhé príkazy (gw.sh) spusti v nástroji Bash s run_in_background: true a potom čakaj BLOKUJÚCO jedným príkazom Bash – \`until grep -q 'gw.sh: exit=' <súbor výstupu>; do sleep 15; done; tail -30 <súbor výstupu>\` (ak príkaz vyprší, zopakuj ho). NEPOUŽÍVAJ nástroj Monitor a NIKDY nenapíš správu bez volania nástroja, kým nie je všetko overené, commitnuté a pushnuté: správa bez nástroja ukončí tvoju prácu a zmeny ostanú necommitnuté.`
const unfinished = r => !r || r.pushed !== true || !r.commit
const finish = async (what, reported, verify, label, phaseName) => {
  let r = reported
  for (let n = 1; n <= 2 && unfinished(r); n++) {
    log(`Línia ${A.key}: ${what} – výsledok bez pushnutého commitu, púšťam dokončenie (${n}/2).`)
    const d = await agent(
      `Si skúsený Android/Kotlin programátor. Na línii „${A.key}" (vetva ${A.branch}, pracovná kópia ${WT}, základ ${BASE}, verzia ${VER}) pracoval tvoj predchodca na tomto: ${what}. SKONČIL PREDČASNE – vrátil výsledok skôr, než dobehlo overenie; jeho zmeny môžu byť v pracovnej kópii necommitnuté a overenie mohlo zlyhať. Dokonči jeho prácu.
1. Prečítaj CELÉ ${RULES} a zadania línie: ${files}.
2. Zisti stav: \`git -C ${WT} status --short\`, \`git -C ${WT} diff\`, \`git -C ${WT} log --oneline ${BASE}..HEAD\`, a najnovšie logy \`ls -t ${SP}/tools/logs/${A.key}-*.log | head -3\` (čo zlyhalo a prečo).
3. Prečítaj, čo predchodca ohlásil (JSON nižšie), a OVER v kóde, že je to naozaj spravené; čo chýba alebo je rozbité, dorob – len v rozsahu zadania a nálezov, nič navyše.
4. Overenie: ${verify} – cez gw.sh, všetko musí skončiť exit=0. Čo zlyhá, oprav v kóde (nie v detekt-baseline.xml ani lint-baseline.xml) a spusti znova. \`git status --short app/schemas\` musí byť prázdny.
5. Commitni (správa po slovensky, čo sa zmenilo a prečo), pushni vetvu ${A.branch} a over \`git ls-remote origin ${A.branch}\`. Vráť štruktúrovaný výsledok: commit = plné SHA po pushi, pushed = true len ak vzdialená vetva ukazuje na tvoj commit; v done uveď aj to, čo spravil predchodca a ty si overil; do verification počty testov.
${NOWAIT}${CTX}
Čo ohlásil predchodca:
${short(r, 9000)}`,
      { label: `${label}:dokoncenie${n}`, phase: phaseName, schema: RESULT, model: A.fixModel || 'claude-opus-5-5', effort: 'high' }
    )
    if (d) r = { ...(r || {}), ...d, done: [...((r && r.done) || []), ...(d.done || [])], finished_by_successor: n }
  }
  return r
}

phase('Implementácia')
const steps = [...DONE_STEPS]
for (let i = 0; i < A.steps.length; i++) {
  const s = A.steps[i]
  const prev = steps.length
    ? `\n\nVýsledok predchádzajúceho kroku tejto línie (nadväzuješ naň, vetva aj pracovná kópia už existujú):\n${short(steps[steps.length - 1], 7000)}`
    : ''
  const last = i === A.steps.length - 1
  let r = await agent(
    `Si skúsený Android/Kotlin programátor v tíme, ktorý pracuje na verzii ${VER} appky „Galéria+". Vedúci vývoja ti zadal krok ${OFFSET + i + 1} z ${TOTAL} línie „${A.key}" (vetva ${A.branch}, pracovná kópia ${WT}, základ ${BASE}).
1. Prečítaj CELÉ ${RULES} – záväzné pravidlá projektu, gitu a overovania.
2. Prečítaj CELÉ zadanie kroku ${Z}/${s.file} a podklady, na ktoré odkazuje.
3. Najprv si prečítaj dotknutý kód a existujúce testy, až potom meň. Rob malé, cielené zmeny v štýle okolitého kódu; ku každej zmene logiky test. Nerob nič, čo zadanie nežiada (žiadne refaktory navyše, žiadne „vylepšenia" mimo zadania).
4. Vykonaj zadanie CELÉ. Ak niektorý bod po prečítaní kódu neplatí alebo sa nedá bezpečne spraviť bez telefónu, nevymýšľaj – nechaj ho a zdôvodni v not_done.
5. Overuj podľa pravidiel (gw.sh na pozadí, čakaj na výsledok).${last ? ' Toto je POSLEDNÝ krok línie: na konci spusti celé ' + GATE + ' – všetko musí skončiť exit=0; `git status --short app/schemas` musí byť prázdny.' : ''}
6. Commitni a pushni vetvu ${A.branch}. Vráť štruktúrovaný výsledok (commit = plné SHA po pushi).${CTX}${DONE_NOTE}${prev}`,
    { label: `${A.key}:krok${OFFSET + i + 1}`, phase: 'Implementácia', schema: RESULT, model: s.model, effort: s.effort || 'high' }
  )
  if (!r) {
    log(`Línia ${A.key}: krok ${OFFSET + i + 1} (${s.file}) skončil bez výsledku – línia sa zastavuje, treba ju obnoviť.`)
    return { key: A.key, branch: A.branch, steps, review: null, fix: null, stopped_at: s.file }
  }
  if (unfinished(r)) {
    r = await finish(`krok ${OFFSET + i + 1} z ${TOTAL} (zadanie ${Z}/${s.file})`, r,
      last ? 'celé ' + GATE : 'kompilácia :app:compileFossDebugKotlin a cielené testy, ktoré zadanie kroku žiada',
      `${A.key}:krok${OFFSET + i + 1}`, 'Implementácia')
    if (unfinished(r)) {
      log(`Línia ${A.key}: krok ${OFFSET + i + 1} (${s.file}) sa nepodarilo dokončiť ani po dvoch pokusoch – línia sa zastavuje.`)
      return { key: A.key, branch: A.branch, steps: [...steps, r], review: null, fix: null, stopped_at: s.file }
    }
  }
  steps.push(r)
  log(`Línia ${A.key}: krok ${OFFSET + i + 1}/${TOTAL} hotový – ${String(r.summary).slice(0, 300)}`)
}

phase('Kontrola')
const review = A.review ? A.review : await agent(
  `Si nezávislý recenzent kódu Android appky „Galéria+" (Kotlin). Línia „${A.key}" práve dokončila prácu na vetve ${A.branch} v pracovnej kópii ${WT}. Tvoja úloha je nájsť chyby SKÔR, než sa vetva zlúči do vydania ${VER} – používateľ má v appke nenahraditeľné dáta (pomenované tváre) a nedá sa to vyskúšať na telefóne, takže kontrola čítaním je posledná poistka.
1. Prečítaj ${RULES} (pravidlá) a zadania línie: ${files} vrátane podkladov, na ktoré odkazujú.
2. Prejdi CELÝ diff: \`git -C ${WT} diff ${RBASE}...HEAD\` (a \`git -C ${WT} log --oneline ${RBASE}..HEAD\`). Ku každej zmenenej funkcii si prečítaj aj jej okolie a volajúcich.
3. Hľadaj: (a) skutočné chyby a regresie (nesprávna logika, súbeh, životný cyklus, otočenie a obnova procesu, null, výnimky, úniky, API úroveň, správanie na Androide 16 / HyperOS, vstupy z iných appiek a notifikácií); (b) porušenie železných pravidiel – zmena Room entít alebo schém (\`git -C ${WT} status --short app/schemas\` a diff app/schemas musia byť prázdne), zoznam, počet alebo pás fotiek bez filtra viditeľnosti, niečo trvalo na pozadí, nová knižnica, zmena gradle.properties / changelog.html / detekt-baseline.xml / lint-baseline.xml / .github; (c) body zadania, ktoré chýbajú alebo sú spravené len naoko; funkcie alebo vstupy, ktoré sa zmenou STRATILI; (d) testy, ktoré nič netestujú; (e) texty: slovenčina, tykanie, slovník projektu, pravdivosť tvrdení.
4. Každý nález musí mať súbor:riadok, konkrétny scenár zlyhania (vstup/stav → zlý výsledok) a návrh opravy. Nehlás štýl ani vkus. Čo si neoveril v kóde, nehlás. Smieš spustiť cielené testy cez ${SP}/tools/gw.sh ${WT} … (na pozadí, čakaj), ale kód NEMEŇ a nič necommituj.${CTX}
Výsledok implementácie, ako ho ohlásili programátori (neber ho ako dôkaz, over si to):
${short(steps, 9000)}${DONE_NOTE}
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
${short(review, 14000)}${REVIEW_NOTE}
Súhrn predchádzajúcich krokov línie:
${short(steps.map(s => ({ summary: s.summary, changelog: s.changelog, not_done: s.not_done, not_verified: s.not_verified })), 6000)}${DONE_NOTE}`,
    { label: `${A.key}:dopracovanie`, phase: 'Dopracovanie', schema: RESULT, model: A.fixModel || 'claude-opus-5-5', effort: 'high' }
  )
} else {
  log(`Línia ${A.key}: recenzent nenašiel nálezy (${review ? review.verdict : 'bez výsledku kontroly'}).`)
}

// Dopracovanie, ktoré skončilo bez pushnutého commitu, dokončí ďalší agent (inak by opravy ostali necommitnuté
// a druhá kontrola by sa potichu preskočila).
const lastStep = steps[steps.length - 1]
if (need && unfinished(fix)) {
  fix = await finish('dopracovanie nálezov prvej nezávislej kontroly (nálezy: ' + short((review.findings || []).map(f => f.severity + ' ' + f.title), 1500) + ')',
    fix, 'celé ' + GATE, `${A.key}:dopracovanie`, 'Dopracovanie')
}

const recheckPrompt = (from, prevReview, fx) => `Si nezávislý recenzent kódu Android appky „Galéria+" (Kotlin). Línia „${A.key}" (vetva ${A.branch}, pracovná kópia ${WT}) po prvej kontrole opravovala nálezy. Tvoja úloha je preveriť LEN tieto opravy, skôr než sa vetva zlúči do vydania ${VER}. Appka sa nedá vyskúšať na telefóne a používateľ v nej má nenahraditeľné dáta.
1. Prečítaj ${RULES} (pravidlá) a zadania línie: ${files}.
2. Prejdi diff opráv: \`git -C ${WT} diff ${from}..HEAD\` (a \`git -C ${WT} log --oneline ${from}..HEAD\`). Ku každej zmenenej funkcii si prečítaj okolie a volajúcich.
3. Over: (a) každý nález prvej kontroly (JSON nižšie) je naozaj opravený, nie len zamaskovaný, a oprava má test, ktorý by bez nej zlyhal; (b) opravy nezaviedli novú chybu ani regresiu (súbeh, životný cyklus, otočenie, null, vstupy z iných appiek); (c) železné pravidlá: \`git -C ${WT} status --short app/schemas\` prázdny, žiadna zmena gradle.properties / changelog.html / detekt-baseline.xml / lint-baseline.xml / .github, žiadny zoznam ani počet bez filtra viditeľnosti; (d) nálezy, ktoré programátor odmietol ako neplatné (not_done), sú odmietnuté právom.
4. Každý nález musí mať súbor:riadok, konkrétny scenár a návrh opravy. Nehlás štýl ani vkus, nehlás to, čo si neoveril v kóde. Kód NEMEŇ a nič necommituj; cielené testy smieš spustiť cez ${SP}/tools/gw.sh ${WT} … (na pozadí, čakaj).${CTX}
Nálezy prvej kontroly:
${short(prevReview, 12000)}${REVIEW_NOTE}
Čo o opravách ohlásil programátor (neber to ako dôkaz):
${short({ done: fx.done, not_done: fx.not_done, verification: fx.verification, not_verified: fx.not_verified, summary: fx.summary }, 8000)}
Vráť verdikt: „ok" (dá sa zlúčiť), „opraviť" (ešte treba opravu) alebo „nezlúčiť".`
const fixPrompt = (findingsReview, round) => `Si skúsený Android/Kotlin programátor. Línia „${A.key}" (vetva ${A.branch}, pracovná kópia ${WT}, základ ${BASE}) prešla ${round} a recenzent našiel nálezy. Dopracuj ich.
1. Prečítaj ${RULES} a zadania línie: ${files}.
2. Nálezy recenzenta (JSON nižšie): každý si najprv OVER v kóde. Platné P1 a P2 oprav všetky; P3 oprav, ak je oprava malá a bezpečná. Ak nález neplatí, neopravuj ho a napíš dôkaz do not_done.
3. Ku každej oprave logiky test. Potom záverečné overenie: celé ${GATE} cez gw.sh – všetko exit=0; \`git status --short app/schemas\` prázdny.
4. Commitni, pushni ${A.branch} a vráť štruktúrovaný výsledok (commit = plné SHA po pushi; v changelog daj vety pre používateľa za CELÚ líniu).
${NOWAIT}${CTX}
Nálezy recenzenta:
${short(findingsReview, 14000)}`

// Opravy z dopracovania číta druhý nezávislý recenzent (inak by išli do zlúčenia nepreverené).
let recheck = null, fix2 = null, recheck2 = null
if (fix && fix.commit && lastStep && lastStep.commit && fix.commit !== lastStep.commit) {
  phase('Kontrola dopracovania')
  recheck = await agent(recheckPrompt(lastStep.commit, review, fix),
    { label: `${A.key}:kontrola2`, phase: 'Kontrola dopracovania', schema: REVIEW, model: 'claude-opus-5-5', effort: 'high' })
  log(`Línia ${A.key}: kontrola dopracovania – ${recheck ? recheck.verdict + ', nálezov ' + (recheck.findings || []).length : 'bez výsledku'}.`)
  // Druhé kolo: nálezy druhej kontroly sa opravia a opravu prečíta ešte jeden recenzent. Ďalšie kolá už rozhoduje vedúci.
  if (recheck && recheck.findings && recheck.findings.length > 0) {
    phase('Druhé kolo')
    fix2 = await agent(fixPrompt(recheck, 'druhou nezávislou kontrolou (kontrola opráv)'),
      { label: `${A.key}:dopracovanie2`, phase: 'Druhé kolo', schema: RESULT, model: A.fixModel || 'claude-opus-5-5', effort: 'high' })
    if (unfinished(fix2)) {
      fix2 = await finish('druhé dopracovanie (nálezy kontroly opráv: ' + short(recheck.findings.map(f => f.severity + ' ' + f.title), 1500) + ')',
        fix2, 'celé ' + GATE, `${A.key}:dopracovanie2`, 'Druhé kolo')
    }
    if (fix2 && fix2.commit && fix2.commit !== fix.commit) {
      recheck2 = await agent(recheckPrompt(fix.commit, recheck, fix2),
        { label: `${A.key}:kontrola3`, phase: 'Druhé kolo', schema: REVIEW, model: 'claude-opus-5-5', effort: 'high' })
      log(`Línia ${A.key}: kontrola druhého kola – ${recheck2 ? recheck2.verdict + ', nálezov ' + (recheck2.findings || []).length : 'bez výsledku'}.`)
    }
  }
} else if (need) {
  log(`Línia ${A.key}: POZOR – kontrola našla nálezy, ale dopracovanie neprinieslo nový commit (${fix ? 'commit ' + fix.commit + ', pushed ' + fix.pushed : 'bez výsledku'}). Druhá kontrola neprebehla.`)
}

const head = fix2 && fix2.commit ? fix2.commit : (fix && fix.commit ? fix.commit : (lastStep ? lastStep.commit : null))
const open = recheck2 ? (recheck2.findings || []) : (recheck && !fix2 ? (recheck.findings || []) : [])
return { key: A.key, branch: A.branch, head, steps, review, fix, recheck, fix2, recheck2, open_findings: open,
  clean: !!head && open.length === 0 && (!need || (!!fix && fix.pushed === true)) && (!recheck || (recheck.findings || []).length === 0 || (!!recheck2 && (recheck2.findings || []).length === 0)) }
