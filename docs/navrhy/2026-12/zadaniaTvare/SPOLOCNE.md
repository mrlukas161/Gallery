# Línia „Tváre a zamknuté priečinky" – dodatok k spoločným pravidlám

Platí celý súbor <scratchpad>/zadania69/SPOLOCNE.md
(projekt, železné pravidlá, poistka, git, prostredie, `gw.sh`). Tento dodatok ho pre túto líniu mení a dopĺňa.
Kde sa líšia, platí dodatok.

## Línia
- Kľúč línie: `tvare` · vetva: `tvare-zamok` · pracovná kópia:
  <scratchpad>/wt69/tvare
- Vetva vzniká z `origin/rel-0.69` až PO vydaní 0.69.0. Krok 1 to overí: `gradle.properties` na
  `origin/rel-0.69` má `VERSION_NAME=0.69.0`. Ak nie, krok 1 nič nevytvorí a vráti „čaká na 0.69.0".
- Vytvorenie (len krok 1): `git -C /home/user/gallery fetch origin rel-0.69` a
  `git -C /home/user/gallery worktree add -b tvare-zamok <pracovná kópia> origin/rel-0.69`.
  Ak pracovná kópia už existuje, použi ju.
- Osem krokov na jednej vetve: `tvare-1.md` … `tvare-8.md`. Poradie je záväzné, krok 8 smie ísť kedykoľvek po
  kroku 1. Po každom kroku sa strom skompiluje, testy prejdú a appka je sama osebe v poriadku: žiadny
  medzistav nesmie meno stratiť ani ukázať tam, kde nemá.
- Push len do `origin/tvare-zamok`. Do `rel-0.69` zlučuje vedúci.

## Záväzné podklady (pri rozpore platí skorší)
Cesty sú v <scratchpad>/.
1. `diag/tvare-zamok/rozhodnutia-veduceho.md` – Z1, Z2, R1–R13, prijaté nálezy, oddiel 8 (M1–M10) a oddiel 9
   (P1–P7). Oddiely 8 a 9 majú prednosť pred oddielmi 0–5. R12 PADLO (P1).
2. `zadaniaTvare/zmluva.md` – mená, podpisy, kľúče prefs, texty. Meno zo zmluvy nemeň.
3. `zadaniaTvare/mapa-mena.md` (R10a, R9, R9a, R9b, R3, R13, N12) a `zadaniaTvare/mapa-presuny.md`
   (relinker, R11, nálezy 4, 5, N11). Ich návrhy platia, len kde ich rozhodnutia nezmenili.
4. Na pozadie: `diag/tvare-zamok/oponentura-udaje.md`, `oponentura-uplnost.md`, `navrh.md`, `mapa-ulohy.md`,
   `mapa-viditelnost.md`; `diag/zamok-podpriecinky/rozhodnutia-veduceho.md` (D10, D16, D17).

## Dve zásady
**Z1 – Obsah súboru mimo rozsahu sa na pozadí nikdy nečíta.** Mimo rozsahu = cesta, ktorú nepustí
`IndexScope.allows`: zamknutý priečinok (aj zamknutý predok) alebo vylúčený priečinok. Skryté priečinky
(`.nomedia`) a skryté fotky do rozsahu patria ako dnes (M9). V kóde aj v textoch píš „zamknuté a vylúčené".
„Čítať obsah" = pixely, EXIF, hlavička (rozmery), bajty na obsahový kľúč.

Z1 dovoľuje LEN toto (uzavretý zoznam):
1. stat (`exists`, `length`, `lastModified`) a dotaz do MediaStore, len na zistenie „chýba" alebo „presunulo
   sa" (R1); inde je kontrola rozsahu pred stat aj pred rozpočtom;
2. zmenu ciest v našich databázach (R11; R12 sa nerobí);
3. akciu používateľa nad jednou fotkou, ktorú otvoril po PIN-e a appka ju sama prepisuje: len obsahový kľúč
   (nález 4). Rozpoznávanie tvárí ani tam nie (R7).

**Z2 – Meno sa nikdy nestratí a nikdy sa neukáže tam, kde nemá.** Riadky `faces`, priradenia, odložené,
„nie je to on" a operácie sa kvôli zámku nemažú. Osoba, ktorej všetky priradené tváre sú v zamknutom
priečinku, sa neukáže. Po zrušení zámku sa všetko vráti samo. Pri rozpore vyhráva Z1 a Z2 sa dosiahne bez
čítania obsahu.

## Čo do línie nepatrí
- T3/T5: mená osôb skrytých zámkom vo výberoch a hľadaní, učenie modelu z tvárí v zámku (zoznam miest je
  v `mapa-mena.md`, oddiel 1.6). Ak na ne narazíš, len ich zapíš.
- Zmena Room entít, stĺpcov alebo verzií people.db, faces.db, extras.db, family.db. Ak sa krok bez nej nedá,
  ZASTAV a napíš to do výsledku. Texty dotazov DAO meniť smieš (Room exportuje schému, nie dotazy).
- Nová úloha na pozadí, nový spúšťač, hák na zrušenie zámku.
- R12 (zhoda podľa mena, veľkosti a času pre súbory mimo rozsahu). Presun mimo appky do zámku je známe
  obmedzenie: osoba ostane sivo „fotky sa nenašli" a po zrušení zámku ju vráti bežný relinker.
- Zmena `IndexScope.allows` alebo `VisibilityRules` (rozsah ostáva „zamknuté a vylúčené", M9).

## Koordinácia s inými líniami
- Línia zámkov (zamok-1…4, 0.69.1) mení `helpers/Visibility.kt`, `helpers/VisibilityRules.kt` a premenovanie
  zamknutého priečinka. Táto línia vo `Visibility.kt` pridá LEN `val loaded`. Ktorá línia sa zlúči prvá, určí
  vedúci; druhá sa prebázuje. Nikdy nerieš konflikt v `Visibility*` sám – zastav a napíš.
- D16: premenovanie zamknutého priečinka presúva zámok. `FaceRelinker.followFolderRename` (krok 3) beží v tom
  istom callbacku `DirectoryAdapter.renameDir`. Ak zámok ešte nie je zlúčený, krok 3 zapíše miesto do výsledku.
- D10: úlohy smú cestu len preskočiť, nikdy nič nemazať. D17: `Visibility`, `IndexScope`, `FaceVisibility`
  ostávajú podľa predka.
- Línia začína po 0.69.0, keď sú línie 0.69 (E0′, E2a, E1a) zlúčené. Mená súborov a funkcií hľadaj v
  aktuálnom strome (E1a presúva kód `MainActivity` do `activities/main/*`; jej `SearchTab` ráta osoby cez
  `FaceVisibility.filterPersons`). Zadania vychádzajú zo stromu `fc9e04859`; čísla riadkov sa posunú.
- Pred každým krokom `git fetch origin`. Ak sa `origin/rel-0.69` pohol, neprebázuj sám; napíš to do výsledku.

## Testy línie
- Čistá logika (`ScopeWork`, `PersonGrouper`, `RelinkPlanner`, `EmbedVersionRules`) = JUnit v `T/faces/`.
  Žiadny test, ktorý prejde aj s pokazenou funkciou (napr. len „nehodí výnimku").
- Statický test `T/conventions/FaceScopeStaticTest.kt` (zmluva, oddiel 3) beží vždy. `KNOWN_GAPS` a
  `MOVE_GAPS` sa smú len zmenšovať. Každý krok vymaže medzery, ktoré zavrel; test ho k tomu donúti.
- Robolectric beží LEN v balíku `org.fossify.gallery.ui` a len s `-Pui` (`app/build.gradle.kts` ho inak
  vylúči). Test, ktorý potrebuje Android (`Context`, prefs, Room v pamäti), patrí tam.
- Testy z rozhodnutí, oddiel 5, majú existovať najneskôr v kroku, ktorý ich tému robí. Zoznam s krokmi je
  v každom zadaní v časti „Testy".

## Brána línie
- Počas kroku: `:app:compileFossDebugKotlin` a cielené testy, spájaj úlohy do jedného volania `gw.sh`.
- Na konci KAŽDÉHO kroku: `:app:testFossDebugUnitTest :app:detekt` a `git status --short app/schemas` prázdny.
- Na konci krokov 1, 4, 6 a 7 navyše dymové testy v oboch režimoch:
  `:app:testFossDebugUnitTest -Pui --tests 'org.fossify.gallery.ui.*'` a
  `:app:testFossReleaseUnitTest -Pui -Pandroid.onlyEnableUnitTestForTheTestedBuildType=false --tests 'org.fossify.gallery.ui.*'`.
- Na konci POSLEDNÉHO kroku línie raz celá brána zo SPOLOCNE.md (unit testy, detekt, `lintFossDebug`, dymové
  testy v oboch režimoch). Všetko `exit=0`. Do výsledku počty testov z oboch dymových behov.
- **Krok 7 sa nezlučuje bez dobehnutia R13** (`FaceReembedV2.catchUp`). Krok 7 bez neho je neúplný, aj keď
  testy prejdú.

## Texty
Nové texty do `app/src/main/res/values/strings_tvare_zamok.xml`, predpona kľúčov `tz_`. Existujúce upravuj na
mieste (`reembed_confirm` vo `values/strings.xml`). Presné znenie je v zmluve, oddiel 10; nemeň ho. Ak ho
`T/texty/SlovakTextsTest.kt` odmietne, zastav a napíš prečo.

## Čo vrátiť po každom kroku
Štruktúrovaný výsledok podľa SPOLOCNE.md (vetva, posledný commit plné SHA a pushnutý, čo je hotové po bodoch,
čo nie a prečo, príkaz → exit, `not_verified`, riziká, `changelog`). Navyše:
- `known_gaps`: obsah `KNOWN_GAPS` (a od kroku 3 `MOVE_GAPS`) po kroku, a čo krok z nich vymazal;
- `contract_deviations`: každé meno alebo podpis, ktorý sa od zmluvy líši, s dôvodom (prázdne = žiadne);
- `found_outside`: čo si našiel k T3/T5 alebo inde mimo línie (len zapísať);
- vety do zoznamu zmien píš pre používateľa, bez technických slov; krok bez viditeľnej zmeny vráti prázdne pole.
