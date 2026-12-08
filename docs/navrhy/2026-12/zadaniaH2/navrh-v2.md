# Jadro línie H2 – návrh v2 (SigLIP 2 namiesto CLIP B/32, kroky H2-1 až H2-7)

Stav 8. 12. 2026. Z tohto súboru traja pisatelia súbežne píšu zadania krokov. Všetko potrebné je tu.
Poradie platnosti podkladov: `rozhodnutia-veduceho.md` (R1–R69 (vrátane kap. 10–14); medzi rozhodnutiami platí
novšie) > `oponent/sprava.md` (N1–N15) > `navrh.md` > správy prieskumu. Kód overený na `rel-0.69` @ `fc9e04859`, po
kontrole zadaní znova na `6cde62900` (po zlúčení E2a, R40; pracovná kópia `scratchpad/wt69/rel`, len čítanie). Zmeny
po kontrole zadaní sú v texte označené „(po kontrole)" a vypísané v poslednej kapitole „Zmeny po kontrole zadaní"; pri
rozpore platí tá kapitola.

Podklady na testy sú hotové v `scratchpad/h2-files/` (ďalej `H/`, opis v `H/README.md` a `H/golden/README.md`):
- modely `H/models/{visual.onnx, textual.onnx, tokenizer.sgtk}` (len pre testy, necommitovať),
- zlaté dáta v2 `H/golden/*`,
- skripty `H/tools/*` vrátane `H/tools/make/` a `H/tools/jvm/SelfCheckJvm.java`.

Formáty a mená súborov z `H/golden/README.md` sú záväzné (R24, R27). Tento návrh ich neopakuje celé, len odkazuje
na kapitolu.

Skratky:
- `K/` = `app/src/main/kotlin/org/fossify/gallery/`,
- `T/` = `app/src/test/kotlin/org/fossify/gallery/`,
- `TR/` = `app/src/test/resources/`,
- `A/` = `app/src/main/assets/`.

Odkazy sú vo forme SÚBOR + FUNKCIA. Číslo riadku je len pomôcka (strom `fc9e04859`; v zadaniach `6cde62900`).

Vetva: `h2-siglip2` z `origin/rel-0.69`. Do `rel-0.69` sa nezlučuje pred vydaním 0.69.0 (R14).
Beh A = H2-1 až H2-4. Beh B = H2-5 až H2-7. H2-8 (UI) ide až po 0.69.0. H2-0 (hosting) ide až po súhlase Lukáša (R1).

## 0. Hlavné zásady

1. **Vypnuté = 0.68** (po kontrole, R51: **= 0.69**, strom `6cde62900`). `SearchModelSpec.ENABLED = false` až
   do H2-8.
   - Po každom kroku sa strom skompiluje.
   - Pri `ENABLED = false` sa appka správa presne ako 0.69 (N7, R51). Výnimky sú len v `SPOLOCNE.md`, oddiel
     „Zmeny, ktoré prepínač nevypína".
   - Každý nový vstup kontroluje `ENABLED` sám.
   - Vypnutý vstup nerobí nijaký I/O, ktorý 0.68 nerobí. Nevytvorí `search.db` ani `clip2/`.
2. **Stav sa odvodzuje z DB a súborov, nie z predvolieb.** Predvoľby `galeria_faces` sa zálohujú
   (`res/xml/backup_rules.xml`). `search.db`, `clip.db` ani `filesDir` sa nezálohujú.
   Pozor: `family.db` sa zálohuje aj s riadkom meta `f4_clip_model`.
3. **Activities sa nemenia.** Smerovanie podľa stavu je v službe, v logike hľadania a v `IndexStatus`.
   - Nesmú vzniknúť nové hodnoty enumov ani nové podtriedy, nad ktorými activities robia vyčerpávajúce `when`:
     - `DescriptionNotice` (sealed, `SearchScreen.content`),
     - `DescriptionStatus.State`,
     - `IndexStatus.Summary`, `IndexStatus.ClipRow`.
   - Nové údaje idú do nových polí s predvolenou hodnotou.
4. **Starý kód sa nemaže.** Zmaže ho línia H3 (R5). Staré cesty sa len obalia podmienkou stavu.
5. **Automatický beh nový model nikdy nestiahne (R4).** Sťahuje sa len po ručnom spustení
   a cez kontrolu siete a miesta (N5, R17).

### 0.1 Kde sa tento návrh odchyľuje od `navrh.md` (a prečo)

- **Notice.** `navrh.md` H2-6 navrhuje nový `DescriptionNotice` „prepočet X z N".
  Nevznikne: rozbil by kompiláciu `SearchScreen.content` (vyčerpávajúci `when`).
  Namiesto neho pribudnú polia v `DescriptionStatus` (A.14). Zobrazí ich H2-8.
- **Poradie krokov (N13).** `SearchTransition.decide` a kritérium prepnutia sú už v H2-4.
  H2-6 len zapája hľadanie, upratanie a návrat.
- **`isMeteredNetwork`.** `navrh.md` H2-3 ho presúva a mení `K/jobs/FamilySyncJob.kt`.
  Tu vznikne `K/helpers/NetworkInfo.isMetered`. `ClipModels.isMeteredNetwork` naň len deleguje.
  `FamilySyncJob` sa nemení.
- **Mazanie (R6).** Mazanie je v dvoch fázach, nie naraz. Návrat je možný aj v NEW, kým trvá 7-dňová lehota.
- **Opätovné stiahnutie.** `navrh.md` 3.4 a 5.3 hovoria „raz automaticky stiahne znova".
  Neplatí, lebo by to porušilo R4 a N5. Poškodený súbor sa zmaže a ponúkne sa ručné stiahnutie.
- **Text samokontroly v NEW.** `navrh.md` hovorí „Textová session sa aspoň raz načítala".
  Splní to samokontrola: tá beží v appke a robí aj `run()` textu s výstupom 768.

### 0.2 Kde podklady nesedia s kódom

- `navrh.md` a `kod/sprava.md` uvádzajú čísla riadkov zo stromu `796bd5fdc`. V `fc9e04859` sú posunuté.
  Funkcie sedia: `IndexingService.autoTasks` je na r. 208–234, `allTasks` na r. 236–252,
  `runClip` na r. 569, `runClipMl` na r. 589.
- `ClipSearch.mlAllowed` číta `clip_ml` s predvolenou hodnotou `true`.
  `IndexingService.clipMlEnabled` číta ten istý kľúč s predvolenou hodnotou `false`.
  Nesúlad je dnešný. H2 ho nemení. Kľúč `clip_ml` sa v NEW a NONE ignoruje (N1).
- `ClipIndexer.stop()` hneď nastaví `isRunning = false`. Podľa `isRunning` sa preto nedá počkať na koniec behu.
  Upratanie (N3) potrebuje nový príznak (A.10).
- `ClipIndexer.index` pri `isRunning` hneď skončí (`if (isRunning) return`). Callbacky sa vtedy nevolajú.
  Volajúci (`IndexingService.runClip`) to rieši kontrolou vopred. Nový `SearchIndexer` musí mať rovnaký vzor.
- Prototyp `tokenizer/prototyp/SiglipTokenizer.kt` (balík `org.fossify.gallery.clip`) zatiaľ nemá R10 ani R11:
  - `encode` oreže zoznam na 64 a pri dlhom dopyte stratí `<eos>`,
  - `canonicalize` nemení `_` na medzeru.
- Prototyp `SiglipTokenizerTest` (r. 95, 109, 121, 195) sa bez súboru tichým `assumeTrue` preskočí (N9a).
  `goldenWithModelIdMap` je kruhový (N9b).
- `SettingsActivity` (r. 1638; v strome `6cde62900` r. 1584) otvára `ClipDatabase.getInstance(this).ClipDao().count()`.
  Activities sa v jadre meniť nesmú, preto v NEW a NONE môže vzniknúť prázdna `clip.db`.
  Pre stav to nevadí, lebo vstup I (B.1) vyžaduje riadky > 0. Je to známy dlh pre H2-8 (G.2).

---------------------------------------------------------------------------------------------------------------------
## A. Zmluva mien

Nový balík `org.fossify.gallery.clip2`, adresár `K/clip2/`. Testy sú v `T/clip2/`. Každé meno je tu len raz.
Podpisy sú záväzné v mene, parametroch a návratovom type. Telá navrhuje programátor.

### A.1 Prehľad nových súborov

| súbor | obsah | krok |
|---|---|---|
| `K/clip2/SearchModelSpec.kt` | `SearchModelSpec`, `ModelFile`, `ModelPart`, `SearchThresholds` | H2-1 |
| `K/clip2/Fp16.kt` | `Fp16` | H2-1 |
| `K/clip2/ImagePrep.kt` | `ImagePrep` | H2-1 |
| `K/clip2/SiglipTokenizer.kt` | `SiglipTokenizer` (z prototypu) | H2-1 |
| `K/clip2/VectorMath.kt` | `VectorMath` | H2-1 |
| `K/clip2/SiglipEncoder.kt` | `SiglipEncoder` | H2-2 |
| `K/clip2/SelfCheck.kt` | `SelfCheck`, `SelfCheckGolden`, `SelfCheckReport` | H2-2 |
| `K/clip2/LoadGuard.kt` | `LoadGuard`, `LoadVerdict` | H2-2 |
| `K/clip2/SearchModels.kt` | `SearchModels`, `DownloadDecision`, `EnsureResult` | H2-3 |
| `K/helpers/NetworkInfo.kt` | `NetworkInfo.isMetered` | H2-3 |
| `K/clip2/SearchIndexDatabase.kt` | `SearchIndexDatabase`, `VecEntity`, `MetaEntity`, `SearchIndexDao`, `SearchMeta` | H2-2 (po kontrole, R33) |
| `K/clip2/VectorStore.kt` | `VectorStore`, `IndexHealth` | H2-4 |
| `K/clip2/SearchTransition.kt` | `SearchTransition`, `SearchState`, `SearchSource`, `SearchInputs`, `SearchSnapshot`, `SwitchVerdict` | H2-4 (+H2-6) |
| `K/clip2/SearchRouting.kt` | `SearchRouting`, `ClipRoute`, `UpgradeRoute`, `LegacyAuto` | H2-5 |
| `K/clip2/SearchIndexer.kt` | `SearchIndexer` | H2-5 |
| `K/clip2/LegacyClipIndex.kt` | `LegacyClipIndex` | H2-6 |
| `K/clip2/SiglipSearch.kt` | `SiglipSearch` | H2-6 |
| `K/clip2/LegacyCleanup.kt` | `LegacyCleanup`, `CleanupPlan` | H2-6 |
| `K/clip2/ScoreStats.kt` | `ScoreStats` (R13) | H2-6 |
| `A/clip2/selfcheck.bin`, `selfcheck_a.jpg`, `selfcheck_b.jpg` | asset samokontroly z `H/golden/` (R27) | H2-2 |
| `TR/clip2/tokenizer_golden.json.gz` | zlatá sada tokenizéra v2 z `H/golden/` | H2-1 |
| `TR/clip2/imageprep/*_upright.png`, `*_224.png` | vstup a výstup `ImagePrep` z `H/golden/imageprep/` | H2-1 |
| `TR/clip2/selfcheck_v2.json` | úplná referencia samokontroly (float32) | H2-2 |
| `app/src/main/res/values/strings_h2.xml` | texty jadra (A.15) | H2-3, H2-5 |
| `app/schemas/org.fossify.gallery.clip2.SearchIndexDatabase/1.json` | schéma (KSP) | H2-2 (po kontrole, R33; H2-4 len overí, R34) |
| `tools/siglip2/*`, `tools/siglip2/make/*` | obsah `H/tools/`, `H/golden/README.md`, `image_sensitivity.json`, `SHA256SUMS.txt` | H2-1 (R30) |

### A.2 `SearchModelSpec` (object) – jediné miesto čísel a mien

```kotlin
object SearchModelSpec {
    const val ENABLED = false                       // H2-8 prepne na true
    const val MODEL_ID = "siglip2-b16-224-v1"       // id indexu aj id pre rodinu
    const val DIR = "clip2"                         // filesDir/clip2/
    const val VISUAL_FILE = "visual.onnx"
    const val TEXT_FILE = "textual.onnx"
    const val TOKENIZER_FILE = "tokenizer.sgtk"
    const val DB_NAME = "search.db"
    const val DIM = 768
    const val CONTEXT = 64
    const val IMAGE_SIZE = 224
    const val DECODE_MAX = 512                      // UprightDecoder.decode(path, 512), ako ClipIndexer
    const val INPUT_IMAGE = "image"                 // FLOAT [1,3,224,224]
    const val INPUT_TEXT = "text"                   // INT32 [1,64]
    const val OUTPUT = "embedding"                  // [1,768]
    const val ACCURACY_LEVEL = 0                    // R9; acc 4 len v skúšobnej kópii s vlastnými zlatými dátami
    val VISUAL: ModelFile; val TEXT: ModelFile; val TOKENIZER: ModelFile
    val FILES: List<ModelFile>                      // [VISUAL, TEXT, TOKENIZER]
    const val TOTAL_BYTES = 284_632_839L
    const val RESERVE_BYTES = 300_000_000L          // R17
    val FINGERPRINT: String                         // MODEL_ID + SHA-256 troch súborov; kľúč pre BROKEN
    val THRESHOLDS: SearchThresholds                // R8
    const val SIMILAR_TOP_N = 60                    // „Nájsť podobné": top 60 bez prahu
    const val SELFCHECK_ASSET = "clip2/selfcheck.bin"           // formát SGSC v1 (R24)
    val SELFCHECK_JPEGS = listOf("clip2/selfcheck_a.jpg", "clip2/selfcheck_b.jpg")
    const val SELFCHECK_CACHE_DIR = "clip2-selfcheck"           // v cacheDir (R28)
    const val SELFCHECK_MIN_COS = 0.999f            // syntetický obraz a 4 dopyty (R25; N12: neuvoľniť bez merania)
    const val SELFCHECK_JPEG_MIN_COS = 0.99f        // N2a, R25
    const val HEALTH_PAIRS = 200                    // N2b
    const val HEALTH_MAX_MEAN_COS = 0.90f           // N2b, pozri B.5
    const val HEALTH_NORM_TOLERANCE = 0.02f         // |norma − 1| ≤ 0,02
    const val LEGACY_KEEP_MS = 7L * 24 * 60 * 60 * 1000   // R6
    const val SLOW_PHOTO_MS = 3_000L                // R18: len upozornenie v diagnostike
    const val LOAD_MAX_CONSECUTIVE_FAILS = 2        // N6
}
data class ModelPart(val size: Long, val sha256: String)
data class ModelFile(val name: String, val size: Long, val sha256: String, val parts: List<ModelPart>)
data class SearchThresholds(val prefilter: Float, val sure: Float, val fillTo: Int, val batch: Int)
```

Hodnoty súborov (z prieskumu `runtime` a `architekt`, overené SHA-256):

| súbor | veľkosť B | SHA-256 | časti (raw) |
|---|---|---|---|
| `visual.onnx` | 61 139 871 | `043e6c6fa5b0989694c60166dfef236bacb5990c0afaa70b55e3d669e44c5f02` | žiadne |
| `textual.onnx` (orezaný q8row) | 217 971 640 | `ea425c4995c38da4036f242ce7c0f7d1eb870a372a115476499f44281eec4cda` | 3 časti |
| `tokenizer.sgtk` (= `siglip2_tok_rt.bin`) | 5 521 328 | `d04589ed00a758884c07f11acc9cf28e8c0107cbf5e0f622e1ee5546f5974711` | žiadne |

Časti textu majú 95 000 000 / 95 000 000 / 27 971 640 B:
- `6c1aff8ef529abd4a86512120fb94e03d031f2210cabdcce0192e0e27553d0af`,
- `1f3f91f49e9d9cd24b7d0d1e15e2ace371ca147d099aa579f213a70fe75726cf`,
- `40e3ff4cd778b064423cc7267423ecc9ac1a5817c209904df6b10ba0c8348890`.

Nepoužiť:
- `siglip2_tok_mid.bin` (iné id riadkov, `architekt` 1.1),
- `model_w8`,
- časti neorezaného textu `b622c259…`, `779b8e84…`, `e7ec9dbc…`.

`THRESHOLDS = SearchThresholds(prefilter = 0.05f, sure = 0.08f, fillTo = 20, batch = 40)` (R8).
Adresy zdrojov (`SearchModels.SOURCES`) sú do H2-0 prázdny zoznam (R1). Pozri A.5.

### A.3 Čisté jadro (H2-1)

```kotlin
object Fp16 {                                       // vlastná konverzia; android.util.Half v JVM teste nie je
    fun fromFloat(f: Float): Short                  // zaokrúhlenie na najbližšie párne, ±0, subnormálne, ±Inf, NaN
    fun toFloat(h: Short): Float
    val TABLE: FloatArray                           // 65 536 hodnôt fp16 → fp32
    fun encode(v: FloatArray): ByteArray            // little-endian, 2 B na zložku (nie nativeOrder ako ClipEncoder)
    fun decodeInto(src: ByteArray, dst: ShortArray, dstOffset: Int)  // vyhodí výnimku, ak src.size != DIM*2
}
object ImagePrep {                                  // čistý Kotlin nad IntArray ARGB, bez android.*
    fun resizeBicubic(argb: IntArray, w: Int, h: Int, outW: Int, outH: Int): IntArray   // ako PIL BICUBIC
    fun toTensor(argb: IntArray, size: Int = SearchModelSpec.IMAGE_SIZE): FloatArray     // RGB, CHW, (x/255−0,5)/0,5
    fun prepare(argb: IntArray, w: Int, h: Int): FloatArray   // squash celej fotky na 224×224 + toTensor
}
class SiglipTokenizer private constructor(...) {
    val contextLength: Int; val padId: Int; val eosId: Int
    fun encode(text: String): IntArray              // INT32 vstup modelu dĺžky CONTEXT, id z mapy modelIds
    fun tokenize(canon: String, limit: Int = Int.MAX_VALUE): IntArray   // pôvodné id slovníka + <eos>
    companion object {
        fun canonicalize(text: String): String      // _→medzera, pyLower, bez punctuation, medzery
        fun load(file: File): SiglipTokenizer       // mmap, formát SGTK v1, sekcia modelIds povinná
        fun fromBytes(bytes: ByteArray): SiglipTokenizer
    }
}
object VectorMath {
    fun dot(a: FloatArray, b: FloatArray): Float    // require(a.size == b.size), inak IllegalArgumentException
    fun l2normalize(v: FloatArray): FloatArray      // nulový vektor → výnimka
    fun isFiniteUnit(v: FloatArray, tol: Float): Boolean
}
```

`ImagePrep` má presne kopírovať PIL `Image.resize(BICUBIC)`:
- jadro a = −0,5,
- pri zmenšení je opora jadra rozšírená mierkou (vyhladenie),
- najprv vodorovný priechod, potom zvislý,
- medzivýsledok sa zaokrúhli a oreže na 8 bitov.

Rozhoduje zlatý tenzor z Pythonu (R16, `architekt` 1.3).
Vstup je celá fotka (squash, bez stredového štvorca, na rozdiel od `ClipEncoder`).

`SiglipTokenizer.encode` robí v tomto poradí:
1. NFC (`java.text.Normalizer`).
2. `canonicalize`:
   1. `_` → medzera, pred ostatnými úpravami (R11),
   2. `pyLower` (koncová sigma, İ),
   3. odstrániť 32 znakov `string.punctuation`,
   4. zlúčiť 29 bielych znakov Pythonu do jednej medzery a orezať okraje,
   5. vynechať osamotené náhradné znaky UTF-16.
3. Gemma BPE: halda, byte-fallback, pridané tokeny.
4. Prevod na id modelu cez sekciu `modelIds` (`toModelId`).
5. R10: dlhý dopyt sa oreže na 63 tokenov a na index 63 (poslednú pozíciu, počíta sa od 0) príde `<eos>` = 1.
   Kratší dopyt dostane `<eos>` hneď za posledný token a zvyšok sa doplní `<pad>` = 0. Typ je int32.

Prototyp sa prevezme do balíka `clip2`. Doplnia sa R10 a R11. Parameter `nfc` v `encode` zmizne (NFC vždy).

### A.4 Enkodér, samokontrola, ochrana pred pádom (H2-2)

```kotlin
class SiglipEncoder(private val dir: File, private val guardContext: Context?) : Closeable {   // R36: bez default
    class LoadFailure(val part: LoadPart, val file: File, cause: Throwable?) :
        Exception("${file.name}: …", cause)   // po kontrole (R59): Exception, nie IllegalStateException
    fun image(tensor: FloatArray): FloatArray       // vstup INPUT_IMAGE, výstup OUTPUT, kontrola tvaru, L2
    fun text(ids: IntArray): FloatArray             // vstup INPUT_TEXT, výstup OUTPUT, kontrola tvaru, L2
    fun imageFromBitmap(bitmap: Bitmap): FloatArray // getPixels → ImagePrep.prepare → image
    fun releaseText(); fun releaseVisual()
    override fun close()
}
```

Pravidlá pre `SiglipEncoder`:
- Sessie sa vytvárajú lenivo, každá zvlášť. Obraz cez `OrtOptions.createVisual`, text cez `OrtOptions.createText`
  (`K/clip/OrtOptions.kt`, len čítanie, bez zmeny). Používa sa len CPU EP.
- Vstup a výstup sa hľadajú podľa mena (`SearchModelSpec.INPUT_*`, `OUTPUT`).
- Tvar sa overí pri vytvorení sessie. Nezhoda je výnimka s menom súboru.
- Vytvorenie sessie a prvý `run()` každej časti idú cez `LoadGuard.guard` (nižšie).
- Výnimka pri vytvorení sessie sa rieši podľa B.4 (riadok „výnimka pri vytvorení sessie").

```kotlin
data class GoldenImage(val kind: Int, val name: String, val sha256: ByteArray, val vec: FloatArray)  // kind 0/1
data class GoldenText(val text: String, val ids: IntArray, val vec: FloatArray?)   // ids bez koncových <pad>
data class SelfCheckGolden(val modelSha: List<ByteArray>, val images: List<GoldenImage>, val texts: List<GoldenText>)
data class SelfCheckReport(
    val ok: Boolean,
    val imageCos: List<Float>,                      // synthetic, selfcheck_a.jpg, selfcheck_b.jpg (NaN = nemerané)
    val textCos: List<Float>,                       // 4 dopyty s vektorom
    val idsOk: List<Boolean>,                       // 7 dopytov
    val reason: String?,                            // krátky kód pre diagnostiku, bez textu dopytu
    val detail: String? = null,                     // po kontrole (R38, R50): pri golden_mismatch bin_unreadable,
)                                                   //   model_sha, asset_sha, asset_decode; logika ho nečíta
object SelfCheck {
    fun readGolden(bytes: ByteArray): SelfCheckGolden?   // null pri zlej hlavičke, CRC32 alebo dĺžke; nikdy nepadá
    fun syntheticImage(): FloatArray                // x[c,y,x] = sin(0.05·(y+1)·(c+1))·cos(0.03·(x+1)), CHW
    fun compare(golden: SelfCheckGolden, imageVecs: List<FloatArray?>, textIds: List<IntArray>,
                textVecs: List<FloatArray>): SelfCheckReport   // čisté, prahy zo SearchModelSpec (R25)
    fun run(context: Context, encoder: SiglipEncoder, tokenizer: SiglipTokenizer): SelfCheckReport  // I/O
}
```

Asset `A/clip2/selfcheck.bin` je formát `SGSC` v1 podľa `H/golden/README.md` kap. 3 (R24):
- little-endian, CRC32 od posunu 32,
- SHA-256 troch modelov,
- 3 záznamy obrazov a 7 záznamov textov,
- vektory vo fp16.

Prevod fp16 robí `Fp16.toFloat` (A.3). Zlé CRC32, hlavička alebo dĺžka znamená „samokontrola zlyhala" (`reason`),
nikdy nie výnimku.

Obsah samokontroly (súčasť `selfcheck.bin`):
- **Syntetický obraz.** Prah: kos ≥ 0,999.
  Zhoduje sa so `runtime/golden/golden_v120.json`
  (SHA `54f5ac12f4b9c84b65a2bf68f0db0546b12ac36d64a3c278434e88a1c75601ef`).
- **4 dopyty.** „pes na pláži", „Mikroskop!", „ďalekohľad", „🐶 dog".
  - Id z `encode` sa musia presne zhodovať (bez koncových `<pad>`, zvyšok do 64 sú nuly).
  - Prah: kos ≥ 0,999.
  - Id sú z nezávislej cesty: HF tokenizers + `token_old2new.i32` (N9b).
- **3 dopyty na ICU (N11).** „ĽADOVÝ ĎATEĽ", „pláži" v tvare NFD, „ΟΔΟΣ". Kontroluje sa len zhoda id.
  Očakávané id sú v `H/golden/README.md` kap. 3.
- **2 JPEG (N2a).** `selfcheck_a.jpg` (bez EXIF orientácie) a `selfcheck_b.jpg` (EXIF 6). Oba sú syntetické,
  1024×768, 16 226 B a 18 444 B.
  - Pred použitím sa overí SHA-256 assetu proti `selfcheck.bin`.
  - Asset sa skopíruje do `cacheDir/clip2-selfcheck/`, lebo `UprightDecoder.decode` berie cestu (R28).
    Priečinok sa zmaže vo `finally`. Zvyšky po páde sa zmažú na začiatku ďalšej kontroly.
    Nič sa nepíše do úložiska fotiek ani do `filesDir`.
  - Ďalej ide produkčná cesta: `UprightDecoder.decode(path, 512)` → `SiglipEncoder.imageFromBitmap`. Prah: kos ≥ 0,99.
  - Meranie citlivosti (`H/golden/README.md` kap. 5): prijateľné varianty ≥ 0,998586, chyby ≤ 0,984436.
    Zrkadlenie (0,993–0,994) prah nezachytí. Preto pribudne test `UprightDecoder` (R26, F.2).
  - Na JVM sa JPEG cez `UprightDecoder` neoverí (BitmapFactory). Integračný test túto časť vynechá a povie to.
- Prahy sú konštanty v `SearchModelSpec` (R25), nie v súbore.
  Pri zmene prahu platí N12: 0,999 sa neuvoľní bez zmerania kvality (mAP). Vedúci prahy prehodnotí pred H2-8
  podľa merania na telefóne (R15, R25).
- Výsledok vrátane nameraných hodnôt sa zapíše do `search.db/meta` (po kontrole, R37: `run` nič neukladá; zapisuje
  `internal SelfCheck.record(store, report, stamp)`, ktorú volá `SearchIndexer` po **každej** samokontrole):
  - `SearchMeta.SELFCHECK_STAMP` = `SearchModels.diskStamp` pri úspechu (pri neúspechu sa zmaže),
  - `SearchMeta.SELFCHECK_REPORT` = krátky JSON s hodnotami z `SelfCheckReport` (vrátane `detail`).
- Po kontrole (R50): JPEG samokontroly, ktorý sa nepodarilo dekódovať, je `golden_mismatch` s `detail =
  asset_decode` (predtým `jpeg_missing`): nič sa nemaže, BROKEN sa nenastaví, samokontrola sa zopakuje.
- `SelfCheck.run` najprv porovná SHA-256 modelov zo `selfcheck.bin` so `SearchModelSpec`.
  Nezhoda je chyba zostavenia appky. Samokontrola vtedy zlyhá s `reason = "golden_mismatch"` a súbory nemaže.

```kotlin
enum class LoadPart { VISUAL, TEXT }
data class LoadVerdict(val consecutiveFails: Int, val broken: Boolean, val offerRedownload: Boolean)
object LoadGuard {
    fun <T> guard(context: Context, part: LoadPart, block: () -> T): T   // značka → block → zmazať značku, nulovať
    fun evaluate(context: Context, switched: Boolean): LoadVerdict       // značky iného pid = pád pri načítaní
    fun decide(prevFails: Int, crashed: Boolean, countable: Boolean, switched: Boolean): LoadVerdict  // čisté
    fun countsAsCrash(exitReason: Int?): Boolean                          // čisté; null = neznámy dôvod → true
}
```

Pravidlá `LoadGuard` (N6):
- Značka je `clip2/.loading_visual` alebo `clip2/.loading_text` s obsahom `pid:časMs`.
  Zapíše sa pred `createSession` a zmaže po prvom úspešnom `run()` tej časti v procese.
  Neskoršie volania v tom istom procese sa nestrážia.
- Java výnimka značku zmaže (`finally`) a nie je to pád. Rieši ju B.4.
- `evaluate` beží v `SearchTransition.current` (A.8) a pred každým `guard`.
  Značka s iným pid ako dnešný znamená, že proces skončil počas načítania.
- Na API 30+ sa dôvod berie z `ActivityManager.getHistoricalProcessExitReasons(packageName, pid, 1)`.
  - **Nie je pokus:** `REASON_USER_REQUESTED`, `REASON_USER_STOPPED`, `REASON_EXIT_SELF`,
    `REASON_PERMISSION_CHANGE`, `REASON_DEPENDENCY_DIED` a po kontrole (R35) `REASON_FREEZER` (14),
    `REASON_PACKAGE_STATE_CHANGE` (15), `REASON_PACKAGE_UPDATED` (16).
  - **Je pokus:** ostatné vrátane `REASON_LOW_MEMORY`, `REASON_CRASH_NATIVE`, `REASON_SIGNALED` aj neznámeho dôvodu.
  - Konštanty sú neoverené v dokumentácii. Programátor ich overí v `android.jar`.
  - Pod API 30 je každá nájdená značka pokus.
- Rátajú sa pády za sebou. Úspešné `guard` vynuluje počítadlo.
  Počítadlá sú v `SearchMeta.LOAD_FAILS_VISUAL` a `SearchMeta.LOAD_FAILS_TEXT`.
- Ak `consecutiveFails ≥ 2` a ešte nie je prepnuté (`!switched`), `broken = true`. Volajúci zavolá
  `SearchTransition.markBroken`.
- V NEW (`switched`) nikdy `broken`. Len `offerRedownload = true` a záznam do `SearchMeta.LOAD_LAST_EXIT`.
  Po kontrole (R47): kým platí, jadro model **nenačíta** (indexer ani hľadanie), kým sa nezmení pečiatka súborov
  (`SearchMeta.LOAD_LIMIT_STAMP`) alebo kým používateľ nezavolá `clearBroken` (H2-8). Pozri A.8.
- Po kontrole: `internal LoadGuard.countLoadFailure(context, part)` = B.4 „SHA sedí → pokus" (volá H2-5).
- `LoadGuard` nikdy nemaže súbory sám. Mazanie rieši `SearchTransition.markBroken` alebo B.4.

### A.5 Sťahovanie (H2-3)

```kotlin
enum class DownloadDecision { RUN, DEFER_METERED, NO_SPACE, NOT_AUTO, BROKEN, NO_SOURCE }
enum class EnsureResult { READY, DEFERRED_METERED, NO_SPACE, FAILED, STOPPED, BROKEN, NO_SOURCE }
object SearchModels {
    val SOURCES: List<String>                       // základné URL podľa R1; do H2-0 prázdne
    fun dir(context: Context): File                 // filesDir/clip2 (vytvorí len ensure, nie čítanie)
    fun filesReady(context: Context): Boolean       // Mn: 3 súbory s presnou veľkosťou zo Spec
    fun textReady(context: Context): Boolean        // Mt: textual + tokenizer s presnou veľkosťou
    fun diskStamp(context: Context): String         // meno:veľkosť:mtime troch súborov
    fun missingBytes(context: Context): Long        // ostávajúce bajty vrátane dĺžky .part
    fun decide(manual: Boolean, allowMetered: Boolean, metered: Boolean, freeBytes: Long, missingBytes: Long,
               broken: Boolean, hasSource: Boolean): DownloadDecision          // čisté
    fun ensure(context: Context, allowMetered: Boolean, running: () -> Boolean,
               onProgress: (phase: String, pct: Int) -> Unit): EnsureResult    // len ručné spustenie
    fun deleteAll(context: Context)                 // 3 súbory, .part, značky; nie search.db
}
```

`SearchModels.decide` vyhodnocuje v tomto poradí:
1. `!manual` → `NOT_AUTO` (R4).
2. `broken` → `BROKEN`.
3. `!hasSource` → `NO_SOURCE`.
4. `metered && !allowMetered` → `DEFER_METERED`.
5. `freeBytes < missingBytes + RESERVE_BYTES` → `NO_SPACE` (R17).
6. Inak `RUN`.

Pravidlá `SearchModels.ensure`:
- Fázy „1/3", „2/3", „3/3".
- SHA-256 sa overuje pre celok aj pre každú časť.
- Sieť sa kontroluje aj počas sťahovania. Bez `allowMetered` sa sťahovanie pri prechode na mobilné dáta
  zastaví a `.part` ostane.
- Po stiahnutí volajúci spustí `SelfCheck` (A.11).

Zmena v `K/clip/ModelDownload.kt`:
- `fetch(url, sha256, dest, running, onProgress, resume: Boolean = false)`.
- Pri `resume = false` je správanie dnešné. `.part` sa pri neúspechu maže, Range sa neposiela.
  Starý `ClipModels` a `ClipMlModels` volajú bez `resume` (N7, R21).
- Pri `resume = true`:
  - ak `.part` existuje, pošle sa `Range: bytes=<dĺžka>-`,
  - prijme sa len 206 so zhodným začiatkom `Content-Range`,
  - 200 znamená začať odznova,
  - `.part` sa pri prerušení nemaže; pri zlej SHA sa zmaže.
- Nové čisté funkcie:
  - `ModelDownload.resumeHeader(partLength: Long): String?`,
  - `ModelDownload.acceptResume(code: Int, contentRange: String?, partLength: Long): Boolean`.
- `connect` dnes prijme len 200 a ručne sleduje presmerovania. Pri `resume` musí prijať aj 206.

`K/helpers/NetworkInfo.kt`: `object NetworkInfo { fun isMetered(context: Context): Boolean }`.
Telo sa presunie z `ClipModels.isMeteredNetwork`, ktoré naň už len deleguje.
`K/jobs/FamilySyncJob.kt` (r. ~204) sa nemení.

### A.6 Nový index (H2-4)

```kotlin
@Entity(tableName = "vec_index")
data class VecEntity(@PrimaryKey val path: String, val embedding: ByteArray,   // 768 × fp16 LE = 1 536 B
                     @ColumnInfo(name = "indexed_at") val indexedAt: Long,
                     @ColumnInfo(name = "model_id") val modelId: String)
@Entity(tableName = "meta")
data class MetaEntity(@PrimaryKey val key: String, val value: String)
@Dao interface SearchIndexDao {
    @Insert(onConflict = REPLACE) fun insert(e: VecEntity)
    @Query("SELECT path FROM vec_index") fun getIndexedPaths(): List<String>
    @Query("SELECT * FROM vec_index WHERE path = :path") fun getByPath(path: String): VecEntity?
    @Query("DELETE FROM vec_index WHERE path IN (:paths)") fun deletePaths(paths: List<String>)
    @Query("SELECT COUNT(*) FROM vec_index WHERE model_id = :modelId") fun count(modelId: String): Int
    @Query("SELECT * FROM vec_index WHERE model_id = :modelId AND path > :after ORDER BY path LIMIT :limit")
    fun page(modelId: String, after: String, limit: Int): List<VecEntity>
    @Query("SELECT value FROM meta WHERE `key` = :key") fun meta(key: String): String?
    @Insert(onConflict = REPLACE) fun putMeta(m: MetaEntity)
    @Query("DELETE FROM meta WHERE `key` = :key") fun deleteMeta(key: String)
}
@Database(entities = [VecEntity::class, MetaEntity::class], version = 1)   // exportSchema predvolene true
abstract class SearchIndexDatabase : RoomDatabase() {
    abstract fun dao(): SearchIndexDao
    companion object {
        fun getInstance(context: Context): SearchIndexDatabase   // DB_NAME, fallbackToDestructiveMigration;
                                                                 // po kontrole (R62, R64): lieči sa len otvorená
                                                                 // inštancia, ak súbor chýba
        fun existsOnDisk(context: Context): Boolean              // getDatabasePath(DB_NAME).exists(), bez Room
        fun closeAndForget()
    }
}
object SearchMeta {   // kľúče tabuľky meta
    const val ACTIVE = "active"; const val SWITCHED_AT = "switched_at"
    const val PHASE1_DONE = "phase1_done"; const val LEGACY_RELEASED = "legacy_released"
    const val SELFCHECK_STAMP = "selfcheck_stamp"; const val SELFCHECK_REPORT = "selfcheck_report"
    const val BROKEN = "broken"; const val BROKEN_REASON = "broken_reason"
    const val LOAD_FAILS_VISUAL = "load_fails_visual"; const val LOAD_FAILS_TEXT = "load_fails_text"
    const val LOAD_LAST_EXIT = "load_last_exit"
    const val SCORE_STATS = "score_stats"; const val SLOW_PHOTOS = "slow_photos"
}
```

- Schéma `app/schemas/org.fossify.gallery.clip2.SearchIndexDatabase/1.json` sa commituje
  (`room.schemaLocation` v `app/build.gradle.kts`, kontrola `.github/workflows/room-schemas.yml`).
  Po kontrole (R33, R34): databázu aj schému zakladá H2-2; zmena entity neskôr v línii = verzia ostáva 1 a `1.json`
  sa prepíše v tom istom commite. Po kontrole (R47): v `SearchMeta` pribudne `LOAD_LIMIT_STAMP = "load_limit_stamp"`
  (konštanta, nie zmena schémy).
- Žiadna zmena entít ani verzií `people.db`, `faces.db`, `extras.db`, `family.db`, `clip.db`.
- `count` a `page` filtrujú podľa `model_id`. Vektory iného modelu sa nikdy nemiešajú (N12).
- Po kontrole (R62 b v znení R64): `getInstance` lieči len OTVORENÚ inštanciu. Ak `uložená.isOpen &&
  !súbor.exists()`, inštanciu zavrie, zabudne a vytvorí novú, pod tým istým zámkom, pod ktorým inštanciu vytvára
  (v rýchlej ceste bez zámku platí tá istá podmienka, ak ju funkcia má). Čerstvá, ešte neotvorená inštancia sa
  vracia bez zmeny, aj keď súbor ešte neexistuje (Room ho vytvorí až pri prvom dotaze; iné vlákno ju môže práve
  držať). Overené vedúcim v bajtkóde Room 2.8.4: `isOpen` = `supportDatabase?.isOpen ?: false`, `supportDatabase`
  sa nastaví až pri otvorení. Robí H2-2 (databázu zakladá), test `T/ui/H2SearchIndexHealRoomTest.kt` s prípadmi
  (2a), (2b) a (3) pridá H2-4 (F.4). Ak sa `isOpen` v teste správa inak, test sa neoslabuje; náhradné riešenie je
  vlastný príznak z `RoomDatabase.Callback.onOpen`, zrušený pri zatvorení.

```kotlin
data class IndexHealth(val count: Int, val meanPairCos: Float, val allFiniteUnit: Boolean)
class VectorStore private constructor(val paths: Array<String>, private val data: ShortArray) {  // N×768 súvisle
    val size: Int
    fun rank(query: FloatArray, minCos: Float, accept: (String) -> Boolean): List<ScoredPath>   // zostupne
    fun similar(path: String, topN: Int, accept: (String) -> Boolean): List<ScoredPath>        // bez prahu
    fun health(pairs: Int, seed: Long): IndexHealth
    companion object {
        fun load(dao: SearchIndexDao, modelId: String, batch: Int = 500): VectorStore
        fun of(paths: List<String>, vectors: List<FloatArray>): VectorStore   // pre testy
    }
}
```

Skalárny súčin ide cez `Fp16.TABLE`. Dopyt s iným rozmerom ako 768 je výnimka (`VectorMath.dot`).
`ScoredPath` je existujúci typ z `K/clip/DescriptionSearch.kt`.

### A.7 Hľadanie v novom indexe (H2-6)

```kotlin
object SiglipSearch {
    fun search(context: Context, query: String, scope: ((String) -> Boolean)?): DescriptionOutcome
    fun similar(context: Context, path: String, accept: (String) -> Boolean, topN: Int): List<ScoredPath>
    fun hasVector(context: Context, path: String): Boolean
    fun invalidate()                                // zahodiť VectorStore (po zápise / prepnutí)
    fun release()                                   // aj text session; volá ho ClipSearch.release
}
```

`SiglipSearch.search` pracuje takto:
- Predfilter je vždy `SearchModelSpec.THRESHOLDS.prefilter`. Parameter `minCos` neexistuje.
- `VectorStore` sa drží v pamäti. Textová session sa po 2 min nečinnosti zavrie (vzor `IdleCloser` z `ClipSearch`).
- Vráti `DescriptionOutcome` so stavom podľa A.14.

### A.8 `SearchTransition` (H2-4 jadro, H2-6 upratanie a návrat)

```kotlin
enum class SearchState { OLD, TRANSITION, NEW, NONE }
enum class SearchSource { LEGACY, SIGLIP, MISSING }
data class SearchInputs(
    val active: Boolean,        // A: search.db existuje a meta.active == MODEL_ID
    val legacyIndex: Boolean,   // I: clip.db existuje a má aspoň 1 riadok (B.1)
    val legacyText: Boolean,    // Mo: ClipModels.textualPresent
    val legacyBoth: Boolean,    // ClipModels.bothPresent
    val newFiles: Boolean,      // Mn: SearchModels.filesReady
    val newText: Boolean,       // Mt: SearchModels.textReady
    val selfCheckOk: Boolean,   // S: meta.selfcheck_stamp == SearchModels.diskStamp
    val broken: Boolean,        // B: meta.broken == FINGERPRINT
    val legacyReleased: Boolean,// meta.legacy_released == "1"
    val switchedAt: Long,       // meta.switched_at, 0 = neprepnuté
)
data class SearchSnapshot(val state: SearchState, val broken: Boolean, val source: SearchSource,
                          val inputs: SearchInputs?,   // inputs == null pri ENABLED = false
                          val offerRedownload: Boolean = false)   // po kontrole (R47); vtedy source = MISSING
enum class SwitchVerdict { SWITCH, ALREADY, WAIT_COVERAGE, WAIT_SELFCHECK, UNHEALTHY, BROKEN, DISABLED, NOT_READY }
object SearchTransition {
    // čisté (H2-4)
    fun decide(enabled: Boolean, inputs: () -> SearchInputs): SearchSnapshot
    fun sourceOf(state: SearchState, i: SearchInputs): SearchSource
    fun switchVerdict(enabled: Boolean, i: SearchInputs, indexed: Int, total: Int, health: IndexHealth?): SwitchVerdict
    fun canCancel(s: SearchSnapshot): Boolean
    // I/O (H2-4)
    fun readInputs(context: Context): SearchInputs
    fun current(context: Context): SearchSnapshot   // decide(SearchModelSpec.ENABLED) { readInputs(context) }, cache
    fun state(context: Context): SearchState        // = current(context).state
    fun invalidate()                                // zahodiť cache
    fun trySwitch(context: Context): SwitchVerdict  // transakcia, B.3
    fun markBroken(context: Context, reason: String)   // len ak !active; zmaže 3 súbory
    fun clearBroken(context: Context)               // pre H2-8 „Skúsiť znova"
    // I/O (H2-6)
    fun tidy(context: Context)                      // fázy upratania podľa LegacyCleanup.plan, idempotentne
    fun releaseLegacyNow(context: Context)          // fáza 2 hneď (H2-8 „Uvoľniť miesto")
    fun cancel(context: Context): CancelResult      // po kontrole (R41, R54; predtým Boolean), B.6
    @Volatile internal var cancelling: Boolean       // po kontrole (R58, R62): H2-4 založí, číta current (H2-4),
                                                     // SearchIndexer.index a služba (H2-5, R65),
                                                     // nastavuje cancelNow (H2-6)
}
enum class CancelResult { DONE, NOT_ALLOWED, ALREADY_SWITCHED, TRY_AGAIN, DISABLED }   // po kontrole (R54)
```

- `decide(false, …)` vráti `SearchSnapshot(OLD, false, LEGACY, null)` a lambdu nezavolá. To je „vypnuté = 0.69"
  (N7, R51: strom `6cde62900`).
- `current` drží výsledok v pamäti najviac 10 s. Zahodí ho `invalidate`, ktoré volajú
  `trySwitch`, `markBroken`, `clearBroken`, `tidy`, `cancel`, `SearchModels.ensure` a `SearchModels.deleteAll`.
- `current` pri `ENABLED = true` zavolá najprv `LoadGuard.evaluate` (`broken` → `markBroken("load_crash")`;
  po kontrole `offerRedownload` → `internal loadLimitAction(saved, stamp)` RECORD / KEEP / RESET, R47).
- Po kontrole: testovací šev `internal markBrokenNow` / `clearBrokenNow` (bez kontroly `ENABLED`); `clearBroken`
  maže aj `LOAD_FAILS_*` a `LOAD_LIMIT_STAMP`. `trySwitch` číta pokrytie z `search.db` len pri `WAIT_COVERAGE`.
- Po kontrole (R53): limit pádov v NEW sa zaznamená ako kľúč `SearchMeta.LOAD_LIMIT_STAMP` a jeden `Log.w` len
  s krátkym kódom, bez ciest a mien súborov používateľa. Ručné „skús znova" je `clearBroken` (kľúč maže).
- Po kontrole (R58): `cancelling` nastaví `cancelNow` (H2-6) na začiatku a zruší vo `finally`; hneď na začiatku
  volá aj `invalidate()`. `SearchIndexer.index` pri nastavenom príznaku skončí cez `onDone(0)` bez čítania
  a zápisu (ani `getInstance`). Pole zakladá H2-4 (R62: číta ho už `current`), kontrolu v indexeri H2-5.
- Po kontrole (R62 a): `current` má hneď za kontrolou `ENABLED` kontrolu `cancelling` (spolu cez čistú
  `internal fun earlySnapshot(enabled, cancelling)`, H2-4). Pri `cancelling` vráti tú istú snímku ako pri vypnutom
  prepínači (OLD podľa B.2 pravidlo 0), bez akéhokoľvek čítania (`LoadGuard`, `readInputs`, `existsOnDisk`,
  `getInstance`) a bez uloženia do pamäte. Na čítaní nie je zámok (čítanie stavu nesmie čakať na dlhý
  `trySwitch`). Zvyškové riziko je známe a prijaté: čítanie, ktoré prešlo kontrolou tesne pred začiatkom návratu,
  môže po zmazaní vytvoriť prázdnu `search.db`; tá nemá `ACTIVE` ani iné značky a stav vyjde rovnako ako bez súboru.
- Po kontrole (R65): počas `cancelling` služba úlohy hľadania nespúšťa (A.12, C). Snímka „ako pri vypnutí" by ich
  inak poslala starou cestou.
- `readInputs`:
  - `search.db` otvorí len ak `SearchIndexDatabase.existsOnDisk`, inak A = S = B = false a `switchedAt = 0`,
  - `clip.db` číta bez Room (B.1).

```kotlin
data class CleanupPlan(val stopLegacy: Boolean, val deleteFiles: List<String>, val deleteDbs: List<String>,
                       val prefKeys: List<String>, val markPhase1: Boolean, val markReleased: Boolean)
object LegacyCleanup {
    fun plan(s: SearchSnapshot, now: Long, releaseNow: Boolean): CleanupPlan      // čisté
    fun isSafe(relPath: String): Boolean            // nikdy "", ".", koreň filesDir, clip2/*, DbFiles.PROTECTED
}
```

### A.9 `SearchRouting` (H2-5, čisté)

```kotlin
enum class ClipRoute { LEGACY, NEW_INDEX, DOWNLOAD_NEW, SKIP }
enum class UpgradeRoute { RECALC, DOWNLOAD_THEN_RECALC, SKIP }
data class LegacyAuto(val clipInUse: Boolean, val clipModel: Boolean, val metered: Boolean,
                      val mlEnabled: Boolean, val mlPresent: Boolean, val mlMetered: Boolean)
object SearchRouting {
    fun clipRoute(s: SearchSnapshot, manual: Boolean): ClipRoute
    fun mlAllowed(s: SearchSnapshot): Boolean                          // len OLD
    fun upgradeRoute(s: SearchSnapshot, manual: Boolean): UpgradeRoute
    fun autoClipTasks(s: SearchSnapshot, legacy: LegacyAuto?): List<String>   // TASK_CLIP / CLIP_ML / CLIP_UPGRADE
    fun allClipTasks(s: SearchSnapshot, light: Boolean, withoutObjects: Boolean, legacyBoth: Boolean,
                     allowMetered: Boolean, metered: Boolean): Pair<List<String>, Boolean>   // po kontrole (R40)
    fun pendingSource(task: String, s: SearchSnapshot): SearchSource   // pre PendingCounter
    internal fun similarSource(s: SearchSnapshot): SearchSource       // po kontrole (H2-6)
    internal fun searchSource(s: SearchSnapshot): SearchSource        // po kontrole (H2-6): inputs == null → LEGACY
}
```

Po kontrole (R40): `allClipTasks` v OLD a pri vypnutí volá presne `ClipModelPolicy.manualClip(light,
withoutObjects, legacyBoth, metered, allowMetered)` ako dnešné `IndexingService.allTasks` (strom `6cde62900`);
v ostatných stavoch `light || withoutObjects` → nič a bez chyby.
Hodnoty vracia tabuľka C. `autoClipTasks` v OLD volá presne `ClipModelPolicy.autoClip` a `autoRestoreMl`
s rovnakými vstupmi ako dnes `IndexingService.autoTasks`. Preto je v OLD `legacy` povinné.
V ostatných stavoch sa `legacy` nečíta a môže byť `null`, takže `clip.db` sa neotvorí.

### A.10 Obal starej cesty (H2-6)

```kotlin
object LegacyClipIndex {
    fun dbOrNull(context: Context): ClipDatabase?   // ENABLED=false → getInstance (0.68); inak len OLD/TRANSITION
    fun hasRows(context: Context): Boolean          // vstup I bez Room (B.1)
    fun textPresent(context: Context): Boolean      // po kontrole (R43): Mo bez mkdirs (H2-4)
    fun bothPresent(context: Context): Boolean      // po kontrole (R43): legacyBoth bez mkdirs (H2-4)
}
```

Zmeny v `K/clip/`:
- `ClipDatabase.closeAndForget()` zavrie singleton a vynuluje ho.
- `ClipIndexer.busy` (`@Volatile`) a `ClipIndexer.awaitIdle(timeoutMs: Long): Boolean`.
  `busy = true` spolu s `isRunning = true` pred štartom vlákna. Po kontrole (R57 v znení R61, jedno pravidlo pre
  všetky indexery, rovnako ako A.11): `busy = false` najneskôr tesne pred spätným volaním; kde kód volá spätné
  volanie až za `finally`, stačí `finally`. `ClipIndexer.index` volá `onDone`/`onError` až za blokom s `finally`,
  preto tam `busy = false` patrí do `finally` vedľa `isRunning = false`. Spätné volanie totiž môže hneď spustiť
  ďalšiu úlohu toho istého indexera (reťaz služby).
- `ClipMlModels.busy` a `ClipMlModels.awaitIdle(timeoutMs)` fungujú rovnako. Po kontrole (R61):
  `ClipMlModels.download` má dnes spätné volania vnútri `try`/`catch`, teda pred `finally { isRunning = false }`.
  `busy = false` stojí tesne PRED každým volaním `onDone`/`onError` a ešte raz vo `finally`. Poradie spätných
  volaní a `isRunning` ostáva presne ako v 0.69 (R51). Počas spätného volania je `isRunning = true`, nové
  `download` hneď skončí. Statický test v `LegacyAccessTest`: pred každým `onDone(`/`onError(` v `download` stojí
  `busy = false`.

Volania `ClipDatabase.getInstance(` sa nahradia `LegacyClipIndex.dbOrNull(` a ošetrí sa `null`. Týka sa to:
- `ClipIndexer` (r. 67, 147),
- `ClipSearch` (r. 77, 154),
- `SimilarPhotos.available` (r. 26),
- `PendingCounter.indexedPaths` (r. 46),
- `IndexStatus.items` (r. 124; v strome sa volá `all`),
- `IndexStatus.cleanupIndexes` (r. 237),
- `IndexingService.autoTasks` (r. 225).

`BundleApplier` (r. 125, 211) a `BundleBuilder` (r. 121) sa zmenia v H2-7.

### A.11 `SearchIndexer` (H2-5)

```kotlin
object SearchIndexer {
    enum class Mode { CLIP, UPGRADE }
    @Volatile var isRunning: Boolean; @Volatile var busy: Boolean; @Volatile var runningMode: Mode?
    fun index(context: Context, mode: Mode, download: Boolean, allowMetered: Boolean,
              onWaiting: () -> Unit, onProgress: (phase: String, done: Int, total: Int) -> Unit,
              onDone: (count: Int) -> Unit, onError: (String) -> Unit)
    fun stop(); fun awaitIdle(timeoutMs: Long): Boolean
}
```

Postup jedného behu:
1. Pri `isRunning` hneď skončí bez callbackov, ako `ClipIndexer`. Volajúci to kontroluje vopred.
   Po kontrole (R58): ešte pred tým pri `SearchTransition.cancelling` skončí cez `onDone(0)` bez čítania a zápisu
   (ani `getInstance`); druhá kontrola príznaku je prvý príkaz vo vlákne (súbeh s `cancelNow`). Vlákno príznak
   takmer vždy uvidí; ak `cancelNow` dobehne celý skôr, súbory modelu už chýbajú a beh skončí na kontrole
   `!SearchModels.filesReady` s výsledkom 0 bez I/O (žiadne `getInstance`, žiadny počet z `dao`).
   Po kontrole (R57 v znení R61): `busy = false` vo `finally` PRED `onDone`/`onError`, rovnako ako A.10; všetko, čo
   číta `search.db` (aj počet pre `onDone`), sa urobí pred `finally`. Mechanizmus ako `ClipIndexer.index`: vetvy
   vo vlákne len nastavia výsledok (`error = …` alebo `count = 0`) a vyskočia z bloku; za blokom s `finally` stojí
   jediné `if (err != null) onError(err) else onDone(count)`. Výnimkou je len kontrola `cancelling` pred štartom
   vlákna (`onDone(0)` a `return`). Statický test R57 v `SearchIndexerRulesTest`.
2. Ak `download`, zavolá `SearchModels.ensure(allowMetered)`. Ak výsledok nie je `READY`, zavolá `onError`
   s textom z A.15.
   Po kontrole (R66): výnimkou je `STOPPED` – zastavenie, nie chyba (ako `HeavyGate.Stopped` v bode 3; dnešný
   `ClipIndexer.index` hlási zastavenie počas sťahovania ako `q1_stopped`, vzor z neho sa neberie). Vetva
   nastaví `count = 0`, `error` ostane `null` a beh skončí jediným spätným volaním za
   `finally`, teda `onDone(0)`; `trySwitch` sa nevolá. `ensure` vráti `STOPPED` aj po `stop()` z `cancelNow`
   alebo `markBroken` (nemenia `run.gen`), aj pri súbežnom `ensure`. Statický test v `SearchIndexerRulesTest`:
   vetva `STOPPED` neobsahuje `error =`. Súbežné `ensure` tak tiež skončí potichu (R69, prijaté).
3. Ak !S, spustí `SelfCheck`. Pri zlyhaní pokračuje podľa B.4 a zavolá `onError`.
   Po kontrole (R37, R42, R43, R46, R47, R50): `s.broken` → `onError` a koniec, `s.offerRedownload` → koniec bez
   chyby (encoder sa v oboch prípadoch nevytvorí); sessia sa vytvorí a zahreje **pred** slučkou
   (`SiglipEncoder(dir, appCtx)`); `LoadFailure` sa chytá mimo chýb jednej fotky a rieši B.4 (`handleLoadFailure`:
   SHA nesedí → zmazať súbor, sedí → `countLoadFailure`); po `SelfCheck.run` hneď `SelfCheck.record`; vetvy
   podľa `selfCheckAction` (PASS / RETRY_LATER / MARK_BROKEN / DELETE_FILES).
   Po kontrole (R60): zoznam fotiek (body 4–6) sa zistí PRED vytvorením enkodéra. Čistá funkcia
   `internal fun needsEncoder(selfCheckOk: Boolean, todo: Int) = !selfCheckOk || todo > 0`; pri `false` sa enkodér
   nevytvorí a beh ide rovno na bod 9. Samokontrola beží aj pri prázdnom zozname (bez nej by sa nikdy neprepli).
   Po kontrole (R59): `LoadFailure` dedí z `Exception`; v `runLoop` sa chytá výslovne a PRED všeobecným
   zachytením chyby jednej fotky.
   Po kontrole (kolo 3b): `HeavyGate.Stopped` pri `slot.require()` (zahriatie pred slučkou) je zastavenie, nie
   chyba. Chytá sa pred všeobecnou výnimkou, enkodér sa zavrie a beh skončí bez `onError` (ako `ClipIndexer.index`);
   `trySwitch` sa po zastavení nevolá.
4. Zavolá `IndexScope(appCtx).keepAllowed` nad `vec_index`.
5. Načíta `queryImages` v poradí `IndexOrder.NEWEST_FIRST`.
6. Zavolá `FamilyInbox.withoutSupplied(…, FamilyInbox.CLIP2)` (N8; časť `CLIP` sa ignoruje).
7. Pre každú fotku:
   1. `ServerYield.SHARED.pause(kľúč, { isRunning }) { … }`, kde kľúč je `TASK_CLIP` pre `Mode.CLIP`
      a `TASK_CLIP_UPGRADE` pre `Mode.UPGRADE`,
   2. `HeavySlot` (`K/helpers/HeavyGate.kt`),
   3. `UprightDecoder.decode(path, 512)`,
   4. `SiglipEncoder.imageFromBitmap`,
   5. `Fp16.encode`,
   6. `insert(VecEntity(…, MODEL_ID))`.
   Čas nad `SLOW_PHOTO_MS` zvýši `SearchMeta.SLOW_PHOTOS` (R18, len údaj).
8. Priebeh je kumulatívny: `done` = riadky `vec_index` ∩ povolené fotky,
   `total` = `IndexStatus.allowedPhotos(context).size`.
9. Na konci zavolá `SiglipSearch.invalidate()` a potom `SearchTransition.trySwitch(context)` – po kontrole (R41)
   len ak `isRunning` (po `stop()` nie).
   Po kontrole (R49, R52): v TRANSITION mimo nabíjania spracuje `Mode.CLIP` len fotky s `DATE_ADDED` od začiatku
   prechodu (`lastModified` súboru `visual.onnx`); staršie rieši `TASK_CLIP_UPGRADE` pri nabíjaní. Platí aj pre
   ručný beh mimo nabíjania. `clipCutoffSec(mode, state, charging, sinceMs, nowMs)`: nulový, záporný alebo budúci
   `sinceMs` = „teraz" (`nowMs`), teda mimo nabíjania sa nespracuje nič staršie.
   Po kontrole (R63): hranica sa počíta zo `s.state` zo začiatku behu, pred sťahovaním, a `s` sa po stiahnutí
   nečíta znova. Ručný beh, ktorý v NONE (so starým indexom, bez starého modelu textu) nový model práve stiahol,
   hranicu nepoužije, hoci stav je potom TRANSITION: spracuje celú knižnicu aj mimo nabíjania. Je to výslovná
   voľba používateľa; bez nej by hľadanie podľa predmetu do najbližšieho nabíjania nenašlo nič. Ďalšie behy
   v TRANSITION mimo nabíjania už hranicu používajú (R52). Statický test v `SearchIndexerRulesTest`.
10. Beží len jeden beh naraz, bez ohľadu na režim.

### A.12 Služba a pravidlá spracovania (H2-5)

- `IndexingService.TASK_CLIP_UPGRADE = "clipup"`.
- `ProcessingPolicy.Indexer.CLIP_UPGRADE`, pridaný na koniec enumu.
- `ProcessingPolicy.decide` dostane novú prvú vetvu: `indexerKind == CLIP_UPGRADE && profile == LIGHT → SKIP_PROFILE`.
  Potom `CLIP_UPGRADE` patrí do `CHARGING_ONLY`: automaticky len pri nabíjaní, ručne `RUN`.
  Tým platí:
  - `needsWatching(…, CLIP_UPGRADE) = true`,
  - `resumesOnBattery = false`,
  - `autoCovers(LIGHT, CLIP_UPGRADE) = false`.
- `IndexOrder.HEAVY = listOf("facev2", "faces", "reembed", "facemeta", "clip", "ocr", "clipup")`.
- `TASK_CLIP_UPGRADE` treba doplniť do všetkých zoznamov `IndexingService`:
  - `dispatch` → `runClipUpgrade(run, next)`,
  - `taskName` → `R.string.h2_task_upgrade`,
  - `kindOf` → `CLIP_UPGRADE`,
  - `AUTO_COVERED`,
  - `isTaskRunning`, `runningTasks`, `stopTask`,
  - `HEAVY_TASKS` (cez `IndexOrder`),
  - `PendingCounter.indexedPaths`.
- `runClip(run, next)` a `runClipMl(run, next)` ostanú pod týmito menami. Na začiatku sa rozhodne podľa
  `SearchRouting`, vetva `LEGACY` je dnešné telo bez zmeny. `IndexingFailRunTest` ich tak nájde ďalej.
- Nová `runClipUpgrade(run: Launch, next)` volá `fail(…, run)` s `run` ako posledným argumentom.
- Po kontrole (R65 so spresnením): počas návratu služba úlohy hľadania nespúšťa. V `runClip`, `runClipMl`,
  `runClipUpgrade` (a v každej ďalšej vstupnej funkcii služby pre úlohu hľadania z H2-5) je
  `if (SearchTransition.cancelling) { next(); return }` prvá vec vo vetve `if (SearchModelSpec.ENABLED)`, pred
  `SearchTransition.current`; bez hlásenia chyby a bez oznámenia. V `autoTasks` sa pri `cancelling` (tiež len pri
  `ENABLED`) celá časť hľadania preskočí: žiadna úloha hľadania, žiadne `ClipDatabase`, `ClipModels`,
  `ClipMlModels` (`legacyAuto` sa nevolá). Mimo vetvy `ENABLED` sa nič nepridáva. Statický test v
  `IndexTaskListsTest` (F.5). Úloha preskočená v okne návratu (sekundy) sa spustí pri ďalšom behu.
- Po kontrole piateho kola (R67): to isté platí pre `allTasks` – pri `ENABLED && cancelling` sa časť hľadania
  preskočí celá (žiadna úloha, žiadne `fail(TASK_CLIP, …)`, žiadne čítanie `ClipModels` ani siete). Bez toho by
  „Spracovať všetko" v okne návratu na mobilných dátach bez starého modelu zapísalo falošnú chybu.

### A.13 Rodina (H2-7)

- `FamilyModels.SIGLIP_MODEL_ID = SearchModelSpec.MODEL_ID`. `CLIP_MODEL_ID` ostáva `"clip-vit-b32-openai-512"`.
- Pribudne `data class ClipSpace(val modelId: String, val metaKey: String, val bytes: Int)`:
  - `FamilyModels.B32 = ClipSpace(CLIP_MODEL_ID, BundleApplier.KEY_CLIP_MODEL, 512 * 4)`,
  - `FamilyModels.SIGLIP = ClipSpace(SIGLIP_MODEL_ID, BundleApplier.KEY_CLIP_MODEL_V2, 768 * 2)`.
- `BundleApplier.KEY_CLIP_MODEL_V2 = "f4_clip_model_v2"`.
- `FamilyModels.spaceFor(s: SearchSnapshot): ClipSpace?` vracia:
  - `B32` pre OLD a TRANSITION,
  - `SIGLIP` pre NEW,
  - `null` pre NONE (neposiela sa ani neprijíma nič).
- `FamilyModels.canSendClip(space: ClipSpace, stored: String?) = stored == null || stored == space.modelId`.
  Starý podpis `canSendClip(stored)` sa odstráni. Volá ho len `BundleBuilder`.
- `TakePlan.clip2: Boolean = false` (nové pole, `BundleRules.kt`).
- `BundleRules.plan(…, localClipModel: String?, …)`: `null` znamená, že sa neprevezme nič.
  - `clip = id == B32 && model == localClipModel && !have.clip && !rotated`,
  - `clip2 = id == SIGLIP && model == localClipModel && !have.clip && !rotated`.
- `FamilyInbox.CLIP2 = "clip2"`. `partsOf`: `if (plan.clip2) add(CLIP2)`.
- JSON formát balíka sa nemení. Kľúč `"clip"` nesie `modelId` aj vektor (`PhotoBundleCodec`).

### A.14 Zmeny typov hľadania (H2-6)

- V `K/clip/DescriptionSearch.kt` pribudne `enum class VectorSpace { B32, SIGLIP2 }`.
  Je to nový enum, activities ho nepoznajú.
- `DescriptionStatus` dostane nové polia s predvolenou hodnotou:
  - `space: VectorSpace = VectorSpace.B32`,
  - `upgradeDone: Int = 0`, `upgradeTotal: Int = 0` (vyplnené len v TRANSITION; zobrazí ich H2-8).
- `DescriptionLogic.isIncomplete(indexed: Int, total: Int): Boolean` je dnešná súkromná `incompleteWorthTelling`
  so zmenenou viditeľnosťou a menom. Kritérium prepnutia (R7) je `!isIncomplete`.
- ~~`DescriptionLogic.dot` (súkromná, `minOf`) nahradí `VectorMath.dot`.~~ Po kontrole (R51 a): `DescriptionLogic.dot`,
  `rank` a `similarTo` sa nemenia; prísna kontrola dĺžky platí len pre nový index.
  Starý index ostáva 512 a 512.
- `DescribedPlan.ofSiglip(scores: List<Float>): DescribedPlan` (`K/clip/DescribedPlan.kt`):
  - isté = skóre ≥ 0,08, najviac 40,
  - ak je istých menej ako 20, doplní sa do 20 z ostatných,
  - dávka je 40.
  Číta `SearchModelSpec.THRESHOLDS`. Existujúce `of(scores, english)` sa nemení.
- `SmartSearch.splitForGrid`: pri `description.space == SIGLIP2` volá `DescribedPlan.ofSiglip`, inak dnešné `of`.
- `SmartSearch.CLIP_MIN_COS = 0.23f` ostáva. Používa ho len zdroj `LEGACY` (A.7).

### A.15 Texty jadra (`app/src/main/res/values/strings_h2.xml`)

Je to nový súbor. Existujúce `strings*.xml` sa nemenia. Texty musia prejsť `SlovakTextsTest`, ktorý číta
`values/strings_*.xml`: tykanie, bez slov „CLIP", „index", „indexovanie" a bez názvu modelu.
Jadro potrebuje len tieto texty:

| meno | text |
|---|---|
| `h2_task_upgrade` | Presnejšie hľadanie predmetov |
| `h2_err_no_source` | Súbory presnejšieho hľadania zatiaľ nie sú dostupné. |
| `h2_err_metered` | Presnejšie hľadanie sa na mobilných dátach bez potvrdenia nesťahuje. |
| `h2_err_space` | Na presnejšie hľadanie treba ešte %1$s voľného miesta. |
| `h2_err_download` | Súbory presnejšieho hľadania sa nepodarilo stiahnuť. |
| `h2_err_failed` | Presnejšie hľadanie sa na tomto telefóne nepodarilo spustiť. |

Ostatné texty z `navrh.md` 2.6 patria do H2-8.

---------------------------------------------------------------------------------------------------------------------
## B. Stavy

### B.1 Vstupy (presné definície)

| vstup | definícia | ako sa číta |
|---|---|---|
| A | `meta.active == MODEL_ID` | len ak `SearchIndexDatabase.existsOnDisk`; inak false |
| I | „starý index existuje" (N3): súbor `getDatabasePath("clip.db")` existuje a tabuľka `clip_index` má ≥ 1 riadok | pozri nižšie |
| Mo | `ClipModels.textualPresent(context)` (N4); po kontrole cez `LegacyClipIndex.textPresent` bez `mkdirs` (R43) | súbor |
| — | `ClipModels.bothPresent(context)` (pre smerovanie TASK_CLIP); po kontrole `LegacyClipIndex.bothPresent` (R43) | súbor |
| Mn | `SearchModels.filesReady`: 3 súbory v `clip2/` s presnou veľkosťou zo Spec | súbor |
| Mt | `SearchModels.textReady`: `textual.onnx` + `tokenizer.sgtk` s presnou veľkosťou | súbor |
| S | `meta.selfcheck_stamp == SearchModels.diskStamp` | meta |
| B | `meta.broken == SearchModelSpec.FINGERPRINT` | meta |

Ako sa číta I (`LegacyClipIndex.hasRows`):
- Ak súbor neexistuje, I je false. Nič sa nevytvorí.
- Ak je singleton `ClipDatabase` už otvorený, použije sa `ClipDao().count() > 0`.
- Inak sa DB otvorí len na čítanie: `SQLiteDatabase.openDatabase(path, null, OPEN_READONLY)` a
  `SELECT EXISTS(SELECT 1 FROM clip_index)`.
- Pri akejkoľvek chybe čítania platí I = true. Je to bezpečnejšie: nič sa nezmaže a starý index sa neopustí.

Čítanie WAL databázy len na čítanie vedľa Room je neoverené. Ak zlyhá, platí pravidlo „chyba = true".

### B.2 Funkcia stavu (`SearchTransition.decide`, pravidlá v tomto poradí)

0. `!ENABLED` → **OLD**, bez čítania vstupov. Po kontrole (R62 a): tú istú snímku vráti `current` aj počas návratu
   (`SearchTransition.cancelling`), bez čítania vstupov a bez uloženia do pamäte.
1. A → **NEW**.
2. I && Mn && !B → **TRANSITION**.
3. I → Mo ? **OLD** : **NONE**. Zahŕňa aj Mn s B (N4).
4. !I && Mn && !B → **NEW** („prázdne prepnutie": nič staré, čo by bolo treba chrániť; B.3).
5. Inak → **NONE**.

Príznak `broken` v `SearchSnapshot` = B && !A. V NEW sa BROKEN nikdy nenastaví ani nehlási (N6).

Zdroj hľadania (`SearchTransition.sourceOf`):

| stav | zdroj |
|---|---|
| OLD | LEGACY (`clip.db`, dnešný `ClipSearch`) |
| TRANSITION | Mo ? LEGACY : (Mt && S ? SIGLIP : MISSING) |
| NEW | Mt && S ? SIGLIP : MISSING |
| NONE | MISSING |

Pri MISSING vráti `ClipSearch.search` stav `MODEL_MISSING`. Notice `ModelMissing` → `SearchScreen.downloadClip`
→ `TASK_CLIP` ručne → smerovanie podľa C.

### B.3 Kritérium prepnutia a prepnutie (`switchVerdict`, `trySwitch`; N13 → H2-4)

`switchVerdict` vyhodnocuje v tomto poradí:
1. `!enabled` → `DISABLED`.
2. A → `ALREADY`.
3. B → `BROKEN`.
4. !Mn → `NOT_READY`.
5. !S → `WAIT_SELFCHECK`.
6. Ak I:
   - `DescriptionLogic.isIncomplete(indexed, total)` → `WAIT_COVERAGE` (R7, max(20, 1 %)),
   - `health == null`, alebo `!allFiniteUnit`, alebo `meanPairCos ≥ 0,90` → `UNHEALTHY` (N2b).
7. Inak → `SWITCH`.

Pri !I (prázdne prepnutie) sa pokrytie ani zdravie nevyžadujú.
`indexed` = riadky `vec_index` (MODEL_ID) ∩ `IndexStatus.allowedPhotos`. `total` = `allowedPhotos.size`.

`trySwitch` pri `SWITCH` urobí v jednej transakcii `SearchIndexDatabase.runInTransaction`:
1. `IndexScope(context).keepAllowed(dao.getIndexedPaths()) { dao.deletePaths(it) }` (N14),
2. `putMeta(ACTIVE = MODEL_ID)`,
3. `putMeta(SWITCHED_AT = now)`.

Potom `SearchTransition.invalidate()`, `SiglipSearch.invalidate()`, `ClipSearch.invalidate()` a `tidy()` na pozadí.
Pri `UNHEALTHY` sa zapíše `SELFCHECK_REPORT` s dôvodom. Neprepína sa a nič sa nemaže. Ďalší beh skúsi znova.
Diagnostika to ukáže (H2-8).

### B.4 BROKEN a chyby načítania

| udalosť | pred prepnutím (!A) | po prepnutí (A) |
|---|---|---|
| samokontrola zlyhá | `markBroken(reason)`: B + zmazať 3 súbory | záznam v meta, zmazať 3 súbory, ponuka stiahnuť znova (ručne) |
| výnimka pri vytvorení sessie (po kontrole: rieši H2-5 krok 6, R42) | overiť SHA-256 súboru: nesedí → zmazať ho (nie je to pokus); sedí → `countLoadFailure` | to isté, ale nikdy B |
| 2 pády za sebou (`LoadGuard`) | `markBroken` | len záznam + ponuka; po kontrole (R47) model sa nenačíta, kým sa nezmení pečiatka súborov |
| „Skúsiť znova" (H2-8) | `clearBroken` + ručné stiahnutie | ručné stiahnutie |

Výnimka: `reason = "golden_mismatch"` (SHA modelov v `selfcheck.bin` ≠ `SearchModelSpec`) alebo nečitateľný
`selfcheck.bin` je chyba zostavenia appky, nie súborov. Vtedy sa nič nemaže ani neoznačí BROKEN, len sa zapíše
`SELFCHECK_REPORT` a S ostane false. Po kontrole (R38, R50) to platí pre každé `golden_mismatch` (`detail`
`bin_unreadable`, `model_sha`, `asset_sha`, `asset_decode`); ostatné dôvody (`shape`, `ids`, `image_cos`, `jpeg_cos`,
`text_cos`) vedú k riadku „samokontrola zlyhá". Po kontrole (R55): aj `shape` – výnimku má len nedekódovaný obrázok
samokontroly (`asset_decode`). Opätovné stiahnutie je len ručné, slučka sťahovania preto nevznikne.

Opätovné stiahnutie ide vždy cez `SearchModels.decide`: ručne, sieť, miesto (N5). Automaticky nikdy (R4).
`markBroken` pred prepnutím zastaví `SearchIndexer`, zavolá `SiglipSearch.release()` a potom zmaže súbory.
Čiastočný `search.db` ostáva, vektory sú platné.

### B.5 Kontrola zdravia indexu (N2b) – zmerané

Na `runtime/out/v120_phone.npz` (3 161 vektorov obrazu w4, ORT 1.20) je priemerný kosínus 200 náhodných dvojíc:

| množina | priemer | najvyšší |
|---|---|---|
| všetky 3 161 | 0,5053 (p99 0,5170) | 0,5213 |
| Caltech | 0,5065 | 0,5247 |
| COCO100 | 0,5463 | 0,5622 |
| 200 najpodobnejších k jednej fotke | 0,6340 | 0,6486 |

Hranica je 0,90. Je to vysoko nad všetkými meraniami, preto zachytí len hrubé chyby: rovnaké vektory, konštantný obraz,
rozbité poradie kanálov s rovnakým výsledkom. Hranica je z dátových sád, nie z fotiek z telefónu
(neoverené na telefóne).
`VectorStore.health` používa pevné `seed` a pri `count < 2` vráti `meanPairCos = 0`.

### B.6 Návrat (`SearchTransition.cancel`)

`canCancel` platí:
- v TRANSITION,
- v NEW, ak platí I && Mo && !`legacyReleased` (počas 7 dní po prepnutí, R6).

Postup `cancel` (po kontrole R41, R54 – výsledok `CancelResult`; `!ENABLED` → `DISABLED`, `!canCancel` →
`NOT_ALLOWED`):
0. Po kontrole (R58): `SearchTransition.cancelling = true` a `invalidate()` hneď na začiatku `cancelNow`;
   `cancelling = false` vo `finally`. Nový beh `SearchIndexer` z reťaze služby vtedy skončí cez `onDone(0)` bez
   čítania a zápisu, takže `search.db` po návrate nevznikne znova. Po kontrole (R62): počas príznaku `current`
   vráti snímku ako pri vypnutí bez čítania (B.2 pravidlo 0) a `SearchIndexDatabase.getInstance` sa lieči sama
   (A.6). Po kontrole (R64): lieči sa len otvorená inštancia (`uložená.isOpen && !súbor.exists()`); čerstvá, ešte
   neotvorená inštancia sa vracia bez zmeny. Druhé `closeAndForget` v `cancelNow` sa nepridáva. Zvyškové riziko
   (prázdna `search.db` po čítaní, ktoré prešlo kontrolou tesne pred začiatkom návratu) je známe a prijaté (A.8).
   Po kontrole (R65): počas príznaku služba úlohy hľadania nespúšťa (`runClip`, `runClipMl`, `runClipUpgrade`,
   časť hľadania v `autoTasks`; A.12), takže v okne návratu sa nezačne stará cesta ani sťahovanie starého modelu.
1. `SearchIndexer.stop()` a `awaitIdle(10 s)` **mimo zámku**. Vypršané čakanie → `TRY_AGAIN`, nič sa nemaže.
   Pod zámkom `trySwitch` sa stav prečíta znova: medzitým prepnuté → `ALREADY_SWITCHED`, nič sa nemaže;
   `!canCancel` → `NOT_ALLOWED`. Ďalšie kroky sú pod zámkom. Indexer po `stop()` `trySwitch` nevolá.
2. `SiglipSearch.release()`.
3. `SearchIndexDatabase.closeAndForget()`.
4. `deleteDatabase("search.db")`.
5. `SearchModels.deleteAll()` a zmazať adresár `clip2/`.
6. `SearchTransition.invalidate()`, `ClipSearch.invalidate()`. Výsledok `DONE`.

Výsledný stav je podľa B.2 pravidlo 3: Mo ? OLD : NONE.
Ak chýba starý model obrazu (zmazaný vo fáze 1), stiahne ho bežný automatický beh na Wi-Fi podľa dnešného
`ClipModelPolicy.autoClip` (N4: „pri potrebe a cez bežné kontroly").

---------------------------------------------------------------------------------------------------------------------
## C. Stav × úloha a ponuka (N1, R19, R22, R23)

Skratky: `auto` = automatický beh (`TASK_AUTO`), `ručne` = jedna úloha cez `IndexingService.start`,
`všetko` = `TASK_ALL` („Spracovať všetko"). „dnes" = presne kód `fc9e04859`; po kontrole platí strom `6cde62900`
(E2a: `manualClip`, `withoutObjects`, R40).

Skratky v bunkách:
- `L` = LEGACY (dnešné telo, `ClipIndexer` do `clip.db`),
- `NI` = NEW_INDEX (`SearchIndexer` do `search.db` bez sťahovania),
- `DN` = DOWNLOAD_NEW (`SearchIndexer` so sťahovaním, len ručne a !B),
- `DR` = DOWNLOAD_THEN_RECALC (len ručne a !B),
- `R` = RECALC, `S` = SKIP (`next()` bez chyby).

| úloha / miesto | OLD | TRANSITION | NEW | NONE |
|---|---|---|---|---|
| `TASK_CLIP` auto (`autoTasks`) | dnes (`autoClip`) | áno, bez sťahovania; mimo nabíjania len fotky od začiatku prechodu (R49, R52: aj ručne; čas súboru 0 alebo v budúcnosti = „teraz") | áno, ak Mn a !`offerRedownload` (R47) | nie |
| `TASK_CLIP` beh (`clipRoute`) | `L` (sťahuje B/32) | `legacyBoth` ? `L` : `NI` | `offerRedownload` ? `S` : Mn ? `NI` : ručne ? `DN` : `S` | ručne ? `DN` : `S` |
| `TASK_CLIP_ML` auto | dnes (`autoRestoreMl`) | nie | nie | nie |
| `TASK_CLIP_ML` beh (`mlAllowed`) | dnes | `S` | `S` | `S` |
| `TASK_CLIP_UPGRADE` auto | nie | áno (nabíjanie; LIGHT = `S`) | nie | nie |
| `TASK_CLIP_UPGRADE` beh (`upgradeRoute`) | ručne ? `DR` : `S` | `R` | `S` | ručne ? `DR` : `S` |
| `TASK_ALL` (`allClipTasks`) | dnes = `manualClip` (R19, R40) | `TASK_CLIP` + `CLIP_UPGRADE` | `TASK_CLIP`, ak Mn a !`offerRedownload` | nič |
| `TASK_ALL` v LIGHT | dnes (bez CLIP) | bez CLIP | bez CLIP | bez CLIP |
| `TASK_ALL` s `withoutObjects` (E2a, R40) | dnes (bez CLIP, bez chyby) | bez CLIP a prepočtu, nič nesťahuje | bez CLIP | bez CLIP |
| položka „clip" (`IndexStatus`) | dnes | podľa zdroja (\*) | podľa zdroja (\*) | 0 + `modelMissing` |
| `running` položky „clip" | `ClipIndexer` | `ClipIndexer` ∨ `SearchIndexer` | `SearchIndexer` | false |
| hľadanie (`ClipSearch.search`) | dnes | `sourceOf` | `sourceOf` (pri `offerRedownload` `MISSING`, R47) | `MODEL_MISSING` |
| „Nájsť podobné" (`SimilarPhotos`) | dnes | `L` ? dnes : `SiglipSearch` | `SiglipSearch` | nedostupné |
| `ModelMissing` → `downloadClip` | sťahuje B/32 (dnes) | nesťahuje nič | sťahuje nový | sťahuje nový (R22) |
| ponuka nového modelu (H2-8, R20) | áno | nie | pri chybe / chýbajúcom | áno (R22) |
| denné upratanie `clip_index` | dnes | áno | nie | nie |
| denné upratanie `vec_index` | nie | áno | áno | ak `search.db` je |
| rodina (`spaceFor`) | B/32 | B/32 (nové sa neposielajú) | SIGLIP | nič |
| `tidy()` | nič | nič | fázy 1 a 2 (D) | ak A: fázy |

`TASK_ALL` nikdy nesťahuje nový model a v TRANSITION, NEW ani NONE nezapisuje `fail(a3_clip_metered_skipped)`.

(\*) Položka „clip" podľa zdroja (`sourceOf`):
- LEGACY → počet `clip.db`, `modelMissing = false`,
- SIGLIP → počet `search.db` (MODEL_ID), `modelMissing = false`,
- MISSING → 0, `modelMissing = true`.

Pravidlá k tabuľke:
- **N1.** V NEW a NONE sa `ClipModels.ensure` ani `ClipMlModels.download` nevolajú nikdy.
  Obnovený kľúč `clip_ml = true` sa v NEW a NONE ignoruje.
- **R23.** `TASK_CLIP` v NEW beží s dnešným pravidlom `Indexer.CLIP`. Prepočet celej knižnice
  (`CLIP_UPGRADE`) je viazaný na nabíjanie.
- **TRANSITION.** Pri `legacyBoth` `TASK_CLIP` neplní `search.db`. Nové fotky sa tam dostanú cez `CLIP_UPGRADE`.
  Ak starý obraz chýba, `TASK_CLIP` plní priamo `search.db`. Nové fotky sú potom nájditeľné až po prepnutí
  alebo cez SIGLIP pri !Mo (decisions_needed b). Po kontrole (R49): mimo nabíjania len fotky pridané po začiatku
  prechodu; celú knižnicu prepočíta `CLIP_UPGRADE` pri nabíjaní. Po kontrole (R52): hranica je `lastModified`
  súboru `visual.onnx`, čas fotky `DATE_ADDED`; nulový, záporný alebo budúci čas súboru = „teraz". Platí aj pre
  ručný beh mimo nabíjania (zvyšok ostáva na nabíjanie; H2-8 to povie pravdivo, G.2). Stav pre hranicu je snímka
  zo začiatku behu (R63): ručné stiahnutie v NONE (I, !Mo) hranicu nepoužije, hoci stav je potom TRANSITION, a
  spracuje celú knižnicu aj mimo nabíjania (A.11 bod 9).
- **`PendingCounter.indexedPaths`.** Pre `TASK_CLIP` podľa `SearchRouting.pendingSource`: LEGACY → `clip.db`,
  SIGLIP → `search.db`, MISSING → `null`. Pre `TASK_CLIP_UPGRADE` vždy `search.db`.
- **Ručný štart obchádza pravidlá spracovania.** Jedna úloha cez `IndexingService.start` dnes obchádza
  `applyPolicy` (vetva `else` v `onStartCommand`), takže aj Ľahký profil. Jadro to nemení.
  Rieši H2-8 cez `IndexStartFlow` (decisions_needed i).
- **`ENABLED = false`.** Všetko je OLD, teda stĺpec „dnes".
- **Návrat (R65, R67).** Počas `cancelNow` vráti `current` snímku ako pri vypnutí (stĺpec „dnes"), ale služba
  úlohy hľadania nespúšťa: `TASK_CLIP`, `TASK_CLIP_ML` aj `TASK_CLIP_UPGRADE` → `S` a `autoTasks` ani `allTasks`
  ich nezaradia (A.12). Pravidlo N1 tak platí aj v okne návratu. Pri vypnutom prepínači sa nemení nič.

---------------------------------------------------------------------------------------------------------------------
## D. Životný cyklus súborov a databáz

| čo | vznikne | zmaže sa |
|---|---|---|
| `filesDir/clip2/` 3 súbory modelu | `SearchModels.ensure` (len ručne) | `markBroken`; zlá SHA; B.4 v NEW; `cancel` |
| `filesDir/clip2/*.part` | `ensure` | zlá SHA; `deleteAll` |
| `filesDir/clip2/.loading_*` | `LoadGuard.guard` | po úspechu; `deleteAll` |
| `cacheDir/clip2-selfcheck/*.jpg` | `SelfCheck.run` (R28) | `finally` v `SelfCheck.run`; zvyšky na začiatku ďalšej |
| `search.db` (+wal, shm) | prvý zápis: `ensure`, `SelfCheck`, `SearchIndexer`, `BundleApplier` (NEW) | `cancel` |
| `clip.db` | dnes (`ClipIndexer`, OLD/TRANSITION) | fáza 2 |
| `filesDir/clip/visual.onnx` | dnes | fáza 1 |
| `filesDir/clip_ml/*` | dnes | fáza 1 |
| `filesDir/clip/textual.onnx` | dnes | fáza 2 |
| `filesDir/clip_upright_todo.txt`, prefs `clip_upright_*`, `clip_ml` | dnes | fáza 2 |

**Fáza 1** (`LegacyCleanup.plan`, hneď po prepnutí; A && !`PHASE1_DONE`; ≈ 890 MB, R6):
1. `ClipIndexer.stop()`, `ClipMlModels.stop()`, potom `awaitIdle(10 s)` na oboch. Pri vypršaní sa fáza preskočí
   a skúsi pri ďalšom `tidy`.
2. `ClipSearch.releaseMl()`.
3. Zmazať `clip_ml/*` a `clip/visual.onnx`.
4. `putMeta(PHASE1_DONE = "1")`.

**Fáza 2** (A && (now − `switchedAt` ≥ `LEGACY_KEEP_MS` alebo `releaseLegacyNow`); ≈ 295 MB):
1. Zastaviť a počkať ako vo fáze 1.
2. `ClipSearch.release()`, `ClipDatabase.closeAndForget()` (N3: zastaviť → zavrieť → zmazať).
3. `deleteDatabase("clip.db")`.
4. Zmazať `clip/textual.onnx` a `clip_upright_todo.txt`.
5. Odstrániť kľúče `clip_upright_version`, `clip_upright_since`, `clip_upright_selected` a `clip_ml` z `galeria_faces`.
6. `putMeta(LEGACY_RELEASED = "1")`.

Ďalšie pravidlá upratania:
- Ak v NEW po fáze 2 znova vznikne prázdna `clip.db` (H2-8 dlh, `SettingsActivity`), `tidy` ju zmaže.
- `tidy` sa volá:
  - po `trySwitch`,
  - na začiatku `TASK_AUTO` v službe (na pozadí, len pri `ENABLED`),
  - z `releaseLegacyNow`.
- Každý krok je idempotentný. Chýbajúci súbor nie je chyba.
- Plán mazania je čistá funkcia. Každá cesta prejde `LegacyCleanup.isSafe`. Nikdy nezasiahne:
  - koreň `filesDir` (Kôš),
  - `DbFiles.PROTECTED` (`people`, `extras`, `family`, `faces`),
  - `clip2/`,
  - `search.db`.
- `RecycleBinRules.APP_DATA` dostane `"clip2"` (H2-4). Pri vypnutí to nič nemení, lebo adresár nevznikne.
- Záloha Androidu (`backup_rules.xml`, `data_extraction_rules.xml`) sa nemení. `search.db` a `clip2/` sa nezálohujú.
  Po obnove sa stav odvodí znova: bez `clip.db` a bez modelov je to NONE.

---------------------------------------------------------------------------------------------------------------------
## E. Rodina (R12, N7, N8)

Odoslanie (`BundleBuilder`):
1. `space = FamilyModels.spaceFor(SearchTransition.current(app))`. Pri `null` sa `clip` neposiela.
2. `clipSendable = canSendClip(space, meta[space.metaKey])`.
3. Vektor sa berie takto:
   - B32 z `LegacyClipIndex.dbOrNull(app)?.ClipDao()?.getByPath(path)`, len pri dĺžke 512 × 4,
   - SIGLIP z `SearchIndexDatabase.dao().getByPath(path)`, len pri `modelId == MODEL_ID` a dĺžke 1 536.
4. `BundleClip(space.modelId, b64)`.
5. V TRANSITION je `space = B32`, takže nové vektory sa neposielajú (R12).

Prijatie (`BundleApplier.planFor` a `writeClip`):
- `localClipModel = spaceFor(state)?.modelId`. `BundleRules.plan` vyrobí `clip` alebo `clip2`.
- Dĺžka sa kontroluje podľa priestoru:
  - B32 je 2 048 B a zapíše sa do `clip.db` cez `LegacyClipIndex.dbOrNull`,
  - SIGLIP je 1 536 B, každá zložka musí byť konečná a |norma − 1| ≤ 0,02. Zapíše sa do `search.db` s `MODEL_ID`.
- `mergeClipModel` sa zapíše do `space.metaKey` (`f4_clip_model` alebo `f4_clip_model_v2`).
- `localResults.clip` sa číta z aktívneho priestoru.
- `FamilyInbox.partsOf`: `clip` → `CLIP`, `clip2` → `CLIP2`.
  `ClipIndexer` ďalej preskakuje `CLIP`, `SearchIndexer` len `CLIP2` (N8).

Pasca `canSendClip`: meta `f4_clip_model` môže byť `clip-vit-b32-openai-512` alebo `mixed`.
V NEW sa číta `f4_clip_model_v2`, ktorý je `null`, takže odoslanie SIGLIP ide.

Pri `ENABLED = false` je `space` vždy B32. Správanie je bajt po bajte ako 0.68 (test).
Spec `docs/specs/2026-10-19-rodinne-prepojenie-navrh.md` dostane odsek o dvoch id. Je to dokument, nie kód.

---------------------------------------------------------------------------------------------------------------------
## F. Kroky

Spoločné pravidlá pre každý krok:
- **Kompilácia.** Po kroku platí `./gradlew :app:compileDebugKotlin :app:testDebugUnitTest`.
- **Zakázané súbory.** Nesmie sa dotknúť:
  - `K/activities/*`, `K/adapters/DirectoryAdapter*`, `res/layout`, `res/menu`,
  - existujúcich `strings*.xml`,
  - `K/helpers/IndexStartFlow*`, `K/helpers/DeletePolicy*`,
  - `T/ui/*`, `FunctionMap`, `NavigationMap`,
  - Room entít a verzií `people.db`, `faces.db`, `extras.db`, `family.db`.
- **Vypnuté = 0.68.** Pri `ENABLED = false` sa správanie nemení.
- **Test, ktorý zlyhá pri rozbitej funkcii.** Každý test v tabuľke má napísané, čo by ho zhodilo (N9).
  Test, ktorý by prešiel aj s prázdnou implementáciou, sa nepočíta.
- **Brána línie (N9a, N10, R29).** Beží vždy s `SIGLIP2_REQUIRE=1`, `SIGLIP2_MODEL_DIR` a `SIGLIP2_TOK_DIR`.
  Pre túto prácu oba priečinky ukazujú na `H/models`.
  - Testy nad skutočnými súbormi čítajú premenné cez jedného pomocníka `T/clip2/H2Files.kt`.
    Bez `SIGLIP2_REQUIRE` sa pri chýbajúcom súbore preskočia (`assumeTrue`).
    S `SIGLIP2_REQUIRE=1` chýbajúci súbor alebo zlá SHA-256 znamená zlyhanie, nie preskočenie.
  - Ak súbor existuje, ale SHA nesedí, test zlyhá vždy.
  - V `app/build.gradle.kts` sú všetky tri premenné vstupmi testovacej úlohy
    (`inputs.property(…, providers.environmentVariable(…))`).
    Programátor ručne overí, že beh bez premenných a hneď po ňom beh s premennými nie je „UP-TO-DATE",
    a zapíše to do `verification`.
  - Brána navyše kontroluje XML výsledky: `SiglipTokenizerTest` a `SiglipEncoderIntegrationTest` majú `skipped = 0`.
  - Zostavenie vydania a cudzí stroj bežia bez premenných. Tieto testy sa preskočia a zostavenie prejde.

### F.1 H2-1 Čisté jadro (beh A)

- **Rozsah:**
  - `SearchModelSpec` (A.2),
  - `Fp16`, `ImagePrep`, `VectorMath` (A.3),
  - `SiglipTokenizer` z prototypu s R10 a R11,
  - zlaté dáta z `H/golden/` do `TR/clip2/` (R27):
    - `tokenizer_golden.json.gz` (v2, 9 582 reťazcov, formát `H/golden/README.md` kap. 4),
    - `imageprep/selfcheck_{a,b}_upright.png` a `selfcheck_{a,b}_224.png`,
  - `tools/siglip2/` = obsah `H/tools/` + `H/golden/README.md`, `image_sensitivity.json`, `SHA256SUMS.txt`,
    `tools/siglip2/make/` = `H/tools/make/` (R30, bez váh; `LICENSE`/`NOTICE` až v H2-0),
  - `.gitignore` poistí, že sa `*.onnx`, `*.sgtk` a `tools/siglip2/models/` nikdy necommitnú (R27),
  - premenné R29 ako vstupy testovacej úlohy v `app/build.gradle.kts`, pomocník `T/clip2/H2Files.kt`.
- **Kontrola súkromia (R27).** Pred commitom zlatej sady programátor overí, že reťazce neobsahujú mená skutočných
  ľudí ani nič osobné (repozitár je verejný). Nájdený reťazec zo sady vyhodí a napíše to do správy.
  Vyhodenie riadku nevyžaduje pregenerovanie ostatných.
- **Nové súbory:** `K/clip2/{SearchModelSpec,Fp16,ImagePrep,SiglipTokenizer,VectorMath}.kt`,
  `T/clip2/{SearchModelSpecTest,Fp16Test,ImagePrepTest,SiglipTokenizerTest,VectorMathTest,H2Files}.kt`,
  `TR/clip2/*`, `tools/siglip2/**`.
- **Menené súbory:** `app/build.gradle.kts` (len vstupy testovacej úlohy), `.gitignore`.
- **Nesmie sa dotknúť:** `K/clip/*` (okrem čítania), služby, rodiny.
- **Testy (a čo ich zhodí):**
  - `SiglipTokenizerTest.unicode*`: bežia vždy, bez súboru.
    `pyLower` (koncová sigma, İ), 32 znakov `punctuation`, 29 bielych znakov, `_` → medzera (R11).
    Zhodí ich vynechaná úprava alebo zlé poradie.
    Prototyp `edgeCases` čaká správanie v1 (`pes_na_pláži` → `pesnapláži`, dlhý text bez `<eos>`). Prepíše sa na v2.
  - `SiglipTokenizerTest.goldenV2CanonOnly`: beží vždy, bez súboru. Pre všetkých 9 582 riadkov `canonicalize(text)`
    = stĺpec `canon`. Ak riadok má NFC podobu, platí aj `canonicalize(NFC(text))` = `canon_nfc`.
    Zhodí ho chyba kanonizácie aj bez súboru tokenizéra.
  - `SiglipTokenizerTest.goldenAgainstSgtk` (súbor cez `SIGLIP2_TOK_DIR`):
    - najprv overí SHA-256 `d04589ed…` súboru,
    - pre všetky riadky porovná `encode(text)` s `input_nfc`, ak existuje, inak s `input` (cesta appky robí NFC),
    - porovnáva čísla modelu priamo zo zlatej sady (nezávislý zdroj, N9b), nie späť cez zoznam id,
    - zhodí ho zlá mapa id. So `siglip2_tok_mid.bin` je 28 606 nezhôd (`H/golden/README.md` kap. 4).
  - `SiglipTokenizerTest.longQueryEos`: riadky kategórie `hranica_64` a 200-znakový dopyt.
    Dĺžka je 64, `out[63] == 1`, žiadny `0` pred indexom 63. Zhodí ho dnešné orezanie z prototypu.
  - `ImagePrepTest`:
    - vstup `*_upright.png` ako `IntArray` ARGB (čítanie PNG cez `javax.imageio` len v teste),
    - výstup `resizeBicubic` porovnaný s `*_224.png`, každý bajt ±1. Java vzor `SelfCheckJvm.resizeBicubic`
      dáva 0 rozdielov.
    - Zhodí ho bilineárne zmenšenie aj zámena R a B.
    - `toTensor` = (x/255−0,5)/0,5 v poradí CHW (kontrola troch pixelov a kanálov).
  - `Fp16Test`: ±0, subnormálne, max, Inf a NaN; spätný prevod náhodných čísel v [−1, 1] s chybou ≤ 2,5e-4;
    poradie bajtov LE.
  - `VectorMathTest.dotMismatch`: 512 vs 768 → `IllegalArgumentException`.
    Zhodí ho kópia dnešného `dot` po `minOf`.
  - `SearchModelSpecTest`:
    - súčet troch veľkostí = 284 632 839,
    - súčet častí textu = veľkosť textu,
    - SHA má 64 hex znakov,
    - prahy 0,05 / 0,08 / 20 / 40,
    - `ENABLED == false` (strážca do H2-8, H2-8 ho odstráni).
- **Riziká:**
  - JDK 17 v CI pozná staršie Unicode ako Python. Prototyp to rieši (tokenizer §6).
  - Bikubické zmenšenie v Kotline je pomalšie ako Skia (nemerané na telefóne).
- **Pre H2-8 ostáva:** pole hľadania najviac 150 znakov (R10c).

### F.2 H2-2 Enkodér, samokontrola, ochrana pred pádom (beh A)

- **Rozsah:**
  - `SiglipEncoder`, `SelfCheck`, `LoadGuard` (A.4),
  - assety `A/clip2/{selfcheck.bin, selfcheck_a.jpg, selfcheck_b.jpg}` (z `H/golden/`, spolu ~46 kB v APK),
  - `TR/clip2/selfcheck_v2.json` (úplná referencia, float32),
  - `testImplementation("com.microsoft.onnxruntime:onnxruntime:1.20.0")` v `app/build.gradle.kts` (N10, len testy),
  - R26: čistý test `UprightDecoder` na JVM pre všetkých 8 hodnôt EXIF orientácie aj neznámu hodnotu.
    Mapovanie orientácie → (uhol, zrkadlenie) je dnes priamo v `UprightDecoder.decode` (`when (orientation)`).
    Smie sa vytiahnuť do čistej funkcie `UprightDecoder.transformFor(orientation: Int): Pair<Int, Boolean>`
    **bez zmeny správania**, lebo `UprightDecoder` používajú aj tváre.
    Očakávané hodnoty podľa dnešného kódu:
    - 1 a 0 → bez zmeny,
    - 2 → zrkadlenie,
    - 3 → 180°,
    - 4 → zrkadlenie + 180°,
    - 5 → zrkadlenie + 270°,
    - 6 → 90°,
    - 7 → zrkadlenie + 90°,
    - 8 → 270°,
    - neznáma hodnota → (0, false).
    Ak by vytiahnutie nebolo triviálne, test sa napíše nad tým, čo sa dá, a zvyšok ide do `not_verified`.
- **Nové súbory:** `K/clip2/{SiglipEncoder,SelfCheck,LoadGuard}.kt`, `A/clip2/*`, `TR/clip2/selfcheck_v2.json`,
  `T/clip2/{SelfCheckTest,LoadGuardTest,SiglipEncoderIntegrationTest}.kt`, `T/faces/UprightTransformTest.kt`.
  Po kontrole (R33, R45): aj `K/clip2/SearchIndexDatabase.kt`, `app/schemas/org.fossify.gallery.clip2.
  SearchIndexDatabase/1.json`, `T/clip2/{SiglipEncoderTest,H2StaticTest,SearchIndexAccessTest}.kt`.
  Po kontrole (R62 b, R64): `SearchIndexDatabase.getInstance` lieči len otvorenú inštanciu (A.6); Room test pridá
  H2-4.
- **Menené súbory:** `app/build.gradle.kts` (jeden riadok `testImplementation`), `K/faces/UprightDecoder.kt`
  (len vytiahnutie čistej funkcie, R26).
- **Nesmie sa dotknúť:** `K/clip/OrtOptions.kt` (len použiť), `ClipEncoder`, služby, správanie `UprightDecoder`.
- **Testy:**
  - `SelfCheckTest`:
    - `readGolden(selfcheck.bin)`: 3 obrazy, 7 textov, id podľa `H/golden/README.md` kap. 3,
      vektory proti `selfcheck_v2.json` s kos ≥ 0,99999997 (strata fp16),
    - zmenený 1 bajt za posunom 32 → `null` (CRC32), skrátený súbor → `null`, nikdy výnimka,
    - SHA-256 modelov v hlavičke = `SearchModelSpec`. Zhodí ho nová verzia modelu bez nových zlatých dát,
    - `syntheticImage` = tenzor z `SelfCheckJvm` (prvých 50 hodnôt a súčet, ±1e-6). Zhodí ho zámena x a y
      alebo c+1 → c,
    - `compare` s vektorom posunutým na kos 0,998 → `ok = false`,
    - `compare` so zlým id na jednej pozícii → `ok = false`,
    - `compare` s JPEG kos 0,985 → `ok = false`,
    - `compare` vráti aj namerané hodnoty, nielen `ok` (R25).
  - `UprightTransformTest` (R26): 9 riadkov vyššie. Zhodí ho výmena 5 a 7 (chyba opravená v E1).
  - `LoadGuardTest` (čisté `decide` + súbory v dočasnom adresári):
    - 1 pád + úspech + 1 pád ≠ BROKEN,
    - 2 pády za sebou = BROKEN,
    - po prepnutí nikdy BROKEN, len `offerRedownload`,
    - `countsAsCrash(USER_REQUESTED) = false`, `countsAsCrash(null) = true`,
    - značka s tým istým pid sa nepočíta.
  - `SiglipEncoderIntegrationTest` (súbory cez `SIGLIP2_MODEL_DIR` a `SIGLIP2_TOK_DIR`, v bráne povinný).
    Vzor je `H/tools/jvm/SelfCheckJvm.java` a výpis `H/overenie/jvm_selfcheck.txt`:
    - syntetický obraz kos ≥ 0,999 (namerané 0,999999975),
    - 4 dopyty: id presne a kos ≥ 0,999,
    - 3 dopyty ICU: id presne,
    - JPEG cez `*_upright.png` → `ImagePrep` → model kos ≥ 0,99. Obíde `UprightDecoder`, čo test výslovne povie,
    - session s neexistujúcim menom výstupu → výnimka s menom súboru (kontrola mien).
  - Po kontrole (R59): `SiglipEncoderTest` – zachytená `LoadFailure` nie je `IllegalStateException`
    ani `RuntimeException`.
- **Riziká:**
  - Duplicitné triedy `ai.onnxruntime.*` z AAR (`classes.jar`) a desktopového JAR v testovom classpath.
    `H/` to overil len samostatným `javac`/`java` s `classes.jar` prvým na classpath (neoverené v Gradle).
    Ak sa to nedá spoľahlivo, programátor to zdôvodní a test bude skript mimo Gradle (N10).
  - JPEG cez `UprightDecoder` (BitmapFactory, DCT zmenšenie) sa na JVM neoverí.
  - `UprightDecoder.decode` pri výnimke v `createBitmap` ticho vráti neotočenú bitmapu.
    Samokontrola to pri `selfcheck_b.jpg` zachytí (kos 0,953 < 0,99), pri indexovaní nie. Ide o dnešné správanie.
- **Pre H2-8 ostáva:** zobrazenie `SELFCHECK_REPORT` v Diagnostike hľadania.

### F.3 H2-3 Sťahovanie (beh A)

- **Rozsah:** `SearchModels` (A.5), Range v `ModelDownload` len pri `resume = true`, `NetworkInfo`,
  texty `h2_err_*` v `strings_h2.xml`.
- **Nové súbory:** `K/clip2/SearchModels.kt`, `K/helpers/NetworkInfo.kt`, `res/values/strings_h2.xml`,
  `T/clip2/SearchModelsTest.kt`, `T/clip/ModelDownloadResumeTest.kt`.
- **Menené súbory:** `K/clip/ModelDownload.kt` (nový parameter s predvolenou hodnotou),
  `K/clip/ClipModels.kt` (`isMeteredNetwork` deleguje).
- **Nesmie sa dotknúť:** `ClipModels.ensure`, `ClipMlModels`, `FamilySyncJob`.
- **Testy:**
  - `SearchModelsTest.decide`:
    - auto → `NOT_AUTO` pri každej kombinácii ostatných vstupov (R4),
    - ručne + metered bez povolenia → `DEFER_METERED` (N5),
    - voľné = chýbajúce + 300 MB − 1 → `NO_SPACE` a +0 → `RUN` (R17),
    - `broken` → `BROKEN`,
    - prázdne `SOURCES` → `NO_SOURCE`.
  - `ModelDownloadResumeTest`:
    - `resumeHeader(0) == null`, `resumeHeader(100) == "bytes=100-"`,
    - `acceptResume(206, "bytes 100-999/1000", 100)` = true,
    - `(206, "bytes 0-…", 100)` = false,
    - `(200, …)` = false.
    - Statický test: `ClipModels` a `ClipMlModels` volajú `fetch` bez `resume = true`. Zhodí ho zmena starých
      volaní (N7, R21).
  - `ModelChecksumTest` rozšíriť o overenie častí.
- **Riziká:** do H2-0 nie je zdroj. `ensure` vráti `NO_SOURCE` a celé sťahovanie sa overí až v H2-0.
- **Pre H2-8 ostáva:** otázka na mobilné dáta s veľkosťou 285 MB (`IndexStartFlow`, druh „chýba len model").

### F.4 H2-4 Nový index a stav (beh A)

- **Rozsah:**
  - `SearchIndexDatabase` + DAO + schéma (A.6) – po kontrole ich zakladá H2-2 (R33), H2-4 ich len overí (R34),
  - `VectorStore`,
  - čisté jadro `SearchTransition`: `decide`, `sourceOf`, `switchVerdict`, `canCancel` (N13),
  - I/O časť: `readInputs`, `current`, `state`, `invalidate`, `trySwitch`, `markBroken`, `clearBroken`,
  - po kontrole (R62): pole `cancelling` a čistá `earlySnapshot` (kontrola v `current`), overenie liečenia
    `SearchIndexDatabase.getInstance` z H2-2 (R64: len otvorená inštancia),
  - `LegacyClipIndex.hasRows`,
  - `ClipDatabase.closeAndForget`,
  - `vec_index` v `IndexStatus.cleanupIndexes` (len pri `ENABLED && existsOnDisk`),
  - `RecycleBinRules.APP_DATA += "clip2"`.
- **Nové súbory:** `K/clip2/{VectorStore,SearchTransition}.kt`, `K/clip2/LegacyClipIndex.kt`
  (`hasRows`, po kontrole aj `textPresent`, `bothPresent`), `T/clip2/SearchIndexRoomTest.kt` (R39/R44: prípadne
  `T/ui/H2SearchIndexRoomTest.kt`),
  `T/clip2/{VectorStoreTest,SearchTransitionTest}.kt`, po kontrole (R62, R44) `T/ui/H2SearchIndexHealRoomTest.kt`.
- **Menené súbory:** `K/clip/ClipDatabase.kt`, `K/helpers/IndexStatus.kt` (len `cleanupIndexes`),
  `K/helpers/RecycleBinRules.kt`, `T/helpers/RecycleBinRulesTest.kt`.
- **Nesmie sa dotknúť:** služby, hľadania (`ClipSearch`, `SmartSearch`), rodiny.
- **Testy:**
  - `SearchTransitionTest.decide` – tabuľka všetkých 2⁶ kombinácií A, I, Mo, Mn, B, S.
    Očakávané hodnoty sú vypísané ručne podľa B.2, nie vypočítané tou istou funkciou. Vybrané riadky:
    - nová inštalácia bez modelu → NONE,
    - nová inštalácia s Mn → NEW,
    - I + Mo bez Mn → OLD,
    - I bez Mo bez Mn → NONE (N4),
    - I + Mn + B → OLD alebo NONE podľa Mo,
    - A s čímkoľvek → NEW a nikdy `broken`,
    - obnova zo zálohy (nič) → NONE.
  - `decide(false) { error("I/O") }` → OLD, lambda sa nezavolá (N7).
  - `sourceOf`: TRANSITION bez Mo s S → SIGLIP, bez S → MISSING; NEW bez Mt → MISSING.
  - `switchVerdict`:
    - chýba 21 z 1 000 → `WAIT_COVERAGE`, chýba 20 → `SWITCH` (R7),
    - chýba 1 % z 10 000 (100) → `SWITCH`, 101 → `WAIT_COVERAGE`,
    - `meanPairCos` 0,95 → `UNHEALTHY`,
    - NaN vo vektore → `UNHEALTHY`,
    - !S → `WAIT_SELFCHECK`,
    - !I → `SWITCH` aj pri 0 z 1 000.
  - `trySwitch` (Robolectric, skutočná Room DB v pamäti): fotka z priečinka mimo `IndexScope` nie je po prepnutí
    v `vec_index` (N14). Zhodí ho `keepAllowed` mimo transakcie alebo vynechaný.
  - `VectorStoreTest`:
    - poradie zostupne, prah 0,05 vylúči 0,049,
    - `similar` bez prahu, top N,
    - fp16 roundtrip nemení poradie desiatich vektorov,
    - `health` nad rovnakými vektormi = 1,0 a nad náhodnými ≈ 0,
    - dopyt 512 → výnimka.
  - `RecycleBinRulesTest`: `clip2` je chránené.
  - Statický test: `IndexStatus.cleanupIndexes` neotvorí `SearchIndexDatabase` bez `existsOnDisk`.
  - Po kontrole (R53): statický test – `Log.w(` v `SearchTransition.current` má len literály a konštanty, bez ciest.
  - Po kontrole (R62 a): tabuľka `earlySnapshot` v `SearchTransitionTest` (snímka pri `cancelling` = snímka pri
    `!ENABLED`); statický test v `SearchIndexAccessTest` – v `current` stojí `cancelling` pred `LoadGuard.evaluate(`,
    `readInputs(`, `existsOnDisk(`, `getInstance(` aj pred zápisom do pamäte `cached =`.
  - Po kontrole (R62 b, R64): `T/ui/H2SearchIndexHealRoomTest.kt` (Robolectric, skutočný súbor), tri prípady:
    (2a) dve `getInstance` po sebe bez dotazu → ten istý objekt (`===`), súbor ešte neexistuje a prvá inštancia nie
    je zavretá (dotaz cez ňu potom funguje); (2b) po zápise (`putMeta`) bez zmazania → ten istý objekt; (3) po
    dotaze a `context.deleteDatabase` pod otvorenou inštanciou bez `closeAndForget` → ďalšie `getInstance` vráti
    INÝ objekt, zápis a čítanie fungujú, súbor existuje. Ak sa `isOpen` správa inak, test sa neoslabuje a vec sa
    nahlási (náhradné riešenie: príznak z `RoomDatabase.Callback.onOpen`, A.6).
- **Riziká:**
  - Čítanie `clip.db` len na čítanie vo WAL je neoverené. Pri chybe sa berie I = true (B.1).
  - Čas načítania 20 000 × 1 536 B na telefóne je nemeraný.
- **Pre H2-8 ostáva:** nič.

### F.5 H2-5 Úloha prepočtu a smerovanie úloh (beh B)

- **Rozsah:**
  - `TASK_CLIP_UPGRADE`, `Indexer.CLIP_UPGRADE`, `IndexOrder` (A.12),
  - `SearchIndexer` (A.11),
  - `SearchRouting` (A.9),
  - `autoTasks`, `allTasks`, `runClip`, `runClipMl`, `runClipUpgrade` podľa C,
  - `PendingCounter`, `FamilyInbox.CLIP2` (len konštanta a použitie v `SearchIndexer`),
  - `h2_task_upgrade`.
- **Nové súbory:** `K/clip2/{SearchIndexer,SearchRouting}.kt`, `T/clip2/SearchRoutingTest.kt`,
  `T/conventions/IndexTaskListsTest.kt`, po kontrole aj `T/clip2/SearchIndexerRulesTest.kt`.
- **Menené súbory:**
  - `K/services/IndexingService.kt`,
  - `K/helpers/ProcessingPolicy.kt`, `K/helpers/IndexOrder.kt`, `K/helpers/PendingCounter.kt`,
  - `K/family/FamilyInbox.kt` (len `const val CLIP2`),
  - po kontrole `K/clip2/SearchTransition.kt` (`SearchIndexer.stop()` v `markBroken`; pole `cancelling` založil
    už H2-4, R62),
  - `res/values/strings_h2.xml`,
  - `T/helpers/ProcessingPolicyTest.kt`, `T/helpers/IndexOrderTest.kt`.
- **Nesmie sa dotknúť:** `ClipIndexer` (okrem `busy` v H2-6), `ClipModelPolicy` (len volať), activities.
- **Testy:**
  - `SearchRoutingTest`:
    - pre OLD sa `autoClipTasks` zhoduje s priamymi volaniami `ClipModelPolicy.autoClip`, `autoRestoreMl`
      pre všetkých 2⁶ kombinácií `LegacyAuto`,
    - NEW/NONE: `TASK_CLIP_ML` nikdy, `clipRoute` nikdy `LEGACY` (N1),
    - TRANSITION: `CLIP_UPGRADE` v `autoClipTasks` áno a `mlAllowed` = false,
    - NONE a obnovené `clip_ml = true` bez modelov → žiadna úloha (regresia N1),
    - OLD: `allClipTasks` neobsahuje `CLIP_UPGRADE` (R19),
    - NONE: `allClipTasks` je prázdny a bez fail,
    - B: `upgradeRoute` je `SKIP` aj ručne.
  - `SearchIndexerRulesTest` (po kontrole):
    - `needsEncoder` tabuľkou: `(true, 0)` → false, `(true, 1)`, `(false, 0)`, `(false, 5)` → true (R60),
    - statický test poradia: v `index` sa zoznam fotiek (`FamilyInbox.withoutSupplied(`) a `needsEncoder(`
      počítajú pred prvým `SiglipEncoder(` (R60),
    - `clipCutoffSec` s riadkami `sinceMs = 0`, záporný a budúci čas → `nowMs / 1000` (R49, R52),
    - `runLoop`: `LoadFailure` pri prvej fotke → `LOAD_FAILURE` po 1 volaní; `catch` pre `LoadFailure` stojí pred
      `catch (Throwable)` (R42, R59),
    - statický test `cancelling`: kontrola stojí v `index` pred `isRunning = true` (vetva `onDone(0)` a `return`)
      a vo vlákne pred prvým `SearchTransition.current(` (R58); vetva vo vlákne aj vetva `!filesReady` len
      nastavia `count = 0` a vyskočia, bez `onDone(` a bez `getInstance(` pred nimi,
    - statický test R57 v znení R61 (kolo 3b): za `ensureBackgroundThread` je práve jedno `onError(` a jedno
      `onDone(`, obe za posledným `finally {`, a `busy = false` je vo `finally`; vetva `s.broken` (R43) nastaví
      `error =` a vyskočí, bez `onError(`,
    - statický test (kolo 3b): `catch (…: HeavyGate.Stopped)` stojí pred všeobecným `catch` v každom `try`
      s `slot.require()` a nenastaví chybu,
    - statický test (R66): vetva `STOPPED` za `SearchModels.ensure(` (A.11 bod 2) obsahuje `count = 0` a `return@`
      a neobsahuje `error =`, `onError(` ani `onDone(`,
    - statický test: hranica R49 sa berie zo stavu pred stiahnutím – medzi `SearchModels.ensure(` a
      `clipCutoffSec(` nie je v `index` ďalšie `SearchTransition.current(` (A.11 bod 9, R63),
    - `selfCheckAction`: `shape` → `MARK_BROKEN` / `DELETE_FILES` (R55).
  - `ProcessingPolicyTest`:
    - `CLIP_UPGRADE` v LIGHT → `SKIP_PROFILE` aj pri nabíjaní aj ručne,
    - FULL auto bez nabíjania → `WAIT_FOR_CHARGING`,
    - FULL ručne → `RUN`,
    - `resumesOnBattery = false`.
    - Zhodí ho poradie vetiev (CHARGING_ONLY pred LIGHT).
  - `IndexTaskListsTest` (N9c), statický nad textom `IndexingService.kt`: každá `const val TASK_*` okrem
    `AUTO`, `ALL`, `STOP` je v:
    - `dispatch` (nie cez `else -> done()`),
    - `taskName`, `kindOf`, `stopTask`, `isTaskRunning`, `runningTasks`,
    - `AUTO_COVERED` (výnimky sa vymenujú: `TASK_REEMBED`),
    - `IndexOrder.HEAVY` (ťažké úlohy),
    - `PendingCounter.indexedPaths` (úlohy s indexom).
    Zhodí ho vynechanie `TASK_CLIP_UPGRADE` v ktoromkoľvek zozname.
    Po kontrole (R65), v tom istom teste: v `runClip`, `runClipMl` a `runClipUpgrade` stojí
    `SearchTransition.cancelling` za `SearchModelSpec.ENABLED` a pred `SearchTransition.current(`,
    `ClipIndexer.index(`, `ClipMlModels.download(`, `modelDownloadOk(` (ktoré z nich telo obsahuje); vetva má
    `next()` a `return`, bez `fail(`. V `autoTasks` stojí v jednej podmienke s `ENABLED` pred
    `SearchTransition.current(` a `legacyAuto(` (tam sú prístupy k `ClipDatabase`, `ClipModels`, `ClipMlModels`;
    telo `autoTasks` ich priamo neobsahuje). V `allTasks` (R67) stojí v jednej podmienke s `ENABLED` pred
    `SearchTransition.current(`, `ClipModels.` aj `fail(`.
  - `IndexingFailRunTest` ostane zelený bez zmeny. `runClipUpgrade` musí volať `fail(…, run)`.
  - `IndexOrderTest`: `clipup` je za `ocr`.
- **Riziká:**
  - `IndexingService` je veľký. `IndexStartFlow` (0.69 E2a) odkazuje na `TASK_*`, pri zlúčení skontrolovať.
  - Ručný štart obchádza `ProcessingPolicy` (C).
  - Po kontrole (R65): úloha hľadania preskočená v okne návratu (sekundy) sa spustí až pri ďalšom behu.
  - Po kontrole piateho kola (R67–R69, prijaté): „Spracovať všetko" v okne návratu úlohu hľadania nezaradí;
    čítania mimo služby môžu v tom okne vytvoriť prázdnu `clip.db` (stav nemení, I vyžaduje aspoň jeden riadok);
    beh pri súbežnom `ensure` skončí potichu s `onDone(0)` a index spracuje ďalší beh.
- **Pre H2-8 ostáva:** názov úlohy v rozpise Spracovania knižnice a ručný štart cez `IndexStartFlow`.

### F.6 H2-6 Hľadanie, upratanie, návrat (beh B)

- **Rozsah:**
  - `LegacyClipIndex.dbOrNull` a nahradenie volajúcich (A.10, okrem rodiny),
  - `ClipIndexer.busy` a `awaitIdle`, `ClipMlModels.busy` a `awaitIdle`,
  - `SiglipSearch` (A.7),
  - `ClipSearch.search`, `similar`, `release` a `invalidate` smerujú podľa `sourceOf`,
  - `SimilarPhotos`,
  - `DescriptionStatus`, `DescribedPlan.ofSiglip`, `SmartSearch.splitForGrid` (A.14),
  - `IndexStatus.items` – položka „clip" podľa C,
  - `LegacyCleanup`, `tidy`, `releaseLegacyNow`, `cancel`,
  - `ScoreStats` (R13): po každom hľadaní v SIGLIP sa do `SearchMeta.SCORE_STATS` zapíše počet výsledkov,
    najvyššie skóre a 20. skóre. Bez textu dopytu, len lokálne.
- **Nové súbory:** `K/clip2/{SiglipSearch,LegacyCleanup,ScoreStats}.kt`,
  `T/clip2/{LegacyCleanupTest,SiglipSearchTest,LegacyAccessTest}.kt`, po kontrole aj `T/clip2/LegacyRoomTest.kt`
  (R39/R44: prípadne `T/ui/H2LegacyRoomTest.kt`).
- **Menené súbory:**
  - `K/clip/{ClipSearch,ClipIndexer,ClipMlModels,SimilarPhotos,DescriptionSearch,DescribedPlan}.kt`,
  - `K/helpers/{SmartSearch,IndexStatus,PendingCounter}.kt`, `K/services/IndexingService.kt` (`autoTasks`, `tidy`),
  - `T/helpers/SmartSearchResultTest.kt`, `T/clip/*` (doplniť).
- **Nesmie sa dotknúť:** `SearchScreen` a ostatné activities, `IndexStatus.Summary` a `ClipRow` (bez nových hodnôt),
  `DescriptionNotice` (bez novej podtriedy).
- **Testy:**
  - `LegacyAccessTest` (statický, N1 a N3):
    - `ClipDatabase.getInstance(` sa smie vyskytnúť len v `K/clip/ClipDatabase.kt` a `K/clip2/LegacyClipIndex.kt`,
    - známy dlh: `K/activities/SettingsActivity.kt` (H2-8),
    - dočasne aj `K/family/Bundle{Applier,Builder}.kt` (H2-7 ich zo zoznamu odstráni),
    - `ClipModels.ensure(` je len v `ClipIndexer.kt`,
    - `ClipIndexer.index(` a `ClipMlModels.download(` sú len v `IndexingService.kt` (`runClip`, `runClipMl`),
      a to až za vetvou `LEGACY` / `mlAllowed`.
    Zhodí ho nové priame volanie.
  - `LegacyAccessTest.noClipDbInNewNone` (Robolectric): v NEW a NONE spustiť:
    - `IndexStatus.items`, `cleanupIndexes`, `PendingCounter` (TASK_CLIP),
    - `ClipSearch.search`, `SimilarPhotos.available`,
    - `SearchRouting` → `autoTasks`.
    Potom `getDatabasePath("clip.db").exists() == false` (N3).
  - `LegacyCleanupTest`:
    - fáza 1 sa spustí hneď po A,
    - fáza 2 nie pri 6 d 23 h, áno pri 7 d alebo `releaseNow`,
    - plán nikdy neobsahuje `""`, `clip2/…`, `search.db`, `people.db`, `faces.db`, `extras.db`, `family.db`,
    - poradie fázy 2: stop → close → delete,
    - opakovaný plán po vykonaní je prázdny.
  - `canCancel`:
    - TRANSITION áno,
    - NEW + I + Mo + !released áno,
    - NEW po fáze 2 nie,
    - NEW bez Mo nie.
  - `cancel` (Robolectric): po návrate je `search.db` aj `clip2/` preč, stav je OLD (Mo) alebo NONE.
    Po kontrole (R41): aj `ALREADY_SWITCHED` a `TRY_AGAIN` (nič sa nezmaže) a návrat počas behu skončí pod 10 s.
    Po kontrole (R58): počas `cancelNow` je `SearchTransition.cancelling == true` (nový beh sa nespustí), po
    návrate `false` a `search.db` neexistuje; statický test poradia v `cancelNow` (`LegacyAccessTest`). Po kontrole
    (R62): kontrola „`search.db` po návrate neexistuje" ostáva platná, v teste nebeží súbežné čítanie.
  - Po kontrole (R57 v znení R61): statický test v `LegacyAccessTest` – `busy = false` vo `finally` v
    `ClipIndexer.index`; v `ClipMlModels.download` pred každým `onDone(`/`onError(` a aj vo `finally`.
  - Po kontrole (R51, kolo 3b): `LegacyRoomTest` 1 aj so snímkou `inputs = null` → `dbOrNull` vráti `getInstance`.
  - `SmartSearchResultTest`:
    - skóre SigLIP 0,10 / 0,06 / 0,04 so `space = SIGLIP2` → 0,10 isté, 0,06 v „Menej isté", 0,04 nie je
      (predfilter),
    - prah B/32 0,23/0,28 sa na skóre SigLIP nikdy neuplatní, teda 0,10 nie je zahodené.
    Zhodí ho `ClipSearch` s `minCos` 0,23 pre SIGLIP.
  - `DescribedPlan.ofSiglip`:
    - 3 isté + 30 slabších → 3 isté + 17 doplnených,
    - 50 istých → 40 v prvej dávke.
  - Položka „clip" v `IndexStatus` podľa C (čistá funkcia `clipItem(state, source, legacyCount, newCount)`).
  - Pri `ENABLED = false`: `ClipSearch.search` volá dnešnú cestu s `minCos` z volajúceho (porovnanie výsledku s 0.68
    na falošnom indexe).
- **Riziká:**
  - Najväčší logický krok. Chyba znamená hľadanie bez výsledkov.
  - Prázdna `clip.db` zo `SettingsActivity` je dlh pre H2-8.
- **Pre H2-8 ostáva:**
  - riadok „Pripravujem presnejšie hľadanie X z N" (polia `upgradeDone`, `upgradeTotal`),
  - „Zrušiť presnejšie hľadanie", „Uvoľniť miesto",
  - Diagnostika (`SCORE_STATS`, `SLOW_PHOTOS`, `SELFCHECK_REPORT`, `LOAD_LAST_EXIT`).

### F.7 H2-7 Rodina (beh B)

- **Rozsah:**
  - `ClipSpace`, `spaceFor`, `canSendClip(space, stored)`, `SIGLIP_MODEL_ID`, `KEY_CLIP_MODEL_V2` (A.13),
  - `TakePlan.clip2`, `BundleRules.plan` s `localClipModel: String?`,
  - `BundleBuilder` a `BundleApplier` podľa E,
  - `FamilyInbox.partsOf`,
  - odstránenie výnimky rodiny z `LegacyAccessTest`,
  - odsek v specifikácii.
- **Menené súbory:** `K/family/{PhotoBundle,BundleRules,BundleBuilder,BundleApplier,FamilyInbox}.kt`,
  `T/family/{BundleRulesTest,PhotoBundleTest}.kt`, `T/clip2/LegacyAccessTest.kt`,
  `docs/specs/2026-10-19-rodinne-prepojenie-navrh.md`.
- **Nesmie sa dotknúť:** schéma `family.db` (len nový riadok meta), JSON kľúče `PhotoBundleCodec`.
- **Testy:**
  - `PhotoBundleTest`:
    - `spaceFor(OLD) = spaceFor(TRANSITION) = B32`, `spaceFor(NEW) = SIGLIP`, `spaceFor(NONE) = null`,
    - `canSendClip(SIGLIP, null) = true`,
    - `canSendClip(SIGLIP, "clip-vit-b32-openai-512")` sa nečíta, lebo kľúč je iný. Test overí, že
      `BundleBuilder` číta `space.metaKey` (pasca `kod` §0.2).
  - `BundleRulesTest`:
    - balík B/32 pri lokálnom SIGLIP → `clip = clip2 = false`,
    - balík SIGLIP pri SIGLIP → `clip2 = true`,
    - `localClipModel = null` → nič,
    - `rotated` → nič.
  - `FamilyInbox` (N8): fotka s prevzatým vektorom B/32 hlási `CLIP`, nie `CLIP2`.
    Nad zoznamom ciest je `SearchIndexer` filter `withoutSupplied(…, CLIP2)` a fotka v ňom ostane.
    Zhodí ho použitie `CLIP` v `SearchIndexer`.
  - `BundleApplier.writeClip` (Robolectric): SIGLIP s 1 536 B a normou 1 → zapísané do `search.db`;
    2 048 B → odmietnuté; NaN → odmietnuté.
  - Pri `ENABLED = false`: `BundleBuilder` a `BundleApplier` dávajú rovnaký výstup ako 0.68 (balík B/32
    sa odošle aj prijme).
- **Riziká:** prepojenie dvoch verzií appky sa overí až na telefóne (neoverené).
- **Pre H2-8 ostáva:** nič.

---------------------------------------------------------------------------------------------------------------------
## G. Commit, H2-8 a H2-0

### G.1 Čo sa smie a nesmie commitnúť

| smie | nesmie |
|---|---|
| zdrojáky `K/clip2/*`, zmeny podľa F | `*.onnx` v akejkoľvek podobe, `H/models/*` (R1, R27) |
| `A/clip2/selfcheck.bin` (11 242 B) | `tokenizer.sgtk` / `siglip2_tok_*.bin` (ani `.xz`) |
| `A/clip2/selfcheck_a.jpg`, `selfcheck_b.jpg` (syntetické, 16 226 a 18 444 B) | `.npz`, venv, výstupy benchmarkov |
| `TR/clip2/tokenizer_golden.json.gz` (429 420 B), `selfcheck_v2.json`, `imageprep/*.png` | `H/overenie/*` (len doklad) |
| schéma `SearchIndexDatabase/1.json` | zmeny schém iných DB |
| `tools/siglip2/**` (skripty, README zlatých dát, `image_sensitivity.json`, `SHA256SUMS.txt`) | `LICENSE`/`NOTICE` váh pred H2-0 |
| `tools/siglip2/make/**` (R30, bez váh) | reťazce s menami skutočných ľudí alebo osobnými údajmi (R27) |
| `res/values/strings_h2.xml` | zmeny existujúcich `strings*.xml` |

Súbory modelu a tokenizéra sa do testov dostanú len cez `SIGLIP2_TOK_DIR` a `SIGLIP2_MODEL_DIR` (R29).
Skripty v `tools/siglip2/` berú cesty ako argumenty a nemajú cesty do scratchpadu natvrdo.
`SHA256SUMS.txt` z `H/` obsahuje aj riadky `models/*`. Commitne sa bez zmeny ako doklad pôvodu, súbory nie.

### G.2 Pre H2-8 (UI, po 0.69.0)

- Zapnutie jadra podľa R56 (odrážka R15/R56 nižšie). `SearchModelSpec.ENABLED = true` v ostrej appke (a odstránenie
  strážcu v `SearchModelSpecTest`) až samostatným rozhodnutím vedúceho po meraní na telefóne (R15, R56).
- `SearchScreen.downloadClip` dnes pýta potvrdenie s textom `a3_clip_size_main` (~600 MB). V stavoch, keď sa sťahuje
  nový model, treba veľkosť 285 MB (`ModelSizeTextsTest`).
- `SettingsActivity` (r. 1584 v strome `6cde62900`) otvára `ClipDatabase.getInstance(this)` → nahradiť
  `LegacyClipIndex.dbOrNull`
  a odstrániť dlh z `LegacyAccessTest`.
  `SettingsActivity` r. 1618 (`ClipIndexer.stop`) a r. 1622 (`start(TASK_CLIP)`) skontrolovať podľa C.
- Ponuka nového modelu (R20) v riadku stavu hľadania, kým ju používateľ raz neodloží. Potom len v Nastaveniach.
  Odloženie uložiť (predvoľba je tu prijateľná, je to len UI).
- Súhrn spracovania v NONE ponúka nový model (R22). `Summary.DONE_WITHOUT_CLIP_MODEL` → ťuk → `downloadClip` → C.
- Riadok „Pripravujem presnejšie hľadanie X z N", „Zrušiť presnejšie hľadanie a uvoľniť miesto" (`cancel`),
  „Uvoľniť miesto" (`releaseLegacyNow`), „Skúsiť znova" pri BROKEN (`clearBroken` + ručné stiahnutie).
- Diagnostika hľadania (`SearchMeta.*`, R13, R18), „Licencie modelov" (R2: Google LLC, Apache-2.0, zoznam úprav).
- Ručný štart v Ľahkom profile cez `IndexStartFlow` (druh „chýba len model" pre nový model a veľkosť).
- Pole hľadania najviac 150 znakov (R10c).
- `FunctionMap` a `NavigationMap`, dymové testy v oboch režimoch, texty v `strings_h2.xml`.
- Po kontrole zadaní (R48 a ďalšie):
  - **R32:** `IndexStartFlow` ponúkne nový model (285 MB) v NONE a v NEW bez modelu, dialóg ako dnes pre starý model,
    na mobilných dátach s voľbou „Spustiť bez hľadania predmetov". Jadro to nerieši.
  - **R15, R56:** skúšobná kópia s H2 na meranie pred zapnutím v ostrej appke. Mechanizmus je určený (R56): jadro
    zapína jedna funkcia zapnutia, ktorá v ostrej appke vracia vždy `false` a v skúšobnej kópii
    (`BuildConfig.DEBUG`) hodnotu skrytého prepínača v Nastaveniach, predvolene vypnutého. Statický test stráži,
    že mimo `BuildConfig.DEBUG` sa hodnota nedá zapnúť. `BuildConfig.DEBUG` sa v appke už používa
    (`SphereViewerActivity`, `buildConfig = true` v `app/build.gradle.kts`). Dnes je `ENABLED` `const val`, ktorý
    `SearchModelSpecTest` stráži, a `SOURCES` sú do H2-0 prázdne. Poradie: H2-0 → meranie na kópii → prahy (R25)
    → samostatné rozhodnutie vedúceho o ostrej appke.
  - **R52:** ručný beh `TASK_CLIP` mimo nabíjania v TRANSITION spracuje len fotky pridané po začiatku prechodu;
    staršie prídu pri nabíjaní (`TASK_CLIP_UPGRADE`). H2-8 to musí používateľovi povedať pravdivo (napr. pri
    ručnom štarte alebo v riadku stavu hľadania), nie sľúbiť spracovanie celej knižnice.
  - **R63:** výnimka z R52 – ručný beh, ktorý nový model práve stiahol v NONE (starý index je, starý model textu
    nie), spracuje celú knižnicu aj mimo nabíjania (hranica sa berie zo stavu pred stiahnutím, A.11 bod 9). H2-8 to
    povie pravdivo, napr. „Po stiahnutí sa hneď spracuje celá knižnica; ak beh zastavíš, staršie fotky sa dokončia
    pri nabíjaní." Text pri ponuke stiahnutia v NONE nesmie sľúbiť opak.
  - **R47:** NEW s `offerRedownload` – ukázať ponuku „skúsiť znova" (`clearBroken`, potom ručné stiahnutie) a posledný
    dôvod ukončenia (`SearchMeta.LOAD_LAST_EXIT`). Hľadanie dovtedy hlási chýbajúci model.
  - **R41, R54:** `cancel` vracia `CancelResult` (`DONE`, `NOT_ALLOWED`, `ALREADY_SWITCHED`, `TRY_AGAIN`,
    `DISABLED`) – H2-8 spracuje všetkých päť; vety pre `ALREADY_SWITCHED` („už prepnuté") a `TRY_AGAIN` („skús
    znova").
  - `SearchScreen.downloadMultilingual` zapne `clip_ml` a spustí `TASK_CLIP_ML`; v NEW/NONE úloha potichu nič
    nerobí (h2-5 bod 8.6). Voľbu „Hľadanie po slovensky" v NEW/NONE skryť alebo presmerovať. To isté
    `SettingsActivity` r. 1616 (`TASK_CLIP_ML`).
  - `SelfCheckReport.detail` (R38, R50) ukázať v diagnostike.
  - **R65:** počas návratu (`cancel`) ukazuje obrazovka hľadania snímku OLD (ako pri vypnutí). Ponuka stiahnuť
    starý model v tomto okne nič nespustí (služba úlohu preskočí, A.12); po návrate platia pravidlá stavu (N1).

### G.3 Pre H2-0 (po súhlase Lukáša, R1, R2)

- Export immich + `LICENSE` a `NOTICE` (Google LLC, Apache-2.0, zoznam úprav).
- Overiť SHA-256 všetkých troch súborov a troch častí textu proti A.2 (`sha256sum -c`).
- Hosting: (a) prílohy nemenného vydania, (b) vetva `models/siglip2-v1` ako záloha. Kým sú Actions vypnuté, len (b).
- Doplniť `SearchModels.SOURCES` a overiť stiahnutie s prerušením (Range) z oboch adries.
- Po kontrole (R48): mená pri zdroji sú tie z kódu (`SearchModels.fileUrl` / `partUrl`): `visual.onnx`,
  `textual.onnx.part00`–`part02`, `tokenizer.sgtk`. Text sa sťahuje vždy po častiach, preto časti musia byť
  v oboch zdrojoch. Mená `siglip2-*` z `hosting/sprava.md` neplatia; hosting sa prispôsobí kódu.
- Po kontrole: test „`SOURCES` je prázdne" (h2-3 test 2) H2-0 nahradí kontrolou, že každá adresa začína `https://`.
- Skripty sú v repozitári už od H2-1 (`tools/siglip2/`, R30). H2-0 pridá `LICENSE`/`NOTICE` k váham.

---------------------------------------------------------------------------------------------------------------------
## H. Neoverené (bez telefónu)

- Rýchlosť, pamäť a numerická zhoda ARM. Prah JPEG 0,99. ICU Androidu 16. Sťahovanie z telefónu.
- Dekodér JPEG v Androide pri `inSampleSize` (DCT zmenšenie ako libjpeg-turbo v PIL `draft`), HEIC.
- Zrkadliace orientácie EXIF (2, 4, 5, 7) samokontrola nepokrýva. Stráži ich len test mapovania (R26).
- Prahy 0,05 / 0,08 a hranica zdravia 0,90 sú z dátových sád, nie z fotiek z telefónu.
- Konštanty `ApplicationExitInfo.REASON_*` a ich význam (dokumentácia nečítaná).
- Otvorenie `clip.db` len na čítanie popri Room vo WAL režime.
- `deleteDatabase` po `closeAndForget` pri súbežnom vlákne, ktoré drží starý `ClipDao`.
- Desktopový ORT JAR popri AAR v testovom classpath Gradle.
- Hosting a adresy zdrojov (R1).
- Po kontrole: Robolectric s Room mimo `T/ui/` (R39, R44); hodnoty `REASON_*` 14–16 na HyperOS (R35); čas SHA-256
  súboru modelu (285 MB) na telefóne (B.4, R42); `lastModified` súboru `visual.onnx` ako začiatok prechodu (R49);
  `DATE_ADDED` pri fotkách obnovených zo zálohy.
- Po treťom kole: `File.lastModified` súboru `visual.onnx` na telefóne (0 alebo budúci čas → „teraz", R52);
  súbeh reťaze služby s `cancelNow` (R58) a čas behu bez načítania modelu pri prázdnom zozname (R60).
- Po štvrtom kole: súbeh čítania stavu s návratom na telefóne (R62: `cancelling` v `current`, liečenie
  `SearchIndexDatabase.getInstance`).
- Po piatom kole: že Room 2.8.4 vytvorí súbor databázy až pri prvom dotaze, je odvodené z bajtkódu, nie spustené;
  overí ho Room test (2a) v H2-4 (R64). Okno návratu, v ktorom služba úlohy hľadania preskočí (R65), na telefóne.

---------------------------------------------------------------------------------------------------------------------
## Zmeny po kontrole zadaní

Dve nezávislé kontroly zadaní (8. 12.): kontrola 1 (17 nálezov: 4× P1, 8× P2, 5× P3) a kontrola 2 (8 nálezov:
3× P1, 5× P2; jej zoznam bol v podklade odrezaný za 8. nálezom). Každý nález bol overený v kóde `wt69/rel`
(strom `6cde62900`) alebo v podkladoch. Rozhodnutia R33–R69 sú záväzné (`rozhodnutia-veduceho.md` kap. 7–14;
R1–R69 (vrátane kap. 10–14)).
„Zapracované" = text zadaní sa zmenil. Súbory: `SPOLOCNE.md`, `h2-1` … `h2-7`, tento návrh.

| Nález | Platí? | Čo sa zmenilo |
|---|---|---|
| K1-1 P1 `SelfCheck.record` nikto nevolá | áno (R37) | h2-5 Východiskový stav a krok 7: `record` hneď po každom `run`; statický test v `SearchIndexerRulesTest`; A.4 |
| K1-2 P1 kódy 14/15/16 ako pád | áno (R35) | h2-2 bod 5 a tabuľka `countsAsCrashTable` (riadok pre každú konštantu); A.4 |
| K1-3 P1 `SiglipEncoder` bez `Context` | áno (R36) | h2-2: konštruktor bez predvolenej hodnoty, statický test proti `null`; h2-5 krok 6 a h2-6 bod 3 s dvoma argumentmi; A.4 |
| K1-4 P1 B.4 pri vytvorení sessie nerobí nikto | áno (R42) | h2-5 krok 6: sessia pred slučkou, `handleLoadFailure`, `runLoop`; veta „nedopĺňaj ju tu" vypustená; h2-2 odkazuje na H2-5; A.11, B.4 |
| K1-5 P2 odkazy len na R1–R32 | áno | `SPOLOCNE.md` a podklady všetkých krokov odkazujú na R1–R51; po štvrtom kole `SPOLOCNE.md` a tento návrh na R1–R63 (vrátane kap. 10–12) |
| K1-6 P2 h2-4 schému commituje znova | áno (R33, R34) | h2-4 bod 1 „len overenie", Overenie 2 (prázdny `git status`); `SPOLOCNE` pravidlo 1; A.1, A.6, F.2, F.4 |
| K1-7 P2 chýba `SelfCheckReport.detail` | áno (R38) | h2-2: pole `detail`, `mismatch(detail)`, `toJson`, test `mismatchDetail`; A.4 |
| K1-8 P2 Robolectric mimo `T/ui` vs pravidlo 3 | áno (R39, R44) | `SPOLOCNE` pravidlá 3 a 9: výnimka pre nový súbor `T/ui/H2<Meno>RoomTest.kt`, kontrola a brána; h2-4, h2-6, h2-7 |
| K1-9 P2 pravidlo `getInstance` v `H2StaticTest` | áno (R45) | h2-2 zakladá `SearchIndexAccessTest` s menným zoznamom; H2-4, H2-5, H2-7 dopĺňajú svoj súbor |
| K1-10 P2 kľúčové pravidlá bez testu | áno (R46) | h2-5: `selfCheckAction`, `applySelfCheckAction` (falošné lambdy), statické testy; h2-4: `markBrokenNow` pri A, `clearBrokenNow`, poradie `current` |
| K1-11 P2 `offerRedownload` nikto nečíta | áno (R47) | h2-4: `SearchSnapshot.offerRedownload`, `source = MISSING`, `loadLimitAction`, `LOAD_LIMIT_STAMP`; h2-5: indexer a smerovanie model nenačítajú; h2-6: hľadanie hlási chýbajúci model; A.4, A.8, C, G.2 |
| K1-12 P2 G.2 neúplné | áno (R48) | G.2: R32, R15, R47, R41, `downloadMultilingual` / `TASK_CLIP_ML` v NEW/NONE, `detail` |
| K1-13 P3 G.3 mená súborov a test `SOURCES` | áno (R48) | G.3 a h2-3 bod 3.1: mená z kódu, časti v oboch zdrojoch, test `https://` |
| K1-14 P3 TRANSITION bez starého obrazu prepočíta knižnicu na batérii | áno (R49) | h2-5 krok 9a (po treťom kole krok 5c): `clipCutoffSec`, `afterCutoff` (hranica = `lastModified` `visual.onnx`), test hranice; A.11, C |
| K1-15 P3 `cancel` pod zámkom čaká na indexer | áno (R41) | h2-6 bod 11: `cancelNow(context, before, waitMs)` čaká mimo zámku, `CancelResult`; h2-5 krok 12 `if (isRunning)`; testy; A.8, B.6 |
| K1-16 P3 `jpeg_missing` zmaže 285 MB | áno (R50) | h2-2: `golden_mismatch` s `detail = asset_decode`; h2-5 `RETRY_LATER`; h2-4 `markBroken`; A.4, B.4 |
| K1-17 P3 zmeny, ktoré prepínač nevypína | áno (R51) | `SPOLOCNE`: oddiel „Zmeny, ktoré prepínač nevypína"; pravidlo 2 s výnimkou pre vstup bez I/O; h2-6 bod 8: `DescriptionLogic` ostáva s `minOf` (oprava navrhnutá v náleze – vynechať riadok – sa podľa R51 a **nepoužila**); h2-1 bod 7: vstupy testov |
| K2-1 P1 strom `fc9e04859` vs `6cde62900`, `withoutObjects` | áno (R40) | h2-5 bod 1, 8.3, 8.4: `allClipTasks(…, withoutObjects, …)` = `manualClip` v OLD a pri vypnutí, test všetkých 32 kombinácií, `startAll(run, withoutObjects)`; `SPOLOCNE` R40; kotvy riadkov vo všetkých zadaniach; A.9, C |
| K2-2 P1 `record` nevolá H2-5 | áno, duplicita K1-1 | ako K1-1 |
| K2-3 P1 `guardContext = null` | áno, duplicita K1-3 | ako K1-3 |
| K2-4 P2 kódy 14/15/16 | áno, duplicita K1-2 | ako K1-2 |
| K2-5 P2 chýba `detail` | čiastočne | pole doplnené ako K1-7. **Neplatí** zdôvodnenie, že H2-5/H2-6 podľa `detail` rozhodujú o mazaní: R38 hovorí, že logika sa podľa `detail` nerozhoduje (každé `golden_mismatch` nič nemaže) |
| K2-6 P2 B.4 nerieši nikto | áno, duplicita K1-4 | ako K1-4 |
| K2-7 P2 `cancel` a zámok | áno, duplicita K1-15 | ako K1-15 |
| K2-8 P2 h2-4 Overenie 2 a schéma | áno, duplicita K1-6 | ako K1-6. Návrh nálezu „1.json sa pri verzii 1 neprepisuje" je v rozpore s R34 (prepísať sa smie v tom istom commite); platí R34 |

Ďalšie zmeny z rozhodnutí R43 (bez samostatného nálezu v zozname): po `s.broken` beh `SearchIndexer` končí
a encoder sa nevytvorí (test); `PendingCounter.clipIndexed` je `internal` so snímkou ako parametrom;
`LegacyClipIndex.textPresent` / `bothPresent` bez `mkdirs`; `SiglipSearch.indexedCount` (počet nového indexu bez
`getInstance` mimo zoznamu R45); `SearchRouting.searchSource` a `ClipSearch.legacySearch`; `Launch.single` len vo
vetve `else` (statický test); `SettingsActivity` r. 1584 a 1616 (strom `6cde62900`).

Otvorené pre vedúceho po druhom kole (decisions_needed) – po treťom kole **uzavreté**:
- hranica R49 = `lastModified` súboru `visual.onnx` → **R52** (áno; čas fotky `DATE_ADDED`; 0 alebo budúcnosť =
  „teraz"),
- R47 „jeden záznam do diagnostiky" = `LOAD_LIMIT_STAMP` + jeden `Log.w` → **R53** (áno; `Log.w` bez ciest
  a mien súborov; `clearBroken` kľúč maže),
- `CancelResult` ako zmena zmluvy A.8 (predtým `Boolean`) → **R54** (áno, A.8 sa mení),
- R49 platí aj pre ručný `TASK_CLIP` v TRANSITION → **R52** (áno; H2-8 to povie pravdivo, G.2),
- `shape` pri R50 → **R55** (správa sa ako ostatné zlyhania samokontroly),
- tail kontroly 2 nebol dostupný → vedúci štyri odrezané nálezy overil sám, zapracované cez R43 (kap. 10, úvod).

### Tretie kolo (8. 12. 2026)

Kontrola dopracovania (`diag/siglip2/kontrola-dopracovania.md`: 2× P2, 6× P3) a rozhodnutia R52–R60
(`rozhodnutia-veduceho.md` kap. 10 a 11); po doplnkových kontrolách rozhodnutia R61–R63 (kap. 12, riadky na konci
tabuľky). Pri rozpore platí rozhodnutie vedúceho pred návrhom opravy v náleze.

| Položka | Čo sa kde zmenilo |
|---|---|
| Nález 1 P2 model sa načíta aj pri prázdnom zozname → R60 | h2-5 bod 2: kroky 5a–5c (databáza, zoznam, hranica R49) pred krokom 6; krok 6 začína `needsEncoder(selfCheckOk, todo)`, pri `false` bez enkodéra na krok 12; kroky 8–9 vypustené; testy `needsEncoder` (tabuľka) a statický test poradia v `SearchIndexerRulesTest`; A.11, F.5 |
| Nález 2 P2 R52–R56 chýbajú v textoch | po položkách R52–R56 nižšie; odkazy „R1–R51" → „R1–R60 (vrátane kap. 10 a 11)" (po štvrtom kole „R1–R63 (vrátane kap. 10–12)") v `SPOLOCNE.md` (Záväzné podklady 1) a v hlavičke tohto návrhu; „Otvorené pre vedúceho" uzavreté s odkazom na R52–R55 |
| Nález 3 P3 assety samokontroly pripísané H2-1 | `SPOLOCNE.md`, „Zmeny, ktoré prepínač nevypína": riadok patrí H2-2, test `SelfCheckTest.assetsMatchSums`; h2-1 Podklady 3: assety pridá až H2-2 |
| Nález 4 P3 `cancelNow` a reťaz služby; `busy` dvojako → R57, R58 | R57: h2-5 bod 2 krok 2 a 13, h2-6 bod 2, A.10, A.11 – `busy = false` vo `finally` PRED callbackom (opačne ako návrh nálezu); R58: nižšie |
| Nález 5 P3 nadtyp `LoadFailure` → R59 | h2-2 bod 4 (`Exception("${file.name}: …", cause)`, dôvod, test v `SiglipEncoderTest`); A.4 (aj so správou); h2-5 krok 6 a `runLoop`: `catch` pre `LoadFailure` pred všeobecným, statický test; F.2, F.5 |
| Nález 6 P3 zastaraná veta o súkromnej `clipIndexed` | h2-6, „Spoločné pravidlo kroku": `PendingCounter.clipIndexed` je z H2-5 `internal` so `s`, mení sa len vetva `LEGACY` |
| Nález 7 P3 Overenie h2-6 bez `-Pui` | h2-6 Overenie 2a: `:app:testFossDebugUnitTest -Pui --tests 'org.fossify.gallery.ui.H2*RoomTest'` a python „preskočené = 0" s menami `org.fossify.gallery.ui.H2LegacyRoomTest`, `…ui.H2SearchIndexRoomTest` |
| Nález 8 P3 dlhé riadky | zmerané pythonom vo všetkých súboroch `zadaniaH2` (mimo tabuliek a blokov kódu); riadky nad 120 znakov zalomené |
| R52 hranica R49 | h2-5 krok 5c a `clipCutoffSec(mode, state, charging, sinceMs, nowMs)` s poistkou (0, záporný, budúci = `nowMs`), aj ručne; test R49 doplnený o 0, záporný a budúci čas; A.11, C (riadok a pravidlo TRANSITION), F.5, G.2 (pravdivá veta v H2-8), H |
| R53 záznam limitu pádov | h2-4 bod 6.2 krok 3: `Log.w` len s kódom, bez ciest a mien súborov; `clearBroken` kľúč maže; statický test v `SearchIndexAccessTest`; A.8, F.4 |
| R54 `CancelResult` | h2-6 bod 11 (zmena zmluvy A.8 podľa R54), Čo vrátiť; A.8, B.6 (aj `DISABLED`, `NOT_ALLOWED`), G.2 (všetkých päť hodnôt) |
| R55 `shape` | h2-2 bod 5 (`reason`), h2-5 `selfCheckAction`; B.4, F.5 |
| R56 skúšobná kópia | G.2: funkcia zapnutia (ostrá appka vždy `false`, `BuildConfig.DEBUG` = skrytý prepínač, predvolene vypnutý), statický test; prvá odrážka G.2 (`ENABLED = true` v ostrej appke až rozhodnutím vedúceho) |
| R57 `busy` pred callbackom | ako nález 4; h2-5 aj h2-6 výslovne „presne ako dnes `ClipIndexer.index`" (overené v `wt69/rel`); `ClipMlModels` pozri doplnkovú kontrolu D1 nižšie |
| R58 `cancelling` | h2-5 bod 3 (pole `@Volatile internal var cancelling`; po R62 ho zakladá už h2-4 bod 6), bod 2 kroky 1 a 2a (`onDone(0)` bez I/O), statický test; h2-6 bod 11 (`cancelling = true` a `invalidate()` na začiatku `cancelNow`, zrušenie vo `finally`), `LegacyRoomTest` 2 d, statický test v `LegacyAccessTest`; A.8, A.11, B.6, F.5, F.6 |
| R59 `LoadFailure : Exception` | ako nález 5 |
| R60 zoznam pred enkodérom | ako nález 1 |
| R61 `busy` v `ClipMlModels.download` (kap. 12) | h2-6 bod 2 (`busy = false` tesne pred každým `onDone`/`onError` a ešte raz vo `finally`; poradie spätných volaní a `isRunning` ako v 0.69), statický test R61 v `LegacyAccessTest`, „Čo vrátiť"; A.10. Všeobecné znenie R57 („`busy = false` najneskôr tesne pred spätným volaním; kde kód volá spätné volanie až za `finally`, stačí `finally`") v h2-5 bod 2, h2-6 bod 2, A.10, A.11, F.5, F.6. Vety „čaká na potvrdenie" a otvorená otázka vypustené |
| R62 súbeh čítania stavu s návratom (kap. 12) | (a) pole `cancelling` zakladá už H2-4 (predtým H2-5): h2-4 bod 6, h2-5 bod 3 a Východiskový stav, h2-6 Východiskový stav a bod 11, A.8; `current` krok 1 cez `earlySnapshot(enabled, cancelling)` bez čítania a bez uloženia do pamäte (h2-4 bod 6.1 a 6.2, pamäť `cached`); B.2 pravidlo 0, B.6. (b) liečenie `SearchIndexDatabase.getInstance`: h2-2 bod 3, h2-4 bod 1, A.6, F.2. Druhé `closeAndForget` sa nepridáva; zvyškové riziko zapísané ako známe a prijaté (h2-4 `current` krok 4, h2-6 bod 11, A.8, B.6). Testy: tabuľka `earlySnapshot` (h2-4 `SearchTransitionTest` 8), statický test (h2-4 `SearchIndexAccessTest`), Room test `T/ui/H2SearchIndexHealRoomTest.kt` (h2-4 Testy, Overenie 3; `SPOLOCNE.md` brána); F.4. Veta „známy súbeh, nerieš" z h2-6 vypustená; `LegacyRoomTest` 2 (c), (d) ostávajú platné (h2-6, F.6) |
| R63 hranica R49/R52 zo stavu pred stiahnutím (kap. 12) | h2-5 krok 5c (odkaz na R63, zdôvodnenie, ďalšie behy v TRANSITION hranicu používajú), statický test v `SearchIndexerRulesTest` s odkazom na R63; A.11 bod 9 (veta „vedúci ho môže zmeniť" vypustená), C (pravidlo TRANSITION), F.5, G.2 (samostatná odrážka R63 s pravdivou vetou pre H2-8) |

Otvorené pre vedúceho po treťom kole – po štvrtom kole **uzavreté**:
- `ClipMlModels` a R57 → **R61** (výklad (b) platí; R57 spresnené pre všetky indexery),
- súbeh `current` s `cancelNow` mimo R58 → **R62** (dve poistky, žiadny zámok na čítaní, zvyškové riziko prijaté),
- hranica R49 po ručnom stiahnutí v NONE → **R63** (platí zapísaný zámer, `s` sa po stiahnutí nečíta znova).

Otvorené pre vedúceho po štvrtom kole – po piatom kole **uzavreté**: obe veci uzavreli **R64** (liečenie
`getInstance` len pri otvorenej inštancii) a **R65** (služba počas návratu úlohy hľadania nespúšťa); tretí nález
kontroly štvrtého kola (`STOPPED` zo sťahovania) uzavrel **R66**. Zmeny sú v pododdiele „Piate kolo" nižšie.

#### Doplnková kontrola po treťom kole (8. 12. 2026)

Nezávislá kontrola po treťom kole našla ešte 4 veci (1× P2, 3× P3). Každá overená v textoch a v kóde `wt69/rel`.

| Nález | Platí? | Čo sa kde zmenilo |
|---|---|---|
| D1 P2 `ClipMlModels` a R57 (h2-6 bod 2 proti R57, „otvorená otázka") | áno | h2-6 bod 2: možnosť (b) – `busy = false` pred každým `onDone`/`onError` (tri vetvy v `try`, jedna v `catch`) a vo `finally`, callbacky a `isRunning` bez zmeny; statický test R57 v `LegacyAccessTest`; „Čo vrátiť"; A.10. Overené v `ClipMlModels.download` (callbacky v `try`, `finally { isRunning = false }`) a `ClipIndexer.index` (callback za `BackgroundPriority.run`). Uzavrel **R61** (výklad (b) platí) |
| D2 P3 krok 1 „určite uvidí", krok 5 `onDone(počet)` | áno | h2-5 krok 1: „takmer vždy" a čo sa stane inak; krok 5: `onDone(0)` bez akéhokoľvek I/O (žiadne `getInstance`, žiadny počet z `dao`); statický test R58 doplnený o vetvu `!filesReady`; A.11 bod 1; F.5 |
| D3 P3 súbeh `readInputs` s `cancelNow` | áno, uzavrel **R62** | pôvodne h2-6 bod 11 „známy súbeh, nerieš"; po R62 dve poistky (riadok R62 vyššie) |
| D4 P3 hranica R49 zo stavu pred stiahnutím | čiastočne | platí pre NONE so starým indexom (po stiahnutí TRANSITION). Neplatí pre „NEW bez súborov": pri A ostáva stav NEW a v NONE bez I vznikne NEW (B.2 pravidlo 4), hranica sa tam nepoužíva. h2-5 krok 5c (zámer, „`s` nečítaj znova"), nový statický test v `SearchIndexerRulesTest`; A.11 bod 9, C (pravidlo TRANSITION), F.5, G.2 (R52, výnimka pre H2-8). Zámer potvrdil **R63** |

#### Kontrola kolo 3b (8. 12. 2026)

Nezávislá kontrola po doplnkovej kontrole (`diag/siglip2/kontrola-kolo3b.json`: 2× P2, 3× P3). Vedúci prijal
všetkých päť. Nálezy 2 a 4 uzavreli R61–R63 (riadky vyššie), nálezy 1, 3 a 5 sú opravené podľa návrhu v náleze.
Každý nález overený v textoch a v kóde `wt69/rel` (`ClipIndexer.index`, `ClipMlModels.download`,
`HeavyGate.Stopped`, `BackgroundPriority.run` je `inline`).

| Nález | Platí? | Čo sa kde zmenilo |
|---|---|---|
| 1 P2 statické testy R43 a R58 nútia spätné volanie vo vetve vo vlákne (proti R57); pre `SearchIndexer` chýba statický test R57 | áno | h2-5 bod 2 krok 2: mechanizmus ako `ClipIndexer.index` (`var error`, `var count`, vetvy krokov 2a, 3, 4, 5, 6, 7 a 11 len nastavia výsledok a vyskočia `return@run`, za `finally` jediné `if (err != null) onError(err) else onDone(count)`; výnimka len krok 1 pred vláknom); kroky 3–7 a 11 bez `onError(…)` vo vetve; testy R43 a R58 prepísané, nový statický test R57 v `SearchIndexerRulesTest`; A.11 bod 1, F.5 |
| 2 P2 výklad R57 pre `ClipMlModels` „čaká na potvrdenie" | áno | uzavrel R61 (riadok R61 vyššie); `SPOLOCNE.md` Záväzné podklady 1 a hlavička návrhu: R1–R63 (vrátane kap. 10–12) |
| 3 P3 `HeavyGate.Stopped` pri `slot.require()` skončí chybou | áno | h2-5 krok 6: `Stopped` je zastavenie, chytá sa pred všeobecnou výnimkou, enkodér sa zavrie, beh skončí bez `onError` (`onDone(count)`), krok 12 sa nevolá; nový statický test v `SearchIndexerRulesTest`; A.11 bod 3, F.5 |
| 4 P3 dve neuzavreté voľby (hranica R49 v NONE, súbeh `readInputs` s `cancelNow`) | áno | uzavreli R62 a R63 (riadky vyššie); vety „vedúci ho môže zmeniť" (A.11 bod 9) a „kým vedúci nerozhodne" (h2-6 bod 11) vypustené |
| 5 P3 zoznam „Zmeny, ktoré prepínač nevypína" bez `busy`/`awaitIdle` a `dbOrNull` | áno | `SPOLOCNE.md`, odsek „Prestavby s rovnakým správaním": `busy`/`awaitIdle` v `ClipIndexer` a `ClipMlModels` (test: statický test R57/R61 v `LegacyAccessTest`) a `LegacyClipIndex.dbOrNull` namiesto `ClipDatabase.getInstance` (test: `LegacyRoomTest` 1, doplnený o snímku `inputs = null`, h2-6 Testy, F.6) |

### Piate kolo (8. 12. 2026)

Kontrola štvrtého kola (`diag/siglip2/kontrola-kolo4.json`: 1× P2, 2× P3) a rozhodnutia R64–R66
(`rozhodnutia-veduceho.md` kap. 13, so spresnením R65 na konci kapitoly). Vedúci prijal všetky tri nálezy. Kde sa
návrh opravy v náleze líši od kapitoly 13, platí kapitola 13. Každý nález overený v textoch; `IndexingService`
(`autoTasks`, `runClip`, `runClipMl`, `modelDownloadOk`) v strome `6cde62900`; verzia Room 2.8.4 v
`gradle/libs.versions.toml`.

| Položka | Čo sa kde zmenilo |
|---|---|
| Nález 1 P2 doslovné R62 (b) zavrie aj čerstvú neotvorenú inštanciu → **R64** | h2-2 bod 3 a Podklady (podmienka `uložená.isOpen && !súbor.exists()`, aj v rýchlej ceste; čerstvá inštancia bez zmeny; čo overil vedúci v Room 2.8.4), Čo vrátiť; h2-4 bod 1 (to isté, náhradné riešenie príznakom z `RoomDatabase.Callback.onOpen`, test sa neoslabuje), Podklady, Čo vrátiť; h2-4 Testy `T/ui/H2SearchIndexHealRoomTest.kt` rozpísaný na prípady (2a) bez dotazu `===` a prvá inštancia nie je zavretá, (2b) po `putMeta` `===`, (3) po dotaze a `deleteDatabase` iný objekt; h2-6 Východiskový stav a bod 11; `SPOLOCNE.md` brána; A.6 (kód aj text), B.6 bod 0, F.2, F.4, H |
| Nález 2 P3 počas návratu ide služba starou cestou → **R65** (so spresnením) | h2-5 Cieľ (veta o N1 platí aj počas návratu), Podklady, 8.2 (`autoTasks`: blok hľadania za `if (!(ENABLED && cancelling))`, `legacyAuto` sa nevolá), 8.5 (`runClip`), 8.6 (`runClipMl`, celá vetva `ENABLED` vypísaná), 8.7 (`runClipUpgrade` krok 2), spoločný odsek R65 s rizikom, statický test R65 v `IndexTaskListsTest`, Čo vrátiť (odchýlky, `not_verified`, pre H2-6); h2-4 bod 6 (kto číta `cancelling`); h2-6 Podklady, Východiskový stav, bod 11; `SPOLOCNE.md` „Prestavby s rovnakým správaním"; A.8 (kód aj text), A.12, B.6 bod 0, C (pravidlo „Návrat"), F.5 (test a riziko), G.2, H |
| Nález 3 P3 `STOPPED` zo sťahovania sa hlási ako chyba → **R66** | h2-5 bod 2 krok 4 (`STOPPED` → `count = 0`, `error` ostane `null`, `onDone(0)` za `finally`, krok 12 sa nevolá; veta „služba ho podľa `run.gen` nehlási ako chybu" vypustená), Podklady, statický test v `SearchIndexerRulesTest` (vetva `STOPPED` bez `error =`), Čo vrátiť; A.11 bod 2, F.5 |
| Odkazy na rozhodnutia | „R1–R63 (vrátane kap. 10–12)" → „R1–R66 (vrátane kap. 10–13)" v `SPOLOCNE.md` (Záväzné podklady 1) a v hlavičke tohto návrhu; R33–R66 a kap. 7–13 v úvode tejto kapitoly. Historické riadky tabuliek ostávajú |
| „Otvorené pre vedúceho po štvrtom kole" | nahradené vetou, že obe veci uzavreli R64 a R65 a tretí nález R66 |

### Po kontrole piateho kola (8. 12. 2026, zapísal vedúci)

Nezávislá kontrola piateho kola (`diag/siglip2/kontrola-kolo5.json`): verdikt ok, 3× P3. Rozhodnutia R67–R69
(`rozhodnutia-veduceho.md` kap. 14) a dve spresnenia textu zapísal vedúci priamo, bez ďalšieho kola.

| Položka | Čo sa kde zmenilo |
|---|---|
| P3 odkaz „ako dnes `ClipIndexer.index`" platí len pre `HeavyGate.Stopped` | h2-5 bod 2 krok 4 a A.11 bod 2: vzor z `ClipIndexer` sa pri `STOPPED` neberie |
| P3 `allTasks` počas návratu → **R67** | h2-5 Cieľ, 8.3 (blok za `if (!(ENABLED && cancelling))`), odsek „R65, R67 – návrat a služba", `IndexTaskListsTest`, Čo vrátiť; A.12, C, F.5 |
| Prázdna `clip.db` z čítania mimo služby → **R68** (prijaté riziko) | h2-5 odsek o návrate a `not_verified`; F.5 riziká |
| Súbežné `ensure` skončí potichu → **R69** (prijaté) | h2-5 bod 2 krok 4; A.11 bod 2; F.5 riziká |
| P3 bod 3: `cancelling` číta aj služba | h2-5 bod 3 |
| Odkazy na rozhodnutia | „R1–R66 (vrátane kap. 10–13)" → „R1–R69 (vrátane kap. 10–14)" v `SPOLOCNE.md` a v hlavičke tohto návrhu |
