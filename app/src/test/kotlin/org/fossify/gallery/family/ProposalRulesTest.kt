package org.fossify.gallery.family

import org.junit.Assert.assertEquals
import org.junit.Assert.assertNull
import org.junit.Test

// Kontrola 0.68: návrhy „rovnaké meno“ po novom spárovaní (nález 5), zaniknutá moja osoba (17) a prepojenie
// na nezverejnené UUID (18).
class ProposalRulesTest {
    private fun proposal(id: Long, from: String, type: String, state: String = ProposalEntity.STATE_DISMISSED) =
        ProposalEntity(id, from, type, "{}", id, state)

    @Test
    fun sameNameAndMergeProposalsReopenAfterPairingTheSamePhoneAgain() {
        val dismissed = listOf(
            proposal(1, "poco", ProposalType.SAME_NAME),
            proposal(2, "poco", ProposalType.MERGE),
            proposal(3, "poco", ProposalType.RENAME), // zastaraný spor o meno sa nevracia
            proposal(4, "iny", ProposalType.SAME_NAME), // iný telefón
            proposal(5, "poco", ProposalType.SAME_NAME, ProposalEntity.STATE_REJECTED), // rozhodol používateľ
        )
        assertEquals(listOf(1L, 2L), ProposalRules.reopenAfterPairing(dismissed, "poco"))
        assertEquals(emptyList<Long>(), ProposalRules.reopenAfterPairing(dismissed, "nikto"))
    }

    @Test
    fun sameNameFindsAnotherPersonWhenMineIsGone() {
        val persons = mapOf(10L to "Ema", 11L to " ema ", 12L to null)
        assertEquals(10L, ProposalRules.sameNameTarget(10L, "Ema", persons))
        // moja „Ema“ (5) zanikla (zlúčenie/zmazanie): iná s tým istým menom
        assertEquals(11L, ProposalRules.sameNameTarget(5L, "EMA", mapOf(11L to " ema ", 12L to null)))
        // žiadna taká → ich osoba vznikne tu samostatne (FamilyProposals.linkSameName)
        assertNull(ProposalRules.sameNameTarget(5L, "Ema", mapOf(12L to null, 13L to "Jano")))
        assertNull(ProposalRules.sameNameTarget(5L, " ", persons))
    }

    @Test
    fun sameNameLinkSendsMergeOnlyToPublishedUuid() {
        var asked = 0
        val published = { uuid: String? -> { asked++; uuid } }
        // moja osoba ešte nemá UUID → len lokálna mapa (zverejnenie sa ani neskúša)
        assertEquals(SameNameLink.MapTo, ProposalRules.sameNameLink("ich", null, published("x")))
        assertEquals(0, asked)
        assertEquals(SameNameLink.None, ProposalRules.sameNameLink("ich", "ich", published("ich")))
        // moja má len lokálne UUID a tvár len v zamknutom priečinku → žiadny PersonMerge, ich UUID ju nahradí
        assertEquals(SameNameLink.MapTo, ProposalRules.sameNameLink("ich", "moje", published(null)))
        // zverejnená → zlúčenie na UUID, ktoré druhý telefón pozná
        assertEquals(SameNameLink.Merge("moje"), ProposalRules.sameNameLink("ich", "moje", published("moje")))
        assertEquals(SameNameLink.None, ProposalRules.sameNameLink("ich", "moje", published("ich")))
    }
}
