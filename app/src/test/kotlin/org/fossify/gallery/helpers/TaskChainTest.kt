package org.fossify.gallery.helpers

import org.junit.Assert.assertEquals
import org.junit.Test

class TaskChainTest {
    // jednoduchá služba: úlohy bežia „asynchrónne", hotovo sa zavolá ručne
    private class Harness(var stopped: Boolean = false, val deny: Set<String> = emptySet()) {
        val started = ArrayList<String>()
        val pending = ArrayList<() -> Unit>()
        var released = 0
        val asked = ArrayList<String>()
        val chain = TaskChain(
            stopped = { stopped },
            allowed = { asked.add(it); it !in deny },
            start = { task, done -> started.add(task); pending.add(done) },
            release = { released++ },
        )

        fun finishCurrent() = pending.removeAt(0).invoke()
    }

    private val tasks = listOf("faces", "clip", "ocr")

    @Test
    fun runsTasksOneAfterAnother() {
        val h = Harness()
        h.chain.run(tasks)
        assertEquals(listOf("faces"), h.started)
        h.finishCurrent()
        assertEquals(listOf("faces", "clip"), h.started)
        h.finishCurrent()
        h.finishCurrent()
        assertEquals(tasks, h.started)
        assertEquals(3, h.released)
    }

    // Zastaviť počas tvárí: tváre sa zastavia a zavolajú hotovo — CLIP ani OCR sa už nespustia,
    // ale všetky tri úlohy sa odpočítajú (služba sa ukončí)
    @Test
    fun stopDuringFirstTaskSkipsTheRest() {
        val h = Harness()
        h.chain.run(tasks)
        h.stopped = true
        h.finishCurrent()
        assertEquals(listOf("faces"), h.started)
        assertEquals(3, h.released)
        // pri zastavenom behu sa pravidlá spracovania ani nepýtajú (nič sa neodloží)
        assertEquals(listOf("faces"), h.asked)
    }

    @Test
    fun stoppedBeforeStartRunsNothing() {
        val h = Harness(stopped = true)
        h.chain.run(tasks)
        assertEquals(emptyList<String>(), h.started)
        assertEquals(3, h.released)
    }

    // úloha, ktorú pravidlá teraz nepustia, sa preskočí a odpočíta, reťaz pokračuje ďalšou
    @Test
    fun deniedTaskIsSkippedAndReleased() {
        val h = Harness(deny = setOf("clip"))
        h.chain.run(tasks)
        h.finishCurrent()
        assertEquals(listOf("faces", "ocr"), h.started)
        assertEquals(2, h.released)
        h.finishCurrent()
        assertEquals(3, h.released)
    }

    // úloha, ktorá skončí hneď (synchrónne, napr. už beží inde), reťaz nezasekne
    @Test
    fun synchronousDoneContinues() {
        val started = ArrayList<String>()
        var released = 0
        TaskChain({ false }, { true }, { task, done -> started.add(task); done() }, { released++ }).run(tasks)
        assertEquals(tasks, started)
        assertEquals(3, released)
    }

    @Test
    fun emptyChainReleasesNothing() {
        val h = Harness()
        h.chain.run(emptyList())
        assertEquals(0, h.released)
    }
}
