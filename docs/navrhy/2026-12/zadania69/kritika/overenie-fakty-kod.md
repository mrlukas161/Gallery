# overenie-fakty-kod
SÚHRN: Overil som 17 nálezov oponenta proti kódu 796bd5fdc. Platí 16, neplatí 1.

**P1 (2):**
- **fakty-kod-1:** podmienka „neprázdne mOpenedSubfolders\" platí vždy, lebo zoznam
obsahuje koreň \"\". Riadok Zbierok by pri zapnutom zoskupení podpriečinkov zmizol natrvalo. Spolu so zrušením ⋮ Kôš a kariet Dokumenty a Špeciálne fotky na Hľadať by nemali žiadny
vstup.
- **fakty-kod-2:** vzor skrytých v albume používa heslo pre skryté. Vylúčené chráni samostatné heslo, takže doslovná kópia vzoru ho obíde.

**P2 (2):**
- **fakty-kod-3:**
pravidlo BELOW pre mriežku nastavuje aj kód (`setupLayoutManager`), nielen XML.
- **fakty-kod-4:** ľahký profil pri „všetko\" model nestiahne a vynechá aj OCR, QR a duplikáty,
dialóg by sľuboval sťahovanie.

**Neplatí – fakty-kod-10:** pri návrate Späť `onDestroy` albumu zruší odložené nulovanie. Počas pobytu v albume nuluje vylúčené o 5 minút už dnes
`onStop` hlavnej obrazovky, takže nejde o nové správanie.

**Opravené návrhy úprav:**
- **fakty-kod-12:** navrhnuté `Visibility.isLocked(cesta)` je chybné. API berie cestu súboru a
kontroluje `parentOf`, takže samotný priečinok Sfera by nepreveril. Treba `VisibilityRules.lockedFolder(cesta)`.
- **fakty-kod-14:** oponent počítal dĺžku riadkov v bajtoch. Riadky
706 a 1131 majú v znakoch najviac 120, nad limit je navyše len 548 (komentár nad `setupExplorePage`, dnes v baseline len pre MainActivity).
- **fakty-kod-11:** do návrhu som nedal
sľub, že sa hľadanie predmetov doplní na Wi-Fi, lebo to nie je overené.
- **fakty-kod-6:** alternatívu so `startAutoNow` som vynechal, mení správanie.
- **fakty-kod-9:** prevzal
som len mŕtvy kód `tempSkip*` v MediaActivity, bod 5 inak miesta už vymenúva.

Ostatné nálezy sú P3 s konkrétnym textom úpravy pre vedúceho. Nové overené chyby mimo nálezov
oponenta som nenašiel.

## fakty-kod-1 platí=True P1
PREČO: Tvrdenie platí. `mOpenedSubfolders` začína ako `arrayListOf("")` a Späť ho nikdy nevyprázdni (`removeAt` a potom `last()`), takže podmienka „neprázdne mOpenedSubfolders"
platí vždy. Ak ju programátor napíše doslova, riadok Zbierok bude pri zapnutom „Zoskupiť priame podpriečinky" skrytý aj na najvyššej úrovni. Krok 2 pritom ruší ⋮ „Otvoriť Kôš" aj
dočasné karty Dokumenty a Špeciálne fotky na Hľadať. Viac (e1a-1 bod 3, e1a-3 bod 1) nemá riadok pre Dokumenty, Špeciálne fotky ani Kôš, takže tento používateľ by do nich nemal
žiadny vstup.
DÔKAZ: MainActivity.kt:229 `private var mOpenedSubfolders = arrayListOf("")`; MainActivity.kt:1348-1350 a 1360-1367 (vnorenie = `config.groupDirectSubfolders &&
mCurrentPathPrefix.isNotEmpty()`, Späť `removeAt(lastIndex)` + `last()`); MainActivity.kt:2507-2508 (vnorenie pridá cestu); e1a-2 bod 2 ruší `open_recycle_bin` aj karty Dokumenty a
Špeciálne fotky; e1a-3 tabuľka Viac neobsahuje Dokumenty, Špeciálne fotky ani Kôš.
ÚPRAVA: e1a-2.md, Urob bod 1, odrážka „Celý riadok je skrytý": zátvorku „(`groupDirectSubfolders`, neprázdne `mOpenedSubfolders`)" nahraď textom: „(`config.groupDirectSubfolders &&
mCurrentPathPrefix.isNotEmpty()` – tá istá podmienka ako pri Späť, `MA:1348-1350`; `mOpenedSubfolders` obsahuje vždy aspoň koreň "", `MA:229`, jeho neprázdnosť vnorenie
NEznamená)". Do bodu 4 (Unit) doplň prípad: „groupDirectSubfolders = true na najvyššej úrovni (prázdny `mCurrentPathPrefix`) → riadok je viditeľný".

## fakty-kod-2 platí=True P1
PREČO: Tvrdenie platí. Skryté v albume chráni `GrantAllFilesDialog` a heslo pre skryté (`handleHiddenFolderPasswordProtection`), položka „ukončiť" má navyše podmienku
`isExternalStorageManager`. Vylúčené na hlavnej obrazovke chráni samostatné heslo pre vylúčené (`handleExcludedFolderPasswordProtection`, `isExcludedPasswordProtectionOn`) a ich
viditeľnosť nemá podmienku úložiska. Kto doslova skopíruje vzor skrytých, zapne vylúčené bez hesla, ktoré si používateľ na ne nastavil. To je únik cez filter viditeľnosti (pravidlo
2). Zadanie stráži len zamknuté priečinky.
DÔKAZ: MediaActivity.kt:866-884 (tryToggleTemporarilyShowHidden: GrantAllFilesDialog + handleHiddenFolderPasswordProtection); MediaActivity.kt:379-381 (stop_showing_hidden len pri
`!isRPlus() || isExternalStorageManager()`); MainActivity.kt:1716-1729 (tryToggleTemporarilyShowExcluded → handleExcludedFolderPasswordProtection); MainActivity.kt:1451-1452;
extensions/Activity.kt:1016-1026; SettingsActivity.kt:481-492.
ÚPRAVA: e2a-2.md, Urob bod 4: vetu „Pridaj dvojicu položiek (zobraziť / ukončiť) podľa vzoru skrytých (`MedA:866-881`, viditeľnosť `MedA:381`) vrátane nulovania pri odchode
(`MedA:312-326`)." nahraď textom: „Pridaj dvojicu položiek `temporarily_show_excluded` / `stop_showing_excluded` podľa vzoru VYLÚČENÝCH z hlavnej obrazovky, nie skrytých: zapnutie
cez `handleExcludedFolderPasswordProtection` (`MA:1716-1724`), bez `GrantAllFilesDialog` a bez hesla pre skryté; viditeľnosť ako `MA:1451-1452` (bez podmienky úložiska); po
prepnutí obnov obsah a ponuku ako `toggleTemporarilyShowHidden` v albume (`MedA:879-884`). Dymový test: pri zapnutom hesle pre vylúčené položky ťuk na položku bez zadania hesla
`temporarilyShowExcluded` neprepne."

## fakty-kod-3 platí=True P2
PREČO: Tvrdenie platí. `setupLayoutManager` po každom nastavení mriežky pridá pravidlo BELOW `directories_switch_searching`. `setupGridLayoutManager` a `setupListLayoutManager`
predtým vymenia celé `LayoutParams` za nové bez pravidiel. Úprava `layout_below` len v XML sa za behu prepíše a mriežka sa posunie späť pod odkaz, teda cez riadok Zbierok. Zadanie
spomína len XML.
DÔKAZ: MainActivity.kt:1831-1840 (`addRule(RelativeLayout.BELOW, R.id.directories_switch_searching)`); MainActivity.kt:1846-1857 a 1866-1869
(`binding.directoriesRefreshLayout.layoutParams = RelativeLayout.LayoutParams(...)`); activity_main.xml:43, 58, 70 (layout_below).
ÚPRAVA: e1a-2.md, Urob bod 1, za prvú odrážku o `activity_main.xml:27-90` doplň: „Pozor: pravidlo `layout_below` mriežky nastavuje aj kód. `setupLayoutManager` (`MA:1838-1839`)
pridáva BELOW `directories_switch_searching` a `setupGridLayoutManager`/`setupListLayoutManager` (`MA:1846-1857, 1866-1869`) pred tým vymieňajú celé LayoutParams. Zmeň pravidlo v
kóde aj v XML na id riadku Zbierok, alebo vlož odkaz a riadok do spoločného kontajnera a mriežku daj pod neho. Over to pri mriežke (zvislej aj vodorovnej) aj pri zozname. Dymový
test: po `setupLayoutManager` je `directoriesRefreshLayout.top` ≥ spodná hrana riadku Zbierok."

## fakty-kod-4 platí=True P2
PREČO: Tvrdenie platí. Pri ľahkom profile `allTasks` vráti zoznam bez CLIP a model nikdy nestiahne. `applyPolicy` s MANUAL navyše vynechá všetko okrem tvárí a polohy (SKIP_PROFILE
platí aj pre ručný štart). Dialóg podľa zadania by na mobilných dátach ponúkol „Stiahnuť a spustiť" s veľkosťou modelu, ale nič by sa nestiahlo. Odporuje to požiadavke „krátko a
pravdivo". Ten istý omyl má aj dnešný riadok Nastavení (`confirmClipDownloadOnMetered` bez ohľadu na profil). Jedna úloha (`else -> launch(...)`) profil neberie do úvahy, takže sa
to týka len druhu „všetko".
DÔKAZ: IndexingService.kt:189-195 (TASK_ALL → applyPolicy(allTasks, MANUAL)); IndexingService.kt:237-239 (`if (currentProfile() == ProcessingPolicy.Profile.LIGHT) return list` bez
TASK_CLIP); ProcessingPolicy.kt:36 a :56 (`profile == Profile.LIGHT && indexerKind !in LIGHT_INDEXERS -> SKIP_PROFILE`, pred vetvou MANUAL); IndexingService.kt:200 (jedna úloha bez
applyPolicy); SettingsActivity.kt:1432-1433 a 1445-1449.
ÚPRAVA: e2a-2.md, Urob bod 1, prvá odrážka: za „či je sieť meraná (mobilné dáta)" doplň: „; profil spracovania (`ProcessingPolicy.profileOf(config.processingProfile)`). Pri ľahkom
profile druh „všetko" nikdy nehovorí o modeli ani o veľkosti sťahovania (CLIP v ňom nebeží, `IS:239`) a ponúka len „Spustiť" a „Zrušiť". Ak text vymenúva, čo sa spracuje, pri
ľahkom profile sú to len tváre a miesta (ostatné úlohy ľahký profil preskočí aj pri ručnom štarte, `ProcessingPolicy.kt:56`). Jednej úlohy sa profil netýka (`IS:200`)." Do bodu 5
(`IndexStartFlowTest`) doplň os „profil (plný / ľahký)".

## fakty-kod-5 platí=True P3
PREČO: Tvrdenie platí. `setupClipMl` má tri vetvy: zastavenie, stiahnutie (len keď model chýba, cez `confirmClipDownloadOnMetered`) a pri stiahnutom modeli len prepnutie voľby
`clip_ml` bez spustenia služby. `setupClip` sa pri chýbajúcom modeli už dnes pýta na mobilné dáta. Zadanie pri `SA:1672` hovorí len „dnes len otázka na mobilné dáta". Nespomína
vetvu prepínača, ktorú obaliť nemožno, ani to, že dnešná otázka sa má nahradiť, nie zdvojiť.
DÔKAZ: SettingsActivity.kt:1658-1685 (isRunning → stop; !present → confirmClipDownloadOnMetered + clip_ml=true + TASK_CLIP_ML; else → prepnutie `clip_ml`, releaseMl);
SettingsActivity.kt:1614-1631 (setupClip: bothPresent → begin(), inak confirmClipDownloadOnMetered).
ÚPRAVA: e2a-2.md, Urob bod 2, druhá odrážka: „`SA:1622` (hľadanie predmetov), `SA:1672` (viacjazyčný model – dnes len otázka na mobilné dáta)" nahraď textom: „`SA:1622` (hľadanie
predmetov) ako jedna úloha `TASK_CLIP`; dnešné `confirmClipDownloadOnMetered` v tejto vetve nahradí ten istý jeden dialóg IndexStartFlow, nie dva za sebou; `SA:1672` (viacjazyčný
model) cez IndexStartFlow LEN vo vetve „model chýba" (`!ClipMlModels.present`, `TASK_CLIP_ML`, veľkosť `a3_clip_size_ml`) vrátane zápisu `clip_ml = true` až po potvrdení. Prepnutie
voľby pri stiahnutom modeli (`SA:1676-1681`) nič nespúšťa a ostáva bez dialógu."

## fakty-kod-6 platí=True P3
PREČO: Tvrdenie platí. Zapnutie „Rozpoznávania textu automaticky" hneď volá `IndexingService.start(TASK_OCR)`. Služba to vedie ako ručne spustenú jednu úlohu nad celou knižnicou,
ktorá beží vždy. A5 nechá prepínač bez potvrdenia (to nespochybňujem). Veta „Ťuknutie na riadok v Nastaveniach už nespustí hodinovú prácu omylom" a zoznam zmien („ručné spustenie
spracovania sa najprv opýta") však pre tento riadok neplatia a programátor o tom nevie. Alternatívu so `startAutoNow` nepreberám: mení správanie, o čom rozhoduje vedúci.
DÔKAZ: SettingsActivity.kt:1304-1314 (`if (now) IndexingService.start(this, TASK_OCR)`); IndexingService.kt:198-200 („jedna konkrétna funkcia spustená ručne z Nastavení beží vždy",
`Launch(false, allowMetered = true …)`); rozhodnutia-ui.md:76 (A5).
ÚPRAVA: e2a-2.md, Urob bod 2, tretia odrážka: za „sú voľby – bez potvrdenia (A5)" doplň: „Pozor: zapnutie „Rozpoznávania textu automaticky" dnes hneď spustí OCR celej knižnice ako
ručnú úlohu (`SA:1311-1313`, `IS:200`). Podľa A5 ostáva bez potvrdenia, nemeň to. Vo výsledku a v changelogu preto netvrď, že sa pýta každý riadok Nastavení: vymenuj riadky, ktoré
potvrdzujú." V „Čo uvidí používateľ" zmeň vetu na: „Ťuknutie na riadok spracovania v Nastaveniach (celé aj jedna úloha) už nespustí hodinovú prácu omylom."

## fakty-kod-7 platí=True P3
PREČO: Všetky tri časti platia. (a) Pri viacerých priečinkoch sa zamknuté potichu vynechajú (`isFolderProtected`) až po potvrdení, takže N v texte by ich rátalo. (b) MainActivity
maže len súbory priamo v priečinku (`listFiles`, bez podpriečinkov) a len typy podľa Filtra médií a nastavenia skrytých. (c) `clearFavorites` ruší všetky označenia v databáze
vrátane fotiek zo skrytých a zamknutých priečinkov, ktoré počet virtuálneho priečinka neráta. Texty sú v zadaní označené ako návrh, no programátor ich prevezme.
DÔKAZ: DirectoryAdapter.kt:741-751 (pri >1 priečinku `folders.filter { !config.isFolderProtected(it) }`); MainActivity.kt:1769-1784 (`File(it.path).listFiles()`, `filterMedia`,
`shouldShowHidden`); DirectoryAdapter.kt:713-720 (`mediaDB.clearFavorites()`, `favoritesDB.clearFavorites()` bez filtra).
ÚPRAVA: e2a-1.md, Urob bod 1: do vstupov DeletePolicy doplň „pri priečinkoch počet zamknutých vo výbere". Bod 4: za odrážky s textami doplň pravidlo: „N v texte je počet
priečinkov, ktoré sa naozaj vymažú (bez Koša, Obľúbených a pri viacerých aj bez zamknutých, `DA:741-751`). Ak sa nejaký zamknutý vynechá, pridaj vetu „Zamknuté priečinky sa
vynechajú.". Pri priečinkoch nepíš „všetky fotky a videá": maže sa len to, čo je priamo v priečinku a prejde Filtrom médií (`MA:1769-1784`). Pri Obľúbených nepíš počet:
`clearFavorites` (`DA:718-719`) ruší všetky označenia Obľúbené, aj tie, ktoré virtuálny priečinok neráta; text napr. „Zrušiť všetky označenia Obľúbené? Súbory ostanú na mieste.""

## fakty-kod-8 platí=True P3
PREČO: Tvrdenie platí. `MediaActivity.tryDeleteFiles` a `SearchActivity.tryDeleteFiles` majú zhodnú podmienku Kôš/natrvalo a obe dostávajú `skipRecycleBin` z MediaAdapter. Keď
rozhodne MediaAdapter cez DeletePolicy, netreba meniť ani jednu z nich. DeletePatternTest však žiada, aby sa DeletePolicy „pýtal" aj SearchActivity, čo vynúti umelú zmenu len tam,
zatiaľ čo album (hlavná cesta, audit-4 r. 1) v zozname nie je. Audit (audit-4 r. 8) hovorí len „nemusí meniť SrA okrem skipRecycleBin parametra". Časť o vete o prázdnom priečinku v
hľadaní nepreberám: A23 ju viaže na album a prehliadač a hľadanie ju nedostane.
DÔKAZ: MediaActivity.kt:1149-1184 a SearchActivity.kt:375-397 (zhodná podmienka `config.useRecycleBin && !skipRecycleBin && !…startsWith(recycleBinPath)`); MediaAdapter.kt:548-560
a :626 (`listener?.tryDeleteFiles(fileDirItems, skipRecycleBin)`); audit-4-mazanie-dialogy.md:61, 68.
ÚPRAVA: e2a-1.md, Urob bod 2: vetu „v `SearchActivity.kt:375-397` sa mení len parameter `skipRecycleBin` podľa DeletePolicy" nahraď textom: „O Koši rozhoduje MediaAdapter podľa
DeletePolicy a výsledok odovzdá parametrom `skipRecycleBin`. `MediaActivity.tryDeleteFiles` (`MedA:1149-1184`) ani `SearchActivity.tryDeleteFiles` (`:375-397`) netreba meniť." Bod
6, DeletePatternTest: zo zoznamu súborov, ktoré sa pýtajú DeletePolicy, vypusti `SearchActivity` (ostáva `MediaAdapter`, `ViewPagerActivity`, `PhotoPathsAdapter`,
`DirectoryAdapter`).

## fakty-kod-9 platí=True P3
PREČO: Prvá časť platí. MediaActivity číta `tempSkipDeleteConfirmation` v onStop a zapisuje `false` do oboch `tempSkip*` v onStop a onDestroy. E2a-1 bod 3 to nemá v zozname a E1a
krok 3 upratuje len MainActivity, takže mŕtvy kód ostane bez vykonávateľa. Je to neškodné, keďže getter vracia `false`. Druhá časť (bod 5 „len") je nepresná: MediaActivity a
ViewPagerActivity skryté tiež nulujú a VPA:595 ich zapína. Bod 5 však v tej istej vete vymenúva MediaActivity a ViewPagerActivity medzi miestami, ktoré musia fungovať cez tie isté
vlastnosti, takže programátora to do omylu neuvedie.
DÔKAZ: MediaActivity.kt:312-316 a 326-328; ViewPagerActivity.kt:291 a :595; audit-3-plan.md:168, 173 (MediaActivity číta a zapisuje tempSkip*).
ÚPRAVA: e2a-1.md, Urob bod 3: za zoznam miest, kde sa `tempSkip*` prestanú nastavovať a čítať, doplň: „…a odstráň aj mŕtve čítanie `tempSkipDeleteConfirmation` a zápisy `tempSkip*
= false` v `MediaActivity.kt:312-316, 326-328` (nulovanie `temporarilyShowHidden` tam ostáva)." Bod 5: „nulujú sa len pri čerstvom štarte hlavnej obrazovky, pri jej zániku a
oneskorene po odchode (`MA:282-286, 1306-1328`)" nahraď textom: „nulujú sa pri štarte a zániku hlavnej obrazovky a oneskorene po odchode z nej (`MA:282-286, 1306-1328`), skryté aj
v albume (`MedA:312-316, 326`) a v prehliadači (`VPA:291`; `VPA:595` ich zapína)".

## fakty-kod-10 platí=False P3
PREČO: Opísaný scenár neplatí. Po „otvorí album a vráti sa" (Späť) sa MediaActivity zničí a jej `onDestroy` zruší všetky odložené správy vlastného handlera (`MedA:333`), takže k
odloženému nulovaniu nedôjde. Kým je album otvorený, MainActivity je v onStop a sama si naplánuje nulovanie skrytých aj vylúčených o 5 minút (`MA:1306-1318`). Prepínač vylúčených
sa teda po 5 minútach v albume vypína už dnes, pridané nulovanie v albume nič nové neprináša. Zvyšné prípady (Domov z albumu, prehliadač nad albumom) majú dnes rovnaké správanie aj
pri skrytých a vzor „vrátane nulovania pri odchode" je zámer zadania.
DÔKAZ: MediaActivity.kt:322-335 (`mTempShowHiddenHandler.removeCallbacksAndMessages(null)` v onDestroy, :333); MainActivity.kt:1306-1318 (onStop hlavnej obrazovky plánuje nulovanie
`temporarilyShowExcluded` o SHOW_TEMP_HIDDEN_DURATION); MediaActivity.kt:222-225 (onStart ruší len vlastný handler).
ÚPRAVA: 

## fakty-kod-11 platí=True P3
PREČO: Tvrdenie platí. Pri `allowMetered = false` na mobilných dátach `allTasks` zapíše chybu `a3_clip_metered_skipped`. `fail()` ju uloží natrvalo a zmaže ju až ďalšie spustenie
úlohy CLIP. Riadok stavu ukazuje chybu prednostne pred percentami. Používateľ, ktorý si výslovne zvolil „Spustiť bez hľadania predmetov", tak vidí chybu s radou „potvrď sťahovanie
v Nastaveniach". Návrh oponenta sľúbiť v texte doplnenie na Wi-Fi nepreberám, kým nie je overený (`ClipModelPolicy.autoClip` vyžaduje `inUse`).
DÔKAZ: IndexingService.kt:244-251 (`fail(TASK_CLIP, getString(R.string.a3_clip_metered_skipped))`); IndexingService.kt:706-723 (trvalé uloženie `KEY_LAST_ERROR`) a :470 (zmaže sa
až pri ďalšom spustení tej istej úlohy); MainActivity.kt:906-908 (`error != null -> index_overview_error`); values/strings_a3.xml:12; helpers/ClipModelPolicy.kt:10-11.
ÚPRAVA: e2a-2.md, Urob bod 1, druhá odrážka: za vetu o voľbe „Spustiť bez hľadania predmetov" doplň: „Pozor: pri `allowMetered = false` služba zapíše trvalú chybu
`a3_clip_metered_skipped` (`IS:250`, `:706-723`) a riadok stavu ju ukazuje namiesto percent, kým sa úloha CLIP znova nespustí. Text voľby nesmie sľubovať, že sa hľadanie predmetov
doplní samo, ak si to neoveril v `ClipModelPolicy.autoClip`. `IndexingService` nemeň. Ak sa to nedá pravdivo vyriešiť textom (napr. tak, aby `a3_clip_metered_skipped` po výslovnej
voľbe neznel ako chyba), napíš to do výsledku ako riziko."

## fakty-kod-12 platí=True P3
PREČO: Obe časti platia. (a) `gotDirectories` siaha až po `MA:2409` a `setupAdapter` volá viackrát (2114, 2241, 2279, 2357). Zoznam, ktorý mriežka naozaj dostane, je `dirsToShow` v
`setupAdapter` (po zoskupení a filtri textu). Rozsah `MA:2090-2165` je len začiatok. (b) „Nie je zamknutý" zvádza na kontrolu presnej cesty, pravidlo 2 vyžaduje aj zamknutého
predka. Návrh oponenta `Visibility.isLocked(cesta)` je však CHYBNÝ: `isLocked` a `lockedFolderOf` berú cestu SÚBORU a kontrolujú `parentOf(path)`. S cestou priečinka
`…/Pictures/Sfera` by skontrolovali len `…/Pictures` a predkov, nie Sfera samotnú.
DÔKAZ: MainActivity.kt:2090-2114, 2406 (koniec gotDirectories, `mDirs = dirs.clone()`), 2412 (ďalšia funkcia); MainActivity.kt:2472-2531 (setupAdapter: `getDirsToShow(…,
mCurrentPathPrefix)`, filter `textToSearch`, `updateDirs(dirsToShow)`); helpers/VisibilityRules.kt:50-53 (`isLocked(path) = lockedFolderOf(path) != null`, `lockedFolderOf(path) =
lockedFolder(parentOf(path))`), :56-63 (lockedFolder kontroluje priečinok aj predkov); helpers/Visibility.kt:33-37.
ÚPRAVA: e1a-2.md, Urob bod 1, odrážka „Rozhoduj zo SKUTOČNÉHO zoznamu": „(po `gotDirectories`, `MA:2090-2165`)" nahraď textom: „(zoznam `dirsToShow`, ktorý `setupAdapter`,
`MA:2472-2531`, odovzdá adaptéru pri prázdnom `mCurrentPathPrefix`; `setupAdapter` sa volá viackrát, napoj sa naň, nie na jedno miesto v `gotDirectories`)". V tabuľke, riadok
Sféry: „a nie je zamknutý (D3)" nahraď textom: „a nie je zamknutý ani on, ani jeho predok (D3, pravidlo 2). Pozor: `Visibility.isLocked`/`lockedFolderOf` berú cestu SÚBORU
(`VisibilityRules.kt:50-53` kontroluje `parentOf`), preto pre priečinok použi `VisibilityRules.lockedFolder(cesta)` (`:56`) alebo `Visibility.isLocked("$cesta/x")`."

## fakty-kod-13 platí=True P3
PREČO: Tvrdenie platí. `special_count` sa zapisuje počas skenu a `Visibility` vtedy berie do úvahy aj `temporarilyShowHidden`. Vylúčené a zamknuté sa síce filtrujú vždy, no len
podľa stavu v čase skenu. Po neskoršom zamknutí priečinka alebo po skončení dočasného zobrazenia skrytých číslo na čipe ráta fotky, ktoré už nie sú viditeľné. Zadanie tvrdí „vzniká
až po filtri viditeľnosti" bez výhrady a A16 podmieňuje číslo práve týmto overením. Zmena SpecialActivity v E1a nie je zakázaná (nie je v „NESIAHAJ na").
DÔKAZ: SpecialActivity.kt:147-152 (`saveSpecialCount` zapisuje `found…distinct().size`), :154-165 (`Visibility(this)` pri skene); helpers/Visibility.kt:42-50 (`showHidden =
config.showHiddenMedia || config.temporarilyShowHidden`); rozhodnutia-ui.md:99 (A16).
ÚPRAVA: e1a-1.md, Urob bod 3 Hľadať, a e1a-2.md, tabuľka, čip Špeciálne fotky: „(vzniká až po filtri viditeľnosti, `K/activities/SpecialActivity.kt:147-158`)" nahraď textom:
„(vzniká po filtri viditeľnosti, ale je to stav POSLEDNÉHO skenu: ak sken bežal pri zapnutom „Dočasne zobraziť skryté", ráta aj skryté fotky. Uprav `saveSpecialCount`, aby pri
`config.temporarilyShowHidden` počet nezapísal, a ukáž číslo len z takto zapísanej hodnoty. To, že po neskoršom zamknutí priečinka je číslo do ďalšieho skenu zastarané, napíš do
rizík.)"

## fakty-kod-14 platí=True P3
PREČO: Platí len čiastočne. Oponent meral dĺžku v bajtoch (awk), slovenské znaky sa tak rátali dvakrát. V znakoch sú `MA:706` (≤120) a `MA:1131` (≤120) v poriadku. Nad 120 znakov
je v presúvanom kóde okrem `MA:1062` aj komentár `MA:548` (124 znakov, nad `setupExplorePage`). Dnes je v detekt-baseline, ale baseline je viazaná na MainActivity, takže po presune
do karty prestane platiť. Ostatné dlhé riadky (374, 386, 1562, 1648, 2225, 2243, 2424, 2536, 2662) sú v kóde, ktorý ostáva v MainActivity (A19, OD-1).
DÔKAZ: Python počet znakov MainActivity.kt: 548 → 124, 1062 → 129, 706 a 1131 ≤ 120; detekt.yml:38-42 (MaxLineLength 120, vynechané len package a import); app/detekt-baseline.xml:
`MaxLineLength:MainActivity.kt$MainActivity$// Stránka Preskúmať: rozcestník…`.
ÚPRAVA: e1a-1.md, Urob bod 2, odrážka **Detekt**: „dlhý riadok `MA:1062` zalom" nahraď textom: „dlhé riadky v presúvanom kóde zalom, vrátane komentárov (dnes `MA:548` – komentár
nad `setupExplorePage`, je v baseline len pre MainActivity – a `MA:1062`; dĺžka sa ráta v znakoch). Zoznam nie je úplný, rozhoduje beh `:app:detekt`".

## fakty-kod-15 platí=True P3
PREČO: Tvrdenie platí. V ⋮ hlavnej obrazovky položka Čo je nové nie je. Otvára ju riadok Nastavení (`setupChangelog` → ChangelogActivity), prípadne automatický dialóg pri štarte.
Formulácia „správanie ako dnešné položky ⋮" pre tento riadok nemá vzor. Riziko je malé, lebo E0′ má v Destinations cieľ „čo je nové" (e0-1.md:38), ale programátor nevie, ktoré
správanie má napodobniť (aktivita, alebo dialóg `checkWhatsNewDialog`).
DÔKAZ: res/menu/menu_main.xml (id: open_camera, sphere_capture, show_all, sort, filter, change_view_type, temporarily_show_*, stop_showing_*, set_as_default_folder,
create_new_folder, open_recycle_bin, column_count, settings, about, more_apps_from_us – bez Čo je nové); SettingsActivity.kt:1589-1592; MainActivity.kt:341; e0-1.md:38.
ÚPRAVA: e1a-1.md, Urob bod 3 Viac: „riadky **Čo je nové**, **Nastavenia**, **O aplikácii** (cez `Destinations`, správanie ako dnešné položky ⋮)" nahraď textom: „riadky **Čo je
nové** (cez `Destinations` otvorí ChangelogActivity ako dnešný riadok Nastavení `settings_changelog_holder`, `SA:1589-1592`; automatický dialóg pri štarte `MA:341` ostáva),
**Nastavenia** a **O aplikácii** (cez `Destinations`, správanie ako dnešné položky ⋮)".

## fakty-kod-16 platí=True P3
PREČO: Tvrdenie platí. Pri jednom priečinku MainActivity ukáže hlášku `deleting_folder` („Odstraňuje sa priečinok „X"") aj vtedy, keď obsah ide do Koša. Pri viacerých priečinkoch
sa Kôš a natrvalo rozlišujú. E2a krok 3 (r. 30) zmení nanajvýš sloveso, E1a krok 3 len prevezme rozhodnutie a „správanie sa nesmie zmeniť". Nikto hlášku nezosúladí s novým
potvrdením „pôjdu do Koša". Kľúč `deleting_folder` používa aj `removeTempFolder` (audit-4 r. 45, skutočné vymazanie prázdneho priečinka), preto pre Kôš treba iný kľúč, nie prepis
tohto. Drobná oprava: text je vo `values-sk/strings_commons_sk.xml:48`, nie :50.
DÔKAZ: MainActivity.kt:1740-1752 (`fileDirItems.size == 1` → `deleting_folder` bez ohľadu na `useRecycleBin`); MainActivity.kt:1755-1767 (pri viacerých `moving_items_into_bin` /
`delete_items`); values-sk/strings_commons_sk.xml:48; audit-4-mazanie-dialogy.md:105 (deleting_folder aj pri removeTempFolder).
ÚPRAVA: e1a-3.md, Urob bod 3: pred vetu „Správanie sa nesmie zmeniť" doplň: „Aj hlášku pri jednom priečinku (`MA:1742-1752`) ber z toho istého rozhodnutia DeletePolicy: pri Koši
nový kľúč v `strings_e1a.xml` (napr. „Priečinok „%s" sa presúva do Koša"), pri natrvalo ostáva `deleting_folder`. Kľúč `deleting_folder` neprepisuj, používa ho aj
`removeTempFolder`. Toto je jediná povolená zmena hlášok v `deleteFolders`."

## fakty-kod-17 platí=True P3
PREČO: Tvrdenie platí. `skipDeleteConfirmation` nie je v `helpers/Config.kt` appky, je to vlastnosť `BaseConfig` z commons (audit-3-plan to sám uvádza). Programátor ju v Config.kt
nenájde a mohol by ju tam pridať a zatieniť. Zmeniť ju v appke nemôže.
DÔKAZ: helpers/Config.kt:18 (`class Config … : BaseConfig`), v Config.kt žiadny výskyt `skipDeleteConfirmation` (len `tempSkip*`, :418-424); audit-3-plan.md:164 (definícia v
commons `BaseConfig.class`).
ÚPRAVA: e2a-1.md, Urob bod 3, posledná veta: „Pole `skipDeleteConfirmation` v Config ostáva kvôli exportu a importu nastavení." nahraď textom: „Vlastnosť `skipDeleteConfirmation`
je v knižnici commons (`BaseConfig`), v appke ju nepridávaj ani neprekrývaj. Ostáva kvôli exportu a importu nastavení (`SA:2146, 2292`), mazanie ju už nečíta."
