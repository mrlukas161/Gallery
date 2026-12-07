package org.fossify.gallery.ui

import androidx.test.core.app.ApplicationProvider
import com.squareup.picasso.Picasso
import org.fossify.gallery.App
import org.junit.After
import org.junit.Assert.assertNotNull
import org.junit.Assert.assertTrue
import org.junit.Test
import org.junit.runner.RunWith
import org.robolectric.RobolectricTestRunner

// Najdôležitejší dymový test: skutočná App (z manifestu) prejde attachBaseContext + onCreate bez výnimky.
// Robolectric ju vytvára pred testom – keby onCreate hodil výnimku, test zlyhá s jej stackom.
@RunWith(RobolectricTestRunner::class)
class AppStartSmokeTest {

    @After
    fun tearDown() = SmokeEnv.tearDown()

    @Test
    fun skutocnaAppSaSpustiBezVynimky() {
        val app = ApplicationProvider.getApplicationContext<android.content.Context>()
        assertTrue("aplikácia nie je org.fossify.gallery.App, ale ${app.javaClass.name}", app is App)
        SmokeEnv.idle()
        // onCreate došiel až na koniec (Picasso sa nastavuje ako posledné)
        assertNotNull(Picasso.get())
        SmokeEnv.assertNoBackgroundCrash("App.onCreate")
    }
}
