package org.fossify.gallery.ui

import android.content.Context
import android.content.Intent
import android.provider.MediaStore
import org.fossify.commons.helpers.FAVORITES
import org.fossify.gallery.activities.CompareListActivity
import org.fossify.gallery.activities.main.MainTab
import org.fossify.gallery.extensions.config
import org.fossify.gallery.helpers.DIRECTORY
import org.fossify.gallery.helpers.Destinations
import org.fossify.gallery.helpers.GET_ANY_INTENT
import org.fossify.gallery.helpers.GET_IMAGE_INTENT
import org.fossify.gallery.helpers.GET_VIDEO_INTENT
import org.fossify.gallery.helpers.PATH
import org.fossify.gallery.helpers.RECYCLE_BIN
import org.fossify.gallery.helpers.SHOW_ALL
import org.fossify.gallery.helpers.SKIP_AUTHENTICATION
import org.fossify.gallery.ui.NavigationMap.Trigger.CallSite

/**
 * Mapa vstupov hlavnej obrazovky, ktoré otvárajú inú obrazovku: vstup → očakávaná aktivita a kľúčové extras.
 * Riadky = audit 0.69 `audit-1-mapa.md` tab. 1 (stĺpec [Row.audit] = číslo riadku) a vstup X23.
 *
 * Od E1a krok 1 sú riadky na štyroch kartách (Fotky, Priečinky, Hľadať, Viac); riadky, ktoré podľa dodatku e1a-1
 * zanikli (r. 24, 31, 35, 52, 53), nahrádza iný vstup – poznámka pri ňom. Od kroku 2 vedú Kôš (r. 16), Dokumenty
 * (r. 28, 50), Obľúbené (r. 32) a Špeciálne fotky (r. 51) z čipov riadku Zbierky na Priečinkoch a pribudol čip Sféry.
 *
 * Stráži, že sa pri prestavbe navigácie nič nestratí: dymový test `NavigationMapTest.everyEntry_startsExpectedActivity`
 * ťukne na každý vstup a overí spustenú aktivitu (dynamické riadky [Trigger.Handler] volá cez obsluhu), statický test
 * `conventions.NavigationMapStaticTest` (beží vždy) overí, že id vstupu existuje a kód ho obsluhuje, a pri
 * dynamických riadkoch, že poslucháč riadku obsluhu naozaj volá ([Trigger.Handler.callSites]). Pri zmene navigácie
 * (E1a) sa riadok len PREPÍŠE na nové miesto ([Row.place], [Row.trigger]); cieľ ([Row.target]) sa mení len vtedy,
 * keď sa mení aj správanie.
 * Vstupy bez novej aktivity (služba, dialóg, prepínač) sú vo [FunctionMap].
 */
object NavigationMap {

    /** Kde je vstup (pre čitateľa tabuľky a výpis testu). */
    enum class Place(val title: String) {
        TOOLBAR("horná lišta / ⋮"),
        PHOTOS("Fotky"),
        FOLDERS("Priečinky"),
        SEARCH("Hľadať"),
        MORE("Viac"),
        MEDIA("priečinok v režime „Zobraziť všetko“ (MediaActivity)"),
    }

    sealed interface Trigger {
        /** Obrazovka (a súbor s obsluhou), na ktorej je vstup ([Screen.MAIN] = MainActivity). */
        val screen: Screen get() = Screen.MAIN

        /** Položka menu v hornej lište (id z `res/menu/menu_main.xml`) cez `performIdentifierAction`. */
        data class Menu(val id: String) : Trigger

        /** Ťuk (`performClick`) na pohľad s týmto id; obsluha je v súbore [screen] (napr. karta). */
        data class Click(val id: String, override val screen: Screen = Screen.MAIN) : Trigger

        /**
         * Dynamický vstup (riadok zoznamu, dlaždica mriežky), ktorý v Robolectricu bez fotiek v MediaStore nevznikne:
         * test zavolá obsluhu [method] MainActivity (pri [screen] s kartou obsluhu tej karty) s argumentom z [arg] –
         * tú istú, ktorú volá poslucháč riadku.
         * Že ťuk na riadok naozaj vedie do [method], dymový test neoverí – stráži to statický test cez [callSites]:
         * aspoň jedno miesto musí obsahovať volanie `method(` (poslucháč riadku), ďalšie môžu strážiť, odkiaľ sa
         * riadok berie (napr. virtuálne priečinky Obľúbené a Kôš pridané do mriežky).
         */
        data class Handler(
            val method: String,
            val callSites: List<CallSite>,
            override val screen: Screen = Screen.MAIN,
            val arg: (SmokeFixtures) -> String,
        ) : Trigger

        /** Miesto v kóde obrazovky: všetky [needles] musia byť v tele funkcie [inFunction]. */
        data class CallSite(val inFunction: String, val needles: List<String>)

        /** Položka ⋮ v MediaActivity otvorenej v režime „Zobraziť obsah všetkých priečinkov“. */
        data class MediaMenu(val id: String) : Trigger {
            override val screen: Screen get() = Screen.MEDIA_SHOW_ALL
        }

        /**
         * Pole hľadania v hornej lište na karte [tab] pri nastavení „Hľadať vo všetkých súboroch“
         * ([searchAllFilesByDefault]): ťuk na pole; pri [typedText] sa do poľa napíše text a ťukne sa na odkaz pod
         * ním (`directories_switch_searching`). Dymový test overí aj to, že sa karta neprepla.
         */
        data class SearchField(
            val tab: MainTab,
            val searchAllFilesByDefault: Boolean,
            val typedText: String? = null,
        ) : Trigger

        /** V Robolectricu sa vstup nedá vyvolať ([why]); stráži ho len statický test: [needles] v súbore [file]. */
        data class Static(val why: String, val file: String, val needles: List<String>) : Trigger
    }

    /** Súbor s obsluhou vstupu; [tab] = obsluha je v objekte karty (`MainActivity.mPages`), nie v aktivite. */
    enum class Screen(val handlerFile: String, val tab: MainTab? = null) {
        MAIN("activities/MainActivity.kt"),
        MEDIA_SHOW_ALL("activities/MediaActivity.kt"),
        PHOTOS_TAB("activities/main/PhotosTab.kt", MainTab.PHOTOS),
        MEMORY_STRIP("activities/main/MemoryStrip.kt", MainTab.PHOTOS),
        SEARCH_TAB("activities/main/SearchTab.kt", MainTab.SEARCH),
        MORE_TAB("activities/main/MoreTab.kt", MainTab.MORE),

        /** riadok Zbierky na Priečinkoch (čipy) */
        COLLECTIONS_ROW("activities/main/CollectionsRow.kt"),
    }

    /**
     * Očakávaný spustený intent. [activity] = plné meno triedy cieľa (null pri systémovej akcii [action]),
     * [extras] musia mať presne tieto hodnoty, [absent] nesmú byť v intente, [onlyListedExtras] = iné extras nie sú,
     * [forResult] = spúšťa sa cez `startActivityForResult`. [state] = čo ešte musí platiť po ťuku (popis → podmienka).
     */
    data class Target(
        val activity: String? = null,
        val action: String? = null,
        val extras: Map<String, Any> = emptyMap(),
        val absent: Set<String> = emptySet(),
        val onlyListedExtras: Boolean = false,
        val forResult: Boolean = false,
        val state: Pair<String, (Context) -> Boolean>? = null,
    )

    data class Row(
        val audit: String,
        val place: Place,
        val label: String,
        val trigger: Trigger,
        val target: Target,
        val note: String = "",
        /** Dáta appky pred spustením obrazovky (napr. priečinok, ktorý má načítanie Priečinkov nájsť). */
        val prepare: (Context, SmokeFixtures) -> Unit = { _, _ -> },
    )

    private const val APP = "org.fossify.gallery"

    private fun screen(simpleName: String, vararg extras: Pair<String, Any>) =
        Target(activity = "$APP.activities.$simpleName", extras = mapOf(*extras), onlyListedExtras = true)

    // otvorenie priečinka z hlavnej obrazovky: itemClicked → handleMediaIntent (startActivityForResult, nie výber)
    private fun folder(directory: String) = Target(
        activity = "$APP.activities.MediaActivity",
        extras = mapOf(
            DIRECTORY to directory,
            SKIP_AUTHENTICATION to true,
            GET_IMAGE_INTENT to false,
            GET_VIDEO_INTENT to false,
            GET_ANY_INTENT to false,
            Intent.EXTRA_ALLOW_MULTIPLE to false,
        ),
        forResult = true,
    )

    private val searchScreen = screen("SearchActivity")

    // pole v hornej lište (OD-3, A38): Fotky, Hľadať a Viac vždy Hľadanie; Priečinky podľa nastavenia
    private val searchField = listOf(
        Row("r. 1", Place.TOOLBAR, "Pole hľadania na Fotkách", Trigger.SearchField(MainTab.PHOTOS, true),
            searchScreen, note = "kartu neprepne"),
        Row("r. 1", Place.TOOLBAR, "Pole hľadania na Hľadať", Trigger.SearchField(MainTab.SEARCH, true),
            searchScreen, note = "kartu neprepne"),
        Row("r. 1", Place.TOOLBAR, "Pole hľadania vo Viac", Trigger.SearchField(MainTab.MORE, true),
            searchScreen, note = "kartu neprepne"),
        Row("r. 1", Place.TOOLBAR, "Pole hľadania na Priečinkoch (hľadať vo všetkých súboroch)",
            Trigger.SearchField(MainTab.FOLDERS, true), searchScreen,
            note = "pri vypnutom nastavení pole filtruje priečinky – r. 2"),
        Row("r. 2", Place.TOOLBAR, "Odkaz pod filtrom priečinkov (nastavenie vypnuté, napísaný text)",
            Trigger.SearchField(MainTab.FOLDERS, false, typedText = "pes"), searchScreen,
            note = "pri výbere pre inú appku je odkaz skrytý (MainScreenSmokeTest)"),
    )

    private val toolbar = listOf(
        Row("r. 3", Place.TOOLBAR, "Otvoriť fotoaparát", Trigger.Menu("open_camera"),
            Target(action = MediaStore.INTENT_ACTION_STILL_IMAGE_CAMERA),
            note = "ikona na Fotkách a Priečinkoch; nahrádza aj dlaždicu Fotoaparát (r. 31)"),
        Row("r. 4", Place.TOOLBAR, "Zobraziť obsah všetkých priečinkov", Trigger.Menu("show_all"),
            Target(
                activity = "$APP.activities.MediaActivity",
                extras = mapOf(DIRECTORY to ""),
                onlyListedExtras = true,
                state = "config.showAll = true (trvalý režim, OD-5)" to { c: Context -> c.config.showAll },
            ),
            note = "MainActivity sa zavrie (finish); späť vedie X23"),
        Row("r. 10", Place.TOOLBAR, "⋮ Guľová fotka 360° (Sféra) – núdzový režim", Trigger.Menu("sphere_capture"),
            Target(activity = "$APP.sphere.SphereCaptureActivity", onlyListedExtras = true),
            note = "v ⋮ len v núdzovom režime (A35), inak riadok Sféra vo Viac"),
        Row("r. 17", Place.TOOLBAR, "⋮ Nastavenia – núdzový režim", Trigger.Menu("settings"),
            screen("SettingsActivity"), note = "v ⋮ len v núdzovom režime (A35), inak prvý riadok Viac"),
        Row("r. 18", Place.TOOLBAR, "⋮ O aplikácii – núdzový režim", Trigger.Menu("about"),
            Target(activity = "org.fossify.commons.activities.AboutActivity"),
            note = "v ⋮ len v núdzovom režime (A35), inak riadok vo Viac"),
    )

    private val photos = listOf(
        Row("r. 26", Place.PHOTOS, "Karta Spomienka v páse nad mriežkou (len pri nájdenej spomienke)",
            Trigger.Click("photos_memory_card", Screen.MEMORY_STRIP), screen("MemoriesActivity"),
            note = "karta je vidieť len keď Memories.build niečo nájde; poslucháč sa nastaví vždy v bind()"),
        Row("r. 47", Place.PHOTOS, "„Všetky ›“ v riadku karty Spomienka",
            Trigger.Click("photos_memories_all", Screen.MEMORY_STRIP), screen("MemoriesActivity"),
            note = "nahrádza kartu Spomienky z Preskúmať"),
        Row("r. 30", Place.PHOTOS, "Odkaz „Všetky spomienky ›“ (bez spomienky)",
            Trigger.Click("photos_memories_link", Screen.MEMORY_STRIP), screen("MemoriesActivity"),
            note = "nahrádza dlaždicu Spomienky z Domova"),
        Row("r. 43", Place.PHOTOS, "Ťuk na fotku vo Fotkách",
            Trigger.Handler(
                "openRecentPhoto",
                listOf(
                    CallSite("showPhotos", listOf("onClick = { path -> openRecentPhoto(path) }")),
                    CallSite("openRecentPhoto", listOf("PathTransfer.forViewer = state.recentPaths")),
                ),
                Screen.PHOTOS_TAB,
            ) { it.photo.absolutePath },
            Target(
                activity = "$APP.activities.ViewPagerActivity",
                extras = mapOf(PATH to FIXTURE_PHOTO, SKIP_AUTHENTICATION to true, SHOW_ALL to false),
                onlyListedExtras = true,
            ),
            note = "listovanie ostane v zozname Fotky (PathTransfer.forViewer)"),
    )

    // ťuk na dlaždicu mriežky Priečinkov: DirectoryAdapter v setupAdapter → itemClicked(path)
    private val gridTap = CallSite("setupAdapter", listOf("DirectoryAdapter(", "itemClicked(path)"))

    // riadok Zbierky (E1a krok 2, A25): čipy nad mriežkou Priečinkov
    private val collections = listOf(
        Row("r. 32", Place.FOLDERS, "Čip Obľúbené (keď Obľúbené nie sú v mriežke)",
            Trigger.Click("collections_favorites", Screen.COLLECTIONS_ROW), folder(FAVORITES),
            note = "itemClicked(FAVORITES) cez MainActivity (A36): kontrola zámku a výsledok výberu; " +
                "pri 0 obľúbených je vidno"),
        Row("r. 28", Place.FOLDERS, "Čip Dokumenty (bývalá dlaždica Domova)",
            Trigger.Click("collections_docs", Screen.COLLECTIONS_ROW), screen("DocsActivity"), note = "vždy"),
        Row("r. 50", Place.FOLDERS, "Čip Dokumenty (bývalá karta Preskúmať)",
            Trigger.Click("collections_docs", Screen.COLLECTIONS_ROW), screen("DocsActivity"),
            note = "bez čísla (počet ide mimo Visibility, A16)"),
        Row("r. 51", Place.FOLDERS, "Čip Špeciálne fotky",
            Trigger.Click("collections_special", Screen.COLLECTIONS_ROW), screen("SpecialActivity"),
            note = "vždy; bez čísla (A31)"),
        Row("A25", Place.FOLDERS, "Čip Sféry (skratka na priečinok Pictures/Sfera)",
            Trigger.Click("collections_spheres", Screen.COLLECTIONS_ROW), folder(FIXTURE_SPHERE_DIR),
            note = "len keď je priečinok v zozname Priečinkov a nie je zamknutý; priečinok v mriežke ostáva",
            prepare = { context, fixtures -> CollectionsFixtures.sphereFolder(context, fixtures.sphere) }),
        Row("r. 16", Place.FOLDERS, "Čip Kôš (keď Kôš nie je v mriežke)",
            Trigger.Click("collections_recycle_bin", Screen.COLLECTIONS_ROW),
            screen("MediaActivity", DIRECTORY to RECYCLE_BIN),
            note = "openRecycleBin; len pri zapnutom Koši, aj pri prázdnom; z ⋮ zmizol"),
    )

    private val folders = listOf(
        Row("r. 37", Place.FOLDERS, "Ťuk na priečinok v mriežke",
            Trigger.Handler("itemClicked", listOf(gridTap)) { it.dir.absolutePath }, folder(FIXTURE_DIR),
            note = "mriežka (directories_grid) je dynamická, DirectoryAdapter volá itemClicked(path)"),
        Row("r. 38", Place.FOLDERS, "Virtuálny priečinok Obľúbené v mriežke",
            Trigger.Handler(
                "itemClicked",
                listOf(gridTap, CallSite("gotDirectories", listOf("path = FAVORITES", "dirs.add(0, favorites)"))),
            ) { FAVORITES },
            folder(FAVORITES)),
        Row("r. 38", Place.FOLDERS, "Virtuálny priečinok Kôš v mriežke",
            Trigger.Handler(
                "itemClicked",
                listOf(gridTap, CallSite("gotDirectories", listOf("path = RECYCLE_BIN", "dirs.add(0, recycleBin)"))),
            ) { RECYCLE_BIN },
            folder(RECYCLE_BIN)),
    )

    // karty Hľadať: bývalé dlaždice Domova (r. 27, 29) a karty Preskúmať (r. 48, 49) na jednom mieste
    private val search = listOf(
        Row("r. 27", Place.SEARCH, "Karta Ľudia (bývalá dlaždica Domova)",
            Trigger.Click("search_people", Screen.SEARCH_TAB), screen("PeopleActivity")),
        Row("r. 48", Place.SEARCH, "Karta Ľudia (bývalá karta Preskúmať)",
            Trigger.Click("search_people", Screen.SEARCH_TAB), screen("PeopleActivity")),
        Row("r. 29", Place.SEARCH, "Karta Miesta (bývalá dlaždica Domova)",
            Trigger.Click("search_places", Screen.SEARCH_TAB), screen("MapActivity")),
        Row("r. 49", Place.SEARCH, "Karta Miesta (bývalá karta Preskúmať)",
            Trigger.Click("search_places", Screen.SEARCH_TAB), screen("MapActivity")),
    )

    private val more = listOf(
        Row("r. 17", Place.MORE, "Nastavenia (prvý riadok)", Trigger.Click("more_settings", Screen.MORE_TAB),
            screen("SettingsActivity")),
        Row("r. 25", Place.MORE, "Podobné a duplikáty (s indexom podobných)",
            Trigger.Static(
                why = "záložka sa vyberie až po výpočte HomeStats a v Robolectricu nie je pHash index",
                file = Screen.MORE_TAB.handlerFile,
                needles = listOf("stats.hasPhashIndex", "Destinations.similar(activity, stats.preferredTab)"),
            ),
            Target(activity = "$APP.activities.CompareListActivity"),
            note = "s extra CompareListActivity.EXTRA_TAB = záložka s najviac skupinami (preferredTab); " +
                "bez indexu spustí spracovanie – FunctionMap"),
        Row("r. 25", Place.MORE, "Podobné a duplikáty pred výpočtom počtov",
            Trigger.Click("more_similar", Screen.MORE_TAB),
            screen("CompareListActivity").copy(absent = setOf(CompareListActivity.EXTRA_TAB)),
            note = "bez záložky: otvorí naposledy uloženú (CompareListActivity PREF_TAB); nahrádza aj r. 52"),
        Row("r. 10", Place.MORE, "Sféra", Trigger.Click("more_sphere", Screen.MORE_TAB),
            Target(activity = "$APP.sphere.SphereCaptureActivity", onlyListedExtras = true)),
        Row("r. 18", Place.MORE, "O aplikácii", Trigger.Click("more_about", Screen.MORE_TAB),
            Target(activity = "org.fossify.commons.activities.AboutActivity")),
        Row("A40", Place.MORE, "Čo je nové", Trigger.Click("more_whats_new", Screen.MORE_TAB),
            screen("ChangelogActivity"), note = "nový riadok (ako Čo je nové v Nastaveniach)"),
        Row("r. 19", Place.MORE, "Ďalšie aplikácie Fossify", Trigger.Click("more_fossify_apps", Screen.MORE_TAB),
            Target(action = Intent.ACTION_VIEW),
            note = "riadok vo Viac len pri !hide_google_relations (A17; vo variante foss skrytý, obsluha ostáva); " +
                "z ⋮ odstránená"),
        Row("A40", Place.MORE, "Fotoaparát pre PC", Trigger.Click("more_pc_camera", Screen.MORE_TAB),
            Target(activity = "$APP.pccamera.PcCameraActivity", onlyListedExtras = true),
            note = "riadok len s kamerou (ako v Nastaveniach)"),
        Row("A40", Place.MORE, "Prepojený telefón", Trigger.Click("more_pairing", Screen.MORE_TAB),
            Target(activity = "$APP.family.PairingActivity", onlyListedExtras = true)),
        Row("A40", Place.MORE, "Pomoc s batériou", Trigger.Click("more_battery", Screen.MORE_TAB),
            Target(action = android.provider.Settings.ACTION_APPLICATION_DETAILS_SETTINGS),
            note = "riadok len pri obmedzenom behu appky; náhradne zoznam optimalizácie batérie (BatterySettings.kt)"),
    ) + settingsLinks()

    // A40, D11: riadky, ktoré v 0.69.0 len otvoria Nastavenia posunuté na svoj riadok (Destinations.EXTRA_FOCUS_ROW);
    // Skontrolovať aktualizácie sa v skúšobnej kópii ťuknúť nedá – stráži FunctionMap (Inspect) a MoreTabSmokeTest
    private fun settingsLinks(): List<Row> = listOf(
        "more_pc_server" to "settings_pc_server_holder",
        "more_people_backup" to "settings_people_backup_holder",
        "more_people_restore" to "settings_people_restore_holder",
        "more_auto_backup" to "settings_auto_backup_holder",
        "more_auto_restore" to "settings_auto_restore_holder",
        "more_picasa_import" to "settings_picasa_import_holder",
        "more_export_settings" to "settings_export_holder",
    ).map { (id, row) ->
        Row("A40", Place.MORE, "Odkaz do Nastavení: $row", Trigger.Click(id, Screen.MORE_TAB),
            screen("SettingsActivity", Destinations.EXTRA_FOCUS_ROW to row))
    }

    private val external = listOf(
        Row("X23", Place.MEDIA, "⋮ Zobraziť priečinky (návrat zo „Zobraziť všetko“)", Trigger.MediaMenu("folder_view"),
            Target(
                activity = "$APP.activities.MainActivity",
                onlyListedExtras = true,
                state = "config.showAll = false" to { c: Context -> !c.config.showAll },
            ),
            note = "spúšťa NOVÚ MainActivity (tá sa pri „Zobraziť všetko“ zavrela); samotný finish by zavrel appku"),
    )

    val rows: List<Row> = searchField + toolbar + photos + collections + folders + search + more + external

    // zástupné hodnoty, ktoré test nahradí skutočnou cestou z SmokeFixtures
    const val FIXTURE_DIR = "<SmokeFixtures.dir>"
    const val FIXTURE_PHOTO = "<SmokeFixtures.photo>"
    const val FIXTURE_SPHERE_DIR = "<CollectionsRow.spherePath>"
}
