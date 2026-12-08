# Prehľad línie E2a pre krok 3 línie E1a (zjednotené ovládanie a texty)
Stav: hotová; nezávislá kontrola celej línie (kroky 1–3 + D1): verdikt ok, v kóde bez nálezu · zlúčenie do `rel-0.69`: `6cde62900` (zlučovací commit, 8. 12. 2026; strom zhodný s `f37a07281`) · posledný commit línie: `f37a07281`

Čo E2a priniesla a čo z toho krok 3 línie E1a POUŽIJE (nekopíruje, nemení). Presné podpisy sú v KDoc pri kóde –
pri rozpore platí kód.

## 1. Spustenie spracovania knižnice – `helpers/IndexStartFlow.kt`
- `IndexStartFlow.start(activity, request, onStarted = {})` – ukáže najviac JEDEN dialóg (čo sa spustí, či a koľko
  sa stiahne, na mobilných dátach voľby) a po voľbe inej než Zrušiť spustí `IndexingService`.
  - `IndexStartFlow.Request.all()` – všetko (`TASK_ALL`): riadok Spracovanie knižnice, „Spracovať všetko" v rozpise;
  - `IndexStartFlow.Request.task(IndexingService.TASK_PHASH)` – jedna úloha (Podobné a duplikáty bez indexu);
  - `IndexStartFlow.Request.modelOnly()` – chýba len model hľadania predmetov (`TASK_CLIP`).
- `IndexStartFlow.isProcessingRunning()` – JEDNA funkcia „spracovanie beží" (A34): riadok stavu, „Zastaviť
  spracovanie" aj bodka na „Viac" sa pýtajú jej.
- `IndexStartFlow.rowTap(running, clipModelOnly)` → `DETAIL` (počas behu rozpis), `START_ALL`, `START_MODEL_ONLY`.
- `IndexStartFlow.plan(request, modelPresent, metered, profile, running)` – čistá funkcia (vety a tlačidlá), testy
  `T/helpers/IndexStartFlowTest.kt`; dymové `T/ui/IndexStartSmokeTest.kt` (vzor pre dymové testy kroku 3).
- `IndexStartFlow.confirmOnMetered(activity, sizeText, action)` – otázka pred sťahovaním modelu na mobilných dátach.
- Rozpis podľa úloh: `dialogs/IndexDetailDialog.show(activity, onStarted = {})` – jeden spoločný dialóg, má
  tlačidlo „Spracovať všetko".
- Dodatok D1 (commit f37a07281): voľba „Spustiť bez hľadania predmetov" posiela službe vlastný príznak
  `IndexingService.EXTRA_WITHOUT_OBJECTS` (`IndexingService.start(context, task, allowMetered = false,
  withoutObjects = false)`); o hľadaní predmetov pri „Spracovať všetko" rozhoduje čistá funkcia
  `ClipModelPolicy.manualClip` (spustiť / vynechať potichu / vynechať s dôvodom). Krok 3 volá LEN
  `IndexStartFlow.start(…)` – službu priamo s príznakom nespúšťa a nič z toho nekopíruje.

## 2. Mazanie – `helpers/DeletePolicy.kt`, `dialogs/DeleteConfirmation.kt`
- Pravidlo: pri zapnutom Koši ide všetko do Koša; natrvalo len v Koši a pri vypnutom Koši; potvrdenie je vždy.
- `DeletePolicy.folderAction(realFolderCount, useRecycleBin)` – rozhodnutie Kôš/natrvalo pre priečinky bez objektov
  `Directory` (to potrebuje `MainActivity.deleteFolders` v kroku 3, bod 3).
- `DeletePolicy.forFolders(selection, useRecycleBin, deleteEmptyFolders)` a `forFiles(…)` → `Decision` (akcia + vety);
  `DeleteConfirmation.show(activity, decision, items, onConfirmed)` ukáže `ConfirmationDialog`.
- `Config.tempSkipDeleteConfirmation` a `tempSkipRecycleBin` vracajú vždy `false`; `DeleteWithRememberDialog`
  a `ConfirmDeleteFolderDialog` sú zmazané (aj s layoutmi). `T/ui/ScreenshotsTest.kt` na vetve E1a ešte volá
  `DeleteWithRememberDialog` – po zlúčení ber verziu E2a.
- Automatický album (Videá, GIFy, RAW) sa nikdy nemaže; v `MainActivity.deleteFolders` sú na začiatku 2 riadky
  poistky z E2a (komentár + `removeAll`) – pri riešení konfliktu ich ZACHOVAJ.
- `T/conventions/DeletePatternTest.kt`: zoznam `DELETE_PATHS` – MainActivity doň pridáva krok 3 (bod 3 zadania).

## 3. Dočasné prepínače – `helpers/TemporaryToggles.kt`
„Dočasne zobraziť skryté / vylúčené" žijú len v pamäti procesu; čítajú a zapisujú sa cez
`Config.temporarilyShowHidden` a `Config.temporarilyShowExcluded`. Nulovanie pri štarte a odchode z hlavnej
obrazovky ostáva.

## 4. Texty a statické testy, ktoré sa po zlúčení prvýkrát uplatnia na kód E1a
- `strings_e2a.xml` (kľúče `e2a_*`), prepisy v `values-sk/strings.xml` (`switch_to_file_search`, `search_all_files`)
  a `values-sk/strings_commons_sk.xml` (`search`, `search_folders`). Rozhodnutie A43 (dodatok S2) mení „Hľadať
  v celej knižnici" na „Hľadať v knižnici" – robí krok 3.
- `T/conventions/ActivityPatternTest.kt` (každá obrazovka má jednotný základ; 9 výnimiek s dôvodom),
  `DialogPatternTest` (aj `MaterialAlertDialogBuilder`, `TimePickerDialog`, `getAlertDialogBuilder` bez
  `setupDialogStuff`), `SlovakTextsTest` (číta efektívny slovenský text, aj `strings_e1a.xml`), `UndoBarPatternTest`,
  `DeletePatternTest`. Zoznamy výnimiek sa len skracujú.
- Dymové: `DeleteSmokeTest`, `IndexStartSmokeTest`, `AlbumExcludedSmokeTest`, `SlovakOverridesSmokeTest`,
  `ConfigTempFlagsTest`; `SmokeEnv` má 3 nové riadky.

## 5. Súbory, kde sa E2a a E1a stretnú
`SettingsActivity.kt` (setupIndexOverview, setupClearCache, setupPcServer), `activity_settings.xml`,
`T/ui/FunctionMap.kt` (riadky S1a/S1b/S2b/S4–S14/S17b/S28 + nové importy), `T/ui/ScreenshotsTest.kt`,
`T/ui/SmokeEnv.kt`, `docs/testy/poistka.md`, `MainActivity.kt` (len 2 riadky v `deleteFolders`), súbory textov.
Skúšobné zlúčenie vedúceho (pred krokom 3) malo jediný textový konflikt: poznámka v `T/ui/FunctionMap.kt` – platí
znenie E2a.

## 6. Čo E2a vedome nechala
- C39, C40 (PcMarkedPrompt, heslo na mazanie) → 0.69.1; šípka Hľadania (C41) → E4; texty „v Nastaveniach → …" (C48)
  → E5.
- Stavový text Miest („Len výsledky hľadania", „Zapnutý filter") je pri obmedzení vidno trvalo – rozhodnutie
  vedúceho: ostáva, pozrie sa na snímke.
