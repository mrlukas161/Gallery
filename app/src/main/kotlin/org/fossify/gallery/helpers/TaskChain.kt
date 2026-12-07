package org.fossify.gallery.helpers

// Reťaz úloh spracovania knižnice, ktoré idú jedna po druhej (ťažké úlohy v pevnom poradí, postupný režim).
// Čistá logika bez Android tried (TaskChainTest).
//
// - stopped: beh bol zastavený (tlačidlo Zastaviť, limit Androidu, systém nepustil službu do popredia) —
//   ďalšie úlohy reťaze sa už NESPUSTIA. Predtým zastavené tváre zavolali „hotovo" a reťaz pokojne spustila
//   CLIP a OCR, hoci ich používateľ zastavil.
// - allowed: pravidlá spracovania (batéria, nabíjanie) úlohu teraz pustia? Pýta sa len pri nezastavenom behu.
// - start: spustí úlohu; done zavolá, keď úloha skončí (aj zastavená alebo s chybou).
// - release: zavolá sa PRÁVE RAZ za každú úlohu reťaze — po jej skončení alebo keď sa nespustí —, takže
//   počítadlo bežiacich úloh služby klesne na 0 a služba sa ukončí.
class TaskChain(
    private val stopped: () -> Boolean,
    private val allowed: (String) -> Boolean,
    private val start: (task: String, done: () -> Unit) -> Unit,
    private val release: () -> Unit,
) {
    fun run(tasks: List<String>, from: Int = 0) {
        var i = from
        while (i < tasks.size) {
            val task = tasks[i]
            i++
            if (stopped() || !allowed(task)) {
                release()
                continue
            }
            val next = i
            start(task) {
                release()
                run(tasks, next)
            }
            return
        }
    }
}
