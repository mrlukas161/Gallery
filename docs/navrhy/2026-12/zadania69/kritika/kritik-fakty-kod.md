# kritik-fakty-kod
SÚHRN: Väčšina tvrdení o kóde v šiestich zadaniach sedí (čísla riadkov v rámci pár riadkov, mená funkcií, id, kľúče textov, prefs, konštanty). Opis nálezu N1 v e2a-1 bod 4 je
správny a oprava (pri viacerých vybraných priečinkoch nikdy nevolať tryEmptyRecycleBin ani clearFavorites) súbeh vysypania a presunu v jednej akcii úplne odstraňuje.

Našiel som
dve chyby P1:
- **e1a-2 bod 1:** podmienka „neprázdne mOpenedSubfolders“ platí vždy, lebo zoznam štartuje s koreňom "". Pri zapnutom zoskupení podpriečinkov by bol riadok Zbierky
stále skrytý. Po zrušení ⋮ Kôš a dočasných kariet Dokumenty a Špeciálne fotky by tak tieto ciele nemali žiadny vstup.
- **e2a-2 bod 4:** pokyn „podľa vzoru skrytých“ by do albumu
preniesol ochranu heslom pre skryté namiesto `handleExcludedFolderPasswordProtection`. Heslo pre vylúčené položky by sa tak dalo obísť.

Ďalej dve chyby P2:
- **e1a-2:**
umiestnenie mriežky Priečinkov pod odkaz za behu prepisuje kód (MA:1838-1869), nielen XML. Zmena len v XML nestačí a mriežka by prekryla čipy.
- **e2a-2 (IndexStartFlow):** medzi
vstupmi chýba profil spracovania. Pri ľahkom profile „všetko“ model nestiahne ani nespustí hľadanie predmetov, takže dialóg by sľuboval sťahovanie, ktoré sa nestane.

Zvyšok sú
nepresnosti P3:
- vetvy riadkov 1622 a 1672 v Nastaveniach;
- prepínač automatického OCR hneď spúšťa ručné OCR celej knižnice;
- počty v textoch potvrdenia mazania priečinkov;
-
SearchActivity verzus MediaActivity pri DeletePolicy;
- neúplné zoznamy čitateľov `tempSkip*` a `temporarilyShow*`;
- nulovanie vylúčených v albume, ktoré by vypínalo prepínač
hlavnej obrazovky;
- chyba po voľbe „Spustiť bez hľadania predmetov“;
- zdroj zoznamu pre čipy a zámok priečinka Sféry;
- zastaraný `special_count`;
- neúplný zoznam riadkov pre
detekt;
- „Čo je nové“ nie je dnes v ⋮;
- hláška „Odstraňuje sa priečinok“ pri presune do Koša;
- `skipDeleteConfirmation` je v commons BaseConfig, nie v Config.kt.

## fakty-kod-1 P1 nepravda | e1a-2.md, Urob bod 1, odrážka „Celý riadok je skrytý: … keď si vnorený v podpriečinkoch (groupDirectSubfolders, neprázdne mOpenedSubfolders)"
PROBLÉM: Podmienka je opísaná tak, že platí vždy. `mOpenedSubfolders` nie je nikdy prázdny, lebo na najvyššej úrovni obsahuje koreň "". Ak ju programátor napíše doslova, riadok
Zbierky bude pri zapnutom „Zoskupiť priame podpriečinky" skrytý stále, aj na najvyššej úrovni. Krok 2 zároveň ruší ⋮ „Otvoriť Kôš" aj dočasné karty Dokumenty a Špeciálne fotky na
Hľadať. Takýto používateľ potom nemá žiadny vstup do Dokumentov, Špeciálnych fotiek ani do Koša (pri `showRecycleBinAtFolders = false`). To je strata vstupu.
DÔKAZ: MainActivity.kt:229 `private var mOpenedSubfolders = arrayListOf("")`; MainActivity.kt:1365-1366 (Späť robí `removeAt(lastIndex)` a potom `last()`, preto musí ostať aspoň
""); Späť pozná vnorenie podľa `config.groupDirectSubfolders && mCurrentPathPrefix.isNotEmpty()` (MainActivity.kt:1352-1354); menu_main.xml:66 a MA:1502 ⋮ Kôš (krok 2 ho maže).
ÚPRAVA: Nahradiť zátvorku textom: „…a keď si vnorený v podpriečinkoch (`config.groupDirectSubfolders && mCurrentPathPrefix.isNotEmpty()`, rovnaká podmienka ako pri Späť,
`MA:1352-1354`; `mOpenedSubfolders` obsahuje vždy aspoň koreň "", `MA:229`, jeho neprázdnosť vnorenie NEznamená)." Do unit testu čipov pridať prípad: groupDirectSubfolders = true
na najvyššej úrovni → riadok je viditeľný.

## fakty-kod-2 P1 riziko | e2a-2.md, Urob bod 4 (Album ⋮ „Dočasne zobraziť vylúčené"), veta „podľa vzoru skrytých (MedA:866-881, viditeľnosť MedA:381)"
PROBLÉM: Vzor skrytých má inú ochranu a inú viditeľnosť než vylúčené. `tryToggleTemporarilyShowHidden` v albume volá `GrantAllFilesDialog` a `handleHiddenFolderPasswordProtection`
a položka „ukončiť" má navyše podmienku `isExternalStorageManager`. Vylúčené chráni samostatné heslo pre vylúčené položky (`handleExcludedFolderPasswordProtection`). Kto skopíruje
vzor skrytých, obíde v albume heslo na vylúčené priečinky. Napríklad v režime „Zobraziť obsah všetkých priečinkov" sa ukážu fotky vylúčených priečinkov bez hesla, hoci ho
používateľ nastavil. Zadanie stráži len zamknuté priečinky („Zamknuté priečinky tým nesmú byť dostupné bez odomknutia"), heslo pre vylúčené nespomína.
DÔKAZ: MediaActivity.kt:866-877 (hidden: GrantAllFilesDialog + handleHiddenFolderPasswordProtection), MediaActivity.kt:379-381 (stop_showing_hidden len pri `!isRPlus() ||
isExternalStorageManager()`); MainActivity.kt:1716-1724 (excluded: `handleExcludedFolderPasswordProtection`), MainActivity.kt:1451-1452 (viditeľnosť excluded bez podmienky
úložiska); extensions/Activity.kt:1016-1017; SettingsActivity.kt:481-486 (settings_excluded_item_password_protection).
ÚPRAVA: Bod 4 prepísať: „Pridaj dvojicu položiek `temporarily_show_excluded` / `stop_showing_excluded` podľa vzoru VYLÚČENÝCH z hlavnej obrazovky, nie skrytých: zapnutie cez
`handleExcludedFolderPasswordProtection` (`MA:1716-1724`), bez `GrantAllFilesDialog`; viditeľnosť ako `MA:1451-1452`; obnova obsahu ako `toggleTemporarilyShowHidden` v albume
(`MedA:879-884`). Dymový test: pri zapnutom hesle pre vylúčené položky nesmie ťuk na položku prepnúť `temporarilyShowExcluded` bez hesla."

## fakty-kod-3 P2 nepravda | e1a-2.md, Urob bod 1, prvá odrážka „(activity_main.xml:27-90; mriežka aj prázdne stavy sú dnes layout_below odkazu – po vložení riadku musia sedieť…)"
PROBLÉM: Zadanie hovorí len o XML. Umiestnenie mriežky Priečinkov však za behu prepisuje kód. `setupLayoutManager` pri každom nastavení mriežky pridá `RelativeLayout.BELOW,
R.id.directories_switch_searching`. `setupGridLayoutManager` a `setupListLayoutManager` predtým vymenia celé `LayoutParams` (nové `RelativeLayout.LayoutParams` bez pravidiel). Ak
programátor zmení iba `layout_below` v XML na riadok Zbierok, kód to po prvom `setupLayoutManager` vráti pod odkaz. Mriežka potom prekryje riadok čipov a dymové testy cez
`performClick` to neodhalia.
DÔKAZ: MainActivity.kt:1831-1840 (`addRule(RelativeLayout.BELOW, R.id.directories_switch_searching)`), MainActivity.kt:1846-1857 a 1866-1869
(`binding.directoriesRefreshLayout.layoutParams = RelativeLayout.LayoutParams(...)`); activity_main.xml:43, 57, 70 (layout_below).
ÚPRAVA: Doplniť do bodu 1: „Pozor: `layout_below` mriežky nastavuje aj kód – `setupLayoutManager` (`MA:1838-1839`) pridáva pravidlo BELOW `directories_switch_searching` a
`setupGridLayoutManager`/`setupListLayoutManager` (`MA:1846-1857, 1866-1869`) menia celé LayoutParams. Zmeň pravidlo v kóde aj v XML na id riadku Zbierok (alebo oba nechaj na
odkaze a riadok vlož do spoločného kontajnera pod odkazom) a over to pri vodorovnom aj zoznamovom zobrazení. Dymový test: mriežka (`directoriesRefreshLayout.top`) je pod spodnou
hranou riadku Zbierok."

## fakty-kod-4 P2 chýba | e2a-2.md, Urob bod 1, vstupy IndexStartFlow („Vstup: druh štartu … či úloha potrebuje model … či je sieť meraná") a voľby pri „všetko"
PROBLÉM: Medzi vstupmi chýba profil spracovania. Pri ľahkom profile „všetko" (`TASK_ALL`) hľadanie predmetov vôbec nespustí a model nestiahne. Okrem tváre a polohy preskočí aj OCR,
QR a duplikáty (SKIP_PROFILE). Podľa zadania by dialóg na mobilných dátach s chýbajúcim modelom ponúkol „Stiahnuť a spustiť" s veľkosťou ~600 MB, ale nič by sa nestiahlo. Text by
tak sľuboval niečo, čo sa nestane, a zadanie žiada „krátko a pravdivo". Kód Nastavení na tento prípad výslovne upozorňuje.
DÔKAZ: IndexingService.kt:239 `if (currentProfile() == ProcessingPolicy.Profile.LIGHT) return list` (bez TASK_CLIP); ProcessingPolicy.kt:36 `LIGHT_INDEXERS = setOf(FACES, GEO)` a
:56 SKIP_PROFILE pre ostatné; SettingsActivity.kt:1432-1433 komentár „„spracovať všetko" by ho pri ľahkom profile nestiahlo (CLIP v ňom nebeží)".
ÚPRAVA: Do vstupov doplniť: „…profil spracovania (`ProcessingPolicy.profileOf(config.processingProfile)`). Pri ľahkom profile „všetko" nikdy nehovorí o modeli ani veľkosti (CLIP
nebeží, `IS:239`), ponúka len „Spustiť"/„Zrušiť" a text vymenúva len tváre a miesta (ostatné úlohy ľahký profil preskočí, `ProcessingPolicy.kt:56`). Do IndexStartFlowTest pridať os
profil (ľahký/plný)."

## fakty-kod-5 P3 nejasné | e2a-2.md, Urob bod 2, druhá odrážka (spúšťače jednej úlohy: `SA:1622`, `SA:1672`)
PROBLÉM: Riadky 1622 a 1672 nie sú obyčajné spúšťače. `SA:1672` je prepínač viacjazyčného modelu. Pri stiahnutom modeli ťuk len prepne voľbu `clip_ml` a nič nespúšťa. Prácu spustí
len vetva `!ClipMlModels.present` (stiahnutie a `TASK_CLIP_ML`). `SA:1622` sa pri chýbajúcom modeli na mobilných dátach už dnes pýta (`confirmClipDownloadOnMetered`). Bez
spresnenia môže programátor obaliť potvrdením celý ťuk vrátane vypnutia voľby, alebo spraviť dva dialógy za sebou, čo odporuje „najviac JEDEN dialóg".
DÔKAZ: SettingsActivity.kt:1658-1685 (setupClipMl: vetvy isRunning → stop, !present → confirmClipDownloadOnMetered + TASK_CLIP_ML, else → prepnutie prefs `clip_ml` a releaseMl);
SettingsActivity.kt:1616-1631 (setupClip: bothPresent → begin(), inak confirmClipDownloadOnMetered).
ÚPRAVA: Spresniť: „`SA:1622`: cez IndexStartFlow ako jedna úloha `TASK_CLIP`; dnešné `confirmClipDownloadOnMetered` nahradí ten istý jeden dialóg. `SA:1672`: cez IndexStartFlow ide
LEN vetva „model chýba" (`!ClipMlModels.present`, `TASK_CLIP_ML`, veľkosť `a3_clip_size_ml`). Prepnutie voľby pri stiahnutom modeli a zastavenie ostávajú bez dialógu."

## fakty-kod-6 P3 rozpor | e2a-2.md, „Čo uvidí používateľ" („Ťuknutie na riadok v Nastaveniach už nespustí hodinovú prácu omylom") a Urob bod 2, tretia odrážka (prepínač
„Rozpoznávanie textu automaticky" `SA:1304-1315` je „voľba – bez potvrdenia"); e2a-3 Výsledok, changelog „ručné spustenie spracovania sa najprv opýta"
PROBLÉM: Prepínač „Rozpoznávanie textu automaticky" pri zapnutí hneď spustí ručnú úlohu OCR nad celou knižnicou. Služba ju vedie ako ručne spustenú jednu úlohu, ktorá beží vždy a
pravidlá batérie ju nezastavia. Rozhodnutie A5 (bez potvrdenia) tým nespochybňujem. Veta „Čo uvidí používateľ" a zoznam zmien však pre tento riadok neplatia a zadanie ten účinok
zamlčí.
DÔKAZ: SettingsActivity.kt:1304-1314 (`if (now) IndexingService.start(this, TASK_OCR)`); IndexingService.kt:198-200 („jedna konkrétna funkcia spustená ručne z Nastavení beží vždy",
`Launch(false, allowMetered = true …)`, bez applyPolicy).
ÚPRAVA: Do bodu 2 doplniť: „Pozor: zapnutie „Rozpoznávania textu automaticky" dnes hneď spustí ručné OCR celej knižnice (`SA:1311-1313`, `IS:200`). Podľa A5 ostáva bez potvrdenia,
preto veta „nespustí hodinovú prácu omylom" a zoznam zmien hovoria len o riadkoch, ktoré naozaj potvrdzujú (vymenuj ich)." Alternatívne položiť vedúcemu otázku, či má zapnutie
štartovať automatický beh (`startAutoNow`) namiesto ručného.

## fakty-kod-7 P3 nepravda | e2a-1.md, Urob bod 4, návrhy textov („Fotky a videá z N priečinkov pôjdu do Koša.", „Zrušiť označenie Obľúbené pri všetkých fotkách a videách (N)?")
PROBLÉM: Navrhnuté texty s počtom nezodpovedajú tomu, čo kód naozaj spraví. (a) Pri hromadnom mazaní sa zamknuté priečinky potichu vynechajú, ale „N priečinkov" ich počíta. (b)
MainActivity maže z priečinka len súbory priamo v ňom (`listFiles`, nie podpriečinky) a len typy podľa „Filtra médií" a nastavenia skrytých, nie „fotky a videá" ako celok. (c)
`clearFavorites` zruší označenia vo všetkých riadkoch databázy, aj vo fotkách zo skrytých a zamknutých priečinkov, ktoré počet N virtuálneho priečinka neráta. DeletePolicy zámky
ani filter na vstupe nemá, takže text „podľa skutočnosti" z jeho výstupu nevznikne.
DÔKAZ: DirectoryAdapter.kt:741-751 (pri >1 priečinku `filter { !config.isFolderProtected(it) }`); MainActivity.kt:1770-1784 (`listFiles()`, `filterMedia`, `shouldShowHidden`);
DirectoryAdapter.kt:718-723 (`mediaDB.clearFavorites()`, `favoritesDB.clearFavorites()` bez filtra).
ÚPRAVA: Doplniť k vstupom DeletePolicy „počet zamknutých vo výbere" a k textom pravidlo: „N je počet skutočne mazaných (nezamknutých) priečinkov; ak sa nejaké zamknuté vynechajú,
pridaj vetu „Zamknuté priečinky sa vynechajú." Pri Obľúbených nepíš počet (alebo píš „všetky označenia Obľúbené"), lebo `clearFavorites` ruší aj označenia, ktoré virtuálny
priečinok neráta. Pri priečinkoch nepíš „všetky", maže sa obsah podľa Filtra médií (`MA:1770-1784`)."

## fakty-kod-8 P3 nejasné | e2a-1.md, Urob bod 2 (veta o `SearchActivity.kt:375-397`) a bod 6 (DeletePatternTest: „…SearchActivity sa pýtajú DeletePolicy")
PROBLÉM: Zadanie vyčleňuje SearchActivity, ale album má rovnakú logiku. `MediaActivity.tryDeleteFiles` rozhoduje Kôš/natrvalo tou istou podmienkou ako
`SearchActivity.tryDeleteFiles` a obe dostanú `skipRecycleBin` z MediaAdapter. Statický test tak vynúti umelú zmenu v SearchActivity, zatiaľ čo hlavná cesta mazania (album) v
zozname chýba. Zadanie pritom kontext pomenúva nepresne: mazanie v SearchActivity nespraví vymazanie prázdneho priečinka, v albume áno.
DÔKAZ: MediaActivity.kt:1149-1184 a SearchActivity.kt:375-397 (zhodná podmienka `config.useRecycleBin && !skipRecycleBin && !…startsWith(recycleBinPath)`); MediaAdapter.kt:626
`listener?.tryDeleteFiles(fileDirItems, skipRecycleBin)`; MediaActivity.kt:1190-1212 (deleteDirectoryIfEmpty), SearchActivity.kt:399-416 (bez neho).
ÚPRAVA: V bode 2 nahradiť vetu: „Rozhodnutie robí MediaAdapter podľa DeletePolicy a odovzdá ho parametrom `skipRecycleBin`; `MediaActivity.tryDeleteFiles` (`MedA:1149-1184`) ani
`SearchActivity.tryDeleteFiles` (`:375-397`) netreba meniť." V bode 6 zo zoznamu súborov, ktoré sa musia pýtať DeletePolicy, vypustiť SearchActivity (ostáva MediaAdapter,
ViewPagerActivity, PhotoPathsAdapter, DirectoryAdapter). Pri A23 dodať, že v hľadaní sa veta o prázdnom priečinku neukazuje (SearchActivity prázdny priečinok nemaže).

## fakty-kod-9 P3 chýba | e2a-1.md, Urob bod 3 (zoznam čítaní a zápisov `tempSkip*`) a bod 5 („nulujú sa len pri čerstvom štarte hlavnej obrazovky…"); e1a-3.md, Urob bod 3
PROBLÉM: Zoznamy čítaní a nulovaní sú neúplné a jeden bod nemá vykonávateľa. MediaActivity číta `tempSkipDeleteConfirmation` a zapisuje oba `tempSkip*`. To nemá v zozname ani E2a
krok 1, ani E1a krok 3, takže mŕtvy kód tam ostane. Bod 5 tvrdí, že dočasné skryté sa nulujú „len" v MainActivity. Nuluje ich aj MediaActivity pri onStop a onDestroy a prehliadač
pri zániku. Prehliadač ich pri otvorení skrytej fotky cez VIEW dokonca zapína. Audit všetky tieto miesta uvádza.
DÔKAZ: MediaActivity.kt:312-316 a 326-328; ViewPagerActivity.kt:291 (onDestroy pri IS_VIEW_INTENT → false) a :595 (`config.temporarilyShowHidden = true`); audit-3-plan.md:168, 173.
ÚPRAVA: Do e2a-1 bodu 3 doplniť: „…a odstráň aj mŕtve čítanie a nulovanie `tempSkip*` v `MediaActivity.kt:312-316, 326-328` (nulovanie `temporarilyShowHidden` tam ostáva)." Do bodu
5 nahradiť „len pri…" úplným zoznamom: „MainActivity `:282-286, 1306-1328`, MediaActivity `:312-316, 326`, ViewPagerActivity `:291` a zápis `true` vo `ViewPagerActivity.kt:595`;
všetky musia ísť cez tie isté vlastnosti Config."

## fakty-kod-10 P3 riziko | e2a-2.md, Urob bod 4, „vrátane nulovania pri odchode (MedA:312-326)"
PROBLÉM: Odložené nulovanie v MediaActivity zmení správanie dnešného prepínača na hlavnej obrazovke. MediaActivity pri onStop pošle cez vlastný Handler odložené nulovanie o 5
minút. MainActivity pri onStart ruší len správy svojho Handlera, nie handlera albumu. Keď používateľ na Priečinkoch zapne „Dočasne zobraziť vylúčené", otvorí album a vráti sa, o 5
minút sa prepínač v config potichu vypne. Obrazovka a ⋮ pritom ukazujú starý stav. Dnes MediaActivity vylúčené nenuluje, ide teda o nové správanie mimo zadania (pravidlo 7).
DÔKAZ: MediaActivity.kt:309-320 (`mTempShowHiddenHandler.postDelayed(…, SHOW_TEMP_HIDDEN_DURATION)`), Constants.kt:136 `SHOW_TEMP_HIDDEN_DURATION = 300000L`;
MainActivity.kt:1172-1175 (`onStart` ruší len vlastný handler); grep: v MediaActivity dnes 0 výskytov `temporarilyShowExcluded`.
ÚPRAVA: Doplniť: „Nulovanie vylúčených pri odchode z albumu sprav len vtedy, keď ich zapol tento album (vlastný príznak aktivity). Prepínač zapnutý na hlavnej obrazovke album
nesmie vypnúť (dnes ho nuluje len MainActivity, `MA:1306-1328`)."

## fakty-kod-11 P3 nejasné | e2a-2.md, Urob bod 1, voľba „Spustiť bez hľadania predmetov" (`allowMetered = false` … „presne to dnes robí riadok stavu na Domove")
PROBLÉM: Zadanie nehovorí, čo nasleduje po tejto voľbe. Služba pri nej neprejde potichu: zapíše trvalú chybu úlohy CLIP s textom „model sa na mobilných dátach nesťahuje — … potvrď
sťahovanie v Nastaveniach". Riadok stavu (Domov, neskôr Viac) potom namiesto percent ukáže chybu. Používateľ si teda výslovne zvolil spustenie bez hľadania predmetov a vzápätí vidí
chybové hlásenie, ktoré mu radí to isté potvrdiť inde. Programátor o tom bez upozornenia nevie.
DÔKAZ: IndexingService.kt:244-251 (`fail(TASK_CLIP, getString(R.string.a3_clip_metered_skipped))`), IndexingService.kt:706-718 (`lastError`, trvalé uloženie); strings_a3.xml:12;
MainActivity.kt:906-908 (`error != null -> index_overview_error`).
ÚPRAVA: Doplniť: „Pozor: pri `allowMetered = false` služba dnes zapíše chybu `a3_clip_metered_skipped` (`IS:250`) a riadok stavu ju ukáže. Text voľby a dialógu s tým musí počítať
(napr. povedať, že hľadanie predmetov sa doplní na Wi-Fi). Službu nemeň; ak to nejde pravdivo vyriešiť textom, napíš to do výsledku."

## fakty-kod-12 P3 nepravda | e1a-2.md, Urob bod 1, odrážka „Rozhoduj zo SKUTOČNÉHO zoznamu, ktorý mriežka dostala (po gotDirectories, MA:2090-2165)" a riadok tabuľky Sféry („nie
je zamknutý (D3)")
PROBLÉM: (a) Zoznam, ktorý mriežka naozaj dostane, nevzniká v rozsahu `MA:2090-2165`. `gotDirectories` ide až po `MA:2409` a `setupAdapter` volá viackrát. Zoznam na obrazovke je
`dirsToShow` v `setupAdapter`: po `getDirsToShow` so zoskupením podľa `mCurrentPathPrefix` a po filtri textu. (b) „Nie je zamknutý" zvádza na kontrolu
`config.isFolderProtected(path)` presne na jednej ceste. Pravidlo 2 vyžaduje spoločný filter, ktorý pozná aj zamknutého predka (napr. zamknutý Pictures pri Pictures/Sfera).
DÔKAZ: MainActivity.kt:2472-2531 (`setupAdapter`: `getDirsToShow(dirs, mDirs, mCurrentPathPrefix)`, filter `textToSearch`, `updateDirs(dirsToShow)`); MainActivity.kt:2406 `mDirs =
dirs.clone()`; Visibility.kt:33-37 (`isLocked`, `lockedFolderOf` – zamknutý aj predok).
ÚPRAVA: Nahradiť odkaz textom: „Rozhoduj zo zoznamu najvyššej úrovne, ktorý `setupAdapter` (`MA:2472-2531`) odovzdá adaptéru pri prázdnom `mCurrentPathPrefix` a prázdnom texte
filtra (`dirsToShow`)." V riadku Sféry: „…a nie je zamknutý ani on, ani jeho predok (`Visibility.isLocked(cesta)`, `helpers/Visibility.kt:33`)."

## fakty-kod-13 P3 riziko | e1a-1.md, Urob bod 3 Hľadať (Špeciálne fotky „s číslom z pref special_count (vzniká až po filtri viditeľnosti…)") a e1a-2.md tabuľka, čip Špeciálne
fotky
PROBLÉM: Uložený počet síce vzniká po filtri viditeľnosti, ale len v čase skenu a s vtedajším stavom. Visibility vtedy berie do úvahy aj „Dočasne zobraziť skryté". Ak sken bežal so
zapnutými dočasne skrytými, alebo sa priečinok zamkol či skryl až po skene, číslo na čipe ráta aj fotky, ktoré už nie sú viditeľné. Pravidlo 2 sa vzťahuje aj na počty. Tvrdenie
zadania platí len čiastočne a A16 podmieňuje číslo práve týmto overením.
DÔKAZ: SpecialActivity.kt:147-158 (`saveSpecialCount` zapisuje `found…distinct().size` počas skenu), SpecialActivity.kt:157-160 (`Visibility(this)`); Visibility.kt:48 (`showHidden
= config.showHiddenMedia || config.temporarilyShowHidden`).
ÚPRAVA: Doplniť: „`special_count` je stav posledného skenu. Ukáž ho, len ak sken neprebehol pri zapnutom `temporarilyShowHidden`, inak bez čísla (napr. SpecialActivity pri dočasne
skrytých počet nezapisuje; to je zmena SpecialActivity, ktorú E1a smie urobiť). Zastaranie po zamknutí priečinka napíš do rizík." Alebo podľa A16 čip zatiaľ bez čísla.

## fakty-kod-14 P3 nepravda | e1a-1.md, Urob bod 2, odrážka **Detekt** (zoznam „catch … dlhý riadok MA:1062 … predvolenú 3…")
PROBLÉM: Zoznam vyzerá úplný, ale nie je. Dlhšie riadky než 120 znakov má presúvaný kód aj inde: komentár v obsluhe riadku stavu (`MA:706`) a komentár v `queryRecentPaths`
(`MA:1131`), prípadne aj `MA:548`. Detekt v projekte komentáre z MaxLineLength nevynecháva. Programátor sa o tom dozvie až pri bráne.
DÔKAZ: awk dĺžky riadkov MainActivity.kt: 548 (135), 706 (123), 1062 (129), 1131 (129); detekt.yml:38-42 (MaxLineLength 120, vynechané len package a import).
ÚPRAVA: Zmeniť na: „…každý riadok dlhší ako 120 znakov v presúvanom kóde vrátane komentárov (dnes napr. `MA:548, 706, 1062, 1131`) zalom…".

## fakty-kod-15 P3 nepravda | e1a-1.md, Urob bod 3 Viac, odrážka „riadky Čo je nové, Nastavenia, O aplikácii (cez Destinations, správanie ako dnešné položky ⋮)"
PROBLÉM: V ⋮ hlavnej obrazovky dnes „Čo je nové" nie je. Je tam len Sféra, Nastavenia, O aplikácii a Ďalšie aplikácie Fossify. Čo je nové dnes otvára riadok Nastavení
(ChangelogActivity), prípadne automatický dialóg pri štarte. Formulácia „ako dnešné položky ⋮" pre tento riadok nemá vzor.
DÔKAZ: res/menu/menu_main.xml:6-89 (bez položky Čo je nové); SettingsActivity.kt:1589-1593 `setupChangelog` → `ChangelogActivity`; MainActivity.kt:341 `checkWhatsNewDialog()`.
ÚPRAVA: Prepísať: „…riadky Čo je nové (otvorí ChangelogActivity ako riadok Nastavení `settings_changelog_holder`), Nastavenia a O aplikácii (správanie ako dnešné položky ⋮)…".

## fakty-kod-16 P3 chýba | e1a-3.md, Urob bod 3 (Mazanie priečinkov – jedno rozhodovanie) a e2a-3.md, Urob bod 1, r. 30
PROBLÉM: Pri mazaní jedného priečinka ukáže MainActivity hlášku „Odstraňuje sa priečinok „X"" vždy, aj keď sa obsah presúva do Koša. Pri viacerých priečinkoch sa text Kôš/natrvalo
rozlišuje. E2a krok 3 zmení len slovo (r. 30, „čo ďalšie v tokoch mazania nájdeš"), takže hláška ostane nepravdivá. E1a krok 3 má len prevziať rozhodnutie z DeletePolicy pri
`:1756/1786` a „správanie sa nesmie zmeniť". Nikto túto hlášku nezosúladí s potvrdením „pôjdu do Koša".
DÔKAZ: MainActivity.kt:1742-1752 (`fileDirItems.size == 1` → `deleting_folder` bez ohľadu na `useRecycleBin`), MainActivity.kt:1755-1760 (pri viacerých `moving_items_into_bin` /
`delete_items`); values-sk/strings_commons_sk.xml:50 `deleting_folder` „Odstraňuje sa priečinok „%s“".
ÚPRAVA: Do e1a-3 bodu 3 doplniť: „Aj hlášku pri jednom priečinku (`MA:1742-1752`) ber z toho istého rozhodnutia DeletePolicy: pri Koši text o presune do Koša (napr.
`moving_items_into_bin` alebo nový kľúč „Priečinok „%s“ sa presúva do Koša"), pri natrvalo `deleting_folder`."

## fakty-kod-17 P3 nepravda | e2a-1.md, Urob bod 3, posledná veta „Pole skipDeleteConfirmation v Config ostáva kvôli exportu a importu nastavení."
PROBLÉM: `skipDeleteConfirmation` nie je v `helpers/Config.kt` appky. Je to vlastnosť knižnice commons (`BaseConfig`), ktorú appka zmeniť nemôže. Programátor ju v Config.kt nenájde
a môže ju tam omylom pridať (zatienenie) alebo hľadať, ako ju „nechať".
DÔKAZ: grep `skipDeleteConfirmation` v app/src/main/kotlin: len SettingsActivity.kt:717-720, 2146, 2292, DirectoryAdapter.kt:657, MediaAdapter.kt:554, ViewPagerActivity.kt:1303 (v
Config.kt 0); commons-aar classes: `getSkipDeleteConfirmation` len v org/fossify/commons/helpers/BaseConfig.class.
ÚPRAVA: Zmeniť na: „Vlastnosť `skipDeleteConfirmation` je v knižnici commons (`BaseConfig`), v appke sa nemení. Ostáva kvôli exportu a importu nastavení (`SA:2146, 2292`), mazanie
ju už nečíta."

OVERENÉ: Proti kódu 796bd5fdc a commons-aar som overil:
MAZANIE / N1: DA:651-657 (heslo → deleteFolders, skipDeleteConfirmation → deleteFolders), DA:660-670 (Kôš po hesle bez
potvrdenia), DA:681 (tempSkipRecycleBin), DA:696-739 deleteFolders (tryEmptyRecycleBin :717, clearFavorites :720-721, pri viacerých výberoch sa vykonajú pre každý virtuálny),
DA:741-751 (zamknuté pri >1 vynechané), DA:406-420 tryEmptyRecycleBin/emptyRecycleBin (handleLockedFolderOpening(RECYCLE_BIN)); MA:1733-1799 deleteFolders (MA:1756 a 1786
tempSkipRecycleBin, movePathsInRecycleBin :1790, deleteFilteredFileDirItems + deleteEmptyFolders :1817); Activity.kt:380-440 movePathsInRecycleBin, :525-538 emptyTheRecycleBin +
deleteRecycleBinCopies. Opis N1 v e2a-1 b. 4 sedí; oprava (nikdy tryEmptyRecycleBin/clearFavorites pri >1 výbere) súbeh v jednej akcii odstraňuje. Pri jednom Koši ide do
MainActivity prázdny zoznam a vráti sa hneď (MA:1741).
MAd:548-559, 561-597, 584, 589, 592; VPA:1293-1335 (1301-1304, 1318, 1328, 1331); PPA:347-373, PPA:102-118 updateItems
(+finishActMode); SearchActivity:237, 375-397; MedA:1149-1184 tryDeleteFiles; DeleteWithRememberDialog a do_not_ask_again („Nepýtať sa už v tomto spustení“ v commons-sk);
ScreenshotsTest:23, 154, 74-77, 84; SlovakTextsTest:16-19, NAMED :105-119; DialogPatternTest DEBT Sféra :38 (0 výskytov AlertDialog.Builder v SphereCaptureActivity),
DatePickerDialog PeopleSearchActivity:154; každé getAlertDialogBuilder() má do 30 riadkov setupDialogStuff (skript, 0 výnimiek); ConfirmationDialog má parameter dialogTitle
(javap).
CONFIG: temporarilyShowHidden/Excluded (Config.kt:97-103), shouldShowHidden :91 (počíta sa pri každom `config`, Context.kt:134 vytvára novú inštanciu – presun do pamäte ho
neporuší), tempSkip* :418-424; všetci čitatelia a zapisovatelia (grep): MA:283-286, 1309-1327, 1447-1452, 1694-1727, 1756, 1786; MedA:312-328, 379-381, 866-884; VPA:291, 595,
1301-1331; Visibility.kt:48, MediaFetcher.kt:104, Context.kt:860; v manifeste nie je android:process.
SETTINGS: 716-722 (skip_delete, layout 879-889), 839-846 (aktualizácie v
kópii), 904-1000 (hľadanie v Nastaveniach, filterEligible), 1017, 1180 (ConfirmationDialog), 1216 (ConfirmationDialog), 1273, 1304-1315 (auto OCR spúšťa TASK_OCR), 1329, 1359,
1395-1423 (úvodná stránka), 1428-1455 (index overview, downloadClip 1434, TASK_ALL allowMetered=true, podržanie), 1510-1533 showIndexDetail, 1537-1554 confirmClipDownloadOnMetered,
1558-1587 advancedHolders/toggle, 1616-1631 (1622), 1658-1685 (1672), 1705-1731 (server, podržanie 1725-1728, PcCamera 1730-1731), 1737-1758 batéria, 1824-1831 (štítok schránky
1828), 1906-1921, 1969-1985; všetky id settings_*_holder z e1a-3 existujú v activity_settings.xml.
INDEXOVANIE: IS:140-200 (TASK_STOP 153-161, TASK_ALL 189-195, single task 200
vždy allowMetered=true), 228-252 allTasks (LIGHT :239, fail :250), 262-298 applyPolicy, ProcessingPolicy.decide (MANUAL → RUN, LIGHT → SKIP_PROFILE), IS:1033-1045 konštanty,
1154-1165 start; SS:186-196 downloadClip, 199-206 downloadMultilingual, 209-225 confirmOnMetered; a3_clip_size_main/ml existujú.
MAIN (e1a-1 b. 2–13): MA:191 HOME_FOLDERS_COUNT,
194-203 brzdy, 220 mWasDefaultFolderChecked, 229 mOpenedSubfolders, 278, 282-294, 313-325, 330-332, 341-344, 374-378, 381-393, 395-397, 400, 406, 418-503 setupPages (30× PAGE_* v
MA; SA ich nepoužíva), 509-522 Uvítanie, 549-574 Preskúmať, 576-664 refreshExploreCounts (ľudia bez filtra 594-599, special_count 611-616), 667-673 exploreCardSubtitle, 704-714
riadok stavu, 778-831 Na upratanie (preferredTab, TASK_PHASH 824-826), 836-877 Spomienky, 884-921 refreshHomeStatus (index_overview_done obsahuje „Podržaním zobrazíš rozpis“),
925-967 refreshHomeFolders, 1000-1029 applyBottomNavPadding, 1035-1076 loadRecentPage (1062, 1064, 1069-1074), 1080-1090 stĺpce, 1137-1146 invalidateRecent, 1172-1175, 1178,
1236-1240, 1259-1270, 1276-1294 ticker, 1306-1330, 1339-1374 Späť (poradie zodpovedá bodu 6), 1385-1388, 1432-1453 refreshMenuItems, 1466-1509 menu (1470-1476 searchAllFiles bez
podmienky PICK, 1484, 1492-1494, 1502, 1505), 1601-1604, 1634-1643, 1838-1869 layoutParams, 2062-2088 itemClicked/handleMediaIntent, 2408-2409, 2412-2415 (set_as_default_folder
ruší), 2472-2531 setupAdapter, 2631; onSaveInstanceState v MA nie je; catch Throwable 759/794/895/1047; MainPagesAdapter.kt:16-25; activity_main.xml:14-99, 27-90; page_recent.xml;
menu_main.xml:58 (titulok set_as_default_folder), :66, :86; menu_bottom_nav.xml; RecentPaths.LIMIT = 3000; Visibility.kt:46-48 (vylúčené vždy); openRecycleBin Activity.kt:1028-1033
(MedA kontroluje zámok sama); SphereStitchService.kt:255, 267 (Pictures/Sfera); SpecialActivity.kt:147-158; CompareListActivity.kt:91-95, 454, 464; PairingActivity explainTestCopy;
PcCameraActivity.start; searchAllFilesByDefault predvolene true.
TEXTY (e2a-3): select_all/loading v v/strings.xml:55/22 sú prebité commons-sk („Označiť všetko“, „Načítavanie…“);
commons-sk search „Vyhľadávanie“, search_folders „Vyhľadať priečinky“, deleting_items „Odstraňuje sa…“ (one/few/other); vsk:3 app_launcher_name, :30 switch_to_file_search, :32
unset_as_default_folder „Odobrať predvolený priečinok“, :157 delete_empty_folders; v/strings.xml:144, 172, 173, 247 compare_title, 572, 578-581 nav_*; strings_family.xml:5, 31, 61,
67; strings_family_send.xml:10, 23; strings_kamera.xml:13-14; strings_porovnavac_a.xml:70; strings_ta1.xml:32; CLIP v textoch len vo v/strings.xml (5×); gallery.html:570, 2000;
MapActivity:103, 302-304, 306-311, 316, map_status je id (activity_map.xml:39); menu_docs/menu_map :7, SpecialActivity:76, 233 (docs_filter), DocsActivity:177; menu_people_search:7
map_action; map_selection len vo values/; activity_sphere_capture.xml:51-57 (sfera_c_close použité aj :443), SphereCaptureActivity:233, 285, 370; ic_arrow_left_vector v commons;
ComparatorActivity:611 UNDO_MS 8000, CompareListActivity:480 10_000; BundleReceiver:133, ServerUpload:23 „Galéria“; Activity.kt:187 app_name; debug/res/values-sk app_launcher_name.
NEOVERENÉ: Neoveril som: obsah audit-1-mapa (S1–S30, X1–X23, 62 riadkov) a audit-4 a audit-5 riadok po riadku; stĺpce tabuľky „kam ide každý vstup“ proti audit-1-mapa; či
SettingsSmokeTest prejde po skrytí riadkov (či kliká aj skryté riadky); správanie Robolectricu pri rozložení riadku Zbierok; či Lukáš má zapnuté groupDirectSubfolders alebo ľahký
profil; obsah audit-2-presun kap. 3.2 (MainScreenState); hodnotu konštanty FAVORITES v commons (text „favorites“ v dnešnom potvrdení som neoveril); či Robolectric dovolí dymový
test s kvalifikátorom sk; texty f068_send_failed (plurals) do písmena. Gradle som nespúšťal.