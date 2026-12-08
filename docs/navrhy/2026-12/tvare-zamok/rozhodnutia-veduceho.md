# Tváre a zamknuté priečinky – rozhodnutia vedúceho

Stav: 8. 12. 2026, 04:50. Strom: `rel-0.69` @ `fc9e04859`.
Podklady: `navrh.md`, `oponentura-udaje.md` (9 nálezov), `oponentura-uplnost.md` (N1–N15), `mapa-ulohy.md`,
`mapa-viditelnost.md`, vlastné čítanie kódu (zoznam na konci).
Obe oponentúry: „zadať po úpravách". Tento súbor je tie úpravy. Kde sa líši od `navrh.md`, platí tento súbor.

## 0. Dve zásady, ktoré stoja nad všetkým

**Z1 – Obsah súboru mimo rozsahu sa na pozadí nikdy nečíta.**
„Mimo rozsahu" = cesta, ktorú nepustí `IndexScope.allows`: zamknutý priečinok (aj zamknutý predok)
alebo vylúčený priečinok – presne to, čo dnes rozhoduje `Visibility.allows`. Skryté priečinky (`.nomedia`)
a skryté fotky do rozsahu PATRIA ako dnes; ich zobrazenie rieši `Visibility` (oprava 8. 12. podľa mapy mien,
pôvodné znenie ich mylne rátalo mimo rozsahu – kód sa kvôli tomu nemení). Všade v textoch aj v kóde píš
„zamknuté a vylúčené", nie len „zamknuté" (N6 – appka sama vylučuje napr. priečinok nálepiek).
„Čítať obsah" = pixely, EXIF, hlavička (rozmery), bajty na kľúč. Úloha takú cestu preskočí bez zápisu.

**Z2 – Meno sa nikdy nestratí a nikdy sa neukáže tam, kde nemá.**
Riadky vo `faces`, priradenia v people.db, odložené a „nie je to on" v extras.db a operácie vo family.db
sa kvôli zámku nemažú. Osoba, ktorej všetky priradené tváre sú v zamknutom priečinku, sa neukáže vôbec.
Po zrušení zámku sa všetko vráti samo, bez ručnej práce používateľa.

Keď sa Z1 a Z2 bijú, vyhráva Z1 a Z2 sa dosiahne **bez čítania obsahu** (len naše databázy, stat,
MediaStore). Preto vznikli R11–R13. Žiadna výnimka zo Z1 pre úlohy na pozadí neexistuje.

Čo Z1 dovoľuje (uzavretý zoznam):
- stat (`exists`, `length`, `lastModified`) a dotaz do MediaStore – len tam, kde to treba na zistenie
  „súbor chýba" alebo „súbor sa presunul" (R1, R12);
- zmenu ciest v našich databázach (presun záznamov za súborom) – R11, R12;
- akciu používateľa nad jednou konkrétnou fotkou, ktorú práve otvoril po PIN-e a appka ju sama prepisuje:
  smie sa dopočítať **len obsahový kľúč** (nález 4). Rozpoznávanie tvárí ani tam nie (R7).

## 1. Rozhodnutia k otvoreným bodom návrhu

**R1 – stat a MediaStore pri ceste mimo rozsahu: (a)** – smie sa, ale len na zistenie „chýba" / „presunulo sa".
Všade inde je kontrola rozsahu **pred** stat aj pred rozpočtom.

**R2 – kópia mimo rozsahu nerobí zhodu nejednoznačnou: (a)** – prijaté.

**R3 – prepočet v2, tváre mimo rozsahu pri prepnutí: (a) so zábranami.**
Rátajú sa ako vybavené (`outOfScope`), `finalizeSwitch` sa nemení (v1 do zálohy, stĺpec na NULL).
Je to vedomé rozhodnutie: tvár mimo rozsahu sa aj tak neukazuje, riadok aj meno ostávajú a odtlačok sa po
návrate do rozsahu dopočíta (R13). Podmienky, bez ktorých sa krok 5 nesmie vydať:
1. `tallyOf(…, scope)` berie rozsah, ktorý môže byť `null`. `null` alebo `!reliable` = **neprepínať**
   (nález 7). Test: nespoľahlivý rozsah → žiadne prepnutie, žiadny zápis.
2. Poradie pre tvár ostáva: `STATE_DONE` → `done`; inak mimo rozsahu → `outOfScope` (bez stat); inak dnešné
   pravidlá. Hotová tvár spred zámku dostane v2 zo zálohy, súbor sa nečíta.
3. Oprava „osoba bez odtlačkov" (R10a) je v tom istom alebo skoršom kroku.
4. Dobehnutie po návrate do rozsahu (R13) je v tom istom kroku. Krok 5 bez R13 sa nezlučuje.
5. Test stráži, že `finalizeSwitch` nemá výnimku pre `outOfScope` (žiadne miešanie v1 a v2).

**Strop „chýba + mimo rozsahu ≤ 50 %" NEZAVÁDZAM** (proti návrhu oponentov, nález 1/7, N9). Dôvod:
kto má väčšinu tvárí vo vylúčenom alebo zamknutom priečinku, tomu by sa prepnutie nikdy nestalo. Kým je
prepočet otvorený, nové tváre sa ukladajú bez odtlačku a v Ľuďoch sa neobjavia, „Prepracovať tváre" aj denná
oprava stoja. To je trvalé tiché pokazenie celej funkcie. Opačná chyba (rozsah chybne hlási „všetko mimo")
je zvratná: mená ostávajú, v1 je v zálohe, R13 odtlačky dopočíta. Dnešný strop pre naozaj chýbajúce
súbory (`missing > 50 %`) ostáva bez zmeny a ráta len `missing`, nie `outOfScope`.
Variant „čakať na tváre, na ktoré niečo odkazuje" (nález 1) **neprijímam** z toho istého dôvodu.
Variant (c) „nechať v1" nikdy.

**R4 – dobehnutie odtlačkov po návrate do rozsahu: (b), v tejto línii** → pozri R13.

**R5 – `FaceMetaBackfill`, kľúč `face_meta_skipped` v prefs: (a)** + úprava N15: nový zámok nesmie spustiť
celý prechod. Keď `countNewNeedingMeta == 0` a preskočených pribudlo, len sa uloží nové číslo.

**R6 – „Prepracovať tváre" po odomknutí samo nedobehne: (a)**, veta do `reembed_confirm` (N13):
„Fotky v zamknutých a vylúčených priečinkoch sa preskočia. Po zrušení zámku spusti prepracovanie znova."

**R7 – otočenie fotky mimo rozsahu po PIN-e: (a) prísne.** Fronta `faces_refresh_pending` cestu drží,
rozpoznávanie prebehne až po návrate do rozsahu. K tomu nález 5: pri `Outcome.MOVED` vo
`FaceRelinker.apply` sa položka fronty premenuje stará → nová cesta (inak rámčeky ostanú zlé navždy).

**R8 – T1 `FamilySync.prepareFaceKeys`: áno, v tejto línii.** Aj pri `force = true` z obnovy zálohy
platí rozsah (žiadna výnimka). Dôsledok pre obnovu → R9b.

**R9 – T2 `FamilyFaces.findFace` (presné cesty): áno, v tejto línii** (zmena oproti návrhu).
- Cesta mimo rozsahu sa v slučke presných ciest preskočí pred `keys.keyFor` aj `localBoxes`
  (`geometryOf` číta hlavičku súboru).
- R9a – operácia z prepojeného telefónu, ktorá tvár nenašla **len preto**, že fotka je mimo rozsahu,
  čaká bez časového limitu. Dnes `OpDao.parkStale` odkladá nabok po 90 dňoch a odložené sa už neskúšajú
  (`FamilyLocalState.PARK_AFTER_MS`). Také čakanie musí byť z odkladania vyňaté (dnes je vyňaté len
  `model:%`) a po návrate do rozsahu sa operácia skúsi pri najbližšom spracovaní sama.
  Mechanizmus navrhne pisateľ zadania po prečítaní `OpApplier`, `FaceRules`, `FamilyDaos` (`READY`,
  `deferOp`, `parkStale`) a `FamilyLocalState`. Smie zmeniť text dotazov, **nesmie** zmeniť entitu, stĺpce
  ani verziu family.db. Nesmie vzniknúť slučka ani trvalý stav „čaká sa" viditeľný používateľovi.
  Počet takto čakajúcich operácií sa nikde neukazuje (prezradil by počet tvárí v zámku).
- R9b – obnova zo zálohy (`PeopleBackup.restore`, `PeopleBackupExtras.plan`): prísne, bez výnimky.
  Pisateľ overí v kóde, čo z obnovy ide cez operácie (tie čakajú podľa R9a) a čo priamo (`missing()`,
  bez opakovania). Pre priamu časť: do hlásenia po obnove pribudne veta **bez počtu** – podmienku
  spresňuje M10 v oddiele 8 (len keď obnova naozaj niečo vynechala pre rozsah): „Údaje k fotkám
  v zamknutých a vylúčených priečinkoch sa obnovia až po ich odomknutí a zopakovaní obnovy." Ak sa ukáže, že aj priama časť sa dá lacno odložiť rovnakým čakaním ako R9a
  (bez novej tabuľky a bez zmeny verzie), pisateľ to navrhne ako variant a rozhodnem pri kontrole zadaní.

**R10 – počítadlo „Tváre" v `IndexStatus`: áno** (krok 6). K tomu N12: jeden menovateľ priebehu v2
v Nastaveniach (`pollFaceV2Summary` aj `FaceReembedV2.progress` rátajú rovnako).

## 2. Nové rozhodnutia z oponentúr

**R10a – osoba, ktorej priradené tváre nemajú odtlačok (nález 2, N1; P1).**
Dnes: `FaceDao.getAllFaces` vracia len tváre s odtlačkom, `PeopleIndex.build` z nich skladá osoby
a `PersonGrouper.visiblePerson` rozhoduje len podľa `person.faces`. Tvár bez odtlačku z osoby vypadne;
osoba so všetkými tvárami bez odtlačku má `faces` prázdne a ukáže sa menom (vetva „nemala tváre ani predtým").
Po R3 by sa tak osoba, ktorá je celá v zámku, ukázala menom. To je únik aj návnada na zmazanie osoby.
Požadovaný výsledok (ako to dosiahnuť, navrhne pisateľ; odporúčam pole ciest priradených tvárí bez
odtlačku pri osobe, načítané cez `getFacesByIds` z id priradení, ktoré v `allFaces` chýbajú):

| Viditeľné tváre s odtlačkom | Ostatné priradené tváre (s odtlačkom aj bez) | Výsledok |
|---|---|---|
| aspoň jedna | čokoľvek | osoba s viditeľnými tvárami (ako dnes) |
| žiadna | aspoň jedna cesta v zamknutom priečinku | osoba sa **neukáže** |
| žiadna | žiadna v zámku, súbory chýbajú alebo sú vylúčené | osoba sivo, „fotky sa nenašli" (ako dnes) |
| žiadna | žiadna v zámku, súbory sú v rozsahu, len bez odtlačku | osoba bez tvárí, **bez** značky „fotky sa nenašli" |
| žiadna | osoba nemá žiadne priradené tváre (len vzory) | ako dnes |

Do `person.faces` sa tváre bez odtlačku **nepridávajú** (všetko, čo ráta s vektorom, ostáva bez zmeny).
Platí aj bez v2: tvár bez odtlačku existuje už dnes (nové tváre počas prepočtu, zlyhaný výpočet).
Testy na všetkých päť riadkov. Tento bod ide do kroku 1, pred všetko ostatné.

**R11 – presun a premenovanie v appke (nález 3, N2; P1).**
Keď appka sama presunie alebo premenuje súbor či priečinok, záznamy tvárí idú za súborom hneď a len
v databázach – súbor sa nečíta, lebo appka vie, že je to ten istý súbor. Jedno miesto: nová funkcia vedľa
`FaceRelinker`, ktorá pre známu dvojicu stará → nová cesta použije **tú istú** rozhodovaciu a zápisovú
cestu ako relinker (`RelinkPlanner.decide`, zápis ako `FaceRelinker.apply`: tváre, značka spracovania,
obsahový kľúč, odkazy vo family.db, fronta po otočení), len bez výpočtu kľúča a bez čítania rozmerov nového
súboru. Volá sa z miest, kde appka cestu mení: `Context.updateDBMediaPath` (premenovanie a presun súboru –
dnes 5 volaní) a premenovanie priečinka (`DirectoryAdapter.renameDir` a čo naň nadväzuje). Pisateľ zmapuje
všetky cesty vrátane Koša (presun do Koša a obnova z neho) a napíše, ktoré pokrýva a prečo ostatné nie.
Platí pre každú cestu, nielen do zámku – jedno správanie. Je to akcia používateľa (`USER_ACTION`), beží
mimo hlavného vlákna, pri chybe nič nepokazí (ostane dnešný stav a dobehne R12 alebo bežný relinker).
Koordinácia s líniou zámkov: D16 (premenovanie zamknutého priečinka presúva zámok) – háčik R11 musí
bežať pri tom istom premenovaní; zadanie zamok-2 dostane odkaz na túto funkciu.

**R12 – presun mimo appky do priečinka mimo rozsahu (N2, N3; návrh vedúceho, oponent ho má preveriť).**
Relinker po tejto línii nesmie čítať kandidáta mimo rozsahu, teda nevie spočítať jeho kľúč. Bez náhrady by
fotky presunuté správcom súborov do zámku ostali „chýbajúce": osoba sivo s menom, pri v2 by sa rátali ako
`missing`. Náhrada: **druhý prechod relinkera len pre kandidátov mimo rozsahu, podľa metadát.**
- Zhoda = rovnaký názov súboru + rovnaká veľkosť + rovnaký čas zmeny ako má uložená stará cesta
  (`content_keys.size`, `content_keys.mtime`; kandidát cez MediaStore a stat). Obsah sa nečíta.
- Len keď je stará cesta naozaj preč (dnešný test „naozaj chýba", úložisko pripojené) a bežný prechod
  podľa kľúča pre ňu nenašiel kandidáta v rozsahu.
- Len jednoznačne z oboch strán (jedna chýbajúca cesta s touto trojicou, jeden kandidát). Inak čakať.
- Zápis tou istou cestou ako R11 (kľúč starej cesty sa prenesie, nepočíta sa nový).
- Kandidát v rozsahu ide vždy len cez kľúč, ako dnes. Tam sa nič nemení.
Tým odpadá osobitné pravidlo N3 v `tallyOf` („chýba, ale dvojča je v zámku") aj skrývanie sivej osoby
podľa zhody (N2, tretia možnosť): presunuté záznamy sú riadne mimo rozsahu a všetko ostatné funguje samo.
Čo ostane nepokryté (zdokumentovať, nie riešiť): presun mimo appky, ktorý zmení čas zmeny alebo názov.
Vtedy osoba ostane sivo do zrušenia zámku, potom ju bežný relinker podľa kľúča preklopí. Nič sa nestratí.
Úloha pre oponenta zadania: nájsť prípad, kde trojica názov + veľkosť + čas spojí dva rôzne súbory, alebo
kde zápis bez čítania rozmerov pokazí rámčeky. Ak taký nájde, R12 padá a platí náhradný plán:
prijať sivú osobu (N2 prvá možnosť) + N3 v `tallyOf`.

**R13 – dobehnutie odtlačkov po návrate do rozsahu (R4b, nález 1, N6, N14).**
`faces_v2.db` sa po prepnutí nemaže, takže vie, čo sa nikdy neskúsilo: riadok so zálohou v1 a `tries = 0`
(tak zapisuje `backupV1`), alebo `STATE_MISSING`. To je odložená časť prepočtu, nie bežná oprava.
- Po prepnutí beží v rámci úlohy tvárí „dobehnutie": tváre bez odtlačku, ktoré sa nikdy neskúsili, sú
  v rozsahu a súbor existuje. Počíta ich **tá istá** funkcia ako prepočet (`FaceReembedV2.processPhoto`:
  zhoda s detekciou, inak uložený rámček), výsledok zapisuje rovno ako v2 do faces.db a stav do
  `faces_v2.db` (pokus sa ráta, `MAX_TRIES` platí).
- Rozpočet ako prepočet: pri nabíjaní bez limitu, inak najviac 300 fotiek na beh. Najprv tváre, na ktoré
  niečo odkazuje (`RelinkData.loadReferencedIds`), potom ostatné.
- Žiadna nová úloha, žiadny nový spúšťač, nič trvalo na pozadí: je to krok existujúcej úlohy tvárí.
- Platí rozsah aj `reliable` ako všade. Tvár mimo rozsahu nespotrebuje pokus.
- Denná oprava (`repairUnembedded`) ostáva pre ostatné tváre bez odtlačku tak, ako je. Mení sa len výber:
  z väčšej vzorky (dotaz s limitom rádovo 5 000) vybrať 100 povolených (N14), rozsah pred dotykom súboru.
- Priebeh sa neukazuje číslom, ktoré by prezradilo počet tvárí v zámku.

## 3. Prijaté nálezy bez ďalšej zmeny

- **Nález 4** – `FaceRotation.onRewritten` → po `forgetCaches` hneď dopočítať kľúč (`keyFor`), druh
  `USER_ACTION`. Appka ten súbor práve sama zapísala v akcii používateľa.
- **Nález 5** – pozri R7.
- **Nález 7** – pozri R3 bod 1. Navyše: `VisibilityRules.isLockedExactSafe` pri chybe vracia „zamknuté";
  to je správne pre súkromie a pre prepnutie je to kryté R13.
- **Nález 8, N10** – text „snímka na beh" opraviť: pravidlá vylúčenia sú snímka, zámky sa čítajú naživo.
  `RefreshFaces.run` obnoví `IndexScope` každých ~200 fotiek a kontroluje tesne pred `refreshPhoto`.
- **Nález 9** – testy na každý scenár straty (zoznam v časti 5).
- **N4** – zoznamy práce sú čisté funkcie `ScopeWork` (`metaWork`, `refreshWork`, `v2Todo`, …), slučky idú
  len cez ich výsledok, `allows` je vždy `scope::allows` z `IndexScope` vytvoreného v tej istej funkcii.
  `READS` doplniť: `UprightDecoder.uprightSize/isTransformed`, `MediaMetadataRetriever`, `ZipFile(`,
  `inputStream()/readBytes()`, `FaceSpaceVerifier.verify`, `FamilyFaces.uprightBox/localBoxes/refFor/findFace`.
- **N5** – statický test pokrýva aj vstupy mimo `IndexingService`: `FaceRefreshQueue.add`
  (`extensions/Activity.kt`, `EditActivity`), `FamilySync.prepareFaceKeys` (`FamilySync.sync`,
  `FamilySyncJob`, `PeopleBackup`).
- **N8** – inventár (~20 funkcií) s druhmi `PRIMITIVE`, `UI_FILTERED`, `USER_ACTION`, `GATED`, `NOT_PHOTO`;
  `KNOWN_GAPS` po funkciách a smie sa len zmenšovať.
- **N11** – po úspešnom `Move` vo `FaceRelinker.apply` vynulovať `face_meta_pass_at`, ak nová cesta
  potrebuje údaje.
- **N12** – pozri R10. **N13** – pozri R6. **N14** – pozri R13. **N15** – pozri R5.

## 4. Čo do línie nepatrí

- T3/T5 (mená osôb skrytých zámkom vo výberoch; učenie návrhov z tvárí v zámku) → samostatná línia
  „mená a zámky". Pisateľ len zapíše, čo pri čítaní kódu k tomu našiel.
- Zmena entít, stĺpcov alebo verzií people.db, faces.db, extras.db, family.db. Nič z toho. Ak pisateľ
  zistí, že niektoré rozhodnutie sa bez toho nedá, zastaví a napíše to; nerieši to sám.
- Nová úloha na pozadí, nový spúšťač, hák na zrušenie zámku.

## 5. Kroky línie (nové poradie)

Vetva `tvare-zamok` z `origin/rel-0.69` po vydaní 0.69.0 (nie skôr; `helpers/Visibility.kt` mení aj línia
zámkov – poradie zlúčenia určím podľa toho, ktorá línia bude hotová prvá, druhá sa prebázuje).

1. **Základ, rohatka a osoba bez odtlačkov** – `Visibility.loaded`, `IndexScope.reliable`, `ScopeWork`,
   statický test (N4, N5, N8), R10a.
2. **Preklopenie a kľúče** – relinker (rozsah na kandidátoch, R2), `precomputeKeys`, T1 (R8), nález 4,
   nález 5, N11. (R12 padlo – oddiel 9, P1.)
3. **Presun a premenovanie v appke** – R11.
4. **Prepracovanie, fronta, denná oprava** – `RefreshFaces` (R6, R7, N10, N14).
5. **Dopĺňanie údajov** – `FaceMetaBackfill` (R5, N15).
6. **Mená z prepojeného telefónu a obnova** – T2 (R9, R9a, R9b).
7. **Prepočet v2 a dobehnutie** – R3, R13, N12. Posledný. Prísny variant platí aj bez odpovede Lukáša;
   jeho odpoveď (či prepnutie na telefónoch už prebehlo) mení len naliehavosť, nie obsah.
8. **Počítadlo „Tváre"** – R10. Malé, kedykoľvek po kroku 1.

Testy, ktoré musia existovať (nález 9), každý ako čistý test alebo Robolectric bez modelov:
- presun fotky s menom do zámku v appke → osoba skrytá, po zrušení zámku späť s menom (R11, R10a);
- presun správcom súborov do zámku so zachovaným časom → to isté cez R12; so zmeneným časom → sivo, po
  zrušení zámku preklopené kľúčom;
- premenovanie zamknutého priečinka → záznamy idú za ním;
- otočenie fotky v zámku po PIN-e, presun von → rámčeky sa opravia (R7, nález 5), kľúč existuje (nález 4);
- prepnutie v2 s tvárami mimo rozsahu → prepne, mená ostanú, osoba celá v zámku skrytá, po návrate do
  rozsahu dobehnutie z uloženého rámčeka (R3, R13);
- nespoľahlivý rozsah → žiadne prepnutie, žiadny zápis „hotovo" v žiadnej úlohe;
- 30 a 300 tvárí mimo rozsahu z 300 → prepnutie prebehne (žiadny strop);
- operácia z prepojeného telefónu pre fotku v zámku staršia ako 90 dní → neodložená nabok, po zrušení
  zámku sa použije (R9a);
- obnova zo zálohy so zámkom → veta v hlásení, nič sa nečíta (R9b);
- nový zámok nespustí celý prechod dopĺňania údajov (N15).

## 6. Otázky pre Lukáša (neblokujú)

1. Prebehlo už na oboch telefónoch prepnutie odtlačkov tvárí? (Nastavenia → riadok „Odtlačky tvárí sa
   prepočítajú pri nabíjaní…" je vidno = ešte nie.)
2. Používa on alebo manželka zamknutý priečinok s fotkami ľudí?
Bez odpovede platí prísny variant v celom rozsahu.

## 7. Čo som si v kóde overil sám (rel-0.69 @ fc9e04859)

- `faces/PeopleIndex.kt` `build`: `getAllFaces()` → `confirmedPersons`; `faces/FaceDao.kt`: `getAllFaces`
  = `embedding IS NOT NULL`, `getFacesByIds` bez podmienky na odtlačok, `relinkPath` existuje.
- `faces/PersonGrouper.kt` `visiblePerson`: rozhoduje len podľa `person.faces`.
- `faces/FaceVisibility.kt`: `isVisible` = pravidlá viditeľnosti a `File.exists`; `isLocked` z `Visibility`.
- `faces/RelinkData.kt`: `content_keys(path, size, mtime, …)` vo family.db; `queryImagesWithSize`;
  `precomputeKeys` dnes bez rozsahu; `rawGeometry` číta hlavičku a EXIF.
- `faces/FaceV2Staging.kt`: žiadne mazanie po prepnutí; `backupV1` zapisuje `STATE_FAILED`, `tries = 0`.
- `faces/FaceEmbedVersion.kt`: nová inštalácia začína vo v2; prepočet sa týka len telefónov z v1.
- `family/FamilyDaos.kt`: `READY`, `deferOp` (čas prvého odloženia ostáva), `parkStale` (90 dní, vyňaté
  len `model:%`), `unparkFromDevice`; `family/FamilyLocalState.kt` `PARK_AFTER_MS`.
- `family/FamilyFaces.kt` `findFace`: slučka presných ciest bez kontroly rozsahu, slučka aliasov s ňou.
- `extensions/Context.kt` `updateDBMediaPath` (5 volaní), `adapters/DirectoryAdapter.kt` `renameDir`;
  mimo `faces/` sa z presunov nevolá nič z tvárí okrem `FaceRotation`.
Neoverené (len telefón): stav prepnutia na oboch telefónoch; podiel tvárí, ktoré dobehnutie z uloženého
rámčeka naozaj spočíta; či presun v appke medzi úložiskami zachová čas zmeny.

## 8. Rozhodnutia k otázkam mapy mien (M1–M10, 8. 12. ráno)

Mapa `zadaniaTvare/mapa-mena.md` položila desať otázok. Rozhodnutia sú záväzné rovnako ako R1–R13; kde sa líšia
od oddielov 0–2, platí tento oddiel.

| Č. | Otázka | Rozhodnutie |
|---|---|---|
| M1 | R10a, zmiešaný prípad: časť priradených fotiek chýba, časť je v rozsahu, ale bez odtlačku; žiadna viditeľná s odtlačkom, žiadna v zámku | **Riadok 4 tabuľky R10a:** osoba bez tvárí, BEZ „fotky sa nenašli" (aspoň jedna fotka existuje, veta by klamala). |
| M2 | R9a – mechanizmus čakania | **Mechanizmus A:** `wait_key` s predponou `scope:`, `deferred_at = NULL`, `READY` pustí aj `scope:%`, `parkStale` ich neparkuje, `countFaceOpsWaiting` ich neráta. Len texty dotazov, žiadna zmena entity, stĺpca ani verzie family.db. **Poistka:** operácie čakajúce na rozsah nesmú zdržať ani vytlačiť bežné operácie – buď ich vyberá samostatný dotaz až po bežných, alebo ich spoločný dotaz radí na koniec; ak má výber limit, čakajúce na rozsah doň bežným nezasahujú. Test: 500 operácií čakajúcich na rozsah a jedna bežná → bežná sa použije v prvom prechode. Opakovanie čakajúcich nesmie samo spustiť ďalší prechod (žiadna slučka). |
| M3 | Hlásenie po obnove a počty | Tváre mimo rozsahu sa NERÁTAJÚ do `r.deferred` ani do `e.missing`. Idú do samostatných polí `outOfScope`, ktoré sa nikde neukazujú a slúžia len na podmienku vety (M10). |
| M4 | R9b – odložiť aj priamu časť obnovy (automatické priradenia, „nie je to on", ignorované) novým typom operácie | **Nie.** V tejto línii len veta. Nový typ operácie by menil formát, ktorý si telefóny posielajú. |
| M5 | R13 – rozšíriť výber dobehnutia | **Áno.** Dobieha sa tvár bez odtlačku, v rozsahu, so súborom na disku, ktorá je v `faces_v2.db` ako `STATE_MISSING`, nikdy neskúsená (`tries = 0`), alebo zlyhaná s `tries < MAX_TRIES`; a tiež tvár BEZ riadku v `faces_v2.db` s `detectedAt < switchedAt`. Každý pokus sa zapíše do `faces_v2.db` (riadok sa pri prvom pokuse založí), takže `MAX_TRIES` prácu ohraničí. Žiadna zmena entít. |
| M6 | R13 – rozpočet 300 fotiek na batérii | **Áno**, rovnako ako prepočet v2 a `precomputeKeys`; pri nabíjaní bez limitu. |
| M7 | N12 – menovateľ priebehu | **Menovateľ = všetky tváre, čitateľ = hotové + mimo rozsahu.** Zamknutie priečinka tak číslo nezmení a nedá sa z neho vyčítať, koľko tvárí je v zámku. Čitateľ nikdy neprekročí menovateľ (test). |
| M8 | Fotka sa dostala do zámku skôr, než mala obsahový kľúč; operácia čaká na kľúč a po 90 dňoch sa zaparkuje | **Neostane to len zdokumentované.** Pred `parkStale` pribudne dotaz, ktorý ODPARKUJE nepoužité operácie, ktorých `wait_key` sa medzitým objavil v `content_keys` (po odomknutí kľúče dopočíta `precomputeKeys`). Len text dotazu. Pisateľ overí, že staršia operácia sa po odparkovaní rieši rovnakými pravidlami `FaceRules` ako operácia odložená kratšie než 90 dní; ak nie, napíše prečo a prípad sa zdokumentuje ako nepokrytý. Test: zaparkovaná operácia + kľúč pribudne → použije sa. |
| M9 | Z1 a skryté / `.nomedia` | Opravený text Z1 (oddiel 0): rozsah je presne `IndexScope.allows` = zamknuté a vylúčené. Kód sa nemení. |
| M10 | R9b – veta po obnove by sa pri predvolene vylúčenom priečinku nálepiek ukazovala každému, vždy | **Veta sa ukáže len vtedy, keď obnova aspoň jeden záznam naozaj vynechala preto, že jeho cesta je mimo rozsahu** (pole `outOfScope` > 0 v ktorejkoľvek časti obnovy). Stále BEZ počtu. Mení pôvodné znenie R9b („vždy, keď existuje zamknutý alebo vylúčený priečinok"): cesty sú v samotnej zálohe, veta teda neprezradí nič, čo by v nej nebolo. Rozhoduje sa len podľa ciest, obsah súborov sa nečíta. |

Poznámky z mapy, ktoré beriem na vedomie bez rozhodnutia: tváre v zámku po prepnutí na v2 vypadnú z modelu
rozpoznávania až do odomknutia a dobehnutia (dôsledok R3 + R13, je to zámer); T3/T5 ostávajú mimo línie.

## 9. Rozhodnutia k otázkam mapy presunov (P1–P7, 8. 12. ráno) – R12 PADÁ

Mapa `zadaniaTvare/mapa-presuny.md` preverila R12 a švík pre R11. Rozhodnutia sú záväzné; kde sa líšia od
oddielov 0–5, platí tento oddiel.

**P1 – R12 (zhoda podľa mena, veľkosti a času pre súbory mimo rozsahu) sa NEROBÍ.**
Mapa našla prípad, keď by R12 spojilo dva rôzne súbory a natrvalo pripísalo mená k nesprávnym rámčekom (kópia
v zámku so zachovaným časom, originál otočený cez EXIF a potom zmazaný), a ďalšie riziká (zmazanie do Koša vyzerá
ako presun; pri nespoľahlivom rozsahu by sa párovala celá knižnica). Upravené R12 s piatimi podmienkami, overením
po návrate do rozsahu a vracaním preklopenia je priveľa nového trvalého stavu pre okrajový prípad. Mená sú
nenahraditeľné – nesprávne preklopenie je horšie než dočasne sivá osoba. Platí preto náhradný plán z R12:
- **Presun mimo appky do zamknutého alebo vylúčeného priečinka:** záznamy tvárí ostanú na starej ceste. Osoba,
  ktorá tým príde o všetky viditeľné tváre, sa ukáže sivo „fotky sa nenašli" (N2, prvá možnosť). Po zrušení zámku
  ju bežný relinker podľa kľúča vráti. Je to ZNÁME OBMEDZENIE: patrí do dokumentácie línie, do zoznamu zmien
  (rada: fotky do zamknutého priečinka presúvaj v Galérii+) a do „čo línia nepokrýva".
- **N3 v `tallyOf` (krok 7):** tvár, ktorej súbor chýba, ale MediaStore má v zamknutom alebo vylúčenom priečinku
  obrázok s rovnakým menom súboru a veľkosťou (`RelinkData.queryImagesWithSize` + `allows`; súbor sa NEČÍTA, len
  metadáta), sa pri sčítaní pred prepnutím ráta ako `outOfScope`, nie `missing`. Je to len počítanie – nič sa
  nikam nezapisuje a žiadny záznam sa nepresúva, takže nesprávna zhoda nemôže pokaziť mená. Test `readyToSwitch`
  pre tento prípad.
- Z kroku 2 vypadáva všetko k R12 (`NewKey.Verify`, prefs `faces_relink_unverified` / `faces_relink_rejected`,
  druhý prechod relinkera). V zozname testov oddielu 5 sa riadok „presun správcom súborov do zámku" mení na:
  „osoba sivo, po zrušení zámku sa vráti s menom; mená sa nikam nepreklopia".
- Kontrola zadaní overí, že R12 v žiadnom zadaní neostalo.

**P2 – Z1 a skryté / `.nomedia`:** vyriešené v M9 (opravený text Z1, kód bez zmeny).

**P3 – kam zavesiť R11.** Jedna funkcia `followMoves(páry stará → nová cesta)` vedľa `FaceRelinker`, volaná
z dvoch miest:
- (b) obal v `tryCopyMoveFilesTo` pre PRESUN (nie kópiu): zdroje sa pred presunom zmerajú (stat), po presune sa
  páry odovzdajú `followMoves`. Pokryje aj presun z dlaždíc priečinkov;
- `updateDBMediaPath` pre premenovanie jedného súboru a skrytie / odkrytie (dnešných 5 volaní).
Premenovanie priečinka ide cez `followFolderRename(starý, nový)`.
Poistky: funkcia je idempotentná (druhé volanie pre ten istý pár nič nespraví); stráž na disku pred zápisom –
stará cesta neexistuje, nová existuje a veľkosť sedí s tým, čo sa zmeralo pred presunom alebo s `content_keys`;
cesta sa NIKDY neháda – pri konflikte „ponechať obe" alebo pri neznámom cieľovom mene sa nespraví nič.
`followMoves` robí len Move s preneseným kľúčom (`Carry`); keď by `decide` chcel Transfer (na novej ceste už tváre
sú), nezapíše sa nič a pár ostane bežnému relinkeru. Presun do Koša sa nenasleduje (cesta v Koši je súkromná
a `allows` by ju pustil). Každý zo 17 riadkov tabuľky mapy dostane v zadaní verdikt: pokrytý ktorým volaním, alebo
`KNOWN_GAPS` s dôvodom; statický test stráži miesta volania.

**P4 – obnova z Koša na inú cestu** (`restoreRecycleBinPaths`, `PcDeleter.restoreOne`): **pokryť**, len keď cieľ
nie je pôvodná cesta; rovnaké poistky ako P3.

**P5 – hromadné premenovania** (`RenameDialog` pre súbory, `RenameItemsDialog` pre priečinky; cesty nevracajú):
**známa medzera** (`KNOWN_GAPS` s dôvodom). V rozsahu ich dobehne bežný relinker podľa kľúča; v zamknutom priečinku
ostanú záznamy na starých cestách – osoba sa neukáže (staré cesty sú stále v zamknutom priečinku), meno ostane
v databáze. Prestavba dialógov knižnice do tejto línie nepatrí.

**P6 – nález 5, súbeh fronty:** `FaceRefreshQueue.rename` je povinné a má byť pod tým istým zámkom ako ostatné
zmeny fronty. Sprísnenie `RefreshFaces.refreshAll` („chýbajúca cesta je vybavená, len keď na nej už nie sú tváre")
len vtedy, keď pisateľ ukáže, že nevytvorí položku, ktorá vo fronte ostane natrvalo (zmazaná fotka s tvárami).
Inak len `rename` a súbeh opísať v rizikách. Žiadna slučka, žiadna trvalá položka.

**P7 – N11:** **áno**, `FaceMetaBackfill.run` zapíše `face_meta_pass_at` len vtedy, keď sa hodnota od začiatku
behu nezmenila (súbežné `markPending` sa neprepíše). Test súbehu čistou funkciou.

Zistenie mapy, ktoré sa stáva pravidlom: dnes `Transfer` vráti `TRANSFERRED` aj vtedy, keď sa rozmery nedali
prečítať, a pár sa už nezopakuje. R11 to nesmie zdediť (Transfer nerobí vôbec); oprava samotného relinkera patrí
do kroku 2 len vtedy, ak je to zmena jednej podmienky s testom – inak do rizík.

## 10. Rozhodnutia k otázkam pisateľa zmluvy a kroku 1 (O1–O10, 8. 12. 09:24)

Pisateľ zmluvy mien položil deväť otázok. Fakty som si overil v strome `rel-0.69` @ `6cde62900`:
`content_keys.computed_at`, `ops.parked_at` a `ops.deferred_at` existujú (schéma sa nemení); `hasPendingOps` volá
len `FamilyAutoSync.retryPendingIfDue` (z pozadia, najviac raz za interval, bez siete); `OpRecorder` vzniká vždy
cez `OpRecorder(app).use { … }` a `FamilyLocal` „jedna inštancia na jeden príjem". O1–O10 sú záväzné rovnako ako
R, M a P; kde zmluva alebo zadanie hovorí inak, opraví sa zmluva alebo zadanie.

| Č. | Otázka | Rozhodnutie |
|---|---|---|
| O1 | P7/N11: nový kľúč nastavení `face_meta_mark_gen` a čistá funkcia `ScopeWork.passAtAfterRun` | **Áno.** Počítadlo len rastie, nikdy sa nenuluje, mení sa pod zámkom `FaceMetaBackfill`. Je to kľúč nastavení, nie databáza – migrácia netreba. |
| O2 | N4: `IndexScope` ako parameter len v súkromných pomocníkoch; vlastnosť triedy pri `FamilyFaces` | **Áno, s poistkou.** Vlastnosť je prípustná len v triedach, ktoré vznikajú na jeden beh: `FamilyFaces` a `OpRecorder` (overené v kóde). Statický test navyše stráži, že `FamilyFaces(`, `OpRecorder(` a `FamilyLocal(` sa nikdy neukladajú do vlastnosti `object`, `companion object` ani do vlastnosti na úrovni súboru – inak by rozsah zostarol a priečinok zamknutý neskôr by sa ďalej bral ako povolený. Nový parameter `context` pri `RefreshFaces.repairUnembedded` a vlastný rozsah v `precomputeKeys` a `prepareFaceKeys` sú v poriadku. |
| O3 | R11 `acceptKnownMove` bez kontroly veľkosti, keď nie je zmeraná veľkosť ani riadok `content_keys` | **Áno, ale len pre premenovanie.** Bez kontroly veľkosti sa smie prijať iba pár, ktorý prišiel z vlastného jednotlivého premenovania, skrytia alebo odkrytia v appke (`updateDBMediaPath`) – pár je presný z povahy veci. Pri PRESUNE (`tryCopyMoveFilesTo`) je veľkosť zmeraná pred presunom povinná; keď chýba (meranie zlyhalo) a nie je ani riadok `content_keys`, presun sa NENASLEDUJE a fotka ide bežnou cestou cez kľúč. Pravidlo je v čistej funkcii a má test na oba prípady. Pôvod páru (premenovanie / presun) je súčasťou vstupu funkcie. |
| O4 | R10a: osoba s cestou v zámku a zároveň s viditeľnou tvárou bez odtlačku | **Platí poradie tabuľky: riadok 2 má prednosť pred riadkom 4** – osoba sa neukáže. Dôvod: osoba zobrazená „bez tvárí" zvádza na zmazanie a zmazaním by odišli aj priradenia v zámku. Známe obmedzenie (do `KNOWN_GAPS` a do poznámok k zoznamu zmien): osoba, ktorej všetky viditeľné tváre sú bez odtlačku a ktorá má aspoň jednu fotku v zámku, sa neukáže, kým nevznikne odtlačok alebo sa zámok nezruší. Skryté fotky bez odtlačku (`.nomedia`, vypnuté zobrazenie skrytých) idú do riadku 3 ako dnes pri tvárach s odtlačkom. |
| O5 | R5/N15: `face_meta_skipped` ukladá len počet, výmena jedného zámku za iný s rovnakým počtom ostane nepovšimnutá | **Ukladať odtlačok množiny, nie len počet.** `face_meta_skipped` je text „počet:súčet", kde súčet je 64-bitový súčet FNV-1a jednotlivých ciest (nezávislý od poradia, stabilný medzi spusteniami – žiadne `hashCode` objektov). `metaDecision` porovnáva celý text. Cesty sa neukladajú. Test: výmena jednej cesty za inú pri rovnakom počte → `RUN`. Nový kľúč navyše netreba. |
| O6 | M2: `FamilySync.hasPendingOps` má rátať aj operácie čakajúce na rozsah | **Áno.** Podmienky: prechod cez čakajúce na rozsah nečíta obsah fotiek ani neráta kľúče, len overí cestu voči rozsahu; nevyvolá sieť ani oznámenie; beží najviac raz za doterajší interval. Testy: (a) len čakajúce na rozsah a priečinok stále zamknutý → nič sa neaplikuje, neodkladá nabok ani nehlási chybu; (b) po odomknutí sa aplikujú bez spárovaného telefónu. |
| O7 | M8: vrátiť z odloženia len operácie, ktorých kľúč pribudol PO odložení (`content_keys.computed_at > parked_at`), a vynulovať `deferred_at` | **Áno.** Prenesený kľúč (R11) si necháva starý `computed_at` a nič nevracia – je to správne, lebo kým riadok kľúča existoval, operácia nikdy nečakala. Test na obe vetvy a na to, že `parkStale` vrátenú operáciu hneď znova neodloží. |
| O8 | Kroky 4 a 5: menovateľ priebehu = všetky cesty, cesty mimo rozsahu sa rátajú ako hotové | **Áno, jedno pravidlo všade** (ako M7): menovateľ všetko, čitateľ hotové + mimo rozsahu, nikdy nepresiahne menovateľ, počet položiek mimo rozsahu sa nikde neukazuje. |
| O9 | `FaceReembedV2.processPhoto` ostáva `private` | **Áno.** |
| O10 | Predpona `scope:` v `wait_key` – môže ňou začínať skutočný obsahový kľúč? | Krok, ktorý predponu zavádza, overí formát obsahového kľúča (`ContentKey`) a pridá test, že kľúč nikdy nezačína `scope:` ani `model:`. Ak by formát takú zhodu pripúšťal, krok sa zastaví a vec ide vedúcemu. |

## 11. Rozhodnutia k otázkam pisateľov krokov 2–8 a k nálezom dvoch kontrol (T1–T30, 8. 12. 10:19)

Pisatelia krokov 2–8 vrátili asi 30 otázok, dve nezávislé kontroly (úplnosť, údaje) 16 nálezov (5× P2, 11× P3).
Všetky nálezy kontrol vedúci prijíma; kde nález alebo otázka ponúka voľbu, platí táto tabuľka. Fakty o dnešnom
kóde som si overil v strome `6cde62900` (`FaceRelinker.relinkOne` a `transferAssignments`).

### Presuny a kľúče (kroky 2 a 3)

| Č. | Vec | Rozhodnutie |
|---|---|---|
| T1 | R12 padlo; presun MIMO appky do zamknutého alebo vylúčeného priečinka nechá osobu sivo „fotky sa nenašli" | **Prijaté známe obmedzenie** (P1 platí). Zadania to výslovne povedia na jednom mieste (SPOLOCNE.md, nový oddiel „Známe obmedzenia línie"), s vetou do zoznamu zmien: „Fotky presúvaj do zamknutého priečinka v Galérii+; po presune iným správcom súborov sa osoba ukáže sivo, kým zámok nezrušíš." R12 sa v žiadnom zadaní nerobí a oddiel povie prečo (nesprávne preklopenie mien je horšie než dočasne sivá osoba). |
| T2 | Medzistav po kroku 2 bez kroku 3 (fotka presunutá v appke do zámku sa nepreklopí, osoba je sivá a ponúka sa na zmazanie) | **Kroky 2 a 3 sa nikdy nezlučujú ani nevydávajú oddelene.** Línia `tvare-zamok` sa do vydávanej vetvy zlučuje len celá (všetkých 8 krokov a kontrola línie). SPOLOCNE.md to povie ako pravidlo línie; medzistav medzi commitmi krokov 2 a 3 je povolená výnimka z pravidla „po každom kroku nie horšie než dnes" a krok 2 ju uvedie vo výsledku. |
| T3 | Obnova zálohy (`PeopleBackup.restore`) počas zámku: kľúče a doplnky pre zamknuté fotky sa vynechajú až do kroku 6 | Stačí veta v kroku 6 (medzistav sa k používateľovi nedostane, T2). |
| T4 | Mená navrhnuté mimo zmluvy (`RelinkPlanner.MoveOrigin`, `MovedFile.origin`, `MovedFile.sizeBefore`, `MoveFacts`, `RelinkPlanner.movesInto`, `RelinkPlanner.needsMeta`, `FaceRelinker.NewKey` s `Compute`/`Carry`, parameter `followFaces` v `Context.updateDBMediaPath`, `ScopeWork.keysToCompute`, `ScopeWork.passAtAfterRun`, prefs `face_meta_mark_gen`, `ScopeWork.skipPrint`, `ScopeWork.shownDone`, `OpDao.countUnparkableOps`, dávkový `V2Sink`) | **Prijaté – zmluva sa doplní.** `zmluva.md` musí po tomto kole obsahovať každé meno, ktoré zadania používajú, a nesmie hovoriť nič, čo zadania menia (O3, O5, tretie volanie `metaWork`, `V2Sink` po dávkach, aliasy vo `findFacePaths`, `peers` v `unparkNewKeys`). Zmluva a zadania hovoria to isté. |
| T5 | Zmluva menuje `PcDeleter.restoreOne`, v kóde je obnova z PC koša v `object PcBin` (súbor `sync/PcDeleter.kt`) | Zmluvu zosúladiť s kódom (`PcBin.restore` / `restoreOne` podľa toho, čo v strome naozaj je). |
| T6 | `FOLDER_RENAME` nemá `sizeBefore` | **Prijaté bez porovnania veľkosti.** Premenovanie priečinka je vlastné premenovanie appky na tom istom úložisku (O3, prvá skupina). Stráž: stará cesta neexistuje, nová existuje. |
| T7 | Prenos riadku `content_keys` pri `Carry` (pisateľ: len pri zhode `size` aj `mtime` so súborom; kontrola: pri presune na iné úložisko alebo na kartu sa `mtime` zmení a fotka v zámku ostane bez kľúča) | **Platnosť riadku sa overuje voči ZDROJU, nie voči cieľu.** `MoveFacts` dostane popri `sizeBefore` aj `mtimeBefore` (jeden `stat` pred presunom). (a) Presun s nameranými údajmi: riadok sa prenesie, ak `row.size == sizeBefore && row.mtime == mtimeBefore` a nový súbor má `length == sizeBefore`. (b) Vlastné premenovanie bez merania (premenovanie súboru, skrytie, odkrytie, premenovanie priečinka – ten istý súbor na tom istom úložisku): riadok sa prenesie, ak `row.size == nový.length && row.mtime == nový.lastModified`. Prenesený riadok dostane `size` a `mtime` NOVÉHO súboru; `content_key` aj `computed_at` ostávajú (O7). Keď podmienka neplatí: v rozsahu sa kľúč počíta znova, mimo rozsahu fotka ostane bez kľúča – známe obmedzenie (T1: po neskoršom presune mimo appky ju relinker podľa obsahu nenájde). Tabuľkový test čistej funkcie (zhoda, iná veľkosť, iný čas zdroja, karta so zaokrúhleným časom cieľa pri platnom zdroji → prenesie). |
| T8 | P6: sprísnenie `RefreshFaces.refreshAll` | **Nerobí sa** (zmazaná fotka s tvárami by ostala vo fronte natrvalo). Platí len povinné `FaceRefreshQueue.rename` pod zámkom fronty; súbeh v rizikách. Krok 4 preto píše len variant bez sprísnenia. |
| T9 | `followFolderRename` a `ENTRIES` statického testu | **Patrí do inventára vstupov aj do `ENTRIES`** – je to vstup, ktorý mení cesty tvárí. |
| T10 | `FaceRelinker`: pri akcii `Transfer` vráti `transferAssignments` bez práce, keď `RelinkData.rawGeometry(newPath)` je `null`, a `relinkOne` aj tak vráti `TRANSFERRED` (overené v kóde) | **Zaradiť do kroku 2** – je to zmena jednej podmienky: `transferAssignments` vracia `Boolean` (`false`, keď sa rozmery nedali prečítať) a `relinkOne` vtedy vráti `Outcome.SKIPPED`, aby sa pár pri ďalšom behu skúsil znova. Mená sa dnes nestratia (ostanú na starých záznamoch), len sa neprenesú; po oprave sa prenesú, keď sa súbor dá prečítať. Test: mapovanie výsledku čistou funkciou alebo test s falošným čítaním rozmerov. |
| T11 | D16 (zámok sa pri premenovaní priečinka presunie s ním) patrí línii „zámok" | **Poradie: najprv línia „zámok", potom „tváre a zámky".** Krok 3 teda ráta s tým, že D16 je v strome; ak by nebol, miesto zapíše do výsledku a nič nedomýšľa. Zadania sa pred programovaním overia proti stromu, z ktorého línia vychádza. |
| T12 | Dva zdroje s rovnakým menom v jednej dávke dostanú v `movesInto` ten istý cieľ (2× P2) | **Cesta sa nikdy neháda (P3):** `movesInto` vráti pár len vtedy, keď (a) cieľ pred presunom NEEXISTOVAL (zistené pred presunom), (b) cieľ je v dávke jedinečný – porovnanie bez ohľadu na veľkosť písmen, lebo úložisko telefónu ich nerozlišuje, (c) po presune cieľ existuje a má `length == sizeBefore`. Pri kolízii sa nenasleduje ŽIADNY z kolidujúcich párov; dobehne ich bežný relinker podľa kľúča (v rozsahu), v zámku ostanú sivo (T1). Testy: dva zdroje s rovnakým menom z rôznych priečinkov; rovnaké mená líšiace sa len veľkosťou písmen; cieľ existoval už pred presunom. |

### Rozsah, priebeh a dopĺňanie (kroky 4, 5 a 8)

| Č. | Vec | Rozhodnutie |
|---|---|---|
| T13 | Priebeh a položky mimo rozsahu: doslovné O8 a M7 (pripočítať mimo rozsahu k hotovým) prezradí počet položiek v zámku (prvé oznámenie „N / spolu"; číslo v Nastaveniach stúpne o počet zamknutých tvárí – 2× P2 pri kroku 7) | **Jedno pravidlo pre VŠETKY ukazovatele priebehu línie (kroky 4, 5 a 7): pomerné pripisovanie `ScopeWork.shownDone(done, total, inScope)` = `done * total / inScope` orezané do `0..total`** (pri `inScope == 0` → `total`). Menovateľ sú všetky položky, na konci je číslo plné, na začiatku nula, a pevné číslo nič neprezradí. Nahrádza doslovné O8 aj M7; krok 7 (`progressOf`, súhrn v Nastaveniach) používa tú istú funkciu. Test: zamknutie priečinka s K nehotovými položkami nezmení číslo o K. |
| T14 | O5 mení zmluvu (`face_meta_skipped` je text „počet:súčet", `metaDecision(…, skippedNow: String, skippedStored: String?)`, `ScopeWork.skipPrint`) | Zmluvu opraviť (oddiely k kroku 5, 6.2 a 9). Pravidlá `metaDecision` podľa pisateľa platia: rovnaký text → `NOTHING`; počet stúpol (aj pri `null` alebo neplatnom uloženom texte) → `STORE_SKIPPED`; inak → `RUN`. Zložená zmena (niečo sa vráti do rozsahu a zároveň pribudne aspoň toľko preskočených ciest) vedie na `STORE_SKIPPED` a vrátené cesty počkajú na najbližší `RUN` (príde s prvou novou fotkou s tvárou) – **prijaté známe obmedzenie**, do oddielu „Známe obmedzenia línie". |
| T15 | Krok 5: `runAll` volá `metaWork` trikrát (zmluva: dvakrát); `FaceMetaBackfill.isPending` do `WORK` a `RELIABLE` | Prijaté oboje (tretie volanie je len pre menovateľ; sprísnenie statického testu je vítané). |
| T16 | Krok 5 nemá obnovu rozsahu počas behu; krok 7 ju navrhuje (`RESCOPE_EVERY`) | **Obnova rozsahu po dávkach vo všetkých dlhých behoch línie** (kroky 4, 5 a 7), tá istá konštanta. Priečinok zamknutý počas behu sa prestane čítať najneskôr po dávke. Test pre každý beh: cesta zamknutá uprostred behu sa po hranici dávky už nečíta. |
| T17 | Krok 8: `IndexStatus.resetCaches` (`@VisibleForTesting internal`) a `facesDoneCache` s `FACES_DONE_TTL_MS = 5000` | Prijaté. |
| T18 | Text `reembed_confirm` nespomína vylúčené priečinky | Doplniť: „Fotky v zamknutých a vylúčených priečinkoch sa nespracujú. Keď zámok alebo vylúčenie zrušíš, spusti prepracovanie znova." |
| T19 | Tvár mimo rozsahu s `detectedAt` v budúcnosti (posun hodín) by `RUN` opakovala pri každom behu | Opraviť podľa nálezu: pri porovnaní so značkou sa čas z budúcnosti berie ako „teraz" (`minOf(detectedAt, now)`), test. |
| T20 | Testy „pri nespoľahlivom rozsahu sa nič nezapíše ako hotové" sú v kroku 4 voliteľné a v kroku 5 podmienené | **Povinné v oboch krokoch** (aj pre `maybeRepairUnembedded`). Stráž, ktorú nikto netestuje, sa neráta. |

### Rodinné prepojenie, záloha a prepočet (kroky 6 a 7)

| Č. | Vec | Rozhodnutie |
|---|---|---|
| T21 | Krok 6: aliasy – `OutOfScope` len z presných ciest by operáciu čakajúcu na alias v zámku po 90 dňoch zaparkovalo bez návratu | Prijaté: druhé volanie `findFacePaths` pre aliasy, zdroj `aliases` vo `WORK`. |
| T22 | Krok 6: `unparkNewKeys` bez obmedzenia na zariadenie by vrátil aj operácie zo zrušeného prepojenia | Prijaté: podmienka `device_id LIKE 'backup:%' OR device_id IN (SELECT device_id FROM peers)`. Operácie zo zariadenia, ktoré už nie je prepojené, ostanú zaparkované. Test. |
| T23 | Krok 6: `OpDao.countUnparkableOps` ako tretí sčítanec `hasPendingOps` | Prijaté (bez neho by používateľ len s obnovou zo zálohy `unparkNewKeys` nikdy nespustil). Prechod ostáva lacný, bez siete a bez oznámenia (O6). |
| T24 | Krok 6: poistka O2 a ďalšie statické kontroly | Prijaté v kroku 6. Navyše (nález kontroly): statický test odmietne aj `IndexScope(` uložený vo vlastnosti `object`, v `companion` alebo na úrovni súboru – taký rozsah zastará. |
| T25 | Krok 6: poradie v plánovači obnovy („neznáma osoba → missing" pred „mimo rozsahu → outOfScope") | Prijaté. Podmienka zobrazenia vety o položkách mimo rozsahu (`r.outOfScope + e.outOfScope > 0`) ide do čistej funkcie s testom (nález kontroly). |
| T26 | Krok 6: kľúč z druhého telefónu sa neoveruje (kľúč začínajúci „scope:" by čakal bez lehoty) | **Prijaté riziko, `OpCodec` sa nemení** (druhý telefón je rodina; nič sa nestratí ani neprezradí). Zapísať do rizík kroku 6. |
| T27 | Krok 7: `V2Sink` po dávkach (`done(List<Triple<Long, ByteArray, ByteArray?>>)`, `failed(List<Pair<Long, ByteArray?>>, state)`), `processPhoto` bez parametra `staging` | Prijaté, zmluvu upraviť (T4). `processPhoto` ostáva súkromná (O9). |
| T28 | Krok 7: dvojča N3 dvoma prechodmi `tallyOf`; `catchUp` pri výnimke jednej fotky zapíše `putFailed`; `catchUp` beží pri každom behu úlohy tvárí bez intervalu | Prijaté všetko. `catchUp` bez intervalu (vzorka 5 000 ciest je zlomok sekundy); obmedzenie až podľa merania na telefóne. |
| T29 | Krok 7: chýba test „osoba celá v zámku je skrytá" cez celú cestu `PeopleIndex.build` → `withUnembedded` → `filterPersons` (P2) | **Povinný test v kroku 7** (po prepnutí na v2) a rovnaký test diery R10a v kroku 1 (pred prepnutím). Test musí zlyhať, keď sa `PersonGrouper.visiblePerson` rozbije. |
| T30 | Statický test rozsahu: `KNOWN_GAPS` sa smie len zmenšovať, ale nikto to nestráži; `SCANNED` nepokrýva čítačky mimo `faces/` (`BundleApplier.keyFor`/`localBoxes`, `FamilyInbox.keyFor`, `FamilySend.keyFor`, `BundleBuilder.keyFor`, `PeopleBackup*`) | Doplniť: (a) strop – test porovná počet položiek `KNOWN_GAPS` s konštantou v teste a každá položka musí stále zlyhať aspoň jednu kontrolu (vyriešenú medzeru treba zo zoznamu vyhodiť a strop znížiť); (b) `SCANNED` rozšíriť o vymenované súbory. Obmedzenia, ktoré nie sú medzerou statického testu (T1, T7, T14, O4), NEPATRIA do `KNOWN_GAPS`, ale do oddielu „Známe obmedzenia línie" v SPOLOCNE.md, ktorý sa prenesie do poznámok k zoznamu zmien. |

### Zistené mimo línie (nerieši sa tu, ide do otázok pre Lukáša)

- Záloha osôb (`PeopleBackup.create` aj automatická) vynecháva tváre na fotkách v zamknutých priečinkoch a hlási
  ich počet. Mená osôb, ktoré sú LEN na zamknutých fotkách, sa tak do zálohy nedostanú. Je to dnešné správanie
  a je to voľba medzi súkromím (záloha neprezradí, čo je v zámku) a úplnosťou zálohy. Rozhodne Lukáš; dovtedy sa
  nemení. Hlásenie počtu vynechaných vidí len ten, kto zálohu práve robí.
- `updateFaceIndexingSummary` počíta aj tváre v zámku – preveriť pri kroku 8 (R10), či číslo neukazuje viac, než má.

## 12. Rozhodnutia po dopracovaní zadaní (T31–T38, 8. 12. 11:15)

Dopracovanie zapracovalo 15 zo 16 nálezov (jeden bol neplatný: R12 je vylúčené s dôvodom na viacerých
miestach). Nezávislá kontrola dala verdikt „ok" a 11 drobných nálezov P3; tie som do zadaní zapísal sám, bez
ďalšieho kola. K ôsmim otázkam pisateľa:

| Č. | Vec | Rozhodnutie |
|---|---|---|
| T31 | T19 doslovne (`minOf(detectedAt, now) > face_meta_pass_at`) nepomôže – „teraz" je vždy neskôr než začiatok posledného behu | **Potvrdené riešenie pisateľa:** nové tváre sa rátajú len v rozsahu, novým dotazom `FaceDao.getPathsNewNeedingMeta(since)` filtrovaným cez `ScopeWork.metaWork` (len text dotazu, schéma sa nemení). Tvár v rozsahu s časom v budúcnosti spúšťa `RUN`, kým má neúplné údaje a kým ju hodiny nedobehnú; pri nejasnom rámčeku (`box_space` ostane 0) to platí ako dnes. Do rizík kroku 5. |
| T32 | T13: pomerné `shownDone` prezradí počet tvárí v zámku tomu, kto pozná číslo PRED zamknutím aj PO ňom (K = total·(1 − s1/s2)) | **Prijaté zvyškové riziko.** Kto videl číslo pred zamknutím, videl vtedy aj samotné fotky; kto príde až po zamknutí, z jedného čísla nevyčíta nič. Zmluva 11 a tvare-4 to povedia presne: čitateľ sa zamknutím nezvýši o počet v zámku; pomer pred a po je prijatý. |
| T33 | T10 menuje `FaceRelinker.relinkOne`, v strome je to súkromné `FaceRelinker.apply` | **Platí meno zo stromu (`apply`).** T10 sa číta s týmto menom. |
| T34 | T16 chce test obnovy rozsahu pre každý dlhý beh; `RefreshFaces.run` a `FaceReembedV2.runRound` potrebujú modely tvárí, ktoré v Robolectricu nemusia bežať | **Povinné všade:** čistý test `ScopeWork.rescoped` a statická kontrola 3.6 bod 17. **Behový test** je povinný tam, kde beh modely nepotrebuje (`FaceMetaBackfill`, brány `catchUp`). Pri `RefreshFaces.run` a `FaceReembedV2.runRound` krok behový test skúsi; ak modely v Robolectricu nejdú, napíše to do `not_verified` (nie je to nesplnený bod). |
| T35 | T7 pri obnove z Koša: `mtimeBefore` je čas súboru v Koši; ak presun do Koša čas nezachová, `carryKey` riadok neprenesie | **Prijaté** (známe obmedzenie 2). Nič sa nestratí: v rozsahu kľúč dopočíta bežný relinker z obsahu, v zámku tváre počkajú na odomknutie. Iné meranie by znamenalo zápis do Koša alebo nový stĺpec – mimo línie. |
| T36 | Krok 8: `updateFaceIndexingSummary`, `getFaceCount` a `getPhotosWithFacesCount` rátajú aj tváre v zámku | **V línii sa nemenia.** Krok 8 ich len preverí a zapíše návrh. Súhrnné číslo samo počet v zámku neprezradí (rovnaký zvyšok ako T32) a rovnaké súčty majú aj iné úlohy spracovania – zmenia sa naraz po línii „zámok". |
| T37 | Príloha B v tvare-1: `BundleBuilder.build` stráži rozsah cez vlastnú metódu `isAllowed` | **`BundleBuilder.isAllowed` sa zapíše ako brána (`GATED`)**, ak krok 1 overí, že pre každú cestu rozhoduje cez `IndexScope` / `Visibility` a nemá vlastnú výnimku. Ak má, je to nález do výsledku kroku 1, nie dôvod na zaradenie `build` medzi `PRIMITIVE`. |
| T38 | Nové mená tohto kola: `ScopeWork.rescoped`, `EmbedVersionRules.V2Progress`, `RelinkPlanner.carryKey`, `MovedFile.mtimeBefore`, `MoveFacts.newMtime` / `keyMtime`, `FaceDao.getPathsNewNeedingMeta`, `restoreMessage` (v `PeopleBackupUi.kt`), `FaceIndexer.maybeRepairUnembedded` ako `internal`, `KNOWN_GAPS_CAP`, `T/ui/FaceRelinkTransferTest.kt` | **Potvrdené** (sú v zmluve). |

K nálezom kontroly, ktoré menia viac než slovo:
- **Vstupná podmienka línie (nález 7):** krok 1 vyžaduje `VERSION_NAME` 0.69.0 alebo vyššiu a commit zlúčenia
  línie „zámok" v histórii (`git merge-base --is-ancestor <commit> HEAD`). Commit dá vedúci do kontextu línie;
  bez neho krok 1 vráti „čaká na líniu zámok" a nič nevytvorí.
- **`FaceMetaBackfill.isPending` (nález 5):** krok 1 ho zapíše do `WORK`, `RELIABLE` aj `KNOWN_GAPS` („krok 5");
  krok 5 medzeru zavrie spolu s `run` a `runAll` – tri medzery, strop −3.
- **Hromadné premenovanie vnútri zámku (nález 1):** osoba je skrytá, nie sivá; po zrušení zámku ju preklopí
  relinker (P5).

Tým sú zadania línie „tváre a zámky" uzavreté. Programovanie začne až po zlúčení línie „zámok" a po slove
Lukáša k týždennému limitu; pred ním sa fakty zadaní overia proti stromu, z ktorého línia vyjde.

**Doplnené 8. 12. 11:20:** zvyšných desať drobných opráv z kontroly (nálezy 2–11) a rozhodnutie T37 sú v zadaniach
zapísané skriptom `nastroje/tvare-p3.py` (20 úprav v `zmluva.md` a `tvare-1`, `-3`, `-4`, `-5`, `-7`, `-8`; každé
miesto sa muselo nájsť práve raz). Stav pred úpravou je v `zadaniaTvare/tmp/pred-p3/` (neukladá sa).
