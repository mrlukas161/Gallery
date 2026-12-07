# Línia „brana2", krok 1 z 1 – opravy po krížovej kontrole (časť A): spracovanie knižnice a hľadanie

Vetva `fix068b-brana2`, pracovná kópia `/tmp/claude-0/-home-user-gallery/6d7318b2-1902-5f16-a88a-0102b2846012/scratchpad/wt/brana2`
(základ `origin/rel-0.68`, hlava 8f75c042d alebo novšia – texty a poistka sú už zlúčené).
Záverečná krížová kontrola 0.68 (pohľady „spracovanie" a „hľadanie", strom 69a4aee0b) potvrdila 5 nálezov P3.
Sú celé (scenár, dôkaz, nezávislé overenie, návrh opravy) v
`/tmp/claude-0/-home-user-gallery/6d7318b2-1902-5f16-a88a-0102b2846012/scratchpad/zadania/vysledok-brana-a.json`
(`dims[].confirmed[]`, pri každom aj `verdict.fix`) – PREČÍTAJ ICH CELÉ a každý si najprv over v kóde.
Žiadny nepoškodzuje dáta; ide o pravdivosť hlásení a o to, aby appka urobila, čo používateľ práve prikázal.

Rozhodnutia vedúceho (záväzné; kde sa líšia od návrhu overovateľa, platí toto zadanie):

## 1. Oznámenie o dennom limite nesmie sľubovať, čo sa nestane (spracovanie-1)
`IndexingService.onTimeout` ukáže „…Nič sa nestratilo – ťukni a pokračuje sa." vždy. Pri vypnutom
„Automatickom spracovaní" (v skúšobnej kópii je to predvolené) sa po ťuknutí nespustí nič; prerušené
„Prepracovať tváre" (`TASK_REEMBED`) nedobehne ani pri zapnutom.
- `helpers/ProcessingPolicy`: čistá funkcia
  `limitNoticeResumes(autoIndex: Boolean, interrupted: Collection<String>, autoCovered: Collection<String>): Boolean
   = autoIndex && autoCovered.containsAll(interrupted)`.
- `onTimeout`: pred `stopTask` si ulož `launched.toList()`; `autoCovered` = úlohy, ktoré vie dobehnúť `TASK_AUTO`
  (over oproti `autoTasks()` – statická množina v companion objekte, `autoTasks()` tu NEVOLAJ: robí dopyty do
  Room a `onTimeout` beží na hlavnom vlákne a musí skončiť do pár sekúnd); `auto_index` čítaj z prefs.
- `IndexLimitNotice.show(..., resumes: Boolean)`: pri `false` iný, pravdivý text (nový reťazec
  v `strings_spracovanie.xml`): „Android dnes ukončil prácu na pozadí (limit 6 hodín za deň). Nič sa nestratilo –
  spracovanie spusti znova v Nastaveniach → Galéria+." Nadpis ostáva. `mark()` nechaj tak (pri vypnutom
  `auto_index` ho `isPaused` aj tak ignoruje).
- Test v `ProcessingPolicyTest`: (false, [faces]) → false; (true, [reembed]) → false; (true, [faces, ocr]) → true;
  (true, []) → true.
- Zvyškové obmedzenie, ktoré NErieš (len ho uveď v `not_verified`/`risks`): úlohy ručného behu, ktoré v čase
  limitu ešte nezačali (čakali v reťazi), automatický beh sám nespustí, ak ešte nemajú svoj index – Domov to
  ukazuje percentom a výzvou „ťuknutím sa dokončí zvyšok".

## 2. „Zastaviť" nie je chyba ani počas sťahovania modelu (spracovanie-2)
Po ťuknutí na „Zastaviť" v oznámení počas sťahovania modelu (`TASK_CLIP_ML`, `TASK_CLIP`) ostane na Domove trvalé
„Chyba: clipml: zastavené — ťuknutím skúsiš znova".
- Čistá funkcia (napr. `ProcessingPolicy.isError(halted: Boolean, policyStopped: Boolean, stoppedByUser: Boolean)
  = !(halted || policyStopped || stoppedByUser)`) + test.
- `fail(key, msg, run: Launch? = null)`: `stoppedByUser = run != null && run.gen != stopGen.get()`. Odovzdaj `run`
  zo VŠETKÝCH volaní `fail`, kde je `run` v dosahu (jednotné pravidlo: chyba ohlásená behom, ktorý používateľ
  zastavil, nie je chyba) – nielen z `runClip`/`runClipMl`. Skutočná chyba bez zastavenia sa musí zapísať ako doteraz.
- Over, že nový beh spustený po „Zastaviť" má nové číslo (`stopGen`) a jeho chyby sa zapisujú.
- Ak sa dá bez krehkosti, pridaj strážny test nad zdrojákom (štýl balíka `conventions`), že volania `fail(` v
  `runX` funkciách s parametrom `run` ho odovzdávajú. Ak by bol krehký, nerob ho a napíš prečo.

## 3. Vypnutie „Automatického spracovania" zastaví automatický beh, zapnutie ho rozbehne (spracovanie-3)
Dnes vypnutie len zapíše `auto_index=false`; bežiaci automatický beh pokračuje a na nabíjačke drží wake lock
celé hodiny. Zdroj pravdy je predvoľba `auto_index` (žiadny ďalší príznak so životným cyklom):
- `ProcessingPolicy.autoTaskAllowed(auto: Boolean, autoIndex: Boolean, memoryLow: Boolean, heavy: Boolean): Boolean
  = !auto || (autoIndex && !(memoryLow && heavy))` + testy (ručná úloha vždy; automatická pri vypnutom nikdy; pri
  nedostatku pamäte sa nepustí len ťažká – ako doteraz).
- `runOne`: skorý návrat rozšír na túto funkciu (`auto_index` z prefs). `deferred = true` nastav LEN pri dôvode
  „pamäť" ako doteraz – vypnutie je voľba používateľa, okno pri nabíjaní nemá čo dobiehať.
- `IndexingService.onAutoDisabled()` podľa vzoru `onMemoryCritical`: pre KAŽDÚ úlohu v `autoRunning` (nielen
  ťažké) `policyStopped.add(task)` + `stopTask(task)`; `deferred` nenastavuj; `autoRan = false`, aby sa nezapísal
  čas dokončeného auto-skenu (beh sa nedokončil – rovnako to robí `onTimeout`). Ručne spustené úlohy bežia ďalej.
  Wake lock sa uvoľní sám cez `updateWake()` po dobehnutí zastavovaných úloh – over.
- Poslucháč: malý objekt bez Android tried podľa vzoru `helpers/MemoryPressure` (napr. `helpers/AutoIndexSwitch`:
  `addOffListener` / `removeOffListener` / `notifyOff()`), registrácia v `onCreate`, odregistrovanie v `onDestroy`.
  Keď služba nebeží, `notifyOff()` nerobí nič – NEPOSIELAJ intent ani `startForegroundService` (zbytočne by službu
  spustil a na Androide 12+ môže z pozadia zlyhať). Test objektu (poslucháč sa zavolá, po odregistrovaní nie,
  výnimka jedného poslucháča nezhodí ostatných).
- `SettingsActivity.setupAutoIndex`: pri vypnutí `AutoIndexSwitch.notifyOff()`. Pri ZAPNUTÍ dnes volá
  `startAutoOnce`, ktoré po prvom štarte v procese neurobí nič – po novom zastavení by „vypol a zapol" ostalo
  stáť až 6 hodín. Pridaj do companion objektu služby `startAutoNow(context)` (nastaví `autoStarted = true` a
  zavolá `start(context, TASK_AUTO)`) a pri zapnutí volaj ju. Over v kóde rýchle „vypnúť → zapnúť": úlohy, ktoré
  ešte dobiehajú zastavenie, nové spustenie preskočí (`isTaskRunning`) – to je v poriadku, dobehnú pri ďalšom
  automatickom spustení; nesmie však ostať nič, čo by automatické úlohy blokovalo natrvalo, a počítadlo `active`
  musí sedieť (žiadne predčasné ani chýbajúce `finish()`).
- Texty prepínača (`auto_index_on` / `auto_index_off`) nemeň.

## 4. „Slovo nepoznám" sa neukazuje nad fotkami, na ktorých sa slovo našlo (hladanie-1)
- `SmartSearchResult.notice(multilingualPresent: Boolean, hasExact: Boolean)`: pri `hasExact` nevracaj
  `DescriptionNotice.UnknownWords` (`takeUnless { hasExact && it is DescriptionNotice.UnknownWords }`);
  `ModelMissing`, `Incomplete` a ostatné stavy sa hlásia ďalej.
- `SearchScreen.notice(context, result, grid)` odovzdá `grid.hasExact` (nie `result.exact` – pokryje aj zhodu
  v názve súboru, ktorú rieši až `splitForGrid`); volajúci `SearchActivity` a `MediaActivity` odovzdajú už
  vypočítaný grid (over poradie: oboje sa počíta na pozadí pred `runOnUiThread`).
- Testy v `SmartSearchResultTest`: OK + unknownWords=[lidl] + hasExact=true → null; to isté s hasExact=false →
  UnknownWords; neúplný index / chýbajúci model s hasExact=true sa hlási ďalej; namedPerson → null ako doteraz.

## 5. Jedna veľkosť viacjazyčného modelu (hladanie-2)
Skutočná veľkosť je ≈ 543,6 MB. Všade, kde sa používateľovi ukazuje veľkosť viacjazyčného modelu, bude „~540 MB":
`a3_clip_size_ml` (`strings_a3.xml`), `clip_ml_download_hint` a `clip_ml_downloading` (`values/strings.xml`),
`hladanie_offer_multilingual` (`strings_hladanie.xml`: „Stiahnuť slovenské hľadanie (~540 MB)"). Prejdi grepom
`500 MB|540 MB` celý `app/src/main/res` aj `assets` (okrem `changelog.html`) a zjednoť; komentáre v kóde
(`ClipMlModels.kt` a pod.) oprav tiež. Pridaj malý test nad `res/values` (štýl `texty/SlovakTextsTest` alebo
`conventions`): všetky reťazce, ktoré spomínajú veľkosť viacjazyčného modelu, uvádzajú rovnaké číslo ako
`a3_clip_size_ml`.

## Hranice
- Meniť smieš len: `services/IndexingService.kt`, `services/IndexLimitNotice.kt`, `helpers/ProcessingPolicy.kt`,
  nový `helpers/AutoIndexSwitch.kt`, `activities/SettingsActivity.kt` (LEN `setupAutoIndex`),
  `helpers/SmartSearch.kt`, `activities/SearchScreen.kt`, `activities/SearchActivity.kt` a
  `activities/MediaActivity.kt` (LEN miesto výpočtu `notice`), `clip/ClipMlModels.kt` a ďalšie súbory LEN pre
  komentár o veľkosti, `res/values/strings_spracovanie.xml`, `strings_a3.xml`, `strings.xml` (LEN dva reťazce
  `clip_ml_*`), `strings_hladanie.xml` (LEN `hladanie_offer_multilingual`) a testy.
- Nemeň: `sphere/`, `family/`, `safety/`, `app/spherecore`, `strings_skuska.xml`, `res/values-sk/`,
  `app/build.gradle.kts`, `gradle.properties`, `app/schemas`, `changelog.html`, `detekt-baseline.xml`,
  `lint-baseline.xml`, `.github` (súbežne beží línia „brana1" na Sfére a skúšobnej kópii).
- Nové texty: slovenčina, tykanie, úvodzovky „…", slovník projektu („spracovanie knižnice", „Nastavenia → Galéria+").
- Záver: `:app:testFossDebugUnitTest`, `:app:detekt`, `:app:lintFossDebug` a zvlášť dymové testy obrazoviek
  (`-Pui --tests 'org.fossify.gallery.ui.*'`) – všetko exit=0. V `changelog` vráť vety pre používateľa (čo sa
  zmenilo z jeho pohľadu, bez názvov tried).
