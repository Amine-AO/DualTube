package net.umnia.dualtube

import android.app.Activity
import android.graphics.Color
import android.graphics.Typeface
import android.graphics.drawable.GradientDrawable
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

    // A short message at the top, where it can't cover the lines (a toast sits at the bottom).
    private val notice = TextView(activity).apply {
        setTextColor(Color.WHITE)
        setTextSize(TypedValue.COMPLEX_UNIT_SP, NOTICE_SP)
        typeface = Typeface.DEFAULT_BOLD
        setPadding(dp(18), dp(8), dp(18), dp(8))
        background = GradientDrawable().apply {
            setColor(BACKGROUND_COLOR)
            cornerRadius = dp(20).toFloat()
        }
        visibility = View.GONE
        isFocusable = false
    }
    private val hideNotice = Runnable { notice.visibility = View.GONE }

    init {
        val params = FrameLayout.LayoutParams(
            ViewGroup.LayoutParams.MATCH_PARENT,
            ViewGroup.LayoutParams.WRAP_CONTENT,
            Gravity.BOTTOM,
        )
        val content = activity.findViewById<ViewGroup>(android.R.id.content)
        content.addView(box, params)
        content.addView(
            notice,
            FrameLayout.LayoutParams(ViewGroup.LayoutParams.WRAP_CONTENT, ViewGroup.LayoutParams.WRAP_CONTENT, Gravity.TOP or Gravity.CENTER_HORIZONTAL)
                .apply { topMargin = dp(NOTICE_TOP_DP) },
        )
        applySettings()
    }

    /** Shown for a moment at the top of the screen. */
    fun showNotice(text: String) {
        notice.text = text
        notice.visibility = View.VISIBLE
        notice.removeCallbacks(hideNotice)
        notice.postDelayed(hideNotice, NOTICE_MS)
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
        val shown = linesToShow(settings.displayMode, settings.flipped, translated != null)
        original.visibility = if (shown.original) View.VISIBLE else View.GONE
        // Invisible rather than gone: revealing it must not move the original.
        translation.visibility = if (shown.translation) View.VISIBLE else View.INVISIBLE

        val bottom = dp(if (raised) RAISED_DP else BOTTOM_DP)
        val params = box.layoutParams as FrameLayout.LayoutParams
        if (params.bottomMargin != bottom) {
            params.bottomMargin = bottom
            box.layoutParams = params
        }
    }

    fun remove() {
        notice.removeCallbacks(hideNotice)
        (notice.parent as? ViewGroup)?.removeView(notice)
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
        const val NOTICE_SP = 18f
        const val NOTICE_TOP_DP = 48
        const val NOTICE_MS = 2000L
        val TRANSLATION_COLOR = Color.parseColor("#FFE98A")
        val BACKGROUND_COLOR = Color.parseColor("#B3000000")
    }
}
