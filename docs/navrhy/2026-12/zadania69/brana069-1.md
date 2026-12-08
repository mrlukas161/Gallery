# Línia „brana069", krok 1 z 2 – opravy po záverečnej kontrole 0.69.0: pád pri `refreshItems`, Späť, text

Vetva `oprava069-brana`, pracovná kópia
`<scratchpad>/wt69/brana069`
(základ `origin/rel-0.69` = `6956dd49e`: všetky tri línie 0.69.0 sú zlúčené, verzia 0.69.0 / 95).

Záverečná krížová kontrola zlúčeného stromu (desať nezávislých pohľadov) našla chyby, ktoré vznikli až
SÚHROU línií alebo ich kontroly línií nevideli. Každý bod nižšie vedúci overil v kóde. Nálezy celé (scenár,
dôkaz, návrhy testov) sú v súbore
`<scratchpad>/zadania69/brana069-nalezy.md`
– PREČÍTAJ HO CELÝ a over si každý bod v kóde, než začneš. Kde sa návrh pohľadu líši od zadania, platí
zadanie.

Rob LEN tieto body. Žiadne refaktory, žiadne „vylepšenia" okolo. `changelog.html`, `gradle.properties`,
`detekt-baseline.xml`, `lint-baseline.xml` a `.github` NEMEŇ (vety zoznamu zmien opraví vedúci).
Krok 2 tej istej línie (iný programátor) rieši zneplatnenie pri zmene viditeľnosti – jeho body NErob.

## 1. `refreshItems()` z vlákna na pozadí mení obrazovku (P1 – pád appky)

Stav: `MainActivity.refreshItems()` (rozhranie `DirectoryOperationsListener`) je od línie E1a
`getDirectories(); mState.visibilityChanged()`. `visibilityChanged()` zneplatní cache a cez `onInvalidated`
zavolá `refreshShownTab()` → `onShown` karty na obrazovke → práca s pohľadmi (`FoldersTab.onShown` →
`CollectionsRow.refresh()` → `Chip.setText`, `beVisibleIf` …). `DirectoryAdapter` ale `listener?.refreshItems()`
volá aj z vlákna na pozadí:
- premenovanie priečinka (`ensureBackgroundThread { … updateDirectoryAfterRename(…); listener?.refreshItems() }`),
- vysypanie Koša z mriežky a „Vysypať a vypnúť Kôš" (spätné volanie `emptyTheRecycleBin` /
  `emptyAndDisableTheRecycleBin` beží na pozadí, navyše vnútri `try`, takže výnimka skončí hláškou
  „Vyskytla sa neznáma chyba" hneď po „Kôš bol vysypaný"),
- zrušenie Obľúbených (`DeletePolicy.Action.CLEAR_FAVORITES`, bez `try` → pád).

Na telefóne: `CalledFromWrongThreadException` (spoľahlivo, keď je v riadku Zbierky vidno čip Sféry – Lukáš ho
má). V 0.68 volalo `refreshItems()` len `getDirectories()`, ktoré je z pozadia bezpečné. `MainScreenState`
a jeho `Cache` navyše nie sú robené pre viac vlákien (počítadlá generácií; komentáre hovoria „hlavné vlákno").

Oprava – na JEDNOM mieste v `MainActivity`, nie vo volajúcich (`DirectoryAdapter` nemeň):
1. `refreshItems()`: `getDirectories()` ostáva volané tam, kde dnes (správanie z 0.68), a zneplatnenie stavu
   ide na hlavné vlákno: `runOnUiThread { mState.visibilityChanged() }`. Na hlavnom vlákne sa `runOnUiThread`
   vykoná hneď, takže doterajšie správanie (aj test `refreshItemsZneplatniFotkyASpomienku`) sa nemení.
2. Poistka pre každú ďalšiu cestu: `refreshShownTab()` sa nikdy nevykoná mimo hlavného vlákna (napr.
   `mState.onInvalidated = { runOnUiThread { refreshShownTab() } }`). Kontrola `isDestroyed` / `RESUMED` sa
   vyhodnotí až na hlavnom vlákne.
3. Prejdi VŠETKY volania `mState.visibilityChanged()`, `mState.libraryChanged()` a `mState.finish(…)` a ostatné
   metódy `DirectoryOperationsListener` v `MainActivity` (`recheckPinnedFolders`, `updateDirectories`,
   `deleteFolders`) a ku každej napíš do výsledku, z akého vlákna sa volá. Čo sa môže volať z pozadia a siaha
   na pohľady alebo na `mState`, oprav rovnako. (Vedúci overil: r. 862 `Handler` na hlavnom vlákne, r. 933
   spätné volanie `PcMarkedPrompt` v `runOnUiThread`, r. 1244 hlavné vlákno, r. 2195 `runOnUiThread` – over.)

Testy (musia ZLYHAŤ na pôvodnom kóde – over si to dočasným vrátením opravy a napíš to do výsledku):
- Dymový test (`ui/MainTabsSmokeTest.kt` alebo nový súbor vedľa): karta Priečinky na obrazovke,
  `refreshItems()` zavolané z iného vlákna (`Thread { activity.refreshItems() }`, `start`, `join`), potom
  dobehnutie hlavnej slučky. Očakávanie: zneplatnenie a `onShown` zobrazenej karty NEbežali na vlákne na pozadí
  (zachyť vlákno, na ktorom sa vykonali – napr. `mState.onInvalidated` obalený v teste – a porovnaj s hlavným),
  cache sú po dobehnutí zneplatnené, `SmokeEnv.assertNoBackgroundCrash`. Test nesmie stáť len na tom, či
  Robolectric vyhodí `CalledFromWrongThreadException` (nemusí).
- Skutočné cesty cez `DirectoryAdapter` na karte Priečinky (vzory `ui/DeleteSmokeTest.kt`,
  `ui/CollectionsSmokeTest.kt`, `CollectionsFixtures` s viditeľným čipom Sféry): (a) dlaždica Obľúbené →
  Zmazať → potvrdiť → žiadny pád na pozadí a obľúbené sú zrušené; (b) dlaždica Kôš → Zmazať (vysypanie) →
  potvrdiť → žiadny pád, Kôš prázdny a NEukáže sa hláška neznámej chyby; (c) jeden priečinok → Premenovať →
  potvrdiť → žiadny pád ani chybová hláška. Čo sa nedá spraviť bez krehkých čakaní, daj do `not_done`
  s dôvodom – aspoň (a) je povinné.
- Statická stráž do `conventions/` (vzor `MainTabStartupCallsTest`): v tele `MainActivity.refreshItems` nie je
  `mState.` mimo `runOnUiThread { … }` a `onInvalidated` nevolá `refreshShownTab()` priamo.

## 2. Späť na úvodnej karte nesmie potichu vychádzať z podpriečinkov skrytej karty Priečinky (P3)

Stav: `MainActivity.onBackPressedCompat()`. Zapnuté „Zoskupiť priame podpriečinky", úvodná karta Fotky (alebo
Hľadať, Viac). Na Priečinkoch otvoriť skupinu (`mCurrentPathPrefix` neprázdny), prepnúť na Fotky, Späť: prvý
blok sa preskočí (`mShownTab == start`) a vetva `else if (config.groupDirectSubfolders)` odoberie úroveň na
NEVIDITEĽNEJ karte Priečinky a vráti `true`. Na obrazovke sa nič nestane a appka sa nezavrie; treba toľko
stlačení navyše, koľko úrovní bolo otvorených.

Oprava: návrat o úroveň podpriečinka len vtedy, keď je karta Priečinky na obrazovke (`mShownTab ==
MainTab.FOLDERS`), alebo pri výbere pre inú appku či v núdzovom režime (tam sú len Priečinky). Inak pokračuj
ako pri prázdnom `mCurrentPathPrefix` (`appLockManager.lock(); false`). Ostatné vetvy (zatvorenie hľadania,
návrat na úvodnú kartu, prednosť podpriečinkov na karte Priečinky) nemeň.

Test: dymový – úvodná karta Fotky, zoskupovanie zapnuté, otvorená skupina na Priečinkoch, prepnutie na Fotky,
Späť → `onBackPressedCompat()` vráti `false` a `mCurrentPathPrefix` sa nezmenil. A opačne: na karte Priečinky
v skupine Späť vyjde o úroveň (doterajšie správanie). Ak je rozhodovanie čistá logika, daj ho do
`MainScreenRules` s tabuľkovým testom (všetky kombinácie: karta, úvodná karta, hľadanie otvorené, skupina
otvorená, výber pre inú appku, núdzový režim).

## 3. Starý názov karty v texte chyby (P3)

`app/src/main/res/values/strings_c4.xml`: `c4_recent_failed` „Posledné fotky sa nepodarilo načítať" →
„Fotky sa nepodarilo načítať" (karta sa od 0.69 volá Fotky). Kľúč ostáva. Pozri, či rovnaký kľúč nie je
v inom jazyku alebo v teste s presným textom.

## 4. Chýbajúci test: prepnutie karty ukončí výber viacerých (P3, len test)

`FoldersTab.onHidden` a `PhotosTab.onHidden` volajú `finishActMode()`; žiadny test to nestráži. Pridaj dymový
test pre Priečinky aj Fotky (aspoň jedna položka): dlhé podržanie prvej položky → výber je aktívny → ťuk na
kartu Hľadať → výber skončil a nič nie je označené. Produkčný kód pri tom nemeň (ak test odhalí chybu, napíš
ju do výsledku).

## Čo vrátiť
Okrem povinných polí: ku každému bodu, či test zlyhal na pôvodnom kóde; tabuľku vlákien z bodu 1.3; počty
testov. Toto NIE JE posledný krok línie: stačí `:app:compileFossDebugKotlin`, cielené testy (jednotkové aj
dymové s `-Pui`, ktorých sa zmena týka) a `:app:detekt`. Do `changelog` vety pre používateľa po slovensky
(tykanie), bez technických slov. Do `not_verified` všetko, čo sa dá overiť len na telefóne.
