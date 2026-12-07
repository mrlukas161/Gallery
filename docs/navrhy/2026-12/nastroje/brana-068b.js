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

const ALL = [
 {
  "key": "pravidla",
  "title": "Železné pravidlá a nenahraditeľné dáta",
  "prompt": "Over v CELOM rozdiele oproti 0.67.4: (a) Room – žiadna zmena entít, verzií ani schém nenahraditeľných databáz (people.db, faces.db, extras.db, family.db); zmenené DAO dopyty (ClipDao, FavoritesDao a ďalšie) sú správne SQL a nemenia dáta nečakane; `git diff BASE..HEAD -- app/schemas` je prázdny. (b) Zálohy a obnova (safety/AutoBackup*, DbRestore, FavoritesBackup): existuje cesta, ktorou sa prepíše alebo zmaže dobrá záloha alebo databáza? Prejdi rotáciu záloh krok po kroku pre telefón so zálohami z 0.67 bez metadát. (c) Zamknuté a vylúčené priečinky: KAŽDÝ nový alebo zmenený zoznam fotiek, index, odoslanie (rodina, Server pre PC, záloha obľúbených), hľadanie, „podobné fotky\", Posledné a miniatúry prechádza spoločným filtrom Visibility; nájdi miesto, kde nie. (d) Nič nebeží trvalo na pozadí: služby, alarmy, WorkManager, wake locky, observery, tickery – každé má koniec. (e) Do APK nepribudla knižnica (app/build.gradle.kts: implementation/api), isMinifyEnabled a isShrinkResources sú false, zdroje z commons cez org.fossify.commons.R."
 },
 {
  "key": "start",
  "title": "Štart po aktualizácii z 0.67.4 a životný cyklus",
  "prompt": "Prejdi krok po kroku, čo sa stane na Lukášovom telefóne pri PRVOM spustení 0.68.0 po aktualizácii z 0.67.4 (existujúce preferencie, databázy, notifikačné kanály, stiahnuté modely, rozbehnuté alebo prerušené spracovanie, zálohy z 0.67): App.onCreate → SplashActivity → MainActivity.onCreate/onResume → automatické úlohy (IndexingService.startAutoOnce, FamilyAutoSync, obnovenie zmazaného modelu na Wi-Fi, odvodenie metadát starých záloh, kontrola aktualizácie). Hľadaj: pád (null, ClassCast pri zmene typu preferencie, chýbajúci kľúč, výnimka v init bloku alebo lazy), ANR (disk alebo sieť na hlavnom vlákne – napr. filter viditeľnosti alebo čítanie ZIP-ov), nekonečná slučka alebo opakované spúšťanie, prácu pred udelením oprávnení, správanie pri otočení a po zabití procesu v nových obrazovkách a dialógoch. To isté pre čistú inštaláciu (POCO F8 bez dát)."
 },
 {
  "key": "spracovanie",
  "title": "Spracovanie knižnice a služby na popredí (Android 15/16)",
  "prompt": "Prejdi IndexingService a všetko, čo ho spúšťa a zastavuje, plus ostatné služby na popredí (SphereStitchService, HttpSyncService a ďalšie v manifeste). Over voči pravidlám Androidu 15/16: typ služby v manifeste = typ v startForeground; onTimeout(startId, fgsType) pri dataSync/mediaProcessing (6 h za 24 h) – služba sa musí do pár sekúnd zastaviť, inak systém appku zhodí; ForegroundServiceStartNotAllowedException pri štarte z pozadia je ošetrená (žiadny pád); notifikácia pri vyčerpanom limite je pravdivá a neštartuje službu znova v slučke; „pokračovať\" po limite. Wake lock: získa sa len pri nabíjaní, uvoľní sa na VŠETKÝCH cestách (koniec, chyba, zrušenie, timeout, odpojenie nabíjačky), má časový strop. Poradie úloh (tváre → popis → text), najnovšie prv, obnova po prerušení, zrušenie používateľom, súbeh dvoch spustení. Jedno vlákno Tesseractu cez premennú prostredia – nastavuje sa pred načítaním knižnice? Nič nesmie bežať, keď používateľ spracovanie vypol."
 },
 {
  "key": "sfera",
  "title": "Sféra od snímania po prehliadač",
  "prompt": "Prejdi celý tok: SphereCaptureActivity (čipy objektívu 0,6×/1×/2×/3×, hustota, navádzanie, zámok ostrosti, zvuk a vibrácia, „Zložiť, čo mám\"), SphereSession a session.json, SphereStitchService, modul app/spherecore (TargetLayout, PoseRefiner, Matching, Warp, k1) a SphereViewerActivity. Hľadaj nesúlad medzi tým, čo snímanie ZAPÍŠE, a tým, čo skladač ČÍTA: zorné pole a ohnisko pre zvolený objektív (pri 2× a 3× ide o digitálny výrez alebo iný fyzický objektív? sedí FOV, ktoré dostane skladač, so skutočným záberom?), orientácia, poradie a počet cieľov pri pevných prstencoch, nové diagnostické polia (staré relácie bez nich sa musia dať zložiť), verzia formátu. Ďalej: návrat do obrazovky (zoom a objektív sa obnovia), falošné „Pohol si sa\", správanie bez gyroskopu alebo kompasu, zrušenie a chyba počas skladania (uvoľnenie natívnej pamäte, žiadny rozbitý súbor v Pictures/Sfera), pamäť pri predvolenej veľkosti výstupu, onTimeout služby, prehliadač (zorné pole, úvodný smer, presnosť shadera, limit textúry). Skontroluj aj testy jadra: testujú to, čo tvrdia?"
 },
 {
  "key": "hladanie",
  "title": "Hľadanie od dopytu po výsledok",
  "prompt": "Prejdi cestu dopytu: SearchActivity a MediaActivity (sekcie „presná zhoda\" a „podľa popisu\", riadok stavu), SmartSearch, clip/DescriptionSearch, SkStemmer, načítanie assets/clip/sk_en.tsv (poškodený alebo neúplný riadok nesmie zhodiť appku; kódovanie UTF-8; duplicitné kľúče), ClipSearch (poradie podľa podobnosti, filter viditeľnosti a priečinka PRED výberom najlepších N, pamäť a čas pri 30 000 fotkách, vlákno), voľba textového modelu (anglický vs viacjazyčný), ClipModels a ClipMlModels (pripnuté adresy, SHA-256, obnovenie zmazaného modelu len na Wi-Fi a bez opakovania v slučke, čo ak stiahnutie zlyhá v polovici), IndexStatus (texty stavu musia byť pravdivé v každom stave: model chýba, index prázdny, čiastočný, hotový), „Nájsť podobné fotky\" z prehliadača (viditeľnosť, zamknutá fotka ako vzor, prázdny index). Over aj, že presná zhoda (text, QR, meno) už neblokuje výsledky podľa popisu a že dopyt bez diakritiky a v inom páde dá rovnaký preklad."
 },
 {
  "key": "rodina",
  "title": "Rodinné prepojenie a kompatibilita s telefónom na 0.67.x",
  "prompt": "Druhý telefón (POCO F8) môže bežať na 0.67.4, kým Lukášov bude na 0.68.0, a naopak. Prejdi všetky zmeny v balíku family (op-log, FamilyRecorder, OpApplier, BundleApplier, fronta kúskov, párovanie, FamilyAutoSync, FamilySend) oproti 0.67.4 a pre KAŽDÚ zmenu formátu správy, balíka alebo operácie over obe smerovania: 0.68 → 0.67.4 (starý telefón dostane niečo, čo nepozná: ignoruje, zlyhá, alebo poškodí dáta?) a 0.67.4 → 0.68 (nový kód čaká pole, ktoré starý neposiela?). Hľadaj cestu k zdvojeným, strateným alebo nesprávne zlúčeným osobám a k rozídeným dátam; osoby a tváre zo zamknutých priečinkov nesmú odísť (ani mená, ani výrezy, ani spätne osoby vytvorené pred 0.68); opakované doručenie toho istého kúska je idempotentné; prerušený prenos sa dokončí; otočené fotky z balíka; povolenie fotoaparátu pri párovaní. Skontroluj, že family.db sa nemenila (schéma) a že nové stavy sú v preferenciách alebo existujúcich tabuľkách."
 },
 {
  "key": "texty",
  "title": "Texty, formátovacie parametre a pravdivosť",
  "prompt": "Prejdi VŠETKY texty pridané alebo zmenené od 0.67.4: app/src/main/res/values/strings*.xml (diff), texty vo webe app/src/main/assets/gallery.html, texty notifikácií a dialógov skladané v kóde. Over: (a) formátovacie parametre – pre každý zmenený alebo nový reťazec s %s/%d/%1$s nájdi VŠETKY volania getString/getQuantityString/String.format a porovnaj počet a typy argumentov (nesúlad = pád MissingFormatArgumentException alebo IllegalFormatConversionException); reťazec zmenený jednou líniou, ktorý volá aj starý kód s iným počtom argumentov; preklady v values-*/ s iným počtom parametrov než predvolený text; neescapované apostrofy a percentá. (b) Slovenčina: tykanie (žiadne „môžete\", „vaše\"), slovník projektu (spracovanie knižnice, Ľudia/osoba/tvár, Dokumenty, Pohyblivé fotky, Spomienky, Miesta, Preskúmať, Podobné a duplikáty, Kôš, Server pre PC, Sféra), úvodzovky „…\", preklepy, zvyšky angličtiny. (c) Pravdivosť: text tvrdí presne to, čo kód robí (limity, časy, „len pri nabíjaní\", „na Wi-Fi\", počty). (d) Duplicitné názvy reťazcov medzi súbormi strings_*.xml."
 },
 {
  "key": "suhra",
  "title": "Súhra línií a zlúčenia",
  "prompt": "Sedem línií pracovalo súbežne a zlúčili sa bez textových konfliktov; hľadaj SÉMANTICKÉ konflikty. (a) `git log --merges BASE..HEAD` a pre súbory zmenené viac než jednou líniou (zisti cez `git log --format=%s --name-only`, typicky MainActivity, SettingsActivity, ViewPagerActivity, IndexingService, IndexStatus, SphereCaptureActivity, strings) prečítaj výsledný stav celý: jedna línia zmenila kontrakt funkcie alebo význam preferencie a druhá pridala volanie podľa starého; dve línie riešia to isté dvoma spôsobmi; mŕtvy alebo zdvojený kód po zlúčení. (b) Kolízie identifikátorov naprieč líniami: rovnaký kľúč SharedPreferences s iným významom alebo typom, rovnaké ID notifikácie, ID kanála, request code PendingIntentu alebo JobScheduler ID, rovnaké android:id v layoutoch tej istej obrazovky, rovnaký názov súboru v filesDir/cacheDir. (c) Poradie inicializácie: nové lazy alebo companion objekty, ktoré sa navzájom volajú. (d) Menu a nastavenia: položka pridaná jednou líniou a skrytá alebo prepísaná druhou; riadok nastavení bez obsluhy. (e) Testy: test jednej línie, ktorý po zlúčení testuje už neplatné správanie, alebo dva testy s rovnakým názvom triedy v jednom balíku."
 }
]
const NOTE = A.note ? '\n' + A.note : ''
const dims = [...ALL.filter(d => (A.keys || []).includes(d.key)), ...(A.extra || [])]

const results = await pipeline(
  dims,
  d => agent(
    `${COMMON}

Si recenzent s jedným pohľadom: **${d.title}**.
${d.prompt}${NOTE}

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

Iný recenzent (pohľad „${d.title}") nahlásil nález. Tvoja úloha je pokúsiť sa ho VYVRÁTIŤ čítaním skutočného kódu v ${WT}: sleduj volania, podmienky, vlákna a životný cyklus až po miesto, kde by sa chyba prejavila. Nález potvrď (real=true) len vtedy, keď vieš z kódu ukázať, že opísaný scenár naozaj nastane; ak scenár nenastane, je ošetrený inde, alebo to nevieš z kódu dokázať, vráť real=false a napíš prečo. Ak je nález skutočný, ale závažnosť je iná, uprav ju. Pri skutočnom náleze navrhni najmenšiu bezpečnú opravu (súbor, funkcia, čo zmeniť, aký test pridať) a odhadni jej veľkosť.${NOTE}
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
