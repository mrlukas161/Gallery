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
            for (target in CLASS_REF.findAll(text).mapNotNull { launchTarget(text, lines, it) }) {
                checked++
                if (target.fqn !in manifest.classNames(target.kind.tag) && target.fqn !in DEBT) {
                    violations += "${SourceTree.where(file, target.line)}: ${target.ref} sa spúšťa, ale v manifeste " +
                        "nie je <${target.kind.tag} android:name=\"${short(target.fqn)}\"> → doplň ho do " +
                        "app/src/main/AndroidManifest.xml"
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

    private class LaunchTarget(val ref: String, val fqn: String, val kind: ComponentKind, val line: Int)

    /** X::class.java, ktoré sa spúšťa a je to komponent Androidu z našich zdrojákov; inak null. */
    private fun launchTarget(text: String, lines: List<String>, match: MatchResult): LaunchTarget? {
        val line = SourceTree.lineOf(text, match.range.first)
        val column = match.range.first - lineStart(text, match.range.first)
        val fqn = if (isLaunchContext(lines, line, column)) KotlinIndex.resolve(match.groupValues[1], text) else null
        val kind = fqn?.let { KotlinIndex.loadClass(it) }?.let { KotlinIndex.kindOf(it) }
        return if (fqn != null && kind != null) LaunchTarget(match.value, fqn, kind, line) else null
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
