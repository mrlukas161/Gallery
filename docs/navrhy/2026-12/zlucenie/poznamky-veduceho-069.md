# Poznámky vedúceho k 0.69 (priebežne; podklad pre bránu a zoznam zmien)

## E2a krok 1 (469f0b2ce) – mazanie
- Riziko z výsledku kroku: „smart albumy" (helpers/SmartAlbums.kt, predvolene vypnuté) berie DeletePolicy v Priečinkoch
  ako skutočné priečinky – potvrdenie povie „Fotky a videá priamo v priečinku … pôjdu do Koša", ale
  MainActivity.deleteFolders ich vyfiltruje (nie sú adresáre) a nič sa nestane. Overiť v bráne (pohľad „mazanie");
  oprava: pre smart album výsledok NOTHING s krátkou hláškou, alebo položku Zmazať pri ňom neponúkať.
- Veta o prázdnom priečinku (A23) sa ukazuje len tam, kde sa to vie lacno; v albume s filtrom médií môže sľúbiť
  zmazanie priečinka, ktorý ostane (deleteDirectoryIfEmpty to overí). Overiť znenie v bráne (pohľad „texty").
- Popisy tlačidiel potvrdenia („Do Koša", „Vymazať natrvalo", „Vysypať Kôš", Áno/Nie pri Obľúbených) zvolil
  programátor – pozrieť na snímkach.
- Kto mal zapnuté „Stále preskočiť potvrdenie", uvidí potvrdenie znova (zámer OD-12) – patrí do zoznamu zmien.

## Známe veci mimo 0.69.0 (do poznámky pre bránu, aby ich nehlásila ako regresiu)

Tieto medzery existujú už v 0.67.4 aj 0.68.0 a majú vlastnú líniu. Brána ich má hlásiť len vtedy, keď ich 0.69.0
**zhoršila** (nový povrch, ktorý ukáže viac ako doteraz).

- **Zamknutý priečinok nechráni podpriečinky** v zdedených častiach (mriežka Priečinkov, otvorenie albumu a fotky,
  widget, skratky, výber pre inú appku, výber priečinka z knižnice). Línia „zámok", rozhodnutia v
  `diag/zamok-podpriecinky/rozhodnutia-veduceho.md`. Nové karty musia brať zoznamy cez `Visibility`.
- **Päť úloh spracovania tvárí** číta aj zamknuté súbory (samostatná línia po „zámku").
- **`skip_authentication` z cudzej appky** (krok 3 línie „zámok").
- **Premenovanie** zamknutého priečinka alebo jeho nadradeného priečinka zámok stratí (krok 2 línie „zámok").

## Zoznam vedúceho po 0.69.0 (doplnené 8. 12.)

- Línia „zámok" (4 kroky) a po nej tváre. Zadania až nad stromom so zlúčenými E1a + E2a
  (`workflows/zadania-zamok.js`, args `{tree, treeDesc, base}`).
- Línia H2 (SigLIP 2): jadro na vetve `h2-siglip2` už teraz, UI (H2-8) po 0.69.0, súbory (H2-0) po súhlase Lukáša.
- Línia „heslo-mazanie": texty `fingerprint_setup_successfully` a `protection_setup_successfully` radia
  „preinštaluj appku". Doplniť, že mená osôb vráti záloha v `Documents/Galeria+/zalohy`, alebo radu zmeniť.
- Otázky na Lukáša (nie sú blokujúce): má on alebo manželka zamknutý priečinok a pamätajú si zámok; chce cestu
  „zabudnutý zámok" cez zámok obrazovky telefónu.

## Dodatok E2a-D1 (8. 12., po kroku 2)

Krok 2 línie E2a sám uviedol riziko: po voľbe „Spustiť bez hľadania predmetov" služba zapíše chybu
`a3_clip_metered_skipped`. Rozhodnutie vedúceho: vedomá voľba nie je chyba. Zadanie je v
`zadania69/e2a-d1.md`. Krok 3 už bežal, keď sa na to prišlo, preto ide dodatok ako samostatný malý krok
na vetve `ui069-e2a` po skončení línie (s nezávislou kontrolou), pred zlúčením do `rel-0.69`.

Skúšobné zlúčenie E1a (a9d78661b) + E2a (1f78c2485) nanečisto: jediný konflikt je poznámka v jednom riadku
`ui/FunctionMap.kt` (riadok o stiahnutí modelu) – berie sa znenie z E2a.

## Snímky kroku 2 línie E1a – pohľad vedúceho (8. 12. ráno)

Snímky `diag/snimky/069/krok2/01…05` (411 × 915 dp, skúšobná kópia). Čo z nich vyšlo:

- **Popisy v spodnej lište** boli vidno len pod vybranou kartou → rozhodnutie A42 (vždy), robí krok 3 (dodatok S1).
- **Text v hľadacom poli orezaný** („Hľadať v celej kniž…", „Hľadať osobu, text, miesto alebo pre…") → A43:
  „Hľadať v knižnici" a „Osoba, miesto, text alebo predmet", robí krok 3 (dodatok S2).
- **Snímky sa nedali použiť na A39** (okno „Skúšobná kópia" cez celú obrazovku, prázdna knižnica) → krok 3 pripraví
  naplnenú knižnicu a tvrdenie „aspoň štyri celé riadky náhľadov" (dodatok S3). Brána má snímky kroku 3 dostať
  v parametri `shots`; ak mriežka Fotiek ostane v Robolectricu prázdna, A39 ide do zoznamu „over na telefóne".
- V poriadku: čipy Zbierok, prázdne stavy, ⋮ na Priečinkoch, odkaz „Všetky spomienky ›".

## Týždenný limit používania (8. 12.)

- 04:51 všetci pomocní agenti zastali na týždennom limite; od 08:24 znova bežia. Údaje relácie: príplatkové
  používanie vypnuté, limit 3 % o 08:29, 4 % o 08:33, 5 % o 08:41 (sedem agentov naraz ≈ 1 % za 4–8 minút),
  obnova 12. 12. o 13:00.
- Pravidlo vedúceho: prednosť má 0.69.0 (kontrola a zlúčenie E2a, krok 3 E1a, brána, skúšobná kópia). Rozpísané
  zadania H2 a „tváre a zámky" dobehnú. Programovanie línií H2, „zámok" a „tváre a zámky" sa nespustí pred
  skúšobnou kópiou 0.69.0 a bez Lukášovho slova, koľko z limitu smie ísť na ne.

## Stav 8. 12. 2026, 09:02 – E2a zlúčená, E1a beh B beží

- E2a: nezávislá kontrola celej línie (kroky 1–3 + D1) – verdikt ok, v kóde 0 nálezov; jediný nález P3 sa týka
  viet zoznamu zmien (rozhodnuté v changelog-069-podklady.md). Zlúčené do `rel-0.69` ako `6cde62900`
  (strom zhodný s `f37a07281`, brána na ňom prešla: 1 088 testov, detekt, lint, dymové 150/0 v oboch režimoch).
- E1a beh A: opravy `673f6cb08`, kontrola opráv ok, 0 nálezov.
- E1a beh B (wf_aecc7adf-543): krok 1 = zlúčenie `rel-0.69` + karta Viac (`e1a-3.md` bez bodu 6), krok 2 = dodatok
  vedúceho (`e1a-3-dodatok.md`: S1 popisy lišty, S2 „Hľadať v knižnici", S3 snímky s naplnenou knižnicou + bod 6).
  Dôvod rozdelenia: krok „karta Viac" je sám najväčší krok línie; snímky s naplnenou knižnicou sú samostatná
  úloha v testoch a zaslúžia si čistý kontext.
- Pre bránu 0.69: neoverené miesta z E2a – čítanie príznaku `without_objects` z intentu v `onStartCommand`
  (dymový test volá `allTasks` reflexiou); správanie na telefóne (mobilné dáta bez modelu).

## Limit používania – merania 8. 12.
- 08:29 3 %, 08:33 4 %, 08:41 5 % (sedem agentov), 08:58 7 %, 09:24 9 % (štyria agenti: ≈ 2 % za 26 min, ≈ 4,6 % za hodinu).
- Obnova limitu 12. 12. 13:00. Pravidlo: 0.69.0 má prednosť; programovanie ďalších línií až po skúšobnej kópii
  a slove Lukáša.
- 09:39 10 % (traja až štyria agenti: ≈ 1 % za 15 min, ≈ 4 % za hodinu). Do obnovy ostáva ≈ 99 hodín, takže
  trvalo udržateľné tempo je ≈ 0,9 % za hodinu. Odhad na dokončenie 0.69.0 (druhý krok karty Viac, kontrola,
  oprava, krížová kontrola celku, opravy po nej): 15–20 %. Potom stáť a čakať na Lukáša.

## Stav 8. 12. 2026, 09:40 – E1a beh B: krok 1 hotový (104fda9b0)
- Zlúčenie rel-0.69 do ui069-e1a = 734de150e; karta Viac = 104fda9b0 (pushnuté). 1 160 testov, dymové 188/0
  v oboch režimoch, detekt, lint. Beží krok 2 (dodatok vedúceho: popisy lišty, „Hľadať v knižnici", snímky).
- Riziká z kroku 1, o ktorých rozhodne vedúci po snímkach:
  1. Nadpis sekcie a prvý riadok majú rovnaký text „Spracovanie knižnice" (dvojitý text pod sebou).
  2. Odkaz z karty Viac na „Import tvárí z Picasy" rozbalí Pokročilé nástroje a rozbalenie sa uloží natrvalo.
  3. ⋮ na kartách Hľadať a Viac je po presune „Ďalšie aplikácie" prázdna – overiť na snímkach, či ikona zmizla.
  4. Pomoc s batériou na karte Viac zmizne až po návrate do appky (obnova pri ukázaní karty).
- Tretie kolo zadaní SigLIP 2 beží (wf_60a16a1c-33c): 8 nálezov + R52–R60, potom nezávislá kontrola.

## Stav 8. 12. 2026, 10:32 – E1a beh B hotový, kontrola „ok", beží dodatok 2

- Beh B: krok 1 `104fda9b0` (karta Viac), krok 2 `e49655c7f` + `ee694565d` (A42, A43, snímky s naplnenou
  knižnicou). 1 160 bežných testov; dymové 193 (48 preskočených) v skúšobnej kópii a 193 (47) v ostrej appke.
- Nezávislá kontrola línie (Opus): verdikt **ok**, jediný nález P3 – odkaz z Viac na „Import tvárí z Picasy"
  rozbalí „Pokročilé nástroje" a rozbalenie sa zapamätá (`adv_tools_open`). **Rozhodnutie vedúceho: ostáva
  tak** (správa sa rovnako ako po ručnom ťuknutí, vráti sa jedným ťuknutím, nič sa nestratí). Skript po kontrole
  spustil opravu aj pre tento P3; beh som zastavil a rozpracovanú zmenu v `SettingsActivity.kt` zahodil
  (pracovná kópia čistá na `ee694565d`).
- Dodatok 2 (`zadania69/e1a-4-dodatok.md`, beh `wf_900dc235-9a1`, programátor Sonnet + kontrola Opus):
  V1 nadpis sekcie „Knižnica", V2 popisy riadkov na 2 riadky, V3 ikona Prepojeného telefónu, V4 snímky Priečinkov
  (jediný pokus: odfotiť až po snímke s ponukou; inak nechať).
- Návrh zoznamu zmien opravený podľa kódu a snímok: karta Hľadať = pole + Ľudia a Miesta (Dokumenty, Špeciálne
  fotky a Obľúbené sú v Zbierkach na Priečinkoch); doplnené popisy lišty, „Zastaviť spracovanie", export nastavení.
  Overené v kóde: `e1a_tabs_notice` (jednorazové vysvetlenie s „Čo je nové"), Späť → úvodná karta
  (`MainActivity.onBackPressedCompat`), otočenie (`STATE_TAB`), „Fotoaparát pre PC" na Viac len s fotoaparátom
  (`Show.CAMERA`).
- Známe drobnosti pre stránku na vyskúšanie: karta Hľadať je pod dvoma kartami prázdna (0.69.1 môže pridať
  nedávne hľadania); 4 celé riadky Fotiek vychádzajú na Xiaomi 15 presne na hranu (odhad líšt 40 + 24 dp);
  náhľad videa a náhľady priečinkov sa v testovom prostredí nekreslia – treba pozrieť v telefóne.

## Stav 8. 12. 2026, 11:20 – záverečná kontrola 0.69.0 dobehla, beží línia opráv „brana069"

- **Brána testov** na `6956dd49e` (0.69.0 / 95): kompilácia, testy, dymové testy v oboch režimoch (193), skladač
  Sféry, schémy bez zmeny, detekt, lint – všetko prešlo (10:57).
- **Krížová kontrola** (`brana-069.js`, dva behy `wf_50daf384-560` a `wf_022a99d1-e3f`): desať pohľadov,
  34 agentov, žiadny pohľad nevypadol. Každý nález overil nezávislý vyvracač.
  - **P1 – pád.** `MainActivity.refreshItems()` po zlúčení E1a + E2a volá `mState.visibilityChanged()`, ale
    `DirectoryAdapter` ho volá z vlákna na pozadí. „Zmazať" na dlaždici Obľúbené zhodí appku; po premenovaní
    priečinka a po vysypaní Koša z mriežky sa ukáže chybová hláška (operácia sa vykoná). Našlo päť pohľadov
    nezávisle (mazanie, viditeľnosť, hlavná obrazovka, súhra, testy). Žiadny test to nechytal, lebo testy volali
    `refreshItems()` len z hlavného vlákna.
  - **P2 – súkromie.** Vylúčenie, skrytie alebo zamknutie priečinka mimo hlavnej mriežky (Nastavenia, ⋮ albumu,
    import) nezneplatní kartu Fotky ani pás Spomienka; starý zoznam ostane, kým sa nenačíta nový. Chyba je už
    v 0.68, v 0.69 je však karta Fotky na hlavnej lište.
  - **P3 v kóde:** Späť na úvodnej karte potichu vyjde z podpriečinka skrytej karty Priečinky; text
    `c4_recent_failed` so starým menom „Posledné"; karta Viac po reštarte neukáže uloženú chybu spracovania;
    veta potvrdenia „Zastaviť spracovanie" sľubuje viac, než platí; chýba test „prepnutie karty ukončí výber".
  - **P3 v zozname zmien:** sedem viet (R1–R7): pás po aktualizácii „raz"; Kôš v ⋮; karta Hľadať a Obľúbené;
    mazanie priečinka „povie presne"; „neukáže starý zoznam"; Vyskúšaj s Košom; úvodná karta označená NOVÉ, hoci
    voľba je od 0.60 a Späť od 0.66 (nové sú len štyri voľby, prevod a otočenie).
- **Rozhodnutia vedúceho:**
  1. P1, P2 a P3 v kóde opraví línia `brana069` (vetva `oprava069-brana`, dva kroky, Opus, s nezávislou
     kontrolou): krok 1 vlákna + Späť + text + test výberu, krok 2 podpis viditeľnosti, okamžité zmiznutie
     starého zoznamu, stav chyby na karte Viac a veta potvrdenia. Zadania `zadania69/brana069-1.md`, `-2.md`,
     nálezy doslova v `brana069-nalezy.md`.
  2. Vety zoznamu zmien opraví vedúci skriptom `nastroje/changelog-069-opravy.py` (každý starý text práve raz,
     kontrola párových značiek); R5 dostane znenie až podľa toho, čo krok 2 naozaj urobí.
  3. **Odložené na 0.69.1:** „Zastaviť spracovanie" a bodka reagujú aj na indexovanie polohy z obrazovky Miesta,
     ktoré služba nezastaví (zásah do `IndexingService` tesne pred vydaním nechcem).
  4. **Vyvrátené, bez zmeny:** testy `NavigationMap`/`FunctionMap` ťukajú bez kontroly viditeľnosti – každá
     podmienená viditeľnosť na hlavnej obrazovke má vlastný test; navrhnutá kontrola položiek ⋮ by rozbila
     zámerne skryté riadky (A35). Rovnako vyvrátený nález k vete o poli hľadania (vetu aj tak spresňujem).
- Pohľad „očami Lukáša" spočítal ťuknutia pre 15 bežných úloh v 0.68 a 0.69: žiadna úloha nemá viac ťuknutí
  bez dôvodu z rozhodnutí; Dokumenty 2 → 1, zastavenie spracovania z ≥ 4 na 3, Zálohovať osoby kratší posun;
  o jedno viac majú len úlohy s novým potvrdením pred spracovaním (A5, A11, A12). Použijem na stránke výsledku.
- Zadania línie „tváre a zámky" sú uzavreté (rozhodnutia T31–T38 + 20 drobných úprav skriptom).
- Do 0.69.1 na preverenie (z časti „nepreverené" pohľadov, nie sú to potvrdené nálezy): spomienka spočítaná pri
  prvom spustení bez oprávnenia sa môže držať až 30 minút; krátke okno po štarte úlohy, keď riadok na karte Viac
  hovorí „ťuknutím sa dokončí zvyšok", hoci ťuk už otvorí rozpis; „Vymazať cache" počas bežiacej automatickej
  zálohy (záloha by len zlyhala); výkon `PeopleIndex.get` pri štarte na karte Hľadať s veľkou knižnicou tvárí
  (na stránke na vyskúšanie je na to položka).
- **Presun do neviditeľného cieľa (8. 12., 12:18, z prekontroly línie brana069 – zvyškové riziko, nie nález):**
  keď sa obsah priečinka presunie (`DirectoryAdapter.copyMoveTo`) do zamknutého, vylúčeného alebo skrytého
  priečinka, podpis viditeľnosti sa nezmení. Cache sa zneplatnia (`contentChanged`), ale starý zoznam Fotiek ostane
  do nového výsledku – ten sa začne počítať až po zobrazení karty Fotky. To isté platí pre presun jednotlivých
  fotiek z albumu alebo prehliadača (po návrate zmenu zistí až `checkLastMediaChanged`, perióda 3 s). V 0.68
  `refreshItems` zoznam „Posledné" nezneplatnil vôbec (len `getDirectories()`), takže 0.69.0 je lepšia, nie horšia.
  **Rozhodnutie:** do 0.69.0 nesiaham (cieľ presunu pozná len `DirectoryAdapter`/commons, nie hlavná obrazovka);
  ide do línie „zámok" (0.69.1) ako požiadavka: presun alebo kopírovanie do cieľa mimo filtra viditeľnosti –
  z Priečinkov, z albumu aj z prehliadača – sa hlási ako zmena viditeľnosti (starý obsah Fotiek a Spomienky zmizne
  hneď). Na stránke na vyskúšanie je to medzi známymi drobnosťami.

## Stav 8. 12. 2026, 12:57 – 0.69.0 hotová na vyskúšanie
- rel-0.69 = `511beba75`: línia brana069 + drobnosť vedúceho (`20969cfc5`) + vety zoznamu zmien (`cb7c87ac5`) +
  opravy z kontroly úprav vedúceho (`511beba75`: 4 vety, komentáre; kód sa nemenil).
- Kontrola úprav vedúceho (3 pohľady + overovatelia): 14 potvrdených drobností, všetky opravené (kód 1, vety 4,
  stránka 9 – z toho 2 P2: vysypanie Koša a „Natrvalo len v Koši" v kópii bez varovania).
- Overenie `511beba75`: 1 182 unit, 61 skladač, dymové 208/0 (kópia, 48 preskočených) a 208/0 (ostrá, 47),
  detekt, lint, schémy bez zmeny, 58 snímok, Java 17 vydanie aj kópia. Skript `final-069.sh` mal zlú cestu
  k výsledkom skladača (`app/spherecore`), opravené.
- Stránka: https://claude.ai/artifact/BFVV8cYVmt1c3XtK39fqfA (db + user, kolekcia `vysledky`, zápis overený).
  Skúšobná kópia `gallery-95-foss-debug.apk` poslaná, podpis zhodný s kópiou 0.68.
