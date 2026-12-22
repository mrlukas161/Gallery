package org.fossify.gallery.sync

import java.io.File

// Čistá logika presunu/kopírovania fotiek z PC (POST /api/move) — bez Androidu, testovateľná na JVM.
object MoveLogic {
    const val MAX_LEVELS = 6
    const val MAX_PART = 255
    private const val BAD_CHARS = "<>:\"|?*"
    private const val SPACE_RESERVE = 50L * 1024 * 1024
    const val TMP_PREFIX = ".galeria-move-"

    // dir relatívny k hlavnému úložisku ("DCIM/Triedenie", koncové "/" voliteľné) -> normalizovaný bez
    // koncového "/", alebo null (neplatné: "..", ".", prázdne, úvodné "/", "\", zakázané znaky,
    // Android/, skryté časti začínajúce bodkou, viac než 6 úrovní)
    fun normalizeDir(raw: String?): String? {
        if (raw == null) return null
        val s = if (raw.endsWith("/")) raw.dropLast(1) else raw
        if (s.isEmpty() || s.startsWith("/") || s.contains('\\')) return null
        val parts = s.split('/')
        if (parts.size > MAX_LEVELS) return null
        for (p in parts) {
            if (p.isBlank() || p.length > MAX_PART || p.startsWith(".")) return null
            if (p != p.trim() || p.endsWith(".")) return null
            if (p.any { it < ' ' || it == '\u007f' || it in BAD_CHARS }) return null
        }
        if (parts[0].equals("Android", ignoreCase = true)) return null
        return parts.joinToString("/")
    }

    // priečinok súboru ako cesta pod hlavným úložiskom s „/“ na konci („DCIM/Camera/“); mimo neho (SD karta)
    // celá cesta priečinka, aby sa dva rovnako pomenované priečinky nikdy nezliali
    fun dirOf(path: String, root: String): String {
        val parent = path.substringBeforeLast('/', "")
        val r = root.trimEnd('/')
        return when {
            parent == r -> ""
            parent.startsWith("$r/") -> parent.substring(r.length + 1) + "/"
            else -> "$parent/"
        }
    }

    // voľné meno v priečinku: foto.jpg -> foto_1.jpg, foto_2.jpg…; existujúci súbor sa nikdy neprepíše
    // (null = nenašlo sa do 9999)
    fun freeName(name: String, exists: (String) -> Boolean): String? {
        val r = AltName.free("/$name") { exists(it.substring(1)) }
        return r?.substring(1)
    }

    // zdrojový priečinok je ten istý ako cieľ (nerozlišuje veľkosť písmen ani koncové "/")
    fun sameDir(srcParent: String, destDir: String): Boolean =
        srcParent.trimEnd('/').equals(destDir.trimEnd('/'), ignoreCase = true)

    sealed class Outcome {
        data class Ok(val to: File) : Outcome()
        data class Fail(val reason: String) : Outcome()
    }

    // Jedna fotka. Presun: renameTo (bajty, EXIF, XMP aj dátum ostanú); pri zlyhaní kópia na dočasné meno,
    // overenie veľkosti, lastModified zo zdroja, premenovanie na konečné meno a až potom zmazanie originálu.
    // Kópia: to isté, originál ostáva. Pri chybe sa dočasný súbor zmaže a originál sa nedotkne.
    fun transfer(
        src: File,
        destDir: File,
        id: Long,
        copy: Boolean,
        freeSpace: (File) -> Long = { it.usableSpace },
    ): Outcome {
        try {
            if (!src.isFile) return Outcome.Fail("missing")
            if (!(destDir.isDirectory || destDir.mkdirs()) || !destDir.isDirectory) return Outcome.Fail("mkdir failed")
            val name = freeName(src.name) { File(destDir, it).exists() } ?: return Outcome.Fail("no free name")
            val target = File(destDir, name)
            if (!copy && src.renameTo(target)) return Outcome.Ok(target)
            val size = src.length()
            val lastModified = src.lastModified()
            if (!IndexDiff.hasRoomForCopy(freeSpace(destDir), size, SPACE_RESERVE)) return Outcome.Fail("no space")
            val tmp = File(destDir, "$TMP_PREFIX$id.tmp")
            val final: File
            try {
                tmp.delete()
                src.copyTo(tmp, overwrite = false)
                if (tmp.length() != size || src.length() != size) throw java.io.IOException("size mismatch")
                if (lastModified != 0L) tmp.setLastModified(lastModified)
                // meno mohlo medzitým obsadiť niečo iné: vybrať znova, nikdy neprepísať
                val finalName = freeName(src.name) { File(destDir, it).exists() }
                    ?: throw java.io.IOException("no free name")
                final = File(destDir, finalName)
                if (!tmp.renameTo(final)) throw java.io.IOException("rename failed")
            } catch (e: Throwable) {
                tmp.delete()
                return Outcome.Fail((e.message ?: e.javaClass.simpleName).take(120))
            }
            if (!copy && !src.delete() && src.exists()) {
                final.delete()
                return Outcome.Fail("delete failed")
            }
            return Outcome.Ok(final)
        } catch (e: Throwable) {
            return Outcome.Fail((e.message ?: e.javaClass.simpleName).take(120))
        }
    }

    // dryRun: koľko fotiek dostane nové meno (kolízia v cieli alebo v rámci dávky)
    fun countRenamed(names: List<String>, existsInDest: (String) -> Boolean): Int {
        val taken = HashSet<String>()
        var renamed = 0
        for (n in names) {
            val free = freeName(n) { existsInDest(it) || it in taken } ?: n
            if (free != n) renamed++
            taken.add(free)
        }
        return renamed
    }
}
