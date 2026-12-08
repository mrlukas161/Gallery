# Tváre a zamknuté priečinky – návrh opravy (N2, D10)

Strom: vetva `rel-0.69` @ `fc9e04859`. Cesty sú relatívne k `app/src/main/kotlin/org/fossify/gallery`.
Odkaz = súbor + funkcia, číslo riadku je len pomôcka. Nič som nespúšťal ani nemenil. Na telefóne nič.
Podklady: `mapa-ulohy.md`, `mapa-viditelnost.md` (kolegovia), `zamok-podpriecinky/mapa-kod.md` (N2),
`zamok-podpriecinky/rozhodnutia-veduceho.md` (D10).

## 0. Čo som si overil v kóde navyše

- Tvrdenia máp o piatich úlohách sedia s kódom (čítal som každú funkciu, ktorú tu meníme).
- `FaceModels`: modely sa načítajú až v `detector()` / `embedder()` / `landmarker()` cez `load` → `slot.require()`.
  Preskočenie bez dekódovania teda modely nenačíta ani neobsadí `HeavyGate`. V mape to bolo „neoverené".
- `Visibility` pri chybe nastavení vracia `allows = false` pre všetko. Zvonka sa to od „zakázané" rozlíšiť nedá
  (`helpers/Visibility.kt`, pole `rules`).
- T1 (`family/FamilySync.prepareFaceKeys`) a T2 (`family/FamilyFaces.findFace`, presné cesty) naozaj čítajú
  zamknuté súbory bez kontroly. Pri T2 `OpApplier` (`FaceRules.assign` / `unassign`) pri nenájdenej tvári
  operáciu odloží (`waitForPhoto` → `Decision.Defer`), nezahodí.
- `IndexStatus.all`, položka „faces": čitateľ je `getProcessedCount` (aj zamknuté), menovateľ len povolené.
  Percento môže ukázať 100 %, hoci povolené fotky ešte čakajú.
- `FaceReembedV2` pribudol 21. 10. 2026 (`e70a0239e`). Či na telefóne prepnutie už prebehlo: **neoverené**.
- Žiadna navrhnutá zmena nepotrebuje nový dotaz v `FaceDao`. Room entity, DAO aj verzie DB ostávajú.

## 1. Pravidlo jednou vetou

Úloha spracovania tvárí smie otvoriť súbor fotky (pixely, EXIF, hlavičku, bajty pre kľúč) len vtedy, keď cesta
prejde `IndexScope.allows` v tom istom behu; inak cestu preskočí bez akéhokoľvek zápisu o nej, nepočíta ju
do „ostáva" a pri ďalšom behu ju skúsi znova.

Doplnky k pravidlu:
- Preskočená cesta nie je „chýbajúca" ani „zlyhaná". Nedostane žiadny stav (`STATE_MISSING`, `STATE_FAILED`,
  značku, kľúč). Preto po odomknutí prejde normálnym výberom práce.
- Kontrola je **pred** prvým dotykom súboru vrátane stat tam, kde stat nie je nutný (rozhodnutie R1).
- Keď sa nastavenia nedajú prečítať (`IndexScope.reliable == false`), úloha, ktorá zapisuje „hotovo",
  skončí ako **nedokončená**. Nič nezapíše a počká na ďalší beh.

## 2. Spoločný základ

### 2.1 `helpers/Visibility` a `faces/IndexScope`

- `Visibility`: pridať `val loaded: Boolean get() = rules != null`. Nič iné sa nemení.
- `IndexScope`: pridať `val reliable: Boolean get() = visibility.loaded`.
- Nová inštancia `IndexScope` = snímka nastavení. Jedna na beh úlohy (pri `FaceReembedV2` jedna na kolo).
- Pozor na konflikt: `helpers/Visibility.kt` mení aj línia zámkov (zamok-1..4). Zmena je jeden riadok.

### 2.2 Nový čistý súbor `faces/ScopeWork.kt` (bez Androidu)

Malé funkcie výberu práce, aby sa dali testovať v JVM s `VisibilityRules` ako `allows`:

```kotlin
internal object ScopeWork {
    // kľúče: rozsah PRED stat a PRED rozpočtom
    fun keysToCompute(paths: List<String>, allows: (String) -> Boolean,
                      stale: (String) -> Boolean, budget: Int): List<String>
    // denná oprava: z väčšieho náhodného výberu len povolené, najviac max
    fun repairPick(paths: List<String>, allows: (String) -> Boolean, max: Int): List<String>
    // fronta po otočení: vybavená? zamknutá cesta nikdy (exists ani refresh sa nevolajú)
    fun queueSettled(path: String, allows: (String) -> Boolean,
                     exists: (String) -> Boolean, refresh: (String) -> Boolean): Boolean
    // E1: spustiť dopĺňanie?
    fun metaPending(passAt: Long, newNeeding: Int, storedSkipped: Int, currentSkipped: Int?): Boolean
}
```

Kontrola rozsahu ostáva v úlohách viditeľná (static test v časti 7 ju hľadá vo volajúcej funkcii).

## 3. Zmeny po úlohách

Pri každej úlohe: miesto, nové správanie, okraje, po odomknutí, počítadlo, zápis/mazanie.

### 3.1 `faces/FaceIndexer.index` (len prepojenie)

- **Miesto:** `index`. Vytvoriť `scope` **pred** `FaceRelinker.relink` (dnes vzniká až po ňom).
  Odovzdať ho do `FaceRelinker.relink(appCtx, dao, active, scope)` a do `maybeRepairUnembedded`.
- Výber nových fotiek (`candidates`) ostáva, ako je.
- Okraj: `scope.reliable == false` → relink nepreklopí nič, indexer nespracuje nič. Dnes rovnako pri indexeri.

### 3.2 `faces/FaceRelinker` (preklopenie presunutých fotiek)

- **Miesto:** `relink` (nový parameter `scope: IndexScope`), `findCandidates`.
- **Nové správanie:** v `findCandidates` filter `scope.allows(path)` na `(fromStore + twins)` **pred**
  `candidate(...)`. Tým sa zamknutý kandidát ani nestatuje, ani sa z neho nečíta kľúč.
- Chýbajúca (stará) cesta sa nekontroluje. Z nej sa číta len DB a stat (`IndexStatus.reallyMissingTester`).
  Kontrola na starej ceste by bola chyba: fotka presunutá zo zámku von by sa nepreklopila a indexer by ju
  detegoval nanovo (duplikáty bez mien).
- `transferAssignments` (`RelinkData.rawGeometry(newPath)`) a `apply` → `keys.keyFor(newPath)` dostávajú len
  povoleného kandidáta. Netreba ďalšiu kontrolu.
- **Okraje:**
  - Fotka presunutá **do** zámku: nepreklopí sa. Riadky ostanú na chýbajúcej ceste. Nič sa nezmaže
    (relinker staré riadky nemaže, `IndexStatus.cleanupIndexes` tabuľku `faces` neupratuje – overené).
  - Fotka presunutá **zo** zámku von: preklopí sa ako dnes. `keys.forget(oldPath)` zmaže riadok kľúča starej
    cesty vo family.db – to je dnešné správanie po úspešnom preklopení, nie dôsledok zámku.
  - Kópia v zámku + kópia v povolenom priečinku: dnes dvaja kandidáti → nič. Po zmene jeden → preklopí sa na
    povolenú kópiu. Rozhodnutie R2.
  - Fotka presunutá do zámku: osoba, ktorej všetky tváre sú na tejto ceste, sa dnes po preklopení skryje
    (`PersonGrouper.visiblePerson`, zamknuté). Po zmene ostane do odomknutia sivo „fotky sa nenašli"
    (stará cesta nie je zamknutá, len chýba). Meno sa ukáže. Dnes je meno aj tak v iných zoznamoch (T3).
- **Po odomknutí:** kandidát prejde filtrom pri najbližšom `TASK_FACES`. Kľúč starej cesty v `content_keys` ostal.
- **Počítadlo:** nemá. **Zápis/mazanie:** žiadne nové.

### 3.3 `faces/RelinkData.precomputeKeys` (dopočítanie kľúčov)

- **Miesto:** `precomputeKeys` (nový parameter `allows: (String) -> Boolean`), volanie v `FaceRelinker.relink`.
- **Nové správanie:** `ScopeWork.keysToCompute(paths, allows, stale, budget)` – najprv `allows`, potom stat
  (`File.isFile`, `length`, `lastModified` porovnané s `known`), potom `take(budget)`. Zamknuté cesty
  nezaberú rozpočet 300 a ani sa nestatujú.
- **Okraj (jediné trvalé riziko):** zamknutá fotka bez platného kľúča, ktorú niekto **počas zámku** presunie
  von správcom súborov. Relinker ju nenájde, indexer ju na novej ceste deteguje nanovo. Mená sa nezmažú,
  ale ostanú na starých riadkoch chýbajúcej cesty. Po odomknutí sa to samo neopraví.
  Zmierňuje to fakt, že dnešný kód kľúče počíta pre všetky cesty s tvárami (pri nabíjaní bez limitu).
  V čase nasadenia ich teda väčšina zamknutých fotiek s tvárami už má. Koľko nemá: **neoverené**.
- **Po odomknutí:** áno, pri najbližšom `TASK_FACES`.
- **Zápis/mazanie:** menej UPSERT do `content_keys`, nič sa nemaže.

### 3.4 `faces/RefreshFaces.run` („Prepracovať tváre", ručne)

- **Miesto:** `run`.
- **Nové správanie:** `val scope = IndexScope(appCtx)`. Ak `!scope.reliable` → `onError` s textom
  „Nastavenia priečinkov sa nedali prečítať" (nový reťazec) a koniec. Inak
  `paths = dao.getProcessedPaths().filter(scope::allows)`, `total = paths.size`.
- **Okraje:** zamknuté fotky ostanú v stave spred behu (starý rámček, `box_space`, odtlačok). Nič sa nezmaže.
  Beh sa nezasekne. Zmiešanie v1/v2 nehrozí: beh počas v2 odmieta (`tb_refresh_wait_v2`).
- **Po odomknutí:** **nie** samo. Je to ručná jednorazová akcia a preskočené fotky sú v platnom starom stave.
  Návrh: do potvrdenia `reembed_confirm` pridať vetu „Fotky v zamknutých a vylúčených priečinkoch sa
  preskočia." (rozhodnutie R6). Počet preskočených sa neukazuje (prezradil by obsah zámku).
- **Počítadlo:** `total` = len povolené (časť 4).

### 3.5 `faces/RefreshFaces.refreshPaths` → `refreshAll` (fronta po otočení, `faces/FaceRefreshQueue`)

- **Miesto:** `refreshAll`.
- **Nové správanie:** `val scope = IndexScope(appCtx)` pred slučkou. Pre cestu
  `ScopeWork.queueSettled(path, scope::allows, { File(it).exists() }, { refreshOne(...) })`.
  Zamknutá cesta nie je vybavená → ostane v prefs `faces_refresh_pending`.
- **Okraje:**
  - Zamknutá a zároveň zmazaná cesta ostane vo fronte do odomknutia. Neškodí (jeden reťazec v prefs).
  - Fronta len so zamknutými cestami: `refreshPaths` krátko drží `owner`, modely sa nenačítajú (overené).
    Ručné „Prepracovať" spustené presne v tej chvíli sa potichu nespustí – dnes rovnako.
  - Používateľ otočí zamknutú fotku po PIN-e (`FaceRotation.onRotated` → `FaceRefreshQueue.add`). Rámčeky
    tejto fotky ostanú do odomknutia nesprávne. Mená ostanú. Rozhodnutie R7.
  - Počas v2 (`staging`) sa nič nemení: preskočená fotka nezapíše nič ani do `faces_v2.db`.
- **Po odomknutí:** áno, pri najbližšom `TASK_FACES` (`FaceRelinker.relink` → `processAsync`) alebo otočení.
- **Počítadlo:** nemá.

### 3.6 `faces/RefreshFaces.repairUnembedded` (denná oprava odtlačkov)

- **Miesto:** `repairUnembedded` (nový parameter `allows`), volanie vo `FaceIndexer.maybeRepairUnembedded`.
- **Nové správanie:** `ScopeWork.repairPick(dao.getPathsWithUnembeddedFaces(maxPhotos * 3), allows, maxPhotos)`.
  Väčší náhodný výber zabráni tomu, aby zamknuté cesty zaberali miesta zo 100. Dotaz v `FaceDao` sa nemení,
  mení sa len hodnota `limit`.
- **Okraje:** pri `!scope.reliable` nevyberie nič. `faces_embed_repair_at` sa dnes zapisuje **pred** opravou,
  takže oprava sa vtedy posunie o deň. Návrh: vo `maybeRepairUnembedded` vrátiť sa pred zápisom času,
  keď `!scope.reliable`.
- **Po odomknutí:** áno, postupne (100 náhodných fotiek denne). Len tváre, ktoré detektor nájde znova.
- **Zápis/mazanie:** bez zmeny. Opravuje len tváre bez odtlačku, nepridáva, nemaže.

### 3.7 `faces/FaceMetaBackfill` (+ `faces/FaceTakenAt.batch`)

- **Miesto:** `runAll`, `run`, `isPending`; nová súkromná funkcia `outOfScopeNeeding(dao, scope): Int`.
- **Nové správanie `runAll`:**
  1. `val scope = IndexScope(app)`. Ak `!scope.reliable` → `return false` (nedokončené, `deferred`).
  2. `metaPaths = dao.getPathsNeedingMeta().filter(scope::allows)`.
  3. `FaceTakenAt.batch(app, metaPaths.filter { File(it).isFile })` dostane už len povolené cesty.
     Tým sa EXIF zamknutých fotiek neprečíta ani pred slučkou. `FaceTakenAt` sa nemení.
  4. Druhá slučka: `dao.getPathsNeedingQuality().filter(scope::allows)`.
  5. `total` = súčet povolených.
  6. Na konci `skipped = outOfScopeNeeding(dao, scope)` = počet rôznych ciest mimo rozsahu
     v `getPathsNeedingMeta() ∪ getPathsNeedingQuality()`.
- **`run`:** pri `finished` zapísať `face_meta_pass_at = startedAt` (ako dnes) **a** `face_meta_skipped = skipped`.
- **`isPending`:**
  `passAt == 0 || countNewNeedingMeta(passAt) > 0 || (stored > 0 && current != stored)`,
  kde `stored = face_meta_skipped` a `current = outOfScopeNeeding(...)` s novým `IndexScope`.
  Pri `!reliable` je `current = null` → nespúšťať. Rozhodovanie je v `ScopeWork.metaPending`.
- **Prečo nový kľúč (rozhodnutie R5):** bez neho sa nedá dobehnúť po odomknutí.
  - `passAt` znamená „všetko staršie je vybavené". Zamknuté tváre sú staršie, `isPending` ich potom nevidí.
  - Nezapísať `passAt` pri preskočení nepomôže: úloha by bežala pri každom nabíjaní a znova by čítala
    hlavičky všetkých povolených fotiek s natrvalo nejasným rámčekom (`box_space` ostáva 0).
  - Hák na zrušenie zámku (`face_meta_pass_at = 0`) by patril do UI línie zámkov a nepokryl by vylúčenie.
  - Jedno celé číslo v prefs `galeria_faces` je najmenší stav. Nie je to Room ani schéma.
- **Okraje:**
  - Zámok zostáva navždy: `current == stored` → úloha nebeží. Žiadne opakovanie.
  - Odomknutie: `current < stored` → jeden beh pri nabíjaní → doplní → `skipped = 0`.
  - Zamknutie ďalšieho priečinka: `current > stored` → jeden lacný beh, potom sa `stored` vyrovná.
  - Odomknutie A a súčasné zamknutie B s rovnakým počtom: dobehnutie sa minie. Zriedkavé, nič sa nestratí,
    riadky ostanú s NULL/0 ako pred E1.
  - Presun zamknutej fotky von (relink): `current` klesne → beh → doplní na novej ceste. Správne.
- **Po odomknutí:** áno, pri najbližšom automatickom behu pri nabíjaní (`autoTasks`, `CHARGING_ONLY`).
- **Zápis/mazanie:** bez zmeny. Preskočené riadky ostávajú s NULL/0. Nič sa nemaže.

### 3.8 `faces/FaceReembedV2` + `faces/EmbedVersionRules` (prepočet na v2)

- **Miesto:** `FaceReembedV2.migrate`, `runRound`, `tally`; `EmbedVersionRules.Tally`, `readyToSwitch`,
  nová čistá `EmbedVersionRules.tallyOf`.
- **Nové správanie:**
  1. `runRound(…, scope)`: nový `IndexScope` na každé kolo. `todo` = len tváre s povolenou cestou
     a `needsAttempt`. Zamknutá tvár nedostane `putFailed` ani `putDone` a nespotrebuje pokus.
  2. `progressTotal` = tváre s povolenou cestou + hotové (`STATE_DONE`) mimo rozsahu. Priebeh tak dôjde ku koncu.
  3. Pred prepnutím: nový `IndexScope`. Ak `!reliable` → `return false` (žiadne prepnutie).
  4. `tally` sa presunie do čistej `EmbedVersionRules.tallyOf(faces, entries, allows, exists, mounted)`.
     Poradie pre tvár: `STATE_DONE` → `done`; inak `!allows(path)` → `outOfScope` (bez stat);
     inak dnešné pravidlá (`missing`, `exhausted`, `transient`).
  5. `Tally` dostane pole `outOfScope: Int = 0` (doterajšie testy sa nemenia).
     `readyToSwitch`: `done + missing + exhausted + outOfScope < total` → false. Ostatné podmienky ostávajú.
- **Čo sa stane pri prepnutí (rozhodnutie R3 – dôležité):** `finalizeSwitch` sa nemení. Tváre mimo rozsahu bez
  hotového v2 dostanú `embedding = NULL, embed_version = NULL`. Ich v1 sa predtým uloží do `faces_v2.db`
  (`backupV1`). Riadky, rámčeky a menovky v people.db ostávajú. Je to však **prepísanie stĺpca vo faces.db
  kvôli zámku**. Zadanie to zakazuje, preto to musí odobriť vedúci. Alternatívy sú v R3.
- **Prečo nie inak:**
  - Nechať zamknutým tváram v1 vo faces.db = miešanie v1 a v2 v jednej tabuľke (časť 5). Nesmie sa.
  - Rátať ich ako „čaká" (ako nepripojenú kartu) = prepnutie zablokované, kým má zámok tváre. Nové tváre
    by sa ukladali bez odtlačku, „Prepracovať" aj denná oprava by stáli, úloha by bežala pri každom nabíjaní.
  - `putFailed(STATE_FAILED)` by minul pokusy a zmenil význam „zlyhalo". `STATE_MISSING` nepomôže,
    `tally` ho ráta len pri naozaj chýbajúcom súbore.
- **Okraje:**
  - Zamknutá tvár s `STATE_DONE` spred zámku: pri prepnutí dostane v2 z `faces_v2.db`. Len DB, súbor sa nečíta.
  - Odomknutie medzi posledným kolom a prepnutím: tvár sa vynuluje, doplní ju denná oprava.
  - Odomknutie pred prepnutím: tváre bez záznamu prejdú výberom v ďalšom behu. Netreba nový stav.
  - `!reliable` → `deferred`, skúsi sa pri ďalšom nabíjaní (ako dnes nepripojená karta).
- **Po odomknutí (po prepnutí):** odtlačok doplní `repairUnembedded` (100 fotiek denne, len tváre, ktoré
  detektor nájde znova s IoU ≥ 0,35). `FaceReembedV2.processPhoto` dnes počíta aj z uloženého rámčeka,
  oprava nie. Časť zamknutých tvárí (napr. malé tváre z dlaždíc, `FaceMultiScale`) tak môže ostať bez odtlačku
  a v Ľuďoch neviditeľná. Podiel: **neoverené**. Rozhodnutie R4.
- **Počítadlo Nastavení** (`FaceReembedV2.progress`, `tb_face_v2_pending`): pred prepnutím ukáže napr.
  „900 z 1000". Prepnutie aj tak prebehne, potom riadok zmizne alebo ukáže „Hotovo". Netreba meniť.

## 4. Počítadlá „ostáva" – návrh a zdôvodnenie

**Návrh: preskočené súbory sa do „ostáva" nerátajú a počet sa používateľovi neukazuje.**

- Rovnako to už robí `FaceIndexer` (`PendingCounter`, menovateľ `IndexStatus` = len povolené). Jedno pravidlo.
- Hlásenie „ostáva 37, sú v zamknutých priečinkoch" by bez PIN-u prezradilo, koľko fotiek s tvárami zámok
  obsahuje. To je únik.
- Úloha, ktorá preskočené ráta, sa nikdy nedokončí. Vyzerá zaseknutá a `deferred` ju spúšťa stále znova.
- Dobehnutie po odomknutí zaistí výber práce (časť 3), nie počítadlo.

Dotknuté počítadlá: `RefreshFaces.run` (`total`), `FaceMetaBackfill.runAll` (`total`), `FaceReembedV2`
(`progressTotal`). Ostatné úlohy počítadlo nemajú.

Mimo piatich úloh, ale súvisí (T4): `helpers/IndexStatus.all`, položka „faces". Čitateľ
`getProcessedCount` ráta aj zamknuté fotky. Pri 1000 povolených, 900 hotových povolených a 200 hotových
zamknutých ukáže 100 %, hoci 100 fotiek čaká. Návrh: `done = getProcessedPaths().count { it in allowedPhotos }`
(`allowedPhotos` je už v cache 60 s). Len čítanie DB, nič sa nemaže. Krok 6, rozhodnutie R10.

## 5. Miešanie starých a nových vnorení (v1/v2)

| Miesto | Hrozí? | Prečo / riešenie |
|---|---|---|
| `FaceReembedV2.finalizeSwitch` | áno, keby sa zamknutým nechal v1 | v1 sa vynuluje so zálohou (R3), nikdy nenechať |
| `RefreshFaces.refreshAll` počas v2 | nie | preskočená fotka nezapíše nič, ani do `faces_v2.db` |
| `RefreshFaces.repairUnembedded` | nie | počas v2 nebeží (`FaceEmbedVersion.isPending`), píše vždy v2 |
| `RefreshFaces.run` | nie | počas v2 odmieta |
| `FaceMetaBackfill.fillEmbedVersion` | nie | len DB, mimo v2; preskočenie ho nemení |
| `FaceRelinker` | nie | vektory nemení |
| Odomknutie po prepnutí | nie | tváre majú NULL, oprava im zapíše v2 |

Jediné miesto, kde treba byť pozorný, je teda prepnutie. Pravidlo „mimo rozsahu = vybavené" je bezpečné len
spolu s nezmeneným `finalizeSwitch`, ktorý vynuluje **každý** odtlačok bez hotového v2. Test v časti 7.1
to musí strážiť (žiadna výnimka pre `outOfScope` vo `finalizeSwitch`).

## 6. Ďalšie čítania súborov z mapy viditeľnosti

**V tejto línii:**
- **T1 `family/FamilySync.prepareFaceKeys`** – číta 128 kB každej fotky s tvárami (`keyFor`).
  Zmena (krok 2): `scope.allows(path) &&` pred `File(path).isFile`. Bez nej by opravu `precomputeKeys`
  obišla každých 10 min (`retryPending`, keď čaká operácia s tvárou). Volá ju aj `PeopleBackup.restore`
  (`force = true`). Zápis: menej UPSERT do `content_keys`, nič sa nemaže.

**Mimo tejto línie:**
- **T2 `family/FamilyFaces.findFace`, presné cesty** – `keyFor` a `localBoxes` → `readPhotoGeometry`
  (hlavička, EXIF) zamknutej fotky, potom zápis priradenia do people.db. Aliasy už `allows` majú.
  Návrh: samostatná malá analýza. Preskočenie znamená `Decision.Defer` (operácia čaká). Treba overiť, či
  odložené operácie neexpirujú a čo robí obnova zálohy (`PeopleBackupExtras`) s nenájdenou tvárou.
  Inak hrozí, že sa meno pri obnove neprenesie. **Neoverené.**
- `faces/FaceMediaMeta.load` – MediaStore a `File.lastModified` (stat). Obsah nečíta (R1).
- `faces/FaceCropLoader`, `faces/FaceContextLoader` – výrez alebo celá fotka. Volajúci filtrujú
  `FaceVisibility`. V static teste ako „UI, filtruje volajúci".
- `faces/FaceRotation` – EXIF a kľúč otvorenej fotky. Akcia používateľa nad fotkou, ktorú vidí.
- `helpers/IndexStatus.reallyMissingTester` – stat (R1).
- `helpers/CompareAnalysis` (`PhotoQuality`) – pixely. Rozsah podľa mapy rieši `CompareRepository`
  (mnou neoverené).
- `safety/AutoBackup` – fotky nečíta. Cesty zo zámku v `content_keys` idú do ZIP-u (T3).
- T3, T5 (mená, model z celej knižnice) – DB, nie súbor. Pravidlo tejto línie sa ich netýka.

## 7. Testy

### 7.1 Čisté testy (JVM, bez Androidu)

`allows` sa vo všetkých testoch skladá z `helpers/VisibilityRules`: zamknutý `…/A`, fotka v `…/A/B/x.jpg`,
vylúčený `…/X`, zahrnutý `…/X/Y`. Tým sa overí aj podpriečinok zamknutého priečinka.

`test/…/faces/ScopeWorkTest.kt`:
- `keysToCompute`: zamknuté cesty nezaberú rozpočet; `stale` sa pre ne nevolá (počítadlo volaní lambdy = 0);
  zahrnutý podpriečinok vylúčeného prejde.
- `repairPick`: z 300 ciest, kde 250 je zamknutých, vráti najviac 100 povolených; poradie zachová.
- `queueSettled`: zamknutá → false, `exists` ani `refresh` sa nevolajú; povolená neexistujúca → true;
  povolená nečitateľná → false.
- `metaPending`: tabuľka prípadov z 3.7 (prvý beh, nové tváre, zámok trvá, odomknutie, nový zámok,
  `current == null`).

`test/…/faces/EmbedVersionRulesTest.kt` (rozšírenie):
- `readyToSwitch` s `outOfScope`: 10 tvárí, 7 hotových, 3 mimo rozsahu → true; 2 mimo + 1 bez záznamu → false.
- `tallyOf`: zamknutá tvár bez záznamu → `outOfScope`, `exists` sa nevolá; zamknutá `STATE_DONE` → `done`;
  zamknutá `STATE_MISSING` → `outOfScope` (nie `missing`); nepripojená karta → `transient` ostáva.
- Strážca miešania: `EmbedVersionRules` nesmie mať pravidlo, ktoré by zamknutú tvár pustilo do prepnutia
  s v1. Prakticky: test nad zdrojákom `FaceReembedV2.finalizeSwitch`, že `UPDATE faces SET embedding = NULL`
  sa vzťahuje na všetko mimo `vectors` (žiadny filter podľa cesty). Patrí do 7.2.

`test/…/helpers/IndexStatus…` (len ak R10): čistá funkcia `processedInScope(processed, allowed)`.

`RelinkPlannerTest`: netreba meniť, `RelinkPlanner` sa nemení. Zmenu jednoznačnosti (R2) pokryje
`ScopeWork`-štýl test filtra kandidátov, ak sa filter vytiahne do čistej funkcie (odporúčam:
`ScopeWork.candidates(list, allows)`).

### 7.2 Statický test konvencie `conventions/FaceScopeStaticTest.kt`

Cieľ: „každá úloha v `faces/`, ktorá otvára súbor fotky, ide cez `IndexScope`". Postup ako
`IndexingFailRunTest` (komentáre nahradiť medzerami, funkcie podľa `fun`, zátvorky párovať).
Spoločné pomôcky z `IndexingFailRunTest` vytiahnuť do `conventions/KotlinSource.kt`.

1. **Primitíva čítania (zoznam `READS`):** `UprightDecoder.decode`, `FullResCrop.open`, `rawGeometry(`,
   `readPhotoGeometry(`, `FaceTakenAt.of`, `FaceTakenAt.batch`, `keyFor(`, `ContentKey.compute`,
   `extraFaces(`, `detectAndInsert(`, `ExifInterface(`, `BitmapFactory.decode`, `BitmapRegionDecoder`,
   `ImageDecoder.`, `FileInputStream(`, `RandomAccessFile(`, `openInputStream(`.
2. **Inventár:** pre každý `.kt` v `faces/` (plus `family/FamilySync.kt`, ak R8) nájsť funkcie, ktorých telo
   obsahuje primitívum. Rozsah funkcie = od `fun` po ďalší `fun` na rovnakej úrovni zátvoriek alebo koniec
   objektu. Pokryje aj funkcie s telom `= try { … }`.
3. **Tabuľka `ENTRIES` v teste:** `"Súbor.funkcia" to Druh(dôvod)`. Druhy:
   - `PRIMITIVE` – implementácia čítania (`UprightDecoder.decode`, `FullResCrop.open`, …);
   - `UI_FILTERED` – volajúci filtruje `FaceVisibility` (`FaceCropLoader`, `FaceContextLoader`);
   - `USER_ACTION` – akcia nad otvorenou fotkou (`FaceRotation`);
   - `GATED` – číta len cesty, ktoré prešli rozsahom.
   Test zlyhá, keď funkcia číta a v tabuľke nie je, alebo je v tabuľke a už nečíta (zastaraná položka).
   Nové čítanie tak nikto nepridá bez toho, aby ho zaradil a napísal dôvod. To je hlavná poistka.
4. **Overenie `GATED` (mechanicky):**
   - funkcia je `private` alebo všetky jej volania sú v skenovaných súboroch;
   - každé miesto volania je vo funkcii, ktorá je sama `GATED`, alebo je **brána**;
   - brána = funkcia, ktorej telo obsahuje `.allows(` alebo `::allows` na hodnote typu `IndexScope`,
     alebo má parameter `scope: IndexScope` / `allows: (String) -> Boolean` a používa ho.
5. **Vstupy úloh:** zoznam `TASK_ENTRIES` (`FaceIndexer.index`, `RefreshFaces.run`, `RefreshFaces.refreshPaths`,
   `FaceReembedV2.run`, `FaceMetaBackfill.run`, `FaceRefreshQueue.processAsync`, indexery OCR/QR/poloha/pHash).
   Test prejde `services/IndexingService.kt` a zlyhá, keď volá funkciu z `org.fossify.gallery.faces`,
   ktorá v zozname nie je. Nová úloha sa tak musí zaradiť.
6. **Zákaz obídenia:** v `src/main` balíku `faces` nesmie byť `allows = { true }`, `{ _ -> true }` ako
   argument rozsahu, ani `IndexScope` obalený tak, že vracia konštantu. Import `BitmapFactory`, `ExifInterface`,
   `FileInputStream`, `RandomAccessFile`, `ImageDecoder` v súbore mimo tabuľky = chyba (zachytí nové primitívum).
7. **Strážca prepnutia v2:** `FaceReembedV2.finalizeSwitch` obsahuje `embedding = NULL` a neobsahuje
   `allows` ani `IndexScope` (prepnutie nesmie mať výnimku pre zámok, inak hrozí miešanie).
8. **Rohatka pre postupné kroky:** `KNOWN_GAPS` = funkcie, ktoré ešte nie sú opravené. Test zlyhá aj vtedy,
   keď položka z `KNOWN_GAPS` už pravidlo spĺňa. Každý krok ju musí odstrániť. Krok 1 začne s piatimi
   medzerami, krok 5 skončí s prázdnou množinou.

Hranice testu (úprimne): je to regex, nie dátový tok. Nezistí, že `allows` filtruje iný zoznam než ten,
z ktorého sa potom číta. Nezistí primitívum v inom balíku, ktoré nie je v `READS`. Preto tabuľka s dôvodom
a revízia v kontrole línie.

## 8. Otvorené rozhodnutia pre vedúceho

**R1 – Je stat a dotaz do MediaStore pri zamknutej ceste „spracovanie"?**
Možnosti: (a) nie, smie sa; (b) áno, nikde.
Odporúčanie: (a), ale len tam, kde to treba na zistenie „chýba" (`reallyMissingTester`, relinker pri starej
ceste). Inde dať rozsah **pred** stat.

**R2 – Relinker: kópia v zámku prestane robiť zhodu nejednoznačnou.**
Možnosti: (a) prijať; (b) zamknutý súbor s rovnakou veľkosťou (len stat) = nejednoznačné, čakať.
Odporúčanie: (a). Pri (b) by náhodná zhoda veľkosti oddialila preklopenie a indexer by vyrobil duplikáty.

**R3 – v2: tváre mimo rozsahu pri prepnutí.**
Možnosti: (a) rátať ako vybavené, `finalizeSwitch` ich vynuluje so zálohou v1; (b) čakať (blok prepnutia);
(c) nechať im v1.
Odporúčanie: najprv zistiť na telefóne, či prepnutie prebehlo. V Nastaveniach riadok „Odtlačky tvárí sa
prepočítajú pri nabíjaní…" znamená, že ešte nie. Ak prebehlo, (a) je len poistka pre druhý telefón.
Ak nie, (a) so súhlasom vedúceho: je to prepísanie stĺpca kvôli zámku, mená a riadky ostávajú. (c) nikdy.

**R4 – Dobehnutie odtlačkov zamknutých tvárí po odomknutí (po prepnutí).**
Možnosti: (a) stačí denná oprava; (b) oprava pri nespárovanej tvári s `box_space = 2` počíta z uloženého
rámčeka ako `FaceReembedV2.processPhoto`.
Odporúčanie: (a) v tejto línii. (b) samostatne, lebo mení správanie opravy pre všetky tváre bez odtlačku.

**R5 – `FaceMetaBackfill`: nový kľúč `face_meta_skipped` v prefs.**
Možnosti: (a) áno; (b) bez dobehnutia; (c) hák pri zrušení zámku.
Odporúčanie: (a). Jedno číslo, nie Room.

**R6 – „Prepracovať tváre" po odomknutí samo nedobehne.**
Možnosti: (a) prijať a pridať vetu do `reembed_confirm`; (b) prijať bez vety.
Odporúčanie: (a).

**R7 – Otočenie zamknutej fotky po PIN-e.**
Možnosti: (a) prísne preskočiť (rámčeky nesedia do odomknutia); (b) výnimka pre akciu používateľa.
Odporúčanie: (a). Fronta prežije reštart a beží aj z relinku, bez používateľa.

**R8 – T1 `FamilySync.prepareFaceKeys` do tejto línie?**
Odporúčanie: áno. Jeden riadok, bez neho oprava kľúčov nemá zmysel.

**R9 – T2 `FamilyFaces.findFace`.**
Odporúčanie: samostatne, po overení odložených operácií a obnovy zálohy.

**R10 – Počítadlo „Tváre" v `IndexStatus`.**
Odporúčanie: áno (krok 6). Malé, len čítanie.

## 9. Riziká a čo sa nedá overiť bez telefónu

Riziká:
- **Trvalé odpojenie mien** (3.3): zamknutá fotka bez platného kľúča presunutá von počas zámku. Mená sa
  nezmažú, ale ostanú na starých riadkoch. Pravdepodobnosť nízka (kľúče sa dnes počítajú pre všetky cesty).
- **v2 (R3a):** zamknuté tváre po prepnutí bez odtlačku. Po odomknutí sa časť nemusí doplniť (R4).
- **Snímka rozsahu na beh:** priečinok zamknutý počas dlhého behu sa prejaví až v ďalšom behu (pri v2 v ďalšom
  kole). Dnes rovnako pri `FaceIndexer`.
- **Konflikt s líniou zámkov:** `helpers/Visibility.kt`. Ak línia zámkov zmení `VisibilityRules`, rozsah
  sa zmení aj tu automaticky (je to žiadané).
- **Osoba sivo namiesto skrytia** (3.2): fotka presunutá do zámku sa nepreklopí, osoba sa ukáže ako
  „fotky sa nenašli" s menom.
- **`FaceMetaBackfill.isPending`** robí pri `stored > 0` dva dotazy `DISTINCT` nad `faces` a kontrolu rozsahu.
  Volá ho `autoTasks` pri každom automatickom spustení. Čas na veľkej knižnici: **neoverené**.
- **Static test** je regex; dá sa obísť zámerne. Chráni pred omylom, nie pred úmyslom.

Neoverené (len telefón):
- Či prepnutie na v2 už prebehlo na Lukášovom a na prepojenom telefóne.
- Koľko zamknutých ciest s tvárami nemá v `content_keys` platný kľúč.
- Či beh, ktorý všetko preskočí, nebliká oznámením služby (`progN`, `clearProg`).
- Koľko zamknutých tvárí po odomknutí denná oprava naozaj nájde (IoU ≥ 0,35).
- Správanie odložených operácií z prepojeného telefónu (T2) a obnovy zálohy so zamknutými fotkami.

Ručný test na telefóne po línii (návrh, krátko): zamknúť `A` s fotkami s tvárami a podpriečinkom `A/B`;
spustiť „Spracovať všetko" pri nabíjaní; otočiť fotku v `A/B` po PIN-e; presunúť fotku z `A` do povoleného
priečinka správcom súborov; zrušiť zámok; znova spracovať. Overiť: mená ostali, osoba sa ukáže, percentá
nezaseknuté, po odomknutí rámčeky otočenej fotky sedia.

## 10. Rozdelenie na kroky a odhad

Päť krokov + jeden voliteľný. Každý krok = samostatný commit s testami. Riadky sú hrubý odhad (kód / testy).

**Krok 1 – základ a rohatka** (~70 kód / ~350 testy).
`helpers/Visibility.kt` (`loaded`), `faces/IndexScope.kt` (`reliable`), nový `faces/ScopeWork.kt`.
Testy: `faces/ScopeWorkTest.kt`, `conventions/FaceScopeStaticTest.kt` (s piatimi medzerami v `KNOWN_GAPS`),
`conventions/KotlinSource.kt` (pomôcky vytiahnuté z `IndexingFailRunTest`).

**Krok 2 – preklopenie a kľúče, aj T1** (~30 / ~60).
`faces/FaceIndexer.kt` (`index`), `faces/FaceRelinker.kt` (`relink`, `findCandidates`),
`faces/RelinkData.kt` (`precomputeKeys`), `family/FamilySync.kt` (`prepareFaceKeys`).

**Krok 3 – prepracovanie, fronta, denná oprava** (~35 / ~50).
`faces/RefreshFaces.kt` (`run`, `refreshAll`, `repairUnembedded`), `faces/FaceIndexer.kt`
(`maybeRepairUnembedded`), reťazce (chyba nastavení, veta v `reembed_confirm`).

**Krok 4 – dopĺňanie údajov** (~45 / ~60).
`faces/FaceMetaBackfill.kt` (`runAll`, `run`, `isPending`, nová `outOfScopeNeeding`).

**Krok 5 – prepočet v2, až po R3 a overení telefónu** (~50 / ~90).
`faces/EmbedVersionRules.kt` (`Tally`, `readyToSwitch`, nová `tallyOf`), `faces/FaceReembedV2.kt`
(`migrate`, `runRound`, `tally`). Rozšírenie `EmbedVersionRulesTest`.

**Krok 6 – voliteľne, počítadlo „Tváre" (R10)** (~10 / ~20).
`helpers/IndexStatus.kt` (`all`).

Poradie: 1 musí byť prvý (rohatka). 2 hneď po ňom – relink beží pri každom `TASK_FACES` a zapisuje do family.db.
3 a 4 sú nezávislé, dajú sa spojiť do jedného behu. 5 až po rozhodnutí R3. 6 kedykoľvek.
Spolu približne 240 riadkov kódu a 630 riadkov testov. Žiadna nová knižnica, žiadna zmena Room entít, DAO
dotazov ani verzií DB, žiadna nová úloha na pozadí. Nový stav: jeden kľúč v prefs (R5).
