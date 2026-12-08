# Poistka proti pádom (testy na JVM bez telefónu)

Cieľ: pád pri štarte appky alebo pri otvorení obrazovky má zachytiť test v kontajneri, nie Lukáš na telefóne
(downgrade bez odinštalovania nejde a odinštalovanie zmaže nenahraditeľné dáta).

Dve vrstvy:

| Vrstva | Balík | Kedy beží | Čo potrebuje |
|---|---|---|---|
| A. Statické pravidlá | `app/src/test/kotlin/org/fossify/gallery/conventions/` | **vždy** v `:app:testFossDebugUnitTest` | len zdrojáky (čisté JVM) |
| B. Dymové spustenie obrazoviek | `app/src/test/kotlin/org/fossify/gallery/ui/` | **len s `-Pui`** | Robolectric 4.18.1, JDK 21 |

## A. Statické pravidlá (vždy zapnuté)

Testy čítajú zdrojáky modulu `app/` (pracovný priečinok testov; `SourceTree` ho nájde aj z koreňa repozitára).
Pri zlyhaní vypíšu `súbor:riadok`, čo je zle a ako to opraviť.

| Test | Stráži | Prečo |
|---|---|---|
| `FastScrollerLayoutTest` | `RecyclerView`/`MyRecyclerView` vnútri `RecyclerViewFastScroller` v `res/layout*/*.xml` má `app:layoutManager` | železné pravidlo 5, skutočný pád z minulosti |
| `ManifestTargetsTest` | každá aktivita/služba/receiver spúšťaná z kódu (`Intent(…, X::class.java)`, `PendingIntent`, `startService`, `ComponentName`…) je v manifeste; opačne každý komponent v manifeste (aj `activity-alias` → `targetActivity`) má existujúcu triedu správneho druhu | `ActivityNotFoundException`, nefunkčný job |
| `ForegroundServiceTest` | služba so `startForeground` má v manifeste `foregroundServiceType`, ku každému typu `FOREGROUND_SERVICE_<TYP>` + `FOREGROUND_SERVICE`; typ v kóde (`ServiceInfo.FOREGROUND_SERVICE_TYPE_…`) je v manifeste | Android 14+ padá hneď (`MissingForegroundServiceTypeException`, `SecurityException`) |
| `MenuHandlersTest` | každé `android:id` v `res/menu/*.xml` má v `src/main/kotlin` aspoň jedno `R.id.<id>` | položka menu bez obsluhy = nefunkčná funkcia |
| `DialogPatternTest` | v `src/main/kotlin` nie je `AlertDialog.Builder(`, `MaterialAlertDialogBuilder(`, `DatePickerDialog(` ani `TimePickerDialog(` (dlh: `DatePickerDialog` v Hľadaní osôb, E4); každé `getAlertDialogBuilder()` má `setupDialogStuff` v tom istom výraze alebo do 30 riadkov; spodné panely a `PopupMenu` sú mimo pravidla | železné pravidlo 4 (len `getAlertDialogBuilder` + `setupDialogStuff`) |
| `ActivityPatternTest` | každá konkrétna trieda `*Activity` odvodená od `SimpleActivity` volá (sama alebo jej predok po `SimpleActivity`) `setupEdgeToEdge(` a `updateTextColors(` alebo `setupTopAppBar(`; dnešné výnimky sú v zozname `EXCEPTIONS` s dôvodom (hľadacie pole `MySearchMenu`, tmavé celoobrazovkové prehliadače, porovnávač, Sféra, obrazovka pod dialógom o novších dátach) a výnimka, ktorá už vzor spĺňa, test zhodí | železné pravidlo 4 (šípka späť, `setupEdgeToEdge`, `updateTextColors`); zoznam sa smie len skracovať |
| `UndoBarPatternTest` | dĺžka lišty „Späť“ po akcii je v `src/main/kotlin` definovaná raz (`UNDO_BAR_MS` = 10 s v `helpers/Constants.kt`) a obe lišty (porovnávač, Podobné a duplikáty) ju používajú | lišta „Späť“ je všade rovnako dlho (A8) |
| `DeletePatternTest` | v `src/main/kotlin` sa nevolá `DeleteWithRememberDialog(` ani `ConfirmDeleteFolderDialog(`, `tempSkipDeleteConfirmation` ani `tempSkipRecycleBin` sa nepriraďuje iná hodnota než `false`; `MainActivity` (mazanie priečinkov, od E1a kroku 3: `deleteFolders` rozhoduje `DeletePolicy.folderAction`, nie vlastná podmienka nad `useRecycleBin`), `MediaAdapter`, `ViewPagerActivity`, `PhotoPathsAdapter` a `DirectoryAdapter` sa pýtajú `DeletePolicy` a spolu so `SearchActivity` nečítajú `skipDeleteConfirmation` ani `tempSkip*`; `tempSkipDeleteConfirmation` a `tempSkipRecycleBin` sa v `src/main/kotlin` vyskytujú len v `helpers/Config.kt` a `helpers/Constants.kt`; v `DirectoryAdapter` je vysypanie Koša a zrušenie Obľúbených len vo vetve svojej akcie (`Action.EMPTY_BIN`, `Action.CLEAR_FAVORITES`) | mazanie vždy cez Kôš s jedným potvrdením (OD-12, A33); vysypanie Koša sa nesmie stretnúť s presunom do Koša (N1) |
| `LayoutBindingIdsTest` | `findViewById(R.id.x)` (R appky) mieri na id, ktoré je v niektorom `res/layout*/*.xml` | ViewBinding to stráži pri kompilácii, `findViewById` nie |
| `NavigationMapStaticTest` | každý vstup z `ui/NavigationMap` má id v `res/layout*`/`res/menu*` a obsluhu v kóde obrazovky (`R.id.x` alebo vlastnosť ViewBinding), dynamické vstupy (`Trigger.Handler`) majú v kóde miesto volania – poslucháč riadku naozaj volá obsluhu (napr. `onClick = { path -> openRecentPhoto(path) }` v `PhotosTab.showPhotos`; obsluha v karte má súbor karty cez `Screen`), statické riadky majú v kóde svoje kľúčové miesto, pole v hornej lište (`Trigger.SearchField`) má v `setupOptionsMenu` obsluhu podľa karty, cieľová aktivita existuje, súbor obsluhy každej obrazovky existuje, tabuľka pokrýva riadky auditu podľa dodatku e1a-1 (r. 1 štyrikrát, r. 2–4, 10, 16–19, 25–30, 32, 37, 38, 43, 47–51, X23; bez zaniknutých r. 24, 31, 35, 52, 53) | pri prestavbe navigácie sa nesmie stratiť žiadny vstup (pravidlo 7) |
| `FunctionMapStaticTest` | to isté pre `ui/FunctionMap`; navyše statické riadky (napr. `startAutoOnce` v tele `MainActivity.onCreate`, `autoScanIfStale` v `onResume`, akcia Zastaviť v notifikácii), skryté riadky a práca na pozadí majú v kóde kľúčové miesto; tabuľka pokrýva S1–S30, všetky spustenia spracovania z hlavnej obrazovky, riadok Zastaviť („–“), ⋮ položky r. 5–9 a 11–15 a štartové volania MainActivity z e1a-1 bodu 11 (r. 54–62, b. 11: `blockIfNewerData`, `checkWhatsNewDialog`, `checkPcMarkedDeletions`… v tele `onCreate`/`onResume`/`onDestroy`) |
| `MoreRowsSourcesTest` | každý odkaz karty Viac do Nastavení (`MoreRows.settingsRows`) mieri na id, ktoré je v `activity_settings.xml`, a riadok sa tam volá tým istým kľúčom textu; `page_more.xml` má riadky (`more_<riadok>`) a nadpisy sekcií (`more_section_<sekcia>`) v poradí tabuľky `MoreRows` a názvy riadkov z tabuľky; nadpis sekcie nemá ten istý text ako názov riadku; popis riadku (`more_*_summary`) nie je orezaný na `maxLines="1"` | odkaz na premenovaný alebo zmazaný riadok Nastavení by otvoril Nastavenia navrchu; rozloženie a tabuľka sa nesmú rozísť; dvakrát to isté meno pod sebou a orezané popisy (E1a krok 3, A40, dodatok 2) |
| `MainTabStartupCallsTest` | štartové a návratové volania z e1a-1 bodu 11 sú v `MainActivity` a žiadny súbor v `activities/main/` (karty) ich nevolá | dialóg alebo automatická akcia v `onShown` karty by bežali len na jednej karte a pri každom prepnutí | funkcia bez novej obrazovky (služba, dialóg, prepínač) sa pri presune stratí potichu |
| `MainStateThreadTest` | v tele `MainActivity.refreshItems` nie je `mState.` mimo `runOnUiThread { … }` a obsluha `mState.onInvalidated` nevolá `refreshShownTab()` priamo; `updateDirectories` porovná podpis viditeľnosti cez `runOnUiThread { syncVisibility() }` (brana069) | `DirectoryAdapter` volá `refreshItems` aj z vlákna na pozadí; zmena stavu a obnova karty z neho zhodí appku (`CalledFromWrongThreadException`) | volanie z pozadia sa v Robolectricu bez priečinka Sféry neprejaví |
| `NoMediaCounterTest` | každá funkcia v `app/src/main`, ktorá vytvára alebo maže `.nomedia`, zvyšuje počítadlo `NoMediaChanges.bump()` (dnes `addNoMedia` a `removeNoMedia` v `extensions/Activity.kt`; ostatné miesta idú cez ne); stráž sama nájde pôvodný kód z 0.69.0 (brana069 krok 2) | skrytie priečinka sa z nastavení vyčítať nedá – bez počítadla by Fotky a Spomienka po skrytí ukazovali fotky skrytého priečinka | nové miesto zápisu `.nomedia` by sa v teste kariet neprejavilo |

**Čistá logika a texty línie E2a (bežia vždy, mimo balíka `conventions`):** `helpers/DeletePolicyTest`
(jedno rozhodnutie mazania: Kôš / natrvalo / vysypať Kôš / zrušiť Obľúbené / nič, vety potvrdenia, N1, automatické
albumy sa nikdy nemažú a samy dostanú vlastnú hlášku), `helpers/IndexStartFlowTest` (potvrdenie pred ručným
spustením spracovania: tlačidlá, model, `allowMetered`, príznak `without_objects` len pri „Spustiť bez hľadania
predmetov"), `activities/main/MoreRowsTest` (karta Viac, E1a krok 3: sekcie a poradie, Nastavenia prvým riadkom,
„Zastaviť spracovanie" len počas behu, aktualizácie v kópii bez ťuku s verziou, batéria, kamera,
`hide_google_relations`, spoločný popis „Otvorí sa v Nastaveniach" a zakázané popisy z Nastavení),
`helpers/ClipModelPolicyTest` (`manualClip`: hľadanie predmetov pri ručnom „Spracovať všetko" –
spustiť, vynechať potichu pri ľahkom profile a vedomej voľbe, vynechať s dôvodom), `helpers/MapStatusTest` (titulok Miest ostáva, výber
a filter hlási stavový text), `texty/SlovakTextsTest` (efektívny slovenský text vlastných zdrojov: `values-sk/*`,
`values/strings_*.xml` a kľúče `values/strings.xml` bez slovenského prekrytia; tykanie, slovník – „Mapa (výber)“,
„Prepojiť telefón“ ako názov, „Rodinné prepojenie“, „Vyhľadať priečinky“, „Vyhľadávanie“, „PC server“, „CLIP“,
„Galéria beží“ sú zakázané, „Fossify“ len v menovitom zozname textov O aplikácii (A9); menovité texty `NAMED`).

**Vstupy Gradle:** testy čítajú `src/main/res`, `src/main/kotlin`, `src/*/AndroidManifest.xml` a `APP_ID` priamo
zo súborov, preto sú v `app/build.gradle.kts` (`testOptions.unitTests.all`) deklarované ako vstupy úlohy testov.
Zmena samotného XML (layout, menu, manifest) tak úlohu spustí znova – inak by ju Gradle preskočil ako UP-TO-DATE
a brána by prešla bez kontroly.

**Zoznamy výnimiek (dlh):** dnešné porušenia sú v pomenovanom zozname `DEBT` priamo v teste (s komentárom
„dlh, rieši sa v 0.69"). Test stráži, aby nepribúdali nové; keď dlh opravíš, záznam zo zoznamu vymaž.
Pri `DialogPatternTest` je to počet výskytov v súbore – menej je v poriadku, viac nie.

## B. Dymové testy obrazoviek (Robolectric, `-Pui`)

```
# skúšobná kópia (balík sk.havrila.galeria.debug)
./gradlew :app:testFossDebugUnitTest -Pui --tests 'org.fossify.gallery.ui.*'
# ostrá appka (balík sk.havrila.galeria), výsledky v app/build/test-results/testFossReleaseUnitTest/
./gradlew :app:testFossReleaseUnitTest -Pui -Pandroid.onlyEnableUnitTestForTheTestedBuildType=false \
    --tests 'org.fossify.gallery.ui.*'
```

**Dva režimy.** Robolectric berie ID balíka zo zlúčeného manifestu varianty. `fossDebug` má
`applicationIdSuffix = ".debug"`, takže dymové testy v ňom bežia ako **skúšobná kópia** (`TestCopy`): párovanie
ukáže len vysvetlenie, namiesto uvítania sa ukáže upozornenie „Skúšobná kópia", aktualizácie sa neponúkajú.
`fossRelease` (bez prípony) overuje **ostrú appku** – jej cesty párovania, uvítania a kontroly aktualizácií.
Treba spúšťať oba. Prepínač `-Pandroid.onlyEnableUnitTestForTheTestedBuildType=false` je potrebný, lebo AGP 9
inak vytvára úlohu unit testov len pre testovaný typ zostavy (debug) a `:app:testFossReleaseUnitTest` neexistuje.
`build.gradle.kts` sa kvôli tomu nemení a kód appky nemá žiadny testovací prepínač režimu.

Bez `-Pui` sa balík `org.fossify.gallery.ui` vylúči a `isIncludeAndroidResources` je vypnuté, takže bežné unit
testy sa nespomalia zlučovaním zdrojov. S `-Pui` má testovací JVM najviac 3 GB.
Pri prvom behu si Robolectric stiahne `android-all-instrumented` pre SDK 36 (~150 MB, do `~/.m2/repository`).

| Test | Čo robí |
|---|---|
| `AppStartSmokeTest` | skutočná `App` z manifestu prejde `attachBaseContext` + `onCreate` (najdôležitejší test) |
| `ActivityLaunchSmokeTest` | parametrizovaný cez **všetky** aktivity zo zlúčeného manifestu (appka + commons): spustiť → RESUMED → vyprázdniť hlavný looper → `recreate()` (otočenie) → zavrieť. Druhý test overí, že zoznam sedí s `PackageManager.getPackageInfo(…, GET_ACTIVITIES)` |
| `MainScreenSmokeTest` | ťuk na každú položku spodnej lišty prepne stránku; režim výberu pre inú appku (`ACTION_PICK image/*`, `GET_CONTENT`) skryje lištu a nechá Priečinky |
| `MainTabsSmokeTest` | štyri karty (E1a): štart na každej karte (`start_tab`) ukáže jej obsah a prebehne `onShown`; prepnutie ťukom aj `setCurrentItem` volá `onShown` a synchronizuje lištu; `recreate()` zachová kartu aj adaptér Fotiek a predvolený priečinok znova neotvorí (studený štart ho otvorí); `showAll` pri štarte na Fotkách otvorí MediaActivity s `DIRECTORY = ""`; Späť vráti úvodnú kartu; pole na Priečinkoch pri vypnutom nastavení filtruje, odkaz pod ním a jeho zmiznutie; filter sa pri prepnutí karty zavrie; pri výbere pre inú appku pole len filtruje; prvý riadok Viac sú Nastavenia; veta o strope bez stropu nie je vidieť; Späť na úvodnej karte nevychádza zo skupiny podpriečinkov skrytej karty Priečinky (na Priečinkoch vyjde o úroveň; pravidlo `MainScreenRules.back`, tabuľkový unit test); prepnutie karty ukončí výber viacerých na Priečinkoch aj Fotkách; `refreshItems()` zneplatní Fotky a Spomienku; zmena viditeľnosti počas bežiaceho výpočtu sa nestratí – výsledok zo starého stavu sa zahodí a karta na obrazovke počíta znova (Fotky, Spomienka, Hľadať, Viac; generácie v `MainScreenState.Cache`, unit test `MainScreenStateTest`); jednorazový pás „Čo je nové“ (len ostrá appka, `Assume`); voľba úvodnej karty v Nastaveniach (súhrn „Viac“/„Hľadať“, štart na nej) |
| `CollectionsSmokeTest` | riadok Zbierky na Priečinkoch (E1a krok 2): každý viditeľný čip (Obľúbené, Dokumenty, Špeciálne fotky, Sféry s počtom, Kôš) spustí očakávanú aktivitu; bez Sféry a s vypnutým Košom len tri čipy; pri výbere pre inú appku (`PICK`, `GET_CONTENT`) riadok nie je; pri vypnutom hľadaní vo všetkých súboroch otvorený filter riadok skryje a zatvorenie ho vráti, pri zapnutom ťuk na pole riadok neskryje; `setupAdapter` z vlákna na pozadí neprepíše otvorený filter (viditeľnosť riadku sa počíta až na hlavnom vlákne); pri zoskupení podpriečinkov je riadok hore, v podpriečinku nie a po Späť sa vráti s tými istými čipmi (aj čip vnorenej Sféry); čip Kôš počas nového načítania nebliká (Kôš s položkou v mriežke: nikdy viditeľný, prázdny Kôš: nikdy nezmizne – viditeľnosť po každej úlohe hlavného looperu); mriežka začína pod riadkom pri mriežke aj zozname; vodorovné potiahnutie začaté na riadku kartu neprepne, mimo riadku áno, `setCurrentItem` funguje. Priečinky a Kôš pripraví `CollectionsFixtures` (zápis do `directoryDB`/`mediaDB` + súbor na disku, MediaStore je v teste prázdny) |
| `MainMenuSmokeTest` | parametrizovaný cez položky `res/menu/menu_main.xml`: každá v čerstvých dátach cez `performIdentifierAction` – musí mať obsluhu a nič nezhodiť; zaznamená, čo spustila (aktivita/dialóg) |
| `ModeSmokeTest` | vypíše `REŽIM: ostrá appka (…)` alebo `REŽIM: skúšobná kópia (…)`; každý ďalší test si cez `Assume` vyberie svoj režim: párovanie (ostrá appka obsah párovania, kópia len vysvetlenie a bez rodinného servera), prvé spustenie (ostrá appka uvítanie, kópia upozornenie), Nastavenia (ostrá appka „Skontrolovať aktualizácie" a automatickú kontrolu, kópia len verziu a prepínač ani pri hľadaní) |
| `SettingsSmokeTest` | Nastavenia sa otvoria a `performClick` na každý **viditeľný** riadok `…_holder` s obsluhou nehodí výnimku (skryté sa len vypíšu – napr. „Použiť angličtinu" je od Androidu 13 skrytá a ukončí proces); dialógy sa zavrú bez potvrdenia, iné obrazovky a systémový výber súboru sa len zaznamenajú |
| `NavigationMapTest` | `everyEntry_startsExpectedActivity`: každý riadok `NavigationMap` v novej MainActivity (ťuk, položka ⋮, obsluha dynamického riadku cez reflexiu, ⋮ „Zobraziť priečinky“ v MediaActivity) spustí očakávanú aktivitu s kľúčovými extras (aj `startActivityForResult`); pole v hornej lište (r. 1, 2) sa otvorí fokusom na zvolenej karte a overí sa aj, že sa karta neprepla; obsluha v karte (r. 43, `PhotosTab.openRecentPhoto`) sa volá na objekte karty z `MainActivity.mPages`; pri dynamických riadkoch (r. 37, 38, 43) sa netuká na riadok – že ťuk vedie do obsluhy, stráži `NavigationMapStaticTest` cez miesto volania |
| `FunctionMapTest` | `everyFunction_hasExpectedEffect`: každý riadok `FunctionMap` v novej obrazovke (hlavná, Nastavenia) má očakávaný účinok – úloha `IndexingService` a `allow_metered`, dialóg s textom, systémový výber súboru, prepínač, hláška; po ťuku sa otvorený dialóg potvrdí, ak to riadok chce; očakávanie podľa režimu (ostrá appka / skúšobná kópia) |
| `DeleteSmokeTest` | „Zmazať" v albume (výber → CAB), v prehliadači (spodné tlačidlo) a pri priečinku (výber v mriežke Priečinkov) ukáže jedno potvrdenie a pred potvrdením sa nič nezmaže – aj so starým nastavením „Stále preskočiť potvrdenie vymazania súborov"; N1: Kôš s položkou + bežný priečinok → potvrdiť → položka Koša ostala; automatický album (dlaždica Videá) → „Zmazať" neukáže potvrdenie ani heslo (zapnuté heslo na mazanie), len hlášku „Automatické albumy sa nedajú zmazať…" |
| `BackgroundRefreshSmokeTest` | brana069: `refreshItems()` z vlákna na pozadí a skutočné cesty `DirectoryAdapter` na Priečinkoch s viditeľným čipom Sféry – zrušenie Obľúbených (Zmazať → potvrdiť: obľúbené zrušené), vysypanie Koša (Zmazať → potvrdiť: Kôš prázdny, bez hlášky „Vyskytla sa neznáma chyba“); zneplatnenie (`onInvalidated`) aj `onShown` karty na obrazovke bežali len na hlavnom vlákne (zaznamenané vlákno, nie len výnimka Robolectricu). Premenovanie priečinka sa v Robolectricu nedá dokončiť (`MediaScannerConnection.scanFile` nikdy nezavolá spätné volanie) |
| `VisibilityChangeSmokeTest` | brana069 krok 2: vylúčenie priečinka (ako Nastavenia) alebo zamknutie mimo mriežky → pauza a návrat: HNEĎ po návrate (dopyty `FakeMediaStore.gate` čakajú) nie sú fotky priečinka v mriežke Fotiek ani v `recentPaths`, prázdny stav ani veta o strope sa neukáže, pás Spomienky je skrytý a `memoryList` zahodený; po výpočte ostatné fotky späť; skrytie priečinka na Priečinkoch cez `DirectoryAdapter` (Skryť → `.nomedia`) → prepnutie na Fotky: fotky skrytého priečinka nie sú ani hneď, ani po výpočte; to isté skrytie bez prepnutia karty: fotky zmiznú z mriežky Fotiek hneď, ešte na karte Priečinky (`updateDirectories` porovná podpis viditeľnosti – susednú kartu vidno pri potiahnutí skôr, než sa vyberie); zmena knižnice (`libraryChanged`) starý zoznam do výsledku nechá (žiadne bliknutie). Akcia na Priečinkoch, ktorá viditeľnosť nemení (zmena obalu cez `DirectoryAdapter` → `refreshItems`; rovnako premenovanie, zmazanie, Kôš, Obľúbené), Fotky nevyprázdni: zoznam, `recentPaths`, Spomienka aj miesto v mriežke ostanú do výsledku; vylúčenie dvoch priečinkov na Priečinkoch (`refreshItems` so zmenou podpisu) ich fotky z Fotiek odstráni hneď, ešte na karte Priečinky (kontrola línie brana069). Podpis viditeľnosti `Visibility.signature` (unit test `VisibilitySignatureTest`), `MainScreenState.syncVisibility`, `contentChanged` (akcia na Priečinkoch: starý obsah preč len pri zmene podpisu) a `onVisibilityLost` (unit test `MainScreenStateTest`) |
| `ConfigTempFlagsTest` | `Config`: `tempSkip*` vždy `false` aj so starou uloženou hodnotou `true` a nič neukladajú; „Dočasne zobraziť skryté/vylúčené" len v pamäti procesu (stará uložená hodnota sa nečíta, `TemporaryToggles.reset()` = nový proces – `SmokeEnv.setUp` ho volá pred každým testom) |
| `DestinationsTest` | `helpers/Destinations`: každý cieľ je tá istá aktivita bez extras a príznakov; Podobné bez záložky / so záložkou, osoba so všetkými extras |
| `MoreTabSmokeTest` | karta Viac (E1a krok 3): ťuk na Spracovanie knižnice (vetva „všetko" aj „chýba len model") a na Podobné a duplikáty bez indexu ukáže dialóg `IndexStartFlow` a službu spustí až po potvrdení; počas behu (`liveProgress`) ťuk ukáže rozpis a jeho „Spracovať všetko" dialóg štartu; podržanie stavu a riadok Rozpis podľa úloh ukážu rozpis; „Zastaviť spracovanie" a bodka na Viac len počas behu (tik hlavnej obrazovky), po potvrdení `TASK_STOP`, po skončení behu nič; veta potvrdenia nesľubuje dokončenie pri ďalšom spustení; chyba spracovania uložená pred reštartom appky (len v predvoľbách) sa na Viac ukáže rovnako ako v Nastaveniach; viditeľné riadky a nadpisy v poradí `MoreRows`; aktualizácie: kópia bez ťuku s verziou, ostrá appka → Nastavenia na riadku (`Assume`); Nastavenia s `EXTRA_FOCUS_ROW` bez pádu pre každý odkaz aj neznáme id, riadok je na obrazovke, Export nechá vidieť Import, Picasa rozbalí Pokročilé nástroje, otočenie posun nezopakuje |
| `BottomNavSmokeTest` | spodná lišta (A42): popisy sú vidno pri všetkých štyroch kartách (`LABEL_VISIBILITY_LABELED`, každá položka má neprázdny názov a jej viditeľný popis je ten istý text); pri mierke písma 1,3 (`RuntimeEnvironment.setFontScale`) na 411 dp je každý popis celý (bez „…“, text sa zmestí do svojho poľa); bodka na Viac počas behu (`liveProgress`) je vidno a neprekrýva popis „Viac“. Natívne meranie textu (`@GraphicsMode(NATIVE)`), `sk-rSK-w411dp-h915dp-xxhdpi` |
| `PhotosRowsSmokeTest` | A39: karta Fotky na 411 × 915 dp pri predvolených 3 stĺpcoch ukáže bez posúvania aspoň 4 celé riadky náhľadov – s kartou Spomienka aj bez nej (len odkaz „Všetky spomienky ›“). Celý riadok = bunky medzi vrchom mriežky a spodnou lištou; počíta sa aj s výškou systémových líšt telefónu (stavový riadok 40 dp, pruh gest 24 dp), ktoré Robolectric nekreslí. Knižnica z `LibraryFixtures` |
| `IndexStartSmokeTest` | Nastavenia: ťuk na riadok Spracovanie knižnice a na spúšťač jednej úlohy (Rozpoznávanie textu) ukáže jeden dialóg `IndexStartFlow` a službu spustí až po potvrdení (Zrušiť nespustí nič); mobilné dáta bez modelu: „Stiahnuť a spustiť" = `allow_metered` true, „Spustiť bez hľadania predmetov" = false s príznakom `without_objects` a výber úloh služby potom nezapíše chybu hľadania predmetov (bez príznaku áno); Wi-Fi (`ShadowConnectivityManager`): dve tlačidlá, „Spustiť" = false; počas behu (`liveProgress`) ťuk ukáže rozpis a jeho „Spracovať všetko" dialóg štartu s vetou „Spracovanie už beží…"; „Vymazať cache" až po potvrdení s rovnakým nadpisom; „Kopírovať adresu" pri vypnutom serveri nie je vidieť; „Stále preskočiť potvrdenie vymazania súborov" nie je vidieť ani pri hľadaní |
| `AlbumExcludedSmokeTest` | album ⋮ „Dočasne zobraziť vylúčené": v bežnom albume položky nie sú; v režime „Zobraziť všetko" pri hesle vylúčených ťuk prepínač nezapne bez hesla, bez hesla zapne, otočenie ho nechá, vypnutie je bez hesla, `finish()` ho vynuluje; zamknutý a zároveň vylúčený priečinok sa ani po zapnutí neprehľadá (MediaStore podvrhnutý vlastným `ContentProvider`, vylúčený nezamknutý priečinok sa po zapnutí ukáže) |
| `SlovakOverridesSmokeTest` | v slovenčine (`@Config(qualifiers = "sk")`, zlúčené zdroje) vyhrá prepis textov knižnice commons z `values-sk/strings_commons_sk.xml`: `select_all` „Vybrať všetko", `loading` „Načítavam…", `search_folders` „Hľadať priečinky", `search` „Hľadať", `deleting_folder` a `deleting_items` so slovesom „vymazať"; `app_launcher_name` „Galéria+", `switch_to_file_search` „Hľadať v knižnici" |

Prostredie (`SmokeEnv`): udelené oprávnenia (`READ_MEDIA_*`, `POST_NOTIFICATIONS`, „Prístup ku všetkým súborom"
cez AppOps), vypnuté automatické spracovanie (`auto_index=false`), uvítanie videné, bez kontroly aktualizácií
a bez dialógu „Čo je nové", **bez siete** (všetko okrem localhostu ide na mŕtvy proxy).

**Vlákna na pozadí.** `ensureBackgroundThread` je obyčajný `Thread`, výsledok sa vracia cez `runOnUiThread`.
Jedno vyprázdnenie hlavného looperu nestačí (vlákno ešte beží), preto testy po spustení, po `recreate()`, po
každom ťuku v Nastaveniach a v menu volajú `SmokeEnv.settle()`: opakovane vyprázdni hlavný looper (posúva aj
hodiny Robolectricu) a čaká, kým neskončia vlákna založené počas testu – nečinné vlákna zásobníkov (Glide,
Room, korutiny, loopery, server čakajúci na spojenie) a daemon vlákna (napr. dobeh servera rodinného
prepojenia) sa nečakajú, ich výnimku však zachytávač zachytí, kým beží. Až potom sa spustia callbacky ako `gotDirectories`, takže pád v nich test
zachytí. `assertNoBackgroundCrash` aj `tearDown` volajú `settle()` najprv, výnimka z vlákna na pozadí test zhodí.
Limit čakania je **3 s reálneho času**: vlákno, ktoré beží dlhšie, sa vypíše (`DYM settle: vlákna bežia aj po…`)
a zachytávač výnimiek ostane zapnutý – ak vlákno spadne neskôr, zlyhá `setUp` ďalšieho testu s textom
„výnimka z vlákna predošlého testu". Čo kontrola nepokryje: vlákna, ktoré vzniknú ešte pred `setUp`
(v `App.onCreate` pri úplne prvom teste v JVM), a práca v zásobníkoch vlákien (Glide, Room), na ktorú sa
nečaká (jej výsledok sa spustí, ak dobehne do konca `settle`). Samotnú poistku stráži `SmokeEnvTest`.
Artefakty Robolectricu sú ošetrené v teste, nie v appke: natívne knižnice dekodérov (Glide WebP,
android-gif-drawable) majú shadow statického inicializátora (`NativeLibraryShadows`, zapnuté v
`src/test/resources/org/fossify/gallery/ui/robolectric.properties`; aj `JxlCoder` z jxl-coder-glide – bez neho
sa nezostaví register Glide a v testoch sa nenačíta žiadna miniatúra), veľkosť tapety dopĺňa `WallpaperSizeShadow`,
chýbajúce EGL (OpenGL) na vlákne na pozadí sa ignoruje s výpisom (`SmokeEnv.robolectricArtifact`).
Vo výstupe testu (`build/test-results/…xml`, riadky `DYM …`) je vidieť, čo ktorá aktivita / položka menu /
riadok Nastavení spustili.

### Mapy vstupov: `NavigationMap` a `FunctionMap`

Dve tabuľky v `ui/` hovoria, čo všetko dnes appka vie spustiť z hlavnej obrazovky a z Nastavení. Riadky sú z auditu
0.69 (`audit-1-mapa.md`: tab. 1 = vstupy hlavnej obrazovky „r. N“, X23 = návrat zo „Zobraziť všetko“, tab. 3 =
spúšťače v Nastaveniach S1–S30). Strážia pravidlo 7 („nič sa nesmie stratiť“) pri prestavbe navigácie.

- **`NavigationMap`** – vstupy, ktoré otvárajú inú obrazovku: kde je vstup (`Place`), čím sa vyvolá (`Trigger`:
  položka menu, ťuk na id, obsluha dynamického riadku, ⋮ v MediaActivity, statický riadok) a čo sa má spustiť
  (`Target`: trieda alebo akcia, extras, chýbajúce extras, `startActivityForResult`, stav po ťuku).
- **`FunctionMap`** – vstupy bez novej obrazovky appky: spustenie a zastavenie spracovania, automatické akcie, ⋮
  položky s dialógom alebo prepínačom a spúšťače v Nastaveniach. Účinok (`Effect`): úloha `IndexingService`,
  iná služba, systémová obrazovka, dialóg (s textom), hláška, prepínač, viditeľnosť, „dá sa ťuknúť“, práca na pozadí.
  Riadok, ktorého účinok závisí od režimu, má `expectedInCopy` (napr. uvítanie: ostrá appka spustí spracovanie,
  kópia ukáže upozornenie a nič nespustí; „Skontrolovať aktualizácie“: v kópii sa nedá ťuknúť).
- Dynamické riadky zoznamov a mriežok (dlaždica v mriežke Priečinkov, virtuálne Obľúbené a Kôš, fotka vo
  Fotkách) v Robolectricu bez fotiek v MediaStore nevzniknú. Dymový test preto volá
  obsluhu (`itemClicked`, `openRecentPhoto`) cez reflexiu – overí cieľ, ale **nie ťuk**. Ťuk stráži statický test:
  `Trigger.Handler` má povinné `callSites` (funkcia obrazovky + texty), aspoň jeden z nich je volanie obsluhy
  v poslucháči a ďalšie strážia, odkiaľ sa riadok berie (napr. `path = FAVORITES` v `gotDirectories`).
- Od E1a kroku 3 sú vo Viac aj odkazy do Nastavení (NavigationMap „A40“: `SettingsActivity` s `EXTRA_FOCUS_ROW`),
  Fotoaparát pre PC, Prepojený telefón, pomoc s batériou a Ďalšie aplikácie (r. 19, z ⋮ odstránené); FunctionMap
  má ťuk na stav, Podobné bez indexu (dialóg štartu + úloha), podržanie stavu a Rozpis (A34), Zastaviť spracovanie
  (A18, beh nastaví `liveProgress`, test ho po každom riadku vynuluje) a riadok aktualizácií (A40).
- Čo sa v Robolectricu vyvolať nedá (Podobné a duplikáty s indexom, Zastaviť v notifikácii, automatické
  akcie, skryté riadky Nastavení), má `Trigger.Static` alebo `hiddenInTest` s dôvodom a kľúčovým miestom v kóde –
  stráži ho statický test (vrstva A), ktorý beží vždy.

**Pri zmene navigácie** (napr. štyri karty v E1a) sa riadky neodstraňujú, ale **prepíšu na nové miesto**: zmeň
`place`/`screen`, `trigger` (nové id, iná obrazovka), pri dynamických riadkoch `callSites` (nová funkcia
a poslucháč, napr. mriežka Posledných v karte Fotky) a pri statických riadkoch súbor a hľadaný text. `target`
a `expected` meň len vtedy, keď sa mení aj správanie (a zmena je v zadaní). Vstup, ktorý zámerne zaniká (napr. pole
„Hľadať…“ na Domove), sa nahradí riadkom s náhradou (pole v hornej lište) – nikdy nie bez náhrady. Ak pribudne
nový vstup, pridaj riadok. Od E1a kroku 1 je mapa na štyroch kartách: vstup v karte má `Screen` so súborom karty
(`PhotosTab`, `MemoryStrip`, `SearchTab`, `MoreTab`), zaniknuté vstupy (r. 24, 31, 35, 52, 53) nahrádza pole
v lište, ikona Fotoaparát a riadok Podobné a duplikáty vo Viac. Od E1a kroku 2 vedú r. 16 (Kôš), 28 a 50 (Dokumenty), 32 (Obľúbené) a 51 (Špeciálne fotky) a nový riadok A25 (Sféry → MediaActivity s `Pictures/Sfera`) z čipov riadku Zbierky (`Screen.COLLECTIONS_ROW`); riadok môže mať `prepare` (napr. priečinok Sféry pred spustením). `NavigationMapStaticTest.zbierkyVeduZCipov` stráži, že žiadny riadok nie je „dočasne“ bez miesta. FunctionMap r. 22 (A2: potiahnutie na riadku Zbierky neprepne kartu) je statický riadok s kľúčovým miestom v `CollectionsScrollView.dispatchTouchEvent`. Statické testy kontrolujú aj pokrytie riadkov
auditu – NavigationMap podľa dodatku e1a-1 (vstupy, ktoré otvárajú obrazovku) a X23, FunctionMap S1–S30, spustenia spracovania, Zastaviť a ⋮ r. 5–9, 11–15 –, takže
chýbajúci riadok z týchto zoznamov zhodí bránu. Pri S1, S29 a S30 sa kontroluje len číslo (aspoň jedna vetva a/b).

### Ako pridať aktivitu do `LaunchTable`

Nová aktivita v manifeste sa otestuje sama s prázdnym intentom. Ak potrebuje vstup (cestu k fotke, id osoby…),
doplň do `LaunchTable.entries` riadok s rovnakými extras, aké jej posiela appka:

```kotlin
"$APP.activities.NovaActivity" to Entry { i, f -> i.putExtra(PATH, f.photo.absolutePath) },
```

`SmokeFixtures` ponúka priečinok `dir` s tromi JPEG fotkami (`photos`, `photo`) a guľovú fotku `sphere` (2 : 1).
Lambda beží s kontextom appky ako príjemcom (`this`), takže vie urobiť aj `content://` cez FileProvider – tak
otvárajú fotku iné appky (`PhotoActivity`, `PhotoVideoActivity`). Vstup, ktorý ide mimo intentu (napr.
`PathTransfer.forCompare` pre `ComparatorActivity`), nastav v tej istej lambde.
Preskočiť smieš len so zdôvodnením: `Entry(skip = "vyžaduje skutočnú kameru")`. Že sa aktivita bez vstupu hneď
sama zavrie, je v poriadku (vo výstupe `SAMA SA ZAVRELA`). Ak má so vstupom obrazovka naozaj zostať otvorená,
daj `Entry(resumes = true) { … }` – test potom zlyhá, keď sa sama zavrie (vstup prestal sedieť).

### Čo znamená zlyhanie

- **výnimka v produkčnom kóde** (stack ukazuje na `org.fossify.gallery…`): skoro isto by padla aj na telefóne.
  Test neoslabuj ani nepreskakuj – oprav kód. Ak opravu robí iná línia, označ test `@Ignore("PÁD: …")`
  s presným popisom a nález nahlás vedúcemu.
- **artefakt Robolectricu** (chýba natívna knižnica, kamera, MediaStore, OpenGL…): ošetri v teste (shadow,
  príprava dát) alebo záznamom v `LaunchTable` so `skip` a dôvodom.
- **`zoznamSediSPackageManagerom`**: zlúčený manifest a systém vidia iné aktivity – zlá konfigurácia testov.

## C. Snímky obrazoviek pre vedúceho (`-Pui -Psnimky`, nie brána)

```
./gradlew :app:testFossDebugUnitTest -Pui -Psnimky --tests 'org.fossify.gallery.ui.ScreenshotsTest'
# ostrá appka (uvítanie a párovanie tak, ako ich vidí Lukáš)
./gradlew :app:testFossReleaseUnitTest -Pui -Psnimky -Pandroid.onlyEnableUnitTestForTheTestedBuildType=false \
    --tests 'org.fossify.gallery.ui.ScreenshotsTest'
```

`ScreenshotsTest` (balík `ui`) vykreslí kľúčové obrazovky v Robolectricu s natívnou grafikou
(`@GraphicsMode(NATIVE)`) na displeji približne ako Xiaomi 15 v slovenčine (`sk-rSK-w411dp-h915dp-xxhdpi`), každú vo
svetlej aj tmavej téme systému. PNG sú v `app/build/snimky/<nn>-<obrazovka>-<svetla|tmava>.png` – priečinok `build/`
je v `.gitignore`, **snímky sa necommitujú**. Nie sú brána: pixely sa medzi strojmi líšia, slúžia len na
posúdenie jednotnosti UI a na ukážku zmien.

- Bez `-Psnimky` je `ScreenshotsTest` vylúčený (aj z `--tests 'org.fossify.gallery.ui.*'`), bez `-Pui` celý balík.
- Zachytenie je vlastné (`ScreenCapture`): všetky okná appky (aktivita, dialóg, rozbalené ⋮ menu) sa nakreslia
  cez `View.draw` do jedného obrázka a pod dialógom sa stmaví pozadie ako na telefóne. Bez novej knižnice.
- Systémové lišty (stavový riadok, navigácia) na snímkach nie sú – Robolectric ich nekreslí. Obsah kreslený
  cez OpenGL (prehliadač Sféry) alebo kameru ostane prázdny.
- Okno „Skúšobná kópia“ je pred snímkami označené ako videné (`galeria_test_copy`/`notice_shown`); samo je na
  snímke `00-skusobna-kopia` (len v skúšobnej kópii).
- **Naplnená knižnica** (`LibraryFixtures`): 48 farebných JPEG v štyroch priečinkoch (DCIM/Camera,
  Pictures/Screenshots, Pictures/WhatsApp Images, Pictures/Výlet), dve za deň každých 11 dní, jedno video a päť
  fotiek z dnešného dňa pred rokom (karta Spomienka „Pred rokom“; `LibraryFixtures(withMemory = false)` je bez
  nej). `FakeMediaStore` je testovací `ContentProvider` pre `media`: na každý dopyt vráti riadky skutočných
  súborov so stĺpcami, ktoré si dopyt vypýtal – Fotky (`PhotosGrid`), Spomienky (`Memories`) aj Priečinky
  (`MediaFetcher`) čítajú to isté ako na telefóne, produkčný kód sa nemení.
- `ScreenCapture` pred snímkou raz nakreslí okná naprázdno, zastaví animácie pohľadov a posunie hodiny: animácia
  rozloženia mriežky priečinkov (`layoutAnimation`) by inak ostala na začiatku (Robolectric nekreslí cez
  `ViewRootImpl`, čas kreslenia ostáva 0) a dlaždice by boli priehľadné.
- Obrazovky: hlavná s naplnenou knižnicou (Fotky, Priečinky, Hľadať, Viac navrchu aj na konci, ⋮ na Fotkách
  a Priečinkoch), lišta pri mierke písma 1,3 s bodkou na Viac (`22-lista-pismo-1-3`), Nastavenia posunuté na
  riadok z Viac (`21-nastavenia-na-riadku-server`, `-export`), Uvítanie, Nastavenia (vrch + sekcia
  Galéria+), Hľadať (prázdne a „pes"), Ľudia, Dokumenty, Spomienky, Podobné a duplikáty, Sféra (snímanie,
  prehliadač), Server pre PC (kamera), párovanie, priečinok s fotkami, prehliadač s fotkou, potvrdenie mazania.
  Novú obrazovku pridáš riadkom do príslušného testu (`shoot(intent) { save(it, "nn-nazov") }`).

## Brána vedúceho (`scratchpad/tools/gate.sh`)

Brána beží mimo repozitára po krokoch (medzi krokmi sa uvoľní spoločný zámok Gradle), výstup je v
`scratchpad/tools/gate-<pracovná kópia>.out`:

```
scratchpad/tools/gate.sh <pracovná kópia>     # bez argumentu /home/user/gallery
```

Kroky: `compile` → `unit` (`:app:testFossDebugUnitTest`, statické pravidlá A) → `ui`
(`:app:testFossDebugUnitTest -Pui --tests 'org.fossify.gallery.ui.*'`, dymové testy B v režime skúšobnej kópie) →
`ui-ostra` (`:app:testFossReleaseUnitTest -Pui -Pandroid.onlyEnableUnitTestForTheTestedBuildType=false --tests
'org.fossify.gallery.ui.*'`, dymové testy B v režime ostrej appky) → `sphere` → kontrola
`git status --short app/schemas` (musí byť prázdna) → `detekt` → `lint`. Každý krok musí skončiť `exit=0`.
Snímky (C) v bráne nie sú – spúšťajú sa ručne, keď ich vedúci chce vidieť.

## Prečo to zatiaľ nebeží v CI

CI (`.github/workflows`) beží na **JDK 17**, Robolectric pre SDK 35/36 potrebuje **JDK 21**, a GitHub Actions
sú pre repozitár momentálne vypnuté. Statické testy (A) bežia všade, kde beží `testFossDebugUnitTest`.
Dymové testy (B) treba spúšťať ručne s `-Pui` (v kontajneri cez `gw.sh … -Pui`), kým CI neprejde na JDK 21
(a `android-all-instrumented` sa neuloží do cache).
