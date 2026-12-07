package org.fossify.gallery.clip

import org.junit.Test
import java.io.File

// DOČASNÝ meraci test (necommitovať): dopyt -> text, ktorý appka pošle do anglického CLIP
// (SkEnDictionary.translate s isEnglish = celé slovo v slovníku CLIP, potom cleanClipText ako ClipEncoder.tokenize).
class MeranieDumpTest {
    private val dir = File("/tmp/claude-0/-home-user-gallery/6d7318b2-1902-5f16-a88a-0102b2846012/scratchpad/diag/benchmark/slovnik068")

    private fun tsv(): File = listOf("src/main/assets/clip/sk_en.tsv", "app/src/main/assets/clip/sk_en.tsv")
        .map { File(it) }.first { it.exists() }

    private fun dump(dict: SkEnDictionary, out: File) {
        val english = File(dir, "clip_slova.txt").readLines().toHashSet()
        val sb = StringBuilder()
        File(dir, "dopyty.txt").readLines(Charsets.UTF_8).filter { it.isNotBlank() }.forEach { q ->
            val t = dict.translate(q) { english.contains(it) }
            sb.append(q).append('\t').append(cleanClipText(t.text)).append('\t').append(t.unknown.joinToString(","))
                .append('\t').append(t.text).append('\n')
        }
        out.writeText(sb.toString(), Charsets.UTF_8)
    }

    @Test
    fun dumpTranslations() {
        val base = tsv().readLines(Charsets.UTF_8)
        dump(SkEnDictionary(SkEnDictionary.parse(base.asSequence())), File(dir, "preklady.tsv"))
        // varianta s navrhnutými opravami (prednosť) a doplnkami, ak už existujú
        val opravy = File(dir, "sk_en_opravy.tsv")
        val doplnky = File(dir, "sk_en_doplnky.tsv")
        if (opravy.exists() || doplnky.exists()) {
            val lines = (if (opravy.exists()) opravy.readLines(Charsets.UTF_8) else emptyList()) +
                (if (doplnky.exists()) doplnky.readLines(Charsets.UTF_8) else emptyList()) + base
            dump(SkEnDictionary(SkEnDictionary.parse(lines.asSequence())), File(dir, "preklady_s_doplnkami.tsv"))
        }
    }
}
// beh 2
