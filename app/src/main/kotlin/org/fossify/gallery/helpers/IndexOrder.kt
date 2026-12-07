package org.fossify.gallery.helpers

// Poradie spracovania knižnice. Čistá logika bez Android tried (IndexOrderTest).
//
// - Ťažké úlohy (veľké modely, HeavyGate) idú za sebou v PEVNOM poradí: tváre → hľadanie predmetov (CLIP)
//   → text na fotkách (OCR). Predtým rozhodovalo, ktorá úloha prvá načíta model, takže CLIP čakal, kým OCR
//   prejde celú knižnicu. Jednorazové prepočty tvárí ostávajú pri tvárach ako doteraz (prepočet na v2 pred
//   nimi, prepracovanie a dopĺňanie údajov po nich).
// - Indexery prechádzajú MediaStore od najnovších fotiek — čerstvé fotky sú vyhľadateľné ako prvé.
//   Pokračovanie po prerušení sa tým nemení: hotové cesty sa naďalej preskakujú.
object IndexOrder {
    // kľúče úloh = IndexingService.TASK_*
    val HEAVY = listOf("facev2", "faces", "reembed", "facemeta", "clip", "ocr")

    // triedenie dopytu do MediaStore (MediaColumns.DATE_ADDED, BaseColumns._ID): najnovšie prvé
    const val NEWEST_FIRST = "date_added DESC, _id DESC"

    fun isHeavy(task: String): Boolean = task in HEAVY

    // ťažké úlohy zo zoznamu v pevnom poradí (spúšťajú sa jedna po druhej)
    fun heavyChain(tasks: List<String>): List<String> = tasks.filter(::isHeavy).sortedBy { HEAVY.indexOf(it) }

    // ľahké úlohy (poloha, QR, duplikáty) — bežia paralelne popri ťažkých
    fun light(tasks: List<String>): List<String> = tasks.filterNot(::isHeavy)

    // postupný režim (všetko za sebou): ťažké úlohy sa preusporiadajú na miestach, kde v zozname boli,
    // ľahké ostávajú na svojom mieste
    fun sequential(tasks: List<String>): List<String> {
        val heavy = heavyChain(tasks).iterator()
        return tasks.map { if (isHeavy(it)) heavy.next() else it }
    }
}
