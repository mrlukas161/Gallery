package org.fossify.gallery.ui

import android.app.WallpaperManager
import org.robolectric.annotation.Implementation
import org.robolectric.annotation.Implements
import org.robolectric.shadows.ShadowWallpaperManager

/**
 * Robolectric nemá službu tapiet, takže WallpaperManager.desiredMinimumWidth/Height vracia 0 a
 * SetWallpaperActivity (orezávač) padne na pomere strán 0. Na telefóne systém hodnotu vždy nastaví
 * aspoň na rozmer displeja – tu ju doplníme podľa Xiaomi 15 (1200 × 2670).
 * Zapína sa v robolectric.properties balíka (src/test/resources/org/fossify/gallery/ui).
 */
@Implements(WallpaperManager::class)
class WallpaperSizeShadow : ShadowWallpaperManager() {

    @Implementation
    fun getDesiredMinimumWidth(): Int = WIDTH

    @Implementation
    fun getDesiredMinimumHeight(): Int = HEIGHT

    private companion object {
        const val WIDTH = 1200
        const val HEIGHT = 2670
    }
}
