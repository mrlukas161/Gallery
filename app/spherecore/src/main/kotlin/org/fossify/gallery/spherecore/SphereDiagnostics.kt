package org.fossify.gallery.spherecore

import org.json.JSONArray
import org.json.JSONObject

/**
 * Diagnostika fotoaparátu v relácii (session.json). Všetky polia sú voliteľné: staršie relácie ich nemajú
 * a skladač ich nepotrebuje. Slúžia na neskoršie overenie skutočného zorného poľa a ostrenia z reálneho telefónu.
 */
data class SphereCamSpec(
    val id: String,
    val focalMm: Double,
    /** Rozmer snímača v mm po zohľadnení aktívnej oblasti. */
    val sensorWmm: Double,
    val sensorHmm: Double,
    /** Logická multikamera (zastrešuje viac fyzických objektívov). */
    val logical: Boolean = false,
)

/** Fotoaparát pre celú reláciu: použitá kamera, zadné kamery telefónu a zvolený objektív a hustota bodov. */
data class SphereCameraDiag(
    val cameraId: String? = null,
    val backCameras: List<SphereCamSpec> = emptyList(),
    /** Kľúč čipu objektívu ("uw", "1x", "2x", "tele"). */
    val lensChip: String? = null,
    val zoomRatio: Double? = null,
    /** Názov hustoty bodov (STANDARD, DETAILED). */
    val density: String? = null,
    val targetCount: Int? = null,
)

/** Výsledok snímania jedného záberu (CaptureResult); chýbajúce hodnoty sú null. */
data class SphereShotDiag(
    /** "still" = výsledok samotného záberu, "preview" = posledný výsledok náhľadu v okamihu spúšte. */
    val source: String,
    val focalMm: Double? = null,
    val zoomRatio: Double? = null,
    /** SCALER_CROP_REGION: ľavý, horný okraj, šírka, výška (px aktívnej oblasti snímača). */
    val cropRegion: List<Int>? = null,
    val exposureNs: Long? = null,
    val iso: Int? = null,
    /** LENS_FOCUS_DISTANCE v dioptriách (0 = nekonečno). */
    val focusDiopters: Double? = null,
    /** CONTROL_AF_STATE (napr. 4 = FOCUSED_LOCKED). */
    val afState: Int? = null,
    val physicalId: String? = null,
    /** LENS_DISTORTION (5 koeficientov), ak ho kamera hlási. */
    val distortion: List<Double>? = null,
    /** LENS_INTRINSIC_CALIBRATION (fx, fy, cx, cy, s), ak ju kamera hlási. */
    val intrinsics: List<Double>? = null,
)

/** Zápis a čítanie diagnostiky; neplatné alebo chýbajúce údaje sa pri čítaní ticho vynechajú. */
object SphereDiagJson {
    fun camera(d: SphereCameraDiag): JSONObject {
        val o = JSONObject()
        d.cameraId?.let { o.put("cameraId", it) }
        val arr = JSONArray()
        for (c in d.backCameras) {
            val co = JSONObject().put("id", c.id).put("logical", c.logical)
            putFinite(co, "focalMm", c.focalMm)
            putFinite(co, "sensorWmm", c.sensorWmm)
            putFinite(co, "sensorHmm", c.sensorHmm)
            arr.put(co)
        }
        o.put("backCameras", arr)
        d.lensChip?.let { o.put("lensChip", it) }
        d.zoomRatio?.let { putFinite(o, "zoomRatio", it) }
        d.density?.let { o.put("density", it) }
        d.targetCount?.let { o.put("targetCount", it) }
        return o
    }

    fun cameraFrom(o: JSONObject): SphereCameraDiag {
        val arr = o.optJSONArray("backCameras")
        val cams = ArrayList<SphereCamSpec>()
        if (arr != null) for (i in 0 until arr.length()) {
            val c = arr.optJSONObject(i) ?: continue
            cams.add(
                SphereCamSpec(
                    id = c.optString("id", ""),
                    focalMm = c.optDouble("focalMm", Double.NaN),
                    sensorWmm = c.optDouble("sensorWmm", Double.NaN),
                    sensorHmm = c.optDouble("sensorHmm", Double.NaN),
                    logical = c.optBoolean("logical", false),
                )
            )
        }
        return SphereCameraDiag(
            cameraId = optString(o, "cameraId"),
            backCameras = cams,
            lensChip = optString(o, "lensChip"),
            zoomRatio = optDouble(o, "zoomRatio"),
            density = optString(o, "density"),
            targetCount = if (o.has("targetCount")) o.optInt("targetCount") else null,
        )
    }

    fun shot(d: SphereShotDiag): JSONObject {
        val o = JSONObject().put("source", d.source)
        d.focalMm?.let { putFinite(o, "focalMm", it) }
        d.zoomRatio?.let { putFinite(o, "zoomRatio", it) }
        d.cropRegion?.let { o.put("cropRegion", JSONArray(it)) }
        d.exposureNs?.let { o.put("exposureNs", it) }
        d.iso?.let { o.put("iso", it) }
        d.focusDiopters?.let { putFinite(o, "focusDiopters", it) }
        d.afState?.let { o.put("afState", it) }
        d.physicalId?.let { o.put("physicalId", it) }
        d.distortion?.let { putDoubles(o, "distortion", it) }
        d.intrinsics?.let { putDoubles(o, "intrinsics", it) }
        return o
    }

    fun shotFrom(o: JSONObject): SphereShotDiag = SphereShotDiag(
        source = o.optString("source", ""),
        focalMm = optDouble(o, "focalMm"),
        zoomRatio = optDouble(o, "zoomRatio"),
        cropRegion = o.optJSONArray("cropRegion")?.let { a -> List(a.length()) { a.optInt(it) } },
        exposureNs = if (o.has("exposureNs")) o.optLong("exposureNs") else null,
        iso = if (o.has("iso")) o.optInt("iso") else null,
        focusDiopters = optDouble(o, "focusDiopters"),
        afState = if (o.has("afState")) o.optInt("afState") else null,
        physicalId = optString(o, "physicalId"),
        distortion = optDoubles(o, "distortion"),
        intrinsics = optDoubles(o, "intrinsics"),
    )

    /** Čítanie bez výnimky: poškodená diagnostika nesmie zabrániť načítaniu relácie. */
    fun cameraOrNull(o: JSONObject?): SphereCameraDiag? = o?.let { runCatching { cameraFrom(it) }.getOrNull() }

    fun shotOrNull(o: JSONObject?): SphereShotDiag? = o?.let { runCatching { shotFrom(it) }.getOrNull() }

    private fun putFinite(o: JSONObject, key: String, v: Double) {
        if (v.isFinite()) o.put(key, v)
    }

    private fun putDoubles(o: JSONObject, key: String, v: List<Double>) {
        if (v.all { it.isFinite() }) o.put(key, JSONArray(v))
    }

    private fun optString(o: JSONObject, key: String): String? = if (o.has(key)) o.optString(key) else null

    private fun optDouble(o: JSONObject, key: String): Double? =
        if (o.has(key)) o.optDouble(key).takeIf { it.isFinite() } else null

    private fun optDoubles(o: JSONObject, key: String): List<Double>? =
        o.optJSONArray(key)?.let { a -> List(a.length()) { a.optDouble(it) } }
}
