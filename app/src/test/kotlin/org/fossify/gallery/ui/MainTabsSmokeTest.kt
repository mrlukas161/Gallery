package org.fossify.gallery.ui

import android.app.Activity
import android.app.Application
import android.content.Context
import android.content.Intent
import android.os.Environment
import android.view.View
import android.view.ViewGroup
import android.widget.RadioButton
import android.widget.TextView
import androidx.recyclerview.widget.RecyclerView
import androidx.test.core.app.ActivityScenario
import androidx.test.core.app.ApplicationProvider
import androidx.viewpager.widget.ViewPager
import com.google.android.material.bottomnavigation.BottomNavigationView
import org.fossify.commons.adapters.MyRecyclerViewAdapter
import org.fossify.commons.extensions.baseConfig
import org.fossify.commons.views.MySearchMenu
import org.fossify.gallery.R
import org.fossify.gallery.activities.MainActivity
import org.fossify.gallery.activities.SettingsActivity
import org.fossify.gallery.activities.main.MainScreenState
import org.fossify.gallery.activities.main.MainTab
import org.fossify.gallery.activities.main.navId
import org.fossify.gallery.activities.main.titleRes
import org.fossify.gallery.adapters.DirectoryAdapter
import org.fossify.gallery.extensions.config
import org.fossify.gallery.helpers.DIRECTORY
import org.fossify.gallery.safety.TestCopy
import org.junit.After
import org.junit.Assert.assertEquals
import org.junit.Assert.assertFalse
import org.junit.Assert.assertNotNull
import org.junit.Assert.assertTrue
import org.junit.Assume.assumeTrue
import org.junit.Before
import org.junit.Rule
import org.junit.Test
import org.junit.rules.TemporaryFolder
import org.junit.runner.RunWith
import org.robolectric.RobolectricTestRunner
import org.robolectric.Shadows.shadowOf
import org.robolectric.shadows.ShadowDialog
import java.io.File

// Štyri karty hlavnej obrazovky (E1a krok 1): úvodná karta, prepnutie (ťuk aj potiahnutie) volá onShown, otočenie
// zachová kartu a jej obsah, predvolený priečinok a „Zobraziť všetko" pri studenom štarte, Späť, pole v lište,
// karta Viac, veta o strope Fotiek, zneplatnenie cache a jednorazový pás po aktualizácii.
// Vstupy kariet (ťuk → obrazovka) skúša NavigationMapTest, spracovanie vo Viac FunctionMapTest.
@RunWith(RobolectricTestRunner::class)
class MainTabsSmokeTest {

    @get:Rule
    val tmp = TemporaryFolder()

    private lateinit var app: Application

    @Before
    fun setUp() {
        app = ApplicationProvider.getApplicationContext()
        SmokeEnv.setUp(app)
    }

    @After
    fun tearDown() = SmokeEnv.tearDown()

    @Test
    fun startNaKazdejKarteUkazeJejObsah() {
        for (tab in MainTab.entries) {
            setStartTab(tab)
            launch().use { scenario ->
                scenario.onActivity { activity ->
                    assertEquals("$tab: karta pagera", tab.ordinal, pager(activity).currentItem)
                    assertEquals("$tab: lišta", tab.navId, nav(activity).selectedItemId)
                    assertTrue("$tab: obsah karty nie je vidieť", activity.findViewById<View>(rootOf(tab)).isShown)
                    assertShown(activity, tab)
                    println("DYM karty štart $tab: OK")
                }
            }
            SmokeEnv.assertNoBackgroundCrash("štart na $tab")
        }
    }

    @Test
    fun prepnutieTukomAjPotiahnutimVolaOnShown() {
        launch().use { scenario ->
            scenario.onActivity { activity ->
                assertEquals(MainTab.FOLDERS.ordinal, pager(activity).currentItem)
                // ťuk na lištu
                activity.findViewById<View>(MainTab.MORE.navId).performClick()
                SmokeEnv.settle()
                assertShown(activity, MainTab.MORE)
                // setCurrentItem = náhrada potiahnutia; lišta sa zosynchronizuje
                for (tab in listOf(MainTab.SEARCH, MainTab.PHOTOS)) {
                    pager(activity).setCurrentItem(tab.ordinal, false)
                    SmokeEnv.settle()
                    assertEquals("$tab: lišta po potiahnutí", tab.navId, nav(activity).selectedItemId)
                    assertShown(activity, tab)
                }
            }
        }
        SmokeEnv.assertNoBackgroundCrash("prepnutie kariet")
    }

    @Test
    fun otocenieZachovaKartuAObsahAPredvolenyPriecinokNeotvoriZnova() {
        val dir = SmokeFixtures(tmp.root).dir
        app.config.defaultFolder = dir.absolutePath
        setStartTab(MainTab.PHOTOS)
        launch().use { scenario ->
            scenario.onActivity { activity ->
                val started = started(activity)
                assertTrue(
                    "studený štart nespustil predvolený priečinok: ${started.map { it.component }}",
                    started.any { isMedia(it) && it.getStringExtra(DIRECTORY) == dir.absolutePath },
                )
                pager(activity).setCurrentItem(MainTab.MORE.ordinal, false)
                SmokeEnv.settle()
                pager(activity).setCurrentItem(MainTab.PHOTOS.ordinal, false)
                SmokeEnv.settle()
                assertNotNull("Fotky nemajú adaptér", grid(activity).adapter)
            }
            scenario.recreate()
            SmokeEnv.settle()
            scenario.onActivity { activity ->
                assertEquals("po otočení iná karta", MainTab.PHOTOS.ordinal, pager(activity).currentItem)
                assertEquals(MainTab.PHOTOS.navId, nav(activity).selectedItemId)
                assertNotNull("po otočení Fotky bez adaptéra", grid(activity).adapter)
                val again = started(activity).filter { isMedia(it) }
                assertTrue("po otočení sa znova otvoril priečinok: $again", again.isEmpty())
            }
        }
        SmokeEnv.assertNoBackgroundCrash("otočenie")
    }

    @Test
    fun studenyStartSoZobrazitVsetkoOtvoriVsetkoAjNaFotkach() {
        setStartTab(MainTab.PHOTOS)
        app.config.showAll = true
        try {
            launch().use { scenario ->
                // MainActivity sa pri „Zobraziť všetko" zavrie – spustené obrazovky sú v zázname appky
                val started = generateSequence { shadowOf(app).nextStartedActivity }.toList()
                assertTrue(
                    "nespustilo sa MediaActivity s DIRECTORY = \"\": ${started.map { it.component }}",
                    started.any { isMedia(it) && it.getStringExtra(DIRECTORY) == "" },
                )
                println("DYM karty showAll: ${scenario.state}")
            }
        } finally {
            app.config.showAll = false
        }
        SmokeEnv.assertNoBackgroundCrash("showAll")
    }

    @Test
    fun spatZNeuvodnejKartyVratiNaUvodnu() {
        setStartTab(MainTab.SEARCH)
        launch().use { scenario ->
            scenario.onActivity { activity ->
                activity.findViewById<View>(MainTab.MORE.navId).performClick()
                SmokeEnv.settle()
                assertEquals(MainTab.MORE.ordinal, pager(activity).currentItem)
                activity.onBackPressedDispatcher.onBackPressed()
                SmokeEnv.settle()
                assertEquals("Späť nevrátilo úvodnú kartu", MainTab.SEARCH.ordinal, pager(activity).currentItem)
                assertFalse("Späť na úvodnej karte nemá zavrieť hneď prvý krok", activity.isFinishing)
            }
        }
    }

    // brana069 bod 2: skupina podpriečinkov otvorená na Priečinkoch a karta prepnutá na úvodné Fotky – Späť nesmie
    // potichu vyjsť o úroveň na skrytej karte, appka skončí (onBackPressedCompat = false) a skupina ostane
    @Test
    fun spatNaUvodnejKarteNevychadzaZPodpriecinkovSkrytejKarty() {
        openedGroupOnFolders(startTab = MainTab.PHOTOS) { activity, prefix ->
            activity.findViewById<View>(MainTab.PHOTOS.navId).performClick()
            SmokeEnv.settle()
            assertEquals(MainTab.PHOTOS.ordinal, pager(activity).currentItem)
            assertFalse("Späť na úvodnej karte appku nezavrelo", backPressed(activity))
            assertEquals("Späť zmenilo skupinu na skrytej karte Priečinky", prefix, currentPathPrefix(activity))
        }
    }

    // opačne: na Priečinkoch v skupine Späť vyjde o úroveň (doterajšie správanie), karta ostane
    @Test
    fun spatNaPriecinkochVSkupineVyjdeOUroven() {
        openedGroupOnFolders(startTab = MainTab.PHOTOS) { activity, _ ->
            assertTrue("Späť v skupine nemá zavrieť appku", backPressed(activity))
            assertEquals("Späť nevyšlo zo skupiny", "", currentPathPrefix(activity))
            assertEquals("Späť v skupine prepol kartu", MainTab.FOLDERS.ordinal, pager(activity).currentItem)
        }
    }

    // brana069 bod 4: prepnutie karty ukončí výber viacerých (FoldersTab/PhotosTab.onHidden → finishActMode)
    @Test
    fun prepnutieKartyUkonciVyberNaPriecinkoch() {
        app.config.addIncludedFolder(SmokeFixtures(tmp.root).dir.absolutePath)
        launch().use { scenario ->
            scenario.onActivity { activity ->
                SmokeEnv.dismissDialogs()
                assertSelectionEndsOnTabSwitch(activity, activity.findViewById(R.id.directories_grid), "Priečinky")
            }
        }
        SmokeEnv.assertNoBackgroundCrash("výber na Priečinkoch")
    }

    @Test
    fun prepnutieKartyUkonciVyberNaFotkach() {
        LibraryFixtures(withMemory = false).install()
        setStartTab(MainTab.PHOTOS)
        launch().use { scenario ->
            scenario.onActivity { activity ->
                SmokeEnv.dismissDialogs()
                assertSelectionEndsOnTabSwitch(activity, grid(activity), "Fotky")
            }
        }
        SmokeEnv.assertNoBackgroundCrash("výber na Fotkách")
    }

    private fun assertSelectionEndsOnTabSwitch(activity: MainActivity, grid: RecyclerView, name: String) {
        val adapter = grid.adapter as? MyRecyclerViewAdapter ?: error("$name: mriežka bez adaptéra")
        assertTrue("$name: mriežka je prázdna", adapter.itemCount > 0)
        grid.scrollToPosition(0)
        SmokeEnv.settle()
        val item = grid.findViewHolderForAdapterPosition(0)?.itemView ?: error("$name: prvá položka nie je vykreslená")
        item.performLongClick()
        SmokeEnv.settle()
        assertTrue("$name: dlhé podržanie nezačalo výber", actMode(adapter) != null)
        assertTrue("$name: dlhé podržanie nič neoznačilo", selectedKeys(adapter).isNotEmpty())
        activity.findViewById<View>(MainTab.SEARCH.navId).performClick()
        SmokeEnv.settle()
        assertEquals(MainTab.SEARCH.ordinal, pager(activity).currentItem)
        println("DYM karty výber $name po prepnutí: ${selectedKeys(adapter).size} označených")
        assertEquals("$name: výber ostal po prepnutí karty", null, actMode(adapter))
        assertTrue("$name: po prepnutí karty ostalo niečo označené", selectedKeys(adapter).isEmpty())
    }

    private fun actMode(adapter: MyRecyclerViewAdapter): Any? = adapterField(adapter, "actMode")

    private fun selectedKeys(adapter: MyRecyclerViewAdapter): Set<*> = adapterField(adapter, "selectedKeys") as Set<*>

    private fun adapterField(adapter: MyRecyclerViewAdapter, name: String): Any? =
        MyRecyclerViewAdapter::class.java.getDeclaredField(name).apply { isAccessible = true }.get(adapter)

    // Pictures/Leto a Pictures/Zima, zapnuté zoskupovanie; na Priečinkoch otvorená skupina Pictures
    private fun openedGroupOnFolders(startTab: MainTab, block: (MainActivity, String) -> Unit) {
        @Suppress("DEPRECATION")
        val pictures = Environment.getExternalStoragePublicDirectory(Environment.DIRECTORY_PICTURES)
        val fixtures = SmokeFixtures(tmp.root)
        CollectionsFixtures.folder(app, File(pictures, "Leto"), fixtures.photos[0])
        CollectionsFixtures.folder(app, File(pictures, "Zima"), fixtures.photos[1])
        app.config.groupDirectSubfolders = true
        setStartTab(startTab)
        launch().use { scenario ->
            scenario.onActivity { activity ->
                SmokeEnv.dismissDialogs()
                activity.findViewById<View>(MainTab.FOLDERS.navId).performClick()
                SmokeEnv.settle()
                val adapter = activity.findViewById<RecyclerView>(R.id.directories_grid).adapter as DirectoryAdapter
                val group = adapter.dirs.firstOrNull { it.subfoldersCount > 1 }
                assertNotNull("v mriežke nie je skupina podpriečinkov: ${adapter.dirs.map { it.path }}", group)
                adapter.itemClick(group!!)
                SmokeEnv.settle()
                val prefix = currentPathPrefix(activity)
                assertTrue("skupina sa neotvorila", prefix.isNotEmpty())
                block(activity, prefix)
            }
        }
        SmokeEnv.assertNoBackgroundCrash("Späť a podpriečinky")
    }

    private fun backPressed(activity: MainActivity): Boolean {
        val result = MainActivity::class.java.getDeclaredMethod("onBackPressedCompat").apply { isAccessible = true }
            .invoke(activity) as Boolean
        SmokeEnv.settle()
        return result
    }

    private fun currentPathPrefix(activity: MainActivity): String =
        MainActivity::class.java.getDeclaredField("mCurrentPathPrefix").apply { isAccessible = true }
            .get(activity) as String

    @Test
    fun poleNaPriecinkochPriVypnutomNastaveniFiltruje() {
        app.config.searchAllFilesByDefault = false
        launch().use { scenario ->
            scenario.onActivity { activity ->
                started(activity)
                val menu = menu(activity)
                menu.focusView()
                SmokeEnv.settle()
                assertTrue("pole sa neotvorilo ako filter", menu.isSearchOpen)
                assertTrue("filter spustil Hľadanie", started(activity).none { isSearch(it) })
                val link = activity.findViewById<View>(R.id.directories_switch_searching)
                assertFalse("odkaz je vidieť bez textu", link.isShown)
                menu.binding.topToolbarSearch.setText("pes")
                SmokeEnv.settle()
                assertTrue("odkaz pod poľom nie je vidieť", link.isShown)
                link.performClick()
                SmokeEnv.settle()
                assertTrue("odkaz nespustil Hľadanie", started(activity).any { isSearch(it) })
                menu.closeSearch()
                SmokeEnv.settle()
                assertFalse("odkaz ostal po zavretí poľa", link.isShown)
                assertEquals(MainTab.FOLDERS.ordinal, pager(activity).currentItem)
            }
        }
    }

    @Test
    fun otvorenyFilterSaPoPrepnutiKartyZavrie() {
        app.config.searchAllFilesByDefault = false
        launch().use { scenario ->
            scenario.onActivity { activity ->
                val menu = menu(activity)
                menu.focusView()
                SmokeEnv.settle()
                assertTrue(menu.isSearchOpen)
                activity.findViewById<View>(MainTab.PHOTOS.navId).performClick()
                SmokeEnv.settle()
                assertFalse("filter priečinkov ostal otvorený na inej karte", menu.isSearchOpen)
            }
        }
    }

    @Test
    fun priVyberePreInuAppkuPoleLenFiltrujeAOdkazNieJe() {
        assertTrue("predvolene má byť hľadanie vo všetkých súboroch zapnuté", app.config.searchAllFilesByDefault)
        val intent = Intent(Intent.ACTION_PICK).setType("image/*").setClass(app, MainActivity::class.java)
        launch(intent).use { scenario ->
            scenario.onActivity { activity ->
                started(activity)
                val menu = menu(activity)
                menu.focusView()
                SmokeEnv.settle()
                assertTrue("pole sa neotvorilo ako filter", menu.isSearchOpen)
                menu.binding.topToolbarSearch.setText("pes")
                SmokeEnv.settle()
                assertTrue("výber pre inú appku spustil Hľadanie", started(activity).none { isSearch(it) })
                assertFalse(activity.findViewById<View>(R.id.directories_switch_searching).isShown)
                assertEquals(View.GONE, nav(activity).visibility)
            }
        }
    }

    @Test
    fun prvyRiadokViacJeNastavenia() {
        setStartTab(MainTab.MORE)
        launch().use { scenario ->
            scenario.onActivity { activity ->
                val rows = activity.findViewById<ViewGroup>(R.id.more_container)
                assertEquals(R.id.more_settings, rows.getChildAt(0).id)
                // riadok Spracovanie knižnice má po ukázaní karty stav (onShown → refreshStatus)
                val summary = activity.findViewById<TextView>(R.id.more_processing_summary)
                assertTrue("riadok Spracovanie knižnice bez stavu", summary.text.isNotBlank())
            }
        }
    }

    @Test
    fun vetaOStropeBezStropuNieJeVidiet() {
        setStartTab(MainTab.PHOTOS)
        launch().use { scenario ->
            scenario.onActivity { activity ->
                val cap = activity.findViewById<View>(R.id.recent_cap)
                assertFalse("veta o strope je vidieť na začiatku mriežky", cap.isShown)
                grid(activity).adapter?.itemCount?.takeIf { it > 0 }?.let { grid(activity).scrollToPosition(it - 1) }
                SmokeEnv.settle()
                assertFalse("veta o strope bez dosiahnutého stropu", cap.isShown)
                assertFalse(state(activity).photosCapReached)
            }
        }
    }

    @Test
    fun refreshItemsZneplatniFotkyASpomienku() {
        setStartTab(MainTab.PHOTOS)
        launch().use { scenario ->
            scenario.onActivity { activity ->
                val state = state(activity)
                assertTrue("Fotky sa nenačítali", state.photos.computedAt > 0)
                assertTrue("Spomienka sa nevypočítala", state.memories.computedAt > 0)
                // napr. zamknutie priečinka v Priečinkoch volá refreshItems (DirectoryOperationsListener)
                activity.refreshItems()
                assertTrue("Fotky ostali platné", state.photos.invalidated)
                assertTrue("Spomienka ostala platná", state.memories.invalidated)
                SmokeEnv.settle()
                // karta na obrazovke sa hneď prepočíta
                assertFalse(state.photos.invalidated)
            }
        }
        SmokeEnv.assertNoBackgroundCrash("refreshItems")
    }

    // Zamknutie priečinka (refreshItems) príde, kým karta ešte počíta: výsledok zo starého stavu sa nesmie
    // ukázať ako platný – karta na obrazovke po dobehnutí výpočet spustí znova. Všetky štyri miesta:
    // Fotky, Spomienka (na Fotkách), Hľadať (počet Ľudí) a Viac (Podobné a duplikáty).
    @Test
    fun zmenaViditelnostiPocasVypoctuKartaPrepocitaZnova() {
        val places = listOf<Triple<String, MainTab, (MainScreenState) -> MainScreenState.Cache>>(
            Triple("Fotky", MainTab.PHOTOS) { it.photos },
            Triple("Spomienka", MainTab.PHOTOS) { it.memories },
            Triple("Hľadať", MainTab.SEARCH) { it.searchCounts },
            Triple("Viac", MainTab.MORE) { it.stats },
        )
        for ((name, tab, select) in places) {
            setStartTab(tab)
            launch().use { scenario ->
                scenario.onActivity { activity ->
                    val state = state(activity)
                    val cache = select(state)
                    assertTrue("$name: karta sa nevypočítala", cache.computedAt > 0 && !cache.running)
                    // karta na obrazovke spustí výpočet; jeho výsledok čaká na hlavnom vlákne
                    state.visibilityChanged()
                    assertTrue("$name: výpočet sa nespustil", cache.running)
                    var rerun = 0
                    val inner = state.onInvalidated
                    state.onInvalidated = {
                        // dobehnutý výpočet zo starého stavu: cache stojí a je neplatná – karta ju má počítať znova
                        val stale = !cache.running && cache.invalidated
                        inner?.invoke()
                        if (stale && cache.running) rerun++
                    }
                    activity.refreshItems() // napr. zamknutie priečinka na Priečinkoch, kým výpočet beží
                    assertTrue("$name: zamknutie cache nezneplatnilo", cache.invalidated)
                    SmokeEnv.settle()
                    println("DYM karty zmena viditeľnosti počas výpočtu $name: nový výpočet $rerun×")
                    assertTrue("$name: zneplatnenie počas výpočtu sa stratilo, karta nepočítala znova", rerun > 0)
                    assertFalse("$name: výpočet nedobehol", cache.running)
                    assertFalse("$name: cache ostala neplatná", cache.invalidated)
                }
            }
        }
        SmokeEnv.assertNoBackgroundCrash("zmena viditeľnosti počas výpočtu")
    }

    @Test
    fun pasPoAktualizaciiCoJeNoveOtvoriZoznamZmienAZmizne() {
        // v skúšobnej kópii má štart vlastné upozornenie a čerstvá kópia je ako nová inštalácia
        assumeTrue(TestCopy.isLive(app.packageName))
        app.baseConfig.appRunCount = 5 // appka bežala už pred touto verziou
        launch().use { scenario ->
            scenario.onActivity { activity ->
                started(activity)
                val notice = activity.findViewById<View>(R.id.main_tabs_notice)
                assertTrue("pás po aktualizácii nie je vidieť", notice.isShown)
                activity.findViewById<View>(R.id.main_tabs_notice_whats_new).performClick()
                SmokeEnv.settle()
                assertTrue(
                    "Čo je nové nespustilo ChangelogActivity",
                    started(activity).any { it.component?.className?.endsWith(".ChangelogActivity") == true },
                )
                assertFalse("pás ostal po ťuku", notice.isShown)
            }
        }
        launch().use { scenario ->
            scenario.onActivity { activity ->
                assertFalse("pás sa ukázal znova", activity.findViewById<View>(R.id.main_tabs_notice).isShown)
            }
        }
    }

    @Test
    fun cistaInstalaciaPasNeukaze() {
        launch().use { scenario ->
            scenario.onActivity { activity ->
                assertFalse(activity.findViewById<View>(R.id.main_tabs_notice).isShown)
            }
        }
    }

    @Test
    fun uvodnaKartaZNastaveniUkazeTextKartyAAppkaNaNejStartuje() {
        for (tab in listOf(MainTab.MORE, MainTab.SEARCH)) {
            ActivityScenario.launch(SettingsActivity::class.java).use { scenario ->
                SmokeEnv.settle()
                scenario.onActivity { activity ->
                    activity.findViewById<View>(R.id.settings_start_page_holder).performClick()
                    SmokeEnv.settle()
                    val dialog = ShadowDialog.getShownDialogs().last { it.isShowing }
                    val title = activity.getString(tab.titleRes)
                    radioButtons(dialog.window!!.decorView).first { it.text.toString() == title }.performClick()
                    SmokeEnv.settle()
                    val summary = activity.findViewById<TextView>(R.id.settings_start_page_summary).text.toString()
                    assertEquals("súhrn riadku úvodnej stránky", title, summary)
                }
            }
            val prefs = app.getSharedPreferences(MainTab.PREFS, Context.MODE_PRIVATE)
            assertEquals(tab, MainTab.readStartTab(prefs))
            assertEquals(MainTab.toStartPage(tab), prefs.getInt(MainTab.KEY_START_PAGE, -1))
            launch().use { scenario ->
                scenario.onActivity { activity ->
                    assertEquals("appka neštartuje na $tab", tab.ordinal, pager(activity).currentItem)
                }
            }
        }
        // texty volieb sú tie isté ako na spodnej lište (nie „Domov" ani „Preskúmať")
        assertEquals("Viac", app.getString(MainTab.MORE.titleRes))
        assertEquals("Hľadať", app.getString(MainTab.SEARCH.titleRes))
    }

    private fun radioButtons(view: View): List<RadioButton> = when (view) {
        is RadioButton -> listOf(view)
        is ViewGroup -> (0 until view.childCount).flatMap { radioButtons(view.getChildAt(it)) }
        else -> emptyList()
    }

    // karta naozaj prebehla onShown: jej výpočet má pečiatku (alebo práve beží) a obsah je nastavený
    private fun assertShown(activity: MainActivity, tab: MainTab) {
        val state = state(activity)
        when (tab) {
            MainTab.PHOTOS -> {
                assertTrue("Fotky: onShown nenačítal mriežku", state.photos.computedAt > 0 || state.photos.running)
                assertNotNull("Fotky: mriežka bez adaptéra", grid(activity).adapter)
            }
            MainTab.SEARCH -> assertTrue("Hľadať: onShown nepočítal", state.searchCounts.computedAt > 0)
            MainTab.MORE -> assertTrue("Viac: onShown nepočítal", state.stats.computedAt > 0 || state.stats.running)
            // Priečinky načítava MainActivity v onResume na každej karte; bez priečinkov je mriežka skrytá
            MainTab.FOLDERS -> assertTrue(activity.findViewById<View>(R.id.directories_holder).isShown)
        }
    }

    private fun setStartTab(tab: MainTab) {
        MainTab.writeStartTab(app.getSharedPreferences(MainTab.PREFS, Context.MODE_PRIVATE), tab)
    }

    private fun launch(intent: Intent = Intent(app, MainActivity::class.java)): ActivityScenario<MainActivity> =
        ActivityScenario.launch<MainActivity>(intent).also { SmokeEnv.settle() }

    // spustené obrazovky (aj „pre výsledok“ – predvolený priečinok sa otvára cez startActivityForResult)
    private fun started(activity: Activity): List<Intent> =
        generateSequence { shadowOf(activity).nextStartedActivityForResult }.map { it.intent }.toList() +
            generateSequence { shadowOf(activity).nextStartedActivity }.toList() +
            generateSequence { shadowOf(app).nextStartedActivity }.toList()

    private fun isMedia(intent: Intent) = intent.component?.className?.endsWith(".MediaActivity") == true
    private fun isSearch(intent: Intent) = intent.component?.className?.endsWith(".SearchActivity") == true
    private fun pager(activity: Activity) = activity.findViewById<ViewPager>(R.id.main_pager)
    private fun nav(activity: Activity) = activity.findViewById<BottomNavigationView>(R.id.main_bottom_nav)
    private fun menu(activity: Activity) = activity.findViewById<MySearchMenu>(R.id.main_menu)
    private fun grid(activity: Activity) = activity.findViewById<RecyclerView>(R.id.recent_grid)

    private fun rootOf(tab: MainTab) = when (tab) {
        MainTab.PHOTOS -> R.id.page_recent
        MainTab.FOLDERS -> R.id.directories_holder
        MainTab.SEARCH -> R.id.page_search
        MainTab.MORE -> R.id.page_more
    }

    private fun state(activity: MainActivity): MainScreenState =
        MainActivity::class.java.getDeclaredField("mState").apply { isAccessible = true }
            .get(activity) as MainScreenState
}
