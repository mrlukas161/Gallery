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
| `DialogPatternTest` | v `src/main/kotlin` nie je `AlertDialog.Builder(` ani `DatePickerDialog(` | železné pravidlo 4 (len `getAlertDialogBuilder` + `setupDialogStuff`) |
| `LayoutBindingIdsTest` | `findViewById(R.id.x)` (R appky) mieri na id, ktoré je v niektorom `res/layout*/*.xml` | ViewBinding to stráži pri kompilácii, `findViewById` nie |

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
| `MainMenuSmokeTest` | parametrizovaný cez položky `res/menu/menu_main.xml`: každá v čerstvých dátach cez `performIdentifierAction` – musí mať obsluhu a nič nezhodiť; zaznamená, čo spustila (aktivita/dialóg) |
| `ModeSmokeTest` | vypíše `REŽIM: ostrá appka (…)` alebo `REŽIM: skúšobná kópia (…)`; každý ďalší test si cez `Assume` vyberie svoj režim: párovanie (ostrá appka obsah párovania, kópia len vysvetlenie a bez rodinného servera), prvé spustenie (ostrá appka uvítanie, kópia upozornenie), Nastavenia (ostrá appka „Skontrolovať aktualizácie" a automatickú kontrolu, kópia len verziu a prepínač ani pri hľadaní) |
| `SettingsSmokeTest` | Nastavenia sa otvoria a `performClick` na každý **viditeľný** riadok `…_holder` s obsluhou nehodí výnimku (skryté sa len vypíšu – napr. „Použiť angličtinu" je od Androidu 13 skrytá a ukončí proces); dialógy sa zavrú bez potvrdenia, iné obrazovky a systémový výber súboru sa len zaznamenajú |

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
`src/test/resources/org/fossify/gallery/ui/robolectric.properties`), veľkosť tapety dopĺňa `WallpaperSizeShadow`,
chýbajúce EGL (OpenGL) na vlákne na pozadí sa ignoruje s výpisom (`SmokeEnv.robolectricArtifact`).
Vo výstupe testu (`build/test-results/…xml`, riadky `DYM …`) je vidieť, čo ktorá aktivita / položka menu /
riadok Nastavení spustili.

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
- Obrazovky: hlavná (Domov, Priečinky, Posledné, Preskúmať, ⋮ menu), Uvítanie, Nastavenia (vrch + sekcia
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
