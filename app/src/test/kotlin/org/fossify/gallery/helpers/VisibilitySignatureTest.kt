package org.fossify.gallery.helpers

import org.junit.Assert.assertEquals
import org.junit.Assert.assertNotEquals
import org.junit.Test

// brana069 krok 2 bod 1: podpis viditeľnosti, ktorý hlavná obrazovka porovná pri návrate a pri prepnutí karty.
// Mení sa pri každej zmene zamknutých, vylúčených a zahrnutých priečinkov a pri zmene .nomedia; poradie tých
// istých priečinkov ho nemení a dve rôzne nastavenia nikdy nedajú ten istý text.
class VisibilitySignatureTest {
    private val root = "/storage/emulated/0"
    private val locked = setOf("$root/DCIM/Doklady")
    private val excluded = setOf("$root/Pictures/Scr", "$root/WhatsApp")
    private val included = setOf("$root/WhatsApp/Media")

    private fun sig(
        locked: Set<String> = this.locked,
        excluded: Set<String> = this.excluded,
        included: Set<String> = this.included,
        noMedia: Int = 0,
    ) = Visibility.signatureOf(locked, excluded, included, noMedia)

    @Test
    fun meniSaPriKazdejZmene() {
        val base = sig()
        assertNotEquals("pridaný vylúčený", base, sig(excluded = excluded + "$root/Download"))
        assertNotEquals("odobratý vylúčený", base, sig(excluded = excluded - "$root/WhatsApp"))
        assertNotEquals("pridaný zahrnutý", base, sig(included = included + "$root/Pictures/Scr/A"))
        assertNotEquals("odobratý zahrnutý", base, sig(included = emptySet()))
        assertNotEquals("pridaný zamknutý", base, sig(locked = locked + "$root/DCIM/Camera"))
        assertNotEquals("odobratý zamknutý", base, sig(locked = emptySet()))
        assertNotEquals("zmena .nomedia", base, sig(noMedia = 1))
    }

    @Test
    fun poradieNemeni() {
        val reversed = LinkedHashSet(excluded.reversed())
        assertEquals(sig(), sig(excluded = reversed))
        assertEquals(sig(), sig(locked = LinkedHashSet(locked), included = LinkedHashSet(included)))
    }

    // tá istá cesta v inej množine, rozdelenie medzi množiny, spojenie ciest – vždy iný text
    @Test
    fun rozneMnozinyNedajuRovnakyText() {
        val a = "$root/A"
        val b = "$root/B"
        val cases = listOf(
            sig(locked = setOf(a), excluded = emptySet(), included = emptySet()),
            sig(locked = emptySet(), excluded = setOf(a), included = emptySet()),
            sig(locked = emptySet(), excluded = emptySet(), included = setOf(a)),
            sig(locked = emptySet(), excluded = setOf(a, b), included = emptySet()),
            sig(locked = setOf(a), excluded = setOf(b), included = emptySet()),
            sig(locked = emptySet(), excluded = setOf(a + b), included = emptySet()),
            sig(locked = emptySet(), excluded = setOf("$a,$b"), included = emptySet()),
            sig(locked = emptySet(), excluded = setOf("$a|I1:$b"), included = emptySet()),
            sig(locked = emptySet(), excluded = setOf(a), included = setOf(b)),
            sig(locked = emptySet(), excluded = setOf(""), included = emptySet()),
            sig(locked = emptySet(), excluded = emptySet(), included = emptySet()),
            sig(locked = emptySet(), excluded = emptySet(), included = emptySet(), noMedia = 1),
            sig(locked = emptySet(), excluded = emptySet(), included = emptySet(), noMedia = 11),
        )
        assertEquals("dve rôzne nastavenia dali ten istý podpis: $cases", cases.size, cases.toSet().size)
    }

    // počítadlo .nomedia: každé zvýšenie zmení podpis
    @Test
    fun pocitadloNomediaSaZvysi() {
        val before = NoMediaChanges.count
        NoMediaChanges.bump()
        assertEquals(before + 1, NoMediaChanges.count)
        assertNotEquals(sig(noMedia = before), sig(noMedia = NoMediaChanges.count))
    }
}
