package org.fossify.gallery.conventions

import org.junit.Test

// Aktivita, služba alebo receiver, ktorý kód spúšťa (Intent(…, X::class.java), PendingIntent, startService,
// ComponentName pre JobScheduler/widget…), musí byť v AndroidManifest.xml – inak ActivityNotFoundException
// alebo tichý nefunkčný job. Opačne: každý komponent v manifeste musí mať existujúcu triedu správneho druhu.
class ManifestTargetsTest {

    private val manifest = ManifestModel.load()

    @Test
    fun cieleIntentovSuVManifeste() {
        val violations = mutableListOf<String>()
        var checked = 0
        for (file in SourceTree.kotlinFiles) {
            val text = file.readText()
            val lines = text.lines()
            for (match in CLASS_REF.findAll(text)) {
                val line = SourceTree.lineOf(text, match.range.first)
                if (!isLaunchContext(lines, line, match.range.first - lineStart(text, match.range.first))) continue
                val fqn = KotlinIndex.resolve(match.groupValues[1], text) ?: continue
                val kind = KotlinIndex.loadClass(fqn)?.let { KotlinIndex.kindOf(it) } ?: continue
                checked++
                if (fqn !in manifest.classNames(kind.tag) && fqn !in DEBT) {
                    violations += "${SourceTree.where(file, line)}: ${match.value} sa spúšťa, ale v manifeste nie je " +
                        "<${kind.tag} android:name=\"${short(fqn)}\"> → doplň ho do app/src/main/AndroidManifest.xml"
                }
            }
        }
        SourceTree.failIfAny("Ciele intentov chýbajú v manifeste", violations)
        check(checked > 0) { "Nenašiel som žiadny Intent(…, X::class.java) – zmenil sa spôsob spúšťania?" }
    }

    @Test
    fun komponentyVManifesteMajuTriedu() {
        val violations = manifest.components.mapNotNull { checkComponent(it) }
        SourceTree.failIfAny("Komponenty v manifeste bez platnej triedy", violations)
    }

    private fun checkComponent(c: ManifestComponent): String? {
        val alias = c.tag == "activity-alias"
        val target = if (alias) c.attrs["android:targetActivity"]?.let(manifest::resolve) else c.className
        val expected = if (alias) ComponentKind.ACTIVITY else ComponentKind.entries.first { it.tag == c.tag }
        val cls = target?.let { KotlinIndex.loadClass(it) }
        val at = SourceTree.where(c.file, c.line)
        return when {
            cls == null -> "$at: <${c.tag}> $target – trieda neexistuje → oprav android:name alebo záznam odstráň"
            !expected.base.isAssignableFrom(cls) ->
                "$at: <${c.tag}> $target nie je ${expected.base.simpleName} → zlý tag alebo zlá trieda"
            else -> null
        }
    }

    private fun short(fqn: String) =
        if (fqn.startsWith(SourceTree.appId + ".")) fqn.removePrefix(SourceTree.appId) else fqn

    private fun lineStart(text: String, offset: Int) = text.lastIndexOf('\n', offset - 1) + 1

    // X::class.java sa počíta, len ak je v tom istom príkaze ako spustenie (najviac 3 riadky pred ním)
    private fun isLaunchContext(lines: List<String>, line: Int, column: Int): Boolean {
        val from = (line - 1 - CONTEXT_LINES).coerceAtLeast(0)
        val before = lines.subList(from, line - 1) + lines[line - 1].substring(0, column)
        return LAUNCH.containsMatchIn(before.joinToString("\n"))
    }

    private companion object {
        const val CONTEXT_LINES = 3
        val CLASS_REF = Regex("""\b([A-Z]\w*)::class\.java\b""")
        val LAUNCH = Regex(
            """Intent\(|ComponentName\(|PendingIntent|startActivity|startService|startForegroundService|""" +
                """bindService|setClass\(|setComponent\("""
        )

        // dlh, rieši sa v 0.69 (plné meno triedy); dnes prázdne
        val DEBT = emptySet<String>()
    }
}
