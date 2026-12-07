package org.fossify.gallery.family

// Osoby spred 0.68 (súkromie, spec 2.5). Verzia 0.67 zapisovala vlastný PersonCreate s menom pri každej
// zálohe osôb (aj bez spárovania), takže op-log ho má aj pre osoby, ktoré majú tváre LEN v zamknutých alebo
// vylúčených priečinkoch. Bez migrácie by ich 0.68 brala ako zverejnené (OpRecorder.isPublished) a ich meno,
// premenovanie, zlúčenie, zmazanie aj členstvo v skupine by ďalej odchádzali; pri novom spárovaní (have = 0)
// aj staré PersonCreate z op-logu.
//
// Jednorazová migrácia (bez zmeny schémy family.db, len značky v tabuľke meta): vlastné staré PersonCreate osôb
// bez tváre v povolenom priečinku sa ZADRŽIA. Osoba sa zverejní až novým PersonCreate, keď takú tvár dostane
// (OpRecorder.publishedUuid). Staré operácie s jej UUID (do hranice = lamport hodiny v čase migrácie) neodídu
// nikdy, ani po jej zverejnení. Čistá logika (LegacyPublishTest), DB dodáva OpRecorder a OpExchange.
object LegacyPublish {
    // hodnota = hranica (vlastné lamport hodiny v čase migrácie); bez nej migrácia ešte neprebehla
    private const val KEY_DONE = "f068_legacy_withheld_done"
    private const val KEY_UUIDS = "f068_legacy_withheld"

    // hodnota značky f068_published:<uuid>, ktorú zapísal OpRecorder.isPublished podľa op-logu (publish() zapisuje
    // lamport svojho PersonCreate)
    const val FROM_LOG = "1"

    // null = migrácia ešte neprebehla (vtedy nesmie odísť nič)
    fun load(meta: MetaDao): LegacyWithheld? {
        val cutoff = meta.get(KEY_DONE)?.toLongOrNull() ?: return null
        return LegacyWithheld(PublishRules.decodeSet(meta.get(KEY_UUIDS)), cutoff)
    }

    // Zadržané UUID: vlastný starý PersonCreate, osoba nebola zverejnená cez 0.68 (publish) a nemá tvár
    // z povoleného priečinka (lokálne zaniknutá osoba tiež nie).
    fun withheld(
        ownCreates: Collection<String>,
        published: (String) -> String?,
        hasAllowedFace: (String) -> Boolean,
    ): Set<String> = ownCreates.filterTo(LinkedHashSet()) { uuid ->
        val mark = published(uuid)
        (mark == null || mark == FROM_LOG) && !hasAllowedFace(uuid)
    }

    // Zapíše výsledok migrácie (volať v jednej transakcii family.db). Značky „zverejnené podľa op-logu“
    // zadržaných osôb sa zmažú, inak by ich isPublished brala ako zverejnené.
    fun save(meta: MetaDao, result: LegacyWithheld) {
        result.uuids.forEach { meta.delete(OpRecorder.publishedKey(it)) }
        meta.put(MetaEntity(KEY_UUIDS, PublishRules.encodeSet(result.uuids)))
        meta.put(MetaEntity(KEY_DONE, result.cutoff.toString()))
    }

    // Pozná osobu druhý telefón? Zverejnená cez publish() áno; zadržaná stará nie; inak podľa PersonCreate
    // v op-logu (vlastný alebo z druhého telefónu, nie zo zálohy osôb), výsledok sa zapamätá.
    fun isPublished(meta: MetaDao, uuid: String, legacy: LegacyWithheld, inLog: () -> Boolean): Boolean {
        if (meta.get(OpRecorder.publishedKey(uuid)) != null) return true
        if (uuid in legacy.uuids) return false
        val known = inLog()
        if (known) meta.put(MetaEntity(OpRecorder.publishedKey(uuid), FROM_LOG))
        return known
    }
}

// Výsledok migrácie: zadržané UUID a hranica starých operácií (lamport ≤ cutoff).
data class LegacyWithheld(val uuids: Set<String>, val cutoff: Long) {
    // Vlastná operácia na odoslanie druhému telefónu (formát sa nemení): null = neodíde. Stará operácia so
    // zadržanou osobou neodíde; zo starej skupiny sa zadržaní členovia vynechajú (bez členov neodíde vôbec).
    fun outgoing(e: OpEntity): OpEntity? {
        if (uuids.isEmpty() || e.lamport > cutoff) return e
        val op = OpCodec.decode(e.type, e.payloadJson) ?: return e
        if (op is GroupSet) {
            val members = op.memberUuids.filter { it !in uuids }
            return when {
                members.size == op.memberUuids.size -> e
                members.isEmpty() -> null
                else -> e.copy(payloadJson = OpCodec.encode(op.copy(memberUuids = members)))
            }
        }
        return e.takeIf { personsOf(op).none { it in uuids } }
    }

    private fun personsOf(op: Op): List<String> = when (op) {
        is PersonCreate -> listOf(op.uuid)
        is PersonRename -> listOf(op.uuid)
        is PersonMerge -> listOf(op.fromUuid, op.toUuid)
        is PersonDelete -> listOf(op.uuid)
        is AssignFace -> listOf(op.uuid)
        is UnassignFace -> listOf(op.uuid)
        is AnchorsSet -> listOf(op.uuid)
        is GroupSet, is GroupRename -> emptyList()
    }
}
