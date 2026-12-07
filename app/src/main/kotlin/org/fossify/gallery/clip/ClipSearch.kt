package org.fossify.gallery.clip

import android.content.Context
import org.fossify.gallery.helpers.IdleCloser
import org.fossify.gallery.helpers.IndexStatus

// CLIP sémantické hľadanie: text dopyt -> 512-dim vektor -> kosínus voči uloženým obrázkovým vektorom.
// Enkodéry (text session, multilingválny model) a vektory fotiek sa držia v pamäti len počas hľadania:
// IDLE_MS po poslednom hľadaní sa zavrú a cache vektorov sa uvoľní (IdleCloser), ďalšie hľadanie ich
// znova lenivo načíta. Zatvorenie nikdy nepreruší prebiehajúce hľadanie (počítadlo používania).
// Ak modely nie sú stiahnuté, vráti prázdne s dôvodom v stave (DescriptionStatus), bez záťaže.
object ClipSearch {
    private const val IDLE_MS = 2 * 60 * 1000L

    // Jedna „relácia“ hľadania: všetko, čo sa po nečinnosti uvoľní naraz. Drží len applicationContext.
    private class Session(private val app: Context) {
        private var enc: ClipEncoder? = null
        private var mlEnc: ClipMlEncoder? = null

        @Volatile
        var cache: List<Pair<String, FloatArray>>? = null

        @Volatile
        var cacheSize = -1

        @Synchronized
        fun encoder(): ClipEncoder = enc ?: ClipEncoder(app).also { enc = it }

        @Synchronized
        fun mlEncoder(): ClipMlEncoder = mlEnc ?: ClipMlEncoder(app).also { mlEnc = it }

        // „Nájsť podobné fotky": vektor otvorenej fotky z clip.db porovnaný s ostatnými (rovnaká cache vektorov
    // ako hľadanie, po nečinnosti sa uvoľní); prvých topN po filtri accept, od najpodobnejšej, bez fotky samotnej.
    fun similar(context: Context, path: String, accept: (String) -> Boolean, topN: Int): List<String> = try {
        val row = ClipDatabase.getInstance(context).ClipDao().getByPath(path)
        if (row == null) {
            emptyList()
        } else {
            val query = ClipEncoder.toFloats(row.embedding)
            closer(context).use { s ->
                DescriptionLogic.similarTo(path, query, vectors(context, s), accept, topN).map { it.path }
            } ?: emptyList()
        }
    } catch (ignored: Exception) {
        emptyList()
    }

    fun invalidate() {
            cache = null
            cacheSize = -1
        }

        // volá IdleCloser, keď sessiu nikto nepoužíva
        @Synchronized
        fun close() {
            enc?.close()
            mlEnc?.close()
            enc = null
            mlEnc = null
            invalidate()
        }
    }

    @Volatile
    private var closer: IdleCloser<Session>? = null

    private fun closer(context: Context): IdleCloser<Session> {
        closer?.let { return it }
        val app = context.applicationContext
        return synchronized(this) {
            closer ?: IdleCloser(IDLE_MS, open = { Session(app) }, close = { it.close() }).also { closer = it }
        }
    }

    // Viacjazyčný model sa použije, keď je stiahnutý a dopyt má slovo mimo slovníka — aj keď ho používateľ
    // ručne nezapol; len výslovné vypnutie v Nastaveniach (clip_ml = false) ho vynechá.
    private fun mlAllowed(context: Context): Boolean =
        context.getSharedPreferences("galeria_faces", Context.MODE_PRIVATE).getBoolean("clip_ml", true) &&
            ClipMlModels.present(context)

    // uvoľní multilingválny model z pamäte (~500 MB) — volať pri vypnutí režimu alebo po stiahnutí
    // nového modelu; zatvorí sa celé hľadanie (hneď, alebo keď dobehne prebiehajúce hľadanie)
    fun releaseMl() {
        release()
    }

    // onTrimMemory: enkodéry aj cache vektorov preč (bezpečné aj počas hľadania)
    fun release() {
        closer?.release()
    }

    private fun vectors(context: Context, s: Session): List<Pair<String, FloatArray>> {
        val dao = ClipDatabase.getInstance(context).ClipDao()
        val cnt = dao.count()
        val c = s.cache
        if (c != null && cnt == s.cacheSize) return c
        val list = dao.getAll().map { it.path to ClipEncoder.toFloats(it.embedding) }
        s.cache = list
        s.cacheSize = cnt
        return list
    }

    // Všetky fotky nad prahom zoradené podľa podobnosti (top-N vyberá volajúci až po filtri viditeľnosti)
    // a stav: chýbajúci model, prázdny index, spracovaných X z N, nepreložené slová, použitý model.
    fun search(context: Context, query: String, minCos: Float): DescriptionOutcome {
        val q = query.trim()
        if (q.length < 2) return DescriptionOutcome.empty(DescriptionStatus.State.NOT_RUN)
        val en = ClipModels.textualPresent(context)
        val ml = mlAllowed(context)
        if (!en && !ml) return DescriptionOutcome.empty(DescriptionStatus.State.MODEL_MISSING)
        return try {
            closer(context).use { s -> searchIn(context, s, q, en, ml, minCos) }
                ?: DescriptionOutcome.empty(DescriptionStatus.State.MODEL_FAILED)
        } catch (ignored: Exception) {
            DescriptionOutcome.empty(DescriptionStatus.State.ERROR)
        }
    }

    private fun searchIn(
        context: Context, s: Session, q: String, en: Boolean, ml: Boolean, minCos: Float,
    ): DescriptionOutcome {
        val enc = s.encoder()
        val tr = SkEnDict.get(context).translate(q) { enc.knowsWord(it) }
        val order = DescriptionLogic.modelOrder(tr.unknown.isEmpty(), en, ml)
        var used: TextModel? = null
        var qv: FloatArray? = null
        for (model in order) {
            qv = encode(s, model, q, tr.text)
            if (qv != null) {
                used = model
                break
            }
        }
        val status = DescriptionStatus(
            DescriptionStatus.State.MODEL_FAILED,
            unknownWords = tr.unknown,
            multilingual = used == TextModel.MULTILINGUAL,
        )
        val qVec = qv ?: return DescriptionOutcome(emptyList(), status)
        val vecs = vectors(context, s)
        val allowed = IndexStatus.allowedPhotos(context)
        if (vecs.isEmpty()) {
            val empty = status.copy(state = DescriptionStatus.State.INDEX_EMPTY, total = allowed.size)
            return DescriptionOutcome(emptyList(), empty)
        }
        val indexed = DescriptionLogic.coverage(vecs.map { it.first }, allowed)
        return DescriptionOutcome(
            DescriptionLogic.rank(vecs, qVec, minCos),
            status.copy(state = DescriptionStatus.State.OK, indexed = indexed, total = allowed.size),
        )
    }

    // viacjazyčný model dostane pôvodný dopyt (s diakritikou), anglický preklad zo slovníka
    private fun encode(s: Session, model: TextModel, query: String, english: String): FloatArray? = when (model) {
        TextModel.MULTILINGUAL -> s.mlEncoder().let { if (it.ready()) it.encodeText(query) else null }
        TextModel.ENGLISH -> s.encoder().let { if (it.textualReady()) it.encodeText(english) else null }
    }

    // „Nájsť podobné fotky": vektor otvorenej fotky z clip.db porovnaný s ostatnými (rovnaká cache vektorov
    // ako hľadanie, po nečinnosti sa uvoľní); prvých topN po filtri accept, od najpodobnejšej, bez fotky samotnej.
    fun similar(context: Context, path: String, accept: (String) -> Boolean, topN: Int): List<String> = try {
        val row = ClipDatabase.getInstance(context).ClipDao().getByPath(path)
        if (row == null) {
            emptyList()
        } else {
            val query = ClipEncoder.toFloats(row.embedding)
            closer(context).use { s ->
                DescriptionLogic.similarTo(path, query, vectors(context, s), accept, topN).map { it.path }
            } ?: emptyList()
        }
    } catch (ignored: Exception) {
        emptyList()
    }

    fun invalidate() {
        closer?.ifOpen { it.invalidate() }
    }
}
