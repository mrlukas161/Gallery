export const meta = {
  name: 'kritika-zadani-069',
  description: 'Nezávislá oponentúra zadaní línií E2a a E1a pre Galériu+ 0.69: úplnosť voči auditu, rozpory, fakty v kóde, riziká, pohľad používateľa; každý nález overí druhý agent',
  phases: [
    { title: 'Oponentúra', detail: 'šesť nezávislých pohľadov na zadania', model: 'claude-opus-5-5' },
    { title: 'Overenie', detail: 'každý súbor nálezov preverí druhý agent proti dokumentom a kódu', model: 'claude-opus-5-5' },
  ],
}

const SP = '<scratchpad>'
const Z = SP + '/zadania69'
const AUD = SP + '/diag/ui-069'
const UX = SP + '/plan-wt/docs/navrhy/2026-12/ux'

const COMMON = `Appka „Galéria+" (Android, Kotlin, fork Fossify Gallery) pripravuje verziu 0.69.0: hlavná obrazovka sa mení na štyri karty Fotky · Priečinky · Hľadať · Viac a zjednocuje sa ovládanie. Používateľ Lukáš sa sťažuje, že appka je „nejednotná, veľa obrazoviek a preklikov". Má v nej nenahraditeľné dáta (pomenované tváre) a appka sa pred vydaním NEDÁ vyskúšať na telefóne – chyby sa musia nájsť čítaním.

Vedúci vývoja napísal zadania pre programátorov (agentov). Programátor dostane LEN zadanie a podklady, na ktoré odkazuje – čo v zadaní nie je, to sa nespraví; čo je v ňom zle, spraví sa zle. Tvoja úloha je nájsť chyby v ZADANIACH skôr, než sa podľa nich začne programovať.

Dokumenty (čítaj ich naozaj celé, nie len začiatky):
- Spoločné pravidlá: ${Z}/SPOLOCNE.md
- Zadania línie E2a (zjednotenie; tri kroky na jednej vetve, beží súbežne s E1a krokmi 1–2): ${Z}/e2a-1.md (mazanie), ${Z}/e2a-2.md (spustenie spracovania s potvrdením, Nastavenia), ${Z}/e2a-3.md (slová, dialógy, drobnosti, brána)
- Zadania línie E1a (štyri karty; kroky 1–2 bežia súbežne s E2a, krok 3 až po zlúčení E2a): ${Z}/e1a-1.md (kostra a presun), ${Z}/e1a-2.md (Zbierky), ${Z}/e1a-3.md (Viac s odkazmi, zapojenie potvrdenia)
- Zadanie línie E0′, ktorá práve beží a zlúči sa PRED oboma (MainTab, Destinations, NavigationMap, FunctionMap): ${Z}/e0-1.md
- Rozhodnutia vedúceho: ${UX}/rozhodnutia-ui.md (OD-1…14, D1…14, A1–A30, nález N1) – novšie oddiely majú prednosť
- Audit kódu: ${AUD}/audit.md (súhrn; kap. 3 = C1–C48 čo sa môže stratiť, kap. 6 = navrhované zmeny zadaní E0-1…E3-15, kap. 7 = otázky Q1–Q10) a časti ${AUD}/audit-1-mapa.md (62 vstupov hlavnej obrazovky, externé vstupy X1–X23, spúšťače Nastavení S1–S30), ${AUD}/audit-2-presun.md, ${AUD}/audit-3-plan.md, ${AUD}/audit-4-mazanie-dialogy.md (45 ciest mazania), ${AUD}/audit-5-texty.md (41 nálezov k textom)
- Plán a oponentúra: ${UX}/plan-etapy.md (čísla riadkov v ňom neplatia), ${UX}/plan-kritika.md
- Kód: /home/user/gallery (strom 796bd5fdc = východisko 0.69; čísla riadkov v audite a zadaniach sa vzťahujú naň). Skratky ciest sú na začiatku audit.md. Rozbalená knižnica commons: ${AUD}/commons-aar.

Pravidlá práce: NIČ nemeň, nič necommituj, nespúšťaj Gradle (čítaj a grepuj). V ${SP}/wt69/ pracuje iný agent – nesiahaj tam. Rozhodnutia vedúceho (OD, D, A1–A30) nie sú predmetom kritiky – nehlás, že by si rozhodol inak; hlás len to, keď rozhodnutie vedie k strate dát, funkcie alebo vstupu, porušuje železné pravidlo, je nevykonateľné alebo si odporuje s iným rozhodnutím či zadaním.
Každý nález musí mať: presné miesto v zadaní (súbor a bod), čo je zle, dôkaz (citát z dokumentu alebo súbor:riadok z kódu, ktorý si naozaj čítal) a KONKRÉTNY návrh úpravy textu zadania (vetu alebo odsek, ktorý má vedúci doplniť alebo zmeniť). Nehlás štýl, pravopis ani vkus. Čo si neoveril, nehlás ako fakt – daj to do not_checked.
Závažnosť: P1 = podľa zadania by vznikla strata dát, strata funkcie alebo vstupu, únik cez filter viditeľnosti, alebo by sa práca nedala zlúčiť; P2 = programátor by bol uvedený do omylu, bod auditu nemá vykonávateľa, zadania si odporujú; P3 = nejasná formulácia, ktorá môže viesť k inému výsledku, než vedúci chce.`

const FINDINGS = {
  type: 'object',
  properties: {
    findings: { type: 'array', items: { type: 'object', properties: {
      id: { type: 'string' },
      severity: { type: 'string', enum: ['P1', 'P2', 'P3'] },
      kind: { type: 'string', enum: ['chýba', 'rozpor', 'nepravda', 'riziko', 'ux', 'nejasné'] },
      where: { type: 'string' },
      problem: { type: 'string' },
      evidence: { type: 'string' },
      proposed_edit: { type: 'string' },
    }, required: ['id', 'severity', 'kind', 'where', 'problem', 'evidence', 'proposed_edit'] } },
    coverage: { type: 'string' },
    checked: { type: 'string' },
    not_checked: { type: 'string' },
    summary: { type: 'string' },
  },
  required: ['findings', 'checked', 'summary'],
}

const VERDICTS = {
  type: 'object',
  properties: {
    verdicts: { type: 'array', items: { type: 'object', properties: {
      id: { type: 'string' },
      valid: { type: 'boolean' },
      severity: { type: 'string', enum: ['P1', 'P2', 'P3'] },
      why: { type: 'string' },
      evidence: { type: 'string' },
      final_edit: { type: 'string' },
    }, required: ['id', 'valid', 'why', 'final_edit'] } },
    missed: { type: 'array', items: { type: 'object', properties: {
      severity: { type: 'string', enum: ['P1', 'P2', 'P3'] },
      where: { type: 'string' }, problem: { type: 'string' }, evidence: { type: 'string' }, proposed_edit: { type: 'string' },
    }, required: ['severity', 'where', 'problem', 'evidence', 'proposed_edit'] } },
    summary: { type: 'string' },
  },
  required: ['verdicts', 'summary'],
}

const LENSES = [
  {
    key: 'uplnost-audit',
    title: 'Úplnosť voči auditu',
    prompt: `TVOJ POHĽAD: úplnosť voči auditu. Prejdi po jednom KAŽDÝ bod: C1–C48 (audit.md kap. 3), E1-1…E1-21, E2-1…E2-11, E3-1…E3-15 (kap. 6.2–6.4), Q1–Q10 (kap. 7), desať zistení (kap. 2) a riziká B1–B16 (audit-2-presun.md kap. 4). Ku každému nájdi, KTORÉ zadanie a ktorý bod ho rieši, alebo ktoré rozhodnutie ho výslovne odkladá (a kam). V poli coverage vráť celú tabuľku „bod → kde je vyriešený / odložený / CHÝBA". Nález je každý bod, ktorý nemá vykonávateľa ani výslovné odloženie, a každý bod, ktorý zadanie rieši INAK, než audit zistil v kóde (bez rozhodnutia, ktoré to vysvetľuje). Pozor na body, ktoré sa pri rozdelení E1a na tri kroky a E2a na tri kroky mohli stratiť medzi krokmi.`,
  },
  {
    key: 'uplnost-vstupy',
    title: 'Každý vstup má miesto',
    prompt: `TVOJ POHĽAD: nič sa nesmie stratiť. Prejdi po jednom všetkých 62 vstupov hlavnej obrazovky (audit-1-mapa.md tab. 1), externé vstupy X1–X23 (kap. 2), spúšťače Nastavení S1–S30 (kap. 3) a tabuľku „dnes → potom" plánu (plan-etapy.md kap. 1.4, riadky pre vydanie 0.69.0). Pre každý urč, kde bude PO KROKU 1, PO KROKU 2 a PO KROKU 3 línie E1a (a po E2a), a porovnaj s dodatkom v e1a-1.md, s e1a-2.md a e1a-3.md. Nález je: vstup, ktorý v niektorom stave nemá miesto (okrem toho, čo dodatok výslovne pripúšťa); vstup s dvoma miestami na kartách; vstup, ktorého podmienka viditeľnosti sa zmenou potichu zmení (napr. kedy je vidno Kôš, Obľúbené, Sféry, fotoaparát, „Zobraziť obsah všetkých priečinkov", dočasné zobrazenie skrytých); správanie pri výbere pre inú appku (PICK, GET_CONTENT, tapeta), widgete, odkaze na ploche a notifikáciách, ktoré zadanie nepokrýva; riadok NavigationMap/FunctionMap, ktorý podľa zadaní nikto neupraví. Over v kóde podmienky, na ktoré sa zadania odvolávajú (MainActivity refreshMenuItems, gotDirectories, setupPages, onBackPressedCompat). V coverage vráť tabuľku vstup → miesto po krokoch.`,
  },
  {
    key: 'rozpory-subeh',
    title: 'Rozpory a súbeh línií',
    prompt: `TVOJ POHĽAD: rozpory a súbežná práca. (1) Nájdi miesta, kde si zadania odporujú navzájom, so SPOLOCNE.md alebo s rozhodnutia-ui.md (rôzne mená tej istej veci, rôzne texty, rôzne podmienky, bod, ktorý jeden krok zakazuje a druhý vyžaduje). (2) Línie E2a (kroky 1–3) a E1a (kroky 1–2) bežia SÚČASNE na dvoch vetvách z toho istého základu a zlúčia sa v poradí E2a → E1a (krok 3 E1a začína zlúčením rel-0.69 s E2a). Zostav zoznam súborov, ktorých sa podľa zadaní dotknú OBE línie (Kotlin, layouty, menu, texty, testy, docs), a posúď, kde vznikne konflikt, ktorý sa nedá vyriešiť mechanicky, alebo kde jedna línia potichu rozbije predpoklad druhej (napr. E1a presunie kód, ktorý E2a medzitým zmenila; test, ktorý obe upravia; text alebo id, ktoré jedna zmaže a druhá používa; zákaz „NESIAHAJ na", pre ktorý sa bod toho istého zadania nedá splniť). (3) Skontroluj nadväznosť krokov: čo krok N potrebuje od kroku N−1 alebo od línie E0′ (podpisy Destinations, MainTab, NavigationMap, FunctionMap podľa e0-1.md; podpis IndexStartFlow a DeletePolicy pre krok 3 E1a) a či je to v zadaní zaručené. (4) Skontroluj, že overenie na konci každého kroku je vykonateľné (napr. či sa testy v balíku ui po kroku skompilujú; či nie je vyžadovaný beh, ktorý v danom stave nemôže prejsť) a že posledný krok každého behu má celú bránu.`,
  },
  {
    key: 'fakty-kod',
    title: 'Fakty proti kódu',
    prompt: `TVOJ POHĽAD: vecná správnosť. Zadania obsahujú desiatky tvrdení o dnešnom kóde („dnes X robí Y", súbor:riadok, mená funkcií, id pohľadov, kľúče textov, mená prefs) a predpokladov o tom, čo existuje (napr. ikona šípky v commons, kľúče textov commons, položky ponúk, getAlertDialogBuilder/setupDialogStuff, PhotoPathsAdapter.updateItems, IndexingService.TASK_STOP, texty a3_clip_size_main, unset_as_default_folder, compare_title, special_count, settings_*_holder id, RecentPaths.LIMIT). Over ich PROTI KÓDU v /home/user/gallery a proti rozbalenej knižnici commons – čo najviac, sústavne po zadaniach e2a-1, e2a-2, e2a-3, e1a-1, e1a-2, e1a-3. Nález je tvrdenie, ktoré neplatí alebo je nepresné tak, že programátora zavedie (zlá funkcia, zlý súbor, neexistujúci kľúč alebo id, podmienka opísaná naopak, správanie opísané inak, než kód robí), a pokyn, ktorý sa pre dnešný kód nedá vykonať tak, ako je napísaný. Drobný posun čísla riadku o pár riadkov nehlás. Osobitne over: celý tok mazania v DirectoryAdapter.askConfirmDelete/deleteFolders a MainActivity.deleteFolders (nález N1 a jeho oprava v e2a-1 bod 4 – je opísaný správne a je oprava úplná?); getter/setter tempSkip* a temporarilyShow* v Config a všetkých čitateľov; SettingsActivity riadky, na ktoré sa odvoláva e2a-2 (1017, 1273, 1329, 1359, 1622, 1672, 1180, 1216, 1304-1315, 1906-1921, 1428-1455, 1969-1985, 1725-1728, 1828); MapActivity titulok a filter (e2a-3 bod 1 r. 9); MainActivity miesta v e1a-1 (bod 2–13). V checked vráť zoznam overených tvrdení (stačí heslovite).`,
  },
  {
    key: 'rizika-pravidla',
    title: 'Riziká a železné pravidlá',
    prompt: `TVOJ POHĽAD: čo sa môže pokaziť používateľovi, keď programátor spraví PRESNE to, čo zadanie hovorí. (1) Dáta: mazanie (audit-4-mazanie-dialogy.md má 45 ciest – pre každú urč, čo bude robiť po E2a a po E1a kroku 3, a či ju niektoré zadanie pokrýva; hľadaj cestu, ktorá po zmene zmaže natrvalo bez potvrdenia, zmaže niečo iné než hovorí text, alebo sa zbehne s vysypaním Koša), Kôš po 30 dňoch, dočasný priečinok, zámky priečinkov, heslo na mazanie. (2) Súkromie: každý nový zoznam, počet, čip, pás a text – ide cez spoločný filter viditeľnosti (zamknuté, vylúčené, skryté)? Dočasné zobrazenie skrytých/vylúčených v pamäti procesu (A10) – nevznikne stav, v ktorom ostane zapnuté alebo sa vypne uprostred práce (viac aktivít, otočenie, návrat z inej appky, výber pre inú appku)? (3) Pozadie a výkon: nič trvalo na pozadí; ťažké výpočty len pri zobrazení karty s brzdou; ticker. (4) Životný cyklus: otočenie, obnova po zabití procesu, studený štart z notifikácie, widgetu a odkazu na priečinok, návrat z Nastavení po zmene úvodnej karty, PICK/GET_CONTENT/tapeta. (5) Spracovanie knižnice: jeden dialóg, mobilné dáta, chýbajúci model, zastavenie, beh počas behu – môže používateľ po zmene nechtiac stiahnuť model cez mobilné dáta, alebo naopak už nevie spustiť to, čo dnes vie? (6) Pravdivosť textov, ktoré zadania predpisujú. (7) Poistka: môžu testy, ktoré zadania žiadajú, prejsť aj vtedy, keď je funkcia rozbitá (test naoko)? Chýba dymový test pre riziko, ktoré sa bez telefónu inak neodhalí? Čítaj dotknutý kód, nie len dokumenty.`,
  },
  {
    key: 'pouzivatel',
    title: 'Pohľad používateľa',
    prompt: `TVOJ POHĽAD: Lukáš, ktorý appku pozná naspamäť a sťažuje sa na nejednotnosť a veľa preklikov. Podľa zadaní a dnešného kódu zostav pre najčastejšie úlohy tabuľku „počet ťuknutí a obrazoviek DNES → PO 0.69.0" (v coverage): otvoriť posledné fotky; otvoriť priečinok; hľadať v celej knižnici (z každej karty); otvoriť Ľudí, osobu, Miesta, Dokumenty, Spomienky, Obľúbené, Kôš, Sféru (snímanie aj hotové gule), Podobné a duplikáty; spustiť a zastaviť spracovanie knižnice; zapnúť Server pre PC a skopírovať adresu; Fotoaparát pre PC; Prepojený telefón; Nastavenia; zálohovať osoby; zmazať fotku, viac fotiek, priečinok; dočasne zobraziť skryté; zmeniť úvodnú kartu. Nález (kind „ux") je každá úloha, ktorá sa po zmene ZHORŠÍ (viac ťuknutí, horšie objaviteľná, iné meno než inde, dve miesta pre tú istú vec, miesto, ktoré nedáva zmysel), a každé miesto, kde zadania zavádzajú nejednotnosť (rôzne názvy, rôzny vzhľad riadkov, rôzne správanie toho istého gesta, text, ktorý nesedí s tým, čo sa stane). Navrhni konkrétnu úpravu zadania, ktorá to napraví BEZ rozšírenia rozsahu 0.69.0 (malá zmena umiestnenia, textu alebo správania), alebo vetu do zoznamu zmien, ktorá Lukášovi zmenu vysvetlí. Posúď aj: je zrozumiteľný jednorazový pás o rozdelení Domova a Preskúmať; nezaberú pevný pás nad Fotkami a riadok Zbierky príliš veľa miesta na 6,3″ displeji (1200×2670); čo uvidí na karte Hľadať (len dve karty?) a na karte Viac; či je zrejmé, že pole hore na Priečinkoch po novom filtruje. Tu smieš spochybniť aj rozhodnutie vedúceho, ak používateľovi zjavne škodí – označ to tak.`,
  },
]

const results = await pipeline(
  LENSES,
  (lens) => agent(
    `${COMMON}\n\n${lens.prompt}\n\nVráť štruktúrovaný výsledok. id nálezu v tvare ${lens.key}-1, ${lens.key}-2…`,
    { label: `kritik:${lens.key}`, phase: 'Oponentúra', schema: FINDINGS, model: 'claude-opus-5-5', effort: 'high' }
  ),
  (found, lens) => {
    if (!found || !found.findings || found.findings.length === 0) {
      log(`Pohľad ${lens.key}: žiadne nálezy.`)
      return { lens: lens.key, title: lens.title, found, verdicts: null }
    }
    return agent(
      `${COMMON}\n\nSi DRUHÝ, nezávislý posudzovateľ. Prvý oponent (pohľad „${lens.title}") našiel v zadaniach nálezy uvedené nižšie. Tvoja úloha je každý nález PREVERIŤ proti dokumentom a kódu a pokúsiť sa ho vyvrátiť: je tvrdenie pravdivé? Nerieši to už iný bod zadania, SPOLOCNE.md alebo rozhodnutie vedúceho (A1–A30)? Je navrhovaná úprava správna, vykonateľná a v rozsahu 0.69.0? Pri každom náleze vráť valid (true len ak si ho sám overil), dôvod, dôkaz (citát alebo súbor:riadok) a final_edit = presný text, ktorý má vedúci do zadania doplniť alebo zmeniť (uveď súbor a bod; ak nález neplatí, final_edit nechaj prázdny). Ak je závažnosť iná, než oponent uviedol, oprav ju. Ak pri overovaní narazíš na ďalšiu chybu zadaní, ktorú oponent prehliadol, pridaj ju do missed (len overené, s dôkazom).\n\nNálezy oponenta:\n${JSON.stringify(found.findings).slice(0, 60000)}`,
      { label: `overenie:${lens.key}`, phase: 'Overenie', schema: VERDICTS, model: 'claude-opus-5-5', effort: 'high' }
    ).then(v => ({ lens: lens.key, title: lens.title, found, verdicts: v }))
  }
)

const out = results.filter(Boolean).map(r => {
  const vmap = {}
  ;((r.verdicts && r.verdicts.verdicts) || []).forEach(v => { vmap[v.id] = v })
  const confirmed = ((r.found && r.found.findings) || []).filter(f => vmap[f.id] && vmap[f.id].valid)
    .map(f => ({ ...f, severity: vmap[f.id].severity || f.severity, verdict_why: vmap[f.id].why, verdict_evidence: vmap[f.id].evidence, final_edit: vmap[f.id].final_edit }))
  const rejected = ((r.found && r.found.findings) || []).filter(f => vmap[f.id] && !vmap[f.id].valid)
    .map(f => ({ id: f.id, problem: f.problem, why: vmap[f.id].why }))
  const unverified = ((r.found && r.found.findings) || []).filter(f => !vmap[f.id])
  return {
    lens: r.lens, title: r.title,
    summary: r.found && r.found.summary, coverage: r.found && r.found.coverage,
    checked: r.found && r.found.checked, not_checked: r.found && r.found.not_checked,
    confirmed, rejected, unverified,
    missed: (r.verdicts && r.verdicts.missed) || [],
    verify_summary: r.verdicts && r.verdicts.summary,
  }
})
log(`Oponentúra zadaní: potvrdených ${out.reduce((n, r) => n + r.confirmed.length, 0)}, zamietnutých ${out.reduce((n, r) => n + r.rejected.length, 0)}, doplnených pri overení ${out.reduce((n, r) => n + r.missed.length, 0)}.`)
return { lenses: out }
