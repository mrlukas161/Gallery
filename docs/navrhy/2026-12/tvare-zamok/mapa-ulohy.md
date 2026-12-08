# Tváre a zamknuté priečinky – mapa úloh (N2, D10)

Strom: vetva `rel-0.69` @ `fc9e04859`. Cesty sú relatívne k `app/src/main/kotlin/org/fossify/gallery`.
Čísla riadkov sú len pomôcka, rozhoduje súbor a meno funkcie. Nič sa nespúšťalo, nič sa nemenilo.
Na telefóne nič overené nie je. Čo vyplýva len z čítania kódu, je tak aj písané.

## 0. Spoločné fakty

**Rozsah.** `faces/IndexScope.allows(path)` → `helpers/Visibility.allows` → `VisibilityRules.allows`.
Nastavenia (zámky, vylúčené, zahrnuté) sa načítajú raz pri vytvorení `Visibility`. Pri chybe čítania
je `rules == null` a `allows` vráti **false pre všetko** (`Visibility.kt:30`). Chybu od „zakázané“
sa zvonka rozlíšiť nedá.

**„Odomknutie“** v tomto dokumente = zrušenie zámku v nastaveniach (`protected_folder_type_<cesta>`).
Zadanie PIN-u na rozsahu nič nemení: priečinok ostáva zamknutý. Po zrušení zámku sa spracovanie
nespúšťa samo. `DirectoryAdapter` `IndexingService` nevolá (grep). Dobehne sa až pri najbližšom
automatickom behu (pozri FaceIndexer, bod 1).

**Druhy čítania súboru** (ďalej v tabuľke):
- *pixely* – `UprightDecoder.decode` (hlavička, EXIF orientácia, dekódovanie so zmenšením),
  `FullResCrop.open` (hlavička, EXIF, výrezy v plnom rozlíšení), `FaceMultiScale.extraFaces`;
- *EXIF / hlavička* – `RelinkData.rawGeometry`, `FaceTakenAt.fromExif`, `readPhotoGeometry`;
- *bajty* – `family/ContentKey.compute` (prvých a posledných 64 kB; volá ho `ContentKeyStore.keyFor`,
  len keď sa zmenila veľkosť alebo mtime);
- *stat* – `File.exists / isFile / length / lastModified` (obsah sa nečíta);
- *MediaStore* – dotaz na systémový index (súbor sa nečíta).

**Verzia odtlačkov.** `FaceEmbedVersion.isPending` = v `faces.db` sú ešte v1 vektory alebo nedobehlo
prepnutie. Kým platí, `FaceStore.detectAndInsert` ukladá nové tváre **bez odtlačku** (v2 ide bokom do
`faces_v2.db`). `FaceDao.getAllFaces` a ďalšie zoznamy berú len `embedding IS NOT NULL`, takže také
tváre v Ľuďoch nevidno. Nová inštalácia začína rovno vo v2 (`FaceEmbedVersion.load`).
Či na Lukášovom telefóne prepnutie na v2 už prebehlo: **neoverené**.

**Poradie ťažkých úloh** (`helpers/IndexOrder.HEAVY`): facev2, faces, reembed, facemeta, clip, ocr.

---

## 1. FaceIndexer (vzor) – `faces/FaceIndexer.kt`

**1. Kto a kedy.** `IndexingService.runFaces` (`TASK_FACES`).
- Automaticky: vždy v `autoTasks` (`TASK_AUTO`). Spúšťa ho `MainActivity` (`startAutoOnce`, `:376`),
  `autoScanIfStale` (návrat do appky po 6 h, alebo hneď pri nabíjaní, ak bolo niečo odložené),
  `jobs/FamilySyncJob` (`:90`) a zapnutie automatiky v Nastaveniach (`startAutoNow`, `:1916`).
- Ručne: `TASK_ALL` (`MainActivity:517, 710`, `SettingsActivity:1439`) a samostatne
  `TASK_FACES` (`SettingsActivity:1017`).
- Pravidlá (`ProcessingPolicy.decide`, druh `FACES`): ručne vždy. Automaticky v Plnom profile bez voľby
  „Nové fotky hneď…“ vždy; v Ľahkom profile len pri nabíjaní; s voľbou malá dávka
  (≤ 20, `PendingCounter`) hneď, väčšia čaká na nabíjanie; pod 20 % batérie stop (Ľahký profil alebo voľba).
  `multiScale` len pri nabíjaní alebo v Plnom profile.

**2. Výber práce.** `index`:
1. `FaceRelinker.relink` (kap. 2, 3) – ešte **pred** kontrolou rozsahu.
2. `queryImages`: MediaStore Images `_ID, DATA`, poradie `IndexOrder.NEWEST_FIRST`.
3. Mínus `getProcessedPaths` = `SELECT path FROM indexed_photos`.
4. **`scope.allows(path)`** (`:82`).
5. `FamilyInbox.withoutSupplied` (tváre dodá balík z prepojeného telefónu).
6. `withFaces` = `SELECT DISTINCT media_full_path FROM faces` – tam sa len doplní značka, bez detekcie.
Nie po dávkach. Celý zoznam v jednom behu, priebeh každých 5 fotiek.

„Ostáva“:
- `PendingCounter.count` (`TASK_FACES`): povolené obrázky z MediaStore, ktoré nie sú v `indexed_photos`.
- `IndexStatus.all`, položka `faces`: hotovo = `getProcessedCount` = `SELECT COUNT(*) FROM indexed_photos`,
  zrezané na celok; celok = `photoCount` = `allowedPhotos` (MediaStore v rozsahu, cache 60 s).
- Postreh z kódu: hotovo počíta **aj** riadky fotiek zamknutých až po spracovaní. Pri tvárach sa
  `IndexScope.keepAllowed` nevolá (tváre sa nemažú). Percento tak môže ukázať viac, než je pravda.
  Zrezanie to len skryje nad 100 %. Na telefóne neoverené.

**3. Čo číta.** `indexPhoto` → `decodeDownscaled` = `UprightDecoder.decode(path, 1024)` (pixely, EXIF).
`FaceStore.detectAndInsert`: `FullResCrop.open` (pixely), pri `multiScale` `FaceMultiScale.extraFaces`
(ďalšie dekódovanie), `FaceTakenAt.of` (MediaStore `DATE_TAKEN`, inak EXIF).

**4. Čo zapisuje / maže.**
- `faces.db`: `insertFaces` (INSERT, ABORT pri kolízii), `insertIndexedPhoto` (INSERT REPLACE).
- `FacesDatabase.ensureIdsAboveReferences`: číta MAX `face_id` z `people.db` a `extras.db`,
  podľa potreby UPDATE/INSERT do `sqlite_sequence` vo `faces.db`.
- Počas v2: `faces_v2.db` `staged` (`FaceStore.stage`).
- Samo nič nemaže. Mazania robí relinker (kap. 2).

**5. Kontrola rozsahu.** Áno, len pre nové fotky (`:82`). **Nie** pre `FaceRelinker.relink` (`:77`),
`FaceRefreshQueue.processAsync` (volá ho relink) ani `maybeRepairUnembedded` → `RefreshFaces.repairUnembedded`
(`:186`).

**6. Dôsledok preskočenia (dnes už platí).** Zamknutá fotka nedostane značku v `indexed_photos`.
Počítadlo „ostáva“ sa nezasekne, lebo `PendingCounter` aj celok v `IndexStatus` berú len povolené fotky.
Staré tváre zamknutých fotiek ostávajú, UI ich skryje (`FaceVisibility`).

**7. Po odomknutí.** Áno, dobehne sám. Fotka nie je v `indexed_photos`, pri najbližšom behu sa spracuje.
Relink beží pred detekciou, takže presunutá fotka sa najprv preklopí.

---

## 2. FaceRelinker (preklopenie presunutých fotiek) – `faces/FaceRelinker.kt` + `faces/RelinkData.kt`

**1. Kto a kedy.** Len `FaceIndexer.index` (`:77`), pri **každom** behu `TASK_FACES`, pred kontrolou
rozsahu. Iné volanie nie je (grep `FaceRelinker.`). Na konci `relink` vždy volá
`FaceRefreshQueue.processAsync` (kap. 4b).

**2. Výber práce.** `relink`:
1. `facePaths` = `SELECT DISTINCT media_full_path FROM faces`.
2. `IndexStatus.reallyMissingTester`: cesta nie je v MediaStore (Images+Video `DATA`), `File.exists` je
   false a úložisko je pripojené. Vráti null (= nerob nič) bez povolenia na všetky médiá, pri prázdnom
   MediaStore alebo keď sonda 40 súborov ukáže nespoľahlivé súborové API.
3. `relinkMissing`: pre chýbajúcu cestu `ContentKeyDao.get` = `SELECT * FROM content_keys WHERE path = ?`
   (family.db) → `Missing(path, size, key)`. Bez uloženého kľúča sa cesta vynechá.
4. `findCandidates`:
   - `RelinkData.queryImagesWithSize`: MediaStore Images `_ID, DATA, SIZE`, všetky riadky,
     ponechá `SIZE` z množiny veľkostí chýbajúcich (alebo NULL);
   - `RelinkData.hiddenTwin`: „.meno“ ↔ „meno“ v tom istom priečinku (MediaStore ich nemusí poznať);
   - `candidate`: `File.isFile` + `length` musí sedieť, potom `keys.keyFor(path)`.
5. `RelinkPlanner.plan`: len jednoznačná zhoda 1:1 (jedna chýbajúca cesta, jeden kandidát s kľúčom
   a veľkosťou). Vyradí páry z prefs `faces_relink_transferred`.
6. `RelinkData.loadReferencedIds`: `face_assignments`, `cannot_links` (people.db), `ignored_faces`
   (extras.db), `SELECT payload_json FROM proposals` (family.db, pole `face_id`).
Nie po dávkach. Žiadne počítadlo „ostáva“.

**3. Čo číta.** U **kandidáta** (nová cesta): stat; *bajty* cez `ContentKeyStore.keyFor` → `ContentKey.compute`
(2 × 64 kB). Pri `Transfer`: `RelinkData.rawGeometry(newPath)` (hlavička + EXIF orientácia).
Po `Move`: znova `keys.keyFor(newPath)`. U **chýbajúcej** cesty len stat a DB.
Pixely nedekóduje.

**4. Čo zapisuje / maže.** `apply`:
- `Move` (`move`, jedna transakcia faces.db):
  - `deleteUnreferencedDuplicates` = `DELETE FROM faces WHERE media_full_path = :newPath AND id IN (:ids)`
    (len nepomenované duplikáty z indexera, odkazy overené dvakrát);
  - `relinkPath` = `UPDATE faces SET media_full_path = :new, media_store_id = :id WHERE media_full_path = :old`;
  - `insertIndexedPhoto(newPath)`, `deleteIndexedPhoto(oldPath)` = `DELETE FROM indexed_photos WHERE path = ?`;
  - potom `keys.forget(oldPath)` = `DELETE FROM content_keys WHERE path = ?` (**family.db**)
    a `keys.keyFor(newPath)` (UPSERT `content_keys`).
- `Transfer` (`transferAssignments`, `transferIgnored`): people.db `upsertAssignment`,
  `insertCannotLink`; extras.db `insertIgnored`; prefs `faces_relink_transferred`.
- Pri kandidátoch: `keyFor` zapisuje UPSERT do `content_keys` (family.db) aj pre cesty, ktoré sa nepreklopia.
Tieto mazania existujú dnes. Preskočenie by žiadne nové nepridalo.

**5. Kontrola rozsahu.** Nikde. Kandidáti sú z celého MediaStore aj zo skrytých dvojičiek.

**6. Dôsledok preskočenia** (kontrola na **kandidátovi**, teda na novej ceste):
- Fotka presunutá **do** zamknutého priečinka: nepreklopí sa. Staré riadky ostanú na chýbajúcej ceste.
  Nič ich nezmaže: relinker staré riadky nemaže a `IndexStatus.cleanupIndexes` `faces` neupratuje
  (`indexed_photos` len bez tvárí). Menovky v people.db ostávajú.
- Fotka presunutá **zo** zamknutého priečinka do povoleného: preklopí sa ako dnes. Zo zamknutej strany sa
  číta len DB a stat. Zmaže sa však `content_keys` riadok starej (zamknutej) cesty – len DB, dnešné
  správanie.
- **Zmena jednoznačnosti:** rovnaká fotka v povolenom aj v zamknutom priečinku. Dnes sú to dvaja
  kandidáti, teda nič. Po preskočení ostane jeden a menovky sa preklopia na povolenú kópiu. To je nové
  správanie, treba ho rozhodnúť.
- Počítadlo nemá. Zasekať sa nemá čo. Chýbajúca cesta sa vyhodnocuje pri každom behu znova (dnes rovnako).
- Keby sa kontrola dala na **chýbajúcu** cestu (zlá úroveň): fotka presunutá zo zamknutého priečinka by sa
  nepreklopila. `FaceIndexer` by ju na novej ceste detegoval nanovo (duplikáty bez mien). Neskorší
  relink by ich zrejme upratal cez `Move` s mazaním nepomenovaných duplikátov (`RelinkPlanner.decide`).
  Neoverené behom. Kontrolu dávať na kandidáta.
- Zmiešanie v1/v2: relinker vektory nemení.

**7. Po odomknutí.** Áno. Kľúč starej cesty v `content_keys` ostal. Pri najbližšom `TASK_FACES` je
kandidát povolený a preklopí sa ešte pred detekciou.

---

## 3. RelinkData.precomputeKeys (dopočítanie kľúčov obsahu) – `faces/RelinkData.kt`

**1. Kto a kedy.** `FaceRelinker.relink` (`:49`), pri každom `TASK_FACES`, keď existuje aspoň jedna tvár.

**2. Výber práce.** `SELECT path, size, mtime FROM content_keys` (family.db) do mapy. Potom
`getPathsWithFaces` (bez `ORDER BY`), filter `File.isFile && uložené (size, mtime) != (length, lastModified)`,
potom `take(budget)`: bez nabíjačky 300, pri nabíjaní bez limitu (`IndexPerf.battery`). Počítadlo nemá.

**3. Čo číta.** Stat pre všetky cesty s tvárami. *Bajty* (`ContentKey.compute`) pre vybrané.

**4. Čo zapisuje / maže.** `content_keys` UPSERT (family.db). Nemaže nič. Chýbajúcej ceste kľúč nechá.

**5. Kontrola rozsahu.** Nie.

**6. Dôsledok preskočenia.**
- Ak je kontrola vo `filter` pred `take`, preskočené cesty nezaberú rozpočet 300.
- Zamknutá fotka bez kľúča (alebo so zastaraným kľúčom, napr. po otočení) nemá v `content_keys` platný
  záznam. Ak ju niekto **počas zámku** presunie von správcom súborov, relinker ju nenájde (`Missing` sa
  nevytvorí). `FaceIndexer` ju na novej povolenej ceste deteguje nanovo. Menovky ostanú na starých
  riadkoch na chýbajúcej ceste: nezmažú sa, ale stratia sa z dohľadu. Po odomknutí sa to už neopraví,
  lebo stará cesta neexistuje. Toto je jediné trvalé riziko preskočenia, ktoré som našiel.
- Koľko zamknutých ciest s tvárami nemá kľúč, závisí od telefónu: **neoverené**.
- Zmiešanie v1/v2: netýka sa.

**7. Po odomknutí.** Áno, pri najbližšom `TASK_FACES` (stará alebo chýbajúca položka prejde filtrom).

---

## 4. RefreshFaces – `faces/RefreshFaces.kt`

Má tri vstupy. Každý sa správa inak.

### 4a. `run` – „Prepracovať tváre“

**1. Kto a kedy.** Len ručne: Nastavenia `setupReembed` (`SettingsActivity:1172`) po potvrdení →
`TASK_REEMBED` → `IndexingService.runReembed`. Nie je v `autoTasks` ani `allTasks`.
`ProcessingPolicy`: druh `OTHER`, ručne = RUN. Počas v2 (`isPending`) odmietne (`tb_refresh_wait_v2`).

**2. Výber práce.** `getProcessedPaths` = `SELECT path FROM indexed_photos` (bez `ORDER BY`). Teda všetky
spracované fotky vrátane fotiek **bez tvárí** a fotiek zamknutých až po spracovaní. Celok = počet ciest.
Priebeh `done/total` len v oznámení. Stav sa neukladá. Po prerušení začína odznova.
`PendingCounter` vracia pre `TASK_REEMBED` null (neznáme), `IndexStatus` ho nemá.

**3. Čo číta.** `refreshPhoto`: `UprightDecoder.decode(path, 1024)` (pixely, EXIF), `FullResCrop.open`, detekcia.

**4. Čo zapisuje / maže** (`matchAndStore`):
- `updateFaceBox` = `UPDATE faces SET bbox_*, score, box_space = 2 WHERE id = ?` (prepísanie rámčeka);
- `updateEmbedding` = `UPDATE faces SET embedding, embed_version WHERE id = ?` (prepísanie odtlačku);
- `updateQuality` (kvalita, natočenie, ostrosť, metóda);
- `insertNew` → `insertFaces` (nové tváre aj na fotke, ktorá doteraz tváre nemala).
Nemaže nič. `indexed_photos.face_count` neupraví.

**5. Kontrola rozsahu.** Nie.

**6. Dôsledok preskočenia.** Riadky zamknutých fotiek ostanú, ako sú (starý rámček, starý `box_space`).
Nič sa nezmaže. `done` sa zvýši, beh skončí normálne. Počítadlo sa nezasekne. Zmiešanie v1/v2 nie: beh
je zakázaný počas v2 a zapisuje vždy aktuálnu verziu.

**7. Po odomknutí.** Nie. Treba znova ťuknúť „Prepracovať tváre“ (prejde celá knižnica).

### 4b. `refreshPaths` – fronta po otočení (`faces/FaceRefreshQueue.kt`)

**1. Kto a kedy.** `FaceRotation.onRotated` / `onRewritten` (`extensions/Activity.kt:759, 761, 788`,
`activities/EditActivity.kt:947`) → `FaceRefreshQueue.add` → hneď `processAsync`. Okrem toho
`processAsync` volá **každý** `FaceRelinker.relink`, teda každý `TASK_FACES`. Mimo `IndexingService`.

**2. Výber práce.** Prefs `galeria_faces` / `faces_refresh_pending` (množina ciest). Bez poradia.
Cesta z fronty vypadne, keď súbor neexistuje alebo sa dal dekódovať (`refreshAll`, `:169`). Počítadlo nemá.

**3. Čo číta.** `refreshOne`: `UprightDecoder.decode`, `FullResCrop.open`, detekcia.

**4. Čo zapisuje / maže.** Ako 4a. Počas v2 nové vektory do `faces_v2.db` (`FaceV2Staging.putDone`).
Nemaže.

**5. Kontrola rozsahu.** Nie. Fotku v zamknutom priečinku používateľ otočil po PIN-e. Priečinok je však
stále zamknutý, takže aj okamžité spracovanie je spracovanie zamknutého súboru. Ak sa nestihne, spracuje
sa neskôr z relinku bez akejkoľvek kontroly.

**6. Dôsledok preskočenia.** Cesta ostane vo fronte (prefs) až do odomknutia. Rámčeky otočenej fotky ostanú
nesprávne. Menovky ostanú. Každý `TASK_FACES` frontu skúsi znova. Modely sa načítajú lenivo, takže
preskočenie bez dekódovania ich nenačíta (podľa komentárov `FaceModels`, behom neoverené). Počas krátkeho
behu `refreshPaths` drží vlastníctvo `RefreshFaces`. Ručné „Prepracovať“ spustené v tej chvíli sa
potichu nespustí (dnes rovnako).

**7. Po odomknutí.** Áno, pri najbližšom `TASK_FACES`.

### 4c. `repairUnembedded` – denná oprava odtlačkov

**1. Kto a kedy.** `FaceIndexer.maybeRepairUnembedded` (`FaceIndexer.kt:186`) po hlavnej slučke:
ak beh nebol zastavený, nie je v2 (`isPending`) a od `faces_embed_repair_at` ubehlo 24 h
(čas sa zapíše **pred** opravou). Najviac 100 fotiek.

**2. Výber práce.** `getPathsWithUnembeddedFaces(100)` =
`SELECT DISTINCT media_full_path FROM faces WHERE embedding IS NULL ORDER BY RANDOM() LIMIT 100`.

**3. Čo číta.** `repairPhoto`: `UprightDecoder.decode`. `repairDecoded`: detekcia, `FullResCrop.open`.

**4. Čo zapisuje / maže.** Len spárovaným tváram bez odtlačku: `updateFaceBox`, `updateEmbedding`
(v2), `updateQuality`. Nepridáva, nemaže.

**5. Kontrola rozsahu.** Nie.

**6. Dôsledok preskočenia.** Výber je náhodný, nič sa nezasekne. Zamknuté cesty len zaberú časť zo 100
miest denne, oprava ostatných sa spomalí. Tváre zamknutých fotiek ostanú bez odtlačku, teda neviditeľné.

**7. Po odomknutí.** Áno, postupne (100 náhodných fotiek denne).

---

## 5. FaceReembedV2 – prepočet odtlačkov na v2 – `faces/FaceReembedV2.kt`

**1. Kto a kedy.**
- Automaticky: `autoTasks` ho dá na začiatok, keď `FaceEmbedVersion.isPending`. Druh `FACE_V2` je
  v `CHARGING_ONLY`: automaticky len pri nabíjaní. Sleduje sa, po odpojení nabíjačky sa zastaví.
- Ručne: Nastavenia `setupFaceV2` (`SettingsActivity:1201`) po potvrdení → `TASK_FACE_V2` (vždy RUN).
- Nie je v `allTasks`. Nedokončený beh (`onDone(false)`) nastaví `deferred`.
  `autoScanIfStale` ho potom pri nabíjaní spustí hneď.
- Keď `isPending` nie je, `run` hneď skončí ako hotový.

**2. Výber práce.** `migrate` → najviac 4 kolá `runRound`:
- `getFaceRefs` = `SELECT id, media_full_path FROM faces` (bez `ORDER BY`);
- `staging.entries` = `SELECT face_id, state, tries FROM staged` (faces_v2.db);
- `EmbedVersionRules.needsAttempt`: bez záznamu a `STATE_MISSING` raz za beh, `STATE_FAILED` do 3 pokusov,
  `STATE_DONE` nikdy;
- zoskupenie podľa cesty → `processPhoto` po fotkách.
„Ostáva“: `progressTotal` = počet všetkých tvárí, `progressDone` = počet `STATE_DONE`.
Nastavenia `progress()` = `doneCount` (`SELECT COUNT(*) FROM staged WHERE state = 1`) / `getFaceCount`.
Prepnutie len pri `EmbedVersionRules.readyToSwitch(tally(...))`: `done + missing + exhausted ≥ total`,
žiadne dočasne nedostupné, chýbajúcich ≤ 50 %. `tally` ráta `STATE_MISSING` len vtedy, keď súbor
naozaj neexistuje.

**3. Čo číta.** `processPhoto`: `File.exists`, `decode` → `UprightDecoder.decode`, `FullResCrop.open`,
detekcia (`detectionsById`). `tally`: stat a výpis koreňa úložiska.

**4. Čo zapisuje / maže.**
- Počas prepočtu len `faces_v2.db` (`putDone`, `putFailed`, s rastúcim `tries`).
- `finalizeSwitch` (faces.db, jedna transakcia):
  - hotovým `updateEmbedding` (v2);
  - **všetkým ostatným** s odtlačkom `UPDATE faces SET embedding = NULL, embed_version = NULL`
    (v1 sa predtým zálohuje do `faces_v2.db`, `backupV1`). Toto je prepísanie, nie mazanie riadku.
- people.db: `UPDATE anchor_embeddings SET person_id = -person_id WHERE person_id > 0 AND created_at < ?`.
- Prefs verzie (`markSwitchStarted`, `markSwitchFinished`). Žiadny DELETE.

**5. Kontrola rozsahu.** Nie.

**6. Dôsledok preskočenia.** Tu je najväčšie riziko.
- Ak sa zamknutá tvár len preskočí bez zápisu stavu, ostane bez záznamu. `needsAttempt` ju chce v každom
  kole a v každom behu. `readyToSwitch` nikdy neprejde, lebo `done + missing + exhausted < total`.
- Prepnutie na v2 sa tak **zablokuje natrvalo**, kým má ktorýkoľvek zamknutý priečinok tváre:
  - každá nová tvár z `FaceIndexer` sa uloží bez odtlačku, teda v Ľuďoch nebude a nedá sa označiť;
  - „Prepracovať tváre“ odmieta bežať, denná oprava (4c) sa nespustí, import z Picasy čaká;
  - pri každom nabíjaní sa úloha spustí znova (4 kolá nad preskočenými, potom `deferred`);
  - priebeh v Nastaveniach nikdy nedosiahne 100 %.
- Zápis cez `putFailed(STATE_MISSING)` nepomôže. `tally` ho ráta, len keď súbor neexistuje.
- Zápis `STATE_FAILED` by po 3 behoch prešiel ako „vyčerpané“. Pri prepnutí by zamknuté tváre dostali
  `embedding = NULL` (v1 záloha ostane vo `faces_v2.db`). Menovky v people.db ostanú. Úprava však mení
  význam „zlyhalo“ a míňa pokusy. Čisté riešenie potrebuje vlastné pravidlo v `EmbedVersionRules`
  (napr. „mimo rozsahu“ sa ráta ako vybavené). To je rozhodnutie pre návrh.
- Zmiešanie v1/v2: `finalizeSwitch` vynuluje každý odtlačok, ktorý nie je hotový v2. Vo `faces.db` sa
  teda v1 a v2 nezmiešajú. Vzory sa oddeľujú časom prepnutia.
- Relink počas prepočtu: `processPhoto` berie len tváre, ktoré sú na ceste aj teraz. Ostatné idú do
  ďalšieho kola. Preskočenie to nerozbije.

**7. Po odomknutí.** Ak prepnutie ešte neprebehlo, áno: tváre bez záznamu sa spracujú pri ďalšom behu.
Ak prepnutie prebehlo s vynulovanými zamknutými tvárami, `FaceReembedV2` už nebeží. Odtlačky doplní
denná oprava (4c), 100 náhodných fotiek denne, a len tváram, ktoré detektor nájde znova (IoU ≥ 0,35).
Ostatné ostanú bez odtlačku, rovnako ako dnešné neprepočítateľné tváre.

---

## 6. FaceMetaBackfill – doplnenie údajov tvárí (E1) – `faces/FaceMetaBackfill.kt`

**1. Kto a kedy.**
- Automaticky: `autoTasks` ho zaradí hneď za `TASK_FACES`, keď `isPending`. Druh `FACE_META` je
  v `CHARGING_ONLY`: len pri nabíjaní, po odpojení nabíjačky stop.
- Ručne: komentár hovorí „ručne kedykoľvek“, ale tlačidlo som nenašiel. `TASK_FACE_META` mimo
  `IndexingService` nikto nespúšťa (grep).
- `isPending` = `face_meta_pass_at == 0` alebo `countNewNeedingMeta(passAt) > 0`, teda
  `SELECT COUNT(*) FROM faces WHERE detected_at > :since AND (quality IS NULL OR taken_at IS NULL OR box_space = 0)`.

**2. Výber práce.** `runAll`:
1. Mimo v2: `fillEmbedVersion` =
   `UPDATE faces SET embed_version = :v WHERE embedding IS NOT NULL AND embed_version IS NULL` (len DB).
2. `metaPaths` = `SELECT DISTINCT media_full_path FROM faces WHERE box_space = 0 OR taken_at IS NULL`.
3. Kvalita = `SELECT DISTINCT media_full_path FROM faces WHERE quality IS NULL AND box_space != 0`.
Celok = súčet oboch. Priebeh len v oznámení služby. `PendingCounter` vracia null, `IndexStatus` ho nemá.
Úspešný koniec zapíše `face_meta_pass_at` = čas začiatku behu.

**3. Čo číta.**
- `FaceTakenAt.batch` (`:104`, **pred** slučkou): MediaStore `DATA, DATE_TAKEN`; pre cesty bez dátumu
  **EXIF** (`fromExif`).
- `fillMeta`: `RelinkData.rawGeometry` (hlavička + EXIF orientácia), `FamilyFaces.cachedSpace`
  (číta `face_space` vo family.db, bez overovania, lebo `verifier` je null).
- `fillQuality`: `UprightDecoder.decode` (pixely), `FullResCrop.open`, landmarker a detektor.
- Všade aj `File.isFile` (stat).

**4. Čo zapisuje / maže.** faces.db:
- `fillTakenAt` (`taken_at`, len keď je NULL);
- `updateBoxSpace` (`box_space`; pri fotke s EXIF 5/7 aj **rámček otočený o 180°**);
- `updateQuality`;
- `fillEmbedVersion` (len DB).
family.db, people.db, extras.db nezapisuje. Nemaže nič.

**5. Kontrola rozsahu.** Nie. `FamilyFaces` si síce vytvára `IndexScope`, ale `cachedSpace` ho nepoužíva.

**6. Dôsledok preskočenia.**
- Preskočenie musí byť aj vo `FaceTakenAt.batch`. Inak sa EXIF zamknutých fotiek prečíta ešte pred slučkou.
- Ak sa preskočí ako dnes nečitateľný súbor (`done++`), beh skončí ako hotový a zapíše `passAt`.
  `isPending` potom sleduje len tváre zistené **po** `passAt`. Staré zamknuté tváre ostanú s NULL/0.
- Dôsledky NULL/0: kvalita NULL brána berie ako „prejde“; `taken_at` NULL = bez dátumu (vekové váhy);
  `box_space = 0` = dve hypotézy rámčeka (`RefreshFaces.matchOldFaces`, `FamilyFaces.uprightBox`).
  Nič sa nezmaže, počítadlo sa nezasekne. Zmiešanie v1/v2: netýka sa (odtlačky nemení).
- Ak `IndexScope` nevie prečítať nastavenia, `allows` je false pre všetko. Beh by preskočil celú knižnicu
  a aj tak zapísal `passAt`. Doplnenie by sa potom pre staré tváre nezopakovalo.

**7. Po odomknutí.** Dnes **nie** automaticky. Stane sa to len náhodou, keď pribudne nová tvár s chýbajúcim
údajom: vtedy `runAll` prejde všetky cesty vrátane starých. Možnosti pre návrh: nezapísať `passAt`, keď
sa niečo preskočilo (úloha by sa spúšťala pri každom nabíjaní, lacno), alebo samostatná značka.

---

## 7. Súhrnná tabuľka

Skratky: **FI** = `FaceIndexer.index` / `indexPhoto`; **FR** = `FaceRelinker.relink` / `findCandidates` / `apply`;
**PK** = `RelinkData.precomputeKeys`; **RF-r** = `RefreshFaces.run`; **RF-f** = `RefreshFaces.refreshPaths`
(fronta); **RF-o** = `RefreshFaces.repairUnembedded`; **V2** = `FaceReembedV2.migrate` / `processPhoto` /
`finalizeSwitch`; **ME** = `FaceMetaBackfill.runAll` / `fillMeta` / `fillQuality`.

### 7a. Čítanie a kontrola

| Úloha | Pixely | EXIF / hlavička | Bajty / stat | Rozsah dnes | Po odomknutí sám |
|---|---|---|---|---|---|
| FI | áno | áno | stat | áno (`:82`) | áno |
| FR | nie | áno (`rawGeometry`, Transfer) | bajty kandidáta, stat | nie | áno |
| PK | nie | nie | bajty 128 kB, stat | nie | áno |
| RF-r | áno | áno | stat | nie | nie (ručne znova) |
| RF-f | áno | áno | stat | nie | áno |
| RF-o | áno | áno | stat | nie | áno (100 fotiek denne) |
| V2 | áno | áno | stat | nie | áno pred prepnutím; po ňom len cez RF-o |
| ME | áno (kvalita) | áno (`batch`, `rawGeometry`) | stat | nie | nie |

### 7b. Zápis a mazanie

| Úloha | Zapisuje | Maže alebo prepisuje |
|---|---|---|
| FI | faces, indexed_photos; počas v2 faces_v2.db | nič |
| FR | faces (cesta), indexed_photos, content_keys, people.db, extras.db | DELETE: duplikáty¹, značka a kľúč² |
| PK | content_keys (family.db) | nič |
| RF-r | faces: rámček, odtlačok, kvalita, nové tváre | prepíše rámček a odtlačok |
| RF-f | faces, faces_v2.db | prepíše rámček a odtlačok |
| RF-o | faces: rámček, odtlačok, kvalita | prepíše rámček |
| V2 | faces_v2.db; pri prepnutí faces a anchor_embeddings (people.db) | NULL nehotových odtlačkov (v1 záloha) |
| ME | faces: taken_at, box_space, rámček, kvalita, embed_version | prepíše rámček (180°) |

¹ `deleteUnreferencedDuplicates`: len nepomenované duplikáty z indexera na novej ceste, odkazy overené dvakrát.
² `deleteIndexedPhoto(oldPath)` vo faces.db a `ContentKeyStore.forget(oldPath)` vo family.db. Oboje robí
relinker už dnes, len po úspešnom preklopení.

### 7c. Dôsledok preskočenia

| Úloha | Dôsledok |
|---|---|
| FI | žiadny; počty berú len povolené fotky |
| FR | presun do zámku čaká na odomknutie; kópia v zámku prestane robiť zhodu nejednoznačnou |
| PK | fotka presunutá zo zámku počas zámku bez kľúča = menovky trvalo odpojené (nezmazané) |
| RF-r | žiadny; riadky ostanú, ako sú |
| RF-f | cesta visí vo fronte; rámčeky po otočení nesedia do odomknutia |
| RF-o | pomalšia oprava; zamknuté tváre bez odtlačku ostanú neviditeľné |
| V2 | **prepnutie na v2 zablokované natrvalo**, nové tváre neviditeľné (bez nového pravidla) |
| ME | staré zamknuté tváre bez údajov; `passAt` ich prestane sledovať |

Žiadna z úloh nemaže riadky z people.db ani extras.db. Mazania vo faces.db a family.db robí dnes len
relinker (overené nepomenované duplikáty, značka a kľúč starej cesty). Preskočenie by nové mazanie
nepridalo.

## 8. Otvorené body pre vedúceho

1. Je **stat** (existencia, veľkosť, mtime) a dotaz do **MediaStore** pre zamknutú cestu „spracovanie“?
   Relinker, `precomputeKeys`, `FaceMetaBackfill` aj `tally` ho robia bez čítania obsahu.
2. Relinker: kontrolu dávať na **kandidáta**. Rozhodnúť, či je prijateľné, že kópia v zamknutom priečinku
   prestane robiť zhodu nejednoznačnou (kap. 2, bod 6).
3. `FaceReembedV2` potrebuje nové pravidlo pre „mimo rozsahu“ v `EmbedVersionRules`. Inak preskočenie
   zablokuje prepnutie. Najprv zistiť, či na telefóne prepnutie už prebehlo (**neoverené**).
4. `FaceMetaBackfill`: ako zabezpečiť dobehnutie po odomknutí (`passAt`).
5. Šiesta cesta mimo zoznamu: `FaceRefreshQueue` → `RefreshFaces.refreshPaths`. Spúšťa sa aj z relinku.
   Súvisí s ňou `FaceRotation.rotateFaces` (pri otočení v prehliadači číta hlavičku a počíta kľúč);
   to je akcia používateľa nad otvorenou fotkou.
6. `IndexScope` pri chybe nastavení zakáže všetko. Úlohy so značkou „hotovo“ (`FaceMetaBackfill`) by mali
   vtedy beh ukončiť ako nedokončený, nie preskočiť celú knižnicu.
7. Postreh mimo N2: percento „Tváre“ v `IndexStatus` počíta aj značky zamknutých fotiek (kap. 1, bod 2).
