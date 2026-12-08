package org.fossify.gallery.activities.main

import org.fossify.gallery.R

/**
 * Karta Viac (E1a krok 3; A17, A18, A28, A34, A40): sekcie a riadky v JEDNEJ tabuľke – čo riadok je, kedy ho
 * vidno a čo spraví. Čistá logika bez Androidu (unit test `MoreRowsTest`); obrazovku podľa nej zostaví [MoreTab].
 *
 * V 0.69.0 sú riadky z Nastavení len ODKAZY (D11): otvoria Nastavenia posunuté na svoj riadok
 * ([Action.SettingsRow], `Destinations.EXTRA_FOCUS_ROW`) a majú spoločný popis [OPENS_IN_SETTINGS]. Živé
 * ovládanie (server, prepínače) príde v 0.69.1.
 */
object MoreRows {

    /** Spoločný popis riadkov, ktoré len otvoria Nastavenia na danom riadku (A40). */
    val OPENS_IN_SETTINGS = R.string.e1a_more_opens_in_settings

    /** Sekcia karty v poradí zhora; [title] = nadpis (null = bez nadpisu: riadok Nastavenia navrchu, A40). */
    enum class Section(val title: Int?) {
        TOP(null),
        PROCESSING(R.string.e1a_more_section_library),
        CLEANUP(R.string.e1a_more_section_cleanup),
        CONNECTIONS(R.string.e1a_more_section_connections),
        PHOTOGRAPHY(R.string.e1a_more_section_photography),
        BACKUPS(R.string.e1a_more_section_backups),
        APP(R.string.e1a_more_section_app),
    }

    /** Čo spraví ťuk na riadok. */
    sealed interface Action {
        /** Nastavenia od začiatku. */
        data object Settings : Action

        /** Nastavenia posunuté na riadok [row] (meno id v `activity_settings.xml`). */
        data class SettingsRow(val row: String) : Action

        /** Riadok stavu: mimo behu štart cez `IndexStartFlow`, počas behu rozpis (`IndexStartFlow.rowTap`, A34). */
        data object ProcessingStatus : Action

        /** Spoločný rozpis podľa úloh (`IndexDetailDialog`). */
        data object ProcessingDetail : Action

        /** Po potvrdení `IndexingService.TASK_STOP` (A18). */
        data object StopProcessing : Action

        /** Podobné a duplikáty: s indexom zoznam, bez indexu `IndexStartFlow` pre `TASK_PHASH`. */
        data object Similar : Action

        data object PcCamera : Action
        data object Pairing : Action

        /** Systémové nastavenia batérie priamo (ako riadok v Nastaveniach). */
        data object BatterySettings : Action

        data object Sphere : Action
        data object Changelog : Action
        data object About : Action
        data object FossifyApps : Action
    }

    /** Kedy je riadok vidno. */
    enum class Show {
        ALWAYS,

        /** len počas behu spracovania (A18) */
        RUNNING,

        /** len na telefóne s kamerou (ako riadok v Nastaveniach) */
        CAMERA,

        /** len keď je beh appky obmedzený optimalizáciou batérie (ako riadok v Nastaveniach) */
        BATTERY_RESTRICTED,

        /** len keď zostava ukazuje odkazy na Google Play (`!hide_google_relations`, A17) */
        GOOGLE_RELATIONS,
    }

    /**
     * Riadky v poradí na karte. [title] = názov (z Nastavení ten istý kľúč), [summary] = stály popis
     * (null = popis počíta karta: stav spracovania, počty podobných).
     */
    enum class Item(
        val section: Section,
        val title: Int,
        val summary: Int?,
        val action: Action,
        val show: Show = Show.ALWAYS,
    ) {
        SETTINGS(Section.TOP, R.string.e1a_more_settings, R.string.e1a_more_settings_sub, Action.Settings),
        PROCESSING(Section.PROCESSING, R.string.e1a_more_processing, null, Action.ProcessingStatus),
        PROCESSING_DETAIL(
            Section.PROCESSING, R.string.e1a_more_processing_detail, R.string.e1a_more_processing_detail_sub,
            Action.ProcessingDetail,
        ),
        PROCESSING_STOP(
            Section.PROCESSING, R.string.e1a_more_processing_stop, R.string.e1a_more_processing_stop_sub,
            Action.StopProcessing, Show.RUNNING,
        ),
        SIMILAR(Section.CLEANUP, R.string.compare_title, null, Action.Similar),
        PC_SERVER(
            Section.CONNECTIONS, R.string.pc_server_title, OPENS_IN_SETTINGS,
            Action.SettingsRow("settings_pc_server_holder"),
        ),
        PC_CAMERA(
            Section.CONNECTIONS, R.string.kamera_title, R.string.e1a_more_pc_camera_sub, Action.PcCamera, Show.CAMERA,
        ),
        PAIRING(Section.CONNECTIONS, R.string.family_pair_title, R.string.e1a_more_pairing_sub, Action.Pairing),
        BATTERY(
            Section.CONNECTIONS, R.string.srv_battery_hint_title, R.string.e1a_more_battery_sub,
            Action.BatterySettings, Show.BATTERY_RESTRICTED,
        ),
        SPHERE(Section.PHOTOGRAPHY, R.string.e1a_more_sphere, R.string.e1a_more_sphere_sub, Action.Sphere),
        PEOPLE_BACKUP(
            Section.BACKUPS, R.string.fb_backup_title, OPENS_IN_SETTINGS,
            Action.SettingsRow("settings_people_backup_holder"),
        ),
        PEOPLE_RESTORE(
            Section.BACKUPS, R.string.fb_restore_title, OPENS_IN_SETTINGS,
            Action.SettingsRow("settings_people_restore_holder"),
        ),
        AUTO_BACKUP(
            Section.BACKUPS, R.string.ta1_auto_backup_title, OPENS_IN_SETTINGS,
            Action.SettingsRow("settings_auto_backup_holder"),
        ),
        AUTO_RESTORE(
            Section.BACKUPS, R.string.ta1_restore_auto_title, OPENS_IN_SETTINGS,
            Action.SettingsRow("settings_auto_restore_holder"),
        ),
        PICASA_IMPORT(
            Section.BACKUPS, R.string.picasa_import_title, OPENS_IN_SETTINGS,
            Action.SettingsRow("settings_picasa_import_holder"),
        ),
        EXPORT_SETTINGS(
            Section.BACKUPS, org.fossify.commons.R.string.export_settings, OPENS_IN_SETTINGS,
            Action.SettingsRow("settings_export_holder"),
        ),
        UPDATES(
            Section.APP, R.string.check_updates_title, OPENS_IN_SETTINGS,
            Action.SettingsRow("settings_check_updates_holder"),
        ),
        WHATS_NEW(Section.APP, R.string.e1a_more_whats_new, R.string.e1a_more_whats_new_sub, Action.Changelog),
        ABOUT(Section.APP, R.string.e1a_more_about, R.string.e1a_more_about_sub, Action.About),
        FOSSIFY_APPS(
            Section.APP, org.fossify.commons.R.string.more_fossify_apps, R.string.e1a_more_fossify_apps_sub,
            Action.FossifyApps, Show.GOOGLE_RELATIONS,
        ),
    }

    /**
     * Stav, od ktorého závisí, čo je vidno. [running] = `IndexStartFlow.isProcessingRunning()` (A34),
     * [canSelfUpdate] = `TestCopy.allowsSelfUpdate` (ostrá appka), [batteryRestricted] = beh appky obmedzuje
     * optimalizácia batérie, [hasCamera] = `PcCameraSupport.hasCamera`, [googleRelations] = `!hide_google_relations`.
     */
    data class Env(
        val running: Boolean,
        val canSelfUpdate: Boolean,
        val batteryRestricted: Boolean,
        val hasCamera: Boolean,
        val googleRelations: Boolean,
    )

    fun isVisible(item: Item, env: Env): Boolean = when (item.show) {
        Show.ALWAYS -> true
        Show.RUNNING -> env.running
        Show.CAMERA -> env.hasCamera
        Show.BATTERY_RESTRICTED -> env.batteryRestricted
        Show.GOOGLE_RELATIONS -> env.googleRelations
    }

    fun visibleItems(env: Env): List<Item> = Item.entries.filter { isVisible(it, env) }

    /** Nadpis sekcie je vidno, keď ho sekcia má a je v nej aspoň jeden viditeľný riadok. */
    fun isSectionVisible(section: Section, env: Env): Boolean =
        section.title != null && Item.entries.any { it.section == section && isVisible(it, env) }

    /**
     * Skontrolovať aktualizácie sa v skúšobnej kópii nedá ťuknúť a ukáže verziu s vetou „skúšobná kópia sa
     * neaktualizuje" (ako riadok v Nastaveniach); ostatné riadky sa ťuknúť dajú vždy.
     */
    fun isClickable(item: Item, env: Env): Boolean = item != Item.UPDATES || env.canSelfUpdate

    /** Popis riadku: v skúšobnej kópii má riadok aktualizácií verziu (`skuska_version_no_update`, s verziou). */
    fun summary(item: Item, env: Env): Int? =
        if (item == Item.UPDATES && !env.canSelfUpdate) R.string.skuska_version_no_update else item.summary

    /** Riadky, ktoré otvoria Nastavenia na riadku: riadok Viac → meno id riadku v Nastaveniach. */
    fun settingsRows(): Map<Item, String> =
        Item.entries.mapNotNull { item -> (item.action as? Action.SettingsRow)?.let { item to it.row } }.toMap()
}
