# Tváre a zamknuté / vylúčené priečinky – mapa viditeľnosti (mimo piatich úloh N2)

Strom: vetva rel-0.69 @ fc9e04859. Cesty sú relatívne k `app/src/main/kotlin/org/fossify/gallery`.
Odkaz = súbor + funkcia, číslo riadku je len pomôcka. Všetko je z čítania kódu.
Na telefóne sa nič neskúšalo.
Päť úloh N2 (FaceRelinker, RelinkData, RefreshFaces, FaceReembedV2, FaceMetaBackfill) tu opisujem len tam,
kde sa ich výsledok dotýka iných ciest.

## 0. Zhrnutie

- Rozsah spracovania (`IndexScope.allows`) a zobrazenie (`FaceVisibility.isVisible`) používajú jeden spoločný
  filter `helpers/VisibilityRules`. Zamknutý priečinok skryje aj všetky podpriečinky.
- Pri tvárach sa NIČ nemaže. `keepAllowed` sa volá len pre clip, geo, ocr, qr a phash. Nikdy pre faces.db,
  people.db, extras.db, family.db.
- Obrazovky osôb filtrujú až pri zobrazení. Výpočet osôb a návrhov (`faces/PeopleIndex.build`) filter nemá.
  Tváre zo zamknutých priečinkov preto ovplyvňujú model návrhov a automatiky.
- Výrez tváre sa vždy kreslí zo súboru fotky (`FaceCropLoader`). Uložené výrezy neexistujú. Všetci
  volajúci mu dávajú len tváre, ktoré prešli `FaceVisibility`.
- Nové nálezy mimo N2 (podrobne v časti 7):
  - T1 `family/FamilySync.prepareFaceKeys` číta súbory všetkých fotiek s tvárami bez kontroly rozsahu.
  - T2 `family/FamilyFaces.findFace` páruje prijaté tváre aj so zamknutými fotkami (presná zhoda kľúča).
  - T3 Mená osôb, ktoré sú v Ľuďoch kvôli zámku skryté, sa ukážu v siedmich iných zoznamoch a v zálohách.
  - T4 Počty tvárí v Nastaveniach a čitateľ percent tvárí v stave spracovania rátajú aj zamknuté.

## 1. IndexScope a FaceVisibility

### 1.1 Spoločný filter `helpers/VisibilityRules` (obal `helpers/Visibility`)

- `isLocked` / `lockedFolderOf`: priečinok fotky alebo jeho predok je zamknutý. Porovnáva sa normalizovane
  (malé písmená, `/sdcard` = `/storage/emulated/0`). Navyše presná kontrola `config.isFolderProtected`.
- `allows` (= `allowsFolder`): nie zamknutý, nie presne vylúčený; zahrnutý priečinok alebo jeho predok áno;
  vylúčený predok nie. Skrytie (`.nomedia`, bodka) sa tu NErieši.
- `isVisible`: `allows` + skrytie (bodka v mene súboru/priečinka, `.nomedia` u seba alebo predka),
  okrem zapnutého „zobraziť skryté" (`showHiddenMedia` alebo `temporarilyShowHidden`).
- Pri chybe čítania nastavení: `isVisible` = false, `allows` = false, `isLocked` = true (súkromie má prednosť).
- Zamknuté priečinky sa čítajú zo SharedPreferences (`Visibility.lockedFolders`, kľúče
  `protected_folder_type_<cesta>`). Nastavenia sa čítajú raz pri vytvorení inštancie.

### 1.2 `faces/IndexScope`

- `allows(path)` = `Visibility.allows`. Teda zamknuté + vylúčené, bez skrytých.
- `keepAllowed(indexed, delete)` zmaže riadky ciest mimo rozsahu a vráti zvyšok. Volá sa LEN tu:
  - `clip/ClipIndexer` (~r. 71, `ClipDao.deletePaths`),
  - `faces/GeoIndexer` (~r. 38), `faces/OcrIndexer` (~r. 67), `faces/QrIndexer` (~r. 51),
    `faces/PhashIndexer` (~r. 53).
- NEvolá sa pre faces.db (ani `indexed_photos`), people.db, extras.db, family.db. Komentár v `IndexScope`
  to hovorí výslovne: „Tváre sa takto NIKDY nemažú."
- `FaceIndexer.start` (~r. 81) volá len `scope.allows` pri výbere kandidátov. Fotky už spracované
  (`getProcessedPaths`) sa preskočia ešte pred filtrom; ich tváre a značky ostanú.
- Ďalšie volania `allows` (nie mazanie): `FamilyFaces.refFor` a alias v `findFace`, `AnchorOutbox.pick`,
  `BundleBuilder.isAllowed`, `BundleApplier` (~r. 59), `LocalPhotoFinder`, `FamilyRecorder.hasAllowedFace`,
  `MediaServer.collect`, `PcDeleter`, `CompareRepository`, `IndexStatus.allowedPhotos`, `PendingCounter`,
  `MapActivity.visibleOnly`, `OcrIndexer` (~r. 234).
- Kedy: nová inštancia pri každom behu indexera alebo pri každom volaní služby. Nič nebeží trvalo.

### 1.3 `faces/FaceVisibility`

- `isVisible(path)` = `Visibility.isVisible(path) && File(path).exists()`. `SecurityException` = neukázať.
  Výsledok sa pamätá per cesta počas života inštancie (`byPath`). `forget` volá len `PersonActivity`
  po zmazaní / premenovaní.
- `filterFaces` – filtruje zoznam tvárí. `isLocked` – rovnaká podmienka ako zámok v `IndexScope`.
- `filterPersons` → `PersonGrouper.visiblePerson` pre každú osobu:
  - všetky tváre viditeľné → osoba bez zmeny;
  - časť viditeľná → len viditeľné tváre, `manualFaceIds` a `familyFaceIds` zúžené na ne;
  - žiadna viditeľná a aspoň jedna je zamknutá → osoba sa NEukáže (`null`);
  - žiadna viditeľná, žiadna zamknutá (zmazané, vylúčené, skryté) → osoba ostane sivo, `photosMissing`,
    bez tvárí;
  - osoba bez tvárí (napr. len vzory z Picasy) → bez zmeny.
- Nič nemaže, nič nezapisuje. Volať len z pozadia (siaha na disk).
- Kto ju používa (instancia per obrazovka, `by lazy` alebo lokálne):
  `PeopleActivity.buildItems`, `PersonActivity.loadFaces` / `loadUncertain` / `refreshPerson`,
  `FaceTaggingActivity.loadUnlabeled` / `computeCandidates`, `DecideFacesDialog.findQuestion`,
  `PeopleSearchActivity.loadIndex` (nová inštancia pri každom načítaní) a `runSearch`.
- Mimo obrazoviek osôb sa používa priamo `helpers/Visibility`: `SmartSearch.search`, `MapActivity.loadPoints`.

## 2. Čo sa stane pri ZAMKNUTÍ a ODOMKNUTÍ priečinka

### 2.1 Zamknutie – v databázach

| Údaj | Čo sa stane | Kde |
|---|---|---|
| faces.db `faces` (rámčeky, odtlačky) | ostane | nikto ich podľa rozsahu nemaže; jediné mazanie tvárí je `FaceDao.deleteUnreferencedDuplicates` v `FaceRelinker` |
| faces.db `indexed_photos` | ostane | `deleteIndexedPhoto` volá len `FaceRelinker` (presun) |
| people.db (osoby, priradenia, cannot_links, vzory) | ostane | nikto nefiltruje podľa zámku |
| extras.db (ignorované tváre, skupiny) | ostane | – |
| family.db `content_keys` | ostane, môže aj PRIBÚDAŤ | `FamilySync.prepareFaceKeys` (T1) a úlohy N2 počítajú kľúče aj pre zamknuté |
| clip/geo/ocr/qr/phash | zmaže sa pri ďalšom behu indexera | `IndexScope.keepAllowed` |

### 2.2 Zamknutie – v UI (keď sa obrazovka načíta nanovo)

| Miesto | Skryté? | Ako |
|---|---|---|
| Ľudia – zoznam, počet tvárí, titulná tvár | áno | `PeopleActivity.buildItems` → `filterPersons`; `Person.cover` a `faceCount` sa rátajú z filtrovaných tvárí |
| Ľudia – osoba so všetkými tvárami v zámku | celá skrytá | `PersonGrouper.visiblePerson` vráti `null` |
| Osoba – mriežka tvárí aj fotiek | áno | `PersonActivity.loadFaces`, `refreshPerson` → `filterFaces` |
| Osoba – sekcia „Potvrď" (neisté) | áno | `PersonActivity.loadUncertain` |
| Označiť osoby / Návrhy | áno | `FaceTaggingActivity.loadUnlabeled`, `computeCandidates` (filter až po zoradení) |
| „Pomôž mi rozhodnúť" – tvár | áno | `DecideFacesDialog.findQuestion` filtruje tvár |
| „Pomôž mi rozhodnúť" – mená v otázke a banner „pletú sa" | NIE | mená z nefiltrovaného `PeopleIndex` (T3) |
| Hľadanie osôb (`PeopleSearchActivity`) | áno | `runSearch` → `vis.isVisible` na výsledné cesty |
| Hlavné hľadanie podľa mena (`SmartSearch`) | áno | `search` → `allowed` (Visibility) na všetky cesty |
| Mapa – filter podľa osoby | body áno | `loadPoints` (Visibility) + `visibleOnly` (IndexScope) |
| Mapa – zoznam mien vo filtri | NIE | `MapActivity.showFilterDialog` berie `getPersons()` (T3) |
| Prehliadač – info „osoby na fotke" | netýka sa | ukazuje len otvorenú fotku (`ViewPagerActivity.showPhotoInfo`) |
| Zlúčenie – zoznam cieľových osôb | NIE | `PeopleActivity.mergePersons` → `getPersons()` (T3) |
| Vrátiť zlúčenie – zoznam | NIE | `PeopleActivity.showUndoMerge` – mená z merge_log a people.db (T3) |
| Presunúť tváre k osobe | NIE (mená) | `PersonActivity.moveFaces` → `getPersons()` (T3) |
| Priradiť k osobe (Označiť osoby) | NIE (mená) | `FaceTaggingActivity.assignSelectedToPicked` → `getPersons()` (T3) |
| Domov / Preskúmať – počet osôb | NIE | `MainActivity.refreshExploreCounts` ráta pomenované osoby z people.db (T3) |
| Nastavenia – „N tvárí na M fotkách" | NIE | `SettingsActivity.updateFaceIndexingSummary` → `getFaceCount`, `getPhotosWithFacesCount` (T4) |
| Stav spracovania – tváre X z N | čitateľ NIE | `IndexStatus` (~r. 88): `getProcessedCount` vs. `allowedPhotos` (orezané `clamp`) (T4) |
| Návrhy na zlúčenie osôb podľa podobnosti | – | taká funkcia sa v kóde nenašla (grep); rodinné návrhy (`FamilyProposals`) sú podľa mena |
| Zhlukovanie / automatika / model návrhov | NIE | `PeopleIndex.build` (časť 4) |

Pozor na pamäť `FaceVisibility`: výsledok sa pamätá per cesta počas života obrazovky. `PersonActivity` a
`PeopleActivity` majú jednu inštanciu (`by lazy`). Ak by sa priečinok zamkol, kým obrazovka žije v pozadí,
`refreshPerson` po návrate použije starý výsledok. Či sa to dá v appke naozaj dosiahnuť: **neoverené**.

### 2.3 Odomknutie (zámok zrušený)

- Tváre a osoby sa ukážu hneď pri ďalšom načítaní obrazovky. Netreba nič prepočítať, lebo `PeopleIndex`
  zámok nepozná a DB sa nemenili.
- Fotky, ktoré boli spracované pred zamknutím, sa nespracúvajú znova (značka v `indexed_photos` ostala).
- Fotky pridané do priečinka počas zámku spracuje až najbližší beh `FaceIndexer` (už prejdú `allows`).
- Clip/geo/ocr/qr/phash sa spracujú znova (ich riadky zmazal `keepAllowed`).
- Počas zámku mohli úlohy N2 a T1 meniť faces.db / family.db aj pre tieto fotky (napr. preklopenie cesty,
  nové odtlačky, kľúče). To je stav, ktorý sa po odomknutí ukáže.

### 2.4 Dočasné odomknutie PIN-om v prehliadači

- `FaceVisibility` nevie o odomknutí v rámci sedenia. Zamknutá fotka je pre ňu stále neviditeľná.
- Dôsledok z kódu: „Označiť tváre" na jednej fotke (`FaceTaggingActivity.loadUnlabeled` s `mediaPathFilter`,
  vstup z `ViewPagerActivity` ~r. 1940) na zamknutej fotke ukáže prázdny zoznam. Na telefóne **neoverené**.
- Info panel prehliadača (`showPhotoInfo`) mená ukáže, lebo ide cez `PeopleIndex.personsOnPhoto` bez filtra.
  Fotku však používateľ už otvoril (po PIN-e), takže to nie je únik.

## 3. Miesta, kde sa v súvislosti s tvárami číta SÚBOR fotky

| Miesto (súbor.funkcia) | Čo číta | Odkiaľ berie tváre / cesty | Filter |
|---|---|---|---|
| `faces/FaceCropLoader.load` → `decodeCrop` / `decodeCropRegion` | EXIF, hlavička, región alebo celá fotka (max 1024) | od volajúceho | vo vnútri žiadny; spolieha sa na volajúceho |
| `faces/FaceContextLoader.load` | celá fotka (upright) + rámik | `FaceTagAdapter` | vo vnútri žiadny; zdroj je filtrovaný |
| `adapters/PeopleAdapter` – avatar osoby | `FaceCropLoader` na `person.cover` | `PeopleActivity.buildItems` | `FaceVisibility.filterPersons` |
| `adapters/PersonFacesAdapter` – mriežka osoby | `FaceCropLoader` | `PersonActivity.loadedFaces` | `filterFaces` |
| `PersonActivity.faceRow` – výber tváre pri „Nie je to táto osoba" | `FaceCropLoader` | `loadedFaces` (`notThisPersonForPaths`) | `filterFaces` |
| `adapters/FaceTagAdapter` – Označiť osoby / Návrhy | `FaceCropLoader` alebo `FaceContextLoader` | `loadUnlabeled`, `computeCandidates` | `FaceVisibility.isVisible` |
| `dialogs/DecideFacesDialog.show` | `FaceCropLoader` | `findQuestion` | `FaceVisibility.isVisible` (tvár áno, mená nie) |
| `PersonActivity.openPhoto` | prehliadač s `SKIP_AUTHENTICATION` | `photoPaths` z `loadedFaces` | `filterFaces` (bez filtra by to obišlo PIN) |
| `faces/FaceMediaMeta.load` | MediaStore, náhradne `File.lastModified` | `PeopleSearchActivity.loadIndex` dostane VŠETKY cesty z `photoPersons` | žiadny; číta len metadáta, nie obsah |
| `family/PeopleBackup.create` (ručná aj automatická záloha osôb) | hlavička + EXIF + kľúč obsahu (`FamilyFaces.refFor`) | priradenia, cannot_links, ignorované | `refFor` → `IndexScope.allows` PRED čítaním; vynechané sa rátajú do `omitted` |
| `family/AnchorOutbox.pick` (vzory do zálohy a rodiny) | nečíta súbor, len odtlačky | ručné priradenia | `IndexScope.allows` na cestu tváre |
| `safety/AutoBackup.run` → `writeDatabases` | nečíta fotky | kópie people.db, extras.db, family.db (`VACUUM INTO`) | ŽIADNY – celé DB vrátane mien, priradení a `content_keys` (cesty) |
| `family/BundleBuilder.build` (Prepojený telefón, balík k fotke) | súbor (kľúč obsahu), hlavička, EXIF, pHash ak chýba | cesta z fronty | `isAllowed` = `BundleRules.isSendablePath` (kôš, skryté) + `IndexScope.allows`; aj `FamilySend` (~r. 67) a `BundleHandler` (~r. 27) |
| `family/FamilyRecorder.facesAssigned` / `facesRejected` (operácie s tvárou) | hlavička + kľúč | vybrané tváre | `refFor` → `allows`; osoba sa zverejní len s povolenou tvárou (`hasAllowedFace`) |
| `family/BundleApplier` (príjem balíka) | súbor lokálnej kópie | cesta z príjmu | `scope.allows` (~r. 59) |
| `family/LocalPhotoFinder` | kľúč obsahu | nedávne fotky | `scope.allows` |
| `family/FamilySync.prepareFaceKeys` | prvých a posledných 64 kB KAŽDEJ fotky s tvárami | `FaceDao.getPathsWithFaces()` | ŽIADNY (T1) |
| `family/FamilyFaces.findFace` (príjem op-logu, obnova zálohy) | hlavička + EXIF (`readPhotoGeometry`), prípadne kľúč | `content_keys.pathsFor(kľúč)` | presné cesty BEZ filtra; aliasy s `allows` (T2) |
| `faces/FaceRotation` (otočenie fotky používateľom) | kľúč obsahu | otvorená fotka | netreba – akcia používateľa nad fotkou, ktorú vidí |
| `sync/MediaServer` (Server pre PC) | len položky z `collect` | MediaStore | `scope.allows`; osoby ani tváre server neposiela (grep `person`/`people` v `sync/` bez zhody) |
| `sync/ServerQuality` (skóre kvality s detekciou tvárí pre PC) | fotky | `index()` z `MediaServer` | rozsah ako `collect` (len id z indexu) |

`content_keys` (Prepojený telefón): riadok = cesta, veľkosť, mtime, kľúč (`family/FamilyEntities` ~r. 24).
Zapisuje ho každé `ContentKeyStore.keyFor`. Cesty zo zámku sa tam dostanú cez T1 a cez N2
(`RelinkData.precomputeKeys`, `FaceRelinker`). Z telefónu neodchádzajú v balíku (balík nesie len kľúč povolenej
fotky). Odchádzajú však v ZIP-e automatickej zálohy do `Documents/Galeria+/zalohy` (celá family.db).

## 4. Zhlukovanie a priraďovanie

- Jediný výpočet osôb pre UI je `faces/PeopleIndex.build`. Číta `FaceDao.getAllFaces()` – všetky tváre
  vrátane zamknutých a vylúčených. Komentár: „Viditeľnosť fotiek (FaceVisibility) tu nie je".
- `PersonGrouper.confirmedPersons` – osoby z priradení, so všetkými tvárami.
- `PersonGrouper.buildKnn` – prototypy = ručne potvrdené tváre osoby nad bránou kvality (`prototypeFaces`),
  plus vzory. Ručne potvrdená tvár zo zamknutého priečinka JE prototypom.
- `PersonGrouper.classify` – `pool` = všetky „dobré" tváre (`FaceFilter.isGood`). Automatika a neisté sa
  počítajú aj pre zamknuté tváre (v pamäti, do DB sa nezapisujú). `pickPerPhoto` pracuje per fotka.
- `FaceTaggingActivity.computeCandidates` – skóruje po stránkach všetky tváre (`getEmbeddedFacesPage`) modelom
  z `PeopleIndex`; filter viditeľnosti až na výsledok.
- `helpers/FaceAccuracy.compute` – vzorky = ručné tváre osôb zo snímky, teda aj zamknuté. Výsledok
  (najhoršia dvojica) ide do bannera `PeopleActivity.refreshConfusedBanner`.

Nepriame prejavy tváre zo zamknutého priečinka (z kódu, na telefóne **neoverené**):

| Prejav | Môže nastať? | Prečo |
|---|---|---|
| návrh / automatické zaradenie viditeľnej tváre | áno | prototyp a prah osoby (`KnnModel`) sa rátajú aj zo zamknutých ručných tvárí |
| „neisté" a „Pomôž mi rozhodnúť" | áno | `contested` a `uncertain` sa rátajú zo všetkých tvárí; zobrazená tvár je filtrovaná, mená nie |
| počet fotiek osoby v Ľuďoch a na karte | nie | `faceCount` / `photoPaths` z filtrovaných tvárí |
| titulná fotka osoby | nie | `Person.cover` = najlepšia z filtrovaných tvárí |
| osoba so všetkými tvárami v zámku | skrytá v Ľuďoch, meno áno inde | `visiblePerson` → `null`; mená v zoznamoch z časti 2.2 (T3) |
| banner „X a Y sa pletú" | áno | `FaceAccuracy` aj `decisionQueue` bez filtra; mená zo snímky bez filtra |
| „jedna osoba raz na fotke" | len v rámci zamknutej fotky | `pickPerPhoto` je per fotka; na viditeľné fotky nepôsobí |
| hľadanie podľa mena osoby, ktorá má len zamknuté fotky | výsledok prázdny | `SmartSearch.search`: `personPaths != null` → CLIP sa nespustí; prezradí len, že meno existuje |

## 5. Existujúce testy

Strážia:
- `test/.../helpers/VisibilityRulesTest` (14 testov): zamknuté a vylúčené nikde (`lockedAndExcludedFolders...`),
  zámok aj so „zobraziť skryté", zámok na podpriečinkoch, veľkosť písmen a aliasy, presná kontrola zlyhá
  na zamknuté, vylúčenie po celých častiach cesty, zahrnutý podpriečinok vylúčeného rodiča, zámok vyhráva
  nad zahrnutím, skryté, `.nomedia`, rozsah spracovania ignoruje skrytie (`scopeForIndexingIgnoresHidden...`).
- `test/.../faces/PersonGrouperTest` (~r. 394–426): `visiblePerson` – chýbajúce fotky → sivo,
  zamknuté → skrytá, čiastočne viditeľná → len viditeľné tváre, osoba bez tvárí bez zmeny.
- `test/.../family/PublishRulesTest`: `hasAllowedFace` (osoba len so zamknutými tvárami sa nezverejní).
- `test/.../family/BundleRulesTest` (~r. 180): `isSendablePath` (kôš, skryté). Zámok tu netestuje.

Nestrážia (grep v `app/src/test` a `app/src/androidTest`):
- `IndexScope` ani `keepAllowed` (Android trieda, žiadny test).
- `FaceVisibility` (Android trieda, žiadny test), ani to, že obrazovky osôb filter volajú.
- Konvenčné testy (`test/.../conventions/`) rozsah ani viditeľnosť nekontrolujú.
- Že `PeopleIndex` / `classify` / `FaceAccuracy` počítajú aj so zamknutými tvárami (žiadny test to nepopisuje).
- `FamilyFaces.refFor` a `findFace` vo vzťahu k rozsahu, `FamilySync.prepareFaceKeys`, `PeopleBackup`
  `omitted`, `AnchorOutbox.pick` s rozsahom.
- Zoznamy mien (zlúčenie, presun, priradenie, mapa, vrátenie zlúčenia) a počty (Nastavenia, Domov).
- `FaceIndexer` – výber kandidátov cez `allows`.
- Päť úloh N2 – žiadny test rozsahu.

## 6. Zamknutý vs. vylúčený priečinok v týchto cestách

| Bod | Zamknutý | Vylúčený |
|---|---|---|
| podpriečinky | vždy celé podstromy (aj zahrnutý podpriečinok – `lockWinsOverInclusion`) | ako hlavná galéria: zahrnutý podpriečinok vylúčeného rodiča je povolený; presne vylúčený vyhráva |
| `IndexScope.allows` (spracovanie, rodina, záloha osôb, PC server) | nie | nie |
| `FaceVisibility.isVisible` (UI osôb, hľadanie, mapa) | nie | nie |
| osoba, ktorej sú skryté VŠETKY tváre | v Ľuďoch sa neukáže vôbec | ostane sivo „fotky sa nenašli" (`#id` alebo meno) |
| osoba s časťou tvárí skrytou | rovnako – len viditeľné tváre | rovnako |
| chyba čítania nastavení | `isLocked` = true (zamknuté) | `allows` = false |
| dočasné odomknutie PIN-om | `FaceVisibility` o ňom nevie (2.4) | netýka sa |
| mazanie z clip/geo/ocr/qr/phash | áno (`keepAllowed`) | áno |
| mazanie z faces/people/extras/family | nie | nie |
| T1, T2 a úlohy N2 | čítajú / párujú aj zamknuté | rovnako aj vylúčené |

Skrytý priečinok (`.nomedia`, bodka) je tretí prípad: `allows` ho púšťa (spracuje sa), `isVisible` ho skryje
okrem „zobraziť skryté", `BundleRules.isSendablePath` ho do rodiny nepustí. Osoba so všetkými tvárami v skrytom
priečinku ostane sivo (nie je zamknutý).

## 7. Nové nálezy mimo N2 (na rozhodnutie vedúceho)

- **T1 – `family/FamilySync.prepareFaceKeys`.** Pre každú cestu z `FaceDao.getPathsWithFaces()` zavolá
  `ContentKeyStore.keyFor` (číta až 128 kB súboru, zapíše riadok do `content_keys`). Kontrola je len
  `File(path).isFile`, rozsah nie. Spúšťa ju `FamilySync.retryPending` (ak čaká operácia s tvárou, najviac raz
  za 10 min) a `PeopleBackup.restore` (`force = true`). Je to šiesta cesta, ktorá číta zamknuté súbory.
- **T2 – `family/FamilyFaces.findFace`.** Presné cesty z `keys.pathsFor(contentKey)` sa nekontrolujú cez
  `scope.allows` (aliasy áno, ~r. 67). Prijatá operácia z Prepojeného telefónu (`OpApplier` ~r. 330, 349 cez
  `FamilyLocalState.findFace`) alebo obnova zálohy (`PeopleBackupExtras` ~r. 72–98) tak môže nájsť tvár na
  zamknutej fotke a zapísať k nej priradenie do people.db. `localBoxes` → `readPhotoGeometry` číta hlavičku
  a EXIF zamknutého súboru. Nič sa neukáže, ale súbor sa spracuje. Predpoklad: v `content_keys` je cesta zo
  zámku (T1 alebo N2 ju tam zapíšu).
- **T3 – mená skrytých osôb.** Osoba so všetkými tvárami v zámku je v Ľuďoch skrytá, no jej meno je v:
  `PeopleActivity.mergePersons`, `PeopleActivity.showUndoMerge`, `PeopleActivity.refreshConfusedBanner`,
  `DecideFacesDialog.findQuestion`, `PersonActivity.moveFaces`, `FaceTaggingActivity.assignSelectedToPicked`,
  `MapActivity.showFilterDialog`; v počte `MainActivity.refreshExploreCounts`; v súbore zálohy
  (`PeopleBackup.create` berie všetky osoby) a v ZIP-e `AutoBackup` (surová people.db). Fotky ani výrezy sa
  tým neukážu. Či to vedúci považuje za únik: na rozhodnutie.
- **T4 – počty.** `SettingsActivity.updateFaceIndexingSummary` ráta všetky tváre a fotky s tvárami vrátane
  zamknutých. `IndexStatus` (položka „faces") dáva do čitateľa `getProcessedCount` vrátane zamknutých, do
  menovateľa len povolené fotky (`clamp` zabráni > 100 %, percento môže byť nadsadené).
- **T5 – model z celej knižnice.** `PeopleIndex.build` a `FaceAccuracy.compute` rátajú aj so zamknutými
  tvárami (časť 4). Zobrazenie je správne filtrované, ale návrhy a automatika pre viditeľné tváre závisia aj
  od zamknutých. Pravidlo „zamknuté sa nespracúvajú" sa tu týka len čítania DB, nie súboru.

D10 hovorí: úlohy smú zamknuté súbory len PRESKOČIŤ, nič nemazať. T1 a T2 sa dajú riešiť rovnako
(preskočiť cestu mimo `allows`), bez mazania z DB. T3–T5 sú o zobrazení a výpočte, nie o čítaní súboru.

## 8. Neoverené

- Správanie na telefóne – nič sa nespúšťalo.
- Či sa dá priečinok zamknúť, kým `PersonActivity` / `PeopleActivity` žije v pozadí (stará pamäť
  `FaceVisibility`, časť 2.2).
- Prázdne „Označiť tváre" na zamknutej fotke po PIN-e (časť 2.4).
- Či v reálnych dátach naozaj sú v `content_keys` cesty zo zamknutých priečinkov
  (z kódu je to možné cez T1 a N2).
- Či T2 v praxi priradí tvár na zamknutej fotke (závisí od toho, či druhý telefón pošle operáciu s rovnakým
  kľúčom obsahu a od prekryvu rámčekov `FaceMatch.MIN_IOU_EXACT`).
- Presné správanie `KnnModel` (prahy osoby) – súbor `faces/KnnModel.kt` som nečítal podrobne.
- `PicasaImportService` a `FaceFilter` – nečítané podrobne.
