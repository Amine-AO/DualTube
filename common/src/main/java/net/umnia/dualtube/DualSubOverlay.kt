package net.umnia.dualtube

import android.app.Activity
import android.graphics.Color
import android.graphics.Typeface
import android.text.Spannable
import android.text.SpannableString
import android.text.style.BackgroundColorSpan
import android.util.TypedValue
import android.view.Gravity
import android.view.View
import android.view.ViewGroup
import android.widget.FrameLayout
import android.widget.LinearLayout
import android.widget.TextView

/** Two separate lines drawn over the player, so each keeps its own style and place. */
class DualSubOverlay(val activity: Activity, private val settings: DualSubSettings) {
    private val original = line(Color.WHITE, ORIGINAL_SP)
    private val translation = line(TRANSLATION_COLOR, TRANSLATION_SP)
    private val box = LinearLayout(activity).apply {
        orientation = LinearLayout.VERTICAL
        gravity = Gravity.CENTER_HORIZONTAL
        isFocusable = false
    }

    init {
        val params = FrameLayout.LayoutParams(
            ViewGroup.LayoutParams.MATCH_PARENT,
            ViewGroup.LayoutParams.WRAP_CONTENT,
            Gravity.BOTTOM,
        )
        activity.findViewById<ViewGroup>(android.R.id.content).addView(box, params)
        applySettings()
    }

    fun applySettings() {
        box.removeAllViews()
        val lines = if (settings.translationOnTop) listOf(translation, original) else listOf(original, translation)
        lines.forEach { box.addView(it, LinearLayout.LayoutParams(-2, -2).apply { topMargin = dp(4) }) }
        original.setTextSize(TypedValue.COMPLEX_UNIT_SP, ORIGINAL_SP * settings.textScale)
        translation.setTextSize(TypedValue.COMPLEX_UNIT_SP, TRANSLATION_SP * settings.textScale)
    }

    /** [raised] keeps the text clear of the player controls. */
    fun show(row: Row?, raised: Boolean) {
        box.visibility = if (row == null) View.GONE else View.VISIBLE
        if (row == null) return

        setText(original, row.original)
        val translated = row.translation?.takeUnless { it.equals(row.original, ignoreCase = true) }
        setText(translation, translated.orEmpty())
        // Invisible rather than gone: revealing it must not move the original.
        translation.visibility = if (settings.showTranslation && translated != null) View.VISIBLE else View.INVISIBLE

        val bottom = dp(if (raised) RAISED_DP else BOTTOM_DP)
        val params = box.layoutParams as FrameLayout.LayoutParams
        if (params.bottomMargin != bottom) {
            params.bottomMargin = bottom
            box.layoutParams = params
        }
    }

    fun remove() {
        (box.parent as? ViewGroup)?.removeView(box)
    }

    private fun setText(view: TextView, text: String) {
        if (view.tag == text) return
        view.tag = text
        view.text = SpannableString(text).apply {
            setSpan(BackgroundColorSpan(BACKGROUND_COLOR), 0, length, Spannable.SPAN_EXCLUSIVE_EXCLUSIVE)
        }
    }

    private fun line(color: Int, sizeSp: Float) = TextView(activity).apply {
        setTextColor(color)
        setTextSize(TypedValue.COMPLEX_UNIT_SP, sizeSp)
        typeface = Typeface.DEFAULT_BOLD
        gravity = Gravity.CENTER
        maxWidth = (resources.displayMetrics.widthPixels * 0.86f).toInt()
        setShadowLayer(4f, 0f, 2f, Color.BLACK)
    }

    private fun dp(value: Int) = (value * activity.resources.displayMetrics.density).toInt()

    private companion object {
        const val ORIGINAL_SP = 24f
        const val TRANSLATION_SP = 20f
        const val BOTTOM_DP = 28
        const val RAISED_DP = 300 // above a two-line video title
        val TRANSLATION_COLOR = Color.parseColor("#FFE98A")
        val BACKGROUND_COLOR = Color.parseColor("#B3000000")
    }
}
