package org.fossify.gallery.activities

import android.content.ClipData
import android.content.Intent
import android.net.Uri
import android.os.Bundle
import android.os.Handler
import android.provider.MediaStore
import android.provider.MediaStore.Images
import android.provider.MediaStore.Video
import android.view.View
import android.view.ViewGroup
import android.widget.RelativeLayout
import android.widget.TextView
import android.widget.Toast
import androidx.core.view.ViewCompat
import androidx.core.view.WindowInsetsCompat
import androidx.lifecycle.Lifecycle
import androidx.viewpager.widget.ViewPager
import org.fossify.gallery.activities.main.CollectionsRow
import org.fossify.gallery.activities.main.CollectionsRules
import org.fossify.gallery.activities.main.FoldersTab
import org.fossify.gallery.activities.main.MainMenuRules
import org.fossify.gallery.activities.main.MainScreenRules
import org.fossify.gallery.activities.main.MainScreenState
import org.fossify.gallery.activities.main.MainTab
import org.fossify.gallery.activities.main.MainTabPage
import org.fossify.gallery.activities.main.MoreTab
import org.fossify.gallery.activities.main.PhotosTab
import org.fossify.gallery.activities.main.SearchTab
import org.fossify.gallery.activities.main.mainTabForNavId
import org.fossify.gallery.activities.main.navId
import androidx.recyclerview.widget.RecyclerView
import org.fossify.commons.dialogs.CreateNewFolderDialog
import org.fossify.commons.dialogs.FilePickerDialog
import org.fossify.commons.dialogs.RadioGroupDialog
import org.fossify.commons.extensions.adjustAlpha
import org.fossify.commons.extensions.appLaunched
import org.fossify.commons.extensions.appLockManager
import org.fossify.commons.extensions.areSystemAnimationsEnabled
import org.fossify.commons.extensions.beGone
import org.fossify.commons.extensions.beVisible
import org.fossify.commons.extensions.beVisibleIf
import org.fossify.commons.extensions.checkWhatsNew
import org.fossify.commons.extensions.deleteFiles
import org.fossify.commons.extensions.ensureBasePadding
import org.fossify.commons.extensions.getAlertDialogBuilder
import org.fossify.commons.extensions.getDoesFilePathExist
import org.fossify.commons.extensions.getFileCount
import org.fossify.commons.extensions.getFilePublicUri
import org.fossify.commons.extensions.getFilenameFromPath
import org.fossify.commons.extensions.getLatestMediaByDateId
import org.fossify.commons.extensions.getLatestMediaId
import org.fossify.commons.extensions.getMimeType
import org.fossify.commons.extensions.getBottomNavigationBackgroundColor
import org.fossify.commons.extensions.getProperPrimaryColor
import org.fossify.commons.extensions.updateTextColors
import org.fossify.commons.extensions.getProperSize
import org.fossify.commons.extensions.getProperTextColor
import org.fossify.commons.extensions.getStorageDirectories
import org.fossify.commons.extensions.getTimeFormat
import org.fossify.commons.extensions.handleHiddenFolderPasswordProtection
import org.fossify.commons.extensions.handleLockedFolderOpening
import org.fossify.commons.extensions.hasAllPermissions
import org.fossify.commons.extensions.hasOTGConnected
import org.fossify.commons.extensions.hasPermission
import org.fossify.commons.extensions.hideKeyboard
import org.fossify.commons.extensions.internalStoragePath
import org.fossify.commons.extensions.isExternalStorageManager
import org.fossify.commons.extensions.isGif
import org.fossify.commons.extensions.isGone
import org.fossify.commons.extensions.isImageFast
import org.fossify.commons.extensions.isMediaFile
import org.fossify.commons.extensions.isPathOnOTG
import org.fossify.commons.extensions.isRawFast
import org.fossify.commons.extensions.isSvg
import org.fossify.commons.extensions.isVideoFast
import org.fossify.commons.extensions.recycleBinPath
import org.fossify.commons.extensions.sdCardPath
import org.fossify.commons.extensions.setupDialogStuff
import org.fossify.commons.extensions.showErrorToast
import org.fossify.commons.extensions.toFileDirItem
import org.fossify.commons.dialogs.ConfirmationDialog
import org.fossify.commons.extensions.toast
import org.fossify.gallery.helpers.AppUpdater
import org.fossify.commons.extensions.underlineText
import org.fossify.commons.extensions.updatePaddingWithBase
import org.fossify.commons.extensions.viewBinding
import org.fossify.commons.helpers.DAY_SECONDS
import org.fossify.commons.helpers.FAVORITES
import org.fossify.commons.helpers.PERMISSION_READ_STORAGE
import org.fossify.commons.helpers.SORT_BY_DATE_MODIFIED
import org.fossify.commons.helpers.SORT_BY_DATE_TAKEN
import org.fossify.commons.helpers.SORT_BY_SIZE
import org.fossify.commons.helpers.SORT_USE_NUMERIC_VALUE
import org.fossify.commons.helpers.VIEW_TYPE_GRID
import org.fossify.commons.helpers.VIEW_TYPE_LIST
import org.fossify.commons.helpers.ensureBackgroundThread
import org.fossify.commons.helpers.isRPlus
import org.fossify.commons.models.FileDirItem
import org.fossify.commons.models.RadioItem
import org.fossify.commons.models.Release
import org.fossify.commons.views.MyGridLayoutManager
import org.fossify.commons.views.MyRecyclerView
import org.fossify.commons.views.MyTextView
import org.fossify.gallery.BuildConfig
import org.fossify.gallery.R
import org.fossify.gallery.adapters.DirectoryAdapter
import org.fossify.gallery.adapters.MainPagesAdapter
import org.fossify.gallery.databases.GalleryDatabase
import org.fossify.gallery.databinding.ActivityMainBinding
import org.fossify.gallery.dialogs.ChangeSortingDialog
import org.fossify.gallery.dialogs.ChangeViewTypeDialog
import org.fossify.gallery.dialogs.FilterMediaDialog
import org.fossify.gallery.dialogs.GrantAllFilesDialog
import org.fossify.gallery.extensions.addTempFolderIfNeeded
import org.fossify.gallery.extensions.config
import org.fossify.gallery.extensions.createDirectoryFromMedia
import org.fossify.gallery.extensions.directoryDB
import org.fossify.gallery.extensions.getCachedDirectories
import org.fossify.gallery.extensions.getCachedMedia
import org.fossify.gallery.extensions.getDirectorySortingValue
import org.fossify.gallery.extensions.getDirsToShow
import org.fossify.gallery.extensions.getDistinctPath
import org.fossify.gallery.extensions.getFavoritePaths
import org.fossify.gallery.extensions.getNoMediaFoldersSync
import org.fossify.gallery.extensions.getOTGFolderChildrenNames
import org.fossify.gallery.extensions.getSortedDirectories
import org.fossify.gallery.extensions.handleExcludedFolderPasswordProtection
import org.fossify.gallery.extensions.handleMediaManagementPrompt
import org.fossify.gallery.extensions.isDownloadsFolder
import org.fossify.gallery.extensions.launchAbout
import org.fossify.gallery.extensions.launchCamera
import org.fossify.gallery.extensions.launchSettings
import org.fossify.gallery.extensions.mediaDB
import org.fossify.gallery.extensions.movePathsInRecycleBin
import org.fossify.gallery.extensions.movePinnedDirectoriesToFront
import org.fossify.gallery.extensions.removeInvalidDBDirectories
import org.fossify.gallery.extensions.storeDirectoryItems
import org.fossify.gallery.extensions.tryDeleteFileDirItem
import org.fossify.gallery.extensions.updateDBDirectory
import org.fossify.gallery.extensions.updateWidgets
import org.fossify.gallery.helpers.DIRECTORY
import org.fossify.gallery.helpers.DeletePolicy
import org.fossify.gallery.helpers.Destinations
import org.fossify.gallery.helpers.GET_ANY_INTENT
import org.fossify.gallery.helpers.GET_IMAGE_INTENT
import org.fossify.gallery.helpers.GET_VIDEO_INTENT
import org.fossify.gallery.helpers.GROUP_BY_DATE_TAKEN_DAILY
import org.fossify.gallery.helpers.GROUP_BY_DATE_TAKEN_MONTHLY
import org.fossify.gallery.helpers.GROUP_BY_LAST_MODIFIED_DAILY
import org.fossify.gallery.helpers.GROUP_BY_LAST_MODIFIED_MONTHLY
import org.fossify.gallery.helpers.GROUP_DESCENDING
import org.fossify.gallery.helpers.IndexStartFlow
import org.fossify.gallery.helpers.LOCATION_INTERNAL
import org.fossify.gallery.helpers.MAX_COLUMN_COUNT
import org.fossify.gallery.helpers.MONTH_MILLISECONDS
import org.fossify.gallery.helpers.MediaFetcher
import org.fossify.gallery.helpers.PICKED_PATHS
import org.fossify.gallery.helpers.RECYCLE_BIN
import org.fossify.gallery.helpers.SET_WALLPAPER_INTENT
import org.fossify.gallery.helpers.SMART_ALBUM_PATHS
import org.fossify.gallery.helpers.SHOW_ALL
import org.fossify.gallery.helpers.SHOW_TEMP_HIDDEN_DURATION
import org.fossify.gallery.helpers.SKIP_AUTHENTICATION
import org.fossify.gallery.helpers.TYPE_GIFS
import org.fossify.gallery.helpers.TYPE_IMAGES
import org.fossify.gallery.helpers.TYPE_RAWS
import org.fossify.gallery.helpers.TYPE_SVGS
import org.fossify.gallery.helpers.TYPE_VIDEOS
import org.fossify.gallery.helpers.Visibility
import org.fossify.gallery.helpers.getDefaultFileFilter
import org.fossify.gallery.helpers.getPermissionToRequest
import org.fossify.gallery.helpers.getPermissionsToRequest
import org.fossify.gallery.interfaces.DirectoryOperationsListener
import org.fossify.gallery.jobs.NewPhotoFetcher
import org.fossify.gallery.models.Directory
import org.fossify.gallery.models.Medium
import java.io.File
import java.io.FileInputStream
import java.io.FileNotFoundException
import java.io.InputStream
import java.io.OutputStream

class MainActivity : SimpleActivity(), DirectoryOperationsListener {
    override var isSearchBarEnabled = true
    
    companion object {
        private const val PICK_MEDIA = 2
        private const val PICK_WALLPAPER = 3
        private const val LAST_MEDIA_CHECK_PERIOD = 3000L

        // uložený stav pri otočení: karta na obrazovke a „predvolený priečinok už bol otvorený"
        private const val STATE_TAB = "main_tab"
        private const val STATE_DEFAULT_FOLDER_CHECKED = "default_folder_checked"

        // jednorazový pás po aktualizácii na 0.69 (A41), stav v prefs galeria_faces
        private const val TABS_NOTICE_PREF = "tabs_notice_069"
    }

    private var mIsPickImageIntent = false
    private var mIsPickVideoIntent = false
    private var mIsGetImageContentIntent = false
    private var mIsGetVideoContentIntent = false
    private var mIsGetAnyContentIntent = false
    private var mIsSetWallpaperIntent = false
    private var mAllowPickingMultiple = false
    private var mIsThirdPartyIntent = false

    // chyba pri nastavovaní novej navigácie — zobrazí sa používateľovi, nech vieme čo opraviť
    private var mStartupError: String? = null
    private var mIsGettingDirs = false
    private var mLoadedInitialPhotos = false
    private var mShouldStopFetching = false
    private var mWasDefaultFolderChecked = false
    private var mWasMediaManagementPromptShown = false
    private var mLatestMediaId = 0L
    private var mLatestMediaDateId = 0L

    // used at "Group direct subfolders" for navigation
    private var mCurrentPathPrefix = ""

    // used at "Group direct subfolders" for navigating Up with the back button
    private var mOpenedSubfolders = arrayListOf("")

    private var mDateFormat = ""
    private var mTimeFormat = ""
    private var mLastMediaHandler = Handler()
    private var mTempShowHiddenHandler = Handler()
    private var mZoomListener: MyRecyclerView.MyZoomListener? = null
    private var mLastMediaFetcher: MediaFetcher? = null
    private var mDirs = ArrayList<Directory>()
    private var mDirsIgnoringSearch = ArrayList<Directory>()

    // štyri karty dole (Fotky · Priečinky · Hľadať · Viac) a ich zdieľaný stav (cache, brzdy, režimy)
    private val mState = MainScreenState()
    private val mFoldersTab by lazy {
        FoldersTab(
            binding.directoriesHolder, binding.directoriesGrid, binding.mainMenu,
            { getRecyclerAdapter() },
            mCollections,
        )
    }

    // riadok Zbierky nad mriežkou Priečinkov (E1a krok 2); Obľúbené a Sféry sa otvárajú ako ťuk na priečinok
    private val mCollections by lazy { CollectionsRow(this, binding) { itemClicked(it) } }
    private var mPages: Map<MainTab, MainTabPage> = emptyMap()
    private var mShownTab: MainTab? = null

    // posledný stav „spracovanie beží" z ticku – karta Viac sa obnoví aj raz po skončení behu
    private var mTickRunning = false
    private val mShownTabs = HashSet<MainTab>()

    // ticker živého stavu spracovania (bodka na „Viac", riadok vo Viac; beží len keď je aktivita resumed)
    private val mHomeStatusHandler = Handler()

    // spodné odsadenie mriežok o výšku spodnej lišty sa nastavuje len raz (a o výšku vety o strope Fotiek tiež)
    private var mBottomNavPaddingApplied = false
    private var mCapPaddingApplied = false

    private var mStoredAnimateGifs = true
    private var mStoredCropThumbnails = true
    private var mStoredScrollHorizontally = true
    private var mStoredTextColor = 0
    private var mStoredPrimaryColor = 0
    private var mStoredStyleString = ""
    private val binding by viewBinding(ActivityMainBinding::inflate)

    override fun onCreate(savedInstanceState: Bundle?) {
        super.onCreate(savedInstanceState)
        // A4: dáta z novšej verzie appky → hláška namiesto pádu (nič sa neotvorí ani nezmení)
        if (org.fossify.gallery.safety.DataSafetyUi.blockIfNewerData(this)) return
        setContentView(binding.root)
        appLaunched(BuildConfig.APPLICATION_ID)

        if (savedInstanceState == null) {
            config.temporarilyShowHidden = false
            config.temporarilyShowExcluded = false
            removeTempFolder()
            checkRecycleBinItems()
            startNewPhotoFetcher()
            // rodinné prepojenie (F5): okno synchronizácie a dobehnutia spracovania pri nabíjaní
            org.fossify.gallery.family.FamilyAutoSync.onAppStarted(this)
            // A3: týždenná automatická záloha osôb pri nabíjaní
            org.fossify.gallery.safety.DataSafetyUi.onAppStarted(this)
        } else {
            // po otočení sa predvolený priečinok nesmie otvoriť znova
            mWasDefaultFolderChecked = savedInstanceState.getBoolean(STATE_DEFAULT_FOLDER_CHECKED, false)
        }

        mIsPickImageIntent = isPickImageIntent(intent)
        mIsPickVideoIntent = isPickVideoIntent(intent)
        mIsGetImageContentIntent = isGetImageContentIntent(intent)
        mIsGetVideoContentIntent = isGetVideoContentIntent(intent)
        mIsGetAnyContentIntent = isGetAnyContentIntent(intent)
        mIsSetWallpaperIntent = isSetWallpaperIntent(intent)
        mAllowPickingMultiple = intent.getBooleanExtra(Intent.EXTRA_ALLOW_MULTIPLE, false)
        mIsThirdPartyIntent = mIsPickImageIntent
                || mIsPickVideoIntent
                || mIsGetImageContentIntent
                || mIsGetVideoContentIntent
                || mIsGetAnyContentIntent
                || mIsSetWallpaperIntent
        mState.isPickMode = mIsThirdPartyIntent

        // POISTKA: nová navigácia (karty) nesmie za žiadnych okolností zabrániť spusteniu appky. Keď v nej
        // niečo zlyhá, zapíšeme chybu a pokračujeme so samotnými priečinkami — galéria musí zostať použiteľná.
        try {
            setupTabs(savedInstanceState)
        } catch (e: Throwable) {
            mStartupError = e.javaClass.simpleName + (e.message?.let { ": " + it.take(200) } ?: "")
            android.util.Log.e("GaleriaPlus", "zlyhalo nastavenie kariet", e)
            enterEmergencyMode()
        }

        setupOptionsMenu()
        refreshMenuItems()
        setupTabsNotice()
        // riadok Zbierky je súčasť Priečinkov – funguje aj v núdzovom režime (Kôš už v ⋮ nie je)
        mCollections.bind()
        updateCollectionsRow()

        setupEdgeToEdge(padBottomImeAndSystem = paddedScrollViews())
        try {
            setupBottomNavPadding()
        } catch (e: Throwable) {
            android.util.Log.e("GaleriaPlus", "zlyhalo odsadenie pod lištou", e)
        }

        binding.directoriesRefreshLayout.setOnRefreshListener { getDirectories() }
        storeStateVariables()
        checkWhatsNewDialog()
        if (!mIsThirdPartyIntent) {
            checkForAppUpdate()
        }
        setupLatestMediaId()

        if (!config.wereFavoritesPinned) {
            config.addPinnedFolders(hashSetOf(FAVORITES))
            config.wereFavoritesPinned = true
        }

        if (!config.wasRecycleBinPinned) {
            config.addPinnedFolders(hashSetOf(RECYCLE_BIN))
            config.wasRecycleBinPinned = true
            config.saveFolderGrouping(SHOW_ALL, GROUP_BY_DATE_TAKEN_DAILY or GROUP_DESCENDING)
        }

        if (!config.wasSVGShowingHandled) {
            config.wasSVGShowingHandled = true
            if (config.filterMedia and TYPE_SVGS == 0) {
                config.filterMedia += TYPE_SVGS
            }
        }

        if (!config.wasSortingByNumericValueAdded) {
            config.wasSortingByNumericValueAdded = true
            config.sorting = config.sorting or SORT_USE_NUMERIC_VALUE
        }

        updateWidgets()
        registerFileUpdateListener()

        // automatické indexovanie tvárí + polohy na pozadí (raz za spustenie), ak je zapnuté
        if (getSharedPreferences("galeria_faces", android.content.Context.MODE_PRIVATE).getBoolean("auto_index", true)) {
            org.fossify.gallery.services.IndexingService.startAutoOnce(this)
            // jednorazovo vyčisti nezmyselný OCR „text" zo starších verzií (bez re-skenovania)
            org.fossify.gallery.faces.OcrCleanup.runIfNeeded(this)
        }

        // ak nová navigácia zlyhala, povedz to nahlas — nech vieme, čo presne opraviť
        mStartupError?.let { err ->
            mStartupError = null
            showThemedMessageDialog(R.string.startup_error_title, getString(R.string.startup_error_message, err)) {
                setPositiveButton(org.fossify.commons.R.string.copy) { _, _ ->
                    try {
                        val cm = getSystemService(android.content.Context.CLIPBOARD_SERVICE) as android.content.ClipboardManager
                        cm.setPrimaryClip(android.content.ClipData.newPlainText("chyba", err))
                    } catch (ignored: Throwable) {
                    }
                }
                setNegativeButton(org.fossify.commons.R.string.ok, null)
            }
        }

        binding.directoriesSwitchSearching.setOnClickListener {
            launchSearchActivity()
        }

        // just request the permission, tryLoadGallery will then trigger in onResume;
        // uvítanie sa ponúkne až PO udelení oprávnení — inak by ho prekryl systémový dialóg
        // a spustené indexovanie by bežalo bez prístupu k médiám; skúšobná kópia ukáže namiesto neho
        // svoje upozornenie
        handleMediaPermissions { org.fossify.gallery.safety.TestCopyNotice.showThen(this) { maybeShowIntro() } }
    }

    override fun onSaveInstanceState(outState: Bundle) {
        super.onSaveInstanceState(outState)
        mShownTab?.let { outState.putString(STATE_TAB, it.key) }
        outState.putBoolean(STATE_DEFAULT_FOLDER_CHECKED, mWasDefaultFolderChecked)
    }

    // Karty hlavnej obrazovky: Fotky · Priečinky · Hľadať · Viac (poradie stránok pagera = MainTab).
    // Pri výbere súboru pre inú aplikáciu ostávajú len priečinky (bez lišty a prepínania).
    private fun setupTabs(savedInstanceState: Bundle?) {
        binding.mainPager.adapter = MainPagesAdapter(MainTab.entries.map { tabView(it) })
        // stránky sú pevné deti pagera — nižší limit by ich odpojil a pager by ich už nevrátil (B1)
        binding.mainPager.offscreenPageLimit = MainTab.entries.size - 1
        binding.mainPager.addOnPageChangeListener(object : ViewPager.SimpleOnPageChangeListener() {
            // ťuk na lištu aj potiahnutie
            override fun onPageSelected(position: Int) {
                MainTab.entries.getOrNull(position)?.let { onTabSelected(it) }
            }
        })

        if (mIsThirdPartyIntent) {
            mPages = mapOf(MainTab.FOLDERS to mFoldersTab)
            binding.mainBottomNav.beGone()
            lockSwipe()
            showTab(MainTab.FOLDERS)
            return
        }

        binding.mainBottomNav.setOnItemSelectedListener { item ->
            mainTabForNavId(item.itemId)?.let { binding.mainPager.setCurrentItem(it.ordinal, true) }
            true
        }

        // opätovné ťuknutie na už aktívnu záložku = návrat na začiatok karty (štandard M3)
        binding.mainBottomNav.setOnItemReselectedListener { item ->
            mainTabForNavId(item.itemId)?.let { mPages[it]?.onReselected() }
        }

        val pages = mapOf(
            MainTab.PHOTOS to PhotosTab(this, binding.pageRecent, mState) { applyPhotosCapPadding() },
            MainTab.FOLDERS to mFoldersTab,
            MainTab.SEARCH to SearchTab(this, binding.pageSearch, mState),
            MainTab.MORE to MoreTab(this, binding.pageMore, mState),
        )
        pages.values.forEach { it.bind() }
        mPages = pages
        // karta sa obnovuje len na hlavnom vlákne, aj keby udalosť prišla z vlákna na pozadí
        mState.onInvalidated = { runOnUiThread { refreshShownTab() } }
        // zmena viditeľnosti: starý obsah zmizne hneď na všetkých kartách (aj mimo obrazovky)
        mState.onVisibilityLost = { runOnUiThread { mPages.values.forEach { it.onVisibilityLost() } } }

        // po otočení tá istá karta, inak úvodná karta podľa Nastavení (predvolene Priečinky)
        val restored = MainTab.fromKey(savedInstanceState?.getString(STATE_TAB))
        showTab(restored ?: MainTab.readStartTab(getSharedPreferences(MainTab.PREFS, MODE_PRIVATE)))
    }

    private fun tabView(tab: MainTab): View = when (tab) {
        MainTab.PHOTOS -> binding.pageRecent.root
        MainTab.FOLDERS -> binding.directoriesHolder
        MainTab.SEARCH -> binding.pageSearch.root
        MainTab.MORE -> binding.pageMore.root
    }

    // Karta na indexe 0 (Fotky) nedostane onPageSelected sama, preto sa karta po nastavení vždy ukáže
    // výslovne (studený štart aj obnova, B8); onTabSelected je pre tú istú kartu bez účinku.
    private fun showTab(tab: MainTab) {
        binding.mainPager.setCurrentItem(tab.ordinal, false)
        onTabSelected(tab)
    }

    private fun onTabSelected(tab: MainTab) {
        if (mShownTab == tab) {
            return
        }

        // opúšťaná karta ukončí výber viacerých (a Priečinky zavrú filter)
        mShownTab?.let { mPages[it]?.onHidden() }
        mShownTab = tab
        if (binding.mainBottomNav.selectedItemId != tab.navId) {
            binding.mainBottomNav.selectedItemId = tab.navId
        }

        // ponuka v hornej lište závisí od karty; menu sa napĺňa až po nastavení kariet (B14)
        if (binding.mainMenu.requireToolbar().menu.size() > 0) {
            refreshMenuItems()
        }
        updateSearchHint()
        syncVisibility()
        mPages[tab]?.onShown(first = mShownTabs.add(tab))
    }

    // Zamknutie, vylúčenie, zahrnutie či skrytie priečinka mimo hlavnej obrazovky (Nastavenia, album) nikto
    // neohlási: podpis viditeľnosti sa porovná pri návrate a pri prepnutí karty. Skrytie priečinka na
    // Priečinkoch ohlási DirectoryAdapter cez updateDirectories a podpis sa porovná hneď. Vypnuté
    // zobrazenie skrytých sa porovná tu tiež, nech starý obsah zmizne skôr, než susednú kartu vidno pri potiahnutí.
    private fun syncVisibility() {
        mState.syncVisibility(Visibility.signature(this))
        mState.syncShowHidden(config.shouldShowHidden)
    }

    // udalosť držiaka stavu (zmena knižnice alebo viditeľnosti): karta na obrazovke sa obnoví hneď,
    // ostatné pri najbližšom zobrazení
    private fun refreshShownTab() {
        if (isDestroyed || isFinishing || !lifecycle.currentState.isAtLeast(Lifecycle.State.RESUMED)) {
            return
        }

        mShownTab?.let { mPages[it]?.onShown(first = false) }
    }

    // Núdzový režim (A35): nastavenie kariet zlyhalo — ostanú len Priečinky, lišta sa skryje a ⋮ ukáže
    // Nastavenia, O aplikácii a Sféru ako pred kartami.
    private fun enterEmergencyMode() {
        mState.emergency = true
        mPages = mapOf(MainTab.FOLDERS to mFoldersTab)
        try {
            binding.mainBottomNav.beGone()
            lockSwipe()
            showTab(MainTab.FOLDERS)
        } catch (ignored: Throwable) {
        }
    }

    @android.annotation.SuppressLint("ClickableViewAccessibility")
    private fun lockSwipe() {
        binding.mainPager.setOnTouchListener { _, _ -> true } // žiadne swipovanie
    }

    private fun paddedScrollViews(): List<ViewGroup> = mPages.values.flatMap { it.paddedScrollViews() }
        .ifEmpty { mFoldersTab.paddedScrollViews() }

    private fun updateSearchHint() {
        val hint = MainScreenRules.searchHint(
            mShownTab ?: MainTab.FOLDERS, config.searchAllFilesByDefault, mIsThirdPartyIntent,
        )
        val textId = when (hint) {
            MainScreenRules.SearchHint.LIBRARY -> R.string.e1a_search_hint_library
            MainScreenRules.SearchHint.SEARCH_TAB -> R.string.e1a_search_hint_search_tab
            MainScreenRules.SearchHint.FOLDERS -> org.fossify.commons.R.string.search_folders
        }
        binding.mainMenu.updateHintText(getString(textId))
    }

    // Jednorazový pás po aktualizácii (A41) tesne nad spodnou lištou: len tomu, kto appku používal pred 0.69,
    // nie pri čistej inštalácii ani pri výbere pre inú appku. Obe tlačidlá ho natrvalo skryjú.
    private fun setupTabsNotice() {
        val prefs = getSharedPreferences(MainTab.PREFS, MODE_PRIVATE)
        val state = MainScreenRules.noticeState(prefs.getString(TABS_NOTICE_PREF, null), config.appRunCount)
        prefs.edit().putString(TABS_NOTICE_PREF, state.stored).apply()
        if (!MainScreenRules.showNotice(state, mIsThirdPartyIntent || mState.emergency)) {
            return
        }

        binding.mainTabsNotice.beVisible()
        binding.mainTabsNoticeOk.setOnClickListener { dismissTabsNotice() }
        binding.mainTabsNoticeWhatsNew.setOnClickListener {
            startActivity(Destinations.App.changelog(this))
            dismissTabsNotice()
        }
    }

    private fun dismissTabsNotice() {
        getSharedPreferences(MainTab.PREFS, MODE_PRIVATE).edit()
            .putString(TABS_NOTICE_PREF, MainScreenRules.NoticeState.DONE.stored).apply()
        val height = binding.mainTabsNotice.height
        binding.mainTabsNotice.beGone()
        // pás už obsah neprekrýva — jeho výška sa z odsadenia pod lištou odoberie
        if (mBottomNavPaddingApplied && height > 0) {
            addBottomBasePadding(paddedScrollViews(), -height)
        }
    }

    // Uvítanie pri prvom spustení: appka povie, čo vie, a ponúkne spustiť spracovanie knižnice.
    // Volá sa až tam, kde sú isto udelené oprávnenia, aby dialóg nevyskočil nad systémovým.
    private fun maybeShowIntro() {
        if (mIsThirdPartyIntent) return
        val prefs = getSharedPreferences("galeria_faces", android.content.Context.MODE_PRIVATE)
        if (prefs.getBoolean("intro_shown", false)) return
        prefs.edit().putBoolean("intro_shown", true).apply()
        showThemedMessageDialog(R.string.intro_title, getString(R.string.intro_message)) {
            setPositiveButton(R.string.intro_start) { _, _ ->
                org.fossify.gallery.services.IndexingService.start(
                    this@MainActivity, org.fossify.gallery.services.IndexingService.TASK_ALL,
                )
            }
            setNegativeButton(R.string.intro_later, null)
        }
    }

    // Dialóg s textom v Fossify vzore (getAlertDialogBuilder + setupDialogStuff) — na rozdiel od surového
    // AlertDialog.Builder sa prefarbí podľa témy a akcentu appky (tá sa nepremieta cez XML tému).
    private fun showThemedMessageDialog(
        titleId: Int,
        message: String,
        configure: androidx.appcompat.app.AlertDialog.Builder.() -> Unit,
    ) {
        if (isDestroyed || isFinishing) {
            return
        }

        val padding = (resources.displayMetrics.density * 20).toInt()
        val messageView = TextView(this).apply {
            text = message
            setTextColor(getProperTextColor())
            setPadding(padding, padding, padding, 0)
        }
        // dlhší text (uvítanie, chybové hlásenie) sa na malom displeji musí dať rolovať
        val scrollView = android.widget.ScrollView(this).apply { addView(messageView) }
        val builder = getAlertDialogBuilder()
        builder.configure()
        setupDialogStuff(scrollView, builder, titleId)
    }

    // Farby kariet a spodnej lišty podľa témy Fossify — MyTextView si samy farbu nenastavia a vo svetlej téme
    // by text kariet ostal svetlý/nečitateľný. Volá sa z onResume, takže sa premietne aj zmena témy
    // v Nastaveniach po návrate späť. Priečinky si farby riešia ako doteraz (adaptér a posuvník).
    private fun updatePageColors() {
        if (mIsThirdPartyIntent) {
            return
        }

        try {
            val cardColor = getBottomNavigationBackgroundColor()
            val textColor = getProperTextColor()
            mPages.values.filter { it.tab != MainTab.FOLDERS }.forEach { page ->
                (page.root as? ViewGroup)?.let { updateTextColors(it) }
                page.updateColors(textColor, cardColor)
            }

            mCollections.updateColors(textColor, cardColor)
            updateTextColors(binding.mainTabsNotice)
            binding.mainTabsNotice.setBackgroundColor(cardColor)
            binding.mainTabsNoticeOk.setTextColor(getProperPrimaryColor())
            binding.mainTabsNoticeWhatsNew.setTextColor(getProperPrimaryColor())

            val states = arrayOf(intArrayOf(android.R.attr.state_checked), intArrayOf())
            val itemColors = android.content.res.ColorStateList(
                states, intArrayOf(getProperPrimaryColor(), getProperTextColor()),
            )
            binding.mainBottomNav.setBackgroundColor(cardColor)
            binding.mainBottomNav.itemIconTintList = itemColors
            binding.mainBottomNav.itemTextColor = itemColors
            // aktívna „pilulka" M3 za zvolenou ikonou by inak ostala tmavá z Material3 témy —
            // priesvitný akcent (~40/255) sedí so zvyškom prefarbenia
            binding.mainBottomNav.itemActiveIndicatorColor =
                android.content.res.ColorStateList.valueOf(getProperPrimaryColor().adjustAlpha(0.16f))
        } catch (e: Throwable) {
            android.util.Log.e("GaleriaPlus", "zlyhalo prefarbenie kariet", e)
        }
    }

    // Spodná lišta (a jednorazový pás nad ňou) leží nad stránkovačom a prekrývala by posledný riadok mriežok,
    // preto im doplníme spodné odsadenie o jej výšku. Odsadenie sa pripočíta do „základu" (commons od neho
    // pri zmene systémových okrajov prepočítava odsadenie), takže ostane platné aj po zobrazení klávesnice
    // alebo otočení obrazovky.
    private fun setupBottomNavPadding() {
        if (mIsThirdPartyIntent) {
            return // lišta je skrytá, mriežku nič neprekrýva
        }

        val bar = binding.mainBottomBar
        if (bar.isLaidOut && bar.height > 0) {
            applyBottomNavPadding(bar)
        } else {
            // výšku lišty poznáme až po jej rozmiestnení
            bar.addOnLayoutChangeListener(object : View.OnLayoutChangeListener {
                override fun onLayoutChange(
                    v: View, left: Int, top: Int, right: Int, bottom: Int,
                    oldLeft: Int, oldTop: Int, oldRight: Int, oldBottom: Int,
                ) {
                    if (v.height <= 0) {
                        return
                    }

                    applyBottomNavPadding(bar)
                    // odsadenie sa môže pri prvom rozmiestnení ticho nepodariť (výška lišty ešte nepokrýva jej
                    // vlastné systémové odsadenie) — poslucháč preto zostáva, kým sa naozaj nenastaví
                    if (mBottomNavPaddingApplied) {
                        v.removeOnLayoutChangeListener(this)
                    }
                }
            })
        }
    }

    private fun applyBottomNavPadding(bar: View) {
        if (mBottomNavPaddingApplied || isDestroyed || isFinishing) {
            return
        }

        // výška lišty (s pásom nad ňou) bez systémového pruhu (ten si lišta pridáva ako vlastné odsadenie)
        val extra = bar.height - binding.mainBottomNav.paddingBottom
        if (extra <= 0) {
            return
        }

        mBottomNavPaddingApplied = true
        // mriežky aj rolovacie karty musia mať pod obsahom miesto na lištu (zoznam z paddedScrollViews kariet)
        addBottomBasePadding(paddedScrollViews(), extra)
        applyPhotosCapPadding()
    }

    // Veta o strope Fotiek: mriežka dostane raz navyše spodné odsadenie rovné výške vety, aby sa jej veľkosť
    // pri ukázaní a skrytí vety nemenila (inak by sa canScrollVertically preklopilo a veta by blikala).
    private fun applyPhotosCapPadding() {
        if (mCapPaddingApplied || !mBottomNavPaddingApplied || !mState.photosCapReached) {
            return
        }

        mCapPaddingApplied = true
        val capHeight = resources.getDimensionPixelSize(R.dimen.e1a_recent_cap_height)
        addBottomBasePadding(listOf(binding.pageRecent.recentGrid), capHeight)
    }

    private fun addBottomBasePadding(views: List<ViewGroup>, delta: Int) {
        val insetBottom = ViewCompat.getRootWindowInsets(binding.mainBottomNav)
            ?.getInsets(WindowInsetsCompat.Type.ime() or WindowInsetsCompat.Type.systemBars())
            ?.bottom ?: 0
        views.forEach { view ->
            view.clipToPadding = false
            val base = view.ensureBasePadding()
            base[3] = base[3] + delta
            view.updatePaddingWithBase(bottom = insetBottom)
        }
    }

    private fun handleMediaPermissions(callback: (() -> Unit)? = null) {
        requestMediaPermissions(enableRationale = true) {
            callback?.invoke()
            if (isRPlus() && !mWasMediaManagementPromptShown) {
                mWasMediaManagementPromptShown = true
                handleMediaManagementPrompt { }
            }
        }
    }

    override fun onStart() {
        super.onStart()
        mTempShowHiddenHandler.removeCallbacksAndMessages(null)
    }

    override fun onResume() {
        super.onResume()
        updateMenuColors()
        updatePageColors()
        checkPcMarkedDeletions()
        config.isThirdPartyIntent = false
        mDateFormat = config.dateFormat
        mTimeFormat = getTimeFormat()

        refreshMenuItems()

        if (mStoredAnimateGifs != config.animateGifs) {
            getRecyclerAdapter()?.updateAnimateGifs(config.animateGifs)
        }

        if (mStoredCropThumbnails != config.cropThumbnails) {
            getRecyclerAdapter()?.updateCropThumbnails(config.cropThumbnails)
        }

        if (mStoredScrollHorizontally != config.scrollHorizontally) {
            mLoadedInitialPhotos = false
            binding.directoriesGrid.adapter = null
            getDirectories()
        }

        if (mStoredTextColor != getProperTextColor()) {
            getRecyclerAdapter()?.updateTextColor(getProperTextColor())
        }

        val primaryColor = getProperPrimaryColor()
        if (mStoredPrimaryColor != primaryColor) {
            getRecyclerAdapter()?.updatePrimaryColor()
        }

        val styleString =
            "${config.folderStyle}${config.showFolderMediaCount}${config.limitFolderTitle}"
        if (mStoredStyleString != styleString) {
            setupAdapter(mDirs, forceRecreate = true)
        }

        binding.directoriesFastscroller.updateColors(primaryColor)
        binding.directoriesRefreshLayout.isEnabled = config.enablePullToRefresh
        getRecyclerAdapter()?.apply {
            dateFormat = config.dateFormat
            timeFormat = getTimeFormat()
        }

        binding.directoriesEmptyPlaceholder.setTextColor(getProperTextColor())
        binding.directoriesEmptyPlaceholder2.setTextColor(primaryColor)
        binding.directoriesSwitchSearching.setTextColor(primaryColor)
        binding.directoriesSwitchSearching.underlineText()
        binding.directoriesEmptyPlaceholder2.bringToFront()

        if (!binding.mainMenu.isSearchOpen) {
            refreshMenuItems()
            tryLoadGallery()
        }

        // nápoveda poľa podľa karty — po návrate z Nastavení so zmeneným nastavením sa onShown nevolá
        updateSearchHint()

        // zmena viditeľnosti počas neprítomnosti (aktivita ešte nie je RESUMED – prepočet spustí onResume karty)
        syncVisibility()

        // karta na obrazovke premietne zmeny počas neprítomnosti (nové fotky, skryté, stav spracovania);
        // pri výbere pre inú appku je jedinou kartou Priečinky
        mShownTab?.let { mPages[it]?.onResume() }

        // živý stav spracovania (bodka na „Viac") — ticker beží, kým je aktivita resumed
        scheduleHomeStatusTick()

        // automatický dosken nových fotiek do indexov, ak sú staré (implementácia v IndexingService)
        try {
            org.fossify.gallery.services.IndexingService.autoScanIfStale(this)
        } catch (e: Throwable) {
        }

        // rodinné prepojenie (F5): krátky pokus o synchronizáciu so spárovaným telefónom (na pozadí)
        if (!mIsThirdPartyIntent) {
            org.fossify.gallery.family.FamilyAutoSync.onAppResumed(this)
        }

        // A1: poškodená DB bola premenovaná → ponuka obnovy zo zálohy
        org.fossify.gallery.safety.DataSafetyUi.onResume(this)
    }

    // Kým IndexingService beží, bodka na „Viac" to ukazuje na každej karte a riadok Spracovanie knižnice
    // sa obnovuje sám každé ~2 s, keď je Viac na obrazovke. Samotný tik bez behu indexovania je lacný
    // (dve porovnania) — DB dopyty sa spúšťajú len keď naozaj beží spracovanie. Ruší sa v onPause.
    private fun scheduleHomeStatusTick() {
        mHomeStatusHandler.removeCallbacksAndMessages(null)
        if (mIsThirdPartyIntent) {
            return
        }

        mHomeStatusHandler.postDelayed({
            if (isDestroyed || isFinishing) {
                return@postDelayed
            }

            onHomeStatusTick()
            scheduleHomeStatusTick()
        }, MainScreenState.HOME_STATUS_TICK)
    }

    private fun onHomeStatusTick() {
        // A34: jedna spoločná funkcia „spracovanie beží" pre bodku na Viac aj pre riadky karty
        val running = IndexStartFlow.isProcessingRunning()
        if (running) {
            binding.mainBottomNav.getOrCreateBadge(R.id.nav_more).isVisible = true
        } else {
            binding.mainBottomNav.getBadge(R.id.nav_more)?.isVisible = false
        }

        // aj raz po skončení behu: stav dopíše „Hotovo" a riadok „Zastaviť spracovanie" sa skryje
        val changed = running != mTickRunning
        mTickRunning = running
        if ((running || changed) && mShownTab == MainTab.MORE) {
            (mPages[MainTab.MORE] as? MoreTab)?.refreshStatus()
        }
    }

    override fun onPause() {
        super.onPause()
        binding.directoriesRefreshLayout.isRefreshing = false
        binding.pageRecent.recentRefreshLayout.isRefreshing = false
        mIsGettingDirs = false
        storeStateVariables()
        mLastMediaHandler.removeCallbacksAndMessages(null)
        mHomeStatusHandler.removeCallbacksAndMessages(null)
        mShownTab?.let { mPages[it]?.onPause() }
    }

    override fun onStop() {
        super.onStop()

        if (config.temporarilyShowHidden || config.temporarilyShowExcluded) {
            mTempShowHiddenHandler.postDelayed({
                config.temporarilyShowHidden = false
                config.temporarilyShowExcluded = false
                // dočasne zobrazené skryté skončili — Fotky a Spomienka sa pri návrate prepočítajú
                mState.visibilityChanged()
            }, SHOW_TEMP_HIDDEN_DURATION)
        } else {
            mTempShowHiddenHandler.removeCallbacksAndMessages(null)
        }
    }

    override fun onDestroy() {
        super.onDestroy()
        if (!isChangingConfigurations) {
            config.temporarilyShowHidden = false
            config.temporarilyShowExcluded = false
            mTempShowHiddenHandler.removeCallbacksAndMessages(null)
            removeTempFolder()
            unregisterFileUpdateListener()

            if (!config.showAll) {
                mLastMediaFetcher?.shouldStop = true
                GalleryDatabase.destroyInstance()
            }
        }
    }

    override fun onBackPressedCompat(): Boolean {
        // štandard spodnej navigácie: Späť na inej karte sa najprv vráti na úvodnú kartu, až ďalšie Späť appku
        // zavrie; rozkliknuté podpriečinky („Skupina priamych podpriečinkov") majú na Priečinkoch prednosť
        val start = MainTab.readStartTab(getSharedPreferences(MainTab.PREFS, MODE_PRIVATE))
        val action = MainScreenRules.back(
            tab = mShownTab,
            startTab = start,
            searchOpen = binding.mainMenu.isSearchOpen,
            inSubfolderGroup = config.groupDirectSubfolders && mCurrentPathPrefix.isNotEmpty(),
            pickMode = mIsThirdPartyIntent,
            emergency = mState.emergency,
        )
        return when (action) {
            MainScreenRules.Back.CLOSE_SEARCH -> {
                binding.mainMenu.closeSearch()
                true
            }

            MainScreenRules.Back.SUBFOLDER_UP -> {
                mOpenedSubfolders.removeAt(mOpenedSubfolders.lastIndex)
                mCurrentPathPrefix = mOpenedSubfolders.last()
                setupAdapter(mDirs)
                true
            }

            MainScreenRules.Back.START_TAB -> {
                binding.mainPager.setCurrentItem(start.ordinal, true)
                true
            }

            MainScreenRules.Back.EXIT -> {
                appLockManager.lock()
                false
            }
        }
    }

    // ---------- PC sync: fotky označené z webovej galérie na zmazanie ----------
    // Dialóg s počtom, veľkosťou a náhľadmi; mazanie ide do Koša Galérie+ (pri vypnutom Koši natrvalo)
    // rovnakou cestou ako mazanie v appke — pozri sync/PcMarkedPrompt.
    private fun checkPcMarkedDeletions() {
        // pri výbere fotky pre inú appku sa nesmie nič vynoriť nad výberom
        if (mIsThirdPartyIntent) {
            return
        }

        org.fossify.gallery.sync.PcMarkedPrompt.check(this) {
            mLoadedInitialPhotos = false
            getDirectories()
            // zmazané z PC — knižnica sa zmenila
            mState.libraryChanged()
        }
    }

    override fun onActivityResult(requestCode: Int, resultCode: Int, resultData: Intent?) {
        if (resultCode == RESULT_OK) {
            if (requestCode == PICK_MEDIA && resultData != null) {
                val resultIntent = Intent()
                var resultUri: Uri? = null
                if (mIsThirdPartyIntent) {
                    when {
                        intent.extras?.containsKey(MediaStore.EXTRA_OUTPUT) == true
                                && intent.flags and Intent.FLAG_GRANT_WRITE_URI_PERMISSION != 0 -> {
                            resultUri = fillExtraOutput(resultData)
                        }

                        resultData.extras?.containsKey(PICKED_PATHS) == true -> {
                            fillPickedPaths(resultData, resultIntent)
                        }

                        else -> fillIntentPath(resultData, resultIntent)
                    }
                }

                if (resultUri != null) {
                    resultIntent.data = resultUri
                    resultIntent.addFlags(Intent.FLAG_GRANT_READ_URI_PERMISSION)
                }

                setResult(RESULT_OK, resultIntent)
                finish()
            } else if (requestCode == PICK_WALLPAPER) {
                setResult(RESULT_OK)
                finish()
            }
        }
        super.onActivityResult(requestCode, resultCode, resultData)
    }

    // viditeľnosť položiek hornej lišty a ⋮ riadi karta na obrazovke (MainMenuRules, e1a-1 bod 4);
    // pri výbere pre inú appku má menu len položky skrytých a vylúčených
    private fun refreshMenuItems() {
        val tab = mShownTab ?: MainTab.FOLDERS
        val page = mPages[tab] ?: mFoldersTab
        val menu = binding.mainMenu.requireToolbar().menu
        page.prepareMenu(menu, mState.emergency, mIsThirdPartyIntent, menuConditions())
    }

    private fun menuConditions() = MainMenuRules.Conditions(
        shouldShowHidden = config.shouldShowHidden,
        canStopShowingHidden = (!isRPlus() || isExternalStorageManager()) && config.temporarilyShowHidden,
        temporarilyShowExcluded = config.temporarilyShowExcluded,
        gridView = config.viewTypeFolders == VIEW_TYPE_GRID,
        hasDefaultFolder = config.defaultFolder.isNotEmpty(),
    )

    private fun setupOptionsMenu() {
        val menuId = if (mIsThirdPartyIntent) {
            R.menu.menu_main_intent
        } else {
            R.menu.menu_main
        }

        binding.mainMenu.requireToolbar().inflateMenu(menuId)
        binding.mainMenu.toggleHideOnScroll(!config.scrollHorizontally)
        binding.mainMenu.setupMenu()

        // pole v hornej lište (OD-3, A38): na Fotkách, Hľadať a Viac vždy otvorí Hľadanie a kartu neprepne;
        // na Priečinkoch podľa nastavenia „hľadať vo všetkých súboroch"; pri výbere pre inú appku len filtruje
        binding.mainMenu.onSearchOpenListener = {
            val page = mPages[mShownTab ?: MainTab.FOLDERS] ?: mFoldersTab
            if (page.searchMode(config.searchAllFilesByDefault, mIsThirdPartyIntent) ==
                MainScreenRules.TopSearch.OPEN_SEARCH
            ) {
                launchSearchActivity()
            }
            // otvorený filter priečinkov skryje riadok Zbierky (pri otváraní Hľadania ostáva, nebliká)
            updateCollectionsRow()
        }
        binding.mainMenu.onSearchClosedListener = { updateCollectionsRow() }

        binding.mainMenu.onSearchTextChangedListener = { text ->
            setupAdapter(mDirsIgnoringSearch, text)
            binding.directoriesRefreshLayout.isEnabled =
                text.isEmpty() && config.enablePullToRefresh
            binding.directoriesSwitchSearching.beVisibleIf(
                MainScreenRules.showSwitchToSearch(text, mIsThirdPartyIntent),
            )
        }

        binding.mainMenu.requireToolbar().setOnMenuItemClickListener { menuItem ->
            when (menuItem.itemId) {
                R.id.sort -> showSortingDialog()
                R.id.filter -> showFilterMediaDialog()
                R.id.open_camera -> launchCamera()
                R.id.sphere_capture -> startActivity(Destinations.Tools.sphereCapture(this))
                R.id.show_all -> showAllMedia()
                R.id.change_view_type -> changeViewType()
                R.id.temporarily_show_hidden -> tryToggleTemporarilyShowHidden()
                R.id.stop_showing_hidden -> tryToggleTemporarilyShowHidden()
                R.id.temporarily_show_excluded -> tryToggleTemporarilyShowExcluded()
                R.id.stop_showing_excluded -> tryToggleTemporarilyShowExcluded()
                R.id.create_new_folder -> createNewFolder()
                R.id.column_count -> changeColumnCount()
                R.id.set_as_default_folder -> setAsDefaultFolder()
                R.id.settings -> launchSettings()
                R.id.about -> launchAbout()
                else -> return@setOnMenuItemClickListener false
            }
            return@setOnMenuItemClickListener true
        }
    }

    private fun updateMenuColors() {
        binding.mainMenu.updateColors()
    }

    private fun getRecyclerAdapter() = binding.directoriesGrid.adapter as? DirectoryAdapter

    private fun storeStateVariables() {
        mStoredTextColor = getProperTextColor()
        mStoredPrimaryColor = getProperPrimaryColor()
        config.apply {
            mStoredAnimateGifs = animateGifs
            mStoredCropThumbnails = cropThumbnails
            mStoredScrollHorizontally = scrollHorizontally
            mStoredStyleString = "$folderStyle$showFolderMediaCount$limitFolderTitle"
        }
    }

    private fun startNewPhotoFetcher() {
        val photoFetcher = NewPhotoFetcher()
        if (!photoFetcher.isScheduled(applicationContext)) {
            photoFetcher.scheduleJob(applicationContext)
        }
    }

    private fun removeTempFolder() {
        if (config.tempFolderPath.isNotEmpty()) {
            val newFolder = File(config.tempFolderPath)
            if (getDoesFilePathExist(newFolder.absolutePath) && newFolder.isDirectory) {
                if (
                    newFolder.getProperSize(true) == 0L
                    && newFolder.getFileCount(true) == 0
                    && newFolder.list()?.isEmpty() == true
                ) {
                    toast(
                        String.format(
                            getString(org.fossify.commons.R.string.deleting_folder),
                            config.tempFolderPath
                        ), Toast.LENGTH_LONG
                    )
                    tryDeleteFileDirItem(newFolder.toFileDirItem(applicationContext), true, true)
                }
            }
            config.tempFolderPath = ""
        }
    }

    private fun checkOTGPath() {
        ensureBackgroundThread {
            if (!config.wasOTGHandled && hasPermission(getPermissionToRequest()) && hasOTGConnected() && config.OTGPath.isEmpty()) {
                getStorageDirectories().firstOrNull {
                    it.trimEnd('/') != internalStoragePath
                            && it.trimEnd('/') != sdCardPath
                }?.apply {
                    config.wasOTGHandled = true
                    val otgPath = trimEnd('/')
                    config.OTGPath = otgPath
                    config.addIncludedFolder(otgPath)
                }
            }
        }
    }

    private fun checkDefaultSpamFolders() {
        if (!config.spamFoldersChecked) {
            val spamFolders = arrayListOf(
                "/storage/emulated/0/Android/data/com.facebook.orca/files/stickers"
            )

            val OTGPath = config.OTGPath
            spamFolders.forEach {
                if (getDoesFilePathExist(it, OTGPath)) {
                    config.addExcludedFolder(it)
                }
            }
            config.spamFoldersChecked = true
        }
    }

    private fun tryLoadGallery() {
        // avoid calling anything right after granting the permission, it will be called from onResume()
        val wasMissingPermission =
            config.appRunCount == 1 && !hasAllPermissions(getPermissionsToRequest())
        handleMediaPermissions {
            if (wasMissingPermission) {
                return@handleMediaPermissions
            }

            if (!mWasDefaultFolderChecked) {
                openDefaultFolder()
                mWasDefaultFolderChecked = true
            }

            checkOTGPath()
            checkDefaultSpamFolders()

            if (config.showAll) {
                showAllMedia()
            } else {
                getDirectories()
            }

            setupLayoutManager()
        }
    }

    private fun getDirectories() {
        if (mIsGettingDirs) {
            return
        }

        mShouldStopFetching = true
        mIsGettingDirs = true
        val getImages = mIsPickImageIntent || mIsGetImageContentIntent
        val getVideos = mIsPickVideoIntent || mIsGetVideoContentIntent

        getCachedDirectories(getVideos && !getImages, getImages && !getVideos) {
            gotDirectories(addTempFolderIfNeeded(it))
        }
    }

    private fun launchSearchActivity() {
        hideKeyboard()
        startActivity(Destinations.search(this))

        binding.mainMenu.postDelayed({
            binding.mainMenu.closeSearch()
        }, 500)
    }

    private fun showSortingDialog() {
        ChangeSortingDialog(this, true, false) {
            binding.directoriesGrid.adapter = null
            if (config.directorySorting and SORT_BY_DATE_MODIFIED != 0 || config.directorySorting and SORT_BY_DATE_TAKEN != 0) {
                getDirectories()
            } else {
                ensureBackgroundThread {
                    gotDirectories(getCurrentlyDisplayedDirs())
                }
            }

            getRecyclerAdapter()?.directorySorting = config.directorySorting
        }
    }

    private fun showFilterMediaDialog() {
        FilterMediaDialog(this) {
            mShouldStopFetching = true
            binding.directoriesRefreshLayout.isRefreshing = true
            binding.directoriesGrid.adapter = null
            getDirectories()
        }
    }

    private fun showAllMedia() {
        config.showAll = true
        Intent(this, MediaActivity::class.java).apply {
            putExtra(DIRECTORY, "")

            if (mIsThirdPartyIntent) {
                handleMediaIntent(this)
            } else {
                hideKeyboard()
                startActivity(this)
                finish()
            }
        }
    }

    private fun changeViewType() {
        ChangeViewTypeDialog(this, true) {
            refreshMenuItems()
            setupLayoutManager()
            binding.directoriesGrid.adapter = null
            setupAdapter(getRecyclerAdapter()?.dirs ?: mDirs)
        }
    }

    private fun tryToggleTemporarilyShowHidden() {
        if (config.temporarilyShowHidden) {
            toggleTemporarilyShowHidden(false)
        } else {
            if (isRPlus() && !isExternalStorageManager()) {
                GrantAllFilesDialog(this)
            } else {
                handleHiddenFolderPasswordProtection {
                    toggleTemporarilyShowHidden(true)
                }
            }
        }
    }

    private fun toggleTemporarilyShowHidden(show: Boolean) {
        mLoadedInitialPhotos = false
        config.temporarilyShowHidden = show
        binding.directoriesGrid.adapter = null
        getDirectories()
        refreshMenuItems()
        // Fotky aj Spomienka sa prepočítajú (karta na obrazovke hneď), B7
        mState.visibilityChanged()
    }

    private fun tryToggleTemporarilyShowExcluded() {
        if (config.temporarilyShowExcluded) {
            toggleTemporarilyShowExcluded(false)
        } else {
            handleExcludedFolderPasswordProtection {
                toggleTemporarilyShowExcluded(true)
            }
        }
    }

    private fun toggleTemporarilyShowExcluded(show: Boolean) {
        mLoadedInitialPhotos = false
        config.temporarilyShowExcluded = show
        binding.directoriesGrid.adapter = null
        getDirectories()
        refreshMenuItems()
    }

    override fun deleteFolders(folders: ArrayList<File>) {
        // poistka: automatický album (Videá, GIFy, RAW) nie je priečinok a nikdy sa nemaže (E2a)
        folders.removeAll { it.path in SMART_ALBUM_PATHS }
        val fileDirItems = folders
            .asSequence()
            .filter { it.isDirectory }
            .map { FileDirItem(it.absolutePath, it.name, true) }
            .toMutableList() as ArrayList<FileDirItem>

        // Kôš/natrvalo rozhoduje DeletePolicy – tá istá funkcia ako veta potvrdenia v DirectoryAdapter
        val action = DeletePolicy.folderAction(fileDirItems.size, config.useRecycleBin)
        val toBin = action == DeletePolicy.Action.TO_BIN
        when {
            action == DeletePolicy.Action.NOTHING -> return
            fileDirItems.size == 1 -> {
                try {
                    // pri Koši veta o presune do Koša, pri natrvalo „Odstraňuje sa priečinok…"
                    val text = if (toBin) {
                        R.string.e1a_deleting_folder_to_bin
                    } else {
                        org.fossify.commons.R.string.deleting_folder
                    }
                    toast(String.format(getString(text), fileDirItems.first().name))
                } catch (e: Exception) {
                    showErrorToast(e)
                }
            }

            else -> {
                val baseString = if (toBin) {
                    org.fossify.commons.R.plurals.moving_items_into_bin
                } else {
                    org.fossify.commons.R.plurals.delete_items
                }

                toast(
                    msg = resources.getQuantityString(
                        baseString, fileDirItems.size, fileDirItems.size
                    )
                )
            }
        }

        val itemsToDelete = ArrayList<FileDirItem>()
        val filter = config.filterMedia
        val showHidden = config.shouldShowHidden
        fileDirItems.filter { it.isDirectory }.forEach {
            val files = File(it.path).listFiles()
            files?.filter {
                it.absolutePath.isMediaFile()
                        && (showHidden || !it.name.startsWith('.'))
                        && ((it.isImageFast() && filter and TYPE_IMAGES != 0)
                        || (it.isVideoFast() && filter and TYPE_VIDEOS != 0)
                        || (it.isGif() && filter and TYPE_GIFS != 0)
                        || (it.isRawFast() && filter and TYPE_RAWS != 0)
                        || (it.isSvg() && filter and TYPE_SVGS != 0))
            }?.mapTo(itemsToDelete) { it.toFileDirItem(applicationContext) }
        }

        if (toBin) {
            val pathsToDelete = ArrayList<String>()
            itemsToDelete.mapTo(pathsToDelete) { it.path }

            movePathsInRecycleBin(pathsToDelete) {
                if (it) {
                    deleteFilteredFileDirItems(itemsToDelete, folders)
                } else {
                    toast(org.fossify.commons.R.string.unknown_error_occurred)
                }
            }
        } else {
            deleteFilteredFileDirItems(itemsToDelete, folders)
        }
    }

    private fun deleteFilteredFileDirItems(
        fileDirItems: ArrayList<FileDirItem>,
        folders: ArrayList<File>
    ) {
        val OTGPath = config.OTGPath
        deleteFiles(fileDirItems) {
            runOnUiThread {
                refreshItems()
            }

            ensureBackgroundThread {
                folders.filter { !getDoesFilePathExist(it.absolutePath, OTGPath) }.forEach {
                    directoryDB.deleteDirPath(it.absolutePath)
                }

                if (config.deleteEmptyFolders) {
                    folders.filter {
                        !it.absolutePath.isDownloadsFolder()
                                && it.isDirectory
                                && it.toFileDirItem(this).getProperFileCount(this, true) == 0
                    }
                        .forEach {
                            tryDeleteFileDirItem(it.toFileDirItem(this), true, true)
                        }
                }
            }
        }
    }

    private fun setupLayoutManager() {
        if (config.viewTypeFolders == VIEW_TYPE_GRID) {
            setupGridLayoutManager()
        } else {
            setupListLayoutManager()
        }

        // mriežka je pod riadkom Zbierky (skrytý riadok RelativeLayout preskočí a ostane pod odkazom nad ním)
        (binding.directoriesRefreshLayout.layoutParams as RelativeLayout.LayoutParams)
            .addRule(RelativeLayout.BELOW, R.id.collections_row)
    }

    private fun setupGridLayoutManager() {
        val layoutManager = binding.directoriesGrid.layoutManager as MyGridLayoutManager
        if (config.scrollHorizontally) {
            layoutManager.orientation = RecyclerView.HORIZONTAL
            binding.directoriesRefreshLayout.layoutParams =
                RelativeLayout.LayoutParams(
                    ViewGroup.LayoutParams.WRAP_CONTENT,
                    ViewGroup.LayoutParams.MATCH_PARENT
                )
        } else {
            layoutManager.orientation = RecyclerView.VERTICAL
            binding.directoriesRefreshLayout.layoutParams =
                RelativeLayout.LayoutParams(
                    ViewGroup.LayoutParams.MATCH_PARENT,
                    ViewGroup.LayoutParams.WRAP_CONTENT
                )
        }

        layoutManager.spanCount = config.dirColumnCnt
    }

    private fun setupListLayoutManager() {
        val layoutManager = binding.directoriesGrid.layoutManager as MyGridLayoutManager
        layoutManager.spanCount = 1
        layoutManager.orientation = RecyclerView.VERTICAL
        binding.directoriesRefreshLayout.layoutParams = RelativeLayout.LayoutParams(
            ViewGroup.LayoutParams.MATCH_PARENT,
            ViewGroup.LayoutParams.WRAP_CONTENT
        )
        mZoomListener = null
    }

    private fun initZoomListener() {
        if (config.viewTypeFolders == VIEW_TYPE_GRID) {
            val layoutManager = binding.directoriesGrid.layoutManager as MyGridLayoutManager
            mZoomListener = object : MyRecyclerView.MyZoomListener {
                override fun zoomIn() {
                    if (layoutManager.spanCount > 1) {
                        reduceColumnCount()
                        getRecyclerAdapter()?.finishActMode()
                    }
                }

                override fun zoomOut() {
                    if (layoutManager.spanCount < MAX_COLUMN_COUNT) {
                        increaseColumnCount()
                        getRecyclerAdapter()?.finishActMode()
                    }
                }
            }
        } else {
            mZoomListener = null
        }
    }

    private fun createNewFolder() {
        FilePickerDialog(this, internalStoragePath, false, config.shouldShowHidden, false, true) {
            CreateNewFolderDialog(this, it) {
                config.tempFolderPath = it
                ensureBackgroundThread {
                    gotDirectories(addTempFolderIfNeeded(getCurrentlyDisplayedDirs()))
                }
            }
        }
    }

    private fun changeColumnCount() {
        val items = ArrayList<RadioItem>()
        for (i in 1..MAX_COLUMN_COUNT) {
            items.add(
                RadioItem(
                    id = i,
                    title = resources.getQuantityString(
                        org.fossify.commons.R.plurals.column_counts, i, i
                    )
                )
            )
        }

        val currentColumnCount =
            (binding.directoriesGrid.layoutManager as MyGridLayoutManager).spanCount
        RadioGroupDialog(this, items, currentColumnCount) {
            val newColumnCount = it as Int
            if (currentColumnCount != newColumnCount) {
                config.dirColumnCnt = newColumnCount
                columnCountChanged()
            }
        }
    }

    private fun increaseColumnCount() {
        config.dirColumnCnt += 1
        columnCountChanged()
    }

    private fun reduceColumnCount() {
        config.dirColumnCnt -= 1
        columnCountChanged()
    }

    private fun columnCountChanged() {
        (binding.directoriesGrid.layoutManager as MyGridLayoutManager).spanCount =
            config.dirColumnCnt
        refreshMenuItems()
        getRecyclerAdapter()?.apply {
            notifyItemRangeChanged(0, dirs.size)
        }
    }

    private fun isPickImageIntent(intent: Intent): Boolean {
        return isPickIntent(intent) && (hasImageContentData(intent) || isImageType(intent))
    }

    private fun isPickVideoIntent(intent: Intent): Boolean {
        return isPickIntent(intent) && (hasVideoContentData(intent) || isVideoType(intent))
    }

    private fun isPickIntent(intent: Intent): Boolean {
        return intent.action == Intent.ACTION_PICK
    }

    private fun isGetContentIntent(intent: Intent): Boolean {
        return intent.action == Intent.ACTION_GET_CONTENT && intent.type != null
    }

    private fun anyExtraMimeTypeStartingWith(intent: Intent, mimeTypePrefix: String): Boolean {
        return intent.getStringArrayExtra(Intent.EXTRA_MIME_TYPES)
            ?.any { it.startsWith(mimeTypePrefix) } == true
    }

    private fun isGetImageContentIntent(intent: Intent): Boolean {
        return isGetContentIntent(intent)
                && (intent.type!!.startsWith("image/")
                || intent.type == Images.Media.CONTENT_TYPE
                || anyExtraMimeTypeStartingWith(intent, "image/"))
    }

    private fun isGetVideoContentIntent(intent: Intent): Boolean {
        return isGetContentIntent(intent)
                && (intent.type!!.startsWith("video/")
                || intent.type == Video.Media.CONTENT_TYPE
                || anyExtraMimeTypeStartingWith(intent, "video/"))
    }

    private fun isGetAnyContentIntent(intent: Intent): Boolean {
        return isGetContentIntent(intent) && intent.type == "*/*"
    }

    private fun isSetWallpaperIntent(intent: Intent?): Boolean {
        return intent?.action == Intent.ACTION_SET_WALLPAPER
    }

    private fun hasImageContentData(intent: Intent): Boolean {
        return intent.data == Images.Media.EXTERNAL_CONTENT_URI
                || intent.data == Images.Media.INTERNAL_CONTENT_URI
    }

    private fun hasVideoContentData(intent: Intent): Boolean {
        return intent.data == Video.Media.EXTERNAL_CONTENT_URI
                || intent.data == Video.Media.INTERNAL_CONTENT_URI
    }

    private fun isImageType(intent: Intent): Boolean {
        return (intent.type?.startsWith("image/") == true
                || intent.type == Images.Media.CONTENT_TYPE)
    }

    private fun isVideoType(intent: Intent): Boolean {
        return (intent.type?.startsWith("video/") == true
                || intent.type == Video.Media.CONTENT_TYPE)
    }

    private fun fillExtraOutput(resultData: Intent): Uri? {
        val file = File(resultData.data!!.path!!)
        var inputStream: InputStream? = null
        var outputStream: OutputStream? = null
        try {
            val output = intent.extras!!.get(MediaStore.EXTRA_OUTPUT) as Uri
            inputStream = FileInputStream(file)
            outputStream = contentResolver.openOutputStream(output)
            inputStream.copyTo(outputStream!!)
        } catch (e: SecurityException) {
            showErrorToast(e)
        } catch (ignored: FileNotFoundException) {
            return getFilePublicUri(file, BuildConfig.APPLICATION_ID)
        } finally {
            inputStream?.close()
            outputStream?.close()
        }

        return null
    }

    private fun fillPickedPaths(resultData: Intent, resultIntent: Intent) {
        val paths = resultData.extras!!.getStringArrayList(PICKED_PATHS)
        val uris = paths!!
            .map { getFilePublicUri(File(it), BuildConfig.APPLICATION_ID) } as ArrayList
        val clipData = ClipData(
            "Attachment",
            arrayOf("image/*", "video/*"),
            ClipData.Item(uris.removeAt(0))
        )

        uris.forEach {
            clipData.addItem(ClipData.Item(it))
        }

        resultIntent.addFlags(Intent.FLAG_GRANT_READ_URI_PERMISSION)
        resultIntent.clipData = clipData
    }

    private fun fillIntentPath(resultData: Intent, resultIntent: Intent) {
        val data = resultData.data
        val path = if (data.toString().startsWith("/")) data.toString() else data!!.path
        val uri = getFilePublicUri(File(path!!), BuildConfig.APPLICATION_ID)
        val type = path.getMimeType()
        resultIntent.setDataAndTypeAndNormalize(uri, type)
        resultIntent.addFlags(Intent.FLAG_GRANT_READ_URI_PERMISSION)
    }

    private fun itemClicked(path: String) {
        handleLockedFolderOpening(path) { success ->
            if (success) {
                Intent(this, MediaActivity::class.java).apply {
                    putExtra(SKIP_AUTHENTICATION, true)
                    putExtra(DIRECTORY, path)
                    handleMediaIntent(this)
                }
            }
        }
    }

    private fun handleMediaIntent(intent: Intent) {
        hideKeyboard()
        intent.apply {
            if (mIsSetWallpaperIntent) {
                putExtra(SET_WALLPAPER_INTENT, true)
                startActivityForResult(this, PICK_WALLPAPER)
            } else {
                putExtra(GET_IMAGE_INTENT, mIsPickImageIntent || mIsGetImageContentIntent)
                putExtra(GET_VIDEO_INTENT, mIsPickVideoIntent || mIsGetVideoContentIntent)
                putExtra(GET_ANY_INTENT, mIsGetAnyContentIntent)
                putExtra(Intent.EXTRA_ALLOW_MULTIPLE, mAllowPickingMultiple)
                startActivityForResult(this, PICK_MEDIA)
            }
        }
    }

    private fun gotDirectories(newDirs: ArrayList<Directory>) {
        mIsGettingDirs = false
        mShouldStopFetching = false

        // if hidden item showing is disabled but all Favorite items are hidden, hide the Favorites folder
        if (!config.shouldShowHidden) {
            val favoritesFolder = newDirs.firstOrNull { it.areFavorites() }
            if (
                favoritesFolder != null
                && favoritesFolder.tmb.getFilenameFromPath().startsWith('.')
            ) {
                newDirs.remove(favoritesFolder)
            }
        }

        val dirs = getSortedDirectories(newDirs)
        if (config.groupDirectSubfolders) {
            mDirs = dirs.clone() as ArrayList<Directory>
        }

        var isPlaceholderVisible = dirs.isEmpty()

        runOnUiThread {
            checkPlaceholderVisibility(dirs)
            setupAdapter(dirs.clone() as ArrayList<Directory>)
        }

        // cached folders have been loaded, recheck folders one by one starting with the first displayed
        mLastMediaFetcher?.shouldStop = true
        mLastMediaFetcher = MediaFetcher(applicationContext)
        val getImages = mIsPickImageIntent || mIsGetImageContentIntent
        val getVideos = mIsPickVideoIntent || mIsGetVideoContentIntent
        val getImagesOnly = getImages && !getVideos
        val getVideosOnly = getVideos && !getImages
        val favoritePaths = getFavoritePaths()
        val hiddenString = getString(R.string.hidden)
        val albumCovers = config.parseAlbumCovers()
        val includedFolders = config.includedFolders
        val noMediaFolders = getNoMediaFoldersSync()
        val tempFolderPath = config.tempFolderPath
        val getProperFileSize = config.directorySorting and SORT_BY_SIZE != 0
        val dirPathsToRemove = ArrayList<String>()
        val lastModifieds = mLastMediaFetcher!!.getLastModifieds()
        val dateTakens = mLastMediaFetcher!!.getDateTakens()

        if (
            config.showRecycleBinAtFolders
            && !config.showRecycleBinLast
            && !dirs.map { it.path }.contains(RECYCLE_BIN)
        ) {
            try {
                if (mediaDB.getDeletedMediaCount() > 0) {
                    val recycleBin = Directory().apply {
                        path = RECYCLE_BIN
                        name = getString(org.fossify.commons.R.string.recycle_bin)
                        location = LOCATION_INTERNAL
                    }

                    dirs.add(0, recycleBin)
                }
            } catch (ignored: Exception) {
            }
        }

        if (dirs.map { it.path }.contains(FAVORITES)) {
            if (mediaDB.getFavoritesCount() > 0) {
                val favorites = Directory().apply {
                    path = FAVORITES
                    name = getString(org.fossify.commons.R.string.favorites)
                    location = LOCATION_INTERNAL
                }

                dirs.add(0, favorites)
            }
        }

        // fetch files from MediaStore only, unless the app has the MANAGE_EXTERNAL_STORAGE permission on Android 11+
        val android11Files = mLastMediaFetcher?.getAndroid11FolderMedia(
            isPickImage = getImagesOnly,
            isPickVideo = getVideosOnly,
            favoritePaths = favoritePaths,
            getFavoritePathsOnly = false,
            getProperDateTaken = true,
            dateTakens = dateTakens
        )
        try {
            for (directory in dirs) {
                if (mShouldStopFetching || isDestroyed || isFinishing) {
                    return
                }

                val sorting = config.getFolderSorting(directory.path)
                val grouping = config.getFolderGrouping(directory.path)
                val getProperDateTaken = config.directorySorting and SORT_BY_DATE_TAKEN != 0
                        || sorting and SORT_BY_DATE_TAKEN != 0
                        || grouping and GROUP_BY_DATE_TAKEN_DAILY != 0
                        || grouping and GROUP_BY_DATE_TAKEN_MONTHLY != 0

                val getProperLastModified =
                    config.directorySorting and SORT_BY_DATE_MODIFIED != 0
                            || sorting and SORT_BY_DATE_MODIFIED != 0
                            || grouping and GROUP_BY_LAST_MODIFIED_DAILY != 0
                            || grouping and GROUP_BY_LAST_MODIFIED_MONTHLY != 0

                val curMedia = mLastMediaFetcher!!.getFilesFrom(
                    curPath = directory.path,
                    isPickImage = getImagesOnly,
                    isPickVideo = getVideosOnly,
                    getProperDateTaken = getProperDateTaken,
                    getProperLastModified = getProperLastModified,
                    getProperFileSize = getProperFileSize,
                    favoritePaths = favoritePaths,
                    getVideoDurations = false,
                    lastModifieds = lastModifieds,
                    dateTakens = dateTakens,
                    android11Files = android11Files
                )

                val newDir = if (curMedia.isEmpty()) {
                    if (directory.path != tempFolderPath) {
                        dirPathsToRemove.add(directory.path)
                    }
                    directory
                } else {
                    createDirectoryFromMedia(
                        path = directory.path,
                        curMedia = curMedia,
                        albumCovers = albumCovers,
                        hiddenString = hiddenString,
                        includedFolders = includedFolders,
                        getProperFileSize = getProperFileSize,
                        noMediaFolders = noMediaFolders
                    )
                }

                // we are looping through the already displayed folders looking for changes, do not do anything if nothing changed
                if (directory.copy(subfoldersCount = 0, subfoldersMediaCount = 0) == newDir) {
                    continue
                }

                directory.apply {
                    tmb = newDir.tmb
                    name = newDir.name
                    mediaCnt = newDir.mediaCnt
                    modified = newDir.modified
                    taken = newDir.taken
                    this@apply.size = newDir.size
                    types = newDir.types
                    sortValue = getDirectorySortingValue(curMedia, path, name, size, mediaCnt)
                }

                setupAdapter(dirs)

                // update directories and media files in the local db, delete invalid items. Intentionally creating a new thread
                if (!directory.isSmartAlbum()) {
                    updateDBDirectory(directory)
                }
                if (!directory.isRecycleBin() && !directory.areFavorites() && !directory.isSmartAlbum()) {
                    Thread {
                        try {
                            mediaDB.insertAll(curMedia)
                        } catch (ignored: Exception) {
                        }
                    }.start()
                }

                if (!directory.isRecycleBin() && !directory.isSmartAlbum()) {
                    getCachedMedia(directory.path, getVideosOnly, getImagesOnly) {
                        val mediaToDelete = ArrayList<Medium>()
                        it.forEach {
                            if (!curMedia.contains(it)) {
                                val medium = it as? Medium
                                val path = medium?.path
                                if (path != null) {
                                    mediaToDelete.add(medium)
                                }
                            }
                        }
                        mediaDB.deleteMedia(*mediaToDelete.toTypedArray())
                    }
                }
            }

            if (dirPathsToRemove.isNotEmpty()) {
                val dirsToRemove = dirs.filter { dirPathsToRemove.contains(it.path) }
                dirsToRemove.forEach {
                    directoryDB.deleteDirPath(it.path)
                }
                dirs.removeAll(dirsToRemove)
                setupAdapter(dirs)
            }
        } catch (ignored: Exception) {
        }

        val foldersToScan = mLastMediaFetcher!!.getFoldersToScan()
        foldersToScan.remove(FAVORITES)
        foldersToScan.add(0, FAVORITES)
        if (config.showRecycleBinAtFolders) {
            if (foldersToScan.contains(RECYCLE_BIN)) {
                foldersToScan.remove(RECYCLE_BIN)
                foldersToScan.add(0, RECYCLE_BIN)
            } else {
                foldersToScan.add(0, RECYCLE_BIN)
            }
        } else {
            foldersToScan.remove(RECYCLE_BIN)
        }

        dirs.filterNot { it.path == RECYCLE_BIN || it.path == FAVORITES }.forEach {
            foldersToScan.remove(it.path)
        }

        // check the remaining folders which were not cached at all yet
        for (folder in foldersToScan) {
            if (mShouldStopFetching || isDestroyed || isFinishing) {
                return
            }

            val sorting = config.getFolderSorting(folder)
            val grouping = config.getFolderGrouping(folder)
            val getProperDateTaken = config.directorySorting and SORT_BY_DATE_TAKEN != 0
                    || sorting and SORT_BY_DATE_TAKEN != 0
                    || grouping and GROUP_BY_DATE_TAKEN_DAILY != 0
                    || grouping and GROUP_BY_DATE_TAKEN_MONTHLY != 0

            val getProperLastModified = config.directorySorting and SORT_BY_DATE_MODIFIED != 0
                    || sorting and SORT_BY_DATE_MODIFIED != 0
                    || grouping and GROUP_BY_LAST_MODIFIED_DAILY != 0
                    || grouping and GROUP_BY_LAST_MODIFIED_MONTHLY != 0

            val newMedia = mLastMediaFetcher!!.getFilesFrom(
                curPath = folder,
                isPickImage = getImagesOnly,
                isPickVideo = getVideosOnly,
                getProperDateTaken = getProperDateTaken,
                getProperLastModified = getProperLastModified,
                getProperFileSize = getProperFileSize,
                favoritePaths = favoritePaths,
                getVideoDurations = false,
                lastModifieds = lastModifieds,
                dateTakens = dateTakens,
                android11Files = android11Files
            )

            if (newMedia.isEmpty()) {
                continue
            }

            if (isPlaceholderVisible) {
                isPlaceholderVisible = false
                runOnUiThread {
                    binding.directoriesEmptyPlaceholder.beGone()
                    binding.directoriesEmptyPlaceholder2.beGone()
                    binding.directoriesFastscroller.beVisible()
                }
            }

            val newDir = createDirectoryFromMedia(
                path = folder,
                curMedia = newMedia,
                albumCovers = albumCovers,
                hiddenString = hiddenString,
                includedFolders = includedFolders,
                getProperFileSize = getProperFileSize,
                noMediaFolders = noMediaFolders
            )
            dirs.add(newDir)
            setupAdapter(dirs)

            // make sure to create a new thread for these operations, dont just use the common bg thread
            Thread {
                try {
                    directoryDB.insert(newDir)
                    if (folder != RECYCLE_BIN && folder != FAVORITES) {
                        mediaDB.insertAll(newMedia)
                    }
                } catch (ignored: Exception) {
                }
            }.start()
        }

        mLoadedInitialPhotos = true
        if (config.appRunCount > 1) {
            checkLastMediaChanged()
        }

        runOnUiThread {
            binding.directoriesRefreshLayout.isRefreshing = false
            checkPlaceholderVisibility(dirs)
        }

        checkInvalidDirectories(dirs)
        if (mDirs.size > 50) {
            excludeSpamFolders()
        }

        val excludedFolders = config.excludedFolders
        val everShownFolders = config.everShownFolders.toMutableSet() as HashSet<String>

        // do not add excluded folders and their subfolders at everShownFolders
        dirs.filter { dir ->
            return@filter !excludedFolders.any { dir.path.startsWith(it) }
        }.mapTo(everShownFolders) { it.path }

        try {
            // scan the internal storage from time to time for new folders
            if (config.appRunCount == 1 || config.appRunCount % 30 == 0) {
                everShownFolders.addAll(getFoldersWithMedia(config.internalStoragePath))
            }

            // catch some extreme exceptions like too many everShownFolders for storing, shouldnt really happen
            config.everShownFolders = everShownFolders
        } catch (e: Exception) {
            config.everShownFolders = HashSet()
        }

        mDirs = dirs.clone() as ArrayList<Directory>
        // čipy Obľúbené, Sféry a Kôš z plochého zoznamu tohto dokončeného behu (na pozadí – zámok číta nastavenia)
        val collections = loadedCollections(dirs)
        runOnUiThread { mCollections.showLoaded(collections) }
    }

    private fun loadedCollections(dirs: List<Directory>): CollectionsRules.Loaded = CollectionsRules.loaded(
        folders = dirs.map { CollectionsRules.Folder(it.path, it.mediaCnt) },
        spherePath = CollectionsRow.spherePath(),
        isFileLocked = { path -> Visibility(this).isLocked(path) },
    )

    // riadok Zbierky: skrytý pri výbere pre inú appku, pri poli, ktoré naozaj filtruje priečinky, a v podpriečinku
    private fun collectionsRowVisible(): Boolean {
        val page = mPages[mShownTab ?: MainTab.FOLDERS] ?: mFoldersTab
        val filtering = binding.mainMenu.isSearchOpen &&
            page.searchMode(config.searchAllFilesByDefault, mIsThirdPartyIntent) == MainScreenRules.TopSearch.FILTER
        return CollectionsRules.rowVisible(
            mIsThirdPartyIntent, filtering, config.groupDirectSubfolders, mCurrentPathPrefix,
        )
    }

    private fun updateCollectionsRow() {
        mCollections.setRowVisible(collectionsRowVisible())
    }

    private fun setAsDefaultFolder() {
        config.defaultFolder = ""
        refreshMenuItems()
    }

    private fun openDefaultFolder() {
        if (config.defaultFolder.isEmpty()) {
            return
        }

        val defaultDir = File(config.defaultFolder)

        if ((!defaultDir.exists() || !defaultDir.isDirectory) && (config.defaultFolder != RECYCLE_BIN && config.defaultFolder != FAVORITES)) {
            config.defaultFolder = ""
            return
        }

        Intent(this, MediaActivity::class.java).apply {
            putExtra(DIRECTORY, config.defaultFolder)
            handleMediaIntent(this)
        }
    }

    private fun checkPlaceholderVisibility(dirs: ArrayList<Directory>) {
        binding.directoriesEmptyPlaceholder.beVisibleIf(dirs.isEmpty() && mLoadedInitialPhotos)
        binding.directoriesEmptyPlaceholder2.beVisibleIf(dirs.isEmpty() && mLoadedInitialPhotos)

        if (binding.mainMenu.isSearchOpen) {
            binding.directoriesEmptyPlaceholder.text =
                getString(org.fossify.commons.R.string.no_items_found)
            binding.directoriesEmptyPlaceholder2.beGone()
        } else if (dirs.isEmpty() && config.filterMedia == getDefaultFileFilter()) {
            if (isRPlus() && !isExternalStorageManager()) {
                binding.directoriesEmptyPlaceholder.text =
                    getString(org.fossify.commons.R.string.no_items_found)
                binding.directoriesEmptyPlaceholder2.beGone()
            } else {
                binding.directoriesEmptyPlaceholder.text = getString(R.string.no_media_add_included)
                binding.directoriesEmptyPlaceholder2.text = getString(R.string.add_folder)
            }

            binding.directoriesEmptyPlaceholder2.setOnClickListener {
                showAddIncludedFolderDialog {
                    refreshItems()
                }
            }
        } else {
            binding.directoriesEmptyPlaceholder.text = getString(R.string.no_media_with_filters)
            binding.directoriesEmptyPlaceholder2.text =
                getString(R.string.change_filters_underlined)

            binding.directoriesEmptyPlaceholder2.setOnClickListener {
                showFilterMediaDialog()
            }
        }

        binding.directoriesEmptyPlaceholder2.underlineText()
        binding.directoriesFastscroller.beVisibleIf(binding.directoriesEmptyPlaceholder.isGone())
    }

    private fun setupAdapter(
        dirs: ArrayList<Directory>,
        textToSearch: String = binding.mainMenu.getCurrentQuery(),
        forceRecreate: Boolean = false
    ) {
        val currAdapter = binding.directoriesGrid.adapter
        val distinctDirs = dirs
            .distinctBy { it.path.getDistinctPath() }
            .toMutableList() as ArrayList<Directory>

        val sortedDirs = getSortedDirectories(distinctDirs)
        var dirsToShow = getDirsToShow(
            dirs = sortedDirs,
            allDirs = mDirs,
            currentPathPrefix = mCurrentPathPrefix
        ).clone() as ArrayList<Directory>

        // riadok Zbierky pri každom zobrazení zoznamu – aj vstup do podpriečinka a Späť z neho (tie gotDirectories
        // nevolajú); setupAdapter beží aj na pozadí, preto sa viditeľnosť počíta až na hlavnom vlákne – stav poľa
        // a podpriečinka sa mení tam a výsledok spočítaný na pozadí by mohol prepísať novší (napr. otvorený filter)
        runOnUiThread { updateCollectionsRow() }

        if (currAdapter == null || forceRecreate) {
            mDirsIgnoringSearch = dirs
            initZoomListener()
            DirectoryAdapter(
                this,
                dirsToShow,
                this,
                binding.directoriesGrid,
                isPickIntent(intent) || isGetAnyContentIntent(intent),
                binding.directoriesRefreshLayout
            ) {
                val clickedDir = it as Directory
                val path = clickedDir.path
                if (clickedDir.subfoldersCount == 1 || !config.groupDirectSubfolders) {
                    if (path != config.tempFolderPath) {
                        itemClicked(path)
                    }
                } else {
                    mCurrentPathPrefix = path
                    mOpenedSubfolders.add(path)
                    setupAdapter(mDirs, "")
                }
            }.apply {
                setupZoomListener(mZoomListener)
                runOnUiThread {
                    binding.directoriesGrid.adapter = this
                    setupScrollDirection()

                    if (config.viewTypeFolders == VIEW_TYPE_LIST && areSystemAnimationsEnabled) {
                        binding.directoriesGrid.scheduleLayoutAnimation()
                    }
                }
            }
        } else {
            runOnUiThread {
                if (textToSearch.isNotEmpty()) {
                    dirsToShow = dirsToShow
                        .filter { it.name.contains(textToSearch, true) }
                        .sortedBy { !it.name.startsWith(textToSearch, true) }
                        .toMutableList() as ArrayList
                }
                checkPlaceholderVisibility(dirsToShow)

                (binding.directoriesGrid.adapter as? DirectoryAdapter)?.updateDirs(dirsToShow)
            }
        }

        // recyclerview sometimes becomes empty at init/update, triggering an invisible refresh like this seems to work fine
        binding.directoriesGrid.postDelayed({
            binding.directoriesGrid.scrollBy(0, 0)
        }, 500)
    }

    private fun setupScrollDirection() {
        val scrollHorizontally =
            config.scrollHorizontally && config.viewTypeFolders == VIEW_TYPE_GRID
        binding.directoriesFastscroller.setScrollVertically(!scrollHorizontally)
    }

    private fun checkInvalidDirectories(dirs: ArrayList<Directory>) {
        val invalidDirs = ArrayList<Directory>()
        val OTGPath = config.OTGPath
        dirs.filter { !it.areFavorites() && !it.isRecycleBin() }.forEach {
            if (!getDoesFilePathExist(it.path, OTGPath)) {
                invalidDirs.add(it)
            } else if (it.path != config.tempFolderPath && (!isRPlus() || isExternalStorageManager())) {
                // avoid calling file.list() or listfiles() on Android 11+, it became way too slow
                val children = if (isPathOnOTG(it.path)) {
                    getOTGFolderChildrenNames(it.path)
                } else {
                    File(it.path).list()?.asList()
                }

                val hasMediaFile = children?.any {
                    it != null && (
                            it.isMediaFile()
                                    || (it.startsWith("img_", true)
                                    && File(it).isDirectory)
                            )
                } == true

                if (!hasMediaFile) {
                    invalidDirs.add(it)
                }
            }
        }

        if (getFavoritePaths().isEmpty()) {
            val favoritesFolder = dirs.firstOrNull { it.areFavorites() }
            if (favoritesFolder != null) {
                invalidDirs.add(favoritesFolder)
            }
        }

        if (config.useRecycleBin) {
            try {
                val binFolder = dirs.firstOrNull { it.path == RECYCLE_BIN }
                if (binFolder != null && mediaDB.getDeletedMedia().isEmpty()) {
                    invalidDirs.add(binFolder)
                }
            } catch (ignored: Exception) {
            }
        }

        if (invalidDirs.isNotEmpty()) {
            dirs.removeAll(invalidDirs)
            setupAdapter(dirs)
            invalidDirs.forEach {
                try {
                    directoryDB.deleteDirPath(it.path)
                } catch (ignored: Exception) {
                }
            }
        }
    }

    private fun getCurrentlyDisplayedDirs() = getRecyclerAdapter()?.dirs ?: ArrayList()

    private fun setupLatestMediaId() {
        ensureBackgroundThread {
            if (hasPermission(PERMISSION_READ_STORAGE)) {
                mLatestMediaId = getLatestMediaId()
                mLatestMediaDateId = getLatestMediaByDateId()
            }
        }
    }

    private fun checkLastMediaChanged() {
        if (isDestroyed) {
            return
        }

        mLastMediaHandler.postDelayed({
            ensureBackgroundThread {
                val mediaId = getLatestMediaId()
                val mediaDateId = getLatestMediaByDateId()
                if (mLatestMediaId != mediaId || mLatestMediaDateId != mediaDateId) {
                    mLatestMediaId = mediaId
                    mLatestMediaDateId = mediaDateId
                    runOnUiThread {
                        getDirectories()
                        // knižnica sa zmenila — aj cache Fotiek musí ísť preč (karta na obrazovke hneď)
                        mState.libraryChanged()
                    }
                } else {
                    mLastMediaHandler.removeCallbacksAndMessages(null)
                    checkLastMediaChanged()
                }
            }
        }, LAST_MEDIA_CHECK_PERIOD)
    }

    private fun checkRecycleBinItems() {
        if (config.useRecycleBin && config.lastBinCheck < System.currentTimeMillis() - DAY_SECONDS * 1000) {
            config.lastBinCheck = System.currentTimeMillis()
            Handler().postDelayed({
                ensureBackgroundThread {
                    try {
                        val filesToDelete = mediaDB.getOldRecycleBinItems(
                            System.currentTimeMillis() - MONTH_MILLISECONDS
                        )
                        filesToDelete.forEach {
                            if (File(it.path.replaceFirst(RECYCLE_BIN, recycleBinPath)).delete()) {
                                mediaDB.deleteMediumPath(it.path)
                            }
                        }
                    } catch (e: Exception) {
                    }
                }
            }, 3000L)
        }
    }

    // exclude probably unwanted folders, for example facebook stickers are split between hundreds of separate folders like
    // /storage/emulated/0/Android/data/com.facebook.orca/files/stickers/175139712676531/209575122566323
    // /storage/emulated/0/Android/data/com.facebook.orca/files/stickers/497837993632037/499671223448714
    private fun excludeSpamFolders() {
        ensureBackgroundThread {
            try {
                val internalPath = internalStoragePath
                val checkedPaths = ArrayList<String>()
                val oftenRepeatedPaths = ArrayList<String>()
                val paths = mDirs
                    .map { it.path.removePrefix(internalPath) }
                    .toMutableList() as ArrayList<String>
                paths.forEach {
                    val parts = it.split("/")
                    var currentString = ""
                    for (i in 0 until parts.size) {
                        currentString += "${parts[i]}/"

                        if (!checkedPaths.contains(currentString)) {
                            val cnt = paths.count { it.startsWith(currentString) }
                            if (cnt > 50 && currentString.startsWith("/Android/data", true)) {
                                oftenRepeatedPaths.add(currentString)
                            }
                        }

                        checkedPaths.add(currentString)
                    }
                }

                val substringToRemove = oftenRepeatedPaths.filter {
                    val path = it
                    it == "/" || oftenRepeatedPaths.any { it != path && it.startsWith(path) }
                }

                oftenRepeatedPaths.removeAll(substringToRemove)
                val OTGPath = config.OTGPath
                oftenRepeatedPaths.forEach {
                    val file = File("$internalPath/$it")
                    if (getDoesFilePathExist(file.absolutePath, OTGPath)) {
                        config.addExcludedFolder(file.absolutePath)
                    }
                }
            } catch (e: Exception) {
            }
        }
    }

    private fun getFoldersWithMedia(path: String): HashSet<String> {
        val folders = HashSet<String>()
        try {
            val files = File(path).listFiles()
            if (files != null) {
                files.sortBy { !it.isDirectory }
                for (file in files) {
                    if (file.isDirectory && !file.startsWith("${config.internalStoragePath}/Android")) {
                        folders.addAll(getFoldersWithMedia(file.absolutePath))
                    } else if (file.isFile && file.isMediaFile()) {
                        folders.add(file.parent ?: "")
                        break
                    }
                }
            }
        } catch (ignored: Exception) {
        }

        return folders
    }

    // DirectoryAdapter po vylúčení, zamknutí, odomknutí, odkrytí, premenovaní, zmazaní, kopírovaní či presune
    // priečinka, zmene obalu, vysypaní Koša a zrušení Obľúbených: všetky cache sa prepočítajú (fotky zamknutého
    // priečinka nesmú ostať na Fotkách ani v karte Spomienka do vypršania brzdy). Starý obsah zmizne hneď len pri
    // zmene podpisu viditeľnosti – premenovanie, zmazanie, obal či Kôš nechajú Fotky do výsledku (bez bliknutia).
    // Volá sa aj z vlákna na pozadí (premenovanie, vysypanie Koša, zrušenie Obľúbených): stav hlavnej
    // obrazovky a karty sa menia len na hlavnom vlákne (na ňom runOnUiThread beží hneď)
    override fun refreshItems() {
        getDirectories()
        runOnUiThread { mState.contentChanged(Visibility.signature(this)) }
    }

    override fun recheckPinnedFolders() {
        ensureBackgroundThread {
            gotDirectories(movePinnedDirectoriesToFront(getCurrentlyDisplayedDirs()))
        }
    }

    // DirectoryAdapter po skrytí priečinka pri vypnutom zobrazení skrytých (hideFolder) ohlási len toto, nie
    // refreshItems: podpis viditeľnosti sa porovná hneď, nech susedná karta Fotky pri potiahnutí neukáže starý
    // zoznam skôr, než sa vyberie. Volá sa aj z vlákna na pozadí – stav sa mení len na hlavnom vlákne.
    override fun updateDirectories(directories: ArrayList<Directory>) {
        runOnUiThread { syncVisibility() }
        ensureBackgroundThread {
            storeDirectoryItems(directories)
            removeInvalidDBDirectories()
        }
    }

    private fun checkWhatsNewDialog() {
        arrayListOf<Release>().apply {
            checkWhatsNew(this, BuildConfig.VERSION_CODE)
        }
    }

    private fun checkForAppUpdate() {
        AppUpdater.checkForUpdate(this, force = false) { update ->
            if (update != null && !isFinishing && !isDestroyed) {
                ConfirmationDialog(
                    this,
                    getString(R.string.update_available_msg, update.versionName),
                    positive = R.string.update_now,
                    negative = R.string.update_later
                ) {
                    toast(R.string.update_downloading)
                    AppUpdater.downloadAndInstall(this, update) {
                        toast(R.string.update_check_failed)
                    }
                }
            }
        }
    }
}
