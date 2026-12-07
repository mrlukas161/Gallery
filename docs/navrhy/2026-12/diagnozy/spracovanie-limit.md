# Diagnóza: spracovanie knižnice a denný limit Androidu (kľúč: spracovanie-limit)

Repo /home/user/gallery, vetva rel-0.68 (f5b23b4e3), bez zmien. Merania: tento kontajner (Intel Xeon 2,3 GHz, 4 vCPU,
počas meraní súbežne bežal Gradle iných agentov, load ~4–5). Skripty a vstupy: tento priečinok
(bench_decode.py, bench_tess.sh, bench_face.py, bench_ppocr.py, bench_rapid.py, mkimg.py, img/, ocrin/, web/).

Poznámka: požiadavka používateľa preposlaná v tomto behu hovorí o zvuku pri zachytávaní bodov (Sféra) pri vypnutom
zvuku. Táto diagnóza ju nerieši (zadanie workflowu bolo o limite spracovania) – treba samostatnú úlohu.

## 0. Ako presne funguje limit (overené v zdrojákoch AOSP a dokumentácii)

- Dokumentácia (developer.android.com/develop/background-work/services/fgs/timeout, stiahnuté do web/):
  dataSync a mediaProcessing smú bežať spolu 6 h za 24 h; limit je **oddelený** pre dataSync a mediaProcessing,
  zdieľajú ho všetky služby appky rovnakého typu; po onTimeout treba do pár sekúnd stopSelf, inak pád
  („did not stop within its timeout"); po vyčerpaní nový štart → ForegroundServiceStartNotAllowedException
  „Time limit already exhausted…", kým appka nebude v popredí; „if the user brings the app to the foreground,
  the timer resets".
- AOSP android16-release ActiveServices.java (web/AS_android16-release.java), ServiceRecord.TimeLimitedFgsInfo:
  - čas sa meria v **SystemClock.uptimeMillis()** (noteFgsFgsStart, updateTotalRuntime, onFgsTimeout) –
    **hlboký spánok CPU sa nezapočítava**; okno 24 h sa ráta v elapsedRealtime.
  - onFgsTimeout: ak bola appka TOP za posledných 6 h uptime, timeout sa len posunie na lastTopTime + 6 h →
    **6 h sa rátajú od posledného otvorenia appky**.
  - getTimeLimitedFgsType: časovo obmedzené sú len DATA_SYNC a MEDIA_PROCESSING; pri oboch typoch naraz sa berie
    „miernejší" – limity sa nesčítajú. specialUse nemá časový limit.
  - pri vyčerpanom limite startForeground() hodí výnimku, ale predtým zruší fgRequired/ANR časovač (r.fgRequired=false,
    mServiceFGAnrTimer.cancel) – appka nespadne, služba však beží bez foreground ochrany.
- Android 16 (behavior-changes-all): joby (aj tie, čo bežia súbežne s FGS) podliehajú kvóte runtime podľa
  standby bucketu.

Dôsledok: hlásenie znamená, že IndexingService bola foreground ≥ 6 h **bdelého času CPU** bez toho, aby Lukáš
medzitým otvoril Galériu+. IndexingService **nedrží wake lock** (grep newWakeLock: len SphereStitchService.kt:80–84
a sync/ServerLocks.kt:73), takže pri zhasnutej obrazovke CPU spí a spracovanie stojí – postupuje len vtedy, keď je
telefón bdelý z iných dôvodov (Lukáš používa iné appky, prehrávanie, sync…). Vtedy indexery bežia s
THREAD_PRIORITY_BACKGROUND (BackgroundPriority.kt:85) a delia sa o CPU s appkou v popredí. Služba tak môže ostať
„v popredí" aj dni a 6 h bdelého času vyčerpá počas bežného používania telefónu, pričom reálne spraví len časť práce.
V noci na nabíjačke sa nespracúva nič (bez wake locku telefón spí; FamilySyncJob.kt:205–209 službu z pozadia
spustiť nevie).

## 1. Poradie, súbežnosť, čakanie, pokračovanie, spúšťanie

Spúšťanie (samo):
- MainActivity.kt:373 – pri vytvorení aktivity startAutoOnce (TASK_AUTO), ak auto_index (predvolene zapnuté).
- MainActivity.kt:1268 – onResume autoScanIfStale: ak od posledného dokončeného auto-behu > 6 h, alebo je niečo
  odložené na nabíjanie a telefón nabíja (IndexingService.kt:904–916).
- FamilySyncJob.kt:205 – okno pri nabíjaní volá IndexingService.start; z pozadia to Android 12+ nedovolí (okrem
  výnimky, napr. vypnutá optimalizácia batérie). NewPhotoFetcher.kt nespracúva nič, len aktualizuje DB médií.
- Ručne: Nastavenia/Domov (TASK_ALL alebo jednotlivé úlohy, SettingsActivity.kt:1003–1635, MainActivity.kt:513, 702, 816).

Výber úloh: autoTasks (IndexingService.kt:162–182): [FACE_V2 ak čaká] FACES, [FACE_META], GEO, QR, + OCR (ak auto_ocr
alebo už má dáta), + PHASH (ak má dáta), + CLIP (ak sú modely a dáta). allTasks: FACES, GEO, QR, OCR, PHASH, CLIP
(ľahký profil bez CLIP).

Súbežnosť: IndexPerf predvolene MAX (IndexPerf.kt:19) → všetky úlohy naraz, každá vo vlastnom vlákne
(IndexingService.kt:336). Ťažké (FACES, OCR, CLIP, REEMBED, FACE_V2, FACE_META; IndexingService.kt:860) idú cez
HeavyGate po jednej, FIFO podľa poradia, v akom prvýkrát načítajú model (HeavyGate.kt:62–76); miesto sa drží **počas
celého behu úlohy** (FaceModels/ engine sa zavrie až vo finally – FaceIndexer.kt:120, OcrIndexer.kt:92–93,
ClipIndexer.kt:116–117). Ľahké (GEO, QR, PHASH) bežia paralelne. „Obmedzený – po jednej funkcii" (perf_limited) =
chain v poradí zoznamu (IndexingService.kt:340–352) – nič nezrýchli, len vypne paralelizmus ľahkých úloh.

Prakticky: Faces začne prvé (vstúpi do brány pri prvej fotke), OCR si berie lístok skôr než CLIP, lebo CLIP najprv
volá ClipModels.ensure a ClipUprightRedo.pending (čítanie EXIF všetkých starých ciest, ClipIndexer.kt:58–75).
→ **CLIP (hľadanie predmetov) čaká, kým OCR prejde celú knižnicu.**

Kde sa čaká:
- HeavyGate – čakajúca ťažká úloha („čaká…").
- ServerActivity/ServerYield – automatické úlohy sa nespustia, ak server pre PC pracoval za posledných 60 s
  (ServerActivity.kt:196, 205); bežiace indexery pred každou fotkou čakajú, kým je server 30 s ticho
  (ServerActivity.kt:197, ServerYield.pause). Server drží wake lock (ServerLocks.kt) → bdelý čas (a limit) sa míňa
  bez postupu. Nový „Fotoaparát pre PC" (živý obraz cez server) to môže robiť dlho.
- Batéria/nabíjanie – ProcessingPolicy.kt:210–228: v predvolenom Plnom profile bez „Nové fotky hneď" vždy RUN;
  FACE_V2 a FACE_META automaticky len pri nabíjaní; ľahký profil/„Nové fotky hneď" – pod 20 % stop, veľké dávky čakajú.
- Pamäť – App.onTrimMemory kritický → automatické ťažké úlohy sa zastavia a odložia (IndexingService.kt:307–315).
- Teplota – v spracovaní sa nesleduje (ThermalStatus len v sync/ServerDiag.kt).

Po prerušení:
- Pokračuje po fotkách (index = množina hotových ciest): Faces, OCR, CLIP, QR, pHash, Geo; FACE_V2 cez faces_v2.db;
  FACE_META podľa chýbajúcich stĺpcov.
- Zopakuje sa pri každom štarte: dotaz MediaStore + načítanie hotových ciest + IndexScope; FaceRelinker.relink
  (FaceIndexer.kt:76); OCR redoRotatedEmptyOnce, kým nedobehne celé (OcrIndexer.kt:331–343, verzia sa zapíše až na
  konci); ClipUprightRedo.pending – znova číta EXIF všetkých ciest indexovaných pred „since", kým CLIP nedobehne
  celú dávku (ClipUprightRedo.kt:222–236, ClipIndexer.kt:104).
- onTimeout (IndexingService.kt:720–727): zapíše chybu c1_indexing_timeout, zastaví úlohy, nezapíše čas auto-skenu;
  nenastaví deferred → FamilySyncJob sa kvôli tomu nenaplánuje. Pokračovanie závisí od autoScanIfStale (6 h od
  posledného dokončeného auto-behu) – v bežnom prípade áno, keďže prerušený beh trval ≥ 6 h.

## 2. Čas na fotku (Snapdragon 8 Elite – odhad) a 20 000 fotiek

Kľúčové z kódu – dekódovanie s mocninou 2 (UprightDecoder.decode: sample *= 2, kým strana > max):
fotka Xiaomi 12,5 MP (≈ 4080×3072 alebo 4096×3072 – odhad) →
- Faces 1024 → 1/4 = 1020×768; multiScale (v Plnom profile vždy, ProcessingPolicy.kt:244) navyše 2048 → 1/2 = 2040×1536
  + 4 dlaždice (FaceMultiScale.kt, FaceTiles GRID=2) + výrez z plného rozlíšenia na tvár (FullResCrop).
- OCR MAX_DECODE 2000 (OcrIndexer.kt:29) → 1/4 = **1020×768** (nie 2000 px); snímka obrazovky 1200×2670 → 600×1335;
  fotky 4000×3000 z iných zariadení → 2000×1500.
- QR 1600 (QrIndexer.kt:28) → 1/4; CLIP 512 → 1/8 (510×384) a 224 crop; pHash ≤64 → 1/64 (libjpeg 1/8 + podvzorkovanie).
- Každý indexer dekóduje fotku sám → ~6 dekódovaní JPEG + ~4 čítania EXIF na fotku.

Modely a vlákna: BlazeFace short range (MediaPipe, FaceDetectionHelper.kt), FaceLandmarker .task (MAX_FACES 3),
MobileFaceNet TFLite 2 vlákna, 2 behy (zrkadlenie, FaceEmbedder.kt:105–110, 138); Tesseract
tesseract4android-**openmp** 4.7.0 (build.gradle.kts:210), slk.traineddata = **iba LSTM, „fast" (int) model**
4.00.00alpha, LSTM 418 kB (rozbalené hlavičky, viď meranie), predvolené PSM_SINGLE_BLOCK; CLIP ViT-B/32 kvantovaný
(~88 MB, ClipModels.kt:11–16) ONNX Runtime 1.20, 2 vlákna (OrtOptions.kt:14–23); ZXing MultiFormat TRY_HARDER,
8 formátov (ZxingDecoder.kt:25–40).

Merania na tomto PC (1 vlákno, medián):
| čo | čas |
|---|---|
| JPEG 12,5 MP 4,4 MB: plné / 1/2 / 1/4 / 1/8 | 86 / 53 / 47 / 38 ms |
| JPEG 50 MP 16,7 MB: 1/2 / 1/4 / 1/8 | 209 / 185 / 146 ms |
| aHash 8×8 (1/8 + zmenšenie) | 39 ms |
| Tesseract slk fast, 1020 px: hladké fotky / text / tráva, štrk | 0,14–0,43 s / 0,37 s / 1,1–1,2 s |
| Tesseract 2000 px: fotky / tráva, štrk | 0,3–1,0 s / 4,3–5,5 s |
| Tesseract snímka obrazovky 600×1335 / 1200×2670 | 0,6 / 0,9 s |
| Tesseract OpenMP 2 vlákna (1020 px) | rovnaký čas, o 70–110 % viac CPU |
| Tesseract OpenMP 4 vlákna pri súbežnej záťaži | 2–12 s (4–10× pomalšie) |
| BlazeFace 1020×768 / landmarker výrez 300 px / MobileFaceNet (2 vl.) | 2,1 / 4,2 / 3,2 ms |
| PP-OCRv3 det (ONNX 2,4 MB), strana 640 / 960 | 32–55 / 73–176 ms |
| RapidOCR celé (det+cls+rec, čínsky model) snímka obrazovky | 4,2 s (Tesseract 0,9 s) |

Testovacie fotky sú syntetické (zväčšené vzorky skimage + šum, veľkosť súboru ako reálna fotka) – dekódovanie je
reprezentatívne, Tesseract na skutočných fotkách môže byť pomalší (textúry: 1,1 s vs. 0,2 s).

Odhad na fotku – Snapdragon 8 Elite (Oryon ~1,5–2× rýchlejší na vlákno než tento VM; odhad), plná rýchlosť:
| indexer | typicky | rozsah | poznámka |
|---|---|---|---|
| Tváre (multiScale) | 120 ms | 80–250 | 2 dekódovania (~25+30), 5 detekcií, na tvár orez+landmark+2× embed |
| OCR | 350 ms | 150–1200 | Tesseract 0,1–0,8 s pri 1020 px; fotky 4000×3000 z iných zdrojov 0,4–3 s |
| CLIP | 120 ms | 80–200 | dekód 1/8 ~20 ms + ViT-B/32 int8 2 vlákna (komentár v kóde 50–150 ms; nemerané – HF blokovaný) |
| QR (paralelne) | 100 ms | 40–250 | dekód + ZXing TRY_HARDER |
| pHash (paralelne) | 25 ms | 15–40 | |
| Geo (paralelne) | 3 ms | 2–10 | len EXIF |

Ťažké idú za sebou: ~590 ms/fotka (310–1650). 20 000 fotiek: **~3,3 h** čistého výpočtu (1,7–9 h); s tepelným
škrtením a nízkou prioritou vlákna voči appke v popredí ×1,3–2 → **~4–7 h bdelého času** (až ~18 h v horšom prípade);
30 000 fotiek ×1,5. **Úzke hrdlo: OCR (~60 % času ťažkých úloh)**, potom tváre a CLIP podobne. Neistota ±50 %
(nemerané na telefóne; HEIC by dekódovanie zmenilo).

Prečo > 6 h denne: (1) práca na prvý prechod 20–30 tisíc fotiek je 4–10 h bdelého času; (2) bez wake locku postupuje
len pri bdelom telefóne, s nízkou prioritou popri iných appkách – limit aj postup sa rátajú z toho istého bdelého
času, efektívny výkon je nižší než v tabuľke; (3) čakanie na server pre PC míňa bdelý čas bez postupu;
(4) jednorazové prepočty 0.68 (bod 3) a FACE_V2/FACE_META (pri nabíjaní) sa pridávajú.

## 3. Čo pridá aktualizácia 0.67.4 → 0.68

(git diff v0.67.4-build110..HEAD: ClipUprightRedo.kt nový, OcrIndexer.kt, IndexStatus.kt, UprightDecoder.kt)
- OCR: redoRotatedEmptyOnce zmaže prázdne OCR záznamy fotiek s EXIF otočením → tie sa OCR-ujú znova.
  Odhad: 20 000 fotiek, ~80 % bez textu, ~40 % na výšku s EXIF otočením (Xiaomi ukladá orientáciu v EXIF – odhad,
  overiť na jednej fotke) → ~6 400 fotiek × 0,35 s ≈ **40 min** (15 min – 2 h). Plus čítanie EXIF ~16 000 ciest
  (~0,5 min) pri každom behu, kým nedobehne.
- CLIP: ClipUprightRedo prepočíta vektory starších fotiek s EXIF otočením: ~8 000 × 0,12 s ≈ **15–25 min**; EXIF
  sken všetkých starších ciest pri každom behu, kým CLIP nedobehne celú dávku. Starý vektor platí do prepočtu.
- Upratovanie indexov po 5000 riadkov/tabuľka/deň (IndexStatus.kt:34) – zanedbateľné (množina + stat).
- Spolu **~1 h (0,5–2,5 h)** navyše; ak je knižnica už spracovaná, samotná aktualizácia limit neprekročí – prekročí
  ho prvý veľký prechod (napr. zapnuté OCR) alebo kombinácia s FACE_V2.

## 4. Možnosti riešenia

(a) specialUse: v AOSP 16 nie je časovo obmedzený (getTimeLimitedFgsType). Appka nejde cez Play, takže kontrola
popisu ju neblokuje; HttpSyncService ho už má (AndroidManifest.xml:780–787). Štart z pozadia sa nemení – stále
treba appku v popredí alebo výnimku (vypnutá optimalizácia batérie). Riziká: žiadna systémová brzda – na batérii
môže bežať hodiny (proti pravidlu „nič trvalo na pozadí" – treba vlastný strop, napr. na batérii max N h/deň,
na nabíjačke bez stropu); budúce verzie Androidu môžu specialUse obmedziť; HyperOS môže proces aj tak zabiť.
mediaProcessing (Android 15+) má vlastných 6 h, oddelených od dataSync (SphereStitchService), sémanticky sedí
(spracovanie médií); celkovo pre indexovanie stále 6 h.
(b) JobScheduler pri nabíjaní: bežný job ~10 min na beh (komentár FamilySyncJob.kt:146), na Androide 16 podlieha kvóte
aj pri súbežnej FGS; dá sa reťaziť ako FamilySyncJob (9-min úseky). Riziká: kvóta a odklady HyperOS, opakované
načítanie modelov (~1–2 s/úsek), onStopJob musí indexery rýchlo zastaviť (majú stop()). Bez FGS netreba wake lock –
job ho drží sám.
(c) Zrýchlenie OCR: náhrada Tesseractu celým PP-OCR/RapidOCR **nie** – zmerané 4,2 s vs 0,9 s na snímke obrazovky,
čínsky rec model nemá slovenskú diakritiku. **Áno** lacný detektor textu ako brána: PP-OCRv3 det (2,4 MB ONNX,
ORT už v appke) pri 640 px 32–55 ms; na tráve 0 % textových pixelov (Tesseract tam 1,1 s). Ak ~75 % fotiek nemá text,
OCR klesne z ~350 na ~140 ms. Riziko: prehliadnutý drobný text (prah treba nastaviť na vzorke Lukášových fotiek),
licencia Apache-2.0, +2,4 MB. Ďalej: Tesseract bez OpenMP (1 vlákno) – rovnaká rýchlosť, menej CPU, bez kolapsu pri
súbehu; jeden dekód fotky pre všetky indexery (ušetrí ~4–5 dekódovaní ≈ 100–150 ms CPU/fotka).
(d) Poradie: tváre → CLIP → OCR (OCR až keď je CLIP hotový), novšie fotky prvé (ORDER BY DATE_ADDED DESC). Riziko nízke.
(e) Hlásenie: pri onTimeout zobraziť notifikáciu (nie ongoing) „Spracovanie pozastavil Android po 6 h práce na
pozadí. Ťukni a pokračuje." – ťuk otvorí appku (TOP vynuluje limit) a autoScanIfStale ho spustí; v texte koľko
ostáva (IndexProgress má počty). Zapísať príznak „prerušené limitom", aby sa pokračovalo hneď, nie až po 6 h.

## 5. Odporúčanie

Hneď v 0.68.0 (malé, bezpečné): L1 poradie CLIP pred OCR, L2 novšie fotky prvé, L3 onTimeout → príznak + notifikácia
s ťukom, L4 ošetrenie zlyhaného startForeground (stopSelf + odložiť), L5 Tesseract bez OpenMP (1 vlákno),
L6 čiastočný wake lock len počas nabíjania (spracovanie cez noc; na batérii nie).
Neskôr (0.69+): L7 brána detektora textu pred Tesseractom, L8 jeden dekód pre všetky indexery, L9 mediaProcessing
(alebo specialUse s vlastným stropom), L10 pokračovanie JobSchedulerom pri nabíjaní, L11 onTimeout v SphereStitchService.
