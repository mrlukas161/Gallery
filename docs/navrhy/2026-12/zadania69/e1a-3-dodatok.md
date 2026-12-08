# Línia E1a — dodatok vedúceho ku kroku 3 (po pohľade na snímky kroku 2)
V druhom behu línie je tento dodatok SAMOSTATNÝ, posledný krok (po zadaní `e1a-3.md`): robíš S1, S2, S3 a bod 6
„Snímky" zo zadania `e1a-3.md` (ten krok pred tebou vynechal). Karta Viac, zlúčenie `rel-0.69` a všetko ostatné
z `e1a-3.md` je už hotové a commitnuté – nerob to znova, len na to nadväzuj. Kde sa dodatok od `e1a-3.md` líši,
platí dodatok. Rozhodnutia A42 a A43 sú zapísané
v <scratchpad>/plan-wt/docs/navrhy/2026-12/ux/rozhodnutia-ui.md (oddiel „Rozhodnutia po snímkach kroku 2").

Podklad: snímky `<scratchpad>/diag/snimky/069/krok2/01…05-*.png` (411 × 915 dp, slovenčina, svetlá aj tmavá téma).

## S1 – popisy v spodnej lište sú vidno vždy (A42)
- **Stav:** `main_bottom_nav` (`activity_main.xml`) nemá `labelVisibilityMode`. Pri štyroch položkách ukazuje
  Material popis len pod vybranou kartou – ostatné tri sú len ikony (snímky 01–04).
- **Urob:** `app:labelVisibilityMode="labeled"`. Texty ostávajú: Fotky, Priečinky, Hľadať, Viac.
- **Over:**
  - dymový test: režim popisov je „vždy" (`LABEL_VISIBILITY_LABELED`) a každá zo štyroch položiek má neprázdny názov;
  - snímky: všetky štyri popisy sú celé (žiadne „…"), aj pri mierke písma 1,3 – ak ju Robolectric v tvojej
    verzii nevie nastaviť, napíš to do `not_verified`, nevymýšľaj obchádzku v produkčnom kóde;
  - bodka na „Viac" (beží spracovanie) je stále vidno a neprekrýva popis.

## S2 – text v hľadacom poli sa zmestí (A43, mení A32)
- **Stav:** na Fotkách a Priečinkoch je v poli „Hľadať v celej kniž…" (v lište sú dve ikony a ⋮), na karte Hľadať
  „Hľadať osobu, text, miesto alebo pre…". Na karte Viac sa text zmestí.
- **Rozhodnutie:** meno ostáva jedno, ale kratšie – **„Hľadať v knižnici"**. Platí pre:
  - nápovedu poľa (`e1a_search_hint_library`),
  - odkaz pod poľom na Priečinkoch (`switch_to_file_search`, prepis z E2a),
  - vetu prepínača v Nastaveniach: „Na karte Priečinky hľadať v knižnici (inak pole filtruje priečinky)".
  Nápoveda na karte Hľadať (`e1a_search_hint_search_tab`): **„Osoba, miesto, text alebo predmet"** – bez slova
  „Hľadať" (hovorí ho karta aj lupa) a bez „…".
- **Urob:** nájdi VŠETKY výskyty „v celej knižnici" v textoch appky (aj prepisy textov knižnice v `values-sk`)
  a v testoch (`SlovakTextsTest` a ďalšie) a zjednoť ich. Žiadny iný text nemeň. Veľkosť písma ani ikony v lište
  nemeň (A4 platí: `show_all` ostáva ikonou na Fotkách a Priečinkoch).
- **Over:** na snímkach všetkých štyroch kariet je nápoveda celá, vo svetlej aj tmavej téme. Ak sa „Hľadať
  v knižnici" na Fotkách stále nezmestí, NIČ ďalšie neskracuj a napíš to do rizík s číslom, koľko znakov vidno.
- **Zoznam zmien:** do výsledku napíš, či niektorá veta zoznamu zmien E2a alebo E1a menuje „Hľadať v celej knižnici".

## S3 – snímky, z ktorých sa dá niečo vyčítať
- **Stav:** každú snímku kroku 2 prekrýva okno „Skúšobná kópia" (ladiaca zostava; `ScreenshotsTest` nenastaví
  `galeria_test_copy` / `notice_shown`) a knižnica je prázdna. Rozhodnutie A39 (aspoň štyri celé riadky náhľadov
  na Fotkách bez posúvania) sa preto na snímkach overiť nedalo – kontrola línie to uviedla ako medzeru.
- **Urob** (len v testoch – `T/ui/ScreenshotsTest.kt`, pomocné dáta vedľa `SmokeFixtures`/`CollectionsFixtures`;
  produkčný kód kvôli snímkam nemeň):
  1. Okno „Skúšobná kópia" pred snímkami označ ako videné. Jedna samostatná snímka `00-skusobna-kopia` s oknom
     ostáva (len v skúšobnej kópii).
  2. Naplnená knižnica: aspoň 40 fotiek rôznych farieb s dátumami z viacerých dní a mesiacov, v aspoň štyroch
     priečinkoch (napr. Camera, Screenshots, WhatsApp Images, Výlet), ak to ide aj jedno video. Cieľ: Fotky ukážu
     mriežku, Priečinky dlaždice priečinkov a riadok Zbierky, pás nad Fotkami kartu Spomienka (fotka z toho istého
     dňa spred rokov) – ak `Memories.build` v teste nakŕmiť nejde, napíš prečo.
  3. A39 over aj tvrdením, nielen obrázkom: na 411 × 915 dp je na karte Fotky bez posúvania aspoň štyri CELÉ riadky
     náhľadov (pri predvolenom počte stĺpcov), s kartou Spomienka aj bez nej. Dymový test v `T/ui/`.
  4. Snímky do `<scratchpad>/diag/snimky/069/krok3/`: štyri karty s naplnenou knižnicou (svetlá aj tmavá),
     ⋮ na Fotkách aj Priečinkoch, karta Viac na začiatku aj po posunutí na koniec, Nastavenia posunuté na riadok
     (bod 6 zadania), `00-skusobna-kopia`.
- Ak sa mriežka Fotiek v Robolectricu naplniť nedá (MediaStore je v teste prázdny), napíš presne, čo si skúsil
  a na čom to stojí. Nič nepredstieraj a testovací háčik do produkčného kódu nepridávaj.

## Čo z kroku 2 ostáva bez zmeny
Odkaz „Všetky spomienky ›" pri prázdnej knižnici (A13), čipy Zbierok, texty prázdnych stavov a obsah ⋮ na
Priečinkoch som na snímkach videl a sú v poriadku.

## Výsledok kroku
- Čo si zmenil pri S1 a S2 (súbory, kľúče textov, testy) a zoznam všetkých miest, kde bolo „v celej knižnici".
- Zoznam snímok s jednou vetou ku každej: čo je na nej vidno a čo si na nej skontroloval (orezané texty, prekrytie
  lištou, nečitateľné farby, nejednotný vzhľad oproti Nastaveniam). Čo si opravil a čo ostáva ako riziko.
- A39: koľko celých riadkov náhľadov je vidno s kartou Spomienka a koľko bez nej (čísla z testu).
- `changelog` za CELÚ líniu E1a (vety z kroku pred tebou prevezmi a oprav podľa S2 – pole sa volá „Hľadať
  v knižnici"); `not_verified` poctivo.
- Záverečné overenie celej línie je na tebe (tri behy podľa `SPOLOCNE.md`, každý raz, všetko exit=0;
  `git status --short app/schemas` prázdny). Snímky necommituj.
