# Línia HĽADANIE — krok 2 (obrazovka: stav, časti výsledkov, „Nájsť podobné")
Kľúč línie: `hladanie` · vetva: `fix068b-hladanie` · pracovná kópia: <scratchpad>/wt/hladanie (existuje z kroku 1; najprv si
pozri `git log origin/rel-0.68..HEAD` a diff kroku 1).

Podklad: <scratchpad>/plan-wt/docs/navrhy/2026-12/diagnozy/hladanie-cesta.md (časti 1, 3 a 5), výsledok kroku 1 a — ak existuje — <scratchpad>/zadania/hladanie-meranie.md
(rozhodnutia vedúceho podľa merania modelov: šablóna vety, prah; ak súbor neexistuje, šablónu ani prah nemeň).

Urob:
1. **SearchActivity a hľadanie v priečinku (MediaActivity)**: najprv presné zhody (názov súboru, osoba, text na fotke,
   QR) ako doteraz, pod nimi oddiel s nadpisom „Podobné podľa popisu" so zhodami zoradenými podľa podobnosti
   (bez delenia podľa dátumu). Ak presné zhody nie sú, ukáže sa len oddiel podľa popisu. Nič sa nezobrazí dvakrát.
2. **Riadok stavu** nad výsledkami (jeden riadok, nenápadný, tykanie), len keď má čo povedať:
   - model chýba: „Hľadanie podľa popisu je vypnuté – chýba model. Ťukni a stiahne sa (cez Wi-Fi)." → ťuknutie
     spustí existujúce stiahnutie modelu / spracovanie CLIP (použi existujúce cesty v Nastaveniach; pred
     stiahnutím cez mobilné dáta sa spýtaj);
   - index neúplný: „Podľa popisu: spracovaných X z N fotiek. Zvyšok dobehne pri spracovaní knižnice.";
   - nepreložené slovo: „Slovo „…" nepoznám – skús iné slovo alebo ho napíš po anglicky." a ak nie je stiahnutý
     slovenský model, ponuka „Stiahnuť slovenské hľadanie (540 MB)" cez existujúci prepínač/stiahnutie clip_ml.
3. **Pravdivé stavy inde**: Nastavenia → riadok hľadania predmetov nesmie hlásiť „Spracované fotky: N", keď model
   chýba; Domov nesmie hlásiť „Hotovo ✓", keď hľadanie predmetov nemá model alebo index; percento počítaj z
   povolených priečinkov (helpers/IndexStatus.kt je tvoj súbor). V MainActivity a SettingsActivity meň len
   nevyhnutné riadky (súbory upravujú aj iné línie).
4. **„Nájsť podobné fotky"** v prehliadači fotky (ponuka ⋮ vo ViewPagerActivity; meň len nevyhnutné riadky):
   vezme vektor otvorenej fotky z clip.db a ukáže fotky s najvyššou podobnosťou (prvých 60 po filtri viditeľnosti,
   zoradené podľa podobnosti, bez samotnej fotky) v existujúcej mriežke (activities/PhotoGridActivity.kt – tá, ktorú
   používa mapa; zisti, či drží poradie, inak pridaj režim bez triedenia). Položka sa neukáže pri videách, pri
   fotkách bez vektora a v zamknutých priečinkoch. Výpočet mimo hlavného vlákna, logika (zoradenie, filter)
   v čistej funkcii s testom. Názov obrazovky „Podobné fotky".
5. Ak <scratchpad>/zadania/hladanie-meranie.md existuje, zapracuj jeho body (šablóna, prah).
Na konci: celé unit testy, detekt, `:app:lintFossDebug`, commit, push.
