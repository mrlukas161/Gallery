package org.fossify.gallery.sync

import android.content.Context
import fi.iki.elonen.NanoHTTPD.IHTTPSession
import fi.iki.elonen.NanoHTTPD.Response
import fi.iki.elonen.NanoHTTPD.Response.Status
import org.fossify.gallery.faces.GeoDatabase
import org.fossify.gallery.faces.OcrDatabase
import org.fossify.gallery.helpers.DocClassifier
import org.json.JSONArray
import org.json.JSONObject

// GET /api/textsearch?q=&limit=  a  GET /api/docs  — nad OCR databázou appky (ocr.db). Do PC ide len
// zoznam výsledkov s úryvkom, nikdy celý text. Hľadaný text sa nezapisuje nikam (viď maskParams).
class ServerText(
    private val appContext: Context,
    private val index: () -> Map<Long, MediaServer.Item>,
) {
    private fun pathToId(): HashMap<String, Long> {
        val idx = index()
        val m = HashMap<String, Long>(idx.size * 2)
        idx.values.forEach { if (it.path.isNotEmpty()) m[it.path] = it.id }
        return m
    }

    fun textSearch(session: IHTTPSession): Response {
        val tokens = TextSearchLogic.tokens(Http.param(session, "q"))
        if (tokens.isEmpty()) return Http.error(Status.BAD_REQUEST, "empty q")
        val limit = TextSearchLogic.clampLimit(Http.param(session, "limit"))
        val byPath = pathToId()
        val dao = OcrDatabase.getInstance(appContext).OcrDao()
        val results = JSONArray()
        // riadky s textom (len pár tisíc); zhoda v Kotline po normalizácii oboch strán
        for (r in dao.getAllForDocs()) {
            if (results.length() >= limit) break
            val id = byPath[r.path] ?: continue
            val snip = TextSearchLogic.searchSnippet(r.text, tokens) ?: continue
            results.put(JSONObject().put("id", id).put("snip", snip))
        }
        val indexed = dao.getIndexedPaths().count { it in byPath }
        val o = JSONObject().put("results", results).put("indexed", indexed).put("total", byPath.size)
        return Http.json(Status.OK, o)
    }

    // skupiny dokladov ako v albume Dokumenty (DocClassifier nad ocr.db)
    fun docs(): Response {
        val byPath = pathToId()
        val groups = HashMap<DocClassifier.Kind, MutableList<Long>>()
        for (d in DocClassifier.loadAll(appContext)) {
            val id = byPath[d.path] ?: continue
            groups.getOrPut(d.kind) { ArrayList() }.add(id)
        }
        val arr = JSONArray()
        val order = listOf(
            DocClassifier.Kind.RECEIPT to "receipt", DocClassifier.Kind.DOCUMENT to "document",
            DocClassifier.Kind.ID_CARD to "id", DocClassifier.Kind.SCREENSHOT to "screenshot",
        )
        for ((kind, key) in order) {
            val ids = groups[kind] ?: continue
            arr.put(
                JSONObject().put("key", key).put("label", DocClassifier.label(appContext, kind))
                    .put("ids", JSONArray(ids)),
            )
        }
        return Http.json(Status.OK, JSONObject().put("groups", arr))
    }

    // Poloha z geo.db (EXIF GPS prečítané indexerom appky); v pamäti, obnova najviac raz za TTL.
    // Žiadne čítanie súborov pri /api/list.
    private val geoLock = Any()

    @Volatile private var geo: Map<String, Pair<Double, Double>> = emptyMap()

    @Volatile private var geoAt = 0L

    private fun geoMap(): Map<String, Pair<Double, Double>> {
        val now = System.currentTimeMillis()
        if (geoAt != 0L && now - geoAt < GEO_TTL_MS) return geo
        synchronized(geoLock) {
            if (geoAt != 0L && now - geoAt < GEO_TTL_MS) return geo
            geo = try {
                val m = HashMap<String, Pair<Double, Double>>()
                for (g in GeoDatabase.getInstance(appContext).GeoDao().getGeotagged()) {
                    TextSearchLogic.geoOrNull(g.lat, g.lon, g.hasGeo)?.let { m[g.path] = it }
                }
                m
            } catch (e: Throwable) {
                emptyMap()
            }
            geoAt = System.currentTimeMillis()
            return geo
        }
    }

    fun geoOf(path: String): Pair<Double, Double>? = geoMap()[path]

    fun hasGeo(): Boolean = geoMap().isNotEmpty()

    // počet fotiek s polohou: je v ETagu zoznamu, aby PC po doplnení polôh nedostal starú odpoveď 304
    fun geoCount(): Int = geoMap().size

    fun hasText(): Boolean = try {
        OcrDatabase.getInstance(appContext).OcrDao().count() > 0
    } catch (e: Throwable) {
        false
    }

    private companion object {
        const val GEO_TTL_MS = 60_000L
    }
}
