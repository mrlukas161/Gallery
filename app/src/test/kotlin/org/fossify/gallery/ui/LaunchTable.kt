package org.fossify.gallery.ui

import android.appwidget.AppWidgetManager
import android.content.Context
import android.content.Intent
import android.net.Uri
import org.fossify.commons.helpers.APP_FAQ
import org.fossify.commons.models.FAQItem
import org.fossify.gallery.activities.FaceTaggingActivity
import org.fossify.gallery.activities.PersonActivity
import org.fossify.gallery.activities.TextSelectActivity
import org.fossify.gallery.helpers.DIRECTORY
import org.fossify.gallery.helpers.PATH
import org.fossify.gallery.safety.NewerDataActivity
import org.fossify.gallery.sphere.SphereViewerActivity

/**
 * Ako spustiť každú aktivitu v ActivityLaunchSmokeTest. Aktivita, ktorá tu nie je, sa spustí s prázdnym
 * intentom (to stačí pre väčšinu obrazoviek). Pridávaš aktivitu, ktorá potrebuje vstup? Doplň sem riadok
 * s extras, aké jej posiela appka. Preskočiť smieš len so zdôvodnením (napr. potrebuje skutočnú kameru).
 */
object LaunchTable {

    class Entry(val skip: String? = null, val setup: (Intent, SmokeFixtures) -> Unit = { _, _ -> })

    private const val APP = "org.fossify.gallery"

    val entries: Map<String, Entry> = mapOf(
        "$APP.activities.MediaActivity" to Entry { i, f -> i.putExtra(DIRECTORY, f.dir.absolutePath) },
        "$APP.activities.ViewPagerActivity" to Entry { i, f -> i.putExtra(PATH, f.photo.absolutePath) },
        "$APP.activities.PhotoActivity" to Entry { i, f -> i.view(f.photo, "image/jpeg") },
        "$APP.activities.PhotoVideoActivity" to Entry { i, f -> i.view(f.photo, "image/jpeg") },
        "$APP.activities.SetWallpaperActivity" to Entry { i, f -> i.attach(f.photo) },
        "$APP.activities.TextSelectActivity" to Entry { i, f ->
            i.putExtra(TextSelectActivity.EXTRA_PATH, f.photo.absolutePath)
        },
        "$APP.activities.PersonActivity" to Entry { i, _ ->
            i.putExtra(PersonActivity.PERSON_ID, 1L).putExtra(PersonActivity.PERSON_NAME, "Test")
        },
        "$APP.activities.FaceTaggingActivity" to Entry { i, _ ->
            i.putExtra(FaceTaggingActivity.MODE, FaceTaggingActivity.MODE_UNLABELED)
        },
        "$APP.activities.WidgetConfigureActivity" to Entry { i, _ ->
            i.putExtra(AppWidgetManager.EXTRA_APPWIDGET_ID, 1)
        },
        "$APP.sphere.SphereViewerActivity" to Entry { i, f ->
            i.putExtra(SphereViewerActivity.EXTRA_PATH, f.sphere.absolutePath)
        },
        "$APP.activities.EditActivity" to Entry(
            skip = "natívna knižnica NativeImageProcessor (androidphotofilters, len ARM .so) sa na JVM nedá načítať",
        ),
        // commons: FAQ sa otvára z „O aplikácii" vždy so zoznamom otázok
        "org.fossify.commons.activities.FAQActivity" to Entry { i, _ ->
            i.putExtra(APP_FAQ, arrayListOf(FAQItem("Otázka", "Odpoveď")))
        },
        "$APP.safety.NewerDataActivity" to Entry { i, _ -> i.putExtra(NewerDataActivity.EXTRA_DATABASES, "people.db") },
    )

    fun intentFor(context: Context, className: String, fixtures: SmokeFixtures): Intent {
        val intent = Intent().setClassName(context, className)
        entries[className]?.setup?.invoke(intent, fixtures)
        return intent
    }

    fun skipReason(className: String): String? = entries[className]?.skip

    private fun Intent.view(file: java.io.File, mime: String) {
        action = Intent.ACTION_VIEW
        setDataAndType(Uri.fromFile(file), mime)
    }

    private fun Intent.attach(file: java.io.File) {
        action = Intent.ACTION_ATTACH_DATA
        setDataAndType(Uri.fromFile(file), "image/jpeg")
    }
}
