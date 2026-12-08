export const meta = {
  name: 'kontrola-veduceho-069',
  description: 'Nezávislá kontrola posledných úprav vedúceho pred skúšobnou kópiou 0.69.0: kód (skrytie priečinka), vety zoznamu zmien, obsah stránky na vyskúšanie; každý nález sa nezávisle overí',
  phases: [
    { title: 'Kontrola', detail: 'tri nezávislé pohľady: kód, vety, stránka', model: 'claude-opus-5-5' },
    { title: 'Overenie', detail: 'vyvrátiť alebo potvrdiť každý nález', model: 'claude-opus-5-5' },
  ],
}

const SP = '<scratchpad>'
const WT = SP + '/wt69/rel'
const OLD = '/home/user/gallery'
const PAGE = SP + '/vysledok/069'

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
    verdict: { type: 'string', enum: ['confirmed', 'refuted', 'uncertain'] },
    evidence: { type: 'string' },
    action: { type: 'string' },
  },
  required: ['verdict', 'evidence', 'action'],
}

const COMMON = `Appka: Android galéria „Galéria+" (Kotlin, fork Fossify Gallery). Používateľ Lukáš ju nevie programovať, appka sa nedá vyskúšať na telefóne a sú v nej nenahraditeľné dáta (pomenované tváre). Verzia 0.69.0 mení hlavnú obrazovku na štyri karty dole: Fotky · Priečinky · Hľadať · Viac.

Pracovná kópia verzie 0.69.0: ${WT} (vetva rel-0.69, HEAD cb7c87ac5; posledné tri commity sú lokálne, ešte nepushnuté). Strom verzie 0.68.0 na porovnanie: ${OLD} (vetva rel-0.68, 796bd5fdc).

PRÍSNE PRAVIDLÁ PRE TEBA: obe kópie len ČÍTAJ. Nič nemeň, nič necommituj, nepushuj, nevytváraj súbory v repozitári, NESPÚŠŤAJ Gradle ani testy (stavia a testuje vedúci; testy už prešli). Používaj git log/show/diff, grep a čítanie súborov.

Železné pravidlá projektu sú v ${SP}/zadania69/SPOLOCNE.md (oddiel „Železné pravidlá") – prečítaj si ich. Najdôležitejšie: zamknuté a vylúčené priečinky sa nikdy nezobrazujú; nič nebeží trvalo na pozadí; texty po slovensky, tykanie, úvodzovky „…“; slovník: Spracovanie knižnice, Ľudia / osoba / tvár, Dokumenty, Pohyblivé fotky, Spomienky, Miesta, Podobné a duplikáty, Kôš, Server pre PC, Sféra, Prepojený telefón.

Nález hlás len vtedy, keď ho vieš doložiť (súbor a riadok, presný citát). Závažnosť: P1 = pád, strata dát alebo zobrazenie zamknutého/vylúčeného obsahu; P2 = funkcia nefunguje alebo veta používateľovi tvrdí nepravdu, ktorá ho pomýli; P3 = drobnosť (nepresnosť, štýl, preklep). Nevymýšľaj nálezy, aby si niečo odovzdal – prázdny zoznam je v poriadku. Do „checked" napíš, čo si skutočne overil a ako; do „not_checked", čo si overiť nevedel.`

const REVIEWS = [
  {
    key: 'kod',
    prompt: `${COMMON}

TVOJA ÚLOHA: nezávislá kontrola jedného malého commitu vedúceho: \`git -C ${WT} show 20969cfc5\` („Priečinky: skrytie priečinka porovná podpis viditeľnosti hneď").

Súvislosti (prečítaj si kód, nie len diff): tesne pred ním bola zlúčená línia opráv „brana069" (commity 6956dd49e..3ff1d1392, zlúčenie ae6cf77da; tú už dvakrát kontrolovali iní, nie je to tvoja úloha, ale musíš jej rozumieť). Zaviedla: \`helpers/Visibility.kt\` – \`Visibility.signature(context)\` (podpis zamknutých, vylúčených a zahrnutých priečinkov + počítadlo zmien .nomedia \`NoMediaChanges\`); \`activities/main/MainScreenState.kt\` – \`syncVisibility(signature)\`, \`visibilityChanged()\`, \`contentChanged(signature)\`, \`onVisibilityLost\`, \`onInvalidated\`; \`activities/MainActivity.kt\` – súkromná \`syncVisibility()\` volaná v \`onResume\` a v \`onTabSelected\`, \`refreshItems()\`; \`activities/main/PhotosTab.kt\` – \`onVisibilityLost()\` (vyprázdni mriežku Fotiek a pás Spomienky). Hlavná obrazovka používa starý \`androidx.viewpager.widget.ViewPager\`: susedná karta žije mimo obrazovky a pri potiahnutí prstom ju vidno skôr, než príde \`onPageSelected\`.

Čo commit rieši: \`adapters/DirectoryAdapter.kt\` – \`hideFolder(path)\` pri VYPNUTOM zobrazení skrytých po \`addNoMedia\` zavolá len \`listener?.updateDirectories(newDirs)\`, nie \`refreshItems()\`. Podpis viditeľnosti sa tak porovnal až pri prepnutí karty a susedná karta Fotky pri potiahnutí ešte ukazovala fotky práve skrytého priečinka. Commit pridáva do \`MainActivity.updateDirectories\` riadok \`runOnUiThread { syncVisibility() }\`, dymový test \`VisibilityChangeSmokeTest.skrytieNaPriecinkochSusedneFotkyHnedBezPrepnutia\`, statickú stráž \`MainStateThreadTest.updateDirectoriesPorovnaPodpisNaHlavnomVlakne\` a dve vety v docs/testy/poistka.md. Vedúci overil spustením: s úpravou prejde 11 z 11 testov oboch tried; s pôvodným MainActivity.kt zlyhajú presne dva nové testy.

Prever a hľadaj chyby:
(a) VŠETCI volajúci \`updateDirectories\` (aj mimo DirectoryAdapter, aj iné implementácie rozhrania DirectoryOperationsListener) a z akého vlákna volajú; či nové volanie niekde nespôsobí nechcené vyprázdnenie Fotiek alebo zbytočnú prácu (napr. volanie v cykle pre každý priečinok).
(b) Životný cyklus: volanie pred nastavením kariet, pri výbere pre inú appku (PICK, GET_CONTENT), v núdzovom režime (len Priečinky), po zničení aktivity, pri otočení; môže \`syncVisibility()\` v týchto stavoch spadnúť alebo siahnuť na neinicializované pole?
(c) Opätovný vstup a slučky: \`syncVisibility\` → \`visibilityChanged\` → \`onVisibilityLost\` / \`onInvalidated\` → \`refreshShownTab\` → \`onShown\` karty … môže sa cez to znova zavolať \`updateDirectories\` alebo \`getDirectories\` tak, že vznikne slučka alebo dvojité načítanie?
(d) Cena na hlavnom vlákne: \`Visibility.signature\` číta \`SharedPreferences.all\`; ako často sa \`updateDirectories\` volá.
(e) Súkromie: dosiahne úprava cieľ pre skrytie jedného aj viacerých priečinkov (\`toggleFoldersVisibility\`, \`hideFolders\`, prvé skrytie s vysvetľujúcim dialógom, zamknutý priečinok cez \`handleLockedFolderOpening\`)? Existuje na karte Priečinky alebo v ponuke hlavnej obrazovky ešte INÁ cesta, ktorou sa zmení, čo sa smie ukázať (zámok, vylúčenie, zahrnutie, skrytie, odkrytie, dočasné zobrazenie skrytých/vylúčených), a ktorá neskončí v \`refreshItems()\`, \`updateDirectories()\` ani v \`mState.visibilityChanged()\` / \`syncShowHidden\`? Ak áno, je to nález (uveď presnú cestu).
(f) Testy: je nový dymový test zmysluplný (overuje správnu vec, nie náhodu)? Dáva statická stráž zmysel? Sedia komentáre v kóde s tým, čo kód robí? Riadky ≤ 120 znakov.
(g) Známe a vedúcim ODLOŽENÉ do 0.69.1 (nehlás ako nález, iba ak máš dôkaz, že ide o P1/P2, ktoré nemôže počkať): presun obsahu priečinka (\`DirectoryAdapter.copyMoveTo\`) alebo jednotlivých fotiek do zamknutého/vylúčeného/skrytého priečinka nezmení podpis, takže staré náhľady na Fotkách ostanú do nového výsledku. V 0.68 \`refreshItems\` zoznam „Posledné" nezneplatnil vôbec.`,
  },
  {
    key: 'vety',
    prompt: `${COMMON}

TVOJA ÚLOHA: nezávislá kontrola zoznamu zmien verzie 0.69.0, ktorý uvidí používateľ v appke: súbor ${WT}/app/src/main/assets/changelog.html, blok 0.69.0 (prvý blok v súbore). Vedúci v commite cb7c87ac5 prepísal sedem viet (\`git -C ${WT} show cb7c87ac5\`), lebo predchádzajúca krížová kontrola našla nepresnosti. Tvoja kontrola je posledná pred tým, než zoznam uvidí Lukáš.

1. Každé FAKTICKÉ tvrdenie v celom bloku 0.69.0 (všetkých 11 odrážok aj riadok „Vyskúšaj") over proti kódu v ${WT} (HEAD cb7c87ac5) a tam, kde veta hovorí o zmene oproti minulosti, aj proti stromu 0.68.0 v ${OLD}. Ku každej prepísanej vete si výslovne zapíš dôkaz (súbor:riadok). Zvlášť dôkladne:
 - vysvetlenie nad lištou po aktualizácii: dve tlačidlá „Rozumiem“ a „Čo je nové“, po ťuknutí na ktorékoľvek zmizne natrvalo (MainActivity setupTabsNotice / dismissTabsNotice a súvisiace);
 - Kôš: na hlavnej obrazovke sa už neotvára z ponuky ⋮, v albume „Otvoriť Kôš“ ostáva (menu_main*.xml, menu_media.xml, MediaActivity);
 - karta Hľadať: čo presne ukazuje; nápoveda poľa (presný text v zdrojoch); kde sú Dokumenty, Špeciálne fotky, Obľúbené (activities/main/CollectionsRules.kt); pole hore otvorí hľadanie v knižnici z každej karty; výnimka na Priečinkoch a PRESNÝ názov riadku v Nastaveniach, ktorý veta cituje;
 - úvodná karta: presný názov riadku „Obrazovka po spustení“, ponúkané karty, prevod starých hodnôt (Domov/Preskúmať → Hľadať, Posledné → Fotky; activities/main/MainTab.kt), správanie Späť (activities/main/MainScreenRules.kt, funkcia back), zachovanie karty pri otočení a či v 0.68 naozaj skočila na úvodnú;
 - mazanie priečinka: čo sa maže, čo hovorí potvrdenie pri zapnutom a pri vypnutom Koši, podpriečinky, vynechanie zamknutých pri hromadnom mazaní, Obľúbené, oprava s Košom vo výbere;
 - súkromie: „Keď priečinok zamkneš, vylúčiš alebo skryješ – aj v Nastaveniach alebo v albume – jeho fotky zmiznú z karty Fotky aj z pásu Spomienky hneď, nie až po novom načítaní. To isté platí po vypnutí zobrazenia skrytých.“ Over každú z ciest (zámok na Priečinkoch; vylúčenie na Priečinkoch aj v Nastaveniach; skrytie na Priečinkoch aj v albume; vypnutie zobrazenia skrytých v ponuke aj v Nastaveniach) v kóde: helpers/Visibility.kt, activities/main/MainScreenState.kt, MainActivity (syncVisibility, refreshItems, updateDirectories, onResume, onTabSelected), activities/main/PhotosTab.kt (onVisibilityLost), MemoryStrip. Je veta pravdivá pre všetky vymenované cesty? Nesľubuje viac, než kód robí?
 - karta Viac: vymenované riadky a ich poradie, ktoré sú „zatiaľ odkazmi“ do Nastavení, bodka a riadok „Zastaviť spracovanie“;
 - spracovanie knižnice: otázka pred ručným spustením, čo sa dá na mobilných dátach, rozpis s tlačidlom „Spracovať všetko“.
2. Každý názov prvku v úvodzovkách („Rozumiem“, „Čo je nové“, „Otvoriť Kôš“, „Obrazovka po spustení“, „Na karte Priečinky hľadať v knižnici“, „Zastaviť spracovanie“, „Spracovať všetko“, „Dočasne zobraziť vylúčené“, „Zobraziť obsah všetkých priečinkov“, „Vymazať cache“, „Kopírovať adresu“ a ďalšie) musí presne sedieť s textom v zdrojoch appky tak, ako ho uvidí používateľ so slovenským telefónom (pozor na prednosť values-sk pred values pri textoch z knižnice commons).
3. Chýba v bloku niečo, čo sa pre používateľa oproti 0.68 viditeľne zmenilo zlúčením línie brana069 (6956dd49e..3ff1d1392) alebo commitom 20969cfc5 a čo by ho prekvapilo? Opravy chýb, ktoré vznikli až vo vývoji 0.69 a v 0.68 neboli, do zoznamu NEPATRIA.
4. Jazyk a forma: slovenčina, tykanie, úvodzovky „…“ (nie "…"), slovník projektu, preklepy, čiarky, zrozumiteľnosť pre neprogramátora. HTML: značky li, b, span, div, ul uzavreté, blok 0.68.0 a staršie nezmenené (porovnaj s \`git -C ${WT} diff 6956dd49e cb7c87ac5 -- app/src/main/assets/changelog.html\`).`,
  },
  {
    key: 'stranka',
    prompt: `${COMMON}

TVOJA ÚLOHA: nezávislá kontrola obsahu stránky, na ktorej Lukáš dostane výsledok 0.69.0 a zoznam vecí na vyskúšanie v skúšobnej kópii. Zdroje stránky (čítaj tieto, nie vygenerované HTML): ${PAGE}/obsah.py (NEWS = vety noviniek po skupinách, MOVES = čo sa kam presunulo, TESTS = 47 položiek na vyskúšanie, TAPS = tabuľka „Koľko ťuknutí", GROUPS = skupiny položiek) a ${PAGE}/fakty.json (úvod, čísla, čo treba od Lukáša, rozhodnutia, známe drobnosti, čo bude ďalej). Zástupné texty __TESTY__, __UI__, __KEDY__ doplní vedúci po záverečnom overení – tie nehlás.

Staršiu verziu obsahu už kontroloval iný recenzent; záloha spred jeho nálezov je ${PAGE}/obsah.py.pred-branou a ${PAGE}/fakty.json.pred-branou (a ${PAGE}/fakty.json.pred-presunom). Teba zaujíma najmä to, čo je NOVÉ alebo ZMENENÉ (porovnaj diffom), a celá tabuľka TAPS:

1. Tabuľka TAPS (17 úloh): pre KAŽDÝ riadok spočítaj ťuknutia od otvorenia appky na úvodnej obrazovke po cieľ vo verzii 0.68.0 (strom ${OLD}: úvodná obrazovka podľa predvoleného nastavenia 0.68) a vo verzii 0.69.0 (strom ${WT}) z kódu, layoutov a ponúk. Porovnaj s číslami a poznámkou v riadku aj s hodnotením (lepšie / rovnako / viac). Pri každom riadku, kde ti vyjde iné číslo, uveď presnú cestu ťuknutí s dôkazom (súbor:riadok). Over aj súhrnnú vetu, ktorú z tabuľky počíta ${PAGE}/build.py.
2. Päť nových položiek TESTS: priecinky-premenovanie, mazanie-kos-vysypanie, mazanie-oblubene-potvrd, sukromie-vylucenie-nastavenia, hladat-rychlost. Pri každej over v kóde ${WT}, že postup („h") sa dá presne takto urobiť (názvy tlačidiel a riadkov sedia so zdrojmi) a že očakávaný výsledok („m") je pravdivý. Over aj pole „k": „kopia" = dá sa vyskúšať v skúšobnej kópii (balík sk.havrila.galeria.debug: vlastné databázy osôb, obľúbených, Koša a nastavení, fotky zdieľa s ostrou appkou; spracovanie knižnice v nej Lukáš nespúšťa), „ostra" = až po aktualizácii ostrej appky, „obe". Je niektorá položka v kópii nebezpečná pre skutočné fotky bez varovania?
3. Vety, ktoré sa zmenili oproti zálohe (NEWS, MOVES, vysvetlenie skúšobnej kópie v GROUPS) – over ich proti kódu ${WT}; veta o súkromí v NEWS je tá istá ako v zozname zmien v appke.
4. fakty.json: rozhodnutia („decisions") a známe drobnosti („known") – sú pravdivé voči kódu? Zvlášť nová drobnosť o presune fotiek do zamknutého, vylúčeného alebo skrytého priečinka („V 0.68 to trvalo dlhšie“: v 0.68 MainActivity.refreshItems volal len getDirectories() a zoznam „Posledné" mal brzdu RECENT_CACHE_MAX_AGE) a veta o „Zastaviť spracovanie“ a polohe z obrazovky Miesta. Sedí „need" (čo má Lukáš urobiť) s tým, že skúšobná kópia 0.69 sa nainštaluje cez kópiu 0.68 (versionCode 95 > 94, rovnaký ladiaci podpis) a ostrej appky sa nedotkne?
5. Jazyk: slovenčina, tykanie, úvodzovky „…“, slovník projektu, žiadny programátorský žargón (cache, commit, vlákno, stream…), preklepy. Stránku číta neprogramátor na telefóne – nahlás vety, ktorým by nerozumel, s návrhom znenia.
Ku každému nálezu uveď presný text, ktorý treba zmeniť, a navrhované nové znenie.`,
  },
]

phase('Kontrola')
const results = await pipeline(
  REVIEWS,
  r => agent(r.prompt, { label: 'veduci069:' + r.key, phase: 'Kontrola', schema: FINDINGS, model: 'claude-opus-5-5', effort: 'high' }),
  (review, r) => {
    if (!review) return { key: r.key, review: null, findings: [] }
    const fs = review.findings || []
    return parallel(fs.map((f, i) => () =>
      agent(`${COMMON}

TVOJA ÚLOHA: si nezávislý overovateľ. Iný recenzent (pohľad „${r.key}") nahlásil nález uvedený nižšie. Pokús sa ho VYVRÁTIŤ: prečítaj si uvedené miesta v kóde alebo v texte a rozhodni, či nález naozaj platí. Pri nálezoch k tabuľke ťuknutí si cestu spočítaj sám v oboch stromoch. Verdikt „confirmed" daj len vtedy, keď si chybu sám overil a vieš ju doložiť (súbor:riadok, citát); „refuted", keď vieš doložiť, že neplatí; „uncertain", keď sa to z kódu rozhodnúť nedá. Do „action" napíš, čo má vedúci presne urobiť (pri texte presné nové znenie), alebo „nič".

Zdroje stránky na vyskúšanie: ${PAGE}/obsah.py, ${PAGE}/fakty.json, ${PAGE}/build.py. Zoznam zmien: ${WT}/app/src/main/assets/changelog.html.

NÁLEZ (JSON):
${JSON.stringify(f, null, 1)}`,
        { label: 'veduci069:' + r.key + ':overenie' + (i + 1), phase: 'Overenie', schema: VERDICT, model: 'claude-opus-5-5', effort: 'high' })
        .then(v => ({ ...f, verdict: v }))
    )).then(vs => ({ key: r.key, review: { checked: review.checked, not_checked: review.not_checked }, findings: vs.filter(Boolean) }))
  }
)

const out = results.filter(Boolean)
const all = out.flatMap(x => x.findings.map(f => ({ key: x.key, ...f })))
const confirmed = all.filter(f => f.verdict && f.verdict.verdict === 'confirmed')
const uncertain = all.filter(f => f.verdict && f.verdict.verdict === 'uncertain')
const missing = REVIEWS.map(r => r.key).filter(k => !out.find(x => x.key === k && x.review))
log(`Kontrola úprav vedúceho: nálezov ${all.length}, potvrdených ${confirmed.length}, neistých ${uncertain.length}, chýbajúce pohľady: ${missing.join(', ') || 'žiadne'}.`)
return { results: out, counts: { all: all.length, confirmed: confirmed.length, uncertain: uncertain.length }, missing }