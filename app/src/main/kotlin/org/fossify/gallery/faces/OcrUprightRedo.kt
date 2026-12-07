package org.fossify.gallery.faces

// Výber prázdnych OCR záznamov na prepočet (fotky s EXIF otočením, ktoré staršie verzie čítali naležato).
// Čistá logika bez Androidu (OcrUprightRedoTest); databázu a čítanie EXIF dodáva OcrIndexer.
// - Filter povolených priečinkov je PRVÝ: zo zamknutých a vylúčených priečinkov sa EXIF nikdy nečíta.
// - Hlavičky sa čítajú po dávkach a zmažú hneď — zastavenie uprostred nič nestratí a pamäť nerastie.
internal object OcrUprightRedo {
    // removed = zmazané záznamy (pôjdu na prepočet), complete = prešlo sa všetko (verzia sa smie zapísať)
    class Result(val removed: Set<String>, val complete: Boolean)

    fun run(
        empty: List<String>,
        allowed: Set<String>,
        chunk: Int,
        running: () -> Boolean,
        isTransformed: (String) -> Boolean,
        delete: (List<String>) -> Unit,
    ): Result {
        val removed = HashSet<String>()
        for (batch in empty.filter { it in allowed }.chunked(chunk)) {
            if (!running()) return Result(removed, complete = false)
            val redo = batch.filter(isTransformed)
            if (redo.isEmpty()) continue
            delete(redo)
            removed.addAll(redo)
        }
        return Result(removed, complete = true)
    }

    // spracované (preskočia sa) = povolené okrem práve zmazaných — tie sa v tomto behu spracujú znova
    fun processed(allowed: Set<String>, removed: Set<String>): Set<String> = allowed - removed
}
