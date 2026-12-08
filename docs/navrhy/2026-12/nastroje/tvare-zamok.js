export const meta = {
  name: 'tvare-zamok',
  description: 'Prieskum len na čítanie: päť úloh spracovania tvárí, ktoré čítajú aj zamknuté a vylúčené priečinky – mapa, návrh najmenšej bezpečnej opravy a dve nezávislé oponentúry',
  phases: [
    { title: 'Mapa', detail: 'čo päť úloh číta a zapisuje; ako appka dnes zaobchádza s tvárami zo zamknutých priečinkov' },
    { title: 'Návrh', detail: 'najmenšia bezpečná oprava bez mazania a bez zmeny databáz' },
    { title: 'Oponentúra', detail: 'bezpečnosť údajov; úplnosť a ďalšie čítania súborov' },
  ],
}

const SP = '<scratchpad>'
const D = SP + '/diag/tvare-zamok'
const TREE = SP + '/wt69/rel'
const K = TREE + '/app/src/main/kotlin/org/fossify/gallery'
const OPUS = 'claude-opus-5-5'

const COMMON = `Projekt: Android appka „Galéria+" (Kotlin, fork Fossify Gallery). Železné pravidlá: people.db, faces.db, extras.db a family.db sú NENAHRADITEĽNÉ (pomenované tváre) – žiadna zmena Room entít ani verzií, nič sa z nich nesmie zmazať ani poškodiť; zamknuté a vylúčené priečinky sa nikdy nespracúvajú, nezobrazujú ani neposielajú; nič nebeží trvalo na pozadí; žiadne nové knižnice. Appka sa tu nedá vyskúšať na telefóne.
Problém: úloha indexovania tvárí (faces/FaceIndexer) pred čítaním súboru kontroluje povolený rozsah (faces/IndexScope – zamknuté a vylúčené priečinky podľa nadradeného priečinka), ale päť ďalších úloh nie: faces/FaceRelinker.kt, faces/RelinkData.kt, faces/RefreshFaces.kt, faces/FaceReembedV2.kt, faces/FaceMetaBackfill.kt (mená a umiestnenie si over – môžu sa mierne líšiť). Čítajú teda aj súbory zo zamknutých priečinkov. Podklad, kde sa to našlo: ${SP}/diag/zamok-podpriecinky/mapa-kod.md (hľadaj „N2") a ${SP}/diag/zamok-podpriecinky/rozhodnutia-veduceho.md (D10: samostatná línia; úlohy smú zamknuté súbory len PRESKOČIŤ, z databáz nič nemazať).
Kód na čítanie (NIČ v ňom nemeň, nič nespúšťaj cez Gradle): ${TREE} = vetva rel-0.69 @ fc9e04859; zdrojáky ${K}. Odkazuj na SÚBOR a MENO FUNKCIE (číslo riadku len ako pomôcku).
Pravidlá písania: po slovensky, vecne, krátke vety, žiadne vymyslené fakty; čo si neoveril v kóde, označ „neoverené". Riadky najviac ~120 znakov. V /home/user/gallery ani v ${SP}/wt69/* nič nemeň, nič necommituj, nič nepushuj. Zapisuj len do ${D}.`

const MAP = {
  type: 'object',
  properties: {
    report_path: { type: 'string' },
    summary: { type: 'string' },
    tasks: { type: 'array', items: { type: 'object', properties: {
      name: { type: 'string' }, file: { type: 'string' },
      reads: { type: 'string' }, writes: { type: 'string' }, scope_check: { type: 'string' },
      skip_consequence: { type: 'string' },
    }, required: ['name', 'file', 'reads', 'writes', 'scope_check'] } },
    not_verified: { type: 'array', items: { type: 'string' } },
  },
  required: ['report_path', 'summary'],
}
const DESIGN = {
  type: 'object',
  properties: {
    report_path: { type: 'string' },
    summary: { type: 'string' },
    changes: { type: 'array', items: { type: 'object', properties: {
      file: { type: 'string' }, function: { type: 'string' }, change: { type: 'string' }, test: { type: 'string' },
    }, required: ['file', 'change'] } },
    decisions: { type: 'array', items: { type: 'object', properties: {
      id: { type: 'string' }, question: { type: 'string' }, options: { type: 'string' }, recommendation: { type: 'string' },
    }, required: ['id', 'question', 'recommendation'] } },
    risks: { type: 'array', items: { type: 'string' } },
    not_verified: { type: 'array', items: { type: 'string' } },
  },
  required: ['report_path', 'summary', 'changes'],
}
const CRIT = {
  type: 'object',
  properties: {
    report_path: { type: 'string' },
    verdict: { type: 'string', enum: ['zadať', 'zadať po úpravách', 'prepracovať'] },
    findings: { type: 'array', items: { type: 'object', properties: {
      severity: { type: 'string', enum: ['P1', 'P2', 'P3'] },
      title: { type: 'string' }, where: { type: 'string' }, scenario: { type: 'string' }, fix: { type: 'string' },
    }, required: ['severity', 'title', 'scenario', 'fix'] } },
    summary: { type: 'string' },
  },
  required: ['report_path', 'verdict', 'findings', 'summary'],
}
const short = (o, n) => JSON.stringify(o || {}).slice(0, n)

phase('Mapa')
const maps = await parallel([
  () => agent(`Si skúsený Android/Kotlin vývojár, robíš prieskum len na čítanie. ${COMMON}

ÚLOHA: napíš ${D}/mapa-ulohy.md. Pre každú z piatich úloh a pre FaceIndexer ako vzor:
 1. Kto a kedy ju spúšťa (services/IndexingService – ktorý TASK_*, automaticky / ručne, pravidlá batérie; iné volania).
 2. Ako si vyberá prácu (ktoré riadky z ktorej databázy, v akom poradí, po dávkach?) a ako počíta „ostáva" (helpers/PendingCounter, helpers/IndexStatus) – presné dotazy.
 3. Čo ČÍTA zo súborov fotiek: celé pixely (dekódovanie), EXIF, len existenciu / veľkosť / čas, alebo nič (len DB a MediaStore). Presne miesto v kóde.
 4. Čo ZAPISUJE: ktoré tabuľky v faces.db, people.db, extras.db, family.db (content_keys a pod.), čo MAŽE (aj nepriamo – napr. „súbor neexistuje → zmaž tváre"). Toto je kľúčové: nájdi každé mazanie a každé prepísanie.
 5. Kde má kontrolu rozsahu (IndexScope.allows / keepAllowed, Visibility) a kde nie.
 6. Čo by sa stalo, keby úloha súbory mimo povoleného rozsahu PRESKOČILA: ostanú staré riadky? vyhodnotí ich neskôr ako „chýbajúci súbor" a zmaže? zasekne sa počítadlo „ostáva" navždy? zmiešajú sa staré a nové vnorenia tvárí (v1 / v2) v zhlukovaní alebo v porovnávaní? rozbije sa prepojenie po presune súboru (relink)?
 7. Čo sa stane po ODOMKNUTÍ priečinka: doženie úloha preskočené súbory sama?
Na záver tabuľka úloha × (číta pixely, číta EXIF, zapisuje, maže, kontrola rozsahu dnes, dôsledok preskočenia). Vráť aj štruktúrovaný zoznam tasks.`,
    { label: 'mapa:ulohy', phase: 'Mapa', schema: MAP, model: OPUS, effort: 'high' }),
  () => agent(`Si skúsený Android/Kotlin vývojár, robíš prieskum len na čítanie. ${COMMON}

ÚLOHA: napíš ${D}/mapa-viditelnost.md – ako appka dnes zaobchádza s tvárami a osobami z fotiek v zamknutých a vylúčených priečinkoch, mimo samotných piatich úloh:
 1. faces/IndexScope a faces/FaceVisibility: čo presne skrývajú, čo mažú (keepAllowed – pre ktoré databázy sa volá a pre ktoré NIE), kedy sa volajú.
 2. Čo sa stane s už spracovanými tvárami, keď používateľ priečinok ZAMKNE (ostanú v faces.db? sú skryté v Ľuďoch, v osobe, v hľadaní, v počtoch, v návrhoch na zlúčenie, v zhlukovaní?) a keď ho ODOMKNE.
 3. Všetky ďalšie miesta, kde sa v súvislosti s tvárami číta SÚBOR fotky: výrezy tvárí a avatary (kto ich kreslí a z čoho – z uloženého výrezu alebo zo súboru?), obrazovka osoby, návrhy, zlúčenie, „Nie je to táto osoba", export a záloha osôb (family/PeopleBackup, safety/AutoBackup), Prepojený telefón (family/BundleBuilder – content_keys, čo posiela), Server pre PC. Pri každom: prejde filtrom viditeľnosti / rozsahu?
 4. Zhlukovanie a priraďovanie (kto číta vnorenia všetkých tvárí): rátajú sa do neho tváre zo zamknutých priečinkov? Môže sa tvár zo zamknutého priečinka prejaviť nepriamo (návrh osoby, počet fotiek osoby, titulná fotka osoby)?
 5. Existujúce testy, ktoré toto strážia (IndexScope, FaceVisibility, konvencie) a čo nestrážia.
 6. Rozdiel medzi zamknutým a vylúčeným priečinkom v týchto cestách.
Vráť report_path, summary, not_verified (pole tasks nevypĺňaj).`,
    { label: 'mapa:viditelnost', phase: 'Mapa', schema: MAP, model: OPUS, effort: 'high' }),
])
log('Mapy: ' + maps.filter(Boolean).map(m => String(m.summary).slice(0, 300)).join(' | '))

phase('Návrh')
const design = await agent(`Si softvérový architekt so skúsenosťou s Room a s ochranou údajov. ${COMMON}
Mapy kolegov: ${D}/mapa-ulohy.md a ${D}/mapa-viditelnost.md (súhrny: ${short(maps, 6000)}). Prečítaj ich celé a kľúčové tvrdenia si over v kóde.

ÚLOHA: napíš ${D}/navrh.md – najmenšiu bezpečnú opravu, po ktorej žiadna úloha spracovania tvárí nečíta súbor mimo povoleného rozsahu, a pritom:
 - z faces.db, people.db, extras.db ani family.db sa NIČ nezmaže ani neprepíše len preto, že súbor je (dočasne) zamknutý alebo vylúčený (preskočený súbor sa nesmie vyhodnotiť ako „chýbajúci"),
 - počítadlá „ostáva" a stav spracovania sa nezaseknú (preskočené súbory sa do „ostáva" nerátajú, alebo sa rátajú a používateľ vie prečo – navrhni a zdôvodni),
 - po odomknutí priečinka úlohy preskočené súbory doženú samy (bez nového stavu, ak sa dá),
 - nemieša sa nič, čo sa miešať nesmie (staré a nové vnorenia) – ak to hrozí, povedz presne kde a navrhni riešenie,
 - žiadna zmena Room entít ani verzií, žiadna nová knižnica, nič na pozadí.
Obsah: (1) pravidlo jednou vetou; (2) pre každú úlohu: presné miesto zmeny (súbor, funkcia), nové správanie, okrajové prípady; (3) ďalšie čítania súborov z mapy viditeľnosti, ktoré pravidlo porušujú – čo s nimi (v tejto línii / mimo); (4) testy: čisté testy výberu práce a počítadiel, statický test konvencie „každá úloha v faces/, ktorá otvára súbor fotky, ide cez IndexScope" (ako ho napísať, aby sa nedal ľahko obísť); (5) otvorené rozhodnutia pre vedúceho s odporúčaním; (6) riziká a čo sa nedá overiť bez telefónu; (7) rozdelenie na kroky (koľko, v akom poradí, ktoré súbory) a odhad veľkosti.
Vráť aj štruktúrovaný zoznam changes a decisions.`,
  { label: 'navrh:tvare', phase: 'Návrh', schema: DESIGN, model: OPUS, effort: 'high' })

phase('Oponentúra')
const CR = `Si nezávislý oponent. ${COMMON}
Posudzuješ návrh ${D}/navrh.md (mapy: ${D}/mapa-ulohy.md, ${D}/mapa-viditelnost.md). Tvrdenia návrhu si over v kóde. Nič neopravuj. Každý nález: miesto v návrhu, konkrétny scenár (stav → zlý výsledok), návrh úpravy. Svoju správu zapíš do súboru uvedeného nižšie a vráť štruktúrovaný výsledok.`
const crits = await parallel([
  () => agent(`${CR}

TVOJ UHOL: bezpečnosť nenahraditeľných údajov. Súbor správy: ${D}/oponentura-udaje.md. Hľadaj scenár, v ktorom po navrhnutej zmene (alebo aj dnes) príde používateľ o pomenovanú tvár, priradenie tváre k osobe, osobu, alebo sa údaje poškodia: preskočený súbor vyhodnotený ako zmazaný; úloha, ktorá po preskočení označí prácu za hotovú a už sa k nej nevráti; zmiešané vnorenia; prepojenie po presune (relink) v zamknutom priečinku; súbeh úloh; zamknutie alebo odomknutie priečinka UPROSTRED behu úlohy; vylúčený priečinok, ktorý používateľ neskôr zahrnie späť; rodinné prepojenie (content_keys) a záloha osôb. Over aj, že navrhnuté testy by tieto scenáre naozaj zachytili.`,
    { label: 'oponentura:udaje', phase: 'Oponentúra', schema: CRIT, model: OPUS, effort: 'high' }),
  () => agent(`${CR}

TVOJ UHOL: úplnosť. Súbor správy: ${D}/oponentura-uplnost.md. (1) Prejdi SÁM celý balík faces/ a všetko, čo sa týka tvárí inde (services/IndexingService, family/, safety/, activities s Ľuďmi a osobou, adaptéry) a nájdi každé miesto, kde sa otvára súbor fotky alebo sa číta jeho EXIF: je v návrhu? (2) Platí pravidlo po zmene naozaj pre VŠETKY úlohy a pre zamknuté aj vylúčené priečinky, vrátane podpriečinkov? (3) Počítadlá a stav spracovania: nájde sa stav, v ktorom appka trvalo hlási rozrobenú prácu alebo naopak „hotovo", hoci nie je? (4) Dá sa statický test z návrhu obísť? (5) Je rozdelenie na kroky uskutočniteľné a dá sa po každom kroku appka vydať? (6) Čo návrh sľubuje používateľovi (ak niečo) a je to pravda?`,
    { label: 'oponentura:uplnost', phase: 'Oponentúra', schema: CRIT, model: OPUS, effort: 'high' }),
])
return { maps, design, crits }
