# Línia TEXTY — krok 1 (zdedené texty: tykanie, slovník projektu, úvodzovky)
Kľúč línie: `texty` · vetva: `fix068b-texty` (nová, z `origin/rel-0.68`) · pracovná kópia:
/tmp/claude-0/-home-user-gallery/6d7318b2-1902-5f16-a88a-0102b2846012/scratchpad/wt/texty (vytvor cez `git worktree add`, ako píše SPOLOCNE.md).

## Prečo
Vedúci si prezrel snímky všetkých obrazoviek (/tmp/claude-0/-home-user-gallery/6d7318b2-1902-5f16-a88a-0102b2846012/scratchpad/diag/snimky/068/prehlad-*.png – pozri si ich, sú to obrázky).
Nové texty Galérie+ (súbory `values/strings_*.xml`) používateľovi tykajú a držia slovník projektu. Zdedené texty
pôvodnej galérie (`app/src/main/res/values-sk/strings.xml`, 36 miest) a knižnice commons (jej slovenský preklad,
119 miest) mu však vykajú a znejú cudzo: „Ste si istý, že chcete vyhodiť "foto_1.jpg" (0 KB) do koša?",
„Vynechať odpadkový kôš, priamo vymazať súbory", „Nenašli sa žiadne súbory s médiami. Viete to napraviť…",
„Vytvoriť nový adresár", „Na zoradenie použiť", „O aplikácií", „Vyhľadať v Fotky", „Vyhľadať súbory".
Používateľ sa sťažuje, že appka pôsobí nejednotne. Toto je čisto textová línia: ŽIADNA zmena logiky.

## Podklady
- Slovenské a predvolené texty knižnice commons 6.1.6 (rozbalené z AAR):
  /tmp/claude-0/-home-user-gallery/6d7318b2-1902-5f16-a88a-0102b2846012/scratchpad/diag/texty/commons/res/values-sk/values-sk.xml a …/commons/res/values/values.xml
- Kontrola vedúceho (spúšťaj priebežne, na konci musí skončiť 0 nálezmi):
  `python3 /tmp/claude-0/-home-user-gallery/6d7318b2-1902-5f16-a88a-0102b2846012/scratchpad/tools/check_overrides.py <pracovná kópia>` — overí formátovacie parametre prekrytí voči predvolenému
  textu knižnice, plurály one/few/other a vykanie v slovenských textoch appky. Skript NEMEŇ; ak hlási falošný
  nález, text preformuluj (napr. bez slova „prosím"), alebo to napíš do výsledku.
- Pravidlá textov projektu (SPOLOCNE.md): tykanie, krátke vety, úvodzovky „…", slovník: Kôš (s veľkým K ako názov
  funkcie; „do Koša", „v Koši"), priečinok (nie adresár, nie zložka), appka (nie apka/aplikácia tam, kde ide o túto
  appku), fotky a videá (nie „súbory s médiami", kde to sedí), spracovanie knižnice, Ľudia/osoba/tvár, Dokumenty,
  Pohyblivé fotky, Spomienky, Miesta, Preskúmať, Podobné a duplikáty, Server pre PC, Sféra.

## Urob
1. **Prekrytie textov knižnice.** Vytvor `app/src/main/res/values-sk/strings_commons_sk.xml` s prekrytiami
   (rovnaké `name` ako v knižnici – zdroje appky majú pri zlučovaní prednosť). Prekry:
   a) VŠETKY reťazce a plurály zo slovenského prekladu knižnice, ktoré vykajú (vypíš si ich vzorom zo skriptu,
      je ich okolo 119) – prepíš do tykania, vecne to isté, krátko a prirodzene;
   b) slovník a preklepy bez ohľadu na vykanie: „odpadkový kôš"/„kôš" → Kôš, „adresár" → priečinok,
      „O aplikácií" → „O aplikácii", rovné úvodzovky a apostrofy v textoch (\"…\", \'…\') → „…";
   c) menovite (snímky): `move_to_recycle_bin_confirmation` → „Naozaj chceš presunúť %s do Koša?",
      `skip_the_recycle_bin` → „Vynechať Kôš a vymazať natrvalo", `deletion_confirmation` (over si v kóde appky
      a v bajtkóde/zdrojoch commons, kedy sa používa; ak len pri trvalom mazaní, daj „Naozaj chceš natrvalo
      vymazať %s?", inak „Naozaj chceš vymazať %s?"), `are_you_sure_delete`, `proceed_with_deletion`,
      `sort_by` → „Zoradiť", `create_new_folder` → „Vytvoriť nový priečinok", `about` → „O aplikácii",
      `search_in_placeholder` → „Hľadať v priečinku „%s"", `search_files` → „Hľadať";
   d) reťazce knižnice, ktoré slovenský preklad NEMÁ (mená z values.xml, ktoré chýbajú vo values-sk.xml), a appka
      ich pritom používateľovi ukazuje (odkaz `org.fossify.commons.R.string.X` v kóde appky, `@string/X` v jej
      layoutoch/menu, alebo dialóg/obrazovka commons, ktorú appka otvára) – prelož; ostatné nechaj a vypíš počet.
   Formátovacie parametre (%s, %1$d…) musia ostať presne ako v predvolenom texte; pri plurále drž tvary
   one/few/other. HTML značky a `\n` zachovaj. Koreňový prvok môže mať `tools:ignore="ExtraTranslation"` s jednou
   vetou komentára prečo (predvolený text je v knižnici) – lint-baseline.xml sa NESMIE meniť.
2. **Zdedené texty appky.** V `app/src/main/res/values-sk/strings.xml` prepíš všetkých 36+ miest s vykaním
   (vrátane FAQ `faq_*_text` a plurálov) do tykania a slovníka projektu; „Fossify Galéria" → „Galéria+" tam, kde
   text hovorí o tejto appke. Menovite `no_media_add_included` → „Nenašli sa žiadne fotky ani videá. Pridaj
   priečinok, ktorý ich obsahuje." Obsah FAQ nemeň vecne (len osobu, slovník, preklepy). Ak v `values/strings.xml`
   (predvolené anglické texty pôvodnej galérie) existuje reťazec, ktorý appka používateľovi ukazuje a v `values-sk`
   chýba, dopln slovenský preklad do `values-sk/strings.xml` (vypíš ktoré).
3. **Úvodzovky okolo mien súborov a priečinkov v kóde** – len tieto štyri riadky, zmena `"\"…\""` na „…":
   `ViewPagerActivity.kt` (askConfirmDelete, `val filename = "\"${…}\""`), `adapters/MediaAdapter.kt` (~r. 570),
   `adapters/DirectoryAdapter.kt` (~r. 675), `adapters/PhotoPathsAdapter.kt` (~r. 360). Nič iné v týchto súboroch.
4. **Párovanie** (`res/layout/activity_pairing.xml`): riadok „Telefón nie je na Wi-Fi…" je zarovnaný na stred, ostatné
   vľavo – zarovnaj ho vľavo ako ostatné (len atribút zarovnania).
5. **Test** `app/src/test/kotlin/org/fossify/gallery/texty/SlovakTextsTest.kt` (čistý JVM test, bez Robolectricu,
   číta XML zo `src/main/res` relatívne k adresáru modulu tak, ako to robia ostatné testy čítajúce zdroje – pozri
   napr. testy, ktoré čítajú `src/main/assets`): (a) v `values-sk/*.xml` a `values/strings_*.xml` nie je vykanie
   (vzor ako v skripte vedúceho; zoznam výnimiek prázdny alebo s dôvodom); (b) v týchto súboroch nie je
   „odpadkov", „adresár", „O aplikácií"; (c) každé prekrytie v `strings_commons_sk.xml` má rovnaké formátovacie
   parametre vo všetkých tvaroch plurálu a žiadny reťazec nie je prázdny; (d) menovité texty z bodu 1c.
6. Vo výsledku: počet prekrytých reťazcov knižnice, počet prepísaných v appke, zoznam doplnených prekladov (1d, 2),
   10 príkladov „pred → po", čo si vedome nechal a prečo.

## NESIAHAJ na (menia ich práve iné línie – konflikt = práca navyše)
`SearchActivity.kt`, `SearchScreen.kt`, `MainActivity.kt`, `MediaActivity.kt`, `SettingsActivity.kt`,
`res/layout/activity_search.xml`, `activity_media.xml`, `res/values/strings_hladanie.xml`, `strings_a3.xml`,
`strings.xml` v `values/` (predvolené), `assets/`, `app/build.gradle.kts`, `gradle/libs.versions.toml`,
testy v balíkoch `conventions` a `ui`. Žiadne nové reťazce s novými menami okrem prekrytí (nové `name` by nikto
nepoužil). Žiadna zmena Kotlin kódu okrem bodu 3. Preklady iných jazykov (`values-cs`, `values-de`…) nechaj.

## Overenie na konci (posledný krok línie)
`python3 …/tools/check_overrides.py <pracovná kópia>` → 0 nálezov. Celé
`:app:compileFossDebugKotlin :app:testFossDebugUnitTest :app:detekt :app:lintFossDebug` — exit=0 (lint je tu dôležitý:
`StringFormatMatches`, `StringFormatCount`, `ExtraTranslation`, `MissingQuantity`, `UnusedQuantity`);
`git status --short app/schemas` prázdny; `git diff --stat origin/rel-0.68...HEAD` – len súbory z tohto zadania.
Vety do zoznamu zmien (pre používateľa, 2–3).
