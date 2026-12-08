# Audit kódu pred 0.69.0 – súhrn pre línie E0′, E2a a E1a

Kód: vetva `ui069-e0`, commit `2c765834b` (hotová 0.68.0, 83 commitov od `322f702dd`), len čítanie. Gradle som nespúšťal,
v kóde som nič nemenil. Čísla riadkov platia pre tento commit. Cesty sú relatívne ku koreňu repozitára.
Tento súbor časti auditu nekopíruje. Robí z nich jeden pracovný podklad: čo je najdôležitejšie, čo sa môže stratiť,
v čom si časti protirečia (rozhodnuté čítaním kódu) a ako upraviť zadania.

**Skratky ciest:** `K/` = `app/src/main/kotlin/org/fossify/gallery/` ·
`MA` = `K/activities/MainActivity.kt` · `SA` = `K/activities/SettingsActivity.kt` · `MedA` = `K/activities/MediaActivity.kt` ·
`VPA` = `K/activities/ViewPagerActivity.kt` · `MAd` = `K/adapters/MediaAdapter.kt` · `DA` = `K/adapters/DirectoryAdapter.kt` ·
`PPA` = `K/adapters/PhotoPathsAdapter.kt` · `IS` = `K/services/IndexingService.kt` · `SS` = `K/activities/SearchScreen.kt` ·
`MAN` = `app/src/main/AndroidManifest.xml` · `T/` = `app/src/test/kotlin/org/fossify/gallery/`.
Odkaz na časť auditu: `č1 r. 33` = `audit-1-mapa.md`, riadok 33 jeho hlavnej tabuľky; `č2 B5` = `audit-2-presun.md`, riziko B5 a pod.

---

## 1. Ako čítať audit

| Súbor | Čo v ňom je | Body zadania e0-1 (časť A) | Kto ho potrebuje |
|---|---|---|---|
| `diag/ui-069/audit-1-mapa.md` | Mapa hlavnej obrazovky dnes: 62 vstupov (horná lišta, ⋮, spodná lišta, Domov, Priečinky, Posledné, Preskúmať, štartové dialógy a automatické akcie) → id → obsluha → cieľ → miesto po E1a. Externé vstupy X1–X23. Spúšťače v Nastaveniach S1–S30. | A1 (mapa), časť A8 (externé vstupy) | E1a (všetko), E0′ B (NavigationMap, FunctionMap) |
| `diag/ui-069/audit-2-presun.md` | Funkcie MainActivity podľa budúcich kariet (33 riadkov s rozsahmi od–do), čo ostáva v MainActivity, všetky členské polia a ich používatelia, zdieľaný stav a návrh držiaka `MainScreenState`, riziká B1–B16, čo sa načíta v `onResume` a s akou brzdou. | A2 (funkcie na presun), A8 (riziká E1a) | E1a |
| `diag/ui-069/audit-3-plan.md` | Body plánu E0, E1, E2 a zadaní proti kódu (platí / hotové v 0.68 / zmenené / chýba miesto, 63 riadkov). Kap. B: každé čítanie a zápis `config.showAll`, `start_page`, `PAGE_*`, `searchAllFilesByDefault`, `skipDeleteConfirmation`, `tempSkip*`, `useRecycleBin`, `DeleteWithRememberDialog`, hesla na mazanie. Kap. C: stav poistky (statické a dymové testy, čo E1a a E2a rozbijú). | A3 (neplatné predpoklady), A4 (kľúčové voľby) | E1a, E2a, E0′ B |
| `diag/ui-069/audit-4-mazanie-dialogy.md` | Všetky cesty mazania (45 riadkov: dialóg, Kôš, heslo, vypnutý Kôš, Obľúbené/Kôš, „nepýtať sa“) a stav po OD-12. Dialógy mimo pravidla a stav `DialogPatternTest`. Dlhé podržanie na všetkých zoznamoch. | A5 (mazanie), A6 (dialógy) | E2a |
| `diag/ui-069/audit-5-texty.md` | Efektívny slovenský text (aj z commons), vykanie (0 nálezov), „Fossify“, slová mimo slovníka, texty natvrdo v Kotline. 41 nálezov s priradením k etape. | A7 (texty) | E2a (väčšina), E1a (r. 14–18, 38) |

Značky v častiach: **CHÝBA** = bez miesta v pláne aj v rozhodnutiach · **Upresniť** = miesto je, ale správanie alebo karta nie sú
určené · **platí / hotové v 0.68 / zmenené / chýba miesto** (časť 3) · **neoverené** = len odvodené z kódu, nespustené.
Každá časť má na konci oddiel „Zmeny po nezávislej kontrole“. Platí opravená verzia v súbore. Kde sa súbor líši od súhrnu kontrolóra,
platí súbor (pozri kap. 5).

Zadania odkazujú na „audit kap. 1–4 a 8“ (e1a-1) a „kapitoly 4–7“ (e2a-1). Tie čísla sú body e0-1 A1–A8 zo stĺpca vyššie.

---

## 2. Desať najdôležitejších zistení

1. **Spúšťanie spracovania má od 0.68 viac ciest, než s nimi počíta `IndexStartFlow`.** Riadok stavu na Domove pri
   „spracované, chýba model“ volá `SearchScreen.downloadClip` (`MA:705-708`). To je `TASK_CLIP`: stiahne model a spracuje fotky
   (`SS:186-196`, jedna úloha beží s `allowMetered = true`, `IS:200`). Inak Domov spustí `TASK_ALL` bez potvrdenia
   s `allowMetered = false` (`MA:709-711`). Na mobilných dátach bez modelu sa potom CLIP nespustí a zapíše sa chyba (`IS:244-250`).
   Nastavenia robia to isté s otázkou na mobilných dátach a `allowMetered = true` (`SA:1428-1451`). Ďalšie spúšťače sú v ponukách
   hľadania: `downloadClip` a `downloadMultilingual` (`SS:139-155, 199-206`; volajú ich `K/activities/SearchActivity.kt:212`
   a `MedA:540`). Logika „spýtať sa na mobilných dátach“ je dvakrát (`SA:1537-1554`, `SS:209`). Zadanie e2a-1 b. 6 pozná len
   postup „potvrdiť → otázka na mobilné dáta → štart“.
2. **Karta „Na upratanie“ bez indexu je v MainActivity, nie v Podobných a duplikátoch.** Bez pHash indexu spustí `TASK_PHASH`
   bez potvrdenia (`MA:818-828`). `CompareListActivity` spracovanie nespúšťa. E2a sa MainActivity dotknúť nesmie, preto to zapojenie
   (e2a-1 b. 6) urobiť nemôže. Vstupy do Podobných sú dnes dva a správajú sa rôzne: z Domova s `preferredTab` (`MA:821`),
   z Preskúmať bez záložky, teda s uloženou `PREF_TAB` (`MA:566-568`, `K/activities/CompareListActivity.kt:91-95`).
3. **Heslo na mazanie vypína potvrdenie vo všetkých troch hlavných cestách.** Ide o album a Hľadanie (`MAd:550-553`), prehliadač
   (`VPA:1299-1302`) a Priečinky (`DA:653-655`), kde to platí aj pre „Zmazať“ na virtuálnom Koši = vysypanie. Pri vypnutom Koši
   to znamená trvalé zmazanie bez potvrdenia. Poradie krokov je dnes **MANAGE_MEDIA → heslo** (`MAd:549-552`, `VPA:1298-1300`),
   nie „heslo → MANAGE_MEDIA“, ako píše e2a-1 b. 2. `PPA` robí heslo → potvrdenie a výzvu MANAGE_MEDIA pri mazaní nemá (`PPA:347-355`).
4. **Mazanie priečinkov skrýva dve funkcie, ktoré `DeletePolicy` (TO_BIN | PERMANENT) nepozná.** „Zmazať“ na virtuálnom priečinku
   Obľúbené nemaže súbory, ale zruší všetky označenia Obľúbené (`DA:715-722`). Dialóg pritom hovorí o vymazaní priečinka
   (`DA:673-689`). Pri výbere viacerých priečinkov s Košom sa Kôš vysype natrvalo pod textom „presunúť do Koša“ (`DA:675-690, 716-717`).
   Rozhodnutie Kôš/natrvalo pri priečinkoch a resety `tempSkip*` sú v MainActivity (`MA:285-286, 1309-1327, 1786`), na ktorú E2a nesmie.
5. **MainActivity neukladá žiadny stav a pri otočení vzniká nanovo** (`MAN:86` má len `configChanges="orientation"`; grep
   `SaveInstanceState` v `MA` = 0). Po otočení sa znova otvorí predvolený priečinok, lebo sa neukladá `mWasDefaultFolderChecked`
   (`MA:220, 1601-1604`). Ručné spustenie úvodnej stránky sa riadi `start_page`, nie obnovenou stránkou (`MA:486-503`).
   Karta na indexe 0 pri studenom štarte nedostane `onPageSelected` (dnes to obchádza ručné volanie `MA:499-503`). Po E1a tam budú
   Fotky, preto `onShown` treba volať pri štarte aj po obnove (D1, č2 B2, B3, B8).
6. **Bez spoločného držiaka sa pri presune stratia väzby medzi kartami a ticker nemôže ísť do MoreTab.** Pager drží stránky ako
   pevné deti XML, preto `offscreenPageLimit` musí byť počet kariet − 1 (`MA:419`, `K/adapters/MainPagesAdapter.kt:16-19`).
   Väzby naprieč kartami: zmazanie na Posledných prepočíta Domov (`MA:1069-1074`), zmena knižnice zneplatní Posledné z kódu Priečinkov
   (`MA:2631`), dialóg z PC obnoví len priečinky (`MA:1385-1388`). Pri výmene adaptéra Posledných ostane visieť výber (CAB)
   (`MA:1064, 1138-1146`). Ticker tiká každé 2 s na každej stránke a dopyt robí len na Domove (`MA:1276-1294`). Bodka na „Viac“
   ho potrebuje práve mimo Viac, čo je v rozpore s e1a-1 b. 10.
7. **„Dočasne zobraziť vylúčené“ obsah Fotiek nemení, „Dočasne zobraziť skryté“ áno, ale cache neobnoví.** `Visibility` berie
   vylúčené vždy (`K/helpers/Visibility.kt:46`) a skryté podľa `temporarilyShowHidden` (`:48`). Posledné vylúčené skrývajú zámerne
   (`K/helpers/RecentPaths.kt:3-5`). Prepínač skrytých znova načíta len priečinky (`MA:1707-1713`). Bod 4 zadania e1a-1 (d7) preto
   platí len pre skryté a potrebuje zneplatnenie Fotiek a Spomienky.
8. **Počty na Preskúmať idú mimo filtra súkromia.** Osoby sa počítajú bez `FaceVisibility` (`MA:594-599`), dokumenty cez
   `countWithText` (`MA:601-605`) a miesta cez `countGeotagged` (`MA:606-610`), oboje bez `Visibility`. Presun 1 : 1 na kartu Hľadať
   a do čipov Zbierok by tento únik preniesol (pravidlo 2, d4). Počet Pohyblivých fotiek je z prefs `special_count` (`MA:612-617`,
   zapisuje `K/activities/SpecialActivity.kt:149-153`), nie zo `SpecialPhoto.ScanCache`, ako píše plán.
9. **Pole v hornej lište sa Lukášovi na Priečinkoch zmení.** `searchAllFilesByDefault` je predvolene `true`
   (`K/helpers/Config.kt:616-620`), takže lupa dnes na každej stránke otvorí Hľadanie (`MA:1467-1478`). Po OD-3 bude na Priečinkoch
   filtrovať. To patrí do zoznamu zmien. V režime výberu pre inú appku dnes pole aj odkaz pod filtrom otvoria SearchActivity, ktorá nič
   nevráti (`MA:1475`, `MA:395-397, 1484`).
10. **Poistka a detekt spadnú už pri kompilácii, ak ich línie neupravia.** Ide o `T/ui/MainScreenSmokeTest.kt:69` (`PAGE_FOLDERS`),
    `T/ui/ScreenshotsTest.kt:74-77, 84` (`nav_home/recent/explore`) a `:23, 154` (`DeleteWithRememberDialog`). Testy v `ui/` sa
    kompilujú vždy (`app/build.gradle.kts:143-153`). `T/texty/SlovakTextsTest.kt:105-119` (`NAMED`) pevne drží dnešné texty mazania.
    Detekt baseline je viazaná na `MainActivity.kt` (`app/detekt-baseline.xml:63-64, 630, 1000, 1397-1398`). Presunutý kód
    s `catch (e: Throwable)` (`MA:759, 794, 895, 1047`), dlhým riadkom (`MA:1062`), číslom `3` (`MA:1087`) a zložitými funkciami
    v nových súboroch zlyhá. Baseline sa meniť nesmie.

---

## 3. Čo sa môže stratiť

Všetky riadky **CHÝBA** a **Upresniť** z častí 1–5 a ďalšie funkcie a vstupy bez miesta v pláne alebo v zadaní 0.69.0. Stĺpec
„Návrh“ je **návrh** podľa ducha rozhodnutí (každý cieľ má jedno miesto, čistý presun D11, nič sa nestratí, správanie mimo zadania
sa nemení). Nie je to rozhodnutie. Kde návrh potrebuje vedúceho, odkazujem na otázku v kap. 7.

### 3.1 Spracovanie knižnice a riadok stavu

| # | Vstup / funkcia | Kde je dnes | Zdroj | Návrh (kam patrí) |
|---|---|---|---|---|
| C1 | Ťuk na riadok stavu pri „chýba len model“ → `SearchScreen.downloadClip` = `TASK_CLIP` (otázka len na mobilných dátach a len bez modelu) | `MA:705-708`, `SS:186-196` | č1 r. 33 **CHÝBA**, č2 r. 19, č3 A2 r. 21 | **Návrh:** `IndexStartFlow` z E2a dostane túto vetvu ako tretí výsledok rozhodnutia. E1a ju zapojí do riadku Spracovanie knižnice vo Viac. |
| C2 | Rovnaká vetva v Nastaveniach | `SA:1431-1436` | č1 S1 | **Návrh:** E2a pri zapojení `IndexStartFlow` do `setupIndexOverview` vetvu zachová. |
| C3 | Texty stavu z 0.68: denný limit (`pausedByLimit`), chyba, „chýba model“ | `MA:884-921` (vetvy `:898-918`) | č2 r. 22, č3 A1 | **Návrh:** `refreshHomeStatus` presunúť do MoreTab celé, 1 : 1. |
| C4 | Ponuky v riadku stavu hľadania: stiahnuť model, spracovať zvyšok, viacjazyčný model | `SS:139-155, 199-206` → `K/activities/SearchActivity.kt:212`, `MedA:540` | č3 A1 „Hľadanie“ | Nie je v pláne ani v e2a-1. **Návrh:** nechať ako dnes (výslovná voľba v hľadaní). Rozhodnutie je otázka Q5. |
| C5 | „Na upratanie“ bez indexu → `TASK_PHASH` bez potvrdenia | `MA:818-828` | č1 r. 25, č3 A2 r. 22 | **Návrh:** E1a krok 2 cez `IndexStartFlow(TASK_PHASH)` (e1a-2 b. 3), nie E2a |
| C6 | Dva vstupy do Podobných a duplikátov s rôznym správaním: Domov s `preferredTab` a počtami, Preskúmať bez záložky (`PREF_TAB`) | `MA:818-828` vs `MA:566-568` | č1 r. 52 **Upresniť** | **Návrh:** vo Viac jeden riadok so správaním Domova (počty `HomeStats`, `preferredTab`). Kým výpočet nedobehne, ťuk otvorí zoznam bez záložky ako dnes z Preskúmať. |
| C7 | Počet spomienok a počty Podobných „duplikáty · série“ na kartách Preskúmať | `MA:638-654` | č2 (súhrn kontrolóra) | **Návrh:** počty Podobných do riadku vo Viac (z `mLastHomeStats`), počet spomienok k odkazu „Všetky spomienky ›“ na Fotkách |
| C8 | Zastaviť spracovanie: v UI dnes len akcia notifikácie | `IS:837, 850-855, 153-161` | č3 A1 | Nová funkcia vo Viac (e1a-2 b. 2). **Návrh:** `IndexingService.start(ctx, IndexingService.TASK_STOP)` (`IS:1044, 1154-1165`), tlačidlo len počas behu, lebo pri nebežiacej službe by sa krátko spustila služba v popredí (`IS:148, 160`) |
| C9 | Text „Hotovo ✓ … Podržaním zobrazíš rozpis.“ na Domove klame, podržanie tam nie je | `app/src/main/res/values/strings.xml:102`, `MA:704-713`; rozpis len `SA:1452-1455` | č5 r. 18 | **Návrh:** Viac ukáže riadky úloh (e1a-2 b. 2), takže použije nový text bez vety o podržaní (`strings_e1a.xml`). Nastavenia ostávajú. |
| C10 | Ticker živého stavu a bodka na „Viac“ | `MA:1276-1294` | č2 B10 | **Návrh:** ticker ostáva v MainActivity alebo v držiaku. Pri tiku nastaví bodku, MoreTab obnoví len keď je aktívna. |
| C11 | Pokračovanie spracovania po dennom limite | `MA:1260` → `IS:1116-1124`; notifikácie otvárajú len launch intent `IS:843-848, 891` | č1 X12 | Ostáva v `MainActivity.onResume`, nie v karte |
| C12 | „Nová verzia rozpoznávania tvárí“ (`settings_face_v2`) | `SA:1201-1231`, mimo `advancedHolders` `SA:1558-1570` | č1 S8 **CHÝBA** | V 0.69.0 sa Nastavenia nemenia. **Návrh:** doplniť do tabuľky D9 pre E5 ako spúšťač. |

### 3.2 Hlavná obrazovka: karty, ⋮, lišta, životný cyklus

| # | Vstup / funkcia | Kde je dnes | Zdroj | Návrh |
|---|---|---|---|---|
| C13 | Vstup do MemoriesActivity aj bez nájdenej spomienky (dlaždica a karta Preskúmať sú vždy) | `MA:694-696`, `MA:551-553`; karta Spomienka len pri nájdenej `MA:863-874` | č1 r. 30 **Upresniť** | **Návrh:** odkaz „Všetky spomienky ›“ na Fotkách viditeľný vždy, nielen pri karte Spomienka (pravidlo 7) |
| C14 | Fotky: potiahnutie nadol, stĺpce štipnutím (`recent_columns`), hlásenie zlyhania, opätovný ťuk = hore | `MA:400, 1085-1094, 1062, 433-440` | č2 r. 2, 7, 8 | PhotosTab, presun 1 : 1 (`bind`, `onReselected`) |
| C15 | Zneplatnenie Fotiek a Spomienky po zmazaní, po zmene knižnice a po dialógu z PC | `MA:1069-1074`, `MA:2631`, `MA:1385-1388` | č2 kap. 3.1–3.2 | Udalosti držiaka `libraryChanged()`. Výpočet až v `onShown` s pôvodnou brzdou. |
| C16 | „Dočasne zobraziť skryté“ → Fotky a Spomienka | `MA:1707-1713`, `K/helpers/Visibility.kt:48` | č2 B7 | `visibilityChanged()` zneplatní Fotky a Spomienku. ⋮ na Priečinkoch aj Fotkách (d7). |
| C17 | „Dočasne zobraziť vylúčené“ na Fotkách | `K/helpers/Visibility.kt:46`, `K/helpers/RecentPaths.kt:3-5` | č1 r. 13 **Upresniť** | **Návrh:** len ⋮ Priečinky. Na Fotkách nemá účinok, teda tam nemá ani miesto. |
| C18 | Ikona `show_all` (dnes v lište na všetkých stránkach) | `app/src/main/res/menu/menu_main.xml:16`, `MA:1495, 1669-1682` | č1 r. 4 **Upresniť**, č3 A2 r. 28 | **Návrh:** ⋮ na Fotkách podľa plánu 1.1. Správanie `showAllMedia()` sa nemení (OD-5). |
| C19 | ⋮ „Ďalšie aplikácie Fossify“ | `menu_main.xml:86`, `MA:1505`, viditeľnosť `MA:1441-1442` | č3 A2 r. 27 | Plán 1.4 r. 11: Viac → Aplikácia, len pri `!hide_google_relations`. Vo foss sa neukáže (`app/src/foss/res/values/bools.xml:4`), Lukáš o nič nepríde. Obsluhu treba nechať, lebo položku stráži `MenuHandlersTest`. |
| C20 | ⋮ „Nastaviť ako predvolený priečinok“, ktorý v skutočnosti predvolený priečinok ruší | `menu_main.xml:58`, `MA:2412-2415` | č1 r. 15 | Nie je to strata. **Návrh:** E1a (jediná smie meniť `menu_main.xml`) prepne titulok na existujúci `unset_as_default_folder` „Odobrať predvolený priečinok“ (`app/src/main/res/values-sk/strings.xml:32`). |
| C21 | Potiahnutie medzi stránkami pagera | `MA:485`, commons `MyViewPager` | č1 r. 22, č2 B16 | Čistý presun: ostáva. Konflikt s vodorovným riadkom Zbierok je otázka Q2. |
| C22 | Volanie `refreshHomeFolders` z kódu Priečinkov | `MA:2408-2409` | č2 r. 24, B15 | Odstrániť spolu s `refreshHomeFolders` a `HOME_FOLDERS_COUNT` (`MA:191`) |
| C23 | Ochrana pred opätovným otvorením predvoleného priečinka | `MA:220, 1601-1604` | č2 B2 | Uložiť spolu so `STATE_TAB`, alebo `openDefaultFolder` len pri `savedInstanceState == null` |
| C24 | Hlásenie chyby štartu (poistka) | `MA:313-325, 381-393` | č2 (súhrn kontrolóra), č1 r. 55 | `bind()` nových kariet v tom istom `try/catch` |
| C25 | Automatické akcie pri štarte a návrate (rodina, DataSafety, Kôš po 30 dňoch, dočasný priečinok, `startAutoOnce`, `autoScanIfStale`) | `MA:282-294` (Kôš `288` → `2641-2660`, priečinok `287` → `1538-1556`), `374-378`, `1259-1270`, `1329` | č1 r. 62, č4 r. 29, 45 | Ostávajú v `MainActivity.onCreate`, `onResume` a `onDestroy`, nikdy nie v `onShown` karty |
| C26 | Dialóg „Čo je nové“ z commons | `MA:341, 2747-2751` | č1 r. 61 | Ostáva v MainActivity, účinok neoverený |
| C27 | Odkaz do Hľadania a pole v lište pri výbere pre inú appku | `MA:395-397, 1484`; `MA:1475` | č1 r. 1, 2; č2 B4c | V PICK skryť a strážiť (`mIsThirdPartyIntent`), d3 |
| C28 | Podržanie s celým menu (aj Zmazať) v Priečinkoch pri GET_CONTENT `image/*`/`video/*` | `MA:2497` → `DA:117, 162` | č1 r. 39, X2 | **Návrh:** ostáva ako dnes (čistý presun). Rozhodnutie je otázka Q1. |
| C29 | Návrat zo „Zobraziť všetko“ (`switchToFolderView` spustí novú MainActivity) | `MedA:722-727` (viditeľné `:372, 412`) | č1 X23 | V 0.69.0 bez zmeny (E1c). NavigationMap ho má pokryť. |

### 3.3 Zbierky (e1a-2)

| # | Vstup / funkcia | Kde je dnes | Zdroj | Návrh |
|---|---|---|---|---|
| C30 | Názov „Pohyblivé fotky a panorámy“ (OD-13) pre SpecialActivity, ktorá ukazuje aj HDR a RAW | `app/src/main/res/values/strings.xml:211-212`, `app/src/main/res/layout/page_explore.xml:236, 243` | č1 r. 51 **Upresniť**, č5 r. 15 | Otázka Q3 |
| C31 | Počty v čipoch Dokumenty a Pohyblivé | `MA:601-605` (bez Visibility), `MA:612-617` (prefs) | č1 r. 50, 51; č3 A2 r. 19 | Dokumenty bez čísla, kým počet nejde cez Visibility (e1a-2 b. 1). Pohyblivé z `special_count` (hotové dáta). Či ich SpecialActivity zapisuje až po filtri, je **neoverené**. |
| C32 | Počet osôb (karta Ľudia) a miest | `MA:594-599`, `MA:606-610` | č1 r. 48, 49 | Ľudia cez `FaceVisibility` alebo bez čísla. Miesta bez čísla (plán R6). |

### 3.4 Mazanie a Nastavenia (e2a-1)

| # | Vstup / funkcia | Kde je dnes | Zdroj | Návrh |
|---|---|---|---|---|
| C33 | „Zmazať“ na virtuálnom priečinku Obľúbené = zrušiť všetky označenia | `DA:715-722`, text `DA:673-689` | č4 r. 14 | Funkcia nemá v pláne ani v `DeletePolicy` miesto. Otázka Q6. **Návrh:** tretí výsledok `DeletePolicy` s pravdivým textom. |
| C34 | Zmiešaný výber s Košom vysype Kôš natrvalo | `DA:716-717` | č4 r. 15 | Otázka Q6. **Návrh:** text potvrdenia to povie. |
| C35 | „Vynechať Kôš a vymazať natrvalo“, „Nepýtať sa už v tomto spustení“, „Stále preskočiť potvrdenie vymazania súborov“ | `dialog_delete_with_remember.xml:24, 31`, `SA:716-722` | č4 F2, č5 r. 2–3 | Zanikajú podľa OD-12. V zozname zmien treba použiť tieto skutočné mená. |
| C36 | Automatické zmazanie prázdneho priečinka po zmazaní poslednej fotky (album, prehliadač) | `MedA:746-756, 1209`; `VPA:1545-1556` | č4 r. 44 | Veta „Prázdny priečinok sa potom…“ platí aj tu. `DeletePolicy` ju má skladať podľa `deleteEmptyFolders` aj pre album a prehliadač. |
| C37 | Mazanie v albume pri výbere viacerých fotiek pre inú appku | `MedA:609-614`, `MAd:171` | č4 r. 43 | Rovnaký tok ako bežný album, pokryje ho zmena v `MAd` |
| C38 | Hromadné mazanie zamknutých priečinkov ich potichu vynechá | `DA:741-751` | č3 A2 r. 61 | Mimo zadania, nemeniť. Plán E2 R6 to opisuje inak. |
| C39 | Dialóg z PC: dve potvrdenia za sebou, druhé bez „natrvalo“ | `K/sync/PcMarkedPrompt.kt:79-148` | č4 r. 22 | Mimo zadaní 0.69.0. Otázka Q7. |
| C40 | Heslo na mazanie nechráni vysypanie Koša, porovnávač, „Ponechať najlepšiu“, dialóg z PC ani web | `MedA:689-703`, `DA:406-436`, `SA:826-835`, `K/compare/CompareTrash.kt`, `K/compare/CompareBulkKeep.kt` | č4 F4 | Mimo zadaní. Otázka Q7. |
| C41 | Sféra: X namiesto šípky; šípka v Hľadaní zatvára na dvakrát; lišta „Späť“ 8 s v porovnávači a 10 s v zozname | `app/src/main/res/layout/activity_sphere_capture.xml:51-57`; `K/activities/SearchActivity.kt:113-119`; `K/activities/ComparatorActivity.kt:611`, `K/activities/CompareListActivity.kt:480` | č3 A2 r. 50, 52, 54 | Plán E2, žiadne zadanie 0.69.0. Otázka Q8. |

### 3.5 Texty bez zadania (podrobne v časti 5)

| # | Text | Kde je dnes | Zdroj | Návrh |
|---|---|---|---|---|
| C42 | „Filter médií“ ako nadpis troch rôznych filtrov | `K/activities/DocsActivity.kt:177`, `K/activities/MapActivity.kt:316`, `K/activities/SpecialActivity.kt:233`, `res/menu/menu_docs.xml:7`, `res/menu/menu_map.xml:7` | č5 r. 8 | **Návrh:** E2a (plán E2: „Druh dokumentu“, „Druh fotky“, „Osoby na mape“) |
| C43 | „Mapa (výber)“, „Mapa“ | `app/src/main/res/values/strings.xml:244-245` | č5 r. 9 | **Návrh:** E2a → „Miesta“ |
| C44 | „Prepojiť telefón“ (+4 vety, ktoré ho citujú), kanál „Rodinné prepojenie“ | `values/strings_family.xml:5, 31, 61, 67`, `values/strings_family_send.xml:10, 23` | č5 r. 10–11 | **Návrh:** E2a, naraz |
| C45 | Nápoveda „Vyhľadať priečinky“, názov „Vyhľadávanie“, odkaz „Prepnúť na vyhľadávanie súborov…“ | commons `search_folders`, `search`; `app/src/main/res/values-sk/strings.xml:30` | č5 r. 12–13 | **Návrh:** E2a v `values-sk/` (odkaz → „Hľadať v celej knižnici“, ako ho volá e1a-1 b. 8) |
| C46 | „Galéria beží ďalej…“, „Galéria“ v Nedávnych, „Fossify Gallery“ v pozvánke O aplikácii | `values/strings.xml:572`, `values-sk/strings.xml:3`, `K/extensions/Activity.kt:187` | č5 r. 25–27 | **Návrh:** E2a. Pozvánka vedie na upstream (otázka Q9). |
| C47 | `select_all`, `loading` z `values/` sa na slovenskom telefóne nikdy neukážu | `values/strings.xml:22, 55` vs commons `values-sk` | č5 r. 7 | **Návrh:** E2a prepisuje v `values-sk/` |
| C48 | Texty s cestou „v Nastaveniach → …“ (11×) a na webe „Nastavenia → PC server“ | č5 r. 19, 22 | č5 | V 0.69.0 platia. **Návrh:** zadanie E5. |

---

## 4. Čo z plánu už neplatí

Podrobne v `audit-3-plan.md` kap. A1 a A2 (stĺpec „Stav“). V skratke:
- **Hotové v 0.68:** Posledné filtrujú cez `Visibility` a `RecentPaths.visible` so stropom `RecentPaths.LIMIT` (A1). Dialógy Sféry,
  Pairing a DataSafetyUi idú cez `getAlertDialogBuilder`, ručná adresa je len v DEBUG (A2 r. 52–53). Tykanie textov commons, d2
  (A2 r. 56, č5 kap. 0). `SlovakTextsTest` namiesto plánovaného `StringsSlovakTest` (A2 r. 9). Statické testy z plánu 3.3 okrem
  `ActivityPatternTest` a `DeletePatternTest` (A2 r. 7–8). Snímky cez vlastný `ScreenCapture` namiesto Roborazzi (A2 r. 1).
- **Zmenené:** čísla riadkov všetkých funkcií (A2 r. 15–16, kap. B). Poradie MANAGE_MEDIA → heslo (A2 r. 43). Riadok stavu má dve
  vetvy (A2 r. 21). Karta „Na upratanie“ je v MainActivity (A2 r. 22). „Zastaviť“ je dnes len akcia notifikácie (A1). Počet
  Pohyblivých fotiek ide z prefs, nie zo `ScanCache` (A2 r. 19). Nástroje (Server pre PC, Fotoaparát pre PC, Prepojený telefón) nie sú
  na Domove, Sféra je v ⋮ (A2 r. 35). Hlavná obrazovka nemá vstup na Hľadanie osôb ani na Označiť tváre (A2 r. 34).
  `searchAllFilesByDefault` je predvolene `true` (A2 r. 29). SearchActivity nečíta extra režimu (A1 „Hľadanie“).
- **Zmenené rozhodnutím:** `show_all`, `start_tab = PHOTOS` a „Staršie fotky ›“ (OD-5, Z1). E6 sa ruší (D12). `CLEAR_TOP`
  v notifikáciách (Z3). Šípka pri SHOW_ALL a `switchToFolderView` → E1c (A2 r. 49). `PcServerControl` → E1b (A2 r. 25).
- **Bez vykonávateľa v 0.69.0:** šípka Hľadania, X Sféry, lišta Späť 8/10 s, `ActivityPatternTest` (A2 r. 8, 50, 52, 54).

---

## 5. Rozpory medzi časťami (rozhodnuté čítaním kódu)

| # | Téma | Jedna strana | Druhá strana | Kód | Čo platí |
|---|---|---|---|---|---|
| P1 | Čo robí ťuk na riadok stavu pri „chýba model“ | č3 A2 r. 21: „stiahnuť len model“ | č1 r. 33 (opravené), č3 A1: `TASK_CLIP` | `SS:186-196` volá `IndexingService.start(TASK_CLIP)`. Jedna úloha beží s `allowMetered = true` (`IS:200`). | Stiahne chýbajúci model **a** spracuje fotky CLIPom. Na mobilných dátach sa pýta len vtedy, keď model chýba (`SS:191-195`). č3 A2 r. 21 je nepresný. |
| P2 | Ticker stavu | č1 r. 33: „tik 2 s len na Domove pri živom behu“ | č2 r. 23, B10: tik na každej stránke, dopyt len na Domove | `MA:1276-1294`: `postDelayed` sa plánuje vždy, `refreshHomeStatus` len pri `PAGE_HOME` a neprázdnom `liveProgress` | Platí č2 |
| P3 | Riadok `configChanges` v manifeste | č3 A2 r. 32: `AndroidManifest.xml:85` | č2 B2: `:86` | `MAN:86` | `:86` |
| P4 | Rozsahy funkcií MainActivity | č3 A2 r. 16: `setupExplorePage` 549-574, `refreshExploreCounts` 579-667, `exploreCardSubtitle` 669-674, `setupHomePage` 676-724, `refreshHomeCleanup` 778-834, `refreshHomeMemories` 836-878, `refreshHomeStatus` 884-922, `refreshHomeFolders` 924-969, `invalidateRecent` 1138-1147 | č2 kap. 1: 549–575, 579–664, 669–673, 676–721, 778–831, 836–877, 884–921, 924–965, 1138–1146 | párovanie zátvoriek v `MA` (overené skriptom) | Platí č2. Rozsahy v č3 zahŕňajú okolité komentáre. |
| P5 | Rozsah `askConfirmDelete` v DirectoryAdapter | č3 A2 r. 46: `DA:651-692` | č1 r. 39, č4 r. 12: `DA:651-694` | párovanie zátvoriek | `DA:651-694` |
| P6 | „Zastaviť“ spracovanie | súhrn kontrolóra časti 3: „nemá API, E1a musí pridať verejné volanie“ | č3 A1 (opravené): `start(ctx, TASK_STOP)` stačí | `IS:1044` (`const val TASK_STOP`), `IS:1154-1165` (verejné `start`), vetva `IS:153-161`. Pred ňou `startForegroundCompat(buildInitial())` `IS:148`. | Platí č3 (súbor). Zmena `IndexingService` netreba. Pri nebežiacej službe vznikne krátka služba v popredí a hneď skončí. Čo sa pritom ukáže, je **neoverené** na zariadení. |
| P7 | „Viac appiek“ | č1 r. 19: „Viac → Aplikácia, len gplay“ | č3 A2 r. 27: v e1a-1 ani e1a-2 nemá cieľ | `menu_main.xml:86`, `MA:1441-1442`, `app/src/foss/res/values/bools.xml:4` | Obe sú pravdivé. Plán miesto má, zadania nie. Rieši sa zmenou e1a-2 (kap. 6). |
| P8 | „Dočasne zobraziť vylúčené“ a Fotky | oponentúra d7 a e1a-1 b. 4: mení obsah Fotiek | č1 r. 13, č2 B7 (opravené), č3 A1: nemení | `K/helpers/Visibility.kt:46, 48` (príznak `temporarilyShowExcluded` sa nečíta). Príznak číta len `K/helpers/MediaFetcher.kt:104` a `K/extensions/Context.kt:860` (priečinky, album). | Mení len Priečinky a album. Fotky a Spomienku mení len „Dočasne zobraziť skryté“. |
| P9 | Neoverené v č1: čo robí `TASK_ALL` s `allowMetered = false` na mobilných dátach | č1 „Neoverené“ | – | `IS:189-195` → `allTasks` `IS:236-250` | **Overené:** bez stiahnutého modelu sa CLIP na mobilných dátach nespustí a zapíše sa viditeľná chyba `a3_clip_metered_skipped`. Ostatné úlohy bežia. |
| P10 | Drobné čísla riadkov | č3 A2 r. 63: `autoScanIfStale` `MA:1258-1262`; č3 A2 r. 38: pripnutie `MA:347-355` | č1: `MA:1259-1262`; `MA:347-356` | `MA:1258` je komentár, volanie je na `MA:1260` v `try` `1259-1262` | Vecne bez rozporu. Cituj `MA:1260`. |

---

## 6. Navrhované zmeny zadaní

### 6.1 `zadania69/e0-1.md`, časť B

| # | Miesto v zadaní | Zmena | Dôvod (audit) |
|---|---|---|---|
| E0-1 | B1 | **Doplniť:** „Hodnoty sú overené: `PAGE_HOME = 0`, `PAGE_FOLDERS = 1`, `PAGE_RECENT = 2`, `PAGE_EXPLORE = 3` (`K/adapters/MainPagesAdapter.kt:22-25`). `start_page` je surová pref v `galeria_faces` (predvolene 1, `coerceIn(0, 3)`, `MA:488-491`), getter v `Config` nemá a v exporte nastavení nie je.“ | č1 kap. 0, č3 A2 r. 11, 33 |
| E0-2 | B2 „hľadanie (+režim, ak dnes existuje)“ | **Zmeniť na:** „hľadanie (bez režimu: SearchActivity dnes žiadne extra režimu nečíta)“ | č3 A1 „Hľadanie“ |
| E0-3 | B2 „podobné a duplikáty (+karta)“ | **Zmeniť na:** „podobné a duplikáty `similar(tab: String? = null)`: `null` = bez extra, ako z Preskúmať (`MA:566-568`, otvorí uloženú záložku, `K/activities/CompareListActivity.kt:91-95`); inak `CompareListActivity.intent(ctx, tab)`, ako z Domova (`MA:821`). Budúce `MainActivity.EXTRA_TAB` musí mať inú hodnotu než `CompareListActivity.EXTRA_TAB` = "compare_tab" (`CompareListActivity.kt:454`), ktorý používa aj `T/ui/LaunchTable.kt:53`.“ | č3 A2 r. 12, č1 r. 52 |
| E0-4 | B2 obľúbené, kôš | **Doplniť:** „Obľúbené sa z hlavnej obrazovky otvárajú cez `itemClicked(FAVORITES)` → `handleMediaIntent` so `startActivityForResult(PICK_MEDIA)` a `SKIP_AUTHENTICATION` (`MA:700-703, 2062-2088`). Toto volanie nenahrádzaj `Destinations`, lebo nesie kontrolu zámku a výsledok výberu. Kôš ostáva `openRecycleBin` (`K/extensions/Activity.kt:1028-1033`).“ | č1 r. 32, 37; č2 tab. 2 |
| E0-5 | B2 „server pre PC / fotoaparát pre PC, prepojený telefón … skontrolovať aktualizácie“ | **Doplniť:** „Tieto vstupy sú dnes len v SettingsActivity (`SA:1705-1764`, `SA:839-890`). Server pre PC (`HttpSyncService`) a aktualizácie (`AppUpdater`) nie sú aktivity, preto patria do FunctionMap. V Destinations sú len PcCamera a Pairing.“ | č1 S16–S20, S25; č3 A2 r. 35 |
| E0-6 | B2 „hľadanie osôb, označiť tváre“ | **Doplniť:** „Hlavná obrazovka ich dnes nevolá (grep `MA` = 0). V Destinations môžu byť, v NavigationMap hlavnej obrazovky nie.“ | č1 kap. 0, č3 A2 r. 34 |
| E0-7 | B3 FunctionMap „spustenie a zastavenie spracovania knižnice z hlavnej obrazovky“ | **Zmeniť na:** „Spustenie z hlavnej obrazovky má tri vstupy. Riadok stavu má dve vetvy: `TASK_ALL` s `allowMetered = false` (`MA:709-711`) a pri `homeClipModelMissing` `SearchScreen.downloadClip` → `TASK_CLIP` (`MA:705-708`). Ďalej „Na upratanie“ bez indexu → `TASK_PHASH` (`MA:824-826`, poslucháč až po výpočte `HomeStats`, `MA:818`) a Uvítanie (`MA:516-518`, len ostrá appka). Zastavenie na hlavnej obrazovke dnes nie je, je len akcia notifikácie (`IS:837, 850-855`). Riadok zastavenia daj do tabuľky so zdôvodnením a statickou kontrolou. Staticky stráž aj to, že `startAutoOnce` (`MA:374-378`) a `autoScanIfStale` (`MA:1260`) ostali v MainActivity.“ | č1 r. 25, 33, 54, 62; č3 A1 |
| E0-8 | B3 Nastavenia | **Doplniť:** „Riadky FunctionMap pre Nastavenia ber z `audit-1-mapa.md` tab. 3 (S1–S30). S1 má tri vetvy: `downloadClip`, otázka na mobilné dáta a `TASK_ALL` s `allowMetered = true` (`SA:1428-1451`). S25 je v skúšobnej kópii nekliknuteľný (`SA:840-846`). S17 je podržanie (`SA:1725-1728`).“ | č1 kap. 3 |
| E0-9 | B3 NavigationMap | **Doplniť:** „Riadky = `audit-1-mapa.md` tab. 1 r. 3–19 a 24–53 (vstupy so štartom aktivity) a X23 (`MedA:722-727`). Dlaždica Spomienky a karta Spomienka sú dva riadky, lebo karta sa ukáže len pri nájdenej spomienke (`MA:863-874`).“ | č1 |
| E0-10 | B4 | **Doplniť:** „`T/ui/MainScreenSmokeTest.kt` a `T/ui/ScreenshotsTest.kt` nemeň. Používajú `PAGE_FOLDERS` a `nav_*` (`:69`; `:74-77, 84`).“ | č3 C3 |

### 6.2 `zadania69/e1a-1.md`

| # | Miesto v zadaní | Zmena | Dôvod (audit) |
|---|---|---|---|
| E1-1 | Podklady „z auditu kap. 1–4 a 8“ | **Zmeniť na:** „z auditu `audit.md` kap. 2, 3 a 6, `audit-1-mapa.md`, `audit-2-presun.md` (kap. 1–4) a `audit-3-plan.md` (kap. B, C)“ | štruktúra auditu (kap. 1) |
| E1-2 | b. 3 „Vstupy, ktoré audit označil **CHÝBA**, majú miesto určené v dodatku na konci tohto zadania.“ | **Dodatok neexistuje.** Doplniť ho podľa `audit.md` kap. 3 (C1, C5–C7, C9–C10, C13–C29) po odpovediach na kap. 7. Rovnako treba opraviť vetu v časti Testy („alebo dôvod v dodatku“). | zadanie odkazuje na neexistujúci text |
| E1-3 | b. 1 | **Doplniť:** „`PAGE_*` je na 30 miestach v `MA` (`audit-3-plan.md` kap. B), v `T/ui/MainScreenSmokeTest.kt:69` a `nav_*` v `T/ui/ScreenshotsTest.kt:74-77, 84`. Kľúče `nav_home`, `nav_recent`, `nav_explore` číta SettingsActivity (`SA:1402-1405, 1420-1423`), nezmaž ich. `offscreenPageLimit = MainTab.entries.size - 1`: pohľady sú pevné deti `MyViewPager` (`app/src/main/res/layout/activity_main.xml:14-99`), `destroyItem` je prázdny (`MainPagesAdapter.kt:16-19`).“ | č2 B1, č3 C3 |
| E1-4 | b. 2 (držiak) | **Doplniť:** „Držiak nesie aj udalosti: `libraryChanged()` z `MA:2631`, `MA:1069-1074` a `MA:1385-1388` a `visibilityChanged()` len z prepínača skrytých (`MA:1707-1713`). Udalosť len označí cache. Výpočet beží v `onShown` s pôvodnou brzdou (dnes `onDeleted` počíta hneď, `MA:1073`). Počty karty Hľadať nepočítaj v `bind()` (dnes `MA:574`).“ | č2 kap. 3.2, B7, B9 |
| E1-5 | b. 2 | **Doplniť:** „Detekt baseline je viazaná na `MainActivity.kt` a nesmieš ju meniť. Presúvaný kód uprav: `catch (e: Throwable)` (`MA:759, 794, 895, 1047`) → `ignored` alebo užšia výnimka, riadok `MA:1062` zalom, `refreshExploreCounts` rozdeľ podľa kariet, brzdy nechaj ako `const` v `companion object` a predvolenú `3` z `MA:1087` pomenuj.“ | č2 B11 |
| E1-6 | b. 3 Fotky | **Doplniť:** „Prenes aj potiahnutie nadol (`MA:400`), stĺpce štipnutím `recent_columns` (`MA:1085-1094`), hlásenie zlyhania (`MA:1062`) a ťuk na aktívnu kartu = hore (`MA:433-440`). Odkaz „Všetky spomienky ›“ ukáž aj bez karty Spomienka. Dnes je vstup do MemoriesActivity vždy (`MA:694-696`), karta len pri nájdenej spomienke (`MA:863-874`).“ | C13, C14 |
| E1-7 | b. 3 Hľadať „(+ vstupy na hľadanie osôb a označovanie tvárí, ak dnes na hlavnej obrazovke sú)“ | **Vypustiť** (nie sú, grep `MA` = 0). **Doplniť:** „Počet osôb len cez `FaceVisibility`, inak bez čísla (dnes bez filtra, `MA:594-599`). Miesta bez počtu (plán R6, `MA:606-610`).“ | č3 A2 r. 34, C32 |
| E1-8 | b. 3 Viac „z Domova: stav spracovania knižnice, Podobné a duplikáty, nástroje (Sféra, Server pre PC, Fotoaparát pre PC, Prepojený telefón…)“ | **Zmeniť na:** „z Domova riadok stavu spracovania (celé `refreshHomeStatus` vrátane vetvy „chýba model“ → `SearchScreen.downloadClip` a textu o dennom limite, `MA:704-714, 884-921`) a karta „Na upratanie“ ako riadok „Podobné a duplikáty“ (počty `HomeStats`, ťuk s `preferredTab`, `MA:778-831`). Ten nahradí aj kartu Podobné z Preskúmať (`MA:566-568`, počty `MA:638-647`). Zo ⋮ Sféra (`MA:1492-1494`). Ďalej riadky Čo je nové, Nastavenia, O aplikácii. Server pre PC, Fotoaparát pre PC a Prepojený telefón dnes na Domove nie sú (len `SA:1705, 1731, 1763`), pribudnú ako odkazy v kroku 2.“ | č3 A2 r. 35, C1, C3, C6, C7 |
| E1-9 | b. 4 „„Dočasne zobraziť skryté/vylúčené“ ostáva dostupné tam, kde mení obsah (d7: Priečinky aj Fotky)“ | **Zmeniť na:** „„Dočasne zobraziť skryté“ na Priečinkoch aj Fotkách. Prepnutie zneplatní Fotky a Spomienku (dnes nie, `MA:1707-1713`). „Dočasne zobraziť vylúčené“ len na Priečinkoch, Fotky neovplyvní (`K/helpers/Visibility.kt:46`, `K/helpers/RecentPaths.kt:3-5`).“ | P8, C16, C17 |
| E1-10 | b. 4 ⋮ | **Doplniť:** „`show_all` do ⋮ Fotiek (plán 1.1), `showAllMedia()` bez zmeny (OD-5). `more_apps_from_us`: obsluhu (`MA:1505`) nechaj, miesto vo Viac je v kroku 2. Titulok `set_as_default_folder` prepni na existujúci `unset_as_default_folder` (`menu_main.xml:58`, ak vedúci súhlasí). ⋮ Kôš je dnes len pri `useRecycleBin && !showRecycleBinAtFolders` (`MA:1439-1440`).“ | C18–C20 |
| E1-11 | b. 5 Späť | **Doplniť poradie z kódu:** „otvorené hľadanie → podpriečinky → úvodná karta (mimo PICK a mimo otvoreného hľadania) → `appLockManager.lock()` a zavrieť (`MA:1339-1374`). Zatvorenie hľadania a podpriečinky platia aj v PICK.“ | č1 r. 23 |
| E1-12 | b. 6 | **Doplniť:** „Ukladaj aj „predvolený priečinok už bol otvorený“ (`mWasDefaultFolderChecked`, `MA:220, 1601-1604`), alebo otváraj predvolený priečinok len pri `savedInstanceState == null`. Ručné spustenie úvodnej stránky (`MA:488-503`) nahraď volaním `onShown(first = true)` pre kartu, ktorá je na obrazovke po obnove. Volaj ho aj pri studenom štarte, lebo karta na indexe 0 nedostane `onPageSelected`. Dymový test: `recreate()` s nastaveným `defaultFolder` nespustí MediaActivity.“ | č2 B2, B3, B8; C23 |
| E1-13 | b. 7 | **Doplniť:** „Výber ukonči aj pri výmene adaptéra Fotiek: `invalidateRecent` nasadí nový `PhotoPathsAdapter` (`MA:1064, 1138-1146`), spúšťa ho aj `checkLastMediaChanged` (`MA:2631`). Použi `updateItems` (`PPA:102-118`) alebo `finishActMode`. `FoldersTab.onHidden()` zavrie aj otvorené pole filtra.“ | č2 B4a, B5 |
| E1-14 | b. 8 | **Doplniť:** „`onSearchOpenListener` nesmie v PICK otvoriť SearchActivity (dnes `MA:1475` bez podmienky). Štartový blok, Čo je nové, upozornenie kópie, `DataSafetyUi.onResume` a `autoScanIfStale` bežia v PICK aj dnes (`MA:282-294, 341, 406, 1259-1270`), nechaj to tak. Podržanie v Priečinkoch pri GET_CONTENT `image/*`/`video/*` (`MA:2497` → `DA:162`) ostáva ako dnes, kým vedúci nerozhodne (Q1).“ | č2 B4c, B12; C27, C28 |
| E1-15 | b. 9 | **Doplniť zoznam, ktorý ostáva v MainActivity:** „`blockIfNewerData` `MA:278`, štartový blok `MA:282-294` (vrátane Koša po 30 dňoch `MA:288` a dočasného priečinka `MA:287`), Čo je nové `MA:341`, aktualizácie `MA:342-344`, `startAutoOnce`/OCR `MA:374-378`, hlásenie chyby `MA:381-393`, upozornenie a Uvítanie `MA:406`. V `onResume`: dialóg z PC `MA:1178`, `autoScanIfStale` `MA:1260`, rodina `MA:1265-1267`, `DataSafetyUi` `MA:1270`. V `onDestroy`: dočasný priečinok `MA:1329`. `bind()` kariet obaľ tým istým `try/catch` ako dnes stránky (`MA:313-325`).“ | č1 r. 62, č4 r. 29, 45; C11, C24–C26 |
| E1-16 | b. 10 „(ticker beží len pri resumed; presuň ho do MoreTab)“ | **Zmeniť na:** „Ticker ostáva v MainActivity alebo v držiaku a beží pri resumed na každej karte. Pri každom tiku nastaví bodku podľa `IndexingService.liveProgress`. `MoreTab.refreshStatus()` volá len pri aktívnej karte Viac (dnes `MA:1276-1294`).“ | č2 B10, P2 |
| E1-17 | b. 11 | **Doplniť:** „V skúšobnej kópii po čerstvej inštalácii sa pás neukáže. Dymový test rieš cez `Assume` podľa `TestCopy.isLive`.“ | č3 A1 „Skúšobná kópia“ |
| E1-18 | b. 12 | **Doplniť:** „Odsadenie sa dnes nastavuje na dvoch miestach: `setupEdgeToEdge(padBottomImeAndSystem = …)` (`MA:330-332`) a `applyBottomNavPadding` (`MA:1001-1029`). Oba zoznamy skladaj z `paddedScrollViews()`. Pre Fotky je to `recentGrid`, nie nový koreň so Spomienkou.“ | č2 B6 |
| E1-19 | nový bod | „Zmaž `refreshHomeFolders`, jeho volanie v `gotDirectories` (`MA:2408-2409`) a `HOME_FOLDERS_COUNT` (`MA:191`). `FolderSort.kt` nechaj.“ | C22 |
| E1-20 | Rozhodnutia, pole v lište | **Doplniť:** „`searchAllFilesByDefault` je predvolene `true` (`K/helpers/Config.kt:616-620`), takže lupa dnes na každej stránke otvorí Hľadanie (`MA:1467-1478`). Po E1a na Priečinkoch filtruje, daj to do zoznamu zmien. Nápovedu nastavuj v `onShown` karty, nie v `onResume` (`MA:1236-1240`).“ | top 9, č2 B4b |
| E1-21 | Testy | **Doplniť:** „Uprav `T/ui/MainScreenSmokeTest.kt:69` a `T/ui/ScreenshotsTest.kt:74-77, 84`. Pridaj dymové testy: otvorený filter na Priečinkoch sa po prepnutí karty zavrie; v PICK pole nespustí SearchActivity; `recreate()` nespustí predvolený priečinok.“ | č3 C3, č2 B4 |

### 6.3 `zadania69/e1a-2.md`

| # | Miesto v zadaní | Zmena | Dôvod (audit) |
|---|---|---|---|
| E2-1 | b. 1 D2 „(pozri, podľa čoho ich dnes mriežka ukazuje)“ | **Doplniť z kódu:** „Kôš je v mriežke pri `showRecycleBinAtFolders` (predvolene `true`, `K/helpers/Config.kt:502-503`) a počte > 0 (`MA:2135-2152`), aj pri vypnutom Koši. Obľúbené sú v mriežke pri počte > 0 (`MA:2154-2163`) a vypadnú pri skrytej miniatúre a `!shouldShowHidden` (`MA:2095-2103`). Čip Obľúbené otváraj cez `itemClicked(FAVORITES)` (`MA:2062-2088`).“ | č1 r. 32, 38; č4 r. 3 |
| E2-2 | b. 1 D3 | **Doplniť:** „`Pictures/Sfera` zapisuje `K/sphere/SphereStitchService.kt:255, 267`. `itemClicked` rieši len zámok (`MA:2062-2072`), preto viditeľnosť a vylúčenie over pred ukázaním čipu.“ | č3 A2 r. 39 |
| E2-3 | b. 1 počty | **Doplniť:** „Dokumenty: `countWithText` ide bez Visibility (`MA:601-605`), preto čip ostane bez čísla. Pohyblivé: hodnota `special_count` z prefs (`MA:612-617`, zapisuje `K/activities/SpecialActivity.kt:149-153`), nie `SpecialPhoto.ScanCache`.“ | č3 A2 r. 19, 20; C31 |
| E2-4 | b. 1 | **Doplniť:** „Text čipu (OD-13) a nadpis SpecialActivity (`special_title` „Špeciálne fotky“, `values/strings.xml:211`) podľa odpovede na Q3. Vodorovný riadok čipov vs. potiahnutie pagera podľa Q2 (dymový test potiahnutia na riadku).“ | C21, C30 |
| E2-5 | b. 2 Spracovanie „Zastaviť s potvrdením“ | **Doplniť:** „cez `IndexingService.start(ctx, IndexingService.TASK_STOP)` (`IS:1044, 1154-1165`, vetva `IS:153-161`), bez zmeny `IndexingService`. Tlačidlo ukáž len počas behu (`IS:148, 160`). Text riadku bez vety „Podržaním zobrazíš rozpis“ (`index_overview_done`, `values/strings.xml:102`), riadky úloh rozpis nahrádzajú.“ | P6, C8, C9 |
| E2-6 | b. 2 Prepojenia „Pomoc s batériou, ak dnes existuje“ | **Zmeniť na:** „Pomoc s batériou (existuje: `SA:1737-1758`, riadok len pri obmedzení)“ | č1 S19 |
| E2-7 | b. 2 Aplikácia | **Doplniť:** „„Ďalšie aplikácie Fossify“ (`more_apps_from_us`, `MA:1505`) len pri `!hide_google_relations` (plán 1.4 r. 11; vo foss sa neukáže). Ak ho odstrániš z `menu_main.xml`, prejdú `MenuHandlersTest` aj `MainMenuSmokeTest`. „Skontrolovať aktualizácie“ v skúšobnej kópii nekliknuteľné ako `SA:840-846, 896`, dvojica testov s `Assume` podľa `T/ui/ModeSmokeTest.kt`. Prepojený telefón v kópii ukáže len vysvetlenie.“ | P7, č3 A1 |
| E2-8 | b. 2 Zálohy | **Doplniť id riadkov pre `EXTRA_FOCUS_ROW`:** `settings_people_backup_holder`, `settings_people_restore_holder`, `settings_auto_backup_holder`, `settings_auto_restore_holder`, `settings_picasa_import_holder`, `settings_check_updates_holder` (`audit-1-mapa.md` tab. 3: S6, S21–S25). | č1 kap. 3 |
| E2-9 | b. 3 | **Doplniť:** „`IndexStartFlow` zapoj aj na riadok Podobné a duplikáty bez pHash indexu (dnes `TASK_PHASH` bez potvrdenia, `MA:824-826`). E2a to nemohla urobiť. Vetvu „chýba len model“ (`MA:705-708`) zapoj podľa podpisu `IndexStartFlow` z E2a. Dymový test pokryje aj túto vetvu.“ | C1, C5 |
| E2-10 | b. 5 Texty | **Doplniť:** „„Na upratanie“ (`home_cleanup_title`) vo Viac nahraď existujúcim „Podobné a duplikáty“ (`compare_title`, `values/strings.xml:247`).“ | č5 r. 16 |
| E2-11 | Výsledok, changelog | **Doplniť:** „Pole hore na Priečinkoch po novom filtruje priečinky. Hľadanie v celej knižnici je pod ním a na ostatných kartách.“ | top 9 |

### 6.4 `zadania69/e2a-1.md`

| # | Miesto v zadaní | Zmena | Dôvod (audit) |
|---|---|---|---|
| E3-1 | Podklady „z auditu kapitoly 4–7“ | **Zmeniť na:** „`audit.md` kap. 2, 3.4, 3.5 a 6, `audit-3-plan.md` (kap. B, C), `audit-4-mazanie-dialogy.md`, `audit-5-texty.md`“ | kap. 1 |
| E3-2 | b. 1 DeletePolicy | **Doplniť:** „Okrem TO_BIN a PERMANENT pokry: „Zmazať“ na virtuálnom priečinku Obľúbené = zrušenie všetkých označení, súbory sa nemažú (`DA:715-722`); zmiešaný výber s Košom vysype Kôš (`DA:716-717`); Obľúbené v albume = bežné súbory do Koša (`MAd:549-635`, `MedA:1155-1172`). Text pre každý prípad podľa skutočnosti, podľa odpovede na Q6.“ | top 4, C33, C34 |
| E3-3 | b. 2 „Poradie krokov ostáva: heslo na mazanie (ak je zapnuté) → výzva MANAGE_MEDIA (`handleMediaManagementPrompt`) → potvrdenie → akcia.“ | **Zmeniť na:** „Poradie krokov ostáva: výzva MANAGE_MEDIA → heslo na mazanie (ak je zapnuté) → potvrdenie → akcia (dnes `MAd:549-552`, `VPA:1298-1300`). Po hesle sa dnes potvrdenie vynechá (`MAd:551-553`, `VPA:1299-1302`), po E2a musí prísť (OD-12, D4). `PhotoPathsAdapter` (heslo → potvrdenie, `PPA:347-355`) výzvu MANAGE_MEDIA pri mazaní nemá, nepridávaj ju.“ | top 3, č3 A2 r. 43, 45 |
| E3-4 | b. 2 „(počet a veľkosť ostávajú)“ | **Zmeniť na:** „(počet a veľkosť ostávajú tam, kde dnes sú: `MAd:568-597`, `VPA:1313-1327`; `PPA` veľkosť neukazuje, `PPA:359-373`)“ | č4 r. 18 |
| E3-5 | b. 2 „`tempSkipDeleteConfirmation` a `tempSkipRecycleBin` sa už nenastavujú ani nečítajú“ | **Zmeniť na:** „…sa už nenastavujú (`MAd:589, 592`, `VPA:1328, 1331`) a nečítajú v adaptéroch a prehliadači (`MAd:552-555, 584`, `VPA:1301-1304, 1318`, `DA:681`). Resety a čítania v MainActivity (`MA:285-286, 1309-1327, 1756, 1786`) nechaj, MainActivity nesmieš meniť. Po E2a sú vždy `false`. Rozhodnutie Kôš/natrvalo pri priečinkoch je `MA:1786`, text z DeletePolicy s ním musí sedieť.“ | č4 F2, kap. A2 |
| E3-6 | b. 3 | **Doplniť:** „Potvrdenie musí prísť aj pri „Zmazať“ na virtuálnom Koši (vysypanie) po hesle a pri `skipDeleteConfirmation` (dnes bez potvrdenia, `DA:653-657, 660-670`).“ **Zmeniť** „(Vyprázdniť)“ na „(Vysypať)“, lebo appka má jednotne „Vysypať Kôš“ (`app/src/main/res/values-sk/strings_commons_sk.xml:26-27`). **Návrh:** v nových textoch „vymaže/vymažú“ namiesto „zmaže/zmažú“ (č5 r. 30). | č4 r. 13, č5 r. 30–31 |
| E3-7 | b. 4 | **Zmeniť na:** „Dialóg pre Hľadanie aj hľadanie v priečinku je z MediaAdapter (`K/activities/SearchActivity.kt:237` → `MAd:548-635`). V `SearchActivity.kt:375-397` sa mení len parameter `skipRecycleBin` podľa DeletePolicy.“ | č3 A2 r. 47, č4 r. 8 |
| E3-8 | b. 5 | **Zmeniť mená na skutočné:** „„Stále preskočiť potvrdenie vymazania súborov“ (`skip_delete_confirmation`, `SA:716-722`)“, „„Vymazať cache“ (`SA:1969-1985`, nadpis potvrdenia s ním zjednotiť)“. **Doplniť:** „Appka hovorí „adresa“ (`pc_server_link_copied`, `values/strings.xml:173`), zadanie „odkaz“. Zvoľ jedno slovo a uprav aj `pc_server_running_at` (`:172`), ktorý sľubuje podržanie.“ | č5 r. 3, 5, 6 |
| E3-9 | b. 6 „Zapoj v SettingsActivity (všetky riadky…) a v Podobných a duplikátoch (karta bez indexu).“ | **Zmeniť na:** „Zapoj v SettingsActivity: riadok Spracovanie knižnice (`SA:1428-1451`) so zachovanou vetvou „chýba len model“ → `SearchScreen.downloadClip` (`SA:1431-1436`) a spúšťače bez potvrdenia `SA:1017, 1273, 1329, 1359, 1622, 1672`. `SA:1180` a `SA:1216` potvrdenie už majú. Prepínače `auto_ocr` (`SA:1312`) a `auto_index` (`SA:1916`) a ponuky v hľadaní (`SS:139-155`) podľa odpovede na Q5. Karta bez indexu je v MainActivity (`MA:818-828`), zapojí ju E1a. Podpis musí vedieť `TASK_ALL`, jednu úlohu (napr. `TASK_PHASH`) a vetvu „chýba len model“ (`TASK_CLIP`). Po potvrdení na mobilných dátach `allowMetered = true` (ako `SA:1438-1440`). Zlúč `confirmClipDownloadOnMetered` (`SA:1537-1554`) a `SearchScreen.confirmOnMetered` (`SS:209`). Ručný beh je MANUAL a batéria ho nezastaví (`IS:193`), text to nesmie sľubovať.“ | top 1, 2; č3 A1 `ProcessingPolicy`, A2 r. 22–24 |
| E3-10 | b. 7 | **Zmeniť na:** „Pairing, DataSafetyUi, ručná adresa len v DEBUG a dialógy Sféry sú hotové v 0.68 (`K/family/PairingUi.kt:86-125`, `K/safety/DataSafetyUi.kt:204-206`, `K/family/PairingSections.kt:260`, `K/sphere/SphereCaptureActivity.kt:331-350`), neprerábaj ich. V `DialogPatternTest.DEBT` vymaž riadok Sféry (`T/conventions/DialogPatternTest.kt:38`, skutočne 0 výskytov). `DatePickerDialog` v `K/activities/PeopleSearchActivity.kt:154` ostáva (E4).“ | č3 A1, č4 B2–B3 |
| E3-11 | b. 8 „Nové testy `StringsSlovakTest`“ | **Zmeniť na:** „Rozšír existujúci `T/texty/SlovakTextsTest.kt`: nech číta aj `values/strings.xml` (dnes nie, `:16-19`) a hľadá „Fossify“. `NAMED` (`:105-119`) uprav pri zmene textov mazania.“ **Doplniť:** „Vykanie je už 0 (č5 kap. A). Prepisy textov commons daj do `values-sk/`, `values/` nad knižnicou nevyhrá (`select_all`, `loading`). `proceed_with_deletion` je predvolený text `ConfirmationDialog` a je v `NAMED` (`:110`), nový dialóg mazania dostane vlastný text so slovom „natrvalo“. Texty z `audit-5-texty.md` r. 7–13, 23, 25–27, 30–32 (Filter médií, Mapa (výber), Prepojiť telefón, Rodinné prepojenie, Vyhľadať priečinky, Hľadať v celej knižnici, Galéria → Galéria+) patria tejto línii.“ | č5, C42–C47 |
| E3-12 | b. 9 | **Doplniť:** „Audit potvrdzuje, že položka chýba (`res/menu/menu_media.xml:32, 37`, v `MedA` grep `temporarilyShowExcluded` = 0). Prepínač už číta `K/helpers/MediaFetcher.kt:104` a `K/extensions/Context.kt:860`, dá sa teda spraviť existujúcim prepínačom.“ | č3 A2 r. 55, P8 |
| E3-13 | Testy | **Doplniť:** „`T/ui/ScreenshotsTest.kt:23, 154` vytvára `DeleteWithRememberDialog`, preto uprav aj tento test. `DeletePatternTest` nech stráži `DeleteWithRememberDialog(` a zápis `tempSkip… = true`, nie resety v MainActivity.“ | č3 C1, C3 |
| E3-14 | Overenie, changelog | **Zmeniť** „„Preskočiť potvrdenie mazania“ a „Preskočiť Kôš“ zanikli“ **na skutočné mená:** „Stále preskočiť potvrdenie vymazania súborov“, „Vynechať Kôš a vymazať natrvalo“, „Nepýtať sa už v tomto spustení“. | č5 r. 2–3, zistenie 4 |
| E3-15 | „Nerob“ | **Doplniť podľa Q8:** šípka Hľadania na dvakrát (`K/activities/SearchActivity.kt:113-119`), X Sféry (`activity_sphere_capture.xml:51-57`), lišta Späť 8/10 s (`ComparatorActivity.kt:611`, `CompareListActivity.kt:480`) buď do b. 7, alebo výslovne do „Nerob“. | C41 |

---

## 7. Otázky na vedúceho

Len to, čo sa nedá rozhodnúť z `rozhodnutia-ui.md` ani z plánu.

| # | Otázka | Prečo sa to nedá rozhodnúť z podkladov | Návrh |
|---|---|---|---|
| Q1 | Pri výbere pre inú appku cez GET_CONTENT `image/*`/`video/*` je v Priečinkoch dnes zapnuté podržanie s celým menu, aj so Zmazať, Skryť a Vylúčiť (`MA:2497` → `DA:117, 162`). Pri PICK nie je. Zachovať, alebo zjednotiť s PICK? | R7 a OD rieši len lištu a Zbierky | Zachovať v E1a (čistý presun), zjednotiť samostatne |
| Q2 | Ostáva potiahnutie prstom medzi štyrmi kartami? Koliduje s vodorovným riadkom Zbierok, s vodorovným posúvaním mriežky priečinkov (`MA:2542-2546`) a so štipnutím na Fotkách (`MA:1092`). `MyViewPager` vypínač nemá (č2 B16). | Plán ani zadania potiahnutie nespomínajú | – |
| Q3 | Zbierka „Pohyblivé fotky a panorámy“ (OD-13) otvára SpecialActivity, ktorá ukazuje aj HDR a RAW (`values/strings.xml:212`). Platí názov aj tak? Kto v 0.69.0 premenuje nadpis „Špeciálne fotky“ (`values/strings.xml:211`, `SpecialActivity.kt:54, 130, 137`): E2a (texty), alebo až E3? | OD-13 určuje názov, nie obsah ani etapu | – |
| Q4 | Kam patrí ikona `show_all` v E1a? Plán 1.1 hovorí ⋮ Fotky, OD-5 a D11 hovoria „správanie bez zmeny, čistý presun“. Dnes je ikona v lište na všetkých stránkach (`menu_main.xml:16`). | OD-5 rieši správanie, nie miesto | ⋮ Fotky podľa plánu |
| Q5 | Potrebuje potvrdenie cez `IndexStartFlow` aj (a) zapnutie prepínača „Automatické spracovanie“ (`SA:1906-1921` → `startAutoNow`) a „Rozpoznávanie textu automaticky“ (`SA:1304-1315` → `TASK_OCR`), (b) ponuky v riadku stavu hľadania (`SS:139-155`: stiahnuť model, spracovať zvyšok, viacjazyčný model)? | „Spustenie spracovania s potvrdením“ neurčuje rozsah. Podľa D9 je `auto_ocr` voľba. | (a) nie, voľba nie je spúšťač; (b) nie, ponuka je výslovná voľba |
| Q6 | „Zmazať“ na virtuálnom priečinku Obľúbené zruší všetky označenia, súbory nemaže (`DA:715-722`). Zmiešaný výber s Košom Kôš vysype (`DA:716-717`). Ponechať obe funkcie s pravdivým textom, alebo ich z „Zmazať“ vyňať? | OD-12 hovorí len o súboroch (Kôš / natrvalo) | Ponechať s pravdivým textom (nič sa nestratí) |
| Q7 | Má E2a zjednotiť aj mazanie mimo hlavných ciest? Dialóg z PC má dve potvrdenia (`K/sync/PcMarkedPrompt.kt:79-148`). Heslo na mazanie nechráni vysypanie Koša, porovnávač, „Ponechať najlepšiu“, dialóg z PC ani web servera (č4 F4, r. 23). | OD-12 a D4 hovoria o potvrdení, nie o rozsahu hesla | Mimo 0.69.0, samostatná úloha |
| Q8 | Plán E2 má šípku Hľadania (zatvára na dvakrát), šípku namiesto X v Sfére a lištu „Späť“ 10 s v porovnávači. Žiadne zadanie 0.69.0 ich nemá a OD-5 presúva do E1c len SHOW_ALL. Pridať ich do e2a-1, alebo odložiť? | Rozhodnutia ich nespomínajú | – |
| Q9 | O aplikácii posiela pozvánku „Ahoj, skús Fossify Gallery na https://github.com/FossifyOrg/Gallery“ (`values/donottranslate.xml:3` → `K/extensions/Activity.kt:187`). Ukazuje aj „Prispieť projektu Fossify“ (č5 r. 27–28). Premenovať na Galériu+, aj keď odkaz povedie na upstream, alebo ponechať ako pravdivý údaj o pôvode? | Slovník rieši „Galéria+ namiesto Fossify Galéria“ v textoch appky, nie obrazovku commons | – |
| Q10 | Po zabití procesu môžu ostať zapnuté „Dočasne zobraziť skryté/vylúčené“, lebo sa nulujú len pri `savedInstanceState == null` (`MA:282-286`), v `onDestroy` a oneskorene v `onStop` (`MA:1306-1328`). Na telefóne je to neoverené. Riešiť v 0.69.0, alebo samostatne? Týka sa pravidla 2. | Mimo plánu | Samostatne, E1a blok nesmie presunúť |

---

## Neoverené (súhrn z častí, nové v tomto súbore nič nepribudlo)

Na zariadení nebolo overené nič. Nespustené ostalo:
- vedľajší účinok `start(ctx, TASK_STOP)` pri nebežiacej službe,
- opätovné otvorenie predvoleného priečinka po otočení,
- `refreshHome(force)` po otočení,
- `offscreenPageLimit` nižší ako počet kariet − 1,
- skrývanie hornej lišty po prepnutí karty,
- dráha fast-scrollera pod lištou,
- zámok potiahnutia v PICK,
- obsah dialógu „Čo je nové“ z commons,
- doručenie GET_CONTENT `*/*`,
- PIN pri widgete,
- či `special_count` prešiel filtrom Visibility,
- `performIdentifierAction` na skrytej položke ⋮,
- že zmazanie `DeleteWithRememberDialog` alebo `nav_*` zhodí kompiláciu testov (odvodené z `app/build.gradle.kts:143-153`).
Zoznamy sú v oddieloch „Neoverené“ jednotlivých častí.
