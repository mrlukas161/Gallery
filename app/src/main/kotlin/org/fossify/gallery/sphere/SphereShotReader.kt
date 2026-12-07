package org.fossify.gallery.sphere

import android.hardware.camera2.CaptureRequest
import android.hardware.camera2.CaptureResult
import android.os.Build
import org.fossify.gallery.spherecore.SphereShotDiag

/**
 * Diagnostika záberu z výsledku snímania (Camera2 cez CameraX interop): skutočné ohnisko, priblíženie, výrez,
 * expozícia, ISO, ostrenie a skreslenie. Všetko je voliteľné; chyba vráti null a snímanie neovplyvní.
 */
internal object SphereShotReader {
    const val SOURCE_STILL = "still"
    const val SOURCE_PREVIEW = "preview"

    /** Výsledok samotného záberu (nie opakovaného náhľadu). */
    fun isStill(request: CaptureRequest): Boolean = try {
        request.get(CaptureRequest.CONTROL_CAPTURE_INTENT) == CaptureRequest.CONTROL_CAPTURE_INTENT_STILL_CAPTURE
    } catch (_: Exception) {
        false
    }

    fun read(r: CaptureResult?, source: String): SphereShotDiag? = try {
        r?.let { readUnsafe(it, source) }
    } catch (_: Exception) {
        null
    }

    private fun readUnsafe(r: CaptureResult, source: String): SphereShotDiag {
        val crop = r.get(CaptureResult.SCALER_CROP_REGION)
        return SphereShotDiag(
            source = source,
            focalMm = r.get(CaptureResult.LENS_FOCAL_LENGTH)?.toDouble(),
            zoomRatio = zoomRatio(r),
            cropRegion = crop?.let { listOf(it.left, it.top, it.width(), it.height()) },
            exposureNs = r.get(CaptureResult.SENSOR_EXPOSURE_TIME),
            iso = r.get(CaptureResult.SENSOR_SENSITIVITY),
            focusDiopters = r.get(CaptureResult.LENS_FOCUS_DISTANCE)?.toDouble(),
            afState = r.get(CaptureResult.CONTROL_AF_STATE),
            physicalId = physicalId(r),
            distortion = distortion(r),
            intrinsics = r.get(CaptureResult.LENS_INTRINSIC_CALIBRATION)?.map { it.toDouble() },
        )
    }

    private fun zoomRatio(r: CaptureResult): Double? =
        if (Build.VERSION.SDK_INT >= Build.VERSION_CODES.R) {
            r.get(CaptureResult.CONTROL_ZOOM_RATIO)?.toDouble()
        } else {
            null
        }

    private fun physicalId(r: CaptureResult): String? =
        if (Build.VERSION.SDK_INT >= Build.VERSION_CODES.Q) {
            r.get(CaptureResult.LOGICAL_MULTI_CAMERA_ACTIVE_PHYSICAL_ID)
        } else {
            null
        }

    private fun distortion(r: CaptureResult): List<Double>? =
        if (Build.VERSION.SDK_INT >= Build.VERSION_CODES.P) {
            r.get(CaptureResult.LENS_DISTORTION)?.map { it.toDouble() }
        } else {
            null
        }
}
