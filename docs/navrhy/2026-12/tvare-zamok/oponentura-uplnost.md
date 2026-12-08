# Oponentúra návrhu „Tváre a zamknuté priečinky" – uhol: úplnosť

Posudzovaný návrh: `diag/tvare-zamok/navrh.md`. Mapy: `mapa-ulohy.md`, `mapa-viditelnost.md`.
Strom: `rel-0.69` @ `fc9e04859`. Cesty sú relatívne k `app/src/main/kotlin/org/fossify/gallery`.
Odkaz = súbor + funkcia, číslo riadku je len pomôcka. Nič som nemenil ani nespúšťal. Telefón: nič.

## Verdikt

**Zadať po úpravách.** Kroky 1–4 sú v jadre správne a úplné pre balík `faces/`. Krok 5 (R3a) má nepomenovaný
dôsledok, ktorý ukáže meno zamknutej osoby v Ľuďoch (N1). Presun fotky do zámku (krok 2) má podobný dôsledok
a navyše môže natrvalo zablokovať prepnutie na v2 (N2, N3).
Statický test sa dá obísť ľahšie, než návrh priznáva (N4).

## (1) Inventár miest, kde sa otvára súbor fotky alebo číta EXIF

Prešiel som sám `faces/`, `family/`, `services/IndexingService.kt`, `safety/`, aktivity Ľudí a osoby, adaptéry
a dialógy. Hľadal som `UprightDecoder.*`, `FullResCrop.open`, `BitmapFactory.decode*`, `BitmapRegionDecoder`,
`ExifInterface(`, `MediaMetadataRetriever`, `keyFor(`, `ContentKey.compute`, `rawGeometry`, `readPhotoGeometry`,
`FaceTakenAt.*`, `openInputStream`, `FileInputStream`.

| Miesto | Číta | Rozsah dnes | V návrhu? |
|---|---|---|---|
| `FaceIndexer.index`→`indexPhoto`, `detectAndInsert`, `extraFaces`, `FaceTakenAt.of` | pixely, EXIF | áno | vzor |
| `FaceRelinker.findCandidates`/`candidate`, `apply`, `transferAssignments` | kľúč, EXIF | nie | áno, 3.2 |
| `RelinkData.precomputeKeys` | kľúč | nie | áno, 3.3 |
| `RefreshFaces.run`→`refreshPhoto`; `refreshAll`→`refreshOne`; `repairUnembedded` | pixely | nie | áno, 3.4–3.6 |
| `FaceReembedV2.runRound`→`processPhoto`; `tally` (stat) | pixely, stat | nie | áno, 3.8 |
| `FaceMetaBackfill.runAll`, `FaceTakenAt.batch`, `fillMeta`, `fillQuality` | EXIF, pixely | nie | áno, 3.7 |
| `FaceRotation.snapshot`, `rotateFaces` (kľúč), `exifOrientation` | EXIF, kľúč | – | áno, USER_ACTION |
| `FaceCropLoader`, `FaceContextLoader` | pixely | volajúci | áno, UI_FILTERED |
| `OcrIndexer.textForPhoto` (prehliadač) | pixely | – | **nie** (akcia používateľa) |
| `PhotoQuality.decode` (cez `CompareAnalysis`) | pixely | `CompareRepository` | len v časti 6 |
| `Ocr/Qr/Geo/PhashIndexer` (`index`, `decodeDownscaled`, `videoLatLon`) | pixely, EXIF | áno | len v zozname vstupov |
| `PicasaImportService` (ZIP od používateľa), `FaceEmbedder` (model) | nie fotka | – | **nie** (druh chýba, N8) |
| `family/FamilySync.prepareFaceKeys` (T1) | kľúč | nie | áno, krok 2 |
| `family/FamilyFaces.findFace` presné cesty, `localBoxes`→`readPhotoGeometry` (T2) | EXIF, kľúč | nie | mimo (R9) |
| `family/FamilyFaces.refFor` → `uprightBox` → `FaceSpaceVerifier.verify` | pixely | áno (`refFor`) | nie (netreba) |
| `BundleApplier`, `FamilyInbox.check`, `LocalPhotoFinder`, `FamilySend`, `BundleBuilder` | kľúč | áno | netreba |
| `helpers/CompareRepository.contentMatcher` (`ContentKey.compute`) | kľúč | áno | nie (netreba) |
| `safety/*` | fotky nečíta | – | áno |

Záver: v `faces/` návrh nevynechal žiadnu úlohu spracovania. Nové miesto mimo piatich úloh som nenašiel.
Mimo `faces/` ostáva po línii čítať zamknuté súbory T2 (`FamilyFaces.findFace` cez `OpApplier` a obnovu zálohy
`PeopleBackupExtras`). Návrh to priznáva (R9). Chýba však veta, že cieľ „žiadna úloha nečíta zamknutý súbor"
po kroku 5 **nie je** splnený (N7). `sync/ServerQuality` som nečítal: **neoverené**.

## (2) Platí pravidlo pre všetky úlohy, zamknuté aj vylúčené, aj podpriečinky?

- Áno pre všetky úlohy v `faces/`. Všetky idú cez `IndexScope.allows` → `VisibilityRules.allowsFolder`.
  Zámok platí na celý podstrom (`lockedFolder` ide po predkoch). Vylúčenie po predkoch, zahrnutý podpriečinok
  vylúčeného rodiča prejde. Overené v `helpers/VisibilityRules.kt`.
- `reliable` pokrýva len chybu pri zostavení pravidiel (`Visibility.rules == null`). Chyba v `isLockedExact`
  počas behu (`VisibilityRules.isLockedExactSafe`) vráti „zamknuté" pre jeden priečinok a `reliable` ostane true.
  Pri v2 (R3a) by sa takej povolenej tvári vynuloval odtlačok (N9).
- Snímka rozsahu na celý beh: pri „Prepracovať tváre" beh trvá hodiny. Priečinok zamknutý počas behu sa ešte
  spracuje (N10).
- Vylúčené priečinky: pravidlo platí rovnako. Návrh však riziká R3/R4 opisuje len pre „zámok". Vylúčenie je
  bežnejšie a mení sa jedným ťuknutím (N6).

## (3) Počítadlá a stav spracovania

- Trvalé „rozrobené": áno, nový stav po kroku 2 + 5 (N3). Fotky presunuté **do** zámku sa pre v2 javia ako
  chýbajúce. Nad 50 % tvárí prepnutie nikdy neprebehne.
- `FaceMetaBackfill`: logika `metaPending` je bez slučky (prvý beh, zámok trvá, odomknutie, nový zámok).
  Chýba prípad „presun do zámku, potom odomknutie" (N11).
- v2 v Nastaveniach: počas behu `progressTotal` bez zamknutých, mimo behu `FaceReembedV2.progress` = všetky tváre
  (`getFaceCount`). Ten istý stav ukáže raz „900 z 900", raz „900 z 1000" (N12).
- Nepravdivé „hotovo" som nenašiel okrem známeho T4 (`IndexStatus.all`, krok 6).

## (4) Statický test (N4, N8)

Dá sa obísť bez úmyslu. Najmä vlastným návrhom `FaceMetaBackfill.runAll`: dve slučky, jedno `::allows` stačí.

## (5) Kroky a vydanie po každom kroku

Kroky 1–4 sa dajú vydať samostatne. Krok 2 bez kroku 5 však zmení správanie v2 pri presune do zámku (N3).
Krok 1 bude mať viac než „päť medzier" a druhy záznamov nestačia (N8).

## (6) Čo návrh sľubuje používateľovi

- Veta do `reembed_confirm` „Fotky v zamknutých a vylúčených priečinkoch sa preskočia." je pravdivá
  (`RefreshFaces.run` s filtrom). Neúplná: po odomknutí sa samo nedobehne (N13).
- Reťazec „Nastavenia priečinkov sa nedali prečítať" je pravdivý (`Visibility.rules == null`).
- Existujúci `tb_face_v2_pending` sľubuje „Mená ostanú." Po R3a platí len v DB.
  Osoba sa v Ľuďoch ukáže prázdna, aj keď je priečinok zamknutý (N1).

---

## Nálezy

### N1 (P1) – R3a: osoba so zamknutými tvárami sa po prepnutí na v2 ukáže v Ľuďoch

- **Miesto v návrhu:** 3.8 „Čo sa stane pri prepnutí", R3, R4, riziká časť 9.
- **Kód:** `FaceReembedV2.finalizeSwitch` nastaví `embedding = NULL`. `PeopleIndex.build` berie `getAllFaces`
  (len `embedding IS NOT NULL`). `PersonGrouper.confirmedPersons` vráti osobu s prázdnym `faces`.
  `PersonGrouper.visiblePerson`: `visible.size == person.faces.size` (0 == 0) → osoba **bez zmeny**.
- **Scenár:** osoba „Mama" má všetky tváre v zamknutom `A`. Pred prepnutím je v Ľuďoch skrytá
  (`visiblePerson` → null, tvár je zamknutá). Prepnutie s R3a vynuluje jej odtlačky. Pri ďalšom otvorení Ľudí
  je „Mama" v zozname s menom a nulou fotiek. Priečinok je stále zamknutý. Prázdna osoba zvádza na
  „Zmazať" (`PeopleActivity.deletePersons` → `deletePersonsCompletely`). Tým by sa stratilo nenahraditeľné meno.
- **Návrh úpravy:** Doplniť dôsledok do R3 ako podmienku schválenia. Pred krokom 5 (alebo v ňom) zabezpečiť,
  aby sa osoba, ktorej priradené tváre (aj bez odtlačku) ležia v zamknutom priečinku, skryla rovnako ako dnes.
  Napr. `FaceVisibility.filterPersons` doplní cesty priradených tvárí z `faces` bez ohľadu na odtlačok
  (len čítanie DB, nový dotaz v DAO treba posúdiť). Do ručného testu pridať: zamknúť `A` s jedinou osobou,
  prepnúť v2, otvoriť Ľudí. Text „Mená ostanú." v `tb_face_v2_pending` posúdiť.

### N2 (P2) – Presun fotky do zámku v appke: osoba sa ukáže sivo s menom a zvádza na zmazanie

- **Miesto v návrhu:** 3.2, okraj „Fotka presunutá do zámku: osoba … ostane sivo"; časť 8 nemá k tomu bod R.
- **Kód:** presun v appke cesty vo `faces` nemení. Jediný mechanizmus je `FaceRelinker` (grep `relinkPath`
  len tam). Po zmene sa kandidát v zámku odfiltruje. Stará cesta nie je zamknutá, súbor chýba →
  `visiblePerson` vráti osobu s `photosMissing = true` (meno, sivo).
- **Scenár:** používateľ označí v galérii fotky dieťaťa a presunie ich do zamknutého priečinka „Súkromné".
  To je hlavný spôsob, ako sa zámok používa. Dnes ich relink preklopí a osoba zmizne. Po zmene ostane
  v Ľuďoch sivá „fotky sa nenašli" s menom, kým sa zámok nezruší.
  Používateľ ju môže zmazať ako „staré".
- **Návrh úpravy:** Pridať samostatné rozhodnutie (napr. R11). Možnosti: (a) prijať a povedať to v zozname zmien;
  (b) presun **v appke** je akcia používateľa nad fotkou, ktorú vidí: pri úspešnom presune preklopiť cesty hneď
  (podobne ako `FaceRotation`, druh USER_ACTION); (c) sivú osobu, ktorej chýbajúce cesty majú v MediaStore
  zhodu veľkosti v zamknutom priečinku, skryť (len MediaStore, súbor sa nečíta). Odporúčam (b) alebo (c).
  Doplniť do ručného testu presun **v appke**, nie len správcom súborov.

### N3 (P2) – Fotky presunuté do zámku sú pre v2 „chýbajúce": prepnutie sa môže zaseknúť natrvalo

- **Miesto v návrhu:** 3.8 bod 4 (`tallyOf`), časť 4, časť 10 (poradie krokov 2 a 5).
- **Kód:** po kroku 2 ostanú riadky na starej (povolenej, neexistujúcej) ceste. `tallyOf` podľa návrhu: `allows`
  stará cesta = true → dnešné pravidlo → `STATE_MISSING` a `!exists` → `missing`.
  `EmbedVersionRules.readyToSwitch`: `missing > total * 0.5` → false.
- **Scenár:** používateľ presunie väčšinu fotiek s tvárami do zamknutého priečinka (napr. celú „Rodinu").
  Viac než polovica tvárí je „missing". Prepnutie na v2 sa neurobí, kým sa zámok nezruší. Dôsledky ako
  v mape úloh 5.6: nové tváre bez odtlačku (neviditeľné), „Prepracovať tváre" odmieta, úloha `facev2` sa
  spúšťa pri každom nabíjaní (`deferred` → `FamilySyncJob`), Nastavenia trvalo „hotové X z Y". Pod 50 % sa
  tieto tváre pri prepnutí vynulujú ako chýbajúce – bez zmienky v R3/R4.
- **Návrh úpravy:** V `tallyOf` rozlíšiť „chýba, ale MediaStore má v zamknutom/vylúčenom priečinku obrázok
  s rovnakou veľkosťou" (`RelinkData.queryImagesWithSize` + `allows`, súbor sa nečíta, R1a) → `outOfScope`, nie
  `missing`. Alebo aspoň opísať v R3 a pridať test `readyToSwitch` pre tento prípad. Do rizík doplniť.

### N4 (P2) – Statický test sa dá obísť omylom v samotnej tejto línii

- **Miesto v návrhu:** 7.2 body 1, 4 a 6; „Hranice testu".
- **Scenár A (brána):** `FaceMetaBackfill.runAll` má podľa 3.7 dve slučky. Vývojár filtruje len `metaPaths`
  a druhú slučku `getPathsNeedingQuality()` zabudne. Funkcia obsahuje `::allows` → je „brána" → test prejde,
  `fillQuality` dekóduje zamknuté fotky. To isté `FaceReembedV2.runRound` vs. `tally`, `RefreshFaces.run`.
- **Scenár B (primitíva):** zoznam `READS` nemá `UprightDecoder.uprightSize`, `UprightDecoder.isTransformed`,
  `MediaMetadataRetriever`, `ZipFile(`, `File(..).inputStream()`/`readBytes()`, ani čítačky z `family/`
  (`FaceSpaceVerifier.verify`, `FamilyFaces.uprightBox`/`localBoxes`/`refFor`/`findFace`, `readPhotoGeometry`
  je tam). Volanie `spaces.uprightBox(f)` vo `FaceMetaBackfill` by prešlo bez povšimnutia.
- **Scenár C (konštanta):** bod 6 zakazuje len `{ true }` a `{ _ -> true }`. `{ File(it).exists() }` alebo
  odkaz na funkciu, ktorá vracia true, prejde.
- **Návrh úpravy:** Zoznam práce každej úlohy vytiahnuť do čistých funkcií `ScopeWork` (nielen kľúče, oprava,
  fronta, ale aj `metaWork(meta, quality, allows)`, `refreshWork(paths, allows)`, `v2Todo(faces, entries, allows)`)
  a testovať v JVM. Statický test potom žiada, aby slučka v úlohe išla len cez výsledok `ScopeWork.*`.
  Doplniť `READS` o uvedené mená. Pravidlo 6: argument `allows` smie byť len `scope::allows` alebo
  `scope.allows` inštancie `IndexScope` vytvorenej v tej istej funkcii.

### N5 (P2) – „Hlavná poistka" nepokrýva vstupy mimo `IndexingService`

- **Miesto v návrhu:** 7.2 bod 5.
- **Kód:** úlohy tvárí štartujú aj mimo služby: `FaceRefreshQueue.add` z `extensions/Activity.kt` a
  `EditActivity`, `FamilySync.prepareFaceKeys` z `FamilySync.sync` (cez `FamilySyncJob`) a z `PeopleBackup`.
- **Scenár:** niekto pridá nový `JobService` alebo hák v `App`, ktorý volá funkciu z `faces/` čítajúcu súbor
  cez už `GATED` funkciu s iným zoznamom. Bod 5 to nezachytí, lebo skenuje len `IndexingService.kt`.
- **Návrh úpravy:** Bod 5 rozšíriť na všetky súbory mimo `faces/`, ktoré volajú verejnú funkciu z `faces/`
  zaradenú ako `GATED`/`PRIMITIVE` (zoznam povolených volajúcich s dôvodom). Alebo vetu „nová úloha sa musí
  zaradiť" zúžiť na úlohy spúšťané cez službu.

### N6 (P2) – Vylúčené priečinky: rozsah R3/R4 je podcenený

- **Miesto v návrhu:** 3.8, R3, R4, časť 9.
- **Kód:** `IndexScope.allows` = false aj pre vylúčené (`Config.excludedFolders`, mení sa jedným ťuknutím,
  appka sama vylúči napr. priečinok nálepiek v `MainActivity.checkDefaultSpamFolders`).
- **Scenár:** používateľ si vylúči „WhatsApp Images", aby ho nevidel v galérii. Prepnutie s R3a vynuluje
  odtlačky všetkých tvárí odtiaľ. Po zrušení vylúčenia ich doplní len denná oprava (100 fotiek denne, IoU).
  Časť ostane neviditeľná natrvalo (R4).
- **Návrh úpravy:** V R3 a R4 písať „zamknuté **a vylúčené**" a dať vedúcemu odhad rozsahu. Zvážiť R4(b)
  už v tejto línii, ak R3a prejde.

### N7 (P3) – Chýba jasné kritérium „hotovo" pre celú líniu

- **Miesto v návrhu:** časť 1, časť 6 (T2 mimo línie), časť 10.
- **Scenár:** po kroku 5 sa linka uzavrie ako „úlohy nečítajú zamknuté súbory". Pritom príjem operácie
  z prepojeného telefónu (`OpApplier` → `FamilyLocalState.findFace` → `FamilyFaces.findFace` → `keyFor`,
  `readPhotoGeometry`) a obnova zálohy osôb čítajú zamknuté súbory ďalej.
- **Návrh úpravy:** Do časti 1 dopísať rozsah: „platí pre úlohy v `faces/` a `FamilySync.prepareFaceKeys`;
  T2 ostáva otvorené (R9)". Do zoznamu zmien to isté.

### N8 (P3) – Krok 1: inventár bude väčší a druhy záznamov nestačia

- **Miesto v návrhu:** 7.2 body 2, 3, 8; časť 10 krok 1.
- **Kód:** regex z bodu 1 nájde v `faces/` aj `PicasaImportService` (ZIP z URI používateľa,
  `BitmapFactory.decodeByteArray`), `FaceEmbedder` (`FileInputStream` modelu), indexery OCR/QR/poloha/pHash,
  `OcrIndexer.textForPhoto`, `PhotoQuality`. Medzery nie sú „päť", ale cca 20 funkcií (napr. `candidate`,
  `apply`, `transferAssignments`, `refreshPhoto`, `refreshOne`, `repairPhoto`, `repairDecoded`, `processPhoto`,
  `fillMeta`, `fillQuality`, `runAll`…). `FaceRelinker.relinkMissing` volá `apply` a sama nie je brána.
- **Návrh úpravy:** Pridať druh `NOT_PHOTO` (model, ZIP, súkromné súbory appky) a `USER_ACTION` pre
  `OcrIndexer.textForPhoto`. `KNOWN_GAPS` vypísať po funkciách. Odhad testov kroku 1 overiť.

### N9 (P3) – R3a bez poistky proti chybnému rozsahu

- **Miesto v návrhu:** 3.8 bod 3–5, R3.
- **Scenár:** `config.isFolderProtected` vyhodí výnimku pri jednom priečinku → `isLockedExactSafe` = true →
  povolené tváre sú `outOfScope`. `reliable` je true. Prepnutie im vynuluje odtlačok. Pre „chýbajúce" má
  `readyToSwitch` poistku 50 %, pre `outOfScope` nie.
- **Návrh úpravy:** Pridať do `readyToSwitch` obdobnú poistku pre `outOfScope` (napr. viac ako polovica →
  nepreklápať automaticky, len ručne z Nastavení). Test v `EmbedVersionRulesTest`.

### N10 (P3) – „Prepracovať tváre": snímka rozsahu na hodiny

- **Miesto v návrhu:** 3.4, časť 9 („Snímka rozsahu na beh").
- **Scenár:** používateľ spustí „Prepracovať tváre" (celá knižnica, hodiny). Po pol hodine zamkne priečinok.
  Beh ho aj tak spracuje, hoci potvrdenie sľubuje, že zamknuté sa preskočia.
- **Návrh úpravy:** V `RefreshFaces.run` obnoviť `IndexScope` každých N fotiek (napr. 200) a kontrolovať cestu
  tesne pred `refreshPhoto`. Lacné (cache per priečinok).

### N11 (P3) – `FaceMetaBackfill`: presun do zámku a odomknutie sa nedobehne

- **Miesto v návrhu:** 3.7 „Okraje".
- **Kód:** riadky na starej ceste sú povolené, súbor chýba → `runAll` ich preskočí cez `File(path).isFile`
  a nerátajú sa do `skipped`. Po odomknutí ich relink preklopí, `detected_at` sa nemení, `current` ich nevidí.
- **Scenár:** pred dobehnutím E1 používateľ presunie fotky do zámku, beh zapíše `passAt`, potom zámok zruší.
  Tváre ostanú s NULL/0, kým nepribudne nová tvár s chýbajúcim údajom. Dnes sa to nestane (relink by ich
  preklopil hneď).
- **Návrh úpravy:** Pri úspešnom `Move` v `FaceRelinker.apply` vynulovať `face_meta_pass_at`, ak nová cesta
  potrebuje údaje (len prefs). Alebo prípad aspoň zapísať do okrajov.

### N12 (P3) – v2 v Nastaveniach: dva rôzne menovatele

- **Miesto v návrhu:** 3.8 bod 2 a „Počítadlo Nastavení … Netreba meniť".
- **Kód:** počas behu `SettingsActivity.pollFaceV2Summary` ukazuje `progressDone/progressTotal` (bez zamknutých),
  mimo behu `FaceReembedV2.progress` = `doneCount / getFaceCount` (všetky).
- **Scenár:** beh preruší odpojená nabíjačka. Riadok skočí z „900 z 900" na „900 z 1000". Rozdiel prezradí,
  koľko tvárí je mimo rozsahu, a vyzerá ako zaseknutá práca.
- **Návrh úpravy:** Jeden menovateľ: `progress` počítať rovnako (povolené + hotové mimo rozsahu), alebo počas
  behu ukazovať tiež celok. Len čítanie DB.

### N13 (P3) – Veta v `reembed_confirm` je neúplná

- **Miesto v návrhu:** 3.4, R6.
- **Scenár:** používateľ si prečíta „preskočia sa", neskôr zámok zruší
  a čaká, že sa fotky prepracujú samy.
  Nestane sa to (`RefreshFaces.run` je jednorazová).
- **Návrh úpravy:** Doplniť: „Po zrušení zámku spusti prepracovanie znova." Počet stále neukazovať.

### N14 (P3) – Denná oprava po R3a: povolené tváre môžu čakať týždne

- **Miesto v návrhu:** 3.6 (`limit = maxPhotos * 3`).
- **Scenár:** po R3a má 5 000 zamknutých/vylúčených ciest NULL a 100 povolených tiež. Náhodných 300 ciest
  obsahuje v priemere asi 6 povolených. Oprava povolených sa spomalí približne 16-krát.
- **Návrh úpravy:** Limit dotazu zväčšiť výrazne (zoznam ciest je len text, napr. 5 000) a vybrať 100 povolených.
  Dotaz v DAO sa nemení.

### N15 (P3) – „Jeden lacný beh" pri novom zámku nie je lacný

- **Miesto v návrhu:** 3.7 „Zamknutie ďalšieho priečinka: … jeden lacný beh".
- **Kód:** `runAll` znova prejde všetky povolené cesty, ktorým údaj chýba natrvalo
  (nejasný rámček `box_space = 0`,
  nečitateľný súbor), a pre každú číta hlavičku/EXIF, pri kvalite aj pixely.
- **Scenár:** každé zamknutie alebo vylúčenie priečinka s tvárami spustí pri nabíjaní celý prechod.
- **Návrh úpravy:** Slovo „lacný" vypustiť, alebo pri zmene len `stored` (bez novej práce v rozsahu) zapísať
  nový `stored` bez behu. Napr. `isPending` vráti false, keď `countNewNeedingMeta == 0` a `current > stored`,
  a `stored` sa prepíše na `current`.

## Overené tvrdenia návrhu (výber)

- `faces_embed_repair_at` sa zapisuje pred opravou – `FaceIndexer.maybeRepairUnembedded`. Áno.
- `IndexStatus.cleanupIndexes` tabuľku `faces` neupratuje – `keepWhere … NOT EXISTS faces`. Áno.
- `Visibility.allows` pri chybe = false, nedá sa rozlíšiť – `helpers/Visibility.kt`, `rules`. Áno.
- `FaceReembedV2.tally` dnes tvár bez záznamu vynechá (`entries[f.id] ?: continue`). Áno; `tallyOf` to mení
  správne (bez záznamu + mimo rozsahu → `outOfScope`).
- `RefreshFaces.run` odmieta počas v2 (`tb_refresh_wait_v2`). Áno.
- `FaceRefreshQueue.processAsync` volá každý `FaceRelinker.relink`. Áno.
- `FaceModels` lenivé načítanie: nečítal som `FaceModels.kt` podrobne – **neoverené** mnou.
- Výkon `FaceMetaBackfill.isPending` s dvoma `DISTINCT`: **neoverené**.
