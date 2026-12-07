package org.fossify.gallery.helpers

import org.fossify.gallery.services.IndexingService
import org.junit.Assert.assertEquals
import org.junit.Assert.assertFalse
import org.junit.Assert.assertTrue
import org.junit.Test

class IndexOrderTest {
    private val faces = IndexingService.TASK_FACES
    private val geo = IndexingService.TASK_GEO
    private val qr = IndexingService.TASK_QR
    private val ocr = IndexingService.TASK_OCR
    private val phash = IndexingService.TASK_PHASH
    private val clip = IndexingService.TASK_CLIP
    private val faceV2 = IndexingService.TASK_FACE_V2
    private val faceMeta = IndexingService.TASK_FACE_META
    private val reembed = IndexingService.TASK_REEMBED

    // kľúče v IndexOrder musia sedieť s úlohami služby
    @Test
    fun heavyKeysMatchServiceTasks() {
        assertEquals(listOf(faceV2, faces, reembed, faceMeta, clip, ocr), IndexOrder.HEAVY)
    }

    // L1: CLIP pred OCR bez ohľadu na poradie v zozname (dnes rozhodoval, kto prvý načíta model)
    @Test
    fun heavyChainIsFacesThenClipThenOcr() {
        val auto = listOf(faces, geo, qr, ocr, phash, clip)
        assertEquals(listOf(faces, clip, ocr), IndexOrder.heavyChain(auto))
        assertEquals(listOf(geo, qr, phash), IndexOrder.light(auto))
        assertEquals(listOf(faces, clip, ocr), IndexOrder.heavyChain(listOf(ocr, clip, faces)))
    }

    // jednorazové prepočty tvárí si nechajú svoje miesto (v2 pred tvárami, dopĺňanie údajov po nich)
    @Test
    fun oneOffFaceTasksKeepTheirPlace() {
        val auto = listOf(faceV2, faces, faceMeta, geo, qr, ocr, phash, clip)
        assertEquals(listOf(faceV2, faces, faceMeta, clip, ocr), IndexOrder.heavyChain(auto))
        assertEquals(listOf(faces, reembed, clip), IndexOrder.heavyChain(listOf(clip, reembed, faces)))
    }

    // postupný režim: ťažké sa preusporiadajú na svojich miestach, ľahké ostanú, nič sa nestratí
    @Test
    fun sequentialKeepsLightTasksInPlace() {
        val all = listOf(faces, geo, qr, ocr, phash, clip)
        assertEquals(listOf(faces, geo, qr, clip, phash, ocr), IndexOrder.sequential(all))
        assertEquals(listOf(geo, qr), IndexOrder.sequential(listOf(geo, qr)))
        assertEquals(listOf(clip), IndexOrder.sequential(listOf(clip)))
        assertEquals(emptyList<String>(), IndexOrder.sequential(emptyList()))
    }

    @Test
    fun onlyModelTasksAreHeavy() {
        for (task in listOf(faces, ocr, clip, faceV2, faceMeta, reembed)) assertTrue(IndexOrder.isHeavy(task))
        for (task in listOf(geo, qr, phash, IndexingService.TASK_CLIP_ML)) assertFalse(IndexOrder.isHeavy(task))
    }

    // L2: MediaStore od najnovších fotiek (DATE_ADDED zostupne, pri zhode vyššie id)
    @Test
    fun mediaStoreNewestFirst() {
        assertEquals("date_added DESC, _id DESC", IndexOrder.NEWEST_FIRST)
    }
}
