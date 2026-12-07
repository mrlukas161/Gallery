## Priame zmeny vedúceho na rel-0.68 (mimo línií)
- `f53a47428` Sféra: riadok pod objektívmi pri 2× a tele hovorí „detail zatiaľ ako pri 1×" namiesto „dlhé snímanie"
  (len text `sfera_c_plan_long` + komentár). Dôvod: zložená guľa má pevnú šírku
  (`SphereStitchService.outWidthForDevice`: 8192 px pri ≥ 10 GB RAM, 6144 pri ≥ 6 GB, inak 4096) a toľko detailu
  zachytí už hlavný objektív (≈ 17 000 px na šírku gule); 2× a tele preto dnes pridajú len čas snímania.
  Väčší výstup + detail pri priblížení v prehliadači je odložený (po 0.68).
- Zlúčenia línií sú `git merge --no-ff` bez ručných zásahov do kódu (žiadny textový konflikt): server c0eca4dfe,
  dáta b50ab7895, spracovanie f39afcf3a, rodina e947fb9ae, Sféra – snímanie 9cf55a9c5, skúšobná kópia eb07bbbc5,
  Sféra – skladač a prehliadač d5a495739. Po d5a495739: `:app:testFossDebugUnitTest` 919 testov, `:spherecore:test`
  48 testov, 0 zlyhaní.
- Hľadanie (kroky 1–2 + dopracovanie + krok 3 + dopracovanie) zlúčené ako cf640c059: `:app:testFossDebugUnitTest` 981 testov,
  `:spherecore:test` 48 testov, 0 zlyhaní.
- Poistka (len testy, nastavenie testov v Gradle a docs/testy/poistka.md) zlúčená ako 69a4aee0b.
  Na zlúčenom strome: 988 testov + 111 dymových s -Pui (41 zo 43 aktivít spustených, Splash sa zavrie sama,
  EditActivity preskočená pre natívnu knižnicu), detekt čistý.
- Texty zlúčené ako 8f75c042d (kontrola prekrytí: 163 prekrytí, 45 slovenských súborov, 0 nálezov).
- Ešte sa zlúči: línia „brana1" (vetva fix068b-brana1; opravy nálezov sfera-1, sfera-2, sfera-3 a rodina-1 z prvej časti
  záverečnej kontroly, zoznam v zadania/nalezy-brana1.json).
