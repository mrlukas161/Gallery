package org.fossify.gallery.clip

// Ľahký slovenský stemmer pre slovník SK -> EN (SkEnDict). Čistá logika bez Androidu (SkStemmerTest).
// Vstup: jedno slovo malými písmenami bez diakritiky. Výstup: kandidáti na heslo v poradí, v akom sa majú
// skúšať — najprv slovo samo, potom po odtrhnutí pádovej koncovky (od najdlhšej) základné tvary:
// „mikroskopom" -> mikroskop, „kalkulackou" -> kalkulacka, „lyzice" -> lyzica, „ziaroviek" -> ziarovka,
// „svetra" -> sveter (pohyblivé e/o), „vtaci" -> vtak. Nepravidelné tvary („psa", „deti") sú priamo v slovníku.
// Poradie je dôležité: jednotné číslo (kmeň, -a, -o, pohyblivá samohláska) pred množným (-e, -y, -i),
// aby „bicykla" našlo bicykel a nie bicykle.
object SkStemmer {
    private const val MIN_STEM = 3

    // od najdlhšej; prázdna koncovka = 2. pád množného čísla bez koncovky („lyzic", „knih")
    private val ENDINGS = listOf(
        "iach", "iami", "ovia",
        "ach", "ami", "eho", "emu", "ych", "ymi", "ich", "imi", "iam", "iou", "iek", "ovi", "och",
        "om", "ou", "ov", "ej", "ym", "im", "mi", "am", "ia", "ie", "iu", "ok", "ii",
        "a", "e", "i", "o", "u", "y",
        "",
    )

    // ženské -ia („v restauracii" -> restauracia) a stredné -ie („namestia" -> namestie) majú prednosť
    private val FIRST = mapOf(
        "ii" to listOf("ia", "ie"),
        "iou" to listOf("ia"),
        "ia" to listOf("ie"),
    )
    private val EARLY = listOf("", "a", "o")
    private val LATE = listOf("e", "y", "i", "ie", "ia")

    // 2. pád množného čísla „-iek"/„-ok": ziaroviek -> ziarovka, vajicok -> vajicko, topanok -> topanky
    private val DIMINUTIVE = setOf("iek", "ok")
    private val DIMINUTIVE_BASES = listOf("ka", "ko", "ky")
    private val MOBILE_VOWELS = listOf("e", "o", "ie")
    private const val VOWELS = "aeiouy"

    // 2. pád množného čísla s vloženým -ie-/-e- medzi poslednými spoluhláskami: slúchadiel -> slúchadla,
    // oviec -> ovca, okien -> okno, vajec -> vajce (a -ie- z predĺženého -e-: špagiet -> špagety). Skúša sa
    // až po všetkých ostatných kandidátoch, takže slovo, ktoré sa prekladalo doteraz, si svoj preklad nechá.
    private val INSERTED_VOWELS = listOf("ie", "e")
    private val INSERTED_BASES = listOf("a", "o", "y", "e")
    private const val INSERTED_MIN_HEAD = 2 // „pier" (perá) by inak dalo predložku „pre"

    fun candidates(word: String): List<String> {
        val out = LinkedHashSet<String>()
        out.add(word)
        for (ending in ENDINGS) {
            // prázdna koncovka ("") = 2. pád množného čísla bez koncovky (lyzic -> lyzica)
            val stem = if (word.endsWith(ending)) word.substring(0, word.length - ending.length) else ""
            if (stem.length >= MIN_STEM) addForms(out, stem, ending)
        }
        addInsertedVowelForms(out, word)
        return out.toList()
    }

    // kmeň + posledná spoluhláska + {a, o, y, e} po odtrhnutí vloženej samohlásky (len medzi dvoma spoluhláskami)
    private fun addInsertedVowelForms(out: MutableSet<String>, word: String) {
        if (word.length < 2 || !isConsonant(word.last())) return
        val body = word.dropLast(1)
        val vowel = INSERTED_VOWELS.firstOrNull { body.endsWith(it) } ?: return
        val head = body.dropLast(vowel.length)
        if (head.length < INSERTED_MIN_HEAD || !isConsonant(head.last())) return
        INSERTED_BASES.forEach { out.add(head + word.last() + it) }
        // -ie- môže byť aj predĺžené -e- základného tvaru: špagiet -> špagety
        if (vowel == "ie") INSERTED_BASES.forEach { out.add(head + "e" + word.last() + it) }
    }

    private fun addForms(out: MutableSet<String>, stem: String, ending: String) {
        FIRST[ending]?.forEach { out.add(stem + it) }
        // -iek/-ok je takmer vždy 2. pád množného čísla od -ka/-ko/-ky, preto tieto tvary pred holým kmeňom:
        // kociek -> kocka (nie koč), šálok -> šálka (nie šál), lyžičiek -> lyžička (nie lyžica). Slovo samo
        // ostáva prvé, takže „potok" či „zámok" sa nemenia.
        if (ending in DIMINUTIVE) DIMINUTIVE_BASES.forEach { out.add(stem + it) }
        EARLY.forEach { out.add(stem + it) }
        // pohyblivá samohláska medzi dvoma spoluhláskami na konci kmeňa: svetr -> sveter, kvietk -> kvietok
        if (isConsonant(stem[stem.length - 1]) && isConsonant(stem[stem.length - 2])) {
            val head = stem.dropLast(1)
            val last = stem.last()
            MOBILE_VOWELS.forEach { out.add(head + it + last) }
        }
        LATE.forEach { out.add(stem + it) }
        // striedanie v 1. páde množného čísla: vtaci -> vtak, mnisi -> mnich
        if (stem.endsWith("c")) out.add(stem.dropLast(1) + "k")
        if (stem.endsWith("s")) out.add(stem.dropLast(1) + "ch")
    }

    private fun isConsonant(c: Char) = c.isLetter() && c !in VOWELS
}
