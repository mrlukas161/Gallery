package org.fossify.gallery.activities

import android.app.Activity
import android.content.Context
import android.text.SpannableStringBuilder
import android.text.Spanned
import android.text.style.UnderlineSpan
import android.widget.TextView
import org.fossify.commons.extensions.beGone
import org.fossify.commons.extensions.beVisible
import org.fossify.commons.extensions.getAlertDialogBuilder
import org.fossify.commons.extensions.getProperTextColor
import org.fossify.commons.extensions.setupDialogStuff
import org.fossify.commons.extensions.toast
import org.fossify.gallery.R
import org.fossify.gallery.clip.ClipMlModels
import org.fossify.gallery.clip.ClipModels
import org.fossify.gallery.clip.DescriptionNotice
import org.fossify.gallery.extensions.config
import org.fossify.gallery.helpers.MediaFetcher
import org.fossify.gallery.helpers.SmartSearchResult
import org.fossify.gallery.models.Medium
import org.fossify.gallery.models.ThumbnailItem
import org.fossify.gallery.models.ThumbnailSection
import org.fossify.gallery.services.IndexingService

// Spoločné časti obrazovky hľadania (SearchActivity, hľadanie v priečinku MediaActivity): mriežka s presnými
// zhodami a oddielom „Podobné podľa popisu" a riadok stavu hľadania podľa popisu nad výsledkami.
internal object SearchScreen {

    // Položky mriežky (volať na pozadí): presné zhody zoskupené podľa nastavení (dátum) ako doteraz, pod nimi
    // oddiel „Podobné podľa popisu" v poradí podobnosti. Pri vodorovnom posúvaní nadpisy oddielov nie sú.
    fun gridItems(
        context: Context,
        result: SmartSearchResult,
        media: List<ThumbnailItem>,
        text: String,
        groupPath: String,
        accept: (Medium) -> Boolean = { true },
    ): ArrayList<ThumbnailItem> {
        val parts = result.splitForGrid(media, text) { item ->
            (item as? Medium)?.takeIf(accept)?.let { it.path to it.name }
        }
        val exact = parts.exact.filterIsInstanceTo(ArrayList<Medium>())
        val grouped = MediaFetcher(context).groupMedia(exact, groupPath)
        val header = if (context.config.scrollHorizontally) {
            null
        } else {
            ThumbnailSection(context.getString(R.string.hladanie_described_header))
        }
        return ArrayList(parts.compose<ThumbnailItem>(grouped, header) { it })
    }

    // čo povedať v riadku stavu (volať na pozadí — zisťuje, či je stiahnutý viacjazyčný model)
    fun notice(context: Context, result: SmartSearchResult): DescriptionNotice? =
        if (result.namedPerson) null else result.notice(ClipMlModels.present(context))

    // riadok stavu nad výsledkami; ťuk pri chýbajúcom modeli ho stiahne, pri neúplnom indexe spracuje zvyšok,
    // pri neznámom slove ponúkne slovenské hľadanie (sťahovanie cez mobilné dáta až po potvrdení)
    fun bindNotice(activity: Activity, view: TextView, notice: DescriptionNotice?) {
        if (notice == null) {
            view.beGone()
            return
        }
        val (text, action) = content(activity, notice)
        view.text = text
        view.setTextColor(activity.getProperTextColor())
        if (action == null) {
            view.setOnClickListener(null)
            view.isClickable = false
        } else {
            view.setOnClickListener { action() }
        }
        view.beVisible()
    }

    private fun content(activity: Activity, notice: DescriptionNotice): Pair<CharSequence, (() -> Unit)?> =
        when (notice) {
            DescriptionNotice.ModelMissing ->
                activity.getString(R.string.hladanie_notice_model_missing) to { downloadClip(activity) }

            is DescriptionNotice.UnknownWords -> {
                val offer: (() -> Unit)? = if (notice.offerMultilingual) {
                    { downloadMultilingual(activity) }
                } else {
                    null
                }
                unknownText(activity, notice) to offer
            }

            // ťuk spracuje zvyšok hneď — pri ľahkom profile alebo prázdnom indexe by sám nedobehol nikdy
            is DescriptionNotice.Incomplete -> withOffer(
                activity.getString(R.string.hladanie_notice_incomplete, notice.indexed, notice.total),
                activity.getString(R.string.hladanie_offer_process),
            ) to { downloadClip(activity) }
        }

    // text riadku + podčiarknutá ponuka (čo spraví ťuk)
    private fun withOffer(text: String, offer: String): CharSequence {
        val out = SpannableStringBuilder(text).append(' ')
        val start = out.length
        out.append(offer)
        out.setSpan(UnderlineSpan(), start, out.length, Spanned.SPAN_EXCLUSIVE_EXCLUSIVE)
        return out
    }

    private fun unknownText(activity: Activity, notice: DescriptionNotice.UnknownWords): CharSequence {
        val quoted = notice.words.joinToString(", ") { "„$it“" }
        val res = if (notice.words.size == 1) {
            R.string.hladanie_notice_unknown_one
        } else {
            R.string.hladanie_notice_unknown_more
        }
        val text = activity.getString(res, quoted)
        return if (notice.offerMultilingual) {
            withOffer(text, activity.getString(R.string.hladanie_offer_multilingual))
        } else {
            text
        }
    }

    // Rovnaká cesta ako Nastavenia → Hľadanie predmetov: stiahne chýbajúci model a spracuje fotky (aj pri
    // ľahkom profile — je to výslovná voľba). Na mobilných dátach sa pred sťahovaním modelu spýta; keď sú
    // modely stiahnuté, nič sa nesťahuje a spustí sa rovno. Používa aj Domov.
    fun downloadClip(activity: Activity) {
        val start = {
            IndexingService.start(activity, IndexingService.TASK_CLIP)
            activity.toast(R.string.indexing_started_bg)
        }
        if (ClipModels.bothPresent(activity)) {
            start()
        } else {
            confirmOnMetered(activity, activity.getString(R.string.a3_clip_size_main), start)
        }
    }

    // rovnaká cesta ako Nastavenia → Hľadanie po slovensky: stiahne viacjazyčný model a zapne ho
    private fun downloadMultilingual(activity: Activity) {
        confirmOnMetered(activity, activity.getString(R.string.a3_clip_size_ml)) {
            activity.getSharedPreferences("galeria_faces", Context.MODE_PRIVATE).edit()
                .putBoolean("clip_ml", true).apply()
            IndexingService.start(activity, IndexingService.TASK_CLIP_ML)
            activity.toast(R.string.clip_ml_downloading)
        }
    }

    // na Wi-Fi rovno, na mobilných dátach až po potvrdení s objemom dát (ako v Nastaveniach)
    private fun confirmOnMetered(activity: Activity, sizeText: String, action: () -> Unit) {
        if (!ClipModels.isMeteredNetwork(activity)) {
            action()
            return
        }
        val pad = (activity.resources.displayMetrics.density * DIALOG_PADDING_DP).toInt()
        val tv = TextView(activity).apply {
            text = activity.getString(R.string.a3_clip_metered_text, sizeText)
            setTextColor(activity.getProperTextColor())
            setPadding(pad, pad, pad, 0)
        }
        activity.getAlertDialogBuilder()
            .setPositiveButton(R.string.a3_clip_metered_download) { _, _ -> action() }
            .setNegativeButton(org.fossify.commons.R.string.cancel, null)
            .apply { activity.setupDialogStuff(tv, this, R.string.a3_clip_metered_title) }
    }

    private const val DIALOG_PADDING_DP = 20
}
