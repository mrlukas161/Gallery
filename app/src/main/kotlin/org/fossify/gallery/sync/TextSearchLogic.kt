package org.fossify.gallery.sync

import java.text.Normalizer
import kotlin.math.roundToLong

// Čistá logika hľadania v texte fotiek (OCR) a polohy pre PC web: normalizácia, zhoda viacerých slov,
// úryvok, zaokrúhlenie súradníc. Bez Androidu, aby sa dala testovať na JVM.
object TextSearchLogic {
    const val SNIP_MAX = 120
    const val MAX_QUERY_LEN = 200
    const val MAX_TOKENS = 8
    const val DEFAULT_LIMIT = 300
    const val MAX_LIMIT = 1000
    private val MARKS = Regex("\\p{Mn}+")
    private val WS = Regex("\\s+")

    // malé písmená + bez diakritiky (NFD)
    fun normalize(s: String): String =
        MARKS.replace(Normalizer.normalize(s.lowercase(), Normalizer.Form.NFD), "")

    // slová hľadaného textu (normalizované, unikátne, v poradí); prázdne = neplatný dopyt
    fun tokens(q: String?): List<String> {
        if (q == null) return emptyList()
        return WS.split(normalize(q.take(MAX_QUERY_LEN)).trim()).filter { it.isNotEmpty() }
            .distinct().take(MAX_TOKENS)
    }

    // všetky slová musia byť v (už normalizovanom) texte
    fun matchesAll(normText: String, tokens: List<String>): Boolean =
        tokens.isNotEmpty() && tokens.all { normText.contains(it) }

    fun clampLimit(raw: String?): Int = (raw?.toIntOrNull() ?: DEFAULT_LIMIT).coerceIn(1, MAX_LIMIT)

    // Normalizovaný text + pre každý jeho znak index do pôvodného textu (normalizácia môže meniť dĺžku)
    class Mapped(val norm: String, val origIdx: IntArray)

    fun normalizeMapped(text: String): Mapped {
        val sb = StringBuilder(text.length)
        val idx = ArrayList<Int>(text.length)
        var i = 0
        while (i < text.length) {
            val cp = text.codePointAt(i)
            val len = Character.charCount(cp)
            val n = normalize(text.substring(i, i + len))
            for (ch in n) {
                sb.append(ch)
                idx.add(i)
            }
            i += len
        }
        return Mapped(sb.toString(), idx.toIntArray())
    }

    // Zhoda: null = nezodpovedá (aspoň jedno slovo chýba); inak úryvok okolo prvej zhody
    fun searchSnippet(text: String, tokens: List<String>): String? {
        if (tokens.isEmpty() || text.isEmpty()) return null
        val m = normalizeMapped(text)
        if (!matchesAll(m.norm, tokens)) return null
        val at = m.norm.indexOf(tokens[0])
        val origPos = if (at in m.origIdx.indices) m.origIdx[at] else 0
        return snippet(text, origPos)
    }

    // úryvok najviac SNIP_MAX znakov okolo pozície, biele znaky zlúčené, „…“ na odseknutých koncoch
    fun snippet(text: String, pos: Int): String {
        val flat = WS.replace(text, " ")
        // pozícia v pôvodnom texte -> v zlúčenom (zlúčenie skracuje len bielych-znakové behy)
        val p = WS.replace(text.substring(0, pos.coerceIn(0, text.length)), " ").length.coerceIn(0, flat.length)
        if (flat.trim().length <= SNIP_MAX) return flat.trim()
        val body = SNIP_MAX - 2 // rezerva na „…“ na oboch stranách
        var start = (p - body / 3).coerceAtLeast(0)
        var end = (start + body).coerceAtMost(flat.length)
        start = (end - body).coerceAtLeast(0)
        var s = flat.substring(start, end).trim()
        if (start > 0) s = "…$s"
        if (end < flat.length) s = "$s…"
        return s.take(SNIP_MAX)
    }

    // súradnica na 5 desatinných miest (~1 m); neplatná/nulová poloha = null
    fun round5(v: Double): Double = (v * 100000.0).roundToLong() / 100000.0

    fun geoOrNull(lat: Double, lon: Double, hasGeo: Boolean): Pair<Double, Double>? {
        if (!hasGeo || lat.isNaN() || lon.isNaN()) return null
        if (lat !in -90.0..90.0 || lon !in -180.0..180.0) return null
        return round5(lat) to round5(lon)
    }

    // parametre, ktoré sa nesmú dostať do zoznamu pomalých požiadaviek (hľadaný text)
    private val PRIVATE_PARAMS = setOf("q", "token")
    fun maskParams(params: Map<String, List<String>>): String =
        params.filterKeys { it != "token" }.entries.joinToString("&") { (k, v) ->
            if (k in PRIVATE_PARAMS) "$k=*" else "$k=${v.firstOrNull().orEmpty()}"
        }
}
