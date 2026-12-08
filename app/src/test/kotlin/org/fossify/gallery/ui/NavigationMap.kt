package org.fossify.gallery.ui

import android.content.Context
import android.content.Intent
import android.provider.MediaStore
import org.fossify.commons.helpers.FAVORITES
import org.fossify.gallery.activities.CompareListActivity
import org.fossify.gallery.extensions.config
import org.fossify.gallery.helpers.DIRECTORY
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
 * Stráži, že sa pri prestavbe navigácie nič nestratí: dymový test `NavigationMapTest.everyEntry_startsExpectedActivity`
 * ťukne na každý vstup a overí spustenú aktivitu (dynamické riadky [Trigger.Handler] volá cez obsluhu), statický test
 * `conventions.NavigationMapStaticTest` (beží vždy) overí, že id vstupu existuje a kód ho obsluhuje, a pri
 * dynamických riadkoch, že poslucháč riadku obsluhu naozaj volá ([Trigger.Handler.callSites]). Pri zmene navigácie
 * (E1a) sa riadok len PREPÍŠE na nové miesto ([Row.place], [Row.trigger]); cieľ ([Row.target]) sa mení len vtedy,
 * keď sa mení aj správanie.
 * Vstupy bez novej aktivity (služba, dialóg, prepínač) sú vo [FunctionMap].
 */
object NavigationMap {

    /** Kde je vstup dnes (pre čitateľa tabuľky a výpis testu). */
    enum class Place(val title: String) {
        TOOLBAR("horná lišta / ⋮"),
        HOME("Domov"),
        FOLDERS("Priečinky"),
        RECENT("Posledné"),
        EXPLORE("Preskúmať"),
        MEDIA("priečinok v režime „Zobraziť všetko“ (MediaActivity)"),
    }

    sealed interface Trigger {
        /** Obrazovka, na ktorej je vstup ([MAIN] = MainActivity, [MEDIA_SHOW_ALL] = MediaActivity so `showAll`). */
        val screen: Screen get() = Screen.MAIN

        /** Položka menu v hornej lište (id z `res/menu/menu_main.xml`) cez `performIdentifierAction`. */
        data class Menu(val id: String) : Trigger

        /** Ťuk (`performClick`) na pohľad s týmto id. */
        data class Click(val id: String) : Trigger

        /**
         * Dynamický vstup (riadok zoznamu, dlaždica mriežky), ktorý v Robolectricu bez fotiek v MediaStore nevznikne:
         * test zavolá obsluhu [method] MainActivity s argumentom z [arg] – tú istú, ktorú volá poslucháč riadku.
         * Že ťuk na riadok naozaj vedie do [method], dymový test neoverí – stráži to statický test cez [callSites]:
         * aspoň jedno miesto musí obsahovať volanie `method(` (poslucháč riadku), ďalšie môžu strážiť, odkiaľ sa
         * riadok berie (napr. virtuálne priečinky Obľúbené a Kôš pridané do mriežky).
         */
        data class Handler(
            val method: String,
            val callSites: List<CallSite>,
            val arg: (SmokeFixtures) -> String,
        ) : Trigger

        /** Miesto v kóde obrazovky: všetky [needles] musia byť v tele funkcie [inFunction]. */
        data class CallSite(val inFunction: String, val needles: List<String>)

        /** Položka ⋮ v MediaActivity otvorenej v režime „Zobraziť obsah všetkých priečinkov“. */
        data class MediaMenu(val id: String) : Trigger {
            override val screen: Screen get() = Screen.MEDIA_SHOW_ALL
        }

        /** V Robolectricu sa vstup nedá vyvolať ([why]); stráži ho len statický test: [needles] v súbore [file]. */
        data class Static(val why: String, val file: String, val needles: List<String>) : Trigger
    }

    enum class Screen(val handlerFile: String) {
        MAIN("activities/MainActivity.kt"),
        MEDIA_SHOW_ALL("activities/MediaActivity.kt"),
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

    private val toolbar = listOf(
        Row("r. 3", Place.TOOLBAR, "Otvoriť fotoaparát", Trigger.Menu("open_camera"),
            Target(action = MediaStore.INTENT_ACTION_STILL_IMAGE_CAMERA)),
        Row("r. 4", Place.TOOLBAR, "Zobraziť obsah všetkých priečinkov", Trigger.Menu("show_all"),
            Target(
                activity = "$APP.activities.MediaActivity",
                extras = mapOf(DIRECTORY to ""),
                onlyListedExtras = true,
                state = "config.showAll = true (trvalý režim, OD-5)" to { c: Context -> c.config.showAll },
            ),
            note = "MainActivity sa zavrie (finish); späť vedie X23"),
        Row("r. 10", Place.TOOLBAR, "Guľová fotka 360° (Sféra)", Trigger.Menu("sphere_capture"),
            Target(activity = "$APP.sphere.SphereCaptureActivity", onlyListedExtras = true)),
        Row("r. 16", Place.TOOLBAR, "Otvoriť Kôš", Trigger.Menu("open_recycle_bin"),
            screen("MediaActivity", DIRECTORY to RECYCLE_BIN),
            note = "viditeľné len pri zapnutom Koši, ktorý nie je pripnutý v mriežke"),
        Row("r. 17", Place.TOOLBAR, "Nastavenia", Trigger.Menu("settings"), screen("SettingsActivity")),
        Row("r. 18", Place.TOOLBAR, "O aplikácii", Trigger.Menu("about"),
            Target(activity = "org.fossify.commons.activities.AboutActivity")),
        Row("r. 19", Place.TOOLBAR, "Ďalšie aplikácie Fossify", Trigger.Menu("more_apps_from_us"),
            Target(action = Intent.ACTION_VIEW),
            note = "vo variante foss skrytá (hide_google_relations), obsluha ostáva"),
    )

    private val home = listOf(
        Row("r. 24", Place.HOME, "Hľadať osobu, text, miesto alebo predmet…", Trigger.Click("home_search"),
            screen("SearchActivity")),
        Row("r. 25", Place.HOME, "Na upratanie (s indexom podobných)",
            Trigger.Static(
                why = "poslucháč sa nastaví až po výpočte HomeStats a v Robolectricu nie je pHash index",
                file = Screen.MAIN.handlerFile,
                needles = listOf("stats.hasPhashIndex", "Destinations.similar(this, stats.preferredTab)"),
            ),
            Target(activity = "$APP.activities.CompareListActivity"),
            note = "s extra CompareListActivity.EXTRA_TAB = záložka s najviac skupinami (preferredTab); " +
                "bez indexu spustí spracovanie – FunctionMap"),
        Row("r. 26", Place.HOME, "Karta Spomienka (len pri nájdenej spomienke)",
            Trigger.Static(
                why = "karta sa ukáže len keď Memories.build niečo nájde – v Robolectricu nie sú fotky v MediaStore",
                file = Screen.MAIN.handlerFile,
                needles = listOf("page.homeMemories.setOnClickListener", "startActivity(Destinations.memories(this))"),
            ),
            screen("MemoriesActivity")),
        Row("r. 27", Place.HOME, "Dlaždica Ľudia", Trigger.Click("home_tile_people"), screen("PeopleActivity")),
        Row("r. 28", Place.HOME, "Dlaždica Dokumenty", Trigger.Click("home_tile_docs"), screen("DocsActivity")),
        Row("r. 29", Place.HOME, "Dlaždica Miesta", Trigger.Click("home_tile_places"), screen("MapActivity")),
        Row("r. 30", Place.HOME, "Dlaždica Spomienky (vždy, aj bez spomienok)", Trigger.Click("home_tile_memories"),
            screen("MemoriesActivity")),
        Row("r. 31", Place.HOME, "Dlaždica Fotoaparát", Trigger.Click("home_tile_camera"),
            Target(action = MediaStore.INTENT_ACTION_STILL_IMAGE_CAMERA)),
        Row("r. 32", Place.HOME, "Dlaždica Obľúbené", Trigger.Click("home_tile_favorites"), folder(FAVORITES),
            note = "itemClicked(FAVORITES): kontrola zámku a výsledok výberu – Destinations ho nenahrádza"),
        Row("r. 35", Place.HOME, "Riadok priečinka v zozname Domova",
            Trigger.Handler(
                "itemClicked",
                listOf(CallSite("refreshHomeFolders", listOf("item.setOnClickListener { itemClicked(dir.path) }"))),
            ) { it.dir.absolutePath },
            folder(FIXTURE_DIR),
            note = "riadky sú dynamické (home_folders_list), poslucháč volá itemClicked(dir.path)"),
    )

    // ťuk na dlaždicu mriežky Priečinkov: DirectoryAdapter v setupAdapter → itemClicked(path)
    private val gridTap = CallSite("setupAdapter", listOf("DirectoryAdapter(", "itemClicked(path)"))

    private val pages = listOf(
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
        Row("r. 43", Place.RECENT, "Ťuk na fotku v Posledných",
            Trigger.Handler(
                "openRecentPhoto",
                listOf(
                    CallSite("loadRecentPage", listOf("onClick = { path -> openRecentPhoto(path) }")),
                    CallSite("openRecentPhoto", listOf("PathTransfer.forViewer = mRecentPaths")),
                ),
            ) { it.photo.absolutePath },
            Target(
                activity = "$APP.activities.ViewPagerActivity",
                extras = mapOf(PATH to FIXTURE_PHOTO, SKIP_AUTHENTICATION to true, SHOW_ALL to false),
                onlyListedExtras = true,
            ),
            note = "listovanie ostane v zozname Posledné (PathTransfer.forViewer)"),
    )

    private val explore = listOf(
        Row("r. 47", Place.EXPLORE, "Karta Spomienky", Trigger.Click("explore_memories"), screen("MemoriesActivity")),
        Row("r. 48", Place.EXPLORE, "Karta Ľudia", Trigger.Click("explore_people"), screen("PeopleActivity")),
        Row("r. 49", Place.EXPLORE, "Karta Miesta", Trigger.Click("explore_places"), screen("MapActivity")),
        Row("r. 50", Place.EXPLORE, "Karta Dokumenty", Trigger.Click("explore_docs"), screen("DocsActivity")),
        Row("r. 51", Place.EXPLORE, "Karta Špeciálne fotky", Trigger.Click("explore_special"),
            screen("SpecialActivity")),
        Row("r. 52", Place.EXPLORE, "Karta Podobné a duplikáty", Trigger.Click("explore_similar"),
            screen("CompareListActivity").copy(absent = setOf(CompareListActivity.EXTRA_TAB)),
            note = "bez záložky: otvorí naposledy uloženú (CompareListActivity PREF_TAB)"),
        Row("r. 53", Place.EXPLORE, "Karta Hľadať čokoľvek", Trigger.Click("explore_search"), screen("SearchActivity")),
    )

    private val external = listOf(
        Row("X23", Place.MEDIA, "⋮ Zobraziť priečinky (návrat zo „Zobraziť všetko“)", Trigger.MediaMenu("folder_view"),
            Target(
                activity = "$APP.activities.MainActivity",
                onlyListedExtras = true,
                state = "config.showAll = false" to { c: Context -> !c.config.showAll },
            ),
            note = "spúšťa NOVÚ MainActivity (tá sa pri „Zobraziť všetko“ zavrela); samotný finish by zavrel appku"),
    )

    val rows: List<Row> = toolbar + home + pages + explore + external

    // zástupné hodnoty, ktoré test nahradí skutočnou cestou z SmokeFixtures
    const val FIXTURE_DIR = "<SmokeFixtures.dir>"
    const val FIXTURE_PHOTO = "<SmokeFixtures.photo>"
}
