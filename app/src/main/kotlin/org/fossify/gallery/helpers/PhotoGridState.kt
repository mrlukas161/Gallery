package org.fossify.gallery.helpers

// Zoznam mriežky fotiek (PhotoGridActivity) cez otočenie / zabitie procesu — čistá logika bez Androidu
// (PhotoGridStateTest). Zoznam sa filtruje (viditeľnosť) na pozadí; kým filter nedobehol, v mriežke nie je nič,
// a práve vtedy sa neuloží prázdny zoznam, ale pôvodný (nefiltrovaný) — po obnove sa filtruje znova.
object PhotoGridState {
    fun toSave(shown: List<String>, incoming: List<String>, filtered: Boolean): List<String> =
        if (filtered) shown else incoming

    // Prázdny alebo chýbajúci súbor = nič použiteľné uložené → záloha zo statického prenosu (ak ešte je).
    fun restore(saved: String?, fromTransfer: List<String>?): List<String> {
        val parsed = saved?.split('\n')?.filter { it.isNotEmpty() }.orEmpty()
        return parsed.ifEmpty { fromTransfer.orEmpty() }
    }
}
