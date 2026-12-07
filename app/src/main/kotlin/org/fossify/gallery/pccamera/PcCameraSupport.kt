package org.fossify.gallery.pccamera

import android.content.Context
import android.content.pm.PackageManager

object PcCameraSupport {
    // Fotoaparát pre PC len v zariadení s fotoaparátom (inak ho server ani Nastavenia neponúknu)
    fun hasCamera(context: Context): Boolean = try {
        context.packageManager.hasSystemFeature(PackageManager.FEATURE_CAMERA_ANY)
    } catch (ignored: RuntimeException) {
        false
    }
}
