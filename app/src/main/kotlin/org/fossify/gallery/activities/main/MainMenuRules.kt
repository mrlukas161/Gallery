package org.fossify.gallery.activities.main

import android.view.Menu
import org.fossify.gallery.R

/**
 * Položky ⋮ a ikony hornej lišty podľa karty (e1a-1 bod 4). Ktoré skupiny položiek karta ponúka, určuje čistá
 * funkcia [groups] (unit test); podmienky jednotlivých položiek (napr. „Dočasne zobraziť skryté" len keď skryté
 * nie sú zobrazené) sú tie isté ako pred kartami a dosadí ich [apply].
 */
object MainMenuRules {

    enum class Group {
        /** ikona Fotoaparát */
        CAMERA,

        /** ikona „Zobraziť obsah všetkých priečinkov" */
        SHOW_ALL,

        /** Zoradiť, Filter médií, Zmeniť typ zobrazenia, Vytvoriť nový priečinok, Počet stĺpcov */
        FOLDER_TOOLS,

        /** Dočasne zobraziť skryté / ukončiť */
        TEMP_HIDDEN,

        /** Dočasne zobraziť vylúčené / ukončiť */
        TEMP_EXCLUDED,

        /** Odobrať predvolený priečinok */
        DEFAULT_FOLDER,

        /** Otvoriť Kôš */
        RECYCLE_BIN,

        /** Ďalšie aplikácie Fossify */
        MORE_APPS,

        /** Sféra, Nastavenia, O aplikácii – v ⋮ len v núdzovom režime (A35), inak majú riadok vo Viac */
        APP,
    }

    /** Podmienky položiek, ktoré nezávisia od karty (čítajú sa z nastavení pri každej obnove ⋮). */
    data class Conditions(
        val shouldShowHidden: Boolean,
        val canStopShowingHidden: Boolean,
        val temporarilyShowExcluded: Boolean,
        val gridView: Boolean,
        val hasDefaultFolder: Boolean,
        val recycleBinInMenu: Boolean,
        val moreApps: Boolean,
    )

    private val PHOTOS = setOf(Group.CAMERA, Group.SHOW_ALL, Group.TEMP_HIDDEN, Group.MORE_APPS)
    private val FOLDERS = setOf(
        Group.CAMERA, Group.SHOW_ALL, Group.FOLDER_TOOLS, Group.TEMP_HIDDEN, Group.TEMP_EXCLUDED,
        Group.DEFAULT_FOLDER, Group.RECYCLE_BIN, Group.MORE_APPS,
    )
    private val OTHER = setOf(Group.MORE_APPS)

    // výber pre inú appku má vlastné menu (menu_main_intent.xml) len so skrytými a vylúčenými
    private val PICK = setOf(Group.TEMP_HIDDEN, Group.TEMP_EXCLUDED)

    /** Skupiny položiek viditeľné na [tab]; núdzový režim = ostali len Priečinky a ⋮ ukáže aj Sféru a appku. */
    fun groups(tab: MainTab, emergency: Boolean, pickMode: Boolean): Set<Group> = when {
        pickMode -> PICK
        emergency -> FOLDERS + Group.APP
        tab == MainTab.PHOTOS -> PHOTOS
        tab == MainTab.FOLDERS -> FOLDERS
        else -> OTHER
    }

    /** Premietne skupiny a podmienky do menu; položky, ktoré menu nemá (menu výberu), sa preskočia. */
    fun apply(menu: Menu, groups: Set<Group>, conditions: Conditions) {
        applyFolderItems(menu, groups, conditions)
        applyVisibilityItems(menu, groups, conditions)
        val app = Group.APP in groups
        listOf(R.id.sphere_capture, R.id.settings, R.id.about).forEach { set(menu, it, app) }
    }

    private fun applyFolderItems(menu: Menu, groups: Set<Group>, conditions: Conditions) {
        set(menu, R.id.open_camera, Group.CAMERA in groups)
        set(menu, R.id.show_all, Group.SHOW_ALL in groups)
        val tools = Group.FOLDER_TOOLS in groups
        listOf(R.id.sort, R.id.filter, R.id.change_view_type, R.id.create_new_folder).forEach { set(menu, it, tools) }
        set(menu, R.id.column_count, tools && conditions.gridView)
        set(menu, R.id.set_as_default_folder, Group.DEFAULT_FOLDER in groups && conditions.hasDefaultFolder)
        set(menu, R.id.open_recycle_bin, Group.RECYCLE_BIN in groups && conditions.recycleBinInMenu)
        set(menu, R.id.more_apps_from_us, Group.MORE_APPS in groups && conditions.moreApps)
    }

    private fun applyVisibilityItems(menu: Menu, groups: Set<Group>, conditions: Conditions) {
        val hidden = Group.TEMP_HIDDEN in groups
        set(menu, R.id.temporarily_show_hidden, hidden && !conditions.shouldShowHidden)
        set(menu, R.id.stop_showing_hidden, hidden && conditions.canStopShowingHidden)
        val excluded = Group.TEMP_EXCLUDED in groups
        set(menu, R.id.temporarily_show_excluded, excluded && !conditions.temporarilyShowExcluded)
        set(menu, R.id.stop_showing_excluded, excluded && conditions.temporarilyShowExcluded)
    }

    private fun set(menu: Menu, id: Int, visible: Boolean) {
        menu.findItem(id)?.isVisible = visible
    }
}
