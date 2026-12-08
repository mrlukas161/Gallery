package org.fossify.gallery.helpers

import org.fossify.gallery.helpers.IndexStartFlow.Choice
import org.fossify.gallery.helpers.IndexStartFlow.Kind
import org.fossify.gallery.helpers.IndexStartFlow.Model
import org.fossify.gallery.helpers.IndexStartFlow.Request
import org.fossify.gallery.helpers.IndexStartFlow.RowTap
import org.fossify.gallery.helpers.IndexStartFlow.Sentence
import org.fossify.gallery.helpers.IndexStartFlow.ServiceStart
import org.fossify.gallery.helpers.ProcessingPolicy.Profile
import org.fossify.gallery.services.IndexingService
import org.junit.Assert.assertEquals
import org.junit.Assert.assertFalse
import org.junit.Assert.assertTrue
import org.junit.Test

// IndexStartFlow (A5, A11, A34): čo sa pred ručným štartom spracovania opýta – jeden dialóg, tlačidlá a allowMetered,
// s ktorým každé tlačidlo spustí službu.
class IndexStartFlowTest {

    private val all = Request.all()
    private val phash = Request.task(IndexingService.TASK_PHASH)
    private val clip = Request.task(IndexingService.TASK_CLIP)
    private val clipMl = Request.task(IndexingService.TASK_CLIP_ML)
    private val modelOnly = Request.modelOnly()

    /** Jeden riadok tabuľky: vstup → tlačidlá (s allowMetered) a či text hovorí o modeli. */
    private class Row(
        val name: String,
        val request: Request,
        val modelPresent: Boolean,
        val metered: Boolean,
        val profile: Profile,
        val choices: List<Choice>,
        /** Model, o ktorom dialóg hovorí, a jeho veta (null = o modeli nehovorí). */
        val said: Pair<Model, Sentence>?,
    ) {
        val model: Model? get() = said?.first
    }

    private val start = listOf(Choice.START, Choice.CANCEL)
    private val download = listOf(Choice.DOWNLOAD_AND_START, Choice.CANCEL)
    private val threeWay = listOf(Choice.DOWNLOAD_AND_START, Choice.START_WITHOUT_OBJECTS, Choice.CANCEL)

    private val full = Profile.FULL
    private val light = Profile.LIGHT

    // o ktorom modeli a ktorou vetou dialóg hovorí
    private val objectsDownload = Model.OBJECTS to Sentence.MODEL_DOWNLOAD
    private val objectsMetered = Model.OBJECTS to Sentence.MODEL_METERED
    private val objectsMeteredAll = Model.OBJECTS to Sentence.MODEL_METERED_ALL
    private val slovakDownload = Model.SLOVAK to Sentence.MODEL_DOWNLOAD
    private val slovakMetered = Model.SLOVAK to Sentence.MODEL_METERED

    // druh × model × sieť × profil
    private val table = listOf(
        // všetko – plný profil potrebuje model hľadania predmetov
        Row("všetko, model je, Wi-Fi", all, true, false, full, start, null),
        Row("všetko, model je, mobilné", all, true, true, full, start, null),
        Row("všetko, model chýba, Wi-Fi", all, false, false, full, start, objectsDownload),
        Row("všetko, model chýba, mobilné", all, false, true, full, threeWay, objectsMeteredAll),
        // všetko – ľahký profil o modeli nikdy nehovorí, len Spustiť / Zrušiť
        Row("všetko ľahký, model je, Wi-Fi", all, true, false, light, start, null),
        Row("všetko ľahký, model je, mobilné", all, true, true, light, start, null),
        Row("všetko ľahký, model chýba, Wi-Fi", all, false, false, light, start, null),
        Row("všetko ľahký, model chýba, mobilné", all, false, true, light, start, null),
        // jedna úloha bez modelu – profil ani sieť nič nemenia
        Row("podobné, plný, Wi-Fi", phash, false, false, full, start, null),
        Row("podobné, plný, mobilné", phash, false, true, full, start, null),
        Row("podobné, ľahký, mobilné", phash, false, true, light, start, null),
        // jedna úloha s modelom
        Row("predmety, model je, mobilné", clip, true, true, full, start, null),
        Row("predmety, model chýba, Wi-Fi", clip, false, false, full, start, objectsDownload),
        Row("predmety, model chýba, mobilné", clip, false, true, full, download, objectsMetered),
        Row("predmety ľahký, model chýba, mobilné", clip, false, true, light, download, objectsMetered),
        Row("po slovensky, model chýba, Wi-Fi", clipMl, false, false, full, start, slovakDownload),
        Row("po slovensky, model chýba, mobilné", clipMl, false, true, full, download, slovakMetered),
        // chýba len model (TASK_CLIP) – aj v ľahkom profile je to výslovná voľba
        Row("chýba model, Wi-Fi", modelOnly, false, false, full, start, objectsDownload),
        Row("chýba model, mobilné", modelOnly, false, true, full, download, objectsMetered),
        Row("chýba model ľahký, mobilné", modelOnly, false, true, light, download, objectsMetered),
        Row("chýba model, medzitým stiahnutý", modelOnly, true, true, full, start, null),
    )

    @Test
    fun tabulka_tlacidlaAModel() {
        for (row in table) {
            val plan = IndexStartFlow.plan(row.request, row.modelPresent, row.metered, row.profile, running = false)
            assertEquals(row.name, row.choices, plan.choices)
            assertEquals(row.name, row.model, plan.model)
            val modelSentences = plan.sentences.filter { it in MODEL_SENTENCES }
            assertEquals(row.name, listOfNotNull(row.said?.second), modelSentences)
            // najviac jeden dialóg = jedna sada viet; vždy povie, že beží na pozadí a dá sa zastaviť
            assertEquals(row.name, Sentence.BACKGROUND, plan.sentences.last())
            assertEquals(row.name, Choice.CANCEL, plan.choices.last())
        }
    }

    @Test
    fun allowMetered_kazdeTlacidlo() {
        // „Spustiť" posiela VŽDY false (aj pri „všetko" v Nastaveniach); súhlas so sťahovaním cez mobilné dáta dáva
        // len „Stiahnuť a spustiť"; Zrušiť nespustí nič
        assertEquals(false, Choice.START.allowMetered)
        assertEquals(true, Choice.DOWNLOAD_AND_START.allowMetered)
        assertEquals(false, Choice.START_WITHOUT_OBJECTS.allowMetered)
        assertEquals(null, Choice.CANCEL.allowMetered)
        for (row in table) {
            val plan = IndexStartFlow.plan(row.request, row.modelPresent, row.metered, row.profile, running = false)
            val metered = plan.choices.mapNotNull { it.allowMetered }
            when {
                // jedna úloha a „chýba len model": služba EXTRA_ALLOW_METERED ignoruje a beží s true
                // (IndexingService, vetva else) – IndexStartFlow to nemení, len to tu zapisujeme
                row.request.kind != Kind.ALL -> assertTrue(row.name, metered.isNotEmpty())
                // „všetko" na mobilných dátach s chýbajúcim modelom: true len po „Stiahnuť a spustiť"
                row.choices == threeWay -> assertEquals(row.name, listOf(true, false), metered)
                // „všetko" inak (Wi-Fi, stiahnutý model, ľahký profil): Spustiť = false
                else -> assertEquals(row.name, listOf(false), metered)
            }
            // jedna úloha, ktorá potrebuje chýbajúci model, sa na mobilných dátach spustí LEN po „Stiahnuť a spustiť"
            if (row.request.kind != Kind.ALL && row.model != null && row.metered) {
                assertEquals(row.name, listOf(true), metered)
            }
        }
    }

    // E2a D1: „Spustiť bez hľadania predmetov" dá požiadavku s príznakom withoutObjects, ostatné voľby bez neho
    @Test
    fun poziadavka_priznakLenPriSpustitBezHladaniaPredmetov() {
        assertEquals(
            ServiceStart(IndexingService.TASK_ALL, allowMetered = false, withoutObjects = true),
            all.serviceStart(Choice.START_WITHOUT_OBJECTS),
        )
        assertEquals(
            ServiceStart(IndexingService.TASK_ALL, allowMetered = true, withoutObjects = false),
            all.serviceStart(Choice.DOWNLOAD_AND_START),
        )
        assertEquals(
            ServiceStart(IndexingService.TASK_ALL, allowMetered = false, withoutObjects = false),
            all.serviceStart(Choice.START),
        )
        assertEquals(null, all.serviceStart(Choice.CANCEL))
        // každé tlačidlo každého dialógu z tabuľky: príznak má len „Spustiť bez hľadania predmetov"
        for (row in table) {
            val plan = IndexStartFlow.plan(row.request, row.modelPresent, row.metered, row.profile, running = false)
            for (choice in plan.choices) {
                val call = row.request.serviceStart(choice)
                if (choice == Choice.CANCEL) {
                    assertEquals(row.name, null, call)
                    continue
                }
                assertEquals("${row.name} $choice", row.request.task, call?.task)
                assertEquals("${row.name} $choice", choice.allowMetered, call?.allowMetered)
                assertEquals("${row.name} $choice", choice == Choice.START_WITHOUT_OBJECTS, call?.withoutObjects)
            }
        }
        assertFalse(Choice.START.withoutObjects)
        assertFalse(Choice.DOWNLOAD_AND_START.withoutObjects)
        assertFalse(Choice.CANCEL.withoutObjects)
        assertTrue(Choice.START_WITHOUT_OBJECTS.withoutObjects)
    }

    @Test
    fun ulohaSluzby() {
        assertEquals(IndexingService.TASK_ALL, all.task)
        assertEquals(IndexingService.TASK_PHASH, phash.task)
        assertEquals(IndexingService.TASK_CLIP, modelOnly.task)
        assertEquals(Kind.MODEL_ONLY, modelOnly.kind)
        assertEquals(Kind.ONE_TASK, phash.kind)
    }

    @Test
    fun co_saSpusti() {
        fun what(request: Request, profile: Profile) =
            IndexStartFlow.plan(request, true, false, profile, running = false).sentences.first()
        assertEquals(Sentence.WHAT_ALL, what(all, full))
        // ľahký profil vymenúva len to, čo naozaj robí (tváre a miesta)
        assertEquals(Sentence.WHAT_ALL_LIGHT, what(all, light))
        assertEquals(Sentence.WHAT_TASK, what(phash, full))
        assertEquals(Sentence.WHAT_MODEL_ONLY, what(modelOnly, light))
    }

    @Test
    fun beziaceSpracovanie_vetaLenPriVsetkom() {
        for (row in table) {
            for (running in listOf(false, true)) {
                val plan = IndexStartFlow.plan(row.request, row.modelPresent, row.metered, row.profile, running)
                val expected = running && row.request.kind == Kind.ALL
                assertEquals("${row.name}, beží=$running", expected, Sentence.ALREADY_RUNNING in plan.sentences)
                // beh nemení tlačidlá
                assertEquals("${row.name}, beží=$running", row.choices, plan.choices)
            }
        }
    }

    @Test
    fun riadokSpracovania_pocasBehuRozpis() {
        // počas behu ťuk neukáže dialóg štartu, ale rozpis – aj keď chýba len model
        assertEquals(RowTap.DETAIL, IndexStartFlow.rowTap(running = true, clipModelOnly = false))
        assertEquals(RowTap.DETAIL, IndexStartFlow.rowTap(running = true, clipModelOnly = true))
        // mimo behu dialóg štartu: „chýba len model", inak „všetko"
        assertEquals(RowTap.START_MODEL_ONLY, IndexStartFlow.rowTap(running = false, clipModelOnly = true))
        assertEquals(RowTap.START_ALL, IndexStartFlow.rowTap(running = false, clipModelOnly = false))
    }

    @Test
    fun modelPodlaUlohyAProfilu() {
        assertEquals(Model.OBJECTS, IndexStartFlow.modelFor(all, full))
        assertEquals(null, IndexStartFlow.modelFor(all, light))
        assertEquals(Model.OBJECTS, IndexStartFlow.modelFor(modelOnly, light))
        assertEquals(Model.SLOVAK, IndexStartFlow.modelFor(clipMl, light))
        assertEquals(null, IndexStartFlow.modelFor(phash, full))
        assertFalse(
            IndexStartFlow.plan(all, false, true, light, false).sentences.any { it in MODEL_SENTENCES },
        )
    }

    private companion object {
        val MODEL_SENTENCES = setOf(Sentence.MODEL_DOWNLOAD, Sentence.MODEL_METERED, Sentence.MODEL_METERED_ALL)
    }
}
