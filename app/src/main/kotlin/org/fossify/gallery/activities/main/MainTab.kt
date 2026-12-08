package org.fossify.gallery.activities.main

/**
 * Karty hlavnej obrazovky od 0.69: Fotky · Priečinky · Hľadať · Viac. [key] je trvalý kľúč karty (nastavenia,
 * extra intentu). Zatiaľ sa v UI nepoužíva – zavedie ho prestavba hlavnej obrazovky (E1a).
 *
 * Dnešná úvodná stránka je surová pref `start_page` v `galeria_faces` (číslo stránky pagera Domov · Priečinky ·
 * Posledné · Preskúmať). [migrateStartPage] ju prevedie na kartu, [toStartPage] vráti číslo pre spätný zápis.
 */
enum class MainTab(val key: String) {
    PHOTOS("photos"),
    FOLDERS("folders"),
    SEARCH("search"),
    MORE("more");

    companion object {
        // čísla starých stránok v `start_page` (= MainPagesAdapter.PAGE_*, overuje MainTabTest)
        const val OLD_PAGE_HOME = 0
        const val OLD_PAGE_FOLDERS = 1
        const val OLD_PAGE_RECENT = 2
        const val OLD_PAGE_EXPLORE = 3

        /** Karta podľa uloženého kľúča; null pri chýbajúcom alebo neznámom kľúči. */
        fun fromKey(key: String?): MainTab? = entries.firstOrNull { it.key == key }

        /** Stará úvodná stránka → karta (OD-2): Domov a Preskúmať → Hľadať, Posledné → Fotky, inak Priečinky. */
        fun migrateStartPage(oldInt: Int): MainTab = when (oldInt) {
            OLD_PAGE_HOME, OLD_PAGE_EXPLORE -> SEARCH
            OLD_PAGE_RECENT -> PHOTOS
            else -> FOLDERS
        }

        /** Karta → číslo starej stránky pre `start_page` (Viac nemá starú stránku, dostane Domov). */
        fun toStartPage(tab: MainTab): Int = when (tab) {
            PHOTOS -> OLD_PAGE_RECENT
            FOLDERS -> OLD_PAGE_FOLDERS
            SEARCH -> OLD_PAGE_EXPLORE
            MORE -> OLD_PAGE_HOME
        }
    }
}
