package org.fossify.gallery.activities.main

import android.view.Menu
import android.view.View
import android.view.ViewGroup
import org.fossify.gallery.R

/**
 * Jedna karta hlavnej obrazovky (plán 2.2). Stránky sú pevné deti pagera v activity_main.xml; karta ich len
 * oživí. Pri výbere pre inú appku sa volá len karta Priečinky. Štartové a obnovovacie akcie appky (dialógy,
 * aktualizácie, spracovanie, rodina…) do kariet NEPATRIA – ostávajú v MainActivity.
 */
@Suppress("TooManyFunctions") // jedna karta: životný cyklus, zmena viditeľnosti, farby, ponuka, pole a odsadenie
interface MainTabPage {
    val tab: MainTab

    /** koreň stránky v pageri (MainActivity mu nastavuje farby témy) */
    val root: View

    /** Raz pri vzniku obrazovky: poslucháči. Žiadne DB dopyty ani výpočty (tie patria do [onShown]). */
    fun bind()

    /**
     * Karta je na obrazovke (ťuk na lištu, potiahnutie, štart, obnova). [first] = prvé zobrazenie v tejto
     * inštancii aktivity. Musí byť idempotentné – ťažké výpočty stráži brzda a príznak behu.
     */
    fun onShown(first: Boolean)

    /** Karta odchádza z obrazovky: ukončí výber viacerých (a na Priečinkoch zavrie filter). */
    fun onHidden() = Unit

    /** Aktivita sa vrátila do popredia a karta je na obrazovke. */
    fun onResume() = Unit

    fun onPause() = Unit

    /**
     * Zmenilo sa, čo sa smie ukázať (zamknutie, vylúčenie, skrytie, vypnutie skrytých): karta hneď odstráni obsah
     * zo starého stavu, aj keď práve nie je na obrazovke. Nový sa ukáže až s výsledkom ďalšieho výpočtu.
     */
    fun onVisibilityLost() = Unit

    /** Ťuk na už aktívnu kartu v lište = návrat na začiatok. */
    fun onReselected()

    /** Farby, ktoré `updateTextColors` nepokryje (karty, ikony). */
    fun updateColors(textColor: Int, cardColor: Int)

    /** Viditeľnosť položiek hornej lišty a ⋮ pre túto kartu (volá sa až po naplnení menu). */
    fun prepareMenu(menu: Menu, emergency: Boolean, pickMode: Boolean, conditions: MainMenuRules.Conditions) {
        MainMenuRules.apply(menu, MainMenuRules.groups(tab, emergency, pickMode), conditions)
    }

    /** Čo urobí ťuk na pole v hornej lište, keď je karta na obrazovke. */
    fun searchMode(searchAllFilesByDefault: Boolean, pickMode: Boolean): MainScreenRules.TopSearch =
        MainScreenRules.topSearch(tab, searchAllFilesByDefault, pickMode)

    /** Rolovacie pohľady, ktoré potrebujú spodné odsadenie pod lištou a systémovým pruhom. */
    fun paddedScrollViews(): List<ViewGroup>
}

/** Položka spodnej lišty pre kartu. */
val MainTab.navId: Int
    get() = when (this) {
        MainTab.PHOTOS -> R.id.nav_photos
        MainTab.FOLDERS -> R.id.nav_folders
        MainTab.SEARCH -> R.id.nav_search
        MainTab.MORE -> R.id.nav_more
    }

/** Názov karty – ten istý text ako na spodnej lište (aj v Nastaveniach pri úvodnej karte). */
val MainTab.titleRes: Int
    get() = when (this) {
        MainTab.PHOTOS -> R.string.e1a_tab_photos
        MainTab.FOLDERS -> R.string.nav_folders
        MainTab.SEARCH -> R.string.e1a_tab_search
        MainTab.MORE -> R.string.e1a_tab_more
    }

/** Karta podľa položky spodnej lišty. */
fun mainTabForNavId(id: Int): MainTab? = MainTab.entries.firstOrNull { it.navId == id }
