package org.fossify.gallery.helpers

import android.content.Context
import android.content.Intent
import org.fossify.gallery.activities.ChangelogActivity
import org.fossify.gallery.activities.CompareListActivity
import org.fossify.gallery.activities.DocsActivity
import org.fossify.gallery.activities.MapActivity
import org.fossify.gallery.activities.MemoriesActivity
import org.fossify.gallery.activities.PeopleActivity
import org.fossify.gallery.activities.PersonActivity
import org.fossify.gallery.activities.SearchActivity
import org.fossify.gallery.activities.SettingsActivity
import org.fossify.gallery.activities.SimpleActivity
import org.fossify.gallery.activities.SpecialActivity
import org.fossify.gallery.extensions.launchAbout
import org.fossify.gallery.family.PairingActivity
import org.fossify.gallery.pccamera.PcCameraActivity
import org.fossify.gallery.sphere.SphereCaptureActivity

/**
 * Ciele druhej úrovne na jednom mieste: každá funkcia vráti presne ten intent (aktivita, extras, príznaky),
 * aký dnes posiela miesto, odkiaľ sa cieľ otvára. Volajúci ho spustí cez `startActivity`.
 *
 * Nepatria sem: Obľúbené z hlavnej obrazovky (`itemClicked(FAVORITES)` nesie kontrolu zámku a výsledok výberu),
 * Kôš (`openRecycleBin`), fotoaparát (systémový intent), Server pre PC (služba) a kontrola aktualizácií.
 */
object Destinations {

    /**
     * Nastavenia: meno id riadku (`activity_settings.xml`, napr. `settings_export_holder`), na ktorý sa Nastavenia
     * po otvorení posunú a ktorý krátko zvýraznia. Posiela ho karta Viac ([App.settingsAt]), číta `SettingsActivity`.
     */
    const val EXTRA_FOCUS_ROW = "settings_focus_row"

    fun people(context: Context): Intent = Intent(context, PeopleActivity::class.java)

    /** Osoba ako z Ľudí: id, meno a tváre osoby (automatické aj ručne označené). */
    fun person(context: Context, personId: Long, name: String?, faceIds: LongArray, manualIds: LongArray): Intent =
        Intent(context, PersonActivity::class.java)
            .putExtra(PersonActivity.PERSON_ID, personId)
            .putExtra(PersonActivity.PERSON_NAME, name)
            .putExtra(PersonActivity.FACE_IDS, faceIds)
            .putExtra(PersonActivity.MANUAL_IDS, manualIds)

    fun docs(context: Context): Intent = Intent(context, DocsActivity::class.java)

    fun places(context: Context): Intent = Intent(context, MapActivity::class.java)

    fun memories(context: Context): Intent = Intent(context, MemoriesActivity::class.java)

    /** Špeciálne fotky (panorámy, pohyblivé fotky, HDR, RAW). */
    fun special(context: Context): Intent = Intent(context, SpecialActivity::class.java)

    /** Hľadanie nemá režim – SearchActivity žiadne extra nečíta. */
    fun search(context: Context): Intent = Intent(context, SearchActivity::class.java)

    /**
     * Podobné a duplikáty. [tab] = null: bez extra, otvorí sa naposledy uložená záložka (ako z Preskúmať);
     * inak táto záložka (`CompareGroups.TAB_*`, ako z karty „Na upratanie").
     */
    fun similar(context: Context, tab: Int? = null): Intent =
        if (tab == null) Intent(context, CompareListActivity::class.java) else CompareListActivity.intent(context, tab)

    /** Nástroje mimo knižnice: snímanie Sféry, fotoaparát pre PC, prepojený telefón. */
    object Tools {
        fun sphereCapture(context: Context): Intent = Intent(context, SphereCaptureActivity::class.java)

        fun pcCamera(context: Context): Intent = Intent(context, PcCameraActivity::class.java)

        /** Prepojený telefón (párovanie a prepojené telefóny). */
        fun pairing(context: Context): Intent = Intent(context, PairingActivity::class.java)
    }

    /** Obrazovky o appke samotnej: nastavenia, čo je nové, o aplikácii. */
    object App {
        /** Nastavenia sa otvárajú cez kontext appky (ako doteraz `launchSettings`). */
        fun settings(context: Context): Intent = Intent(context.applicationContext, SettingsActivity::class.java)

        /** Nastavenia posunuté na riadok [row] (meno id riadku, [EXTRA_FOCUS_ROW]). */
        fun settingsAt(context: Context, row: String): Intent = settings(context).putExtra(EXTRA_FOCUS_ROW, row)

        /** Čo je nové (história zmien appky). */
        fun changelog(context: Context): Intent = Intent(context, ChangelogActivity::class.java)

        /** O aplikácii je obrazovka z commons s licenciami a FAQ – jej intent skladá commons, preto ju rovno otvorí. */
        fun openAbout(activity: SimpleActivity) = activity.launchAbout()
    }
}
