# Oponentúra návrhu „Zamknutý priečinok chráni aj svoje podpriečinky“: úplnosť a používateľ

Strom: `wt69/rel` (rel-0.69, fc9e04859). Cesty sú relatívne k `app/src/main/kotlin/org/fossify/gallery/`, ak nie je
uvedené inak. Všetko som zistil čítaním kódu a bajtkódu commons 6.1.6 (`diag/zamok-podpriecinky/commons-aar/cls`, javap).
Nič som nespúšťal a v strome som nič nemenil. Príklad: zamknutý je `A`, súbor je `A/B/x.jpg`.

## Verdikt

**Zadať po úpravách.** Pravidlo aj väčšina tabuľky sedí s kódom a s mapami vstupov. Po zmene však ostanú dve cesty,
ktorými sa dá zámok **obísť bez PIN-u** (F1, F2), a tri miesta, kde sa **náhľad** zo zamknutého stromu ukáže bez PIN-u
(F3, F4, F5). Návrh tvrdí, že tieto miesta pokrýva alebo že únik nevzniká. Používateľ so zamknutým nadradeným
priečinkom v režime „Zobraziť obsah všetkých priečinkov“ oznámenie nedostane nikdy (F6). Pri vstupe z widgetu, skratky
alebo predvoleného priečinka sa PIN pýta pri každom návrate a pri každej fotke (F7). Medzi rozhodnutiami chýba
„zabudnutý PIN rodiča“ (F8). Tabuľka povrchov je zo stromu pred E1a, hoci línia sa má začať až po nej (F9).

## Porovnanie tabuľky návrhu s manifestom a mapami vstupov

| Zdroj | Vstup | V návrhu | Poznámka |
|---|---|---|---|
| Manifest `MainActivity` PICK/GET_CONTENT (`AndroidManifest.xml:84-112`) | výber pre inú appku | r. 15 | pozri F20 (showAll) |
| Manifest `ViewPagerActivity` REVIEW (`:127-153`) | prehliadač zvonka | r. 7, 7b | OK |
| Manifest `PhotoActivity`/`VideoActivity` VIEW (`:274-312`) | prehliadač zvonka | r. 7 | **chýba** vetva `IS_FROM_GALLERY` → prehrávač (F16) |
| Manifest `EditActivity` EDIT/CROP (`:314-340`), `SetWallpaperActivity` ATTACH_DATA (`:342-360`) | cudzia appka odovzdá vlastný súbor | – | bez nálezu: cudzia appka súbor už má |
| Manifest `WidgetConfigureActivity`, `MyWidgetProvider` (`:362-400`) | widget | r. 16, 16a | predvolený výber bez PIN-u (F10), obnova widgetu (F14) |
| Manifest `PairingActivity`, joby, prijímače | – | r. 24 | bez nálezu |
| NavigationMap toolbar: fotoaparát, Zobraziť všetko, Sféra, Kôš, Nastavenia | | r. 4, 14, 27 | **dlaždica Kôš má náhľad** (F4) |
| NavigationMap Domov: hľadanie, Na upratanie, Spomienka, Ľudia, Dokumenty, Miesta, Obľúbené, riadok priečinka | | r. 3, 9–13 | OK |
| NavigationMap Priečinky: ťuk, Obľúbené, Kôš; Posledné; Preskúmať; X23 | | r. 1, 2, 8, 13, 14 | X23 pri výbere pre inú appku: F20 |
| FunctionMap „⋮ Vytvoriť nový priečinok“ (r. 9) | `FilePickerDialog` | **chýba** | F3 |
| FunctionMap S16–S24 (PC, Fotoaparát pre PC, Prepojený telefón, zálohy) | | r. 22–26 | OK (predok) |
| FunctionMap S29a/S30a/b (export obľúbených, nastavení) | | 13a, „mimo línie“ | OK |
| `Destinations.kt` (Ľudia, osoba, Dokumenty, Miesta, Spomienky, Špeciálne, hľadanie, Podobné, Sféra, Fotoaparát pre PC, Prepojený telefón, Nastavenia) | | r. 6b, 9–12, 22–24 | OK |
| `activities/main/MainTab.kt` (Fotky · Priečinky · Hľadať · Viac) | karty E1a | **chýba** | F9 |

## Povrchy, ktoré mapy nespomínajú alebo ich nechali „neoverené“ (prešiel som ich sám)

1. **Uzamknúť priečinok na dlaždici chránenej predkom.** `DirectoryAdapter.kt:184` (viditeľnosť presne), `:503-525`
   (`SecurityDialog(activity, "", SHOW_ALL_TABS)` nastaví nové heslo bez overenia). → F1.
2. **Premenovanie nezamknutého predka.** `DirectoryAdapter.kt:309-339`: brána len na `sourcePath`, `RenameItemDialog`
   premenuje celý priečinok aj s podpriečinkami, kľúče `protected_folder_*_<cesta>` ostanú na starej ceste. → F2.
3. **Commons `FilePickerDialog`** („Iný priečinok“ v `PickDirectoryDialog.kt:199-215`, „⋮ Vytvoriť nový priečinok“
   `MainActivity.kt:1894-1895` aj v režime všetkých priečinkov `MediaActivity.kt:375, 415`, zahrnuté/vylúčené/skryté
   priečinky `SimpleActivity.kt:148`, `HiddenFoldersActivity.kt:70`, `ExcludedFoldersActivity.kt:71`, `SaveAsDialog.kt:59`,
   `ResizeWithPathDialog.kt:32`, `ExportFavoritesDialog.kt:33`). → F3.
4. **Dlaždica Kôš v mriežke.** `MainActivity.kt:2133-2148, 2190-2218`, `MediaFetcher.kt:312`, `Context.kt:1096-1107`,
   `Context.kt:1251-1261`. → F4.
5. **Skratka fotky na ploche.** `MediaAdapter.kt:512-534`, `ViewPagerActivity.kt:1007-1031` (`getShortcutImage(path, …)`
   = náhľad samotnej fotky). → F5.
6. **Vstup do appky v trvalom režime „Zobraziť obsah všetkých priečinkov“.** `MainActivity.kt:1608-1609` →
   `showAllMedia` `:1666-1679` (`finish()`), `gotDirectories` sa nezavolá. → F6.
7. **Album otvorený z widgetu, skratky alebo predvoleného priečinka.** `MediaActivity.kt:282-292` (brána v každom
   `onResume`), `:1093-1103` (`SKIP_AUTHENTICATION = shouldSkipAuthentication()` = false) → `ViewPagerActivity.kt:538-547`.
   → F7.
8. **Widget – vzhľad a obnova** („neoverené“ v návrhu Z15). `res/layout/widget.xml:14-24`: `widget_imageview` má len
   `tools:src`, bez bitmapy ostane prázdne pole s pozadím a názvom (**overené**). `MyWidgetProvider.kt:48`
   `?: return@forEach`, obnova len z `MainActivity.kt:371` a `MediaActivity.kt:213`. → F14.
9. **`PhotoVideoActivity` s `IS_FROM_GALLERY` z cudzieho intentu.** `PhotoVideoActivity.kt:188-191` →
   `launchGesturePlayer` `:272-292` → `VideoPlayerActivity` bez brány. → F16.
10. **Nastavenie widgetu – predvolený priečinok.** `WidgetConfigureActivity.kt:67-73`: prvý priečinok z cache je
    vybraný bez PIN-u a dá sa rovno uložiť. → F10.

## Nálezy

### P1 – únik súkromia alebo obídenie zámku

**F1 – „Uzamknúť priečinok“ na podpriečinku zamknutého priečinka obíde PIN rodiča.** *(overené v kóde)*
- Kde: návrh P3, D13, Z20, tab. 3.3 (`cab_lock` ostáva presne); `DirectoryAdapter.kt:184`, `:503-525`.
- Scenár: `A` je zamknutý PIN-om majiteľa. Iná osoba podrží dlaždicu `A/B`, ktorá má po zmene ikonu zámku. Menu ponúkne
  „Uzamknúť priečinok“, lebo `A/B` vlastný kľúč nemá. `lockFolder` otvorí `SecurityDialog` s prázdnym hashom a uloží nový
  zámok `A/B` s PIN-om útočníka. Podľa P3 platí „najbližší zámok“, takže ťuk na `A/B` už pýta PIN útočníka a obsah sa
  otvorí. Majiteľ zároveň stratí prístup k `A/B` svojím PIN-om.
- Oprava: pred `SecurityDialog` v `lockFolder` prejsť `handleLockedTreeOpening(path)` pre každú vybranú cestu, ktorú
  `FolderLocks` vidí ako zamknutú predkom (PIN predka). Inak `cab_lock` na takej dlaždici skryť. Do 6.2 pridať dymový
  test „zamknutie podpriečinka pýta PIN rodiča“.

**F2 – Premenovanie nezamknutého predka zruší zámok celého podstromu bez PIN-u.** *(overené v kóde)*
- Kde: návrh kap. 7 (N5 „mimo línie“), Z7 `:319`; `DirectoryAdapter.kt:309-339`, `:342` (viac priečinkov).
- Scenár: zamknutý je `Pictures/Súkromné`, `Pictures` zamknutý nie je a má dlaždicu (vlastné fotky alebo virtuálny
  rodič). Premenovanie `Pictures` → `Pictures2` nepýta PIN (brána kontroluje len `sourcePath` a jeho predkov, Z7).
  Kľúč `protected_folder_type_…/Pictures/Súkromné` ostane na neexistujúcej ceste. `Pictures2/Súkromné` je potom voľný
  v mriežke, na karte Fotky, v hľadaní, na PC aj pri spracovaní.
- Mapa-kod N5 to spomína („to isté pri premenovaní rodiča“), návrh však vylúčil len premenovanie samotného `A`.
  Toto je obídenie, nie strata zámku majiteľom.
- Oprava: v tejto línii pridať do `FolderLocks` funkciu `lockedDescendantsOf(folder)` a premenovanie (jedno aj viac)
  pustiť len po PIN-e každého zamknutého potomka. Najjednoduchšie je premenovanie priečinka so zamknutým potomkom
  odmietnuť s vysvetlením. Prenos kľúča (N5) môže ostať na neskôr.

**F3 – `FilePickerDialog` ukáže zamknutý priečinok aj podpriečinok s náhľadmi bez PIN-u.**
*(overené v kóde appky a v bajtkóde commons. Na zariadení neoverené.)*
- Kde: návrh r. 18 a 20 („ide až po bráne – cieľ aj Iný priečinok“), Z6; `PickDirectoryDialog.kt:199-215`.
  Ďalšie vstupy: `MainActivity.kt:1894-1895` (⋮ Vytvoriť nový priečinok, FunctionMap r. 9), `MediaActivity.kt:415`,
  `SimpleActivity.kt:148` a vstupy z bodu 3 vyššie.
- Bajtkód commons: `FilePickerDialog.getRegularItems` pridá do zoznamu aj súbory bez ohľadu na `pickFile`, ten mení
  len titulok, `verifyPath` a ťuk. `FilepickerItemsAdapter` načítava pre súbor náhľad cez `Glide…load(path).into(…)`.
  Pri obale albumu je `pickFile = true` (`PickDirectoryDialog.kt:203`).
- Scenár: ⋮ Vytvoriť nový priečinok → prejsť do `A/B` (aj do `A`) → zoznam súborov s náhľadmi fotiek bez akéhokoľvek
  PIN-u. Brána Z6 príde až po výbere. `config.lastCopyPath` (`:209`) navyše otvorí výber priamo v poslednom cieli.
- Týka sa to aj samotného `A` už dnes, ale návrh tvrdí, že povrch pokrýva.
- Oprava: commons sa meniť nesmie. Treba rozhodnutie D14: (a) „Iný priečinok“ a „Vytvoriť nový priečinok“ skryť,
  kým existuje akýkoľvek zámok; (b) vlastný jednoduchý výber priečinka bez súborov a náhľadov (bez novej knižnice);
  (c) pred otvorením výberu pýtať PIN všetkých zámkov. Odporúčam (b), dovtedy (a).

**F4 – Dlaždica Kôš ukáže náhľad poslednej fotky zmazanej zo zamknutého stromu.** *(overené v kóde)*
- Kde: návrh 2b a Z12 (strážca `locks.lockOfFile(dir.tmb)`), D3; `MainActivity.kt:2133-2148` (dlaždica Kôš),
  `:2190-2218` (`createDirectoryFromMedia` z `getFilesFrom(RECYCLE_BIN)`), `Context.kt:1102-1104` (cesta = `recycleBinPath`
  + pôvodná cesta), `Context.kt:1259-1261` (`tmb` = prvá fotka).
- Scenár: používateľ zmaže fotku v `A/B` (po PIN-e). Dlaždica Kôš v mriežke Priečinkov potom bez PIN-u ukazuje jej
  náhľad. Strážca 2b ho nechytí, lebo `tmb` je `/data/…/files/.trash/storage/emulated/0/A/B/x.jpg`, nie cesta pod `A`.
  D3 rieši len obsah Koša, nie jeho dlaždicu. P5 („každá dlaždica, ktorej náhľad pochádza zo zamknutého stromu“) tu
  neplatí.
- Oprava: strážca náhľadu má pre cestu v `recycleBinPath` posudzovať pôvodnú cestu (`removePrefix(recycleBinPath)`,
  ako `PcDeleter.kt:196`). Patrí to do kroku 2 bez ohľadu na D3.

### P2 – chyba alebo podstatná medzera

**F5 – Skratky fotiek majú ako ikonu náhľad fotky. D7 rieši len skratky priečinkov.** *(overené v kóde)*
- Kde: návrh D7, Z14 (len `DirectoryAdapter.kt:633-634`); `MediaAdapter.kt:512-534`, `ViewPagerActivity.kt:1007-1031`.
- Scenár: po PIN-e priečinka `A` si používateľ vytvorí skratku fotky `A/B/x.jpg`. Ikona na ploche je zmenšená fotka.
  Pri skratke priečinka by podľa D7 bola všeobecná ikona. Tá istá vec sa tak na dvoch miestach správa inak.
- Oprava: rozšíriť D7(b) a Z14 na obe miesta: pre súbor zo zamknutého stromu `getShortcutImage` nevolať.

**F6 – V trvalom režime „Zobraziť obsah všetkých priečinkov“ oznámenie D6 nepríde nikdy.** *(overené v kóde)*
- Kde: návrh D6, Z19 (oznámenie po `gotDirectories`); `MainActivity.kt:1608-1609`, `:1666-1679`.
- Scenár: Lukáš má zamknutý `DCIM` a zapnutý režim všetkých priečinkov. Po aktualizácii zmiznú z mriežky všetky fotky
  `DCIM/Camera`, lebo Z10 a Z11 ich odfiltrujú. `MainActivity` sa však hneď zavrie (`finish`) a `gotDirectories` sa
  nezavolá, takže oznámenie neuvidí. Pre neho je to najväčšia viditeľná zmena („zmizol fotoaparát“).
- Oprava: výpočet `protectedOnlyByParent` presunúť do spoločnej funkcie a volať ju aj v `MediaActivity` pri `mPath == ""`.
  Ako zdroj stačí `getCachedDirectories`, poradie zoznamu je jedno. Text doplniť o „v režime všetkých priečinkov
  sa neukážu“.

**F7 – Pri vstupe z widgetu, skratky a predvoleného priečinka sa PIN pýta pri každom návrate a pri každej fotke.**
*(overené v kóde)*
- Kde: návrh P4 („PIN platí pre jedno otvorenie a reťaz obrazoviek“), Z3 („riziko malé“); `MediaActivity.kt:282-292`,
  `:1093-1103`, `ViewPagerActivity.kt:538-547`.
- Scenár: Lukáš má predvolený priečinok `DCIM/Camera` a zamknutý `DCIM`. Po zmene appka pýta PIN pri štarte. Potom ho
  pýta pri každej otvorenej fotke, lebo `openInViewPager` pošle `SKIP = false`, a znova pri každom návrate do albumu,
  lebo brána je v `onResume` a pri inom ako náhodnom zoradení sa vykoná vždy. Z mriežky sa to nedeje (tam ide `SKIP = true`).
  P4 teda pre tieto vstupy neplatí. Týka sa to aj `A` už dnes, ale línia to rozšíri na celé podstromy.
- Oprava: po úspešnej bráne v `MediaActivity.onResume` si zapamätať odomknutie pre túto inštanciu (pole, nie extra
  z intentu, kvôli D9) a posielať ho ďalej ako pri ťuku z mriežky. Do D6 a P4 doplniť pravdivý popis.

**F8 – Chýba rozhodnutie „používateľ nepozná PIN nadradeného priečinka“.** *(overené v kóde appky)*
- Kde: návrh D6, kap. 5 „Používateľ so zamknutým DCIM“; `DirectoryAdapter.kt:527-544` (zámok sa dá zrušiť len
  `SecurityDialog` s hashom), `removeFolderProtection` nikde inde.
- Scenár: Lukáš zamkol `DCIM` dávno a PIN zabudol, alebo zámok nastavil niekto iný. Dnes `DCIM/Camera` voľne otvára.
  Po aktualizácii sa k fotoaparátu v appke nedostane vôbec: na karte Fotky, v hľadaní a v Ľuďoch nie je už dnes,
  a mriežka chce PIN. V appke nie je cesta späť, ostáva len zmazať dáta appky. To je strata prístupu k fotkám,
  ktoré mal doteraz dostupné.
- Oprava: doplniť rozhodnutie pre vedúceho. Možnosti: (a) prijať riziko; (b) v oznámení D6 ponúknuť „Overiť PIN teraz“
  s rozumným vysvetlením, čo robiť pri zabudnutom PIN-e; (c) prechodné obdobie: pre zámky vzniknuté pred aktualizáciou
  podstrom chrániť až po prvom úspešnom overení PIN-u rodiča (nový stav, preto len ak to vedúci chce).

**F9 – Tabuľka povrchov je zo stromu pred E1a, línia sa však má začať až po nej.** *(čiastočne overené: `MainTab.kt`
sa v UI nepoužíva, nové karty v strome nie sú)*
- Kde: návrh kap. 2, kap. 5 „Súbeh s líniami 0.69“, Z2 a Z19 (čísla riadkov `MainActivity`).
- Scenár: E1a prinesie karty Fotky · Priečinky · Hľadať · Viac (`activities/main/MainTab.kt:10-14`) a Zbierky. Ak nová
  karta Fotky alebo Zbierky ukazuje priečinky, albumy alebo náhľady inou cestou ako `Visibility`, `getCachedMedia("")`
  alebo `DirectoryAdapter`, tabuľka ju nepokrýva. Riadok 3 (Domov) môže zaniknúť.
- Oprava: pred zadaním znovu prejsť tabuľku na strome 0.69.0 a pridať riadky pre nové karty. Do zadania dať pravidlo:
  každý nový povrch s fotkou, náhľadom alebo počtom ide cez `FolderLocks` alebo `Visibility`.

**F10 – D7(a) a D3(a) sú položené ako rovnocenné voľby, hoci ponechávajú známe porušenie železného pravidla.**
*(overené v kóde)*
- Kde: návrh D3, D7; `WidgetConfigureActivity.kt:67-73`, `MyWidgetProvider.kt:48-74`.
- Scenár: pri D7(a) sa náhľad `A/B` aj `A` dostane na plochu **úplne bez PIN-u**. Nastavenie widgetu predvyberie prvý
  priečinok z cache bez brány a dá sa hneď uložiť. Návrh r. 16 tvrdí „výber pýta PIN“, to platí len pri ručnom výbere
  cez `PickDirectoryDialog`.
- Oprava: pri D3(a) a D7(a) výslovne napísať „ponechá únik náhľadu“. D7(b) brať ako súčasť pravidla, nie ako voľbu.
  Úvodný výber vo widgete pre zamknutý strom vynechať (prvý nezamknutý priečinok).

### P3 – drobnosti

**F11 – Texty nepoužívajú pojmy, ktoré appka ukazuje.** *(overené)*
- Commons ponúka typy **Vzor, PIN, Odtlačok** (`PROTECTION_PATTERN/PIN/FINGERPRINT`, `values-sk`: „Vzor“, „PIN“,
  „Odtlačok“). Heslo pre zámok priečinka neexistuje.
- Návrh v D4, D6 a v pravidle píše „PIN, heslo alebo odtlačok“. Menu hovorí „Uzamknúť priečinok“ a „Odomknúť priečinok“,
  návrh používa „Zamknúť?“ a tlačidlo „Zamknúť“. D6 radí „zruš zámok na %1$s“ namiesto pomenovania položky menu.
- Oprava: „vzor, PIN alebo odtlačok“ (alebo „ten istý zámok“). Tlačidlo „Uzamknúť“. V D6: „odomkni priečinok %1$s
  (podrž ho a zvoľ Odomknúť priečinok)“.

**F12 – Oznámenie D6 nie je celkom pravdivé a je dlhé.** *(overené)*
- „Na karte Fotky, v hľadaní ani v Ľuďoch tieto fotky nebolo vidno už doteraz“ neplatí úplne. Úvodná mriežka hľadania
  ich ukazovala (`SearchActivity.kt:347-361`) a v režime všetkých priečinkov boli tiež.
- Zdôvodnenie D6 „mení sa len mriežka Priečinkov“ neplatí. Mení sa aj režim všetkých priečinkov, výber pre inú appku,
  widget, skratky, Domov a výber priečinka.
- Text má štyri vety a približne 60 slov.
- Oprava: dve vety, napríklad „Zámok priečinka %1$s odteraz chráni aj jeho podpriečinky (%2$s). Pri ich otvorení sa
  appka spýta na ten istý zámok.“ a tlačidlo „Rozumiem“.

**F13 – Text D5 sľubuje viac, ako sa stane.** *(overené podľa P3 návrhu)*
- „odomkne sa %1$s aj všetky jeho podpriečinky“ neplatí pre podpriečinky s vlastným zámkom.
- Oprava: „…aj jeho podpriečinky, ktoré nemajú vlastný zámok“.

**F14 – Widget po zamknutí ukazuje starý náhľad až do ďalšieho spustenia appky.** *(overené)*
- `updateWidgets()` sa volá len z `MainActivity.kt:371` a `MediaActivity.kt:213`. `lockFolder` (`DirectoryAdapter.kt:513-524`)
  widget neobnoví. Ak implementácia pri zamknutom strome urobí `return@forEach` ako dnes pri chýbajúcom náhľade
  (`MyWidgetProvider.kt:48`), `updateAppWidget` sa nezavolá a starý obrázok ostane natrvalo.
- Oprava: pri zamknutom strome `updateAppWidget` zavolať bez bitmapy. Po `lockFolder` a `unlockFolder` zavolať
  `updateWidgets()`. Vzhľad bez bitmapy je overený (`res/layout/widget.xml:14-24`): pozadie a názov.

**F15 – Strážca náhľadu (Z13) musí obrázok vyčistiť, nie len nenačítať.** *(overené)*
- `DirectoryAdapter.kt:875-909`: pri zamknutej dlaždici obrázok prekryje `dir_lock` (rovnaký rozmer ako náhľad,
  `directory_item_grid_square.xml:17-27`). Pri nezamknutej dlaždici s náhľadom zo zamknutého stromu (2b) prekrytie nie
  je. Recyklovaný `ViewHolder` by tak ukázal obrázok, ktorý v ňom ostal z predchádzajúcej dlaždice.
- Oprava: `Glide.clear(dirThumbnail)` alebo `setImageDrawable(null)` pred ponechaním podkladu.

**F16 – `IS_FROM_GALLERY` z cudzieho VIEW intentu spustí prehrávač bez brány.** *(overené v kóde, zneužiteľnosť
neoverená)*
- `PhotoVideoActivity.kt:188-191` → `launchGesturePlayer` `:272-292` → `VideoPlayerActivity`. `PhotoActivity` a
  `VideoActivity` sú exportované (`AndroidManifest.xml:274-312`).
- Oprava: doplniť do D9 ako druhého príjemcu. Pri jednorazovej značke v pamäti procesu ho riešiť rovnako.

**F17 – Odomknúť pri výbere viacerých dlaždíc berie typ a hash z prvej vybranej.** *(overené)*
- `DirectoryAdapter.kt:529-531`. Pri D5(b) a zmesi dlaždíc (presne zamknutá a zamknutá predkom) dostane `SecurityDialog`
  typ -1 alebo zlý hash.
- Oprava: D5(b) povoliť len pre jednu dlaždicu, alebo kľúč predka určiť cez `FolderLocks` pre každú vybranú dlaždicu.

**F18 – Oznámenie D6 sa počíta až po dlhej slučke `gotDirectories`.** *(overené)*
- Z19 ho viaže na `:2403-2406`. Slučka `:2172-2300` môže trvať dlho a pri `mShouldStopFetching` skončí `return` skôr
  (`:2174-2175`).
- Oprava: počítať z `newDirs` na začiatku `gotDirectories` (cache) alebo zo spoločnej funkcie podľa F6.

**F19 – „Skús to znova“ v `lock_tree_cant_verify` je zavádzajúce.** *(overené podľa návrhu 3.1)*
- Kľúč bez hashu je trvalý stav, opakovanie nepomôže.
- Oprava: „Zámok priečinka %1$s sa nedá overiť, priečinok preto ostáva zamknutý.“

**F20 – Pri výbere pre inú appku v režime všetkých priečinkov sa fotka z `A/B` nedá vybrať.** *(overené)*
- `MediaActivity.kt:722-727`: „Zobraziť priečinky“ spustí novú `MainActivity` bez výberu a zavrie výber.
- Po zmene `A/B` z režimu všetkých priečinkov vypadne a k `A/B` sa vo výbere nedá dostať. Dnes rovnako pre `A`.
- Oprava: zapísať do r. 15 ako známe obmedzenie. Prípadne v režime výberu prepnúť na priečinky bez `finish` a so
  zachovaním intentu (samostatná drobnosť).

## Otvorené rozhodnutia: posúdenie (f)

- D1, D2, D4, D8, D12, D13 sú položené zrozumiteľne a dajú sa rozhodnúť.
- D3, D7: doplniť, že možnosť (a) ponecháva únik náhľadu (F10). D3 doplniť o dlaždicu Koša (F4). D7 rozšíriť
  o skratky fotiek (F5).
- D5: doplniť správanie pri výbere viacerých dlaždíc (F17) a opraviť text (F13).
- D6: doplniť režim všetkých priečinkov (F6), opraviť zdôvodnenie a text (F12) a doplniť F8.
- D9: doplniť `IS_FROM_GALLERY` (F16).
- **Chýbajú:**
  - D14 „výber súborov a priečinkov z commons“ (F3);
  - D15 „zamknutie podpriečinka pod zamknutým predkom“ (F1, brána alebo skrytie);
  - D16 „premenovanie priečinka so zamknutým potomkom“ (F2);
  - D17 „zabudnutý PIN rodiča po aktualizácii“ (F8);
  - D18 „opakovaný PIN pri vstupe z widgetu, skratky a predvoleného priečinka“ (F7).

## Čo som neoveril

- Správanie na zariadení. Ako `FilePickerDialog` vyzerá v praxi, mám len z bajtkódu commons (F3).
- Či Android po aktualizácii balíka sám zavolá `onUpdate` widgetu.
- Praktickú zneužiteľnosť `skip_authentication` a `IS_FROM_GALLERY` z cudzej appky.
- Povrchy E1a, ktoré v strome fc9e04859 ešte nie sú (F9).
