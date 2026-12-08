# Línia „Tváre a zamknuté priečinky" – krok 2 z 8: preklopenie a kľúče
Kľúč línie: `tvare` · vetva: `tvare-zamok` · pracovná kópia:
<scratchpad>/wt69/tvare (vytvoril ju krok 1).

## Cieľ
Relinker (preklopenie presunutých fotiek) a dopočítanie obsahových kľúčov prestanú čítať súbory v zamknutých
a vylúčených priečinkoch: rozsah sa skontroluje na kandidátovi PRED stat aj pred rozpočtom. K tomu tri opravy
z oponentúry: kľúč hneď po prepísaní fotky v appke (nález 4), položka fronty po otočení ide za preklopenou
fotkou (nález 5) a presunutá fotka s chýbajúcimi údajmi sa vráti do dopĺňania (N11, P7).

## Podklady na prečítanie
Cesty sú v <scratchpad>/.
1. `zadania69/SPOLOCNE.md` a `zadaniaTvare/SPOLOCNE.md` (dodatok línie; pri rozdiele platí dodatok).
2. `zadaniaTvare/zmluva.md` – oddiel 2 (časť „Krok 2"), 3.6 bod 12, 3.7, 3.8, 5.1, 9. Mená odtiaľ nemeň.
3. `diag/tvare-zamok/rozhodnutia-veduceho.md` – oddiel 0 (Z1, Z2), R1, R2, R7, R8, nálezy 4, 5, N11 v oddiele 3,
   oddiel 9 (P1, P6, P7 a posledný odsek o `Transfer`), oddiel 10 (O1), oddiel 11 (T2, T4, T8, T10).
4. `zadaniaTvare/mapa-presuny.md` – časť 1 (relinker krok za krokom), 1.6, časť 5 (nálezy 4, 5, N11).
   Časť 4 (R12) NEPLATÍ: R12 padlo (P1).
Skratky: `K/` = `app/src/main/kotlin/org/fossify/gallery/`, `T/` = `app/src/test/kotlin/org/fossify/gallery/`.

## Východiskový stav
Overené na `rel-0.69` @ `6cde62900`; súbory `faces/`, `family/`, `extensions/` sú zhodné s `fc9e04859`.
Z kroku 1 (mená podľa zmluvy):
- `Visibility.loaded`, `IndexScope.reliable`; `ScopeWork.split` (`K/faces/ScopeWork.kt`).
- Statický test `T/conventions/FaceScope*` s `ENTRIES`, `WORK`, `RELIABLE`, `KNOWN_GAPS`, `TASK_ENTRIES` podľa
  zmluvy 3.7 a 3.8 (riadky kroku 1). V `KNOWN_GAPS` sú okrem iného `FaceRelinker.relink`,
  `FaceRelinker.findCandidates`, `RelinkData.precomputeKeys`, `FamilySync.prepareFaceKeys`.
- `Person.unembeddedPaths`, `PersonGrouper.unembeddedIds` / `withUnembedded`, `visiblePerson` podľa R10a.
Kód, ktorý tento krok mení:
- `K/faces/FaceRelinker.kt`:
  - `relink(context, dao, running)` volá `IndexStatus.reallyMissingTester` (len stat a MediaStore), potom
    `relinkMissing`, `RelinkData.precomputeKeys` a na konci `FaceRefreshQueue.processAsync`. Celé je v `try`.
  - `findCandidates`: `RelinkData.queryImagesWithSize` (celý MediaStore) + `RelinkData.hiddenTwin` → `candidate`
    (stat, `keys.keyFor` = bajty súboru) pre KAŽDÝ riadok, aj v zámku.
  - `apply`: pri `Action.Move` po úspešnom `move` volá `keys.forget(old)` a `keys.keyFor(new)`; pri `Transfer`
    `transferAssignments` → `RelinkData.rawGeometry(new)` (hlavička, EXIF). Frontu ani `face_meta_pass_at` nemení.
- `K/faces/RelinkData.kt` `precomputeKeys`: filter `File.isFile && known != (length, mtime)` pre všetky cesty
  s tvárami, potom `take(budget)` (300, pri nabíjaní `Int.MAX_VALUE`). Bez rozsahu.
- `K/family/FamilySync.kt` `prepareFaceKeys(force)`: `keyFor` pre každú cestu s tvárami, ktorá je súbor.
  Volajú ju `retryPending` (najviac raz za 10 min) a `PeopleBackup.restore` (`force = true`).
- `K/faces/FaceRotation.kt` `onRewritten`: `forgetCaches` (zmaže riadok `content_keys`) → pri tvárach
  `FaceRefreshQueue.add`. Kľúč nepočíta (na rozdiel od `rotateFaces`). Volajú ju `extensions/Activity.kt`
  (`saveRotatedImageToFile`) a `activities/EditActivity.kt` (`saveBitmapToFile`).
- `K/faces/FaceRefreshQueue.kt`: súkromné `update(app, change)` pod `lock`; `change` vracia, či zapísať.
- `K/faces/FaceMetaBackfill.kt` `run`: na konci úspešného behu `putLong(KEY_PASS_AT, startedAt)` bez ohľadu na
  to, čo sa medzitým zmenilo. `isPending` = `passAt == 0 || countNewNeedingMeta(passAt) > 0`.

**Medzistav po tomto kroku a pravidlo zlúčenia (záväzné):** fotka presunutá DO zamknutého alebo vylúčeného
priečinka sa relinkerom nepreklopí. Tváre ostanú na starej chýbajúcej ceste, osoba sa ukáže sivo „fotky sa
nenašli" a ponúkne zmazanie, hoci fotky sú v zámku. Dnes relinker fotku v zámku prečíta, preklopí a osoba
ostane skrytá. Pri presune V APPKE by tak samotný krok 2 nechal appku horšiu než dnes. Preto (T2):
- Línia sa do vydávanej vetvy zlučuje LEN CELÁ (dodatok `zadaniaTvare/SPOLOCNE.md`, „Línia"). Kroky 2 a 3 sa
  nikdy nezlučujú ani nevydávajú oddelene. Push kroku 2 na `origin/tvare-zamok` je v poriadku; krok 3 ide hneď
  po ňom.
- Medzistav medzi commitmi krokov 2 a 3 je povolená výnimka z pravidla „po každom kroku nie horšie než dnes".
  Krok 2 ju uvedie vo výsledku v `risks` (jednou vetou: čo je horšie a že to krok 3 opraví).
- Pre presun MIMO appky je sivá osoba známe obmedzenie (dodatok SPOLOCNE, „Známe obmedzenia línie", bod 1).
  Krok 3 ho nemení.
- Variant „krok 2 ponechá čítanie kandidáta v zámku, kým nepríde krok 3" neexistuje: porušil by Z1.

## Body práce
1. **Príprava.** `git -C <kópia> fetch origin`. Ak sa `origin/rel-0.69` od vzniku vetvy pohol, neprebázuj;
   napíš to do výsledku a pokračuj.

2. **`K/faces/ScopeWork.kt`** – pridaj presne podľa zmluvy (oddiel 2, „Krok 2"):
   - `fun keysToCompute(paths: Iterable<String>, allows: (String) -> Boolean, stale: (String) -> Boolean,
     budget: Int): Sequence<String>` – lenivá postupnosť v poradí vstupu: najprv `allows`, potom `stale`, potom
     najviac `budget` ciest. `allows` najviac raz na cestu. `stale` sa pre cestu mimo rozsahu nevolá. Cesta mimo
     rozsahu ani „nezastaraná" cesta rozpočet neminie. Po `budget` nájdených sa `stale` už nevolá. `budget <= 0`
     → prázdna postupnosť bez volania lambd. Nič sa nevyhodnotí, kým volajúci postupnosť nečíta.
   - `fun passAtAfterRun(genBefore: Long, genNow: Long, startedAt: Long): Long?` – `startedAt`, keď
     `genBefore == genNow`, inak `null` (nezapisovať).

3. **Relinker – rozsah na kandidátoch (R1, R2).** `K/faces/FaceRelinker.kt`:
   - `relink`: podpis bez zmeny. Na začiatku `try` vytvor `val scope = IndexScope(app)` a podaj ho
     `relinkMissing` → `findCandidates` a `apply` (súkromné funkcie smú mať parameter `IndexScope`, zmluva 3.4).
   - Chýbajúce (staré) cesty sa podľa rozsahu NEFILTRUJÚ. Fotka presunutá zo zámku von sa musí preklopiť
     ako dnes; zo starej cesty sa číta len DB a stat (R1).
   - `findCandidates(…, scope, …)`: riadky z `RelinkData.queryImagesWithSize` a `RelinkData.hiddenTwin` idú
     cez `ScopeWork.split(riadky, { it.second }, scope::allows)` a ďalej (`takeWhile { running() }`,
     `candidate`) LEN `inScope`. Volanie `queryImagesWithSize` a `hiddenTwin` smie byť v tele `findCandidates`
     len v argumentoch volania `ScopeWork.split` (kontrola `WORK`, zmluva 3.6 bod 3). Ak potrebuješ zoskladať
     dvojičky (`known`), urob to vnútri argumentu alebo v súkromnom pomocníkovi, ktorý nič nestatuje.
     Kandidát mimo rozsahu sa nestatuje, nečíta a do `RelinkPlanner.plan` nevstúpi, takže zhodu nerobí
     nejednoznačnou (R2): kópia v zámku + kópia v rozsahu = preklopí sa na kópiu v rozsahu.
   - `apply(…, scope)`: ako PRVÚ vec (pred `getFacesForPath`, `keyFor(new)` aj `transferAssignments`)
     `if (!scope.allows(newPath)) return Outcome.SKIPPED`. Je to poistka; kandidáti sú už filtrovaní.
   - `RelinkPlanner.plan`, `decide`, `move` a zápis `faces_relink_transferred` v `relinkMissing` sa NEMENIA.
     `transferAssignments` mení len návratovú hodnotu (bod 3a).

3a. **T10 – prenos bez rozmerov sa zopakuje.** Dnes `transferAssignments` pri `RelinkData.rawGeometry(newPath)
   == null` skončí bez práce a `apply` aj tak vráti `Outcome.TRANSFERRED`; `relinkMissing` pár zapíše do
   `faces_relink_transferred` a už ho neskúsi. (Vedúci v T10 menuje `relinkOne`; v strome `6cde62900` je to
   `FaceRelinker.apply`.) Zmena:
   - `transferAssignments(…): Boolean` – `false` LEN vtedy, keď `rawGeometry(newPath)` je `null` (nič sa
     nezapísalo). Prázdne `pairs` a úspešný zápis → `true` (ako dnes, opakovanie by nič nezmenilo).
   - `apply`, vetva `Transfer`: `if (transferAssignments(…)) Outcome.TRANSFERRED else Outcome.SKIPPED`.
   - Mená sa dnes nestratia (ostanú na starých záznamoch), len sa neprenesú. Po oprave sa prenesú pri behu,
     keď sa súbor dá prečítať.

4. **Kľúče s rozsahom.**
   - `K/faces/RelinkData.kt` `precomputeKeys(app, keys, paths, running)`: podpis bez zmeny. Vnútri
     `val scope = IndexScope(app)` a výber cez `ScopeWork.keysToCompute(paths, scope::allows, stale, budget)`,
     kde `stale = { p -> val f = File(p); f.isFile && known[p] != (f.length() to f.lastModified()) }` a
     `budget` ako dnes (`PRECOMPUTE_BUDGET`, pri nabíjaní `Int.MAX_VALUE`). Potom `.takeWhile { running() }
     .forEach { keys.keyFor(it) }`. Slovo `paths` nesmie byť v tele mimo argumentov `keysToCompute` (`WORK`).
     Dotaz `SELECT path, size, mtime FROM content_keys` ostáva.
   - `K/family/FamilySync.kt` `prepareFaceKeys(force)`: interval `KEY_PASS_INTERVAL_MS` a `lastKeyPassAt`
     bez zmeny. Výber: `val scope = IndexScope(app)` a `ScopeWork.keysToCompute(<faceDao>.getPathsWithFaces(),
     scope::allows, { File(it).isFile }, Int.MAX_VALUE).forEach { keys.keyFor(it) }`. Rozsah platí AJ pri
     `force = true` z obnovy zálohy (R8, žiadna výnimka). `getPathsWithFaces` len v argumente (`WORK`).
   - Pri `!scope.reliable` je `allows` vždy `false`: nič sa nespočíta, nič sa nezapíše. Žiadna z týchto funkcií
     nezapisuje „hotovo", preto netreba vlastnú kontrolu `reliable` (do `RELIABLE` nepatria).

5. **Nález 4 – kľúč hneď po prepísaní.** `K/faces/FaceRotation.kt` `onRewritten`: po `forgetCaches` a pri
   `faceCount > 0` najprv `ContentKeyStore(FamilyDatabase.getInstance(app).contentKeyDao()).keyFor(path)`
   vo vlastnom `try` (chyba kľúča nesmie zastaviť zaradenie do fronty), potom `FaceRefreshQueue.add`.
   Fotke bez tvárí sa kľúč nepočíta. Je to akcia používateľa nad fotkou, ktorú appka práve sama zapísala (Z1,
   bod 3), aj keď je v zámku. Rozpoznávanie tvárí sa tu nespúšťa (R7). Ak výpočet vytiahneš do pomocníka
   spoločného s `rotateFaces`, statická kontrola musí hľadať jeho meno (mapa 5, nález 4).

6. **Nález 5 a R7 – fronta ide za fotkou.**
   - `K/faces/FaceRefreshQueue.kt`: `fun rename(context: Context, oldPath: String, newPath: String)` pod tým
     istým `lock` cez `update`. Keď `oldPath` vo fronte nie je, nespraví nič a nezapíše nič. Keď je, odstráni
     ho a pridá `newPath`; zápis nastane aj vtedy, keď `newPath` vo fronte už bol (pozor: dnešný vzor
     `it.remove(a) && it.add(b)` by v tom prípade nezapísal nič a stará cesta by ostala). `oldPath == newPath`
     → nič. `processAsync` nevolaj (spracuje sa pri najbližšom `relink` alebo `add`; žiadny nový spúšťač).
   - `FaceRelinker.apply`, vetva `Move`, po `move(...) == true`: `FaceRefreshQueue.rename(app, oldPath,
     newPath)`. Potom ako dnes `keys.forget(oldPath)` a `keys.keyFor(newPath)`. Položka vo fronte pre cestu mimo
     rozsahu tam ostane, kým sa nevráti do rozsahu (spracovanie fronty s rozsahom robí krok 4).
   - P6 – sprísnenie `RefreshFaces.refreshAll` („chýbajúca cesta je vybavená, len keď na nej nie sú tváre")
     NEROB. Dôvod: zmazaná fotka s tvárami (Kôš aj natrvalo) svoje riadky `faces` nikdy nestratí
     (`IndexStatus.cleanupIndexes` tabuľku `faces` neupratuje), takže by jej položka ostala vo fronte navždy a
     `processAsync` by ju skúšal pri každom `relink`. Súbeh opíš v rizikách (bod 9).

7. **N11 a P7 – presunutá fotka sa vráti do dopĺňania údajov.** `K/faces/FaceMetaBackfill.kt`:
   - nová súkromná konštanta `KEY_MARK_GEN = "face_meta_mark_gen"` (Long, len rastie, nikdy sa nenuluje; O1).
   - `fun markPending(context: Context)`: pod `synchronized(this)` (zámok objektu `FaceMetaBackfill`) jedným
     `edit()` zapíše `face_meta_pass_at = 0` a `face_meta_mark_gen = predošlá + 1`.
   - `run`: v bloku na pozadí pred `startedAt` prečítaj pod `synchronized(this)` `genBefore`. Po úspešnom
     `runAll` (`finished == true`) pod `synchronized(this)` prečítaj `genNow` a zapíš
     `ScopeWork.passAtAfterRun(genBefore, genNow, startedAt)`, len keď nie je `null`. Pri `null` sa
     `face_meta_pass_at` nemení (ostane 0 a `isPending` spustí ďalší beh). Priame
     `putLong(KEY_PASS_AT, startedAt)` v `run` už nebude. Porovnať samotný `face_meta_pass_at` nestačí
     (`markPending` zapisuje 0 a beh mohol začať tiež s 0).
   - `isPending`, `runAll` a výber ciest sa v tomto kroku NEMENIA (rozsah v dopĺňaní je krok 5).
   - Volanie: `FaceRelinker.apply`, vetva `Move`, po úspechu: `FaceMetaBackfill.markPending(app)`, keď
     `scope.allows(newPath)` a niektorá zo starých tvárí (`oldFaces`, sú v pamäti) potrebuje údaje.
     Podmienku zhodnú s dotazom `FaceDao.countNewNeedingMeta` (`quality IS NULL OR taken_at IS NULL OR
     box_space = 0`) daj do čistej funkcie `RelinkPlanner.needsMeta(faces: List<FaceEntity>): Boolean`
     (zmluva 5.1). `FaceRefreshQueue.rename` aj `markPending` vo vlastnom `try`:
     chyba v nastaveniach nesmie zmeniť výsledok `Outcome.MOVED` (presun v DB už prebehol).

8. **Statický test** (`T/conventions/FaceScopeInventory.kt`, `FaceScopeStaticTest.kt`):
   - z `KNOWN_GAPS` vymaž `FaceRelinker.relink`, `FaceRelinker.findCandidates`, `RelinkData.precomputeKeys`,
     `FamilySync.prepareFaceKeys` (zmluva 3.7). Test ťa k tomu donúti („odstráň z KNOWN_GAPS"). Iné medzery
     ostávajú; ak niektorá prejde, nevymazávaj ju potichu – napíš, prečo prešla.
   - `KNOWN_GAPS_CAP` zníž o 4 (zmluva 3.6 bod 15, T30).
   - `ENTRIES`: `FaceRotation.onRewritten` je po bode 5 v inventári (`keyFor(`). Druh `USER_ACTION`, `pattern`
     `FaceRotation.onRewritten(`, `callers` = `extensions/Activity.kt`, `activities/EditActivity.kt`, dôvod
     „akcia používateľa: appka práve prepísala otvorenú fotku, len kľúč (Z1 bod 3, nález 4)".
   - `TASK_ENTRIES` (zmluva 3.8, krok 2): `FaceRefreshQueue.rename` – `FaceRefreshQueue.rename(` –
     `faces/FaceRelinker.kt`; `FaceMetaBackfill.markPending` – `FaceMetaBackfill.markPending(` –
     `faces/FaceRelinker.kt`.
   - zmluva 3.6 bod 12: telo `FaceRotation.onRewritten` obsahuje `forgetCaches(`, za ním `keyFor(` a za ním
     `FaceRefreshQueue.add(` (poradie podľa posunu v texte bez komentárov). Telo `rotateFaces` naďalej
     obsahuje `keyFor(`.
   - T10 (záložná stráž k testu nižšie): v tele `FaceRelinker.apply` vetva s `transferAssignments(` obsahuje
     aj `Outcome.SKIPPED`; `transferAssignments` má návratový typ `Boolean`.
   - navyše (stráž poistky z bodu 3 a P7): v tele `FaceRelinker.apply` je prvé `scope.allows(` pred prvým
     `keyFor(` aj pred `transferAssignments(`; telo `FaceMetaBackfill.run` obsahuje `passAtAfterRun(` a
     neobsahuje `KEY_PASS_AT, startedAt`. Hlásenie pri zlyhaní: súbor, funkcia, čo chýba.
   - Ak analyzátor zaradí do inventára ďalšiu funkciu (napr. pomocníka z bodu 3), zaraď ju podľa zmluvy 3.5
     a napíš ju do výsledku.

9. **Riziká – zapíš do výsledku, nekóduj:**
   - súbeh fronty (P6): `processAsync` vezme zoznam, `refreshAll` vyhodnotí starú cestu ako chýbajúcu =
     vybavenú a `removeAll(done)` ju zmaže; ak `rename` príde až po `removeAll`, nič nenájde a položka sa
     stratí. Okno je krátke (dve úlohy na pozadí naraz). Dôsledok = dnešný stav (rámčeky sa samy neopravia).
   - medzistav medzi krokmi 2 a 3 (T2): povolená výnimka, uveď ju (časť „Medzistav" vyššie).
   - fotka, ktorá sa dostala do zámku skôr, než dostala kľúč (rozpočet 300 na batérii), kľúč počas zámku
     nedostane. Ak ju niekto počas zámku presunie von MIMO appky, relinker ju nenájde a indexer ju na novej
     ceste deteguje nanovo. Mená ostanú na starej ceste, nestratia sa, ale samy sa nevrátia.
   - obnova zálohy osôb počas zámku (`PeopleBackup.restore` → `prepareFaceKeys(force = true)`): fotkám v zámku
     bez kľúča sa kľúč nespočíta. Ručné priradenia čakajú v operáciách; automatické priradenia, „nie je to on"
     a odložené (`PeopleBackupExtras.plan`) sa pre ne neobnovia. Vetu v hlásení po obnove pridá až krok 6 (R9b,
     M10). Záloha ostáva, obnova sa dá zopakovať po odomknutí.

## Čo NEMENIŤ
- `IndexScope.allows`, `VisibilityRules`, `Visibility` (okrem toho, čo pridal krok 1). Rozsah je „zamknuté a
  vylúčené"; skryté fotky a `.nomedia` patria do rozsahu (M9). `RelinkData.hiddenTwin` ostáva.
- `IndexStatus.reallyMissingTester`, `RelinkPlanner.plan`, `decide`, `collides`, `transferPairs`,
  `FaceRelinker.move`, `transferIgnored`, `faces_relink_transferred`. Telo `transferAssignments` okrem
  návratovej hodnoty (bod 3a).
- `FaceRefreshQueue.add`, `processAsync`, `RefreshFaces.*` (krok 4). `FaceMetaBackfill.isPending`, `runAll`
  (krok 5). `FamilyFaces.*` (krok 6). `FaceReembedV2`, `EmbedVersionRules` (krok 7).
- `FaceIndexer.index` (volá `relink` pred vlastným `IndexScope`; relinker si rozsah vytvorí sám).
- Nič z R12 (P1): žiadny druhý prechod relinkera, žiadne párovanie podľa mena, veľkosti a času, žiadne
  `NewKey`, prefs `faces_relink_unverified` ani `faces_relink_rejected`. `NewKey` a `mayTransfer` sú až v kroku 3.
- Room entity, stĺpce, verzie; `app/schemas`. Texty (krok 2 žiadne nové nemá).
- Očakávania dnešných testov (`RelinkPlannerTest` a ostatné) ostávajú.

## Testy
Každý test musí zlyhať, keď sa rozhodnutie, ktoré stráži, pokazí. V KDoc napíš, čo stráži.
- `T/faces/ScopeWorkTest.kt`, `keysToCompute`:
  - cesty `[/z/1, /ok/a, /z/2, /ok/b, /ok/c]`, `allows` pustí `/ok/`, `budget = 2` → `[/ok/a, /ok/b]`; počítadlo
    `stale` neobsahuje `/z/1` ani `/z/2` (R1: stat až po rozsahu) a neobsahuje `/ok/c` (po rozpočte stop);
  - `stale = false` pre `/ok/a` → rozpočet neminie, výsledok `[/ok/b, /ok/c]` (stráži „len zastarané");
  - `allows` sa na každú cestu zavolá najviac raz; pred čítaním postupnosti sa nezavolá nič (lenivosť –
    volajúci ju zastavuje cez `running`);
  - `budget = 0` → prázdne, žiadne volanie; `allows = { false }` (nespoľahlivý rozsah) → prázdne a `stale` sa
    nezavolá ani raz (stráži „žiadny zápis pri nespoľahlivom rozsahu").
- `T/faces/ScopeWorkTest.kt`, `passAtAfterRun` (P7, test súbehu čistou funkciou): `(5, 5, 1000)` → `1000`;
  `(5, 6, 1000)` → `null`; scenár „beh začal s gen 0 a `pass_at` 0, počas behu `markPending` → gen 1" →
  `null` (stráži, že porovnanie generácie zachytí aj zápis nuly na nulu).
- `T/faces/RelinkPlannerTest.kt`:
  - R2: chýbajúca cesta s kľúčom `k`; kandidáti `/ok/a` (`k`) a `/zamok/b` (`k`); `ScopeWork.split` s
    `allows` pre `/ok/` a `RelinkPlanner.plan(missing, split.inScope)` → jedna zhoda `/ok/a`. Ten istý vstup
    bez rozdelenia → žiadna zhoda (dnešné správanie, stráži, že test meria rozdiel);
  - P1 (presun správcom súborov do zámku): jediný kandidát je v zámku → po rozdelení žiadna zhoda (mená sa
    nikam nepreklopia); po „zrušení zámku" (`allows` pustí všetko) → zhoda s ním (vráti sa bežným relinkerom);
  - `needsMeta`: tvár so všetkými údajmi → `false`; každá z `quality = null`, `takenAt = null`,
    `boxSpace = FaceBoxSpace.UNKNOWN` sama → `true`; prázdny zoznam → `false`.
- T10, test správania (povinný): `T/ui/FaceRelinkTransferTest.kt` (Robolectric, `-Pui`). Chýbajúca cesta
  `/…/stara.jpg` s pomenovanou tvárou a kľúčom `k`; kandidát `<tmp>/Fotky/nova.jpg` s tým istým kľúčom
  (`content_keys`) a s vlastnou tvárou s odkazom (aby `decide` dal `Transfer`), súbor nie je obrázok (rozmery
  sa nedajú prečítať, `rawGeometry == null`). Po `FaceRelinker.relink` nie je pár vo
  `faces_relink_transferred`. Potom súbor nahraď skutočným JPEG-om (`SmokeFixtures`), uprav riadok
  `content_keys` na nový stat a spusti `relink` znova → pár tam je. Dnešný kód pár zapíše hneď → test zlyhá.
  Či Robolectric s `FakeMediaStore` dá kandidáta z `RelinkData.queryImagesWithSize`, je neoverené. Ak nie,
  nevymýšľaj nové verejné meno: ostane statická stráž z bodu 8, test zapíš do `not_verified` s dôvodom.
- `T/ui/FaceQueueMarkTest.kt` (Robolectric, beží len s `-Pui`; potrebuje `SharedPreferences`):
  - `rename`: fronta `{/a, /x}` zapísaná priamo do `galeria_faces`/`faces_refresh_pending` → `rename(/a, /b)`
    → `{/b, /x}`; fronta bez `/a` → `rename(/a, /b)` nezmení nič a `/b` nepribudne; fronta `{/a, /b}` →
    `rename(/a, /b)` → `{/b}` (stráži chybu vzoru `remove && add`);
  - `markPending`: `face_meta_pass_at = 123`, `face_meta_mark_gen = 4` → po volaní `0` a `5`; dve volania →
    gen `6` (len rastie).
  - nález 4, správanie (nielen poradie v texte): skutočný JPEG cez `SmokeFixtures` na `<tmp>/Fotky/a.jpg`,
    tvár na tej ceste (`FaceDao.insertFaces`), v `content_keys` starý riadok s inou veľkosťou alebo časom
    (`FamilyDatabase.getInstance(app).contentKeyDao().upsert`). `FaceRotation.onRewritten(app, cesta)` volaj
    z iného vlákna (`Thread { … }.join()`, `runOffMain` vtedy beží hneď). Očakávané:
    `contentKeyDao().get(cesta)` vráti riadok so `size == File.length()`, `mtime == File.lastModified()` a
    neprázdnym kľúčom; cesta je vo `faces_refresh_pending`. Druhý prípad: fotka bez tvárí → riadok nevznikne
    (`get == null`, `forgetCaches` ho zmazal) a fronta sa nezmení. Dnešný kód riadok len zmaže → test zlyhá.
- `T/conventions/FaceScopeStaticTest.kt`: kontroly z bodu 8 (bod 12 zmluvy, `apply`, `run`, `TASK_ENTRIES`,
  `ENTRIES` pre `onRewritten`, zmenšené `KNOWN_GAPS`). `FaceScopeAnalyzerTest`: jeden samotest pre bod 12
  (`keyFor(` za `FaceRefreshQueue.add(` → hlásenie; v správnom poradí → nič).
- Testy z rozhodnutí, oddiel 5, ktoré pokrýva tento krok: „presun správcom súborov do zámku → osoba sivo,
  mená sa nikam nepreklopia" (RelinkPlannerTest P1 + `visiblePerson` riadok 3 z kroku 1); „otočenie fotky
  v zámku, presun von" – časť nález 4 (statická kontrola a test správania v `FaceQueueMarkTest`) a nález 5
  (`rename` + volanie v `apply` stráži `TASK_ENTRIES`); „nespoľahlivý rozsah → žiadny zápis" pre relinker a kľúče
  (`keysToCompute` s `{ false }`).
  Presun v appke (R11) a premenovanie priečinka sú v kroku 3.

## Overenie
Gradle len cez `<scratchpad>/tools/gw.sh`
na pozadí a blokujúce čakanie podľa SPOLOCNE.md. `<kópia>` = `…/wt69/tvare`.
1. Počas práce: `gw.sh <kópia> :app:compileFossDebugKotlin :app:testFossDebugUnitTest
   --tests 'org.fossify.gallery.faces.*' --tests 'org.fossify.gallery.conventions.*'`.
2. Nový Robolectric test: `gw.sh <kópia> :app:testFossDebugUnitTest -Pui
   --tests 'org.fossify.gallery.ui.FaceQueueMarkTest'`.
3. Na konci: `gw.sh <kópia> :app:testFossDebugUnitTest :app:detekt`.
4. `git -C <kópia> status --short app/schemas` – prázdny.
5. Commit po celkoch (napr. „relinker a kľúče s rozsahom", „kľúč po úprave, fronta a dopĺňanie po presune",
   „statický test kroku 2"), push `origin tvare-zamok`.

## Čo vrátiť
Podľa dodatku (`zadaniaTvare/SPOLOCNE.md`, posledný oddiel) a navyše:
- `known_gaps`: `KNOWN_GAPS` po kroku a štyri vymazané kľúče;
- `contract_deviations`: každé meno alebo podpis mimo zmluvy (`RelinkPlanner.needsMeta` a návrat `Boolean`
  z `transferAssignments` už v zmluve sú, 5.1);
- funkcie, ktoré analyzátor po zmene zaradil do inventára (s druhom);
- riziká z bodu 9 (súbeh fronty, medzistav T2, fotka v zámku bez kľúča, obnova zálohy);
- `not_verified`: správanie na telefóne (presun z/do zámku správcom súborov, MediaStore po presune); koľko
  fotiek s tvárami v zámku ešte nemá kľúč; či `markPending` po presune spustí dopĺňanie pri najbližšom nabíjaní;
- `changelog`: „Pri hľadaní presunutých fotiek s tvárami Galéria+ už nečíta fotky v zamknutých a vylúčených
  priečinkoch."
