package org.fossify.gallery.sync

import android.content.ContentUris
import android.net.Uri
import fi.iki.elonen.NanoHTTPD
import fi.iki.elonen.NanoHTTPD.IHTTPSession
import fi.iki.elonen.NanoHTTPD.Response
import fi.iki.elonen.NanoHTTPD.Response.Status
import org.fossify.gallery.pccamera.PcCameraHub
import org.json.JSONObject
import java.io.ByteArrayInputStream

// „Fotoaparát pre PC“: živý obraz a fotenie z webu (docs/api/server-pre-pc.md, časť Fotoaparát). Kamera beží len kým je
// v mobile otvorená obrazovka PcCameraActivity (v popredí) – inak 409 camera_closed. Spojka je PcCameraHub.
// GET /api/camera/state, GET /api/camera/frame?after=<seq> (long-poll, JPEG), POST /api/camera/shot.
// onSaved(id) zaradí novú fotku do indexu servera a vráti jej JSON ako v /api/list (null = fotka nie je v rozsahu
// servera, napr. vylúčený / zamknutý priečinok – PC ju nedostane).
class ServerCamera(
    private val hub: PcCameraHub = PcCameraHub.SHARED,
    private val onSaved: (id: Long) -> JSONObject?,
) {
    companion object {
        private const val FRAME_WAIT_MS = 1_500L
        private const val SHOT_TIMEOUT_MS = 15_000L
        private const val MAX_BODY = 1024L
    }

    fun state(): Response {
        hub.noteViewer()
        val info = hub.info()
        val o = JSONObject().put("open", info != null).put("shots", hub.shots)
        if (info != null) {
            o.put("w", info.frameW).put("h", info.frameH)
                .put("photoW", info.photoW).put("photoH", info.photoH)
                .put("front", info.front)
        }
        return Http.json(Status.OK, o)
    }

    // posledná náhľadová snímka novšia ako ?after= (čaká najviac FRAME_WAIT_MS; bez novej 204)
    fun frame(session: IHTTPSession): Response {
        val after = Http.param(session, "after")?.toLongOrNull() ?: -1L
        val f = try {
            hub.awaitFrame(after, FRAME_WAIT_MS)
        } catch (e: PcCameraHub.Failure) {
            return Http.error(Status.CONFLICT, e.code)
        } catch (ignored: InterruptedException) {
            Thread.currentThread().interrupt()
            null
        } ?: return NanoHTTPD.newFixedLengthResponse(Status.NO_CONTENT, "text/plain", "").also {
            it.addHeader("Cache-Control", "no-store")
        }
        val body = ByteArrayInputStream(f.jpeg)
        val r = NanoHTTPD.newFixedLengthResponse(Status.OK, "image/jpeg", body, f.jpeg.size.toLong())
        r.addHeader("Cache-Control", "no-store")
        r.addHeader("X-Frame-Seq", f.seq.toString())
        return r
    }

    // odfotí v mobile (uloží do DCIM/Camera cez MediaStore), zaradí do indexu a vráti {id, name, item}
    fun shot(session: IHTTPSession): Response {
        // telo (ak nejaké je) prečítať, inak by zvyšok pokazil ďalšiu požiadavku na tom istom spojení
        if ((session.headers["content-length"]?.toLongOrNull() ?: 0L) > 0L) Http.readJson(session, MAX_BODY)
        val uri = try {
            hub.shoot(SHOT_TIMEOUT_MS)
        } catch (e: PcCameraHub.Failure) {
            val status = when (e.code) {
                PcCameraHub.CLOSED, PcCameraHub.BUSY -> Status.CONFLICT
                PcCameraHub.TIMEOUT -> Status.SERVICE_UNAVAILABLE
                else -> Status.INTERNAL_ERROR
            }
            return Http.error(status, e.code)
        }
        val id = try {
            ContentUris.parseId(Uri.parse(uri))
        } catch (ignored: RuntimeException) {
            -1L
        }
        val item = if (id >= 0) onSaved(id) else null
        val o = JSONObject()
            .put("id", if (item != null) id else JSONObject.NULL)
            .put("name", item?.optString("name") ?: JSONObject.NULL)
            .put("item", item ?: JSONObject.NULL)
            .put("shots", hub.shots)
        return Http.json(Status.OK, o)
    }
}
