package org.fossify.gallery.family

import org.junit.Assert.assertEquals
import org.junit.Assert.assertFalse
import org.junit.Assert.assertNull
import org.junit.Assert.assertTrue
import org.junit.Test

// Snapshot Ľudí po novom spárovaní (kontrola 0.68, nálezy 14, 16, 20): osoby, ktoré ohlásil iný telefón, zmeny
// z času bez spárovaného telefónu a žiadne opakované AssignFace pri každom spárovaní.
class SnapshotRulesTest {
    private val me = "ja"
    private val wife = "manzelka"
    private val noLegacy = LegacyWithheld(emptySet(), 0)
    private val face1 = FaceRef("k1", listOf(RelBox(0.1f, 0.1f, 0.2f, 0.2f)))
    private val face2 = FaceRef("k2", listOf(RelBox(0.3f, 0.3f, 0.4f, 0.4f)))

    private fun op(lamport: Long, op: Op, device: String = me) =
        OpEntity("$device-$lamport", device, lamport, op.type, OpCodec.encode(op), 1)

    // Nález 14: babku založil predošlý telefón manželky; vlastný PersonCreate má len dedo. Zadržaná osoba spred
    // 0.68 sa nepočíta, kým ju 0.68 nezverejní novým PersonCreate.
    @Test
    fun ownCreatesCountOnlyCreatesThatLeave() {
        val legacy = LegacyWithheld(setOf("tajna"), cutoff = 10)
        val ops = listOf(
            op(3, PersonCreate("dedo", "Dedo")),
            op(5, PersonCreate("tajna", "Tajná")),
            op(12, PersonRename("dedo", "Dedko", "Dedo")),
        )
        assertEquals(setOf("dedo"), SnapshotRules.ownCreates(ops, legacy))
        val republished = ops + op(20, PersonCreate("tajna", "Tajná"))
        assertEquals(setOf("dedo", "tajna"), SnapshotRules.ownCreates(republished, legacy))
    }

    // Kontrola línie: babku ohlási nový PersonCreate len s tvárou z povoleného priečinka. Osobu, ktorú založil iný
    // telefón a tu má tváre len v zamknutom priečinku, ďalší nový telefón (napr. dcérin) nedostane.
    @Test
    fun announcedOnlyPublishedPersonWithAllowedFaceAndWithoutOwnCreate() {
        assertEquals("babka", SnapshotRules.announced("babka", setOf("dedo")) { true })
        assertNull(SnapshotRules.announced("x", setOf("dedo")) { false })
        assertNull(SnapshotRules.announced("dedo", setOf("dedo")) { true }) // vlastný PersonCreate už odíde
        assertNull(SnapshotRules.announced(null, emptySet()) { true }) // nezverejnená osoba
    }

    // Nález 16: babku založila manželka, ja som ju premenoval bez spárovaného telefónu → meno, ktoré pozná druhý
    // telefón, je „Babka“ (jej PersonCreate), takže snapshot pošle premenovanie.
    @Test
    fun loggedNameIncludesOtherPhonesOps() {
        val ops = listOf(
            op(4, PersonCreate("babka", "Babka"), wife),
            op(2, PersonCreate("dedo", "Dedo")),
        )
        val versions = mapOf("babka" to NameVersion(4, wife), "dedo" to NameVersion(2, me))
        val logged = SnapshotRules.loggedNames(ops, versions)
        assertEquals("Babka", logged["babka"])
        assertEquals("Dedo", logged["dedo"])
        assertFalse(logged.containsKey("teta"))
    }

    // súbežné premenovanie z druhého telefónu skončilo ako návrh (verzia mena ostala moja) → nepreberie sa ako
    // „známe meno“, snapshot ho neprebije vlastným menom
    @Test
    fun loggedNameFollowsNameVersionNotNewestProposal() {
        val ops = listOf(
            op(2, PersonCreate("babka", "Babka")),
            op(6, PersonRename("babka", "Stará mama", "Babka"), wife),
            op(5, PersonRename("babka", "Babička", "Babka")),
        )
        val logged = SnapshotRules.loggedNames(ops, mapOf("babka" to NameVersion(5, me)))
        assertEquals("Babička", logged["babka"])
        // bez verzie (napr. prepojenie rovnakého mena) posledné meno podľa poradia op-logu
        assertEquals("Stará mama", SnapshotRules.loggedNames(ops, emptyMap())["babka"])
    }

    // Nález 16: zlúčenia bez spárovaného telefónu (merge_log) – aj cez reťaz zlúčení; už ohlásené, vrátené
    // a osoby bez rodinného UUID sa vynechajú
    @Test
    fun missingMergesFollowChainAndSkipKnown() {
        val existing = setOf(3L, 7L, 9L)
        val uuids = mapOf(1L to "u1", 2L to "u2", 4L to "u4", 7L to "u7", 8L to "u8")
        val merges = listOf(
            1L to 2L, // 2 neskôr zlúčená do 3
            2L to 3L,
            4L to 5L, // 5 zanikla inak (zmazaná) → cieľ sa nedá určiť
            7L to 3L, // vrátené zlúčenie: 7 znova existuje
            8L to 9L, // už ohlásené vlastným PersonMerge
            6L to 9L, // bez rodinného UUID
        )
        val result = SnapshotRules.missingMerges(merges, { it in existing }, { uuids[it] }, setOf("u8"))
        assertEquals(listOf(1L to 3L, 2L to 3L), result)
    }

    // Nález 20: AssignFace, ktoré už nesie vlastný op-log, snapshot nezapíše znova; preradenie, odobratie,
    // zlúčenie aj zadržané staré operácie sa zohľadnia
    @Test
    fun assignedInLogKeepsLatestOwnAssignment() {
        val ops = listOf(
            op(1, AssignFace(face1, "a", true)),
            op(2, AssignFace(face1, "b", true)), // preradenie
            op(3, AssignFace(face2, "a", true)),
            op(4, UnassignFace(face2, "a")), // „toto nie je on“
            op(5, AssignFace(face2, "c", false)), // automatické sa nepočíta
        )
        val inLog = SnapshotRules.assignedInLog(ops, noLegacy, emptyMap())
        assertEquals(mapOf(face1 to "b"), inLog)
    }

    @Test
    fun assignedInLogResolvesOwnMergesAndSkipsWithheld() {
        val ops = listOf(op(1, AssignFace(face1, "a", true)), op(2, AssignFace(face2, "tajna", true)))
        // a zlúčená do b, b do c: priradenie platí pre dnešnú osobu c (PersonMerge ho druhému telefónu prenesie)
        val aliases = mapOf("a" to "b", "b" to "c")
        val legacy = LegacyWithheld(setOf("tajna"), cutoff = 10)
        assertEquals(mapOf(face1 to "c"), SnapshotRules.assignedInLog(ops, legacy, aliases))
    }

    @Test
    fun resolveStopsOnCycle() {
        assertEquals("x", SnapshotRules.resolve("x", emptyMap()))
        val cycle = mapOf("a" to "b", "b" to "a")
        assertTrue(SnapshotRules.resolve("a", cycle) in setOf("a", "b"))
    }
}
