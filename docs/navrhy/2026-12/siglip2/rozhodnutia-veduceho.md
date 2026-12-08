# Línia H2 (presnejšie hľadanie predmetov, SigLIP 2): rozhodnutia vedúceho

Stav 8. 12. 2026. Podklady: `navrh.md` (R1–R18, kroky H2-0…H2-8), `oponent.md` (v scratchpade `oponent/sprava.md`,
N1–N15, verdikt „opraviť"), správy prieskumu `runtime`, `tokenizer`, `hosting`, `kod`, `architekt`.

**Poradie platnosti:** tento súbor > oponentúra > `navrh.md`. Smer návrhu platí (nová `search.db` vedľa `clip.db`,
stav z databázy a súborov, prepnutie naraz, samokontrola, návrat). Oponentúra sa prijíma celá, s úpravami nižšie.

## 1. Rozhodnutia R1–R18

| # | Rozhodnutie |
|---|---|
| R1 hosting | **Čaká na Lukáša.** Súbory zverejníme až s jeho súhlasom. Cieľ: (a) prílohy nemenného vydania + (b) vetva `models/siglip2-v1` ako záloha. Kým sú Actions vypnuté, len (b). H2-0 sa bez súhlasu nezačína; jadro H2-1…H2-7 na ňom nezávisí (`ENABLED = false`). |
| R2 zdroj | (a) export immich + `LICENSE` a `NOTICE` (Google LLC, Apache-2.0, zoznam úprav). (b) z onnx-community ostáva záložná cesta; priestor vnorení je rovnaký, index by sa nemenil. |
| R3 | Orezaný text (218 MB). |
| R4 | (b) Len ponuka. Automatický beh nový model sám nestiahne. |
| R5 | (a) Starú cestu kódu odstráni línia H3 po prvej diagnostike z telefónu s výsledkom NEW. |
| R6 | **Zmena oproti návrhu:** po prepnutí zmazať hneď starý model obrazu a viacjazyčné modely (≈ 890 MB). Starý model textu a `clip.db` (≈ 295 MB) ostanú **7 dní** od prepnutia (čas v `search.db/meta`). Dovtedy sa dá jedným ťukom vrátiť k pôvodnému hľadaniu, potom sa zmažú. Používateľ ich môže uvoľniť aj skôr. |
| R7 | Prepnutie pri pokrytí s toleranciou max(20, 1 %). |
| R8 | (a) 0,05 / 0,08 / doplniť do 20, v jednej konštante. |
| R9 | (a) Len `accuracy_level` 0. Variant 4 len v skúšobnej kópii, s vlastnými zlatými vektormi, nikdy v tom istom indexe (N12). |
| R10 | (c) pole hľadania najviac 150 znakov + (b) `<eos>` na 63. mieste v kóde. |
| R11 | (b) podčiarkovník → medzera pred kanonizáciou, zlaté dáta pregenerovať. |
| R12 | Rodina: len vektory aktívneho modelu. **Dve id** podľa aktívneho indexu (N7): pôvodné id a kľúč pre OLD a TRANSITION, nové id a nový kľúč pre NEW. V TRANSITION sa nové vektory neposielajú. |
| R13 | Áno, štatistika skóre bez textu dopytu, len lokálne. |
| R14 | Samostatné vydanie po 0.69.0. Jadro (H2-1…H2-7) sa robí už teraz na vlastnej vetve, UI (H2-8) až na strome po 0.69.0. Poradie s líniou „zámok" sa určí podľa toho, čo bude skôr hotové. |
| R15 | Áno, skúšobná kópia s H2 na meranie (samokontrola, rýchlosť a pamäť prvých fotiek) pred zapnutím v ostrej appke. |
| R16 | (a) bikubické zmenšenie v čistom Kotline. |
| R17 | Rezerva 300 MB + ostávajúce bajty. |
| R18 | 3 s na fotku = len upozornenie v diagnostike. |

## 2. Rozhodnutia k oponentúre

| Nález | Rozhodnutie |
|---|---|
| N1 (P1) staré cesty žijú ďalej | Prijaté celé. Tabuľka „stav × úloha a ponuka" je súčasť zadania. V NEW a NONE sa `ClipModels.ensure` ani `ClipMlModels.download` nevolajú nikdy; obnovené `clip_ml` sa ignoruje. Test konvencie. |
| R23 (N1, N15e) nové fotky v NEW | `TASK_CLIP` v NEW a pri novej inštalácii plní `search.db` s dnešným pravidlom (nie len pri nabíjaní). Len hromadný prepočet starej knižnice (`CLIP_UPGRADE`) je viazaný na nabíjanie. |
| N2 samokontrola obrazu | (a) 1–2 malé JPEG v assets (jeden s otočením EXIF) prejdú produkčnou cestou dekódovania, prah ≥ 0,99. (b) pred prepnutím kontrola zdravosti indexu (priemerný kosínus náhodných dvojíc pod hranicou), zachytí hrubé chyby. (c) → R6. |
| N3 `clip.db` | „Starý index existuje" = súbor existuje (bez otvorenia Room) a má riadky. `ClipDatabase.closeAndForget()`, poradie upratania: zastaviť úlohu → zavrieť → zmazať. V NEW a NONE žiadna cesta `clip.db` nevytvorí (test). |
| N4 stavy | Doplniť vstup „starý model textu je" a riadky podľa oponentúry. Po návrate (R6) platí: hľadanie v `clip.db` stačí so starým modelom textu, model obrazu sa stiahne až pri potrebe a cez bežné kontroly. |
| N5 opätovné sťahovanie | Vždy cez kontrolu siete, miesta a R4. Automatický beh na mobilných dátach len odloží. |
| N6 `LoadGuard` | Rátajú sa pády za sebou, úspech počítadlo nuluje. `BROKEN` len pred prepnutím. V NEW len záznam a ponuka stiahnuť znova. Dôvod ukončenia procesu z Androidu použiť, ak je dostupný (API 30+), inak bez neho. |
| N7 `ENABLED` | Vyhodnocuje sa v `SearchTransition.state` a pri každom novom vstupe. Test „vypnuté = správanie 0.68". `.part` starých modelov sa správa ako dnes; pokračovanie cez Range len pre nové súbory (R21). |
| N8 rodina | Nová časť `FamilyInbox.CLIP2`; nový indexer preskakuje len ju. Test. |
| N9 testy | (a) v bráne línie podmienka „testy tokenizéra: preskočené = 0" (súbor cez premennú prostredia, do repozitára sa nedáva). (b) očakávané id z nezávislého zdroja. (c) statický test doplniť o `dispatch`, `taskName`, `IndexOrder.HEAVY`, `PendingCounter`. |
| N10 ORT v teste | Prijaté: `testImplementation` desktopovej knižnice 1.20.0 len pre testy, do APK nejde. Integračné testy enkodéra a samokontroly nad skutočnými súbormi; v bráne línie povinné, inde preskočené. Ak sa to v Gradle nedá spoľahlivo (duplicitné triedy), programátor to zdôvodní a ostane skript mimo Gradle. |
| N11 | Tri dopyty na ICU (veľké písmená s diakritikou, NFD, sigma), kontrola id. |
| N12 | Prah 0,999 neuvoľňovať bez zmerania kvality. |
| N13 poradie | `SearchTransition.state` a kritérium prepnutia už v H2-4. |
| N14 zámok | Prepnutie v tej istej transakcii vyčistí z nového indexu fotky mimo povoleného rozsahu. Test. |
| R19 (N15a) | „Spracovať všetko" v OLD nový model nesťahuje. |
| R20 (N15b) | Ponuka v riadku stavu hľadania, kým ju používateľ raz neodloží. Potom už len v Nastaveniach. |
| R21 (N15c) | Pozri N7. |
| R22 (N15d) | Súhrn spracovania v NONE ponúka nový model. |

## 3. Rozdelenie práce

- **Beh A (jadro bez zásahu do služby):** H2-1 čisté jadro · H2-2 enkodér, samokontrola, `LoadGuard` · H2-3 sťahovanie ·
  H2-4 nový index + `SearchTransition.state`.
- **Beh B:** H2-5 úloha prepočtu · H2-6 smerovanie podľa stavu, hľadanie, upratanie, návrat · H2-7 rodina.
- **Po 0.69.0:** H2-8 UI, texty, diagnostika, licencie, `ENABLED = true`. **Po súhlase Lukáša:** H2-0 súbory a hosting.
- Vetva `h2-siglip2` z `origin/rel-0.69`, vlastná pracovná kópia. Do `rel-0.69` sa nezlučuje pred vydaním 0.69.0.
- Každý beh má vlastnú nezávislú kontrolu, dopracovanie a kontrolu opráv.

## 4. Čo sa bez telefónu nedá overiť

Rýchlosť a pamäť na telefóne, numerická zhoda ARM, ICU Androidu 16, sťahovanie z GitHubu z telefónu, prahy na
skutočných fotkách. Rieši to samokontrola, diagnostika hľadania a skúšobná kópia (R15).

## 5. Rozhodnutia k podkladom na testy (R24–R30, doplnené 8. 12. po príprave zlatých dát)

Podklady sú v `h2-files/` (pozri `h2-files/README.md` a `h2-files/golden/README.md`). Kolega, ktorý ich pripravil,
položil sedem otázok. Rozhodnutia sú záväzné pre zadania H2-1 až H2-7 rovnako ako R1–R23.

| Č. | Otázka | Rozhodnutie |
|---|---|---|
| R24 | Formát vektorov v `selfcheck.bin` | **fp16** (súbor 11 kB). Strata presnosti je zanedbateľná. Dekódovanie fp16 je vlastná čistá funkcia v Kotline (nie `android.util.Half`), aby bežala aj v testoch na JVM. Presný formát je v `golden/README.md`, kap. 3; čitateľ overuje hlavičku aj CRC32 a pri chybe vracia „samokontrola zlyhala", nikdy nepadá. |
| R25 | Prahy samokontroly | Syntetický obraz a 4 texty ≥ **0,999**, obe JPEG cez produkčnú cestu dekódovania ≥ **0,99**, id tokenov presne. Prahy sú konštanty v `SearchModelSpec`, nie v súbore. Samokontrola vracia aj namerané hodnoty (nielen áno / nie), aby ich neskôr vedela vypísať diagnostika (H2-8). Pred H2-8 vedúci prahy prehodnotí podľa merania na telefóne (R15); dovtedy je `ENABLED = false`. |
| R26 | Zrkadlenie prah nezachytí; orientácie EXIF 2, 4, 5, 7 samokontrola nepokrýva | Samokontrola sa nerozširuje. `UprightDecoder` dostane **čistý test na JVM** pre všetkých 8 hodnôt orientácie (otočenie + zrkadlenie). Ak je mapovanie orientácie dnes zapísané priamo v kóde s bitmapou, smie sa vytiahnuť do čistej funkcie, ale **bez zmeny správania** (rovnaký výsledok pre všetkých 8 hodnôt aj pre neznámu hodnotu) – `UprightDecoder` používajú aj tváre. Ak by vytiahnutie nebolo triviálne, test sa napíše nad tým, čo sa dá, a zvyšok ide do `not_verified`. Patrí do H2-2. |
| R27 | Kam v repozitári | `app/src/main/assets/clip2/` = `selfcheck.bin`, `selfcheck_a.jpg`, `selfcheck_b.jpg` (spolu asi 46 kB v APK). `app/src/test/resources/clip2/` = `tokenizer_golden.json.gz`, `selfcheck_v2.json`, `imageprep/*.png` (asi 610 kB, do APK nejdú). `tools/siglip2/` v koreni repozitára = skripty z `h2-files/tools/`, `golden/README.md`, `image_sensitivity.json`, `SHA256SUMS.txt`. Súbory modelov (`models/*`) sa **necommitujú nikdy** (R1); `.gitignore` to poistí. Pred commitom zlatej sady tokenizéra programátor overí, že reťazce neobsahujú mená skutočných ľudí ani nič osobné (repozitár je verejný); ak nájde, taký reťazec zo sady vyhodí a napíše to do správy. |
| R28 | Samokontrola potrebuje JPEG ako súbor | Kopíruje sa do `cacheDir/clip2-selfcheck/`, po kontrole sa priečinok zmaže vo `finally`; zvyšky po páde sa zmažú na začiatku ďalšej kontroly. Nič sa nepíše do úložiska fotiek ani do `filesDir`. |
| R29 | Brána línie pre testy nad skutočnými súbormi | Premenné prostredia `SIGLIP2_MODEL_DIR` a `SIGLIP2_TOK_DIR` ukazujú na priečinok so súbormi. Nová premenná **`SIGLIP2_REQUIRE=1`** mení „súbory chýbajú → test preskočený" na **zlyhanie**. Brána línie beží vždy s `SIGLIP2_REQUIRE=1`; bez premenných (zostavenie vydania, cudzí stroj) sa tieto testy preskočia a zostavenie prejde. Všetky tri premenné musia byť v `app/build.gradle.kts` zapísané ako **vstupy testovacej úlohy** (cez `providers.environmentVariable`), inak Gradle po zmene premennej vráti starý výsledok z medzipamäte. Test na to: beh bez premenných a hneď po ňom beh s premennými sa nesmie skončiť ako „UP-TO-DATE" – programátor to overí ručne a zapíše do `verification`. |
| R30 | Skripty výroby modelov (`tools/make/`) | Commitujú sa už v H2-1 do `tools/siglip2/make/` (dokumentujú pôvod súborov, váhy v nich nie sú). `LICENSE`/`NOTICE` k váham ide až s H2-0. |

## 6. Stanovisko vedúceho k voľbám zjednoteného návrhu (`zadaniaH2/navrh-v2.md`, 8. 12.)

Redaktor zjednoteného návrhu spravil 13 volieb tam, kde rozhodnutia mlčali. Vedúci ich prečítal (časti A.4, B, C)
a **všetkých 13 prijíma**. Dve spresnenia sú záväzné pre zadania:

| Č. | Vec | Rozhodnutie |
|---|---|---|
| R31 | Kontrola zdravia indexu (B.3 bod 6, B.5) | Podmienka „priemerný kosínus 200 náhodných dvojíc < 0,90" sa vyhodnocuje **len keď má nový index aspoň 200 vektorov**. Pod 200 platí len kontrola konečných hodnôt a normy 1 ± 0,02. Dôvod: malá knižnica takmer rovnakých fotiek (napríklad 30 záberov tej istej tabule) by inak ostala navždy v stave TRANSITION, hoci je v poriadku; správnosť enkodéra už stráži samokontrola. Test: 30 takmer rovnakých vektorov → zdravé; 300 rovnakých vektorov → nezdravé. |
| R32 | „Spracovať všetko" v stave NONE a NEW bez modelu (voľba 1) | V jadre platí voľba redaktora: služba nový model sama nesťahuje a nehlási chybu. **Pre H2-8 je to záväzná úloha, nie voľná poznámka:** potvrdenie pred spracovaním (`IndexStartFlow` z línie E2a) v týchto stavoch ponúkne stiahnutie **nového** modelu rovnakým dialógom ako dnes starého (na mobilných dátach s voľbou „Spustiť bez hľadania predmetov"). Bez toho by sa človek po novej inštalácii k hľadaniu predmetov cez „Spracovať všetko" nedostal. Zapísať do časti G.2 (zoznam pre H2-8), ak tam už nie je. |

Ostatné voľby bez zmeny: prechod bez starého modelu obrazu plní rovno nový index; pri BROKEN pred prepnutím sa
súbory nového modelu mažú; `LoadGuard` stráži len vytvorenie sessie a prvý beh (krátke okno), preto sa ako pád ráta
aj ukončenie pre nedostatok pamäte; nová inštalácia s BROKEN ostáva bez hľadania predmetov; návrat maže nový model
aj celý nový index; prázdne prepnutie bez kritéria pokrytia; ručný štart jednej úlohy rieši H2-8; rodina v stave NONE
vektory neposiela ani neprijíma; opätovné stiahnutie len ručne; `helpers/NetworkInfo`; `golden_mismatch` je chyba
zostavenia, nie súborov.

## 7. Rozhodnutia k otázkam pisateľa zadania H2-2 (R33–R39, 8. 12. ráno)

Pisateľ zadaní SPOLOCNE, H2-1 a H2-2 položil sedem otázok. Rozhodnutia sú záväzné pre všetky zadania H2 rovnako ako
R1–R32. Kde zadanie hovorí inak, opraví sa zadanie.

| Č. | Otázka | Rozhodnutie |
|---|---|---|
| R33 | `SearchIndexDatabase` a jej schéma vznikajú už v H2-2, nie v H2-4 (LoadGuard zapisuje počítadlá pádov do `meta`) | **Áno.** Databázu presne podľa A.6 založí H2-2 aj s exportovanou schémou; rozdelenie súborov F.2 / F.4 sa tým mení. |
| R34 | H2-4 čaká v `git status` nový priečinok schémy, ktorý už bude commitnutý | **H2-4 schému len overí.** Po H2-4 je `git status --short app/schemas` prázdny. Ak H2-4 zistí, že entitu treba zmeniť, verzia ostáva 1 a `1.json` sa prepíše v tom istom commite s dôvodom v správe – smie sa to LEN preto, že databáza ešte nikdy nebola v žiadnej zostave mimo tejto línie. `search.db` je index, ktorý sa dá postaviť znova; people.db, faces.db, extras.db a family.db sa línia nedotkne. |
| R35 | Ukončenie procesu pri aktualizácii appky sa ráta ako pád pri načítaní | **Neráta sa.** Medzi „nie je pokus" pribúdajú `REASON_PACKAGE_UPDATED` (16), `REASON_PACKAGE_STATE_CHANGE` (15) a `REASON_FREEZER` (14). Ostatné ostáva podľa A.4: neznámy dôvod, `REASON_OTHER`, `REASON_SIGNALED`, `REASON_LOW_MEMORY` aj `REASON_CRASH_NATIVE` pokusom sú. `LoadGuardTest` má riadok pre každú konštantu. |
| R36 | Odchýlky `SiglipEncoder` od zmluvy: `guardContext: Context?`, vnorená výnimka `LoadFailure`, čistá funkcia `ioProblem` | **Prijaté s poistkou.** `guardContext` nemá predvolenú hodnotu – kto volá, musí ju napísať. `null` smie odovzdať len test; `H2StaticTest` stráži, že v `app/src/main` sa `SiglipEncoder` s `null` nevytvára. |
| R37 | `SelfCheck.run` nič neukladá; výsledok zapisuje `SelfCheck.record(store, report, stamp)` | **Áno.** Pre H2-5 je volanie `record` po každej samokontrole záväzná úloha s testom (samokontrola bez zápisu = zlyhaný test). Veta v h2-4 „výsledok zapisuje SelfCheck.kt" znamená `record`. |
| R38 | `golden_mismatch` pre všetky tri chyby zostavenia (nečitateľný `selfcheck.bin`, iné SHA modelov v hlavičke, nesedí SHA assetu JPEG) | **Áno**, všetky tri sú chyba zostavenia appky: súbory modelu sa nemažú a `markBroken` ich ignoruje. Správa samokontroly nesie popri `reason` aj pole `detail` (`bin_unreadable`, `model_sha`, `asset_sha`) – len pre diagnostiku v H2-8, logika sa podľa neho nerozhoduje. |
| R39 | Robolectric mimo `T/ui` | **Povolený len tam, kde ho krok výslovne žiada.** Taký test začína kontrolou JDK ≥ 21 a v bráne línie nesmie byť preskočený. Ak sa ukáže, že Robolectric s Room bez `-Pui` nebeží, test sa presunie do `T/ui/` (beží potom s dymovými testami v oboch režimoch); zostavovacie skripty sa kvôli nemu nemenia. |

## 8. Rozhodnutia po kontrole zadaní voči kódu (R40–R43, 8. 12. 09:05)

Kontrola „zadania voči kódu" našla 3× P1, 6× P2 a 3× P3. Všetky nálezy vedúci prijíma; tam, kde kontrola ponúkla
dve cesty alebo kde vec nepatrila žiadnemu kroku, platí toto. R40–R43 sú záväzné rovnako ako R1–R39.

| Č. | Vec | Rozhodnutie |
|---|---|---|
| R40 | Strom, proti ktorému sa zadania píšu | Zadania H2 sa kotvia na `rel-0.69` **po zlúčení línie E2a** (`6cde62900`): `IndexStartFlow`, `DeletePolicy`, `IndexDetailDialog`, `ClipModelPolicy.manualClip`, `IndexingService.EXTRA_WITHOUT_OBJECTS` a `IndexingService.start(context, task, allowMetered, withoutObjects)` existujú a línia H2 ich v krokoch H2-1…H2-7 NEMENÍ. `SearchRouting.allClipTasks` dostáva aj `withoutObjects`. V stave OLD a vždy pri `ENABLED = false` volá presne `ClipModelPolicy.manualClip` s tými istými vstupmi ako dnešné `IndexingService.allTasks` – rovnaký zoznam úloh aj rovnaký zápis dôvodu. Test: pre všetky kombinácie (ľahký profil, `withoutObjects`, model prítomný, mobilné dáta, `allowMetered`) dá `ENABLED = false` to isté ako strom `6cde62900`. V stavoch TRANSITION, NEW a NONE znamená `withoutObjects = true`: v tomto behu sa nespustí hľadanie predmetov ani prepočet a nič sa nesťahuje, bez zápisu chyby. Pred spustením programovania línie vedúci nechá zadania ešte raz preveriť proti konečnému stromu 0.69.0 (po zlúčení E1a). |
| R41 | Návrat k pôvodnému hľadaniu (`cancel` / `cancelNow`) a zámok s `trySwitch` | Platia OBE poistky z nálezu a jedna navyše. (1) `stop()` a `awaitIdle` bežia MIMO zámku; pod zámkom je len zmena stavu, `closeAndForget` a `deleteDatabase`. (2) Indexer po `stop()` už `trySwitch` nevolá (kontrola príznaku behu tesne pred volaním). (3) `cancelNow` si pod zámkom stav prečíta ZNOVA: ak medzitým prebehlo prepnutie na NEW, návrat sa nevykoná, nič sa nemaže a volajúci dostane výsledok „už prepnuté" (H2-8 ho ukáže vetou). Ak `awaitIdle` vyprší, návrat sa nevykoná (nič sa nezatvára ani nemaže) a vráti „skús znova". Testy: návrat počas behu skončí pod 10 s a po ňom do databázy nik nezapisuje; návrat po prepnutí nič nezmaže; vypršané čakanie nič nezmaže. |
| R42 | Výnimka pri vytvorení sessie modelu (B.4) – nepatrila žiadnemu kroku | Patrí **H2-5, krok 6**. Sessiu vytvor a zahrej PRED slučkou cez fotky. `LoadFailure` sa chytá mimo zachytávania chýb jednej fotky a beh ukončí po jednom pokuse. Potom sa overí SHA súborov: nesedí → súbor sa zmaže (stiahne sa znova podľa pravidiel sťahovania); sedí → `countLoadFailure`. Test: `LoadFailure` pri prvej fotke ukončí beh po 1 pokuse a počítadlo sa zvýši práve o 1. Veta „nedopĺňaj ju tu" z h2-5 sa vypúšťa. |
| R43 | Ostatné nálezy kontroly | Prijaté podľa návrhu opravy v náleze: `SelfCheck.record` po každej samokontrole (R37) s testom; `guardContext` bez predvolenej hodnoty a volania s dvoma argumentmi (R36); kódy 14/15/16 nie sú pokus o pád (R35); `SelfCheckReport.detail` (R38) a reakcia H2-5 na každú hodnotu; h2-4 schému len overuje (R33/R34); po `s.broken → onError` beh končí a encoder sa nevytvorí (test); `clipIndexed` je `internal`; SPOLOCNE odkazuje na R1–R43; kontrola prítomnosti starého modelu bez `mkdirs`. |

## 9. Rozhodnutia po kontrole úplnosti zadaní (R44–R51, 8. 12. 09:06)

Kontrola úplnosti našla 4× P1, 8× P2 a 5× P3. Nálezy, ktoré len žiadajú zapracovať R33–R43, sú prijaté bez ďalšieho.
Tu je to, čo potrebovalo rozhodnutie. R44–R51 sú záväzné rovnako ako R1–R43.

| Č. | Vec | Rozhodnutie |
|---|---|---|
| R44 | R39 (Robolectric + Room) proti pravidlu 3 v SPOLOCNE („jadro nesiaha do `T/ui/`") | Pravidlo 3 dostáva jedinú výnimku: test jadra s Robolectricom a Room, ktorý bez `-Pui` nebeží, smie krok založiť ako NOVÝ súbor v `T/ui/` s menom `H2…RoomTest`. Existujúce súbory v `T/ui/` nemení. Vypustiť taký test do `not_verified` sa nesmie. |
| R45 | Pravidlo „`SearchIndexDatabase.getInstance(` len v `K/clip2/`" stráži `H2StaticTest`, hoci neskoršie kroky pridávajú volania inde | Pravidlo má JEDEN test s menným zoznamom povolených súborov: `SearchIndexAccessTest` (založí ho H2-2, z `H2StaticTest` sa pravidlo vypúšťa). Každý krok, ktorý pridá volanie mimo `K/clip2/`, pridá svoj súbor do zoznamu v tom istom commite a zadanie kroku to výslovne hovorí (H2-4 `IndexStatus.kt`, H2-5 `PendingCounter.kt`, H2-7 `BundleApplier.kt` a `BundleBuilder.kt`). |
| R46 | Kľúčové pravidlá H2-5 bez testu | Testy sú povinné: (a) vetvy po samokontrole – `golden_mismatch` nič nemaže, pred prepnutím `markBroken`, po prepnutí `deleteAll` bez BROKEN; (b) `markBroken` v stave NEW nerobí nič; (c) cesta `current → LoadGuard.evaluate → markBroken`. |
| R47 | `LoadVerdict.offerRedownload` nikto nečíta; v NEW by opakovaný pád pri načítaní modelu zhadzoval proces pri každom behu a každom hľadaní | Keď `LoadGuard` v stave NEW vyhodnotí, že limit pádov pri načítaní je dosiahnutý, jadro model NENAČÍTA – ani indexer, ani hľadanie – kým sa nezmení pečiatka súborov (nové stiahnutie) alebo kým to používateľ ručne neskúsi znova (H2-8). Stav ostáva NEW, nič sa nemaže, BROKEN sa nenastavuje. Hľadanie podľa popisu vráti rovnaký stav ako pri chýbajúcom modeli, automatická úloha sa preskočí bez chyby, do diagnostiky ide jeden záznam. Test: po dosiahnutí limitu sa encoder nevytvorí; po zmene pečiatky sa skúsi znova. H2-8 musí `offerRedownload` a posledný dôvod ukončenia ukázať (zapísať do G.2). |
| R48 | Veci, ktoré jadro vedome necháva na H2-8, chýbajú v G.2; požiadavky na H2-0 chýbajú v G.3 | Do G.2 patrí všetko: ponuka nového modelu v `IndexStartFlow` v stavoch NONE a NEW bez modelu (R32), skúšobná kópia na meranie pred zapnutím (R15), `offerRedownload` a posledný dôvod ukončenia (R47), výsledky návratu „už prepnuté" a „skús znova" (R41). Do G.3: mená súborov pri zdroji sú tie z kódu (`visual.onnx`, `textual.onnx.part00–02`, `tokenizer.sgtk`), text sa sťahuje vždy po častiach; hosting sa prispôsobí kódu, nie naopak. |
| R49 | TRANSITION bez starého modelu obrazu: automatická úloha by mimo nabíjania prepočítala celú knižnicu (proti R23) | Mimo nabíjania spracuje úloha v tomto stave len fotky pridané PO začiatku prechodu. Všetko staršie rieši prepočet pri nabíjaní (`TASK_CLIP_UPGRADE`). Pri nabíjaní bez obmedzenia. Test s hranicou času. |
| R50 | Každý dôvod zlyhania samokontroly okrem `golden_mismatch` vedie pred prepnutím k BROKEN a zmazaniu 285 MB – aj `jpeg_missing` (obrázok z assetu sa nepodarilo dekódovať, napr. prechodný nedostatok pamäte) | Zlyhané dekódovanie obrázka samokontroly nie je chyba súborov modelu: nič sa nemaže, BROKEN sa nenastaví, samokontrola sa zopakuje pri ďalšom behu. V správe je to `golden_mismatch` s `detail = asset_decode`. Test. |
| R51 | Zmeny, ktoré prepínač `ENABLED` nevypína | Východisko: pri `ENABLED = false` sa appka správa presne ako 0.69. SPOLOCNE dostane oddiel „Zmeny, ktoré prepínač nevypína" s úplným zoznamom; každá položka má dôvod a test. Konkrétne: (a) stará cesta hľadania si pri vektore inej dĺžky zachová dnešné správanie (súčin cez kratšiu dĺžku), hľadanie nesmie spadnúť do chyby – `VectorMath.dot` s prísnou kontrolou dĺžky je len pre nový index; (b) kontrola dĺžky 2 048 B pri odosielaní starého vektora rodine je prijatá ako bezpečná zmena a ide do zoznamu; (c) ostatné nájdené položky rovnako: buď zachovať dnešné správanie, alebo zapísať do zoznamu s testom. |

## 10. Rozhodnutia k otázkam redaktora po zapracovaní nálezov (R52–R56, 8. 12. 09:29)

Redaktor zapracoval 24 z 25 nálezov (jeden platil len čiastočne) a položil päť otázok. Štyri nálezy druhej
kontroly, ktoré mal v podklade odrezané (koniec behu po `s.broken`, `clipIndexed` ako `internal`, odkaz na
všetky rozhodnutia v SPOLOCNE, čítanie prítomnosti starého modelu bez `mkdirs`), vedúci overil v textoch sám –
sú zapracované cez R43.

| Č. | Otázka | Rozhodnutie |
|---|---|---|
| R52 | R49: hranica „začiatok prechodu" = čas poslednej zmeny súboru `visual.onnx`; platí aj pre ručne spustenú úlohu mimo nabíjania | **Áno.** Čas fotky je `DATE_ADDED`. Keď sa čas súboru nedá prečítať, je nulový alebo v budúcnosti, berie sa „teraz" (mimo nabíjania sa potom nespracuje nič staršie – bezpečný smer). Ručný beh mimo nabíjania spracuje len fotky po hranici, zvyšok ostáva na nabíjanie; H2-8 to musí používateľovi povedať pravdivo (zapísať do G.2). |
| R53 | R47: záznam do diagnostiky = kľúč `SearchMeta.LOAD_LIMIT_STAMP` a jeden `Log.w`; ručné „skús znova" je `clearBroken`, ktoré maže aj tento kľúč | **Áno.** `Log.w` bez ciest a bez mien súborov používateľa. |
| R54 | R41: `cancel` vracia `CancelResult` (DONE, NOT_ALLOWED, ALREADY_SWITCHED, TRY_AGAIN, DISABLED) namiesto `Boolean` zo zmluvy A.8 | **Áno**, zmluva A.8 sa mení. |
| R55 | R50 a dôvod `shape` (zlá dĺžka alebo počet vektorov pri samokontrole) | Výnimku má naozaj len nedekódovaný obrázok samokontroly. `shape` sa správa ako ostatné zlyhania samokontroly: pred prepnutím BROKEN, po prepnutí zmazanie súborov; opätovné stiahnutie je len ručné, takže slučka sťahovania nevznikne. |
| R56 | R15 v G.2: ako zapnúť jadro len v skúšobnej kópii | Úloha pre H2-8: jadro zapína funkcia, ktorá v ostrej appke vracia vždy `false` a v skúšobnej kópii (`BuildConfig.DEBUG`) hodnotu skrytého prepínača v Nastaveniach (predvolene vypnutý). Statický test stráži, že mimo `BuildConfig.DEBUG` sa hodnota nedá zapnúť. V ostrej appke sa jadro zapne až samostatným rozhodnutím vedúceho po meraní na telefóne (R15). |

## 11. Rozhodnutia po kontrole dopracovania (R57–R60, 8. 12. 09:35)

Kontrola dopracovania potvrdila, že všetky P1 a P2 z oboch kontrol sú v textoch naozaj opravené, a našla osem
vecí (2× P2, 6× P3). Všetkých osem vedúci prijíma podľa návrhu opravy v náleze
(`diag/siglip2/kontrola-dopracovania.json`). Kde nález ponúkal voľbu, platí toto:

| Č. | Vec | Rozhodnutie |
|---|---|---|
| R57 | Kedy indexer uvoľní príznak `busy` – pred spätným volaním, alebo po ňom (zadania to mali dvojako) | **Jedno pravidlo pre všetky indexery: `busy = false` vo `finally` PRED volaním `onDone`/`onError`** – tak, ako dnes `ClipIndexer` uvoľňuje `isRunning`. Spätné volanie totiž môže hneď spustiť ďalšiu úlohu toho istého indexera (reťaz služby). Zapísať rovnako do A.10 aj A.11 a do h2-5 aj h2-6. |
| R58 | Návrat (`cancelNow`) a reťaz služby, ktorá po zastavení spustí nový beh | `SearchTransition.cancelling` (`@Volatile`) sa nastaví na začiatku `cancelNow` a zruší vo `finally`; hneď na začiatku sa volá aj `invalidate()`. `SearchIndexer.index` pri nastavenom príznaku skončí cez `onDone(0)` bez akéhokoľvek čítania alebo zápisu (ani `getInstance`). Test: počas `cancelNow` sa nový beh nespustí a `search.db` po návrate neexistuje. |
| R59 | Nadtyp výnimky `SiglipEncoder.LoadFailure` | `Exception`, nie `IllegalStateException` – v h2-2 aj v zmluve A.4. V h2-5 `runLoop` sa `LoadFailure` chytá výslovne a PRED všeobecným zachytením chyby jednej fotky. |
| R60 | Model sa po oprave R42 načítal aj vtedy, keď nie je čo spracovať | Zoznam fotiek sa zistí PRED vytvorením enkodéra. Čistá funkcia `needsEncoder(selfCheckOk, todo) = !selfCheckOk \|\| todo > 0`; samokontrola beží aj pri prázdnom zozname (bez nej by sa nikdy neprepli). Tabuľkový test a statický test poradia. |

## 12. Rozhodnutia k trom otázkam z tretieho kola (R61–R63, 8. 12. 10:07)

Tretie kolo (redaktor + nezávislá kontrola + druhá oprava) zapracovalo všetkých 8 nálezov a R52–R60. Kontrola
našla ešte 4 veci (1× P2, 3× P3); tri z nich potrebujú rozhodnutie vedúceho. Fakty o dnešnom kóde overil redaktor
aj kontrolór v strome `6cde62900` (`ClipMlModels.download` volá spätné volania vnútri `try`, pred `finally`).

| Č. | Otázka | Rozhodnutie |
|---|---|---|
| R61 | R57 („`busy = false` pred spätným volaním") a `ClipMlModels.download`, kde dnes spätné volania stoja vnútri `try`, ešte pred `finally { isRunning = false }` | **Platí výklad (b).** V `ClipMlModels.download` sa `busy = false` nastaví tesne PRED každým volaním `onDone`/`onError` a pre istotu ešte raz vo `finally`. Poradie spätných volaní a `isRunning` ostáva presne ako v 0.69 (R51: pri vypnutom prepínači sa správanie nemení). R57 sa tým spresňuje pre všetky indexery: **`busy = false` najneskôr tesne pred spätným volaním** – kde kód volá spätné volanie až za `finally`, stačí `finally`. Statický test: pred každým `onDone(`/`onError(` v `download` stojí `busy = false`. |
| R62 | Súbeh mimo R58: `SearchTransition.current` → `readInputs` číta `search.db` mimo zámku a môže ju otvoriť alebo znova vytvoriť práve počas návratu (`cancelNow`, medzi `closeAndForget` a `deleteDatabase`) | **Dve poistky, žiadny zámok na čítaní** (čítanie stavu nesmie čakať na dlhý `trySwitch`). (a) `SearchTransition.current`: hneď za kontrolou `ENABLED` stojí `if (cancelling)` → vráti tú istú snímku ako pri vypnutom prepínači (stav OLD podľa B.2 pravidlo 0), bez akéhokoľvek čítania (`LoadGuard`, `readInputs`, `existsOnDisk`, `getInstance`) a **bez uloženia do pamäte**. Návrat aj tak končí stavom `Mo ? OLD : NONE`. (b) `SearchIndexDatabase.getInstance` sa lieči sama: ak má uloženú inštanciu a súbor databázy na disku neexistuje, inštanciu zavrie, zabudne a vytvorí novú. Otvorená inštancia nad zmazaným súborom tak neprežije ďalšie volanie a opätovné stiahnutie v tom istom procese zapisuje do skutočného súboru. Druhé `closeAndForget` v `cancelNow` sa nepridáva. Zvyškové riziko (čítanie, ktoré prešlo kontrolou príznaku tesne pred začiatkom návratu, vytvorí po zmazaní prázdnu `search.db`) je neškodné: prázdna databáza nemá `ACTIVE` ani iné značky a stav vyjde rovnako ako bez súboru. Zapísať ako známe a prijaté. Testy: statický (v `current` stojí kontrola `cancelling` pred `LoadGuard.evaluate(` aj `readInputs(`), tabuľkový (snímka pri `cancelling` = snímka pri `!ENABLED`), Room test v `T/ui/` (súbor zmazaný pod otvorenou inštanciou → ďalšie `getInstance` vráti novú inštanciu, zápis a čítanie fungujú, súbor existuje). Veta „známy súbeh, nerieš" zo zadania H2-6 zmizne. |
| R63 | Hranica R49/R52 sa počíta zo stavu pred stiahnutím. Ručný beh, ktorý v stave NONE (starý index je, starý model textu nie) sám stiahne nový model, je po stiahnutí v TRANSITION – má hranicu použiť? | **Nie – platí zapísaný zámer.** Hranica sa počíta zo `s.state` z kroku 3 a `s` sa po stiahnutí nečíta znova. Ručný beh, ktorý nový model práve stiahol, spracuje celú knižnicu aj mimo nabíjania: je to výslovná voľba používateľa a bez nej by hľadanie podľa predmetu do najbližšieho nabíjania nenašlo nič (starý model textu chýba, zdroj je nový index). Ďalšie behy v TRANSITION mimo nabíjania už hranicu používajú (R52). Do G.2: H2-8 túto výnimku povie pravdivo („po stiahnutí sa hneď spracuje celá knižnica; ak beh zastavíš, staršie fotky sa dokončia pri nabíjaní"). Statický test z druhej opravy (v `index` stojí `clipCutoffSec(` za `SearchModels.ensure(` a medzi nimi nie je ďalšie `SearchTransition.current(`) ostáva. |

Štvrtý nález (príliš silná veta „určite uvidí" a `onDone(počet)` v kroku 5) je opravený bez rozhodnutia.

## 13. Rozhodnutia po štvrtom kole (R64–R66, 8. 12. 10:27)

Štvrté kolo zapracovalo R61–R63 a päť nálezov kontroly 3b. Redaktor pri tom našiel dve veci, ktoré R62 doslovne
nerieši. Obe som overil (Room 2.8.4 v bajtkóde knižnice, `IndexingService` v strome `6cde62900`).

| Č. | Otázka | Rozhodnutie |
|---|---|---|
| R64 | R62 (b) doslovne („uložená inštancia a súbor chýba → zavrieť a vytvoriť novú") by zavrelo aj ČERSTVÚ inštanciu, ktorú iné vlákno práve dostalo a ešte nepoužilo – Room vytvára súbor až pri prvom dotaze | **Lieči sa len OTVORENÁ inštancia:** `getInstance` uloženú inštanciu zavrie, zabudne a vytvorí novú len vtedy, keď `uložená.isOpen && !súbor.exists()` (pod tým istým zámkom, pod ktorým inštanciu vytvára). Čerstvá, ešte neotvorená inštancia sa vracia ďalej bez zmeny – nemá otvorený súbor, takže nie je čo liečiť, a súbor si vytvorí pri prvom dotaze. Overené v Room 2.8.4: `RoomDatabase.isOpen` = `connectionManager.isSupportDatabaseOpen()` = `supportDatabase?.isOpen ?: false` a `supportDatabase` sa nastaví až v spätnom volaní pri otvorení (automatické zatváranie appka nepoužíva). Room test (`H2SearchIndexHealRoomTest`) má preto DVA prípady: (1) dve volania `getInstance` po sebe bez dotazu vrátia TEN ISTÝ objekt, aj keď súbor ešte neexistuje; (2) po dotaze a `context.deleteDatabase` pod otvorenou inštanciou vráti ďalšie `getInstance` INÝ objekt, zápis a čítanie fungujú a súbor existuje. Ak by sa `isOpen` v teste správalo inak, programátor test neoslabuje a nahlási to; náhradné riešenie je vlastný príznak nastavený v `RoomDatabase.Callback.onOpen` a zrušený pri zatvorení. |
| R65 | R62 (a): snímka počas návratu je „ako pri vypnutom prepínači" (`inputs = null`), takže služba by v tom okne išla starou cestou: `autoTasks` otvorí `clip.db` (a ak neexistuje, vytvorí prázdnu), `runClip` a `runClipMl` môžu na Wi-Fi začať sťahovať STARÝ model (dnešné `ClipModelPolicy.autoClip` / `autoRestoreMl`), hoci návrat skončí v NONE (proti N1) | **Počas návratu služba úlohy hľadania nespúšťa.** (1) `runClip` a `runClipMl`: úplne prvý riadok je `if (SearchTransition.cancelling) { next(); return }` – pred `isRunning`, pred overením siete a pred rozhodnutím o ceste; žiadne hlásenie chyby, žiadne oznámenie. (2) `autoTasks`: pri `SearchTransition.cancelling` sa celá časť hľadania preskočí – nepridá sa `TASK_CLIP` ani `TASK_CLIP_ML` a nesiahne sa na `ClipDatabase`, `ClipModels` ani `ClipMlModels`. Kontrola v (1) je záväzná (zoznam úloh vzniká aj hodiny pred behom úlohy), (2) len bráni zbytočnému otvoreniu `clip.db`. Pri VYPNUTOM prepínači je `cancelling` vždy `false` (nastavuje ho len `cancelNow`, ktoré pri vypnutí nič nerobí), takže správanie 0.69 sa nemení – patrí do zoznamu „Prestavby s rovnakým správaním". Úloha preskočená v tomto okne (sekundy) sa spustí pri ďalšom behu; do rizík. Statický test: v `runClip` a `runClipMl` stojí kontrola `SearchTransition.cancelling` pred `isRunning`, `modelDownloadOk(`, `ClipIndexer.index(`, `ClipMlModels.download(` aj pred rozhodnutím o ceste; v `autoTasks` pred `ClipDatabase.getInstance(` a `ClipModels.`. Obrazovka hľadania sa počas okna nemení (snímka OLD): ak používateľ ťukne na ponuku stiahnuť starý model, úlohu zastaví (1) a po návrate pravidlá stavu (N1). |
| R66 | Krok 4 behu indexera (h2-5 bod 2): keď sťahovanie nového modelu zastaví `SearchIndexer.stop()` volané z `cancelNow` alebo `markBroken`, `ensure` vráti `STOPPED` a beh by skončil cez `onError(q1_stopped)`. Služba to nepovažuje za chybu len po tlačidle Zastaviť (`run.gen != stopGen`), takže po návrate počas sťahovania by používateľ videl chybu „zastavené" | **`STOPPED` zo sťahovania je zastavenie, nie chyba** – rovnako ako `HeavyGate.Stopped` v kroku 6 a ako dnes `ClipIndexer.index`: vetva nastaví `count = 0`, `error` ostane `null`, beh skončí jediným spätným volaním za `finally`, teda `onDone(0)`. Krok 12 sa nevolá. Veta „služba ho podľa `run.gen` nehlási ako chybu" z kroku 4 zmizne. Statický test v `SearchIndexerRulesTest`: vetva `STOPPED` v kroku 4 neobsahuje `error =`. Po tlačidle Zastaviť sa nič nemení (reťaz služby po zastavení ďalej nejde tak ako dnes). |

Spresnenie R65 po kontrole štvrtého kola (8. 12. 10:31): kontrola `SearchTransition.cancelling` patrí do KAŽDEJ vstupnej
funkcie služby, ktorá spúšťa úlohu hľadania – `runClip`, `runClipMl` aj `runClipUpgrade` (a každej ďalšej, ktorú
H2-5 založí). Stojí ako prvá vec vo vetve `if (SearchModelSpec.ENABLED)`, pred `SearchTransition.current`; mimo tej
vetvy sa nič nepridáva, takže pri vypnutom prepínači je kód cesty 0.69 doslova bez zmeny. To isté platí pre
`autoTasks`. Veta v Cieli h2-5 („v ostatných stavoch sa stará cesta nespustí (N1)") tým platí aj počas návratu.

Zoznam „Otvorené pre vedúceho po štvrtom kole" v `navrh-v2.md` sa tým uzatvára (položky → R64, R65; tretí nález
kontroly → R66).

## 14. Rozhodnutia po piatom kole (R67–R69, 8. 12. 10:50)

Piate kolo zapracovalo R64–R66. Nezávislá kontrola (`kontrola-kolo5.json`): **verdikt ok**, tri nálezy P3. Dva sú
len spresnenie textu (odkaz na dnešný `ClipIndexer.index` platí iba pre `HeavyGate.Stopped`; pole `cancelling`
číta v H2-5 aj služba) a zapracoval som ich bez rozhodnutia. Tretí a dve otázky redaktora rozhodujem tu. Úpravy
som do zadaní zapísal sám, bez ďalšieho kola – ide o pár viet a jeden blok kódu.

| Č. | Otázka | Rozhodnutie |
|---|---|---|
| R67 | R65 pokrýva `autoTasks` a vstupné funkcie služby, ale nie `allTasks`. „Spracovať všetko" v okne návratu dostane snímku ako pri vypnutí, číta `ClipModels` a sieť a na mobilných dátach bez starého modelu zapíše `fail(TASK_CLIP, a3_clip_metered_skipped)` – falošnú chybu, hoci návrat skončí v NONE | **`allTasks` časť hľadania počas návratu preskočí celú, rovnako ako `autoTasks`:** blok hľadania v 8.3 stojí za `if (!(SearchModelSpec.ENABLED && SearchTransition.cancelling))`. Žiadna úloha hľadania, žiadny zápis dôvodu, žiadne čítanie `ClipModels` ani siete; ostatné úlohy zoznamu sa nemenia. Pri vypnutom prepínači sa príznak nečíta a kód je cesta 0.69. Statický test R65 v `IndexTaskListsTest` sa rozširuje o `allTasks` (príznak v jednej podmienke s `ENABLED`, pred `SearchTransition.current(`, `ClipModels.` aj `fail(`). Dôsledok, prijatý: „Spracovať všetko" spustené v okne návratu (sekundy) hľadanie predmetov nezaradí; dobehne ho ďalší beh. |
| R68 | Čítania mimo služby (`IndexStatus`, `ClipSearch`, `PendingCounter` z obrazoviek) idú v okne návratu starou cestou a cez `LegacyClipIndex.dbOrNull` môžu vytvoriť prázdnu `clip.db`, aj keď návrat skončí v NONE | **Prijaté riziko, nerieši sa.** Prázdna `clip.db` stav nemení (I vyžaduje aspoň jeden riadok, B.1) a nič sa podľa nej nespustí. Je to rovnaký druh rizika ako prázdna `search.db` pri R62. Zapísané v h2-5 (odsek o návrate, `not_verified`) a v F.5. |
| R69 | `SearchModels.ensure` vráti `STOPPED` aj pri súbežnom volaní (h2-3 bod 3.4). Po R66 tak beh, ktorý narazí na už bežiace sťahovanie, skončí potichu s `onDone(0)` | **Prijaté, bez novej hodnoty výsledku.** Sťahovanie dobehne v prvom volaní a index spracuje ďalší beh (automatický alebo ručný). Chybová hláška „zastavené" by tu používateľovi nepovedala nič užitočné a nová hodnota (napr. `BUSY`) by v tejto fáze menila zmluvu H2-3. Zapísané v h2-5 krok 4, A.11 a F.5. |

Tým sú zadania H2-1 až H2-7 uzavreté. Pred programovaním platí R40: fakty o dnešnom kóde (čísla riadkov, mená)
sa ešte raz overia proti konečnému stromu 0.69.0.
