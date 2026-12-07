package org.fossify.gallery.activities

import android.app.Activity
import android.content.Context
import android.text.SpannableStringBuilder
import android.text.Spanned
import android.text.TextPaint
import android.text.method.LinkMovementMethod
import android.text.style.ClickableSpan
import android.text.style.UnderlineSpan
import android.view.View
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
import org.fossify.gallery.clip.DescribedPage
import org.fossify.gallery.clip.DescriptionNotice
import org.fossify.gallery.clip.MoreLead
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

    // mriežka hľadania: položky, cesty fotiek v zobrazenom poradí (pre prehliadač), koľko zhôd podľa
    // popisu ostalo za „Zobraziť ďalšie" a či sú nad oddielom presné zhody
    class Grid(val items: ArrayList<ThumbnailItem>, val page: DescribedPage, val hasExact: Boolean) {
        val paths: ArrayList<String> = items.mapNotNullTo(ArrayList()) { (it as? Medium)?.path }
    }

    // Položky mriežky (volať na pozadí): presné zhody zoskupené podľa nastavení (dátum) ako doteraz, pod nimi
    // oddiel „Podobné podľa popisu" v poradí podobnosti — isté, za nimi „Menej isté" (DescribedPlan),
    // a k tomu `extra` dávok rozbalených cez „Zobraziť ďalšie". Pri vodorovnom posúvaní nadpisy oddielov nie sú.
    fun gridItems(
        context: Context,
        result: SmartSearchResult,
        media: List<ThumbnailItem>,
        text: String,
        groupPath: String,
        extra: Int,
        accept: (Medium) -> Boolean = { true },
    ): Grid {
        val parts = result.splitForGrid(media, text) { item ->
            (item as? Medium)?.takeIf(accept)?.let { it.path to it.name }
        }
        val exact = parts.exact.filterIsInstanceTo(ArrayList<Medium>())
        val grouped = MediaFetcher(context).groupMedia(exact, groupPath)
        val sections = !context.config.scrollHorizontally
        val header = if (sections) ThumbnailSection(context.getString(R.string.hladanie_described_header)) else null
        val lessSure = if (sections) ThumbnailSection(context.getString(R.string.hladanie_less_sure_header)) else null
        val page = parts.plan.page(extra)
        val items = ArrayList(parts.compose<ThumbnailItem>(grouped, header, lessSure, page) { it })
        return Grid(items, page, exact.isNotEmpty())
    }

    // čo povedať v riadku stavu (volať na pozadí — zisťuje, či je stiahnutý viacjazyčný model); grid = už
    // vypočítaná mriežka (gridItems), jej presné zhody zahŕňajú aj zhodu v názve súboru
    fun notice(context: Context, result: SmartSearchResult, grid: Grid): DescriptionNotice? =
        if (result.namedPerson) null else result.notice(ClipMlModels.present(context), grid.hasExact)

    // Riadok stavu nad výsledkami; ťuk pri chýbajúcom modeli ho stiahne, pri neúplnom indexe spracuje zvyšok,
    // pri neznámom slove ponúkne slovenské hľadanie (sťahovanie cez mobilné dáta až po potvrdení). Na konci
    // ponuka „Zobraziť ďalšie (N)" zhôd podľa popisu (grid.page.remaining), ťuk zavolá onMore. Je tu a nie ako
    // riadok na konci mriežky: mriežka pri vodorovnom posúvaní nadpisy ani riadky mimo fotiek nemá.
    // Jedna ponuka = ťuk kdekoľvek na riadok; dve = každá svoja časť textu.
    fun bindNotice(
        activity: Activity,
        view: TextView,
        notice: DescriptionNotice?,
        grid: Grid? = null,
        onMore: () -> Unit = {},
    ) {
        val parts = listOfNotNull(
            notice?.let { content(activity, it) },
            grid?.takeIf { it.page.remaining > 0 }?.let { moreContent(activity, it.page, it.hasExact) to onMore },
        )
        if (parts.isEmpty()) {
            view.beGone()
            return
        }
        val actions = parts.mapNotNull { it.second }
        val text = SpannableStringBuilder()
        parts.forEach { (part, action) ->
            if (text.isNotEmpty()) text.append(' ')
            val start = text.length
            text.append(part)
            if (actions.size > 1 && action != null) {
                text.setSpan(ActionSpan(action), start, text.length, Spanned.SPAN_EXCLUSIVE_EXCLUSIVE)
            }
        }
        view.text = text
        view.setTextColor(activity.getProperTextColor())
        view.movementMethod = if (actions.size > 1) LinkMovementMethod.getInstance() else null
        when (actions.size) {
            0 -> {
                view.setOnClickListener(null)
                view.isClickable = false
            }

            1 -> view.setOnClickListener { actions.first()() }
            else -> view.setOnClickListener(null)
        }
        view.beVisible()
    }

    // „Zobraziť ďalšie (N)", pri prázdnej prvej dávke s vetou „Nič isté som nenašiel." (nad presnými
    // zhodami „Podľa popisu som nič isté nenašiel.")
    private fun moreContent(activity: Activity, page: DescribedPage, hasExact: Boolean): CharSequence {
        val offer = activity.getString(R.string.hladanie_show_more, page.remaining)
        val lead = when (page.lead(hasExact)) {
            MoreLead.NONE -> ""
            MoreLead.NOTHING -> activity.getString(R.string.hladanie_nothing_sure)
            MoreLead.NOTHING_DESCRIBED -> activity.getString(R.string.hladanie_nothing_sure_described)
        }
        return withOffer(lead, offer)
    }

    // časť riadku stavu s vlastnou akciou (keď má riadok dve ponuky); vzhľad necháva tak, ako je
    private class ActionSpan(private val action: () -> Unit) : ClickableSpan() {
        override fun onClick(widget: View) = action()

        override fun updateDrawState(ds: TextPaint) = Unit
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
        val out = SpannableStringBuilder(text)
        if (text.isNotEmpty()) out.append(' ')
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
