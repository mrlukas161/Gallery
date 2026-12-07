package org.fossify.gallery.clip

import android.content.Context
import org.fossify.gallery.faces.UprightDecoder
import java.io.File

// Postupný prepočet CLIP vektorov spočítaných staršou verziou BEZ otočenia podľa EXIF (revízia 11/2026).
// Schéma clip.db sa nemení: pri prvom behu sa do prefs zapíše čas začiatku prepočtu a vektor staršieho
// dáta z fotky s EXIF otočením/zrkadlením sa spočíta znova. Insert REPLACE ho prepíše novým časom, takže
// zastavený beh pokračuje tam, kde skončil. Starý vektor ostáva v indexe, kým ho nový nenahradí —
// hľadanie funguje celý čas. Výber fotiek na prepočet (čítanie EXIF hlavičky každého starého vektora) sa
// spraví len raz a uloží do súboru; ďalšie behy berú zvyšok zo súboru bez čítania EXIF. Po dobehnutí celého
// behu sa zapíše verzia, súbor sa zmaže a ďalej sa nič nekontroluje.
object ClipUprightRedo {
    private const val PREFS = "galeria_faces"
    private const val KEY_VERSION = "clip_upright_version"
    private const val KEY_SINCE = "clip_upright_since"
    private const val KEY_SELECTED = "clip_upright_selected"
    private const val TODO_FILE = "clip_upright_todo.txt"
    private const val VERSION = 1

    // cesty na prepočet (len povolené = allowed); null = prepočet je hotový
    fun pending(context: Context, dao: ClipDao, allowed: Set<String>, running: () -> Boolean): List<String>? {
        val prefs = context.getSharedPreferences(PREFS, Context.MODE_PRIVATE)
        if (prefs.getInt(KEY_VERSION, 0) >= VERSION) return null
        var since = prefs.getLong(KEY_SINCE, 0L)
        if (since <= 0L) {
            since = System.currentTimeMillis()
            prefs.edit().putLong(KEY_SINCE, since).apply()
        }
        val old = dao.getPathsIndexedBefore(since)
        val file = File(context.filesDir, TODO_FILE)
        val saved = if (prefs.getBoolean(KEY_SELECTED, false)) readTodo(file) else null
        if (saved != null) return remaining(saved, old.toHashSet(), allowed)
        val selected = select(old, allowed, running, UprightDecoder::isTransformed) ?: return emptyList()
        if (writeTodo(file, selected)) prefs.edit().putBoolean(KEY_SELECTED, true).apply()
        return selected
    }

    fun markDone(context: Context) {
        context.getSharedPreferences(PREFS, Context.MODE_PRIVATE).edit()
            .putInt(KEY_VERSION, VERSION).remove(KEY_SELECTED).apply()
        File(context.filesDir, TODO_FILE).delete()
    }

    // Výber: povolené cesty (filter priečinkov je prvý — zamknuté sa nečítajú) s EXIF otočením.
    // null = beh sa zastavil uprostred, výber nie je úplný a nesmie sa uložiť.
    internal fun select(
        old: List<String>,
        allowed: Set<String>,
        running: () -> Boolean,
        isTransformed: (String) -> Boolean,
    ): List<String>? {
        val redo = ArrayList<String>()
        for (path in old) {
            if (!running()) return null
            if (path in allowed && isTransformed(path)) redo.add(path)
        }
        return redo
    }

    // Zvyšok uloženého výberu: cesty, ktorých vektor je stále starý (nový prepísal indexed_at) a ktoré
    // sú stále povolené. Nič sa nečíta zo súborov fotiek.
    internal fun remaining(saved: List<String>, stillOld: Set<String>, allowed: Set<String>): List<String> =
        saved.filter { it in stillOld && it in allowed }

    private fun readTodo(file: File): List<String>? = try {
        if (file.exists()) file.readLines().filter { it.isNotEmpty() } else null
    } catch (ignored: java.io.IOException) {
        null
    }

    private fun writeTodo(file: File, paths: List<String>): Boolean = try {
        file.writeText(paths.joinToString("\n"))
        true
    } catch (ignored: java.io.IOException) {
        false
    }
}
