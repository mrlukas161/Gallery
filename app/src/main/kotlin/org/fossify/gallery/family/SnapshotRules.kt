package org.fossify.gallery.family

// Snapshot Ľudí po novom spárovaní (FamilySync.snapshotIfNeeded): čo treba dopísať do op-logu, aby nový (alebo
// znova spárovaný) telefón dostal aktuálny stav. Prenos posiela len VLASTNÉ operácie (od lamport 0) a kým nebol
// spárovaný žiadny telefón, recorder nezapisoval nič. Čistá logika bez Androidu (SnapshotRulesTest), databázy
// dodáva FamilySync.
object SnapshotRules {
    private const val MAX_HOPS = 8

    private val ORDER = compareBy<OpEntity> { it.lamport }.thenBy { it.deviceId }.thenBy { it.opId }

    // UUID osôb s vlastným PersonCreate, ktorý naozaj odíde (zadržané osoby spred 0.68 nie, LegacyPublish).
    // Zverejnenú osobu bez neho (PersonCreate poslal iný telefón, napr. predošlý telefón manželky) snapshot ohlási
    // vlastným PersonCreate, inak ju nový telefón nepozná a všetko o nej (aj celá skupina s ňou) by čakalo navždy.
    fun ownCreates(ownOps: List<OpEntity>, legacy: LegacyWithheld): Set<String> =
        ownOps.filter { legacy.outgoing(it) != null }
            .mapNotNullTo(HashSet()) { (OpCodec.decode(it.type, it.payloadJson) as? PersonCreate)?.uuid }

    // UUID, ktoré snapshot ohlási vlastným PersonCreate: zverejnená osoba (published), ktorej vlastný PersonCreate
    // neodíde, a len s tvárou z povoleného priečinka (spec 2.5). Osoba, ktorú založil iný telefón a tu má tváre
    // len v zamknutom priečinku, sa ďalšiemu telefónu neukáže.
    fun announced(published: String?, ownCreates: Set<String>, hasAllowedFace: () -> Boolean): String? =
        published?.takeIf { it !in ownCreates && hasAllowedFace() }

    // Meno osoby tak, ako ho druhý telefón pozná: z PersonCreate/PersonRename ľubovoľného telefónu, ktoré nastavilo
    // aktuálnu verziu mena (versions = FamilyPersonEntity.nameVersion*), inak posledné podľa poradia op-logu.
    // Súbežné premenovanie z druhého telefónu, ktoré skončilo ako návrh, verziu nemení, takže sa neprebije.
    // UUID bez takej operácie v mape nie je.
    fun loggedNames(ops: List<OpEntity>, versions: Map<String, NameVersion>): Map<String, String?> {
        val latest = HashMap<String, String?>()
        val versioned = HashMap<String, String?>()
        ops.sortedWith(ORDER).forEach { e ->
            val (uuid, name) = when (val op = OpCodec.decode(e.type, e.payloadJson)) {
                is PersonCreate -> op.uuid to op.name
                is PersonRename -> op.uuid to op.name
                else -> return@forEach
            }
            latest[uuid] = name
            val v = versions[uuid]
            if (v != null && v.lamport == e.lamport && v.deviceId == e.deviceId) versioned[uuid] = name
        }
        return latest + versioned
    }

    // Zlúčenia z merge_log (from → to, od najstaršieho), o ktorých druhý telefón nevie: zlúčená osoba už neexistuje,
    // má rodinné UUID a vlastný op-log k nemu nemá PersonMerge (merged = fromUuid vlastných PersonMerge; zlúčenie
    // prebehlo, kým nebol spárovaný žiadny telefón). Cieľ sa dohľadá aj cez ďalšie zlúčenia. Výsledok: (zlúčená
    // osoba, dnešný cieľ); či UUID zlúčenej osoby druhý telefón pozná, rozhodne OpRecorder.personsMerged.
    fun missingMerges(
        merges: List<Pair<Long, Long>>,
        exists: (Long) -> Boolean,
        uuidOf: (Long) -> String?,
        merged: Set<String>,
    ): List<Pair<Long, Long>> {
        val next = HashMap<Long, Long>()
        merges.forEach { (from, to) -> next[from] = to }
        return merges.mapNotNull { (from, to) ->
            val uuid = uuidOf(from)
            if (exists(from) || uuid == null || uuid in merged) return@mapNotNull null
            target(to, next, exists)?.takeIf { it != from }?.let { from to it }
        }.distinct()
    }

    private fun target(to: Long, next: Map<Long, Long>, exists: (Long) -> Boolean): Long? {
        var current = to
        repeat(MAX_HOPS) {
            if (exists(current)) return current
            current = next[current] ?: return null
        }
        return null
    }

    // Ručné priradenia, ktoré už nesie vlastný op-log (nový telefón dostane vlastné operácie od začiatku): tvár →
    // rodinné UUID z poslednej vlastnej operácie s tou tvárou, ktorá naozaj odíde. UUID zlúčenej osoby sa prevedie
    // na dnešné (aliases = vlastné PersonMerge from → to). Snapshot taký AssignFace nezapisuje znova; inak by op-log
    // pri každom spárovaní narástol o všetky ručné tváre a už spárovaný telefón by ich celé spracoval znova.
    fun assignedInLog(
        ownFaceOps: List<OpEntity>,
        legacy: LegacyWithheld,
        aliases: Map<String, String>,
    ): Map<FaceRef, String> {
        val out = HashMap<FaceRef, String>()
        ownFaceOps.sortedWith(ORDER).filter { legacy.outgoing(it) != null }.forEach { e ->
            when (val op = OpCodec.decode(e.type, e.payloadJson)) {
                is AssignFace -> if (op.manual) out[op.face] = resolve(op.uuid, aliases) else out.remove(op.face)
                is UnassignFace -> if (out[op.face] == resolve(op.uuid, aliases)) out.remove(op.face)
                else -> Unit
            }
        }
        return out
    }

    // rodinné UUID cez vlastné zlúčenia (najviac MAX_HOPS krokov, cyklus sa nezacyklí)
    fun resolve(uuid: String, aliases: Map<String, String>): String {
        var current = uuid
        repeat(MAX_HOPS) { current = aliases[current] ?: return current }
        return current
    }
}
