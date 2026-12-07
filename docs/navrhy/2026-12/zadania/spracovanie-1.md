# Línia SPRACOVANIE KNIŽNICE — krok 1 (limit Androidu, poradie, noc na nabíjačke)
Kľúč línie: `spracovanie` · vetva: `fix068b-spracovanie` · pracovná kópia: <scratchpad>/wt/spracovanie (tento krok ju vytvorí).

Podklad (prečítaj celý): <scratchpad>/plan-wt/docs/navrhy/2026-12/diagnozy/spracovanie-limit.md. Súvisiace: <scratchpad>/plan-wt/docs/navrhy/2026-12/diagnozy/hladanie-cesta.md, časť 2, body 2 a 3.
Hlavné súbory: services/IndexingService.kt, helpers/HeavyGate.kt, helpers/ProcessingPolicy.kt, helpers/IndexPerf.kt,
jednotlivé indexery (faces/FaceIndexer.kt, faces/OcrIndexer.kt, clip/ClipIndexer.kt, QrIndexer, pHash, Geo),
activities/MainActivity.kt (autoScanIfStale, startAutoOnce – meň len nevyhnutné riadky), res/values/strings_c1.xml.
IndexStatus.kt, SmartSearch.kt, ClipSearch.kt, ClipModels.kt, SearchActivity.kt patria línii „hľadanie" — nemeň ich.

Lukáš hlási: „aplikácia mi napísala, že nejaký limit minula prostriedkov a že až po opätovnom štarte bude zasa
pokračovať". Príčina: Android 15+ dovolí službe typu dataSync 6 h bdelého času za 24 h; služba nedrží wake lock,
takže pri zhasnutej obrazovke stojí a limit sa míňa počas bežného používania telefónu.

Urob:
- **L1 Poradie ťažkých úloh: tváre → hľadanie predmetov (CLIP) → text na fotkách (OCR).** Dnes rozhoduje, kto prvý
  načíta model, takže CLIP čaká, kým OCR prejde celú knižnicu. Poradie musí byť dané výslovne a dať sa otestovať
  (čistá logika). Jednorazové prepočty tvárí (FACE_V2, FACE_META, REEMBED) si nechajú dnešné miesto.
- **L2 Novšie fotky prvé** vo všetkých indexeroch, ktoré prechádzajú MediaStore (čerstvé fotky majú byť
  vyhľadateľné ako prvé). Pokračovanie po prerušení musí fungovať ďalej (hotové cesty sa preskakujú).
- **L3 Limit Androidu (onTimeout)**: (a) zapíš príznak „prerušené limitom systému" s časom; (b) ukáž bežné
  oznámenie (nie trvalé, zruší sa ťuknutím; len ak sú oznámenia povolené) — nadpis „Spracovanie knižnice je
  pozastavené", text „Android dnes ukončil prácu na pozadí (limit 6 hodín za deň). Nič sa nestratilo – ťukni
  a pokračuje sa." Ťuknutie otvorí appku; (c) pri ďalšom otvorení appky sa pokračuje HNEĎ (nie až po 6 hodinách
  od posledného behu) a príznak sa zmaže pri štarte behu; (d) v appke (Domov, Nastavenia) sa to neukazuje ako chyba,
  ale ako pokojný stav „pozastavené – pokračuje po otvorení appky"; text c1_indexing_timeout prepíš v tomto zmysle.
- **L4 Zlyhanie startForeground** (ForegroundServiceStartNotAllowedException, SecurityException, IllegalStateException)
  na všetkých miestach, kde ho IndexingService volá: žiadny pád a žiadna práca bez ochrany služby — úlohy čisto
  zastav, nastav odloženie (ako pri čakaní na nabíjanie) a služba sa ukončí.
- **L5 Tesseract na jednom vlákne**: knižnica je zostavená s OpenMP; zmerané je, že viac vlákien nič nezrýchli a pri
  súbehu spomalí 4–10×. Obmedz OpenMP na 1 vlákno (napr. android.system.Os.setenv("OMP_THREAD_LIMIT", "1", true)
  a OMP_NUM_THREADS pred prvým načítaním natívnej knižnice Tesseractu) — nájdi miesto inicializácie OCR.
  Závislosť v build.gradle.kts nemeň.
- **L6 Wake lock len počas nabíjania**: kým služba naozaj spracúva A telefón sa nabíja, drž PARTIAL_WAKE_LOCK
  (spracovanie cez noc na nabíjačke). Pri odpojení z nabíjačky, dokončení, zastavení, limite aj zničení služby ho
  hneď uvoľni; získavaj ho s poistným časom (nikdy nesmie ostať visieť). Na batérii so zhasnutou obrazovkou sa
  nespracúva ako doteraz. Rozhodovanie daj do čistej testovateľnej funkcie. V trvalom oznámení služby pri nabíjaní
  doplň krátku informáciu, že sa spracúva aj so zhasnutou obrazovkou.
- **L7 Obnova zmazaného modelu**: verzia 0.67.4 pri vysypaní Koša omylom zmazala modely hľadania predmetov
  (filesDir/clip, filesDir/clip_ml); clip.db ostala. Automatické spracovanie dnes vyžaduje prítomný model, takže sa
  hľadanie samo nikdy neobnoví. Ak index CLIP má záznamy (alebo bolo hľadanie predmetov zapnuté) a model chýba,
  automatický beh ho má na nemeranej sieti (Wi-Fi) znova stiahnuť a pokračovať; na mobilných dátach nie.
  Úprava patrí do výberu úloh v IndexingService (ClipModels.kt nemeň – upravuje ho línia hľadanie; volaj jeho
  existujúce funkcie).

Overenie na konci kroku: kompilácia a cielené testy (celé testy, detekt a lint až v kroku 2), commit, push. Čo sa nedá overiť bez telefónu (wake lock, limit),
uveď v not_verified spolu s tým, ako to má Lukáš na telefóne spoznať.
