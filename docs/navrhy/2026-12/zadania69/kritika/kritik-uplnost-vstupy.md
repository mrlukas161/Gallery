# kritik-uplnost-vstupy
SÚHRN: Prešiel som všetkých 62 vstupov hlavnej obrazovky, externé vstupy X1–X23, spúšťače Nastavení S1–S30 a riadky tabuľky plánu 1.4 pre 0.69.0. Okrem medzery v Obľúbených, ktorú
dodatok výslovne pripúšťa, má po krokoch 1, 2 a 3 miesto každý vstup. Externé vstupy zadania pokrývajú. Našiel som však 6 nálezov P2 a 6 nálezov P3, P1 žiadny.

Nálezy P2:
- **Dva
vnútorné rozpory.** Krok 3 žiada pre každý vstup „PRÁVE JEDNO miesto“, ale dodatok dáva poľu v lište, fotoaparátu, `show_all` a „Dočasne zobraziť skryté“ zámerne dve karty. Krok 2
sľubuje „nikdy oboje“, no čip Sféry sa ukáže práve vtedy, keď je priečinok Sfera aj v mriežke.
- **Riadok Zbierok môže zmiznúť.** Prepočet je viazaný na nový zoznam priečinkov, ale
vstup do podpriečinkov a Späť idú inou cestou. Po návrate z podpriečinka by čipy na Priečinkoch chýbali až do ďalšieho načítania.
- **Chýbajúce strážcovia v testoch.** Odkaz
„Hľadať v celej knižnici“ (r. 2) a pole v lište (r. 1) nie sú v NavigationMap a nestráži ich ani dymový test. Bod plánu r. 86 (dialógy na každej karte, „E1 (test)“) nemá
vykonávateľa.
- **`tryLoadGallery` chýba v zozname vecí, ktoré ostávajú v MainActivity.** Ak ho programátor presunie do karty Priečinky, pri inej úvodnej karte prestane fungovať
predvolený priečinok aj trvalý režim „Zobraziť obsah všetkých priečinkov“.

Nálezy P3:
- Nastavenia by po výbere „Viac“ ukázali „Hľadať“.
- Tabuľka ponuky v e1a-1 b. 4 nepreberá
dnešné podmienky pri dvojiciach skryté a vylúčené. Vo výbere pre inú appku chýbajú v menu položky, takže bez dnešnej podmienky hrozí pád.
- Keď nová navigácia zlyhá (poistka),
Nastavenia, O aplikácii a Sféra nemajú na hlavnej obrazovke miesto.
- Keď dočasné zobrazenie skrytých skončí samo, Spomienka sa neoznačí za neplatnú.
- Tri riadky NavigationMap a
FunctionMap nemá kto upraviť ani pridať: Zastavenie, čip Sféry a „Kopírovať adresu“.
- Odkaz Viac na export a import nastavení nemá presné id riadku.

## uplnost-vstupy-1 P2 rozpor | e1a-3.md, Urob bod 4 „Dokončenie a kontrola úplnosti“, prvá odrážka („každý z 62 vstupov … má PRÁVE JEDNO miesto podľa dodatku v e1a-1.md“)
PROBLÉM: Dodatok v e1a-1.md, na ktorý sa táto veta odvoláva, dáva viacerým vstupom ZÁMERNE dve miesta. r. 1: pole na Priečinkoch filtruje, na Fotkách, Hľadať a Viac otvára Hľadanie
(OD-3). r. 3 fotoaparát a r. 4 `show_all` sú na Fotkách aj Priečinkoch (A4). r. 11–12 „Dočasne zobraziť skryté“ sú v ⋮ Fotiek aj Priečinkov (A14). Na Fotkách vedú karta Spomienka
(r. 26) aj odkaz „Všetky spomienky ›“ (r. 30/47) na MemoriesActivity. Programátor kroku 3 má dve možnosti a obe sú zlé. Buď test „práve jedno miesto“ nesplní, alebo kvôli nemu
odstráni položku z Fotiek. Tým by porušil A4 alebo A14 a stratil by sa vstup.
DÔKAZ: e1a-3.md b. 4: „každý z 62 vstupov audit-1-mapa.md tab. 1 má PRÁVE JEDNO miesto podľa dodatku v e1a-1.md“. Dodatok e1a-1.md: r. 1 „Priečinky: filter; Fotky, Hľadať, Viac:
otvorí Hľadanie“; r. 3 „Fotky, Priečinky“; r. 4 „Fotky, Priečinky“; r. 11–12 „⋮ Fotky a Priečinky“; e1a-1 b. 4, tabuľka (stĺpce Fotky/Priečinky „áno“ pre Fotoaparát, show_all,
Dočasne zobraziť skryté). rozhodnutia-ui.md A4, A14.
ÚPRAVA: V e1a-3.md b. 4 nahraď vetu takto: „NavigationMap a FunctionMap: každý z 62 vstupov audit-1-mapa.md tab. 1 má miesta PRESNE podľa stĺpca ‚Po kroku 2 / 3‘ dodatku v e1a-1.md
– nie viac a nie menej. Pri r. 1, 3, 4 a 11–12 sú to dve karty (OD-3, A4, A14) a obe majú v NavigationMap/FunctionMap vlastný riadok. Ostatné vstupy majú práve jedno miesto. Vstup,
ktorý zanikol, má v tabuľke riadok s dôvodom.“

## uplnost-vstupy-2 P2 rozpor | e1a-2.md, „Čo uvidí používateľ“ (posledná veta) a Urob bod 1, riadok tabuľky „Sféry“
PROBLÉM: Zadanie sľubuje: „Každá zbierka má jedno miesto: buď je ako priečinok v mriežke, alebo ako čip v riadku – nikdy oboje.“ Pravidlo pre čip Sféry je však presne opačné. Čip
sa ukáže len vtedy, keď je priečinok Pictures/Sfera v zozname viditeľných priečinkov, a ten istý zoznam ukazuje mriežka. Bez zoskupenia podpriečinkov sú Sféry vždy na dvoch
miestach naraz. Programátor môže túto vetu splniť dvoma spôsobmi a oba sú zlé. Buď priečinok Sfera z mriežky skryje (zmení sa správanie Priečinkov, OD-1, a zmizne vstup), alebo čip
nikdy neukáže (D3 sa nesplní). Ďalší rozpor: D3 hovorí „nie zamknutý, vylúčený ani skrytý“. Zadanie však berie zoznam, ktorý pri zapnutom „Dočasne zobraziť vylúčené/skryté“
obsahuje aj vylúčený alebo skrytý priečinok, lebo `getCachedDirectories` vtedy vylúčené nefiltruje.
DÔKAZ: e1a-2.md: „Sféry | len keď je priečinok Sféry (Pictures/Sfera …) v zozname VIDITEĽNÝCH priečinkov, ktorý MainActivity už má (pred zoskupením podpriečinkov), a nie je
zamknutý (D3)“. A25 sa týka len Obľúbených a Koša. K/extensions/Context.kt:858-863 (`excludedPaths = if (config.temporarilyShowExcluded …) HashSet()`). Mriežka berie ten istý
zoznam (MA:2114, 2472-2486). rozhodnutia-ui.md D3.
ÚPRAVA: V e1a-2.md v „Čo uvidí používateľ“ zmeň vetu na: „Obľúbené a Kôš majú vždy práve jedno miesto: buď priečinok v mriežke, alebo čip (A25). Sféry sú výnimka: priečinok Sfera
ostáva v mriežke ako dnes (OD-1) a čip Sféry je k nemu skratka.“ K riadku Sféry doplň: „Čip sa NEUKÁŽE ani počas ‚Dočasne zobraziť vylúčené/skryté‘, ak je Sfera vylúčená
(`config.excludedFolders`) alebo skrytá (.nomedia) – D3. Rozhoduj podľa `Visibility`, nie podľa dočasne rozšíreného zoznamu.“ Ak vedúci chce Sféry len na jednom mieste, nech to
povie výslovne a určí, či sa priečinok z mriežky skrýva.

## uplnost-vstupy-3 P2 chýba | e1a-2.md, Urob bod 1, odrážky „Rozhoduj zo SKUTOČNÉHO zoznamu …“ a „Celý riadok je skrytý … keď si vnorený v podpriečinkoch“
PROBLÉM: Zadanie každý prepočet čipov viaže na „nový zoznam priečinkov (po gotDirectories)“ a na `onShown`. Vstup do podpriečinkov ani návrat z nich však `gotDirectories` nevolá,
iba `setupAdapter(mDirs …)`. Ak programátor zavesí prepočet na `gotDirectories`, riadok sa pri vstupe do podpriečinka neskryje. Po Späť na najvyššiu úroveň ostane skrytý. Na
Priečinkoch by tak zmizli všetky vstupy Zbierok (Obľúbené, Dokumenty, Špeciálne fotky, Sféry, Kôš) až do najbližšieho načítania priečinkov. `gotDirectories` navyše volá
`setupAdapter` viackrát a prvý raz ešte BEZ virtuálneho Koša a Obľúbených, ktoré pridáva až potom. „Skutočný zoznam, ktorý mriežka dostala“ sa preto počas jedného načítania mení a
čipy Obľúbené a Kôš môžu bliknúť. Zákaz blikania pokrýva len stav pred prvým zoznamom.
DÔKAZ: Vstup do podpriečinka: MA:2506-2509 (`mCurrentPathPrefix = path; mOpenedSubfolders.add(path); setupAdapter(mDirs, "")`). Späť: MA:1364-1368 (`mOpenedSubfolders.removeAt(…);
setupAdapter(mDirs)`). Zoznam, ktorý mriežka naozaj ukáže, vzniká v `setupAdapter`: MA:2481-2486 (`getDirsToShow(..., currentPathPrefix = mCurrentPathPrefix)`). V gotDirectories je
prvé `setupAdapter` na MA:2114, Kôš a Obľúbené pribúdajú až na MA:2135-2163, ďalšie volania sú na MA:2241, 2279, 2357.
ÚPRAVA: Do e1a-2.md b. 1 doplň: „Viditeľnosť riadku aj výber čipov počítaj na JEDNOM mieste: v `setupAdapter` hneď po výpočte `dirsToShow` (MA:2481-2486). Tam sa prejavia všetky
zmeny – nový zoznam z gotDirectories, vstup do podpriečinka (MA:2506-2509), Späť z podpriečinka (MA:1364-1368), zmena zobrazenia (MA:1689). Čip Obľúbené/Kôš sa ukáže až po
POSLEDNOM `setupAdapter` jedného behu `gotDirectories` (keď `mIsGettingDirs` = false), nech nebliká.“ Do testov b. 4 doplň dymový test: „vstup do podpriečinka riadok skryje a Späť
ho vráti so všetkými čipmi“.

## uplnost-vstupy-4 P2 chýba | e0-1.md B3 (NavigationMap „Riadky = … r. 3–19 a 24–53“) a e1a-1.md, Testy, odrážka NavigationMap/FunctionMap a zoznam dymových testov
PROBLÉM: Do NavigationMap nepatria vstupy r. 1 (pole v lište) a r. 2 (odkaz pod filtrom), hoci oba spúšťajú SearchActivity. Po E1a je odkaz „Hľadať v celej knižnici“ na Priečinkoch
jediná cesta k hľadaniu v celej knižnici z tejto karty. A21 kvôli nemu výslovne žiada, aby bol hneď pod poľom. Žiadny riadok tabuľky ani dymový test v e1a-1 neoveruje, že sa odkaz
po otvorení poľa ukáže aj pri PRÁZDNOM texte a že spustí SearchActivity. Testy kontrolujú len pole na Fotkách, Hľadať a Viac a skrytie v PICK. Nové správanie (dnes len pri
neprázdnom texte) teda nikto nestráži. Rovnako nikto nestráži, že pole po zrušení r. 24 a 53 nahrádza dva vstupy do Hľadania.
DÔKAZ: e0-1.md B3: „Riadky = audit-1-mapa.md tab. 1 r. 3–19 a 24–53 (vstupy, ktoré štartujú aktivitu) a X23“. audit-1-mapa r. 2: MA:395-397 → `launchSearchActivity` MA:1634-1643,
viditeľnosť MA:1484 (`beVisibleIf(text.isNotEmpty())`). e1a-1 b. 5: „hneď po otvorení poľa (aj pri prázdnom texte) je pod ním odkaz“. A21. e1a-1 Testy: „pole v lište na Fotkách,
Hľadať a Viac spustí SearchActivity a kartu neprepne, na Priečinkoch nie“.
ÚPRAVA: Do e1a-1.md, Testy, doplň: „Do NavigationMap pridaj riadky r. 1 (pole na Fotkách, Hľadať a Viac → SearchActivity; na Priečinkoch → bez aktivity) a r. 2 (odkaz pod poľom na
Priečinkoch → SearchActivity). Dymový test: na Priečinkoch otvor pole bez textu, odkaz je viditeľný a ťuk spustí SearchActivity. Po zatvorení poľa odkaz zmizne. V PICK nie je nikdy
vidno.“

## uplnost-vstupy-5 P2 riziko | e1a-1.md, Urob bod 11 („Čo ostáva v MainActivity“) v spojení s bodom 1 („Lenivé načítanie viaž na onPageSelected a výslovné onShown“)
PROBLÉM: Zoznam vecí, ktoré ostávajú v MainActivity, neobsahuje `tryLoadGallery` z `onResume`. Táto funkcia pri KAŽDOM návrate otvorí predvolený priečinok (`openDefaultFolder`),
pri trvalom režime `config.showAll` presmeruje na MediaActivity (OD-5) a spustí `checkOTGPath` a `checkDefaultSpamFolders`. Dnes beží na každej stránke. Bod 1 zároveň žiada viazať
lenivé načítanie na `onShown`. Ak programátor načítanie Priečinkov presunie do `FoldersTab.onShown` (podľa tabuľky 0 auditu je to „lenivé načítanie“ Priečinkov), pri úvodnej karte
Fotky alebo Hľadať prestane fungovať predvolený priečinok aj trvalý režim „Zobraziť obsah všetkých priečinkov“. Sledovanie novej fotky by tiež čítalo neaktuálny zoznam. Dymové
testy v e1a-1 overujú len negatívny prípad: `recreate()` neotvorí predvolený priečinok.
DÔKAZ: MA:1231-1234 (`if (!binding.mainMenu.isSearchOpen) { refreshMenuItems(); tryLoadGallery() }` v onResume bez ohľadu na stránku). MA:1592-1615 (tryLoadGallery:
`openDefaultFolder`, `checkOTGPath`, `checkDefaultSpamFolders`, `if (config.showAll) showAllMedia() else getDirectories()`). audit-1-mapa kap. 0: Priečinky – „Lenivé načítanie:
tryLoadGallery v onResume (MA:1231-1234)“. audit-2-presun kap. 2: tryLoadGallery ostáva v MainActivity. e1a-1 b. 11 ho neuvádza.
ÚPRAVA: Do e1a-1.md b. 11 doplň: „V `onResume` ostáva aj `tryLoadGallery` (MA:1231-1234, 1592-1615) a beží na KAŽDEJ karte ako dnes. Patrí k nemu otvorenie predvoleného priečinka,
presmerovanie pri `config.showAll` (OD-5), `checkOTGPath`, `checkDefaultSpamFolders` a načítanie priečinkov. Do `FoldersTab.onShown` ho nepresúvaj.“ Do Testov doplň: „studený štart
so `start_tab = PHOTOS` a nastaveným `defaultFolder` spustí MediaActivity s týmto priečinkom; so `config.showAll = true` spustí MediaActivity(DIRECTORY="").“

## uplnost-vstupy-6 P2 chýba | e1a-1.md, Urob bod 11 a časť Testy (FunctionMap); plan-etapy.md 1.4 r. 86 („E1 (test)“)
PROBLÉM: Plán pre 0.69.0 žiada test, že dialóg z PC, DataSafetyUi a NewerData fungujú na každej karte (r. 86, etapa E1 test). Zadanie e1a-1 to síce prikazuje slovne („Dialógy musia
vyskočiť na každej karte“), ale ani jeden test to nestráži. Statická kontrola z E0′ stráži len `startAutoOnce` a `autoScanIfStale`. Ak sa `checkPcMarkedDeletions`,
`FamilyAutoSync.onAppResumed`, `DataSafetyUi.onResume`, `blockIfNewerData`, `checkRecycleBinItems`, `removeTempFolder`, `checkForAppUpdate` alebo `maybeShowIntro` dostanú pri
presune do `onResume`/`onShown` niektorej karty, nič to nezachytí. Dialóg by sa potom ukázal len na jednej karte a pri inej úvodnej karte by sa stratil. Bod plánu tak nemá
vykonávateľa.
DÔKAZ: plan-etapy.md 1.4 r. 86: „Dialóg z PC servera pri onResume, DataSafetyUi, NewerData | musí fungovať na každej karte … | E1 (test), E2“. e0-1.md B3: „Staticky stráž, že
startAutoOnce (MA:374-378) a autoScanIfStale (MA:1260) sa volajú z MainActivity“ – nič viac. e1a-1 b. 11 vymenúva MA:278, 282-294, 341, 342-344, 374-378, 381-393, 406, 1178, 1260,
1265-1267, 1270, 1329. e1a-1 Testy tieto volania neuvádzajú.
ÚPRAVA: Do e1a-1.md, Testy, doplň: „Rozšír statickú kontrolu FunctionMap z E0′: každé volanie z bodu 11 (`blockIfNewerData`, `checkRecycleBinItems`, `removeTempFolder`,
`FamilyAutoSync.onAppStarted/onAppResumed`, `DataSafetyUi.onAppStarted/onResume`, `checkWhatsNewDialog`, `checkForAppUpdate`, `startAutoOnce`, `OcrCleanup.runIfNeeded`,
`maybeShowIntro`, `checkPcMarkedDeletions`, `autoScanIfStale`) je v `activities/MainActivity.kt` a nie je v `activities/main/*Tab.kt`. Ak to Robolectric dovolí, pridaj dymový test:
pri úvodnej karte Fotky aj Viac sa v onResume zavolá `PcMarkedPrompt.check`. Inak to napíš do not_verified.“

## uplnost-vstupy-7 P3 nejasné | e1a-1.md, Urob bod 7 („Nastavenia (SA:1402-1423): riadok úvodnej stránky ponúkne 4 karty a zapíše start_tab AJ starý start_page“)
PROBLÉM: Zadanie hovorí len o tom, čo Nastavenia ZAPÍŠU. Nehovorí, odkiaľ ČÍTAJÚ aktuálnu hodnotu pre podtitulok a predvolenú voľbu v dialógu. Dnes obe miesta čítajú `start_page`.
Keď programátor ponechá čítanie `start_page` a prevedie ho cez `migrateStartPage`, výber „Viac“ sa zapíše ako `start_page = 0` (`toStartPage(MORE) = 0`). Spätne sa prečíta ako
Hľadať (`migrateStartPage(0) = SEARCH`). Nastavenia potom ukážu „Hľadať“, hoci appka štartuje na Viac. Rovnako nie je určené, čo ukážu Nastavenia otvorené cez
APPLICATION_PREFERENCES (X20) skôr, než MainActivity `start_tab` zmigruje.
DÔKAZ: SettingsActivity.kt:1399 (`prefs.getInt("start_page", 1).coerceIn(0, 3)`) a :1415-1424 (`updateStartPageSummary` číta `start_page`). e0-1.md B1: `toStartPage` MORE → 0;
migrácia 0 → SEARCH. audit-1-mapa X20.
ÚPRAVA: Do e1a-1.md b. 7 doplň: „Nastavenia čítajú aktuálnu hodnotu (podtitulok aj predvolenú voľbu dialógu) z `start_tab`. Ak chýba, použijú `MainTab.migrateStartPage(start_page)`
a výsledok zapíšu, rovnako ako MainActivity. Spoločnú funkciu ‚prečítaj úvodnú kartu‘ daj na jedno miesto (napr. do MainTab) a použi ju v MainActivity aj v Nastaveniach. Test: po
výbere Viac ukážu Nastavenia ‚Viac‘.“

## uplnost-vstupy-8 P3 nejasné | e1a-1.md, Urob bod 4, tabuľka položiek hornej lišty (riadky „Dočasne zobraziť skryté / ukončiť“ a „Dočasne zobraziť vylúčené / ukončiť“) a veta
„Režim výberu pre inú appku používa menu_main_intent.xml – bez zmeny“
PROBLÉM: Pri predvolenom priečinku, Koši a Ďalších aplikáciách tabuľka uvádza „podmienka ako dnes“, pri dvojiciach skryté a vylúčené nie. Dnes je v každej dvojici vidno vždy len
jednu položku: „zobraziť“ pri `!shouldShowHidden`, „ukončiť“ pri `(!R ∨ allFiles) ∧ temporarilyShowHidden`. Čistá funkcia napísaná podľa tabuľky („áno“) môže ukázať obe naraz,
alebo „ukončiť“ aj vtedy, keď dočasné zobrazenie nebeží. Tabuľka a jej čistá funkcia navyše platia len pre `menu_main.xml`. V PICK je nafúknuté `menu_main_intent.xml`, kde položky
ako `sort`, `filter`, `set_as_default_folder` či `open_recycle_bin` chýbajú. Dnes ich chráni podmienka `if (!mIsThirdPartyIntent)`. Ak ju `FoldersTab.prepareMenu` nezachová,
`findItem(…)` vráti null a výber pre inú appku (X1–X4) spadne.
DÔKAZ: MA:1426-1454 (refreshMenuItems: blok `if (!mIsThirdPartyIntent)` na MA:1427, podmienky skrytých a vylúčených na MA:1447-1452). M/menu_main_intent.xml má len
`temporarily_show_hidden`, `stop_showing_hidden`, `temporarily_show_excluded`, `stop_showing_excluded`.
ÚPRAVA: V e1a-1.md b. 4 doplň do riadkov skrytých a vylúčených „(podmienka každej položky ako dnes, MA:1447-1452)“. Pod tabuľku pridaj vetu: „V PICK sa nafukuje
`menu_main_intent.xml`: `prepareMenu` nastavuje len položky, ktoré v ňom sú (dnešná vetva `if (!mIsThirdPartyIntent)`, MA:1427), a čistá funkcia má aj vstup ‚výber pre inú appku‘ s
testom.“

## uplnost-vstupy-9 P3 riziko | e1a-1.md, Urob bod 4 („Sféra, Nastavenia a O aplikácii z ⋮ ZMIZNÚ“) a bod 11 („bind() kariet obaľ tým istým try/catch … aby chyba novej navigácie
neodstavila Priečinky“)
PROBLÉM: Keď nová navigácia zlyhá, poistka skryje spodnú lištu a nechá len Priečinky. Dnes v tomto stave ostáva v ⋮ Nastavenia, O aplikácii, Sféra aj Kôš. Po kroku 1 sú Nastavenia,
O aplikácii, Sféra, Čo je nové, Spracovanie knižnice a Podobné a duplikáty iba na karte Viac. Tá je v tomto stave nedostupná, takže z hlavnej obrazovky sa na ne nedá dostať.
Nastavenia ostanú dostupné len oklukou cez ⋮ otvoreného priečinka. Zadanie fallback nepopisuje, hoci práve v ňom ide o to, aby appka zostala použiteľná.
DÔKAZ: MA:313-325 (catch: `binding.mainBottomNav.beGone()`, `setCurrentItem(PAGE_FOLDERS)`), potom MA:327-328 `setupOptionsMenu()`/`refreshMenuItems()` s položkami settings, about,
sphere_capture v menu_main.xml:12, 76, 81. e1a-1 b. 4 tieto položky z ⋮ ruší.
ÚPRAVA: Do e1a-1.md b. 11 doplň: „Keď poistka zlyhanie zachytí (skrytá lišta, len Priečinky), ⋮ ukáže Nastavenia, O aplikácii a Sféru ako dnes (rovnaké id a obsluha), lebo karta
Viac nie je dostupná. Čistá funkcia viditeľnosti ponuky má vstup ‚poistka‘ a test.“

## uplnost-vstupy-10 P3 chýba | e1a-1.md, Urob bod 2, odrážka „Udalosti držiaka … visibilityChanged() – z prepínača ‚Dočasne zobraziť skryté‘ (MA:1707-1713)“
PROBLÉM: `visibilityChanged()` je viazaná len na ručné prepnutie. Dočasné zobrazenie skrytých však končí aj samo: 5 minút po odchode z appky ho vypne Handler v `onStop`. Fotky a
Spomienka postavené počas dočasného zobrazenia sa potom neoznačia za neplatné. Spomienka má brzdu 30 minút a po návrate môže ďalej ukazovať kartu (názov a počet) postavenú zo
skrytých fotiek. Podmienka viditeľnosti sa tak potichu líši od Priečinkov, ktoré sa v `onResume` načítajú znova.
DÔKAZ: MA:1306-1319 (onStop: `postDelayed({ config.temporarilyShowHidden = false … }, SHOW_TEMP_HIDDEN_DURATION)`). Constants.kt:136 `SHOW_TEMP_HIDDEN_DURATION = 300000L`. MA:197
`HOME_MEMORIES_MIN_INTERVAL = 30 * 60_000L`, MA:842 brzda. Memories.kt:164 číta Visibility, a tá číta `temporarilyShowHidden` (Visibility.kt:48).
ÚPRAVA: V e1a-1.md b. 2 rozšír vetu takto: „visibilityChanged() – z prepínača ‚Dočasne zobraziť skryté‘ (MA:1707-1713) A všade, kde MainActivity dočasné zobrazenie sama ukončí
(Handler v onStop, MA:1309-1315). Ak je pri tom Fotky alebo Spomienka označená za neplatnú, pri najbližšom onShown/onResume sa prepočíta bez ohľadu na brzdu.“

## uplnost-vstupy-11 P3 chýba | e1a-3.md b. 4 (tabuľky poistky); e1a-2.md b. 3 („r. 16, 28, 32, 50, 51 vedú z čipov“); e2a-1.md odsek „NESIAHAJ“ („V T/ui/FunctionMap.kt uprav len
riadky Nastavení, ktorých účinok meníš“) a e2a-2.md b. 3 („Kopírovať adresu“)
PROBLÉM: Tri riadky tabuliek poistky nemá kto upraviť alebo pridať. (a) E0′ dáva do FunctionMap riadok „Zastavenie na hlavnej obrazovke nie je, len notifikácia“ so statickou
kontrolou. Krok 3 pridá „Zastaviť“ vo Viac, ale e1a-3 nehovorí, že sa tento riadok a jeho kontrola majú prepísať. Kontrola by buď zlyhala, alebo by ju programátor oslabil. (b) Čip
Sféry je nový vstup na hlavnej obrazovke (cieľ: MediaActivity s priečinkom Sfera). e1a-2 b. 3 menuje len r. 16, 28, 32, 50, 51, takže v NavigationMap riadok mať nebude. (c) E2a-2
pridáva v Nastaveniach nový vstup „Kopírovať adresu“ (účinok: schránka). e2a-1 smie v FunctionMap meniť len riadky, ktorých účinok sa mení, nie pridávať nové. Nový vstup tak ostane
bez riadku.
DÔKAZ: e0-1.md B3: „Zastavenie na hlavnej obrazovke dnes nie je – je len akcia notifikácie (IS:837, 850-855). Riadok zastavenia daj do tabuľky so zdôvodnením a statickou
kontrolou.“ e1a-3 b. 1 (Zastaviť) a b. 4 („Pridaj riadky pre nové odkazy vo Viac“). e1a-2 b. 3. e2a-1 NESIAHAJ. e2a-2 b. 3 „Pridaj viditeľný riadok alebo tlačidlo ‚Kopírovať
adresu‘“.
ÚPRAVA: Do e1a-3.md b. 4 doplň: „Riadok FunctionMap ‚Zastavenie spracovania‘ z E0′ prepíš na Viac → Zastaviť spracovanie (len počas behu, potvrdenie → TASK_STOP) a jeho statickú
kontrolu obráť (TASK_STOP sa volá z MoreTab).“ Do e1a-2.md b. 3 doplň: „Pridaj riadok NavigationMap pre nový čip Sféry (cieľ MediaActivity, DIRECTORY = cesta Sfera).“ Do e2a-2.md
b. 5 doplň: „Do FunctionMap PRIDAJ riadok pre nový vstup ‚Kopírovať adresu‘ (účinok: schránka). Pridanie riadku pre nový vstup je povolené.“

## uplnost-vstupy-12 P3 nejasné | e1a-3.md, Urob bod 1, tabuľka Viac, riadok „Zálohy | Export a import nastavení | Nastavenia → riadok exportu nastavení (OD-7)“
PROBLÉM: Ostatné odkazy do Nastavení majú presné id riadku. Tento riadok ho nemá, a v Nastaveniach sú na výber dva riadky: export aj import. Programátor môže zvoliť riadok exportu
obľúbených (`settings_export_favorites_holder`) alebo riadok importu. Vstup „Importovať nastavenia“ by potom z Viac nebolo vidno, lebo posun ukáže len jeden riadok.
DÔKAZ: app/src/main/res/layout/activity_settings.xml:1756 `settings_export_favorites_holder`, :1771 `settings_import_favorites_holder`, :1786 `settings_export_holder`, :1801
`settings_import_holder`. audit-1-mapa S29/S30.
ÚPRAVA: V e1a-3.md tabuľke Viac zmeň riadok na: „Export a import nastavení | Nastavenia → `settings_export_holder` (riadok ‚Exportovať nastavenia‘; ‚Importovať nastavenia‘
`settings_import_holder` je hneď pod ním a po posune musí byť vidno tiež) (OD-7)“.

OVERENÉ: Celé som prečítal SPOLOCNE.md, e0-1.md, e1a-1.md (vrátane dodatku), e1a-2.md, e1a-3.md, e2a-1.md, e2a-2.md, e2a-3.md, rozhodnutia-ui.md (OD, D, A1–A30, N1),
audit-1-mapa.md (tab. 0, tab. 1 r. 1–62, X1–X23, S1–S30, zistenia), audit.md kap. 3 (C1–C35) a kap. 6.1–6.3, audit-2-presun.md (kap. 2 a 4: B1–B16), plan-etapy.md kap. 0, 1.1–1.4 a
2.2 a plan-kritika.md (D6–D14, d1–d8, kap. D). V kóde stromu 796bd5fdc som čítal MainActivity.kt: onCreate 275-407, setupPages 409-505, maybeShowIntro,
setupExplorePage/refreshExploreCounts 548-674, setupHomePage 676-724, refreshHome, refreshHomeMemories 836-877, onResume 1174-1271, ticker, onPause/onStop/onDestroy 1296-1337,
onBackPressedCompat 1339-1374, checkPcMarkedDeletions, refreshMenuItems 1426-1454, setupOptionsMenu 1456-1512, tryLoadGallery 1592-1615, getDirectories, launchSearchActivity,
showAllMedia, prepínače skrytých/vylúčených 1693-1731, itemClicked/handleMediaIntent 2062-2088, gotDirectories 2090-2165 + všetky volania setupAdapter, setupAdapter 2472-2531,
openDefaultFolder, checkLastMediaChanged 2616-2639. Ďalej menu_main.xml, menu_main_intent.xml, SettingsActivity.kt (setupStartPage 1395-1424, setupPcServer 1704-1732, batéria
1734-1758, setupCheckForUpdates 839-846, advancedHolders 1557-1587, zálohy 1799-1813), Context.kt (movePinnedDirectoriesToFront 151-178, getCachedDirectories 836-920),
Visibility.kt, SpecialActivity.kt:140-162, SphereStitchService.kt:250-270, rodičov aktivít v manifeste, javap commons MySearchMenu (má onSearchClosedListener) a BaseSimpleActivity
(šípka hornej lišty = finish()). Grepom som overil výskyty PAGE_*/start_page/nav_* mimo MainActivity a vnútorné štarty MainActivity (Splash, SetWallpaper, MediaActivity:725,
PhotoVideo:169).
NEOVERENÉ: Gradle som nespúšťal a výsledok línie E0′ som nevidel (vetva ui069-e0 nie je zlúčená). Skutočné riadky NavigationMap/FunctionMap ani to, akú statickú kontrolu zastavenia
E0′ napísala, som preto neoveril. Neoveril som, či directoryDB uchováva virtuálny Kôš a Obľúbené, teda nakoľko by čipy pri gotDirectories naozaj blikali (v nájdení 3 je to riziko,
nie fakt). Neoveril som správanie commons `checkWhatsNew` ani to, či Robolectric zvládne dymové testy dialógu z PC a gest. Neoveril som, či MediaActivity pri spustení z widgetu
alebo odkazu na ploche pri Späť štartuje MainActivity (E1a ho nemení). Do súborov testov `T/ui/*` (LaunchTable, MenuHandlersTest, SettingsSmokeTest) som nenazrel, vychádzal som len
z toho, čo o nich píšu audit a zadania. Kód línie E2a (IndexStartFlow, DeletePolicy) ešte neexistuje, jej zadania som posudzoval len z textu.