# E2a – dodatok vedúceho D1: „Spustiť bez hľadania predmetov" nesmie skončiť chybou

Dodatok k línii E2a po kroku 2 (commit 1f78c2485). Platí `SPOLOCNE.md` z tohto priečinka a všetko,
čo línia E2a zaviedla. Tento dodatok je malý: jedna oprava správania a testy k nej.

## Čo je zle

Krok 2 pridal pred ručné spracovanie knižnice jedno potvrdenie (`helpers/IndexStartFlow.kt`). Na mobilných
dátach, keď chýba model na hľadanie predmetov, ponúka dialóg tri tlačidlá: „Stiahnuť a spustiť",
„Spustiť bez hľadania predmetov" a „Zrušiť".

Keď človek ťukne „Spustiť bez hľadania predmetov", spracovanie sa spustí s `allowMetered = false`.
`IndexingService.allTasks(allowMetered)` potom úlohu `TASK_CLIP` vynechá, ale zároveň zavolá
`fail(TASK_CLIP, getString(R.string.a3_clip_metered_skipped))`. Tým sa zapíše trvalá chyba
(`KEY_LAST_ERROR`), ktorú neskôr ukazujú Nastavenia a karta Viac:
„model sa na mobilných dátach nesťahuje — spusti na Wi-Fi, alebo potvrď sťahovanie v Nastaveniach".

Človek si teda vedome vybral spracovanie bez hľadania predmetov a appka mu to vzápätí ohlási ako chybu.
To je presne ten druh nesúladu, ktorý 0.69 odstraňuje.

## Čo má platiť

1. Po voľbe „Spustiť bez hľadania predmetov" sa pre `TASK_CLIP` **nezapíše žiadna chyba** a úloha sa
   v tomto behu nespustí. Ostatné úlohy bežia ako dnes.
2. Stav hľadania predmetov ostáva pravdivý: rozpis spracovania (`IndexDetailDialog`) aj riadok
   „Spracovanie knižnice" ďalej hovoria, že chýba model – tak, ako to hovoria dnes, keď model chýba.
   Nič nové tam nepridávaj.
3. Všetky ostatné cesty ostávajú **bez zmeny**:
   - ručné „Spracovať všetko" z miest, ktoré potvrdenie neukazujú (napríklad akcia v oznámení alebo
     dlaždica, ak také sú) – ak model chýba a sieť je meraná, dôvod sa zapíše ako dnes;
   - automatické behy (`run.auto`) – odklad ako dnes (`skipMetered`);
   - sťahovanie počas behu (`modelDownloadOk`, `skipMetered`) – ako dnes;
   - „Stiahnuť a spustiť" (`allowMetered = true`) a „Spustiť" na Wi-Fi – ako dnes.
4. Voľba sa prenáša výslovne (napríklad novým príznakom v požiadavke a v intente služby), nie odhadom
   zo stavu siete. Predvolená hodnota príznaku je „nie", takže starý intent bez príznaku sa správa ako dnes.
5. Text `a3_clip_metered_skipped` sa nemení a nemaže – ďalej ho používajú cesty z bodu 3.

## Ako

- Rozhodnutie „čo s `TASK_CLIP` pri ručnom Spracovať všetko" vytiahni do čistej funkcie pri
  `ClipModelPolicy` (alebo tam, kde už dnes sú pravidlá modelu), s tromi výsledkami: spustiť, vynechať
  potichu (vedomá voľba), vynechať s dôvodom. `IndexingService.allTasks` ju len zavolá.
- `IndexStartFlow`: voľba „Spustiť bez hľadania predmetov" nastaví príznak; ostatné voľby nie.
- Nemeň poradie úloh, pravidlá batérie ani `ProcessingPolicy`.

## Testy

- Jednotkový test čistej funkcie: všetky kombinácie (model je / nie je, meraná sieť áno / nie,
  `allowMetered`, vedomá voľba, ľahký profil ostáva mimo – ten `TASK_CLIP` nespúšťa vôbec).
- `IndexStartFlowTest`: voľba „Spustiť bez hľadania predmetov" dá požiadavku s príznakom, ostatné voľby bez neho.
- Dymový test (ak ide bez krehkosti, v `IndexStartSmokeTest`): po voľbe „Spustiť bez hľadania predmetov"
  nie je v `KEY_LAST_ERROR` chyba úlohy `TASK_CLIP`. Ak sa to v Robolectricu nedá spoľahlivo overiť
  (služba beží mimo testu), napíš to do `not_verified` a nechaj jednotkové testy.
- Brána línie: `:app:testFossDebugUnitTest`, `:app:detekt`, dymové testy `-Pui` v oboch režimoch.
  `git status --short app/schemas` musí byť prázdne.

## Čo nerobiť

- Nemeniť texty dialógu z kroku 2, poradie tlačidiel ani `IndexDetailDialog`.
- Nemazať existujúcu chybu z iného dôvodu, než ako to robí služba dnes na začiatku ručného behu.
- Nesiahať na súbory línie E1a (`activities/main/*`, `MainActivity`), okrem prípadu, že bez toho test neprejde –
  vtedy to napíš do `risks`.

## Veta do zoznamu zmien

„Keď na mobilných dátach spustíš spracovanie bez hľadania predmetov, appka to už neohlási ako chybu."
