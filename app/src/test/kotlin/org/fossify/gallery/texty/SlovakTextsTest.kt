package org.fossify.gallery.texty

import org.junit.Assert.assertEquals
import org.junit.Assert.assertTrue
import org.junit.Test
import org.w3c.dom.Element
import java.io.File
import javax.xml.parsers.DocumentBuilderFactory

/** Slovenské texty appky: tykanie, slovník projektu a prekrytia textov knižnice commons. */
class SlovakTextsTest {
    private class Entry(val file: String, val name: String, val kind: String, val texts: Map<String, String>)

    private val res = listOf(File("src/main/res"), File("app/src/main/res")).first { it.isDirectory }

    private val slovakFiles: List<File> =
        (res.resolve("values-sk").listFiles { f -> f.extension == "xml" }.orEmpty().toList() +
            res.resolve("values").listFiles { f -> f.name.startsWith("strings_") && f.extension == "xml" }
                .orEmpty().toList()).sortedBy { it.path }

    private fun load(file: File): List<Entry> {
        val root = DocumentBuilderFactory.newInstance().newDocumentBuilder().parse(file).documentElement
        val nodes = root.childNodes
        return (0 until nodes.length).mapNotNull { nodes.item(it) as? Element }.map { el ->
            val texts = when (el.tagName) {
                "string" -> mapOf("" to el.textContent)
                else -> {
                    val items = el.getElementsByTagName("item")
                    (0 until items.length).associate { i ->
                        val item = items.item(i) as Element
                        item.getAttribute("quantity").ifEmpty { i.toString() } to item.textContent
                    }
                }
            }
            Entry(file.name, el.getAttribute("name"), el.tagName, texts)
        }
    }

    private fun all() = slovakFiles.flatMap { load(it) }

    private fun formatArgs(s: String): Set<String> = FORMAT.findAll(s.replace("%%", "")).mapIndexed { i, m ->
        (m.groupValues[1].ifEmpty { (i + 1).toString() }) + m.groupValues[2]
    }.toSet()

    @Test fun noFormalAddress() {
        assertTrue(slovakFiles.any { it.name == "strings_commons_sk.xml" })
        val found = all().filter { it.name !in FORMAL_EXCEPTIONS }.flatMap { e ->
            e.texts.values.mapNotNull { t -> FORMAL.find(t)?.let { "${e.file}: ${e.name} („${it.value}“)" } }
        }
        assertEquals(emptyList<String>(), found)
    }

    @Test fun projectVocabulary() {
        val found = all().flatMap { e ->
            e.texts.values.mapNotNull { t -> FORBIDDEN.find(t)?.let { "${e.file}: ${e.name} („${it.value}“)" } }
        }
        assertEquals(emptyList<String>(), found)
    }

    @Test fun commonsOverridesAreConsistent() {
        val overrides = load(res.resolve("values-sk/strings_commons_sk.xml"))
        assertTrue(overrides.size > 100)
        assertEquals(overrides.size, overrides.map { it.name }.toSet().size)
        for (e in overrides) {
            assertTrue(e.name, e.texts.values.all { it.isNotBlank() })
            if (e.kind == "plurals") {
                assertTrue(e.name, e.texts.keys.containsAll(listOf("one", "few", "other")))
                assertEquals(e.name, 1, e.texts.values.map { formatArgs(it) }.toSet().size)
            }
        }
    }

    @Test fun namedTexts() {
        val byName = all().filter { it.kind == "string" }.associate { it.name to it.texts.getValue("") }
        for ((name, text) in NAMED) assertEquals(name, text, byName[name])
    }

    // názvy v úvodzovkách musia byť presné texty menu a nastavení (show_hidden_items, temporarily_show_hidden)
    @Test fun hintsQuoteRealLabels() {
        val byName = all().filter { it.kind == "string" }.associate { it.name to it.texts.getValue("") }
        assertTrue(byName.getValue("hide_folder_description").contains("zapneš „Zobraziť skryté položky“"))
        val faq = byName.getValue("faq_14_text")
        assertTrue(faq.contains("použi „Dočasne zobraziť skryté“,") && faq.contains("zapni „Zobraziť skryté položky“"))
        assertTrue(byName.getValue("media_management_alternative").startsWith("Ak to nechceš povoliť"))
    }

    private companion object {
        val FORMAT = Regex("""%(?:(\d+)\$)?([sdfx])""")

        // rovnaký vzor ako kontrola vedúceho (tools/check_overrides.py)
        val FORMAL = Regex(
            "(?U)\\b(Ste|ste|[Cc]hcete|[Vv]iete|[Mm]ôžete|[Mm]usíte|[Pp]rosím|[Vv]áš|[Vv]aš[eaiou]\\w*|[Vv]ám|[Vv]ás|" +
                "[Zz]voľte|[Vv]yberte|[Zz]adajte|[Pp]oužite|[Ss]kúste|[Uu]istite|[Pp]ovoľte|[Zz]apnite|[Vv]ypnite|" +
                "[Kk]liknite|[Pp]održte|[Pp]ridajte|[Pp]ozrite|[Mm]áte|[Bb]udete|[Nn]emáte|[Ss]tlačte|[Pp]otvrďte|" +
                "[Cc]hoďte|[Nn]ájdete|[Uu]pravte|[Oo]pakujte|[Vv]ložte|[Nn]akreslite|[Zz]opakujte|[Vv]edzte|" +
                "[Nn]ajprv vyhľadajte|[Pp]oužívate|[Dd]ostanete|[Uu]vidíte|[Nn]ebudete|[Ss]kontrolujte|[Oo]tvorte|" +
                "[Zz]atvorte|[Pp]očkajte|[Nn]ainštalujte|[Aa]ktualizujte|[Kk]ontaktujte|[Pp]odporte|[Dd]ajte)\\b"
        )

        // žiadne výnimky: všetky slovenské texty appky tykajú
        val FORMAL_EXCEPTIONS = emptySet<String>()

        val FORBIDDEN = Regex("odpadkov|[Aa]dresár|O aplikácií")

        val NAMED = mapOf(
            "move_to_recycle_bin_confirmation" to "Naozaj chceš presunúť %s do Koša?",
            "skip_the_recycle_bin" to "Vynechať Kôš a vymazať natrvalo",
            "deletion_confirmation" to "Naozaj chceš vymazať %s?",
            "are_you_sure_delete" to "Naozaj chceš vymazať túto položku?",
            "proceed_with_deletion" to "Naozaj chceš pokračovať vo vymazaní?",
            "sort_by" to "Zoradiť",
            "create_new_folder" to "Vytvoriť nový priečinok",
            "about" to "O aplikácii",
            "search_in_placeholder" to "Hľadať v priečinku „%s“",
            "search_files" to "Hľadať",
            "no_media_add_included" to "Nenašli sa žiadne fotky ani videá. Pridaj priečinok, ktorý ich obsahuje.",
            "font" to "Písmo",
            "app_font" to "Písmo appky",
        )
    }
}
