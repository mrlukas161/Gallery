package org.fossify.gallery.conventions

import org.junit.Test

// Android 14+: služba, ktorá volá startForeground, musí mať v manifeste android:foregroundServiceType
// a ku každému typu oprávnenie FOREGROUND_SERVICE_<TYP> (+ FOREGROUND_SERVICE). Inak hneď pri spustení
// MissingForegroundServiceTypeException alebo SecurityException. Typ v kóde (ServiceInfo.FOREGROUND_SERVICE_TYPE_…)
// musí byť podmnožinou typov z manifestu, inak IllegalArgumentException.
class ForegroundServiceTest {

    private val manifest = ManifestModel.load()

    @Test
    fun sluzbyVPoprediMajuTypAOpravnenie() {
        val violations = mutableListOf<String>()
        var checked = 0
        for (file in SourceTree.kotlinFiles) {
            val text = file.readText()
            val call = START_FOREGROUND.find(text)
            if (call != null) {
                val callAt = SourceTree.where(file, SourceTree.lineOf(text, call.range.first))
                val services = KotlinIndex.classesIn(file).filter { fqn ->
                    KotlinIndex.loadClass(fqn)?.let { KotlinIndex.kindOf(it) } == ComponentKind.SERVICE
                }
                if (services.isEmpty()) {
                    violations += "$callAt: startForeground mimo triedy služby (Service) → presuň volanie do služby"
                }
                val codeTypes = CODE_TYPE.findAll(text).map { camel(it.groupValues[1]) }.toSet()
                services.forEach { fqn -> violations += checkService(fqn, callAt, codeTypes) }
                checked += services.size
            }
        }
        SourceTree.failIfAny("Služby v popredí bez správneho typu alebo oprávnenia", violations)
        check(checked > 0) { "Nenašiel som žiadnu službu so startForeground – zmenil sa spôsob volania?" }
    }

    private fun checkService(fqn: String, callAt: String, codeTypes: Set<String>): List<String> {
        val entry = manifest.ofTag("service").firstOrNull { it.className == fqn }
            ?: return listOf("$callAt: $fqn volá startForeground, ale v manifeste nie je <service> → doplň ho s typom")
        val at = SourceTree.where(entry.file, entry.line)
        val declared = entry.attrs["android:foregroundServiceType"]?.split('|')?.map { it.trim() }?.toSet()
            ?: return listOf("$at: <service> ${entry.className} volá startForeground ($callAt), ale nemá " +
                "android:foregroundServiceType → doplň typ (napr. dataSync) a oprávnenie FOREGROUND_SERVICE_<TYP>")
        val out = mutableListOf<String>()
        if (FGS !in manifest.permissions) out += "$at: chýba <uses-permission android:name=\"$FGS\" />"
        for (type in declared - NO_PERMISSION_TYPES) {
            val perm = "${FGS}_${snake(type)}"
            if (perm !in manifest.permissions) {
                out += "$at: typ $type potrebuje <uses-permission android:name=\"$perm\" />"
            }
        }
        for (type in codeTypes - declared) {
            out += "$callAt: kód používa FOREGROUND_SERVICE_TYPE_${snake(type)}, ale manifest pre ${entry.className} " +
                "deklaruje len ${declared.joinToString("|")} → zosúlaď android:foregroundServiceType"
        }
        return out
    }

    // dataSync ↔ DATA_SYNC
    private fun snake(camel: String) = camel.replace(Regex("([a-z])([A-Z])"), "$1_$2").uppercase()

    private fun camel(snake: String) = snake.lowercase().split('_')
        .mapIndexed { i, part -> if (i == 0) part else part.replaceFirstChar { it.uppercase() } }
        .joinToString("")

    private companion object {
        const val FGS = "android.permission.FOREGROUND_SERVICE"
        val START_FOREGROUND = Regex("""\bstartForeground\(""")
        val CODE_TYPE = Regex("""FOREGROUND_SERVICE_TYPE_([A-Z_]+)""")

        // shortService nemá vlastné oprávnenie
        val NO_PERMISSION_TYPES = setOf("shortService")
    }
}
