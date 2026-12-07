package org.fossify.gallery.family

import org.json.JSONArray
import org.json.JSONException
import org.json.JSONObject

// Spoločná logika výmeny opov pre server aj klienta (obsah zašifrovaných rámcov je JSON).
//
//  /f/hello  req {v, lamport, have, unpair, port}  res {v, lamport, have, unpaired, incompatible}
//  /f/ops    req {since, limit, push:[op…]}         res {ops:[op…], more, have}
//  /f/bundle req packBlob({kind, ref, id}, dáta)    res {ok}
//  /f/ack    req {have}                             res {ok}
// „have“ = najvyšší lamport opov druhej strany, ktoré už mám uložené (od neho pokračuje ďalšia výmena,
// takže prerušená synchronizácia sa obnoví od posledného potvrdeného bodu).
internal class OpExchange(private val db: FamilyDatabase) {

    class Batch(val ops: List<OpEntity>, val more: Boolean)

    // vlastné opy s lamport > since, najviac `limit` (opy s rovnakým lamport sa nedelia)
    fun ownOpsSince(selfId: String, since: Long, limit: Int): Batch {
        // F3 tu doplní snapshot Ľudí po spárovaní a čerstvé odtlačky osôb (aj migráciu osôb spred 0.68)
        FamilyHandlers.beforeOwnOps()
        // osoby spred 0.68 bez tváre z povoleného priečinka: ich staré operácie neodídu (ani pri novom spárovaní);
        // kým migrácia nedobehla, neodíde nič
        val legacy = LegacyPublish.load(db.metaDao()) ?: return Batch(emptyList(), false)
        val own = db.opDao().getOpsSince(selfId, since).mapNotNull { legacy.outgoing(it) }
        val (ops, more) = LamportClock.page(own, since, limit)
        return Batch(ops, more)
    }

    // D1: „have“ druhej strany z hello (najvyšší môj lamport, ktorý už má) → vlastné hodiny aspoň naň
    fun raiseClock(peerHave: Long) {
        if (peerHave > 0) db.metaDao().raiseLamport(peerHave)
    }

    // Uloží opy od peera (len tie, ktoré naozaj patria jemu) a posunie jeho „have“. Vráti počet nových.
    fun storeFromPeer(peer: PeerEntity, ops: List<OpEntity>): Int {
        if (ops.isEmpty()) return 0
        var added = 0
        var maxLamport = peer.lastLamportSeen
        db.runInTransaction(
            Runnable {
                for (op in ops) {
                    if (op.deviceId != peer.deviceId) continue
                    if (db.opDao().insertOp(op.copy(appliedAt = null)) != -1L) added++
                    maxLamport = maxOf(maxLamport, op.lamport)
                }
                db.peerDao().markPeerSeen(peer.deviceId, System.currentTimeMillis(), maxLamport)
                // lamport hodiny: vlastná ďalšia hodnota bude vyššia ako všetko videné
                db.metaDao().nextLamport(maxLamport)
            },
        )
        if (added > 0) FamilyHandlers.opsReceived(peer.copy(lastLamportSeen = maxLamport), added)
        return added
    }

    // aktuálny stav vlastných lamport hodín (len informatívne v hello)
    fun clock(): Long = db.metaDao().get(MetaEntity.KEY_LAMPORT)?.toLongOrNull() ?: 0

    companion object {
        // Verzia protokolu. Nové voliteľné polia (napr. „port“ v hello) verziu nemenia — staršia appka ich ignoruje.
        // Zvýši sa len pri nezlučiteľnej zmene formátu; telefóny s inou verziou sa potom nesynchronizujú
        // (obe strany to kontrolujú v hello) a obrazovka prepojenia vyzve na aktualizáciu.
        const val VERSION = 1
        const val BATCH_LIMIT = 200

        fun compatible(version: Int): Boolean = version == VERSION

        // tvar zoznamu opov je spoločný s zálohou osôb (OpJson)
        fun opsToJson(ops: List<OpEntity>): JSONArray = OpJson.toJson(ops)

        // opy z JSON, deviceId doplní podľa overeného odosielateľa (rámec), nie podľa obsahu
        fun opsFromJson(array: JSONArray?, deviceId: String): List<OpEntity> = OpJson.fromJson(array, deviceId)

        fun parse(bytes: ByteArray): JSONObject? = try {
            JSONObject(String(bytes, Charsets.UTF_8))
        } catch (ignored: JSONException) {
            null
        }

        fun bytes(json: JSONObject): ByteArray = json.toString().toByteArray(Charsets.UTF_8)
    }
}
