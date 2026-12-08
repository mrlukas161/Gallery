# Nálezy záverečnej krížovej kontroly 0.69.0, ktoré rieši línia „brana069"

Strom `6956dd49e` (rel-0.69), základ porovnania `796bd5fdc` (0.68.0). Nálezy sú doslovné výstupy
nezávislých pohľadov; ten istý pád (`refreshItems`) našlo päť pohľadov nezávisle – sú tu všetky,
lebo každý pridáva iné cesty a iné návrhy testov. Čísla riadkov platia pre strom `6956dd49e`.

## Pohľad „mazanie", nález 1 (P1) → krok 1, bod 1

**Názov**

Zrušenie Obľúbených (Zmazať na priečinku Obľúbené) zhodí appku a vysypanie Koša cez Priečinky ukáže „Vyskytla sa
neznáma chyba“. Príčina: refreshItems() z E1a teraz ťahá zmenu UI a DirectoryAdapter ju volá z vlákna na pozadí

**Miesto**

app/src/main/kotlin/org/fossify/gallery/activities/MainActivity.kt:2296

**Scenár**

Karta Priečinky, v riadku Zbierky je vidno čip Sféry (Lukáš má Pictures/Sfera, vznikla v 0.67 snímaním Sféry). (1)
Dlhé podržanie dlaždice Obľúbené, Zmazať, „Áno“. DirectoryAdapter.deleteFolders(CLEAR_FAVORITES) spustí
ensureBackgroundThread { mediaDB.clearFavorites(); favoritesDB.clearFavorites(); listener?.refreshItems() }. To je
MainActivity.refreshItems() → mState.visibilityChanged() → onInvalidated → refreshShownTab() → FoldersTab.onShown →
CollectionsRow.refresh() → showSphereCount() → binding.collectionsSpheres.text = … Všetko beží na vlákne na pozadí.
Chip.setText → TextView.setText → checkForRelayout → requestLayout → ViewRootImpl.checkThread hodí
CalledFromWrongThreadException. Výnimka na holom Thread nie je zachytená a appka padne (označenia sú už zrušené).
(2) Zmazať na dlaždici Kôš alebo CAB „Vysypať Kôš“ / „Vysypať a vypnúť Kôš“: emptyTheRecycleBin volá callback {
listener?.refreshItems() } vo vnútri try na vlákne na pozadí. Tá istá výnimka skončí v catch a po hláške „Kôš bol
vysypaný“ príde ešte „Vyskytla sa neznáma chyba“. Používateľ si myslí, že vysypanie zlyhalo. Riadok Zbierky sa v tom
behu neobnoví. V 0.68.0 refreshItems() volalo len getDirectories(), ktorá je na vlákno bezpečná, preto je to
regresia zo súhry E1a (visibilityChanged v refreshItems) a nezmenených ciest mazania v DirectoryAdapter. Dymové
testy to nevidia: v Robolectricu nie je priečinok Sféry, takže čip nikdy nemá rozloženie.

**Dôkaz**

MainActivity.kt:2296-2299: `override fun refreshItems() { getDirectories(); mState.visibilityChanged() }` (v
796bd5fdc len `getDirectories()`, pridané v 1e596e0b3). MainScreenState.kt:120-123: visibilityChanged →
`onInvalidated?.invoke()`. MainActivity.kt:442: `mState.onInvalidated = { refreshShownTab() }`. Na r. 485-491 je
kontrola len isDestroyed/RESUMED, vlákno sa nekontroluje → `mPages[it]?.onShown(first = false)`. FoldersTab.onShown
→ `collections.refresh()`. CollectionsRow.kt:66-70 a 87/93: `view.text = name`. DirectoryAdapter.kt:701-706:
`ensureBackgroundThread { activity.mediaDB.clearFavorites(); activity.favoritesDB.clearFavorites();
listener?.refreshItems() }`. DirectoryAdapter.kt:418-423: `activity.emptyTheRecycleBin { listener?.refreshItems()
}`. extensions/Activity.kt:525-537: callback?.invoke() je v try na pozadí, `catch (e: Exception) {
toast(unknown_error_occurred) }`. Bytekód material 1.13.0 Chip.setText: volá AppCompatCheckBox.setText s textom
(shouldDrawText=false, konštruktor volá setShouldDrawText(false)). Na pozadí sa refreshItems volá aj pri premenovaní
priečinka (DirectoryAdapter.kt:333) a pri „Vysypať a vypnúť Kôš“ (r. 432). Sám MainActivity si to inde stráži (r.
1948 `runOnUiThread { mCollections.showLoaded(collections) }`, r. 2051).

**Návrh pohľadu (zadanie má prednosť)**

V MainActivity.refreshItems presunúť prácu na hlavné vlákno: `override fun refreshItems() { runOnUiThread {
getDirectories(); mState.visibilityChanged() } }`. Stačí aj obaliť len `mState.visibilityChanged()`. Prípadne nech
aj MainScreenState.onInvalidated v MainActivity volá `runOnUiThread { refreshShownTab() }`, aby ju nič na pozadí
nemohlo dosiahnuť priamo. Pridať dymový test: CollectionsRow s naplneným čipom Sféry (Loaded.sphere != null, čip po
layoute), potom DirectoryAdapter CLEAR_FAVORITES alebo refreshItems() volané z Thread a čakanie na dobehnutie bez
výnimky. Pridať aj statickú stráž, že `listener?.refreshItems()` v ensureBackgroundThread je bezpečné.

## Pohľad „viditelnost", nález 1 (P1) → krok 1, bod 1

**Názov**

refreshItems() sa volá z vlákna na pozadí a nové visibilityChanged() v ňom mení obrazovku: pád pri zrušení
Obľúbených, chybové hlásenia pri premenovaní priečinka a vysypaní Koša

**Miesto**

app/src/main/kotlin/org/fossify/gallery/activities/MainActivity.kt:2296

**Scenár**

Používateľ má na Priečinkoch vidno čip Sféry (priečinok Pictures/Sfera existuje a nie je zamknutý; Lukáš Sféru
používa). Na Priečinkoch podrží priečinok Obľúbené, dá Zmazať a potvrdí zrušenie označenia.
DirectoryAdapter.kt:701-706 spustí `ensureBackgroundThread { mediaDB.clearFavorites(); favoritesDB.clearFavorites();
listener?.refreshItems() }`. V 0.69 robí refreshItems navyše `mState.visibilityChanged()`. To zavolá onInvalidated →
refreshShownTab → FoldersTab.onShown → CollectionsRow.refresh() → showSphereCount → `view.text = …` na čipe Sféry,
ktorý má šírku wrap_content. TextView.checkForRelayout vtedy volá requestLayout, ViewRootImpl.checkThread vyhodí
CalledFromWrongThreadException a ensureBackgroundThread výnimku nezachytí, takže appka padne. Rovnaká cesta:
premenovanie jedného priečinka (DirectoryAdapter.kt:330-335) skončí hlásením „Chyba:
…CalledFromWrongThreadException…“, lebo výnimku zachytí catch (Exception) → showErrorToast. Vysypanie Koša z
Priečinkov (emptyTheRecycleBin → callback v try) ukáže „Kôš bol vysypaný“ a hneď po ňom „Nastala neznáma chyba“. V
0.68 refreshItems obrazovku nemenil (len getDirectories, ktoré si výsledok posiela cez runOnUiThread), takže ide o
regresiu.

**Dôkaz**

MainActivity.kt:2296-2299: `override fun refreshItems() { getDirectories(); mState.visibilityChanged() }`.
MainScreenState.kt:120-123: visibilityChanged → `onInvalidated?.invoke()`. MainActivity.kt:442:
`mState.onInvalidated = { refreshShownTab() }`. MainActivity.kt:485-491: refreshShownTab overí len RESUMED a zavolá
`mPages[it]?.onShown(first = false)`. FoldersTab.kt:30: `collections.refresh()`. CollectionsRow.kt:66-70 a 93:
`view.text = activity.getString(R.string.e1a_collections_count, name, count)`. DirectoryAdapter.kt:701-706:
`ensureBackgroundThread { activity.mediaDB.clearFavorites(); activity.favoritesDB.clearFavorites();
listener?.refreshItems() }`. Podľa bajtkódu commons 6.1.6 je ensureBackgroundThread len `Thread { callback()
}.start()` bez try/catch. Styles_e1a.xml: CollectionsChip má layout_width wrap_content.

**Návrh pohľadu (zadanie má prednosť)**

V MainActivity.refreshItems presunúť zneplatnenie na hlavné vlákno: `override fun refreshItems() { getDirectories();
runOnUiThread { mState.visibilityChanged() } }`. Do refreshShownTab ako poistku pridať `if (Looper.myLooper() !=
Looper.getMainLooper()) { runOnUiThread { refreshShownTab() }; return }`. Pridať dymový test, ktorý zavolá
refreshItems() z Thread {} pri viditeľnom čipe Sféry (CollectionsFixtures) a overí, že nevznikne výnimka.

## Pohľad „viditelnost", nález 2 (P2) → krok 2, bod 1

**Názov**

Vylúčenie priečinka v Nastaveniach a skrytie priečinka na Priečinkoch nezneplatnia Fotky ani pás Spomienka –
vylúčené a skryté fotky na karte Fotky ostanú

**Miesto**

app/src/main/kotlin/org/fossify/gallery/activities/main/PhotosTab.kt:60

**Scenár**

(a) Fotky sú načítané. Používateľ ide na Viac → Nastavenia → Spravovať vylúčené priečinky, pridá priečinok
(ExcludedFoldersActivity.kt:81 `config.addExcludedFolder`) a vráti sa na kartu Fotky. PhotosTab.onResume zneplatní
cache len vtedy, keď je od výpočtu starší ako 2 minúty. Cache Fotiek má maxAge Long.MAX_VALUE, preto onShown →
loadPhotos nájde platnú cache a nič neprepočíta. Fotky z vylúčeného priečinka tak ostanú v mriežke, kým používateľ
nepotiahne nadol, nepribudne fotka alebo sa nevráti do appky po viac ako 2 minútach od výpočtu. Pás Spomienka ostane
bez prepočtu až 30 minút (HOME_MEMORIES_MIN_INTERVAL). To isté platí pre import nastavení (EXCLUDED_FOLDERS) a pre
skrytie v Nastavenia → Skryté priečinky. (b) Na Priečinkoch podrží priečinok a dá Skryť (pri vypnutom „Zobraziť
skryté“). DirectoryAdapter.hideFolder (r. 451-475) v tejto vetve volá len `listener?.updateDirectories(newDirs)`,
nie refreshItems, takže visibilityChanged sa nezavolá. Zadanie e1a-1 bod 2 pritom ráta s tým, že refreshItems sa
volá „po skrytí“. Fotky sa opravia len vedľajším účinkom, ak zápis .nomedia do MediaStore zmení posledné _ID
(checkLastMediaChanged → libraryChanged). Spomienku nezneplatní ani to. Železné pravidlo 2 hovorí, že vylúčené sa
nezobrazujú nikdy.

**Dôkaz**

PhotosTab.kt:60-67: `if (state.recentPaths.isNotEmpty() && age > MainScreenState.RECENT_CACHE_MAX_AGE) {
photos.invalidate() }`. MainScreenState.kt:92: `val photos = Cache(Long.MAX_VALUE)`. visibilityChanged() volajú len
MainActivity.kt:862 (onStop handler), :1244 (prepínač dočasne skrytých) a :2298 (refreshItems). `grep -rn
visibilityChanged` v ExcludedFoldersActivity, HiddenFoldersActivity ani SettingsActivity nič nenájde.
DirectoryAdapter.kt:451-475: vetva `else` v hideFolder končí `finishActMode();
listener?.updateDirectories(newDirs)`.

**Návrh pohľadu (zadanie má prednosť)**

V MainActivity.onResume spočítať lacný podpis viditeľnosti: `(config.excludedFolders + config.includedFolders +
Visibility.lockedFolders(this)).hashCode()` (len nastavenia, bez disku). Pri zmene oproti uloženej hodnote zavolať
`mState.visibilityChanged()` ešte pred `mPages[it]?.onResume()`. Pre skrytie (.nomedia, ktoré podpis nevidí) pridať
procesný príznak (napr. `TemporaryToggles.visibilityEpoch++` alebo podobný @Volatile čítač). Zvýšiť ho v
HiddenFoldersActivity po addNoMedia aj v DirectoryAdapter.hideFolder a v onResume ho porovnať. V
DirectoryAdapter.hideFolder v oboch vetvách navyše zavolať `listener?.refreshItems()` (na hlavnom vlákne, pozri
nález 1). Pridať dymový test: Fotky načítané → addExcludedFolder → onResume → cache Fotiek je neplatná.

## Pohľad „viditelnost", nález 3 (P3) → krok 2, bod 2

**Názov**

Veta zoznamu zmien „na kartách neukáže starý zoznam“ je nepresná: po zamknutí alebo vypnutí skrytých ostane starý
obsah Fotiek a Spomienky na obrazovke, kým nedobehne nové načítanie

**Miesto**

app/src/main/assets/changelog.html:69

**Scenár**

Používateľ na Priečinkoch zamkne priečinok (refreshItems → visibilityChanged) a prepne na Fotky. PhotosTab.onShown →
loadPhotos spustí nový dopyt na pozadí, ale adaptér mriežky drží starý zoznam, takže náhľady fotiek zo zamknutého
priečinka sú vidno až do konca dopytu (celý MediaStore a filter, pri veľkej knižnici rádovo stovky ms až sekundy).
Pás Spomienka ukazuje starý názov a počet, kým nedobehne Memories.build. Ťuk na takú fotku je bezpečný, lebo
prehliadač si cez Visibility vypýta PIN, resp. sa zavrie. Riadok „Vyskúšaj“ v 0.68.0 („zamkni priečinok a pozri
kartu Posledné“) a veta 0.69.0 však sľubujú, že starý zoznam sa neukáže. Pri skúške uvidí Lukáš na okamih zamknuté
fotky.

**Dôkaz**

PhotosTab.kt:85-110: loadPhotos zavolá `photos.start()` a dopyt na pozadí, starý adaptér nemení.
`adapter.updateItems(list)` príde až v showPhotos po `state.finish(...)`. MemoryStrip.kt:33-58: `show(memories)` až
po dobehnutí. changelog.html:69: „Po zamknutí priečinka alebo vypnutí skrytých sa na kartách neukáže starý zoznam,
ani keď sa ešte načítaval.“

**Návrh pohľadu (zadanie má prednosť)**

Kód (odporúčané): v PhotosTab.onShown, keď je `state.photos.invalidated` a adaptér existuje, mriežku do showPhotos
skryť (`page.recentGrid.beInvisible()` a v showPhotos `beVisible()`), prípadne zavolať
`adapter.updateItems(ArrayList())`. Rovnako v MemoryStrip.refresh skryť `photosMemoryRow` pri neplatnej cache. Ak sa
kód nemení, vetu prepísať presne takto: „Po zamknutí priečinka alebo vypnutí skrytých sa karty načítajú nanovo;
výsledok načítania, ktoré začalo pred zmenou, sa už neukáže.“

## Pohľad „hlavna-obrazovka", nález 1 (P1) → krok 1, bod 1

**Názov**

refreshItems() z vlákna na pozadí volá onShown karty Priečinky: pád pri premenovaní priečinka, vysypaní Koša z
mriežky a zrušení Obľúbených

**Miesto**

app/src/main/kotlin/org/fossify/gallery/activities/MainActivity.kt:2296

**Scenár**

Karta Priečinky, podržať jeden priečinok → Premenovať → OK. DirectoryAdapter (r. 330–333) zavolá
listener.refreshItems() vnútri ensureBackgroundThread. MainActivity.refreshItems() zavolá mState.visibilityChanged()
→ onInvalidated → refreshShownTab() (r. 485–491). Aktivita je RESUMED (dialóg ju nepozastaví), preto sa na tom istom
vlákne na pozadí zavolá FoldersTab.onShown (FoldersTab.kt:29) → CollectionsRow.refresh() (r. 66) → showSphereCount →
`view.text = name` (r. 87) na Chipe. TextView.setText pri šírke wrap_content zavolá requestLayout až po
ViewRootImpl.checkThread → CalledFromWrongThreadException a appka spadne. Rovnako aj: výber priečinka Kôš → Zmazať →
Vysypať (DirectoryAdapter r. 487, emptyTheRecycleBin volá callback v ensureBackgroundThread, Activity.kt:526–533),
„Vysypať a vypnúť Kôš“ (r. 494, Activity.kt:558–563) a zrušenie Obľúbených (r. 612–615). V 0.68 refreshItems()
volalo len getDirectories(), ktoré je na pozadí bezpečné – toto je nová chyba 0.69 (súhra E1a: refreshItems →
visibilityChanged, a starých volaní na pozadí v DirectoryAdapter). Vedúci má v úlohách zatiaľ len cestu „zrušenie
Obľúbených“; oprava len v tej vetve DirectoryAdaptera by nechala tri ďalšie cesty.

**Dôkaz**

MainActivity.kt:2296-2299: `override fun refreshItems() { getDirectories(); mState.visibilityChanged() }`;
MainScreenState.kt visibilityChanged: `allCaches().forEach { it.invalidate() }; onInvalidated?.invoke()`;
MainActivity.kt:485-491 refreshShownTab bez kontroly vlákna: `mShownTab?.let { mPages[it]?.onShown(first = false)
}`; DirectoryAdapter.kt:330-333 `ensureBackgroundThread { ... activity.directoryDB.updateDirectoryAfterRename(...);
listener?.refreshItems() }`; Activity.kt:526-533 `ensureBackgroundThread { ... callback?.invoke() }`. Stará verzia
(796bd5fdc MainActivity.kt:2730-2732): `override fun refreshItems() { getDirectories() }`.

**Návrh pohľadu (zadanie má prednosť)**

Opraviť na jednom mieste v MainActivity, nie vo volajúcich: `override fun refreshItems() { getDirectories();
runOnUiThread { mState.visibilityChanged() } }`. Navyše pre istotu doplniť na začiatok refreshShownTab() `if
(Looper.myLooper() != Looper.getMainLooper()) { runOnUiThread { refreshShownTab() }; return }`. Pridať dymový test:
refreshItems() zavolané z vlákna na pozadí pri karte Priečinky nespadne (napr. cez Thread { activity.refreshItems()
} a ShadowLooper.idle).

## Pohľad „hlavna-obrazovka", nález 2 (P3) → krok 1, bod 2

**Názov**

Späť na úvodnej karte (nie Priečinky) potichu vyjde z otvorenej skupiny podpriečinkov na skrytej karte Priečinky a
appku nezavrie

**Miesto**

app/src/main/kotlin/org/fossify/gallery/activities/MainActivity.kt:904

**Scenár**

Zapnuté „Zoskupiť priame podpriečinky“, úvodná karta Fotky (alebo Hľadať či Viac). Na Priečinkoch otvoriť skupinu
(mCurrentPathPrefix sa nastaví), prepnúť na Fotky a stlačiť Späť. Prvý blok sa preskočí, lebo mShownTab == start.
Vetva groupDirectSubfolders potom odoberie úroveň podpriečinka na neviditeľnej karte Priečinky a vráti true. Na
obrazovke sa nestane nič a appka sa nezavrie. Treba toľko stlačení navyše, koľko úrovní bolo otvorených. Rovnaký
vzor bol aj v 0.68 so stránkami, no zoznam zmien 0.69 sľubuje: „Späť ťa z inej karty najprv vráti na úvodnú kartu,
až potom appka skončí.“

**Dôkaz**

r. 888-899: `if (!mIsThirdPartyIntent && !mState.emergency && !binding.mainMenu.isSearchOpen) { ... val inSubfolders
= mShownTab == MainTab.FOLDERS && ...; if (!inSubfolders && mShownTab != start) {...return true} }`; r. 904-913: `}
else if (config.groupDirectSubfolders) { if (mCurrentPathPrefix.isEmpty()) {...} else {
mOpenedSubfolders.removeAt(...); mCurrentPathPrefix = mOpenedSubfolders.last(); setupAdapter(mDirs); true } }` – bez
podmienky na kartu.

**Návrh pohľadu (zadanie má prednosť)**

Vetvu návratu z podpriečinka obmedziť na kartu Priečinky (alebo výber pre inú appku či núdzový režim, kde sú len
Priečinky): `} else if (config.groupDirectSubfolders && mCurrentPathPrefix.isNotEmpty() && (mShownTab ==
MainTab.FOLDERS || mIsThirdPartyIntent || mState.emergency)) { ...návrat o úroveň...; true } else {
appLockManager.lock(); false }`. Dymový test: úvodná karta Fotky, otvorená skupina na Priečinkoch, prepnutie na
Fotky, Späť → aktivita končí.

## Pohľad „texty", nález 3 (P3) → krok 1, bod 3

**Názov**

Na karte Fotky ostal pri chybe načítania starý názov karty „Posledné“

**Miesto**

app/src/main/res/values/strings_c4.xml:8

**Scenár**

Načítanie karty Fotky zlyhá (výnimka v RecentPaths alebo MediaStore). Pod lištou s kartou „Fotky“ sa ukáže „Posledné
fotky sa nepodarilo načítať“, teda starý názov karty, ktorú 0.69 premenovala a ktorú zoznam zmien opisuje slovami
„Posledné sa volajú Fotky“.

**Dôkaz**

strings_c4.xml:8 `<string name="c4_recent_failed">Posledné fotky sa nepodarilo načítať</string>`. PhotosTab.kt:114
`page.recentPlaceholder.setText(if (failed) R.string.c4_recent_failed else R.string.a1_recent_empty)`.

**Návrh pohľadu (zadanie má prednosť)**

Text zmeniť na „Fotky sa nepodarilo načítať“. Kľúč ostáva rovnaký a iné použitie nemá.

## Pohľad „pravidla", nález 1 (P2) → krok 2, bod 1

**Názov**

Fotky a pás Spomienka ukazujú fotky priečinka, ktorý si práve vylúčil v Nastaveniach (železné pravidlo 2). Chyba je
už z 0.68, v 0.69 je však na hlavnej karte.

**Miesto**

app/src/main/kotlin/org/fossify/gallery/activities/main/PhotosTab.kt:60

**Scenár**

Lukáš ide cez Viac → Nastavenia → „Spravovať vylúčené priečinky“ a pridá priečinok X (alebo cez „Zahrnuté priečinky“
zmení rozsah). Potom sa vráti na kartu Fotky do 2 minút od jej posledného načítania. MainActivity.onResume zavolá
PhotosTab.onResume. Cache sa zneplatní len vtedy, keď je staršia ako RECENT_CACHE_MAX_AGE (2 min). syncShowHidden
nič nezmení, lebo zobrazenie skrytých je rovnaké. Preto loadPhotos skončí hneď na začiatku a mriežka Fotiek ďalej
ukazuje fotky z priečinka X. Dajú sa otvoriť v prehliadači a prehliadač dostane rovnaký zoznam ciest
(PathTransfer.forViewer). Pás Spomienka (cache 30 min, MainScreenState.HOME_MEMORIES_MIN_INTERVAL) a počet Ľudí na
karte Hľadať (30 s) môžu tiež ostať zo stavu pred vylúčením. Zoznam zmien sľubuje, že sa „neukáže starý zoznam“, len
po zamknutí a po vypnutí skrytých. Vylúčenie v Nastaveniach však nevolá MainScreenState.visibilityChanged(), takže
ochrana B7 ho nepokrýva. Rovnako sa správala stránka Posledné v 0.68, v 0.69 je to však karta Fotky a karta Viac
vedie do Nastavení jedným ťukom.

**Dôkaz**

PhotosTab.kt:60-67: `override fun onResume() { val photos = state.photos; val age = System.currentTimeMillis() -
photos.computedAt; if (state.recentPaths.isNotEmpty() && age > MainScreenState.RECENT_CACHE_MAX_AGE) {
photos.invalidate() }; onShown(first = false) }`. PhotosTab.kt:88-92: `val loaded = state.recentPaths.isNotEmpty()
&& photos.isValid(...); if (photos.running || loaded) { ...; return }`. MainScreenState.visibilityChanged() volajú
len MainActivity.refreshItems (DirectoryAdapter), toggleTemporarilyShowHidden a časovač v onStop.
ExcludedFoldersActivity (config.addExcludedFolder, r. 81) ani ManageFoldersAdapter (removeExcludedFolder, r. 119)
nič neohlásia. SettingsActivity.kt:330-334 otvára ExcludedFoldersActivity. PhotosGrid.query filtruje cez
Visibility(config.excludedFolders), takže nový výpočet by priečinok X vyradil. Problém je len v tom, že sa nespustí.

**Návrh pohľadu (zadanie má prednosť)**

V MainActivity si pamätaj podpis viditeľnosti. Napríklad `private var mVisibilitySig = ""` a funkcia
`visibilitySignature() = config.excludedFolders.sorted().joinToString() + "|" +
config.includedFolders.sorted().joinToString() + "|" + Visibility.lockedFolders(this).sorted().joinToString()`. V
onResume pred riadkom `mShownTab?.let { mPages[it]?.onResume() }` pridaj: `val sig = visibilitySignature(); if
(mVisibilitySig.isNotEmpty() && sig != mVisibilitySig) mState.visibilityChanged(); mVisibilitySig = sig`. Pridaj
dymový test: po načítaní Fotiek pridaj priečinok do excludedFolders, zavolaj onPause/onResume a over, že cesta z
neho v mriežke nie je.

## Pohľad „suhra", nález 1 (P1) → krok 1, bod 1

**Názov**

MainActivity.refreshItems() teraz mení obrazovku, ale DirectoryAdapter ho volá z vlákna na pozadí: pád pri „Zmazať“
na Obľúbených, chybová hláška pri premenovaní priečinka a pri vysypaní Koša

**Miesto**

app/src/main/kotlin/org/fossify/gallery/activities/MainActivity.kt:2296

**Scenár**

Toto je súhra línií. V 0.68 bolo MainActivity.refreshItems() len getDirectories() a z vlákna na pozadí sa volať
dalo. E1a doň pridala mState.visibilityChanged(). Tá cez onInvalidated (r. 442) → refreshShownTab (r. 485–491)
zavolá na karte na obrazovke onShown. Na karte Priečinky je to FoldersTab.onShown → CollectionsRow.refresh() →
showSphereCount() → Chip.setText. Zmena textu (TextView.checkForRelayout → requestLayout) z cudzieho vlákna skončí v
ViewRootImpl.checkThread výnimkou CalledFromWrongThreadException. Spoľahlivo to nastane, keď je čip Sféry vidno
(Lukáš má priečinok Pictures/Sfera), lebo vtedy má čip rozmiestnený text. Každé volanie mení navyše z cudzieho
vlákna aj počítadlá generácií v MainScreenState. (1) Karta Priečinky, podržať Obľúbené, Zmazať, „Áno“. Ide o vetvu
CLEAR_FAVORITES, ktorú E2a dala do „Zmazať“ a changelog ju opisuje. DirectoryAdapter r. 701–706:
`ensureBackgroundThread { mediaDB.clearFavorites(); favoritesDB.clearFavorites(); listener?.refreshItems() }` je bez
try, takže výnimka zhodí appku. Obľúbené sú už zrušené, takže v dátach je to zamýšľaný stav, no appka padne pred
očami používateľa. (2) Premenovanie jedného priečinka, DirectoryAdapter r. 330–336: volanie je v
`ensureBackgroundThread { try { … listener?.refreshItems() } catch (e: Exception) { showErrorToast(e) } }`.
Premenovanie prebehne, ale objaví sa chybová hláška „CalledFromWrongThreadException…“. (3) Vysypanie Koša cez
„Zmazať“ na dlaždici Kôš (vetva EMPTY_BIN z E2a) alebo vysypanie s vypnutím Koša: spätné volanie beží vo vnútri
emptyTheRecycleBin (extensions/Activity.kt r. 525–537) v catch(Exception). Hneď po „Kôš bol vysypaný“ sa ukáže
„Vyskytla sa neznáma chyba“. Recenzenti E1a to nevideli, lebo vlákna volajúcich v DirectoryAdapter sú z 0.68.
Recenzenti E2a zase nevideli novú obsluhu v refreshItems.

**Dôkaz**

MainActivity.kt:2296-2299:
    override fun refreshItems() {
        getDirectories()
        mState.visibilityChanged()
    }
MainScreenState.kt:120-123: fun visibilityChanged() { allCaches().forEach { it.invalidate() };
onInvalidated?.invoke() }
MainActivity.kt:442: mState.onInvalidated = { refreshShownTab() }
MainActivity.kt:485-491: refreshShownTab() → mShownTab?.let { mPages[it]?.onShown(first = false) } (len kontrola
RESUMED, bez kontroly vlákna)
FoldersTab.kt:29-31: override fun onShown(first: Boolean) { collections.refresh() }
CollectionsRow.kt:66-70 a 83-96: refresh() → beVisibleIf na čipoch + view.text = … (čip Sféry)
DirectoryAdapter.kt:701-706:
            DeletePolicy.Action.CLEAR_FAVORITES -> {
                ensureBackgroundThread {
                    activity.mediaDB.clearFavorites()
                    activity.favoritesDB.clearFavorites()
                    listener?.refreshItems()
                }
DirectoryAdapter.kt:330-336 (premenovanie): ensureBackgroundThread { try { …updateDirectoryAfterRename…;
listener?.refreshItems() } catch (e: Exception) { activity.showErrorToast(e) } }
extensions/Activity.kt:525-537: emptyTheRecycleBin { ensureBackgroundThread { try { …; callback?.invoke() } catch
(e: Exception) { toast(unknown_error_occurred) } } }
0.68 (796bd5fdc) MainActivity: override fun refreshItems() { getDirectories() } – bez dotyku obrazovky.

**Návrh pohľadu (zadanie má prednosť)**

Opraviť jedným miestom v MainActivity, aby to pokrylo všetkých volajúcich (aj budúcich):
    override fun refreshItems() {
        runOnUiThread {
            getDirectories()
            mState.visibilityChanged()
        }
    }
Poistka navyše: v setupTabs `mState.onInvalidated = { runOnUiThread { refreshShownTab() } }`. MainScreenState.finish
volá onInvalidated len z hlavného vlákna, takže sa nič nezdvojí. Pridať dymový test: na Priečinkoch s viditeľným
čipom Sféry zavolať refreshItems() z Thread { }.start() a overiť, že nevznikne výnimka. Ďalej test „Zmazať“ na
Obľúbených s potvrdením, ktorý počká na vlákno na pozadí.

## Pohľad „testy", nález 1 (P1) → krok 1, bod 1 (testy)

**Názov**

refreshItems() volané z vlákna na pozadí mení obrazovku. Okrem Obľúbených padne aj pri premenovaní jedného priečinka
a pri vysypaní Koša z Priečinkov, a žiadny test to nepokrýva

**Miesto**

app/src/main/kotlin/org/fossify/gallery/activities/MainActivity.kt:2296

**Scenár**

Karta Priečinky. Krok 1: podrž jeden priečinok, daj ⋮ → Premenovať a potvrď nový názov. Alebo krok 2: podrž dlaždicu
Kôš, daj Vysypať Kôš (alebo Zmazať, čo je EMPTY_BIN) a potvrď. Alebo „Vysypať a vypnúť Kôš“. Callback beží na vlákne
z ensureBackgroundThread. Volá listener.refreshItems() → mState.visibilityChanged() → onInvalidated →
refreshShownTab() → FoldersTab.onShown → CollectionsRow.refresh() → showSphereCount() → view.text = … na vlákne na
pozadí. Výsledok je CalledFromWrongThreadException a pád appky. V 0.68 robil refreshItems len getDirectories(),
ktoré je bezpečné z pozadia, takže ide o regresiu 0.69. Úloha #26 vedúceho pozná len cestu cez Obľúbené. Ak sa
opraví len pri volaní v CLEAR_FAVORITES, premenovanie a Kôš padať ostanú.

**Dôkaz**

MainActivity.kt:2296-2299: `override fun refreshItems() { getDirectories(); mState.visibilityChanged() }`. Pôvodné
0.68 (796bd5fdc) malo len `getDirectories()`. Volania z pozadia: DirectoryAdapter.kt:330-333 renameDir:
`ensureBackgroundThread { …updateDirectoryAfterRename(…); listener?.refreshItems() }`. DirectoryAdapter.kt:420-421
emptyRecycleBin: `activity.emptyTheRecycleBin { listener?.refreshItems() }`, pričom extensions/Activity.kt:525 volá
callback vnútri ensureBackgroundThread. DirectoryAdapter.kt:431-432 emptyAndDisableRecycleBin funguje rovnako.
DirectoryAdapter.kt:701-706 CLEAR_FAVORITES je známa cesta. MainActivity.kt:442 `mState.onInvalidated = {
refreshShownTab() }`, :485-491 refreshShownTab → onShown. FoldersTab.kt:29-31 onShown → collections.refresh().
CollectionsRow.kt:66-70 a 83-95 robia beVisibleIf a setText. V ui testoch nie je jediný výskyt cab_rename,
cab_empty_recycle_bin, clearFavorites ani mazania samotnej dlaždice Kôš alebo Obľúbené. DeleteSmokeTest pokrýva Kôš
len spolu s priečinkom (N1), kde je akcia TO_BIN, nie EMPTY_BIN.

**Návrh pohľadu (zadanie má prednosť)**

Opraviť na jednom mieste: `override fun refreshItems() { runOnUiThread { getDirectories();
mState.visibilityChanged() } }` alebo aspoň visibilityChanged cez runOnUiThread. Nie pri jednotlivých volaniach.
Pridať dymové testy do DeleteSmokeTest alebo MainScreenSmokeTest na karte Priečinky: (1) dlhé podržanie dlaždice
RECYCLE_BIN → cab_delete → potvrdiť → `SmokeEnv.assertNoBackgroundCrash("vysypanie Koša")` a `assertEquals(0,
app.mediaDB.getDeletedMediaCount())`. (2) Rovnako pre dlaždicu FAVORITES s
`assertTrue(app.favoritesDB.getValidFavoritePaths().isEmpty())` a assertNoBackgroundCrash. (3) Jeden priečinok →
cab_rename → potvrdiť nový názov → assertNoBackgroundCrash a nový názov v directoryDB. Ďalej statický test v
conventions: v DirectoryAdapter nesmie byť `listener?.refreshItems()` vnútri bloku ensureBackgroundThread, alebo
test, že telo MainActivity.refreshItems obsahuje runOnUiThread.

## Pohľad „testy", nález 3 (P3) → krok 1, bod 4

**Názov**

Prisľúbené „prepnutie karty ukončí výber viacerých“ nemá žiadny test

**Miesto**

app/src/main/kotlin/org/fossify/gallery/activities/main/FoldersTab.kt:34

**Scenár**

Niekto pri úprave odstráni alebo prestane volať finishActMode v onHidden. Na Priečinkoch alebo vo Fotkách označím
položky, prepnem kartu a kontextová lišta výberu (s Zmazať) ostane visieť nad inou kartou. Ťuk na Zmazať potom
pracuje so skrytým výberom z inej karty. Žiadny test nezlyhá.

**Dôkaz**

FoldersTab.kt:34-35 `override fun onHidden() { adapter()?.finishActMode() … }` a PhotosTab.kt:55-56
`(page.recentGrid.adapter as? PhotoPathsAdapter)?.finishActMode()` sú jediné miesta. `grep -rn
"finishActMode|onHidden|actMode" app/src/test/.../ui/` nedáva nič.

**Návrh pohľadu (zadanie má prednosť)**

Do MainTabsSmokeTest pridať test pre Priečinky aj Fotky (s aspoň jednou položkou): dlhé podržanie prvej položky
mriežky → `assertTrue(adapter.isActModeActive())` (alebo že je vidieť CAB) → klik na nav kartu Hľadať → settle →
`assertFalse("výber ostal po prepnutí karty", adapter.isActModeActive())` a
`assertTrue(adapter.selectedKeys.isEmpty())`.

## Pohľad „spracovanie", nález 1 (P3) → NErieši sa v 0.69.0 (len pre úplnosť)

**Názov**

„Zastaviť spracovanie“ a bodka reagujú aj na indexovanie polohy z obrazovky Miesta. Toto indexovanie služba
nezastaví, ale kvôli zastaveniu sa na chvíľu spustí služba na popredí

**Miesto**

app/src/main/kotlin/org/fossify/gallery/helpers/IndexStartFlow.kt:143

**Scenár**

Hľadať → Miesta (MapActivity bez filtra). Keď je v knižnici poloha nových fotiek ešte nespracovaná, MapActivity
spustí GeoIndexer priamo, mimo služby. Používateľ sa vráti a otvorí kartu Viac. Funkcia isProcessingRunning() vráti
true, lebo runningTasks() obsahuje TASK_GEO. Na „Viac“ preto svieti bodka a je vidno riadok „Zastaviť spracovanie“ s
popisom „Zastaví všetko, čo práve beží“. Používateľ ťukne a potvrdí. MoreTab pošle TASK_STOP a spustí sa tak služba
na popredí, ktorá predtým nebežala: na chvíľu sa ukáže oznámenie. Služba má prázdny zoznam launched, preto hneď
zavolá finish(). GeoIndexer beží ďalej, bodka aj riadok „Zastaviť“ ostávajú, kým indexovanie polohy nedobehne.
Zastavenie teda nezastaví a službu na popredí spustí len preto, aby ju zastavilo. Pred zlúčením A34 sa to nestávalo:
bodka z kroku 1 sledovala len liveProgress, ktorý GeoIndexer v MapActivity nenastavuje.

**Dôkaz**

IndexStartFlow.kt:143-144: `fun isProcessingRunning(): Boolean = IndexingService.liveProgress.isNotEmpty() ||
IndexingService.runningTasks().isNotEmpty()`. Funkcia runningTasks() (IndexingService.kt:1095-1098) obsahuje
TASK_GEO → GeoIndexer.isRunning. MapActivity.kt:146-150: `if (filterPaths == null && !GeoIndexer.isRunning) { ...
GeoIndexer.index(this, ...` bez služby a bez zastavenia v onDestroy. MoreTab.kt:297-298: `if
(IndexStartFlow.isProcessingRunning()) { IndexingService.start(activity, IndexingService.TASK_STOP) }`.
IndexingService.kt:148-160: najprv `startForegroundCompat(buildInitial())`, potom `val running = launched.toList();
running.forEach { stopTask(it) }; if (running.isEmpty()) finish()`, takže zastavuje len úlohy, ktoré spustila
služba.

**Návrh pohľadu (zadanie má prednosť)**

Najmenšia oprava, ktorá nemení správanie služby pre jej vlastné úlohy: vo vetve TASK_STOP služby
(IndexingService.kt:158) zastaviť aj indexery bežiace mimo služby, napríklad `val running = (launched +
runningTasks()).distinct()`. stopTask(TASK_GEO) zavolá GeoIndexer.stop() a MapActivity dostane onDone alebo onError
ako pri bežnom konci. Druhá možnosť: isProcessingRunning() počíta len úlohy služby (liveProgress alebo launched).
Vtedy bodka a „Zastaviť“ neukazujú lokálne indexovanie mapy.

## Pohľad „spracovanie", nález 2 (P3) → krok 2, bod 3.1

**Názov**

Riadok stavu na karte Viac po reštarte appky neukáže uloženú chybu spracovania, ktorú Nastavenia ukazujú

**Miesto**

app/src/main/kotlin/org/fossify/gallery/activities/main/MoreTab.kt:116

**Scenár**

Automatické spracovanie je vypnuté. V skúšobnej kópii, ktorú bude Lukáš skúšať, je vypnuté predvolene
(TestCopyNotice.applyDefaults). Posledný ručný beh skončil chybou, napríklad „clip: model sa na mobilných dátach
nesťahuje…“ alebo chybou tvárí. Proces appky potom skončí, napríklad pri aktualizácii z 0.67.4 alebo 0.68.0 na
0.69.0, ktorá proces vždy ukončí, alebo keď ho systém uvoľní. Po otvorení appky karta Viac ukáže „Hotovo ✓ Všetky
fotky sú spracované…“ alebo „Spracovaných N %…“, ale Nastavenia → Spracovanie knižnice ukážu „Chyba: … — ťuknutím
skúsiš znova“. Ten istý riadok teda na dvoch miestach hovorí niečo iné (A34). Chyba sa na Viac objaví až potom, ako
niekto otvorí Nastavenia, ktoré ju načítajú do pamäte. So zapnutým automatickým spracovaním ju načíta až štart
služby (startAutoOnce).

**Dôkaz**

MoreTab.kt:113-117: `val status = Status(live = IndexingService.liveProgress, paused =
IndexingService.pausedByLimit(activity), error = IndexingService.lastError, ...`. Toto pole je len v pamäti procesu
(IndexingService.kt:1017-1018, `@Volatile var lastError: String? = null`). SettingsActivity.kt:1506: `val err =
org.fossify.gallery.services.IndexingService.lastErrorPersisted(this)` číta aj SharedPreferences (KEY_LAST_ERROR). V
MainActivity ani v kartách sa lastErrorPersisted nevolá (grep: volá sa len v IndexingService:144 a
SettingsActivity:1506).

**Návrh pohľadu (zadanie má prednosť)**

V MoreTab.refreshStatus (beží na vlákne na pozadí, čítanie predvolieb je lacné) nahradiť `error =
IndexingService.lastError` za `error = IndexingService.lastErrorPersisted(activity)`. Riadok na Viac potom ukazuje
ten istý stav ako Nastavenia. Službu netreba meniť.

## Pohľad „spracovanie", nález 3 (P3) → krok 2, bod 3.2

**Názov**

Potvrdenie „Zastaviť spracovanie“ sľubuje, že sa zvyšok spracuje pri ďalšom spustení. Pri vypnutom automatickom
spracovaní a pri úlohách, ktoré automatický beh nerobí, sa to nestane

**Miesto**

app/src/main/res/values/strings_e1a.xml:40

**Scenár**

(a) Automatické spracovanie je vypnuté (skúšobná kópia ho má predvolene vypnuté): používateľ zastaví ručné
„Spracovať všetko“. Pri ďalšom otvorení appky sa nespustí nič, lebo startAutoOnce aj autoScanIfStale pri vypnutom
auto_index nespúšťajú nič. Rozrobená práca ostane stáť, kým ju používateľ ručne nespustí znova. (b) Automatické
spracovanie je zapnuté a zastavený je automatický beh: finish() zapíše čas posledného automatického skenu (autoRan
ostáva true), takže autoScanIfStale ďalších 6 hodín nespustí nič. startAutoOnce beží len raz za proces, preto ani
návrat do appky nič nespustí. (c) Ručne spustené rozpoznávanie textu alebo hľadanie duplikátov zastavené skôr, než
zapísalo prvý riadok, automatický beh nedobehne nikdy, lebo autoTasks ich berie len pri hasData. Veta „Zvyšok sa
spracuje pri ďalšom spustení.“ znie ako sľub, že sa práca dokončí sama pri ďalšom spustení appky.

**Dôkaz**

strings_e1a.xml:40: `Zastaviť spracovanie knižnice? Čo je už spracované, ostane uložené. Zvyšok sa spracuje pri
ďalšom spustení.` IndexingService.kt:1123: `if (!prefs.getBoolean("auto_index", true)) return` (autoScanIfStale).
MainActivity.kt:365-366: startAutoOnce sa volá len pri auto_index. IndexingService.kt:935-943: `if (autoRan ||
deferred) { ... if (ran) edit.putLong(KEY_LAST_AUTO_SCAN, System.currentTimeMillis())`. Vetva TASK_STOP (153-161)
autoRan nemení. IndexingService.kt:217-222: OCR a PHASH sú v autoTasks len pri autoOcrEnabled alebo hasData.

**Návrh pohľadu (zadanie má prednosť)**

Nová veta, ktorá sedí s kódom: „Zastaviť spracovanie knižnice? Čo je už spracované, ostane uložené a pri ďalšom
spustení spracovania sa to znova nerobí.“ Pravdivé je to preto, lebo indexery spracované fotky preskakujú. Ak má
veta hovoriť aj o automatike: „… Zvyšok sa spracuje, keď spracovanie spustíš znova, alebo pri ďalšom automatickom
spracovaní, ak ho máš zapnuté.“

