# Oponentúra návrhu „zamknutý priečinok chráni aj podpriečinky" – regresie a železné pravidlá

Strom: `wt69/rel` (rel-0.69, fc9e04859). Cesty sú relatívne k `app/src/main/kotlin/org/fossify/gallery/`, ak nie je
uvedené inak. Všetko je z čítania kódu a bajtkódu commons 6.1.6 (`diag/zamok-podpriecinky/commons-aar/cls`). Nič som
nespúšťal a v strome som nič nemenil.

## Verdikt

**Zadať po úpravách.** Pravidlo aj prístup (jedna brána nad `VisibilityRules.lockedFolder`) sú správne a čísla miest
v návrhu sedia (15 volaní `handleLockedFolderOpening`, 7 kontrol `isFolderProtected` – overené grepom). Návrh však
v štyroch bodoch buď otvára novú cestu okolo zámku, alebo vezme používateľovi prístup k vlastným fotkám. Všetky štyri
sa dajú opraviť v rámci návrhu, bez zmeny Room, commons a bez novej knižnice.

## Overenie zoznamu zmien (Z1–Z21)

| Bod | Existuje a robí to, čo návrh tvrdí? | Vlákno | Poznámka |
|---|---|---|---|
| Z2 `MainActivity.kt:2059-2069` | áno, commons s presnou cestou, potom `SKIP_AUTHENTICATION=true` | hlavné | OK |
| Z3 `MediaActivity.kt:281-292` | áno; brána beží **pri každom `onResume`** (pri nenáhodnom triedení vždy) | hlavné | pozri N7 |
| Z4 `ViewPagerActivity.kt:538-547` | áno | hlavné | pozri N3 (showAll) |
| Z5 `ViewPagerActivity.kt:559-588` | áno, `Visibility` na pozadí, commons s kľúčom bez koncovej lomky | pozadie → hlavné | oprava kľúča je správna |
| Z6 `PickDirectoryDialog.kt:210, 243` | áno | hlavné | `:210` dostane pri výbere obalu **cestu súboru** (FilePicker s `pickFile=true`) – stromová brána to náhodou opraví |
| Z7/Z8 `DirectoryAdapter.kt:296…755` | áno | hlavné | `:396-403` je slučka – pozri N6 |
| Z9 `DirectoryAdapter.kt:304, 342, 374, 749` | áno | hlavné | pozri N10 |
| Z10 `GetMediaAsynctask.kt:41` | áno | pozadie | OK |
| Z11 `Context.kt:963` | áno | pozadie | OK |
| Z12 `DirectoryAdapter.kt:807-811` | áno; volá sa v `init` a v `updateDirs` | prevažne hlavné, `init` niekedy z pozadia (`MainActivity.kt:2238` → `setupAdapter` bez `runOnUiThread`) | pozri N4, N5 |
| Z13 `DirectoryAdapter.kt:875-907` | áno | hlavné | pozri N8 |
| Z14 `DirectoryAdapter.kt:627-650` | áno | hlavné | pozri N12 |
| Z15 `MyWidgetProvider.kt:36-83` | áno, na pozadí (`:38`) | pozadie | pozri N11 |
| Z16 `WidgetConfigureActivity.kt:67-73, 177-185` | áno | pozadie → hlavné | OK |
| Z18/Z20 `DirectoryAdapter.kt:503-544, 184-185` | áno | hlavné | pozri N1 |
| Z19 po `gotDirectories` | áno, ale v režime „všetky priečinky" sa nikdy nezavolá | pozadie | pozri N9 |

## Nálezy

### N1 (P1) – Vlastný zámok na podpriečinku obíde PIN predka
- **Kde:** návrh P3 a 3.3 (`cab_lock` ostáva presne); `adapters/DirectoryAdapter.kt:184, 512-524`.
- **Scenár:** `A` je zamknutý PIN-om majiteľa. Ktokoľvek s odomknutým telefónom podrží dlaždicu `A/B` (po zmene má
  zámok od predka, ale `cab_lock` je viditeľný, lebo `!config.isFolderProtected("A/B")`), zvolí „Uzamknúť priečinok"
  a nastaví vlastný PIN. `lockFolder` otvorí `SecurityDialog(activity, "", SHOW_ALL_TABS)` – nový zámok bez overenia
  existujúceho. Podľa P3 potom pre `A/B` platí **len** bližší zámok, teda PIN útočníka. Brána ho pustí do `A/B`, na
  presun, kopírovanie aj skratku. Návrh tak novú ochranu podpriečinkov sám obíde.
- **Oprava:** zamknutie cesty, ktorú už chráni predok, pustiť až po bráne `handleLockedTreeOpening(cesta)` (PIN
  predka). Do `FolderLockSmokeTest` pridať test „zamknutie `A/B` pod zamknutým `A` pýta PIN `A`".

### N2 (P1) – „Kľúč bez hashu → zlyhať" zamkne natrvalo priečinky chránené odtlačkom
- **Kde:** `navrh.md:344` a výťah zadania („s kľúčom bez hashu cb(false) + toast") proti `navrh.md:144`
  (kontrola `isFolderProtected`).
- **Overené v bajtkóde:** commons `FingerprintTab$checkRegisteredFingerprints$1` volá `receivedHash("", 2)`, takže zámok
  odtlačkom má **prázdny hash**. `DirectoryAdapter.kt:517` ho tak aj uloží.
- **Scenár:** implementátor sa riadi kapitolou 5 alebo výťahom a kontroluje hash. Každý priečinok zamknutý odtlačkom
  aj všetky jeho podpriečinky sa prestanú otvárať („Zámok priečinka sa nedá overiť"). Používateľ sa k fotkám
  nedostane a zámok nezruší, lebo aj `unlockFolder` ide cez tú istú vetvu D5.
- **Oprava:** v návrhu zjednotiť text na jedno pravidlo: rozhoduje typ (`isFolderProtected(key)`), hash nikdy.
  Pridať test brány s `PROTECTION_FINGERPRINT` a prázdnym hashom.

### N3 (P1) – Režim „všetky priečinky": prehliadač ukáže inú fotku alebo sa hneď zavrie
- **Kde:** `activities/ViewPagerActivity.kt:501` (`mShowAll = config.showAll && …`, extra `SHOW_ALL` sa ignoruje),
  `:1449-1460` (`GetMediaAsynctask(…, showAll = mShowAll)`), `:1489-1497` (`gotMedia` → `isDirEmpty` → `finish()`,
  `:1411-1415`), `:1525-1542` (`getPositionInList` vráti 0, keď fotka v zozname nie je). Návrh to pri Z10 označil ako
  „neoverené".
- **Scenár:** používateľ má zapnuté „Zobraziť obsah všetkých priečinkov" a zamknutý `DCIM`. Otvorí fotku z
  `DCIM/Camera` z widgetu, skratky albumu, skratky fotky, predvoleného priečinka alebo z inej appky (VIEW/REVIEW).
  Po PIN-e sa fotka na chvíľu ukáže. Potom `refreshViewPager` načíta zoznam všetkých priečinkov, z ktorého Z10
  odstráni celý `DCIM`, a prehliadač skočí na prvú fotku z iného priečinka. Ak je zamknutý koreň úložiska, zoznam je
  prázdny a prehliadač sa hneď zavrie. Dnes to platí len pre fotky priamo v `A`. Po zmene to zasiahne všetky
  podpriečinky, teda typicky celý fotoaparát. V tomto režime sa používateľ k fotke v prehliadači nedostane.
- **Oprava:** v `initContinue` nastaviť `mShowAll = false`, keď `FolderLocks.lockOfFile(mPath) != null` (po PIN-e
  listovať len v jej priečinku). Pridať dymový test: `config.showAll = true`, zámok `R/A`, `PATH = R/A/B/y.jpg` →
  po odomknutí je aktuálna fotka `y.jpg` a aktivita nekončí.

### N4 (P1) – Zabudnutý PIN nadradeného priečinka: fotky v podpriečinkoch sa zamknú a jediná cesta von je preinštalovanie
- **Kde:** D6; `res/values-sk/strings_commons_sk.xml:103` („Ak ho zabudneš, preinštaluj appku."); `unlockFolder`
  vyžaduje `SecurityDialog` s hashom (`DirectoryAdapter.kt:527-544`).
- **Scenár:** používateľ si kedysi zamkol `DCIM` alebo `Pictures`, PIN zabudol a doteraz to nevadilo, lebo chodil do
  `DCIM/Camera`. Po aktualizácii sa `Camera` v mriežke zamkne. Oznámenie D6 mu radí „zruš zámok na DCIM", čo bez PIN-u
  nejde. Text appky radí preinštalovať, a tým by stratil people.db, faces.db, extras.db a family.db, ak nemá zálohu.
  Pravdepodobnosť nie je vysoká, ale dôsledok porušuje železné pravidlo.
- **Oprava (rozhodnutie vedúceho):** oznámenie D6 musí výslovne povedať, že bez PIN-u nadradeného priečinka sa k
  podpriečinkom v appke nedostane, a nesmie radiť preinštalovanie. Navrhujem k nemu pridať tlačidlo „Overiť PIN teraz"
  (brána na zamknutý priečinok), aby používateľ zistil, že PIN zabudol, kým ešte má zálohu. Pred vydaním overiť, že
  automatická záloha (safety/AutoBackup) pokrýva všetky štyri databázy.

### N5 (P2) – Po zamknutí alebo odomknutí ostanú dlaždice podpriečinkov v starom stave
- **Kde:** `DirectoryAdapter.kt:516-519` (do `lockedFolderPaths` sa pridá len presná cesta); `:814-822` (`updateDirs`
  volá `fillLockedFolders` len pri zmene hashu zoznamu).
- **Scenár:** používateľ zamkne `A`. `refreshItems` načíta tie isté priečinky, hash sa nezmení a `fillLockedFolders`
  sa nezavolá. Dlaždice `A/B`, `A/C` aj virtuálny rodič (2b) ďalej ukazujú náhľad z práve zamknutého stromu bez ikony
  zámku, až kým sa niečo v zozname nezmení. Po odomknutí zas zostane ikona zámku na voľných podpriečinkoch.
- **Oprava:** v `lockFolder` a `unlockFolder` (aj vo vetve D5b) prepočítať zámky celého adaptéra (`fillLockedFolders()`
  s novým `FolderLocks`) a zavolať `notifyDataSetChanged()`.

### N6 (P2) – Skrytie viacerých podpriečinkov otvorí viac PIN dialógov naraz
- **Kde:** `DirectoryAdapter.kt:396-403` (`hideFolders`: `for (path in paths) handleLockedFolderOpening(path)` bez
  filtra pre viac dlaždíc); Z7 `:398` to berie ako jednoduchú bránu.
- **Scenár:** používateľ so zamknutým `DCIM` označí `DCIM/Camera`, `DCIM/Screenshots` a `DCIM/WhatsApp` a zvolí Skryť.
  Dnes sa PIN nepýta. Po zmene sa naraz otvoria tri `SecurityDialog` s tým istým PIN-om. Pri odtlačku sa súbežné
  výzvy navzájom rušia (správanie výzvy na odtlačok je **neoverené**).
- **Oprava:** zoskupiť vybrané cesty podľa `lockOf` a pýtať PIN raz za kľúč, alebo použiť rovnaký filter ako ostatné
  hromadné akcie (`:749`).

### N7 (P2) – Reťaz PIN-ov cez widget, skratku albumu a predvolený priečinok sa rozšíri na všetky podpriečinky
- **Kde:** `MediaActivity.kt:281-292` (pri nenáhodnom triedení brána pri každom `onResume`), `:1096`
  (`SKIP_AUTHENTICATION = shouldSkipAuthentication()` = false), `ViewPagerActivity.kt:540-541`.
  `AndroidManifest.xml:115` (`MediaActivity` má len `configChanges="orientation"`, pri otočení sa vytvorí znova).
- **Scenár:** `DCIM` je zamknutý a predvolený priečinok alebo widget je `DCIM/Camera`. PIN pri štarte, druhý PIN pri
  otvorení fotky, tretí po návrate z prehliadača a ďalší po každom otočení. Pri `A` je to tak už dnes, ale po zmene sa
  to týka bežného fotoaparátu. Rozpor s P4 („PIN platí pre jedno otvorenie a reťaz obrazoviek").
- **Oprava:** po úspešnej bráne v `onResume` si zapamätať odomknutie v poli aktivity (a v `savedInstanceState`)
  a posielať `SKIP_AUTHENTICATION=true` ďalej, ako pri ťuku v mriežke.

### N8 (P2) – Strážca náhľadu (2b) nechá v dlaždici starý obrázok
- **Kde:** `DirectoryAdapter.kt:875-907`. Obrázok sa nastavuje len v `loadImage`. Vetva so zámkom ho nemaže, ale
  prekryje ho `dir_lock` (`res/layout/directory_item_grid_square.xml:17-24`, `match_parent`).
- **Scenár:** pri dlaždici 2b (nezamknutý rodič s náhľadom zo zamknutého stromu) `dir_lock` nie je. Ak sa `loadImage`
  len nezavolá, recyklovaný `ImageView` si nechá predošlý obrázok. Pri prekreslení tej istej dlaždice po zamknutí
  (N5) to môže byť práve náhľad zo zamknutého stromu. Môže tiež dobehnúť staršia požiadavka Glide na ten istý pohľad.
- **Oprava:** vo vetve strážcu zavolať `Glide.with(activity).clear(dirThumbnail)` a `setImageDrawable(null)`.

### N9 (P2) – Oznámenie D6 neuvidí používateľ v režime „všetky priečinky"
- **Kde:** `MainActivity.kt:1608-1611, 1666-1679`. Pri `config.showAll` sa volá `showAllMedia()`, ktorá spustí
  `MediaActivity("")` a `MainActivity` ukončí, takže `getDirectories`/`gotDirectories` (miesto Z19) neprebehne.
- **Scenár:** práve týmto používateľom sa po zmene najviac zmení hlavná obrazovka. Pri zamknutom koreni je mriežka
  prázdna a pri zamknutom `DCIM` z nej zmizne celý fotoaparát. Vysvetlenie nedostanú.
- **Oprava:** kontrolu D6 spustiť zo spoločného miesta (pozadie, `directoryDB.getAll()` + `FolderLocks`), napríklad
  aj v `MediaActivity` pre `mPath == ""`. Tiež ju chrániť pred `isFinishing` a ukázať ju najviac raz.

### N10 (P2) – Výkon: `FolderLocks.of()` a prechod predkami pri každom `updateDirs` počas skenu
- **Kde:** `MainActivity.kt:2238` (`setupAdapter(dirs)` za **každý** zmenený priečinok v slučke skenu) →
  `:2522-2531` → `DirectoryAdapter.updateDirs` → `fillLockedFolders` na hlavnom vlákne.
- **Scenár:** po aktualizácii alebo po mnohých nových fotkách sa zmenia stovky priečinkov. Každá zmena urobí
  `getAll()` (kópiu všetkých nastavení vrátane veľkých JSON reťazcov), nový `VisibilityRules` a normalizáciu cesty aj
  náhľadu každej dlaždice regexom. Pri N zmenách a M dlaždiciach je to O(N·M) na hlavnom vlákne, kým dnes je to len
  M lacných `getInt`. Tvrdenie návrhu „jedno getAll() na naplnenie" sedí, ale naplnení je pri skene stovky.
- **Oprava:** `FolderLocks` držať v adaptéri a obnoviť ho len pri zamknutí, odomknutí a v `onResume`. Dlaždice
  hodnotiť len pri zmene; `VisibilityRules` si výsledky pamätá v rámci jednej inštancie.

### N11 (P2) – D9(b) jednorazová značka rozbije reťaz, ktorá číta `SKIP` opakovane
- **Kde:** `MediaActivity.kt:284, 1090, 1096, 436, 1112, 1186-1188`. `shouldSkipAuthentication()` sa číta pri každom
  `onResume` a pri každom otvorení prehliadača. Aktivita sa pri otočení vytvorí znova.
- **Scenár:** ak sa `SKIP` nahradí jednorazovou značkou v pamäti procesu (vzor `PathTransfer.takeForViewer`, ktorý
  hodnotu zoberie raz), prvý `onResume` ju spotrebuje. Pri návrate z prehliadača, otočení alebo obnovení po smrti
  procesu sa PIN pýta znova a fotky z albumu otvoreného po PIN-e sa otvárajú s ďalším PIN-om.
- **Oprava:** značku spotrebovať raz v `onCreate`, výsledok držať v poli a v `savedInstanceState` a deťom vydať novú
  značku. Do kroku 3 pridať dymový test „návrat z prehliadača nepýta PIN".

### N12 (P2) – „Iný priečinok" pri výbere obalu ukáže náhľady zamknutého stromu ešte pred bránou
- **Kde:** `dialogs/PickMediumDialog.kt:63-68` → `PickDirectoryDialog(activity, path, true, true, false, false)` →
  `PickDirectoryDialog.kt:199-215` (`FilePickerDialog(…, pickFile = true, …)`); commons `FilepickerItemsAdapter`
  načítava náhľady cez Glide (bajtkód: `RequestManager.load` … `into(ImageView)`). Návrh v riadku 20 tvrdí, že tento
  povrch je uzavretý.
- **Scenár:** pri zmene obalu nezamknutého priečinka používateľ cez „Iný priečinok" prechádza súborovým dialógom do
  `A` alebo `A/B` a vidí súbory s náhľadmi bez PIN-u. Brána `:210` príde až po výbere. Týka sa to aj samotného `A`
  (zdedené). Či Glide v tomto adaptéri kreslí náhľad fotky, alebo len ikonu, je overené len podľa bajtkódu, na
  zariadení **neoverené**.
- **Oprava:** v toku obalu otvárať `FilePickerDialog` len na výber priečinka (`pickFile = false`), súbor vyberať až
  v `PickMediumDialog` po bráne. Alebo povrch výslovne zapísať do „mimo línie".

### N13 (P3) – Hromadná akcia len nad zamknutým stromom potichu nespraví nič alebo hlási „neznámu chybu"
- **Kde:** `DirectoryAdapter.kt:748-750`; `extensions/Activity.kt:346-349` (prázdny zoznam →
  `unknown_error_occurred`); `MainActivity.kt:1738` (prázdne mazanie → `return`).
- **Scenár:** pri zamknutom `DCIM` označí používateľ tri jeho podpriečinky a zvolí Kopírovať alebo Zmazať. Pri
  kopírovaní dostane „Vyskytla sa neznáma chyba", pri mazaní sa nestane nič. Pri `A` je to tak už dnes, po zmene sa
  to týka bežných priečinkov.
- **Oprava:** keď filter niečo vynechá, ukázať toast „Zamknuté priečinky sa vynechali" (nový text v
  `strings_zamok.xml`).

### N14 (P3) – Widget sa po zamknutí neprekreslí; `return@forEach` pred `updateAppWidget`
- **Kde:** `updateWidgets()` sa volá len v `MainActivity.kt:371` a `MediaActivity.kt:213`. `MyWidgetProvider.kt:48`
  pri chýbajúcom náhľade preskočí aj `updateAppWidget`.
- **Scenár:** po zamknutí priečinka visí náhľad na ploche až do ďalšieho spustenia appky. Ak sa Z15 urobí ako „nemáme
  náhľad → `return@forEach`", widget sa nikdy neprekreslí a starý náhľad ostane.
- **Oprava:** po `lockFolder`/`unlockFolder` zavolať `updateWidgets()`. Pri zamknutom strome `updateAppWidget` volať
  vždy, len bez `setImageViewBitmap`.

### N15 (P3) – Skratka: rozhoduje aj obal, nielen zámok priečinka
- **Kde:** `DirectoryAdapter.kt:630` (`coverThumbnail` z `parseAlbumCovers()` alebo `dir.tmb`).
- **Scenár:** nezamknutý priečinok s obalom zo zamknutého stromu dostane na ploche ikonu s týmto náhľadom natrvalo.
- **Oprava:** v Z14 kontrolovať `locks.lockOfFile(coverThumbnail)`, rovnako ako strážca náhľadu.

### N16 (P3) – Dva kľúče pre tú istú cestu: lexikografické poradie môže zmeniť platný PIN
- **Kde:** `navrh.md:153-154`; `VisibilityRules.kt:43`.
- **Scenár:** ak existuje `/sdcard/DCIM` aj `/storage/emulated/0/DCIM` s rôznymi PIN-mi, dnes mriežka pýta PIN kľúča
  v tvare `Directory.path` (`/storage/…`). Po zmene sa vyberie lexikograficky prvý `/sdcard/…`, teda iný PIN.
- **Oprava:** najprv presná zhoda zápisu, potom zhoda po normalizácii. Pridať test 18b.

### N17 (P3) – Statický test sa dá obísť a nestráži nové vstupy
- **Kde:** návrh 6.3.
- **Scenár:** počty na súbor dovolia nahradiť jedno povolené volanie iným v tom istom súbore. Test nezachytí
  `import … as`, odkaz na metódu (`config::isFolderProtected`) ani pravidlo „`FolderLocks.of(` na rovnakom riadku"
  rozdelené na dva riadky. Nestráži ani nové miesto, ktoré pošle `SKIP_AUTHENTICATION=true` alebo otvorí
  `MediaActivity`/`ViewPagerActivity` bez brány. Povolené počty v `DirectoryAdapter.kt` (4× `getFolderProtection*`)
  nepočítajú s vetvou D5(b).
- **Oprava:** povolené miesta viazať na dvojicu súbor + funkcia, nie na počet. Zakázať alias importu. Pridať zoznam
  povolených odosielateľov `SKIP_AUTHENTICATION` (dnes 10 miest, `navrh.md:299-301`). Počty upraviť podľa D5(b).

## Čo som overil a nález z toho nie je

- **(g) Indexy a nenahraditeľné databázy.** Návrh nemení `IndexScope` ani `Visibility`. Prestavateľné indexy (OCR, QR,
  poloha, pHash, CLIP) sú v samostatných databázach (`faces/OcrDatabase.kt`, `QrDatabase`, `GeoDatabase`,
  `PhashDatabase`, `clip/ClipDatabase.kt`) a už dnes ich maže `IndexScope.keepAllowed` podľa predka
  (`faces/IndexScope.kt:22-35`). `extras.db` obsahuje len `IgnoredFace`, `PersonGroup` a `GroupMember`
  (`faces/ExtrasDatabase.kt:14`). Tváre sa nemažú. Návrh do žiadnej z nich nepridáva mazanie.
- **Vnútorná cache.** `MediaActivity.kt:800-813` zmaže z `mediaDB` (gallery.db, vnútorná cache) riadky, ktoré
  zmizli medzi `getCachedMedia("")` a `GetMediaAsynctask`. Ak by obe čítali iný stav zámkov, zmiznú riadky z
  `A/B`. Ide len o cache, ktorá sa pri skene obnoví. Odporúčanie: v oboch filtroch rátať s tým istým pravidlom.
- **Kôš.** `recycleBinPath` = `filesDir` (commons `Context_storageKt.getRecycleBinPath`), teda mimo `/storage`.
  Zámok koreňa úložiska preto nezačne pýtať PIN pri položkách Koša. Kôš sa v kroku 1 a 2 nemení (D3).
- **Mazanie a presun nadradeného priečinka** zamknutého `A` je nerekurzívne (`MainActivity.kt:1770-1781`,
  `DirectoryAdapter.kt:589-603`). Obsah `A` sa týmito akciami nezmaže ani nepresunie.
- **PICK/GET_CONTENT a tapeta** idú cez `itemClicked` (Z2) a v režime všetkých priečinkov cez Z10. Výsledok odíde
  až po PIN-e.

## Povrchy, ktoré návrh nepokrýva

- Súborový dialóg commons „Iný priečinok" pri výbere obalu (N12).
- Prehliadač v režime „všetky priečinky": `mShowAll` sa berie z `config.showAll`, extra `SHOW_ALL` sa ignoruje (N3).
- Oznámenie D6 pre režim „všetky priečinky" (N9).
- Zamknutie podpriečinka pod zamknutým predkom (N1).
- Sféra: notifikácia otvorí guľu bez kontroly (`sphere/SphereStitchService.kt:376-390`). Návrh ju dáva mimo línie,
  takže tvrdenie „jedno pravidlo v celej appke" neplatí úplne.

## Neoverené

- Správanie súbežných výziev na odtlačok (N6) a vzhľad súborového dialógu commons na zariadení (N12).
- Či biometrická záložka commons (`BiometricIdTab`) ukladá prázdny hash ako `FingerprintTab` (bajtkód odovzdáva hash
  z parametra).
- Nič som nespúšťal, Gradle ani testy.
