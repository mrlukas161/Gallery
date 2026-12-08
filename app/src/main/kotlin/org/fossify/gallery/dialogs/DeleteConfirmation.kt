package org.fossify.gallery.dialogs

import android.app.Activity
import android.content.res.Resources
import org.fossify.commons.dialogs.ConfirmationDialog
import org.fossify.commons.extensions.getFilenameFromPath
import org.fossify.commons.extensions.toast
import org.fossify.gallery.R
import org.fossify.gallery.helpers.DeletePolicy.Action
import org.fossify.gallery.helpers.DeletePolicy.Decision
import org.fossify.gallery.helpers.DeletePolicy.Fill
import org.fossify.gallery.helpers.DeletePolicy.Sentence
import org.fossify.gallery.helpers.DeletePolicy.Text

/**
 * Potvrdenie mazania podľa rozhodnutia `DeletePolicy` – jeden `ConfirmationDialog` pre súbory aj priečinky (OD-12,
 * A33). Pri [Action.NOTHING] len krátka hláška bez potvrdenia.
 */
object DeleteConfirmation {

    /**
     * Ukáže potvrdenie a po ňom zavolá [onConfirmed]. [items] = opis vybraných súborov („meno" (veľkosť)
     * alebo „N položiek (veľkosť)"), pri priečinkoch sa nepoužije.
     */
    fun show(activity: Activity, decision: Decision, items: String = "", onConfirmed: () -> Unit) {
        val text = message(activity.resources, decision, items)
        if (decision.action == Action.NOTHING) {
            if (text.isNotEmpty()) activity.toast(text)
            return
        }

        ConfirmationDialog(
            activity,
            message = text,
            positive = positiveButton(decision.action),
            negative = if (decision.action == Action.CLEAR_FAVORITES) {
                org.fossify.commons.R.string.no
            } else {
                org.fossify.commons.R.string.cancel
            },
        ) {
            onConfirmed()
        }
    }

    /** Celý text potvrdenia (vety rozhodnutia za sebou). */
    fun message(resources: Resources, decision: Decision, items: String = ""): String {
        val folderName = decision.folderPaths.firstOrNull()?.getFilenameFromPath().orEmpty()
        return decision.sentences.joinToString(" ") { sentence(resources, it, items, folderName) }
    }

    private fun positiveButton(action: Action): Int = when (action) {
        Action.TO_BIN -> R.string.e2a_delete_button_bin
        Action.PERMANENT -> R.string.e2a_delete_button_permanent
        Action.EMPTY_BIN -> org.fossify.commons.R.string.empty_recycle_bin
        else -> org.fossify.commons.R.string.yes
    }

    private fun sentence(resources: Resources, sentence: Sentence, items: String, folderName: String): String =
        when (sentence.fill) {
            Fill.NONE -> resources.getString(stringId(sentence.text))
            Fill.ITEMS -> resources.getString(stringId(sentence.text), items)
            Fill.FOLDER_NAME -> resources.getString(stringId(sentence.text), folderName)
            Fill.COUNT -> resources.getQuantityString(pluralsId(sentence.text), sentence.count, sentence.count)
        }

    private fun pluralsId(text: Text): Int = when (text) {
        Text.FOLDERS_TO_BIN -> R.plurals.e2a_delete_folders_to_bin
        Text.FOLDERS_PERMANENT -> R.plurals.e2a_delete_folders_permanent
        else -> error("$text nemá tvar s počtom")
    }

    private fun stringId(text: Text): Int = STRINGS[text] ?: error("$text má tvar s počtom")

    private val STRINGS = mapOf(
        Text.FILES_TO_BIN to R.string.e2a_delete_files_to_bin,
        Text.FILES_PERMANENT_IN_BIN to R.string.e2a_delete_files_permanent_in_bin,
        Text.FILES_PERMANENT_BIN_OFF to R.string.e2a_delete_files_permanent_bin_off,
        Text.FOLDER_TO_BIN to R.string.e2a_delete_folder_to_bin,
        Text.FOLDER_PERMANENT to R.string.e2a_delete_folder_permanent,
        Text.LOCKED_SKIPPED to R.string.e2a_delete_locked_skipped,
        Text.SUBFOLDERS_STAY to R.string.e2a_delete_subfolders_stay,
        Text.EMPTY_FOLDER to R.string.e2a_delete_empty_folder,
        Text.EMPTY_FOLDERS to R.string.e2a_delete_empty_folders,
        Text.VIRTUAL_SKIPPED to R.string.e2a_delete_virtual_skipped,
        Text.EMPTY_BIN to org.fossify.commons.R.string.empty_recycle_bin_confirmation,
        Text.CLEAR_FAVORITES to R.string.e2a_clear_favorites_confirmation,
        Text.NOTHING_VIRTUAL to R.string.e2a_delete_nothing_virtual,
        Text.NOTHING_LOCKED to R.string.e2a_delete_nothing_locked,
        Text.NOTHING_VIRTUAL_AND_LOCKED to R.string.e2a_delete_nothing_virtual_locked,
        Text.NOTHING_SMART_ALBUMS to R.string.e2a_delete_nothing_smart_albums,
    )
}
