# Zamknutý priečinok chráni aj svoje podpriečinky: návrh jedného pravidla

Strom: `wt69/rel` (vetva rel-0.69, commit fc9e04859, pracovný strom čistý). Cesty sú relatívne k
`app/src/main/kotlin/org/fossify/gallery/`, ak nie je uvedené inak. Všetko je z čítania kódu. Nič som nespúšťal
a v strome som nič nemenil. Príklad v celom návrhu: zamknutý je priečinok `A`, súbor je `A/B/x.jpg`.

## 0. Zhrnutie

- Pravidlo už v appke existuje: `helpers/VisibilityRules.kt:53-69` (`lockedFolderOf`, `lockedFolder`) hľadá
  **najbližší** zamknutý priečinok (sám alebo predok). Rovnako sa už správa prehliadač pri uzavretých zoznamoch
  (`activities/ViewPagerActivity.kt:567, 576`): zistí najbližší zamknutý priečinok a commons
  `handleLockedFolderOpening` zavolá **pre neho**. Návrh nič nové nevymýšľa. Tento vzor robí jedinou spoločnou
  funkciou a zdedený kód ju zavolá všade, kde chráni obsah.
- Nová je jedna malá trieda `helpers/FolderLocks.kt` a jedna brána `Activity.handleLockedTreeOpening(cesta)`.
  Spolu nahradia 15 volaní commons `handleLockedFolderOpening` a 7 kontrol `isFolderProtected`
  (`DirectoryAdapter.kt:304, 342, 374, 749, 809`, `GetMediaAsynctask.kt:41`, `Context.kt:963`). Presná zhoda
  ostane len pri zápise a mazaní zámku (6 miest, kapitola 3.3).
- Room entity, verzie ani databázy sa nemenia. Nič nebeží na pozadí. Nepribudne žiadna knižnica ani zmena commons.
- Navrhujem tri kroky: (1) spoločná funkcia a všetky otvorenia a filtre, (2) kreslenie dlaždíc, widget, skratky
  a texty, (3) voliteľne Kôš a obídenie PIN-u cudzím intentom, ak to vedúci schváli (D3, D9).

## 0.1 Overenie oboch máp (kto mal pravdu)

| Tvrdenie | mapa-kod | mapa-povrchy | Overené v kóde |
|---|---|---|---|
| Čísla riadkov `VisibilityRules` (`isLocked`/`lockedFolderOf`/`lockedFolder` „:115-134", `allowsFolder` „:147-158", normalizácia „:209-220") | chybné | chybné | Súbor má 176 riadkov. Skutočne: `isLocked` :50, `lockedFolderOf` :53, `lockedFolder` :56-69, `allowsFolder` :82-93, `normalize` :144-155, `parentOf` :157-161. **Obe mapy sa mýlili** (pravdepodobne čítali iný stav súboru). Obsah tvrdení sedí. |
| `Visibility.kt:50` presná poistka, `:55-63` `lockedFolders`, `:19-33` fail-closed | áno | – | **sedí** |
| U1 mriežka: `Context.kt:836-924` bez filtra zámku, ťuk `MainActivity.kt:2499-2502` → `itemClicked` `:2059-2069` → commons presne; kreslenie `DirectoryAdapter.kt:807-811, 875-909` | áno | áno | **sedí** v oboch |
| U2 vstup do skupiny bez PIN-u `MainActivity.kt:2503-2507`, počty `Context.kt:455-492`, `DirectoryAdapter.kt:917-933` | áno | áno | **sedí** |
| „Zobraziť obsah všetkých priečinkov" filtruje len presne: `GetMediaAsynctask.kt:41`, `Context.kt:963` | áno | áno | **sedí** |
| Hľadanie (SearchActivity) pred zadaním textu ukáže nefiltrovanú mriežku | **chýba** (mapa-kod tvrdí, že hľadanie ide cez predka) | áno (9a, U5) | **mapa-povrchy má pravdu**: `SearchActivity.kt:78` → `getAllMedia` `:347-357` = `getCachedMedia("")` (presná zhoda) + `GetMediaAsynctask(…, showAll = true)` `:361`; `setupAdapter` `:234-245` ukáže `mAllMedia` bez `Visibility`; filter `Visibility` je až v `showResult` `:199-202` |
| Domov – zoznam priečinkov `MainActivity.kt:925-953` → `itemClicked` | áno | áno | **sedí** |
| Predvolený priečinok `MainActivity.kt:2414-2430` → `MediaActivity.kt:283-292` | áno | áno | **sedí** |
| Prehliadač: `ViewPagerActivity.kt:538` berie `SKIP_AUTHENTICATION` z intentu, `:541` kontroluje rodiča presne | áno | áno | **sedí** |
| Exportovaný prehliadač | `AndroidManifest.xml:135, 145` | `:127-131` | Oba sú približne správne. `<activity ViewPagerActivity>` začína na riadku 128, `exported="true"` je na 130, akcie REVIEW na 135 a 145. `PhotoActivity`/`VideoActivity` sú exportované (`:277, :303`) a `PhotoVideoActivity.kt:313` preposiela `skip_authentication` |
| Kôš nefiltruje pôvod: `Context.kt:1096-1107`, `MediaFetcher.kt:312`; PC filtruje `PcDeleter.kt:186-204` cez `IndexScope` | áno | áno | **sedí** |
| N2: FaceRelinker, RelinkData.precomputeKeys, RefreshFaces, FaceReembedV2, FaceMetaBackfill nemajú kontrolu rozsahu | áno | – | **sedí**. V týchto 5 súboroch nie je `IndexScope`, `Visibility`, `allows` ani `isLocked`. `FaceIndexer.kt:81-82` kontrolu má |
| Obal albumu (U8), widget (U6/U8), skratky (U7), hromadné akcie (U9) | áno | áno | **sedí** (`DirectoryAdapter.kt:292-307, 319, 342, 374, 576-587, 619-649, 734, 741-752, 754-787`; `MyWidgetProvider.kt:27-34, 48`; `WidgetConfigureActivity.kt:67-73, 177-185`) |
| Nový nález pri overovaní | – | – | Nezamknutý **virtuálny** rodič (zlúčené podpriečinky) berie náhľad z prvého podpriečinka (`Context.kt:325` `tmb = subDirs.first().tmb`). Môže to byť zamknutý `A`, takže náhľad z `A` sa ukáže na dlaždici rodiča. To isté platí pre obal albumu vybraný zo zamknutého priečinka (`DirectoryAdapter.kt:782-784`). V mapách to nie je. Rieši to strážca náhľadu v kroku 2. |

## 1. PRAVIDLO

**P1 – Čo je „zamknuté".** Priečinok `F` je zamknutý, ak je zamknutý on sám alebo niektorý jeho predok. Rozhoduje
**najbližší** zamknutý priečinok smerom nahor (`VisibilityRules.lockedFolder`, `:56-69`).
- Porovnáva sa po celých častiach cesty, takže `…/DCIM2` nie je pod `…/DCIM`.
- Veľkosť písmen sa ignoruje a `/sdcard`, `/mnt/sdcard` aj `/storage/self/primary` = `/storage/emulated/0`
  (`VisibilityRules.normalize`, `:144-155`).
- Koncová a zdvojená lomka sa ignorujú.
- Súbor je zamknutý, ak je zamknutý jeho priečinok.
- Neabsolútne cesty (`recycle_bin` = Kôš, `favorites` = Obľúbené, `""` = všetky priečinky) sa posudzujú len presnou
  zhodou, rovnako ako dnes.

**P2 – Ktorý PIN platí.** Pre podpriečinok platí PIN, heslo alebo odtlačok **najbližšieho zamknutého priečinka**.
Commons `handleLockedFolderOpening` sa volá s **presným kľúčom** toho priečinka, ako je uložený v nastaveniach
(`protected_folder_type_<kľúč>`). Overuje teda jeho hash a jeho typ. Pre `A/B/x.jpg` je to PIN priečinka `A`.

**P3 – Podpriečinok s vlastným zámkom.** Ak má `A/B` vlastný zámok (iný typ alebo iný PIN), pre `A/B` a všetko pod
ním platí **len** zámok `A/B`, lebo je bližší. PIN priečinka `A` sa pre `A/B` nepýta. Obsah `A/B` je aj tak chránený
vlastným zámkom. Takto to dnes robí `VisibilityRules` aj prehliadač (`ViewPagerActivity.kt:567, 576`).
- Zrušenie zámku `A` nezruší zámok `A/B`.
- Zrušenie zámku `A/B` vráti `A/B` pod zámok `A`.

**P4 – Čo je „odomknuté".** Nič nové sa nezavádza. Appka dnes nemá stav „odomknuté na chvíľu". Commons sa pýta pri
každom otvorení a PIN si nepamätá. Úspešné zadanie PIN-u platí **len pre jedno otvorenie a reťaz obrazoviek z neho**:
- extra `SKIP_AUTHENTICATION` z `MainActivity.kt:2063` do albumu (`MediaActivity.kt:1186-1188`);
- z albumu do prehliadača (`MediaActivity.kt:1096`), prezentácie (`:436`) a prehrávača (`:1112`).

Po PIN-e priečinka `A` sa otvorí album `A` (len jeho vlastné fotky, nie rekurzívne, ako dnes). Album `A/B` je samostatné
otvorenie a pýta PIN priečinka `A` znova. Položka **Odomknúť** v menu znamená trvalé zrušenie zámku (ako dnes,
`DirectoryAdapter.kt:527-544`). Na kartách mimo priečinkov (Fotky, hľadanie, Ľudia…) sa zamknutý strom neukáže nikdy,
kým zámok trvá (ako dnes).

**P5 – Čo sa o zamknutom priečinku ukáže.** Ukáže sa to, čo appka dnes ukazuje o samotnom `A`: **názov, počet a ikona
zámku**. Neukáže sa náhľad ani obsah, nič sa nespracuje ani neodošle. Platí to rovnako pre `A/B` (odporúčanie D1)
a pre každú dlaždicu, ktorej náhľad pochádza zo zamknutého stromu.

## 2. Povrchy: dnes → po zmene

Číslovanie v stĺpci „Mapa" je `K` = mapa-kod (U/N) a `P` = mapa-povrchy (riadok tabuľky / U). „Bez zmeny" znamená,
že povrch už dnes používa predka alebo sa zámku netýka.

| # | Povrch | Mapa | Dnes (zamknutý len `A`) | Po zmene | Krok |
|---|---|---|---|---|---|
| 1 | Mriežka Priečinkov bez zlúčenia | K U1, P 1 | `A/B` s náhľadom, otvorí sa bez PIN-u | `A/B` má názov, počet a ikonu zámku, bez náhľadu. Ťuk pýta PIN priečinka `A` | 1 (otvorenie), 2 (kreslenie) |
| 2 | Mriežka so zlúčením priamych podpriečinkov | K U2, P 2 | Do skupiny `A` sa vojde bez PIN-u, `A/B` s náhľadom sa otvorí bez PIN-u | Podľa D1(a): vstup do skupiny ostáva bez PIN-u, vnútri sú `A` aj `A/B` so zámkom, otvorenie pýta PIN priečinka `A` | 1, 2 |
| 2b | Nezamknutý virtuálny rodič alebo obal albumu s náhľadom zo zamknutého stromu | nový | Náhľad zo zamknutého `A` (aj `A/B`) na cudzej dlaždici | Náhľad sa nekreslí (ostane podklad dlaždice), ikona zámku nie, lebo dlaždica zamknutá nie je | 2 |
| 3 | Domov – krátky zoznam priečinkov | K U4, P 3 | „B · počet", otvorí bez PIN-u | Riadok ostáva (názov a počet ako dnes pri `A`), ťuk pýta PIN priečinka `A` | 1 |
| 4 | „Zobraziť obsah všetkých priečinkov" (mriežka, hľadanie v nej, prezentácia, listovanie) | K U3, P 4/4a/6 | Fotky `A/B` primiešané, otvoria sa | `A/B` vypadne rovnako ako `A` | 1 |
| 5 | Album z mriežky alebo Domova | P 5 | `A/B` bez PIN-u | PIN priečinka `A`, potom `SKIP` ako dnes | 1 |
| 5b | Album z widgetu, skratky priečinka, predvoleného priečinka | K U6/U7/U11, P 5b | `A/B` bez PIN-u | PIN priečinka `A` (`MediaActivity.kt:286`) | 1 |
| 6 | Prehliadač z albumu (`SKIP`) | P 6 | po PIN-e albumu bez ďalšej otázky | bez zmeny | – |
| 6b | Prehliadač z uzavretých zoznamov (Ľudia, hľadanie, Fotky/Posledné, mapa, Dokumenty, Špeciálne, PhotoGrid) | P 6b | predok, PIN najbližšieho | bez zmeny správania; `:576` ide cez spoločnú bránu (presný kľúč) | 1 |
| 7 | Prehliadač z inej appky (VIEW → Photo/VideoActivity, REVIEW), skratka fotky | K U7/U10, P 7 | `A/B/x.jpg` bez PIN-u | PIN priečinka `A` (`ViewPagerActivity.kt:541`) | 1 |
| 7b | Cudzí intent s `skip_authentication` | K N3, P U13 | obíde PIN aj pre `A` | podľa D9 | 3? |
| 8 | Karta Fotky / Posledné | P 8 | predok | bez zmeny | – |
| 9 | Hľadanie – výsledky po zadaní textu | P 9 | predok | bez zmeny | – |
| 9a | Hľadanie – mriežka pred zadaním textu | P 9a/U5 | `A/B` v mriežke, otvorí sa bez PIN-u | `A/B` vypadne (zdroj je `getCachedMedia("")` + `GetMediaAsynctask` showAll) | 1 |
| 10 | Ľudia, Osoba, Označiť osoby, Návrhy, Hľadať osobu | P 10/11 | predok (`FaceVisibility`) | bez zmeny | – |
| 11 | Miesta a mapa, Dokumenty, Špeciálne, Pohyblivé, QR, Spomienky | P 12–17 | predok | bez zmeny | – |
| 12 | Podobné a duplikáty, Na upratanie, „Podobné fotky" v prehliadači | P 18/18a | predok | bez zmeny. „Nič sa nenašlo" pri fotke z `A/B` prestane byť záhadou, lebo `A/B` sa už neotvorí bez PIN-u | – |
| 13 | Obľúbené (album, dlaždica, Domov) | P 19 | predok (`MediaFetcher.kt:310`, `Context.kt:941-945`) | bez zmeny | – |
| 13a | Export obľúbených (zoznam ciest) | P 19a/U12 | bez kontroly | bez zmeny – mimo línie (kapitola 7) | – |
| 14 | Kôš v appke | K N1, P 20/U10 | fotky zmazané z `A` aj `A/B` s náhľadom | podľa D3 | 3? |
| 15 | Výber pre inú appku (PICK, GET_CONTENT, viacnásobný, tapeta) | K U5, P 21/U7 | `A/B` sa vyberie a odošle bez PIN-u | PIN priečinka `A` cez `itemClicked`; v režime všetkých priečinkov `A/B` vypadne | 1 |
| 16 | Widget – nastavenie | K U6, P 22 | výber `A/B` bez PIN-u; úvodný náhľad aj zo zamknutého | výber pýta PIN priečinka `A`; úvodný a vybraný náhľad sa zo zamknutého stromu nekreslí | 1, 2 |
| 16a | Widget na ploche | K U6/N4, P 22a | náhľad `A/B` (aj `A`) trvalo na ploche; ťuk otvorí `A/B` bez PIN-u | podľa D7: bez náhľadu (len názov); ťuk pýta PIN priečinka `A` | 1, 2 |
| 17 | Skratka priečinka na ploche | K U7/N4 | vytvorí sa bez PIN-u, ikona s náhľadom | vytvorenie pýta PIN priečinka `A`; ikona bez náhľadu (D7); otvorenie PIN | 1, 2 |
| 18 | Výber priečinka (kopírovať/presunúť cieľ, widget, obal – „Iný priečinok") | K U12/U8, P 23 | `A/B` s náhľadom, výber bez PIN-u, do skupiny `A` sa vojde bez PIN-u | `A/B` so zámkom, výber pýta PIN priečinka `A`; vstup do skupiny podľa D1 | 1, 2 |
| 19 | Akcie nad dlaždicou (vlastnosti, premenovať, skryť/odkryť, kopírovať/presunúť obsah, zmazať, skratka, obal) | K U9, P 23a | `A/B` bez PIN-u; pri viacerých sa vynechá len presne `A` | jedna dlaždica: PIN priečinka `A`; viac dlaždíc: vynechá sa každá zo zamknutého stromu (ako dnes `A`) | 1 |
| 20 | Obal albumu – výber fotky (PickMediumDialog) | K U8 | fotky `A/B` bez PIN-u | ide až po bráne (cieľ aj „Iný priečinok"); obal zo zamknutého stromu sa na cudzej dlaždici nekreslí (2b) | 1, 2 |
| 21 | Zamknúť / Odomknúť v menu, zápis a zmazanie zámku | K 6.2 | presná zhoda | zápis a zmazanie ostávajú presné; viditeľnosť Odomknúť podľa D5 | 2 |
| 22 | Server pre PC (zoznam, náhľady, sťahovanie, Kôš z PC, výzva „označené") | P 24/24a/24b | predok | bez zmeny | – |
| 23 | Fotoaparát pre PC, nahratie do zamknutého stromu | P 25/S4 | predok (PC dostane `item: null`) | bez zmeny – mimo línie | – |
| 24 | Prepojený telefón (posielanie aj príjem) | P 26 | predok | bez zmeny | – |
| 25 | Spracovanie knižnice cez `IndexScope` (tváre – nová detekcia, OCR, QR, poloha, pHash, CLIP) | P 27 | predok | bez zmeny | – |
| 25b | Päť úloh tvárí bez kontroly (FaceRelinker, RelinkData.precomputeKeys, RefreshFaces, FaceReembedV2, FaceMetaBackfill) | K N2 | čítajú súbory zo zamknutých priečinkov | mimo línie – D10 | – |
| 26 | Zálohy osôb, automatická záloha | P 28/28a | predok (obľúbené, tváre) | bez zmeny | – |
| 27 | Notifikácie; Sféra (notifikácia „Guľa je hotová", `SphereStitchService.kt:377-391`) | P 29/30, U11 | bez náhľadu; Sféra otvorí guľu, ktorú používateľ práve vytvoril | bez zmeny – mimo línie | – |
| 28 | Oznámenie pri zamknutí (`lock_folder_notice`) | K N8, P §4 | o podpriečinkoch mlčí | nový text a potvrdenie pri priečinku s podpriečinkami (D4) | 2 |
| 29 | Používateľ so zamknutým nadradeným priečinkom po aktualizácii | – | `A/B` voľne v mriežke | jednorazové oznámenie (D6) | 2 |

## 3. Zoznam zmien

### 3.1 Spoločná funkcia (nový súbor `helpers/FolderLocks.kt`)

```kotlin
// Jedno pravidlo zámku pre celú appku: priečinok je zamknutý, ak je zamknutý on sám alebo jeho
// najbližší zamknutý predok (VisibilityRules.lockedFolder). PIN sa pýta pre ten najbližší priečinok.
class FolderLocks(lockKeys: Collection<String>) {           // čistá logika, testuje FolderLocksTest
    fun lockOf(folder: String): String?   // PRESNÝ kľúč najbližšieho zamknutého (sám/predok); null = voľný
    fun isLocked(folder: String): Boolean = lockOf(folder) != null
    fun lockOfFile(path: String): String? // = lockOf(priečinok súboru)
    fun protectedOnlyByParent(folders: Collection<String>): Map<String, List<String>> // pre oznámenie D6
    companion object {
        fun of(context: Context): FolderLocks   // JEDNO čítanie getSharedPrefs().all (ako Visibility.lockedFolders)
        val FAILED: FolderLocks                 // pri chybe nastavení: každá absolútna cesta je zamknutá
    }
}

// Brána pre každé otvorenie a každú akciu nad obsahom priečinka:
fun Activity.handleLockedTreeOpening(folder: String, callback: (Boolean) -> Unit)
//  key = FolderLocks.of(this).lockOf(folder)
//  key == null                     -> callback(true)
//  config.isFolderProtected(key)   -> handleLockedFolderOpening(key, callback)   // commons, presný kľúč
//  inak (nemá nastať)              -> callback(false) + toast lock_tree_cant_verify (fail-closed)
```

Pravidlá implementácie:
- **Jeden zdroj pravdy.** Na prechod predkami sa použije `VisibilityRules(lockedFolders = kľúče, excluded/included =
  prázdne, showHidden = true).lockedFolder(folder)`. Nové porovnávanie ciest nevzniká.
- **Presný kľúč.** `VisibilityRules` si pamätá zápis kľúča bez koncovej lomky (`:43` `f.trimEnd('/')`). Commons však
  hľadá hash pod presným kľúčom. `FolderLocks` si preto drží mapu `normalize(kľúč) → pôvodný kľúč` a vracia pôvodný
  kľúč. Ak dva kľúče znamenajú tú istú cestu (napr. `/sdcard/DCIM` a `/storage/emulated/0/DCIM`), vyberie sa
  deterministicky ten lexikograficky prvý. Dnes je výber náhodný (`HashMap` v `putIfAbsent`, `:43`).
- **Neabsolútne cesty** (`recycle_bin`, `favorites`, `""`) idú len presnou zhodou proti množine kľúčov.
- **Pamäť a výkon.** `of(context)` prečíta nastavenia raz (`getAll()` je kópia mapy v pamäti, nastavenia sú už
  načítané). Potom sa nastavenia nečítajú. `VisibilityRules` si pamätá výsledok pre každý priečinok (`lockedByFolder`,
  `:58`), takže stovky dlaždíc a tisíce fotiek znamenajú najviac stovky prechodov po 5 – 8 úrovniach. Na rozdiel od
  `Visibility` sa `isLockedExact` neposiela: `of()` číta všetky kľúče `protected_folder_type_*` s hodnotou ≠ -1,
  čo je presne `isFolderProtected` (commons `BaseConfig`, bajtkód podľa mapa-kod §2). Volanie nastavení v slučke
  tak odpadá.
- **Vlákna.** `FolderLocks` nesiaha na disk (žiadne `.nomedia`, na rozdiel od `Visibility.kt:17`), preto sa smie
  volať aj na hlavnom vlákne (kreslenie dlaždíc, brána pri ťuku). Nie je thread-safe, preto: jedna inštancia na
  jedno použitie (jedno naplnenie adaptéra, jeden beh `GetMediaAsynctask`, jedno otvorenie), alebo `@Synchronized`
  ako `Visibility.kt:25-37`.

### 3.2 Miesta, kde zdedený kód prejde na spoločné pravidlo

| # | Súbor:riadok | Dnes | Po zmene | Riziko |
|---|---|---|---|---|
| Z1 | nový `helpers/FolderLocks.kt` | – | 3.1 | Zlý kľúč = commons nenájde hash a pustí bez PIN-u. Brána preto kontroluje `config.isFolderProtected(key)` a inak zlyhá zatvorene. Pokryté testom s koncovou lomkou a aliasom. |
| Z2 | `activities/MainActivity.kt:2060` `itemClicked` | `handleLockedFolderOpening(path)` | `handleLockedTreeOpening(path)` | Pokryje mriežku, Domov, PICK/GET_CONTENT a tapetu. Používateľ so zamknutým DCIM dostane PIN pri Camera (D6). |
| Z3 | `activities/MediaActivity.kt:286` `onResume` | presne `mPath` | brána | Pokryje widget, skratku a predvolený priečinok. `""` a Kôš idú presne ako dnes. |
| Z4 | `activities/ViewPagerActivity.kt:541` `initViewPager` | presne rodič | brána na `mPath.getParentPath()` | Pokryje VIEW, REVIEW, skratku fotky a otvorenie z mriežky hľadania. `SKIP` na `:538` ostáva (D9). |
| Z5 | `activities/ViewPagerActivity.kt:576` `continueWithoutAuthentication` | `visibility.lockedFolderOf` + commons s kľúčom bez lomky | brána s presným kľúčom (`FolderLocks.lockOfFile`) | Rovnaké správanie, opravený prípad kľúča s lomkou. |
| Z6 | `dialogs/PickDirectoryDialog.kt:210, 243` | presne | brána | Pri kopírovaní do `A/B` pribudne PIN priečinka `A` (zápis do zamknutého stromu, ako dnes pri `A`). |
| Z7 | `adapters/DirectoryAdapter.kt:296` (vlastnosti), `:319` (premenovať), `:376` (odkryť), `:398` (skryť), `:620` (skratka), `:743` (hromadná brána, jedna dlaždica), `:755` (obal) | presne | brána | Viac PIN-ov pri akciách nad podpriečinkami, čo je zámer. |
| Z8 | `adapters/DirectoryAdapter.kt:417, 427` (Kôš) | presne `RECYCLE_BIN` | brána (pre neabsolútnu cestu presne = to isté) | Žiadne. Mení sa len preto, aby statický test mal jediné povolené miesto pre commons bránu. |
| Z9 | `adapters/DirectoryAdapter.kt:304` (vlastnosti viacerých), `:342` (premenovať viac), `:374` (odkryť viac), `:749` (hromadné akcie) | `!config.isFolderProtected(it)` | `!locks.isLocked(it)` (jedna inštancia na akciu) | Pri viacerých dlaždiciach sa `A/B` potichu vynechá (ako dnes `A`). Je to zdedený vzor, nemení sa. |
| Z10 | `asynctasks/GetMediaAsynctask.kt:41` (showAll) | `!isFolderProtected(it)` | `!locks.isLocked(it)`, `FolderLocks.of` raz pred filtrom (vlákno na pozadí) | Režim všetkých priečinkov, mriežka hľadania a listovanie v prehliadači stratia `A/B`. Ak sa `A/B/x.jpg` otvorí zvonka po PIN-e pri zapnutom „všetky priečinky", aktuálna fotka nebude v zozname. Dnes je to rovnaké pre `A/x.jpg`. Ako sa s tým vyrovná `gotMedia`, je **neoverené**. |
| Z11 | `extensions/Context.kt:963` `getCachedMedia` | `path.isNotEmpty() \|\| !isFolderProtected(it)` | `path.isNotEmpty() \|\| !locks.isLocked(it)` | Ako Z10 (cache). |
| Z12 | `adapters/DirectoryAdapter.kt:807-811` `fillLockedFolders` (volá sa v `init` `:145` a v `updateDirs` `:819`, hlavné vlákno) | presné `isFolderProtected` | `locks.isLocked(dir.path)` → ikona zámku; navyše sa vypočíta sada „náhľad sa nekreslí", ak `locks.lockOfFile(dir.tmb) != null` | Kreslenie na hlavnom vlákne: jedno `getAll()` na naplnenie, to je zanedbateľné. Nezamknutá dlaždica bez náhľadu môže mýliť (D12). |
| Z13 | `adapters/DirectoryAdapter.kt:875-909` (kreslenie) | `lockedFolderPaths.contains` → zámok, inak `loadImage(tmb)` | zámok ako dnes; ak je náhľad zo zamknutého stromu, `loadImage` sa nevolá (ostane podklad `placeholder_*`) | Pokryje aj `PickDirectoryDialog` (používa ten istý adaptér, `PickDirectoryDialog.kt:232`). |
| Z14 | `adapters/DirectoryAdapter.kt:633-634` `createShortcut` | ikona z náhľadu | pri zamknutom strome `getShortcutImage` nevolať (ikona `shortcut_image` bez náhľadu) – D7 | Skratky vytvorené pred zmenou si náhľad nechajú, lebo ikona je uložená v spúšťači. |
| Z15 | `helpers/MyWidgetProvider.kt:48-74` | náhľad z `directoryDB` vždy | ak `locks.isLocked(widget.folderPath)` alebo je zo zamknutého stromu náhľad, bitmapa sa nenastaví (beží už na pozadí, `:38`) – D7 | Widget zamknutého priečinka ukáže len názov a pozadie. Ako vyzerá prázdny `widget_imageview` v layoute, je **neoverené**. |
| Z16 | `activities/WidgetConfigureActivity.kt:67-73, 177-185` | úvodný náhľad aj zo zamknutého | rovnaká kontrola pred `loadImageBase` | Malé. |
| Z17 | `activities/MainActivity.kt:2503-2507` a `dialogs/PickDirectoryDialog.kt:251` (vstup do skupiny) | bez kontroly | podľa D1: (a) bez zmeny, (c) brána na `path` | Pri (c) dvakrát PIN (vstup a potom dlaždica). |
| Z18 | `adapters/DirectoryAdapter.kt:503-525` `tryLockFolder`/`lockFolder` | len commons oznámenie (raz) | pred `SecurityDialog`: ak má vybraný priečinok podpriečinky s médiami (dotaz na `directoryDB` na pozadí), potvrdenie D4; `lock_folder_notice` s novým textom | Jeden dialóg navyše. Musí ísť cez `getAlertDialogBuilder`/`ConfirmationDialog` (`conventions/DialogPatternTest.kt`). |
| Z19 | `activities/MainActivity.kt` po `gotDirectories` (`:2403-2406`) | – | jednorazové oznámenie D6 (`FolderLocks.protectedOnlyByParent(mDirs)`, nový kľúč nastavení napr. `subfolder_lock_notice_shown` v `helpers/Config.kt` – SharedPreferences, nie Room) | Musí sa ukázať raz, nie v režime výberu pre inú appku (`mIsThirdPartyIntent`). Linka E1a mení MainActivity, takže treba počkať na jej zlúčenie. |
| Z20 | `adapters/DirectoryAdapter.kt:184-185` (menu) | presne | podľa D5: `cab_lock` ostáva presne; `cab_unlock` aj pre dlaždicu zamknutú predkom s potvrdením | Zápis a zmazanie kľúča ostávajú presné (3.3). |
| Z21 | texty: `res/values-sk/strings_commons_sk.xml:105` (`lock_folder_notice`) a nový `res/values/strings_zamok.xml` (konvencia projektu: slovenské texty línie vo `values/strings_<línia>.xml`, napr. `strings_c4.xml`) | – | kapitola 4 (D4, D5, D6) + `lock_tree_cant_verify` | Žiadne. |

### 3.3 Kde presná zhoda MUSÍ ostať (zoznam pre statický test)

| Súbor:riadok | Prečo |
|---|---|
| `adapters/DirectoryAdapter.kt:184` `cab_lock` viditeľnosť | Aj podpriečinok zamknutého priečinka môže dostať **vlastný** zámok (P3). Rozhoduje, či presne tento priečinok kľúč nemá. |
| `adapters/DirectoryAdapter.kt:185` `cab_unlock` viditeľnosť | Presne zamknutý priečinok sa odomyká svojím PIN-om. Pri D5(b) pribudne vetva pre predka, ktorá však maže **presný kľúč predka**. |
| `adapters/DirectoryAdapter.kt:516-517` `lockFolder` (`filter { !isFolderProtected }` + `addFolderProtection`) | Zápis zámku na presnú cestu. |
| `adapters/DirectoryAdapter.kt:530-536` `unlockFolder` (`getFolderProtectionType/Hash`, `isFolderProtected`, `removeFolderProtection`) | Overenie a zmazanie presného kľúča. |
| `helpers/Visibility.kt:50` `isLockedExact` | Existujúca poistka filtra zobrazenia. |
| `sync/PcDeleter.kt:181` | Zámok **Koša** (`RECYCLE_BIN` / `recycleBinPath`) – nie je to priečinok fotiek. |
| `helpers/FolderLocks.kt` (brána) | Jediné povolené volanie commons `handleLockedFolderOpening` a kontrola kľúča. |
| `sync/MediaServer.kt:894-896` | Len reakcia na zmenu kľúčov `protected_folder_*` (prestavba indexu PC), nerozhoduje sa tu o zámku. |

## 4. Otvorené rozhodnutia pre vedúceho

**D1 – Podpriečinok zamknutého priečinka v mriežke.**
- (a) **Ukázať so zámkom** (názov a počet, bez náhľadu). Pri otvorení sa pýta PIN rodiča. Do skupiny `A` sa
  vojde bez PIN-u, vnútri je všetko so zámkom.
- (b) Úplne skryť, kým rodič nie je odomknutý.
- (c) Ako (a), ale PIN už pri vstupe do skupiny `A`.
- **Odporúčam (a).** Je to presne to, čo appka dnes robí so samotným `A` (P5), a netreba nový stav „odomknuté".
  Variant (b) v appke nemá zmysel: „odomknuté na chvíľu" neexistuje (P4), takže skrytie by bolo trvalé. Používateľ
  by navyše nemal kde zámok zrušiť, keď `A` z mriežky zmizne (mapa-povrchy S1; virtuálny rodič vzniká len pri
  ≥ 2 podpriečinkoch, `Context.kt:354`). Variant (c) pýta PIN dvakrát za sebou (vstup a dlaždica), lebo commons si
  PIN nepamätá.

**D2 – Už uložené riadky v databáze priečinkov a médií.**
- (a) Nič nemazať.
- (b) Pri načítaní vymazať riadky zamknutého stromu.
- **Odporúčam (a).** `directoryDB` a `mediaDB` sú vnútorná cache Fossify v `gallery.db`
  (`databases/GalleryDatabase.kt:32`), nie nenahraditeľné databázy. Nič „nezmizne samo" a ani nemusí: o zobrazení
  rozhoduje `FolderLocks` pri čítaní (Z10–Z13). Dlaždica `A/B` je potrebná na kreslenie so zámkom (D1a).
- Indexy (OCR, QR, poloha, pHash, CLIP) pre `A/B` už dnes maže `IndexScope.keepAllowed` (`faces/IndexScope.kt:22-35`,
  predok), tváre sa nemažú a len skrývajú (`FaceIndexer.kt:79-82`). Room entity ani verzie sa nemenia.

**D3 – Fotky zamknutého priečinka v Koši (a v Obľúbených).**
- (a) Kôš v tejto línii nemeniť.
- (b) Skryť položky zo zamknutého stromu ako Server pre PC (`PcDeleter.kt:199`).
- (c) Ukázať ich bez náhľadu a otvorenie aj obnovenie pustiť až po PIN-e ich zamknutého priečinka
  (`FolderLocks.lockOfFile(pôvodná cesta)`, pôvodná cesta = `path.removePrefix(RECYCLE_BIN)` ako v `PcDeleter.kt:196`).
- **Odporúčam (c) ako krok 3, ale až po zlúčení línie E2a, ktorá Kôš práve mení.** Inak samostatnú malú líniu.
- (b) neodporúčam: po zmazaní celého zamknutého priečinka by jeho fotky v Koši neboli vidieť a nedali by sa obnoviť.
  Zámok ostáva aj po zmazaní priečinka (nikto ho neodstraňuje). Po 30 dňoch by ich appka natrvalo zmazala
  (`MainActivity.kt:2638-2650`, `MONTH_MILLISECONDS`).
- **Obľúbené:** bez zmeny, už sa filtrujú predkom (`MediaFetcher.kt:310`, `Context.kt:941-945`).

**D4 – Povedať pri zamykaní, že zámok platí aj pre podpriečinky?**
- (a) Nie.
- (b) Len nový text jednorazového `lock_folder_notice`.
- (c) (b) a navyše potvrdenie pri každom zamknutí priečinka, ktorý má podpriečinky s fotkami.
- **Odporúčam (c).** Pri skrytí a vylúčení to appka hovorí vždy (`values-sk/strings.xml:45, 259, 260`). Oznámenie
  commons sa ukáže len raz (`DirectoryAdapter.kt:504`, `wasFolderLockingNoticeShown`).
- Texty:
  - `lock_folder_notice`: „Zámok chráni priečinok aj všetky jeho podpriečinky. Funguje len v tejto appke
    a nenahrádza šifrovanie priečinkov v celom systéme."
  - `lock_folder_subfolders_confirm` (`%1$s` = až 3 mená, `%2$d` = počet ďalších):
    „Zámok bude platiť aj pre podpriečinky: %1$s a ďalšie (%2$d). Pri ich otvorení sa bude pýtať ten istý PIN,
    heslo alebo odtlačok. Zamknúť?"
  - Variant bez ďalších: „Zámok bude platiť aj pre podpriečinky: %1$s. Pri ich otvorení sa bude pýtať ten istý
    PIN, heslo alebo odtlačok. Zamknúť?"
  - Tlačidlá: „Zamknúť" / „Zrušiť".

**D5 – Odomknutie podpriečinka, ktorý zamyká predok (a zámok „sirota").**
- (a) Bez zmeny: na `A/B` sa ukáže len „Uzamknúť priečinok" (pridá vlastný zámok), „Odomknúť" nie.
- (b) Na dlaždici zamknutej predkom ukázať aj „Odomknúť priečinok". Po potvrdení a PIN-e predka sa zmaže **presný
  kľúč predka**.
- **Odporúčam (b) v kroku 2.** Bez neho ostane zámok `A` natrvalo, keď `A` stratí vlastnú dlaždicu (napr. všetky
  fotky z `A` sa presunú do `A/B`). V Nastaveniach zoznam zámkov nie je (`removeFolderProtection` je len na
  `DirectoryAdapter.kt:536`).
- Text `unlock_parent_folder_confirm`: „Zámok je nastavený na priečinku %1$s. Ak ho zrušíš, odomkne sa %1$s aj
  všetky jeho podpriečinky. Pokračovať?" Po ňom príde `SecurityDialog` s hashom predka.

**D6 – Používateľ, ktorý má dnes zamknutý nadradený priečinok (DCIM, Pictures, koreň úložiska).**
- (a) Nič.
- (b) Jednorazové oznámenie pri prvom načítaní priečinkov po aktualizácii, ak existuje priečinok chránený len
  predkom.
- (c) (b) a tlačidlo na zrušenie zámku.
- **Odporúčam (b).** Fotky z týchto podpriečinkov už dnes nevidno na karte Fotky (Posledné), v hľadaní, v Ľuďoch
  ani na PC (predok). Mení sa len mriežka Priečinkov. Používateľ potrebuje vedieť prečo, nie nový nástroj. Zrušenie
  ponúka D5(b) priamo na dlaždici.
- Keď podpriečinky chránené len predkom nie sú, kľúč sa nastaví potichu a oznámenie nepríde nikdy.
- Text `subfolder_lock_notice` (`%1$s` = zamknutý priečinok, `%2$s` = až 3 podpriečinky + „a ďalšie"):
  „Zamknutý priečinok odteraz chráni aj svoje podpriečinky. Týka sa to priečinka %1$s (%2$s): pri ich otvorení sa
  bude pýtať jeho PIN, heslo alebo odtlačok. Na karte Fotky, v hľadaní ani v Ľuďoch tieto fotky nebolo vidno už
  doteraz. Ak chceš mať niektorý podpriečinok voľne, zruš zámok na %1$s a zamkni len to, čo treba."
  Tlačidlo: „Rozumiem".
- Pri viacerých zamknutých predkoch sa vymenujú (najviac 3). Koreň úložiska sa vypíše ako „Vnútorná pamäť" alebo
  meno SD karty (`getFolderNameFromPath`). Výnimku pre koreň nerobiť, lebo `Visibility` ho už dnes berie ako predka.

**D7 – Widget a skratky na ploche (aj pre samotné `A`, N4).**
- (a) Bez zmeny.
- (b) Pre zamknutý strom nekresliť náhľad (widget len názov, skratka všeobecná ikona). Otvorenie pýta PIN (Z3).
- **Odporúčam (b).** Ide o to isté pravidlo a stačia dve podmienky (Z14, Z15). Skratky už pripnuté v spúšťači si
  starú ikonu nechajú, appka ich nevie prepísať (**neoverené**, či `ShortcutManager.updateShortcuts` platí aj pre
  pripnuté).

**D8 – Vstup z inej appky (VIEW/REVIEW na `A/B/x.jpg`).**
- (a) PIN najbližšieho zamknutého priečinka.
- (b) Odmietnuť otvorenie.
- **Odporúčam (a)**, lebo dnes to tak funguje pre `A/x.jpg` (`ViewPagerActivity.kt:541`). Pri PICK/GET_CONTENT sa
  fotka z `A/B` odošle až po PIN-e priečinka `A` (Z2). Inak sa nemení nič.

**D9 – `skip_authentication` z cudzieho intentu (N3/U13, týka sa aj `A`).**
- (a) Mimo línie.
- (b) V kroku 3 nahradiť boolean extra jednorazovou značkou v pamäti procesu podľa vzoru `PathTransfer.forViewer`
  (`ViewPagerActivity.kt:252`).
  - Odosielatelia: `MainActivity.kt:1154`, `PeopleSearchActivity.kt:358`, `PhotoGridActivity.kt:119`,
    `MapActivity.kt:507`, `MediaActivity.kt:436, 1096, 1112`, `DocsActivity.kt:187`, `SpecialActivity.kt:243`,
    `PersonActivity.kt:604`.
  - Príjemcovia: `ViewPagerActivity.kt:538`, `MediaActivity.kt:1187`, preposlanie `PhotoVideoActivity.kt:313`.
- **Odporúčam (b) ako krok 3 tejto línie.** Brána Z4 je na tom istom mieste (`:538-541`) a bez opravy ju cudzia appka
  obíde.
- Praktická zneužiteľnosť je **neoverená**. Ak sa to nestihne, nech je to prvá samostatná línia hneď po tejto.

**D10 – Päť úloh spracovania tvárí bez kontroly zámku (N2).**
- (a) V tejto línii.
- (b) Samostatná línia hneď po nej.
- **Odporúčam (b).** Nejde o presnú zhodu verzus predka, kontrola tam chýba úplne. Zmena sa dotýka tokov
  `faces.db`, `people.db` a `family.db` (`content_keys`), ktoré sú nenahraditeľné, a potrebuje vlastnú kontrolu.
  Stačí v nich použiť existujúci `IndexScope.allows` ako `FaceIndexer.kt:81-82`.

**D11 – Server pre PC a Prepojený telefón.**
- (a) Bez zmeny.
- (b) Prispôsobiť.
- **Odporúčam (a).** Už dnes rozhodujú predkom (`sync/MediaServer.kt:706-716, 780-797`, `family/BundleBuilder.kt:51-56`)
  a po zmene je s nimi appka konečne jednotná. PC ani druhý telefón nedostane nič zo zamknutého stromu, ani po PIN-e
  v appke (PIN neplatí mimo jednej reťaze obrazoviek, P4).
- Čo stránka PC ukáže pri zábere Fotoaparátu pre PC do zamknutého stromu (`item: null`), je **neoverené** a mimo
  línie.

**D12 – Počty a názvy zamknutých dlaždíc.**
- (a) Ako dnes pri `A`: názov a počet ostávajú, počet skupiny zahŕňa podpriečinky.
- (b) Pri zamknutom strome skryť počet.
- **Odporúčam (a).** Nemení sa nič, čo appka dnes o `A` prezrádza. (b) je samostatné rozhodnutie o tom, čo
  prezrádza zamknutá dlaždica.
- Dlaždica nezamknutého priečinka s náhľadom zo zamknutého stromu (2b) ostane bez náhľadu a **bez** ikony zámku,
  lebo nezamknutá je.

**D13 – Vnorené zámky.** Rozhoduje najbližší (P3). **Odporúčam ho ponechať.** Iná voľba (pýtať všetky PIN-y
v reťazi) by bola nová a v appke nikde nie je.

## 5. Čo sa nesmie pokaziť

- **Železné pravidlá.**
  - Žiadna zmena Room entít ani verzií (people.db, faces.db, extras.db, family.db, ani gallery.db).
  - Nič nebeží trvalo na pozadí. `FolderLocks` je výpočet v pamäti a widget sa kreslí v existujúcom `onUpdate`.
  - Žiadna nová knižnica ani zmena commons.
  - Texty sú po slovensky s tykaním, so slovníkom appky (Kôš, Ľudia, Server pre PC, Prepojený telefón).
  - Dialógy idú cez `getAlertDialogBuilder`/`ConfirmationDialog` (`conventions/DialogPatternTest.kt`).
- **Zlyhanie zatvorene.**
  - Chyba nastavení → `FolderLocks.FAILED`: všetko absolútne je zamknuté a náhľady sa nekreslia.
  - Brána pri nájdenom kľúči bez hashu → `callback(false)` a toast „Zámok priečinka sa nedá overiť. Skús to znova."
    (`lock_tree_cant_verify`). Brána nikdy nepustí ďalej s horším výsledkom ako dnes.
- **Výkon.**
  - Jedno `getAll()` na naplnenie adaptéra, beh `GetMediaAsynctask` alebo otvorenie.
  - Zapamätaný výsledok pre každý priečinok (`VisibilityRules.lockedByFolder`).
  - V slučke cez dlaždice alebo fotky žiadne `config.isFolderProtected` ani čítanie nastavení. Strážiť to bude
    statický test (6.3).
  - Žiadna práca s diskom na hlavnom vlákne: `Visibility` sa na kreslenie **nepoužije**, lebo zisťuje `.nomedia`
    na disku (`Visibility.kt:17`).
- **Vlákna.**
  - `FolderLocks` sa smie volať všade, ale jedna inštancia nesmie ísť cez viac vlákien naraz (alebo
    `@Synchronized`).
  - `Visibility` ostáva len na pozadí.
  - Brána volá commons na hlavnom vlákne (dialóg). `FolderLocks.of()` je pri ťuku lacné, takže netreba prechod
    na pozadie.
- **Používateľ so zamknutým DCIM, Pictures alebo koreňom úložiska.**
  - Po aktualizácii dostane PIN pri každom podpriečinku a raz oznámenie D6.
  - Zrušenie zámku má na dosah na dlaždici (D5b).
  - Nič sa nemaže a nič sa nespracuje inak ako dnes (indexy sa už dnes riadia predkom).
- **Súbeh s líniami 0.69.** E1a mení MainActivity (karty), E2a mení Kôš a mazanie. Línia ide až po vydaní 0.69.0
  a začína zo stromu, kde sú obe zlúčené (Z19 a D3 sa inak zrazia).

## 6. Testy

### 6.1 Čisté funkcie – `app/src/test/kotlin/org/fossify/gallery/helpers/FolderLocksTest.kt`

`R` = `/storage/emulated/0`, `SD` = `/storage/1234-ABCD`.

| # | Kľúče zámkov | Vstup | Očakávané `lockOf` |
|---|---|---|---|
| 1 | `R/A` | `R/A` | `R/A` |
| 2 | `R/A` | `R/A/B` | `R/A` |
| 3 | `R/A` | `R/A/B/C/D` | `R/A` |
| 4 | `R/A` | `R/AB`, `R/A2/B` (rovnaký začiatok) | null |
| 5 | `R/A/B` | `R/A` (zámok dieťaťa nezamyká rodiča) | null |
| 6 | `R/A`, `R/A/B` | `R/A/B/C` (vnorené: najbližší) | `R/A/B` |
| 7 | `R/A`, `R/A/B` | `R/A/C` | `R/A` |
| 8 | `R` (koreň úložiska) | `R/DCIM/Camera` | `R` |
| 9 | `R` | `R` | `R` |
| 10 | `R/DCIM` | `/storage/emulated`, `/storage`, `/` | null |
| 11 | `SD/DCIM` | `SD/DCIM/Camera` | `SD/DCIM` |
| 12 | `SD/DCIM` | `R/DCIM/Camera` (iné úložisko) | null |
| 13 | `R/DCIM` | `R/dcim/Camera`, `R/DCIM/CAMERA` | `R/DCIM` (pôvodný zápis) |
| 14 | `R/DCIM` | `/sdcard/DCIM/Camera`, `/mnt/sdcard/DCIM/x`, `/storage/self/primary/DCIM/x` | `R/DCIM` |
| 15 | `/sdcard/DCIM` | `R/DCIM/Camera` | `/sdcard/DCIM` (presný kľúč pre commons) |
| 16 | `R/DCIM/` (kľúč s lomkou) | `R/DCIM/Camera`, `R/DCIM` | `R/DCIM/` presne |
| 17 | `R/DCIM` | `R//DCIM//Camera/` | `R/DCIM` |
| 18 | `/sdcard/DCIM`, `R/DCIM` (dva kľúče, jedna cesta) | `R/DCIM/x` | vždy ten istý (lexikograficky prvý), 100× za sebou |
| 19 | `recycle_bin` | `recycle_bin` | `recycle_bin` |
| 20 | – | `recycle_bin`, `favorites`, `""`, `relatívna/cesta` | null |
| 21 | `R/A` | `lockOfFile("R/A/B/x.jpg")`, `lockOfFile("R/A.jpg")` | `R/A`, null |
| 22 | `FAILED` | `R/čokoľvek`, `recycle_bin` | zamknuté / presne (nie výnimka) |
| 23 | `R/A`, `R/C` | `protectedOnlyByParent([R/A, R/A/B, R/A/B/C, R/C, R/D])` | `{R/A: [R/A/B, R/A/B/C]}` (R/C nemá podpriečinky, R/A samo nie) |
| 24 | `R/A` | rovnaký `FolderLocks` volaný 10 000× pre 500 priečinkov | výsledok sa nemení; čítanie nastavení sa počíta (falošný zdroj kľúčov zavolaný práve raz) |

K tomu `VisibilityRulesTest` ostáva nezmenený. Nový test nesmie meniť jeho očakávania (`:93-97` – `lockedFolderOf`
vracia zápis bez lomky; presný kľúč rieši až `FolderLocks`).

### 6.2 Dymové testy (Robolectric) – `app/src/test/kotlin/org/fossify/gallery/ui/FolderLockSmokeTest.kt`

Vzor: `ui/MainScreenSmokeTest.kt` (`SmokeEnv.setUp/settle/tearDown`, `ActivityScenario`). Súbory cez
`SmokeFixtures` do `R/A/x.jpg` a `R/A/B/y.jpg`. Zámok sa nastaví cez `app.config.addFolderProtection(R/A, hash,
PROTECTION_PIN)`.

1. `albumPodpriecinkaPytaPin`: `MediaActivity` s `DIRECTORY = R/A/B` bez `SKIP`. Po `settle()` je otvorený dialóg
   (commons `SecurityDialog`, `ShadowDialog.getLatestDialog() != null`) a mriežka je prázdna. Kontrola bez zámku:
   dialóg nie je.
2. `prehliadacPodpriecinkaPytaPin`: `ViewPagerActivity` s `PATH = R/A/B/y.jpg` bez `SKIP`. Dialóg je otvorený.
3. `zvonkaViewPytaPin`: `PhotoActivity` s `ACTION_VIEW` na `R/A/B/y.jpg`. Dialóg je otvorený.
4. `dlazdicaPodpriecinkaMaZamok`: `MainActivity` s riadkami `directoryDB` pre `R/A` a `R/A/B` (bez zlúčenia aj so
   zlúčením). Dlaždica `R/A/B` má `dir_lock` VISIBLE, `dir_thumbnail` nemá načítaný obrázok. Pri zlúčení vstup do
   skupiny `R/A` nezhodí appku a vnútri sú obe dlaždice so zámkom (D1a).
5. `vsetkyPriecinkyBezZamknutehoStromu`: `MediaActivity` s `DIRECTORY = ""` (showAll). V adaptéri nie je cesta
   začínajúca `R/A/`. Či Robolectric naplní `getFoldersToScan` zo súborov, je **neoverené**; ak nie, riadky sa
   vložia do `mediaDB`/`directoryDB`.
6. `hladaniePredZadanimTextu`: `SearchActivity`. Počiatočná mriežka neobsahuje `R/A/B/y.jpg`.
7. `oznamenieRaz` (D6): prvé spustenie `MainActivity` so zámkom `R/A` a priečinkom `R/A/B` ukáže dialóg s textom
   obsahujúcim „podpriečinky". Druhé spustenie ho neukáže. Bez podpriečinkov sa neukáže nikdy.
8. Pri D9(b): `ViewPagerActivity` s `skip_authentication=true` z „cudzieho" intentu (bez značky v pamäti) → dialóg je
   otvorený.

### 6.3 Statický test – `app/src/test/kotlin/org/fossify/gallery/conventions/FolderLockCallsTest.kt`

Vzor: `conventions/DialogPatternTest.kt` (počet výskytov na súbor, `SourceTree.kotlinFiles`, `failIfAny`,
riadky s komentárom sa nerátajú).
- Regex: `\bisFolderProtected\(`, `\bhandleLockedFolderOpening\(`, `\bgetFolderProtection(Type|Hash)\(`,
  `\b(add|remove)FolderProtection\(`, `PROTECTED_FOLDER_TYPE`. Importy sa nerátajú, lebo nemajú `(`.
- Povolené počty po zmene:
  - `adapters/DirectoryAdapter.kt`: `isFolderProtected` 4 (`:184, :185, :516, :534`),
    `getFolderProtection*` 4, `add/remove` 2, `handleLockedFolderOpening` 0;
  - `helpers/FolderLocks.kt`: `handleLockedFolderOpening` 1, `isFolderProtected` 1, `PROTECTED_FOLDER_TYPE` 1;
  - `helpers/Visibility.kt`: `isFolderProtected` 1, `PROTECTED_FOLDER_TYPE` 1 (+ import);
  - `sync/PcDeleter.kt`: `isFolderProtected` 2.
  - Inde 0.
- Hlásenie: „`<súbor:riadok>`: priame `isFolderProtected`/`handleLockedFolderOpening` → použi
  `handleLockedTreeOpening` alebo `FolderLocks` (zamknutý priečinok chráni aj podpriečinky)".
- Druhé pravidlo v tom istom teste: v súboroch s `forEach`/`filter` nad `Directory`/`Medium` sa nesmie volať
  `FolderLocks.of(` vnútri lambdy. Kontrola je jednoduchá: `FolderLocks.of(` na tom istom riadku ako `.filter {`
  alebo `.forEach {`. Ide o poistku pre výkon.

## 7. Kroky línie

1. **Krok 1 – spoločné pravidlo a otvorenia.**
   - Z1 (`FolderLocks`, brána), Z2–Z11 a Z17 podľa D1.
   - `FolderLocksTest`, `FolderLockCallsTest`, dymové testy 1, 2, 3, 5, 6.
   - Zavrie všetky úniky obsahu bez PIN-u: U1/U2/U4/U5/U9/U10/U11/U12 a P 9a. Ostane len náhľad na dlaždici.
2. **Krok 2 – čo používateľ vidí.**
   - Z12–Z16 (zámok a strážca náhľadu na dlaždici, v dialógu výberu, widgete a skratkách – D7).
   - Z18 a Z21 (texty D4), Z20 (D5), Z19 (oznámenie D6).
   - Dymové testy 4 a 7.
3. **Krok 3 – voliteľne podľa rozhodnutí.**
   - D9(b): jednorazová značka namiesto `skip_authentication` z intentu.
   - D3(c): Kôš, ak je E2a zlúčená.
   - Dymový test 8.
   - Ak vedúci D3 ani D9 neschváli, línia má len dva kroky.

**Do tejto línie NEPATRÍ:**
- N2: spracovanie tvárí bez kontroly (D10, samostatná línia).
- N5: premenovanie alebo presun zamknutého priečinka stratí zámok.
- N6: export a import nastavení bez zámkov.
- Export obľúbených so zoznamom ciest (`SettingsActivity.kt:2020-2033`).
- Notifikácia Sféry.
- N9: inteligentné hľadanie v odomknutom `A`.
- Zoznam zamknutých priečinkov v Nastaveniach.
- Akékoľvek „odomknuté na chvíľu" (pamätanie PIN-u).
- Zmena commons, zmena Room alebo databáz.
- Fotoaparát pre PC a nahrávanie do zamknutého stromu (S4).
- Skrývanie počtov na zamknutých dlaždiciach (D12b).

## 8. Neoverené

- Vnútro commons `SecurityDialog` (overenie hashu a odtlačku). Len podľa mapa-kod §2 (javap) platí, že
  `handleLockedFolderOpening` pýta a overuje presne odovzdaný kľúč.
- Ako `ViewPagerActivity.gotMedia` zvládne otvorenú fotku, ktorá nie je v zozname showAll (Z10). Dnes sa to týka
  aj `A/x.jpg`.
- Vzhľad widgetu bez nastavenej bitmapy (Z15) a či sa dá prepísať ikona už pripnutej skratky (D7).
- Či Robolectric v dymovom teste 5 naplní `MediaFetcher.getFoldersToScan` zo súborov.
- Či kľúče zámkov v praxi vznikajú s koncovou lomkou alebo inou veľkosťou písmen. Zámok sa zapisuje len
  z `Directory.path` (`DirectoryAdapter.kt:517`), takže pravdepodobne nie. Test 16 je poistka.
- Praktická zneužiteľnosť `skip_authentication` z cudzej appky (D9).
- Správanie na zariadení – nič sa nespúšťalo.
