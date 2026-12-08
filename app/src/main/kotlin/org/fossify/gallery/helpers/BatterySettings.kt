package org.fossify.gallery.helpers

import android.app.Activity
import android.content.ActivityNotFoundException
import android.content.Context
import android.content.Intent
import android.net.Uri
import android.os.PowerManager
import android.provider.Settings
import android.widget.Toast
import org.fossify.commons.extensions.toast

/**
 * Pomoc s batériou (server-rychlost) pre riadok v Nastaveniach aj na karte Viac: pri aktívnej optimalizácii batérie
 * systém pri zhasnutej obrazovke brzdí CPU aj sieť a Server pre PC je pomalý.
 */

/** Beh appky obmedzuje optimalizácia batérie (bez PowerManagera sa riadok neukáže). */
fun Context.isBatteryRestricted(): Boolean {
    val pm = getSystemService(Context.POWER_SERVICE) as? PowerManager
    return pm != null && !pm.isIgnoringBatteryOptimizations(packageName)
}

/**
 * Otvorí nastavenia batérie bez povolenia REQUEST_IGNORE_BATTERY_OPTIMIZATIONS: detail appky, náhradne zoznam
 * optimalizácie batérie; keď nejde ani jedno, len hláška.
 */
fun Activity.openBatterySettings() {
    val details = Intent(Settings.ACTION_APPLICATION_DETAILS_SETTINGS, Uri.fromParts("package", packageName, null))
    val list = Intent(Settings.ACTION_IGNORE_BATTERY_OPTIMIZATION_SETTINGS)
    for (intent in listOf(details, list)) {
        try {
            startActivity(intent)
            return
        } catch (ignored: ActivityNotFoundException) {
        }
    }
    toast(org.fossify.commons.R.string.system_service_disabled, Toast.LENGTH_LONG)
}
