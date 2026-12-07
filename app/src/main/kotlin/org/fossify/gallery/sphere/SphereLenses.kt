package org.fossify.gallery.sphere

import org.fossify.gallery.spherecore.SphereCamSpec
import org.fossify.gallery.spherecore.SphereCameraDiag
import kotlin.math.abs
import kotlin.math.ceil
import kotlin.math.tan

/** Zadná kamera z charakteristík: ohnisko a rozmer snímača v mm (po zohľadnení aktívnej oblasti). */
data class CamSpec(
    val id: String,
    val focalMm: Double,
    val sensorWmm: Double,
    val sensorHmm: Double,
    /** Logická multikamera (zastrešuje viac fyzických objektívov). */
    val logical: Boolean = false,
) {
    val fov: LensFov.Fov? get() = LensFov.fromSensor(focalMm, sensorWmm, sensorHmm)
}

/** Čip objektívu: kľúč na zapamätanie, popisok („0,6×"), priblíženie CameraX a zorné pole záberu na výšku. */
data class LensChip(val key: String, val label: String, val zoom: Double, val fov: LensFov.Fov)

/** Zorné pole pri priblížení 1,0 a odkiaľ sa zistilo (ukladá sa do relácie). */
data class BaseFov(val fov: LensFov.Fov, val source: String)

/**
 * Výber objektívov pre Sféru (čistý Kotlin, bez Androidu): ktoré čipy telefón naozaj má, aké majú priblíženie
 * a zorné pole, a zorné pole objektívu aktívneho pri priblížení 1,0.
 */
object SphereLenses {
    const val KEY_UW = "uw"
    const val KEY_MAIN = "1x"
    const val KEY_2X = "2x"
    const val KEY_TELE = "tele"

    const val SOURCE_ACTIVE = "active_physical"
    const val SOURCE_RESULT = "capture_result"
    const val SOURCE_CHARACTERISTICS = "characteristics"
    const val SOURCE_ASSUMED = "assumed"

    /** Ultraširoký čip, keď logická kamera dovolí priblíženie pod túto hodnotu. */
    const val UW_MAX_ZOOM = 0.95
    const val ZOOM_2X = 2.0
    const val TELE_MIN_MAX_ZOOM = 3.0

    /**
     * Čipy 2× a tele sa v 0.68 neponúkajú: zložená guľa má najviac 8192 px na šírku
     * (SphereStitchService.outWidthForDevice) a toľko detailu zachytí už hlavný objektív. 2× a tele (104–238
     * záberov) by nepridali ostrosť, len čas snímania a skladania, a príznaky všetkých záberov by sa nemuseli
     * zmestiť do pamäte appky. Vrátia sa s väčším výstupom („Sféra HD"); kód 2×/tele ostáva pripravený.
     */
    const val LONG_LENSES = false

    /** Tele: fyzická kamera s ohniskom aspoň toľkokrát dlhším než hlavný objektív. */
    const val TELE_MIN_RATIO = 2.2

    /** Ohnisko z výsledku snímania patrí fyzickej kamere, ak sa líši najviac o 3 %. */
    const val FOCAL_MATCH = 0.03

    /** Odhad času: mierenie, ustálenie, držanie a záber na jeden bod (s). */
    const val SECONDS_PER_TARGET = 3.2
    private const val SECONDS_PER_MINUTE = 60.0
    private const val LABEL_STEPS = 10.0

    /**
     * Zorné pole objektívu aktívneho pri priblížení 1,0. Poradie: aktívna fyzická kamera (z výsledku snímania),
     * ohnisko z výsledku snímania (snímač podľa fyzickej kamery s rovnakým ohniskom, inak logickej),
     * charakteristiky logickej kamery (prvé ohnisko), odhad.
     */
    fun resolveBase(
        activePhysicalId: String?,
        resultFocalMm: Double?,
        logical: CamSpec?,
        cams: List<CamSpec>,
    ): BaseFov {
        val active = activePhysicalId?.let { id -> cams.firstOrNull { it.id == id && !it.logical } }?.fov
        if (active != null) return BaseFov(active, SOURCE_ACTIVE)
        val fromResult = resultFocalMm?.takeIf { it > 0 }?.let { f ->
            val sensor = cams.firstOrNull { !it.logical && abs(it.focalMm - f) <= f * FOCAL_MATCH } ?: logical
            sensor?.let { LensFov.fromSensor(f, it.sensorWmm, it.sensorHmm) }
        }
        if (fromResult != null) return BaseFov(fromResult, SOURCE_RESULT)
        val chars = logical?.fov
        if (chars != null) return BaseFov(chars, SOURCE_CHARACTERISTICS)
        return BaseFov(LensFov.ASSUMED, SOURCE_ASSUMED)
    }

    /**
     * Čipy podľa toho, čo telefón naozaj má: „0,6×" (ak sa dá priblížiť pod [UW_MAX_ZOOM]), „1×" vždy,
     * „2×" (ak maxZoom ≥ 2), tele (ak maxZoom ≥ 3 a existuje fyzická kamera s ohniskom ≥ [TELE_MIN_RATIO]×
     * hlavného; popisok podľa skutočného pomeru). 2× a tele len pri `longLenses` (predvolene [LONG_LENSES]).
     */
    fun chips(
        minZoom: Double,
        maxZoom: Double,
        base: LensFov.Fov,
        cams: List<CamSpec>,
        longLenses: Boolean = LONG_LENSES,
    ): List<LensChip> {
        val out = ArrayList<LensChip>()
        fun add(key: String, zoom: Double) = out.add(LensChip(key, label(zoom), zoom, LensFov.withZoom(base, zoom)))
        if (minZoom > 0 && minZoom < UW_MAX_ZOOM) add(KEY_UW, minZoom)
        add(KEY_MAIN, 1.0)
        if (!longLenses) return out
        if (maxZoom >= ZOOM_2X) add(KEY_2X, ZOOM_2X)
        val tele = teleRatio(base, cams)
        if (tele != null && maxZoom >= TELE_MIN_MAX_ZOOM) add(KEY_TELE, minOf(tele, maxZoom))
        return out
    }

    /** Pomer ohniska najbližšej fyzickej tele kamery k hlavnému objektívu (podľa zorného poľa), null = žiadna. */
    fun teleRatio(base: LensFov.Fov, cams: List<CamSpec>): Double? {
        val baseTan = tan(Math.toRadians(base.hDeg / 2))
        return cams.asSequence()
            .filter { !it.logical }
            .mapNotNull { it.fov }
            .map { baseTan / tan(Math.toRadians(it.hDeg / 2)) }
            .filter { it >= TELE_MIN_RATIO }
            .minOrNull()
    }

    /**
     * Objektív a hustotu bodov smie používateľ zmeniť len pred prvým záberom a nie počas jeho ukladania: inak by sa
     * do relácie zapísalo zorné pole iného objektívu, než ktorým bol prvý záber nafotený.
     */
    fun canChangePlan(framesEmpty: Boolean, busy: Boolean): Boolean = framesEmpty && !busy

    /** Zapamätaný čip, ak ho telefón má, inak „1×". */
    fun pick(chips: List<LensChip>, savedKey: String?): LensChip =
        chips.firstOrNull { it.key == savedKey } ?: chips.first { it.key == KEY_MAIN }

    /** „0,6×", „1×", „2,6×" – na jedno desatinné miesto, celé čísla bez desatinnej časti. */
    fun label(zoom: Double): String {
        val tenths = Math.round(zoom * LABEL_STEPS)
        val whole = tenths / LABEL_STEPS.toLong()
        val frac = tenths % LABEL_STEPS.toLong()
        return if (frac == 0L) "$whole×" else "$whole,$frac×"
    }

    /** Diagnostika fotoaparátu do relácie: použitá kamera, zadné kamery, zvolený čip, priblíženie a body. */
    fun cameraDiag(
        cameraId: String?,
        cams: List<CamSpec>,
        chipKey: String,
        zoom: Double,
        density: String,
        targets: Int,
    ): SphereCameraDiag = SphereCameraDiag(
        cameraId = cameraId,
        backCameras = cams.map { SphereCamSpec(it.id, it.focalMm, it.sensorWmm, it.sensorHmm, it.logical) },
        lensChip = chipKey,
        zoomRatio = zoom,
        density = density,
        targetCount = targets,
    )

    /** Odhad dĺžky snímania v celých minútach (aspoň 1). */
    fun estimateMinutes(targets: Int): Int =
        ceil(targets * SECONDS_PER_TARGET / SECONDS_PER_MINUTE).toInt().coerceAtLeast(1)
}

/**
 * Zvolené priblíženie musí platiť aj po opätovnom pripojení kamery (CameraX ho pri onStop vynuluje).
 * Kým kamera nové priblíženie nepotvrdí a po pripojení sa znova nezamkne expozícia, záber sa nespustí.
 * Každá požiadavka má poradové číslo; potvrdenie staršej požiadavky sa ignoruje.
 */
class CameraGate {
    var zoom = 1.0
        private set
    var zoomConfirmed = false
        private set

    /** Po pripojení kamery treba znova zamknúť expozíciu a vyváženie bielej. */
    var relockPending = false
        private set
    private var token = 0
    private var failures = 0

    val ready: Boolean get() = zoomConfirmed && !relockPending

    /** Nastavenie priblíženia opakovane zlyhalo a ďalší pokus sa sám nespustí (pomôže [retry]). */
    val stalled: Boolean get() = !zoomConfirmed && failures > MAX_RETRIES

    fun isCurrent(t: Int) = t == token

    /** Nová požiadavka na priblíženie; vráti jej číslo. */
    fun requestZoom(z: Double): Int {
        zoom = z
        zoomConfirmed = false
        return ++token
    }

    /** Nová voľba objektívu: čerstvé pokusy o nastavenie priblíženia. */
    fun selectZoom(z: Double): Int {
        failures = 0
        return requestZoom(z)
    }

    /** Výsledok nastavenia priblíženia z kamery. */
    fun zoomResult(t: Int, ok: Boolean) {
        if (t == token && ok) {
            zoomConfirmed = true
            failures = 0
        }
    }

    /** Nastavenie priblíženia zlyhalo: true = skúsiť znova, false = vzdať to (kým nepríde [retry]). */
    fun zoomFailed(): Boolean = failures++ < MAX_RETRIES

    /** Ručný nový pokus po vzdaní ([stalled]): vráti číslo požiadavky. */
    fun retry(): Int = selectZoom(zoom)

    /** Kamera sa (znova) otvorila: priblíženie sa nastaví znova (vráti číslo požiadavky), zámky treba obnoviť. */
    fun cameraOpened(exposureLocked: Boolean): Int {
        relockPending = exposureLocked
        return selectZoom(zoom)
    }

    /**
     * Kamera sa zavrela (pozadie, odpojenie): kým sa znova neotvorí a nepotvrdí priblíženie, nefotí sa.
     * Pri 1× by to inak nepostrehlo [zoomObserved] (vynulované priblíženie = zvolené).
     */
    fun cameraClosed() {
        zoomConfirmed = false
        token++ // neskorý výsledok starej požiadavky už bránu neotvorí
    }

    /** Kamera hlási iné priblíženie, než je potvrdené (napr. po vynulovaní): vráti číslo novej požiadavky. */
    fun zoomObserved(ratio: Double): Int? =
        if (zoomConfirmed && abs(ratio - zoom) > ZOOM_TOLERANCE) requestZoom(zoom) else null

    fun relocked() {
        relockPending = false
    }

    companion object {
        const val ZOOM_TOLERANCE = 0.02

        /** Koľkokrát sa nastavenie priblíženia samo zopakuje, kým sa to vzdá. */
        const val MAX_RETRIES = 3
    }
}
