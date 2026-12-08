package org.fossify.gallery.activities.main

import android.content.SharedPreferences

/**
 * Karty hlavnej obrazovky od 0.69: Fotky · Priečinky · Hľadať · Viac. Poradie enumu = poradie kariet v pageri
 * a na spodnej lište. [key] je trvalý kľúč karty (pref `start_tab`).
 *
 * Úvodná karta je pref `start_tab` v `galeria_faces`. Staršie verzie mali surovú pref `start_page` (číslo stránky
 * pagera Domov · Priečinky · Posledné · Preskúmať): [migrateStartPage] ju prevedie na kartu, [toStartPage] vráti
 * číslo pre spätný zápis (návrat na staršiu verziu). Úvodnú kartu číta jediná funkcia [readStartTab] – volá ju
 * MainActivity aj Nastavenia.
 */
enum class MainTab(val key: String) {
    PHOTOS("photos"),
    FOLDERS("folders"),
    SEARCH("search"),
    MORE("more");

    companion object {
        const val PREFS = "galeria_faces"
        const val KEY_START_TAB = "start_tab"
        const val KEY_START_PAGE = "start_page"

        // čísla starých stránok v `start_page` (pager do 0.68: Domov 0 · Priečinky 1 · Posledné 2 · Preskúmať 3)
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

        /**
         * Úvodná karta (čistá logika): uložený kľúč `start_tab` má prednosť; inak migrácia starej `start_page`;
         * bez oboch Priečinky (rovnaký pohľad ako pred zavedením stránok).
         */
        fun resolveStartTab(startTabKey: String?, startPage: Int?): MainTab =
            fromKey(startTabKey) ?: startPage?.let { migrateStartPage(it) } ?: FOLDERS

        /** Úvodná karta z prefs; chýbajúci `start_tab` sa doplní migráciou zo `start_page` a zapíše. */
        fun readStartTab(prefs: SharedPreferences): MainTab {
            fromKey(prefs.getString(KEY_START_TAB, null))?.let { return it }
            val startPage = if (prefs.contains(KEY_START_PAGE)) prefs.getInt(KEY_START_PAGE, OLD_PAGE_FOLDERS) else null
            val tab = resolveStartTab(null, startPage)
            if (startPage != null) {
                prefs.edit().putString(KEY_START_TAB, tab.key).apply()
            }
            return tab
        }

        /** Zápis úvodnej karty z Nastavení: `start_tab` a kvôli návratu na staršiu verziu aj `start_page`. */
        fun writeStartTab(prefs: SharedPreferences, tab: MainTab) {
            prefs.edit().putString(KEY_START_TAB, tab.key).putInt(KEY_START_PAGE, toStartPage(tab)).apply()
        }
    }
}
