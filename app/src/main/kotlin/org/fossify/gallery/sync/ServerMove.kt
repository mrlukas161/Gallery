package org.fossify.gallery.sync

import android.content.Context
import android.media.MediaScannerConnection
import android.os.Environment
import fi.iki.elonen.NanoHTTPD.IHTTPSession
import fi.iki.elonen.NanoHTTPD.Response
import fi.iki.elonen.NanoHTTPD.Response.Status
import org.fossify.commons.extensions.getParentPath
import org.fossify.gallery.extensions.updateDBMediaPath
import org.json.JSONArray
import org.json.JSONObject
import java.io.File

// POST /api/move {"ids":[…], "dir":"DCIM/Triedenie", "copy":false, "dryRun":false}
// Presun/kopírovanie fotiek v mobile do iného priečinka hlavného úložiska. Vzor: ServerCleanup.delete.
// DB Galérie+: pri presune sa riadok prepíše na novú cestu (updateDBMediaPath: media aj obľúbené),
// potom sken starých aj nových ciest do MediaStore a prestavba indexu servera.
class ServerMove(
    private val appContext: Context,
    private val snapshot: () -> Pair<Map<Long, MediaServer.Item>, Long>,
    private val lock: Any,
    private val onMoved: (Collection<Long>) -> Unit,
    private val requestRebuild: () -> Unit,
) {
    companion object {
        const val MAX_MOVE_IDS = 1000
        const val MAX_BODY_BYTES = 64L * 1024
        private const val SPACE_RESERVE = 50L * 1024 * 1024
    }

    fun handle(session: IHTTPSession): Response {
        // telo prečítať vždy, aj pri chybe (keep-alive)
        val body = Http.readJson(session, MAX_BODY_BYTES)
        val ids = RequestGuard.parseIds(body, MAX_MOVE_IDS) ?: throw HttpError(Status.BAD_REQUEST, "bad ids")
        val dir = MoveLogic.normalizeDir(body.optString("dir", "")) ?: return Http.error(Status.BAD_REQUEST, "bad_dir")
        val copy = body.optBoolean("copy", false)
        val destDir = File(Environment.getExternalStorageDirectory(), dir)
        val index = snapshot().first
        val items = ids.mapNotNull { index[it] }
        val unknown = ids.filter { it !in index }
        val same = items.filter { MoveLogic.sameDir(it.path.getParentPath(), destDir.path) }
        val todo = items - same.toSet()
        if (body.optBoolean("dryRun", false)) {
            val renamed = MoveLogic.countRenamed(todo.map { File(it.path).name }) { File(destDir, it).exists() }
            val o = JSONObject().put("dryRun", true).put("count", todo.size).put("bytes", todo.sumOf { it.size })
                .put("renamed", renamed).put("same", same.size).put("unknown", JSONArray(unknown))
                .put("allFiles", PcDeleter.canDelete()).put("dir", dir)
            return Http.json(Status.OK, o)
        }
        if (!PcDeleter.canDelete()) return Http.error(Status.CONFLICT, "no_all_files_access")
        synchronized(lock) {
            if (copy && !IndexDiff.hasRoomForCopy(PcDeleter.freeSpaceAt(destDir), todo.sumOf { it.size }, SPACE_RESERVE)) {
                return Http.error(Status.CONFLICT, "no_space")
            }
            val done = JSONArray()
            val failed = JSONObject()
            val skipped = JSONObject()
            unknown.forEach { failed.put(it.toString(), "unknown id") }
            same.forEach { skipped.put(it.id.toString(), "same_dir") }
            val scan = ArrayList<String>()
            val movedIds = ArrayList<Long>()
            for (item in todo) {
                when (val r = MoveLogic.transfer(File(item.path), destDir, item.id, copy)) {
                    is MoveLogic.Outcome.Ok -> {
                        done.put(JSONObject().put("id", item.id).put("from", item.path).put("to", r.to.path))
                        if (!copy) {
                            appContext.updateDBMediaPath(item.path, r.to.path)
                            scan.add(item.path)
                            movedIds.add(item.id)
                        }
                        scan.add(r.to.path)
                    }
                    is MoveLogic.Outcome.Fail -> failed.put(item.id.toString(), r.reason)
                }
            }
            if (scan.isNotEmpty()) {
                try {
                    MediaScannerConnection.scanFile(appContext, scan.toTypedArray(), null, null)
                } catch (ignored: Throwable) {
                }
            }
            onMoved(movedIds)
            requestRebuild()
            val o = JSONObject().put("done", done).put("failed", failed).put("skipped", skipped)
                .put("copy", copy).put("allFiles", true)
            return Http.json(Status.OK, o)
        }
    }
}
