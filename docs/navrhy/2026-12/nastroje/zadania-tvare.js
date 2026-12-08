export const meta = {
  name: 'zadania-tvare',
  description: 'Línia „tváre a zámky" (úlohy tvárí nečítajú zamknuté a vylúčené priečinky, mená sa nestratia): dve doplnkové mapy kódu, zmluva mien, zadania krokov 1–8, dve nezávislé kontroly a dopracovanie',
  phases: [
    { title: 'Doplnkové mapy', detail: 'presuny a relinker (R11, R12); osoby, prepojený telefón, obnova a prepočet v2 (R9, R10a, R13)' },
    { title: 'Zadania', detail: 'zmluva mien a krok 1, potom súbežne kroky 2 až 8' },
    { title: 'Kontrola', detail: 'strata mien a súkromie; úplnosť a uskutočniteľnosť' },
    { title: 'Dopracovanie', detail: 'zapracovanie potvrdených nálezov' },
    { title: 'Kontrola dopracovania', detail: 'nezávislé overenie opráv' },
  ],
}

const SP = '<scratchpad>'
const D = SP + '/diag/tvare-zamok'
const DZ = SP + '/diag/zamok-podpriecinky'
const Z = SP + '/zadaniaTvare'
const TREE = SP + '/wt69/rel'
const OPUS = 'claude-opus-5-5'

const COMMON = `Projekt: Android appka „Galéria+" (Kotlin, fork Fossify Gallery, repo mrlukas161/Gallery). Appka sa tu nedá vyskúšať na telefóne. V appke sú nenahraditeľné dáta (people.db, faces.db, extras.db, family.db – pomenované tváre): žiadna zmena Room entít, stĺpcov ani verzií týchto databáz; \`git status --short app/schemas\` musí ostať prázdny.
Línia „tváre a zámky": úlohy spracovania tvárí (preklopenie presunutých fotiek, dopočítanie kľúčov, „Prepracovať tváre", fronta po otočení, denná oprava odtlačkov, dopĺňanie údajov, prepočet odtlačkov na v2) a mená z prepojeného telefónu dnes čítajú aj súbory v zamknutých a vylúčených priečinkoch. Línia to odstráni tak, aby sa pritom nestratilo žiadne meno a aby sa osoba, ktorá je celá v zamknutom priečinku, neukázala.
Podklady (čítaj celé; pri rozpore platí skorší):
 1. ${D}/rozhodnutia-veduceho.md – ZÁVÄZNÉ: zásady Z1 a Z2, rozhodnutia R1–R13, R9a, R9b a R10a, prijaté nálezy, čo do línie nepatrí, osem krokov, zoznam testov.
 2. ${D}/oponentura-udaje.md (nálezy 1–9) a ${D}/oponentura-uplnost.md (N1–N15) – nálezy s dôkazmi v kóde.
 3. ${D}/navrh.md – pôvodný návrh (pravidlo, ScopeWork, zmeny po úlohách, statický test, kroky). Kde sa líši od rozhodnutí vedúceho, neplatí.
 4. ${D}/mapa-ulohy.md a ${D}/mapa-viditelnost.md – mapy kódu.
 5. ${DZ}/rozhodnutia-veduceho.md – rozhodnutia susednej línie „zámok" (D10, D16), len kvôli koordinácii.
Kód na čítanie (NIČ v ňom nemeň): ${TREE} = vetva rel-0.69 @ fc9e04859. Línia vyjde z origin/rel-0.69 až po vydaní 0.69.0; dovtedy sa do rel-0.69 zlúčia línie E2a (mazanie, potvrdenia, texty) a E1a (štyri karty). Balíky faces/ a family/ nemenia, ale menia extensions/Activity.kt, adapters/*, activities/*, helpers/Config.kt a SettingsActivity. Pri súboroch mimo faces/ a family/ sa preto pozri aj na \`git -C ${TREE} diff fc9e04859 origin/ui069-e2a -- <cesta>\` a \`git -C ${TREE} diff fc9e04859 origin/ui069-e1a -- <cesta>\` (len čítaj, nič neprepínaj). V textoch odkazuj na SÚBOR a MENO FUNKCIE, číslo riadku len ako pomôcku.
Spoločné pravidlá projektu (železné pravidlá, git, prostredie, overovanie cez gw.sh, výsledok kroku): ${SP}/zadania69/SPOLOCNE.md – platia aj pre túto líniu, ak zadanie nepovie inak.
Pravidlá písania: po slovensky, vecne, krátke vety, žiadne vymyslené fakty; čo si neoveril v kóde, označ „neoverené". Riadky najviac ~120 znakov. V /home/user/gallery ani v ${SP}/wt69/* nič nemeň, nič necommituj, nič nepushuj.`

const DOC = {
  type: 'object',
  properties: {
    files: { type: 'array', items: { type: 'string' } },
    summary: { type: 'string' },
    decisions_needed: { type: 'array', items: { type: 'string' } },
    not_verified: { type: 'array', items: { type: 'string' } },
  },
  required: ['files', 'summary'],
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

phase('Doplnkové mapy')
const maps = await parallel([
  () => agent(`Si skúsený Android/Kotlin vývojár, robíš prieskum len na čítanie. ${COMMON}

ÚLOHA: napíš ${Z}/mapa-presuny.md – podklad pre kroky 2 a 3 (rozhodnutia R2, R7, R11, R12, nálezy 3, 4, 5, N2, N3, N11).
 1. Relinker dnes: faces/FaceIndexer.index → FaceRelinker.relink → hľadanie kandidátov → RelinkPlanner.plan / decide → FaceRelinker.apply. Pre každý krok: čo číta zo súboru starej a novej cesty (stat, kľúč keyFor, RelinkData.rawGeometry, dekódovanie), čo zapisuje a do ktorej databázy a tabuľky (faces.media_full_path a media_store_id, indexed_photos, content_keys, odkazy vo family.db, face_space, FaceRefreshQueue, značky dopĺňania údajov), všetky výsledky (Outcome), ako sa rieši kolízia (nová cesta už má tváre – Move(deleteIds) / Transfer), čo robí reallyMissingTester, hiddenTwin, loadReferencedIds. Vyznač presne, ktoré čítania kandidáta sú nutné len na OVERENIE zhody a ktoré aj na ZÁPIS.
 2. Švík pre R11 a R12: navrhni najmenšiu zmenu, ktorou sa dá tá istá rozhodovacia a zápisová cesta použiť pre dvojicu stará → nová cesta BEZ čítania nového súboru (kľúč starej cesty sa prenesie). Čo všetko apply potrebuje vedieť o kandidátovi a odkiaľ to vziať bez čítania obsahu (veľkosť a čas zo stat, MediaStore id z dotazu alebo KEEP_STORE_ID). Sú rámčeky uložené v priestore, ktorý závisí od rozmerov alebo EXIF nového súboru? Ak áno, čo sa stane, keď sa rozmery nečítajú (súbor je ten istý)?
 3. Všetky miesta, kde appka SAMA mení cestu súboru alebo priečinka alebo súbor maže: premenovanie súboru (volania updateDBMediaPath), presun a kopírovanie (tryCopyMoveFilesTo a spätné volania), premenovanie priečinka (DirectoryAdapter.renameDir a čo naň nadväzuje), Kôš (presun do Koša, obnova, vysypanie – mení sa cesta? kam?), skrytie a odkrytie (bodka v názve, .nomedia), „Uložiť ako" a úpravy, Server pre PC a Prepojený telefón (mazanie, príjem súborov), Sféra a iné výstupy appky. Pri každom: súbor a funkcia, kde je známa dvojica stará → nová, na akom vlákne, či sa zachová názov, veľkosť a čas zmeny (nastavenie keepLastModified, renameTo proti kopírovaniu, presun medzi úložiskami), a čo dnes urobia záznamy tvárí (hneď nič? až relinker pri ďalšom spracovaní?). Pozri aj zmeny línií E2a a E1a v týchto súboroch.
 4. R12 – preverenie návrhu vedúceho (buď skeptik): (a) čo presne je uložené pre starú cestu (content_keys: stĺpce, presnosť času, kedy sa riadok maže – forgetCaches); (b) čo vie MediaStore o súboroch v zamknutom, vylúčenom, skrytom a .nomedia priečinku (sú tam vôbec? s akým oneskorením?) a či na kandidátov treba vypísať priečinok (to sú metadáta, nie obsah – napíš, čo je nutné); (c) nájdi prípad, kde zhoda názov + veľkosť + čas zmeny spojí dva RÔZNE súbory, a prípad, kde zápis bez čítania rozmerov pokazí rámčeky; (d) čo sa stane po návrate do rozsahu, ak bola zhoda nesprávna – dá sa to zistiť a napraviť?; (e) správanie pri kópii (nie presune) do zámku, keď pôvodná fotka ostala alebo bola zmazaná. Záver jednou vetou: R12 potvrdiť / upraviť (ako) / zamietnuť (potom platí náhradný plán z rozhodnutí).
 5. Nálezy 4 a 5 a N11 nad kódom: FaceRotation.onRewritten / forgetCaches, položka fronty pri Outcome.MOVED, face_meta_pass_at – presné miesta a najmenšie zmeny.
Vráť files, summary (hlavné zistenia a záver k R12), decisions_needed, not_verified.`,
    { label: 'mapa:presuny', phase: 'Doplnkové mapy', schema: DOC, model: OPUS, effort: 'high' }),
  () => agent(`Si skúsený Android/Kotlin vývojár, robíš prieskum len na čítanie. ${COMMON}

ÚLOHA: napíš ${Z}/mapa-mena.md – podklad pre kroky 1, 6 a 7 (R3, R9, R9a, R9b, R10a, R13, N12).
 1. R10a: faces/PeopleIndex.build, PersonGrouper.confirmedPersons, trieda Person (všetky polia), PersonGrouper.visiblePerson, FaceVisibility.filterPersons. Nájdi VŠETKÝCH odberateľov zoznamu osôb a jednotlivej osoby (Ľudia, Osoba, Označiť osoby / Návrhy, výbery osoby pri priraďovaní a zlučovaní, Hľadať a jeho čipy, Spomienky, počty na kartách, Server pre PC, Prepojený telefón – odosielanie osôb a mien, záloha osôb, widgety, oznámenia). Pri každom: ide cez filterPersons / visiblePerson? Môže ukázať osobu s prázdnym faces? Navrhni najmenšiu zmenu údajov (pole ciest priradených tvárí bez odtlačku pri osobe; id z PeopleDao.getAssignments mínus tváre v allFaces; dotaz FaceDao.getFacesByIds existuje) a presné premietnutie tabuľky z R10a do kódu. Čo by sa pokazilo, keby sa tváre bez odtlačku pridali do person.faces (kto číta embedding)? Čo zistíš k T3/T5 (mená skrytých osôb vo výberoch, učenie návrhov z tvárí v zámku), len zapíš do samostatného oddielu.
 2. R9 a R9a: cesta operácie z prepojeného telefónu: family/OpApplier, FaceRules.assign / unassign, FamilyFaces.findFace (obe slučky), waitForPhoto, Decision.Defer, OpDao.deferOp, podmienka READY, parkStale, FamilyLocalState (poradie: skúšanie čakajúcich proti odkladaniu nabok; PARK_AFTER_MS), unparkFromDevice. Kde sa počet čakajúcich operácií ukazuje používateľovi alebo riadi slučku či plánovanie (countPendingOps, countFaceOpsWaiting)? Navrhni dva mechanizmy pre R9a (napr. vlastná predpona kľúča čakania a úprava textu dotazov; alebo iný) s výhodami a rizikami; over, že žiadny nemení entitu, stĺpce ani verziu family.db a že nevznikne slučka ani trvalé „čaká sa". Odporuč jeden.
 3. R9b: family/PeopleBackup.restore, PeopleBackupExtras.plan (missing()), FamilySync.prepareFaceKeys(force = true): čo z obnovy ide cez operácie (zdroj „backup:…") a čaká podľa R9a, a čo ide priamo a pri nenájdenej tvári sa zahodí. Kde vzniká hlásenie po obnove (texty, dialóg). Dá sa priama časť lacno odložiť rovnakým čakaním (bez novej tabuľky a bez zmeny verzie)? Navrhni umiestnenie vety z R9b.
 4. R3 a R13: faces/FaceReembedV2 (migrate, runRound, processPhoto, tally, finalizeSwitch, progress), EmbedVersionRules, FaceV2Staging (stavy, backupV1, entries), FaceEmbedVersion, FaceStore (zápis v2 po prepnutí), FaceIndexer (maybeRepairUnembedded), RefreshFaces.repairUnembedded, zapojenie v IndexingService (kedy beží prepočet, rozpočet pri nabíjaní a bez, HeavyGate, running()). Navrhni presne „dobehnutie": kde sa volá, ako vyberá tváre (nikdy neskúšané: riadok so zálohou v1 a tries = 0, alebo STATE_MISSING; odtlačok NULL; cesta v rozsahu; súbor existuje), ako znovu použije processPhoto bez kopírovania kódu, kam zapisuje (v2 rovno do faces.db s embed_version, stav a pokus do faces_v2.db), poradie (najprv tváre z RelinkData.loadReferencedIds), zastavenie. Over, že po prepnutí nemôže zapísať v1 ani zmiešať verzie a že pred prepnutím nebeží. Over tvrdenie „faces_v2.db sa po prepnutí nemaže".
 5. N12: SettingsActivity.pollFaceV2Summary a FaceReembedV2.progress – čo dnes rátajú a ako zjednotiť menovateľa bez úniku počtu tvárí v zámku.
Vráť files, summary, decisions_needed, not_verified.`,
    { label: 'mapa:mena', phase: 'Doplnkové mapy', schema: DOC, model: OPUS, effort: 'high' }),
])
log('Mapy: ' + maps.filter(Boolean).map(m => String(m.summary).slice(0, 400)).join(' | '))

phase('Zadania')
const WRITE = `Si vedúci technický pisateľ zadaní. ${COMMON}
Nové podklady nad kódom: ${Z}/mapa-presuny.md a ${Z}/mapa-mena.md (ich súhrny: ${short(maps, 6000)}).
Vzor štýlu a úrovne podrobnosti zadania: ${SP}/zadania69/e2a-1.md.
Línia: vetva tvare-zamok, pracovná kópia ${SP}/wt69/tvare, vychádza z origin/rel-0.69 (po vydaní 0.69.0). Zadanie kroku píš pre skúseného Android/Kotlin programátora, ktorý nepozná históriu. Štruktúra: Cieľ (2–3 vety) · Podklady na prečítanie · Východiskový stav (čo už je z predchádzajúcich krokov – mená podľa zmluvy) · Body práce (číslované; súbor a funkcia, presné správanie, okrajové prípady) · Čo NEMENIŤ · Testy (konkrétne prípady; ktorý test stráži ktoré rozhodnutie; žiadny test, ktorý prejde aj pri rozbitej funkcii) · Overenie (príkazy cez gw.sh) · Čo vrátiť (not_verified, vety do zoznamu zmien).
Po každom kroku sa strom skompiluje, testy prejdú a appka je sama osebe v poriadku: žiadny krok nesmie nechať medzistav, v ktorom sa mená strácajú alebo ukazujú, kým nepríde ďalší krok.
Kód, na ktorý sa odvolávaš, si over v ${TREE}. Nevymýšľaj API, ktoré v strome nie je.`
const w1 = await agent(`${WRITE}

ÚLOHA: napíš tri súbory.
 1. ${Z}/zmluva.md – zmluva mien pre všetkých osem krokov: Visibility.loaded a IndexScope.reliable; čisté funkcie faces/ScopeWork (podpisy, čo vracajú, kto ich volá – podľa N4 idú slučky len cez ich výsledok); statický test (druhy PRIMITIVE, UI_FILTERED, USER_ACTION, GATED, NOT_PHOTO; tvar inventára READS, ENTRIES, TASK_ENTRIES, KNOWN_GAPS po funkciách); pole pri osobe pre R10a; funkcia pre známu dvojicu ciest (R11) a prechod podľa metadát (R12) vedľa FaceRelinker; zmeny EmbedVersionRules.Tally / tallyOf a „dobehnutie" (R13); mechanizmus čakania operácií mimo rozsahu (R9a) podľa odporúčania mapy; kľúče v prefs; názvy a presné znenia nových textov (veta do reembed_confirm z R6, veta po obnove z R9b, hlásenie pri nečitateľných nastaveniach). Pri každom mene: v ktorom kroku vzniká a v ktorom sa používa.
 2. ${Z}/SPOLOCNE.md – krátky doplnok k ${SP}/zadania69/SPOLOCNE.md pre túto líniu: vetva a pracovná kópia, záväzné podklady (rozhodnutia vedúceho, zmluva, obe mapy), zásady Z1 a Z2 a uzavretý zoznam toho, čo Z1 dovoľuje, čo je mimo línie, koordinácia s líniou „zámok" (helpers/Visibility.kt, D16) a s líniami 0.69, brána línie (unit testy, detekt, lint, dymové testy -Pui v oboch režimoch), pravidlo „krok 7 sa nezlučuje bez dobehnutia R13", čo vrátiť vo výsledku kroku.
 3. ${Z}/tvare-1.md – krok 1 „základ, rohatka a osoba bez odtlačkov": Visibility.loaded, IndexScope.reliable, nový faces/ScopeWork (len funkcie, ktoré tento krok testuje; ostatné pridávajú ich kroky podľa zmluvy), statický test conventions/FaceScopeStaticTest s pomôckami (N4, N5, N8; dnešné medzery v KNOWN_GAPS, ktoré sa smú len zmenšovať), a R10a podľa ${Z}/mapa-mena.md bod 1 s testami na všetkých päť riadkov tabuľky.
Vráť files, summary, decisions_needed, not_verified.`,
  { label: 'zadania:zmluva+tvare-1', phase: 'Zadania', schema: DOC, model: OPUS, effort: 'high' })
const PREV = `Zmluvu mien a krok 1 už napísal kolega: ${Z}/zmluva.md, ${Z}/SPOLOCNE.md, ${Z}/tvare-1.md – prečítaj ich a drž sa mien. Ak v zmluve niečo chýba alebo nesedí s kódom, zmluvu neprepisuj: napíš to do decisions_needed a v zadaní použi meno, ktoré navrhuješ.`
const rest = await parallel([
  () => agent(`${WRITE}
${PREV}

ÚLOHA: napíš dva súbory.
 1. ${Z}/tvare-2.md – krok 2 „preklopenie a kľúče": rozsah v relinkeri na kandidátoch (R2), RelinkData.precomputeKeys s rozsahom pred stat a pred rozpočtom, T1 FamilySync.prepareFaceKeys (R8, aj pri force = true), nález 4 (kľúč hneď po prepísaní súboru v akcii používateľa), nález 5 a R7 (premenovanie položky fronty pri Outcome.MOVED), N11, a R12 (druhý prechod relinkera podľa metadát pre kandidátov mimo rozsahu) podľa ${Z}/mapa-presuny.md body 1, 2 a 4. Ak mapa R12 zamietla alebo upravila, napíš zadanie podľa jej záveru (pri zamietnutí náhradný plán z rozhodnutí) a vráť to v decisions_needed. Krok musí byť sám osebe v poriadku: rozsah na kandidátoch bez R12 by zhoršil dnešný stav, preto idú spolu.
 2. ${Z}/tvare-3.md – krok 3 „presun a premenovanie v appke" (R11) podľa ${Z}/mapa-presuny.md body 2 a 3: jedna funkcia pre známu dvojicu ciest, volania z miest, kde appka cestu mení (súbor aj priečinok, Kôš podľa mapy), mimo hlavného vlákna, pri chybe ostane dnešný stav; koordinácia s D16 línie „zámok"; zoznam ciest, ktoré krok vedome nepokrýva, s dôvodom.
Vráť files, summary, decisions_needed, not_verified.`,
    { label: 'zadania:tvare-2+3', phase: 'Zadania', schema: DOC, model: OPUS, effort: 'high' }),
  () => agent(`${WRITE}
${PREV}

ÚLOHA: napíš tri súbory.
 1. ${Z}/tvare-4.md – krok 4 „prepracovanie, fronta, denná oprava": RefreshFaces.run (filter, obnova IndexScope každých ~200 fotiek a kontrola tesne pred refreshPhoto – N10; hlásenie pri nespoľahlivom rozsahu; veta do reembed_confirm – R6), refreshAll a fronta faces_refresh_pending (R7: cesta mimo rozsahu vo fronte ostáva), repairUnembedded a FaceIndexer.maybeRepairUnembedded (N14: väčšia vzorka, výber povolených, rozsah pred dotykom súboru).
 2. ${Z}/tvare-5.md – krok 5 „dopĺňanie údajov": FaceMetaBackfill (filter pred FaceTakenAt.batch, kľúč face_meta_skipped – R5, úprava N15: nový zámok nespustí celý prechod), počítadlá bez preskočených.
 3. ${Z}/tvare-8.md – krok 8 „počítadlo Tváre" (R10): helpers/IndexStatus.all, položka „faces" – čitateľ len z povolených ciest, bez úniku počtu.
Vráť files, summary, decisions_needed, not_verified.`,
    { label: 'zadania:tvare-4+5+8', phase: 'Zadania', schema: DOC, model: OPUS, effort: 'high' }),
  () => agent(`${WRITE}
${PREV}

ÚLOHA: napíš dva súbory. Oba zasahujú do nenahraditeľných dát, buď pri okrajových prípadoch zvlášť presný.
 1. ${Z}/tvare-6.md – krok 6 „mená z prepojeného telefónu a obnova" podľa ${Z}/mapa-mena.md body 2 a 3: FamilyFaces.findFace (presné cesty mimo rozsahu sa preskočia pred keyFor aj localBoxes), čakanie operácie bez časového limitu podľa R9a (mechanizmus zo zmluvy; žiadna zmena entít ani verzie family.db; žiadna slučka; počet čakajúcich sa nikde neukáže), obnova zo zálohy podľa R9b (veta bez počtu, kedy sa ukáže), testy vrátane operácie staršej ako 90 dní.
 2. ${Z}/tvare-7.md – krok 7 „prepočet v2 a dobehnutie" podľa ${Z}/mapa-mena.md body 4 a 5: runRound s rozsahom (tvár mimo rozsahu nedostane záznam ani nespotrebuje pokus), tallyOf s rozsahom, ktorý môže byť null (null alebo nespoľahlivý = neprepínať), Tally.outOfScope bez stropu (R3 – pozor, strop sa NEZAVÁDZA), finalizeSwitch bez zmeny a test, že nemá výnimku pre outOfScope, dobehnutie R13 (výber, znovupoužitie processPhoto, zápis, rozpočet, poradie, zastavenie), jeden menovateľ priebehu (N12). Krok sa nesmie rozdeliť tak, aby prepnutie išlo bez dobehnutia.
Vráť files, summary, decisions_needed, not_verified.`,
    { label: 'zadania:tvare-6+7', phase: 'Zadania', schema: DOC, model: OPUS, effort: 'high' }),
])
const ALL = `${Z}/zmluva.md, ${Z}/SPOLOCNE.md, ${Z}/tvare-1.md, ${Z}/tvare-2.md, ${Z}/tvare-3.md, ${Z}/tvare-4.md, ${Z}/tvare-5.md, ${Z}/tvare-6.md, ${Z}/tvare-7.md, ${Z}/tvare-8.md`

phase('Kontrola')
const CHK = `Si nezávislý oponent zadaní. ${COMMON}
Posudzuješ zadania línie „tváre a zámky": ${ALL} (podklady nad kódom: ${Z}/mapa-presuny.md, ${Z}/mapa-mena.md). Zadania pôjdu programátorom, ktorí ich vykonajú doslova; chyba v zadaní = stratené meno, únik zo zamknutého priečinka alebo čítanie zamknutého súboru, ktoré nikto nevyskúša na telefóne. Nič neopravuj, len nájdi problémy. Každý nález: súbor zadania, miesto, problém, dôkaz (v kóde ${TREE} alebo v podklade), návrh úpravy textu. Nehlás štýl. Verdikt „ok" len ak nemáš P1 ani P2.`
const checks = await parallel([
  () => agent(`${CHK}

TVOJ UHOL: strata mien a súkromie. (1) Pre každý krok zvlášť aj pre celok hľadaj postupnosť udalostí (zamknutie, vylúčenie, presun v appke aj mimo nej, premenovanie priečinka, otočenie, obnova zo zálohy, operácia z prepojeného telefónu, prepnutie v2, zrušenie zámku, pád appky uprostred zápisu), po ktorej sa meno, priradenie, „nie je to on", odložená tvár alebo operácia stratí, zasekne navždy alebo priradí k nesprávnej fotke. (2) Hľadaj miesto, kde po línii úloha na pozadí ešte otvorí súbor mimo rozsahu, a miesto, kde sa ukáže meno, počet alebo náhľad, ktorý prezradí obsah zámku (aj počítadlá, hlásenia a priebeh). (3) R12: skús ho vyvrátiť nad kódom nezávisle od mapy (dva rôzne súbory s rovnakým názvom, veľkosťou a časom; zápis bez čítania rozmerov; nesprávna zhoda a jej následky po zrušení zámku). (4) Krok 7 a R13: môže dobehnutie zapísať pred prepnutím, zmiešať v1 a v2, minúť pokusy tvári mimo rozsahu alebo bežať donekonečna? Je prepnutie pri nespoľahlivom rozsahu naozaj zablokované? Nezaviedlo niektoré zadanie strop, ktorý rozhodnutia zakazujú? (5) Každý krok sám: nenechá medzistav, v ktorom je appka horšia než dnes? (6) Železné pravidlá: žiadna zmena entít, stĺpcov, verzií ani app/schemas; nič trvalo na pozadí; žiadna nová knižnica. (7) Statický test: dá sa obísť omylom? Pokrýva vstupy mimo IndexingService?`,
    { label: 'kontrola:udaje', phase: 'Kontrola', schema: CHECK, model: OPUS, effort: 'high' }),
  () => agent(`${CHK}

TVOJ UHOL: úplnosť a uskutočniteľnosť. (1) Tabuľka: Z1, Z2, R1–R13, R9a, R9b, R10a, prijaté nálezy 4, 5, 7, 8, 9 a N4, N5, N8, N10–N15 a každý test zo zoznamu v časti 5 rozhodnutí vedúceho → zadanie a bod, ktorý ho pokrýva. Čo chýba, je nález. (2) Každý súbor, trieda, funkcia a dotaz, na ktorý sa zadania odvolávajú ako na existujúci, v ${TREE} naozaj je a robí, čo zadanie tvrdí. (3) Súlad mien medzi krokmi a so ${Z}/zmluva.md; poradie krokov (dá sa každý skompilovať a otestovať len s predchádzajúcimi?). (4) Testy, ktoré by prešli aj pri rozbitej funkcii; pravidlá bez testu. (5) Texty pre používateľa: slovenčina, tykanie, slovník projektu (Ľudia / osoba / tvár, Prepojený telefón, úvodzovky „…"), žiadny počet, ktorý prezradí obsah zámku. (6) Zrážky s líniami E2a a E1a a s líniou „zámok" (helpers/Visibility.kt, premenovanie priečinka D16) – zadania ich musia pomenovať. (7) Príkazy overenia: existujú úlohy Gradle a cesty, ktoré zadania uvádzajú? (8) Čo je označené „neoverené" a dalo by sa overiť čítaním kódu – over to a napíš výsledok.`,
    { label: 'kontrola:uplnost', phase: 'Kontrola', schema: CHECK, model: OPUS, effort: 'high' }),
])
const findings = checks.filter(Boolean).flatMap(c => (c.findings || []))
log(`Kontrola zadaní: ${checks.filter(Boolean).map(c => c.verdict).join(' / ')}, nálezov ${findings.length}`)

phase('Dopracovanie')
let fix = null, recheck = null
if (findings.length > 0) {
  fix = await agent(`Si vedúci technický pisateľ zadaní. ${COMMON}
Zadania línie „tváre a zámky" (${ALL}) prešli dvoma nezávislými kontrolami. Zapracuj nálezy.
 1. Každý nález si najprv OVER (v kóde ${TREE} alebo v podkladoch). Platné P1 a P2 zapracuj všetky, P3 ak je úprava malá. Neplatný nález nezapracuj a napíš dôvod. Rozhodnutia vedúceho nemeň; ak nález žiada iné rozhodnutie, vráť ho v decisions_needed a v zadaní nechaj platné rozhodnutie.
 2. Upravuj priamo súbory v ${Z}; mená drž jednotné so zmluvou. Nemeň nič mimo ${Z}.
 3. Na koniec ${Z}/zmluva.md pridaj oddiel „Zmeny po kontrole zadaní" (nález → čo sa zmenilo, alebo prečo neplatí).
Vráť files, summary (počty: zapracované / neplatné), decisions_needed, not_verified.
Nálezy:
${short(checks, 30000)}`,
    { label: 'dopracovanie:zadania', phase: 'Dopracovanie', schema: DOC, model: OPUS, effort: 'high' })
  phase('Kontrola dopracovania')
  recheck = await agent(`${CHK}

TVOJ UHOL: kontrola dopracovania. Dve kontroly našli nálezy (JSON nižšie) a pisateľ ich zapracoval (jeho správa nižšie; oddiel „Zmeny po kontrole zadaní" na konci ${Z}/zmluva.md). Over: (a) každý platný P1 a P2 je v textoch naozaj opravený, nie len spomenutý; (b) nálezy odmietnuté ako neplatné sú odmietnuté právom; (c) úpravy nevytvorili nový rozpor medzi zadaniami, so zmluvou alebo s rozhodnutiami vedúceho; (d) riadky dlhšie ako 125 znakov a zabudnuté značky typu TODO. Hlás len to, čo ešte treba upraviť.
Nálezy kontrol:
${short(checks, 16000)}
Správa pisateľa:
${short(fix, 6000)}`,
    { label: 'kontrola:dopracovanie', phase: 'Kontrola dopracovania', schema: CHECK, model: OPUS, effort: 'high' })
}
return { maps, w1, rest, checks, fix, recheck }
