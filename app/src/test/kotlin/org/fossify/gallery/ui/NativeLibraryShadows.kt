package org.fossify.gallery.ui

import org.robolectric.annotation.Implementation
import org.robolectric.annotation.Implements

/**
 * Natívne knižnice obrázkových dekodérov sú v APK len pre ARM a na JVM sa načítať nedajú. Ich statický
 * inicializátor (System.loadLibrary) by v Robolectricu zhodil obrazovku ešte pred zobrazením – na telefóne
 * knižnica existuje. Shadow preskočí len načítanie knižnice; samotné dekódovanie sa v dymových testoch
 * nepoužíva (fixtures sú JPEG, ktoré dekóduje Android).
 */
object NativeLibraryShadows {

    /** Glide WebP (MediaAdapter → loadImageBase nastavuje WebpBitmapFactory.sUseSystemDecoder). */
    // trieda (nie object): Robolectric vytvára inštanciu shadowu ku každej inštancii tieňovanej triedy
    @Suppress("UtilityClassWithPublicConstructor")
    @Implements(className = "com.bumptech.glide.integration.webp.WebpBitmapFactory", isInAndroidSdk = false)
    class WebpBitmapFactoryShadow {
        companion object {
            @Suppress("FunctionNaming")
            @JvmStatic
            @Implementation
            fun __staticInitializer__() = Unit
        }
    }

    /** android-gif-drawable (GifTextureView v pager_photo_item → RenderThread → GifInfoHandle). */
    @Suppress("UtilityClassWithPublicConstructor")
    @Implements(className = "pl.droidsonroids.gif.GifInfoHandle", isInAndroidSdk = false)
    class GifInfoHandleShadow {
        companion object {
            @Suppress("FunctionNaming")
            @JvmStatic
            @Implementation
            fun __staticInitializer__() = Unit
        }
    }
}
