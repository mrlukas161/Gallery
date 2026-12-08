package org.fossify.gallery.conventions

import org.fossify.gallery.activities.main.MoreRows
import org.fossify.gallery.activities.main.MoreRows.Item
import org.junit.Assert.assertEquals
import org.junit.Test
import java.io.File

// karta Viac (e1a-3 bod 1 a 4): odkazy do Nastavení mieria na riadky, ktoré v activity_settings.xml naozaj sú,
// a volajú sa rovnako (ten istý kľúč textu); rozloženie page_more.xml má riadky v poradí tabuľky MoreRows
class MoreRowsSourcesTest {

    private val settings by lazy { XmlScan.elements(File(SourceTree.resDir, "layout/activity_settings.xml")) }
    private val more by lazy { XmlScan.elements(File(SourceTree.resDir, "layout/page_more.xml")) }

    @Test
    fun odkazMieriNaExistujuciRiadokNastaveniSRovnakymNazvom() {
        val violations = MoreRows.settingsRows().mapNotNull { (item, row) ->
            val at = settings.indexOfFirst { it.attrs["android:id"] == "@+id/$row" }
            if (at < 0) return@mapNotNull "$item: riadok $row nie je v activity_settings.xml"
            val depth = settings[at].ancestors.size
            val label = settings.drop(at + 1).takeWhile { it.ancestors.size > depth }
                .firstOrNull { it.attrs["style"] == LABEL_STYLE }?.attrs?.get("android:text")
            val expected = "@string/${stringName(item.title)}"
            if (label == expected) null else "$item: v Nastaveniach má riadok $row názov $label, vo Viac $expected"
        }
        SourceTree.failIfAny("Viac → Nastavenia: riadok chýba alebo sa volá inak", violations)
    }

    @Test
    fun riadkyVRozlozeniVPoradiTabulky() {
        val rowIds = more.filter { it.attrs["style"] == ROW_STYLE }.map { it.attrs["android:id"] }
        assertEquals(Item.entries.map { "@+id/more_${it.name.lowercase()}" }, rowIds)
        val sectionIds = more.filter { it.attrs["style"] == SECTION_STYLE }.map { it.attrs["android:id"] }
        val expected = MoreRows.Section.entries.filter { it.title != null }
            .map { "@+id/more_section_${it.name.lowercase()}" }
        assertEquals(expected, sectionIds)
    }

    @Test
    fun nazvyRiadkovVRozlozeniZTabulky() {
        val violations = Item.entries.mapNotNull { item ->
            val id = "@+id/more_${item.name.lowercase()}_title"
            val text = more.firstOrNull { it.attrs["android:id"] == id }?.attrs?.get("android:text")
            val expected = "@string/${stringName(item.title)}"
            if (text == expected) null else "$item: v page_more.xml $text, v tabuľke $expected"
        }
        SourceTree.failIfAny("Viac: názov riadku v rozložení iný ako v tabuľke", violations)
    }

    // nadpis sekcie a názov riadku nesmú byť ten istý text (dodatok V1: dvakrát „Spracovanie knižnice" pod sebou)
    @Test
    fun nadpisSekcieSaNerovnaNazvuRiadku() {
        val titles = more.filter { it.attrs["android:id"]?.endsWith("_title") == true }
            .associate { it.attrs["android:text"] to it.attrs["android:id"] }
        val violations = more.filter { it.attrs["style"] == SECTION_STYLE }.mapNotNull { section ->
            val text = section.attrs["android:text"]
            titles[text]?.let { "${section.attrs["android:id"]} ($text) = názov riadku $it" }
        }
        SourceTree.failIfAny("Viac: nadpis sekcie má rovnaký text ako názov riadku", violations)
    }

    // popisy riadkov (id končí na _summary) majú mať miesto na dva riadky, nie orezanie na jeden (dodatok V2)
    @Test
    fun popisyRiadkovSaNeorezavajuNaJedenRiadok() {
        val summaries = more.filter { it.attrs["android:id"]?.endsWith("_summary") == true }
        assertEquals(Item.entries.size, summaries.size)
        val violations = summaries.filter { it.attrs["android:maxLines"] == "1" }
            .map { "${it.attrs["android:id"]} (riadok ${it.line}): maxLines=1" }
        SourceTree.failIfAny("Viac: popis riadku orezaný na jeden riadok", violations)
    }

    // meno textu podľa id: appka aj commons (nonTransitiveRClass – každý modul má vlastné R)
    private fun stringName(id: Int): String =
        listOf(org.fossify.gallery.R.string::class.java, org.fossify.commons.R.string::class.java)
            .firstNotNullOf { cls -> cls.fields.firstOrNull { it.getInt(null) == id }?.name }

    private companion object {
        const val LABEL_STYLE = "@style/SettingsTextLabelStyle"
        const val ROW_STYLE = "@style/SettingsHolderTextViewStyle"
        const val SECTION_STYLE = "@style/SettingsSectionLabelStyle"
    }
}
