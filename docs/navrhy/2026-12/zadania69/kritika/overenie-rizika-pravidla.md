# overenie-rizika-pravidla
SÚHRN: Prešiel som všetkých 13 nálezov proti zadaniam a kódu (strom 796bd5fdc). Všetky 13 sa potvrdili, pri piatich som opravil navrhovaný text úpravy a pri jednom znížil
závažnosť.

- **P1 – nález 1:** Vzor `MedA:866-881` zapína zobrazenie po hesle na SKRYTÉ priečinky (`handleHiddenFolderPasswordProtection`, `GrantAllFilesDialog`). Heslo na
vylúčené priečinky tak obíde. Správny vzor je `MA:1715-1723` s `handleExcludedFolderPasswordProtection`.
- **P2 – nálezy 2–7, 9, 10:**
  - **Nálezy 2 a 3 riešim spolu.** Prepínač
vylúčených má v albume účinok len v režime „Zobraziť všetko“ (`MediaFetcher.kt:104` sa uplatní len v `getFoldersToScan`). Položku teda treba ukazovať len pri `mShowAll`. Potom
stačí doplniť príznak do `onStop` a do vetvy `config.showAll` v `onDestroy`; oponentovo pole „kto príznak zapol“ netreba. Prechod `GetMediaAsynctask` na `Visibility` som zamietol:
podpriečinky zamknutých sa v tomto režime ukazujú už dnes rovnako ako na hlavnej obrazovke a zmena by šla mimo zadania (OD-5).
  - **Nález 4:** doplnil som, že pri jednej úlohe
služba `EXTRA_ALLOW_METERED` ignoruje a vždy beží s `true` (`IS:198-200`). Dymový test so simulovanou mobilnou sieťou nedávam ako povinný, lebo som ho v Robolectricu neoveril.
  -
**Nález 5 (ľahký profil):** platí, už dnešné Nastavenia sa pri ľahkom profile pýtajú na sťahovanie modelu, ktoré sa nestane.
  - **Nález 6:** platí, mazanie priečinkov presúva len
súbory priamo v priečinku, nie počet z mriežky.
  - **Nález 7:** platí hlavne pre kartu Spomienka (brzda 30 min). Fotky sa obnovia aj tak, lebo 5 min > 2 min.
  - **Nález 9:**
zjednodušil som (prefs `temp_skip_*` už stráži test Config z bodu 3; N1 dymovým testom, inak do `not_verified`).
  - **Nález 10:** oponent uviedol metódy, ktoré v `Visibility`
neexistujú (`isFolderVisible`, `lockedFolder`). Opravil som to na `isLocked(File(cesta, "x").path)`.
- **P3 – nálezy 8, 11, 12, 13:**
  - Nález 8 som znížil z P2 na P3: je to
nejasná veta, nie nevykonateľný rozpor. Opravil som aj zoznam súborov: `SearchActivity` `deletion_confirmation` nepoužíva.
  - Nález 13 som sformuloval presne (`special_count` sa
pri dočasnom zobrazení skrytých nezapisuje).

Nové overené chyby mimo oponentových nálezov som nenašiel. Postreh, že jedna úloha a „chýba len model“ ignorujú `allowMetered`, som
zapracoval do nálezu 4.

Neoveril som (len zo zadania alebo auditu, nie čítaním kódu): či Robolectric zvládne simulovať mobilnú sieť pre `ClipModels.isMeteredNetwork` a dymový test
N1 s presunom do Koša; volajúcich `getCachedDirectories` (`WidgetConfigureActivity.kt:67`, `PickDirectoryDialog.kt:185`) som nečítal, beriem ich z oponenta a auditu P8.

## rizika-pravidla-1 platí=True P1
PREČO: Platí. Zadanie odkazuje na vzor `tryToggleTemporarilyShowHidden`. Ten zapína príznak cez `handleHiddenFolderPasswordProtection` a na Androide 11+ bez prístupu ku všetkým
súborom ukáže `GrantAllFilesDialog`. Heslo na vylúčené priečinky (`isExcludedPasswordProtectionOn`) tak obíde. Správny vzor je v MainActivity
(`handleExcludedFolderPasswordProtection`). Nič v SPOLOCNE ani v A1–A30 to nerieši. Veta „Zamknuté priečinky… bez odomknutia“ hovorí o zamknutých, nie o hesle na vylúčené.
DÔKAZ: MediaActivity.kt:866-878 `if (isRPlus() && !isExternalStorageManager()) GrantAllFilesDialog(this) else handleHiddenFolderPasswordProtection {
toggleTemporarilyShowHidden(true) }`; MainActivity.kt:1715-1723 `handleExcludedFolderPasswordProtection { toggleTemporarilyShowExcluded(true) }`; extensions/Activity.kt:1016-1017
`if (config.isExcludedPasswordProtectionOn) SecurityDialog(... excludedPasswordHash ...)`.
ÚPRAVA: e2a-2.md, bod 4: nahradiť „podľa vzoru skrytých (`MedA:866-881`, viditeľnosť `MedA:381`)“ textom: „Zapínaj ROVNAKO ako hlavná obrazovka (`MA:1715-1731`): zapnutie len cez
`handleExcludedFolderPasswordProtection { … }` (`K/extensions/Activity.kt:1016`), NIE cez `handleHiddenFolderPasswordProtection` ani `GrantAllFilesDialog` zo vzoru skrytých.
Vypnutie je bez hesla. Test: pri `isExcludedPasswordProtectionOn = true` sa príznak bez úspešného zadania hesla nezapne.“

## rizika-pravidla-2 platí=True P2
PREČO: Platí. `onStop` v albume naplánuje nulovanie len pri `temporarilyShowHidden || tempSkipDeleteConfirmation`. `onDestroy` toto naplánovanie zruší a príznaky nuluje len pri
`config.showAll`. V bežnom albume (napríklad otvorenom z widgetu) by zapnutý príznak vylúčených po Späť ostal v pamäti procesu. Zadanie len odkazuje na rozsah riadkov a nepovie, že
príznak treba dať do podmienky aj do nulovania v `onDestroy`. Navrhované pole „kto príznak zapol“ je však zbytočne zložité. Ak sa položka obmedzí na režim „Zobraziť všetko“ (nález
3), album je koreňom úlohy a vetva `config.showAll` v `onDestroy` stačí. Príznak zapnutý na hlavnej obrazovke sa tak neprepíše, lebo MainActivity v tom režime už neexistuje
(`MA:1669-1680` volá `finish()`).
DÔKAZ: MediaActivity.kt:312-321 (podmienka bez `temporarilyShowExcluded`); MediaActivity.kt:324-333 (`if (config.showAll && !isChangingConfigurations) {...}` a potom
`mTempShowHiddenHandler.removeCallbacksAndMessages(null)`); MainActivity.kt:1669-1680 `showAllMedia()` → `finish()`; Context.kt:860 a PickDirectoryDialog/WidgetConfigure čítajú
príznak (podľa oponenta, potvrdené cez audit P8).
ÚPRAVA: e2a-2.md, bod 4: nahradiť „vrátane nulovania pri odchode (`MedA:312-326`)“ textom: „Príznak `temporarilyShowExcluded` pridaj do podmienky aj do tela oneskoreného nulovania
v `onStop` (`MedA:312-317`) a do nulovania v `onDestroy` vo vetve `config.showAll && !isChangingConfigurations` (`MedA:326-329`). Keďže položka je len v režime „Zobraziť všetko“
(pozri nižšie), album je vtedy koreňom úlohy a toto nulovanie stačí. Test: po `finish()` albumu v režime „Zobraziť všetko“ je `config.temporarilyShowExcluded == false`.“

## rizika-pravidla-3 platí=True P2
PREČO: Druhá časť platí a je podstatná. V bežnom albume `getFilesFrom(mPath)` vylúčenie nečíta, príznak má účinok len v `getFoldersToScan`, teda len pri `mShowAll`. Položka podľa
vzoru viditeľnosti `MedA:381` by sa ukazovala aj tam, kde nič neurobí. Prvá časť (podpriečinok zamknutého priečinka) je pravdivá, ale nie je novým únikom. V režime „Zobraziť
všetko“ sa podpriečinky zamknutých ukazujú už dnes a hlavná obrazovka zamyká tiež len presnou cestou (VisibilityRules to výslovne uvádza: „prísnejšie než hlavná obrazovka“).
Prechod `GetMediaAsynctask` na `Visibility` by zmenil správanie režimu „Zobraziť všetko“ mimo zadania (OD-5, pravidlo 7), preto ho do zadania nedávam. Požiadavku „zamknuté bez
odomknutia“ už spĺňa filter `GetMediaAsynctask.kt:41` (presná zhoda). Treba ju len pomenovať a otestovať.
DÔKAZ: GetMediaAsynctask.kt:40-41 (`if (showAll) … filter { … && !context.config.isFolderProtected(it) }`), :53-57 (bežný album `getFilesFrom(mPath, …)`); MediaFetcher.kt:104-108
(vylúčenie len v `getFoldersToScan`); MediaActivity.kt:460 `mShowAll = showAll && mPath != RECYCLE_BIN && !isSmartAlbumPath(mPath)`; VisibilityRules.kt:13 komentár „ZAMKNUTÝ
priečinok skryje aj všetky svoje podpriečinky (prísnejšie než hlavná obrazovka …)“.
ÚPRAVA: e2a-2.md, bod 4: doplniť: „Obe položky ukazuj LEN v režime „Zobraziť všetko“ (`mShowAll`, `MedA:460`). V bežnom albume vylúčenie nemá účinok: `getFilesFrom(mPath)` ho
nečíta, `K/helpers/MediaFetcher.kt:104` sa uplatní len v `getFoldersToScan`. Zamknuté priečinky v tomto režime vyraďuje `K/asynctasks/GetMediaAsynctask.kt:41`
(`isFolderProtected`). Ten filter nemeň ani neobchádzaj. Test: priečinok zamknutý a zároveň vylúčený sa ani po zapnutí položky v zozname na prehľadanie neobjaví.“

## rizika-pravidla-4 platí=True P2
PREČO: Platí. Pri `TASK_ALL` služba zaradí úlohu hľadania predmetov podľa siete v čase štartu (`allTasks`). Či sa smie sťahovať, posudzuje až pri behu úlohy (`modelDownloadOk`,
`run.allowMetered`). Nastavenia dnes na Wi-Fi posielajú `true`, Domov `false`. Zadanie pre Wi-Fi hodnotu nepredpisuje, hoci test ju žiada. Doplnok: pri jednej úlohe služba
`EXTRA_ALLOW_METERED` ignoruje a vždy použije `true` (`IS:198-200`). Stĺpec allowMetered v tabuľke má teda pre jednu úlohu a pre „chýba len model“ (`TASK_CLIP`) len informatívnu
hodnotu a programátor by mal vedieť, že ju neovláda. Dymový test s ShadowConnectivityManager nedávam ako povinný, lebo `ClipModels.isMeteredNetwork` som v Robolectricu neoveril.
DÔKAZ: IndexingService.kt:189-195 (`allowMetered = intent?.getBooleanExtra(EXTRA_ALLOW_METERED, false)`); :198-200 (`else -> launch(listOf(task), …, Launch(false, allowMetered =
true, …))`); :243-250 (`allTasks`: na Wi-Fi pridá TASK_CLIP); :575-576 a :657-663 (`modelDownloadOk` číta `isMeteredNetwork` pri behu); SettingsActivity.kt:1438-1450 (`allowMetered
= true`, na Wi-Fi rovno `begin()`); MainActivity.kt:709-711 (bez extra = false); strings_a3.xml:10 „~600 MB“.
ÚPRAVA: e2a-2.md, bod 1: za vetu „Na Wi-Fi alebo so stiahnutým modelom: „Spustiť“ a „Zrušiť“.“ doplniť: „„Spustiť“ pri „všetko“ (`TASK_ALL`) posiela VŽDY `allowMetered = false`, aj
v Nastaveniach (dnes `SA:1440` posiela `true`). Služba sieť posudzuje až pri behu úlohy (`IS:575, 657-663`), takže súhlas so sťahovaním cez mobilné dáta smie dať len tlačidlo
„Stiahnuť a spustiť“ ukázané na mobilných dátach. Pri jednej úlohe a pri „chýba len model“ služba `EXTRA_ALLOW_METERED` ignoruje a beží s `true` (`IS:198-200`) – IndexStartFlow to
nemení, len to v teste zapíše. V `IndexStartFlowTest` uveď očakávané `allowMetered` pre KAŽDÝ riadok tabuľky.“

## rizika-pravidla-5 platí=True P2
PREČO: Platí. Pri ľahkom profile `allTasks` vráti zoznam bez úlohy hľadania predmetov. Pri „všetko“ sa teda model nestiahne bez ohľadu na sieť a `allowMetered`. Vstup v zadaní („či
úloha potrebuje model hľadania“) to síce teoreticky pokrýva, ale tabuľka testu „druh × model × sieť“ profil vynecháva. Programátor tak `TASK_ALL` spojí s potrebou modelu, dialóg
povie nepravdu o sťahovaní ~600 MB a na mobilných dátach ponúkne „Stiahnuť a spustiť“, ktoré nič nestiahne. Už dnešné Nastavenia pri ľahkom profile na mobilných dátach túto
nepravdivú otázku ukazujú (`SA:1446-1449`).
DÔKAZ: IndexingService.kt:237-239 `// ľahký profil CLIP nespúšťa — netreba ani sťahovať model …` / `if (currentProfile() == ProcessingPolicy.Profile.LIGHT) return list`;
IndexingService.kt:257 `currentProfile()`; SettingsActivity.kt:1431-1433 (komentár o ľahkom profile pri „chýba len model“).
ÚPRAVA: e2a-2.md, bod 1: do vstupu čistej funkcie doplniť „profil spracovania (`ProcessingPolicy.Profile`; pri ľahkom profile `TASK_ALL` úlohu hľadania predmetov nezaradí ani model
nestiahne, `IS:237-239`)“ a pravidlo: „Pri ľahkom profile dialóg pre „všetko“ o modeli ani jeho veľkosti NEHOVORÍ, má len „Spustiť“ a „Zrušiť“ a posiela `allowMetered = false`. Ak
chýba len model, ide druh „chýba len model“ (`TASK_CLIP` beží aj pri ľahkom profile). Do tabuľky `IndexStartFlowTest` pridaj stĺpec profil (ľahký / iný).“

## rizika-pravidla-6 platí=True P2
PREČO: Platí. `MainActivity.deleteFolders` presunie len mediálne súbory priamo v priečinku (bez rekurzie), podľa Filtra médií a bez skrytých pri vypnutom zobrazení skrytých.
Mriežka ukazuje `subfoldersMediaCount`, teda počet aj s podpriečinkami. Zoskupený rodič bez vlastných médií nepresunie nič. Pri viacerých vybraných priečinkoch
`handleLockedFolderOpeningForFolders` zamknuté potichu vyradí. Text „(N)“ a „z N priečinkov“ by podľa zadania nemal pravdivý zdroj.
DÔKAZ: MainActivity.kt:1769-1784 (`File(it.path).listFiles()` + filter `isMediaFile`, `showHidden`, `filter and TYPE_*`); DirectoryAdapter.kt:917 `photoCnt.text =
directory.subfoldersMediaCount.toString()`; Context.kt:327 `mediaCnt = subDirs.sumOf { it.mediaCnt }` a :487 `subfoldersMediaCount += child.mediaCnt`; DirectoryAdapter.kt:741-751
(`folders.filter { !config.isFolderProtected(it) }` pri viacerých).
ÚPRAVA: e2a-1.md, bod 4, odrážka „do Koša“: doplniť: „Text opisuje, čo naozaj urobí `MainActivity.deleteFolders` (`MA:1769-1784`): presunú sa len fotky a videá PRIAMO v priečinku,
podľa Filtra médií a bez skrytých. Podpriečinky ostanú. Počet z mriežky (`subfoldersMediaCount`, `DA:917`) NEPOUŽÍVAJ. Bez ďalšieho čítania disku počet fotiek neuvádzaj: „Fotky a
videá priamo v priečinku „X“ pôjdu do Koša. Podpriečinky ostanú.“ Pri viacerých priečinkoch číslo N počítaj len z nezamknutých (`DA:741-751`) a ak sú vo výbere zamknuté, pridaj
vetu „Zamknuté priečinky sa vynechajú.“ Čistá funkcia „ktoré cesty sa zmažú a čo sa vynechá“ vracia aj počet vynechaných zamknutých. Test pokryje aj zamknutý priečinok vo výbere.“

## rizika-pravidla-7 platí=True P2
PREČO: Platí. Dočasné zobrazenie skrytých sa vypína aj samo: oneskorene v `onStop` MainActivity (5 min), v `ViewPagerActivity.onDestroy` pri VIEW intente a v albume.
`visibilityChanged()` sa pritom nevolá. Fotky sa po návrate väčšinou obnovia aj tak, lebo 5 min > `RECENT_CACHE_MAX_AGE` 2 min. Karta Spomienka má však brzdu 30 min, takže fotka zo
skrytého priečinka na nej ostane. `Visibility` príznak číta. Navrhovaná úprava (zapamätať si hodnotu príznaku pri výpočte a pri `onShown`/`onResume` porovnať) je lacná a v rozsahu
E1a.
DÔKAZ: MainActivity.kt:1306-1317 (oneskorené nulovanie v `onStop`, bez obnovy obsahu); ViewPagerActivity.kt:290-291 `if (intent.extras?.containsKey(IS_VIEW_INTENT) == true)
config.temporarilyShowHidden = false`; MediaActivity.kt:312-317; Visibility.kt:48 `showHidden = config.showHiddenMedia || config.temporarilyShowHidden`; audit-2 B7; e1a-1 bod 2
(brzda `HOME_MEMORIES_MIN_INTERVAL` 30 min).
ÚPRAVA: e1a-1.md, bod 2: za „`visibilityChanged()` – z prepínača „Dočasne zobraziť skryté“ (`MA:1707-1713`).“ doplniť: „Držiak si ku každej cache (Fotky, Spomienka, počty) zapamätá
hodnotu `config.temporarilyShowHidden`, s ktorou vznikla. V `onShown` a `onResume` karty ju porovná s aktuálnou a pri rozdiele cache zneplatní BEZ ohľadu na brzdu. Tým sa pokryje
aj samočinné vypnutie (`MA:1306-1317`, `VPA:290-291`, `MedA:312-317`). Test čistej funkcie „je cache platná“: cache vznikla so skrytými, príznak je teraz vypnutý → neplatná aj 1 s
po výpočte.“

## rizika-pravidla-8 platí=True P3
PREČO: Platí čiastočne. `PcMarkedPrompt.kt:135` `deletion_confirmation` naozaj používa a zadanie ho zakazuje meniť (Nerob, A7). Veta „už mazanie appky nepoužíva“ je nejednoznačná,
lebo mazanie z PC je tiež mazanie v appke. Ide o nejasnosť, nie o nevykonateľný rozpor: programátor môže výnimku nahlásiť. Preto P3. Oponentov zoznam súborov je nepresný:
`SearchActivity` `deletion_confirmation` nepoužíva. Používajú ho MediaAdapter, ViewPagerActivity, PhotoPathsAdapter, DirectoryAdapter a PcMarkedPrompt.
DÔKAZ: grep `deletion_confirmation` v K/: MediaAdapter.kt:584, ViewPagerActivity.kt:1321, DirectoryAdapter.kt:682, PhotoPathsAdapter.kt:369, sync/PcMarkedPrompt.kt:135; e2a-3
Nerob: „Dialóg z PC … (`K/sync/PcMarkedPrompt.kt`, …) – samostatná línia v 0.69.1 (A7).“
ÚPRAVA: e2a-3.md, bod 1, posledná veta: nahradiť „(napr. `deletion_confirmation` už mazanie appky nepoužíva; …)“ textom: „(napr. `deletion_confirmation` už nepoužívajú
`MediaAdapter`, `ViewPagerActivity`, `PhotoPathsAdapter` ani `DirectoryAdapter`; jediné povolené použitie ostáva `K/sync/PcMarkedPrompt.kt:135`, ktorý sa mení až v 0.69.1 (A7) –
nemeň ho a zapíš ho do výsledku ako známu výnimku; …)“.

## rizika-pravidla-9 platí=True P2
PREČO: Platí. Dymový test s predvolenými nastaveniami ukáže potvrdenie aj na dnešnom kóde, takže chyby, ktoré E2a opravuje, nestráži. Ide o vetvu `skipDeleteConfirmation = true` a
vetvu po hesle (`MAd:549-555`, `VPA:1298-1304`, `DA:651-657`). Na telefóne sa nedá skúšať, preto je poistka dôležitá. Úprava oproti oponentovi: hodnoty `temp_skip_*` v uložených
prefs stráži už test Config z bodu 3 a netreba ich opakovať v dymovom teste. Statický zákaz „`tryEmptyRecycleBin` mimo vetvy EMPTY_BIN“ sa grepom vyjadruje ťažko. Pre N1 preto
žiadam dymový test, a ak ho Robolectric nezvládne (presun do Koša beží na vlákne na pozadí), zápis do `not_verified`.
DÔKAZ: MediaAdapter.kt:549-555 a ViewPagerActivity.kt:1298-1304 (`else if (config.tempSkipDeleteConfirmation || config.skipDeleteConfirmation) deleteFiles(...)`);
DirectoryAdapter.kt:651-657 (heslo → `deleteFolders()`, `config.skipDeleteConfirmation -> deleteFolders()`); DirectoryAdapter.kt:713-717 (slučka s `tryEmptyRecycleBin(false)`).
ÚPRAVA: e2a-1.md, bod 6: doplniť: „(1) Dymové testy mazania v albume a na Priečinkoch pusti aj s `config.skipDeleteConfirmation = true`: potvrdenie sa musí ukázať a pred potvrdením
sa nič nezmaže. (2) `DeletePatternTest` navyše zakáže v `MediaAdapter`, `ViewPagerActivity`, `PhotoPathsAdapter`, `DirectoryAdapter` a `SearchActivity` čítanie
`skipDeleteConfirmation`, `tempSkipDeleteConfirmation` a `tempSkipRecycleBin`. (3) N1: dymový test „Kôš s položkou + bežný priečinok vybrané spolu → Zmazať → potvrdiť → Kôš sa
nevysypal (`mediaDB.getDeletedMediaCount()` neklesol na 0)“. Ak to Robolectric nedovolí (presun beží na vlákne na pozadí), napíš to do `not_verified` a N1 stráži čistá funkcia.“

## rizika-pravidla-10 platí=True P2
PREČO: Platí. Zoznam mriežky aj `itemClicked` posudzujú zámok len presnou cestou, a pravidlo 2 v SPOLOCNE žiada pre každý nový čip spoločný filter. Pri zamknutom predkovi (napr.
`Pictures`) by sa čip Sféry ukázal a ťuk by otvoril priečinok bez PIN. To isté dnes robí aj mriežka (zámerne menej prísna), ale nový čip to opakovať nemá. Oponentova úprava uvádza
metódy, ktoré v `Visibility` neexistujú (`isFolderVisible`, `lockedFolder`). `Visibility` má `isLocked(path)` a `lockedFolderOf(path)`, ktoré berú cestu súboru a skúmajú jeho
priečinok aj predkov. Opravil som to.
DÔKAZ: VisibilityRules.kt:50-53 (`isLocked(path) = lockedFolderOf(path) != null`, „on sám alebo jeho predok“); Visibility.kt:33 `fun isLocked(path: String)` a :37 `fun
lockedFolderOf(path: String)`; MainActivity.kt:2062-2063 `itemClicked(path)` → `handleLockedFolderOpening(path)`; DirectoryAdapter.kt:741-751 (`isFolderProtected`, presná zhoda);
SPOLOCNE.md pravidlo 2.
ÚPRAVA: e1a-2.md, bod 1, riadok tabuľky Sféry, stĺpec „Ukáže sa“: za „a nie je zamknutý (D3)“ doplniť: „– zámok zisti spoločným filtrom vrátane predkov:
`Visibility(ctx).isLocked(File(cesta, "x").path) == false` (metóda skúma priečinok súboru aj jeho predkov, `K/helpers/Visibility.kt:33`, `VisibilityRules.kt:50-53`). Volaj ju na
vlákne na pozadí pri prepočte čipov, nie `config.isFolderProtected`. Ak je zamknutý predok (napr. `Pictures`), čip sa neukáže.“ Do bodu 4 (unit test čipov) pridať riadok „zamknutý
predok `Pictures` → čip Sféry chýba“.

## rizika-pravidla-11 platí=True P3
PREČO: Platí. `clearFavorites()` vymaže celé tabuľky obľúbených, teda aj fotky v skrytých, vylúčených a zamknutých priečinkoch. Počet v mriežke a v albume Obľúbené je po filtri
`Visibility`. Text s číslom N by o rozsahu zavádzal.
DÔKAZ: DirectoryAdapter.kt:719-721 `activity.mediaDB.clearFavorites()` / `activity.favoritesDB.clearFavorites()`; MediaFetcher.kt:310 `FAVORITES ->
Visibility(context).filterPaths(favoritePaths)`.
ÚPRAVA: e2a-1.md, bod 4, odrážka Obľúbené: zmeniť text na „Zrušiť označenie Obľúbené pri všetkých obľúbených fotkách a videách? Súbory ostanú na mieste.“ (bez čísla) a doplniť
vetu: „Akcia ruší označenie v celej databáze, aj pri fotkách, ktoré v zozname nevidno, preto text neuvádza počet z mriežky.“

## rizika-pravidla-12 platí=True P3
PREČO: Platí. Riadok viacjazyčného modelu má tri vetvy: zastavenie, stiahnutie pri chýbajúcom modeli a prepnutie zapnuté/vypnuté pri stiahnutom modeli. Zadanie výslovne rieši len
zastavenie. Prepnutie by programátor mohol obaliť dialógom „Spustiť spracovanie?“, čo by bola nepravda.
DÔKAZ: SettingsActivity.kt:1661-1681: `when { ClipMlModels.isRunning -> stop; !ClipMlModels.present(this) -> confirmClipDownloadOnMetered(getString(R.string.a3_clip_size_ml)) { …
TASK_CLIP_ML }; else -> prepnutie pref `clip_ml` }`; strings_a3.xml:11 `a3_clip_size_ml` „~540 MB“.
ÚPRAVA: e2a-2.md, bod 2: nahradiť „`SA:1672` (viacjazyčný model – dnes len otázka na mobilné dáta)“ textom: „`SA:1672` – LEN vetva „model chýba“ (`SA:1668-1675`) ide cez
IndexStartFlow ako jedna úloha `TASK_CLIP_ML` s veľkosťou `a3_clip_size_ml`. Zastavenie (`SA:1664-1667`) a prepnutie zapnuté/vypnuté pri stiahnutom modeli (`SA:1676-1681`) ostávajú
bez potvrdenia (voľba, A5).“

## rizika-pravidla-13 platí=True P3
PREČO: Platí. SpecialActivity počíta cez `Visibility`, ktorá berie aj `temporarilyShowHidden`. Počet uložený počas dočasného zobrazenia skrytých ostane v prefs trvalo a nový čip ho
bude ukazovať aj po skončení dočasného režimu. Unikne len počet skrytých (nie zamknutých či vylúčených) fotiek, preto P3. SpecialActivity nie je v zozname „NESIAHAJ“ línie E1a. E2a
v kroku 3 mení v tom istom súbore iný riadok (titulok, `:233`), takže zlúčenie je zvládnuteľné. Oponentova úprava („inak čip ostane bez čísla“) je nejasná, preto som ju sformuloval
presne.
DÔKAZ: SpecialActivity.kt:150-153 `saveSpecialCount()` → `prefs.edit().putInt("special_count", count)`; :157 `val visibility = Visibility(this)`; Visibility.kt:48 `showHidden =
config.showHiddenMedia || config.temporarilyShowHidden`; MainActivity.kt:614 (čítanie `special_count`).
ÚPRAVA: e1a-2.md, bod 1, riadok Špeciálne fotky, stĺpec Číslo: doplniť: „V `SpecialActivity.saveSpecialCount` (`K/activities/SpecialActivity.kt:150`) pridaj podmienku: pri
`config.temporarilyShowHidden` sa `special_count` NEZAPISUJE (ostane posledný počet bez skrytých). Inak by čip trvalo ukazoval počet so skrytými fotkami. Test čistej funkcie
„zapísať počet“: dočasne zobrazené skryté → nezapísať.“
