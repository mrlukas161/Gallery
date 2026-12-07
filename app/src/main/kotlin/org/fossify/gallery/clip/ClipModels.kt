package org.fossify.gallery.clip

import android.content.Context
import java.io.File
import java.net.HttpURLConnection
import java.net.URL

// Správa CLIP ONNX modelov: sťahovanie pri prvom použití do filesDir/clip/ (nie v APK).
// Model = Immich ViT-B/32 (OpenAI) — vizuál + text enkodér, 512-dim, opset 19.
object ClipModels {
    // Adresa = zdroj pripnutý na konkrétny commit (obsah sa pod ňou nezmení) + SHA-256 súboru (ModelChecksum).
    // Overené 12/2026: pôvodná prvá adresa s kvantovanými modelmi (IacobIonut01/Gallery) vracia 401 — vyradená.
    // Ostáva Immich ViT-B/32 (OpenAI). Vizuál a text sú z toho istého páru ako vektory fotiek v clip.db, takže
    // index ostáva platný; už stiahnuté modely (aj kvantované zo starej adresy) sa nezahadzujú ani nesťahujú znova.
    private class Source(val url: String, val sha256: String)

    private const val IMMICH = "https://huggingface.co/immich-app/ViT-B-32__openai/resolve/" +
        "a857c8de2c07bbcfa6646adfcf31b798845afa1e"
    private val VISUAL_URLS = listOf(
        Source("$IMMICH/visual/model.onnx", "33a3df41ceef21acdf371af00f6dd0456ec1f9eba24d03a7720f9c3734e40859"),
    )
    private val TEXTUAL_URLS = listOf(
        Source("$IMMICH/textual/model.onnx", "b80cf0af751533a6712d92247f0ddc0c95208748bc59a1a27f33e67be6864e3b"),
    )
    private const val VISUAL_MIN = 60_000_000L
    private const val TEXTUAL_MIN = 40_000_000L

    fun dir(context: Context): File = File(context.applicationContext.filesDir, "clip").apply { mkdirs() }
    fun visualFile(context: Context): File = File(dir(context), "visual.onnx")
    fun textualFile(context: Context): File = File(dir(context), "textual.onnx")

    fun visualPresent(context: Context): Boolean = visualFile(context).let { it.exists() && it.length() >= VISUAL_MIN }
    fun textualPresent(context: Context): Boolean = textualFile(context).let { it.exists() && it.length() >= TEXTUAL_MIN }
    fun bothPresent(context: Context): Boolean = visualPresent(context) && textualPresent(context)

    // Mobilné dáta / meraná sieť? Pred sťahovaním veľkých modelov (~150–580 MB) sa na takejto
    // sieti pýta potvrdenie — na WiFi sa sťahuje bez otázok.
    fun isMeteredNetwork(context: Context): Boolean = try {
        val cm = context.applicationContext
            .getSystemService(Context.CONNECTIVITY_SERVICE) as? android.net.ConnectivityManager
        cm?.isActiveNetworkMetered == true
    } catch (e: Throwable) {
        false
    }

    // stiahne chýbajúce modely; onProgress(fáza "1/2" / "2/2", percentá 0..100). Vráti true ak sú oba na mieste.
    fun ensure(context: Context, running: () -> Boolean, onProgress: (phase: String, pct: Int) -> Unit): Boolean {
        if (!visualPresent(context)) {
            if (!downloadAny(VISUAL_URLS, visualFile(context), VISUAL_MIN, running) { p -> onProgress("1/2", p) }) return false
        }
        if (!running()) return false
        if (!textualPresent(context)) {
            if (!downloadAny(TEXTUAL_URLS, textualFile(context), TEXTUAL_MIN, running) { p -> onProgress("2/2", p) }) return false
        }
        return bothPresent(context)
    }

    // vyskúša adresy po poradí; berie prvú, ktorá sa stiahne, má rozumnú veľkosť a sedí jej SHA-256
    private fun downloadAny(
        urls: List<Source>, dest: File, minSize: Long,
        running: () -> Boolean, onProgress: (Int) -> Unit,
    ): Boolean {
        for (u in urls) {
            if (!running()) return false
            if (download(u.url, u.sha256, dest, running, onProgress) && dest.length() >= minSize) return true
            try {
                if (dest.exists() && dest.length() < minSize) dest.delete()
            } catch (ignored: Throwable) {
            }
        }
        return false
    }

    private fun download(
        urlStr: String, sha256: String, dest: File, running: () -> Boolean, onProgress: (Int) -> Unit,
    ): Boolean {
        var url = urlStr
        val digest = ModelChecksum.newDigest()
        var redirects = 0
        val tmp = File(dest.parentFile, dest.name + ".part")
        try {
            while (redirects < 6) {
                val conn = (URL(url).openConnection() as HttpURLConnection).apply {
                    instanceFollowRedirects = false
                    connectTimeout = 30000
                    readTimeout = 60000
                    setRequestProperty("User-Agent", "GaleriaPlus")
                }
                // spojenie sa zavrie pri KAŽDOM výstupe (aj pri zastavení uprostred sťahovania —
                // predtým `return false` z vnútra use{} preskočil disconnect a soket visel do GC)
                try {
                    val code = conn.responseCode
                    if (code in 300..399) {
                        val loc = conn.getHeaderField("Location") ?: return false
                        url = if (loc.startsWith("http")) loc else URL(URL(url), loc).toString()
                        redirects++
                        continue
                    }
                    if (code != HttpURLConnection.HTTP_OK) return false
                    val total = conn.contentLengthLong
                    conn.inputStream.use { input ->
                        tmp.outputStream().use { out ->
                            val buf = ByteArray(256 * 1024)
                            var read = 0L
                            var lastPct = -1
                            while (true) {
                                if (!running()) {
                                    tmp.delete() // nedokončený .part (stovky MB) nenechávať na disku
                                    return false
                                }
                                val n = input.read(buf)
                                if (n < 0) break
                                out.write(buf, 0, n)
                                digest.update(buf, 0, n)
                                read += n
                                if (total > 0) {
                                    val pct = (read * 100 / total).toInt()
                                    if (pct != lastPct) {
                                        lastPct = pct
                                        onProgress(pct)
                                    }
                                }
                            }
                        }
                    }
                } finally {
                    conn.disconnect()
                }
                // iný obsah než pripnutý model (useknutý, podvrhnutý) sa nepoužije
                if (!ModelChecksum.matches(sha256, digest.digest())) {
                    tmp.delete()
                    return false
                }
                if (dest.exists()) dest.delete()
                if (!tmp.renameTo(dest)) {
                    tmp.copyTo(dest, overwrite = true)
                    tmp.delete()
                }
                return dest.exists() && dest.length() > 0
            }
            return false
        } catch (e: Throwable) {
            try {
                tmp.delete()
            } catch (ignored: Throwable) {
            }
            return false
        }
    }
}
