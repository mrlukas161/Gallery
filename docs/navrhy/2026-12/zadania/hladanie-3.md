# Línia HĽADANIE — krok 3 (doplnky z merania: slovník, skloňovanie, pravidlo zobrazenia)
Kľúč línie: `hladanie` · vetva: `fix068b-hladanie` · pracovná kópia: /tmp/claude-0/-home-user-gallery/6d7318b2-1902-5f16-a88a-0102b2846012/scratchpad/wt/hladanie (existuje z krokov 1 a 2; najprv si
pozri `git log origin/rel-0.68..HEAD` a diff predošlých krokov vrátane dopracovania po kontrole).

## Stav vetvy pred týmto krokom (prečítaj najprv)
- Kroky 1 a 2 aj dopracovanie po nezávislej kontrole sú hotové (commit cf7a3c9dd, 812 testov, detekt, lint).
- Vedúci potom do vetvy zlúčil aktuálne `origin/rel-0.68` (commit 62b5f3e28 – línie server, dáta, spracovanie,
  rodina, Sféra – snímanie, skúšobná kópia). Zlúčenie prebehlo bez textových konfliktov, ale NEBOLO skompilované.
  **Tvoj prvý krok:** `:app:compileFossDebugKotlin :app:testFossDebugUnitTest` nad stavom, ako je. Ak zlúčenie
  niečo rozbilo (kompilácia, test), oprav to ako samostatný commit „Hľadanie: oprava po zlúčení rel-0.68" a napíš
  vo výsledku, čo to bolo. V `MainActivity.refreshHomeStatus` musia ostať OBE veci: stav „pozastavené denným
  limitom" (`paused`, z línie spracovanie) aj `DONE_WITHOUT_CLIP_MODEL` + `homeClipModelMissing` (z tejto línie).
- Nezávislý recenzent bude po tebe čítať `git diff 62b5f3e28...HEAD` (len tento krok).
- Z dopracovania po kontrole ostalo vedome nedokončené (rieš v bodoch 7 a 8): text v Nastaveniach
  `a3_index_overview_done_no_clip` a anglické slová, ktoré stemmer preloží ako slovenské.

Podklad (prečítaj celý): /tmp/claude-0/-home-user-gallery/6d7318b2-1902-5f16-a88a-0102b2846012/scratchpad/diag/benchmark/slovnik068/sprava.md — meranie tvojho slovníka z kroku 1
(predmety 0,149 → 0,838, skloňované tvary 0,027 → 0,826) a pravidla zobrazenia. Doplnky: `sk_en_doplnky.tsv` tamže.
Rozhodnutia vedúceho sú nižšie; kde sa líšia od správy, platí toto zadanie.

## Urob
1. **Doplnky slovníka.** Pridaj všetkých 116 hesiel zo `sk_en_doplnky.tsv` do `assets/clip/sk_en.tsv` (bez duplicít
   kľúčov; ak medzitým niektoré heslo pribudlo, nechaj to lepšie a napíš ktoré). Oprav existujúce heslo
   `papier` → `paper` (dnešné „paper document" kazí frázy typu „nožnice na papier"). Synonymá gauč a mobil nemeň.
2. **Kľúče s diakritikou majú prednosť** (šteňa → dnes „wall", lebo bez diakritiky je to „stena"). Dovoľ v TSV
   kľúče s diakritikou; ak má slovo dopytu diakritiku, skús najprv kľúč s diakritikou (aj cez stemmer), až potom
   kľúč bez nej. Dopyt napísaný bez diakritiky sa správa ako doteraz. Pridaj aspoň: šteňa → puppy, laň → doe,
   luk → bow, pás → belt, a prejdi slovník, či nemá ďalšie dvojice, ktoré po odstránení diakritiky splývajú
   (vypíš ich skriptom alebo testom a rozhodni; zoznam uveď vo výsledku). Test: „šteňa" → puppy, „stena" → wall,
   „stene" → wall, „šteňaťa"/„šteniatko" podľa toho, čo stemmer zvládne (nepravidelné tvary daj do slovníka).
3. **Skloňovanie — 2. pád množného čísla s vloženým -ie-/-e-** (slúchadiel, špagiet, oviec dnes neprejdú): ak slovo
   končí na „ie" + spoluhláska, skús aj kandidátov `kmeň + spoluhláska + {a, o, y, e}`
   (slúchadiel → sluchadla, špagiet → spagety, oviec → ovca). Kandidáti idú ZA samotné slovo a za doterajšie
   pravidlá, takže existujúce heslo vyhrá. Podobne over vložené -o-/-e- (okien → okno, vajec → vajce, sestier →
   sestra, hrušiek → hruška, čerešní → čerešňa) a doplň pravidlo alebo heslá. Testy: aspoň 25 nových tvarov +
   všetky doterajšie testy stemmera musia prejsť bez zmeny očakávaní (žiadna regresia: nové pravidlo nesmie
   zmeniť preklad slova, ktoré sa dnes prekladá správne — over to nad celým zoznamom tvarov v testoch).
4. **„X na Y" v zmysle účelu**: žiadne všeobecné pravidlo (riskantné), stačia frázy z doplnkov.
5. **Pravidlo zobrazenia zhôd podľa popisu** (dnes: skóre ≥ 0,23, prvých 40 — pri dobrom preklade nefiltruje nič
   a pri hľadaní veci, ktorú v knižnici nemáš, ukáže 38 náhodných fotiek). Nové pravidlo pre **anglický model**
   (dopyt preložený slovníkom alebo napísaný po anglicky):
   - **Isté** = skóre ≥ 0,28.
   - Ak je istých menej než 12, **doplň do 12** ďalšími so skóre ≥ 0,25 pod oddeľovač **„Menej isté"**.
   - Prvá dávka je najviac 40 fotiek.
   - Ak existujú ďalšie zhody so skóre ≥ 0,23 (dnešný prah, po filtri viditeľnosti a priečinka), ukáž na konci
     oddielu riadok **„Zobraziť ďalšie (N)"**; každé ťuknutie pridá ďalších 40 v poradí podobnosti (isté najprv,
     potom pod „Menej isté"). Používateľ, ktorý má 300 fotiek psa, sa tak dostane ku všetkým; ten, kto hľadá vec,
     ktorú nemá, nevidí 40 náhodných fotiek.
   - Výpočet v čistej funkcii (vstup: zoradené skóre po filtri; výstup: počet istých, počet doplnených, koľko
     ostáva) + test vrátane hraníc (0 zhôd, 5 istých + 20 nad 0,25, 100 istých, nič nad 0,25 ale 30 nad 0,23 →
     prvá dávka prázdna a ponuka „Zobraziť ďalšie (30)" s vetou „Nič isté som nenašiel.").
   - Konštanty pomenuj a daj k nim odkaz na meranie (3 000 fotiek: úplnosť 0,43, presnosť 0,73, odpad pri
     chýbajúcom predmete 9 namiesto 38).
   Pre **viacjazyčný model** (slovo, ktoré slovník nepozná, a stiahnutý slovenský model) prahy zmerané NIE sú a
   mierka skóre je iná: tam nechaj dnešné správanie (dnešný prah a prvých 40) a „Zobraziť ďalšie" rovnako.
   Rozhodnutie, ktorý model sa použil, už vo výsledku máš (stav z kroku 1).
6. **Obrazovka** (SearchActivity a hľadanie v priečinku): oddiel „Podobné podľa popisu" s istými zhodami, pod ním
   (len ak nejaké sú) oddeľovač „Menej isté", na konci riadok „Zobraziť ďalšie (N)". Výber viacerých, otvorenie
   prehliadača a listovanie v ňom musia fungovať nad VŠETKÝMI práve zobrazenými zhodami v zobrazenom poradí.
   Otočenie obrazovky nesmie zahodiť už rozbalené dávky (alebo sa hľadanie zopakuje a rozbalí rovnako — nesmie
   to blikať ani skákať). Ak sa riadok „Zobraziť ďalšie" do dnešného adaptéra nedá dať bez veľkého zásahu,
   daj ho ako ťukateľný odkaz do riadku stavu nad výsledkami („…Zobraziť ďalšie (N)") a napíš to do výsledku.
7. **Nastavenia – prehľad spracovania bez modelu.** `SettingsActivity` (riadok s `a3_index_overview_done_no_clip`)
   dnes píše „Hotovo ✓ — model na hľadanie predmetov nie je stiahnutý (ťuknutím ho stiahneš)". Zjednoť to s Domovom
   (`hladanie_home_clip_missing`): bez modelu nikde nesmie stáť „Hotovo ✓". Over, čo ťuknutie na ten riadok
   v Nastaveniach naozaj spraví pri každom profile spracovania (plný / šetrný-ľahký) a na mobilných dátach; text
   musí byť pravdivý (ak ťuknutie pri ľahkom profile model nestiahne, buď nech ho stiahne rovnakou cestou ako Domov
   – `SearchScreen.downloadClip` – alebo text nesľubuje ťuknutie). Nový text daj do `strings_hladanie.xml`,
   starý reťazec, ak ostane nepoužitý, zmaž (lint).
8. **Anglický dopyt z viacerých slov** (nález kontroly: „red box" → „red boxing", „old plane" → „old plan",
   „wine list" → „wine leaf"; riadok stavu pritom sám radí „napíš ho po anglicky"). Jedno slovo nerozlíšiš
   („plane" je aj tvar slova plán) – tam nechaj dnešné správanie (slovenčina má prednosť). Pre dopyt s aspoň
   dvoma slovami pridaj čisté pravidlo na úrovni CELÉHO dopytu, pred prekladom:
   - *jasne anglické slovo* = ASCII slovo, ktoré je celým tokenom CLIP (`ClipEncoder.knowsWord`) a slovník ho
     NEVIE preložiť (ani presne, ani cez stemmer);
   - *jasne slovenské slovo* = slovo, ktoré slovník preložiť VIE a zároveň (má diakritiku, ALEBO nie je celým
     tokenom CLIP, ALEBO je to slovenská predložka/spojka – zoznam funkčných slov, ktoré slovník prekladá:
     a, i, aj, na, pri, v, vo, s, so, pod, nad, za, pred, do, od, z, zo, k, ku, po, o, u, bez, medzi, cez…);
   - ak má dopyt aspoň jedno jasne anglické slovo a ŽIADNE jasne slovenské, neprekladaj ho vôbec (ostane
     po anglicky, `unknown` prázdne). Inak všetko ako doteraz.
   Príklady do testu: „red box" → „red box"; „old plane" → „old plane"; „wine list" → „wine list";
   „plane" → „plan" (bez zmeny); „pizza na stole" → preloží sa ako doteraz (má predložku „na");
   „a dog" → ako doteraz; „pes na stole", „dom pri mori", „v lete" → bez zmeny.
   **Poistka:** test nad všetkými 140 dopytmi benchmarku a nad celým zoznamom skloňovaných tvarov
   (`SkEnDictTest`) musí dať rovnaké preklady ako pred touto zmenou. Ak sa čo i len jeden zmení a nevieš
   pravidlo bezpečne zúžiť, pravidlo NEPRIDÁVAJ a napíš dôkaz do not_done.
9. Texty do `strings_hladanie.xml`, tykanie. Nič iné nemeň (žiadne zmeny modelov, indexu ani šablóny vety).
    Riadok „spracovaných X z N" s toleranciou a ťuknutím „Spracovať ostatné" (z dopracovania) nechaj, ako je.

## Overenie na konci (posledný krok línie)
Celé `:app:testFossDebugUnitTest :app:detekt :app:lintFossDebug` — exit=0; `git status --short app/schemas` prázdny.
Vo výsledku: počet hesiel slovníka po doplnení, zoznam splývajúcich dvojíc (bod 2), čo je s „Zobraziť ďalšie"
(riadok v zozname alebo odkaz v stave) a vety do zoznamu zmien.
