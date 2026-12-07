package org.fossify.gallery.family

import org.junit.Assert.assertEquals
import org.junit.Assert.assertFalse
import org.junit.Assert.assertNotNull
import org.junit.Assert.assertNull
import org.junit.Assert.assertSame
import org.junit.Assert.assertTrue
import org.junit.Test

// Nález 4 (kontrola 0.68): osoby spred 0.68 s PersonCreate z automatickej zálohy 0.67, ktoré majú tváre len
// v zamknutom priečinku, sa po aktualizácii nesmú brať ako zverejnené a ich staré operácie neodídu.
class LegacyPublishTest {
    private class FakeMeta : MetaDao() {
        val values = HashMap<String, String>()
        override fun get(key: String): String? = values[key]
        override fun put(meta: MetaEntity) {
            values[meta.key] = meta.value
        }

        override fun delete(key: String) {
            values.remove(key)
        }
    }

    private val meta = FakeMeta()
    private val locked = setOf("tajna", "zmazana", "z-logu")

    // ako OpRecorder.legacyWithheld: migrácia len vtedy, keď ešte neprebehla
    private fun legacy(
        cutoff: Long,
        log: List<OpEntity> = emptyList(),
        allowed: (String) -> Boolean = { it !in locked },
    ): LegacyWithheld =
        LegacyPublish.load(meta) ?: run {
            val creates = listOf("tajna", "rodic", "nova068", "z-logu", "zmazana")
            val withheld = LegacyPublish.withheld(creates, { meta.get(OpRecorder.publishedKey(it)) }, allowed)
            val groupOps = log.filter { it.type == OpType.GROUP_SET || it.type == OpType.GROUP_RENAME }
            val result = LegacyWithheld(withheld, cutoff, LegacyPublish.silentRenames(groupOps, withheld))
            LegacyPublish.save(meta, result)
            result
        }

    private fun op(lamport: Long, op: Op) = OpEntity("op$lamport", "ja", lamport, op.type, OpCodec.encode(op), 1)

    private fun isPublished(uuid: String, legacy: LegacyWithheld) =
        LegacyPublish.isPublished(meta, uuid, legacy) { true } // každá má starý vlastný PersonCreate v op-logu

    @Test
    fun oldPersonOnlyInLockedFolderIsWithheldAndOldWithAllowedFaceStaysPublished() {
        meta.put(MetaEntity(OpRecorder.publishedKey("nova068"), "57")) // zverejnená cez publish() v 0.68
        // vývojová 0.68 pred migráciou si ju zapamätala podľa op-logu
        meta.put(MetaEntity(OpRecorder.publishedKey("z-logu"), LegacyPublish.FROM_LOG))
        val legacy = legacy(cutoff = 60)

        assertEquals(setOf("tajna", "z-logu", "zmazana"), legacy.uuids)
        assertFalse(isPublished("tajna", legacy))
        assertFalse(isPublished("z-logu", legacy)) // značka podľa op-logu sa zmazala
        assertFalse(isPublished("zmazana", legacy))
        assertTrue(isPublished("rodic", legacy))
        assertTrue(isPublished("nova068", legacy))
        assertEquals("57", meta.get(OpRecorder.publishedKey("nova068")))
        assertNull(meta.get(OpRecorder.publishedKey("tajna"))) // zadržaná si „zverejnená“ nezapíše
    }

    @Test
    fun migrationRunsOnlyOnce() {
        assertNull(LegacyPublish.load(meta))
        val first = legacy(cutoff = 60)
        assertNotNull(LegacyPublish.load(meta))
        // ďalšie spustenie (iný stav tvárí aj hodín) nič neprepočíta
        val again = legacy(cutoff = 99, allowed = { true })
        assertEquals(first, again)
        assertEquals(first, LegacyPublish.load(meta))
    }

    @Test
    fun newPairingDoesNotSendOldOpsOfWithheldPersons() {
        val log = listOf(
            op(1, PersonCreate("tajna", "Milenka")),
            op(2, PersonCreate("rodic", "Otec")),
            op(3, PersonRename("tajna", "M.", "Milenka")),
            op(4, GroupSet("Rodina", listOf("rodic", "tajna"))),
            op(5, GroupSet("Tajné", listOf("tajna", "zmazana"))),
            op(6, AssignFace(FaceRef("k1", listOf(RelBox(0.1f, 0.1f, 0.3f, 0.3f))), "tajna", true)),
            op(7, PersonMerge("zmazana", "rodic")),
            op(8, AnchorsSet("tajna", "m1", listOf(floatArrayOf(1f, 0f)))),
            op(9, GroupRename("Rodina", "Rodina Novákovci")),
            // skupina len so zadržanými členmi: jej názvy neodídu ani cez staré premenovanie (aj reťazou)
            op(10, GroupRename("Tajné", "Tajné 2")),
            op(11, GroupRename("Tajné 2", "Tajné 3")),
        )
        val legacy = legacy(cutoff = 11, log = log)
        // nové spárovanie: druhý telefón nemá nič (have = 0)
        val (sent, more) = LamportClock.page(log.mapNotNull { legacy.outgoing(it) }, 0, OpExchange.BATCH_LIMIT)
        assertFalse(more)
        assertEquals(listOf(2L, 4L, 9L), sent.map { it.lamport })
        assertEquals("op4", sent[1].opId) // tá istá operácia, len bez zadržaného člena
        assertEquals(GroupSet("Rodina", listOf("rodic")), OpCodec.decode(sent[1].type, sent[1].payloadJson))
        assertTrue(sent.none { it.payloadJson.contains("Milenka") || it.payloadJson.contains("tajna") })
        assertTrue(sent.none { it.payloadJson.contains("Tajné") })
        // výsledok migrácie sa pamätá (OpExchange ho načíta pri každej dávke)
        assertEquals(setOf("op10", "op11"), LegacyPublish.load(meta)?.silentRenames)
    }

    @Test
    fun oldRenameOfGroupKnownToOtherPhoneStillGoes() {
        val log = listOf(
            op(1, GroupSet("Výlet", listOf("rodic", "tajna"))), // odišla s členom „rodic“
            op(2, GroupSet("Výlet", listOf("tajna"))), // neskôr už len zadržaná osoba: názov druhý telefón pozná
            op(3, GroupRename("Výlet", "Výlet 2025")),
            op(4, GroupRename("Cudzia", "Cudzia 2")), // skupinu založil druhý telefón
            op(5, GroupSet("Prázdna", emptyList())),
            op(6, GroupRename("Prázdna", "Prázdna 2")),
            op(7, GroupSet("Tajné", listOf("tajna"))),
            op(8, GroupRename("Tajné", "Výlet 2025")), // aj na známy názov: starý názov „Tajné“ neodíde
        )
        val legacy = legacy(cutoff = 8, log = log)
        assertEquals(setOf("op8"), legacy.silentRenames)
        assertEquals(listOf(1L, 3L, 4L, 5L, 6L), log.mapNotNull { legacy.outgoing(it) }.map { it.lamport })
        // nové premenovanie (nad hranicou) rozhoduje OpRecorder.groupRenamed, migrácia ho nezadrží
        val fresh = OpEntity("op8", "ja", 9, OpType.GROUP_RENAME, OpCodec.encode(GroupRename("A", "B")), 1)
        assertSame(fresh, legacy.outgoing(fresh))
    }

    @Test
    fun personThatGainsAllowedFaceLaterIsPublishedByNewCreateOnly() {
        val legacy = legacy(cutoff = 8)
        assertFalse(isPublished("tajna", legacy))
        // dostala tvár z povoleného priečinka: OpRecorder.publish zapíše nový PersonCreate (lamport nad hranicou)
        val create = op(12, PersonCreate("tajna", "Mária"))
        meta.put(MetaEntity(OpRecorder.publishedKey("tajna"), "12"))
        assertTrue(isPublished("tajna", legacy))
        val rename = op(13, PersonRename("tajna", "Mária N.", "Mária"))
        val old = listOf(op(1, PersonCreate("tajna", "Milenka")), op(3, PersonRename("tajna", "M.", "Milenka")))
        val log = old + create + rename
        assertEquals(listOf(create, rename), log.mapNotNull { legacy.outgoing(it) })
    }

    @Test
    fun withoutWithheldPersonsEverythingGoesAsIs() {
        val legacy = legacy(cutoff = 8, allowed = { true })
        assertTrue(legacy.uuids.isEmpty())
        val e = op(1, PersonCreate("tajna", "Milenka"))
        assertSame(e, legacy.outgoing(e))
    }
}
