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

- f034c5723 (pushnuté; overené: 1000 testov appky + 61 testov skladača, detekt, lint, 111 dymových -Pui, 0 zlyhaní):
  zlúčená línia „brana1" (Sféra len 0,6× a 1×, ochrana skladanej relácie, pravdivá
  hláška o pamäti, skladač: príznaky v bajtoch + rozpočet + poistka pri prelínaní, skúšobná kópia bez siete rodinného
  prepojenia). Kontrola línie bez nálezov.
- Beží línia „brana2" (wf_070f0730-38a): 5 nálezov časti A krížovej kontroly (vysledok-brana-a.json) –
  oznámenie o limite pravdivé aj pri vypnutom automatickom spracovaní, „Zastaviť" počas sťahovania modelu nie je chyba,
  vypnutie automatického spracovania zastaví automatický beh, „Slovo nepoznám" sa neukáže nad presnými zhodami,
  jedna veľkosť viacjazyčného modelu (~540 MB). Tieto body NEHLÁS ako nové nálezy, kým línia nie je zlúčená.

## Nácvik vydania s Javou 17 (7. 12. 2026, 23:07)
- GitHub stavia vydanie s JDK 17 (`build-apk.yml`: `./gradlew assembleFossRelease --stacktrace`), v kontajneri sa
  celý čas stavalo s JDK 21 a Actions sú vypnuté, takže strom 0.68 Javu 17 ešte nevidel. Doinštalované
  `openjdk-17-jdk-headless` (predvolená Java ostáva 21) a skript `tools/ci17.sh <pracovná kópia> [úlohy]`
  (JAVA_HOME=17, `--no-daemon`, kompilátor Kotlinu v procese).
- Strom f034c5723: `assembleFossRelease` s JDK 17 → BUILD SUCCESSFUL (3 min 41 s), nepodpísaný
  `gallery-94-foss-release-unsigned.apk` (71,8 MB). `:spherecore:compileKotlin`, `:app:kspFossReleaseKotlin`,
  `:app:compileFossReleaseKotlin` aj `compileFossReleaseJavaWithJavac` sa naozaj vykonali (nie z cache).
- Na finálnom strome zopakovať: `assembleFossRelease` + to, čo by pustilo PR (`:app:testFossDebugUnitTest`,
  `:app:detekt`, `:app:lintFossDebug`, `:app:kspFossDebugKotlin` + porovnanie schém) – všetko s JDK 17.
  Skúšobnú kópiu (`:app:assembleFossDebug`) stavať tiež s JDK 17, nech je bajtkód rovnaký ako vo vydaní.
- Dymové testy (-Pui) v režime ostrej appky: `:app:testFossReleaseUnitTest -Pui
  -Pandroid.onlyEnableUnitTestForTheTestedBuildType=false --tests 'org.fossify.gallery.ui.*'` → na f034c5723
  111 testov, 0 zlyhaní, PairingActivity SPUSTENÁ. Krok `ui-ostra` pridaný do `tools/gate.sh`.
- Druhá časť krížovej kontroly (B1, strom f034c5723): 4× P3 (zadania/vysledok-brana-b1.json) → línia „brana3"
  (wf_1544fe79-e6f, zadanie zadania/brana3-1.md). Kontrola línie brana2 našla 2 medzery P3 (rýchle vypnúť → zapnúť,
  Ľahký profil pri oznámení o limite) → dopracúva ich tá istá línia.

## Stav po zlúčení brana2 a brana3 (7. 12. 2026, 23:35)
- rel-0.68 = 2116b9f72 (pushnuté): brana2 (74c33691c) + brana3 (línia c609b710a). Zlúčený strom: 1016 unit testov,
  0 zlyhaní, detekt OK, `app/schemas` bez zmeny. Plná brána (lint, `-Pui` v oboch režimoch, spherecore, nácvik JDK 17)
  až na finálnom strome po brana4.
- Krížová kontrola B2a (strom 74c33691c): súhra línií čistá (0 nálezov); rozdiel brana2: 1× P3 – oznámenie o dennom
  limite sľúbi „ťukni a pokračuje sa", aj keď sa po ťuknutí na batérii len odloží na nabíjanie. Výsledok:
  `zadania/vysledok-brana-b2a.json`.
- Overené pozorovanie recenzenta (vedúci čítal `IndexingService`): `watched` sa čistí až vo `finish()`, takže po tom,
  čo brana2 pridala `policyStopped.remove(task)` do `done`, mohli pravidlá batérie zastaviť aj ručne spustenú úlohu
  (a `allowedNow` ju v reťazi preskočiť). Užší variant existoval už predtým.
- Oboje opravuje línia brana4 (`zadania/brana4-1.md`, wf_144a260d-ae6): tri stavy oznámenia (pokračuje hneď /
  pokračuje, keď appku otvoríš pri nabíjaní / spusti znova v Nastaveniach) a pravidlá batérie len pre automaticky
  spustené behy (`autoRunning`). Rozhodnutie: `watched` sa v `done` nemaže (iné automatické spustenie môže mať
  úlohu ešte v reťazi). Text stavu „pri nabíjaní" neznie „ťukni a pokračuje pri nabíjaní", lebo spracovanie sa samo
  nespustí – pokračuje až pri otvorení appky na nabíjačke (`autoScanIfStale`: `deferredNow`), okno `FamilySyncJob`
  službu z pozadia väčšinou spustiť nesmie.
- Krížová kontrola B2b (rozdiel brana3, strom 2116b9f72, wf_f34e91af-80c) beží súbežne; súbory brana4 a brana3 sa
  neprekrývajú. Rozdiel brana4 po zlúčení prečíta vedúci + nezávislá kontrola línie.
- Prijaté rozhodnutie brana3: v skúšobnej kópii ostáva riadok „Skontrolovať aktualizácie" viditeľný, neklikateľný,
  so súhrnom „Verzia X · skúšobná kópia sa neaktualizuje" (len on ukazuje verziu v Nastaveniach).

## Stav po záverečnej kontrole (8. 12. 2026, 00:04)
- Finálny strom 0.68.0: `796bd5fdc` (rel-0.68, draft PR #7). Po `2c765834b` pribudol jediný commit – šesť opravených viet
  v položke 0.68.0 zoznamu zmien (posledná krížová kontrola, pohľad „zmeny": 6× P3, všetko len text; pohľad „delta4"
  na rozdiel línie brana4: 0 nálezov). Výsledok: `zadania/vysledok-brana-fin.json`.
- Krížová kontrola spolu: 4 (→brana1) + 5 (→brana2) + 4 (→brana3) + 1 a jedno overené pozorovanie (→brana4) + 0 + 0
  = 15 opráv v kóde; k tomu 6 viet zoznamu zmien.
- Brána na `796bd5fdc` (JDK 21): kompilácia, unit testy (1 020, z medzipamäte zostavenia – vstupy zhodné s behom línie),
  dymové testy v oboch režimoch (118 prípadov, 72 vykonaných, 0 zlyhaní, 46 zámerne preskočených), skladač 61/0,
  schémy bez zmeny, detekt, lint – všetko exit=0 (`overenie/gate-gallery.out`).
- JDK 17 (ako CI): na `2c765834b` `assembleFossRelease`, `testFossDebugUnitTest` (1 020 vykonaných, 0 zlyhaní), `detekt`,
  `lintFossDebug`, `kspFossDebugKotlin` + schémy bez zmeny; na `796bd5fdc` `assembleFossRelease` a `assembleFossDebug`.
- Skúšobná kópia z `796bd5fdc` poslaná Lukášovi (sk.havrila.galeria.debug, 0.68.0 / 94, podpis v2 ladiacim kľúčom
  tohto kontajnera – ďalšia kópia z iného kontajnera ju nebude vedieť aktualizovať, kópiu bude treba preinštalovať;
  ostrej appky sa to netýka).
- GitHub Actions: stále vypnuté (sonda 7. 12. 23:52: „Actions has been disabled for this repository"), posledný beh
  14. 11. 2026. Vydanie 0.67.4 z 26. 11. vytvoril účet vlastníka, nie Actions – existuje teda aj cesta bez Actions,
  ale v tejto relácii nie sú podpisové kľúče ani právo vytvárať vydania.
- Vydanie 0.68.0 čaká na výslovný súhlas Lukáša. Do `main` sa nič neposlalo.
- 0.69: vetva `rel-0.69` = `796bd5fdc`; beží audit kódu (workflow audit-069, výstup `audit-069/`), potom E0′ časť B.
