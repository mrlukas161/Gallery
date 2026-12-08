package org.fossify.gallery.ui

import android.app.Application
import android.content.SharedPreferences
import androidx.test.core.app.ApplicationProvider
import org.fossify.commons.extensions.getSharedPrefs
import org.fossify.gallery.extensions.config
import org.fossify.gallery.helpers.TEMPORARILY_SHOW_EXCLUDED
import org.fossify.gallery.helpers.TEMPORARILY_SHOW_HIDDEN
import org.fossify.gallery.helpers.TEMP_SKIP_DELETE_CONFIRMATION
import org.fossify.gallery.helpers.TEMP_SKIP_RECYCLE_BIN
import org.fossify.gallery.helpers.TemporaryToggles
import org.junit.After
import org.junit.Assert.assertFalse
import org.junit.Assert.assertTrue
import org.junit.Before
import org.junit.Test
import org.junit.runner.RunWith
import org.robolectric.RobolectricTestRunner

// Config: dočasné prepínače len v pamäti procesu (A10) a zaniknuté „Nepýtať sa" / „Vynechať Kôš" (OD-12).
// Stará uložená hodnota true (z verzie 0.68) sa nesmie prejaviť.
@RunWith(RobolectricTestRunner::class)
class ConfigTempFlagsTest {

    private lateinit var app: Application

    // tie isté nastavenia, ktoré číta Config (BaseConfig.prefs)
    private val prefs: SharedPreferences get() = app.getSharedPrefs()

    @Before
    fun setUp() {
        app = ApplicationProvider.getApplicationContext()
        SmokeEnv.setUp(app)
    }

    @After
    fun tearDown() = SmokeEnv.tearDown()

    @Test
    fun tempSkip_vzdyFalse_ajSoStarouUlozenouHodnotou() {
        prefs.edit().putBoolean(TEMP_SKIP_DELETE_CONFIRMATION, true).putBoolean(TEMP_SKIP_RECYCLE_BIN, true).commit()
        assertFalse(app.config.tempSkipDeleteConfirmation)
        assertFalse(app.config.tempSkipRecycleBin)

        prefs.edit().remove(TEMP_SKIP_DELETE_CONFIRMATION).remove(TEMP_SKIP_RECYCLE_BIN).commit()
        app.config.tempSkipDeleteConfirmation = true
        app.config.tempSkipRecycleBin = true
        assertFalse(app.config.tempSkipDeleteConfirmation)
        assertFalse(app.config.tempSkipRecycleBin)
        // setter nič neukladá
        assertFalse(prefs.contains(TEMP_SKIP_DELETE_CONFIRMATION))
        assertFalse(prefs.contains(TEMP_SKIP_RECYCLE_BIN))
    }

    @Test
    fun docasnePrepinace_lenVPamatiProcesu() {
        // stará uložená hodnota true sa už nečíta
        prefs.edit().putBoolean(TEMPORARILY_SHOW_HIDDEN, true).putBoolean(TEMPORARILY_SHOW_EXCLUDED, true).commit()
        assertFalse(app.config.temporarilyShowHidden)
        assertFalse(app.config.temporarilyShowExcluded)

        // zapnutie v pamäti platí pre každý nový Config (Visibility, MediaFetcher, Context ho čítajú cez config)
        app.config.temporarilyShowHidden = true
        app.config.temporarilyShowExcluded = true
        assertTrue(app.config.temporarilyShowHidden)
        assertTrue(app.config.temporarilyShowExcluded)
        assertTrue(app.config.shouldShowHidden)

        // nový proces = vynulovaný držiak
        TemporaryToggles.reset()
        assertFalse(app.config.temporarilyShowHidden)
        assertFalse(app.config.temporarilyShowExcluded)

        // vypnutie funguje rovnako (MainActivity, MediaActivity, ViewPagerActivity nulujú cez Config)
        app.config.temporarilyShowHidden = true
        app.config.temporarilyShowHidden = false
        assertFalse(app.config.temporarilyShowHidden)
    }
}
