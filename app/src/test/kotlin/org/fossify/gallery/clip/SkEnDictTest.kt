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
        // krok 3: 2. pád množného čísla s vloženým -ie-/-e- (slúchadiel, špagiet, oviec neprešli) a doplnky
        "slúchadiel" to "headphones",
        "špagiet" to "spaghetti",
        "oviec" to "sheep",
        "okien" to "window",
        "vajec" to "egg",
        "sestier" to "sister",
        "hrušiek" to "pear",
        "čerešní" to "cherry",
        "kresiel" to "armchair",
        "mydiel" to "soap",
        "vedier" to "bucket",
        "zrkadiel" to "mirror",
        "ihiel" to "needle",
        "sukien" to "skirt",
        "skiel" to "glass",
        "hniezd" to "nest",
        "jabĺk" to "apple",
        "šteniatok" to "puppy",
        "vareškou" to "wooden spoon",
        "na šmykľavke" to "on playground slide",
        "brečtanom" to "ivy",
        "plastelínou" to "plasticine",
        "cedníkom" to "colander",
        "dudlíka" to "pacifier",
        "kolíkmi" to "clothespins",
        "s fľaškou" to "with baby bottle",
        "sedlom" to "saddle",
        "papiera" to "paper",
        "maškarný ples" to "costume party",
        "pracovné rukavice" to "work gloves",
        "kôš na prádlo" to "laundry basket",
        "list papiera" to "sheet of paper",
        )

        // kľúče s diakritikou: dopyt s diakritikou -> očakávaný preklad (bez diakritiky platí heslo bez nej)
        private val ACCENTED = listOf(
            "šteňa" to "puppy",
            "stena" to "wall",
            "stene" to "wall",
            "šteňaťa" to "puppies",
            "šteniatko" to "puppy",
            "šteniatkom" to "puppy",
            "laň" to "doe",
            "laňou" to "doe",
            "lan" to "rope",
            "pás" to "belt",
            "s pásom" to "with belt",
            "pas" to "passport",
            "luk" to "bow",
            "s lukom" to "with bow",
            "lúk" to "meadow",
            "na lúke" to "on meadow",
            "na luke" to "on meadow",
            "dóm" to "cathedral",
            "dom" to "house",
            "súd" to "courthouse",
            "sud" to "barrel",
            "sál" to "hall",
            "šál" to "scarf",
            "rúž" to "lipstick",
            "ruža" to "rose",
            "ráno" to "morning",
            "drahé auto" to "expensive car",
            "dráha" to "track",
        )

        // celé slová anglického slovníka CLIP (assets/clip/vocab.json, „slovo</w>") — ako ClipEncoder.knowsWord
        private val CLIP_WORDS: Set<String> by lazy {
            val vocab = listOf("src/main/assets/clip/vocab.json", "app/src/main/assets/clip/vocab.json")
                .map { File(it) }.first { it.exists() }.readText(Charsets.UTF_8)
            Regex("\"([^\"\\\\]*)</w>\"\\s*:").findAll(vocab).map { it.groupValues[1] }.toHashSet()
        }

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

    // preklad tak, ako ho robí appka (ClipSearch: slovo celé v slovníku CLIP je anglické)
    private fun app(q: String) = DICT.translate(q) { it in CLIP_WORDS }

    @Test
    fun dictionaryHasEnoughUniqueNormalizedKeys() {
        assertTrue("hesiel: ${DICT.size}", DICT.size >= 3300)
        val keys = FILE.readLines(Charsets.UTF_8).filter { it.isNotBlank() && !it.startsWith("#") }
            .map { it.substringBefore('\t') }
        assertEquals("duplicitné kľúče", keys.size, keys.toSet().size)
        keys.forEach { key ->
            // bez diakritiky, alebo zámerný kľúč s diakritikou (len jedno slovo malými písmenami)
            val plain = key.matches(Regex("[a-z0-9 ]+"))
            val accented = key.matches(Regex("\\p{Ll}+")) && key.any { it.code >= 128 }
            assertTrue("kľúč „$key“ nie je malými písmenami bez diakritiky", plain || accented)
        }
    }

    @Test
    fun additionsFromMeasurementAreTranslated() {
        assertEquals("headphones", tr("slúchadiel").text)
        assertEquals("wooden spoon", tr("vareška").text)
        assertEquals("cutting board", tr("krájacia doska").text)
        assertEquals("playground slide", tr("šmykľavka").text)
        assertEquals("trophy", tr("pohár víťaza").text)
        assertEquals("door lock", tr("zámok na dverách").text)
        assertEquals("field mouse", tr("poľná myš").text)
        assertEquals("pine cone", tr("borovicová šiška").text)
        assertEquals("fruit knife", tr("nožík na ovocie").text)
        // existujúce heslo papier: „paper", nie „paper document" (nožnice na papier)
        assertEquals("paper", tr("papier").text)
        assertEquals("scissors on paper", tr("nožnice na papier").text)
    }

    // šteňa nesmie byť stena: kľúč s diakritikou vyhrá, ale len pre slovo písané s diakritikou
    @Test
    fun accentedKeysWinOnlyForAccentedWords() {
        ACCENTED.forEach { (q, expected) -> assertEquals(q, expected, tr(q).text) }
        assertEquals("wall", tr("stena").text) // „šteňa" bez diakritiky = stena, nerozlíši sa
        assertEquals("puppy", tr("Šteňa").text)
    }

    // Splývajúce dvojice (bod 2): každý kľúč s diakritikou dáva iný preklad než to isté slovo bez diakritiky —
    // inak je zbytočný. Výnimka: lúka (meadow) — kľúč je tu pre 2. pád „lúk", lebo „luk" je bow.
    @Test
    fun accentedKeysSplitACollision() {
        val accented = FILE.readLines(Charsets.UTF_8).filter { it.isNotBlank() && !it.startsWith("#") }
            .map { it.substringBefore('\t') }.filter { key -> key.any { it.code >= 128 } }
        assertTrue(accented.containsAll(listOf("šteňa", "laň", "pás", "lúka")))
        accented.filter { it != "lúka" }.forEach { key ->
            val plain = Normalizer.normalize(key, Normalizer.Form.NFD).replace(Regex("\\p{Mn}+"), "")
            assertTrue("$key = $plain", tr(key).text != tr(plain).text)
        }
        assertEquals("meadow", tr("lúk").text)
    }

    // anglický dopyt z viacerých slov sa neprekladá („red box" nie „red boxing")
    @Test
    fun englishMultiWordQueriesStayEnglish() {
        listOf("red box", "old plane", "wine list").forEach { q ->
            assertEquals(q, q, app(q).text)
            assertTrue(q, app(q).unknown.isEmpty())
        }
        assertEquals("red box", app("Red BOX").text.lowercase())
        // jedno slovo sa nerozlíši — slovenčina má prednosť ako doteraz
        assertEquals("plan", app("plane").text)
        // slovenská predložka/spojka alebo diakritika = slovenský dopyt
        assertEquals("pizza on table", app("pizza na stole").text)
        assertEquals("and dog", app("a dog").text)
        assertEquals("dog on table", app("pes na stole").text)
        assertEquals("house near sea", app("dom pri mori").text)
        assertEquals("in summer", app("v lete").text)
        // čísla nie sú anglické slová
        assertEquals(tr("pes 2024").text, app("pes 2024").text)
    }

    // Slovenské podstatné meno, ktoré je zároveň tokenom CLIP (pes, auto, dom…), s menom alebo značkou, ktorú
    // slovník nepozná („pes max") je slovenský dopyt — preloží sa ako pred pravidlom anglických dopytov.
    @Test
    fun slovakNounWithNameOrBrandIsTranslated() {
        val queries = mapOf(
            "pes max" to "dog max",
            "psa rex" to "dog rex",
            "auto tesla" to "car tesla",
            "dom ikea" to "house ikea",
            "more split" to "sea split",
            "mama anna" to "mother anna",
            "strom bobby" to "tree bobby",
            "kino ford" to "cinema ford",
        )
        queries.forEach { (q, expected) ->
            assertTrue("$q: druhé slovo musí byť tokenom CLIP", q.substringAfter(' ') in CLIP_WORDS)
            assertEquals(q, expected, app(q).text)
            assertEquals(q, tr(q).text, app(q).text)
        }
    }

    // Poistka nálezu kontroly: každé heslo, ktoré je tokenom CLIP a prekladá sa na iné slovo, s neznámym
    // menom („<heslo> max") sa preloží ako bez pravidla anglických dopytov — okrem zámerných anglických
    // homografov, a tie sú všetky naozaj takými heslami (zoznam nemá mŕtve položky).
    @Test
    fun onlyEnglishHomographsKeepSlovakHeadwordUntranslated() {
        assertTrue("max" in CLIP_WORDS)
        val headwords = FILE.readLines(Charsets.UTF_8).filter { it.isNotBlank() && !it.startsWith("#") }
            .map { it.substringBefore('\t') to it.substringAfter('\t') }
            .filter { (k, v) -> k.matches(Regex("[a-z]+")) && k in CLIP_WORDS && v != k && v != "-" }
            .map { it.first }
        val kept = headwords.filter { k -> app("$k max").text != tr("$k max").text }.toSet()
        assertEquals(SkEnDictionary.ENGLISH_HOMOGRAPHS, kept)
        assertTrue(headwords.containsAll(SkEnDictionary.ENGLISH_HOMOGRAPHS))
    }

    // bežné anglické slovo, ktoré je aj heslom slovníka (pen = peň, jar = jar, most = most), dopyt neprezradí
    @Test
    fun englishHomographsStayUndecided() {
        listOf("red pen", "glass jar", "most beautiful", "pole dance").forEach { q ->
            assertEquals(q, q, app(q).text)
            assertTrue(q, app(q).unknown.isEmpty())
        }
    }

    // mená nesmú cez stemmer skončiť ako luk/lúka (bow, meadow); ostanú nepreložené ako doteraz
    @Test
    fun namesAreNotInflectedIntoOtherHeadwords() {
        listOf("Lukáš", "lukas", "Lukáša", "Lukášovi", "Lukášom", "Lucia", "Lucii", "Luciu", "Luciou", "lucy")
            .forEach { q ->
                val tr = tr(q)
                assertEquals(q, q, tr.text)
                assertEquals(q, listOf(q.lowercase()), tr.unknown)
            }
        assertEquals("lukáš on meadow", tr("lukáš na lúke").text)
        assertEquals("Lucia with dog", tr("Lucia s psom").text)
        assertEquals("on meadow", tr("na lúkach").text)
        assertEquals("on meadow", tr("na lukach").text)
        assertEquals("bow", tr("luk").text)
        // tvary prídavného mena drahý nie sú dráha (track)
        listOf("drahých", "drahym", "drahými", "drahého", "drahému", "drahej", "drahom").forEach { q ->
            assertEquals(q, "expensive", tr(q).text)
        }
        assertEquals("track", tr("dráha").text)
    }

    // Poistka bodu 8: pravidlo nezmení preklad žiadneho dopytu benchmarku ani skloňovaného tvaru
    // (s diakritikou aj bez nej) — tr() pravidlo nespustí (bez slovníka CLIP nie je nič jasne anglické).
    @Test
    fun englishRuleKeepsBenchmarkAndFormsTranslations() {
        val all = BENCHMARK + FORMS.map { it.first } + ACCENTED.map { it.first }
        (all + all.map { Normalizer.normalize(it, Normalizer.Form.NFD).replace(Regex("\\p{Mn}+"), "") }).forEach { q ->
            assertEquals(q, tr(q).text, app(q).text)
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
        val map = SkEnDictionary.parse(
            sequenceOf("# komentár", "", "Dalekohlad\tbinoculars", "zle", "a\tand", "A\tx", "Šteňa \tpuppy"),
        )
        // veľké písmená a medzery preč; diakritika ostáva (kľúč s ňou je zámerný)
        assertEquals(mapOf("dalekohlad" to "binoculars", "a" to "and", "šteňa" to "puppy"), map)
    }

    @Test
    fun cleanTextStripsDiacriticsBeforeAsciiFilter() {
        assertEquals("dalekohlad", cleanClipText("ďalekohľad"))
        assertEquals("fotky s mikroskopom", cleanClipText("Fotky s  mikroskopom!"))
        assertEquals("t shirt 2024", cleanClipText("T-shirt 2024"))
    }
}
