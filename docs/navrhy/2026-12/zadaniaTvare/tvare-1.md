# Línia „Tváre a zamknuté priečinky" – krok 1 z 8: základ, rohatka a osoba bez odtlačkov
Kľúč línie: `tvare` · vetva: `tvare-zamok` · pracovná kópia:
<scratchpad>/wt69/tvare (tento krok ju vytvorí).

## Cieľ
Pripraviť základ, na ktorom stoja kroky 2–8: príznak „rozsah sa dal načítať" (`Visibility.loaded`,
`IndexScope.reliable`), súbor čistých funkcií `ScopeWork` a statický test, ktorý pozná každé čítanie fotky
v tvárach a medzery smie len zmenšovať. Opraviť dieru R10a: osoba, ktorej priradené tváre nemajú odtlačok,
sa dnes ukáže menom aj vtedy, keď sú všetky jej fotky v zamknutom priečinku.

## Podklady na prečítanie
Cesty sú v <scratchpad>/.
1. `zadania69/SPOLOCNE.md` a `zadaniaTvare/SPOLOCNE.md` (dodatok línie; pri rozdiele platí dodatok).
2. `zadaniaTvare/zmluva.md` – celý oddiel 1, 2 (časť „Krok 1"), 3 a 4. Mená odtiaľ nemeň.
3. `diag/tvare-zamok/rozhodnutia-veduceho.md` – oddiel 0 (Z1, Z2), R10a v oddiele 2, N4, N5, N8 v oddiele 3,
   oddiel 8 (M1, M9).
4. `zadaniaTvare/mapa-mena.md` – oddiel 1 (R10a: vznik osoby, odberatelia, návrh dát, tabuľka, čo nepridávať
   do `person.faces`).
Skratky: `K/` = `app/src/main/kotlin/org/fossify/gallery/`, `T/` = `app/src/test/kotlin/org/fossify/gallery/`.

## Východiskový stav (overené na `fc9e04859`; súbory sú rovnaké aj na `6cde62900`)
- `K/helpers/Visibility.kt`: `private val rules: VisibilityRules?` = `build(...)`, pri `RuntimeException` `null`.
  `allows` a `isVisible` vracajú pri `null` `false`, `isLocked` vracia `true`. Zvonka sa nedá zistiť, či sa
  nastavenia načítali. `context.config` je `Config.newInstance(applicationContext)` pri každom volaní.
- `K/faces/IndexScope.kt`: `class IndexScope(context)`, súkromné `visibility = Visibility(context)`,
  `allows(path)` = `visibility.allows(path)`, `keepAllowed` (len OCR, QR, poloha, phash, CLIP).
- `K/faces/Person.kt`: `data class Person(id, name, faces, manualFaceIds, familyFaceIds, photosMissing)`.
  `cover`, `photoPaths`, `faceCount` sa rátajú z `faces`. Konštruktor volá len `PersonGrouper.confirmedPersons`.
- `K/faces/FaceDao.kt`: `getAllFaces` = len tváre s odtlačkom (`embedding IS NOT NULL`); `getFacesByIds(ids)`
  podmienku na odtlačok nemá; volajúci delia zoznam po `MergeUndo.ID_CHUNK` (500).
- `K/faces/PeopleIndex.kt`, súkromná `build`: `allFaces = getAllFaces()` → `confirmedPersons(allFaces,
  getPersons(), getAssignments())`. Keď sa nedá prečítať zoznam ignorovaných, vráti hneď
  `Snapshot(confirmed, …)` (skorý návrat). Inak `classify(confirmed, …)`.
- `K/faces/PersonGrouper.kt`: `confirmedPersons` = priradenia ∩ `faces` – tvár bez odtlačku potichu vypadne.
  `classify` vracia `persons.map { p.copy(...) }` alebo pri chýbajúcom modeli `Classification(persons, …)`.
  `visiblePerson(person, isVisible, isLocked)`: prvá vetva `visible.size == person.faces.size → person`.
  Pri prázdnom `faces` platí `0 == 0`, osoba sa ukáže vždy. To je diera R10a.
- `K/faces/FaceVisibility.kt`: `filterPersons` = `visiblePerson(person, ::isVisible, ::isLocked)`;
  `isVisible` = `Visibility.isVisible` a `File.exists`.
- `T/conventions/IndexingFailRunTest.kt` má súkromné `closing`, `topLevelArgs`, `bodyWithRun` a regexy
  komentára a funkcie. `T/conventions/SourceTree.kt` dáva `kotlinDir`, `kotlinFiles`, `where`, `lineOf`,
  `failIfAny`. `KotlinIndex.kt` rieši triedy, nie telá funkcií; nemeň ho.
- `T/faces/PersonGrouperTest.kt`: pomocníci `face(vec, path, score, width)`, `manual(f, personId)`,
  `fromFamily`, `jan = PersonEntity(1, "Ján")`, `janWith(vararg faces)`. Testy `visiblePerson` sú pri konci
  súboru (vrátane `Person(5, "Vzory", emptyList())` – ostáva bez zmeny).
- Robolectric beží len v balíku `org.fossify.gallery.ui` a len s `-Pui` (`app/build.gradle.kts`).

## Body práce
1. **Vetva.** Podľa dodatku: over `VERSION_NAME=0.69.0` na `origin/rel-0.69`, vytvor `tvare-zamok` a pracovnú
   kópiu. Bez 0.69.0 skonči s výsledkom „čaká na 0.69.0" a nič nemeň.

2. **Spoľahlivosť rozsahu.**
   - `K/helpers/Visibility.kt`: `val loaded: Boolean get() = rules != null` s KDoc „nastavenia sa dali
     prečítať; pri `false` je `allows` vždy `false`". Nič iné v súbore nemeň (mení ho aj línia zámkov).
   - `K/faces/IndexScope.kt`: `val reliable: Boolean get() = visibility.loaded`. KDoc: úloha, ktorá zapisuje
     „hotovo" alebo prepína, pri `false` nezapíše nič. O tom, ako dlho pravidlá platia, KDoc nepíš; obnovu
     rozsahu počas behu rieši krok 4 (N10).
   - V tomto kroku `reliable` zatiaľ nikto z úloh nečíta. Zoznam `RELIABLE` v statickom teste to stráži ako
     medzeru (bod 6).

3. **`K/faces/ScopeWork.kt`** – `internal object ScopeWork` LEN s tým, čo krok 1 testuje (zmluva, oddiel 2,
   „Krok 1"): `data class Split<T>` a `fun <T> split(items, pathOf, allows): Split<T>`. `allows` presne raz na
   položku, poradie vstupu ostáva. Bez `import android`, bez `java.io.File`. Ďalšie funkcie pridajú ďalšie kroky.
   Hlavička súboru: krátky komentár „zoznamy práce úloh tvárí; slučky idú len cez výsledok (N4)".

4. **`T/conventions/KotlinSource.kt`** – spoločné čítanie zdrojov (zmluva 3.1):
   - `blankComments(text)`: komentáre na medzery, zalomenia riadkov ostanú (posuny a `lineOf` sedia);
     `//` hneď za `:` nie je komentár; text v reťazcoch sa neodstraňuje (zjednodušenie; ak by reťazec obsahoval
     `/*`, napíš to do rizík);
   - `functions(text)` → `KtFunction(name, visibility, bodyRange, line)`; telo blokom aj výrazom; lokálne
     funkcie patria rodičovi; prekrytia s rovnakým menom sa zlúčia (rozsah = zjednotenie tiel);
   - `closing` a `topLevelArgs` presuň z `IndexingFailRunTest` a ten nech ich volá. `IndexingFailRunTest`
     musí po zmene nájsť to isté ako predtým (porovnaj počet kontrolovaných miest pred a po; vráť ho).

5. **R10a – osoba bez odtlačkov** (zmluva, oddiel 4; `mapa-mena.md` 1.3 a 1.4).
   - `K/faces/Person.kt`: posledný parameter `val unembeddedPaths: List<String> = emptyList()`. Komentár: cesty
     priradených tvárí bez odtlačku; nejdú do `faces`, `cover`, `faceCount` ani `photoPaths` (dôvody v mape 1.5).
   - `PersonGrouper.unembeddedIds(assignments, embedded): List<Long>` – id priradení, ktoré v `embedded` nie
     sú; vzostupne, bez opakovania.
   - `PersonGrouper.withUnembedded(persons, assignments, unembedded): List<Person>` – podľa `personId`
     z priradení doplní rôzne cesty tvárí z `unembedded`, ktoré nemajú odtlačok (`embedding == null`); tvár
     s odtlačkom preskočí; osobe bez takých tvárí vráti tú istú inštanciu; poradie osôb sa nemení.
   - `PeopleIndex.build`: priradenia načítaj raz (`val assignments = peopleDao.getAssignments()`), potom
     `val missing = PersonGrouper.unembeddedIds(assignments, allFaces)`,
     `val unembedded = missing.chunked(MergeUndo.ID_CHUNK).flatMap { facesDao.getFacesByIds(it) }`,
     `val confirmed = PersonGrouper.withUnembedded(PersonGrouper.confirmedPersons(allFaces, persons,
     assignments), assignments, unembedded)`. Všetko PRED skorým návratom. Vlastný `catch` nepridávaj (chyba
     sa správa ako dnešná chyba `getAllFaces`).
   - `PersonGrouper.visiblePerson` – podpis ostáva, nová logika presne v tomto poradí:
     1. `visible = faces.filter { isVisible(it.mediaFullPath) }`, `unembeddedVisible =
        unembeddedPaths.filter(isVisible)`.
     2. `visible` nie je prázdne → riadok 1 ako dnes (orežú sa `faces`, `manualFaceIds`, `familyFaceIds`).
        `unembeddedPaths` sa orežú na `unembeddedVisible`. Keď je všetko viditeľné, vráť tú istú inštanciu.
     3. Inak `rest` = cesty `faces` + `unembeddedPaths`. `rest` prázdne → osoba bez zmeny (riadok 5).
     4. Niektorá cesta v `rest` je `isLocked` → `null` (riadok 2). Má prednosť pred riadkom 4.
     5. `unembeddedVisible` nie je prázdne → `copy(faces = emptyList(), manualFaceIds = emptySet(),
        familyFaceIds = emptySet(), photosMissing = false, unembeddedPaths = unembeddedVisible)` (riadok 4).
     6. Inak → dnešná sivá osoba: `photosMissing = true`, `faces`, id a `unembeddedPaths` prázdne (riadok 3).
     Výstup nikdy neobsahuje v `unembeddedPaths` cestu, ktorá neprešla `isVisible`.

   | Riadok | Viditeľné tváre s odtlačkom | Ostatné priradené tváre | Výsledok |
   |---|---|---|---|
   | 1 | aspoň jedna | čokoľvek | osoba s viditeľnými tvárami (ako dnes) |
   | 2 | žiadna | aspoň jedna cesta v zamknutom priečinku | `null`, osoba sa neukáže |
   | 3 | žiadna | žiadna v zámku; súbory chýbajú, sú vylúčené alebo skryté | sivo, `photosMissing = true` |
   | 4 | žiadna | žiadna v zámku; aspoň jedna bez odtlačku je viditeľná | bez tvárí, `photosMissing = false` |
   | 5 | žiadna | osoba nemá priradené tváre (len vzory) | bez zmeny |

   Zmiešaný prípad (M1): časť tvárí chýba, časť je viditeľná bez odtlačku, nič v zámku → riadok 4.
   Odberatelia sa nemenia: `PeopleActivity.buildItems`, `PersonActivity`, E1a `SearchTab` (ráta len osoby
   s menom a bez `photosMissing`), `PeopleAdapter` (riadok 4 ukáže meno, bez mena `faceCount = 0`).
   **Známe obmedzenie (O4).** Osoba, ktorej všetky viditeľné tváre sú bez odtlačku a ktorá má aspoň jednu fotku
   v zamknutom priečinku, sa neukáže, kým nevznikne odtlačok alebo sa zámok nezruší (riadok 2 má prednosť pred
   riadkom 4). Zapíš ho:
   - do `KNOWN_GAPS` ako `"PersonGrouper.visiblePerson" to "obmedzenie (O4): osoba s fotkou v zámku a viditeľnými
     tvárami len bez odtlačku sa neukáže do vzniku odtlačku alebo zrušenia zámku"` (výnimka zmluvy 3.6 bod 2);
   - do `changelog` ako druhú vetu (bod „Čo vrátiť").

6. **Statický test rozsahu** (zmluva, oddiel 3). Štyri súbory v `T/conventions/`:
   `FaceScopeAnalyzer.kt`, `FaceScopeInventory.kt`, `FaceScopeStaticTest.kt`, `FaceScopeAnalyzerTest.kt`.
   - Analyzátor dostane mapu „cesta súboru → text" (v teste reťazce, v strome `SourceTree`), `READS`, `ENTRIES`,
     `WORK`, `RELIABLE`, `KNOWN_GAPS` a vráti zoznam porušení s `SourceTree.where`. Pravidlá: zmluva 3.2–3.6.
   - `ENTRIES` podľa prílohy A. `WORK`, `RELIABLE` a `KNOWN_GAPS` podľa zmluvy 3.7 – všetky riadky, ktorých
     funkcia dnes existuje (bez `catchUp`). `TASK_ENTRIES` podľa zmluvy 3.8, len riadky kroku 1.
   - `KNOWN_GAPS`: hodnota každej medzery začína `krok N: ` (N je krok, ktorý ju podľa zmluvy 3.7 zavrie), plus
     jedna položka `obmedzenie (O4): …` z bodu 5. `DONE_STEPS = setOf(1)` (zmluva 3.3, 3.6 bod 17).
   - `OUTSIDE_READS` (zmluva 3.3, 3.6 bod 16): spusti kontrolu nad stromom a zapíš presne tie funkcie, ktoré
     nájde. Podľa čítania `rel-0.69` @ `6cde62900` ich čakám asi desať: `helpers/CompareRepository.kt`
     `contentMatcher`, `family/SecureChannel.kt` `openHello` (iný `keyFor` – kľúč párovania, nie fotka),
     `family/FamilySend.kt` `enqueue`, `family/BundleApplier.kt` `apply` a `takeNames`, `family/InboundParts.kt`
     `complete`, `family/FamilyInbox.kt` `check`, `family/LocalPhotoFinder.kt` `exact`,
     `family/BundleBuilder.kt` `build`, `family/ContentKeyStore.kt` `keyFor`. Pri každej napíš dôvod: ako je
     rozsah strážený (napr. `builder.isAllowed`, `scope.allows`), alebo že ide o práve prijatý alebo vlastný
     súbor. Funkciu bez stráže a bez takého dôvodu zapíš s dôvodom „mimo línie: …" a daj ju do `found_outside`.
   - Kontroly 3.6 bod 1–11 a 15–17 platia od tohto kroku. Body 12–14 pridajú kroky 2, 3 a 7.
   - Ak test nájde funkciu, ktorá v prílohe A nie je, zaraď ju podľa 3.5, pridaj do `ENTRIES` a do výsledku
     napíš, ktorú a prečo. Medzeru (`KNOWN_GAPS`) pre ňu pridaj len s dôvodom a s krokom, ktorý ju zavrie.
   - Hlásenie zlyhania má byť čitateľné: „`Súbor.funkcia` (súbor:riadok): číta X bez kontroly rozsahu; pridaj
     bránu alebo záznam" a pri prešlej medzere „odstráň z KNOWN_GAPS".
   - `IndexingFailRunTest` používa `KotlinSource` (bod 4).

7. **Dymový test spoľahlivosti** – `T/ui/ScopeReliableTest.kt` (Robolectric, beží len s `-Pui`):
   - bežný kontext appky → `IndexScope(app).reliable == true`;
   - obal kontextu, pri ktorom `build` vyhodí `RuntimeException`, → `Visibility(obal).loaded == false`,
     `IndexScope(obal).reliable == false`, `allows(ľubovoľná cesta) == false`. Obal netestuj cez reflexiu na `rules`.
   - Obal je spoločný pomocník pre kroky 4, 5 a 7: `T/ui/ScopeTestContexts.kt`,
     `fun unreadableScope(app: Application): Context` = `object : ContextWrapper(app)` s
     `getApplicationContext() = this` a `getSharedPreferences(name, mode)`, ktorý hodí
     `IllegalStateException` LEN pre súbor nastavení, z ktorého číta `Visibility.build` (`context.config` →
     commons `BaseConfig`; meno súboru zisti v commons, čakám `"Prefs"` – neoverené). Ostatné prefs
     (`galeria_faces` a ďalšie) a databázy prepúšťa na `app`. Dôvod: úlohy pred rozsahom čítajú vlastné prefs
     (napr. `FaceEmbedVersion.isPending`, `FaceMetaBackfill.isPending`); obal, ktorý hádže pre všetky prefs, by
     ich zhodil skôr, než sa k rozsahu dostanú, a testy krokov 4, 5 a 7 by nič nemerali.
   - Test obalu: `unreadableScope(app).getSharedPreferences("galeria_faces", MODE_PRIVATE)` nehodí výnimku a
     `FaceEmbedVersion.isPending(unreadableScope(app))` nehodí výnimku, pritom `loaded == false`.

## Čo NEMENIŤ
- `IndexScope.allows`, `keepAllowed`, `VisibilityRules`, `Visibility.isVisible/allows/isLocked/build` (M9:
  rozsah je „zamknuté a vylúčené", skryté patria do rozsahu ako dnes).
- `FaceVisibility`, `PeopleAdapter`, `PeopleActivity`, `PersonActivity`, `SearchTab` a ostatné odberateľov osôb.
- `person.faces`, `cover`, `faceCount`, `photoPaths`, `personOrder`, `prototypeFaces`, `classify` (okrem toho,
  že pole prenáša `copy`), `Snapshot.photoPersons`, `personsOnPhoto`. Tváre bez odtlačku do `faces` nepridávaj.
- Žiadna úloha (`FaceIndexer`, `RefreshFaces`, `FaceMetaBackfill`, `FaceReembedV2`, `FaceRelinker`,
  `RelinkData`, `FamilySync`, `FamilyFaces`) sa v tomto kroku nemení. Ich medzery len zapíšeš do `KNOWN_GAPS`.
- Room entity, stĺpce a verzie; `app/schemas`. Texty (krok 1 žiadne nové nemá).
- Očakávania dnešných testov. Výnimka: `IndexingFailRunTest` mení len zdroj pomocných funkcií.

## Testy
Každý test musí zlyhať, keď sa pokazí rozhodnutie, ktoré stráži. Pri každom napíš do KDoc, čo stráži.
- `T/faces/ScopeWorkTest.kt` (`split`):
  - poradie oboch zoznamov = poradie vstupu (vstup so striedaním v rozsahu / mimo);
  - počítadlo volaní `allows` = počet položiek (stráži „raz na cestu", Z1/R1);
  - `pathOf` sa použije (položky nie sú reťazce, napr. dvojice).
- `T/faces/PersonGrouperTest.kt`, nové testy `visiblePerson` (cesty `/ok/` viditeľné, `/locked/` zamknuté,
  `/gone/` ani jedno):
  - riadok 1: viditeľná tvár s odtlačkom + `unembeddedPaths = ["/locked/a.jpg", "/ok/b.jpg"]` → osoba sa ukáže
    a `unembeddedPaths == ["/ok/b.jpg"]` (stráži, že zamknutá cesta neunikne);
  - riadok 1 bez zmeny: všetko viditeľné → `assertSame` (stráži zbytočné kópie);
  - riadok 2a: `faces` prázdne, `unembeddedPaths = ["/locked/a.jpg"]` → `null` (dnešná diera; dnes padne);
  - riadok 2b: tvár s odtlačkom v `/gone/`, `unembeddedPaths = ["/ok/b.jpg", "/locked/c.jpg"]` → `null`
    (zámok má prednosť pred riadkom 4);
  - riadok 3: `faces` prázdne, `unembeddedPaths = ["/gone/a.jpg"]` → `photosMissing == true`,
    `unembeddedPaths` prázdne;
  - riadok 4: `faces` prázdne, `unembeddedPaths = ["/ok/a.jpg"]` → `photosMissing == false`, `faces` prázdne,
    `manualFaceIds` a `familyFaceIds` prázdne;
  - zmiešaný prípad M1: tvár s odtlačkom v `/gone/`, `unembeddedPaths = ["/ok/a.jpg", "/gone/b.jpg"]` →
    riadok 4, `unembeddedPaths == ["/ok/a.jpg"]`, `photosMissing == false` (dnes padne: vráti sivú osobu);
  - riadok 5: dnešný test `Vzory` ostáva; pridaj variant s `isLocked = { true }` → osoba bez zmeny
    (stráži, že prázdna osoba bez ciest sa neskryje).
- `T/faces/PersonGrouperTest.kt`, `unembeddedIds` a `withUnembedded`:
  - `unembeddedIds`: priradenia [1, 2, 3, 3], `embedded` [2] → [1, 3];
  - `withUnembedded`: dve osoby, tváre bez odtlačku dvoch osôb, dve tváre na tej istej ceste → cesty rozdelené
    podľa `personId`, bez opakovania; tvár s odtlačkom v `unembedded` sa nepridá; priradenie k neznámej osobe sa
    ignoruje; osoba bez takých tvárí je tá istá inštancia; poradie osôb sa nezmení.
- `T/faces/PersonGrouperTest.kt`, `classify` zachová pole: osoba s `unembeddedPaths` prejde
  `PersonGrouper.classify` (a) vo vetve bez modelu (v teste over `c.model == null`) a (b) vo vetve s modelom
  (`c.model != null`, napr. dve osoby s piatimi tvárami ako v teste súrodencov) → pole je rovnaké. Ktorý vstup
  dá model `null`, je neoverené; zisti a napíš.
- `T/conventions/FaceScopeAnalyzerTest.kt` (samotesty nad umelými zdrojmi, každý s porušením aj bez):
  - funkcia so slovom z `READS` bez záznamu → hlásenie; so záznamom → nič;
  - brána: lokálne `IndexScope(…)` + `.allows(` → OK; lambda `allows` z parametra → nie je brána;
    nesúkromná funkcia s parametrom `IndexScope` → hlásenie;
  - pevný bod: súkromný pomocník volaný len bránou → OK; ten istý pomocník volaný aj nesúkromnou funkciou bez
    brány → hlásenie; súkromný pomocník volaný z inicializácie vlastnosti bez vlastného záznamu → hlásenie;
  - `WORK`: dve slučky, jedna cez `ScopeWork.split(zdroj(), …, scope::allows)` a druhá priamo nad `zdroj()` →
    hlásenie; len prvá → OK; `ScopeWork.split(zdroj(), …) { true }` → hlásenie;
  - `RELIABLE`: bez `.reliable` → hlásenie;
  - `KNOWN_GAPS`: medzera, ktorá prejde → hlásenie „odstráň"; kľúč mimo `ENTRIES`/`WORK`/`RELIABLE` → hlásenie;
  - `TASK_ENTRIES`: volajúci navyše alebo chýbajúci → hlásenie;
  - komentáre: slovo z `READS` v `//` aj `/* */` sa nepočíta; `"http://x"` nič nezhodí; výrazová funkcia
    `fun a() = UprightDecoder.decode(p)` má správny rozsah;
  - `DONE_STEPS` (3.6 bod 17): medzera `krok 1: …` pri `DONE_STEPS = {1}` → hlásenie; `krok 4: …` → nič;
    hodnota bez predpony `krok N: ` ani `obmedzenie (O4): ` → hlásenie; položka `obmedzenie (O4): …`, ktorá
    žiadnu kontrolu nezlyhá → nič (výnimka 3.6 bod 2);
  - umiestnenie rozsahu (3.6 bod 15): `IndexScope(` vo vlastnosti `object`, `companion object` a na úrovni
    súboru → hlásenie (tri prípady); vo vlastnosti `class`, v `by lazy` v `class` a v tele funkcie → nič;
  - `OUTSIDE_READS` (3.6 bod 16): súbor mimo `SCANNED` s `keys.keyFor(` vo funkcii mimo zoznamu → hlásenie;
    funkcia zo zoznamu, ktorá už nič také nevolá → „odstráň z OUTSIDE_READS".
- `T/conventions/FaceScopeStaticTest.kt` (skutočný strom):
  - analyzátor nad stromom nehlási nič mimo `KNOWN_GAPS` a každá medzera zlyhá;
  - kontrola zdravého rozumu: inventár obsahuje `RefreshFaces.refreshPhoto`, `FaceIndexer.indexPhoto`,
    `FamilyFaces.findFace` a má aspoň 60 funkcií (stráži, že analyzátor nevidí prázdno);
  - zmluva 3.6 body 5–11 (`TASK_ENTRIES`, `{ true }`, importy čítačiek, `ScopeWork` bez Androidu, stráž
    `finalizeSwitch`, `loaded` a `reliable`, `withUnembedded` pred prvým `Snapshot(` v `PeopleIndex.build`).
- `T/ui/ScopeReliableTest.kt` (bod 7).
- `T/ui/PeopleIndexScopeTest.kt` (Robolectric, len s `-Pui`; zámok ako `AlbumExcludedSmokeTest`:
  `app.config.addFolderProtection(cesta, "hash", PROTECTION_PIN)`). Celá cesta R10a, nielen `visiblePerson`:
  - príprava: osoba „Ján" (`PeopleDao.insertPerson`) s dvoma priradenými tvárami (`upsertAssignment`), obe
    s `embedding = null` (`FaceDao.insertFaces`), na cestách `<tmp>/lock/a.jpg` a `<tmp>/lock/b.jpg` (súbory
    existujú, obsah ľubovoľný); zamknutý `<tmp>/lock`;
  - `PeopleIndex.invalidate()`, `val s = PeopleIndex.get(app)`, `FaceVisibility(app).filterPersons(s.persons)`
    → Ján v zozname NIE JE. Dnešný kód ho ukáže (prázdne `faces`, vetva `0 == 0`) → test zlyhá;
  - druhý prípad: tretia priradená tvár bez odtlačku na `<tmp>/open/c.jpg` (súbor existuje, mimo zámku) →
    Ján stále NIE JE (O4, riadok 2 pred riadkom 4); po `removeFolderProtection`, `invalidate()` a novej
    `FaceVisibility` → Ján JE, `photosMissing == false`, `faces` prázdne (riadok 4);
  - tretí prípad: tvár s odtlačkom na `<tmp>/open/d.jpg` (súbor existuje) a zámok znova → Ján JE s jednou
    tvárou (riadok 1), `unembeddedPaths` neobsahuje cestu v `lock`.
  Stráži, že `PeopleIndex.build` naozaj volá `withUnembedded` a že výsledok prejde cez `filterPersons`
  (statická kontrola 3.6 bod 11 stráži len poradie v texte). Ak Room v Robolectric nejde, napíš to do
  `not_verified` a nechaj čisté testy.
- Testy z rozhodnutí, oddiel 5: tento krok pokrýva časť „osoba skrytá" (R10a). Celý scenár presunu do zámku
  príde v kroku 3.

## Overenie
Gradle len cez `<scratchpad>/tools/gw.sh`
na pozadí a blokujúce čakanie podľa SPOLOCNE.md. Pracovná kópia = `…/wt69/tvare`.
1. Počas práce: `gw.sh <kópia> :app:compileFossDebugKotlin :app:testFossDebugUnitTest
   --tests 'org.fossify.gallery.faces.*' --tests 'org.fossify.gallery.conventions.*'`.
2. Na konci: `gw.sh <kópia> :app:testFossDebugUnitTest :app:detekt`.
3. Dymové v oboch režimoch: `gw.sh <kópia> :app:testFossDebugUnitTest -Pui --tests 'org.fossify.gallery.ui.*'` a
   `gw.sh <kópia> :app:testFossReleaseUnitTest -Pui -Pandroid.onlyEnableUnitTestForTheTestedBuildType=false
   --tests 'org.fossify.gallery.ui.*'`.
4. `git -C <kópia> status --short app/schemas` – prázdny.
5. Commit po celkoch (napr. „rozsah a ScopeWork", „R10a", „statický test"), push `origin tvare-zamok`.

## Čo vrátiť
Podľa dodatku (`zadaniaTvare/SPOLOCNE.md`, posledný oddiel) a navyše:
- počet funkcií v inventári a zoznam funkcií, ktoré si zaradil mimo prílohy A (s druhom a dôvodom);
- `KNOWN_GAPS` po kroku (má zodpovedať zmluve 3.7);
- počet miest, ktoré `IndexingFailRunTest` kontroluje pred a po presune pomocníkov;
- ktorý vstup dáva v `classify` vetvu bez modelu;
- `not_verified`: správanie na telefóne (osoba s tvárami bez odtlačku počas prepočtu); výkon `getFacesByIds`
  pri veľkej knižnici; či obal kontextu v Robolectricu zhodí `build` tak, ako v appke;
- `OUTSIDE_READS` po kroku s dôvodmi a funkcie bez stráže (tie aj do `found_outside`);
- meno súboru nastavení, pre ktorý hádže `unreadableScope` (bod 7);
- `changelog`: „Ľudia: osoba, ktorej všetky fotky sú v zamknutom priečinku, sa už neukáže ani vtedy, keď jej
  tváre ešte čakajú na spracovanie." a poznámka k nej (O4): „Ak má osoba fotku v zamknutom priečinku a jej
  ostatné fotky ešte čakajú na spracovanie tvárí, ukáže sa až po spracovaní alebo po zrušení zámku."

## Príloha A – inventár dnes a záznamy `ENTRIES` pre krok 1
Zistené skriptom nad `fc9e04859` (rovnaké pravidlá ako zmluva 3.2). Súkromné funkcie záznam nemajú, súdia sa
podľa volajúcich (zmluva 3.4); sú tu v zátvorke pre kontrolu.
- `PRIMITIVE` (meno je v `READS`): `UprightDecoder.decode`, `UprightDecoder.uprightSize`,
  `UprightDecoder.isTransformed`, `FullResCrop.open` (`openOrNull`, `rotationOf`), `RelinkData.rawGeometry`,
  `FaceTakenAt.of`, `FaceTakenAt.batch` (`fromExif`), `FaceStore.detectAndInsert`, `FaceMultiScale.extraFaces`,
  `FamilyFaces.readPhotoGeometry`, `FamilyFaces.geometryOf`, `FamilyFaces.localBoxes`, `FamilyFaces.uprightBox`,
  `FamilyFaces.verifyNow`.
- `PRIMITIVE` s dôvodom: `FullResCrop.crop` (`decoder`) – inštancia vzniká len cez `FullResCrop.open`.
- `UI_FILTERED`:
  - `FaceCropLoader.load` (`decodeCrop`, `decodeCropRegion`) – pattern `FaceCropLoader.load(`, volajúci
    `activities/PersonActivity.kt`, `adapters/FaceTagAdapter.kt`, `adapters/PeopleAdapter.kt`,
    `adapters/PersonFacesAdapter.kt`, `dialogs/DecideFacesDialog.kt`; obrazovky ukazujú len viditeľné tváre;
  - `FaceContextLoader.load` (`render`) – `FaceContextLoader.load(`, `adapters/FaceTagAdapter.kt`;
  - `PhashIndexer.computeHash` (`decode8x8`) – `computeHash(`, `family/BundleBuilder.kt`,
    `family/LocalPhotoFinder.kt`; volajúci posielajú len povolené fotky (neoverené v tomto kroku, over a napíš);
  - `PhotoQuality.analyze` (`decode`) – pattern `PhotoQuality(`, volajúci `helpers/CompareAnalysis.kt`;
    porovnanie fotiek, ktoré vybral používateľ; `analyze` dnes podľa grepu nikto nevolá (neoverené).
- `USER_ACTION`: `FaceRotation.snapshot`, `FaceRotation.onRotated` (`rotateFaces`, `exifOrientation`) –
  `extensions/Activity.kt`; `OcrIndexer.textForPhoto` – `activities/ViewPagerActivity.kt`.
- `NOT_PHOTO`: `PicasaImportService.import` (`copyZip`, `embedEntry`) – zip importu z Picasy, nie knižnica;
  `FaceEmbedder.loadModel` (súkromná, volá ju inicializácia vlastnosti `interpreter`) – súbor modelu.
- `GATED`, prejdú: `FaceIndexer.index` (`indexPhoto`, `decodeDownscaled`), `GeoIndexer.index` (`videoLatLon`),
  `OcrIndexer.index` (`indexPhoto`, `decodeDownscaled`), `QrIndexer.index` (`decodeDownscaled`),
  `FamilyFaces.refFor`.
- `GATED` v `KNOWN_GAPS`: `FaceRelinker.relink` (`relinkMissing`, `apply`, `transferAssignments`,
  `findCandidates`, `candidate`), `RelinkData.precomputeKeys`, `FamilySync.prepareFaceKeys`, `RefreshFaces.run`
  (`refreshPhoto`), `RefreshFaces.refreshPaths` (`refreshAll`, `refreshOne`), `RefreshFaces.repairUnembedded`
  (`repairPhoto`, `repairDecoded`), `FaceMetaBackfill.run` (`runAll`, `fillMeta`, `fillQuality`),
  `FamilyFaces.findFace`, `FaceReembedV2.run` (`migrate`, `runRound`, `processPhoto`, `decode`).
- Vlastné riadky vo `WORK` alebo `RELIABLE`, a preto aj v `KNOWN_GAPS`, majú aj súkromné funkcie
  `FaceRelinker.findCandidates`, `RefreshFaces.refreshAll`, `FaceMetaBackfill.runAll`, `FaceReembedV2.migrate`,
  `FaceReembedV2.runRound` a funkcia mimo inventára `FaceIndexer.maybeRepairUnembedded`.
