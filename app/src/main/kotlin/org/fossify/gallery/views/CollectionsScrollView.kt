package org.fossify.gallery.views

import android.content.Context
import android.util.AttributeSet
import android.view.MotionEvent
import android.widget.HorizontalScrollView

/**
 * Vodorovne posuvný riadok Zbierky (E1a krok 2, A2). Gesto, ktoré začne na riadku, patrí riadku: rodičia (pager
 * kariet) ho nesmú prevziať, preto riadok pri dotyku požiada predkov, aby gesto nezachytávali – kartu tak
 * nikdy neprepne, ani keď sa čipy zmestia a riadok sa nemá kam posunúť. Mimo riadku potiahnutie medzi kartami
 * funguje ďalej (príznak platí len do konca tohto gesta).
 */
class CollectionsScrollView(context: Context, attrs: AttributeSet?) : HorizontalScrollView(context, attrs) {

    override fun dispatchTouchEvent(ev: MotionEvent): Boolean {
        if (ev.actionMasked == MotionEvent.ACTION_DOWN) {
            parent?.requestDisallowInterceptTouchEvent(true)
        }
        return super.dispatchTouchEvent(ev)
    }
}
