package org.fossify.gallery.activities

import android.content.Intent
import android.os.Bundle
import android.os.Handler
import android.os.Looper
import android.view.ViewGroup
import android.widget.RelativeLayout
import androidx.recyclerview.widget.GridLayoutManager
import androidx.recyclerview.widget.RecyclerView
import org.fossify.commons.extensions.*
import org.fossify.commons.helpers.VIEW_TYPE_GRID
import org.fossify.commons.helpers.ensureBackgroundThread
import org.fossify.commons.models.FileDirItem
import org.fossify.commons.views.MyGridLayoutManager
import org.fossify.gallery.R
import org.fossify.gallery.adapters.MediaAdapter
import org.fossify.gallery.asynctasks.GetMediaAsynctask
import org.fossify.gallery.databinding.ActivitySearchBinding
import org.fossify.gallery.extensions.*
import org.fossify.gallery.helpers.GridSpacingItemDecoration
import org.fossify.gallery.helpers.PATH
import org.fossify.gallery.helpers.SHOW_ALL
import org.fossify.gallery.helpers.VIDEO_PLAYER_APP
import org.fossify.gallery.helpers.VIDEO_PLAYER_SYSTEM
import org.fossify.gallery.interfaces.MediaOperationsListener
import org.fossify.gallery.models.Medium
import org.fossify.gallery.models.ThumbnailItem
import java.io.File
import java.util.concurrent.atomic.AtomicInteger

class SearchActivity : SimpleActivity(), MediaOperationsListener {
    override var isSearchBarEnabled = true

    private companion object {
        // pauza po poslednom písmene, po ktorej sa hľadanie spustí
        const val SEARCH_DEBOUNCE_MS = 150L

        // rozbalené dávky „Zobraziť ďalšie" prežijú otočenie obrazovky (k dopytu, ku ktorému patria)
        const val STATE_MORE_QUERY = "hladanie_more_query"
        const val STATE_MORE_EXTRA = "hladanie_more_extra"
    }

    private var mLastSearchedText = ""

    // cesty posledných výsledkov — prehliadač po ťuku listuje LEN v nich (ako PeopleSearchActivity)
    private var mLastResultPaths = ArrayList<String>()

    // „Zobraziť ďalšie": koľko dávok zhôd podľa popisu je rozbalených pre dopyt mMoreQuery a posledný
    // výsledok hľadania (rozbalenie ho len znova zobrazí, nehľadá znova)
    private var mMoreQuery = ""
    private var mMoreExtra = 0
    private var mLastResult: Pair<String, org.fossify.gallery.helpers.SmartSearchResult>? = null

    private var mCurrAsyncTask: GetMediaAsynctask? = null
    private var mAllMedia = ArrayList<ThumbnailItem>()

    // píše sa po písmenkách: hľadanie sa spustí až po krátkej pauze a pomalší starší dopyt
    // (CLIP/ONNX, databázy) nesmie prepísať výsledok novšieho — preto generácia hľadania
    private val mSearchHandler = Handler(Looper.getMainLooper())
    private val mSearchGeneration = AtomicInteger()

    private val binding by viewBinding(ActivitySearchBinding::inflate)

    override fun onCreate(savedInstanceState: Bundle?) {
        super.onCreate(savedInstanceState)
        setContentView(binding.root)
        setupOptionsMenu()
        setupEdgeToEdge(
            padTopSystem = listOf(binding.searchMenu),
            padBottomImeAndSystem = listOf(binding.searchGrid)
        )
        binding.searchEmptyTextPlaceholder.setTextColor(getProperTextColor())
        savedInstanceState?.let {
            mMoreQuery = it.getString(STATE_MORE_QUERY, "")
            mMoreExtra = it.getInt(STATE_MORE_EXTRA, 0)
        }
        getAllMedia()
        binding.searchFastscroller.updateColors(getProperPrimaryColor())
    }

    override fun onSaveInstanceState(outState: Bundle) {
        super.onSaveInstanceState(outState)
        outState.putString(STATE_MORE_QUERY, mMoreQuery)
        outState.putInt(STATE_MORE_EXTRA, mMoreExtra)
    }

    override fun onResume() {
        super.onResume()
        updateMenuColors()
        // farby sa môžu zmeniť v Nastaveniach — posuvník aj prázdny stav ich dotiahnu pri návrate
        binding.searchFastscroller.updateColors(getProperPrimaryColor())
        binding.searchEmptyTextPlaceholder.setTextColor(getProperTextColor())
    }

    override fun onDestroy() {
        super.onDestroy()
        mSearchHandler.removeCallbacksAndMessages(null)
        mSearchGeneration.incrementAndGet() // bežiace hľadanie už nemá komu zobraziť výsledok
        mCurrAsyncTask?.stopFetching()
        // po zavretí hľadania sa staré slovo nesmie zvýrazňovať na nesúvisiacich fotkách
        org.fossify.gallery.helpers.SmartSearch.lastQuery = ""
    }

    private fun setupOptionsMenu() {
        binding.searchMenu.requireToolbar().inflateMenu(R.menu.menu_search)
        binding.searchMenu.toggleHideOnScroll(true)
        binding.searchMenu.setupMenu()
        binding.searchMenu.toggleForceArrowBackIcon(true)
        binding.searchMenu.focusView()
        binding.searchMenu.updateHintText(getString(org.fossify.commons.R.string.search_files))

        binding.searchMenu.onNavigateBackClickListener = {
            if (binding.searchMenu.getCurrentQuery().isEmpty()) {
                finish()
            } else {
                binding.searchMenu.closeSearch()
            }
        }

        binding.searchMenu.onSearchTextChangedListener = { text ->
            mLastSearchedText = text
            scheduleSearch(text)
        }

        binding.searchMenu.requireToolbar().setOnMenuItemClickListener { menuItem ->
            when (menuItem.itemId) {
                R.id.toggle_filename -> toggleFilenameVisibility()
                else -> return@setOnMenuItemClickListener false
            }
            return@setOnMenuItemClickListener true
        }
    }

    private fun updateMenuColors() {
        binding.searchMenu.updateColors()
    }

    // Pri prázdnom texte sa hľadanie spustí hneď, inak až po krátkej pauze po poslednom písmene;
    // staršie, ešte bežiace hľadanie sa hneď zneplatní.
    private fun scheduleSearch(text: String) {
        mSearchHandler.removeCallbacksAndMessages(null)
        mSearchGeneration.incrementAndGet()
        if (text.isEmpty()) {
            textChanged(text)
        } else {
            mSearchHandler.postDelayed({ textChanged(text) }, SEARCH_DEBOUNCE_MS)
        }
    }

    private fun textChanged(text: String) {
        val generation = mSearchGeneration.incrementAndGet()
        // nový dopyt začína zase prvou dávkou; ten istý (obnova, otočenie) si rozbalenie nechá
        if (text != mMoreQuery) {
            mMoreQuery = text
            mMoreExtra = 0
        }
        val extra = mMoreExtra
        ensureBackgroundThread {
            try {
                // okrem názvu súboru zaraď aj zhody podľa mien osôb, OCR textu, QR a popisu (CLIP)
                val result = org.fossify.gallery.helpers.SmartSearch.search(applicationContext, text)
                if (generation != mSearchGeneration.get()) {
                    return@ensureBackgroundThread
                }
                showResult(text, result, extra, generation)
            } catch (e: Throwable) {
                searchFailed(generation)
            }
        }
    }

    // „Zobraziť ďalšie": ďalšia dávka zhôd podľa popisu z posledného výsledku (len ak patrí k aktuálnemu dopytu)
    private fun showMoreDescribed() {
        val (text, result) = mLastResult ?: return
        if (text != mLastSearchedText || text != mMoreQuery) return
        mMoreExtra++
        val extra = mMoreExtra
        val generation = mSearchGeneration.incrementAndGet()
        ensureBackgroundThread {
            try {
                showResult(text, result, extra, generation)
            } catch (e: Throwable) {
                searchFailed(generation)
            }
        }
    }

    // na pozadí: mriežka z výsledku, potom zobrazenie (ak medzitým nezačalo novšie hľadanie)
    private fun showResult(
        text: String,
        result: org.fossify.gallery.helpers.SmartSearchResult,
        extra: Int,
        generation: Int,
    ) {
        // súkromie: výsledky (aj zhody z OCR/osôb/CLIP) len z viditeľných priečinkov — poistka
        // aj pre prípad, že by sa zamknutá/vylúčená/skrytá fotka dostala do zoznamu všetkých médií;
        // presné zhody podľa dátumu, pod nimi oddiel „Podobné podľa popisu" podľa podobnosti
        val visibility = org.fossify.gallery.helpers.Visibility(applicationContext)
        val grid = SearchScreen.gridItems(applicationContext, result, mAllMedia, text, "", extra) {
            visibility.isVisible(it.path)
        }
        val grouped = grid.items
        val notice = SearchScreen.notice(applicationContext, result, grid)
        runOnUiThread {
            if (isDestroyed || generation != mSearchGeneration.get()) {
                return@runOnUiThread
            }

            mLastResult = text to result
            mLastResultPaths = grid.paths
            SearchScreen.bindNotice(this, binding.searchStatus, notice, grid) { showMoreDescribed() }
            if (grouped.isEmpty()) {
                binding.searchEmptyTextPlaceholder.text = getString(org.fossify.commons.R.string.no_items_found)
                binding.searchEmptyTextPlaceholder.beVisible()
            } else {
                binding.searchEmptyTextPlaceholder.beGone()
            }

            handleGridSpacing(grouped)
            getMediaAdapter()?.updateMedia(grouped)
        }
    }

    // hľadanie zlyhalo (databáza, model...) — povedz to namiesto pádu appky
    private fun searchFailed(generation: Int) {
        runOnUiThread {
            if (!isDestroyed && generation == mSearchGeneration.get()) {
                toast(R.string.c4_search_failed)
            }
        }
    }

    private fun setupAdapter() {
        val currAdapter = binding.searchGrid.adapter
        if (currAdapter == null) {
            MediaAdapter(this, mAllMedia, this, false, false, "", binding.searchGrid) {
                if (it is Medium) {
                    itemClicked(it.path)
                }
            }.apply {
                binding.searchGrid.adapter = this
            }
            setupLayoutManager()
            handleGridSpacing(mAllMedia)
        } else if (mLastSearchedText.isEmpty()) {
            (currAdapter as MediaAdapter).updateMedia(mAllMedia)
            handleGridSpacing(mAllMedia)
        } else {
            textChanged(mLastSearchedText)
        }

        setupScrollDirection()
    }

    private fun handleGridSpacing(media: ArrayList<ThumbnailItem>) {
        val viewType = config.getFolderViewType(SHOW_ALL)
        if (viewType == VIEW_TYPE_GRID) {
            if (binding.searchGrid.itemDecorationCount > 0) {
                binding.searchGrid.removeItemDecorationAt(0)
            }

            val spanCount = config.mediaColumnCnt
            val spacing = config.thumbnailSpacing
            val decoration = GridSpacingItemDecoration(spanCount, spacing, config.scrollHorizontally, config.fileRoundedCorners, media, true)
            binding.searchGrid.addItemDecoration(decoration)
        }
    }

    private fun getMediaAdapter() = binding.searchGrid.adapter as? MediaAdapter

    private fun toggleFilenameVisibility() {
        config.displayFileNames = !config.displayFileNames
        getMediaAdapter()?.updateDisplayFilenames(config.displayFileNames)
    }

    private fun itemClicked(path: String) {
        if (!path.isVideoFast()) {
            openInViewPager(path)
            return
        }

        when (config.videoPlayerType) {
            VIDEO_PLAYER_SYSTEM -> openPath(path = path, forceChooser = false)
            VIDEO_PLAYER_APP -> if (config.gestureVideoPlayer) launchGesturePlayer(path) else openInViewPager(path)
            else -> openInViewPager(path) // unreachable by design
        }
    }

    private fun openInViewPager(path: String) {
        // uzavrieť listovanie na výsledky hľadania — inak prehliadač načíta celý rodičovský
        // priečinok a swipe utečie medzi nesúvisiace fotky (vzor PeopleSearchActivity.openPhoto)
        if (mLastSearchedText.isNotEmpty() && mLastResultPaths.isNotEmpty()) {
            org.fossify.gallery.helpers.PathTransfer.forViewer = mLastResultPaths
        }
        Intent(this, ViewPagerActivity::class.java).apply {
            putExtra(PATH, path)
            putExtra(SHOW_ALL, false)
            startActivity(this)
        }
    }

    private fun setupLayoutManager() {
        val viewType = config.getFolderViewType(SHOW_ALL)
        if (viewType == VIEW_TYPE_GRID) {
            setupGridLayoutManager()
        } else {
            setupListLayoutManager()
        }
    }

    private fun setupGridLayoutManager() {
        val layoutManager = binding.searchGrid.layoutManager as MyGridLayoutManager
        if (config.scrollHorizontally) {
            layoutManager.orientation = RecyclerView.HORIZONTAL
            binding.searchGrid.layoutParams = RelativeLayout.LayoutParams(ViewGroup.LayoutParams.WRAP_CONTENT, ViewGroup.LayoutParams.MATCH_PARENT)
        } else {
            layoutManager.orientation = RecyclerView.VERTICAL
            binding.searchGrid.layoutParams = RelativeLayout.LayoutParams(ViewGroup.LayoutParams.MATCH_PARENT, ViewGroup.LayoutParams.WRAP_CONTENT)
        }

        layoutManager.spanCount = config.mediaColumnCnt
        val adapter = getMediaAdapter()
        layoutManager.spanSizeLookup = object : GridLayoutManager.SpanSizeLookup() {
            override fun getSpanSize(position: Int): Int {
                return if (adapter?.isASectionTitle(position) == true) {
                    layoutManager.spanCount
                } else {
                    1
                }
            }
        }
    }

    private fun setupListLayoutManager() {
        val layoutManager = binding.searchGrid.layoutManager as MyGridLayoutManager
        layoutManager.spanCount = 1
        layoutManager.orientation = RecyclerView.VERTICAL
    }

    private fun setupScrollDirection() {
        val viewType = config.getFolderViewType(SHOW_ALL)
        val scrollHorizontally = config.scrollHorizontally && viewType == VIEW_TYPE_GRID
        binding.searchFastscroller.setScrollVertically(!scrollHorizontally)
    }

    private fun getAllMedia() {
        getCachedMedia("") {
            if (it.isNotEmpty()) {
                mAllMedia = it.clone() as ArrayList<ThumbnailItem>
            }
            runOnUiThread {
                setupAdapter()
            }
            startAsyncTask(false)
        }
    }

    private fun startAsyncTask(updateItems: Boolean) {
        mCurrAsyncTask?.stopFetching()
        mCurrAsyncTask = GetMediaAsynctask(applicationContext, "", showAll = true) {
            mAllMedia = it.clone() as ArrayList<ThumbnailItem>
            if (updateItems) {
                textChanged(mLastSearchedText)
            }
        }

        mCurrAsyncTask!!.execute()
    }

    override fun refreshItems() {
        startAsyncTask(true)
    }

    override fun tryDeleteFiles(fileDirItems: ArrayList<FileDirItem>, skipRecycleBin: Boolean) {
        val filtered = fileDirItems.filter { File(it.path).isFile && it.path.isMediaFile() } as ArrayList
        if (filtered.isEmpty()) {
            return
        }

        if (config.useRecycleBin && !skipRecycleBin && !filtered.first().path.startsWith(recycleBinPath)) {
            val movingItems = resources.getQuantityString(org.fossify.commons.R.plurals.moving_items_into_bin, filtered.size, filtered.size)
            toast(movingItems)

            movePathsInRecycleBin(filtered.map { it.path } as ArrayList<String>) {
                if (it) {
                    deleteFilteredFiles(filtered)
                } else {
                    toast(org.fossify.commons.R.string.unknown_error_occurred)
                }
            }
        } else {
            val deletingItems = resources.getQuantityString(org.fossify.commons.R.plurals.deleting_items, filtered.size, filtered.size)
            toast(deletingItems)
            deleteFilteredFiles(filtered)
        }
    }

    private fun deleteFilteredFiles(filtered: ArrayList<FileDirItem>) {
        deleteFiles(filtered) {
            if (!it) {
                toast(org.fossify.commons.R.string.unknown_error_occurred)
                return@deleteFiles
            }

            mAllMedia.removeAll { filtered.map { it.path }.contains((it as? Medium)?.path) }

            ensureBackgroundThread {
                val useRecycleBin = config.useRecycleBin
                filtered.forEach {
                    if (it.path.startsWith(recycleBinPath) || !useRecycleBin) {
                        deleteDBPath(it.path)
                    }
                }
            }
        }
    }

    override fun selectedPaths(paths: ArrayList<String>) {}

    override fun updateMediaGridDecoration(media: ArrayList<ThumbnailItem>) {}
}
