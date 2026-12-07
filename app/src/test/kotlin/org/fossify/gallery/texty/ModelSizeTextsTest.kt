package org.fossify.gallery.texty

import org.junit.Assert.assertEquals
import org.junit.Assert.assertTrue
import org.junit.Test
import org.w3c.dom.Element
import java.io.File
import javax.xml.parsers.DocumentBuilderFactory

/** Veľkosť viacjazyčného modelu (hľadanie po slovensky) je vo všetkých textoch rovnaká ako a3_clip_size_ml. */
class ModelSizeTextsTest {
    private val res = listOf(File("src/main/res"), File("app/src/main/res")).first { it.isDirectory }

    // (súbor/meno, text) všetkých <string> zo strings*.xml vo values a values-sk
    private val strings: List<Pair<String, String>> by lazy {
        listOf("values", "values-sk").flatMap { dir ->
            res.resolve(dir).listFiles { f -> f.name.startsWith("strings") && f.extension == "xml" }.orEmpty().toList()
        }.flatMap { file ->
            val nodes = DocumentBuilderFactory.newInstance().newDocumentBuilder().parse(file)
                .documentElement.getElementsByTagName("string")
            (0 until nodes.length).map { nodes.item(it) as Element }
                .map { "${file.parentFile.name}/${it.getAttribute("name")}" to it.textContent }
        }
    }

    private fun sizeIn(text: String): String? = SIZE.find(text)?.groupValues?.get(1)

    // texty o viacjazyčnom modeli podľa mena (…_ml, clip_ml_…, …multilingual…) alebo podľa obsahu s veľkosťou
    private fun aboutMultilingual(name: String, text: String): Boolean =
        ML_NAME.containsMatchIn(name) || (sizeIn(text) != null && ML_TEXT.containsMatchIn(text))

    @Test
    fun multilingualModelHasOneSize() {
        val expected = strings.single { it.first == "values/a3_clip_size_ml" }.second.let(::sizeIn)
        assertTrue("a3_clip_size_ml bez veľkosti v MB", expected != null)
        val withSize = strings.filter { (key, text) ->
            aboutMultilingual(key.substringAfter('/'), text) && sizeIn(text) != null
        }
        // poistka, aby test nikdy neprešiel naprázdno
        val names = withSize.map { it.first.substringAfter('/') }
        assertTrue(names.toString(), names.containsAll(KNOWN))
        val wrong = withSize.filter { sizeIn(it.second) != expected }.map { (key, text) -> "$key: $text" }
        assertEquals(emptyList<String>(), wrong)
    }

    private companion object {
        val SIZE = Regex("""(\d+)\s?MB""")
        val ML_NAME = Regex("""(^|_)ml(_|$)|clip_ml|multilingual""")
        val ML_TEXT = Regex("""viacjazyčn|slovenč|slovensk""", RegexOption.IGNORE_CASE)
        val KNOWN = setOf(
            "a3_clip_size_ml", "clip_ml_download_hint", "clip_ml_downloading", "hladanie_offer_multilingual",
        )
    }
}
