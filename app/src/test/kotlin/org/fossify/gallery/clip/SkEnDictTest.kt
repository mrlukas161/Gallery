package org.fossify.gallery.clip

import org.junit.Assert.assertEquals
import org.junit.Assert.assertFalse
import org.junit.Assert.assertTrue
import org.junit.Test
import java.io.File
import java.text.Normalizer

// Slovník SK -> EN (assets/clip/sk_en.tsv) + stemmer: skloňované tvary, frázy, predložky, nepreložené slová.
class SkEnDictTest {
    companion object {
        private val FILE = listOf("src/main/assets/clip/sk_en.tsv", "app/src/main/assets/clip/sk_en.tsv")
            .map { File(it) }.first { it.exists() }
        private val DICT = SkEnDictionary(SkEnDictionary.parse(FILE.readLines(Charsets.UTF_8).asSequence()))

        // tvar -> očakávaný anglický text pre CLIP (aspoň 60 tvarov, aj dopyty z benchmarku)
        private val FORMS = listOf(
        "s mikroskopom" to "with microscope",
        "mikroskopy" to "microscope",
        "mikroskopov" to "microscope",
        "mikroskopmi" to "microscope",
        "kalkulačkou" to "calculator",
        "kalkulačky" to "calculator",
        "kalkulačiek" to "calculator",
        "lyžice" to "spoon",
        "lyžicou" to "spoon",
        "lyžíc" to "spoon",
        "lyžičkou" to "teaspoon",
        "psa" to "dog",
        "psom" to "dog",
        "so psom" to "with dog",
        "psíkom" to "puppy",
        "mačkou" to "cat",
        "mačiek" to "cats",
        "koňa" to "horse",
        "koňmi" to "horse",
        "vtáci" to "birds",
        "vtáka" to "bird",
        "ďalekohľadom" to "binoculars",
        "ďalekohľady" to "binoculars",
        "žiarovky" to "light bulb",
        "žiarovkou" to "light bulb",
        "žiaroviek" to "light bulb",
        "stromov" to "tree",
        "stromami" to "tree",
        "pod stromom" to "under tree",
        "vlakom" to "train",
        "loďou" to "boat",
        "bicykla" to "bicycle",
        "bicyklom" to "bicycle",
        "lavičke" to "bench",
        "na pláži" to "on beach",
        "pri mori" to "near sea",
        "v lese" to "in forest",
        "ruží" to "rose",
        "s deťmi" to "with children",
        "dieťaťom" to "child",
        "ľuďmi" to "people",
        "chlapca" to "boy",
        "okuliarmi" to "eyeglasses",
        "slúchadlami" to "headphones",
        "nohavíc" to "trousers",
        "nohaviciach" to "trousers",
        "topánok" to "shoe",
        "v plavkách" to "in swimsuit",
        "v reštaurácii" to "in restaurant",
        "na námestí" to "on square",
        "svetra" to "sweater",
        "piesku" to "sand",
        "kvietka" to "little flower",
        "stola" to "table",
        "na stole" to "on table",
        "hrnčekom na kávu" to "coffee mug",
        "fľašou" to "bottle",
        "bicyklovaním" to "cycling",
        "plávaním" to "swimming",
        "s hasiacim prístrojom" to "with fire extinguisher",
        "v kuchyni" to "in kitchen",
        "na posteli" to "on bed",
        "zmrzlinou v kornútku" to "ice cream cone",
        "červenou" to "red",
        "červeného" to "red",
        "v lete" to "in summer",
        "v zime" to "in winter",
        "zámku" to "castle",
        "na lúke" to "on meadow",
        "dáždnikom" to "umbrella",
        "so slnečnými okuliarmi" to "with sunglasses",
        "teplovzdušným balónom" to "hot air balloon",
        "na bicykli" to "on bicycle",
        "v kočíku" to "in baby stroller",
        "pred domom" to "in front of house",
        "za domom" to "behind house",
        "mačky a psy" to "cats and dogs",
        // 2. pád množného čísla -iek/-ok od -ka/-ko má prednosť pred holým kmeňom (koč, šál, lyžica)
        "kociek" to "cube",
        "šálok" to "cup",
        "lyžičiek" to "teaspoon",
        "zastávok" to "bus stop",
        "obálok" to "envelope",
        )

        // slovenské dopyty benchmarku (Caltech-256, COCO, frázy) — diag/benchmark/queries.py
        private val BENCHMARK = listOf(
        "mikroskop", "ďalekohľad", "kalkulačka", "hrnček na kávu", "klávesnica", "počítačová myš", "monitor",
        "okuliare", "hasiaci prístroj", "baterka", "panvica", "hrozno", "hamburger", "hojdacia sieť",
        "ústna harmonika", "slúchadlá", "teplovzdušný balón", "presýpacie hodiny", "zmrzlina v kornútku", "rebrík",
        "maják", "žiarovka", "poštová schránka", "matrac", "mikrovlnka", "huba", "kravata", "sova", "tučniak",
        "palma", "kancelárska spinka", "kočík", "dúha", "chladnička", "skrutkovač", "noty", "ponožky", "špagety",
        "pavúk", "lyžica", "volant", "slnečnica", "injekčná striekačka", "čajník", "plyšový medvedík", "hriankovač",
        "paradajka", "statív", "tričko", "dáždnik", "práčka", "vodopád", "melón", "fúrik", "veterný mlyn",
        "fľaša vína", "xylofón", "ťava", "kaktus", "motýľ", "človek", "bicykel", "auto", "motorka", "lietadlo",
        "autobus", "vlak", "nákladiak", "loď", "semafor", "hydrant", "značka stop", "parkovací automat", "lavička",
        "vták", "mačka", "pes", "kôň", "ovca", "krava", "slon", "medveď", "zebra", "žirafa", "ruksak", "kabelka",
        "kufor", "frisbee", "lyže", "snowboard", "lopta", "šarkan", "bejzbalová pálka", "bejzbalová rukavica",
        "skateboard", "surf", "tenisová raketa", "fľaša", "pohár na víno", "šálka", "vidlička", "nôž", "miska",
        "banán", "jablko", "sendvič", "pomaranč", "brokolica", "mrkva", "párok v rožku", "pizza", "šiška", "torta",
        "stolička", "gauč", "izbová rastlina", "posteľ", "jedálenský stôl", "záchod", "televízor", "notebook", "myš",
        "diaľkový ovládač", "mobil", "rúra na pečenie", "umývadlo", "kniha", "hodiny", "váza", "nožnice", "fén",
        "zubná kefka", "pes na pláži", "mačka na posteli", "dieťa s loptou", "bicykel pri lavičke", "pizza na stole",
        "človek s dáždnikom", "notebook a myš", "vlak na stanici",
        )
    }

    private fun tr(q: String) = DICT.translate(q)

    @Test
    fun dictionaryHasEnoughUniqueNormalizedKeys() {
        assertTrue("hesiel: ${DICT.size}", DICT.size >= 3000)
        val keys = FILE.readLines(Charsets.UTF_8).filter { it.isNotBlank() && !it.startsWith("#") }
            .map { it.substringBefore('\t') }
        assertEquals("duplicitné kľúče", keys.size, keys.toSet().size)
        keys.forEach { key ->
            assertTrue("kľúč „$key“ nie je malými písmenami bez diakritiky", key.matches(Regex("[a-z0-9 ]+")))
        }
    }

    @Test
    fun everydayObjectsAreTranslated() {
        assertEquals("microscope", tr("mikroskop").text)
        assertEquals("binoculars", tr("ďalekohľad").text)
        assertEquals("binoculars", tr("dalekohlad").text)
        assertEquals("calculator", tr("kalkulačka").text)
        assertEquals("spoon", tr("lyžica").text)
        assertEquals("light bulb", tr("žiarovka").text)
        assertEquals("cycling", tr("bicyklovanie").text)
        assertEquals("swimming", tr("plávanie").text)
    }

    @Test
    fun inflectedFormsFindTheEntry() {
        assertTrue(FORMS.size >= 60)
        FORMS.forEach { (form, expected) ->
            val t = tr(form)
            assertEquals(form, expected, t.text)
            assertTrue(form, t.unknown.isEmpty())
        }
    }

    // rozhodnutie z merania (hladanie-meranie.md, bod 6): dopyt bez diakritiky sa preloží rovnako ako s ňou
    @Test
    fun queriesWithoutDiacriticsTranslateTheSame() {
        (BENCHMARK + FORMS.map { it.first }).forEach { q ->
            val plain = Normalizer.normalize(q, Normalizer.Form.NFD).replace(Regex("\\p{Mn}+"), "")
            assertEquals(q, tr(q).text, tr(plain).text)
        }
    }

    @Test
    fun benchmarkQueriesAreFullyTranslated() {
        BENCHMARK.forEach { q -> assertEquals(q, emptyList<String>(), tr(q).unknown) }
        assertEquals("coffee mug", tr("hrnček na kávu").text)
        assertEquals("fire extinguisher", tr("hasiaci prístroj").text)
        assertEquals("dog on beach", tr("pes na pláži").text)
        assertEquals("bicycle near bench", tr("bicykel pri lavičke").text)
    }

    @Test
    fun prepositionsAndConjunctionsAreTranslated() {
        assertEquals("cat on bed", tr("mačka na posteli").text)
        assertEquals("person with umbrella", tr("človek s dáždnikom").text)
        assertEquals("children in swimming pool", tr("deti v bazéne").text)
        assertEquals("ball under table", tr("lopta pod stolom").text)
        assertEquals("car in front of house", tr("auto pred domom").text)
        assertEquals("garden behind house", tr("záhrada za domom").text)
        assertEquals("laptop and computer mouse", tr("notebook a myš").text)
    }

    @Test
    fun unknownWordsAreReportedOnce() {
        val t = tr("Xyzlo s mikroskopom xyzlo")
        assertEquals(listOf("xyzlo"), t.unknown)
        assertEquals("Xyzlo with microscope xyzlo", t.text)
        // čísla a samotné predložky nie sú „nepreložené slová"
        assertTrue(tr("auto 2024").unknown.isEmpty())
    }

    @Test
    fun englishWordsAreNotUnknown() {
        val english = setOf("microscope", "telescope")
        assertTrue(DICT.translate("microscope") { it in english }.unknown.isEmpty())
        assertEquals("microscope", DICT.translate("microscope") { it in english }.text)
        // slovo s diakritikou nie je anglické, aj keby jeho kľúč bez diakritiky bol v slovníku CLIP
        assertEquals(listOf("mikroskóp2"), DICT.translate("mikroskóp2") { true }.unknown)
        assertFalse(DICT.translate("xyzlo").unknown.isEmpty())
    }

    @Test
    fun parseSkipsCommentsAndNormalizesKeys() {
        val map = SkEnDictionary.parse(sequenceOf("# komentár", "", "Ďalekohľad\tbinoculars", "zle", "a\tand", "A\tx"))
        assertEquals(mapOf("dalekohlad" to "binoculars", "a" to "and"), map)
    }

    @Test
    fun cleanTextStripsDiacriticsBeforeAsciiFilter() {
        assertEquals("dalekohlad", cleanClipText("ďalekohľad"))
        assertEquals("fotky s mikroskopom", cleanClipText("Fotky s  mikroskopom!"))
        assertEquals("t shirt 2024", cleanClipText("T-shirt 2024"))
    }
}
