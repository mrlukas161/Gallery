package org.fossify.gallery.clip

import java.io.File
import java.io.InputStream
import java.net.HttpURLConnection
import java.net.URL

// Stiahnutie jedného súboru modelu (ClipModels, ClipMlModels): presmerovania sa sledujú ručne (huggingface ->
// CDN), sťahuje sa do „.part", počas sťahovania sa počíta SHA-256 a súbor sa prijme len pri zhode (ModelChecksum).
// Zastavenie (running() = false), chyba siete aj iný obsah = false a nedokončený „.part" sa zmaže.
internal object ModelDownload {
    private const val MAX_REDIRECTS = 6
    private const val CONNECT_TIMEOUT_MS = 30_000
    private const val READ_TIMEOUT_MS = 60_000
    private const val BUFFER_SIZE = 256 * 1024
    private const val PERCENT = 100
    private val REDIRECT = HttpURLConnection.HTTP_MULT_CHOICE until HttpURLConnection.HTTP_BAD_REQUEST

    fun fetch(
        url: String, sha256: String, dest: File, running: () -> Boolean, onProgress: (Int) -> Unit,
    ): Boolean {
        val tmp = File(dest.parentFile, dest.name + ".part")
        val ok = try {
            val conn = connect(url)
            // spojenie sa zavrie pri KAŽDOM výstupe (aj pri zastavení uprostred sťahovania)
            conn != null && try {
                copy(conn, tmp, running, onProgress)?.let { ModelChecksum.matches(sha256, it) } == true
            } finally {
                conn.disconnect()
            }
        } catch (ignored: Throwable) {
            false
        }
        if (!ok) {
            deleteQuietly(tmp) // nedokončený alebo iný obsah (stovky MB) nenechávať na disku
            return false
        }
        return install(tmp, dest)
    }

    // Otvorí spojenie s odpoveďou 200 a sleduje presmerovania; null = chyba alebo priveľa presmerovaní.
    private fun connect(start: String): HttpURLConnection? {
        var url = start
        repeat(MAX_REDIRECTS) {
            val conn = open(url)
            val code = conn.responseCode
            if (code == HttpURLConnection.HTTP_OK) return conn
            val location = if (code in REDIRECT) conn.getHeaderField("Location") else null
            conn.disconnect()
            if (location == null) return null
            url = if (location.startsWith("http")) location else URL(URL(url), location).toString()
        }
        return null
    }

    private fun open(url: String): HttpURLConnection = (URL(url).openConnection() as HttpURLConnection).apply {
        instanceFollowRedirects = false
        connectTimeout = CONNECT_TIMEOUT_MS
        readTimeout = READ_TIMEOUT_MS
        setRequestProperty("User-Agent", "GaleriaPlus")
    }

    // Skopíruje odpoveď do tmp a vráti jej SHA-256; null = sťahovanie zastavené.
    private fun copy(
        conn: HttpURLConnection, tmp: File, running: () -> Boolean, onProgress: (Int) -> Unit,
    ): ByteArray? {
        val digest = ModelChecksum.newDigest()
        val total = conn.contentLengthLong
        var read = 0L
        var lastPct = -1
        val done = conn.inputStream.use { input ->
            tmp.outputStream().use { out ->
                pump(input, running) { buf, n ->
                    out.write(buf, 0, n)
                    digest.update(buf, 0, n)
                    read += n
                    val pct = if (total > 0) (read * PERCENT / total).toInt() else lastPct
                    if (pct != lastPct) onProgress(pct)
                    lastPct = pct
                }
            }
        }
        return if (done) digest.digest() else null
    }

    // číta po blokoch až do konca; false = zastavené (running() = false)
    private fun pump(input: InputStream, running: () -> Boolean, chunk: (ByteArray, Int) -> Unit): Boolean {
        val buf = ByteArray(BUFFER_SIZE)
        var n = 0
        while (n >= 0) {
            if (!running()) return false
            n = input.read(buf)
            if (n > 0) chunk(buf, n)
        }
        return true
    }

    private fun install(tmp: File, dest: File): Boolean {
        if (dest.exists()) dest.delete()
        if (!tmp.renameTo(dest)) {
            tmp.copyTo(dest, overwrite = true)
            tmp.delete()
        }
        return dest.exists() && dest.length() > 0
    }

    private fun deleteQuietly(file: File) {
        try {
            file.delete()
        } catch (ignored: Throwable) {
        }
    }
}
