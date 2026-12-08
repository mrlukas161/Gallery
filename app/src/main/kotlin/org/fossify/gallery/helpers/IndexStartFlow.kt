package org.fossify.gallery.helpers

import android.app.Activity
import android.widget.TextView
import org.fossify.commons.extensions.getAlertDialogBuilder
import org.fossify.commons.extensions.getProperTextColor
import org.fossify.commons.extensions.setupDialogStuff
import org.fossify.gallery.R
import org.fossify.gallery.clip.ClipMlModels
import org.fossify.gallery.clip.ClipModels
import org.fossify.gallery.extensions.config
import org.fossify.gallery.services.IndexingService

/**
 * Jedno miesto, ktoré rozhodne, čo sa pred RUČNÝM spustením spracovania knižnice opýtať (A5, A11, A34).
 * Ukáže najviac JEDEN dialóg: čo sa spustí, či a koľko sa bude sťahovať, na mobilných dátach voľby sťahovania.
 * Čistá časť ([plan], [rowTap]) je bez Androidu; Android časť ([start], [isProcessingRunning], [confirmOnMetered])
 * dialóg ukáže a po voľbe spustí [IndexingService].
 *
 * Príklady volania (`activity` = otvorená obrazovka, `onStarted` sa zavolá až po voľbe, ktorá službu spustila):
 * ```
 * // všetko (riadok Spracovanie knižnice, „Spracovať všetko" v rozpise)
 * IndexStartFlow.start(activity, IndexStartFlow.Request.all()) { refreshStatus() }
 * // jedna úloha (napr. Podobné a duplikáty bez indexu)
 * IndexStartFlow.start(activity, IndexStartFlow.Request.task(IndexingService.TASK_PHASH)) { openCompare() }
 * // chýba len model hľadania predmetov (všetko ostatné je spracované) = TASK_CLIP
 * IndexStartFlow.start(activity, IndexStartFlow.Request.modelOnly()) { refreshStatus() }
 * ```
 * Riadok stavu spracovania (Nastavenia, Viac) rozhoduje cez [rowTap]: počas behu rozpis
 * (`org.fossify.gallery.dialogs.IndexDetailDialog.show`), inak [start].
 */
object IndexStartFlow {

    /** Druh ručného štartu. */
    enum class Kind { ALL, ONE_TASK, MODEL_ONLY }

    /** Model hľadania, ktorý úloha potrebuje: hlavný (hľadanie predmetov) alebo viacjazyčný (po slovensky). */
    enum class Model { OBJECTS, SLOVAK }

    /** Vety dialógu v poradí, v akom sa ukážu. */
    enum class Sentence {
        WHAT_ALL, WHAT_ALL_LIGHT, WHAT_TASK, WHAT_MODEL_ONLY,
        MODEL_DOWNLOAD, MODEL_METERED, MODEL_METERED_ALL,
        ALREADY_RUNNING, BACKGROUND,
    }

    /**
     * Tlačidlo dialógu a `allowMetered`, s ktorým spustí službu (null = nespustí nič). Pri jednej úlohe a pri
     * „chýba len model" služba `EXTRA_ALLOW_METERED` ignoruje a beží s true (IndexingService, vetva `else`).
     * [withoutObjects] = vedomá voľba bez hľadania predmetov (`EXTRA_WITHOUT_OBJECTS`): služba ho vtedy v tomto behu
     * vynechá bez chyby (ClipModelPolicy.manualClip).
     */
    enum class Choice(val allowMetered: Boolean?, val withoutObjects: Boolean = false) {
        START(false),
        DOWNLOAD_AND_START(true),
        START_WITHOUT_OBJECTS(false, withoutObjects = true),
        CANCEL(null),
    }

    /** Požiadavka na službu po voľbe v dialógu: úloha a príznaky intentu ([IndexingService.start]). */
    data class ServiceStart(val task: String, val allowMetered: Boolean, val withoutObjects: Boolean)

    /** Čo sa má spustiť: [task] je úloha služby (pri „všetko" TASK_ALL, pri „chýba len model" TASK_CLIP). */
    class Request private constructor(val kind: Kind, val task: String) {
        /** Čo spustí voľba [choice] (null = Zrušiť, nespustí nič). */
        fun serviceStart(choice: Choice): ServiceStart? = choice.allowMetered?.let { allowMetered ->
            ServiceStart(task, allowMetered, choice.withoutObjects)
        }

        companion object {
            fun all() = Request(Kind.ALL, IndexingService.TASK_ALL)

            fun task(task: String) = Request(Kind.ONE_TASK, task)

            fun modelOnly() = Request(Kind.MODEL_ONLY, IndexingService.TASK_CLIP)
        }
    }

    /** Hotový dialóg: vety, tlačidlá (prvé = hlavné, posledné = Zrušiť) a model, o ktorom hovorí (null = nie). */
    data class Plan(val sentences: List<Sentence>, val choices: List<Choice>, val model: Model?)

    /** Čo spraví ťuk na riadok Spracovanie knižnice. */
    enum class RowTap { DETAIL, START_ALL, START_MODEL_ONLY }

    /** Počas behu rozpis (nepýta sa „Spustiť?" na niečo, čo beží, A34), inak štart cez [start]. */
    fun rowTap(running: Boolean, clipModelOnly: Boolean): RowTap = when {
        running -> RowTap.DETAIL
        clipModelOnly -> RowTap.START_MODEL_ONLY
        else -> RowTap.START_ALL
    }

    /** Model, ktorý úloha potrebuje v danom profile (ľahký profil hľadanie predmetov pri „všetko" nespúšťa). */
    fun modelFor(request: Request, profile: ProcessingPolicy.Profile): Model? = when {
        request.kind == Kind.ALL -> Model.OBJECTS.takeIf { profile == ProcessingPolicy.Profile.FULL }
        request.task == IndexingService.TASK_CLIP_ML -> Model.SLOVAK
        request.task == IndexingService.TASK_CLIP -> Model.OBJECTS
        else -> null
    }

    /**
     * Čistá rozhodovacia funkcia. [modelPresent] = model z [modelFor] je stiahnutý, [metered] = mobilné dáta,
     * [running] = spracovanie beží ([isProcessingRunning]).
     */
    fun plan(
        request: Request,
        modelPresent: Boolean,
        metered: Boolean,
        profile: ProcessingPolicy.Profile,
        running: Boolean,
    ): Plan {
        val model = modelFor(request, profile)?.takeIf { !modelPresent }
        val all = request.kind == Kind.ALL
        val what = when {
            all && profile == ProcessingPolicy.Profile.LIGHT -> Sentence.WHAT_ALL_LIGHT
            all -> Sentence.WHAT_ALL
            request.kind == Kind.MODEL_ONLY -> Sentence.WHAT_MODEL_ONLY
            else -> Sentence.WHAT_TASK
        }
        val (modelSentence, choices) = modelPart(model, metered, all)
        val sentences = listOfNotNull(
            what,
            modelSentence,
            Sentence.ALREADY_RUNNING.takeIf { all && running },
            Sentence.BACKGROUND,
        )
        return Plan(sentences, choices + Choice.CANCEL, model)
    }

    /** Veta o chýbajúcom [model] a tlačidlá okrem Zrušiť. */
    private fun modelPart(model: Model?, metered: Boolean, all: Boolean): Pair<Sentence?, List<Choice>> = when {
        model == null -> null to listOf(Choice.START)
        !metered -> Sentence.MODEL_DOWNLOAD to listOf(Choice.START)
        all -> Sentence.MODEL_METERED_ALL to listOf(Choice.DOWNLOAD_AND_START, Choice.START_WITHOUT_OBJECTS)
        else -> Sentence.MODEL_METERED to listOf(Choice.DOWNLOAD_AND_START)
    }

    // --- Android časť ---

    /**
     * Spracovanie beží: služba hlási živý priebeh alebo niektorý indexer beží (A34). Spoločná funkcia pre riadok
     * Spracovanie knižnice v Nastaveniach a vo Viac, riadok „Zastaviť spracovanie" aj bodku na Viac.
     */
    fun isProcessingRunning(): Boolean =
        IndexingService.liveProgress.isNotEmpty() || IndexingService.runningTasks().isNotEmpty()

    /**
     * Ručný štart: ukáže jeden dialóg podľa [plan] a po voľbe inej než Zrušiť spustí službu podľa
     * [Request.serviceStart] (úloha [Request.task], `allowMetered` a `withoutObjects` voľby); potom zavolá
     * [onStarted] (na hlavnom vlákne).
     */
    fun start(activity: Activity, request: Request, onStarted: () -> Unit = {}) {
        val profile = ProcessingPolicy.profileOf(activity.config.processingProfile)
        val present = when (modelFor(request, profile)) {
            Model.OBJECTS -> ClipModels.bothPresent(activity)
            Model.SLOVAK -> ClipMlModels.present(activity)
            null -> true
        }
        val plan = plan(request, present, ClipModels.isMeteredNetwork(activity), profile, isProcessingRunning())
        showDialog(activity, plan, message(activity, request, plan)) { choice ->
            val call = request.serviceStart(choice) ?: return@showDialog
            IndexingService.start(activity, call.task, call.allowMetered, call.withoutObjects)
            onStarted()
        }
    }

    /**
     * Otázka pred sťahovaním modelu na mobilných dátach (ponuky v hľadaní, `SearchScreen`): na Wi-Fi [action]
     * rovno, na mobilných dátach až po potvrdení s objemom dát [sizeText].
     */
    fun confirmOnMetered(activity: Activity, sizeText: String, action: () -> Unit) {
        if (!ClipModels.isMeteredNetwork(activity)) {
            action()
            return
        }
        activity.getAlertDialogBuilder()
            .setPositiveButton(R.string.a3_clip_metered_download) { _, _ -> action() }
            .setNegativeButton(org.fossify.commons.R.string.cancel, null)
            .apply {
                activity.setupDialogStuff(
                    messageView(activity, activity.getString(R.string.a3_clip_metered_text, sizeText)),
                    this,
                    R.string.a3_clip_metered_title,
                )
            }
    }

    private fun showDialog(activity: Activity, plan: Plan, text: String, onChoice: (Choice) -> Unit) {
        val builder = activity.getAlertDialogBuilder()
        val starts = plan.choices.filter { it.allowMetered != null }
        builder.setPositiveButton(BUTTONS.getValue(starts.first())) { _, _ -> onChoice(starts.first()) }
        starts.getOrNull(1)?.let { second ->
            builder.setNeutralButton(BUTTONS.getValue(second)) { _, _ -> onChoice(second) }
        }
        builder.setNegativeButton(org.fossify.commons.R.string.cancel, null)
        activity.setupDialogStuff(messageView(activity, text), builder, R.string.e2a_index_start_title)
    }

    private fun message(activity: Activity, request: Request, plan: Plan): String {
        val modelName = plan.model?.let { activity.getString(MODEL_NAMES.getValue(it)) }.orEmpty()
        val modelSize = plan.model?.let { activity.getString(MODEL_SIZES.getValue(it)) }.orEmpty()
        return plan.sentences.joinToString(" ") { sentence ->
            when (sentence) {
                Sentence.WHAT_TASK -> activity.getString(TASK_TEXTS[request.task] ?: R.string.e2a_index_task_other)
                Sentence.MODEL_DOWNLOAD, Sentence.MODEL_METERED, Sentence.MODEL_METERED_ALL ->
                    activity.getString(SENTENCES.getValue(sentence), modelName, modelSize)

                else -> activity.getString(SENTENCES.getValue(sentence))
            }
        }
    }

    private fun messageView(activity: Activity, text: String): TextView {
        val pad = (activity.resources.displayMetrics.density * DIALOG_PADDING_DP).toInt()
        return TextView(activity).apply {
            this.text = text
            setTextColor(activity.getProperTextColor())
            setPadding(pad, pad, pad, 0)
        }
    }

    private const val DIALOG_PADDING_DP = 20

    private val SENTENCES = mapOf(
        Sentence.WHAT_ALL to R.string.e2a_index_what_all,
        Sentence.WHAT_ALL_LIGHT to R.string.e2a_index_what_all_light,
        Sentence.WHAT_MODEL_ONLY to R.string.e2a_index_what_model_only,
        Sentence.MODEL_DOWNLOAD to R.string.e2a_index_model_download,
        Sentence.MODEL_METERED to R.string.e2a_index_model_metered,
        Sentence.MODEL_METERED_ALL to R.string.e2a_index_model_metered_all,
        Sentence.ALREADY_RUNNING to R.string.e2a_index_already_running,
        Sentence.BACKGROUND to R.string.e2a_index_background,
    )

    private val TASK_TEXTS = mapOf(
        IndexingService.TASK_FACES to R.string.e2a_index_task_faces,
        IndexingService.TASK_OCR to R.string.e2a_index_task_ocr,
        IndexingService.TASK_QR to R.string.e2a_index_task_qr,
        IndexingService.TASK_PHASH to R.string.e2a_index_task_phash,
        IndexingService.TASK_CLIP to R.string.e2a_index_task_clip,
        IndexingService.TASK_CLIP_ML to R.string.e2a_index_task_clip_ml,
    )

    private val MODEL_NAMES = mapOf(
        Model.OBJECTS to R.string.e2a_index_model_objects,
        Model.SLOVAK to R.string.e2a_index_model_slovak,
    )

    private val MODEL_SIZES = mapOf(
        Model.OBJECTS to R.string.a3_clip_size_main,
        Model.SLOVAK to R.string.a3_clip_size_ml,
    )

    private val BUTTONS = mapOf(
        Choice.START to R.string.e2a_index_button_start,
        Choice.DOWNLOAD_AND_START to R.string.e2a_index_button_download,
        Choice.START_WITHOUT_OBJECTS to R.string.e2a_index_button_without_objects,
    )
}
