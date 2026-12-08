# kritik-rizika-pravidla
SÚHRN: Desať nálezov. Najzávažnejší je P1. Zadanie e2a-2 bod 4 hovorí, že album má dostať „Dočasne zobraziť vylúčené“ podľa vzoru skrytých. Ten vzor sa však pýta heslo na SKRYTÉ,
nie heslo na VYLÚČENÉ priečinky. Keby programátor vzor skopíroval, vylúčené fotky sa zobrazia bez správneho hesla. Hlavná obrazovka to robí správne (MA:1715-1723).
Ďalej P2:
– Nová
položka v albume sa pri odchode nevynuluje a mimo „Zobraziť všetko“ nič nerobí. „Zobraziť všetko“ zamknutý predok nevyfiltruje (GetMediaAsynctask:41 kontroluje len presnú cestu).
–
IndexStartFlow nepredpisuje allowMetered na Wi-Fi. Ak programátor skopíruje Nastavenia (true), riadok vo Viac môže pri postupnom behu neskôr stiahnuť asi 600 MB cez mobilné dáta.
Domov to dnes nerobí. Model sa preverí až pri štarte úlohy (IS:657-663).
– IndexStartFlow nepozná ľahký profil. Pri ňom TASK_ALL model nestiahne (IS:238-239), dialóg by teda
sľuboval niečo nepravdivé.
– Text pri mazaní priečinka „(N) pôjdu do Koša“ nesedí s tým, čo MainActivity naozaj presunie. Presunie len súbory priamo v priečinku, podľa filtra a
skrytých, a vynechá zamknuté. Mriežka pritom ukazuje počet aj s podpriečinkami.
– visibilityChanged() sa volá len pri ručnom prepnutí. Pri automatickom vypnutí „Dočasne zobraziť
skryté“ ostanú skryté fotky v cache Fotiek a Spomienky.
– Zadanie e2a-3 žiada overiť, že `deletion_confirmation` sa už nepoužíva. Dialóg z PC ho však používa (PMP:135) a ten sa
meniť nesmie, takže si zadania odporujú.
– Testy mazania podľa e2a-1 prejdú aj na dnešnom rozbitom kóde, lebo bežia s predvoleným nastavením. N1 nemá test, ktorý by strážil
skutočné správanie.
– Čip Sféry nejde cez spoločný filter viditeľnosti: zamknutý predok sa nepočíta.
Tri P3: nepravdivý počet pri zrušení Obľúbených, riadok viacjazyčného modelu má
aj prepínač a počet `special_count` môže obsahovať skryté fotky.
Mazanie: zo 45 ciest žiadna hlavná cesta po E2a a E1a kroku 3 nezmaže natrvalo bez potvrdenia. N1 je opravený pre
DirectoryAdapter.

## rizika-pravidla-1 P1 riziko | zadania69/e2a-2.md, bod 4 (Album ⋮ „Dočasne zobraziť vylúčené“)
PROBLÉM: Zadanie káže pridať prepínač „podľa vzoru skrytých (MedA:866-881)“. Tento vzor zapína zobrazenie po hesle na SKRYTÉ priečinky (a po žiadosti o prístup ku všetkým súborom),
nie po hesle na VYLÚČENÉ priečinky. Ak programátor spraví presne to, čo zadanie hovorí, v albume „Zobraziť všetko“ sa ukážu fotky z vylúčených priečinkov aj vtedy, keď má
používateľ zapnuté heslo len na vylúčené (alebo iné heslo). Je to obchádzka ochrany, teda únik cez filter viditeľnosti.
DÔKAZ: – Vzor v albume: MediaActivity.kt:866-876 `tryToggleTemporarilyShowHidden` → `GrantAllFilesDialog` / `handleHiddenFolderPasswordProtection {
toggleTemporarilyShowHidden(true) }`.
– Správny vzor pre vylúčené: MainActivity.kt:1715-1723 `tryToggleTemporarilyShowExcluded` → `handleExcludedFolderPasswordProtection {
toggleTemporarilyShowExcluded(true) }`.
– Pomocník: extensions/Activity.kt:1016-1017 `if (config.isExcludedPasswordProtectionOn)`.
– Zadanie hovorí len: „Zamknuté priečinky tým
nesmú byť dostupné bez odomknutia.“ O hesle na vylúčené mlčí.
ÚPRAVA: V e2a-2 bod 4 nahradiť „podľa vzoru skrytých (`MedA:866-881`)“ vetou: „Zapnutie rob ROVNAKO ako hlavná obrazovka (`MA:1715-1730`): `handleExcludedFolderPasswordProtection {
… }` (`K/extensions/Activity.kt:1016`), NIE `handleHiddenFolderPasswordProtection` ani `GrantAllFilesDialog` zo vzoru skrytých. Vypnutie je bez hesla. Test: pri
`isExcludedPasswordProtectionOn = true` sa bez zadania hesla príznak nezapne.“

## rizika-pravidla-2 P2 riziko | zadania69/e2a-2.md, bod 4, veta „vrátane nulovania pri odchode (MedA:312-326)“; súvisí s e2a-1 bod 5 (A10)
PROBLÉM: V albume sa pri odchode dnes reálne nič nenuluje. onStop naplánuje nulovanie o 5 minút, ale len pri `temporarilyShowHidden || tempSkipDeleteConfirmation`, nový príznak
vylúčených v podmienke nie je. onDestroy toto naplánovanie zruší a nuluje len v režime `showAll`.
Scenár: album otvorený z widgetu alebo odkazu na ploche (bez MainActivity) →
zapnúť „Dočasne zobraziť vylúčené“ → Späť. Príznak ostane zapnutý v pamäti procesu, kým proces žije. Medzitým ho čítajú zoznamy priečinkov v ďalších obrazovkách (výber priečinka
pri kopírovaní a presune, nastavenie widgetu), ktoré potom ukazujú vylúčené priečinky.
Opačný omyl je tiež možný: ak programátor dá nulovanie do onDestroy bez podmienky, vypne
príznak, ktorý zapla hlavná obrazovka (Priečinky), keď sa používateľ z albumu vráti. Ukončí sa tak uprostred práce.
DÔKAZ: – MediaActivity.kt:312 `if (config.temporarilyShowHidden || config.tempSkipDeleteConfirmation) { mTempShowHiddenHandler.postDelayed(…) }`.
– MediaActivity.kt:324-333:
onDestroy nuluje len `if (config.showAll && !isChangingConfigurations)`, potom `mTempShowHiddenHandler.removeCallbacksAndMessages(null)`.
– Kto číta príznak:
extensions/Context.kt:860 v `getCachedDirectories`; volajú ho WidgetConfigureActivity.kt:67 a PickDirectoryDialog.kt:185.
– Externé vstupy: audit-1 X8 a X9 (album je koreň úlohy
bez MainActivity).
ÚPRAVA: V e2a-2 bod 4 nahradiť „vrátane nulovania pri odchode (MedA:312-326)“ týmto odsekom: „Album si pamätá, či príznak zapol SÁM (pole aktivity, uložené aj v
`onSaveInstanceState`). Pri `onDestroy` (mimo `isChangingConfigurations`) vynuluje `temporarilyShowExcluded` len vtedy, keď ho zapol album. Príznak zapnutý na Priečinkoch nechá. Do
podmienky v `onStop` (`MedA:312`) pridaj aj `temporarilyShowExcluded`. Test (čistá funkcia „má album pri odchode nulovať“): album zapol → nuluje; zapla hlavná obrazovka → nenuluje;
otočenie → nenuluje.“

## rizika-pravidla-3 P2 riziko | zadania69/e2a-2.md, bod 4, veta „Zamknuté priečinky tým nesmú byť dostupné bez odomknutia.“
PROBLÉM: Veta nehovorí, ako sa to má zabezpečiť. Príznak vylúčených má účinok len v režime „Zobraziť všetko“ (zoznam priečinkov na prehľadanie). Tam sa zamknuté vyraďujú len
PRESNOU zhodou cesty (`isFolderProtected`). Podpriečinok zamknutého priečinka sa nevyradí, hoci spoločný filter (VisibilityRules) berie zámok aj od predka. Po zapnutí prepínača sa
tak ukážu aj vylúčené podpriečinky zamknutého priečinka bez PIN. Test so zamknutým priečinkom priamo vo výbere prejde, takže by šlo o test naoko.
Druhá vec: v bežnom albume (nie
„Zobraziť všetko“) prepínač nič nezmení, lebo `getFilesFrom(curPath)` vylúčenie nečíta. Položka by klamala.
DÔKAZ: – GetMediaAsynctask.kt:40-41 `if (showAll) { val foldersToScan = mediaFetcher.getFoldersToScan().filter { … && !context.config.isFolderProtected(it) }` (presná zhoda).
–
MediaFetcher.kt:104 `val excludedPaths = if (config.temporarilyShowExcluded) HashSet() else config.excludedFolders` (len v `getFoldersToScan`).
– VisibilityRules.kt:50-53
`isLocked(path) = lockedFolderOf(path) != null`, „zamknutý priečinok (on sám alebo jeho predok)“.
ÚPRAVA: V e2a-2 bod 4 doplniť: „Položku ukazuj len v režime „Zobraziť všetko“ (`mShowAll`). V bežnom albume vylúčenie nemá účinok (`MediaFetcher.kt:104` sa číta len v
`getFoldersToScan`). Zoznam priečinkov v `GetMediaAsynctask.kt:41` filtruj spoločným filtrom `Visibility(context)` (zámok vrátane predka, `VisibilityRules.lockedFolder`), nie len
`isFolderProtected`. Test: zamknutý `A`, vylúčený `A/B` s fotkou, zapnutý príznak → fotka z `A/B` v „Zobraziť všetko“ nie je.“

## rizika-pravidla-4 P2 riziko | zadania69/e2a-2.md, bod 1, odsek „Najviac JEDEN dialóg“, veta „Na Wi-Fi alebo so stiahnutým modelom: „Spustiť“ a „Zrušiť“.“; e1a-3.md, bod 2
(riadok stavu vo Viac)
PROBLÉM: Pri „všetko“ na Wi-Fi s chýbajúcim modelom zadanie nepovie, aké `allowMetered` má „Spustiť“ poslať. Test v tabuľke (druh × model × sieť → allowMetered) nemá pre Wi-Fi
predpísanú hodnotu. Či sa smie sťahovať, služba posudzuje až pri štarte úlohy hľadania predmetov. Pri postupnom behu to môže byť o hodiny neskôr, keď už telefón nie je na Wi-Fi.
Nastavenia dnes na Wi-Fi posielajú `true`, Domov `false`. Ak programátor zjednotí podľa Nastavení, riadok vo Viac (dnešný Domov) stiahne model ~600 MB cez mobilné dáta bez otázky.
Dnes Domov toto nikdy nespraví.
Dymový test prejde, aj keď je to zle: Robolectric beží v jednom stave siete a tlačidlá dialógu s mobilnými dátami sa nikde neťukajú.
DÔKAZ: – IndexingService.kt:189-195: `TASK_ALL` → `allowMetered = intent?.getBooleanExtra(EXTRA_ALLOW_METERED, false)` → `Launch(false, allowMetered, …)`, `sequential =
!IndexPerf.parallel(this)`.
– IndexingService.kt:657-663 `modelDownloadOk(...)`: `metered = isMeteredNetwork(this)` sa číta pri behu úlohy, `allowMetered = run.allowMetered`.
–
SettingsActivity.kt:1438-1450: `begin` s `allowMetered = true`; na Wi-Fi ho `confirmClipDownloadOnMetered` spustí rovno (1538-1541).
– MainActivity.kt:709-711: Domov štartuje
`TASK_ALL` bez `allowMetered` (= false).
– strings_a3.xml:10 `a3_clip_size_main` „~600 MB“.
ÚPRAVA: V e2a-2 bod 1 za vetu „Na Wi-Fi alebo so stiahnutým modelom: „Spustiť“ a „Zrušiť“.“ doplniť: „„Spustiť“ na Wi-Fi posiela pri `TASK_ALL` VŽDY `allowMetered = false` (aj v
Nastaveniach, dnes `SA:1440` posiela `true`). Služba sa na sieť pýta až pri štarte úlohy (`IS:657-663`), takže súhlas so sťahovaním cez mobilné dáta smie dať len tlačidlo „Stiahnuť
a spustiť“, ktoré sa ukáže na mobilných dátach. V `IndexStartFlowTest` uveď pre KAŽDÝ riadok tabuľky očakávané `allowMetered`. Dymový test: s mobilnými dátami
(ShadowConnectivityManager / ShadowNetworkCapabilities) ťuk na „Spustiť bez hľadania predmetov“ → v intente služby `EXTRA_ALLOW_METERED = false`; na „Stiahnuť a spustiť“ → `true`.
Na Wi-Fi → `false`.“

## rizika-pravidla-5 P2 nepravda | zadania69/e2a-2.md, bod 1, vstup čistej rozhodovacej funkcie IndexStartFlow (druh štartu, model, sieť)
PROBLÉM: Vstup nepozná profil spracovania. Pri ľahkom profile „všetko“ (TASK_ALL) úlohu hľadania predmetov vôbec nezaradí a model nestiahne. Podľa zadania by dialóg napriek tomu
povedal, že stiahne model aj s veľkosťou, a na mobilných dátach ponúkol tri voľby. Text by bol nepravdivý: používateľ potvrdí „Stiahnuť a spustiť“, nič sa nestiahne a hľadanie
predmetov nebude fungovať. Nastavenia práve preto dnes pri „chýba len model“ volajú `downloadClip` (samostatnú úlohu, ktorá beží aj pri ľahkom profile).
DÔKAZ: – IndexingService.kt:238-239 `// ľahký profil CLIP nespúšťa — netreba ani sťahovať model` / `if (currentProfile() == ProcessingPolicy.Profile.LIGHT) return list`.
–
SettingsActivity.kt:1432-1433 komentár: „„spracovať všetko“ by ho pri ľahkom profile nestiahlo (CLIP v ňom nebeží)“.
– IndexingService.kt:200: jedna úloha beží vždy, s
`allowMetered = true`.
ÚPRAVA: V e2a-2 bod 1 do vstupu rozhodovacej funkcie doplniť „profil spracovania (`ProcessingPolicy.Profile`, ľahký profil úlohu hľadania predmetov v `TASK_ALL` nespúšťa,
`IS:238-239`)“ a pravidlo: „Pri ľahkom profile dialóg pre „všetko“ o modeli a jeho veľkosti NEHOVORÍ, má len „Spustiť“ a „Zrušiť“ a posiela `allowMetered = false`. V
`IndexStartFlowTest` pridaj riadky s ľahkým profilom.“

## rizika-pravidla-6 P2 nepravda | zadania69/e2a-1.md, bod 4, texty potvrdenia priečinkov („Fotky a videá z priečinka „X“ (N) pôjdu do Koša.“ / „…z N priečinkov…“)
PROBLÉM: Zadanie nepovie, odkiaľ sa berie N ani čo presne sa presunie. MainActivity presunie len mediálne súbory PRIAMO v priečinku (bez podpriečinkov), len typy zapnuté vo Filtri
médií a skryté súbory len pri zobrazení skrytých. Mriežka pritom pri zoskupení podpriečinkov ukazuje počet AJ s podpriečinkami.
Ak programátor vezme číslo z mriežky, potvrdenie
sľúbi presun N položiek, presunie sa menej a podpriečinky ostanú. Zoskupený rodič bez vlastných súborov nepresunie nič, hoci text hovorí opak.
Pri viacerých priečinkoch sa zamknuté
potichu vynechajú, ale „z N priečinkov“ ich zarátava.
DÔKAZ: – MainActivity.kt:1769-1784: `File(it.path).listFiles()` (bez rekurzie), `filter { it.absolutePath.isMediaFile() && (showHidden || !it.name.startsWith('.')) && (… filter and
TYPE_IMAGES != 0 …)`.
– DirectoryAdapter.kt:917 `photoCnt.text = directory.subfoldersMediaCount.toString()`.
– extensions/Context.kt:487 `subfoldersMediaCount += child.mediaCnt` a
:327 `mediaCnt = subDirs.sumOf { it.mediaCnt }` (rodič bez vlastných médií, `containsMediaFilesDirectly = false`).
– DirectoryAdapter.kt:741-751: pri viacerých `folders.filter {
!config.isFolderProtected(it) }`.
ÚPRAVA: V e2a-1 bod 4 k textom doplniť: „Text musí opisovať to, čo urobí `MainActivity.deleteFolders` (`MA:1769-1784`): presunú sa len fotky a videá PRIAMO v priečinku, podľa
Filtra médií a bez skrytých. Číslo z mriežky (`subfoldersMediaCount`, `DA:917`) NEPOUŽÍVAJ. Bez ďalšieho čítania disku počet neuvádzaj a napíš „Fotky a videá priamo v priečinku „X“
(podpriečinky ostanú) pôjdu do Koša.“ Pri viacerých priečinkoch rátaj len nezamknuté a ak sú vo výbere zamknuté, pridaj vetu „Zamknuté priečinky sa vynechajú.“ Čistá funkcia „ktoré
cesty sa zmažú a čo sa vynechá“ vracia aj počet vynechaných zamknutých a test pokryje zoskupený priečinok aj zamknutý vo výbere.“

## rizika-pravidla-7 P2 riziko | zadania69/e1a-1.md, bod 2 (udalosť `visibilityChanged()` – „z prepínača „Dočasne zobraziť skryté“ (MA:1707-1713)“); súvisí s e2a-1 bod 5
PROBLÉM: Fotky a Spomienka sa zneplatnia len pri RUČNOM prepnutí. Dočasné zobrazenie sa však vypína aj samo: o 5 minút po odchode z hlavnej obrazovky, pri zatvorení prehliadača
otvoreného z inej appky a po odchode z albumu (MediaActivity onStop/onDestroy). Pri nulovaní sa `visibilityChanged()` nezavolá.
Podľa zadania by na karte Fotky a hlavne v karte
Spomienka (brzda 30 minút) ostali skryté fotky, hoci dočasné zobrazenie už skončilo. Každý nový pás alebo karta musí podľa pravidla 2 prejsť filtrom aktuálne, nie podľa stavu pri
výpočte.
DÔKAZ: – MainActivity.kt:1309-1315: oneskorené nulovanie v `onStop` bez obnovy obsahu.
– ViewPagerActivity.kt:290-291 `if (intent.extras?.containsKey(IS_VIEW_INTENT) == true)
config.temporarilyShowHidden = false`.
– MediaActivity.kt:313-317.
– Memories.kt:164-165 aj `queryRecentPaths` používajú `Visibility(this)`, ktorá číta `temporarilyShowHidden`
(Visibility.kt:48).
– Brzda Spomienok 30 min (`HOME_MEMORIES_MIN_INTERVAL`, e1a-1 bod 2).
– audit-2 B7.
ÚPRAVA: V e1a-1 bod 2 za „`visibilityChanged()` – z prepínača …“ doplniť: „Držiak si ku každej cache (Fotky, Spomienka, počty) zapamätá hodnotu `config.temporarilyShowHidden`, s
ktorou vznikla. V `onShown` a v `onResume` karty ju porovná s aktuálnou a pri rozdiele cache zneplatní BEZ ohľadu na brzdu. Tým sa pokryje aj automatické vypnutie (`MA:1309-1315`,
`VPA:290-291`, `MedA:313-317`). Test (čistá funkcia „je cache platná“): cache vznikla so skrytými, príznak je teraz vypnutý → neplatná aj 1 s po výpočte.“

## rizika-pravidla-8 P2 rozpor | zadania69/e2a-3.md, bod 1, posledná veta („over, že po nich nič neostalo (napr. `deletion_confirmation` už mazanie appky nepoužíva …)“) proti
odseku „Nerob“ (PcMarkedPrompt) a e2a-1 („Kľúče `deletion_confirmation` … nechaj na pokoji“)
PROBLÉM: Overenie nemôže dopadnúť kladne bez porušenia zákazu. Druhý dialóg výzvy z PC (dialóg z PC) `deletion_confirmation` používa a zadanie ho výslovne zakazuje meniť (A7,
0.69.1). Programátor buď zasiahne do zakázaného súboru, alebo nahlási „hotové“ nepravdivo.
DÔKAZ: – sync/PcMarkedPrompt.kt:133-135: `org.fossify.commons.R.string.move_to_recycle_bin_confirmation` / `org.fossify.commons.R.string.deletion_confirmation`.
– e2a-3 „Nerob“:
„Dialóg z PC s dvoma potvrdeniami a rozsah hesla na mazanie (`K/sync/PcMarkedPrompt.kt`, …) – samostatná línia v 0.69.1 (A7).“
– audit-4 r. 22.
ÚPRAVA: V e2a-3 bod 1 nahradiť príklad: „(napr. `deletion_confirmation` už nepoužívajú `MediaAdapter`, `ViewPagerActivity`, `PhotoPathsAdapter`, `DirectoryAdapter` a
`SearchActivity`; jediné povolené použitie ostáva `K/sync/PcMarkedPrompt.kt:135`, ktorý sa mení až v 0.69.1 – zapíš ho do výsledku ako známu výnimku)“.

## rizika-pravidla-9 P2 riziko | zadania69/e2a-1.md, bod 6 (testy poistky) a bod 4 (N1 – „Čistá funkcia … + test“)
PROBLÉM: Žiadaná poistka by prešla aj na dnešnom rozbitom kóde:
(a) Dymový test „výber → Zmazať ukáže potvrdenie a pred potvrdením sa nič nezmaže“ beží s predvoleným nastavením
(bez hesla, `skipDeleteConfirmation = false`), kde potvrdenie ukazuje aj dnešný kód. Chyby, ktoré E2a opravuje, sú práve pri `skipDeleteConfirmation = true`, pri uloženom
`temp_skip_* = true` a po hesle.
(b) „Súbory s mazaním sa pýtajú DeletePolicy“ splní aj samotný import alebo jedno volanie, hoci stará vetva ostane.
(c) N1 stráži len čistá
funkcia. Ak `DirectoryAdapter.deleteFolders` ďalej volá `tryEmptyRecycleBin` v slučke, test prejde a Kôš sa pri zmiešanom výbere vysype.
DÔKAZ: – MediaAdapter.kt:554-555 a ViewPagerActivity.kt:1303-1304 `else if (config.tempSkipDeleteConfirmation || config.skipDeleteConfirmation) deleteFiles(...)`.
–
DirectoryAdapter.kt:651-657 (heslo → `deleteFolders()`, `skipDeleteConfirmation -> deleteFolders()`).
– DirectoryAdapter.kt:713-717 (slučka `selectedDirs.forEach { if
(it.isRecycleBin()) tryEmptyRecycleBin(false) … }`).
ÚPRAVA: V e2a-1 bod 6 doplniť:
„(1) Dymové testy mazania v albume, prehliadači a na Priečinkoch pusti s `config.skipDeleteConfirmation = true` a s uloženými prefs
`temp_skip_delete_confirmation = true`, `temp_skip_recycle_bin = true`. Očakávanie: potvrdenie sa ukáže a súbor po potvrdení skončí v Koši (nie natrvalo).
(2) `DeletePatternTest`
navyše zakáže v `MediaAdapter`, `ViewPagerActivity` a `DirectoryAdapter` čítanie `skipDeleteConfirmation` a v `DirectoryAdapter` volanie `tryEmptyRecycleBin(false)` a
`clearFavorites()` mimo vetiev `EMPTY_BIN` / `CLEAR_FAVORITES`.
(3) Dymový test N1: Kôš s položkou + bežný priečinok vybrané spolu → „Zmazať“ → potvrdiť →
`mediaDB.getDeletedMediaCount()` je o fotky priečinka VÄČŠÍ, nie 0.“

## rizika-pravidla-10 P2 riziko | zadania69/e1a-2.md, bod 1, tabuľka, riadok „Sféry“ („…v zozname VIDITEĽNÝCH priečinkov, ktorý MainActivity už má … a nie je zamknutý (D3)“, ťuk =
`itemClicked(cesta)`)
PROBLÉM: Zadanie rozhoduje o čipe len zo zoznamu mriežky a „nezamknutosti“ bez spoločného filtra. Pravidlo 2 však žiada, aby každý nový čip a počet prešiel cez `Visibility`.
Mriežka aj `itemClicked` posudzujú zámok len presnou cestou. Ak je zamknutý predok (napr. `Pictures`), čip „Sféry“ sa ukáže aj s počtom a ťuk otvorí `Pictures/Sfera` bez PIN.
Mriežka má rovnakú dieru už dnes (mimo rozsahu), nový čip ju však nesmie zopakovať.
DÔKAZ: – VisibilityRules.kt:50-53: zámok platí aj od predka.
– MainActivity.kt:2062-2063 `itemClicked(path)` → `handleLockedFolderOpening(path)` (presná cesta v commons).
–
DirectoryAdapter.kt:741-751 `config.isFolderProtected(it)` (presná zhoda).
– SPOLOCNE.md pravidlo 2: „Každý nový zoznam, pás, počet alebo čip musí prejsť spoločným filtrom
viditeľnosti (helpers/Visibility.kt …)“.
ÚPRAVA: V e1a-2 bod 1, riadok Sféry, doplniť: „…a zároveň `Visibility(ctx).isFolderVisible(cesta)` a `lockedFolder(cesta) == null` (zámok sa počíta aj od predka,
`VisibilityRules.kt:50-53`). Ak má cesta zamknutého predka, čip sa neukáže.“ Do testu čistej funkcie čipov pridať riadok „zamknutý predok `Pictures` → čip Sféry chýba“.

## rizika-pravidla-11 P3 nepravda | zadania69/e2a-1.md, bod 4, text pre Obľúbené („Zrušiť označenie Obľúbené pri všetkých fotkách a videách (N)? Súbory ostanú na mieste.“)
PROBLÉM: Zrušenie označení vymaže VŠETKY obľúbené v databáze, aj fotky v skrytých, vylúčených a zamknutých priečinkoch. Počet N, ktorý mriežka pozná, je len po filtri viditeľnosti.
Text s číslom N klame o rozsahu.
DÔKAZ: – DirectoryAdapter.kt:720-721 `activity.mediaDB.clearFavorites()` / `activity.favoritesDB.clearFavorites()` (celé tabuľky).
– MediaFetcher.kt:310 `FAVORITES ->
Visibility(context).filterPaths(favoritePaths)` (počet v albume a mriežke je po filtri).
ÚPRAVA: V e2a-1 bod 4 zmeniť text na: „Zrušiť označenie Obľúbené pri všetkých obľúbených fotkách a videách? Súbory ostanú na mieste.“ (bez čísla). Prípadne doplniť: „Číslo uveď len
vtedy, keď ho počítaš z `favoritesDB` celé, nie z mriežky.“

## rizika-pravidla-12 P3 nejasné | zadania69/e2a-2.md, bod 2, zoznam spúšťačov jednej úlohy („`SA:1672` (viacjazyčný model – dnes len otázka na mobilné dáta)“)
PROBLÉM: Riadok viacjazyčného modelu má tri vetvy:
– zastavenie počas sťahovania,
– stiahnutie, ak model chýba,
– prepínač zapnuté/vypnuté, ak model je.
Zadanie ho uvádza ako
spúšťač jednej úlohy bez rozlíšenia. Programátor môže obaliť celý ťuk do IndexStartFlow. Vypnutie alebo zapnutie hľadania po slovensky by sa potom pýtalo „Spustiť spracovanie?“
(nepravda) alebo by po potvrdení spustilo zbytočný beh. Treba tiež povedať, že veľkosť v dialógu je `a3_clip_size_ml`, nie hlavný model.
DÔKAZ: – SettingsActivity.kt:1661-1690: `when { ClipMlModels.isRunning -> stop; !ClipMlModels.present(this) -> confirmClipDownloadOnMetered(getString(R.string.a3_clip_size_ml)) { …
TASK_CLIP_ML }; else -> prepnutie `clip_ml` }`.
– strings_a3.xml:11 `a3_clip_size_ml` „~540 MB“.
ÚPRAVA: V e2a-2 bod 2 nahradiť „`SA:1672` (viacjazyčný model – dnes len otázka na mobilné dáta)“ textom: „`SA:1672` – LEN vetva „model chýba“ (`SA:1668-1675`) ide cez
IndexStartFlow ako úloha `TASK_CLIP_ML` s veľkosťou `a3_clip_size_ml`. Zastavenie (`SA:1664-1667`) a prepínač zapnuté/vypnuté pri stiahnutom modeli (`SA:1676-1681`) ostávajú bez
potvrdenia (voľba, A5).“

## rizika-pravidla-13 P3 riziko | zadania69/e1a-1.md, bod 3 (Hľadať – „Špeciálne fotky s číslom z pref `special_count` (vzniká až po filtri viditeľnosti …)“) a e1a-2.md, bod 1 (čip
Špeciálne fotky, číslo)
PROBLÉM: `special_count` sa naozaj počíta cez `Visibility`. Lenže `Visibility` berie aj dočasné zobrazenie skrytých. Ak SpecialActivity prebehne počas „Dočasne zobraziť skryté“,
uloží počet so skrytými fotkami. Ten sa potom trvalo ukazuje na karte a čipe aj po skončení dočasného režimu, aj po reštarte appky. Je to malý únik (počet), ale nový čip ho
zobrazuje stále.
DÔKAZ: – SpecialActivity.kt:149-152 `saveSpecialCount()` → `prefs.edit().putInt("special_count", count)`.
– SpecialActivity.kt:157-158 `val visibility = Visibility(this)`.
–
Visibility.kt:48 `showHidden = config.showHiddenMedia || config.temporarilyShowHidden`.
ÚPRAVA: V e1a-2 bod 1, stĺpec Číslo pri Špeciálnych fotkách, doplniť: „Číslo ukáž len ak bol počet uložený bez dočasného zobrazenia skrytých. SpecialActivity pri
`config.temporarilyShowHidden` `special_count` NEZAPISUJE (jedna podmienka v `saveSpecialCount`, `SpecialActivity.kt:149`), inak čip ostane bez čísla.“

OVERENÉ: Celé som prečítal: SPOLOCNE.md, e0-1, e1a-1/2/3, e2a-1/2/3, rozhodnutia-ui.md, audit.md, audit-4-mazanie-dialogy.md. Z audit-1, audit-2 a plan-kritika som čítal výberovo
(X1–X23, B1–B16, hľadanie súvisiacich tém).
Kód v strome 796bd5fdc, ktorý som naozaj čítal:
– MainActivity: 270-300, 395-525, 700-716, 880-925, 1055-1080, 1130-1150, 1272-1335,
1690-1832, 2055-2170, 2636-2660.
– MediaActivity: 215-228, 275-298, 300-335, 360-385, 862-885, 1149-1186.
– ViewPagerActivity: 280-296, 580-600 a výskyty `tempSkip`.
–
DirectoryAdapter: 400-440, 645-760 a riadky 917/927.
– PhotoPathsAdapter: 95-125, 345-420.
– IndexingService: 140-260, 640-690.
– SettingsActivity: 1008-1025, 1425-1460, 1530-1560,
1610-1700.
– SearchScreen: 130-230.
– Ďalej: MediaFetcher (20-140), GetMediaAsynctask (20-60), Context.kt (260-340, 470-495, 850-880), Visibility.kt, VisibilityRules.kt (50-105),
Config.kt (85-105), extensions/Activity.kt (378-400, 520-545, 1016, 1025-1035), SpecialActivity (120-160), HomeStats (hlavička) a Memories (164).
– Grep: `temporarilyShow*`,
`tempSkip*`, `skipDeleteConfirmation`, `deletion_confirmation`, `isMeteredNetwork`, `allowMetered`, `getCachedDirectories`, `handleExcludedFolderPasswordProtection`,
`android:process`, `menu_main_intent`. V knižnici commons: `skip_delete`, `temporarily_show`.
NEOVERENÉ: Neoverené (len čítaním, nič som nespustil):
– Či Robolectric v dymových testoch hlási meranú sieť a dá sa prepnúť (ShadowConnectivityManager). Návrh v náleze 4 to
predpokladá.
– Či je TASK_ALL u Lukáša naozaj postupný (`IndexPerf.parallel`). Od toho závisí, ako dlho môže sťahovanie modelu čakať na zmenu siete.
– Či sťahovanie modelu
(ModelDownload) samo kontroluje sieť počas sťahovania. Čítal som len kontrolu pri štarte úlohy (IS:657-663).
– Či hlavná mriežka naozaj ukáže podpriečinok zamknutého priečinka ako
samostatnú dlaždicu, otvoriteľnú bez PIN. Odvodené z `getCachedDirectories` (bez filtra zámku) a `handleLockedFolderOpening` s presnou cestou; na telefóne neoverené.
– Či
MediaAdapter pri potvrdení mazania berie výber pri zostavení dialógu, alebo až po potvrdení. PPA ho berie vopred (PPA:358); MAd:599-635 som nečítal.
– Či IndexingService pri
opakovanom ťuknutí na „všetko“ počas behu spúšťa úlohy dvakrát (súbeh behov).
– Vnútro `ConfirmationDialog` a `handleLockedFolderOpening` z commons (správanie pri otočení
obrazovky).
– Či SearchActivity môže vrátiť položky z Koša (audit-4 neoverené).
– Z dokumentov som celé nečítal audit-1-mapa, audit-2-presun, audit-3-plan, audit-5-texty, plan-
etapy a plan-kritika, len vyhľadávaním podľa tém. Texty z audit-5 (r. 7–41) som okrem slova „vymazať“ a `deletion_confirmation` neoveroval.