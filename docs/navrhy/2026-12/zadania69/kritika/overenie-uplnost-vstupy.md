# overenie-uplnost-vstupy
SÚHRN: Overil som všetkých 12 nálezov prvého oponenta proti zadaniam, rozhodnutiam, auditu, kódu 796bd5fdc a obsahu FunctionMap a MainTab zlúčených do origin/rel-0.69 (E0′). Všetky
v jadre platia, pri troch som opravil tvrdenie alebo návrh.

Ako P2 potvrdzujem nálezy 1, 2, 3, 5 a 6:
- **1:** „PRÁVE JEDNO miesto“ v e1a-3 odporuje dodatku e1a-1 a rozhodnutiam
A4, A13 a A14.
- **2:** Čip Sféry sa nedá zladiť so sľubom „nikdy oboje“. Počas dočasne zobrazených vylúčených priečinkov by sa čip ukázal, čo odporuje D3.
- **3:** Vstup do
podpriečinka a návrat z neho idú len cez `setupAdapter`, nie cez `gotDirectories`.
- **5:** `tryLoadGallery` chýba v zozname vecí, ktoré ostávajú v MainActivity. Hrozí, že sa
presunie do `FoldersTab.onShown`.
- **6:** Plán (r. 86, E1 test) žiada test štartových dialógov, ale nemá vykonávateľa. FunctionMap z E0′ stráži len `startAutoOnce` a
`autoScanIfStale`.

Ako P3 potvrdzujem nálezy 4 (znížil som z P2), 7, 8, 9, 10, 11 a 12.

Opravy oproti oponentovi:
- **Nález 3:** `mIsGettingDirs` je false hneď od začiatku
`gotDirectories` (MA:2091), takže nevyznačuje koniec načítania. Ten vyznačuje až MA:2406.
- **Nález 2:** Rozhodovať podľa `Visibility` nestačí. Skryté priečinky pri dočasnom
zobrazení pustí a siaha na disk. Navrhujem čip počas dočasného zobrazenia neukazovať a vylúčenie overiť cez `config.excludedFolders`.
- **Nález 11a:** Statická kontrola riadku
„Zastaviť“ nezlyhá, lebo kontroluje IndexingService a ten sa nemení. Riadok len zastará.

Nový nález (P1): e1a-2 určuje vnorenie v podpriečinkoch podmienkou „neprázdne
`mOpenedSubfolders`“. Toto pole je však od začiatku `arrayListOf("")` (MA:229) a nikdy nie je prázdne. Doslovná podmienka by pri zapnutom zoskupovaní podpriečinkov skryla celý
riadok Zbierky natrvalo. Používateľ by stratil Dokumenty a Špeciálne fotky a ďalšie čipy, a žiadny test to nezachytí.

Neoveroval som:
- či `directoryDB` vždy uchováva virtuálny
Kôš a Obľúbené, a teda ako často čip Kôš naozaj blikne;
- či Robolectric zvládne navrhnuté dymové testy na predvolený priečinok a `showAll` pri studenom štarte.

## uplnost-vstupy-1 platí=True P2
PREČO: Nález platí. Bod 4 v e1a-3 žiada „PRÁVE JEDNO miesto“, no dodatok v e1a-1 dáva niektorým vstupom zámerne dve miesta: r. 1 (OD-3), r. 3 a 4 (A4), r. 11–12 (A14). Na Fotkách
navyše vedú do MemoriesActivity dva vstupy, karta Spomienka (r. 26) a odkaz (r. 30/47, A13). Zadania si teda odporujú. Ak by programátor slovo „PRÁVE“ dodržal, odstránil by vstup,
ktorý chcú A4 a A14.
DÔKAZ: e1a-3.md b. 4: „každý z 62 vstupov audit-1-mapa.md tab. 1 má PRÁVE JEDNO miesto podľa dodatku v e1a-1.md“. Dodatok e1a-1: r. 3 a r. 4 „Fotky, Priečinky“, r. 11–12 „⋮ Fotky a
Priečinky“, r. 1 „Priečinky: filter; Fotky, Hľadať, Viac: otvorí Hľadanie“. rozhodnutia-ui.md A4, A13, A14.
ÚPRAVA: e1a-3.md, b. 4, prvá odrážka. Vetu „každý z 62 vstupov … má PRÁVE JEDNO miesto podľa dodatku v e1a-1.md“ nahraď takto: „každý z 62 vstupov audit-1-mapa.md tab. 1 má miesta
PRESNE podľa stĺpca ‚Po kroku 2 / 3‘ dodatku v e1a-1.md, nie viac a nie menej. Vstupy r. 1, 3, 4 a 11–12 sú zámerne na dvoch kartách (OD-3, A4, A14) a každé miesto má v
NavigationMap/FunctionMap vlastný riadok. Na Fotkách vedú do Spomienok dva vstupy, karta Spomienka (r. 26) a odkaz ‚Všetky spomienky ›‘ (r. 30/47, A13). Žiadny z nich neodstraňuj.
Vstup, ktorý zanikol, má v tabuľke riadok s dôvodom.“

## uplnost-vstupy-2 platí=True P2
PREČO: Nález platí. Sľub „nikdy oboje“ v e1a-2 sa pri Sférach nedá splniť bez zmeny mriežky. Čip sa ukáže práve vtedy, keď je priečinok Sfera v zozname viditeľných priečinkov, a
ten istý zoznam ukazuje mriežka. A25 hovorí o jednom mieste len pre Obľúbené a Kôš. Platí aj druhá časť nálezu. Počas „Dočasne zobraziť vylúčené“ `getCachedDirectories` vylúčené
priečinky nefiltruje, takže doslovné pravidlo by čip vylúčenej Sféry ukázalo, čo odporuje D3. Únik to nie je, lebo mriežka vtedy ten priečinok ukazuje tiež. Návrh oponenta
„rozhoduj podľa Visibility“ je však nepresný: Visibility vylúčené filtruje vždy, ale skryté pri `temporarilyShowHidden` pustí (Visibility.kt:48). Navyše siaha na disk kvôli
.nomedia, a to zadanie pri čipoch zakazuje. Jednoduchšie a bezpečnejšie je čip počas dočasného zobrazenia neukazovať a vylúčenie overiť cez `config.excludedFolders`.
DÔKAZ: e1a-2.md „Čo uvidí používateľ“: „Každá zbierka má jedno miesto … nikdy oboje.“ Tabuľka, riadok Sféry: „v zozname VIDITEĽNÝCH priečinkov, ktorý MainActivity už má … a nie je
zamknutý (D3)“. K/extensions/Context.kt:859-863: `excludedPaths = if (config.temporarilyShowExcluded || forceShowExcluded) HashSet() else config.excludedFolders`.
K/helpers/Visibility.kt:46-48. rozhodnutia-ui.md D3: „nie zamknutý, vylúčený ani skrytý“. A25 hovorí len o Obľúbených a Koši.
ÚPRAVA: e1a-2.md, „Čo uvidí používateľ“: druhú vetu nahraď takto: „Obľúbené a Kôš majú vždy práve jedno miesto: buď sú priečinkom v mriežke, alebo čipom v riadku, nikdy oboje
(A25). Priečinok Sféry ostáva v mriežke ako dnes (OD-1) a čip Sféry je k nemu skratka. Priečinok z mriežky neskrývaj.“ Tabuľka, riadok Sféry, stĺpec „Ukáže sa“: doplň „Čip sa
NEUKÁŽE, kým je zapnuté ‚Dočasne zobraziť vylúčené‘ alebo ‚Dočasne zobraziť skryté‘ (`config.temporarilyShowExcluded`, `config.temporarilyShowHidden`). Neukáže sa ani vtedy, keď je
cesta Sfera alebo jej nadradený priečinok v `config.excludedFolders` (D3). Nič na disku kvôli tomu nezisťuj.“ Do unit testu čipov pridaj prípady „dočasne zobrazené vylúčené alebo
skryté“ a „Sfera vo `config.excludedFolders`“.

## uplnost-vstupy-3 platí=True P2
PREČO: Jadro nálezu platí. Vstup do podpriečinka aj návrat z neho volajú len `setupAdapter(mDirs…)`, nie `gotDirectories`. Ak programátor prepočet zavesí len na nový zoznam a
`onShown`, riadok sa pri vstupe do podpriečinka neskryje, alebo sa po Späť nevráti. Zbierky by tak zmizli až do ďalšieho načítania. Návrh oponenta má však chybu. `mIsGettingDirs`
sa nastaví na false hneď na prvom riadku `gotDirectories` (MA:2091), takže nevyznačuje posledné `setupAdapter`. Koniec načítania vyznačuje až priradenie `mDirs = dirs.clone()` na
MA:2406, kde dnes beží `refreshHomeFolders`. Blikanie hrozí hlavne pri Koši: prvé `setupAdapter` (MA:2114) beží s uloženými priečinkami a Kôš sa pridá až na MA:2135-2152. Obľúbené
už v uloženom zozname bývajú (MA:2154). Treba aj upozorniť, že `setupAdapter` sa volá aj z vlákna na pozadí (MA:2241, 2279, 2357).
DÔKAZ: MA:2506-2509 (vstup: `mCurrentPathPrefix = path; mOpenedSubfolders.add(path); setupAdapter(mDirs, "")`). MA:1364-1368 (Späť: `removeAt`, `setupAdapter(mDirs)`). MA:2481-2486
(`getDirsToShow(..., currentPathPrefix = mCurrentPathPrefix)`). MA:2091 `mIsGettingDirs = false` na začiatku `gotDirectories`. MA:2114 prvé `setupAdapter`, Kôš sa pridáva na
MA:2135-2152. MA:2406-2409 koniec načítania.
ÚPRAVA: e1a-2.md, b. 1, odrážka „Rozhoduj zo SKUTOČNÉHO zoznamu …“: doplň „Viditeľnosť riadku aj výber čipov počítaj v `setupAdapter` hneď po výpočte `dirsToShow` (MA:2481-2486).
Výsledok premietni cez `runOnUiThread`, lebo `setupAdapter` sa volá aj z vlákna na pozadí (MA:2241, 2279, 2357). Tak sa prejaví každá zmena: nový zoznam, vstup do podpriečinka
(MA:2506-2509), Späť z podpriečinka (MA:1364-1368) aj zmena zobrazenia. Čipy Obľúbené a Kôš ukáž až vtedy, keď jeden beh `gotDirectories` dobehne, teda po `mDirs = dirs.clone()`
(MA:2406, miesto dnešného `refreshHomeFolders`). Dovtedy ostávajú v stave pred načítaním. `mIsGettingDirs` na to nepoužívaj, je false už od začiatku `gotDirectories`.“ Do dymových
testov b. 4 doplň: „pri `groupDirectSubfolders = true` vstup do podpriečinka riadok skryje a Späť ho vráti so všetkými čipmi“.

## uplnost-vstupy-4 platí=True P3
PREČO: Nález platí. E0′ dala do NavigationMap len riadky r. 3–19 a 24–53, takže odkaz pod filtrom (r. 2) nemá riadok v NavigationMap ani dymový test. E1a mení jeho viditeľnosť: má
byť vidno už pri prázdnom texte (A21) a v PICK nie. Testy v e1a-1 stráže pole (r. 1) a skrytie poľa v PICK, odkaz však nie. Závažnosť znižujem na P3. Zadanie novú viditeľnosť
výslovne prikazuje (b. 5, b. 10), chýba len stráž testom, takže zo zadania strata nevznikne.
DÔKAZ: e0-1.md B3: „Riadky = audit-1-mapa.md tab. 1 r. 3–19 a 24–53“. audit-1-mapa r. 2: MA:395-397 → `launchSearchActivity`, viditeľnosť MA:1484 `beVisibleIf(text.isNotEmpty())`.
e1a-1 b. 5 a b. 10. e1a-1 Testy spomínajú len pole, nie odkaz.
ÚPRAVA: e1a-1.md, Testy, zoznam dymových testov: doplň „Odkaz pod filtrom (r. 2): na Priečinkoch otvor pole bez textu. Odkaz `directories_switch_searching` je viditeľný a ťuk naň
spustí SearchActivity. Po zatvorení poľa odkaz zmizne a pri výbere pre inú appku ho nie je vidno nikdy. Riadok r. 2 pridaj aj do NavigationMap.“

## uplnost-vstupy-5 platí=True P2
PREČO: Nález platí. `tryLoadGallery` z `onResume` dnes beží na každej stránke. Otvára predvolený priečinok, presmeruje pri `config.showAll` a načíta priečinky. Bod 11 v e1a-1 ho
medzi vecami, ktoré ostávajú v MainActivity, neuvádza. Bod 1 zároveň žiada viazať lenivé načítanie na `onShown` a audit-1 kap. 0 označuje práve `tryLoadGallery` za lenivé načítanie
Priečinkov. Ak programátor načítanie presunie do `FoldersTab.onShown`, pri úvodnej karte Fotky, Hľadať alebo Viac sa neotvorí predvolený priečinok a nezačne trvalý režim OD-5.
Audit-2 kap. 2 síce píše, že `tryLoadGallery` ostáva, ale e1a-1 b. 11 tvrdí, že vymenúva, čo ostáva, a tento bod v ňom chýba. Dymový test stráži len negatívny prípad po otočení.
DÔKAZ: MA:1231-1234 (`if (!binding.mainMenu.isSearchOpen) { refreshMenuItems(); tryLoadGallery() }` bez ohľadu na stránku). MA:1592-1617 (`openDefaultFolder`, `checkOTGPath`,
`checkDefaultSpamFolders`, `if (config.showAll) showAllMedia() else getDirectories()`). audit-1-mapa.md:24 (Priečinky – „tryLoadGallery v onResume (MA:1231-1234)“ v stĺpci lenivého
načítania). audit-2-presun kap. 2 (`tryLoadGallery` ostáva v MA).
ÚPRAVA: e1a-1.md, b. 11, za zoznam vecí v `onResume`: doplň „…a `tryLoadGallery` (MA:1231-1234, 1592-1617). Beží v `MainActivity.onResume` na KAŽDEJ karte ako dnes: otvorí
predvolený priečinok, pri `config.showAll` presmeruje (OD-5), zavolá `checkOTGPath` a `checkDefaultSpamFolders` a načíta priečinky. Do `FoldersTab.onShown` ho nepresúvaj.“ Do
Testov, zoznam dymových testov: doplň „studený štart so `start_tab = PHOTOS` a nastaveným `defaultFolder` spustí MediaActivity s tým priečinkom. Studený štart so `start_tab =
PHOTOS` a `config.showAll = true` spustí MediaActivity s `DIRECTORY = ""`.“

## uplnost-vstupy-6 platí=True P2
PREČO: Nález platí. Plán (1.4 r. 86) žiada od E1 test, že dialóg z PC, DataSafetyUi a NewerData fungujú na každej karte. FunctionMap zlúčená z E0′ (origin/rel-0.69) má statické
riadky len pre `startAutoOnce` (onCreate) a `autoScanIfStale` (onResume). Pre r. 55–61 v nej riadky nie sú. Zadanie e1a-1 to len slovne prikazuje a testom nestráži. Bod plánu teda
nemá vykonávateľa. Rámec na takúto stráž už existuje: `Trigger.Static` s `inFunction` vo FunctionMap.
DÔKAZ: plan-etapy.md:167 „| 86 | Dialóg z PC servera pri onResume, DataSafetyUi, NewerData | musí fungovať na každej karte … | E1 (test), E2 |“. `git show
origin/rel-0.69:app/src/test/kotlin/org/fossify/gallery/ui/FunctionMap.kt`: riadky „r. 62“ (startAutoOnce, inFunction = "onCreate") a „X12“ (autoScanIfStale, inFunction =
"onResume"). Pre r. 55–61 riadok nie je. e1a-1 b. 11: „Dialógy musia vyskočiť na každej karte.“ Testy tento bod neuvádzajú.
ÚPRAVA: e1a-1.md, Testy, odrážka NavigationMap/FunctionMap: doplň „Do FunctionMap pridaj statické riadky (`Trigger.Static` s `inFunction`, vzor riadkov ‚r. 62‘ a ‚X12‘) pre r.
55–61 a bod 11. V `MainActivity.onCreate` sú `DataSafetyUi.blockIfNewerData`, `checkRecycleBinItems`, `removeTempFolder`, `FamilyAutoSync.onAppStarted`,
`DataSafetyUi.onAppStarted`, `checkWhatsNewDialog`, `checkForAppUpdate`, `OcrCleanup.runIfNeeded` a `maybeShowIntro` (cez `TestCopyNotice.showThen`). V `MainActivity.onResume` sú
`checkPcMarkedDeletions`, `FamilyAutoSync.onAppResumed` a `DataSafetyUi.onResume`. Žiadne z týchto volaní nesmie byť v `activities/main/*Tab.kt`.“

## uplnost-vstupy-7 platí=True P3
PREČO: Nález platí. Zadanie určuje len zápis. Dnes `setupStartPage` aj `updateStartPageSummary` čítajú `start_page`. Ak programátor ponechá čítanie `start_page` a prevedie ho cez
`migrateStartPage`, výber Viac sa zapíše ako 0 (`toStartPage(MORE) = OLD_PAGE_HOME`). Spätne sa 0 prečíta ako SEARCH, takže Nastavenia ukážu „Hľadať“, hoci appka štartuje na Viac.
DÔKAZ: SA:1399 `prefs.getInt("start_page", 1).coerceIn(0, 3)`. SA:1415-1424 (`updateStartPageSummary` číta `start_page`). origin/rel-0.69 MainTab.kt: `MORE -> OLD_PAGE_HOME` a
`OLD_PAGE_HOME, OLD_PAGE_EXPLORE -> SEARCH`.
ÚPRAVA: e1a-1.md, b. 7: za vetu o Nastaveniach doplň „Nastavenia čítajú aktuálnu hodnotu (podtitulok aj predvolenú voľbu dialógu) z `start_tab`. Ak chýba, použijú
`MainTab.migrateStartPage(start_page)` rovnako ako MainActivity. Čítanie úvodnej karty daj do jednej funkcie, napr. v `MainTab` alebo pri nej, a volaj ju z MainActivity aj zo
SettingsActivity. Test: po výbere Viac ukážu Nastavenia ‚Viac‘ a appka štartuje na Viac.“

## uplnost-vstupy-8 platí=True P3
PREČO: Nález platí. V e1a-1 b. 4 má tabuľka pri skrytých a vylúčených len „áno“, hoci dnes je v každej dvojici vidno vždy len jednu položku podľa stavu. Okrem toho
`menu_main_intent.xml` v PICK obsahuje len štyri dočasné položky. Dnes ostatné položky chráni vetva `if (!mIsThirdPartyIntent)`. Nové položky z tabuľky (Fotoaparát a `show_all`
podľa karty) dnes `refreshMenuItems` vôbec nerieši. Ak by `prepareMenu` volal `findItem(R.id.open_camera)` bez tejto ochrany, v PICK dostane null a nastane pád. Dymový test PICK v
e1a-1 by pád pri štarte zrejme zachytil, preto ostáva P3.
DÔKAZ: MA:1426-1453: blok `if (!mIsThirdPartyIntent)` na MA:1427, podmienky MA:1447-1452. app/src/main/res/menu/menu_main_intent.xml má len id `temporarily_show_hidden`,
`stop_showing_hidden`, `temporarily_show_excluded` a `stop_showing_excluded`.
ÚPRAVA: e1a-1.md, b. 4, riadky tabuľky „Dočasne zobraziť skryté / ukončiť“ a „Dočasne zobraziť vylúčené / ukončiť“: na koniec doplň „(na danej karte; ktorá z dvojice je vidno,
rozhoduje podmienka ako dnes, MA:1447-1452)“. Pod tabuľku doplň vetu: „Pri výbere pre inú appku je nafúknuté `menu_main_intent.xml`. `prepareMenu` v tom režime nastavuje len štyri
dočasné položky, ktoré v ňom sú (dnešná vetva `if (!mIsThirdPartyIntent)`, MA:1427), a nikdy nevolá `findItem` na položku, ktorá v ňom chýba. Čistá funkcia viditeľnosti má vstup
‚výber pre inú appku‘ a test.“

## uplnost-vstupy-9 platí=True P3
PREČO: Nález platí. Keď poistka zachytí zlyhanie (MA:313-325), skryje lištu a nechá len Priečinky. Dnes v tomto stave ostávajú v ⋮ Nastavenia, O aplikácii a Sféra. Po kroku 1 sú
len na karte Viac, ktorá je v tomto stave nedostupná. Z hlavnej obrazovky by sa tak na Nastavenia nedalo dostať práve vtedy, keď ide o to, aby appka ostala použiteľná. Je to
zriedkavý stav, preto P3.
DÔKAZ: MA:313-328: catch → `binding.mainBottomNav.beGone()`, `setCurrentItem(PAGE_FOLDERS)`, potom `setupOptionsMenu()` a `refreshMenuItems()`. menu_main.xml:12 (`sphere_capture`),
:76 (`settings`), :81 (`about`). e1a-1 b. 4: „Sféra, Nastavenia a O aplikácii z ⋮ ZMIZNÚ“.
ÚPRAVA: e1a-1.md, b. 11, za vetu o `try/catch`: doplň „Keď poistka zlyhanie zachytí (lišta skrytá, len Priečinky), ⋮ ukáže Nastavenia, O aplikácii a Sféru ako dnes (tie isté id a
obsluha), lebo karta Viac vtedy nie je dostupná. Čistá funkcia viditeľnosti ponuky má vstup ‚poistka zlyhala‘ a test.“

## uplnost-vstupy-10 platí=True P3
PREČO: Nález platí. `onStop` naplánuje po 5 minútach vypnutie `temporarilyShowHidden`. `visibilityChanged()` je však viazaná len na ručné prepnutie. Fotky sa dnes obnovia pri
`onResume` len vtedy, keď je karta na obrazovke (MA:1248-1253). `loadRecentPage` pri neprázdnej cache nič nerobí (MA:1034-1037). Spomienka má brzdu 30 minút. Ak teda používateľ nie
je na Fotkách, po návrate môže ďalej vidieť fotky a Spomienku postavené zo skrytých priečinkov (.nomedia), hoci dočasný režim skončil. Týka sa to skrytých priečinkov, nie
zamknutých ani vylúčených, preto P3. E2a (A10) a e1a-3 b. 3 tento časovač ponechávajú.
DÔKAZ: MA:1306-1318 (onStop: `postDelayed({ config.temporarilyShowHidden = false … }, SHOW_TEMP_HIDDEN_DURATION)`). MA:1034-1037 (`loadRecentPage` pri neprázdnej cache nič nerobí).
MA:1248-1253 (zneplatnenie len pri `PAGE_RECENT`). MA:842 (brzda Spomienky). K/helpers/Visibility.kt:48. e1a-3 b. 3: „Nulovanie ‚Dočasne zobraziť skryté/vylúčené‘ pri štarte a
odchode NECHAJ.“
ÚPRAVA: e1a-1.md, b. 2, odrážka „Udalosti držiaka“: časť o `visibilityChanged()` rozšír takto: „`visibilityChanged()` volaj z prepínača ‚Dočasne zobraziť skryté‘ (MA:1707-1713) a
všade, kde MainActivity dočasné zobrazenie ukončí sama: v časovači v `onStop` (MA:1309-1315) a pri ďalšom štarte. Fotky a Spomienka označené ako neplatné sa pri najbližšom
`onShown` alebo `onResume` prepočítajú hneď, bez ohľadu na brzdu.“

## uplnost-vstupy-11 platí=True P3
PREČO: Nález platí v časti (b) a (c), časť (a) len čiastočne. (a) Riadok „Zastaviť spracovanie“ vo FunctionMap z E0′ má statickú kontrolu v IndexingService (akcia notifikácie).
IndexingService sa nemení, takže kontrola NEzlyhá. Tvrdenie oponenta „kontrola by zlyhala“ je nepravdivé. Riadok však ostane so zastaraným dôvodom „na hlavnej obrazovke dnes nie
je“ a Zastaviť vo Viac stráži len dymový test v b. 5. (b) Čip Sféry je nový vstup a e1a-2 b. 3 ho do NavigationMap nepridáva. V testovacom prostredí priečinok Sfera neexistuje,
takže test „každý viditeľný čip“ ho neoverí. (c) e2a-1 dovoľuje vo FunctionMap len upraviť riadky Nastavení, ktorých účinok sa mení. Nový vstup „Kopírovať adresu“ z e2a-2 b. 3 tak
ostane bez riadku, hoci SPOLOCNE žiada pri zmene navigácie upraviť tabuľky.
DÔKAZ: origin/rel-0.69 T/ui/FunctionMap.kt:155-166 (Row „–“ Zastaviť: needles v `services/IndexingService.kt`, why = „na hlavnej obrazovke dnes nie je“). e1a-2 b. 3: „r. 16, 28,
32, 50, 51 vedú z čipov“. e2a-1.md:10: „V T/ui/FunctionMap.kt uprav len riadky Nastavení, ktorých účinok meníš.“ e2a-2.md:62: „Pridaj viditeľný riadok alebo tlačidlo ‚Kopírovať
adresu‘“. SPOLOCNE.md: „Ku každej zmene navigácie uprav tabuľky (LaunchTable, NavigationMap, FunctionMap)“.
ÚPRAVA: e1a-3.md, b. 4, prvá odrážka: doplň „Riadok FunctionMap ‚Zastaviť spracovanie‘ z E0′ prepíš na vstup Viac → Zastaviť spracovanie: je vidno len počas behu, po potvrdení
`IndexingService.start(ctx, TASK_STOP)`. Statickú kontrolu akcie v notifikácii ponechaj ako samostatný riadok.“ e1a-2.md, b. 3: doplň „Pridaj riadok NavigationMap pre nový čip
Sféry (MediaActivity, `DIRECTORY` = cesta Sfera). Dymový test ho pripraví tak, že vytvorí priečinok Pictures/Sfera s jednou fotkou, aby bol čip vidno.“ e2a-2.md, b. 5, odrážka
FunctionMap: doplň „Pre nový vstup ‚Kopírovať adresu‘ PRIDAJ do FunctionMap riadok (účinok: schránka so štítkom ‚Galéria+ – Server pre PC‘). Pridanie riadku pre nový vstup v
Nastaveniach je povolené.“

## uplnost-vstupy-12 platí=True P3
PREČO: Nález platí. Ostatné odkazy do Nastavení v tabuľke Viac majú presné id riadku, tento nie. V `activity_settings.xml` sú štyri podobné riadky (export a import obľúbených,
export a import nastavení). Statický test v b. 4 vyžaduje existujúce id, takže programátor musí id zvoliť sám a môže zvoliť zle.
DÔKAZ: app/src/main/res/layout/activity_settings.xml:1756 `settings_export_favorites_holder`, :1771 `settings_import_favorites_holder`, :1786 `settings_export_holder`, :1801
`settings_import_holder`. audit-1-mapa.md:177 (S30). e1a-3 b. 1: „Export a import nastavení | Nastavenia → riadok exportu nastavení (OD-7)“.
ÚPRAVA: e1a-3.md, b. 1, tabuľka Viac, riadok Zálohy: text „Nastavenia → riadok exportu nastavení (OD-7)“ zmeň na „Nastavenia → `settings_export_holder` (‚Exportovať nastavenia‘;
‚Importovať nastavenia‘ `settings_import_holder` je hneď pod ním a po posune musí byť vidno tiež) (OD-7)“.

## DOPLNENÉ-1 P1 | e1a-2.md, Urob b. 1, odrážka „Celý riadok je skrytý: … keď si vnorený v podpriečinkoch (`groupDirectSubfolders`, neprázdne `mOpenedSubfolders`)“
PROBLÉM: Podmienka v zátvorke je nesprávna. `mOpenedSubfolders` nie je na najvyššej úrovni nikdy prázdne: začína ako `arrayListOf("")` a Späť z neho nikdy neodoberie posledný
prvok. Kto ju napíše doslova (`config.groupDirectSubfolders && mOpenedSubfolders.isNotEmpty()`), má riadok Zbierky pri zapnutom „Zoskupiť priame podpriečinky“ skrytý VŽDY. Po kroku
2 sú Dokumenty a Špeciálne fotky dostupné len z čipov (z Hľadať sa mažú). Používateľ so zoskupovaním by stratil tieto vstupy a k tomu Obľúbené, Kôš a Sféry, keď nie sú v mriežke.
Testy chybu nezachytia. Unit test čipov dostane „podpriečinky“ ako hotový boolean a `groupDirectSubfolders` je predvolene false, takže dymové testy bežia bez zoskupovania.
DÔKAZ: MA:229 `private var mOpenedSubfolders = arrayListOf("")`. MA:1365-1366 (`removeAt(lastIndex)`, potom `mCurrentPathPrefix = mOpenedSubfolders.last()`). Späť tento prvok
neodoberie, lebo pri `mCurrentPathPrefix.isEmpty()` appku zavrie (MA:1361-1363). Dnešné správne rozlíšenie vnorenia je `mCurrentPathPrefix.isNotEmpty()` (MA:1348-1350).
K/helpers/Config.kt:538-539 (`groupDirectSubfolders` predvolene false).
ÚPRAVA: e1a-2.md, b. 1: text „(`groupDirectSubfolders`, neprázdne `mOpenedSubfolders`)“ nahraď „(`config.groupDirectSubfolders && mCurrentPathPrefix.isNotEmpty()`, rovnako ako Späť
na MA:1348-1350; `mOpenedSubfolders` na to nepoužívaj, na najvyššej úrovni obsahuje "" a nie je prázdne)“. Do b. 4 (dymové testy) doplň: „pri `groupDirectSubfolders = true` je
riadok Zbierky na najvyššej úrovni vidno, po vstupe do podpriečinka zmizne a po Späť sa vráti“.
