# Línia „poistka", krok 1 – automatická poistka proti pádom (statické pravidlá + dymové spustenie obrazoviek)

Vetva `test-poistka-068`, pracovná kópia `scratchpad/wt/poistka`, základ `origin/rel-0.68`.

## Prečo
Nemáme telefón ani emulátor (v kontajneri nie je KVM) a GitHub Actions sú pre repozitár práve vypnuté.
Verzia 0.68.0 pritom zlučuje sedem línií opráv. Chceme, aby pád pri štarte appky alebo pri otvorení obrazovky
zachytil test na JVM, nie Lukáš na telefóne (downgrade bez odinštalovania nejde a odinštalovanie by zmazalo
nenahraditeľné dáta). Podklad: `scratchpad/diag/ui-plan/ui-etapy.md` kap. 3 (E0) a oponentúra
`scratchpad/diag/ui-plan/kritika.md` bod D7 – prečítaj obe časti, tu je rozhodnutie vedúceho, čo z nich robíme TERAZ.

## Výnimky zo SPOLOCNE.md pre túto líniu (rozhodnutie vedúceho)
- Smieš meniť `app/build.gradle.kts` a `gradle/libs.versions.toml`, ale LEN: `testOptions`, `testImplementation`
  a verzie testovacích knižníc. Do APK sa nesmie dostať nič (žiadne `implementation`, `debugImplementation`).
- „Žiadne nové knižnice" platí pre appku; testovacie knižnice (Robolectric, androidx.test, prípadne Roborazzi
  v kroku 2) sú povolené.
- Produkčný kód NEMEŇ. Jediná povolená výnimka: ak sa skutočná trieda `App` nedá v Robolectricu spustiť a jediná
  cesta je podtrieda pre testy, smieš spraviť `App` `open` (nič iné). Radšej však testuj skutočnú `App`.
- Nové texty nepridávaš, changelog je prázdny (interná vec).

## A. Statické testy pravidiel (čisté JVM, bežia VŽDY v `:app:testFossDebugUnitTest`)
Balík `app/src/test/kotlin/org/fossify/gallery/conventions/`. Čítajú zdrojáky z pracovného priečinka testov
(over si, že je to `app/`; cestu hľadaj odolne, nie natvrdo). Každý test má pri zlyhaní vypísať presný
súbor:riadok a čo treba opraviť. Dnešné výskyty, ktoré sú porušením, NEOPRAVUJ v produkčnom kóde – daj ich do
pomenovaného zoznamu výnimiek v teste (s komentárom „dlh, rieši sa v 0.69") a vypíš ich vo výsledku v `risks`.
Test potom stráži, aby nepribúdali nové.
1. `FastScrollerLayoutTest`: každý `RecyclerView`/`MyRecyclerView` vnútri `RecyclerViewFastScroller` v
   `res/layout*/*.xml` má `app:layoutManager` (železné pravidlo 5 – vzniklo zo skutočného pádu).
2. `ManifestTargetsTest`: každá trieda aktivity/služby/receivera, na ktorú kód odkazuje cez `Intent(…, X::class.java)`,
   `startActivity`/`startService`/`PendingIntent` s `X::class.java`, je v `AndroidManifest.xml` (zlúčenom zo
   `src/main` + flavorov, ak ich majú). Opačne: každá aktivita v manifeste má existujúcu triedu.
3. `ForegroundServiceTest`: každá služba, ktorá volá `startForeground`, má v manifeste `foregroundServiceType`
   a k nemu deklarované oprávnenie `FOREGROUND_SERVICE_<TYP>` (+ `FOREGROUND_SERVICE`); typ použitý v kóde
   (`ServiceInfo.FOREGROUND_SERVICE_TYPE_…`) sedí s manifestom. Pád `MissingForegroundServiceTypeException` /
   `SecurityException` je na Androide 14+ okamžitý.
4. `MenuHandlersTest`: každé `android:id` položky v `res/menu/*.xml` má aspoň jedno použitie `R.id.<id>` v
   `src/main/kotlin` (položka menu bez obsluhy = nefunkčná funkcia). Nepoužité vypíš; ak ide o upstream menu,
   ktoré appka nenafukuje, daj do výnimiek s dôvodom.
5. `DialogPatternTest`: v `src/main/kotlin` nie je `AlertDialog.Builder(` ani `DatePickerDialog(` mimo zoznamu
   výnimiek (pravidlo 4).
6. `LayoutBindingIdsTest` (ak sa dá lacno): každé `@+id` použité v kóde cez `findViewById(R.id.x)` existuje v
   niektorom layoute. (ViewBinding to stráži pri kompilácii, toto je len pre `findViewById`.) Ak je výskytov
   nula, test vynechaj a napíš to.
Nálezy, ktoré vyzerajú ako SKUTOČNÁ chyba (napr. služba bez typu, aktivita mimo manifestu, položka menu bez
obsluhy v našom kóde), neschovávaj do výnimiek potichu: vypíš ich v `not_done` s presným miestom, aby ich vedúci
rozdal na opravu.

## B. Dymové testy na Robolectricu (bežia LEN s `-Pui`)
Balík `app/src/test/kotlin/org/fossify/gallery/ui/`.
- Gradle: `testOptions.unitTests.isIncludeAndroidResources = providers.gradleProperty("ui").isPresent`
  (nie natrvalo – bežné unit testy musia ostať rovnako rýchle), bez `-Pui` sa `**/ui/**` vylúči
  (`it.exclude`), `maxHeapSize` pre `-Pui` rozumne (stroj má 15 GB a beží na ňom viac agentov; najviac 3g).
  Robolectric 4.18.1 (SDK 36 potrebuje JDK 21 – v kontajneri je). Verzie si over v Maven Central; ber len
  verzie staršie ako 14 dní. Runtime `android-all-instrumented` si Robolectric sťahuje sám pri prvom behu
  (~150 MB, cez proxy z `JAVA_TOOL_OPTIONS`); ak to sieť nepustí, vyrieš to cez Gradle konfiguráciu +
  `robolectric.dependency.dir`/`robolectric.offline`, nie vypnutím TLS ani obchádzaním proxy.
- `AppStartSmokeTest`: skutočná `App.onCreate` prejde bez výnimky (toto je najdôležitejší test).
- `ActivityLaunchSmokeTest`: parametrizovaný cez VŠETKY aktivity zo zlúčeného manifestu
  (`packageManager.getPackageInfo(…, GET_ACTIVITIES)`), nie cez ručný zoznam – nová aktivita sa otestuje sama.
  Pre každú: intent s extras z tabuľky `LaunchTable.kt` (napr. MediaActivity s `DIRECTORY`, ViewPagerActivity
  s cestou k vygenerovanému obrázku v `TemporaryFolder`, PersonActivity s id osoby, SphereViewer s cestou…),
  spustiť cez `ActivityScenario`, dostať do RESUMED, vyprázdniť hlavný looper, `recreate()` (otočenie),
  zavrieť. Zlyhanie = akákoľvek výnimka. Aktivita smie byť preskočená len záznamom v tabuľke s dôvodom
  (napr. vyžaduje skutočnú kameru); že sa sama hneď zavrie (chýba vstup), je v poriadku, ale vypíš to.
  Pred testom: udelené oprávnenia (`READ_MEDIA_IMAGES`, `READ_MEDIA_VIDEO`, `POST_NOTIFICATIONS`, podľa potreby
  `MANAGE_EXTERNAL_STORAGE` cez shadow), prefs nastavené tak, aby sa nespúšťali úvodné dialógy a automatické
  spracovanie (pozri riziká v ui-etapy.md kap. 3.1), pár vygenerovaných JPEG súborov.
- `MainScreenSmokeTest`: MainActivity – ťuk na každú položku spodnej lišty; pre každú položku hlavného menu
  (`menu_main.xml`) `performIdentifierAction` → žiadna výnimka; zaznamenaj, čo sa spustilo (aktivita/dialóg).
  To isté v režime výberu pre inú appku (`ACTION_PICK image/*`, `GET_CONTENT`): lišta skrytá, ostanú Priečinky.
- `SettingsSmokeTest`: SettingsActivity sa otvorí; `performClick` na každý riadok nastavení (holder) nesmie
  hodiť výnimku (otvorené dialógy zavri). Beží v izolovaných dátach Robolectricu, takže deštruktívne riadky
  sú neškodné; riadky, ktoré otvárajú systémový výber súboru, len over, že intent vznikol.
- Ak test odhalí SKUTOČNÝ pád produkčného kódu: test NEOSLABUJ a nepreskakuj. Zisti príčinu (stack trace,
  súbor:riadok) a rozhodni: (a) je to artefakt Robolectricu (chýba natívna knižnica, kamera, MediaStore) →
  ošetri v teste shadowom alebo záznamom v `LaunchTable` s dôvodom; (b) je to chyba, ktorá by padla aj na
  telefóne → NEOPRAVUJ produkčný kód (iné línie práve menia tie isté súbory), označ test `@Ignore("PÁD: …")`
  s presným popisom a vypíš nález v `not_done` (súbor:riadok, stack, scenár na telefóne, návrh opravy).
  Vedúci opravu zadá po zlúčení línií.

## Overenie
- `gw.sh <wt> :app:compileFossDebugKotlin :app:testFossDebugUnitTest` (BEZ -Pui) – exit 0, počet testov
  = pôvodný + statické; čas porovnaj s behom pred zmenou (nesmie narásť o zlúčenie zdrojov).
- `gw.sh <wt> :app:testFossDebugUnitTest -Pui --tests 'org.fossify.gallery.ui.*'` – exit 0; vo výsledku uveď
  počet spustených/preskočených aktivít a čas behu.
- `:app:detekt` exit 0 (detekt kontroluje aj testy? over; ak áno, kód testov mu musí vyhovieť bez baseline).
- Do `docs/testy/poistka.md` (nový súbor) napíš stručne: čo ktorý test stráži, ako sa spúšťa, ako pridať
  aktivitu do `LaunchTable`, čo znamená zlyhanie a prečo to v CI (JDK 17) zatiaľ nebeží.

## Výsledok
Okrem štandardných polí: zoznam aktivít (spustená / preskočená + dôvod / sama sa zavrela), zoznam výnimiek
v statických testoch (dlh) a zoznam SKUTOČNÝCH nálezov v `not_done`. `changelog` nechaj prázdny.
