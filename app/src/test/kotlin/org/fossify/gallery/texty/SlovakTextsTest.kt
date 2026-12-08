package org.fossify.gallery.texty

import org.junit.Assert.assertEquals
import org.junit.Assert.assertTrue
import org.junit.Test
import org.w3c.dom.Element
import java.io.File
import javax.xml.parsers.DocumentBuilderFactory

/**
 * Slovenské texty appky: tykanie, slovník projektu a prekrytia textov knižnice commons.
 *
 * Kontroluje sa EFEKTÍVNY slovenský text vlastných zdrojov appky (to, čo telefón v slovenčine naozaj ukáže):
 * všetky súbory `values-sk/`, `values/strings_…xml` a z `values/strings.xml` kľúče, ktoré vo `values-sk/`
 * prekrytie nemajú (kľúče s prekrytím majú vo `values/strings.xml` anglický text upstreamu – tie sa preskočia).
 */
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

    // values/strings.xml: len kľúče bez slovenského prekrytia (tie sú slovenské texty Galérie+)
    private val defaultStrings: List<Entry> by lazy {
        val overridden = res.resolve("values-sk").listFiles { f -> f.extension == "xml" }.orEmpty()
            .flatMap { load(it) }.map { it.name }.toSet()
        load(res.resolve("values/strings.xml")).filter { it.name !in overridden }
    }

    private fun all() = slovakFiles.flatMap { load(it) } + defaultStrings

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

    // „Fossify“ len v textoch obrazovky O aplikácii a prispôsobenia farieb z knižnice commons (A9: pravdivý údaj
    // o pôvode appky); inde sa appka volá Galéria+
    @Test fun fossifyOnlyOnAboutScreen() {
        assertTrue(defaultStrings.any { it.name == "startup_error_message" })
        val found = all().filter { it.name !in FOSSIFY_ABOUT }.flatMap { e ->
            e.texts.values.filter { "Fossify" in it }.map { "${e.file}: ${e.name}" }
        }
        assertEquals(emptyList<String>(), found)
    }

    // meno funkcie „Prepojený telefón“ (sloveso „prepojiť“ v tlačidlách a otázkach ostáva)
    @Test fun pairedPhoneIsNamedConsistently() {
        val byName = all().filter { it.kind == "string" }.associate { it.name to it.texts.getValue("") }
        assertEquals("Prepojený telefón", byName["family_pair_title"])
        assertEquals("Prepojený telefón", byName["family_send_channel"])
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

    // trvalé mazanie priečinkov má slovo „natrvalo“ v každom tvare (OD-12)
    @Test fun permanentFolderPluralsSayPermanently() {
        val plurals = all().filter { it.kind == "plurals" }.associate { it.name to it.texts }
        val permanent = plurals.getValue("e2a_delete_folders_permanent")
        assertTrue(permanent.values.all { it.contains("natrvalo") })
        assertTrue(plurals.getValue("e2a_delete_folders_to_bin").values.all { it.endsWith("pôjdu do Koša.") })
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

        // slovník (E2a): Miesta, Prepojený telefón, Hľadať, Server pre PC, hľadanie predmetov, Galéria+
        val FORBIDDEN = Regex(
            "odpadkov|[Aa]dresár|O aplikácií|Mapa \\(výber\\)|„Prepojiť telefón“|→ Prepojiť telefón|" +
                "Rodinné prepojenie|Vyhľadať priečinky|Vyhľadávanie|PC server|CLIP|Galéria beží"
        )

        // texty knižnice commons pre O aplikácii, Prispievateľov a prispôsobenie farieb (A9)
        val FOSSIFY_ABOUT = setOf(
            "contributors_label", "donate_new", "donate_short", "faq_2_text_commons", "features_locked",
            "global_theme_success", "shared_theme_note", "update_thank_you",
        )

        val NAMED = mapOf(
            "move_to_recycle_bin_confirmation" to "Naozaj chceš presunúť %s do Koša?",
            "skip_the_recycle_bin" to "Vynechať Kôš a vymazať natrvalo",
            "deletion_confirmation" to "Naozaj chceš vymazať %s?",
            "are_you_sure_delete" to "Naozaj chceš vymazať túto položku?",
            "proceed_with_deletion" to "Naozaj chceš pokračovať vo vymazaní?",
            // potvrdenie mazania podľa DeletePolicy (E2a): natrvalo vždy so slovom „natrvalo“
            "e2a_delete_files_to_bin" to "Naozaj chceš presunúť %s do Koša?",
            "e2a_delete_files_permanent_in_bin" to "Naozaj chceš natrvalo vymazať %s z Koša?",
            "e2a_delete_files_permanent_bin_off" to
                "Naozaj chceš natrvalo vymazať %s? Kôš je vypnutý, súbory sa už nebudú dať vrátiť.",
            "e2a_delete_folder_to_bin" to "Fotky a videá priamo v priečinku „%s“ pôjdu do Koša.",
            "e2a_delete_folder_permanent" to "Fotky a videá priamo v priečinku „%s“ sa vymažú natrvalo.",
            "e2a_delete_locked_skipped" to "Zamknuté priečinky sa vynechajú.",
            "e2a_delete_subfolders_stay" to "Podpriečinky ostanú.",
            "e2a_delete_empty_folder" to "Prázdny priečinok sa potom vymaže.",
            "e2a_delete_virtual_skipped" to "Kôš a Obľúbené sa pri hromadnom mazaní vynechajú.",
            "e2a_clear_favorites_confirmation" to
                "Zrušiť označenie Obľúbené pri všetkých fotkách a videách? Súbory ostanú na mieste.",
            "empty_recycle_bin_confirmation" to "Naozaj chceš vysypať Kôš? Súbory sa stratia natrvalo.",
            "e2a_delete_nothing_virtual" to "Kôš a Obľúbené sa hromadne nemažú. Vyber ich jednotlivo.",
            "e2a_delete_nothing_locked" to "Zamknuté priečinky sa hromadne nemažú. Vyber ich jednotlivo.",
            "e2a_delete_nothing_virtual_locked" to
                "Kôš, Obľúbené a zamknuté priečinky sa hromadne nemažú. Vyber ich jednotlivo.",
            // IndexStartFlow (A34): presná veta, keď spracovanie už beží
            "e2a_index_already_running" to "Spracovanie už beží. Spustí sa len to, čo ešte nebeží.",
            "e2a_index_detail_process_all" to "Spracovať všetko",
            "e2a_pc_server_copy" to "Kopírovať adresu",
            // krok 3 E2a: jedna vec, jedno meno
            "select_all" to "Vybrať všetko",
            "loading" to "Načítavam…",
            "search" to "Hľadať",
            "search_folders" to "Hľadať priečinky",
            "switch_to_file_search" to "Hľadať v knižnici",
            "search_all_files" to "Na karte Priečinky hľadať v knižnici (inak pole filtruje priečinky)",
            // A43: nápoveda poľa v hornej lište
            "e1a_search_hint_library" to "Hľadať v knižnici",
            "e1a_search_hint_search_tab" to "Osoba, miesto, text alebo predmet",
            "map_title" to "Miesta",
            "map_action" to "Zobraziť na mape",
            "e2a_filter_docs" to "Druh dokumentu",
            "e2a_filter_special" to "Druh fotky",
            "e2a_filter_map" to "Čo ukázať na mape",
            "kamera_server_start" to "Spustiť Server pre PC",
            "app_launcher_name" to "Galéria+",
            "delete_empty_folders" to "Vymazať prázdne priečinky po vymazaní ich obsahu",
            "deleting_folder" to "Vymazáva sa priečinok „%s“",
            "e2a_delete_nothing_smart_albums" to "Automatické albumy sa nedajú zmazať. Fotky zmaž priamo v albume.",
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
