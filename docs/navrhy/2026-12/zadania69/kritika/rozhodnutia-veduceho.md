# Rozhodnutia vedúceho k oponentúre zadaní 0.69.0

Oponentúra: šesť pohľadov (`kritik-*.md`), každý nález overil druhý agent (`overenie-*.md`).
Tento súbor je ZÁVÄZNÝ pre zapracovanie do zadaní `e2a-1..3.md`, `e1a-1..3.md`, `SPOLOCNE.md` a do
`rozhodnutia-ui.md`. Kde sa rozhodnutie líši od návrhu oponenta alebo overovateľa, platí rozhodnutie.
Stav stromu: `rel-0.69` = zlúčená línia E0′ (MainTab, Destinations, NavigationMap, FunctionMap). Čísla riadkov
v audite a zadaniach sú zo stromu 796bd5fdc (0.68.0); E0′ zmenila v MainActivity 37 riadkov, v SettingsActivity 6 –
čísla sa môžu líšiť o pár riadkov, kód sa hľadá podľa mena funkcie.

## A. Nové a spresnené rozhodnutia (zapíš do rozhodnutia-ui.md, oddiel „Rozhodnutia pri písaní zadaní")
- **A31 – „Špeciálne fotky" bez čísla.** Čip Zbierok (krok 2) aj dočasná karta na Hľadať (krok 1) sú v 0.69.0 BEZ
  čísla. `special_count` sa filtruje len v čase skenu a môže byť starý (obsahovať medzitým skryté alebo zamknuté
  fotky). Správny počet cez filter viditeľnosti je úloha na neskôr.
- **A25 – spresnenie.** [KONEČNÉ ZNENIE je v oddiele K a H2 – čip Sféry sa riadi plochým zoznamom] „Jedno miesto" platí pre Obľúbené a Kôš (čip ALEBO priečinok v mriežke, nikdy oboje).
  Čip **Sféry** je výslovná výnimka: je to SKRATKA na priečinok `Pictures/Sfera`, ktorý v mriežke ostáva. Čip sa
  ukáže práve vtedy, keď je ten priečinok v zozname, ktorý mriežka práve ukazuje na najvyššej úrovni, a nie je zamknutý.
- **A12 – oprava.** „(zapojí E1a v kroku 2)" → „(zapojí E1a v kroku 3, po zlúčení E2a – A30)".
- **A32 – jedno meno hľadania v celej knižnici.** [platí spolu s A38 v oddiele K: na Priečinkoch je odkaz len v režime filtra] Odkaz pod poľom na Priečinkoch aj nápoveda poľa na Fotkách a vo Viac
  znejú „Hľadať v celej knižnici". Odkaz ostáva na kľúči `switch_to_file_search` (text prepíše E2a, e2a-3 r. 13);
  E1a preň NEZAKLADÁ nový kľúč. Nápoveda poľa na Fotkách a vo Viac je nový kľúč v `strings_e1a.xml` s tým istým textom.
- **A33 – mazanie priečinkov cez ConfirmationDialog.** Potvrdenie mazania priečinkov je `ConfirmationDialog`
  s textom z DeletePolicy, rovnako ako pri súboroch. `ConfirmDeleteFolderDialog` a varovný riadok `delete_warning`
  („Chystáš sa vymazať…") sa pri mazaní priečinkov už nepoužijú; ak ich nič iné nevolá, trieda aj jej layout sa zmažú
  a `ConfirmDeleteFolderDialog(` pribudne do `DeletePatternTest` ako zakázané volanie. Prepis `delete_warning`
  vo `values-sk/strings_commons_sk.xml` ostáva (kľúč patrí knižnici).
- **A34 – Spracovanie knižnice počas behu.** [PREPÍSANÉ – platí znenie v oddiele K, toto NEZAPRACÚVAJ] Ťuk na riadok „Spracovanie knižnice" počas behu NEUKÁŽE dialóg štartu
  a otvorí rozpis podľa úloh – rovnako v Nastaveniach (E2a krok 2) aj vo Viac (E1a krok 3, A28).
- **A35 – núdzový režim hlavnej obrazovky.** Keď `bind()` kariet zlyhá (lišta skrytá, ostanú len Priečinky),
  ⋮ ukáže Nastavenia, O aplikácii a Sféru ako dnes. Viditeľnosť položiek ⋮ počíta čistá funkcia so vstupmi
  „karta", „núdzový režim" a „výber pre inú appku"; má test.
- **A36 – dočasné karty na Hľadať v kroku 1.** Dokumenty, Špeciálne fotky a Obľúbené ostávajú po kroku 1 dočasne
  na karte Hľadať (Obľúbené cez `itemClicked(FAVORITES)` ako dnes), krok 2 ich nahradí čipmi Zbierok. Dodatok r. 32
  „Po kroku 1" = „Hľadať → Obľúbené (dočasne)".

## B. Pohľad „úplnosť proti auditu" (kritik-uplnost-audit.md) – všetkých 11 nálezov PRIJATÝCH
- **uplnost-audit-1** (výber pre inú appku): e1a-1 b. 4 a b. 10 – vo výbere pre inú appku sa smú meniť len štyri
  položky `menu_main_intent.xml` (dnes stráž `if (!mIsThirdPartyIntent)`, MA:1427); ticker stavu vo výbere nebeží
  (MA:1277-1279); viaže a ukazuje sa len `FoldersTab`. Dvojice „Dočasne zobraziť skryté/vylúčené" majú podmienky
  ako dnes (MA:1447-1452).
- **uplnost-audit-2** [ZRUŠENÉ v H1] (horná lišta po prepnutí karty): e1a-1 b. 5 – pri prepnutí karty (`onPageSelected`) vráť hornú
  lištu do zobrazeného stavu (`toggleHideOnScroll`, MA:1464); ak sa to v Robolectricu nedá overiť → `not_verified`.
- **uplnost-audit-3** (DeletePolicy a albumy Obľúbené/Kôš): e2a-1 b. 1 – `CLEAR_FAVORITES` a `EMPTY_BIN` vznikajú
  LEN pri mazaní priečinka na Priečinkoch. Súbory v albume Obľúbené (MediaActivity s `FAVORITES`) sa mažú normálne
  (`TO_BIN`, pri vypnutom Koši `PERMANENT`); súbory v albume Kôš sú `PERMANENT`. Oba prípady majú riadok v
  `DeletePolicyTest`.
- **uplnost-audit-4** → rozhodnutie A31.
- **uplnost-audit-5** → rozhodnutie A36.
- **uplnost-audit-6**: e1a-3 b. 3 – rozšír `T/conventions/DeletePatternTest.kt`: MainActivity sa pýta DeletePolicy
  a `tempSkipRecycleBin` / `tempSkipDeleteConfirmation` sa nečítajú mimo `helpers/Config.kt`.
- **uplnost-audit-7**: e2a-3, oddiel Výsledok – pridaj tabuľku „bod audit.md C33–C48 → čo je po tebe".
- **uplnost-audit-8** → oprava A12.
- **uplnost-audit-9** [karta Spomienka je po A39 kompaktná – ikona ostáva vektorová]: e1a-1 b. 3 – emoji „🕰️" (`page_home.xml:101`) na karte Spomienka a „🧹" (`page_home.xml:52`)
  pri Podobné a duplikáty nahraď vektorovými ikonami.
- **uplnost-audit-10** [umiestnenie riadku Nastavenia určuje A40 v oddiele K – prvý riadok Viac]: e1a-1 b. 3, Viac – Nastavenia a O aplikácii sa správajú ako dnešné položky ⋮ (MA:1506-1507);
  „Čo je nové" ide cez `Destinations.App.changelog` → ChangelogActivity ako dnešný riadok Nastavení (SA:1591) –
  v ⋮ dnes nie je.
- **uplnost-audit-11**: e1a-1 b. 2, Detekt – zníž aj zložitosť `queryRecentPaths` (baseline `:63`) a pomenuj
  presunuté magické čísla.

## C. Pohľad „úplnosť vstupov" (kritik-uplnost-vstupy.md) – všetkých 12 nálezov PRIJATÝCH
- **uplnost-vstupy-1**: e1a-3 b. 4 – „PRÁVE JEDNO miesto" nahraď: „má práve to miesto (alebo tie miesta), ktoré mu
  dáva dodatok v e1a-1.md, stĺpec ‚Po kroku 2 / 3'. Vstupy, ktoré dodatok zámerne dáva na viac kariet (r. 1, 3, 4,
  11–12), majú v tabuľke riadok pre každú kartu. Žiadny iný vstup nesmie byť na dvoch miestach."
- **uplnost-vstupy-2** [konečné pravidlo čipu Sféry je v H2 a v A25 v oddiele K] → spresnenie A25 (čip Sféry je skratka); v e1a-2 oprav vetu „nikdy oboje" tak, aby platila
  len pre Obľúbené a Kôš.
- **uplnost-vstupy-3** [SPRESNENÉ v H2: riadok sa počíta pri každom `setupAdapter`, čipy závislé od zoznamu až po dokončenom behu `gotDirectories`]: e1a-2 b. 1 – viditeľnosť riadku čipov aj zoznam čipov sa počíta na JEDNOM mieste:
  v `setupAdapter` hneď po `dirsToShow` (MA:2481-2486). Čipy Obľúbené a Kôš sa menia až po poslednom `setupAdapter`
  jedného behu `gotDirectories` (bez blikania). Dymový test: vstup do podpriečinka riadok skryje, Späť vráti všetky čipy.
- **uplnost-vstupy-4** [ZMENENÉ podľa A38 v oddiele K: odkaz je vidno len pri vypnutom nastavení a NEPRÁZDNOM texte; testy r. 1 a r. 2 podľa A38]: e1a-1 Testy – NavigationMap dostane riadky r. 1 (pole v hornej lište) a r. 2 (odkaz pod
  poľom) a dymový test: odkaz je na Priečinkoch viditeľný pri prázdnom texte, spustí SearchActivity, vo výbere pre
  inú appku je skrytý.
- **uplnost-vstupy-5**: e1a-1 b. 11 – `tryLoadGallery` (MA:1231-1234, 1592-1615) ostáva v `MainActivity.onResume`
  na KAŽDEJ karte (predvolený priečinok, presmerovanie `config.showAll`, `checkOTGPath`, `checkDefaultSpamFolders`).
  Testy: studený štart so `start_tab = PHOTOS` + predvolený priečinok; to isté so `showAll`.
- **uplnost-vstupy-6**: e1a-1 Testy – statický test: volania z b. 11 (`blockIfNewerData`, `checkRecycleBinItems`,
  `removeTempFolder`, `FamilyAutoSync.onAppStarted/onAppResumed`, `DataSafetyUi.onAppStarted/onResume`,
  `checkWhatsNewDialog`, `checkForAppUpdate`, `startAutoOnce`, `OcrCleanup.runIfNeeded`, `maybeShowIntro`,
  `checkPcMarkedDeletions`, `autoScanIfStale`) sú v MainActivity a NIE sú v `activities/main/*Tab.kt`.
- **uplnost-vstupy-7** [doplnené v oddiele I, pouzivatel-5: rovnaké texty ako spodná lišta]: e1a-1 b. 7 – Nastavenia `start_tab` aj ČÍTAJÚ (ak chýba: `migrateStartPage(start_page)`
  a zapíš). Čítanie úvodnej karty je jedna spoločná funkcia (napr. v `MainTab`), ktorú volá MainActivity aj
  Nastavenia. Test: po voľbe „Viac" Nastavenia ukážu „Viac".
- **uplnost-vstupy-8** → pozri uplnost-audit-1 (podmienky dvojíc ako dnes; výber pre inú appku).
- **uplnost-vstupy-9** → rozhodnutie A35.
- **uplnost-vstupy-10**: e1a-1 b. 2 – `visibilityChanged()` zavolaj aj tam, kde MainActivity sama ukončí dočasné
  zobrazenie skrytých (Handler v `onStop`, MA:1309-1315); udalosť obchádza brzdy.
- **uplnost-vstupy-11** [časť o riadku „Zastavenie" OPRAVENÁ v H2: starý riadok ostáva ako stráž oznámenia, nový riadok PRIBUDNE] : riadky máp – e1a-3 prepíše riadok FunctionMap „Zastavenie" na Viac → Zastaviť
  (`TASK_STOP` z `MoreTab`, statická kontrola sa obráti); e1a-2 pridá riadok NavigationMap pre čip Sféry
  (MediaActivity s cestou `Pictures/Sfera`); e2a-2 pridá riadok FunctionMap pre „Kopírovať adresu".
- **uplnost-vstupy-12** [názov riadku ZMENENÝ v oddiele I, pouzivatel-14: „Exportovať nastavenia"]: e1a-3 tabuľka Viac – „Export a import nastavení → `settings_export_holder`
  (`settings_import_holder` je hneď pod ním, viditeľný po posune)".

## D. Pohľad „rozpory a súbeh línií" (kritik-rozpory-subeh.md) – všetkých 14 nálezov PRIJATÝCH
- **rozpory-subeh-1**: e1a-1 b. 2 – farby kariet ostávajú volané z MainActivity (karta dá svoj koreň, MainActivity
  v `onResume` volá `updateTextColors(root)` pre každú kartu); po zlúčení musí MainActivity prejsť
  `ActivityPatternTest` bez výnimky. e1a-3 „Najprv" – po zlúčení sa na kód E1a prvýkrát uplatnia statické testy
  z E2a (`ActivityPatternTest`, rozšírené `DialogPatternTest` a `SlovakTextsTest` aj nad `strings_e1a.xml`,
  `DeletePatternTest`); ak zlyhajú, oprav kód alebo text E1a v commite zlúčenia – patrí to k zadaniu; zoznamy
  výnimiek nepredlžuj.
- **rozpory-subeh-2** = uplnost-vstupy-1.
- **rozpory-subeh-3** → rozhodnutie A32 (E1a nemení text odkazu a nezakladá kľúč; na jej vetve odkaz ešte znie po
  starom – na snímkach to nie je chyba; v zozname zmien použi budúci názov).
- **rozpory-subeh-4** [SPRESNENÉ v H3: riadky r. 11–14 kontrolujú prepínače cez `Config` a E2a ich NEPREPISUJE]: e2a-1 „NESIAHAJ" – vetu o FunctionMap nahraď: „V `T/ui/FunctionMap.kt` smieš meniť OČAKÁVANÝ
  ÚČINOK každého riadku, ktorého účinok tvoja línia mení (riadky Nastavení, mazanie priečinkov, ‚Dočasne zobraziť
  skryté/vylúčené'), a pridať riadky pre nové vstupy (napr. ‚Kopírovať adresu'). Vstup (id, miesto) riadkov hlavnej
  obrazovky nemeň, ten prepíše E1a." e1a-1 Testy – tvar riadkov FunctionMap (dátovú triedu, stĺpce) nemeň; nové
  stĺpce len s predvolenou hodnotou, aby sa zlúčenie s E2a dalo vyriešiť mechanicky. To isté platí pre NavigationMap.
- **rozpory-subeh-5**: e2a-1 b. 5 – držiak dočasných prepínačov je statický stav procesu a v Robolectricu prežíva
  medzi testami: v `T/ui/SmokeEnv.setUp` ho vynuluj (tou istou funkciou ako test „nový proces").
- **rozpory-subeh-6** [A34 je PREPÍSANÉ v oddiele K – testy podľa neho] → rozhodnutie A34; e2a-2 b. 2 – zahrň do `IndexStartFlowTest` alebo dymového testu.
- **rozpory-subeh-7**: e2a-2 b. 1 – nad verejným vstupom `IndexStartFlow` KDoc s príkladom volania pre tri druhy
  štartu (všetko, jedna úloha `TASK_PHASH`, chýba len model). e2a-1 b. 1 – DeletePolicy bude volať aj
  `MainActivity.deleteFolders` (zapojí E1a v kroku 3), ktorá má len zoznam skutočných priečinkov po filtri
  v DirectoryAdapter: rozhodnutie Kôš/natrvalo musí ísť zavolať aj len s počtom skutočných priečinkov
  a `useRecycleBin`, bez objektov `Directory`; opíš v KDoc. e1a-3 b. 3 – pozri uplnost-audit-6.
- **rozpory-subeh-8**: e2a-1 b. 6 – dymový test mazania priečinka nesmie používať `MainPagesAdapter.PAGE_*`,
  `nav_*` ani id stránok Domov, Posledné a Preskúmať (dnes ich používa vzorový `MainScreenSmokeTest.kt:69`);
  spoľahni sa na predvolenú úvodnú stránku Priečinky a `R.id.directories_grid`. e1a-3 „Najprv" – do zoznamu
  pridaj nové dymové testy E2a, ktoré spúšťajú MainActivity.
- **rozpory-subeh-9** → oprava A12; e1a-1 Podklady b. 3 – odkazy „e1a-2 b. …" v audit.md kap. 3 a 6.3 sú staré
  číslovanie; zapojenie IndexStartFlow je krok 3.
- **rozpory-subeh-10**: e1a-3 Podklady – čísla riadkov `SA:` a `MA:` sú zo stromu 796bd5fdc; po krokoch 1–2 a po
  zlúčení E2a nesedia, kód hľadaj podľa mena funkcie. To isté (jednou vetou) do SPOLOCNE.md, kde dnes stojí
  „čísla riadkov sedia" – po zlúčení E0′ to už neplatí presne.
- **rozpory-subeh-11** → rozhodnutie A32.
- **rozpory-subeh-12**: SPOLOCNE pravidlo 9 – spresni: „Prepis textu z commons (rovnaký kľúč) patrí do
  `values-sk/strings_commons_sk.xml`. Do `values/` ho pridaj len vtedy, keď appka ten kľúč vo `values/` už má.
  Inak ostáva anglický text knižnice."
- **rozpory-subeh-13** → rozhodnutie A33.
- **rozpory-subeh-14**: e2a-1 Overenie – pridaj `:app:testFossDebugUnitTest -Pui --tests 'org.fossify.gallery.ui.*'`
  (režim skúšobnej kópie). e1a-1 Overenie – „cielené unit testy" nahraď: celý balík
  `org.fossify.gallery.conventions.*`, `MainTabTest`, nové testy čistých funkcií a `:app:lintFossDebug`.

## E. Doplnenia vedúceho mimo nálezov
- Do kontextu línií (zadania e2a-1, e1a-1 „Podklady"): Destinations má po E0′ vnorené objekty
  `Destinations.Tools` (`sphereCapture`, `pcCamera`, `pairing`) a `Destinations.App` (`settings`, `changelog`,
  `openAbout(activity)`); `Destinations.similar(context, tab: Int? = null)`; `T/ui/NavigationMap.kt` má pri
  `Trigger.Handler` povinné `callSites` (funkcia + úryvky kódu), ktoré stráži
  `conventions/NavigationMapStaticTest` – keď obsluhu presunieš, uprav aj `callSites`. Dymové testy siahajú
  reflexiou na súkromné členy MainActivity (`itemClicked`, `openRecentPhoto`, `homeClipModelMissing`) – po presune
  ich prepíš na nové miesto, nie zmaž.

## F. Pohľad „fakty proti kódu" (kritik-fakty-kod.md) – všetkých 17 nálezov PRIJATÝCH
Oba nálezy P1 vedúci overil v kóde (`rel-0.69`: `MainActivity.kt:230` `mOpenedSubfolders = arrayListOf("")`;
`MainActivity.kt:1712-1720` vylúčené idú cez `handleExcludedFolderPasswordProtection`, skryté v albume
`MediaActivity.kt:872` cez `handleHiddenFolderPasswordProtection`).
- **fakty-kod-1 (P1)**: e1a-2 b. 1 – „vnorený v podpriečinkoch" = `config.groupDirectSubfolders &&
  mCurrentPathPrefix.isNotEmpty()` (rovnaká podmienka ako pri Späť, MA:1352-1354). `mOpenedSubfolders` obsahuje vždy
  aspoň koreň "" – jeho neprázdnosť vnorenie NEznamená. Unit test čipov: `groupDirectSubfolders = true` na
  najvyššej úrovni → riadok je viditeľný.
- **fakty-kod-2 (P1)**: e2a-2 b. 4 – dvojica `temporarily_show_excluded` / `stop_showing_excluded` v albume ide
  podľa vzoru VYLÚČENÝCH z hlavnej obrazovky, NIE skrytých: zapnutie cez `handleExcludedFolderPasswordProtection`
  (MA:1716-1724), bez `GrantAllFilesDialog`; viditeľnosť ako MA:1451-1452; obnova obsahu ako
  `toggleTemporarilyShowHidden` v albume (MedA:879-884). Dymový test: pri zapnutom hesle pre vylúčené položky ťuk
  na položku NEPREPNE `temporarilyShowExcluded` bez hesla. Zamknuté priečinky ostávajú nedostupné bez odomknutia.
- **fakty-kod-3 (P2)**: e1a-2 b. 1 – `layout_below` mriežky nastavuje aj kód: `setupLayoutManager` (MA:1838-1839)
  pridáva pravidlo BELOW `directories_switch_searching`, `setupGridLayoutManager` / `setupListLayoutManager`
  (MA:1846-1857, 1866-1869) menia celé LayoutParams. Zmeň pravidlo v kóde AJ v XML na id riadku Zbierok (alebo oba
  nechaj na odkaze a riadok vlož do spoločného kontajnera pod odkazom); over pri mriežke aj zozname. Dymový test:
  horná hrana mriežky (`directoriesRefreshLayout`) je pod spodnou hranou riadku Zbierok.
- **fakty-kod-4 (P2)**: e2a-2 b. 1 – do vstupov IndexStartFlow patrí profil spracovania
  (`ProcessingPolicy.profileOf(config.processingProfile)`). Pri ľahkom profile „všetko" nikdy nehovorí o modeli ani
  veľkosti (CLIP nebeží, IS:239), ponúka len „Spustiť" / „Zrušiť" a text vymenúva len to, čo ľahký profil naozaj
  robí (tváre a miesta, `ProcessingPolicy.kt:36, 56`). `IndexStartFlowTest` dostane os profil (ľahký / plný).
- **fakty-kod-5**: e2a-2 b. 2 – `SA:1622`: cez IndexStartFlow ako jedna úloha `TASK_CLIP`; dnešné
  `confirmClipDownloadOnMetered` nahradí ten istý jeden dialóg. `SA:1672`: cez IndexStartFlow ide LEN vetva „model
  chýba" (`!ClipMlModels.present`, `TASK_CLIP_ML`, veľkosť `a3_clip_size_ml`); prepnutie voľby pri stiahnutom
  modeli a zastavenie ostávajú bez dialógu.
- **fakty-kod-6**: správanie ostáva (A5): zapnutie „Rozpoznávania textu automaticky" hneď spustí ručné OCR celej
  knižnice (SA:1311-1313, IS:200) bez potvrdenia – je to výslovná voľba a beh je vidno v oznámení. e2a-2 „Čo uvidí
  používateľ" a zoznam zmien preto hovoria len o riadkoch, ktoré naozaj potvrdzujú; vo výsledku ich vymenuj.
- **fakty-kod-7**: e2a-1 b. 1 a b. 4 – k vstupom DeletePolicy pridaj „počet zamknutých vo výbere". V textoch je N
  počet SKUTOČNE mazaných (nezamknutých) priečinkov; ak sa zamknuté vynechajú, pridaj vetu „Zamknuté priečinky sa
  vynechajú." Počet položiek pri jednom priečinku je počet priamo v ňom (bez podpriečinkov); ak ho spoľahlivo
  nevieš, vynechaj ho. Pri Obľúbených NEPÍŠ počet („Zrušiť označenie Obľúbené pri všetkých fotkách a videách?
  Súbory ostanú na mieste.") – `clearFavorites` ruší aj označenia, ktoré virtuálny priečinok neráta
  (DA:718-723). Pri priečinkoch nepíš „všetky" – maže sa obsah podľa Filtra médií (MA:1770-1784).
- **fakty-kod-8**: e2a-1 b. 2 – rozhodnutie robí MediaAdapter podľa DeletePolicy a odovzdá ho parametrom
  `skipRecycleBin` (`PERMANENT` → `true`); `MediaActivity.tryDeleteFiles` (MedA:1149-1184) ani
  `SearchActivity.tryDeleteFiles` (:375-397) netreba meniť. b. 6 – zo zoznamu súborov, ktoré sa musia pýtať
  DeletePolicy, vypusť SearchActivity (ostáva MediaAdapter, ViewPagerActivity, PhotoPathsAdapter, DirectoryAdapter).
  A23: v hľadaní sa veta o prázdnom priečinku neukazuje (SearchActivity prázdny priečinok nemaže).
- **fakty-kod-9**: e2a-1 b. 3 – odstráň aj mŕtve čítanie a nulovanie `tempSkip*` v `MediaActivity.kt:312-316,
  326-328` (nulovanie `temporarilyShowHidden` tam ostáva). b. 5 – „len pri…" nahraď úplným zoznamom: MainActivity
  `:282-286, 1306-1328`, MediaActivity `:312-316, 326`, ViewPagerActivity `:291` a zápis `true` vo
  `ViewPagerActivity.kt:595`; všetky idú cez tie isté vlastnosti Config.
- **fakty-kod-10** [ZRUŠENÉ v H4/H5 – príznak „kto zapol" sa nezavádza, platí zjednodušenie z H5]: e2a-2 b. 4 – nulovanie vylúčených pri odchode z albumu len vtedy, keď ich zapol TENTO album
  (vlastný príznak aktivity). Prepínač zapnutý na hlavnej obrazovke album nesmie vypnúť (dnes ho nuluje len
  MainActivity, MA:1306-1328).
- **fakty-kod-11** [SPRESNENÉ v H4: text nesmie sľubovať automatické doplnenie, kým to nie je overené v `ClipModelPolicy.autoClip`]: e2a-2 b. 1 – po voľbe „Spustiť bez hľadania predmetov" služba dnes zapíše chybu
  `a3_clip_metered_skipped` (IS:250) a riadok stavu ju ukáže. Text voľby a dialógu s tým musí počítať (povedať, že
  hľadanie predmetov sa doplní po stiahnutí modelu na Wi-Fi alebo po potvrdení v Nastaveniach). Službu nemeň; ak to
  textom pravdivo nejde, napíš to do výsledku. (Zápis do zásobníka vedúceho: po vedomej voľbe to nemá vyzerať ako
  chyba – 0.69.1.)
- **fakty-kod-12** [NAHRADENÉ konečným pravidlom v H2 – `isLocked` berie cestu súboru, čip Sféry sa riadi plochým zoznamom]: e1a-2 b. 1 – rozhoduj zo zoznamu najvyššej úrovne, ktorý `setupAdapter` (MA:2472-2531) odovzdá
  adaptéru pri prázdnom `mCurrentPathPrefix` a prázdnom texte filtra (`dirsToShow`). Sféry: „nie je zamknutý ani
  on, ani jeho predok (`Visibility.isLocked(cesta)`, `helpers/Visibility.kt:33`)".
- **fakty-kod-13** → rozhodnutie A31 (bez čísla).
- **fakty-kod-14** [OPRAVENÉ v H4: len `MA:548` a `MA:1062`]: e1a-1 b. 2, Detekt – „každý riadok dlhší ako 120 znakov v presúvanom kóde vrátane komentárov
  (dnes napr. MA:548, 706, 1062, 1131) zalom".
- **fakty-kod-15** = uplnost-audit-10.
- **fakty-kod-16**: e1a-3 b. 3 – aj hlášku pri jednom priečinku (MA:1742-1752, dnes vždy „Odstraňuje sa priečinok")
  ber z toho istého rozhodnutia DeletePolicy: pri Koši nový text v `strings_e1a.xml` („Fotky a videá z priečinka
  „%s" sa presúvajú do Koša"), pri natrvalo dnešný `deleting_folder`.
- **fakty-kod-17**: e2a-1 b. 3 – „Vlastnosť `skipDeleteConfirmation` je v knižnici commons (`BaseConfig`), v appke
  sa nemení. Ostáva kvôli exportu a importu nastavení (SA:2146, 2292), mazanie ju už nečíta."

## G. Pohľad „riziká a železné pravidlá" (kritik-rizika-pravidla.md) – všetkých 13 nálezov PRIJATÝCH
- **rizika-pravidla-1 (P1)** = fakty-kod-2 (heslo pre VYLÚČENÉ, nie vzor skrytých). Test: pri
  `isExcludedPasswordProtectionOn = true` sa bez zadania hesla príznak nezapne. Vypnutie je bez hesla.
- **rizika-pravidla-2** [NAHRADENÉ v H5 – pole „kto príznak zapol" sa RUŠÍ, toto znenie NEZAPRACÚVAJ] (spolu s fakty-kod-10): e2a-2 b. 4 – album si pamätá, či `temporarilyShowExcluded` zapol
  SÁM (pole aktivity, uložené aj v `onSaveInstanceState`). Pri `onDestroy` (mimo `isChangingConfigurations`) a pri
  oneskorenom nulovaní po `onStop` (MedA:312) nuluje vylúčené LEN vtedy, keď ich zapol album; príznak zapnutý na
  Priečinkoch nechá. Čistá funkcia „má album pri odchode nulovať" + test: album zapol → nuluje; zapla hlavná
  obrazovka → nenuluje; otočenie → nenuluje.
- **rizika-pravidla-3**: e2a-2 b. 4 – (a) dvojicu položiek ukazuj LEN v režime „Zobraziť obsah všetkých priečinkov"
  (`mShowAll`); v bežnom albume vylúčenie nemá účinok (`MediaFetcher.kt:104` sa číta len v `getFoldersToScan`)
  a položka by klamala. (b) [A37 je ZRUŠENÉ v H5 – časť (b) NEZAPRACÚVAJ] **A37:** zoznam priečinkov režimu „Zobraziť všetko" v `GetMediaAsynctask.kt:41` vyraď
  zamknuté podľa spoločného pravidla – zamknutý je priečinok aj vtedy, keď je zamknutý jeho predok
  (`Visibility(context).isLocked(cesta)`, `helpers/Visibility.kt:33`), nie len presná zhoda `isFolderProtected`.
  Platí s prepínačom aj bez neho. Test: zamknutý `A`, vylúčený `A/B` s fotkou, zapnutý príznak → fotka z `A/B`
  v „Zobraziť všetko" nie je; a to isté bez príznaku pre nevylúčený `A/C`. Do zoznamu zmien: „V režime ‚Zobraziť
  obsah všetkých priečinkov' sa už neukážu fotky z podpriečinkov zamknutého priečinka."
  (Zásobník vedúceho: dlaždica podpriečinka zamknutého priečinka v mriežke Priečinkov sa dá otvoriť bez PIN –
  správanie zdedené z Fossify, rieši sa samostatne po 0.69.0.)
- **rizika-pravidla-4**: e2a-2 b. 1 – „Spustiť" na Wi-Fi posiela pri `TASK_ALL` VŽDY `allowMetered = false` (aj
  v Nastaveniach; dnes `SA:1440` posiela `true`). Služba sa na sieť pýta až pri štarte úlohy hľadania predmetov
  (IS:657-663), čo môže byť o hodiny neskôr – súhlas so sťahovaním cez mobilné dáta smie dať LEN tlačidlo
  „Stiahnuť a spustiť", ktoré sa ukáže na mobilných dátach. `IndexStartFlowTest` uvedie pre KAŽDÝ riadok tabuľky
  očakávané `allowMetered`. Dymový test s meranou sieťou (ShadowConnectivityManager / ShadowNetworkCapabilities),
  ak sa dá: „Spustiť bez hľadania predmetov" → `EXTRA_ALLOW_METERED = false`, „Stiahnuť a spustiť" → `true`,
  Wi-Fi → `false`; ak sa nedá → `not_verified`.
- **rizika-pravidla-5** = fakty-kod-4; pri ľahkom profile „všetko" posiela `allowMetered = false`.
- **rizika-pravidla-6** (spolu s fakty-kod-7): e2a-1 b. 4 – texty potvrdenia priečinkov sú BEZ počtu položiek
  a opisujú to, čo `MainActivity.deleteFolders` naozaj urobí (MA:1769-1784: len fotky a videá PRIAMO v priečinku,
  podľa Filtra médií): „Fotky a videá priamo v priečinku „X" pôjdu do Koša." / pri viacerých „Fotky a videá priamo
  v N priečinkoch pôjdu do Koša." (N = nezamknuté skutočné priečinky); pri vypnutom Koši „…sa vymažú natrvalo.".
  Vetu „Podpriečinky ostanú." pridaj len vtedy, keď priečinok podľa údajov mriežky podpriečinky má
  (`subfoldersCount`), inak ju vynechaj. Číslo z mriežky (`subfoldersMediaCount`, DA:917) NEPOUŽÍVAJ. Ak sú vo
  výbere zamknuté priečinky, pridaj „Zamknuté priečinky sa vynechajú." Čistá funkcia „ktoré cesty sa zmažú a čo sa
  vynechá" vracia aj počet vynechaných zamknutých; test pokryje zoskupený priečinok aj zamknutý vo výbere.
- **rizika-pravidla-7**: e1a-1 b. 2 – držiak si ku každej cache (Fotky, Spomienka, počty) zapamätá hodnotu
  `config.shouldShowHidden`, s ktorou vznikla. V `onShown` a v `onResume` karty ju porovná s aktuálnou a pri rozdiele
  cache zneplatní BEZ ohľadu na brzdu – pokryje aj automatické vypnutie dočasne skrytých (MA:1309-1315,
  VPA:290-291, MedA:313-317). Test (čistá funkcia „je cache platná"): cache vznikla so skrytými, príznak je teraz
  vypnutý → neplatná aj 1 s po výpočte. Výslovné `visibilityChanged()` z prepínača ostáva (okamžitá obnova).
  **Doplnenie vedúceho:** `refreshItems()` (DirectoryOperationsListener v MainActivity, MA:2727 – volá ho
  DirectoryAdapter po skrytí, vylúčení, zamknutí, odomknutí, premenovaní a zmazaní priečinka) označí cache Fotiek
  a Spomienky za neplatné rovnako ako `visibilityChanged()` – po zamknutí priečinka na Priečinkoch nesmú jeho fotky
  ostať na karte Fotky ani v karte Spomienka do vypršania brzdy. Dymový alebo unit test na túto väzbu.
- **rizika-pravidla-8** [zoznam OPRAVENÝ v H5 – bez `SearchActivity`]: e2a-3 b. 1 – príklad nahraď: „(napr. `deletion_confirmation` už nepoužívajú
  `MediaAdapter`, `ViewPagerActivity`, `PhotoPathsAdapter`, `DirectoryAdapter` a `SearchActivity`; jediné povolené
  použitie ostáva `K/sync/PcMarkedPrompt.kt:135`, ktorý sa mení až v 0.69.1 – zapíš ho do výsledku ako známu
  výnimku)".
- **rizika-pravidla-9** [body (1)–(3) NAHRADENÉ v H5]: e2a-1 b. 6 – (1) dymové testy mazania v albume, prehliadači a na Priečinkoch pusti
  s `config.skipDeleteConfirmation = true` a s uloženými prefs `temp_skip_delete_confirmation = true`,
  `temp_skip_recycle_bin = true` (skutočné mená kľúčov ber z Constants); očakávanie: potvrdenie sa ukáže a súbor po
  potvrdení skončí v Koši, nie natrvalo. (2) `DeletePatternTest` navyše zakáže v `MediaAdapter`,
  `ViewPagerActivity` a `DirectoryAdapter` čítanie `skipDeleteConfirmation` a stráži, že `DirectoryAdapter` volá
  `tryEmptyRecycleBin(` a `clearFavorites(` len vo vetvách `EMPTY_BIN` / `CLEAR_FAVORITES` (nie v slučke cez
  výber) – spôsobom, aký vieš spoľahlivo napísať. (3) Dymový test N1, ak sa dá v Robolectricu: Kôš s položkou +
  bežný priečinok vybrané spolu → „Zmazať" → potvrdiť → Kôš NIE JE vysypaný (položka v ňom ostala); ak sa nedá,
  `not_verified` + unit test čistej funkcie.
- **rizika-pravidla-10** [NAHRADENÉ konečným pravidlom v H2] (spolu s fakty-kod-12): e1a-2 b. 1, čip Sféry – ukáže sa len keď priečinok prejde
  spoločným filtrom: `Visibility(ctx).isVisible`/viditeľný priečinok A `!isLocked(cesta)` (zámok sa počíta aj od
  predka). Test čistej funkcie čipov: „zamknutý predok `Pictures` → čip Sféry chýba".
- **rizika-pravidla-11** = fakty-kod-7 (c): text „Zrušiť označenie Obľúbené pri všetkých fotkách a videách? Súbory
  ostanú na mieste." (bez čísla).
- **rizika-pravidla-12** = fakty-kod-5.
- **rizika-pravidla-13** → rozhodnutie A31.

## H. Zmeny po overení nálezov (druhé kolo zapracovania)
**Poradie platnosti:** K > I, J > H1–H5 > A–G. Kde novší oddiel hovorí inak než starší, platí novší; pri starších
odrážkach je to vyznačené hranatou zátvorkou hneď za číslom nálezu.
Každý nález overil druhý agent (`overenie-*.md`). Tento oddiel hovorí, čo sa oproti oddielom A–G MENÍ. Kde
overovateľ nález vyvrátil a vedúci s ním súhlasí, zapracované znenie sa ODSTRÁNI; kde vedúci na rozhodnutí trvá, je to
napísané aj s dôvodom. Znenia „final_edit" overovateľa ber ako návrh, platí tento oddiel.

### H1. Úplnosť proti auditu (overenie-uplnost-audit.md)
- **uplnost-audit-2 – ZRUŠENÉ.** `MySearchMenu.toggleHideOnScroll` je v použitej knižnici commons prázdna metóda
  a nikde nie sú `scrollFlags` – horná lišta sa pri posúvaní neskrýva, riziko neexistuje. Ak prvé kolo do e1a-1
  pridalo vetu o vrátení hornej lišty pri prepnutí karty, ODSTRÁŇ ju.
- **uplnost-audit-1 – spresnenie (P2).** e1a-1 b. 10: vo výbere pre inú appku sa volá `bind()` / `onShown()` /
  `onResume()` LEN karty Priečinky; Fotky, Hľadať a Viac sa nenastavujú ani nenačítavajú (dnes to strážia podmienky
  `mIsThirdPartyIntent` v MA:580, 677, 727, 766, 972). Ticker stavu z b. 11 v ňom nebeží (dnes MA:1278-1280) –
  do b. 11 za „beží pri resumed na každej karte" doplň „(okrem výberu pre inú appku, bod 10)". `prepareMenu()` smie
  v tomto režime meniť len štyri položky `menu_main_intent.xml` (ostatné tam nie sú a `findItem` vráti null; dnes
  stráž MA:1427). Čistá funkcia viditeľnosti ponuky má vstup „výber pre inú appku" a test.
- **uplnost-audit-3 – vedúci TRVÁ** (overovateľ: netreba, rieši to kontrolný zoznam audit-4 r. 2). Pri mazaní má
  byť pravidlo napísané priamo v bode 1 e2a-1, nie len v podklade: jedna veta a dva riadky testu.
- **uplnost-audit-4 – ostáva rozhodnutie A31** (bez čísla; zásah do SpecialActivity sa v 0.69.0 nerobí).
- **uplnost-audit-5 – doplnenie.** e1a-2 b. 2: z karty Hľadať zmaž dočasné karty Dokumenty, Špeciálne fotky
  A Obľúbené (ostávajú Ľudia a Miesta). Dodatok e1a-1 r. 32 „Po kroku 1": „Hľadať → Obľúbené (dočasne);
  v Priečinkoch aj virtuálny priečinok, keď ho mriežka ukazuje". Dočasná karta Obľúbené je bez čísla, ťuk =
  `itemClicked(FAVORITES)` ako dnešná dlaždica (MA:700-702), nie cez Destinations.
- **uplnost-audit-6 – vedúci TRVÁ, spresnené.** e1a-3 b. 3: po odstránení mŕtvych čítaní z MainActivity rozšír
  `DeletePatternTest`: (a) MainActivity patrí medzi súbory, ktoré sa pýtajú DeletePolicy; (b) `tempSkipRecycleBin`
  a `tempSkipDeleteConfirmation` sa v `app/src/main/kotlin` nevyskytujú mimo `helpers/Config.kt` a
  `helpers/Constants.kt`. Ak niekde ešte ostali (E2a ich má odstrániť aj z MediaActivity), odstráň ich – po zlúčení
  E2a to smieš.
- **uplnost-audit-7 – vedúci TRVÁ** (overovateľ: len pohodlie). Tabuľka „C33–C48 → kde je vyriešené alebo
  odložené" vo výsledku e2a-3 je kontrola úplnosti pre vedúceho, rovnako ako tabuľka C1–C32 v e1a-3.
- **uplnost-audit-9 – spresnenie miesta.** e1a-1 b. 3: vetu o emoji daj PRED zoznam kariet: „Emoji v presúvaných
  kartách (Preskúmať `page_explore.xml`, Domov `page_home.xml:52` „🧹" a `:101` „🕰️") nahraď vektorovými ikonami –
  platí pre Hľadať, kartu Spomienka na Fotkách aj riadok Podobné a duplikáty vo Viac."
- **uplnost-audit-10 – spresnenie.** Po E0′ je to `Destinations.App.changelog(context)` (vnorený objekt).
- **uplnost-audit-11 – doplnenie.** Baseline kryje pre `MainActivity.kt` aj `MagicNumber` 20, 30, 50, 100, 200,
  500, 3000, 3000L a 0.16f (`app/detekt-baseline.xml:626-635`) – každé číslo, ktoré sa presunie do súboru karty,
  pomenuj konštantou; zložitosť `queryRecentPaths` (baseline `:63`, ide do PhotosTab) zníž rozdelením.

### H2. Úplnosť vstupov (overenie-uplnost-vstupy.md) – 12 z 12 platí, tri spresnenia a jeden doplnený nález
- **uplnost-vstupy-2 a čip Sféry – KONEČNÉ PRAVIDLO** (nahrádza znenie v A25, fakty-kod-12 a rizika-pravidla-10;
  upravuje D3). Čip Sféry je skratka na priečinok `Pictures/Sfera` a riadi sa tým, čo karta Priečinky práve má na
  zobrazenie:
  1. priečinok je v PLOCHOM zozname priečinkov, ktorý Priečinky po dokončenom načítaní majú (zoznam pred
     zoskupením podpriečinkov, nie `dirsToShow` najvyššej úrovne) – pri zapnutom „Zoskupiť priame podpriečinky" je
     Sfera vnorená pod `Pictures` a čip sa má ukázať aj vtedy (práve tam je skratka najužitočnejšia);
  2. NIE JE zamknutý on ani žiadny jeho predok. Pozor na API: `Visibility.isLocked(path)` a `lockedFolderOf(path)`
     berú cestu SÚBORU (`VisibilityRules.kt:50-53` volá `parentOf`), s cestou priečinka by sám priečinok
     nepreverili. V kroku 2 použi `Visibility(ctx).isLocked(File(cesta, "x").path)` zabalené v JEDNEJ malej
     pomocnej funkcii s komentárom (volaj mimo hlavného vlákna – `Visibility` číta nastavenia); `config.isFolderProtected`
     nestačí (presná zhoda). Línia E2a do `helpers/Visibility.kt` nič nepridáva, takže konflikt nehrozí;
  3. nič sa kvôli čipu nezisťuje na disku a `Visibility.isVisible` sa nevolá (siaha na disk kvôli `.nomedia`).
  Vylúčené a skryté priečinky rieši už sám zoznam: v bežnom stave v ňom nie sú (D3 je tým splnené). Počas „Dočasne
  zobraziť vylúčené/skryté" ich zoznam obsahuje, mriežka ich ukazuje a čip sa smie ukázať tiež – používateľ si ich
  zobrazenie vyžiadal (a kde je heslo, zadal ho). Žiadna zvláštna podmienka na dočasné prepínače sa NEpridáva.
  Unit test čistej funkcie čipov: Sfera v zozname → čip; Sfera chýba → nič; zamknutá Sfera → nič; zamknutý predok
  `Pictures` → nič; zoskupovanie zapnuté a Sfera vnorená → čip.
  V e1a-2 „Čo uvidí používateľ": veta „nikdy oboje" platí len pre Obľúbené a Kôš (A25).
- **uplnost-vstupy-3 – spresnenie (kedy sa čo počíta).** (a) VIDITEĽNOSŤ celého riadku Zbierky (výber pre inú
  appku, otvorený filter, vnorenie v podpriečinku) sa počíta pri KAŽDOM `setupAdapter` – tak sa prejaví aj vstup
  do podpriečinka (`MA:2506-2509`) a Späť z neho (`MA:1364-1368`); `setupAdapter` sa volá aj z vlákna na pozadí
  (`MA:2241, 2279, 2357`), výsledok premietni cez `runOnUiThread`. (b) Čipy závislé od zoznamu (Obľúbené, Kôš,
  Sféry) sa prepočítajú LEN keď jeden beh `gotDirectories` dobehne – po `mDirs = dirs.clone()` (`MA:2406`, miesto
  dnešného `refreshHomeFolders`); medzi behmi ostávajú v poslednom stave a pred prvým dokončeným behom nie sú
  vidno. Prvé `setupAdapter` behu (`MA:2114`) totiž beží s uloženými priečinkami a Kôš sa pridáva až potom
  (`MA:2135-2152`) – čip Kôš by pri každom načítaní bliknul. `mIsGettingDirs` na to NEPOUŽÍVAJ (je `false` už od
  prvého riadku `gotDirectories`, `MA:2091`). Dokumenty a Špeciálne fotky sú vidno hneď. Dymové testy: pri
  `groupDirectSubfolders = true` je riadok na najvyššej úrovni vidno, po vstupe do podpriečinka zmizne a po Späť sa
  vráti so všetkými čipmi; počas načítania sa čip Kôš neukáže a nezmizne (Kôš s položkou, zobrazenie Koša
  v Priečinkoch zapnuté).
- **uplnost-vstupy-11 (a) – oprava dôvodu.** Statická kontrola riadku FunctionMap „Zastaviť spracovanie" z E0′
  NEzlyhá (stráži akciu notifikácie v IndexingService, ktorá sa nemení) – riadok len zastará. e1a-3: ten riadok
  nechaj ako stráž notifikácie (oprav jeho dôvod „na hlavnej obrazovke dnes nie je") a PRIDAJ nový riadok pre vstup
  Viac → Zastaviť spracovanie (vidno len počas behu, po potvrdení `IndexingService.start(ctx, TASK_STOP)`).
- **DOPLNENÉ-1 (P1)** = fakty-kod-1 (už v oddiele F): vnorenie = `config.groupDirectSubfolders &&
  mCurrentPathPrefix.isNotEmpty()`; dymový test je v predošlej odrážke.
- Ostatné nálezy (1, 4, 5, 6, 7, 8, 9, 10, 12) potvrdené v znení oddielu C; znenia overovateľa ber ako spresnenie
  miesta a čísel riadkov.

### H3. Rozpory a súbeh línií (overenie-rozpory-subeh.md) – 12 platí, 2 neplatia
- **rozpory-subeh-4 – hlavné tvrdenie NEPLATÍ**, rozhodnutie z oddielu D ostáva v zúženej podobe. Riadky
  FunctionMap r. 11–14 overujú dočasné prepínače cez `Config` (`it.config.temporarilyShowHidden`), nie cez uložené
  prefs – po presune držiaka do pamäte ostávajú platné a E2a ich NEPREPISUJE. Ak prvé kolo niekde napísalo, že ich
  E2a má kvôli presunu upraviť, odstráň to. Ostáva: E2a smie zmeniť očakávaný účinok riadku, ktorého správanie
  naozaj mení, a pridať riadky pre nové vstupy; E1a nemení tvar riadkov (nové stĺpce len s predvolenou hodnotou).
- **rozpory-subeh-6 – námietka je oprávnená → A34 sa PREPISUJE** (pozri A34 v oddiele K). V Nastaveniach dnes ťuk
  počas ČIASTOČNÉHO behu (napr. beží len rozpoznávanie textu) spustí zvyšné úlohy (`TASK_ALL` → `launch` →
  `canStart`, `IS:187-194, 408-410`); pôvodné A34 by túto možnosť odobralo.
- **rozpory-subeh-1** – stačí jedna veta v e1a-3 „Najprv" a krátka veta v e1a-1 b. 2 (znenie overovateľa).
- **rozpory-subeh-7** – časť o DeletePolicy je len KDoc + doplnenie MainActivity do `DeletePatternTest` v e1a-3.
- **rozpory-subeh-13** – platí A33.
- Ostatné potvrdené v znení oddielu D.

### H4. Fakty proti kódu (overenie-fakty-kod.md) – 16 platí, 1 neplatí
- **fakty-kod-10 – NEPLATÍ, rozhodnutie sa ZJEDNODUŠUJE** (spolu s rizika-pravidla-2, pozri H5): pole „kto príznak
  zapol" sa RUŠÍ.
- **fakty-kod-12 – oprava API**: pozri konečné pravidlo čipu Sféry v H2 (`isLocked` berie cestu súboru).
- **fakty-kod-11 – spresnenie.** Text voľby „Spustiť bez hľadania predmetov" NESMIE sľubovať, že sa hľadanie
  predmetov doplní samo (napr. „na Wi-Fi"), pokiaľ si to programátor neoverí v `ClipModelPolicy.autoClip` (vyžaduje
  `inUse`). Pravdivá a bezpečná formulácia: čo sa teraz spustí a kde sa dá hľadanie predmetov zapnúť neskôr
  (Nastavenia → Hľadanie predmetov). Po takejto voľbe služba zapíše `a3_clip_metered_skipped` ako chybu (`IS:250`,
  `:706-723`) – službu nemeň, do výsledku to zapíš ako známe riziko (zásobník 0.69.1).
- **fakty-kod-13** – ostáva rozhodnutie A31 (bez čísla). Úprava `saveSpecialCount`, ktorú navrhuje overovateľ, sa
  v 0.69.0 NEROBÍ (číslo sa nikde neukazuje); patrí k úlohe „správny počet Špeciálnych fotiek" v zásobníku.
- **fakty-kod-14 – oprava.** Dĺžka riadku sa ráta v ZNAKOCH: nad 120 sú v presúvanom kóde `MA:548` (komentár nad
  `setupExplorePage`, 124 znakov, dnes v baseline len pre MainActivity) a `MA:1062` (129). `MA:706` a `MA:1131`
  sú v poriadku – z textu ich vypusti. Zoznam nie je úplný, rozhoduje beh `:app:detekt`.
- **fakty-kod-16** – ostáva text vedúceho z oddielu F („Fotky a videá z priečinka „%s" sa presúvajú do Koša");
  `deleting_folder` neprepisuj (používa ho aj `removeTempFolder`). Drobnosť: prepis je vo
  `values-sk/strings_commons_sk.xml:48`.
- **fakty-kod-7 (c)** – ostáva text z oddielu G („Zrušiť označenie Obľúbené pri všetkých fotkách a videách?
  Súbory ostanú na mieste.").
- Ostatné (1–6, 8, 9, 15, 17) potvrdené v znení oddielu F; fakty-kod-6 bez alternatívy so `startAutoNow`.

### H5. Riziká a železné pravidlá (overenie-rizika-pravidla.md) – 13 z 13 platí, päť spresnení
- **rizika-pravidla-2 + 3 – ZJEDNODUŠENIE (nahrádza znenie v oddiele G).** Dvojica položiek „Dočasne zobraziť
  vylúčené" / „Ukončiť zobrazenie vylúčených" je v albume LEN v režime „Zobraziť obsah všetkých priečinkov"
  (`mShowAll`, `MedA:460`). V tom režime je album koreňom úlohy (hlavná obrazovka sa v `showAllMedia` ukončila,
  `MA:1669-1680`), preto stačí: príznak `temporarilyShowExcluded` pridať do podmienky aj do tela oneskoreného
  nulovania v `onStop` (`MedA:312-317`) a do nulovania v `onDestroy` vo vetve `config.showAll &&
  !isChangingConfigurations` (`MedA:326-329`). Pole „album zapol príznak sám", jeho ukladanie v
  `onSaveInstanceState` a čistá funkcia „má album pri odchode nulovať" sa RUŠIA – ak ich prvé alebo toto kolo do
  e2a-2 zapísalo, odstráň ich. Testy: po `finish()` albumu v režime „Zobraziť všetko" je
  `config.temporarilyShowExcluded == false`; otočenie obrazovky príznak nevynuluje; v bežnom albume položky nie sú.
- **A37 sa RUŠÍ** (overovateľ: zmena správania režimu „Zobraziť všetko" mimo rozsahu; vedúci súhlasí).
  `GetMediaAsynctask.kt:41` (`isFolderProtected`, presná zhoda) sa NEMENÍ ani neobchádza; do `helpers/Visibility.kt`
  sa nič nepridáva; veta do zoznamu zmien o podpriečinkoch zamknutého priečinka sa NEPÍŠE. Ostáva test: priečinok
  zamknutý a zároveň vylúčený sa ani po zapnutí položky v zozname na prehľadanie neobjaví. Dôvod: podpriečinky
  zamknutého priečinka sa dnes ukazujú rovnako v mriežke Priečinkov aj v tomto režime (zdedené z Fossify);
  sprísniť len jedno miesto by bolo nekonzistentné. Zásobník vedúceho (samostatná línia po 0.69.0, s vlastnou
  kontrolou): „zamknutý priečinok chráni aj svoje podpriečinky" – mriežka Priečinkov, režim „Zobraziť všetko",
  výber priečinka, widget.
- **rizika-pravidla-4 – spresnenie.** Platí oddiel G („Spustiť" pri `TASK_ALL` posiela vždy `allowMetered =
  false`, súhlas dáva len „Stiahnuť a spustiť"). Doplnenie: pri JEDNEJ úlohe a pri „chýba len model" služba
  `EXTRA_ALLOW_METERED` ignoruje a beží s `true` (`IS:198-200`) – IndexStartFlow to nemení, v teste to len zapíše;
  z toho plynie, že jedna úloha, ktorá potrebuje chýbajúci model, sa na mobilných dátach smie spustiť LEN po
  výslovnom „Stiahnuť a spustiť" (iná voľba než „Zrušiť" tam nie je). Dymový test so simulovanou mobilnou sieťou
  je nepovinný (ak to Robolectric nezvládne, `not_verified`).
- **rizika-pravidla-7 – spresnenie.** Držiak si pamätá `config.shouldShowHidden` (obsahuje trvalé aj dočasné
  zobrazenie skrytých) – znenie oddielu G ostáva vrátane doplnenia o `refreshItems()`.
- **rizika-pravidla-8 – oprava zoznamu.** `SearchActivity` kľúč `deletion_confirmation` nepoužíva; príklad
  v e2a-3 b. 1 znie: „(napr. `deletion_confirmation` už nepoužívajú `MediaAdapter`, `ViewPagerActivity`,
  `PhotoPathsAdapter` ani `DirectoryAdapter`; jediné povolené použitie ostáva `K/sync/PcMarkedPrompt.kt:135`,
  ktorý sa mení až v 0.69.1 (A7) – nemeň ho a zapíš ho do výsledku ako známu výnimku)".
- **rizika-pravidla-9 – spresnenie (nahrádza body (1)–(3) v oddiele G).** (1) Dymové testy mazania v albume, v
  prehliadači a na Priečinkoch bežia aj s `config.skipDeleteConfirmation = true`: potvrdenie sa musí ukázať a pred
  potvrdením sa nič nezmaže; uložené prefs `temp_skip_*` v dymovom teste netreba (stráži ich test Config z bodu 3).
  (2) `DeletePatternTest` zakáže v `MediaAdapter`, `ViewPagerActivity`, `PhotoPathsAdapter`, `DirectoryAdapter`
  a `SearchActivity` čítanie `skipDeleteConfirmation`, `tempSkipDeleteConfirmation` a `tempSkipRecycleBin`.
  Statickú stráž „`tryEmptyRecycleBin(` len vo vetve `EMPTY_BIN`" píš len ak ju vieš napísať spoľahlivo. (3) N1
  dymovým testom: „Kôš s položkou + bežný priečinok vybrané spolu → Zmazať → potvrdiť → Kôš sa nevysypal
  (`mediaDB.getDeletedMediaCount()` neklesol na 0)"; ak to Robolectric nedovolí (presun beží na vlákne na pozadí),
  `not_verified` a N1 stráži test čistej funkcie.
- **rizika-pravidla-11** – ostáva text z oddielu G + veta do zadania: akcia ruší označenie v celej databáze, aj pri
  fotkách, ktoré v zozname nevidno, preto text neuvádza počet.
- **rizika-pravidla-13** – ostáva A31 (číslo sa neukazuje; `saveSpecialCount` sa nemení).
- Ostatné (1, 5, 6, 10, 12) potvrdené; pri 10 platí konečné pravidlo čipu Sféry z H2.

## I. Pohľad „očami používateľa" (kritik-pouzivatel.md, overenie-pouzivatel.md) – rozhodnutia vedúceho
Overovateľ štyri nálezy (3, 4, 8, 10) označil za „kritiku rozhodnutia, nie chybu zadania". O rozhodnutiach rozhoduje
vedúci – nižšie je konečný stav. Znenia nových rozhodnutí A38–A41 sú v oddiele K.
- **pouzivatel-1 – PRIJATÉ → A40.** Riadok Nastavenia je PRVÝ riadok karty Viac (už od kroku 1). Sekcia Zálohy sa
  nepresúva.
- **pouzivatel-2 – PRIJATÉ → A40.** Odkazové riadky Viac majú jeden spoločný pravdivý popis; popisy Nastavení, ktoré
  sľubujú účinok ťuknutia, sa vo Viac nepoužijú. Šípky „›" sa NEPRIDÁVAJÚ (riadky vyzerajú ako riadky Nastavení).
- **pouzivatel-3 – PRIJATÉ, hoci overovateľ nález zamietol → A39** (mení A24, spresňuje D12 a A13). Hlavná karta
  nesmie natrvalo stratiť 1–2 riadky náhľadov kvôli vete, ktorá je dôležitá až na konci mriežky.
- **pouzivatel-4 – ROZHODNUTÉ INAK než navrhuje oponent aj overovateľ → A38** (nahrádza A21, mení OD-3): pole
  Hľadať na Priečinkoch sa správa ako dnes. Prenos napísaného textu (`EXTRA_QUERY`) sa v 0.69.0 NEROBÍ (E1a nesmie
  meniť SearchActivity; patrí k E4).
- **pouzivatel-5 – PRIJATÉ (P2).** e1a-1 b. 7: dialóg úvodnej karty (predvolená voľba) aj súhrn riadku
  (`updateStartPageSummary`) čítajú `start_tab` tou istou spoločnou funkciou ako MainActivity (pri chýbajúcom kľúči
  rovnaká migrácia). Voľby aj súhrn používajú TIE ISTÉ texty ako spodná lišta (Fotky, Priečinky, Hľadať, Viac);
  `nav_home`, `nav_recent`, `nav_explore` riadok už nepoužíva (kľúče nemaž, upracú sa neskôr). Test: po voľbe Viac
  súhrn ukáže „Viac" (nie „Domov"), po voľbe Hľadať „Hľadať" (nie „Preskúmať") a appka na tej karte štartuje.
- **pouzivatel-6 – PRIJATÉ → A34 v oddiele K** (rovnaké správanie riadku v Nastaveniach aj vo Viac, bez straty
  možnosti doplniť zvyšné úlohy). e1a-3 b. 1: podržanie riadku stavu vo Viac otvorí rozpis podľa úloh (ten istý
  spoločný pomocník), rovnako ako podržanie riadku v Nastaveniach.
- **pouzivatel-7 – PRIJATÉ v znení overovateľa → A41.**
- **pouzivatel-8 – A25 OSTÁVA** (Obľúbené a Kôš majú vždy vstup: buď priečinok v mriežke, alebo čip). Prijatá je len
  pravdivosť textov: e1a-2 „Čo uvidí používateľ" nesmie sľubovať päť čipov – napíš, že Dokumenty a Špeciálne fotky
  sú v riadku vždy, Obľúbené a Kôš len vtedy, keď nie sú v mriežke (napr. prázdny Kôš), a Sféry, keď priečinok
  Sfera existuje. Do zoznamu zmien (e1a-2/e1a-3 Výsledok): „Obľúbené a Kôš ostávajú ako priečinky v mriežke;
  v riadku Zbierky ich nájdeš vtedy, keď v mriežke nie sú (napr. prázdny Kôš)."
- **pouzivatel-9 – PRIJATÉ = A32** (nápoveda „Hľadať v celej knižnici" je vlastný kľúč v `strings_e1a.xml` a ostáva
  ním natrvalo; v kroku 3 sa na `switch_to_file_search` NEPREPÍNA).
- **pouzivatel-10 – čiastočne.** Názov riadku je „Sféra" (už je v zadaní). Popis je nový kľúč v `strings_e1a.xml`,
  krátky a pravdivý, napr. „Nasnímaj guľovú fotku (360°)"; `sfera_c_menu_capture` naň nepoužívaj. Odkaz zo snímania
  na hotové gule sa nerobí.
- **pouzivatel-11 – PRIJATÉ (časť o emoji)**: karta Spomienka má vektorovú ikonu namiesto „🕰️" – je súčasťou A39.
  Spoločný layout riadkov pre Hľadať a Viac sa nerobí.
- **pouzivatel-12 – PRIJATÉ okrem vety o prepínači** (ten podľa A38 nezaniká). e1a-3 „Výsledok – changelog" musí
  povedať aj: Posledné sa volajú Fotky a sú v lište prvé zľava, na tretej pozícii je teraz Hľadať; kto mal ako
  úvodnú obrazovku Domov alebo Preskúmať, otvorí sa mu karta Hľadať (zmeniť sa dá v Nastaveniach, riadok úvodnej
  obrazovky – použi jeho presný názov); karta „Na upratanie" sa volá „Podobné a duplikáty" a je na karte Viac;
  Nastavenia sú na karte Viac hneď navrchu (A40); veta o Obľúbených a Koši z pouzivatel-8.
- **pouzivatel-13 – PRIJATÉ.** e2a-2 b. 3: „Kopírovať adresu" je vidno len keď server beží a má adresu
  (`HttpSyncService.isRunning && HttpSyncService.shareUrl() != null`); viditeľnosť sa obnovuje spolu so súhrnom
  riadku (`updatePcServerSummary`). Dymový test: pri vypnutom serveri „Kopírovať adresu" nie je vidno.
- **pouzivatel-14 – PRIJATÉ.** e1a-3 b. 1, sekcia Zálohy: riadok sa volá „Exportovať nastavenia" (názov z kľúča
  commons `export_settings`) → Nastavenia → `settings_export_holder` („Importovať nastavenia",
  `settings_import_holder`, je hneď pod ním a po posune ho musí byť vidno; OD-7).
- **DOPLNENÉ-1 (overovateľ)** – veta „nikdy oboje" neplatí pre Sféry: vyriešené v H2 (A25).

## J. Odpovede na otázky redaktorov z prvého kola
- **A16 vs. A31:** v `rozhodnutia-ui.md` uprav aj riadok A16 – za vetu o Špeciálnych fotkách doplň „V 0.69.0 sú
  bez čísla (A31)."
- **Podľa čoho sa pozná „beh spracovania" (A34, bodka na Viac, riadok Zastaviť):** JEDNA spoločná funkcia
  „spracovanie beží" = `IndexingService.liveProgress.isNotEmpty() || IndexingService.runningTasks().isNotEmpty()`
  (`IS:1015`, `IS:1091`; službu nemeň). Založí ju E2a v kroku 2 pri `IndexStartFlow` (Android časť; čistá časť
  dostane hotový boolean) a použije ju v Nastaveniach. E1a ju v kroku 3 použije pre riadok stavu, riadok „Zastaviť
  spracovanie" aj bodku na Viac; v krokoch 1–2 ostáva bodka na `liveProgress` ako dnes (`scheduleHomeStatusTick`, `MA:1277-1295`).
- **Čip Sféry pri zoskupených podpriečinkoch:** nie je to zámer – platí konečné pravidlo v H2 (plochý zoznam).
- **A31 a zoznam zmien:** zmiznutie čísla pri Špeciálnych fotkách do zoznamu zmien NEPÍŠ; uveď ho len vo výsledku
  kroku (zoznam zámerných zmien správania).
- **e1a-3 b. 3 „Rozhodnutie Kôš/natrvalo sa nesmie zmeniť":** súhlas, znenie ostáva.
- **Miesto statického testu pre volania životného cyklu (uplnost-vstupy-6):** oboje je v poriadku – riadky
  `Trigger.Static` s `inFunction` vo FunctionMap (vzor „r. 62", „X12") pre „je v MainActivity" a krátky test
  v `T/conventions/` pre „nie je v `activities/main/*Tab.kt`".

## K. Nové a zmenené rozhodnutia po overení (zapíš do rozhodnutia-ui.md; kde menia skorší riadok, uprav ho)
- **A25 – konečné znenie.** „Jedno miesto" platí pre Obľúbené a Kôš: buď priečinok v mriežke, alebo čip, nikdy
  oboje; čip sa ukáže, keď priečinok v mriežke nie je (aj prázdne Obľúbené a prázdny Kôš; Kôš len pri zapnutom
  Koši). Čip Sféry je výslovná výnimka – skratka na priečinok `Pictures/Sfera`, ktorý v mriežke ostáva; ukáže sa,
  keď je ten priečinok v plochom zozname priečinkov, ktorý Priečinky po dokončenom načítaní majú (aj keď je pri
  zoskupovaní vnorený), a nie je zamknutý on ani jeho predok. Dokumenty a Špeciálne fotky majú len čip. Riadok
  Zbierky je skrytý pri výbere pre inú appku, pri otvorenom filtri a vo vnútri podpriečinka. (Riadok D3 doplň
  odkazom „spresnené v A25".)
- **A34 – PREPÍSANÉ (nahrádza znenie z oddielu A).** Ťuk na riadok „Spracovanie knižnice" – v Nastaveniach aj na
  riadku stavu vo Viac – robí to isté: MIMO behu potvrdenie cez `IndexStartFlow`; POČAS behu sa nepýta „Spustiť?"
  a otvorí rozpis podľa úloh. Rozpis podľa úloh je JEDEN spoločný dialóg: E2a ho v kroku 2 vytiahne zo
  `SettingsActivity.showIndexDetail` do spoločného pomocníka (použije ho aj Viac; E1a ho v kroku 3 len zavolá) a
  pridá mu popri „OK" druhé tlačidlo „Spracovať všetko", ktoré ide cez `IndexStartFlow` druhu „všetko" so všetkými
  jeho vetvami (model, mobilné dáta, ľahký profil). Tým ostáva zachovaná dnešná možnosť doplniť počas čiastočného
  behu zvyšné úlohy (`TASK_ALL` spustí len to, čo ešte nebeží – `IS:408-410`). Podržanie riadku otvorí rozpis
  v Nastaveniach (ako dnes) aj vo Viac. „Beh" určuje spoločná funkcia z oddielu J. Testy: počas behu ťuk neukáže
  dialóg štartu a ukáže rozpis; „Spracovať všetko" z rozpisu vedie na `IndexStartFlow`; mimo behu ťuk ukáže dialóg
  štartu. A28 ostáva v platnosti a hovorí to isté pre Viac.
- **A37 – ZRUŠENÉ** (pozri H5): do `rozhodnutia-ui.md` sa NEZAPISUJE; zápis do zásobníka: „zamknutý priečinok chráni
  aj svoje podpriečinky – mriežka Priečinkov, režim Zobraziť všetko, výber priečinka, widget; samostatná línia".
- **A38 – pole Hľadať na Priečinkoch ostáva ako dnes (NAHRÁDZA A21, mení OD-3).**
  Na Fotkách, Hľadať a Viac ťuk na pole vždy otvorí Hľadanie (SearchActivity) a kartu NEPREPNE. Na Priečinkoch sa
  pole správa ako dnes podľa nastavenia `searchAllFilesByDefault` (predvolene zapnuté; Lukáš ho má zapnuté):
  zapnuté → ťuk na pole otvorí Hľadanie (jeden ťuk, ako dnes); vypnuté → pole filtruje priečinky a pri NEPRÁZDNOM
  texte je pod ním odkaz (view `directories_switch_searching`, text `switch_to_file_search`; ako dnes, `MA:1481-1486`). Riadok `search_all_files`
  v Nastaveniach OSTÁVA viditeľný a funkčný – E1a ho neskrýva a kvôli nemu na SettingsActivity nesiaha.
  Pri výbere pre inú appku pole VŽDY len filtruje priečinky a SearchActivity neotvorí (oprava dnešnej chyby
  `MA:1476-1478`, bod 10 ostáva), odkaz je skrytý.
  Dôvod: hľadanie má po E4 ukazovať aj zhodné priečinky a pole potom hľadá všade; dočasný filter by Lukášovi
  v 0.69.0 pridal ťuk k najčastejšej akcii a o dve verzie by sa to isté pole zmenilo znova.
  Dôsledky v zadaniach (uprav VŠETKY miesta, ktoré hovoria „na Priečinkoch pole filtruje" ako novinku):
  - e1a-1 hlavička („V SettingsActivity… meň LEN riadok úvodnej stránky") – skrytie `search_all_files` vypusti;
  - e1a-1 b. 5 – prepíš podľa tohto rozhodnutia; `searchAllFilesByDefault` sa číta ďalej, ale LEN pre Priečinky
    (dnes `MA:1237-1241` nápoveda, `MA:1476-1478` otvorenie Hľadania). Nápoveda poľa (nastavuje sa v `onShown` karty): Fotky a Viac „Hľadať v celej
    knižnici" (A32); Hľadať ako je v zadaní; Priečinky pri zapnutom nastavení „Hľadať v celej knižnici" (ten istý kľúč A32; dnešný
    commons `search_files` sa na hlavnej obrazovke prestane používať), pri vypnutom commons `search_folders`. Veta o odkaze viditeľnom „aj pri prázdnom texte" sa RUŠÍ;
  - e1a-1 b. 7 – veta „Riadok `search_all_files` skry…" sa RUŠÍ;
  - e1a-1 Testy a dodatok r. 1 a r. 2 – oba stavy nastavenia: zapnuté (predvolené) → ťuk na pole na Priečinkoch
    spustí SearchActivity a kartu neprepne; vypnuté → pole filtruje, po napísaní textu je vidno odkaz a ťuk naň
    spustí SearchActivity; po zatvorení poľa odkaz zmizne; pri výbere pre inú appku pole len filtruje a odkaz nie
    je vidno nikdy. Riadky r. 1 a r. 2 v NavigationMap podľa toho;
  - e1a-2 (Snímky, changelog) a e1a-3 (changelog) – vety „pole hore na Priečinkoch filtruje a hľadanie v celej
    knižnici je pod ním" vypusti; do zoznamu zmien patrí len: „Pole Hľadať hore otvorí hľadanie v celej knižnici
    z každej karty a už ťa neprepne na Priečinky.";
  - e2a-3 b. 1 – r. 12 a r. 13 ostávajú (texty `search_folders`, `search`, `switch_to_file_search`); PRIDAJ riadok
    pre `search_all_files` (`values-sk/strings.xml:204`, dnes „Vyhľadávať medzi všetkými súbormi namiesto
    priečinkov na hlavnej obrazovke") → „Na karte Priečinky hľadať v celej knižnici (inak pole filtruje
    priečinky)" – over, že kľúč nepoužíva nič iné;
  - `rozhodnutia-ui.md`: OD-3 → „Pole v hornej lište: na Fotkách, Hľadať a Viac otvorí Hľadanie; na Priečinkoch
    sa správa podľa nastavenia `searchAllFilesByDefault` ako dnes (A38). Commons sa neupravuje."; riadok A21 →
    „Nahradené A38."; A32 ostáva (meno „Hľadať v celej knižnici"); pridaj riadok A38.
  Zásobník vedúceho pre E4: hľadanie ukáže aj zhodné priečinky, potom nastavenie `search_all_files` zanikne;
  prenos napísaného textu z filtra do Hľadania.
- **A39 – pás nad Fotkami je JEDEN riadok; veta o strope je na konci mriežky (mení A24, spresňuje D12 a A13).**
  - Pás nad mriežkou Fotiek (obyčajný `LinearLayout`, mriežka sa posúva pod ním) má najviac JEDEN riadok:
    (a) keď `Memories.build` niečo nájde – kompaktná karta Spomienka vysoká najviac 64 dp: vektorová ikona
    (nie „🕰️"), názov a jednoriadkový podtitul; ťuk na kartu robí to, čo dnešná karta Domova (`refreshHomeMemories`, `MA:837-877`);
    na pravom konci TOHO ISTÉHO riadku je samostatný cieľ ťuku „Všetky ›" → MemoriesActivity;
    (b) keď dnes spomienka nie je – úzky riadok (najviac 40 dp) len s odkazom „Všetky spomienky ›" (A13 ostáva:
    odkaz je na Fotkách vždy; počet spomienok pri ňom, ak je v cache).
    Oba vstupy majú v NavigationMap vlastný riadok ako doteraz (r. 26 karta, r. 30/47 odkaz).
  - Veta o strope (A24, text sa nemení: „Najnovších 3 000 fotiek a videí. Staršie nájdeš v Priečinkoch.", číslo
    z konštanty) v páse NIE JE. Ukáže sa na KONCI mriežky: len keď je strop dosiahnutý A mriežka je posunutá na
    koniec (`!recentGrid.canScrollVertically(1)`, poslucháč posunu). Adaptér nemeň (žiadna pätička v zozname). Mriežka Fotiek sa posúva vždy zvisle
    (správca rozloženia je daný v `page_recent.xml`, nastavenie vodorovného posúvania sa jej netýka).
    Rieš to prekrytím: text zarovnaný na spodok oblasti mriežky (nad spodnou lištou, rovnaké spodné odsadenie ako
    má mriežka podľa bodu 13) a mriežka dostane NAVYŠE spodné odsadenie rovné výške textu (`clipToPadding` už má
    `false`, `page_recent.xml`) – nastavené raz, keď je strop dosiahnutý, na tom istom mieste, kde sa počíta
    odsadenie z bodu 13. Veľkosť mriežky sa pri ukázaní a skrytí vety NESMIE meniť (inak sa `canScrollVertically`
    preklopí a veta bliká). Čistá funkcia „ukázať vetu o strope" (strop dosiahnutý ∧ na konci) + unit test; dymový
    test: na začiatku mriežky vetu nie je vidno; bez dosiahnutého stropu nie je vidno nikdy.
  - Kontrola na snímkach (krok 2): karta Fotky na 1200×2670 pri 3 stĺpcoch ukazuje aspoň 4 CELÉ riadky náhľadov.
  - `rozhodnutia-ui.md`: A24 uprav („…pri dosiahnutí stropu to povie veta na KONCI mriežky… (A39)"), pridaj A39.
- **A40 – Viac: Nastavenia navrchu, odkazy s pravdivým popisom.**
  - Riadok **Nastavenia** je PRVÝ riadok karty Viac – nad sekciou Spracovanie knižnice, bez nadpisu sekcie, už
    v kroku 1 (e1a-1 b. 3) aj v kroku 3 (e1a-3 b. 1). V sekcii Aplikácia potom ostávajú Skontrolovať aktualizácie,
    Čo je nové, O aplikácii a Ďalšie aplikácie Fossify. Poradie ostatných sekcií sa nemení. Snímka kroku 3
    (1200×2670) ukazuje riadok Nastavenia bez posúvania. Zoznam zmien: „Nastavenia nájdeš na karte Viac hneď
    navrchu."
  - Riadky, ktoré len otvoria Nastavenia na danom riadku (Server pre PC, všetky riadky sekcie Zálohy, Skontrolovať
    aktualizácie v ostrej appke), majú JEDEN spoločný nový popis „Otvorí sa v Nastaveniach" (`strings_e1a.xml`).
    Popisy riadkov Nastavení, ktoré opisujú účinok ťuknutia (`pc_server_tap_to_start`, `pc_server_running_at`,
    `fb_backup_summary`, `fb_restore_summary`, `srv_battery_hint_action` a podobné), sa vo Viac NEPOUŽÍVAJÚ. Riadky,
    ktoré konajú priamo (Sféra, Čo je nové, Podobné a duplikáty, Fotoaparát pre PC, Prepojený telefón…), majú
    vlastný krátky popis toho, čo otvoria. Unit test tabuľky riadkov: každý riadok s cieľom „Nastavenia → …" má
    spoločný popis a žiadny riadok nepoužíva zakázané kľúče. Zoznam zmien: „Server pre PC, zálohy osôb a kontrola
    aktualizácií sú na karte Viac zatiaľ odkazmi – otvoria Nastavenia priamo na správnom riadku."
- **A41 – jednorazový pás po aktualizácii (e1a-1 b. 12).** Umiestnenie: v `activity_main.xml` tesne NAD spodnou
  lištou, rovnaký na každej karte, najviac dva riadky textu; nie je súčasťou pásu Fotiek ani riadku Zbierok a
  neprekrýva obsah. Text: „Domov a Preskúmať sme rozdelili do kariet dole. Čo kde nájdeš, ukáže Čo je nové."
  Tlačidlá: „Rozumiem" a „Čo je nové" (`Destinations.App.changelog` → ChangelogActivity); obe pás natrvalo skryjú.
  Podmienky z bodu 12 ostávajú (len pri aktualizácii zo staršej verzie, nie pri výbere pre inú appku, raz).
  Dymový test: tlačidlo „Čo je nové" spustí ChangelogActivity a pás sa už neukáže.
- **A16** – doplnok podľa oddielu J.

## L. Odpovede na otázky redaktorov z druhého kola (vedúci ich do pracovných kópií zapísal sám)
- **„Podpriečinky ostanú." pri viacerých priečinkoch (e2a-1 b. 4):** vetu ukáž, keď podľa údajov mriežky
  (`subfoldersCount`) má podpriečinky ASPOŇ JEDEN zo skutočne mazaných priečinkov; inak ju vynechaj.
- **Tlačidlo „Spracovať všetko" v rozpise (A34, e2a-2 b. 2):** je v rozpise VŽDY, neskrýva sa podľa toho, čo beží
  (čo čaká vo fronte služby, zvonka nevidno a službu nemeníme). Keď spracovanie beží, dialóg `IndexStartFlow` druhu
  „všetko" má navyše vetu „Spracovanie už beží. Spustí sa len to, čo ešte nebeží." (čistá časť dostane hotový
  boolean „beží"; test oboch znení). Zapísané aj v riadku A34 v `rozhodnutia-ui.md`.
- **Nápoveda poľa na Priečinkoch po zmene nastavenia (e1a-1 b. 5):** nápovedu počíta jedna čistá funkcia (karta,
  `searchAllFilesByDefault`, výber pre inú appku; unit test). Nastavuje sa v `onShown` karty a obnovuje aj
  v `MainActivity.onResume` pre kartu, ktorá je práve na obrazovke (po návrate z Nastavení sa `onShown` nevolá).
- **`Config.shouldShowHidden` (e1a-1 b. 2):** vyhodnotí sa pri vzniku objektu `Config` (`K/helpers/Config.kt:91`),
  `context.config` vracia zakaždým nový objekt – čítať vždy čerstvo cez `config.`, objekt `Config` si neukladať.
- **Text riadku stavu vo Viac (e1a-3 b. 1):** od kroku 3 podržanie riadku rozpis otvára, preto riadok berie text
  „Hotovo ✓ …" z toho istého kľúča ako Nastavenia (`index_overview_done`, s vetou „Podržaním zobrazíš rozpis.");
  dočasný kľúč z kroku 1 bez tej vety sa zo `strings_e1a.xml` zmaže. V krokoch 1–2 ostáva text bez vety.
- **Hláška, keď z hromadného výberu priečinkov neostane nič na mazanie (`NOTHING`, e2a-1 b. 4):** práve tri
  podoby. Vo výbere boli len Kôš a Obľúbené → „Kôš a Obľúbené sa hromadne nemažú. Vyber ich jednotlivo."; len
  skutočné priečinky a všetky sú zamknuté → „Zamknuté priečinky sa hromadne nemažú. Vyber ich jednotlivo."; Kôš
  alebo Obľúbené a k tomu skutočné priečinky, ktoré sú všetky zamknuté → „Kôš, Obľúbené a zamknuté priečinky sa
  hromadne nemažú. Vyber ich jednotlivo." (jedna veta pravidla, aj keď vo výbere bol len Kôš alebo len Obľúbené).
  Pri `NOTHING` sa neukáže potvrdenie ani PIN.
- **Čo dostane `MainActivity.deleteFolders` (e2a-1 b. 1, nález poslednej kontroly):** Kôš a Obľúbené sú preč vždy,
  zamknuté priečinky len pri viacerých skutočných priečinkoch; jediný zamknutý priečinok tam príde po zadaní PIN
  (`DA:741-751`). Správanie kódu sa nemení, opravený je len opis v zadaní.
- **Riadok Zbierky a pole hore (e1a-2 b. 1):** „otvorené pole filtra" znamená, že pole naozaj filtruje priečinky
  (vypnuté `searchAllFilesByDefault`). Keď ťuk na pole len otvára Hľadanie (zapnuté nastavenie, A38), riadok sa
  neskrýva – inak by pred otvorením Hľadania blikol. Dymový test.
- **Výsledok druhého kola:** dvaja redaktori (161 položiek: 89 zapracovaných, 49 mimo ich súborov, 23 už platilo,
  0 nezapracovaných), dve nezávislé kontroly (6 medzier, z toho 2 vecné opravy overené v kóde: význam
  `subfoldersCount` a vynechávanie zamknutých len pri viacerých priečinkoch), doladenie, kontrola doladenia
  (1 medzera) a druhé doladenie. Vedúci potom prečítal všetkých osem súborov a doplnil tri body vyššie.

### L (doplnok 8. 12., po kroku 1 línie E2a): automatické albumy

Dlaždice automatických albumov (Videá, GIFy, RAW; predvolene vypnuté) sú virtuálne. Krok 1 ich poslal do pravidla
mazania ako skutočný priečinok: potvrdenie o mazaní priečinka, po ktorom sa nič nestane. Rozhodnutie: automatický
album sa nikdy nemaže a nikdy nemá potvrdenie; sám vybraný → krátka hláška „Automatické albumy sa nedajú zmazať.
Fotky zmaž priamo v albume."; v zmiešanom výbere sa vynechá. Tri hlášky pre Kôš, Obľúbené a zamknuté sa nemenia.
Zapísané ako bod 7 zadania `e2a-3.md`.
