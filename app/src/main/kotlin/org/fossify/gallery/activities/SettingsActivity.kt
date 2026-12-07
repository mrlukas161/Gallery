package org.fossify.gallery.activities

import android.app.Activity
import android.content.ActivityNotFoundException
import android.content.Intent
import android.os.Bundle
import android.text.TextUtils
import android.widget.Toast
import com.google.gson.Gson
import com.google.gson.reflect.TypeToken
import org.fossify.commons.dialogs.*
import org.fossify.commons.extensions.*
import org.fossify.commons.helpers.*
import org.fossify.commons.models.RadioItem
import org.fossify.gallery.BuildConfig
import org.fossify.gallery.R
import org.fossify.gallery.databinding.ActivitySettingsBinding
import org.fossify.gallery.dialogs.*
import org.fossify.gallery.extensions.*
import android.text.Editable
import android.text.TextWatcher
import android.view.View
import android.view.ViewGroup
import android.widget.TextView
import org.fossify.commons.dialogs.ConfirmationDialog
import org.fossify.gallery.faces.FaceIndexer
import org.fossify.gallery.faces.FacesDatabase
import org.fossify.gallery.helpers.*
import org.fossify.gallery.models.AlbumCover
import org.fossify.gallery.safety.TestCopy
import java.io.File
import java.io.InputStream
import java.io.OutputStream
import java.util.Locale
import kotlin.system.exitProcess

class SettingsActivity : SimpleActivity() {
    companion object {
        private const val PICK_IMPORT_SOURCE_INTENT = 1
        private const val SELECT_EXPORT_FAVORITES_FILE_INTENT = 2
        private const val SELECT_IMPORT_FAVORITES_FILE_INTENT = 3
    }

    private var mRecycleBinContentSize = 0L
    private val binding by viewBinding(ActivitySettingsBinding::inflate)

    // hľadanie v nastaveniach: kým je aktívne, filterEligible drží riadky, ktoré smie zobraziť
    private var settingsFilterActive = false
    private val filterEligible = HashSet<View>()

    // posledný počet fotiek v knižnici (dotaz na MediaStore je drahý, prehľad sa obnovuje každé 1,5 s)
    private var cachedPhotoCount = 0
    private var cachedPhotoCountAt = 0L
    private val overviewRefreshing = java.util.concurrent.atomic.AtomicBoolean(false)

    // prehľad spracovania ukazuje „spracované, chýba model" — ťuk vtedy stiahne model (ako Domov)
    private var overviewClipModelOnly = false

    override fun onCreate(savedInstanceState: Bundle?) {
        super.onCreate(savedInstanceState)
        setContentView(binding.root)

        setupEdgeToEdge(
            padTopSystem = listOf(binding.settingsAppbar),
            padBottomSystem = listOf(binding.settingsNestedScrollview)
        )
        setupMaterialScrollListener(binding.settingsNestedScrollview, binding.settingsAppbar)
        // jediný poslucháč na celý život obrazovky (setupSettingItems beží pri každom onResume)
        setupSettingsSearch()
    }

    override fun onResume() {
        super.onResume()
        setupTopAppBar(binding.settingsAppbar, NavigationIcon.Arrow)
        setupSettingItems()
        binding.settingsIndexOverviewSummary.removeCallbacks(overviewPoll)
        binding.settingsIndexOverviewSummary.postDelayed(overviewPoll, 1500)
    }

    override fun onPause() {
        super.onPause()
        binding.settingsIndexOverviewSummary.removeCallbacks(overviewPoll)
    }

    private fun setupSettingItems() {
        // hľadanie dočasne skrýva riadky — pred novým nastavením riadkov ho zruš, nižšie sa znova použije
        releaseSettingsFilter()
        setupCustomizeColors()
        setupUseEnglish()
        setupLanguage()
        setupChangeDateTimeFormat()
        setupFileLoadingPriority()
        setupManageIncludedFolders()
        setupManageExcludedFolders()
        setupManageHiddenFolders()
        setupSearchAllFiles()
        setupShowHiddenItems()
        setupAutoplayVideos()
        setupRememberLastVideo()
        setupLoopVideos()
        setupOpenVideosOnSeparateScreen()
        setupOnVideoTap()
        setupMaxBrightness()
        setupUltraHdrRendering()
        setupCropThumbnails()
        setupAnimateGifs()
        setupDarkBackground()
        setupScrollHorizontally()
        setupScreenRotation()
        setupHideSystemUI()
        setupHiddenItemPasswordProtection()
        setupExcludedItemPasswordProtection()
        setupAppPasswordProtection()
        setupFileDeletionPasswordProtection()
        setupDeleteEmptyFolders()
        setupKeepScreenOn()
        setupAllowPhotoGestures()
        setupAllowVideoGestures()
        setupAllowDownGesture()
        setupAllowRotatingWithGestures()
        setupShowNotch()
        setupBottomActions()
        setupFileThumbnailStyle()
        setupFolderThumbnailStyle()
        setupKeepLastModified()
        setupEnablePullToRefresh()
        setupAllowZoomingImages()
        setupShowHighestQuality()
        setupAllowOneToOneZoom()
        setupAllowInstantChange()
        setupShowExtendedDetails()
        setupHideExtendedDetails()
        setupManageExtendedDetails()
        setupSkipDeleteConfirmation()
        setupManageBottomActions()
        setupUseRecycleBin()
        setupShowRecycleBin()
        setupShowRecycleBinLast()
        setupEmptyRecycleBin()
        updateTextColors(binding.settingsHolder)
        setupClearCache()
        setupStartPage()
        setupIndexOverview()
        setupAdvancedToggle()
        setupChangelog()
        setupPerfMode()
        setupAutoIndex()
        setupProcessingProfile()
        setupNewPhotosFirst()
        setupFaceIndexing()
        setupFaceAuto()
        setupFaceAccuracy()
        setupPicasaImport()
        setupReembed()
        setupFaceV2()
        setupOcrIndexing()
        setupAutoOcr()
        setupQrIndexing()
        setupPhashIndexing()
        setupClip()
        setupClipMl()
        setupPcServer()
        setupPcServerBattery()
        setupFamilyPairing()
        setupPeopleBackup()
        setupCheckForUpdates()
        setupAutoUpdateCheck()
        setupExportFavorites()
        setupImportFavorites()
        setupExportSettings()
        setupImportSettings()

        arrayOf(
            binding.settingsColorCustomizationSectionLabel,
            binding.settingsGeneralSettingsLabel,
            binding.settingsVideosLabel,
            binding.settingsThumbnailsLabel,
            binding.settingsScrollingLabel,
            binding.settingsFullscreenMediaLabel,
            binding.settingsDeepZoomableImagesLabel,
            binding.settingsExtendedDetailsLabel,
            binding.settingsSecurityLabel,
            binding.settingsFileOperationsLabel,
            binding.settingsBottomActionsLabel,
            binding.settingsRecycleBinLabel,
            binding.settingsGaleriaLabel,
            binding.settingsMigratingLabel
        ).forEach {
            it.setTextColor(getProperPrimaryColor())
        }

        // hľadanie v nastaveniach (ak je v poli text) sa použije na čerstvo nastavené riadky
        reapplySettingsFilter()
    }

    override fun onActivityResult(requestCode: Int, resultCode: Int, resultData: Intent?) {
        super.onActivityResult(requestCode, resultCode, resultData)
        if (requestCode == PICK_IMPORT_SOURCE_INTENT && resultCode == Activity.RESULT_OK && resultData != null && resultData.data != null) {
            val inputStream = contentResolver.openInputStream(resultData.data!!)
            parseFile(inputStream)
        } else if (requestCode == SELECT_EXPORT_FAVORITES_FILE_INTENT && resultCode == Activity.RESULT_OK && resultData != null && resultData.data != null) {
            val outputStream = contentResolver.openOutputStream(resultData.data!!)
            exportFavoritesTo(outputStream)
        } else if (requestCode == SELECT_IMPORT_FAVORITES_FILE_INTENT && resultCode == Activity.RESULT_OK && resultData != null && resultData.data != null) {
            val inputStream = contentResolver.openInputStream(resultData.data!!)
            importFavorites(inputStream)
        }
    }

    private fun setupCustomizeColors() {
        binding.settingsColorCustomizationHolder.setOnClickListener {
            // commons má aj tu anti-fork kontrolu (inak by po 100 spusteniach appky hodila
            // „fake version" a Prispôsobenie by sa vôbec neotvorilo)
            withoutForkWarning { startCustomizationActivity() }
        }
    }

    private fun setupUseEnglish() {
        binding.settingsUseEnglishHolder.beVisibleIf((config.wasUseEnglishToggled || Locale.getDefault().language != "en") && !isTiramisuPlus())
        binding.settingsUseEnglish.isChecked = config.useEnglish
        binding.settingsUseEnglishHolder.setOnClickListener {
            binding.settingsUseEnglish.toggle()
            config.useEnglish = binding.settingsUseEnglish.isChecked
            exitProcess(0)
        }
    }

    private fun setupLanguage() {
        binding.settingsLanguage.text = Locale.getDefault().displayLanguage
        binding.settingsLanguageHolder.beVisibleIf(isTiramisuPlus())
        binding.settingsLanguageHolder.setOnClickListener {
            launchChangeAppLanguageIntent()
        }
    }

    private fun setupChangeDateTimeFormat() {
        binding.settingsChangeDateTimeFormatHolder.setOnClickListener {
            ChangeDateTimeFormatDialog(this) {}
        }
    }

    private fun setupFileLoadingPriority() {
        binding.settingsFileLoadingPriorityHolder.beGoneIf(isRPlus() && !isExternalStorageManager())
        binding.settingsFileLoadingPriority.text = getFileLoadingPriorityText()
        binding.settingsFileLoadingPriorityHolder.setOnClickListener {
            val items = arrayListOf(
                RadioItem(PRIORITY_SPEED, getString(R.string.speed)),
                RadioItem(PRIORITY_COMPROMISE, getString(R.string.compromise)),
                RadioItem(PRIORITY_VALIDITY, getString(R.string.avoid_showing_invalid_files))
            )

            RadioGroupDialog(this@SettingsActivity, items, config.fileLoadingPriority) {
                config.fileLoadingPriority = it as Int
                binding.settingsFileLoadingPriority.text = getFileLoadingPriorityText()
            }
        }
    }

    private fun getFileLoadingPriorityText() = getString(
        when (config.fileLoadingPriority) {
            PRIORITY_SPEED -> R.string.speed
            PRIORITY_COMPROMISE -> R.string.compromise
            else -> R.string.avoid_showing_invalid_files
        }
    )

    private fun setupManageIncludedFolders() {
        if (isRPlus() && !isExternalStorageManager()) {
            binding.settingsManageIncludedFolders.text =
                "${getString(R.string.manage_included_folders)} (${getString(org.fossify.commons.R.string.no_permission)})"
        } else {
            binding.settingsManageIncludedFolders.setText(R.string.manage_included_folders)
        }

        binding.settingsManageIncludedFoldersHolder.setOnClickListener {
            if (isRPlus() && !isExternalStorageManager()) {
                GrantAllFilesDialog(this)
            } else {
                startActivity(Intent(this, IncludedFoldersActivity::class.java))
            }
        }
    }

    private fun setupManageExcludedFolders() {
        binding.settingsManageExcludedFoldersHolder.setOnClickListener {
            handleExcludedFolderPasswordProtection {
                startActivity(Intent(this, ExcludedFoldersActivity::class.java))
            }
        }
    }

    private fun setupManageHiddenFolders() {
        binding.settingsManageHiddenFoldersHolder.beGoneIf(isQPlus())
        binding.settingsManageHiddenFoldersHolder.setOnClickListener {
            handleHiddenFolderPasswordProtection {
                startActivity(Intent(this, HiddenFoldersActivity::class.java))
            }
        }
    }

    private fun setupShowHiddenItems() {
        if (isRPlus() && !isExternalStorageManager()) {
            binding.settingsShowHiddenItems.text =
                "${getString(org.fossify.commons.R.string.show_hidden_items)} (${getString(org.fossify.commons.R.string.no_permission)})"
        } else {
            binding.settingsShowHiddenItems.setText(org.fossify.commons.R.string.show_hidden_items)
        }

        binding.settingsShowHiddenItems.isChecked = config.showHiddenMedia
        binding.settingsShowHiddenItemsHolder.setOnClickListener {
            if (isRPlus() && !isExternalStorageManager()) {
                GrantAllFilesDialog(this)
            } else if (config.showHiddenMedia) {
                toggleHiddenItems()
            } else {
                handleHiddenFolderPasswordProtection {
                    toggleHiddenItems()
                }
            }
        }
    }

    private fun toggleHiddenItems() {
        binding.settingsShowHiddenItems.toggle()
        config.showHiddenMedia = binding.settingsShowHiddenItems.isChecked
    }

    private fun setupSearchAllFiles() {
        binding.settingsSearchAllFiles.isChecked = config.searchAllFilesByDefault
        binding.settingsSearchAllFilesHolder.setOnClickListener {
            binding.settingsSearchAllFiles.toggle()
            config.searchAllFilesByDefault = binding.settingsSearchAllFiles.isChecked
        }
    }

    private fun setupAutoplayVideos() {
        binding.settingsAutoplayVideos.isChecked = config.autoplayVideos
        binding.settingsAutoplayVideosHolder.setOnClickListener {
            binding.settingsAutoplayVideos.toggle()
            config.autoplayVideos = binding.settingsAutoplayVideos.isChecked
        }
    }

    private fun setupRememberLastVideo() {
        binding.settingsRememberLastVideoPosition.isChecked = config.rememberLastVideoPosition
        binding.settingsRememberLastVideoPositionHolder.setOnClickListener {
            binding.settingsRememberLastVideoPosition.toggle()
            config.rememberLastVideoPosition = binding.settingsRememberLastVideoPosition.isChecked
        }
    }

    private fun setupLoopVideos() {
        binding.settingsLoopVideos.isChecked = config.loopVideos
        binding.settingsLoopVideosHolder.setOnClickListener {
            binding.settingsLoopVideos.toggle()
            config.loopVideos = binding.settingsLoopVideos.isChecked
        }
    }

    private fun setupOpenVideosOnSeparateScreen() {
        binding.settingsOpenVideosOnSeparateScreen.isChecked = config.gestureVideoPlayer
        binding.settingsOpenVideosOnSeparateScreenHolder.setOnClickListener {
            binding.settingsOpenVideosOnSeparateScreen.toggle()
            config.gestureVideoPlayer = binding.settingsOpenVideosOnSeparateScreen.isChecked
        }
    }

    private fun setupOnVideoTap() {
        binding.settingsOnVideoTap.text = getVideoPlayerTypeText()
        binding.settingsOnVideoTapHolder.setOnClickListener {
            val items = arrayListOf(
                RadioItem(VIDEO_PLAYER_APP, getString(R.string.open_in_app_player)),
                RadioItem(VIDEO_PLAYER_SYSTEM, getString(R.string.open_system_default_player))
            )

            RadioGroupDialog(
                activity = this@SettingsActivity,
                items = items,
                checkedItemId = config.videoPlayerType
            ) {
                config.videoPlayerType = it as Int
                binding.settingsOnVideoTap.text = getVideoPlayerTypeText()
            }
        }
    }

    private fun getVideoPlayerTypeText() = getString(
        when (config.videoPlayerType) {
            VIDEO_PLAYER_APP -> R.string.open_in_app_player
            else -> R.string.open_system_default_player
        }
    )

    private fun setupMaxBrightness() {
        binding.settingsMaxBrightness.isChecked = config.maxBrightness
        binding.settingsMaxBrightnessHolder.setOnClickListener {
            binding.settingsMaxBrightness.toggle()
            config.maxBrightness = binding.settingsMaxBrightness.isChecked
        }
    }

    private fun setupUltraHdrRendering() {
        binding.settingsUltraHdrRenderingHolder.beVisibleIf(ColorModeHelper.isGainmapSupported())
        binding.settingsUltraHdrRendering.isChecked = config.ultraHdrRendering
        binding.settingsUltraHdrRenderingHolder.setOnClickListener {
            binding.settingsUltraHdrRendering.toggle()
            config.ultraHdrRendering = binding.settingsUltraHdrRendering.isChecked
        }
    }

    private fun setupCropThumbnails() {
        binding.settingsCropThumbnails.isChecked = config.cropThumbnails
        binding.settingsCropThumbnailsHolder.setOnClickListener {
            binding.settingsCropThumbnails.toggle()
            config.cropThumbnails = binding.settingsCropThumbnails.isChecked
        }
    }

    private fun setupAnimateGifs() {
        binding.settingsAnimateGifs.isChecked = config.animateGifs
        binding.settingsAnimateGifsHolder.setOnClickListener {
            binding.settingsAnimateGifs.toggle()
            config.animateGifs = binding.settingsAnimateGifs.isChecked
        }
    }

    private fun setupDarkBackground() {
        binding.settingsBlackBackground.isChecked = config.blackBackground
        binding.settingsBlackBackgroundHolder.setOnClickListener {
            binding.settingsBlackBackground.toggle()
            config.blackBackground = binding.settingsBlackBackground.isChecked
        }
    }

    private fun setupScrollHorizontally() {
        binding.settingsScrollHorizontally.isChecked = config.scrollHorizontally
        binding.settingsScrollHorizontallyHolder.setOnClickListener {
            binding.settingsScrollHorizontally.toggle()
            config.scrollHorizontally = binding.settingsScrollHorizontally.isChecked

            if (config.scrollHorizontally) {
                config.enablePullToRefresh = false
                binding.settingsEnablePullToRefresh.isChecked = false
            }
        }
    }

    private fun setupHideSystemUI() {
        binding.settingsHideSystemUi.isChecked = config.hideSystemUI
        binding.settingsHideSystemUiHolder.setOnClickListener {
            binding.settingsHideSystemUi.toggle()
            config.hideSystemUI = binding.settingsHideSystemUi.isChecked
        }
    }

    private fun setupHiddenItemPasswordProtection() {
        binding.settingsHiddenItemPasswordProtectionHolder.beGoneIf(isRPlus() && !isExternalStorageManager())
        binding.settingsHiddenItemPasswordProtection.isChecked = config.isHiddenPasswordProtectionOn
        binding.settingsHiddenItemPasswordProtectionHolder.setOnClickListener {
            val tabToShow = if (config.isHiddenPasswordProtectionOn) config.hiddenProtectionType else SHOW_ALL_TABS
            SecurityDialog(this, config.hiddenPasswordHash, tabToShow) { hash, type, success ->
                if (success) {
                    val hasPasswordProtection = config.isHiddenPasswordProtectionOn
                    binding.settingsHiddenItemPasswordProtection.isChecked = !hasPasswordProtection
                    config.isHiddenPasswordProtectionOn = !hasPasswordProtection
                    config.hiddenPasswordHash = if (hasPasswordProtection) "" else hash
                    config.hiddenProtectionType = type

                    if (config.isHiddenPasswordProtectionOn) {
                        val confirmationTextId = if (config.hiddenProtectionType == PROTECTION_FINGERPRINT)
                            org.fossify.commons.R.string.fingerprint_setup_successfully else org.fossify.commons.R.string.protection_setup_successfully
                        ConfirmationDialog(this, "", confirmationTextId, org.fossify.commons.R.string.ok, 0) { }
                    }
                }
            }
        }
    }

    private fun setupExcludedItemPasswordProtection() {
        binding.settingsExcludedItemPasswordProtectionHolder.beGoneIf(binding.settingsHiddenItemPasswordProtectionHolder.isVisible())
        binding.settingsExcludedItemPasswordProtection.isChecked = config.isExcludedPasswordProtectionOn
        binding.settingsExcludedItemPasswordProtectionHolder.setOnClickListener {
            val tabToShow = if (config.isExcludedPasswordProtectionOn) config.excludedProtectionType else SHOW_ALL_TABS
            SecurityDialog(this, config.excludedPasswordHash, tabToShow) { hash, type, success ->
                if (success) {
                    val hasPasswordProtection = config.isExcludedPasswordProtectionOn
                    binding.settingsExcludedItemPasswordProtection.isChecked = !hasPasswordProtection
                    config.isExcludedPasswordProtectionOn = !hasPasswordProtection
                    config.excludedPasswordHash = if (hasPasswordProtection) "" else hash
                    config.excludedProtectionType = type

                    if (config.isExcludedPasswordProtectionOn) {
                        val confirmationTextId = if (config.excludedProtectionType == PROTECTION_FINGERPRINT)
                            org.fossify.commons.R.string.fingerprint_setup_successfully else org.fossify.commons.R.string.protection_setup_successfully
                        ConfirmationDialog(this, "", confirmationTextId, org.fossify.commons.R.string.ok, 0) { }
                    }
                }
            }
        }
    }

    private fun setupAppPasswordProtection() {
        binding.settingsAppPasswordProtection.isChecked = config.isAppPasswordProtectionOn
        binding.settingsAppPasswordProtectionHolder.setOnClickListener {
            val tabToShow = if (config.isAppPasswordProtectionOn) config.appProtectionType else SHOW_ALL_TABS
            SecurityDialog(this, config.appPasswordHash, tabToShow) { hash, type, success ->
                if (success) {
                    val hasPasswordProtection = config.isAppPasswordProtectionOn
                    binding.settingsAppPasswordProtection.isChecked = !hasPasswordProtection
                    config.isAppPasswordProtectionOn = !hasPasswordProtection
                    config.appPasswordHash = if (hasPasswordProtection) "" else hash
                    config.appProtectionType = type

                    if (config.isAppPasswordProtectionOn) {
                        val confirmationTextId = if (config.appProtectionType == PROTECTION_FINGERPRINT)
                            org.fossify.commons.R.string.fingerprint_setup_successfully else org.fossify.commons.R.string.protection_setup_successfully
                        ConfirmationDialog(this, "", confirmationTextId, org.fossify.commons.R.string.ok, 0) { }
                    }
                }
            }
        }
    }

    private fun setupFileDeletionPasswordProtection() {
        binding.settingsFileDeletionPasswordProtection.isChecked = config.isDeletePasswordProtectionOn
        binding.settingsFileDeletionPasswordProtectionHolder.setOnClickListener {
            val tabToShow = if (config.isDeletePasswordProtectionOn) config.deleteProtectionType else SHOW_ALL_TABS
            SecurityDialog(this, config.deletePasswordHash, tabToShow) { hash, type, success ->
                if (success) {
                    val hasPasswordProtection = config.isDeletePasswordProtectionOn
                    binding.settingsFileDeletionPasswordProtection.isChecked = !hasPasswordProtection
                    config.isDeletePasswordProtectionOn = !hasPasswordProtection
                    config.deletePasswordHash = if (hasPasswordProtection) "" else hash
                    config.deleteProtectionType = type

                    if (config.isDeletePasswordProtectionOn) {
                        val confirmationTextId = if (config.deleteProtectionType == PROTECTION_FINGERPRINT)
                            org.fossify.commons.R.string.fingerprint_setup_successfully else org.fossify.commons.R.string.protection_setup_successfully
                        ConfirmationDialog(this, "", confirmationTextId, org.fossify.commons.R.string.ok, 0) { }
                    }
                }
            }
        }
    }

    private fun setupDeleteEmptyFolders() {
        binding.settingsDeleteEmptyFolders.isChecked = config.deleteEmptyFolders
        binding.settingsDeleteEmptyFoldersHolder.setOnClickListener {
            binding.settingsDeleteEmptyFolders.toggle()
            config.deleteEmptyFolders = binding.settingsDeleteEmptyFolders.isChecked
        }
    }

    private fun setupKeepScreenOn() {
        binding.settingsKeepScreenOnFullscreenPhotos.isChecked = config.keepScreenOn
        binding.settingsKeepScreenOnFullscreenPhotosHolder.setOnClickListener {
            binding.settingsKeepScreenOnFullscreenPhotos.toggle()
            config.keepScreenOn = binding.settingsKeepScreenOnFullscreenPhotos.isChecked
        }
    }

    private fun setupAllowPhotoGestures() {
        binding.settingsAllowPhotoGestures.isChecked = config.allowPhotoGestures
        binding.settingsAllowPhotoGesturesHolder.setOnClickListener {
            binding.settingsAllowPhotoGestures.toggle()
            config.allowPhotoGestures = binding.settingsAllowPhotoGestures.isChecked
        }
    }

    private fun setupAllowVideoGestures() {
        binding.settingsAllowVideoGestures.isChecked = config.allowVideoGestures
        binding.settingsAllowVideoGesturesHolder.setOnClickListener {
            binding.settingsAllowVideoGestures.toggle()
            config.allowVideoGestures = binding.settingsAllowVideoGestures.isChecked
        }
    }

    private fun setupAllowDownGesture() {
        binding.settingsAllowDownGesture.isChecked = config.allowDownGesture
        binding.settingsAllowDownGestureHolder.setOnClickListener {
            binding.settingsAllowDownGesture.toggle()
            config.allowDownGesture = binding.settingsAllowDownGesture.isChecked
        }
    }

    private fun setupAllowRotatingWithGestures() {
        binding.settingsAllowRotatingWithGestures.isChecked = config.allowRotatingWithGestures
        binding.settingsAllowRotatingWithGesturesHolder.setOnClickListener {
            binding.settingsAllowRotatingWithGestures.toggle()
            config.allowRotatingWithGestures = binding.settingsAllowRotatingWithGestures.isChecked
        }
    }

    private fun setupShowNotch() {
        binding.settingsShowNotchHolder.beVisibleIf(isPiePlus())
        binding.settingsShowNotch.isChecked = config.showNotch
        binding.settingsShowNotchHolder.setOnClickListener {
            binding.settingsShowNotch.toggle()
            config.showNotch = binding.settingsShowNotch.isChecked
        }
    }

    private fun setupFileThumbnailStyle() {
        binding.settingsFileThumbnailStyleHolder.setOnClickListener {
            ChangeFileThumbnailStyleDialog(this)
        }
    }

    private fun setupFolderThumbnailStyle() {
        binding.settingsFolderThumbnailStyle.text = getFolderStyleText()
        binding.settingsFolderThumbnailStyleHolder.setOnClickListener {
            ChangeFolderThumbnailStyleDialog(this) {
                binding.settingsFolderThumbnailStyle.text = getFolderStyleText()
            }
        }
    }

    private fun getFolderStyleText() = getString(
        when (config.folderStyle) {
            FOLDER_STYLE_SQUARE -> R.string.square
            else -> R.string.rounded_corners
        }
    )

    private fun setupKeepLastModified() {
        binding.settingsKeepLastModified.isChecked = config.keepLastModified
        binding.settingsKeepLastModifiedHolder.setOnClickListener {
            handleMediaManagementPrompt {
                binding.settingsKeepLastModified.toggle()
                config.keepLastModified = binding.settingsKeepLastModified.isChecked
            }
        }
    }

    private fun setupEnablePullToRefresh() {
        binding.settingsEnablePullToRefresh.isChecked = config.enablePullToRefresh
        binding.settingsEnablePullToRefreshHolder.setOnClickListener {
            binding.settingsEnablePullToRefresh.toggle()
            config.enablePullToRefresh = binding.settingsEnablePullToRefresh.isChecked
        }
    }

    private fun setupAllowZoomingImages() {
        binding.settingsAllowZoomingImages.isChecked = config.allowZoomingImages
        updateDeepZoomToggleButtons()
        binding.settingsAllowZoomingImagesHolder.setOnClickListener {
            binding.settingsAllowZoomingImages.toggle()
            config.allowZoomingImages = binding.settingsAllowZoomingImages.isChecked
            updateDeepZoomToggleButtons()
        }
    }

    private fun updateDeepZoomToggleButtons() {
        binding.settingsAllowRotatingWithGesturesHolder.beVisibleIf(config.allowZoomingImages)
        binding.settingsShowHighestQualityHolder.beVisibleIf(config.allowZoomingImages)
        binding.settingsAllowOneToOneZoomHolder.beVisibleIf(config.allowZoomingImages)
    }

    private fun setupShowHighestQuality() {
        binding.settingsShowHighestQuality.isChecked = config.showHighestQuality
        binding.settingsShowHighestQualityHolder.setOnClickListener {
            binding.settingsShowHighestQuality.toggle()
            config.showHighestQuality = binding.settingsShowHighestQuality.isChecked
        }
    }

    private fun setupAllowOneToOneZoom() {
        binding.settingsAllowOneToOneZoom.isChecked = config.allowOneToOneZoom
        binding.settingsAllowOneToOneZoomHolder.setOnClickListener {
            binding.settingsAllowOneToOneZoom.toggle()
            config.allowOneToOneZoom = binding.settingsAllowOneToOneZoom.isChecked
        }
    }

    private fun setupAllowInstantChange() {
        binding.settingsAllowInstantChange.isChecked = config.allowInstantChange
        binding.settingsAllowInstantChangeHolder.setOnClickListener {
            binding.settingsAllowInstantChange.toggle()
            config.allowInstantChange = binding.settingsAllowInstantChange.isChecked
        }
    }

    private fun setupShowExtendedDetails() {
        binding.settingsShowExtendedDetails.isChecked = config.showExtendedDetails
        updateExtendedDetailsButtons()
        binding.settingsShowExtendedDetailsHolder.setOnClickListener {
            binding.settingsShowExtendedDetails.toggle()
            config.showExtendedDetails = binding.settingsShowExtendedDetails.isChecked
            updateExtendedDetailsButtons()
        }
    }

    private fun setupHideExtendedDetails() {
        binding.settingsHideExtendedDetails.isChecked = config.hideExtendedDetails
        binding.settingsHideExtendedDetailsHolder.setOnClickListener {
            binding.settingsHideExtendedDetails.toggle()
            config.hideExtendedDetails = binding.settingsHideExtendedDetails.isChecked
        }
    }

    private fun setupManageExtendedDetails() {
        binding.settingsManageExtendedDetailsHolder.setOnClickListener {
            ManageExtendedDetailsDialog(this) {
                if (config.extendedDetails == 0) {
                    binding.settingsShowExtendedDetailsHolder.callOnClick()
                }
            }
        }
    }

    private fun updateExtendedDetailsButtons() {
        binding.settingsManageExtendedDetailsHolder.beVisibleIf(config.showExtendedDetails)
        binding.settingsHideExtendedDetailsHolder.beVisibleIf(config.showExtendedDetails)
    }

    private fun setupSkipDeleteConfirmation() {
        binding.settingsSkipDeleteConfirmation.isChecked = config.skipDeleteConfirmation
        binding.settingsSkipDeleteConfirmationHolder.setOnClickListener {
            binding.settingsSkipDeleteConfirmation.toggle()
            config.skipDeleteConfirmation = binding.settingsSkipDeleteConfirmation.isChecked
        }
    }

    private fun setupScreenRotation() {
        binding.settingsScreenRotation.text = getScreenRotationText()
        binding.settingsScreenRotationHolder.setOnClickListener {
            val items = arrayListOf(
                RadioItem(ROTATE_BY_SYSTEM_SETTING, getString(R.string.screen_rotation_system_setting)),
                RadioItem(ROTATE_BY_DEVICE_ROTATION, getString(R.string.screen_rotation_device_rotation)),
                RadioItem(ROTATE_BY_ASPECT_RATIO, getString(R.string.screen_rotation_aspect_ratio))
            )

            RadioGroupDialog(this@SettingsActivity, items, config.screenRotation) {
                config.screenRotation = it as Int
                binding.settingsScreenRotation.text = getScreenRotationText()
            }
        }
    }

    private fun getScreenRotationText() = getString(
        when (config.screenRotation) {
            ROTATE_BY_SYSTEM_SETTING -> R.string.screen_rotation_system_setting
            ROTATE_BY_DEVICE_ROTATION -> R.string.screen_rotation_device_rotation
            else -> R.string.screen_rotation_aspect_ratio
        }
    )

    private fun setupBottomActions() {
        binding.settingsBottomActionsCheckbox.isChecked = config.bottomActions
        binding.settingsManageBottomActionsHolder.beVisibleIf(config.bottomActions)
        binding.settingsBottomActionsCheckboxHolder.setOnClickListener {
            binding.settingsBottomActionsCheckbox.toggle()
            config.bottomActions = binding.settingsBottomActionsCheckbox.isChecked
            binding.settingsManageBottomActionsHolder.beVisibleIf(config.bottomActions)
        }
    }

    private fun setupManageBottomActions() {
        binding.settingsManageBottomActionsHolder.setOnClickListener {
            ManageBottomActionsDialog(this) {
                if (config.visibleBottomActions == 0) {
                    binding.settingsBottomActionsCheckboxHolder.callOnClick()
                    config.bottomActions = false
                    config.visibleBottomActions = DEFAULT_BOTTOM_ACTIONS
                }
            }
        }
    }

    private fun setupUseRecycleBin() {
        updateRecycleBinButtons()
        binding.settingsUseRecycleBin.isChecked = config.useRecycleBin
        binding.settingsUseRecycleBinHolder.setOnClickListener {
            binding.settingsUseRecycleBin.toggle()
            config.useRecycleBin = binding.settingsUseRecycleBin.isChecked
            updateRecycleBinButtons()
        }
    }

    private fun setupShowRecycleBin() {
        binding.settingsShowRecycleBin.isChecked = config.showRecycleBinAtFolders
        binding.settingsShowRecycleBinHolder.setOnClickListener {
            binding.settingsShowRecycleBin.toggle()
            config.showRecycleBinAtFolders = binding.settingsShowRecycleBin.isChecked
            updateRecycleBinButtons()
        }
    }

    private fun setupShowRecycleBinLast() {
        binding.settingsShowRecycleBinLast.isChecked = config.showRecycleBinLast
        binding.settingsShowRecycleBinLastHolder.setOnClickListener {
            binding.settingsShowRecycleBinLast.toggle()
            config.showRecycleBinLast = binding.settingsShowRecycleBinLast.isChecked
            if (config.showRecycleBinLast) {
                config.removePinnedFolders(setOf(RECYCLE_BIN))
            }
        }
    }

    private fun updateRecycleBinButtons() {
        binding.settingsShowRecycleBinLastHolder.beVisibleIf(config.useRecycleBin && config.showRecycleBinAtFolders)
        binding.settingsEmptyRecycleBinHolder.beVisibleIf(config.useRecycleBin)
        binding.settingsShowRecycleBinHolder.beVisibleIf(config.useRecycleBin)
    }

    private fun setupEmptyRecycleBin() {
        ensureBackgroundThread {
            try {
                mRecycleBinContentSize = mediaDB.getDeletedMedia().sumByLong { medium ->
                    val size = medium.size
                    if (size == 0L) {
                        val path = medium.path.removePrefix(RECYCLE_BIN).prependIndent(recycleBinPath)
                        File(path).length()
                    } else {
                        size
                    }
                }
            } catch (ignored: Exception) {
            }

            runOnUiThread {
                binding.settingsEmptyRecycleBinSize.text = mRecycleBinContentSize.formatSize()
            }
        }

        binding.settingsEmptyRecycleBinHolder.setOnClickListener {
            if (mRecycleBinContentSize == 0L) {
                toast(org.fossify.commons.R.string.recycle_bin_empty)
            } else {
                showRecycleBinEmptyingDialog {
                    emptyTheRecycleBin()
                    mRecycleBinContentSize = 0L
                    binding.settingsEmptyRecycleBinSize.text = 0L.formatSize()
                }
            }
        }
    }

    private fun setupCheckForUpdates() {
        if (!TestCopy.allowsSelfUpdate(packageName)) {
            // skúšobná kópia sa neaktualizuje (AppUpdater): riadok ostáva len kvôli verzii, ťuknúť sa nedá
            binding.settingsCheckUpdatesSummary.text =
                getString(R.string.skuska_version_no_update, BuildConfig.VERSION_NAME)
            binding.settingsCheckUpdatesHolder.isClickable = false
            return
        }
        // nainštalovaná verzia je vidno vždy, aj pred kontrolou
        binding.settingsCheckUpdatesSummary.text = getString(R.string.nt_installed_version, BuildConfig.VERSION_NAME)
        binding.settingsCheckUpdatesHolder.setOnClickListener {
            binding.settingsCheckUpdatesSummary.text = getString(R.string.checking_updates)
            AppUpdater.checkForUpdate(
                this,
                force = true,
                onError = {
                    if (!isDestroyed) {
                        binding.settingsCheckUpdatesSummary.text = getString(R.string.q1_update_check_error)
                    }
                },
            ) { update ->
                if (!isDestroyed) {
                    if (update == null) {
                        binding.settingsCheckUpdatesSummary.text =
                            getString(R.string.nt_up_to_date_version, BuildConfig.VERSION_NAME)
                    } else {
                        binding.settingsCheckUpdatesSummary.text =
                            getString(
                                R.string.nt_update_available_version,
                                BuildConfig.VERSION_NAME,
                                update.versionName,
                            )
                        ConfirmationDialog(
                            this,
                            getString(R.string.update_available_msg, update.versionName),
                            positive = R.string.update_now,
                            negative = R.string.update_later,
                        ) {
                            binding.settingsCheckUpdatesSummary.text = getString(R.string.update_downloading)
                            AppUpdater.downloadAndInstall(this, update) {
                                runOnUiThread {
                                    if (!isDestroyed) {
                                        binding.settingsCheckUpdatesSummary.text = getString(R.string.update_check_failed)
                                    }
                                }
                            }
                        }
                    }
                }
            }
        }
    }

    // Automatická kontrola (raz denne pri otvorení appky) sa dá vypnúť; ručná kontrola vyššie funguje stále.
    // Skúšobná kópia sa neaktualizuje: prepínač sa v nej neukáže (ani pri hľadaní – filter berie len
    // riadky viditeľné na začiatku hľadania a po jeho zmazaní sa znova nastaví cez setupSettingItems).
    private fun setupAutoUpdateCheck() {
        binding.settingsAutoUpdateCheckHolder.beVisibleIf(TestCopy.allowsSelfUpdate(packageName))
        binding.settingsAutoUpdateCheck.isChecked = config.checkForAppUpdates
        binding.settingsAutoUpdateCheckHolder.setOnClickListener {
            binding.settingsAutoUpdateCheck.toggle()
            config.checkForAppUpdates = binding.settingsAutoUpdateCheck.isChecked
        }
    }

    private fun setupSettingsSearch() {
        binding.settingsSearch.addTextChangedListener(object : TextWatcher {
            override fun afterTextChanged(s: Editable?) {
                filterSettings(s?.toString().orEmpty())
            }

            override fun beforeTextChanged(s: CharSequence?, start: Int, count: Int, after: Int) {}
            override fun onTextChanged(s: CharSequence?, start: Int, before: Int, count: Int) {}
        })
    }

    // Filtruje riadky nastavení podľa textu. settings_holder obsahuje striedavo nadpisy sekcií
    // (raw TextView), riadky (ViewGroup) a oddeľovače. Nadpis sekcie ukáže iba ak má zhodný riadok.
    //
    // Viditeľnosť riadkov rozhodujú aj samotné nastavenia (Notch len na Pie+, správa skrytých
    // priečinkov len do Androidu 10, položky koša len pri zapnutom koši, zbalené „Pokročilé nástroje"…),
    // preto filter nikdy neukáže riadok, ktorý bol pri štarte hľadania skrytý (okrem pokročilých
    // nástrojov — tie sa dajú nájsť aj zbalené). Po zmazaní hľadaného textu sa všetko vráti do stavu
    // podľa nastavení cez setupSettingItems(), takže zbalenie „Pokročilé nástroje" ostane zachované.
    private fun filterSettings(rawQuery: String) {
        val query = rawQuery.trim().lowercase()
        if (query.isEmpty()) {
            if (settingsFilterActive) {
                setupSettingItems()
            }
            return
        }

        val holder = binding.settingsHolder
        if (!settingsFilterActive) {
            settingsFilterActive = true
            val advanced = advancedHolders()
            filterEligible.clear()
            for (i in 0 until holder.childCount) {
                val child = holder.getChildAt(i)
                if (child is ViewGroup && (child.visibility == View.VISIBLE || child in advanced)) {
                    filterEligible.add(child)
                }
            }
        }

        var sectionLabel: View? = null
        var sectionHasMatch = false

        fun finishSection() {
            sectionLabel?.visibility = if (sectionHasMatch) View.VISIBLE else View.GONE
        }

        for (i in 0 until holder.childCount) {
            val child = holder.getChildAt(i)
            if (child.id == R.id.settings_search) continue
            when {
                child is ViewGroup -> {
                    if (child !in filterEligible) continue
                    val matches = collectText(child).contains(query)
                    child.visibility = if (matches) View.VISIBLE else View.GONE
                    if (matches) sectionHasMatch = true
                }
                child is TextView -> {
                    finishSection()
                    sectionLabel = child
                    sectionHasMatch = false
                }
                else -> child.visibility = View.GONE
            }
        }
        finishSection()
    }

    // Zruší účinok hľadania: nadpisy, oddeľovače a riadky, ktoré filter mohol skryť, vráti na
    // viditeľné. Riadky skryté samotnými nastaveniami (nikdy neboli v filterEligible) nechá, ako sú.
    private fun releaseSettingsFilter() {
        if (!settingsFilterActive) return
        settingsFilterActive = false
        val holder = binding.settingsHolder
        for (i in 0 until holder.childCount) {
            val child = holder.getChildAt(i)
            if (child.id == R.id.settings_search) continue
            if (child !is ViewGroup || child in filterEligible) {
                child.visibility = View.VISIBLE
            }
        }
        filterEligible.clear()
    }

    private fun reapplySettingsFilter() {
        val query = binding.settingsSearch.text?.toString().orEmpty()
        if (query.isNotBlank()) {
            filterSettings(query)
        }
    }

    private fun collectText(view: View): String {
        val sb = StringBuilder()
        if (view is TextView) {
            view.text?.let { sb.append(it).append(' ') }
            view.hint?.let { sb.append(it).append(' ') }
        }
        if (view is ViewGroup) {
            for (i in 0 until view.childCount) {
                sb.append(collectText(view.getChildAt(i)))
            }
        }
        return sb.toString().lowercase()
    }

    private fun setupFaceIndexing() {
        updateFaceIndexingSummary()
        binding.settingsFaceIndexingHolder.setOnClickListener {
            if (FaceIndexer.isRunning) {
                FaceIndexer.stop()
                updateFaceIndexingSummary()
            } else {
                org.fossify.gallery.services.IndexingService.start(this, org.fossify.gallery.services.IndexingService.TASK_FACES)
                binding.settingsFaceIndexingSummary.text = getString(R.string.indexing_started_bg)
            }
        }
    }

    private fun updateFaceIndexingSummary() {
        ensureBackgroundThread {
            val dao = FacesDatabase.getInstance(this).FaceDao()
            val faces = try { dao.getFaceCount() } catch (e: Exception) { 0 }
            val photos = try { dao.getPhotosWithFacesCount() } catch (e: Exception) { 0 }
            runOnUiThread {
                if (!isDestroyed) {
                    binding.settingsFaceIndexingSummary.text = when {
                        FaceIndexer.isRunning -> getString(R.string.face_indexing_running)
                        faces > 0 -> getString(R.string.face_indexing_result, faces, photos)
                        else -> getString(R.string.face_indexing_tap_to_start)
                    }
                }
            }
        }
    }

    private val picasaImportPicker =
        registerForActivityResult(androidx.activity.result.contract.ActivityResultContracts.OpenDocument()) { uri: android.net.Uri? ->
            if (uri != null) startPicasaImport(uri)
        }

    private fun setupFaceAuto() {
        updateFaceAutoSummary()
        binding.settingsFaceAutoHolder.setOnClickListener {
            val values = floatArrayOf(
                org.fossify.gallery.helpers.FaceAuto.OFF,
                org.fossify.gallery.helpers.FaceAuto.STRICT,
                org.fossify.gallery.helpers.FaceAuto.NORMAL,
                org.fossify.gallery.helpers.FaceAuto.LOOSE,
            )
            val cur = org.fossify.gallery.helpers.FaceAuto.threshold(this)
            val checked = values.indexOfFirst { kotlin.math.abs(it - cur) < 0.001f }.coerceAtLeast(0)
            // Fossify vzor namiesto surového AlertDialog.Builder — dialóg sa prefarbí podľa témy
            val items = ArrayList(values.mapIndexed { i, v ->
                RadioItem(i, getString(org.fossify.gallery.helpers.FaceAuto.labelRes(v)))
            })
            RadioGroupDialog(this, items, checked, R.string.face_auto_title) {
                org.fossify.gallery.helpers.FaceAuto.setThreshold(this, values[it as Int])
                updateFaceAutoSummary()
            }
        }
    }

    private fun updateFaceAutoSummary() {
        if (isDestroyed) return
        val v = org.fossify.gallery.helpers.FaceAuto.threshold(this)
        binding.settingsFaceAutoSummary.text = getString(org.fossify.gallery.helpers.FaceAuto.labelRes(v))
    }

    // C10: odhad presnosti rozpoznávania tvárí — ťuk prepočíta na pozadí, pri nabíjaní sa starý obnoví sám
    private fun setupFaceAccuracy() {
        updateFaceAccuracySummary(org.fossify.gallery.helpers.FaceAccuracy.load(this))
        binding.settingsFaceAccuracyHolder.setOnClickListener {
            binding.settingsFaceAccuracySummary.text = getString(R.string.tc2_accuracy_running)
            ensureBackgroundThread {
                val result = try {
                    org.fossify.gallery.helpers.FaceAccuracy.compute(this)
                } catch (ignored: android.database.SQLException) {
                    null
                } catch (ignored: IllegalStateException) {
                    null
                } ?: org.fossify.gallery.helpers.FaceAccuracy.load(this)
                runOnUiThread { updateFaceAccuracySummary(result) }
            }
        }
        org.fossify.gallery.helpers.FaceAccuracy.refreshWhileCharging(this) { r ->
            runOnUiThread { updateFaceAccuracySummary(r) }
        }
    }

    private fun updateFaceAccuracySummary(r: org.fossify.gallery.faces.AccuracyEstimate.Result?) {
        if (isDestroyed) return
        binding.settingsFaceAccuracySummary.text = if (r == null) {
            getString(R.string.tc2_accuracy_none)
        } else {
            org.fossify.gallery.helpers.FaceAccuracy.describe(this, r)
        }
    }

    private fun setupPicasaImport() {
        updatePicasaImportSummary()
        binding.settingsPicasaImportHolder.setOnClickListener {
            if (org.fossify.gallery.faces.PicasaImportService.isRunning) return@setOnClickListener
            try {
                picasaImportPicker.launch(arrayOf("*/*"))
            } catch (e: Throwable) {
                binding.settingsPicasaImportSummary.text = getString(R.string.picasa_import_failed)
            }
        }
    }

    private fun startPicasaImport(uri: android.net.Uri) {
        binding.settingsPicasaImportSummary.text = getString(R.string.picasa_import_running, 0, 0)
        org.fossify.gallery.faces.PicasaImportService.import(
            this, uri,
            onProgress = { done, total ->
                runOnUiThread {
                    if (!isDestroyed) {
                        binding.settingsPicasaImportSummary.text = getString(R.string.picasa_import_running, done, total)
                    }
                }
            },
            onDone = { persons, anchors, skipped, already ->
                runOnUiThread {
                    if (!isDestroyed) {
                        binding.settingsPicasaImportSummary.text = if (already) {
                            getString(R.string.picasa_import_already)
                        } else {
                            getString(R.string.picasa_import_done, persons, anchors, skipped)
                        }
                        updateFaceV2Summary()
                    }
                }
            },
            onError = { msg ->
                runOnUiThread {
                    if (!isDestroyed) {
                        binding.settingsPicasaImportSummary.text = getString(R.string.picasa_import_error, msg)
                    }
                }
            },
        )
    }

    private fun updatePicasaImportSummary() {
        ensureBackgroundThread {
            val dao = org.fossify.gallery.faces.PeopleDatabase.getInstance(this).PeopleDao()
            // len používané vzory (v1 vzory sú po prepnutí na v2 odložené so záporným person_id)
            val anchors = try {
                dao.getAllAnchors().count { it.personId > 0 }
            } catch (e: Exception) {
                0
            }
            val waitV2 = org.fossify.gallery.faces.FaceEmbedVersion.isPending(this)
            val reimport = org.fossify.gallery.faces.FaceEmbedVersion.needsPicasaReimport(this)
            runOnUiThread {
                if (!isDestroyed) {
                    binding.settingsPicasaImportSummary.text = when {
                        waitV2 -> getString(R.string.tb_picasa_wait_v2)
                        reimport -> getString(R.string.tb_picasa_reimport)
                        anchors > 0 -> getString(R.string.picasa_import_state, anchors)
                        else -> getString(R.string.picasa_import_tap)
                    }
                }
            }
        }
    }

    private fun setupReembed() {
        updateReembedSummary()
        binding.settingsReembedHolder.setOnClickListener {
            if (org.fossify.gallery.faces.RefreshFaces.isRunning) {
                org.fossify.gallery.faces.RefreshFaces.stop()
                updateReembedSummary()
            } else {
                org.fossify.commons.dialogs.ConfirmationDialog(this, getString(R.string.reembed_confirm)) {
                    org.fossify.gallery.services.IndexingService.start(this, org.fossify.gallery.services.IndexingService.TASK_REEMBED)
                    binding.settingsReembedSummary.text = getString(R.string.indexing_started_bg)
                }
            }
        }
    }

    private fun updateReembedSummary() {
        if (!isDestroyed) {
            binding.settingsReembedSummary.text = if (org.fossify.gallery.faces.RefreshFaces.isRunning) {
                getString(R.string.reembed_running)
            } else {
                getString(R.string.reembed_tap)
            }
        }
    }

    // Nová verzia rozpoznávania tvárí (odtlačky v2): stav a priebeh jednorazového prepočtu pri nabíjaní,
    // po prepnutí výzva na nový import vzorov z Picasy.
    private var faceV2ShownRunning = false

    private fun setupFaceV2() {
        updateFaceV2Summary()
        binding.settingsFaceV2Holder.setOnClickListener {
            if (org.fossify.gallery.faces.FaceReembedV2.isRunning) {
                org.fossify.gallery.faces.FaceReembedV2.stop()
                updateFaceV2Summary()
                return@setOnClickListener
            }
            ensureBackgroundThread {
                val pending = org.fossify.gallery.faces.FaceEmbedVersion.isPending(this)
                val reimport = org.fossify.gallery.faces.FaceEmbedVersion.needsPicasaReimport(this)
                runOnUiThread {
                    if (isDestroyed || isFinishing) return@runOnUiThread
                    when {
                        pending -> ConfirmationDialog(this, getString(R.string.tb_face_v2_confirm)) {
                            org.fossify.gallery.services.IndexingService.start(
                                this, org.fossify.gallery.services.IndexingService.TASK_FACE_V2,
                            )
                            binding.settingsFaceV2Summary.text = getString(R.string.indexing_started_bg)
                        }

                        reimport && !org.fossify.gallery.faces.PicasaImportService.isRunning -> try {
                            picasaImportPicker.launch(arrayOf("*/*"))
                        } catch (e: ActivityNotFoundException) {
                            binding.settingsPicasaImportSummary.text = getString(R.string.picasa_import_failed)
                        }
                    }
                }
            }
        }
    }

    private fun updateFaceV2Summary() {
        faceV2ShownRunning = org.fossify.gallery.faces.FaceReembedV2.isRunning
        ensureBackgroundThread {
            val running = org.fossify.gallery.faces.FaceReembedV2.isRunning
            val pending = org.fossify.gallery.faces.FaceEmbedVersion.isPending(this)
            val reimport = org.fossify.gallery.faces.FaceEmbedVersion.needsPicasaReimport(this)
            val progress = if (pending) org.fossify.gallery.faces.FaceReembedV2.progress(this) else intArrayOf(0, 0)
            runOnUiThread {
                if (isDestroyed || isFinishing) return@runOnUiThread
                // po dokončení (a bez výzvy na Picasu) riadok netreba; počas hľadania rozhoduje filter
                if (!settingsFilterActive) binding.settingsFaceV2Holder.beVisibleIf(running || pending || reimport)
                binding.settingsFaceV2Summary.text = when {
                    running -> getString(R.string.tb_face_v2_running, progress[0], progress[1])
                    pending -> getString(R.string.tb_face_v2_pending, progress[0], progress[1])
                    reimport -> getString(R.string.tb_picasa_reimport)
                    else -> getString(R.string.tb_face_v2_done)
                }
            }
        }
    }

    // z overviewPoll: počas prepočtu živý priebeh (bez DB), po jeho skončení raz celý stav
    private fun pollFaceV2Summary() {
        val r = org.fossify.gallery.faces.FaceReembedV2
        if (r.isRunning) {
            faceV2ShownRunning = true
            binding.settingsFaceV2Summary.text = getString(R.string.tb_face_v2_running, r.progressDone, r.progressTotal)
        } else if (faceV2ShownRunning) {
            updateFaceV2Summary()
            updatePicasaImportSummary()
        }
    }

    private fun setupOcrIndexing() {
        updateOcrSummary()
        binding.settingsOcrHolder.setOnClickListener {
            if (org.fossify.gallery.faces.OcrIndexer.isRunning) {
                org.fossify.gallery.faces.OcrIndexer.stop()
                updateOcrSummary()
            } else {
                org.fossify.gallery.services.IndexingService.start(this, org.fossify.gallery.services.IndexingService.TASK_OCR)
                binding.settingsOcrSummary.text = getString(R.string.indexing_started_bg)
            }
        }
    }

    private fun updateOcrSummary() {
        ensureBackgroundThread {
            val dao = org.fossify.gallery.faces.OcrDatabase.getInstance(this).OcrDao()
            val indexed = try {
                dao.count()
            } catch (e: Exception) {
                0
            }
            val withText = try {
                dao.countWithText()
            } catch (e: Exception) {
                0
            }
            runOnUiThread {
                if (!isDestroyed) {
                    binding.settingsOcrSummary.text = when {
                        org.fossify.gallery.faces.OcrIndexer.isRunning -> getString(R.string.ocr_running)
                        indexed > 0 -> getString(R.string.ocr_result, indexed, withText)
                        else -> getString(R.string.ocr_tap_to_start)
                    }
                }
            }
        }
    }

    private fun setupAutoOcr() {
        updateAutoOcrSummary()
        binding.settingsAutoOcrHolder.setOnClickListener {
            val prefs = getSharedPreferences("galeria_faces", android.content.Context.MODE_PRIVATE)
            val now = !prefs.getBoolean("auto_ocr", false)
            prefs.edit().putBoolean("auto_ocr", now).apply()
            updateAutoOcrSummary()
            if (now) {
                org.fossify.gallery.services.IndexingService.start(this, org.fossify.gallery.services.IndexingService.TASK_OCR)
            }
        }
    }

    private fun updateAutoOcrSummary() {
        val on = getSharedPreferences("galeria_faces", android.content.Context.MODE_PRIVATE).getBoolean("auto_ocr", false)
        binding.settingsAutoOcrSummary.text = getString(if (on) R.string.auto_ocr_on else R.string.auto_ocr_off)
    }

    private fun setupQrIndexing() {
        updateQrSummary()
        binding.settingsQrHolder.setOnClickListener {
            if (org.fossify.gallery.faces.QrIndexer.isRunning) {
                org.fossify.gallery.faces.QrIndexer.stop()
                updateQrSummary()
            } else {
                org.fossify.gallery.services.IndexingService.start(this, org.fossify.gallery.services.IndexingService.TASK_QR)
                binding.settingsQrSummary.text = getString(R.string.indexing_started_bg)
            }
        }
    }

    private fun updateQrSummary() {
        ensureBackgroundThread {
            val dao = org.fossify.gallery.faces.QrDatabase.getInstance(this).QrDao()
            val indexed = try { dao.count() } catch (e: Exception) { 0 }
            val withContent = try { dao.countWithContent() } catch (e: Exception) { 0 }
            runOnUiThread {
                if (!isDestroyed) {
                    binding.settingsQrSummary.text = when {
                        org.fossify.gallery.faces.QrIndexer.isRunning -> getString(R.string.qr_running)
                        indexed > 0 -> getString(R.string.qr_result, indexed, withContent)
                        else -> getString(R.string.qr_tap_to_start)
                    }
                }
            }
        }
    }

    private fun setupPhashIndexing() {
        updatePhashSummary()
        binding.settingsPhashHolder.setOnClickListener {
            if (org.fossify.gallery.faces.PhashIndexer.isRunning) {
                org.fossify.gallery.faces.PhashIndexer.stop()
                updatePhashSummary()
            } else {
                org.fossify.gallery.services.IndexingService.start(this, org.fossify.gallery.services.IndexingService.TASK_PHASH)
                binding.settingsPhashSummary.text = getString(R.string.indexing_started_bg)
            }
        }
    }

    private fun updatePhashSummary() {
        ensureBackgroundThread {
            val dao = org.fossify.gallery.faces.PhashDatabase.getInstance(this).PhashDao()
            val indexed = try { dao.count() } catch (e: Exception) { 0 }
            runOnUiThread {
                if (!isDestroyed) {
                    binding.settingsPhashSummary.text = when {
                        org.fossify.gallery.faces.PhashIndexer.isRunning -> getString(R.string.phash_running)
                        indexed > 0 -> getString(R.string.phash_result, indexed)
                        else -> getString(R.string.phash_tap_to_start)
                    }
                }
            }
        }
    }

    // Prehľad spracovania knižnice: jeden vizuálny ukazovateľ 0–100 % za všetky funkcie
    // + ťuk = dokonči zvyšok (spustí všetko naraz), podržanie = detailný rozpis.
    private val overviewPoll = object : Runnable {
        override fun run() {
            if (isDestroyed || isFinishing) return
            refreshIndexOverview()
            pollFaceV2Summary()
            // server sa mohol sám zastaviť (zámok po zlých PIN-och) -> text „Beží“ nenechať zastaraný
            updatePcServerSummary()
            binding.settingsIndexOverviewSummary.postDelayed(this, 1500)
        }
    }

    // Ktorá zo štyroch stránok sa otvorí po spustení appky (predvolene Priečinky = ako doteraz).
    private fun setupStartPage() {
        updateStartPageSummary()
        binding.settingsStartPageHolder.setOnClickListener {
            val prefs = getSharedPreferences("galeria_faces", android.content.Context.MODE_PRIVATE)
            val cur = prefs.getInt("start_page", 1).coerceIn(0, 3)
            // Fossify vzor namiesto surového AlertDialog.Builder — dialóg sa prefarbí podľa témy
            val items = arrayListOf(
                RadioItem(0, getString(R.string.nav_home)),
                RadioItem(1, getString(R.string.nav_folders)),
                RadioItem(2, getString(R.string.nav_recent)),
                RadioItem(3, getString(R.string.nav_explore)),
            )
            RadioGroupDialog(this, items, cur, R.string.start_page_title) {
                prefs.edit().putInt("start_page", it as Int).apply()
                updateStartPageSummary()
            }
        }
    }

    private fun updateStartPageSummary() {
        if (isDestroyed) return
        val cur = getSharedPreferences("galeria_faces", android.content.Context.MODE_PRIVATE)
            .getInt("start_page", 1)
        binding.settingsStartPageSummary.text = getString(
            when (cur) {
                0 -> R.string.nav_home
                2 -> R.string.nav_recent
                3 -> R.string.nav_explore
                else -> R.string.nav_folders
            }
        )
    }

    private fun setupIndexOverview() {
        refreshIndexOverview()
        binding.settingsIndexOverviewHolder.setOnClickListener {
            if (overviewClipModelOnly) {
                // všetko spracované, chýba len model hľadania predmetov: stiahni ho rovnakou cestou ako Domov —
                // „spracovať všetko" by ho pri ľahkom profile nestiahlo (CLIP v ňom nebeží)
                SearchScreen.downloadClip(this)
                binding.settingsIndexOverviewSummary.postDelayed({ refreshIndexOverview() }, 1200)
                return@setOnClickListener
            }
            val begin = {
                org.fossify.gallery.services.IndexingService.start(
                    this, org.fossify.gallery.services.IndexingService.TASK_ALL, allowMetered = true,
                )
                binding.settingsIndexOverviewSummary.text = getString(R.string.indexing_started_bg)
                binding.settingsIndexOverviewSummary.postDelayed({ refreshIndexOverview() }, 1200)
            }
            if (org.fossify.gallery.clip.ClipModels.bothPresent(this)) {
                begin()
            } else {
                // ťuk stiahne aj CLIP model — na mobilných dátach až po potvrdení s veľkosťou
                confirmClipDownloadOnMetered(getString(R.string.a3_clip_size_main)) { begin() }
            }
        }
        binding.settingsIndexOverviewHolder.setOnLongClickListener {
            showIndexDetail()
            true
        }
    }

    private fun refreshIndexOverview() {
        // obnova beží každých 1,5 s — ak predchádzajúca ešte nedobehla (veľká knižnica), nezakladaj ďalšie vlákno
        if (!overviewRefreshing.compareAndSet(false, true)) return
        ensureBackgroundThread {
            try {
                // počet fotiek sa pýta MediaStore (drahé) — stačí ho zistiť raz za 30 s
                val now = System.currentTimeMillis()
                if (now - cachedPhotoCountAt > 30_000L) {
                    cachedPhotoCount = org.fossify.gallery.helpers.IndexStatus.photoCount(this)
                    cachedPhotoCountAt = now
                }
                val total = cachedPhotoCount
                val items = org.fossify.gallery.helpers.IndexStatus.all(this, total)
                val pct = org.fossify.gallery.helpers.IndexStatus.overallPercent(items)
                val running = items.any { it.running }
                val clipModelMissing = items.any { it.modelMissing }
                // chyba vydrží aj reštart appky (prefs) — nezmizne skôr, než ju používateľ uvidí
                val err = org.fossify.gallery.services.IndexingService.lastErrorPersisted(this)
                val paused = org.fossify.gallery.services.IndexingService.pausedByLimit(this)
                runOnUiThread {
                    if (isDestroyed) return@runOnUiThread
                    binding.settingsIndexOverviewBar.setProgressCompat(pct, true)
                    val live = org.fossify.gallery.services.IndexingService.liveProgress
                    overviewClipModelOnly =
                        live.isEmpty() && overviewDoneWithoutClip(paused, err, running, pct, clipModelMissing)
                    binding.settingsIndexOverviewSummary.text = when {
                        live.isNotEmpty() -> live
                        // denný limit Androidu nie je chyba — pokojný stav, pokračuje sa po otvorení appky
                        paused -> getString(R.string.c1_indexing_timeout)
                        err != null -> getString(R.string.index_overview_error, err)
                        running -> getString(R.string.index_overview_running, pct)
                        // bez CLIP modelu nikdy nepovedať „Hotovo" — rovnaký text ako Domov, ťuk model stiahne
                        pct >= 100 && clipModelMissing -> getString(R.string.hladanie_home_clip_missing)
                        pct >= 100 -> getString(R.string.index_overview_done)
                        else -> getString(R.string.index_overview_summary, pct)
                    }
                }
            } finally {
                overviewRefreshing.set(false)
            }
        }
    }

    // prehľad hovorí „spracované, chýba model" (rovnaké poradie podmienok ako text v refreshIndexOverview)
    private fun overviewDoneWithoutClip(
        paused: Boolean,
        err: String?,
        running: Boolean,
        pct: Int,
        clipMissing: Boolean,
    ) = !paused && err == null && !running && pct >= 100 && clipMissing

    private fun showIndexDetail() {
        ensureBackgroundThread {
            val total = org.fossify.gallery.helpers.IndexStatus.photoCount(this)
            val items = org.fossify.gallery.helpers.IndexStatus.all(this, total)
            val detail = items.joinToString("\n") {
                val line = getString(R.string.index_detail_line, getString(it.titleRes), it.percent, it.done, it.total)
                if (it.modelMissing) line + getString(R.string.a3_index_detail_model_missing) else line
            }
            runOnUiThread {
                if (isDestroyed || isFinishing) return@runOnUiThread
                val pad = (resources.displayMetrics.density * 20).toInt()
                val tv = TextView(this).apply {
                    text = detail
                    setTextColor(getProperTextColor())
                    setPadding(pad, pad, pad, 0)
                }
                getAlertDialogBuilder()
                    .setPositiveButton(org.fossify.commons.R.string.ok, null)
                    .apply {
                        setupDialogStuff(tv, this, R.string.index_detail_title)
                    }
            }
        }
    }

    // Sťahovanie CLIP modelu na mobilných dátach až po potvrdení s uvedením objemu dát;
    // na WiFi (nemeranej sieti) sa akcia spustí rovno bez otázok.
    private fun confirmClipDownloadOnMetered(sizeText: String, action: () -> Unit) {
        if (!org.fossify.gallery.clip.ClipModels.isMeteredNetwork(this)) {
            action()
            return
        }
        val pad = (resources.displayMetrics.density * 20).toInt()
        val tv = TextView(this).apply {
            text = getString(R.string.a3_clip_metered_text, sizeText)
            setTextColor(getProperTextColor())
            setPadding(pad, pad, pad, 0)
        }
        getAlertDialogBuilder()
            .setPositiveButton(R.string.a3_clip_metered_download) { _, _ -> action() }
            .setNegativeButton(org.fossify.commons.R.string.cancel, null)
            .apply {
                setupDialogStuff(tv, this, R.string.a3_clip_metered_title)
            }
    }

    // Menej preplnené Nastavenia: jednotlivé funkcie (tváre, OCR, QR, duplikáty, CLIP…) sú
    // predvolene SKRYTÉ pod „Pokročilé nástroje" — bežne stačí „Spracovanie knižnice" (ťuk spustí všetko).
    private fun advancedHolders(): List<android.view.View> = listOf(
        binding.settingsFaceIndexingHolder,
        binding.settingsFaceAutoHolder,
        binding.settingsFaceAccuracyHolder,
        binding.settingsPicasaImportHolder,
        binding.settingsReembedHolder,
        binding.settingsOcrHolder,
        binding.settingsAutoOcrHolder,
        binding.settingsQrHolder,
        binding.settingsPhashHolder,
        binding.settingsClipHolder,
        binding.settingsClipMlHolder,
    )

    private fun setupAdvancedToggle() {
        val prefs = getSharedPreferences("galeria_faces", android.content.Context.MODE_PRIVATE)
        applyAdvancedVisibility(prefs.getBoolean("adv_tools_open", false))
        binding.settingsAdvToggleHolder.setOnClickListener {
            val now = !prefs.getBoolean("adv_tools_open", false)
            prefs.edit().putBoolean("adv_tools_open", now).apply()
            applyAdvancedVisibility(now)
            // ak je práve zapnuté hľadanie, o viditeľnosti riadkov rozhoduje ono
            reapplySettingsFilter()
        }
    }

    private fun applyAdvancedVisibility(open: Boolean) {
        advancedHolders().forEach { it.beVisibleIf(open) }
        binding.settingsAdvToggleSummary.text = getString(if (open) R.string.adv_tools_hide else R.string.adv_tools_show)
    }

    private fun setupChangelog() {
        binding.settingsChangelogHolder.setOnClickListener {
            startActivity(android.content.Intent(this, ChangelogActivity::class.java))
        }
    }

    private fun setupPerfMode() {
        updatePerfSummary()
        binding.settingsPerfHolder.setOnClickListener {
            val next = (org.fossify.gallery.helpers.IndexPerf.mode(this) + 1) % 3
            org.fossify.gallery.helpers.IndexPerf.setMode(this, next)
            updatePerfSummary()
        }
    }

    private fun updatePerfSummary() {
        binding.settingsPerfSummary.text = getString(
            when (org.fossify.gallery.helpers.IndexPerf.mode(this)) {
                org.fossify.gallery.helpers.IndexPerf.MAX -> R.string.perf_max
                org.fossify.gallery.helpers.IndexPerf.CHARGER -> R.string.perf_charger
                else -> R.string.perf_limited
            }
        )
    }

    private fun setupClip() {
        updateClipSummary()
        binding.settingsClipHolder.setOnClickListener {
            if (org.fossify.gallery.clip.ClipIndexer.isRunning) {
                org.fossify.gallery.clip.ClipIndexer.stop()
                updateClipSummary()
            } else {
                val begin = {
                    org.fossify.gallery.services.IndexingService.start(this, org.fossify.gallery.services.IndexingService.TASK_CLIP)
                    binding.settingsClipSummary.text = getString(R.string.indexing_started_bg)
                }
                if (org.fossify.gallery.clip.ClipModels.bothPresent(this)) {
                    begin()
                } else {
                    // prvé spustenie stiahne model — na mobilných dátach až po potvrdení
                    confirmClipDownloadOnMetered(getString(R.string.a3_clip_size_main)) { begin() }
                }
            }
        }
    }

    private fun updateClipSummary() {
        ensureBackgroundThread {
            val indexed = try {
                org.fossify.gallery.clip.ClipDatabase.getInstance(this).ClipDao().count()
            } catch (e: Exception) {
                0
            }
            val present = org.fossify.gallery.clip.ClipModels.bothPresent(this)
            runOnUiThread {
                if (!isDestroyed) {
                    // bez modelu nikdy „Spracované fotky: N" — hľadanie by nič nenašlo (IndexStatus.clipRow)
                    val running = org.fossify.gallery.clip.ClipIndexer.isRunning
                    binding.settingsClipSummary.text = when (IndexStatus.clipRow(running, present, indexed)) {
                        IndexStatus.ClipRow.RUNNING -> getString(R.string.clip_running)
                        IndexStatus.ClipRow.MODEL_MISSING -> getString(R.string.clip_tap_download)
                        IndexStatus.ClipRow.INDEXED -> getString(R.string.clip_result, indexed)
                        IndexStatus.ClipRow.NOT_INDEXED -> getString(R.string.clip_tap_index)
                    }
                }
            }
        }
    }

    private fun setupClipMl() {
        updateClipMlSummary()
        binding.settingsClipMlHolder.setOnClickListener {
            val prefs = getSharedPreferences("galeria_faces", android.content.Context.MODE_PRIVATE)
            when {
                org.fossify.gallery.clip.ClipMlModels.isRunning -> {
                    org.fossify.gallery.clip.ClipMlModels.stop()
                    updateClipMlSummary()
                }
                !org.fossify.gallery.clip.ClipMlModels.present(this) -> {
                    // stiahnuť model a rovno zapnúť (aktivuje sa po dokončení sťahovania);
                    // na mobilných dátach až po potvrdení (~540 MB)
                    confirmClipDownloadOnMetered(getString(R.string.a3_clip_size_ml)) {
                        prefs.edit().putBoolean("clip_ml", true).apply()
                        org.fossify.gallery.services.IndexingService.start(this, org.fossify.gallery.services.IndexingService.TASK_CLIP_ML)
                        binding.settingsClipMlSummary.text = getString(R.string.clip_ml_downloading)
                    }
                }
                else -> {
                    val now = !prefs.getBoolean("clip_ml", true) // predvolene zapnutý ako v ClipSearch
                    prefs.edit().putBoolean("clip_ml", now).apply()
                    if (!now) org.fossify.gallery.clip.ClipSearch.releaseMl()
                    updateClipMlSummary()
                }
            }
        }
    }

    private fun updateClipMlSummary() {
        ensureBackgroundThread {
            val present = org.fossify.gallery.clip.ClipMlModels.present(this)
            // predvolene zapnutý ako v ClipSearch (stiahnutý model sa používa, kým ho používateľ nevypne)
            val on = getSharedPreferences("galeria_faces", android.content.Context.MODE_PRIVATE)
                .getBoolean("clip_ml", true)
            runOnUiThread {
                if (!isDestroyed) {
                    binding.settingsClipMlSummary.text = when {
                        org.fossify.gallery.clip.ClipMlModels.isRunning -> getString(R.string.clip_ml_downloading)
                        present && on -> getString(R.string.clip_ml_on)
                        present && !on -> getString(R.string.clip_ml_off)
                        else -> getString(R.string.clip_ml_download_hint)
                    }
                }
            }
        }
    }

    private fun setupPcServer() {
        updatePcServerSummary()
        binding.settingsPcServerHolder.setOnClickListener {
            val sync = org.fossify.gallery.services.HttpSyncService
            if (sync.isRunning && sync.shareUrl() == null) {
                // beží, ale PC sa nemá ako pripojiť (bez Wi-Fi) -> návod na kábel, zastavenie je v dialógu
                showPcUsbHelp()
            } else if (sync.isRunning) {
                sync.stop(this)
                binding.settingsPcServerSummary.postDelayed({ updatePcServerSummary() }, 400)
            } else {
                sync.start(this)
                // po nabehnutí servera rovno skopíruj hotovú adresu s tokenom do schránky; bez adresy návod na kábel
                binding.settingsPcServerSummary.postDelayed({
                    updatePcServerSummary()
                    if (sync.shareUrl() != null) copyServerLink(silent = false) else if (sync.isRunning) showPcUsbHelp()
                }, 900)
            }
        }
        // podržanie riadku = skopírovať adresu znova (keď server beží)
        binding.settingsPcServerHolder.setOnLongClickListener {
            if (org.fossify.gallery.services.HttpSyncService.isRunning) copyServerLink(silent = false)
            true
        }
        // Fotoaparát pre PC: živý obraz a fotenie z webu (server sa dá spustiť aj z tej obrazovky)
        binding.settingsPcCameraHolder.beVisibleIf(org.fossify.gallery.pccamera.PcCameraSupport.hasCamera(this))
        binding.settingsPcCameraHolder.setOnClickListener { org.fossify.gallery.pccamera.PcCameraActivity.start(this) }
    }

    // server-rychlost: pri aktívnej optimalizácii batérie systém pri zhasnutej obrazovke brzdí CPU aj sieť
    // a Server pre PC je pomalý — krátka pomoc s cestou do nastavení batérie (bez povolenia
    // REQUEST_IGNORE_BATTERY_OPTIMIZATIONS: detail appky, náhradne zoznam optimalizácie batérie)
    private fun setupPcServerBattery() {
        val pm = getSystemService(android.content.Context.POWER_SERVICE) as? android.os.PowerManager
        val restricted = pm != null && !pm.isIgnoringBatteryOptimizations(packageName)
        binding.settingsPcServerBatteryHolder.beVisibleIf(restricted)
        binding.settingsPcServerBatteryHolder.setOnClickListener { openBatterySettings() }
    }

    private fun openBatterySettings() {
        val details = Intent(
            android.provider.Settings.ACTION_APPLICATION_DETAILS_SETTINGS,
            android.net.Uri.fromParts("package", packageName, null),
        )
        val list = Intent(android.provider.Settings.ACTION_IGNORE_BATTERY_OPTIMIZATION_SETTINGS)
        for (intent in listOf(details, list)) {
            try {
                startActivity(intent)
                return
            } catch (ignored: android.content.ActivityNotFoundException) {
            }
        }
        toast(org.fossify.commons.R.string.system_service_disabled, android.widget.Toast.LENGTH_LONG)
    }

    // Rodinné prepojenie (F2): párovanie a prepojené telefóny na samostatnej obrazovke
    private fun setupFamilyPairing() {
        binding.settingsFamilyPairingHolder.setOnClickListener {
            startActivity(Intent(this, org.fossify.gallery.family.PairingActivity::class.java))
        }
        ensureBackgroundThread {
            val names = try {
                org.fossify.gallery.family.FamilyStore(applicationContext).peers().map { it.name }
            } catch (ignored: IllegalStateException) {
                emptyList()
            }
            runOnUiThread {
                if (!isDestroyed) {
                    binding.settingsFamilyPairingSummary.text = if (names.isEmpty()) {
                        getString(R.string.family_settings_none)
                    } else {
                        getString(R.string.family_settings_paired, names.joinToString(", "))
                    }
                }
            }
        }
    }

    // F6: záloha a obnova osôb (súbor .galeria-family cez SAF)
    private val peopleBackupUi by lazy { org.fossify.gallery.family.PeopleBackupUi(this) }

    private val peopleBackupCreator = registerForActivityResult(
        androidx.activity.result.contract.ActivityResultContracts.CreateDocument(
            org.fossify.gallery.family.PeopleBackupFormat.MIME_TYPE,
        ),
    ) { uri: android.net.Uri? ->
        if (uri != null) peopleBackupUi.export(uri)
    }

    private val peopleBackupOpener =
        registerForActivityResult(androidx.activity.result.contract.ActivityResultContracts.OpenDocument()) { uri: android.net.Uri? ->
            if (uri != null) peopleBackupUi.confirmRestore(uri)
        }

    private fun setupPeopleBackup() {
        binding.settingsPeopleBackupHolder.setOnClickListener {
            try {
                peopleBackupCreator.launch(peopleBackupUi.suggestedFileName())
            } catch (ignored: android.content.ActivityNotFoundException) {
                toast(org.fossify.commons.R.string.system_service_disabled, android.widget.Toast.LENGTH_LONG)
            }
        }
        binding.settingsPeopleRestoreHolder.setOnClickListener { pickPeopleBackupFile() }
        // A3: automatická záloha osôb a obnova z nej
        org.fossify.gallery.safety.AutoBackupSettings(this, peopleBackupUi) { pickPeopleBackupFile() }.setup(
            binding.settingsAutoBackupHolder,
            binding.settingsAutoBackupSummary,
            binding.settingsAutoRestoreHolder,
        )
    }

    private fun pickPeopleBackupFile() {
        try {
            peopleBackupOpener.launch(arrayOf("*/*"))
        } catch (ignored: android.content.ActivityNotFoundException) {
            toast(org.fossify.commons.R.string.system_service_disabled, android.widget.Toast.LENGTH_LONG)
        }
    }

    private fun copyServerLink(silent: Boolean) {
        val link = org.fossify.gallery.services.HttpSyncService.shareUrl() ?: return
        try {
            val cm = getSystemService(android.content.Context.CLIPBOARD_SERVICE) as android.content.ClipboardManager
            cm.setPrimaryClip(android.content.ClipData.newPlainText("Galéria+ server", link))
            if (!silent) toast(getString(R.string.pc_server_link_copied, link))
        } catch (ignored: Throwable) {
        }
    }

    // Server bez Wi-Fi: PC sa pripojí USB káblom cez Zdieľanie pripojenia cez USB (žiadny adb ani program navyše).
    // Návod s tlačidlom do nastavení zdieľania; adresa sa po zapnutí ukáže sama (služba ju sleduje) a skopíruje sa.
    private var pcLinkMissing = false
    private var pcLastLink: String? = null

    private fun showPcUsbHelp() {
        val pad = (resources.displayMetrics.density * 20).toInt()
        val tv = TextView(this).apply {
            text = getString(R.string.pc_usb_help_text)
            setTextColor(getProperTextColor())
            setPadding(pad, pad, pad, 0)
        }
        getAlertDialogBuilder()
            .setPositiveButton(R.string.pc_usb_open_tethering) { _, _ -> openTetherSettings() }
            .setNegativeButton(R.string.pc_server_stop) { _, _ ->
                org.fossify.gallery.services.HttpSyncService.stop(this)
                binding.settingsPcServerSummary.postDelayed({ updatePcServerSummary() }, 400)
            }
            .setNeutralButton(org.fossify.commons.R.string.cancel, null)
            .apply {
                setupDialogStuff(tv, this, R.string.pc_usb_help_title)
            }
    }

    // Zdieľanie pripojenia: HyperOS / AOSP obrazovka tetheringu, náhradne Bezdrôtové siete
    private fun openTetherSettings() {
        val intents = listOf(
            Intent().setClassName("com.android.settings", "com.android.settings.Settings\$TetherSettingsActivity"),
            Intent().setClassName("com.android.settings", "com.android.settings.TetherSettings"),
            Intent(android.provider.Settings.ACTION_WIRELESS_SETTINGS),
        )
        for (intent in intents) {
            try {
                startActivity(intent)
                return
            } catch (ignored: android.content.ActivityNotFoundException) {
            } catch (ignored: SecurityException) {
            }
        }
        toast(org.fossify.commons.R.string.system_service_disabled, android.widget.Toast.LENGTH_LONG)
    }

    private fun updatePcServerSummary() {
        if (isDestroyed) return
        val sync = org.fossify.gallery.services.HttpSyncService
        val error = sync.lastError
        if (!sync.isRunning) {
            pcLinkMissing = false
            pcLastLink = null
        }
        binding.settingsPcServerSummary.text = when {
            sync.isRunning -> {
                val link = sync.shareUrl()
                if (link == null) {
                    // bez Wi-Fi a bez zdieľania cez USB: PC sa nemá ako pripojiť -> ťuk otvorí návod
                    pcLinkMissing = true
                    getString(R.string.porovnavac_server_len_kabel_beziaci)
                } else {
                    // adresa sa práve objavila alebo zmenila (zapnuté zdieľanie cez USB má prednosť pred Wi-Fi)
                    // -> rovno skopírovať tú najlepšiu
                    if (pcLinkMissing || (pcLastLink != null && pcLastLink != link)) copyServerLink(silent = false)
                    pcLinkMissing = false
                    pcLastLink = link
                    getString(R.string.pc_server_running_at, sync.linksText(this))
                }
            }
            // server sa naposledy nespustil (obsadený port, bez WiFi…) — dôvod nechať viditeľný
            error != null -> getString(R.string.a3_pc_server_error_summary, error)
            else -> getString(R.string.pc_server_tap_to_start)
        }
    }

    private fun setupAutoIndex() {
        updateAutoIndexSummary()
        binding.settingsAutoIndexHolder.setOnClickListener {
            val prefs = getSharedPreferences("galeria_faces", android.content.Context.MODE_PRIVATE)
            val now = !prefs.getBoolean("auto_index", true)
            prefs.edit().putBoolean("auto_index", now).apply()
            updateAutoIndexSummary()
            // vypnutie zastaví bežiaci automatický beh (ručne spustené úlohy bežia ďalej); zapnutie ho
            // rozbehne hneď, aj keď už v tomto procese raz bežal
            if (now) {
                org.fossify.gallery.services.IndexingService.startAutoNow(this)
            } else {
                org.fossify.gallery.helpers.AutoIndexSwitch.notifyOff()
            }
        }
    }

    private fun updateAutoIndexSummary() {
        val on = getSharedPreferences("galeria_faces", android.content.Context.MODE_PRIVATE).getBoolean("auto_index", true)
        binding.settingsAutoIndexSummary.text = getString(if (on) R.string.auto_index_on else R.string.auto_index_off)
    }

    // F5: profil spracovania knižnice — ťuk prepína Plný ↔ Ľahký
    private fun setupProcessingProfile() {
        updateProcessingProfileSummary()
        binding.settingsProcessingProfileHolder.setOnClickListener {
            config.processingProfile = if (config.processingProfile == ProcessingPolicy.PROFILE_LIGHT) {
                ProcessingPolicy.PROFILE_FULL
            } else {
                ProcessingPolicy.PROFILE_LIGHT
            }
            updateProcessingProfileSummary()
            updateNewPhotosFirstSummary()
        }
    }

    private fun updateProcessingProfileSummary() {
        val light = ProcessingPolicy.profileOf(config.processingProfile) == ProcessingPolicy.Profile.LIGHT
        binding.settingsProcessingProfileSummary.text =
            getString(if (light) R.string.f5_profile_light else R.string.f5_profile_full)
    }

    // F5: „Nové fotky hneď, zvyšok pri nabíjaní“ (predvolene vypnuté)
    private fun setupNewPhotosFirst() {
        updateNewPhotosFirstSummary()
        binding.settingsNewFirstHolder.setOnClickListener {
            config.processNewPhotosFirst = !config.processNewPhotosFirst
            updateNewPhotosFirstSummary()
        }
    }

    private fun updateNewPhotosFirstSummary() {
        val light = ProcessingPolicy.profileOf(config.processingProfile) == ProcessingPolicy.Profile.LIGHT
        binding.settingsNewFirstSummary.text = when {
            light -> getString(R.string.f5_new_first_light)
            config.processNewPhotosFirst -> getString(
                R.string.f5_new_first_on, ProcessingPolicy.SMALL_BATCH_MAX, ProcessingPolicy.LOW_BATTERY_PCT,
            )

            else -> getString(R.string.f5_new_first_off)
        }
    }

    private fun setupClearCache() {
        ensureBackgroundThread {
            val size = cacheDir.getProperSize(true).formatSize()
            runOnUiThread {
                binding.settingsClearCacheSize.text = size
            }
        }

        binding.settingsClearCacheHolder.setOnClickListener {
            ensureBackgroundThread {
                cacheDir.deleteRecursively()
                runOnUiThread {
                    binding.settingsClearCacheSize.text = cacheDir.getProperSize(true).formatSize()
                }
            }
        }
    }

    private fun setupExportFavorites() {
        binding.settingsExportFavoritesHolder.setOnClickListener {
            if (isQPlus()) {
                ExportFavoritesDialog(this, getExportFavoritesFilename(), true) { path, filename ->
                    Intent(Intent.ACTION_CREATE_DOCUMENT).apply {
                        type = "text/plain"
                        putExtra(Intent.EXTRA_TITLE, filename)
                        addCategory(Intent.CATEGORY_OPENABLE)

                        try {
                            startActivityForResult(this, SELECT_EXPORT_FAVORITES_FILE_INTENT)
                        } catch (e: ActivityNotFoundException) {
                            toast(org.fossify.commons.R.string.system_service_disabled, Toast.LENGTH_LONG)
                        } catch (e: Exception) {
                            showErrorToast(e)
                        }
                    }
                }
            } else {
                handlePermission(PERMISSION_WRITE_STORAGE) {
                    if (it) {
                        ExportFavoritesDialog(this, getExportFavoritesFilename(), false) { path, filename ->
                            val file = File(path)
                            getFileOutputStream(file.toFileDirItem(this), true) {
                                exportFavoritesTo(it)
                            }
                        }
                    }
                }
            }
        }
    }

    private fun exportFavoritesTo(outputStream: OutputStream?) {
        if (outputStream == null) {
            toast(org.fossify.commons.R.string.unknown_error_occurred)
            return
        }

        ensureBackgroundThread {
            val favoritePaths = favoritesDB.getValidFavoritePaths()
            if (favoritePaths.isNotEmpty()) {
                outputStream.bufferedWriter().use { out ->
                    favoritePaths.forEach { path ->
                        out.writeLn(path)
                    }
                }

                toast(org.fossify.commons.R.string.exporting_successful)
            } else {
                toast(org.fossify.commons.R.string.no_items_found)
            }
        }
    }

    private fun getExportFavoritesFilename(): String {
        val appName = baseConfig.appId.removeSuffix(".debug").removeSuffix(".pro").removePrefix("org.fossify.")
        return "$appName-favorites_${getCurrentFormattedDateTime()}"
    }

    private fun setupImportFavorites() {
        binding.settingsImportFavoritesHolder.setOnClickListener {
            if (isQPlus()) {
                Intent(Intent.ACTION_GET_CONTENT).apply {
                    addCategory(Intent.CATEGORY_OPENABLE)
                    type = "text/plain"
                    startActivityForResult(this, SELECT_IMPORT_FAVORITES_FILE_INTENT)
                }
            } else {
                handlePermission(PERMISSION_READ_STORAGE) {
                    if (it) {
                        FilePickerDialog(this) {
                            ensureBackgroundThread {
                                importFavorites(File(it).inputStream())
                            }
                        }
                    }
                }
            }
        }
    }

    private fun importFavorites(inputStream: InputStream?) {
        if (inputStream == null) {
            toast(org.fossify.commons.R.string.unknown_error_occurred)
            return
        }

        ensureBackgroundThread {
            var importedItems = 0
            inputStream.bufferedReader().use {
                while (true) {
                    try {
                        val line = it.readLine() ?: break
                        if (getDoesFilePathExist(line)) {
                            val favorite = getFavoriteFromPath(line)
                            favoritesDB.insert(favorite)
                            importedItems++
                        }
                    } catch (e: Exception) {
                        showErrorToast(e)
                    }
                }
            }

            toast(if (importedItems > 0) org.fossify.commons.R.string.importing_successful else org.fossify.commons.R.string.no_entries_for_importing)
        }
    }

    private fun setupExportSettings() {
        binding.settingsExportHolder.setOnClickListener {
            val configItems = LinkedHashMap<String, Any>().apply {
                put(TEXT_COLOR, config.textColor)
                put(BACKGROUND_COLOR, config.backgroundColor)
                put(PRIMARY_COLOR, config.primaryColor)
                put(ACCENT_COLOR, config.accentColor)
                put(APP_ICON_COLOR, config.appIconColor)
                put(USE_ENGLISH, config.useEnglish)
                put(WAS_USE_ENGLISH_TOGGLED, config.wasUseEnglishToggled)
                put(WIDGET_BG_COLOR, config.widgetBgColor)
                put(WIDGET_TEXT_COLOR, config.widgetTextColor)
                put(DATE_FORMAT, config.dateFormat)
                put(USE_24_HOUR_FORMAT, config.use24HourFormat)
                put(INCLUDED_FOLDERS, TextUtils.join(",", config.includedFolders))
                put(EXCLUDED_FOLDERS, TextUtils.join(",", config.excludedFolders))
                put(SHOW_HIDDEN_MEDIA, config.showHiddenMedia)
                put(FILE_LOADING_PRIORITY, config.fileLoadingPriority)
                put(AUTOPLAY_VIDEOS, config.autoplayVideos)
                put(REMEMBER_LAST_VIDEO_POSITION, config.rememberLastVideoPosition)
                put(LOOP_VIDEOS, config.loopVideos)
                put(GESTURE_VIDEO_PLAYER, config.gestureVideoPlayer)
                put(VIDEO_PLAYER_TYPE, config.videoPlayerType)
                put(ALLOW_VIDEO_GESTURES, config.allowVideoGestures)
                put(ANIMATE_GIFS, config.animateGifs)
                put(CROP_THUMBNAILS, config.cropThumbnails)
                put(SHOW_THUMBNAIL_VIDEO_DURATION, config.showThumbnailVideoDuration)
                put(SHOW_THUMBNAIL_FILE_TYPES, config.showThumbnailFileTypes)
                put(MARK_FAVORITE_ITEMS, config.markFavoriteItems)
                put(SCROLL_HORIZONTALLY, config.scrollHorizontally)
                put(ENABLE_PULL_TO_REFRESH, config.enablePullToRefresh)
                put(MAX_BRIGHTNESS, config.maxBrightness)
                put(ULTRA_HDR_RENDERING, config.ultraHdrRendering)
                put(BLACK_BACKGROUND, config.blackBackground)
                put(HIDE_SYSTEM_UI, config.hideSystemUI)
                put(ALLOW_INSTANT_CHANGE, config.allowInstantChange)
                put(KEEP_SCREEN_ON, config.keepScreenOn)
                put(ALLOW_PHOTO_GESTURES, config.allowPhotoGestures)
                put(ALLOW_DOWN_GESTURE, config.allowDownGesture)
                put(ALLOW_ROTATING_WITH_GESTURES, config.allowRotatingWithGestures)
                put(SHOW_NOTCH, config.showNotch)
                put(SCREEN_ROTATION, config.screenRotation)
                put(ALLOW_ZOOMING_IMAGES, config.allowZoomingImages)
                put(SHOW_HIGHEST_QUALITY, config.showHighestQuality)
                put(ALLOW_ONE_TO_ONE_ZOOM, config.allowOneToOneZoom)
                put(SHOW_EXTENDED_DETAILS, config.showExtendedDetails)
                put(HIDE_EXTENDED_DETAILS, config.hideExtendedDetails)
                put(EXTENDED_DETAILS, config.extendedDetails)
                put(DELETE_EMPTY_FOLDERS, config.deleteEmptyFolders)
                put(KEEP_LAST_MODIFIED, config.keepLastModified)
                put(SKIP_DELETE_CONFIRMATION, config.skipDeleteConfirmation)
                put(BOTTOM_ACTIONS, config.bottomActions)
                put(VISIBLE_BOTTOM_ACTIONS, config.visibleBottomActions)
                put(USE_RECYCLE_BIN, config.useRecycleBin)
                put(SHOW_RECYCLE_BIN_AT_FOLDERS, config.showRecycleBinAtFolders)
                put(SHOW_RECYCLE_BIN_LAST, config.showRecycleBinLast)
                put(SORT_ORDER, config.sorting)
                put(DIRECTORY_SORT_ORDER, config.directorySorting)
                put(GROUP_BY, config.groupBy)
                put(GROUP_DIRECT_SUBFOLDERS, config.groupDirectSubfolders)
                put(PINNED_FOLDERS, TextUtils.join(",", config.pinnedFolders))
                put(DISPLAY_FILE_NAMES, config.displayFileNames)
                put(FILTER_MEDIA, config.filterMedia)
                put(DIR_COLUMN_CNT, config.dirColumnCnt)
                put(MEDIA_COLUMN_CNT, config.mediaColumnCnt)
                put(SHOW_ALL, config.showAll)
                put(SHOW_WIDGET_FOLDER_NAME, config.showWidgetFolderName)
                put(VIEW_TYPE_FILES, config.viewTypeFiles)
                put(VIEW_TYPE_FOLDERS, config.viewTypeFolders)
                put(SLIDESHOW_INTERVAL, config.slideshowInterval)
                put(SLIDESHOW_INCLUDE_VIDEOS, config.slideshowIncludeVideos)
                put(SLIDESHOW_INCLUDE_GIFS, config.slideshowIncludeGIFs)
                put(SLIDESHOW_RANDOM_ORDER, config.slideshowRandomOrder)
                put(SLIDESHOW_MOVE_BACKWARDS, config.slideshowMoveBackwards)
                put(SLIDESHOW_LOOP, config.loopSlideshow)
                put(LAST_EDITOR_CROP_ASPECT_RATIO, config.lastEditorCropAspectRatio)
                put(LAST_EDITOR_CROP_OTHER_ASPECT_RATIO_X, config.lastEditorCropOtherAspectRatioX)
                put(LAST_EDITOR_CROP_OTHER_ASPECT_RATIO_Y, config.lastEditorCropOtherAspectRatioY)
                put(LAST_CONFLICT_RESOLUTION, config.lastConflictResolution)
                put(LAST_CONFLICT_APPLY_TO_ALL, config.lastConflictApplyToAll)
                put(EDITOR_BRUSH_COLOR, config.editorBrushColor)
                put(EDITOR_BRUSH_HARDNESS, config.editorBrushHardness)
                put(EDITOR_BRUSH_SIZE, config.editorBrushSize)
                put(ALBUM_COVERS, config.albumCovers)
                put(FOLDER_THUMBNAIL_STYLE, config.folderStyle)
                put(FOLDER_MEDIA_COUNT, config.showFolderMediaCount)
                put(LIMIT_FOLDER_TITLE, config.limitFolderTitle)
                put(THUMBNAIL_SPACING, config.thumbnailSpacing)
                put(FILE_ROUNDED_CORNERS, config.fileRoundedCorners)
                put(SEARCH_ALL_FILES_BY_DEFAULT, config.searchAllFilesByDefault)
            }

            exportSettings(configItems)
        }
    }

    private fun setupImportSettings() {
        binding.settingsImportHolder.setOnClickListener {
            if (isQPlus()) {
                Intent(Intent.ACTION_GET_CONTENT).apply {
                    addCategory(Intent.CATEGORY_OPENABLE)
                    type = "text/plain"
                    startActivityForResult(this, PICK_IMPORT_SOURCE_INTENT)
                }
            } else {
                handlePermission(PERMISSION_READ_STORAGE) {
                    if (it) {
                        FilePickerDialog(this) {
                            ensureBackgroundThread {
                                parseFile(File(it).inputStream())
                            }
                        }
                    }
                }
            }
        }
    }

    private fun parseFile(inputStream: InputStream?) {
        if (inputStream == null) {
            toast(org.fossify.commons.R.string.unknown_error_occurred)
            return
        }

        var importedItems = 0
        val configValues = LinkedHashMap<String, Any>()
        inputStream.bufferedReader().use {
            while (true) {
                try {
                    val line = it.readLine() ?: break
                    val split = line.split("=".toRegex(), 2)
                    if (split.size == 2) {
                        configValues[split[0]] = split[1]
                    }
                    importedItems++
                } catch (e: Exception) {
                    showErrorToast(e)
                }
            }
        }

        for ((key, value) in configValues) {
            when (key) {
                TEXT_COLOR -> config.textColor = value.toInt()
                BACKGROUND_COLOR -> config.backgroundColor = value.toInt()
                PRIMARY_COLOR -> config.primaryColor = value.toInt()
                ACCENT_COLOR -> config.accentColor = value.toInt()
                APP_ICON_COLOR -> {
                    if (getAppIconColors().contains(value.toInt())) {
                        config.appIconColor = value.toInt()
                        checkAppIconColor()
                    }
                }

                USE_ENGLISH -> config.useEnglish = value.toBoolean()
                WAS_USE_ENGLISH_TOGGLED -> config.wasUseEnglishToggled = value.toBoolean()
                WIDGET_BG_COLOR -> config.widgetBgColor = value.toInt()
                WIDGET_TEXT_COLOR -> config.widgetTextColor = value.toInt()
                DATE_FORMAT -> config.dateFormat = value.toString()
                USE_24_HOUR_FORMAT -> config.use24HourFormat = value.toBoolean()
                INCLUDED_FOLDERS -> config.addIncludedFolders(value.toStringSet())
                EXCLUDED_FOLDERS -> config.addExcludedFolders(value.toStringSet())
                SHOW_HIDDEN_MEDIA -> config.showHiddenMedia = value.toBoolean()
                FILE_LOADING_PRIORITY -> config.fileLoadingPriority = value.toInt()
                AUTOPLAY_VIDEOS -> config.autoplayVideos = value.toBoolean()
                REMEMBER_LAST_VIDEO_POSITION -> config.rememberLastVideoPosition = value.toBoolean()
                LOOP_VIDEOS -> config.loopVideos = value.toBoolean()
                GESTURE_VIDEO_PLAYER -> config.gestureVideoPlayer = value.toBoolean()
                VIDEO_PLAYER_TYPE -> config.videoPlayerType = value.toInt()
                ALLOW_VIDEO_GESTURES -> config.allowVideoGestures = value.toBoolean()
                ANIMATE_GIFS -> config.animateGifs = value.toBoolean()
                CROP_THUMBNAILS -> config.cropThumbnails = value.toBoolean()
                SHOW_THUMBNAIL_VIDEO_DURATION -> config.showThumbnailVideoDuration = value.toBoolean()
                SHOW_THUMBNAIL_FILE_TYPES -> config.showThumbnailFileTypes = value.toBoolean()
                MARK_FAVORITE_ITEMS -> config.markFavoriteItems = value.toBoolean()
                SCROLL_HORIZONTALLY -> config.scrollHorizontally = value.toBoolean()
                ENABLE_PULL_TO_REFRESH -> config.enablePullToRefresh = value.toBoolean()
                MAX_BRIGHTNESS -> config.maxBrightness = value.toBoolean()
                ULTRA_HDR_RENDERING -> config.ultraHdrRendering = value.toBoolean()
                BLACK_BACKGROUND -> config.blackBackground = value.toBoolean()
                HIDE_SYSTEM_UI -> config.hideSystemUI = value.toBoolean()
                ALLOW_INSTANT_CHANGE -> config.allowInstantChange = value.toBoolean()
                KEEP_SCREEN_ON -> config.keepScreenOn = value.toBoolean()
                ALLOW_PHOTO_GESTURES -> config.allowPhotoGestures = value.toBoolean()
                ALLOW_DOWN_GESTURE -> config.allowDownGesture = value.toBoolean()
                ALLOW_ROTATING_WITH_GESTURES -> config.allowRotatingWithGestures = value.toBoolean()
                SHOW_NOTCH -> config.showNotch = value.toBoolean()
                SCREEN_ROTATION -> config.screenRotation = value.toInt()
                ALLOW_ZOOMING_IMAGES -> config.allowZoomingImages = value.toBoolean()
                SHOW_HIGHEST_QUALITY -> config.showHighestQuality = value.toBoolean()
                ALLOW_ONE_TO_ONE_ZOOM -> config.allowOneToOneZoom = value.toBoolean()
                SHOW_EXTENDED_DETAILS -> config.showExtendedDetails = value.toBoolean()
                HIDE_EXTENDED_DETAILS -> config.hideExtendedDetails = value.toBoolean()
                EXTENDED_DETAILS -> config.extendedDetails = value.toInt()
                DELETE_EMPTY_FOLDERS -> config.deleteEmptyFolders = value.toBoolean()
                KEEP_LAST_MODIFIED -> config.keepLastModified = value.toBoolean()
                SKIP_DELETE_CONFIRMATION -> config.skipDeleteConfirmation = value.toBoolean()
                BOTTOM_ACTIONS -> config.bottomActions = value.toBoolean()
                VISIBLE_BOTTOM_ACTIONS -> config.visibleBottomActions = value.toInt()
                USE_RECYCLE_BIN -> config.useRecycleBin = value.toBoolean()
                SHOW_RECYCLE_BIN_AT_FOLDERS -> config.showRecycleBinAtFolders = value.toBoolean()
                SHOW_RECYCLE_BIN_LAST -> config.showRecycleBinLast = value.toBoolean()
                SORT_ORDER -> config.sorting = value.toInt()
                DIRECTORY_SORT_ORDER -> config.directorySorting = value.toInt()
                GROUP_BY -> config.groupBy = value.toInt()
                GROUP_DIRECT_SUBFOLDERS -> config.groupDirectSubfolders = value.toBoolean()
                PINNED_FOLDERS -> config.addPinnedFolders(value.toStringSet())
                DISPLAY_FILE_NAMES -> config.displayFileNames = value.toBoolean()
                FILTER_MEDIA -> config.filterMedia = value.toInt()
                DIR_COLUMN_CNT -> config.dirColumnCnt = value.toInt()
                MEDIA_COLUMN_CNT -> config.mediaColumnCnt = value.toInt()
                SHOW_ALL -> config.showAll = value.toBoolean()
                SHOW_WIDGET_FOLDER_NAME -> config.showWidgetFolderName = value.toBoolean()
                VIEW_TYPE_FILES -> config.viewTypeFiles = value.toInt()
                VIEW_TYPE_FOLDERS -> config.viewTypeFolders = value.toInt()
                SLIDESHOW_INTERVAL -> config.slideshowInterval = value.toInt()
                SLIDESHOW_INCLUDE_VIDEOS -> config.slideshowIncludeVideos = value.toBoolean()
                SLIDESHOW_INCLUDE_GIFS -> config.slideshowIncludeGIFs = value.toBoolean()
                SLIDESHOW_RANDOM_ORDER -> config.slideshowRandomOrder = value.toBoolean()
                SLIDESHOW_MOVE_BACKWARDS -> config.slideshowMoveBackwards = value.toBoolean()
                SLIDESHOW_LOOP -> config.loopSlideshow = value.toBoolean()
                LAST_EDITOR_CROP_ASPECT_RATIO -> config.lastEditorCropAspectRatio = value.toInt()
                LAST_EDITOR_CROP_OTHER_ASPECT_RATIO_X -> config.lastEditorCropOtherAspectRatioX = value.toString().toFloat()
                LAST_EDITOR_CROP_OTHER_ASPECT_RATIO_Y -> config.lastEditorCropOtherAspectRatioY = value.toString().toFloat()
                LAST_CONFLICT_RESOLUTION -> config.lastConflictResolution = value.toInt()
                LAST_CONFLICT_APPLY_TO_ALL -> config.lastConflictApplyToAll = value.toBoolean()
                EDITOR_BRUSH_COLOR -> config.editorBrushColor = value.toInt()
                EDITOR_BRUSH_HARDNESS -> config.editorBrushHardness = value.toString().toFloat()
                EDITOR_BRUSH_SIZE -> config.editorBrushSize = value.toString().toFloat()
                FOLDER_THUMBNAIL_STYLE -> config.folderStyle = value.toInt()
                FOLDER_MEDIA_COUNT -> config.showFolderMediaCount = value.toInt()
                LIMIT_FOLDER_TITLE -> config.limitFolderTitle = value.toBoolean()
                THUMBNAIL_SPACING -> config.thumbnailSpacing = value.toInt()
                FILE_ROUNDED_CORNERS -> config.fileRoundedCorners = value.toBoolean()
                SEARCH_ALL_FILES_BY_DEFAULT -> config.searchAllFilesByDefault = value.toBoolean()
                ALBUM_COVERS -> {
                    val existingCovers = config.parseAlbumCovers()
                    val existingCoverPaths = existingCovers.map { it.path }.toMutableList() as ArrayList<String>

                    val listType = object : TypeToken<List<AlbumCover>>() {}.type
                    val covers = Gson().fromJson<ArrayList<AlbumCover>>(value.toString(), listType) ?: ArrayList(1)
                    covers.filter { !existingCoverPaths.contains(it.path) && getDoesFilePathExist(it.tmb) }.forEach {
                        existingCovers.add(it)
                    }

                    config.albumCovers = Gson().toJson(existingCovers)
                }
            }
        }

        toast(if (configValues.size > 0) org.fossify.commons.R.string.settings_imported_successfully else org.fossify.commons.R.string.no_entries_for_importing)
        runOnUiThread {
            setupSettingItems()
        }
    }
}
