package org.fossify.gallery.sphere

import java.io.File

/**
 * Ponuka „Rozrobená guľa" a skladanie, ktoré práve beží (čistý Kotlin, bez Androidu; SphereResumeTest).
 * Relácia, ktorá sa skladá, sa nesmie ponúknuť na doskladanie ani zahodiť: skladač by po zmazaní záberov
 * zverejnil čiernu alebo neúplnú guľu.
 */
object SphereResume {
    /**
     * Priečinky relácií, ktoré ponuka vynechá: práve skladaná (Running) a práve zložená (Done sa nastaví skôr,
     * než služba zapíše stitched.txt). Zlyhanú alebo zrušenú reláciu (Failed) treba ponúknuť na doskladanie.
     */
    fun exclude(state: SphereStitchService.State): Set<String> {
        val dir = when (state) {
            is SphereStitchService.State.Running -> state.dir
            is SphereStitchService.State.Done -> state.dir
            else -> return emptySet()
        }
        return if (dir.isEmpty()) emptySet() else setOf(File(dir).absolutePath)
    }

    /** Relácia sa práve skladá alebo zložila – ponuku neukázať, priečinok nemazať. */
    fun isBusy(state: SphereStitchService.State, dir: File): Boolean = dir.absolutePath in exclude(state)

    /**
     * Pri otvorení Sféry: počas skladania sa fotoaparát neotvára, hneď sa ukáže priebeh (nová guľa by sa po
     * „Hotovo" aj tak nezačala skladať, SphereStitchService.start pri behu skončí). Inak výsledok len na
     * vyžiadanie (notifikácia, EXTRA_SHOW_RESULT), keď je čo ukázať.
     */
    fun showResultOnOpen(state: SphereStitchService.State, showResultExtra: Boolean): Boolean =
        state is SphereStitchService.State.Running ||
            showResultExtra && state !is SphereStitchService.State.Idle

    /**
     * Ťuknutie na oznámenie (EXTRA_SHOW_RESULT), keď je Sféra už otvorená (onNewIntent). Rozrobené snímanie
     * (aspoň jeden záber alebo práve ukladaný prvý) sa nesmie bez otázky prerušiť: staré oznámenie
     * „Skladanie zlyhalo" ostáva v lište aj počas snímania novej gule.
     */
    fun showResultOnNewIntent(
        state: SphereStitchService.State,
        showResultExtra: Boolean,
        capturing: Boolean,
    ): Boolean = showResultExtra && state !is SphereStitchService.State.Idle && !capturing
}
