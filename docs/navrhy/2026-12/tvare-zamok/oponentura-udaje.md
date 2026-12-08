# Oponentúra návrhu „Tváre a zamknuté priečinky" – bezpečnosť nenahraditeľných údajov

Posudzovaný návrh: `diag/tvare-zamok/navrh.md` (mapy `mapa-ulohy.md`, `mapa-viditelnost.md`).
Strom: `rel-0.69` @ `fc9e04859`. Cesty sú relatívne k `app/src/main/kotlin/org/fossify/gallery`.
Odkaz = súbor + funkcia, číslo riadku je len pomôcka. Nič som nemenil ani nespúšťal. Telefón: nič.
Uhol: môže používateľ po zmene (alebo už dnes) prísť o pomenovanú tvár, priradenie, osobu, alebo sa údaje poškodia?

## Verdikt

**Zadať po úpravách.** Kroky 1–4 sú v jadre bezpečné, ale treba doplniť nálezy 3, 4, 5 a 6.
**Krok 5 v tvare R3a neprijať.** Prepnutie v2 by natrvalo „vybavilo" aj pomenované tváre vo vylúčených
priečinkoch a osobu zo zámku by ukázalo menom (nálezy 1 a 2).

## Čo som overil a sedí

- `FaceRelinker.relink` / `findCandidates` / `candidate`: kandidáti z celého MediaStore + `hiddenTwin`, kľúč cez
  `ContentKeyStore.keyFor`. Filter pred `candidate` zabráni stat aj čítaniu. Kontrola na starej ceste by bola chyba.
- `IndexStatus.cleanupIndexes`: tabuľku `faces` neupratuje, `indexed_photos` len bez tvárí. Riadky na chýbajúcej
  ceste teda nikto nezmaže.
- Žiadna automatika nemaže osoby ani priradenia. `PeopleDao.deletePersonsCompletely` volá len `PeopleActivity`
  (ručne) a `FamilyProposals` (rozhodnutie o návrhu).
- `OpApplier.applyOne`: `Decision.Defer` → `FamilyLocalState.deferred` uloží čakanie, operácia neexpiruje.
- Miešanie v1/v2 (časť 5 návrhu): súhlasím. `RefreshFaces.refreshAll` berie staging podľa `isPending`,
  `repairUnembedded` počas v2 nebeží, `finalizeSwitch` vynuluje všetko mimo `vectors`. Nový zdroj miešania nevidím.
- `FaceV2Staging.backupV1`: v1 sa uloží, ale **žiadny kód ho nevracia späť** (grep `FaceV2Staging` mimo
  `FaceReembedV2` a `RefreshFaces`). „Záloha v1" je teda len archív, nie cesta k obnove.
- `PeopleIndex.build` → `FaceDao.getAllFaces` = `embedding IS NOT NULL`. Tvár bez odtlačku z osoby úplne vypadne.

## Nálezy

### 1. P1 – R3a „mimo rozsahu = vybavené" platí aj pre VYLÚČENÉ priečinky; prepnutie sa už nevráti

**Miesto v návrhu:** 3.8 (body 4–5, „Čo sa stane pri prepnutí"), R3, R4, časť 9.

**Kód:** `faces/IndexScope.allows` → `VisibilityRules.allowsFolder` vracia false pre zamknuté **aj vylúčené**
priečinky. `FaceReembedV2.finalizeSwitch` vynuluje každý odtlačok bez hotového v2. Po prepnutí
`FaceEmbedVersion.isPending` = false a `FaceReembedV2` už nikdy nebeží. Návrh rieši len „zámok"
(„Odomknutie…"), vylúčenie nespomína.

**Scenár:** prepnutie na v2 ešte neprebehlo (na telefóne neoverené). Používateľ má pomenované tváre v priečinku,
ktorý neskôr vylúčil (vylúčenie je bežné skrývanie priečinka z galérie, napr. WhatsApp alebo celý `DCIM/Camera`
na chvíľu). Pri nabíjaní `tallyOf` započíta všetky tieto tváre ako `outOfScope` → `readyToSwitch` = true →
`finalizeSwitch` im dá `embedding = NULL`. Dnes by dostali v2 (súbor sa prečíta).
Ak priečinok neskôr zahrnie späť, odtlačky dopĺňa len `RefreshFaces.repairUnembedded`: 100 náhodných fotiek denne
a len tváre, ktoré detektor nájde znova (IoU ≥ 0,35, `repairDecoded`). Tváre z `FaceMultiScale` a slabé detekcie
ostanú natrvalo bez odtlačku. Riadok v `face_assignments` ostane, ale tvár sa v Ľuďoch už nikdy neukáže a
nevstúpi do modelu osoby. Pre používateľa je to strata priradenia. Rozsah: všetky tváre vo vylúčených
priečinkoch, nie „pár zamknutých". Poistka `MAX_MISSING_FRACTION` sa na `outOfScope` nevzťahuje – žiadny strop.

**Návrh úpravy:**
- R3a nezadať. Pre tváre mimo rozsahu, na ktoré niečo odkazuje (`RelinkData.loadReferencedIds`: priradenia,
  „nie je to on", odložené, návrhy), **automatické** prepnutie čaká. Ručné prepnutie z Nastavení len
  s výslovným potvrdením (text bez počtu, aby neprezradil zámok). Nepomenované tváre mimo rozsahu smú byť `outOfScope`.
- Strop: `missing + outOfScope ≤ total * MAX_MISSING_FRACTION`, inak `readyToSwitch` = false.
- R4(b) (oprava z uloženého rámčeka ako `FaceReembedV2.processPhoto`) urobiť **pred** akoukoľvek verziou R3a,
  nie „samostatne neskôr".
- Testy: `EmbedVersionRulesTest` – odkazovaná tvár mimo rozsahu → false; 60 % mimo rozsahu → false.

### 2. P1 – po R3a sa osoba so všetkými tvárami v zámku ukáže menom (a láka na zmazanie)

**Miesto v návrhu:** 3.8 („Riadky, rámčeky a menovky v people.db ostávajú"), R3, časť 9.

**Kód:** `PeopleIndex.build` → `getAllFaces` (len s odtlačkom) → `PersonGrouper.confirmedPersons`.
`PersonGrouper.visiblePerson`: keď `visible.size == person.faces.size`, vráti osobu, ako je. Pri prázdnom
`person.faces` (0 == 0) sa teda neuplatní ani skrytie pre zámok (rozhodnutie Lukáša 20.10.), ani sivé
`photosMissing`. `PeopleAdapter` ukáže meno bez obrázka.

**Scenár:** osoba „X" má všetky tváre v zamknutom `A`. Dnes je v Ľuďoch skrytá. Po prepnutí s R3a majú jej tváre
`embedding = NULL`, `person.faces` je prázdne a osoba sa ukáže v zozname menom, s nulou tvárí. To je únik (bez PIN-u
vidno, že osoba existuje) a zároveň „prázdna" osoba, ktorú používateľ zmaže ako smetie. `deletePersonsCompletely`
zmaže aj priradenia jej zamknutých tvárí a vzory. Po odomknutí už nie je čo obnoviť. Rovnako pri vylúčenom
priečinku: namiesto sivej osoby „fotky sa nenašli" bežná osoba s 0 tvárami.

**Návrh úpravy:** ak sa vedúci pre R3a predsa rozhodne, je to podmienka: `PeopleIndex.build` doplní k osobe
s prázdnymi tvárami cesty jej priradených tvárí cez existujúci `FaceDao.getFacesByIds` a `visiblePerson`
rozhodne o skrytí podľa nich. Bez nového DAO dotazu. Test v `PersonGrouperTest`: osoba, ktorej všetky priradené
tváre sú zamknuté a bez odtlačku → `null`. Do časti 9 návrhu doplniť toto riziko výslovne.

### 3. P1 – presun alebo premenovanie VNÚTRI zámku: mená celého priečinka visia do zrušenia zámku

**Miesto v návrhu:** 3.2 (okraj „Fotka presunutá do zámku"), R2, časť 9 („Osoba sivo namiesto skrytia").

**Kód:** `FaceRelinker.findCandidates` po zmene vyradí kandidáta v zámku. „Odomknutie" je v mapách aj návrhu
zrušenie zámku v nastaveniach, nie PIN. Línia zámkov (D16) premenovaním zamknutého priečinka v appke **prenesie
zámok** na novú cestu. Staré cesty potom nie sú zamknuté, len chýbajú.

**Scenár A (premenovanie):** používateľ po PIN-e premenuje zamknutý `A` na `A2` (D16). Všetky fotky dostanú nové
cesty v zamknutom `A2`. Relinker žiadnu nepreklopí. Všetky tváre ostanú na chýbajúcich cestách `A/...`.
`FaceVisibility.isVisible` = false (súbor neexistuje), `isLocked` = false (zámok je už na `A2`). Každá osoba
len z tohto priečinka sa v Ľuďoch ukáže sivo **s menom** („fotky sa nenašli"). Dnes sa preklopí a ostane skrytá.
Návrh to rieši len pre jednu fotku a nazýva to „do odomknutia". Zámky sú však trvalé, takže je to „navždy".
**Scenár B (skrytie fotky presunom do zámku):** najčastejší dôvod, prečo sa fotka do zámku presúva. Výsledok
rovnaký: osoba sivo s menom.
V oboch prípadoch je sivá osoba návnada na ručné zmazanie (`deletePersonsCompletely`). Potom sa priradenia
nevrátia ani po zrušení zámku.

**Návrh úpravy:** nové rozhodnutie R11 pre vedúceho, s odporúčaním:
- Presun a premenovanie **v appke** pozná starú aj novú cestu. Nech preklopí cesty len v DB, bez čítania súboru:
  existujúce `FaceDao.relinkPath`, `insertIndexedPhoto`, `deleteIndexedPhoto` (bez nového dotazu). Patrí do kroku 2
  línie zámkov (D16) alebo sem; treba koordináciu, inak sa D16 a táto línia navzájom rozbijú.
- Alternatíva: výnimka – relinker smie spočítať kľúč kandidáta v zámku, keď chýbajúca cesta leží pod tým istým
  zámkom (staré zámky) – vedúci musí výslovne povoliť, D10 to dnes zakazuje.
- Ručný test na telefóne doplniť: premenovať zamknutý priečinok s pomenovanými tvárami → osoba ostane skrytá.

### 4. P2 – úprava zamknutej fotky v editore zmaže jej kľúč a po zmene sa už nedopočíta

**Miesto v návrhu:** 3.3 („jediné trvalé riziko… väčšina zamknutých fotiek s tvárami kľúč už má"), 6 (T1), R8.

**Kód:** `FaceRotation.onRewritten` volá `forgetCaches` → `ContentKeyStore.forget(path)` (DELETE z `content_keys`)
a kľúč nanovo **nepočíta** (na rozdiel od `rotateFaces`, ktorá na konci volá `keyFor`). Dnes ho dopočíta
`RelinkData.precomputeKeys` pri najbližšom `TASK_FACES` alebo T1. Po zmene obe zamknutú cestu preskočia.

**Scenár:** používateľ po PIN-e upraví fotku v zamknutom `A` (editor, „Uložiť ako" cez existujúci súbor →
`EditActivity` / `Activity.kt` → `onRewritten`). Kľúč zmizne. Potom ju v appke presunie do povoleného priečinka.
`relinkMissing`: `keyDao.get(oldPath)` = null → `Missing` nevznikne. `FaceIndexer` deteguje fotku nanovo
(nepomenované duplikáty). Mená ostanú na chýbajúcej ceste natrvalo. Dnes sa to stane len vtedy, keď presun
predbehne najbližší `TASK_FACES`. Po zmene vždy, kým trvá zámok. Toto vyvracia tvrdenie 3.3, že kľúče „už majú".

**Návrh úpravy:** v `FaceRotation.onRewritten` po `forgetCaches` hneď `keyFor(path)` (akcia používateľa nad
otvorenou fotkou, v static teste už `USER_ACTION`). Riziko v 3.3 a 9 prepísať. Test: v `FaceScopeStaticTest`
nech `onRewritten` aj `rotateFaces` obsahujú `keyFor(` (strážca, že kľúč po úprave vznikne).

### 5. P2 – R7(a): otočená zamknutá fotka presunutá pred zrušením zámku ostane s nesprávnymi rámčekmi navždy

**Miesto v návrhu:** 3.5 (okraj „Používateľ otočí zamknutú fotku po PIN-e"), R7, 7.1 (`queueSettled`).

**Kód:** `FaceRefreshQueue` drží cesty v prefs. `RefreshFaces.refreshAll` (a navrhnuté `queueSettled`) vyradí
cestu, ktorá neexistuje. `FaceRelinker.apply` (Move) preklopí tváre na novú cestu, ale frontu nemení.

**Scenár:** otočenie fotky v `A` s rámčekmi v surovom priestore → `FaceBoxRotation.Decision.Refresh` →
cesta vo fronte. Po zmene sa nespracuje. Používateľ fotku presunie von. Relink preklopí tváre s **neotočenými**
rámčekmi. Pri najbližšom spracovaní fronty stará cesta neexistuje → vybavená a vyradená. Rámčeky sa už
neopravia. Neskoršie „Prepracovať" ich cez IoU nespáruje (otočené o 90°), pridá nové nepomenované tváre.
Menovka ukazuje na zlý výrez. Návrh uvádza len „nesprávne do odomknutia".

**Návrh úpravy:** pri `Outcome.MOVED` vo `FaceRelinker.apply` premenovať položku fronty stará → nová cesta
(prefs, nie Room). Alebo R7(b): hneď po otočení/úprave spracovať (akcia používateľa), fronta len pri neúspechu.
Test: čistá funkcia prepisu fronty (`ScopeWork`) – cesta vo fronte po preklopení prejde na novú cestu.

### 6. P2 – T1 (R8) a obnova zálohy osôb: doplnky pre zamknuté fotky sa stratia bez opakovania

**Miesto v návrhu:** 6 (T1: „Zápis: menej UPSERT… nič sa nemaže"; T2 „neoverené"), R8, R9.

**Kód:** `PeopleBackup.restore` volá `FamilySync.prepareFaceKeys(force = true)` – návrh do nej pridá
`scope.allows`. Potom `restoreExtras` → `PeopleBackupExtras.plan`: `target.findFace(...)` = null →
`missing()`, žiadne opakovanie (doplnky nie sú v op-logu). Ručné priradenia idú cez `OpApplier` → `Defer` (čakajú).

**Scenár:** záloha vznikla, keď `A` nebol zamknutý (tváre z `A` v nej sú). Neskôr sa `A` zamkne a používateľ
obnoví zálohu (napr. po omylom zmazaných osobách). Fotky v `A` nemajú platný kľúč (napr. nález 4, alebo kľúč
nikdy nevznikol). Dnes ho `prepareFaceKeys(force)` dopočíta. Po zmene nie → automatické priradenia,
„nie je to on" a odložené tváre z `A` sa neobnovia a už nikdy. Ručné priradenia počkajú (to je v poriadku).
Overené čítaním, telefónom nie.

**Návrh úpravy:** obnova zálohy je akcia používateľa. Buď `force = true` nechať bez brány (zaradiť ako
`USER_ACTION` s dôvodom), alebo pri nenájdených tvárach v obnove povedať „časť fotiek nie je dostupná, obnovu
zopakujte" bez počtu. Rozhodnúť v R8. Test pre `PeopleBackupExtras.plan` existuje? (neoverené) – doplniť prípad
„tvár sa nenašla" → hlásenie, nie ticho.

### 7. P2 – poistka `reliable` nestačí a čisté testy ju nevidia

**Miesto v návrhu:** 1 (doplnok o `reliable`), 2.1, 3.8 bod 3, 7.1.

**Kód:** `Visibility` nastaví `rules = null` len pri výnimke v `build`. Pri chybe kontroly jedného priečinka
`VisibilityRules.isLockedExactSafe` vráti **true** (zamknutý), a `reliable` ostane true. Kontrola `reliable`
je v návrhu mimo čistej funkcie (`migrate`), `tallyOf` dostane len `allows`.

**Scenár:** keby kontrola `reliable` pred `tallyOf` chýbala alebo sa robila na inej inštancii `IndexScope`
než `allows` pre `tallyOf`, pri chybe nastavení je `allows` false pre všetko → všetko `outOfScope` →
`finalizeSwitch` vynuluje odtlačky **celej knižnice**. Žiadny navrhnutý test to nezachytí (7.1 testuje
`tallyOf` s „rozumným" `allows`, 7.2 len prítomnosť `allows`).

**Návrh úpravy:** `tallyOf(…, scope: ((String) -> Boolean)?)` – null = nespoľahlivé → tally, ktorý prepnutie
zablokuje. Plus strop z nálezu 1. Testy: `allows = { false }` pre všetko → `readyToSwitch` false; null → false.
Static test: v `migrate` sa `reliable` a `tallyOf` volajú na tej istej premennej.

### 8. P3 – „snímka nastavení na beh" nie je presná

**Miesto v návrhu:** 2.1 („Nová inštancia IndexScope = snímka nastavení"), 9 („Snímka rozsahu na beh").

**Kód:** `VisibilityRules.lockedFolder` okrem zoznamu zo štartu volá `isLockedExact` = `config.isFolderProtected`
živo, pre každý priečinok ešte nie v cache. Priečinok zamknutý počas behu sa teda prejaví hneď, ak ešte nebol
vyhodnotený. Vylúčené a zahrnuté sú naozaj snímka.

**Scenár:** pre údaje bez škody (prísnejšie). Test alebo zadanie, ktoré by tvrdilo „zámok počas behu sa prejaví
až v ďalšom behu", by bolo nepravdivé.

**Návrh úpravy:** v 2.1 a 9 opraviť vetu. Netestovať „snímku".

### 9. P2 – navrhnuté testy nezachytia scenáre straty

**Miesto v návrhu:** 7.1, 7.2, ručný test v 9.

Chýbajú (žiadny z nich nie je v 7.1/7.2):
- odkazovaná tvár mimo rozsahu a strop `outOfScope` (nález 1);
- osoba so zamknutými tvárami bez odtlačku ostane skrytá (nález 2);
- premenovanie zamknutého priečinka / presun do zámku – osoba ostane skrytá, mená nezmiznú (nález 3);
- kľúč po `onRewritten` (nález 4);
- položka fronty po preklopení (nález 5);
- obnova zálohy so zamknutými fotkami (nález 6);
- `allows` = false pre všetko pri prepnutí (nález 7).
Strážca 7.2 bod 7 (`finalizeSwitch` bez `allows`) chráni proti miešaniu, ale **podporuje** vynulovanie.
Potrebuje protiváhu na strane údajov (strop a odkazy v `EmbedVersionRules`).
Ručný test v časti 9 doplniť: vylúčiť a znova zahrnúť priečinok s pomenovanými tvárami počas čakajúceho v2;
premenovať zamknutý priečinok; upraviť zamknutú fotku v editore a presunúť ju von.

## Súbeh a zmena zámku uprostred behu (bez nového nálezu)

- `FaceMetaBackfill`: `skipped` aj filter používajú tú istú inštanciu a jej cache. Odomknutie počas behu →
  `current < stored` → ďalší beh. Zamknutie po spracovaní priečinka → nič nechýba. V poriadku.
- `FaceReembedV2`: odomknutie medzi kolom a `tally` → tvár bez záznamu nie je vybavená → bez prepnutia. V poriadku.
  Zamknutie medzi kolom a `tally` → `outOfScope` → spadá pod nález 1.
- `FaceRefreshQueue.processAsync` beží vo vlastnom vlákne popri `FaceIndexer` – dnes rovnako, zmena to nemení.
