# Línia „poistka", krok 2 – snímky obrazoviek pre vedúceho (informatívne) + zapojenie do brány

Nadväzuješ na krok 1 (Robolectric beží za `-Pui`). Výnimky zo SPOLOCNE.md platia rovnako ako v kroku 1.

## A. Snímky obrazoviek (len ak Robolectric s natívnou grafikou v kontajneri funguje)
Cieľ: vedúci nevidí appku. Chce PNG snímky kľúčových obrazoviek, aby vedel posúdiť jednotnosť UI a ukázať
Lukášovi, čo sa zmenilo. Snímky NIE SÚ brána (pixely sa medzi strojmi líšia) a NECOMMITUJÚ sa do gitu.
- Roborazzi 1.79.0 bez Gradle pluginu (`testImplementation`), `@GraphicsMode(NATIVE)`, zariadenie približne
  Xiaomi 15: `@Config(qualifiers = "w411dp-h915dp-xxhdpi")`, svetlá aj tmavá téma kde to dáva zmysel.
  Ak Roborazzi bez pluginu nejde, stačí vlastné zachytenie (`View.draw` do `Bitmap` / `PixelCopy` v
  natívnom režime) – dôležitý je PNG, nie nástroj.
- Výstup do `app/build/snimky/<názov>.png` (v `.gitignore` cez `build/`) – test `ScreenshotsTest` v balíku `ui`,
  beží len s `-Pui -Psnimky`.
- Obrazovky: MainActivity – všetky 4 stránky (Domov, Priečinky, Posledné, Preskúmať) + otvorené ⋮ menu;
  SettingsActivity (vrch + sekcia Galéria+ po zrolovaní, aspoň 3 snímky pod sebou); SearchActivity (prázdna
  + s textom „pes"); PeopleActivity; DocsActivity; MemoriesActivity; CompareListActivity;
  SphereCaptureActivity (bez kamery – stačí ovládanie: čipy objektívu a hustoty, ak sa dá) a
  SphereViewerActivity (ak sa dá bez GL, inak vynechať); PcCameraActivity; PairingActivity; MediaActivity s
  pár vygenerovanými obrázkami; ViewPagerActivity s jedným obrázkom; dialóg potvrdenia mazania; Uvítanie.
  Čo sa nedá vykresliť, vynechaj a napíš prečo.
- Na konci skopíruj snímky do `scratchpad/diag/snimky/068/` a zlož z nich prehľadové listy
  (`prehlad-1.png`, `prehlad-2.png`…, mriežka najviac 3×2 snímky na list, pod každou názov, šírka listu
  ~1600 px) – vedúci si ich prezrie. Zloženie sprav skriptom v Pythone (Pillow je v kontajneri? ak nie,
  `pip install pillow` do scratchpadu), nie v Gradle.
- Prezri si snímky sám (nástroj Read vie zobraziť PNG) a napíš do výsledku, čo na nich vidíš zlé:
  orezaný text, prekrytie lišty, nečitateľný kontrast v tmavej téme, anglický text medzi slovenskými,
  vykanie, prázdny stav bez vysvetlenia. Ku každému súbor snímky + čo + kde v kóde (layout/reťazec).
  NEOPRAVUJ, len vypíš (`not_done`), opravy zadá vedúci.

## B. Zapojenie do brány vedúceho
- Uprav `scratchpad/tools/gate.sh` (mimo repozitára): po kroku `unit` pridaj krok
  `ui :app:testFossDebugUnitTest -Pui --tests 'org.fossify.gallery.ui.*'`. Zachovaj štýl skriptu.
- `docs/testy/poistka.md` doplň o snímky a o to, ako bránu spustiť.

## Overenie (posledný krok línie)
Celé `:app:testFossDebugUnitTest` (bez -Pui), potom s `-Pui`, `:app:detekt`; `git status --short app/schemas`
prázdny; `git status` nesmie ukazovať PNG ani iné výstupy testov.
