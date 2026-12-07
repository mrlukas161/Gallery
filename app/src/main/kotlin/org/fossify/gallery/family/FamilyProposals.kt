package org.fossify.gallery.family

import android.content.Context
import org.fossify.gallery.faces.AssignmentSource
import org.fossify.gallery.faces.ExtrasDatabase
import org.fossify.gallery.faces.FaceAssignmentEntity
import org.fossify.gallery.faces.PeopleDatabase
import org.fossify.gallery.helpers.PersonMerges

// Rozhodnutia o návrhoch z druhého telefónu (lišta a zoznam v Ľuďoch). Volá sa len z pozadia.
// Do people.db/extras.db zapisuje len cez existujúce DAO metódy a len na výslovné rozhodnutie
// používateľa (zmazanie osoby až po ConfirmationDialog v UI).
@Suppress("TooManyFunctions")
class FamilyProposals(context: Context) {
    private val app = context.applicationContext
    private val family = FamilyDatabase.getInstance(app)
    private val people = PeopleDatabase.getInstance(app).PeopleDao()
    private val extras = ExtrasDatabase.getInstance(app).ExtrasDao()

    data class Item(
        val id: Long,
        val proposal: Proposal,
        val fromDeviceId: String,
        val phoneName: String?, // null = telefón už nie je spárovaný
        val createdAt: Long,
    )

    // Otvorené návrhy, ktoré sa dajú zobraziť (nepoškodené); najstaršie prvé.
    fun openItems(): List<Item> {
        val names = HashMap<String, String?>(family.peerDao().getPeers().associate { it.deviceId to it.name })
        return family.proposalDao().getProposals(ProposalEntity.STATE_OPEN).mapNotNull { e ->
            val proposal = OpCodec.decodeProposal(e.type, e.payloadJson) ?: return@mapNotNull null
            // návrhy z obnovy zálohy osôb (F6) nesú popis zálohy namiesto názvu telefónu
            if (PeopleBackupFormat.isBackupDevice(e.fromDeviceId) && !names.containsKey(e.fromDeviceId)) {
                names[e.fromDeviceId] = family.metaDao().get(PeopleBackup.labelKey(e.fromDeviceId))
            }
            Item(e.id, proposal, e.fromDeviceId, names[e.fromDeviceId], e.createdAt)
        }
    }

    // mená lokálnych osôb pre texty návrhov
    fun personNames(): Map<Long, String?> = people.getPersons().associate { it.id to it.name }

    // „Prijať / Prevziať / Zlúčiť / Zmazať aj tu“. Pod FamilyLock: rozhodnutie aj následné aplikovanie
    // odložených operácií nesmie bežať naraz s príjmom zo servera alebo klienta.
    fun accept(item: Item) = familyExclusive {
        acceptOne(item)
        retry()
    }

    // „Zlúčiť všetky s rovnakým menom“: každý návrh rovnakého mena prepojí ich osobu s mojou (nevznikne dvojník)
    fun mergeAllSameName(items: List<Item>) = familyExclusive {
        items.filter { it.proposal is SameNameProposal }.forEach { acceptOne(it) }
        retry()
    }

    private fun acceptOne(item: Item) {
        val persons = personNames()
        when (val p = item.proposal) {
            is RenameProposal -> if (persons.containsKey(p.localId)) {
                people.renamePerson(p.localId, p.theirName)
                // D8: rozhodnutie je nová zmena mena → obe strany dôjdu k rovnakému stavu
                recordRename(p.localId, RenameResolution.onAccept(p))
            }
            is SameNameProposal -> linkSameName(p, persons)
            is MergeProposal -> if (persons.containsKey(p.fromLocalId) && persons.containsKey(p.toLocalId)) {
                // E2: so záznamom na vrátenie (merge_log), skupiny sa presunú tiež
                check(PersonMerges.merge(app, listOf(p.fromLocalId), p.toLocalId)) { "zlúčenie osôb zlyhalo" }
                // vlastné zlúčenie = alias UUID (a druhý telefón sa dozvie, že sme to prijali)
                OpRecorder(app).append(PersonMerge(p.fromUuid, p.toUuid))
            }

            is FaceMoveProposal -> if (persons.containsKey(p.toLocalId)) {
                people.upsertAssignment(
                    FaceAssignmentEntity(
                        p.faceId, p.toLocalId, true, System.currentTimeMillis(), AssignmentSource.FAMILY,
                    )
                )
            }

            is FaceRemoveProposal -> people.rejectFacesForPerson(listOf(p.faceId), p.localId)
            is DeleteProposal -> if (persons.containsKey(p.localId)) {
                people.deletePersonsCompletely(listOf(p.localId))
                extras.removePersonFromGroups(p.localId)
            }
        }
        family.proposalDao().setProposalState(item.id, ProposalEntity.STATE_ACCEPTED)
    }

    // „Ponechať / Ponechať oddelene“ jedného návrhu (aj „rovnaké meno“: ich osoba vznikne ako samostatná)
    fun keep(item: Item) = familyExclusive {
        keepItems(listOf(item))
    }

    // Hromadné „Ponechať všetky“: návrhy rovnakého mena VYNECHÁ (ostanú otvorené) — inak by ku každej osobe
    // vznikol dvojník s rovnakým menom. Na tie je „Zlúčiť všetky s rovnakým menom“ alebo voľba po jednom.
    fun keepAll(items: List<Item>) = familyExclusive {
        keepItems(items.filter { it.proposal !is SameNameProposal })
    }

    private fun keepItems(items: List<Item>) {
        val sink = FamilyLocal(app).sink
        items.forEach { item ->
            val p = item.proposal
            if (p is SameNameProposal) {
                // ich osoba vznikne tu ako samostatná (s rovnakým menom)
                sink.createPerson(ApplyAction.CreatePerson(p.uuid, p.name), null)
            }
            // D8: „ponechať“ moje meno je tiež novšia zmena — inak by telefóny ostali s rôznymi menami. Pošle sa
            // AKTUÁLNE meno (osobu mohol niekto medzičasom premenovať znova), nie meno z čias vzniku návrhu.
            if (p is RenameProposal && !PeopleBackupFormat.isBackupDevice(item.fromDeviceId)) {
                val current = people.getPerson(p.localId)?.name ?: p.myName
                RenameResolution.onKeep(p.copy(myName = current))?.let { recordRename(p.localId, it) }
            }
            family.proposalDao().setProposalState(item.id, ProposalEntity.STATE_REJECTED)
        }
        retry()
    }

    private fun recordRename(localId: Long, op: PersonRename) {
        OpRecorder(app).use { it.personRenamed(localId, op.previousName, op.name) }
    }

    private fun linkSameName(p: SameNameProposal, persons: Map<Long, String?>) {
        // moja osoba mohla medzičasom zaniknúť (zlúčenie, zmazanie): iná s tým istým menom, inak ich osoba vznikne
        // tu ako pri „ponechať oddelene“ (inak by sa nestalo nič a jej operácie by čakali navždy)
        val localId = ProposalRules.sameNameTarget(p.localId, p.name, persons)
        if (localId == null) {
            FamilyLocal(app).sink.createPerson(ApplyAction.CreatePerson(p.uuid, p.name), null)
            return
        }
        val dao = family.familyPersonDao()
        val existing = dao.getPersonByLocalId(localId)?.familyUuid
        OpRecorder(app).use { recorder ->
            when (val link = ProposalRules.sameNameLink(p.uuid, existing) { recorder.publishedUuid(localId) }) {
                // nová mapa, alebo ich UUID nahradí moje nezverejnené (len lokálne) — unique local_person_id
                SameNameLink.MapTo -> dao.upsertPerson(FamilyPersonEntity(p.uuid, localId))
                is SameNameLink.Merge -> recorder.append(PersonMerge(p.uuid, link.toUuid))
                SameNameLink.None -> Unit
            }
        }
    }

    // rozhodnutie mohlo odblokovať odložené operácie (napr. priradenia osoby s rovnakým menom)
    private fun retry() {
        try {
            FamilySync(app).retryPending()
        } catch (ignored: RuntimeException) {
        }
    }
}

// Rozhodnutia o návrhoch bez Androidu (ProposalRulesTest).
object ProposalRules {
    // typy návrhov, ktoré sa po novom spárovaní toho istého telefónu znova otvoria: ich operácia je už aplikovaná,
    // takže by znova nevznikli (osoba z druhého telefónu by sa tu nikdy neobjavila, zlúčenie by sa stratilo)
    private val REOPEN_TYPES = setOf(ProposalType.SAME_NAME, ProposalType.MERGE)

    // id návrhov uzavretých pri zrušení prepojenia s týmto telefónom, ktoré sa majú znova otvoriť
    fun reopenAfterPairing(dismissed: List<ProposalEntity>, deviceId: String): List<Long> = dismissed
        .filter { it.state == ProposalEntity.STATE_DISMISSED && it.fromDeviceId == deviceId && it.type in REOPEN_TYPES }
        .map { it.id }

    // Moja osoba pre „rovnaké meno“: tá z návrhu, ak ešte existuje; inak iná s tým istým menom (ako
    // LocalFamilyState.personByName); null = žiadna (ich osoba vznikne ako samostatná).
    fun sameNameTarget(localId: Long, name: String, persons: Map<Long, String?>): Long? {
        if (persons.containsKey(localId)) return localId
        val wanted = name.trim()
        if (wanted.isEmpty()) return null
        return persons.entries.firstOrNull { it.value?.trim().equals(wanted, ignoreCase = true) }?.key
    }

    // Ako prepojiť ich UUID s mojou osobou. existingUuid = moje rodinné UUID (null = zatiaľ žiadne);
    // published = zverejní moju osobu, ak má tvár z povoleného priečinka (null = nezverejnená).
    // PersonMerge odíde len na UUID, ktoré druhý telefón pozná — inak by ho mal navždy odložený.
    fun sameNameLink(theirUuid: String, existingUuid: String?, published: () -> String?): SameNameLink = when {
        existingUuid == null -> SameNameLink.MapTo
        existingUuid == theirUuid -> SameNameLink.None
        else -> when (val mine = published()) {
            null -> SameNameLink.MapTo
            theirUuid -> SameNameLink.None
            else -> SameNameLink.Merge(mine)
        }
    }
}

sealed interface SameNameLink {
    // ich UUID patrí mojej osobe (lokálna mapa; nič neodchádza)
    data object MapTo : SameNameLink

    // ich UUID sa prepojí na moje zverejnené ako zlúčenie
    data class Merge(val toUuid: String) : SameNameLink

    data object None : SameNameLink
}
