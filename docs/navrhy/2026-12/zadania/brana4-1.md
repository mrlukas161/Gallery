# Línia „brana4", krok 1 z 1 – opravy po krížovej kontrole (časť B2a): oznámenie o dennom limite a pravidlá batérie

Vetva `fix068b-brana4`, pracovná kópia `/tmp/claude-0/-home-user-gallery/6d7318b2-1902-5f16-a88a-0102b2846012/scratchpad/wt/brana4`
(základ `origin/rel-0.68` – línie brana1, brana2 aj brana3 sú už zlúčené).
Tretia časť záverečnej krížovej kontroly 0.68 (súhra všetkých línií + rozdiel línie brana2, strom 74c33691c)
potvrdila 1 nález P3 a recenzent pridal jedno pozorovanie, ktoré vedúci overil v kóde. Nález je celý (scenár,
dôkaz, nezávislé overenie, návrh opravy) v
`/tmp/claude-0/-home-user-gallery/6d7318b2-1902-5f16-a88a-0102b2846012/scratchpad/zadania/vysledok-brana-b2a.json`
(`dims[]` s kľúčom `delta`, `confirmed[0]` aj s `verdict.fix`) – PREČÍTAJ HO CELÝ a over si ho v kóde.
Nič z toho nepoškodzuje dáta. Ide o to, aby appka nesľubovala niečo, čo nespraví, a aby ručne spustené
spracovanie nezastavili pravidlá, ktoré platia len pre automatický beh.

Rozhodnutia vedúceho (záväzné; kde sa líšia od návrhu overovateľa, platí toto zadanie):

## 1. Oznámenie o dennom limite má tri stavy (delta-1)
Dnes (`IndexingService.onTimeout`, `IndexLimitNotice.show(…, resumes: Boolean)`) sú dva texty: „…ťukni a pokračuje
sa." a „…spracovanie spusti znova v Nastaveniach → Galéria+.". Prvý sa ukáže aj vtedy, keď automatický beh po
otvorení appky na batérii nič nespustí a len odloží prácu na nabíjanie: Ľahký profil (tváre, poloha), prepočty
tvárí `FACE_V2` / `FACE_META` v každom profile a Plný profil so zapnutou voľbou „Nové fotky hneď, zvyšok pri
nabíjaní" (veľkosť zvyšnej dávky v `onTimeout` nepoznáme → berie sa ako veľká). `autoCovers` počíta natvrdo
s `charging = true`.

Ako to naozaj pokračuje (over si v kóde, nič z toho nemeň): ťuknutie otvorí appku → `autoScanIfStale` spustí
automatický beh (otvorenie appky limit vynuluje) → `applyPolicy` rozhodne podľa skutočnej batérie. Čo na batérii
nesmie bežať, sa odloží (`KEY_DEFERRED`) a dobehne, keď je appka otvorená pri nabíjaní (`autoScanIfStale`:
`deferredNow`), prípadne v okne pri nabíjaní (`FamilySyncJob`, ak systém dovolí spustiť službu z pozadia).
Samo od seba po ťuknutí na batérii teda nepokračuje.

Oprava:
- `helpers/ProcessingPolicy.kt`, objekt `Interruption` (čisté funkcie, bez Androidu):
  - `enum class LimitResume { RESUMES, AT_CHARGING, MANUAL }` (vnorený v `Interruption`);
  - `resumesOnBattery(profile, newOnlyFirst, kind): Boolean =
    decide(profile, newOnlyFirst, charging = false, UNKNOWN, UNKNOWN, kind, Trigger.AUTO) == Decision.RUN`
    (dobehne automatický beh úlohu tohto druhu hneď aj na batérii? neznáma dávka = veľká, teda nie);
  - `limitResume(resumes: Boolean, profile, newOnlyFirst, interruptedKinds: Collection<Indexer>): LimitResume`:
    `!resumes → MANUAL`; inak ak VŠETKY prerušené druhy `resumesOnBattery` → `RESUMES`; inak `AT_CHARGING`.
    `resumes` je doterajší výsledok `limitNoticeResumes(autoIndex, interrupted, covered)` – tú funkciu ani
    `autoCovers` NEMEŇ (majú testy). Prázdny zoznam prerušených (limit prišiel medzi dvoma úlohami reťaze alebo
    skôr, než sa úlohy vybrali): posudzuj ako bežnú úlohu automatického behu, t. j. ako `Indexer.FACES`
    (Plný profil bez voľby → `RESUMES`, Ľahký profil alebo zapnutá voľba → `AT_CHARGING`).
  - Presné názvy a tvar môžeš prispôsobiť štýlu súboru, správanie nie. Pozor na detekt (limit funkcií
    v objekte je 11, `Interruption` ich má 5) a `MagicNumber` (použi `UNKNOWN`).
- `services/IndexingService.onTimeout`: `newFirst = config.processNewPhotosFirst` (predvoľby, žiadny Room –
  beží na hlavnom vlákne), `kinds = interrupted.map { kindOf(it) }`, stav cez `limitResume(…)` a ten pošli do
  `IndexLimitNotice.show`. Poradie a ostatné riadky `onTimeout` (`halted`, `stopGen`, `mark`, `stopTask`,
  `autoRan`, `finish`) nechaj. Komentár nad `onTimeout` uprav, aby opisoval tri stavy.
- `services/IndexLimitNotice.show(context, channelId, open, resume: ProcessingPolicy.Interruption.LimitResume)`:
  text podľa stavu cez `when` (bez `else`, nech pri novom stave kompilátor upozorní):
  `RESUMES → spr_limit_notif_text`, `AT_CHARGING → spr_limit_notif_text_charging` (nový),
  `MANUAL → spr_limit_notif_text_manual`. `mark()`, `isPaused()` a `clear()` NEMEŇ.
- `res/values/strings_spracovanie.xml`, nový reťazec hneď za `spr_limit_notif_text` (s komentárom, kedy sa ukáže):
  `spr_limit_notif_text_charging` = „Android dnes ukončil prácu na pozadí (limit 6 hodín za deň). Nič sa
  nestratilo – pokračuje sa, keď appku otvoríš pri nabíjaní."
  Doterajšie dva texty nemeň. `c1_indexing_timeout` (Domov, Nastavenia) nemeň.
- Testy v `ProcessingPolicyTest` (čisté, bez Androidu):
  - `resumesOnBattery`: (LIGHT, false, FACES) → false; (LIGHT, false, GEO) → false; (FULL, false, FACE_V2) →
    false; (FULL, false, FACE_META) → false; (FULL, false, FACES) → true; (FULL, false, OCR) → true;
    (FULL, false, OTHER) → true; (FULL, true, FACES) → false; (FULL, true, CLIP) → false.
  - `limitResume` spolu s `limitNoticeResumes` a `autoCovers` (rovnaká mapa úloh ako v teste
    `limitNoticeRespectsLightProfile`): vypnuté automatické spracovanie → MANUAL; `reembed` medzi prerušenými →
    MANUAL; Ľahký profil + `ocr` → MANUAL; Ľahký + `faces` → AT_CHARGING; Ľahký + `faces`, `geo` → AT_CHARGING;
    Plný bez voľby + `faces`, `ocr`, `clip`, `clipml` → RESUMES; Plný bez voľby + `faces`, `facev2` →
    AT_CHARGING; Plný s voľbou + `faces` → AT_CHARGING; prázdny zoznam: Plný bez voľby → RESUMES, Ľahký →
    AT_CHARGING, Plný s voľbou → AT_CHARGING, vypnuté automatické → MANUAL.
- Ak v repozitári existuje test alebo dokument, ktorý vymenúva texty oznámenia o limite (hľadaj
  `spr_limit_notif_text` v `app/src/test` a `docs/`), doplň doň tretí text.

## 2. Pravidlá batérie smú zastaviť len automaticky spustenú úlohu (overené pozorovanie recenzenta)
`IndexingService.watched` (úloha → veľkosť dávky) plní `applyPolicy` len pri automatickom spustení a čistí sa
až vo `finish()`. `onBatteryChanged` ale prechádza `watched` a zastaví každú úlohu, ktorá je v `launched` a nie
je v `policyStopped` – nepozerá, či jej TERAJŠÍ beh spustil automatický beh. `allowedNow` (reťaz úloh) sa
rovnako pýta pravidiel aj pri ručnom spustení (`chain(run)` má `allowed = ::allowedNow`).
Scenár (jedna inštancia služby, žije napr. vďaka inej bežiacej úlohe): automatický beh v Ľahkom profile alebo
so zapnutou voľbou „Nové fotky hneď…" spustí tváre (záznam vo `watched`), po odpojení nabíjačky alebo pri
batérii pod 20 % ich pravidlá zastavia (`policyStopped`). Línia brana2 pridala do `done` `policyStopped.remove(task)`
(správne – inak by sa znova spustená úloha nedala zastaviť), lenže záznam vo `watched` ostal. Používateľ potom
tváre spustí RUČNE z Nastavení (`decide(…, MANUAL)` = vždy `RUN`, „výslovná voľba používateľa"). Najbližšia zmena
stavu batérie → `onBatteryChanged` → `decide` s predvoleným `Trigger.AUTO` → úloha sa znova ticho zastaví
(`isError` = false, žiadne hlásenie). Pri ručnom spustení viacerých ťažkých úloh ich navyše `allowedNow`
v reťazi preskočí. Pred brana2 tomu v prvom prípade bránil záznam v `policyStopped`; užší variant (automaticky
spustená úloha normálne dobehla, služba žije ďalej, tú istú úlohu spustíš ručne) existoval už predtým.

Oprava (malá, len v `IndexingService` + jedna čistá funkcia):
- `ProcessingPolicy.Interruption`: `batteryRuleApplies(running: Boolean, autoRun: Boolean, alreadyStopped: Boolean):
  Boolean = running && autoRun && !alreadyStopped` + test všetkých 8 kombinácií (pravda len pre
  true/true/false).
- `onBatteryChanged`: namiesto `if (task !in launched || task in policyStopped) continue` použi
  `if (!batteryRuleApplies(task in launched, task in autoRunning, task in policyStopped)) continue`.
  `autoRunning` už presne hovorí, či terajší beh úlohy spustil automatický beh (`runOne` ju pridá pri `auto`,
  `done` odoberie; `onMemoryCritical` a `onAutoDisabled` sa ňou riadia rovnako). Over si poradie v `runOne`
  (`autoRunning.add` je pred `launched.add`, zablokované spustenie cez `canStart` do `autoRunning` nič nepridá).
- `chain(run)`: pravidiel sa pýtaj len pri automatickom spustení: `allowed = { task -> !run.auto || allowedNow(task) }`
  (lenivo – `allowedNow` číta batériu a nastavuje `deferred`; pri ručnom spustení sa nesmie ani zavolať).
- `watched` v `done` NEMAŽ a `applyPolicy` nemeň: iné automatické spustenie v tej istej službe môže mať tú istú
  úlohu ešte v reťazi a `allowedNow` by pre ňu bez záznamu vrátilo „smie", teda by bežala nesledovaná.
  Zastaraný záznam po tejto oprave škodiť nemôže (pre automatické behy ho `applyPolicy` prepíše čerstvou dávkou
  alebo rozhodnutie pri danom profile nezávisí od batérie).
- Komentáre pri `watched`, `onBatteryChanged` a `chain` doplň o to, že pravidlá batérie platia len pre
  automaticky spustené behy.
- Lambdu v `chain` čistým testom nepokryješ. Ak je to lacné, pridaj do existujúceho statického testu služby
  (balík `conventions`, vzor `IndexingFailRunTest`) kontrolu, že v zdrojáku služby nie je `allowed = ::allowedNow`;
  ak by to bolo krehké, vynechaj a napíš to do `not_verified`.

## Overenie (posledný a jediný krok línie)
Podľa SPOLOCNE.md cez `gw.sh` (na pozadí, čakaj na výsledok; zámok je spoločný):
1. `:app:compileFossDebugKotlin :app:testFossDebugUnitTest :app:detekt :app:lintFossDebug` → exit=0;
2. `git status --short app/schemas` prázdny.
Dymové testy (`-Pui`) v tejto línii spúšťať netreba (obrazovky sa nemenia); vedúci ich spustí v oboch režimoch
na výslednom strome.

## Hranice
Meň len: `helpers/ProcessingPolicy.kt`, `services/IndexingService.kt`, `services/IndexLimitNotice.kt`,
`res/values/strings_spracovanie.xml`, testy v `app/src/test/` (a dokument v `docs/`, ak texty oznámenia vymenúva).
NEMEŇ: `ProcessingPolicy.decide` a jeho pravidlá, `limitNoticeResumes`, `autoCovers`, `canStart`,
`IndexLimitNotice.mark/isPaused/clear`, `applyPolicy`, `runOne` (okrem komentára), `onMemoryCritical`,
`onAutoDisabled`, `SettingsActivity`, `MainActivity`, `sphere/*`, `safety/*`, `helpers/AppUpdater.kt`,
`values-sk/`, `build.gradle.kts`, `gradle.properties`, `app/schemas`, `changelog.html`, `detekt-baseline.xml`,
`lint-baseline.xml`, `.github`. Žiadna nová knižnica, žiadna zmena Room entít, nič trvalo na pozadí.
Texty: slovenčina, tykanie, slovník projektu („spracovanie knižnice"), úvodzovky „…".

Do `changelog` vo výsledku daj vety pre používateľa (tykanie, bez technických slov), napr.: „Oznámenie o dennom
limite Androidu povie pravdivo, kedy sa bude pokračovať: hneď po ťuknutí, pri nabíjaní, alebo že treba
spracovanie spustiť znova." / „Spracovanie, ktoré spustíš ručne, už nezastaví odpojenie nabíjačky ani slabá
batéria." Do `not_verified` uveď všetko, čo sa bez telefónu overiť nedá (skutočný `onTimeout` na Androide
15/16, text oznámenia v Ľahkom profile, ručné spustenie po zastavení pravidlami batérie v tej istej službe).
