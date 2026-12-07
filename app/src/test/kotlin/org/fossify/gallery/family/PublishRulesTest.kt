package org.fossify.gallery.family

import org.junit.Assert.assertEquals
import org.junit.Assert.assertFalse
import org.junit.Assert.assertNull
import org.junit.Assert.assertTrue
import org.junit.Test

// Revízia 11/2026 (P1 súkromie): osoba a skupina odídu do druhého telefónu až s tvárou z povoleného priečinka.
class PublishRulesTest {
    private val locked = "/storage/emulated/0/Doklady"
    private val allows: (String) -> Boolean = { !it.startsWith("$locked/") }

    @Test
    fun personOnlyInLockedFolderIsNotPublished() {
        assertFalse(PublishRules.hasAllowedFace(sequenceOf("$locked/a.jpg", "$locked/b.jpg"), allows))
        assertFalse(PublishRules.hasAllowedFace(emptySequence(), allows))
        assertTrue(PublishRules.hasAllowedFace(sequenceOf("$locked/a.jpg", "/storage/emulated/0/DCIM/c.jpg"), allows))
    }

    @Test
    fun allowedFaceStopsTheSearchEarly() {
        var checked = 0
        val paths = generateSequence(0) { it + 1 }.map { "/DCIM/$it.jpg" }
        assertTrue(PublishRules.hasAllowedFace(paths) { checked++; true })
        assertEquals(1, checked)
    }

    @Test
    fun groupGoesOnlyWithPublishedMembers() {
        val published = mapOf(1L to "u1", 3L to "u3")
        assertEquals(listOf("u1", "u3"), PublishRules.groupMembers(listOf(1L, 2L, 3L, 1L)) { published[it] })
        // skupina len s osobami zo zamknutého priečinka sa neposiela vôbec (ani jej názov)
        assertNull(PublishRules.groupMembers(listOf(2L, 4L)) { published[it] })
        assertNull(PublishRules.groupMembers(emptyList()) { published[it] })
    }

    @Test
    fun removedGroupMembersAreTrackedUntilAddedBack() {
        // Jano bol v skupine (GroupSet), teraz nie je → odobratý
        val removed = PublishRules.removedMembers(setOf("lukas", "jano"), setOf("lukas"), emptySet())
        assertEquals(setOf("jano"), removed)
        // ďalšia zmena skupiny ho nezabudne
        val stillRemoved = PublishRules.removedMembers(setOf("lukas", "maria"), setOf("lukas", "maria"), removed)
        assertEquals(setOf("jano"), stillRemoved)
        // opätovne pridaný vypadne zo zoznamu
        val back = PublishRules.removedMembers(setOf("lukas", "jano"), setOf("lukas", "jano"), removed)
        assertEquals(emptySet<String>(), back)
    }

    // Kontrola 0.68 (nález 15): členovia z odloženého (neaplikovaného) GroupSet druhého telefónu tu v skupine
    // nikdy neboli, takže sa pri lokálnej zmene skupiny nesmú zapísať ako odobratí
    @Test
    fun deferredGroupSetFromOtherPhoneDoesNotCountAsMembership() {
        fun set(id: String, device: String, applied: Long?, vararg members: String) = OpEntity(
            id, device, 1, OpType.GROUP_SET, OpCodec.encode(GroupSet("Rodina", members.toList())), applied,
        )
        val ops = listOf(
            set("o1", "ja", 5, "lukas", "jano"),
            set("o2", "poco", 6, "maria"),
            set("o3", "poco", null, "rodicia", "ema"), // čaká na návrh „rovnaké meno“ (Ema)
            OpEntity("o4", "poco", 2, OpType.GROUP_SET, OpCodec.encode(GroupSet("Iná", listOf("x"))), 7),
        )
        val known = PublishRules.knownMembers(ops, "Rodina", "ja")
        assertEquals(setOf("lukas", "jano", "maria"), known)
        // Lukáš upraví svoju „Rodinu“ (Jano preč): rodičia z čakajúceho GroupSet sa neskôr pridajú
        assertEquals(setOf("jano", "maria"), PublishRules.removedMembers(known, setOf("lukas"), emptySet()))
    }

    // Kontrola 0.68 (nález 19): premenovanie skupiny (aj z druhého telefónu) prenesie odobratých členov
    @Test
    fun renamedGroupKeepsRemovedMembers() {
        val meta = object : MetaDao() {
            val values = HashMap<String, String>()
            override fun get(key: String): String? = values[key]
            override fun put(meta: MetaEntity) {
                values[meta.key] = meta.value
            }

            override fun delete(key: String) {
                values.remove(key)
            }
        }
        meta.put(MetaEntity(OpRecorder.removedKey("Rodina"), "jano"))
        OpRecorder.moveRemovedMembers(meta, "Rodina", "Rodina Novákovci")
        assertNull(meta.get(OpRecorder.removedKey("Rodina")))
        assertEquals(setOf("jano"), PublishRules.decodeSet(meta.get(OpRecorder.removedKey("Rodina Novákovci"))))
        // rovnaký názov ani skupina bez odobratých nič nemenia
        OpRecorder.moveRemovedMembers(meta, "Rodina Novákovci", "Rodina Novákovci")
        OpRecorder.moveRemovedMembers(meta, "Priatelia", "Kamaráti")
        assertEquals(mapOf(OpRecorder.removedKey("Rodina Novákovci") to "jano"), meta.values)
    }

    @Test
    fun setEncodingRoundTrip() {
        val set = setOf("b-uuid", "a-uuid")
        assertEquals("a-uuid,b-uuid", PublishRules.encodeSet(set))
        assertEquals(set, PublishRules.decodeSet(PublishRules.encodeSet(set)))
        assertEquals(emptySet<String>(), PublishRules.decodeSet(null))
        assertEquals(emptySet<String>(), PublishRules.decodeSet(" , "))
    }
}
