export const meta = {
  name: 'audit-069',
  description: 'Audit kódu Galérie+ po zlúčení 0.68 pre etapu „štyri karty" (0.69): päť častí, každú preverí nezávislý kontrolór, redaktor zloží audit.md',
  phases: [
    { title: 'Audit', detail: 'päť čitateľov, každý jednu časť auditu', model: 'claude-opus-5-5' },
    { title: 'Preverenie', detail: 'nezávislý kontrolór každej časti overí tvrdenia v kóde a doplní, čo chýba', model: 'claude-opus-5-5' },
    { title: 'Zloženie', detail: 'redaktor zloží audit.md a zoznam zmien zadaní', model: 'claude-opus-5-5' },
  ],
}

const SP = '<scratchpad>'
const WT = SP + '/wt69/e0'
const UX = SP + '/plan-wt/docs/navrhy/2026-12/ux'
const OUT = SP + '/diag/ui-069'
const RULES = SP + '/zadania69/SPOLOCNE.md'

const COMMON = `Appka: Android „Galéria+" (Kotlin, fork Fossify Gallery). Pracovná kópia na čítanie: ${WT} (vetva ui069-e0 = hotová verzia 0.68.0, commit 2c765834b). V kóde NIČ nemeň, nič necommituj, nespúšťaj Gradle, nerob žiadne git operácie okrem čítania (git log, git show, git grep). Píš LEN do priečinka ${OUT}.
Kontext: verzia 0.69.0 zmení hlavnú obrazovku na štyri karty dole „Fotky · Priečinky · Hľadať · Viac" a zjednotí ovládanie. Plán vznikol nad kódom SPRED opráv 0.68, preto vedúci potrebuje presný audit dnešného kódu. Podklady (prečítaj, čo sa týka tvojej časti; pri rozpore platí skorší):
1. ${RULES} – pravidlá projektu (železné pravidlá, slovník, poistka).
2. ${UX}/rozhodnutia-ui.md – rozhodnutia vedúceho (OD-1…14, D1…14, poradie vydaní: 0.69.0 = E0′ + E2a + E1a).
3. ${UX}/plan-kritika.md – oponentúra plánu (Z1–Z3, D1–D14, d1–d8).
4. ${UX}/plan-etapy.md – realizačný plán (kap. 1.4 tabuľka „dnes → potom", 2.2 návrh kariet, etapy E1 a E2). Čísla riadkov v pláne NEPLATIA.
5. ${UX}/mapa.md – mapa obrazoviek spred 0.68 (východisko, treba overiť proti dnešnému kódu).
6. Zadania ďalších línií, ktoré z auditu vychádzajú: ${SP}/zadania69/e1a-1.md, ${SP}/zadania69/e1a-2.md, ${SP}/zadania69/e2a-1.md, ${SP}/zadania69/e0-1.md (časť B).
Čo sa zmenilo v 0.68: \`git -C ${WT} log --oneline 322f702dd..HEAD\` a posledný záznam v ${WT}/app/src/main/assets/changelog.html.
Požiadavky na audit: po slovensky, vecne, tabuľky; KAŽDÉ tvrdenie o kóde so súbor:riadok z dnešného kódu (cesty relatívne ku koreňu repozitára); čo si neoveril čítaním kódu, označ „neoverené". Nič si nedomýšľaj. Nenavrhuj nový dizajn – len zisti stav a priraď ho k plánu.`

const PARTS = [
  {
    key: 'mapa', file: 'audit-1-mapa.md',
    task: `ČASŤ 1 – Mapa hlavnej obrazovky dnes. Pre každú stránku pageru v MainActivity (Domov, Priečinky, Posledné, Preskúmať – over skutočné názvy a konštanty PAGE_* v kóde) a pre hornú lištu spíš KAŽDÝ vstup: dlaždica, karta, riadok, čip, položka ponuky ⋮ (všetky menu XML, ktoré MainActivity nafukuje, aj podmienené položky), pole hľadania, plávajúce tlačidlo, potiahnutie na obnovenie, dlhé podržanie. Tabuľka: stránka | vstup (text, ktorý vidí používateľ) | id pohľadu / položky menu (layout alebo menu súbor:riadok) | funkcia, ktorá ho obslúži (súbor:riadok) | cieľ (aktivita + extras a príznaky intentu, alebo účinok: služba, dialóg, schránka, prepínač v configu) | podmienka viditeľnosti (kedy sa vstup ukáže/skryje, vrátane filtra zamknutých a vylúčených priečinkov) | kam pôjde po E1a podľa tabuľky 1.4 plánu a rozhodnutí vedúceho (karta + miesto). Riadok, ktorý po E1a nemá miesto ani v pláne, ani v rozhodnutiach, označ **CHÝBA**. Potom druhá tabuľka – externé vstupy do appky (pravidlo 8 v pravidlách): výber pre inú appku (PICK, GET_CONTENT, viacnásobný výber), SET_WALLPAPER, VIEW, EDIT, REVIEW, widget, odkaz na priečinok na ploche, ťuknutia na notifikácie (všetky druhy), dialóg z PC pri onResume, galeriaplus://family/pair, skratky launchera (shortcuts.xml, ak sú): kde sa dnes spracujú (manifest + súbor:riadok), ktorú stránku pageru alebo obrazovku otvoria a čo musí prechod na štyri karty zachovať. Tretia tabuľka – vstupy v SettingsActivity, ktoré niečo SPÚŠŤAJÚ (nie voľby): riadok | id | funkcia | účinok.`,
    verify: `Urob NEZÁVISLÝ súpis a porovnaj ho s tabuľkami: (a) všetky menu XML, ktoré MainActivity nafukuje, a všetky vetvy spracovania položiek menu; (b) všetky setOnClickListener / setOnLongClickListener / setOnRefreshListener a obsluhy adaptérov na hlavnej obrazovke (MainActivity a triedy, ktoré jej stránky skladajú – nájdi ich cez layouty activity_main a vložené layouty); (c) všetky intent-filtre v AndroidManifest.xml a miesta, kde MainActivity číta intent (action, extras, data); (d) všetky PendingIntent smerujúce do MainActivity alebo na hlavnú obrazovku. Každý vstup zo súpisu musí mať riadok v tabuľke. Pri aspoň 30 riadkoch tabuľky over prečítaním obsluhy, že cieľ, extras a podmienka viditeľnosti sedia.`,
  },
  {
    key: 'presun', file: 'audit-2-presun.md',
    task: `ČASŤ 2 – Funkcie na presun a riziká E1a. (A) Pre každú budúcu kartu (PhotosTab, SearchTab, MoreTab a tenký FoldersTab – pozri plan-etapy.md kap. 2.2 a rozhodnutie OD-1) spíš funkcie MainActivity, ktoré jej patria: funkcia | súbor:riadok od–do | polia a cache, ktoré číta a zapisuje | odkiaľ sa volá (životný cyklus, callback, klik) | poznámka k presunu. Spíš VŠETKY členské polia MainActivity (názov, typ, riadok) a ku každému, ktoré stránky/funkcie ho používajú – z toho zoznam stavu zdieľaného medzi budúcimi kartami (napr. štatistiky a spomienky, ktoré číta Domov aj Preskúmať) a návrh spoločného držiaka stavu (D11). Funkcie, ktoré nepatria žiadnej karte (životný cyklus, povolenia, PICK, externé intenty, aktualizácie, prvé spustenie), daj do samostatnej tabuľky „ostáva v MainActivity". (B) Riziká pre E1a, ktoré vidíš v kóde a plán ani oponentúra ich nemajú: životný cyklus a obnovenie po zániku procesu (čo sa ukladá do savedInstanceState), otočenie, režim výberu pre inú appku (PICK/GET_CONTENT – čo sa v ňom skrýva), edge-to-edge odsadenia pod spodnou lištou (kde sa dnes nastavujú insets), MySearchMenu a jeho väzba na aktuálnu stránku, režim výberu viacerých položiek (action mode) pri prepínaní stránok, MyViewPager (potiahnutie medzi stránkami, offscreenPageLimit), brzdy načítania (čo sa načíta pri onResume a čo až pri zobrazení stránky). Ku každému riziku konkrétne miesto v kóde a čo má E1a spraviť.`,
    verify: `Nezávisle prejdi CELÚ MainActivity (a triedy v activities/main, ak existujú): (a) každé členské pole a každá funkcia musia byť v niektorej tabuľke (karta alebo „ostáva v MainActivity") – nájdi vynechané; (b) pri aspoň 25 funkciách over rozsah riadkov a to, ktoré polia naozaj používajú; (c) pri každom „zdieľanom stave" over, že ho naozaj číta viac stránok; (d) pri každom riziku over, že popisované miesto v kóde existuje a správa sa tak, ako audit tvrdí.`,
  },
  {
    key: 'plan', file: 'audit-3-plan.md',
    task: `ČASŤ 3 – Čo plán predpokladá a už neplatí, a kde sa čítajú kľúčové voľby. (A) Prejdi bod po bode etapy E0, E1 a E2 v plan-etapy.md a zadania e1a-1.md, e1a-2.md, e2a-1.md a ku každému bodu napíš: platí / už hotové v 0.68 / zmenené (ako, súbor:riadok). Osobitne over to, čo priniesli línie 0.68: RecentPaths.visible, PhotoGridState, IndexLimitNotice, TaskChain a „Zastaviť", ProcessingPolicy, PcCameraIdle, zmeny SearchActivity a SmartSearch z línie hľadania (isté / Menej isté / Zobraziť ďalšie), Sféra (idú jej dialógy cez getAlertDialogBuilder?), skúšobná kópia (safety/TestCopy – čo vypína), poistka (statické testy v conventions/, dymové testy v ui/, LaunchTable, docs/testy/poistka.md). (B) Všetky miesta v app/src/main, kde sa číta alebo zapisuje: config.showAll, start_page (a jeho getter/setter), konštanty PAGE_*, searchAllFilesByDefault, skipDeleteConfirmation, tempSkipDeleteConfirmation, tempSkipRecycleBin, useRecycleBin, DeleteWithRememberDialog, isDeletePasswordProtectionOn / handleDeletePasswordProtection. Tabuľka: kľúč | súbor:riadok | číta/zapisuje | v akej situácii. (C) Stav poistky: ktoré statické testy a tabuľky bude E1a/E2a musieť upraviť (názov testu, čo stráži, zoznam výnimiek a ich dnešná dĺžka).`,
    verify: `(a) Pre každý kľúč z časti B spusti vlastné vyhľadanie (git grep) v app/src/main aj v commons, ak ho appka číta cez config – každé miesto musí byť v tabuľke a žiadne navyše; (b) pri KAŽDOM verdikte „už hotové" a „zmenené" over v kóde, že to tak naozaj je; pri aspoň 15 verdiktoch „platí" over, že kód plánu neodporuje; (c) over zoznam testov poistky proti priečinkom app/src/test/kotlin/org/fossify/gallery/conventions a ui.`,
  },
  {
    key: 'mazanie', file: 'audit-4-mazanie-dialogy.md',
    task: `ČASŤ 4 – Mazanie a dialógy. (A) Každá cesta mazania v appke: MediaAdapter, DirectoryAdapter, ViewPagerActivity (prehliadač fotky), SearchActivity a jej adaptéry, PhotoPathsAdapter a obrazovky, ktoré ho používajú (Dokumenty, Pohyblivé fotky, Spomienky, Miesta…), Podobné a duplikáty, Ľudia a tváre (zmazanie osoby, tváre – to NIE sú fotky, ale spíš ich), Sféra, Kôš (obnoviť, vymazať natrvalo, vyprázdniť), widget, editor. Web servera pre PC sa to netýka, ale over, či cez neho mazať nejde. Tabuľka: miesto (súbor:riadok) | čo spustí mazanie (položka menu, tlačidlo) | aký dialóg ukáže (trieda, text – kľúč reťazca a jeho dnešné znenie) | ide do Koša? | čo robí pri zapnutom hesle na mazanie | čo pri vypnutom Koši | čo vo virtuálnych priečinkoch Obľúbené a Kôš | čo pri „nepýtať sa znova" a „preskočiť Kôš" | čo má byť po E2a podľa rozhodnutia OD-12 (Kôš + jedno potvrdenie; pri vypnutom Koši potvrdenie so slovom „natrvalo"; natrvalo sa maže len v Koši; mazanie po hesle musí tiež potvrdzovať). (B) Dialógy mimo pravidla: každé AlertDialog.Builder(, MaterialAlertDialogBuilder(, DatePickerDialog(, TimePickerDialog(, Dialog( a vlastné DialogFragmenty v app/src/main (súbor:riadok) – ide cez getAlertDialogBuilder + setupDialogStuff? Stráži ho už statický test (app/src/test/kotlin/org/fossify/gallery/conventions – nájdi test dialógov a jeho zoznam výnimiek)? (C) Dlhé podržanie: každé miesto so zoznamom alebo mriežkou – čo robí dlhé podržanie dnes (výber / kontextové menu / nič) a či to sedí s pravidlom „dlhé podržanie = výber" (aj Označiť tváre, OD-11).`,
    verify: `Nezávislý súpis: (a) git grep všetkých volaní mazania (deleteFiles, tryDeleteFiles, tryDeleteFileDirItem, deleteFolder, movePathsInRecycleBin, emptyTheRecycleBin, deleteDBPath, DeleteWithRememberDialog, DeleteFolderDialog, ContentResolver.delete, File.delete pri fotkách používateľa) v app/src/main – každé volanie dosiahnuteľné z UI musí byť v tabuľke; (b) git grep všetkých konštruktorov dialógov – porovnaj s časťou B a so zoznamom výnimiek testu; (c) pri KAŽDOM riadku tabuľky mazania over prečítaním kódu stĺpce „ide do Koša", „heslo", „vypnutý Kôš" – tieto stĺpce sú pre používateľa najcitlivejšie (ide o jeho fotky).`,
  },
  {
    key: 'texty', file: 'audit-5-texty.md',
    task: `ČASŤ 5 – Texty. Appka má byť celá po slovensky, s tykaním, so slovníkom projektu (pravidlo 4 v pravidlách) a úvodzovkami „…". Texty Galérie+ sú v app/src/main/res/values/strings_*.xml (slovenčina ako predvolená), zdedené texty Fossify v app/src/main/res/values/strings.xml (anglicky) a values-sk/strings.xml, a ďalšie prichádzajú z knižnice commons (AAR v Gradle cache – nájdi ho cez \`find ~/.gradle -name "commons*.aar"\`, rozbaľ do ${OUT}/commons-aar a čítaj res/values-sk/strings.xml a res/values/strings.xml; verziu knižnice zisti z ${WT}/gradle/libs.versions.toml). Spíš: (A) každý reťazec, ktorý používateľ VIDÍ a ktorý vyká (napr. „Chcete", „môžete", „Vaše", „prosím vyberte", rozkazovací spôsob v množnom čísle) – kľúč | súbor | dnešný text | návrh s tykaním; pri reťazcoch z commons napíš, či ich appka naozaj používa (git grep R.string.<kľúč> a @string/<kľúč> v app/src/main) – zaujímajú nás len používané, najmä dialógy mazania, povolení, Koša, hesla a nastavení (d2 v oponentúre); (B) každý výskyt „Fossify" v textoch, ktoré používateľ vidí (názov appky, O aplikácii, povolenia, zdieľanie, oznámenia) – kľúč | text | návrh; (C) slová mimo slovníka: iné pomenovania tej istej veci (napr. indexovanie / skenovanie namiesto „spracovanie knižnice"; tváre vs. ľudia; „odpadkový kôš" namiesto „Kôš"; „PC server" namiesto „Server pre PC"), anglické zvyšky a rovné úvodzovky "…" v slovenských textoch – kľúč | text | návrh; (D) texty natvrdo v Kotline (Toast, setTitle, setMessage s reťazcovým literálom v app/src/main/kotlin) – súbor:riadok | text; (E) ktoré z týchto textov sú v oblasti E2a (mazanie, dialógy, slová – pozri ${SP}/zadania69/e2a-1.md) a ktoré až neskôr.`,
    verify: `Nezávislé vyhľadanie: (a) v values-sk/strings.xml, values/strings_*.xml a v slovenských textoch commons hľadaj vykanie vlastnými vzormi (koncovky -te pri slovesách, „Vy", „Vás", „Vám", „Váš", „ste", „prosím") a porovnaj so zoznamom – čo chýba, doplň; čo je falošný poplach (napr. „mieste", „ešte"), vyhoď; (b) git grep -i fossify v res/ a v manifeste; (c) pri KAŽDOM reťazci z commons over, že ho appka naozaj používa alebo že ho ukáže obrazovka z commons, ktorú appka otvára; (d) pri aspoň 30 riadkoch over kľúč, súbor a presné znenie.`,
  },
]

const READ = {
  type: 'object',
  properties: {
    file: { type: 'string' },
    rows: { type: 'integer' },
    chyba: { type: 'array', items: { type: 'object', properties: { entry: { type: 'string' }, why: { type: 'string' } }, required: ['entry', 'why'] } },
    top: { type: 'array', items: { type: 'string' } },
    unverified: { type: 'array', items: { type: 'string' } },
    summary: { type: 'string' },
  },
  required: ['file', 'top', 'summary'],
}

const CHECK = {
  type: 'object',
  properties: {
    checked: { type: 'integer' },
    wrong: { type: 'array', items: { type: 'object', properties: {
      claim: { type: 'string' }, actual: { type: 'string' }, fixed_in_file: { type: 'boolean' },
    }, required: ['claim', 'actual', 'fixed_in_file'] } },
    missing_added: { type: 'array', items: { type: 'string' } },
    still_open: { type: 'array', items: { type: 'string' } },
    verdict: { type: 'string', enum: ['spoľahlivé', 'spoľahlivé po opravách', 'nespoľahlivé'] },
    summary: { type: 'string' },
  },
  required: ['checked', 'wrong', 'missing_added', 'verdict', 'summary'],
}

const FINAL = {
  type: 'object',
  properties: {
    file: { type: 'string' },
    top10: { type: 'array', items: { type: 'string' } },
    chyba: { type: 'array', items: { type: 'object', properties: {
      entry: { type: 'string' }, where_today: { type: 'string' }, proposal: { type: 'string' },
    }, required: ['entry', 'where_today', 'proposal'] } },
    plan_invalid: { type: 'array', items: { type: 'string' } },
    assignment_changes: { type: 'array', items: { type: 'object', properties: {
      file: { type: 'string' }, change: { type: 'string' }, why: { type: 'string' },
    }, required: ['file', 'change', 'why'] } },
    decisions_needed: { type: 'array', items: { type: 'string' } },
    risks: { type: 'array', items: { type: 'string' } },
    summary: { type: 'string' },
  },
  required: ['file', 'top10', 'chyba', 'plan_invalid', 'assignment_changes', 'summary'],
}

const results = await pipeline(
  PARTS,
  p => agent(
    `Si skúsený Android/Kotlin vývojár a robíš audit kódu pre vedúceho vývoja.\n${COMMON}\n\nTVOJA ÚLOHA – ${p.task}\n\nVýstup zapíš do súboru ${OUT}/${p.file} (nadpis, krátky úvod čo a ako si prešiel, tabuľky, na konci „Najdôležitejšie zistenia" a „Neoverené"). Potom vráť štruktúrovaný výsledok: file = cesta k súboru, rows = počet riadkov hlavnej tabuľky, chyba = vstupy bez miesta po E1a alebo iné veci, ktoré sa môžu stratiť, top = najviac 8 najdôležitejších zistení pre vedúceho (jedna veta, so súbor:riadok), unverified, summary.`,
    { label: `audit:${p.key}`, phase: 'Audit', schema: READ, model: 'claude-opus-5-5', effort: 'high' }
  ),
  (r, p) => agent(
    `Si nezávislý kontrolór auditu kódu. Iný vývojár napísal časť auditu do súboru ${OUT}/${p.file}. Podľa auditu sa bude prestavovať hlavná obrazovka appky a mazanie fotiek – chyba alebo vynechaný riadok v audite znamená stratenú funkciu alebo zmazané fotky. Tvoja úloha je audit VYVRÁTIŤ alebo opraviť, nie potvrdiť.\n${COMMON}\n\nZadanie, podľa ktorého časť vznikla: ${p.task}\n\nČO MÁŠ SPRAVIŤ: prečítaj súbor celý. ${p.verify}\nKaždú chybu oprav PRIAMO v súbore ${OUT}/${p.file} (nesprávny riadok, cieľ, extras, verdikt) a vynechané riadky doplň do príslušnej tabuľky; na koniec súboru pridaj oddiel „Zmeny po nezávislej kontrole" so zoznamom toho, čo si opravil a doplnil (aby bolo vidno, čo sa zmenilo). Čo sa ti nepodarilo rozhodnúť, nechaj v audite označené „neoverené" a vráť v still_open. Iné súbory needituj.\nAutor časti o svojej práci tvrdí (neber to ako dôkaz): ${JSON.stringify(r || {}).slice(0, 5000)}\nVráť: checked = koľko tvrdení si overil v kóde, wrong = čo bolo zle (claim, actual, fixed_in_file), missing_added = čo si doplnil, still_open, verdict, summary.`,
    { label: `preverenie:${p.key}`, phase: 'Preverenie', schema: CHECK, model: 'claude-opus-5-5', effort: 'high' }
  ).then(v => ({ key: p.key, file: `${OUT}/${p.file}`, read: r, check: v }))
)

const parts = results.filter(Boolean)
const dropped = PARTS.filter(p => !parts.find(x => x.key === p.key)).map(p => p.key)
if (dropped.length) log(`Audit: tieto časti skončili bez výsledku a v zloženom audite chýbajú: ${dropped.join(', ')}`)

phase('Zloženie')
const final = await agent(
  `Si redaktor auditu pre vedúceho vývoja appky „Galéria+".\n${COMMON}\n\nPäť častí auditu je hotových a nezávisle preverených: ${parts.map(x => x.file).join(', ')}${dropped.length ? ` (CHÝBAJÚ časti: ${dropped.join(', ')} – napíš to na začiatok auditu)` : ''}. Prečítaj ich CELÉ (aj oddiely „Zmeny po nezávislej kontrole") a zadania ${SP}/zadania69/e0-1.md (časť B), ${SP}/zadania69/e1a-1.md, ${SP}/zadania69/e1a-2.md, ${SP}/zadania69/e2a-1.md.\nNapíš ${OUT}/audit.md – jeden dokument, z ktorého budú pracovať programátori ďalších línií: (1) „Ako čítať audit" – zoznam piatich súborov častí a čo v ktorom je (časti NEKOPÍRUJ, odkazuj na ne); (2) „Desať najdôležitejších zistení" so súbor:riadok; (3) „Čo sa môže stratiť" – všetky riadky **CHÝBA** zo všetkých častí a ďalšie funkcie alebo vstupy bez miesta v pláne, ku každému kde je dnes a návrh, kam patrí podľa ducha rozhodnutí vedúceho (návrh označ ako návrh); (4) „Čo z plánu už neplatí" – krátko, s odkazom na časť 3; (5) „Rozpory medzi časťami" – ak si dve časti protirečia, rozhodni prečítaním kódu a napíš, čo platí; (6) „Navrhované zmeny zadaní" – pre každé zo zadaní e0-1.md (časť B), e1a-1.md, e1a-2.md, e2a-1.md konkrétne vety, ktoré treba doplniť, zmeniť alebo vypustiť, s dôvodom z auditu; (7) „Otázky na vedúceho" – len to, čo sa nedá rozhodnúť z rozhodnutia-ui.md a plánu.\nVýsledky kontrolórov (čo opravili, čo ostalo otvorené):\n${JSON.stringify(parts.map(x => ({ key: x.key, top: x.read && x.read.top, chyba: x.read && x.read.chyba, verdict: x.check && x.check.verdict, wrong: x.check && x.check.wrong && x.check.wrong.length, still_open: x.check && x.check.still_open, missing_added: x.check && x.check.missing_added }))).slice(0, 16000)}\nVráť štruktúrovaný výsledok (file, top10, chyba, plan_invalid, assignment_changes, decisions_needed, risks, summary).`,
  { label: 'zloženie:audit', phase: 'Zloženie', schema: FINAL, model: 'claude-opus-5-5', effort: 'high' }
)

return { parts: parts.map(x => ({ key: x.key, file: x.file, read: x.read, check: x.check })), dropped, final }
