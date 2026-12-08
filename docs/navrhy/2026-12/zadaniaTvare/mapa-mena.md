# Mapa „mená" – podklad pre kroky 1, 6 a 7 (R3, R9, R9a, R9b, R10a, R13, N12)

Strom: `rel-0.69` @ `fc9e04859` (wt69/rel). Vetvy `origin/ui069-e1a` a `origin/ui069-e2a` len cez `git diff`.
Cesty sú relatívne k `app/src/main/kotlin/org/fossify/gallery/`. Čísla riadkov sú len pomôcka.
Čo nie je overené, je označené „neoverené".

Spoločné obmedzenie pre všetky časti: žiadna zmena Room entít, stĺpcov ani verzií (people.db, faces.db,
extras.db, family.db). `faces_v2.db` nie je Room (vlastný `SQLiteOpenHelper`), ale ani tam nič nemeníme.

Pozor na Z1: zásada tvrdí, že rozsah vylučuje aj skryté a `.nomedia`. Kód to nerobí.
`IndexScope.allows` → `Visibility` → `VisibilityRules.allowsFolder` rieši len zamknuté a vylúčené priečinky.
Skrytie rieši až `FaceVisibility.isVisible` (cez `Visibility.isVisible`). Všetko nižšie vychádza z kódu.

---

## 1. R10a – osoby a ich odberatelia

### 1.1 Ako dnes vzniká osoba

- `faces/PeopleIndex.kt`, `build`:
  - `allFaces = facesDao.getAllFaces()` – len tváre s odtlačkom (`embedding IS NOT NULL`).
  - `confirmed = PersonGrouper.confirmedPersons(allFaces, peopleDao.getPersons(), peopleDao.getAssignments())`.
  - Keď sa nedá načítať zoznam ignorovaných, vráti hneď `Snapshot(confirmed, …)` (skorý návrat).
  - Inak `PersonGrouper.classify(confirmed, pool = allFaces.filter { FaceFilter.isGood }, …)`.
  - `photoPersons` a `personsOnPhoto` sa skladajú z `p.faces`.
  - Komentár v súbore: viditeľnosť fotiek tu nie je. Rieši ju až odberateľ cez `FaceVisibility`.
- `faces/PersonGrouper.kt`, `confirmedPersons`: tváre osoby = priradenia ∩ `allFaces`.
  Priradená tvár bez odtlačku z osoby potichu vypadne.
- `PersonGrouper.classify` vracia `persons.map { p.copy(faces = p.faces + auto) }`. `copy` zachová
  každé ďalšie pole dátovej triedy.
- `faces/Person.kt`: `cover`, `photoPaths`, `faceCount` sa počítajú z `faces`. `photosMissing` je pole.
- `PersonGrouper.visiblePerson` (volá `FaceVisibility.filterPersons`):
  - všetky tváre viditeľné → osoba bez zmeny;
  - žiadna viditeľná a niektorá v zámku (`isLocked`) → `null` (osoba sa neukáže);
  - žiadna viditeľná a žiadna v zámku → osoba s prázdnymi `faces` a `photosMissing = true`;
  - časť viditeľná → osoba len s viditeľnými tvárami.
  - Prípad `faces` prázdne padne do prvej vetvy (`0 == 0`) → osoba sa ukáže menom.
    Toto je diera z R10a: osoba, ktorej všetky tváre nemajú odtlačok, sa ukáže vždy.
- `FaceVisibility.isLocked` pri chybe vracia `true` (bezpečná strana).

### 1.2 Odberatelia osôb

Cez `FaceVisibility.filterPersons` (zmena `visiblePerson` ich pokryje sama):

| Miesto | Čo robí |
|---|---|
| `activities/PeopleActivity.kt`, `buildItems` | zoznam Ľudí; zlúčenie a zmazanie sa vyberá z neho |
| `activities/PersonActivity.kt` | otvára sa len cez `Destinations.person` z `PeopleActivity.openPerson` |
| `PersonActivity.loadFaces` | `getFacesByIds` + `filterFaces` |
| `PersonActivity.refreshPerson` | `loadPersons().firstOrNull { id }`, potom `filterFaces(person.faces)` |
| `PersonActivity.loadUncertain` | filtruje viditeľnosť |
| E1a: `activities/main/SearchTab.kt` | počet osôb s menom: `filterPersons(...).count { meno && !photosMissing }` |

Poznámka k E1a: `SearchTab` nahrádza `MainActivity.refreshExploreCounts`, ktorý dnes ráta `getPersons()`
s menom bez filtra (patrí do T3). Po zlúčení E1a už počet ide cez filter.

`adapters/PeopleAdapter.kt`: menovka `name ?: if (photosMissing) "#id" else faceCount`.
Pri `photosMissing` je sivá (`tc_person_missing_label`). Riadok 4 tabuľky R10a teda ukáže `faceCount = 0`
pre osobu bez mena. Pre osobu s menom ukáže meno normálne (nie sivo).

Mimo filtra – len mená alebo počty (oddiel 1.6, T3).

Prepojený telefón: `family/FamilyRecorder.kt`, `hasAllowedFace` = `getAssignmentsForPerson` +
`getFacesByIds` (bez podmienky na odtlačok) + `scope.allows`. Od `PeopleIndex` nezávisí. R10a ho nemení.

Bez osôb (grep nenašiel): Spomienky (`helpers/Memories.kt`), `sync/` (Server pre PC), widgety
(`MyWidgetProvider`), oznámenia. Chipy E1a/E2a (`CollectionsRules.Chip`) osoby nemajú.
E1a ani E2a nemenia `faces/`, `family/`, `PeopleActivity`, `PersonActivity`, `PeopleAdapter`.

### 1.3 Návrh dát

1. `faces/Person.kt`: nové pole `unembeddedPaths: List<String> = emptyList()`.
   Cesty priradených tvárí, ktoré nemajú odtlačok. Nejde do `faces`, `cover`, `faceCount` ani `photoPaths`.
2. `faces/PeopleIndex.kt`, `build`, hneď po `confirmedPersons` a **pred** skorým návratom:
   - `missing = assignments.map { faceId } − allFaces.ids`;
   - `missing.chunked(MergeUndo.ID_CHUNK).flatMap { facesDao.getFacesByIds(it) }` – `getFacesByIds` nemá
     podmienku na odtlačok; kúsky po 500 ako iní volajúci (`MergeUndo.ID_CHUNK`, `PeopleBackup.QUERY_CHUNK`);
   - zoskupiť podľa `personId` z priradení a `confirmed.map { it.copy(unembeddedPaths = …) }`.
   - `classify` pole prenesie cez `copy` (overiť testom, že sa nestratí).
3. Spojenie urobiť čistou funkciou v `PersonGrouper` (napr. `withUnembedded(persons, assignments, faces)`),
   aby sa dala testovať bez DB.
4. Alternatíva: `facesDao.getFaceRefs()` (id a cesta celej tabuľky, jeden dotaz). Jednoduchšie, ale číta
   celú tabuľku pri každom zostavení snímku. Odporúčam `getFacesByIds` – chýbajúcich je zvyčajne málo.
   Výkon oboch na veľkej knižnici je neoverený.

### 1.4 Tabuľka R10a v `visiblePerson`

Nový postup (podpis môže ostať; `unembeddedPaths` je v osobe):

1. `visible = faces.filter { isVisible }`. Ak `visible` nie je prázdne → ako dnes (riadok 1).
   Platí aj vtedy, keď sú ostatné tváre v zámku; vtedy sa orežú `faces`, `manualFaceIds`, `familyFaceIds`.
   `unembeddedPaths` orezať na viditeľné (inak by `PersonActivity` nič z nich nemal ukázať; dnes ich nečíta).
2. Inak `rest = cesty neviditeľných tvárí z faces + unembeddedPaths`.
   - `rest` prázdne (osoba nemá priradené tváre, len vzory) → osoba bez zmeny (riadok 5).
   - niektorá cesta v `rest` je `isLocked` → `null` (riadok 2).
   - niektorá cesta z `unembeddedPaths` je `isVisible` → osoba s prázdnymi `faces`, `photosMissing = false`
     (riadok 4).
   - inak → `photosMissing = true` (riadok 3).
3. Dnešná vetva `visible.size == faces.size → person` sa musí presunúť za kontrolu `rest`.
   Inak osoba s `faces` prázdnymi prejde bez kontroly (to je dnešná diera).

Zmiešaný prípad: časť tvárí chýba (súbor zmazaný) a časť je viditeľná, ale bez odtlačku.
Návrh: riadok 4 (osoba bez značky „fotky sa nenašli"), lebo aspoň jedna fotka existuje a odtlačok dobehne.
Rozhodne vedúci.

Testy: päť riadkov tabuľky + zmiešaný prípad + skorý návrat v `build` + `classify` zachová pole.

### 1.5 Čo by pokazilo pridanie tvárí bez odtlačku do `person.faces`

- `PersonGrouper.prototypeFaces`: `good = manual.filter { FaceQuality.passes }.ifEmpty { manual }`.
  Ak by `good` tvorili len tváre bez odtlačku, `buildKnn` a `evidenceOf` ich preskočia
  (`f.embedding == null`). Osoba vypadne z modelu, hoci má slabšie tváre s odtlačkom.
- `Person.cover`, `faceCount`, `photoPaths` a poradie (`personOrder` ráta `faceCount`) by sa zmenili.
- `Snapshot.photoPersons` (Hľadať, mapa) a `personsOnPhoto` (info o fotke) by mali nové fotky.
- `PersonGrouper.Fixed.onPhoto` by blokoval automatické priradenie na takej fotke.
- `PersonActivity` by ukázal tváre, ktoré Ľudia nikdy neukázali.
- `FaceAccuracy.compute` ich filtruje, ale množina vzoriek by sa posunula.
Preto podľa R10a: do `faces` nič, len samostatné pole.

### 1.6 T3/T5 – čo filter neprejde (zapísať, nie riešiť v R10a)

T3 – mená bez filtra viditeľnosti (meno osoby celej v zámku sa tu stále dá vidieť):
- `PeopleActivity.mergePersons` – `dao.getPersons()`; `showUndoMerge`;
- `PeopleActivity.refreshConfusedBanner` – mená zo `snapshot.persons`;
- `DecideFacesDialog.findQuestion` – mená zo snímku; samotná tvár sa filtruje `isVisible`;
- `PersonActivity.moveFaces`, `FaceTaggingActivity.assignSelectedToPicked` – `getPersons()` (výber cieľa);
- `MapActivity.showFilterDialog` – `getPersons()` (E2a mení `MapActivity`, ale nie tento výber; neoverené
  do detailu);
- `PeopleSearchActivity` – `getPersons` + `photoPersons`; výsledky filtruje `vis.isVisible`;
- `SmartSearch.personMatches` – `getPersons`; prezradí len, že meno existuje (`namedPerson`, CLIP sa nespustí);
- `FamilyProposals.personNames`; `FaceDecisions` (vlastníci);
- `ViewPagerActivity.showPhotoInfo` → `personsOnPhoto` (len otvorená fotka, tá je už povolená);
- `PeopleBackup.create` (všetky osoby) a `AutoBackup` (surová DB) – záloha je celá, to je zámer.
- Dnes (pred E1a) aj `MainActivity.refreshExploreCounts`.

T5 – výpočty, ktoré rátajú aj so zámkom:
- `PeopleIndex` pool (`allFaces`), `prototypeFaces`, `classify` – tváre v zámku tvoria model;
- `FaceAccuracy.compute` – vzorky z `p.faces` s odtlačkom, aj zamknuté;
- `FaceTaggingActivity.computeCandidates` – model z `PeopleIndex`, `getEmbeddedFacesPage`, filter až na výsledku.

Vedľajší účinok R3 pre T5: po prepnutí na v2 stratia tváre v zámku bez v2 odtlačok (`finalizeSwitch`).
Vypadnú z poolu aj z prototypov. Osoba celá v zámku nemá v modeli nič, kým ich R13 nedopočíta.
Automatické návrhy pre ňu dovtedy nevznikajú. Je to v súlade so Z1, len to treba napísať do zadania.

---

## 2. R9 / R9a – operácia z prepojeného telefónu

### 2.1 Cesta operácie

1. `family/FamilySync.kt`, `receive` → `retryPending`.
   Aj `family/FamilyAutoSync.kt`, `retryPendingIfDue` (najviac raz za `RETRY_PENDING_INTERVAL_MS` = 30 min,
   len keď `sync.hasPendingOps()`). Volajú ho `onAppResumed`, `FamilySyncJob.runSegment` a `FamilyInbox`
   po balíku. `FamilySyncJob.conditions` čakajúce operácie neberie (job kvôli nim nevzniká).
2. `FamilySync.retryPending`: ak `countFaceOpsWaiting() > 0`, najprv `prepareFaceKeys()` (najviac raz
   za 10 min, `KEY_PASS_INTERVAL_MS`). Potom `OpApplier.process`.
3. `family/FamilyLocalState.kt`, `LocalOpStore.pending()`:
   - **najprv** `dao.parkStale(now - PARK_AFTER_MS, now)` (90 dní),
   - potom `dao.getPendingOps(modelWait)` (podmienka `READY`).
   - Pri `deferredAt != null` naplní cache `deferredWith`.
4. `family/OpApplier.kt`, `applyOne` → `FaceRules.assign` / `unassign`:
   `state.findFace(op.face) ?: return waitForPhoto(op.face)` = `Defer(FACE_NOT_HERE, ref.contentKey)`.
5. Pri `Defer` volá `store.deferred(op, waitKey)` a zvýši `ApplyReport.deferred`.
   `LocalOpStore.deferred` → `OpDao.deferOp`:
   `UPDATE ops SET wait_key = :waitKey, deferred_at = COALESCE(deferred_at, :now)`.
   Pri rovnakom kľúči v tej istej inštancii zápis preskočí.
6. `LocalFamilyState.findFace` → `family/FamilyFaces.kt`, `findFace`:
   - presné cesty `keys.pathsFor(contentKey)`: `keys.keyFor(path)` a `localBoxes(path)` bez kontroly rozsahu;
     `localBoxes` → `geometryOf` → `readPhotoGeometry` číta hlavičku a EXIF súboru;
   - aliasy (`bundleInboxDao.appliedPaths`): už dnes `scope.allows` a `File.isFile`.
   - `scope = IndexScope(context)` vzniká pri vytvorení `FamilyFaces`. Ako dlho inštancia žije (či sa rozsah
     obnoví medzi dvoma opakovaniami), je neoverené.

`OpDao`, podmienka `READY`:
```
applied_at IS NULL AND parked_at IS NULL AND (wait_key IS NULL OR wait_key = :modelWait
 OR EXISTS (SELECT 1 FROM content_keys c WHERE c.content_key = ops.wait_key)
 OR EXISTS (SELECT 1 FROM bundle_inbox b WHERE b.content_key = ops.wait_key AND b.state = 'applied'))
```
`parkStale`: `… wait_key IS NOT NULL AND wait_key NOT LIKE 'model:%' AND deferred_at < :cutoff`.
`countFaceOpsWaiting`: `applied_at IS NULL AND parked_at IS NULL AND type IN ('assign_face','unassign_face')`.

### 2.2 Kde sa ukazuje alebo používa počet čakajúcich

- V UI sa počet čakajúcich operácií neukazuje nikde, okrem hlásenia po obnove zálohy
  (`PeopleBackupUi.restore`: `fb_restore_done` %3$d = `ApplyReport.deferred`; `ta1_restore_extras` %4$d =
  `ExtrasReport.missing`).
- Interne: `FamilySync.hasPendingOps()` (`countPendingOps` > 0) riadi `retryPendingIfDue`.
  `countFaceOpsWaiting()` riadi `prepareFaceKeys` v `retryPending`.

### 2.3 R9 – tri stavy `findFace`

- `FamilyFaces.findFace` vráti tri stavy: našla sa (id) / nie je tu / mimo rozsahu.
  Napr. `sealed class FaceLookup { Found(id); NotHere; OutOfScope }`.
- Slučka presných ciest: `if (!scope.allows(path))` → poznačiť a `continue` **pred** `keys.keyFor`
  aj pred `localBoxes`.
- Poradie výsledku: zhoda v rozsahu (aj cez alias) → `Found` (R2: kópia mimo rozsahu nič nemení);
  inak aspoň jedna presná cesta mimo rozsahu, ktorá ešte existuje → `OutOfScope`; inak `NotHere`.
- „Ešte existuje" = `File(path).exists()` (stat je podľa Z1 dovolený). Cesta mimo rozsahu, ktorá už
  neexistuje, nie je dôvod čakať navždy. Ide do `NotHere` a bežnej 90-dňovej lehoty.
- `OpApplier`: `FamilyState.findFace` a `ExtrasTarget.findFace` dostanú nový typ výsledku alebo novú metódu.
  `FaceRules.assign` / `unassign`: pri `OutOfScope` → `Defer(Reason.OUT_OF_SCOPE, "scope:" + contentKey)`.
  `Reason` je enum v kóde, nie v DB.
- Nepokryté (zdokumentovať): fotka sa dostala do zámku skôr, než mala obsahový kľúč. `pathsFor` ju nepozná,
  výsledok je `NotHere` a po 90 dňoch sa operácia zaparkuje. Po R8 `prepareFaceKeys` kľúč mimo rozsahu
  nepočíta. Po zrušení zámku zaparkovanú operáciu nič nevráti, okrem `unparkFromDevice`.

### 2.4 Problém dnes (keby sa čakalo na obyčajný `contentKey`)

- Kľúč je v `content_keys` (preto sa našla presná cesta) → operácia je `READY` hneď → skúša sa pri každom
  opakovaní.
- Po 90 dňoch ju `parkStale` zaparkuje. `parkStale` beží v `pending()` pred výberom, takže skôr, než sa skúsi.
- `hasPendingOps` je stále `true` → `retryPending` pri každej príležitosti (najviac raz za 30 min).
- `countFaceOpsWaiting > 0` → `prepareFaceKeys` pri každom opakovaní (najviac raz za 10 min).

### 2.5 Mechanizmus A (odporúčam) – predpona `scope:` vo `wait_key`

- Nový dotaz v `OpDao`, napr. `deferOpScope(opId, waitKey)`:
  `UPDATE ops SET wait_key = :waitKey, deferred_at = NULL WHERE op_id = :opId`.
  `LocalOpStore.deferred` ho použije, keď `waitKey` začína `scope:`. Rozhranie `OpStore` sa nemení.
- `deferred_at = NULL` znamená, že `parkStale` operáciu nikdy nezaparkuje (`NULL < cutoff` nie je pravda).
  Pre istotu doplniť aj `AND wait_key NOT LIKE 'scope:%'` do `parkStale`.
- Keď sa operácia po zrušení zámku znova odloží ako `NotHere`, `deferOp` zapíše `deferred_at = now`.
  90-dňová lehota začne odznova. To je správne: lehota má merať len čas, keď fotka naozaj chýba.
- `READY`: pridať `OR wait_key LIKE 'scope:%'`. Operácia sa skúsi pri každom opakovaní. Skúška číta len DB
  a `allows`, súbor nie. Po zrušení zámku sa sama použije pri najbližšom opakovaní.
- `countFaceOpsWaiting`: pridať `AND (wait_key IS NULL OR wait_key NOT LIKE 'scope:%')`. Kľúč už existuje,
  prechod knižnice kvôli nej netreba.
- Výhody: deterministické. Entita, stĺpce, index ani verzia family.db sa nemenia. Text `scope:` sa nikde
  neukazuje. Nezávisí od toho, ako často sa appka otvára.
- Riziká:
  - `hasPendingOps` je `true`, kým taká operácia existuje → jedno lacné opakovanie najviac raz za 30 min
    pri otvorení appky alebo jobe. Nejde o slučku, job kvôli tomu nevzniká.
  - `deferredWith` cache sa pri `deferred_at = NULL` nenaplní → `deferOpScope` sa zapíše pri každom
    opakovaní (jeden `UPDATE` na operáciu). Dá sa obísť: v `deferred` porovnať aj `op.waitKey`. Drobnosť.
  - Bez spárovaného telefónu (len obnova) sa operácie skúšajú len cez `hasPendingOps`. Preto musia ostať
    v `READY`; mechanizmus „čakaj, kým sa niečo nezmení" by ich nikdy neprebudil.
  - Dotaz s `LIKE` je nový text dotazu, nie zmena schémy. `app/schemas` sa nezmení (Room exportuje
    schému, nie dotazy DAO).

### 2.6 Mechanizmus B – obyčajný kľúč a posúvanie `deferred_at`

- `wait_key` ostane `contentKey`. Nový dotaz pri `OutOfScope` nastaví `deferred_at = now` (posúva lehotu).
- `READY` sa nemení (kľúč existuje → operácia je pripravená).
- Riziká:
  - Lehota sa posúva len pri opakovaní. Keď sa appka 90 dní neotvorí, `parkStale` v `pending()` operáciu
    zaparkuje skôr, než ju skúsi. Porušuje „bez časového limitu".
  - `countFaceOpsWaiting` ju ráta → `prepareFaceKeys` pri každom opakovaní (raz za 10 min).
  - `deferred_at` stráca význam „čas prvého odloženia".
- Výhoda: menej zmien v dotazoch.

### 2.7 Overenie pre oba mechanizmy

- Žiadna zmena entity `OpEntity`, stĺpcov ani verzie: `git status --short app/schemas` prázdny.
- Žiadna slučka: test, že `OUT_OF_SCOPE` v jednom `process` vznikne raz na operáciu a druhý `process`
  bez zmeny rozsahu nezapíše nič nové (okrem bodu o cache vyššie).
- Žiadne trvalé „čaká sa": `ApplyReport` dostane samostatné pole `outOfScope` (predvolene 0, neukazuje sa).
  `applyOne` pri `OUT_OF_SCOPE` zvýši `outOfScope`, nie `deferred`. Inak by `fb_restore_done` %3$d ukázal
  počet tvárí v zámku. To isté pre `ExtrasReport` (oddiel 3).
- Test: po zrušení zámku (rozsah povolí cestu) sa operácia pri ďalšom `process` použije.
- Test: `parkStale` nezaparkuje operáciu `scope:` ani po 100 dňoch.
- `parkFromDevice` a `unparkFromDevice` ostávajú bez zmeny.

Odporúčanie: mechanizmus A.

---

## 3. R9b – obnova zálohy

### 3.1 Čo ide cez operácie a čo priamo

`family/PeopleBackup.kt`, `restore`:
`FamilyAutoSync.exclusive { sync.prepareFaceKeys(force = true); familyExclusive { PeopleRestore.restore(…);
afterRestore } }`, potom `restoreExtras(backup.extras)`.

Cez operácie (`PeopleBackupFormat.snapshotOps`; zariadenie `backup:<id>`, opId `<id zálohy>:<n>`):
- `PersonCreate`, `PersonRename`, `AssignFace(manual = true)`, `GroupSet`, `AnchorsSet`.
- Rovnaká záloha má rovnaké opId → opakovaná obnova nič nezdvojí.
- `family/PeopleRestore.kt`, `RestoreOpStore.deferred` nič nezapisuje (predvolená implementácia).
  Odložené operácie obnovy ostanú s `wait_key = NULL` a `deferred_at = NULL`, kým ich neodloží bežné
  opakovanie cez `LocalOpStore`. Tam sa uplatní R9a.
- `LocalActionSink.Assign` pre zariadenie `backup:` zapíše zdroj `RESTORE`.

Priamo, bez opakovania (`PeopleBackup.restoreExtras` → `PeopleBackupExtras.plan`):
- automatické priradenia (`upsertAssignment(RESTORE, confidence)`), „nie je to on" (`insertCannotLink`),
  ignorované (`insertIgnored`).
- Poradie v `plan`: cannot, ignored, auto. Pri `face == null || person == null` → `missing()`.
  Čo sa nenájde, sa stratí. Nič sa neopakuje.

`prepareFaceKeys(force = true)` po R8 berie rozsah. Kľúče fotiek v zámku sa pri obnove nepočítajú.

### 3.2 Kde vzniká hlásenie

`family/PeopleBackupUi.kt`, `restore`:
- `base = fb_restore_done(applied - proposals, proposals, r.deferred, skipped + duplicates)`;
- `extras = ta1_restore_extras(e.auto, e.cannot, e.ignored, e.missing)`;
- `message(base + extras)` cez `ConfirmationDialog`.
- Texty: `values/strings_family_backup.xml` (`fb_restore_done`), `values/strings_ta1.xml`
  (`ta1_restore_extras`).
- `PeopleBackupUi` používajú `SettingsActivity` a `safety/AutoBackupSettings`.

Dnes `r.deferred` aj `e.missing` miešajú tváre v zámku s chýbajúcimi. Po R9 návrh: `OutOfScope` sa do týchto
dvoch čísel neráta (samostatné neukazované polia `ApplyReport.outOfScope`, `ExtrasReport.outOfScope`).
`plan` pri `OutOfScope` zavolá nový `outOfScope()` namiesto `missing()`. Rozhodne vedúci.

### 3.3 Dá sa priama časť lacno odložiť?

Nie lacno.
- Pre „ignorované" typ operácie neexistuje.
- `AssignFace(manual = false)` by stratil istotu (`confidence`).
- `UnassignFace` má inú sémantiku: `Reject` odoberie automatické priradenie, `extras.cannot` ho ponechá.
- Šlo by to novým typom operácie (napr. `backup_extra`) v tabuľke `ops` s deterministickým opId.
  Bez novej tabuľky a bez zmeny verzie. Odhad: 80–120 riadkov + pravidlá v `OpApplier` + rozšírenie
  `FamilyState` + testy. Odhad je neoverený.
- Variant pre vedúceho. Odporúčanie pre túto líniu: len veta.

### 3.4 Umiestnenie vety

- `PeopleBackupUi.restore`, za `base + extras`: `+ "\n\n" + getString(<nový kľúč>)`.
- Nový kľúč v súbore texty línie (napr. `values/strings_<línia>.xml`), text podľa R9b:
  „Údaje k fotkám v zamknutých a vylúčených priečinkoch sa obnovia až po ich odomknutí a zopakovaní obnovy."
- Podmienka: `Visibility.lockedFolders(app).isNotEmpty() || config.excludedFolders.isNotEmpty()`.
  Vyhodnotiť v čase obnovy na pozadí (spolu s obnovou), nie podľa toho, či sa niečo preskočilo.
- `Visibility.lockedFolders` je verejná (prefs `protected_folder_type_*`, typ ≠ NONE).
- Poznámka: `MainActivity.checkDefaultSpamFolders` vylúči priečinok nálepiek Messengera, ak existuje.
  Kto ho má, uvidí vetu vždy. Je to v súlade s R9b („vždy, keď existuje"), len to treba vedieť.

---

## 4. R3 / R13 – dobehnutie odtlačkov

### 4.1 Čo platí dnes

- `faces/FaceReembedV2.kt`:
  - `run`: keď `!FaceEmbedVersion.isPending` → hneď hotovo; keď `isFinalizing` → `finalizeSwitch`.
  - `migrate`: najviac 4 kolá `runRound`, potom `readyToSwitch(tally(getFaceRefs(), entries()))` →
    `markSwitchStarted` → `finalizeSwitch`.
  - `processPhoto` (private): `getFacesForPath`, kandidáti, dekódovanie, párovanie cez
    `RefreshFaces.matchOldFaces` (`detectionsById`), inak uložený rámček; `FaceAligner.embedDetected`;
    zápis `staging.putDone` / `putFailed`. Pri chýbajúcom súbore `putFailed(…, STATE_MISSING)`.
  - `finalizeSwitch`: hotovým v2 zapíše `updateEmbedding`. Ostatným s odtlačkom `backupV1` a
    `embedding = NULL, embed_version = NULL`. Potom `markSwitchFinished`.
- `faces/FaceV2Staging.kt`: tabuľka `staged(face_id, state, tries, v2, v1, updated_at)`.
  `upsert` zvýši `tries`. `backupV1` zapíše len chýbajúci riadok, `state = FAILED`, `tries = 0`.
  Je to jediné miesto, kde vzniká `tries = 0`.
- `faces/EmbedVersionRules.kt`: `STATE_DONE = 1`, `STATE_MISSING = 2`, `STATE_FAILED = 3`, `MAX_TRIES = 3`.
- `faces/FaceEmbedVersion.kt`: `isPending = load != V2 || finalize`; `switchedAt()` je null pred prepnutím.
  Nová inštalácia začína rovno vo V2 so `switched_at = now`.
- `faces/FaceStore.kt`, `detectAndInsert`: počas `isPending` ukladá tvár bez odtlačku. `stage` zapíše
  `putDone` len tváram s vektorom. Tvár, ktorej výpočet zlyhal, záznam v staging nemá.
- `faces/FaceIndexer.kt`, `index`: `relink` → kandidáti s `scope.allows` → `indexPhoto` → potom
  `maybeRepairUnembedded` (pri `isPending` koniec; raz za 24 h; `RefreshFaces.repairUnembedded(…, 100, …)`).
  `models = FaceModels(appCtx, HeavySlot(active, onWaiting, …))`.
- `RefreshFaces.repairUnembedded`: `getPathsWithUnembeddedFaces(maxPhotos)` (DISTINCT, ORDER BY RANDOM) →
  len spárovaná detekcia, zápis `updateEmbedding(id, …, FaceEmbedVersion.PIPELINE_VERSION)`.
- `PeopleIndex` sa obnoví sám cez `InvalidationTracker` na tabuľke tvárí (`onInvalidated` → `invalidate`).

### 4.2 Čo z R3 nechá tvár bez odtlačku

Po R3 (`outOfScope` sa ráta ako vybavené, `finalizeSwitch` bez zmeny):
- tvár mimo rozsahu s v1, bez staging riadku → `backupV1` → `FAILED`, `tries = 0`;
- tvár mimo rozsahu, ktorá pred zámkom 1–2× zlyhala → `FAILED`, `tries` 1–2 (`backupV1` riadok neprepíše);
- tvár so súborom, ktorý chýbal → `STATE_MISSING`;
- tvár mimo rozsahu bez v1 a bez riadku (napr. nová počas prepočtu, výpočet zlyhal) → **bez riadku**.

### 4.3 Návrh dobehnutia

Kde: nový krok vo `FaceIndexer.index`, pred `maybeRepairUnembedded`, s tými istými `models` a `active`.
Žiadna nová úloha ani spúšťač (R13).

Podmienky behu (všetky):
1. `!FaceEmbedVersion.isPending(ctx)` – pokrýva aj stav finalizovania.
2. `FaceEmbedVersion.switchedAt(ctx) != null`.
3. `ctx.getDatabasePath("faces_v2.db").exists()` – inak by `FaceV2Staging.get` vytvoril prázdnu DB.
   `FaceV2Staging.DB_NAME` je dnes `private`; treba ju sprístupniť (`internal`) alebo pridať `exists(ctx)`.
4. Rozsah existuje a je `reliable`. Inak krok nebeží.

Výber (čistá funkcia, napr. `ScopeWork.v2CatchUp(refs, entries, referenced, switchedAt, allows, budget)`):
1. Zdroj ciest: `getPathsWithUnembeddedFaces(~5000)` ∩ `allows` (bez stat). Potom tváre týchto ciest
   (`getFaceRefs` alebo `getFacesForPath` až pri spracovaní) a `staging.entries()`.
2. Kandidát (podľa R13): riadok `STATE_MISSING`, alebo riadok `FAILED` s `tries = 0` (záloha v1).
3. Návrh na rozšírenie (rozhodne vedúci): aj `FAILED` s `tries < MAX_TRIES` (zlyhali 1–2× pred zámkom)
   a tvár bez riadku s `detectedAt < switchedAt` (nová počas prepočtu, mimo rozsahu). Bez rozšírenia tieto
   tváre dobehne len denná oprava – a tá berie len spárovanú detekciu, nie uložený rámček.
4. Že tvár stále nemá odtlačok, sa overí pri spracovaní (`accept = { it.embedding == null }`).
   Hotový odtlačok sa neprepíše.
5. Poradie: cesty s id z `RelinkData.loadReferencedIds(app)` najprv, potom ostatné.
   `loadReferencedIds` môže vrátiť `null` → bez prednosti.
6. Tesne pred spracovaním: znova `allows(path)` (zámok sa mohol zmeniť) a `File(path).exists()`.
   Súbor mimo rozsahu ani neexistujúci súbor sa nezapíše a pokus sa neminie.

Výpočet: tá istá funkcia ako prepočet (R13).
- `FaceReembedV2.processPhoto` zmeniť na `internal`, pridať `accept: (FaceEntity) -> Boolean` a výstup
  (napr. `sink: (done, failed) -> Unit`).
- `migrate` použije sink do staging ako dnes (správanie bez zmeny, test).
- Dobehnutie: transakcia faces.db `updateEmbedding(id, v2, PIPELINE_VERSION)`, potom `staging.putDone` /
  `putFailed`. Pokus sa ráta (`upsert` zvýši `tries`), `MAX_TRIES` platí.

Rozpočet: `IndexPerf.battery(ctx).charging` → bez limitu, inak 300 fotiek (vzor
`RelinkData.precomputeKeys`). Zastavenie: `active()`, rozpočet, `ServerYield`.
Výpočet ide cez `FaceModels` s `HeavySlot`, teda cez `HeavyGate` ako ostatná práca úlohy tvárí.

Denná oprava (N14): `maybeRepairUnembedded` ostáva. Mení sa len výber v `repairUnembedded`: z vzorky
~5 000 ciest vybrať 100 povolených, rozsah pred dotykom súboru.

### 4.4 Overenia

- Žiadny zápis v1: dobehnutie zapisuje len výsledok `FaceAligner.embedDetected` s modelom
  `FaceEmbedder.PIPELINE_MODEL_ID` (= `MODEL_ID_V2`) a `PIPELINE_VERSION = 2`. Zálohu v1 zo staging nečíta.
- Žiadne miešanie verzií: po prepnutí má faces.db len v2 alebo NULL. Dobehnutie píše len do NULL (`accept`).
  Test: tvár s odtlačkom sa nezmení.
- Pred prepnutím nebeží: podmienky 1 a 2. Test: `isPending` → žiadny výber, žiadny zápis.
- `faces_v2.db` sa nemaže: grep v strome aj vo vetvách E1a a E2a nenašiel `deleteDatabase`,
  `DELETE FROM staged` ani `DROP`. Súbor nie je v `DbFiles.BACKED_UP`, `DbFiles.PROTECTED` ani v pravidlách
  zálohy Androidu. Test alebo statická kontrola: žiadny kód nemaže `faces_v2.db` (napr. grep v teste).
- Mimo rozsahu: test, že cesta mimo rozsahu nezvýši `tries` a súbor sa neotvorí.
- Žiadna slučka: chýbajúci súbor sa neskúša (stat), `FAILED` sa zastaví na `MAX_TRIES`.
- Priebeh dobehnutia sa neukazuje číslom (R13).

Riziko: 300 fotiek na batérii s modelmi tvárí je ťažšia práca než 300 kľúčov v `precomputeKeys`.
Spotreba je neoverená.

---

## 5. N12 – menovateľ priebehu v2

### 5.1 Dnes

- `activities/SettingsActivity.kt`:
  - `updateFaceV2Summary` (na pozadí): `FaceReembedV2.progress(this)` pri `pending`, text
    `tb_face_v2_running` alebo `tb_face_v2_pending` (`%1$d / %2$d`).
  - `pollFaceV2Summary` (z `overviewPoll` každých 1,5 s): počas behu priamo
    `r.progressDone` / `r.progressTotal`, bez DB.
- `FaceReembedV2.progress`: počas behu `[progressDone, progressTotal]`; mimo behu
  `[doneCount().coerceAtMost(total), getFaceCount()]`.
- `FaceReembedV2.runRound`: `progressTotal = faces.size` (všetky tváre), `progressDone` = počet riadkov
  `DONE` v staging. Počíta aj riadky tvárí, ktoré už neexistujú. Počas behu teda môže byť
  `progressDone > progressTotal` (mimo behu to strop skryje).
- Ten istý priebeh ide do oznámenia: `IndexingService.runFaceV2` → `progN("facev2", d, t)`.
- E1a ani E2a túto časť `SettingsActivity` nemenia (diff bez zásahu do `FaceV2`).

### 5.2 Návrh

Jedna čistá funkcia, napr. `EmbedVersionRules.progressOf(refs, entries, allows): Pair<Int, Int>`:
- menovateľ = všetky tváre (`refs.size`), ako dnes;
- čitateľ = tváre `DONE` + tváre mimo rozsahu, ktoré nie sú `DONE` (tie sa podľa R3 rátajú ako vybavené);
- rátajú sa len riadky existujúcich tvárí (opraví `done > total`);
- rozsah `null` alebo `!reliable` → mimo rozsahu sa nepripočíta (čitateľ = len `DONE`).

Volajú ju obe cesty:
- `runRound` nastaví `progressDone` a `progressTotal` z nej a potom pripočítava `ok` ako dnes;
- `progress()` mimo behu ju zavolá nad `getFaceRefs()` + `staging.entries()` + `IndexScope`.
  To je o niečo drahšie než dnešný `COUNT`, ale beží na pozadí. Výkon je neoverený.

Prečo menovateľ = všetky tváre: zamknutie priečinka nezmení menovateľ, takže z rozdielu menovateľov sa
počet tvárí v zámku nedá vyčítať. Čitateľ sa pri zamknutí zvýši.
To však vidí len ten, kto zámok práve zadal.
Alternatíva: menovateľ aj čitateľ len z tvárí v rozsahu. Menovateľ by sa potom menil so zámkom.
Odporúčam prvý variant.

Test: počas behu aj mimo behu dávajú obe cesty to isté číslo pre ten istý stav.
