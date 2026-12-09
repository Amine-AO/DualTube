package net.umnia.dualtube

import android.content.Context
import com.liskovsoft.mediaserviceinterfaces.data.MediaSubtitle
import com.liskovsoft.smartyoutubetv2.common.R
import com.liskovsoft.smartyoutubetv2.common.app.models.playback.ui.OptionItem
import com.liskovsoft.smartyoutubetv2.common.app.models.playback.ui.UiOptionItem
import com.liskovsoft.smartyoutubetv2.common.app.presenters.AppDialogPresenter

/** How the captions panel draws a list where one row is ticked; without it, SmartTube's radio lists. */
interface ChoiceStyle {
    fun choice(item: OptionItem, chosen: Chosen): OptionItem
    /** A row that shows its current value on a second line. */
    fun withValue(item: OptionItem, value: Value): OptionItem
    /** After a row was picked, so the tick can move. */
    fun made()

    fun interface Chosen {
        fun get(): Boolean
    }

    fun interface Value {
        fun get(): CharSequence?
    }
}

/**
 * The rows and pages behind the captions panel: Translation (when, and into which
 * language), Show, Appearance, Subtitle details, and the one-off "Translate this video
 * now". The panel itself lists the tracks.
 */
class DualSubMenu(
    private val context: Context,
    private val settings: DualSubSettings,
    private val tracks: List<MediaSubtitle>,
    private val onChanged: () -> Unit,
    private val onLayoutChanged: () -> Unit,
    private val canTranslateNow: () -> Boolean,
    private val translateNow: () -> Unit,
) {
    val translationTitle: String get() = context.getString(R.string.dualtube_translation)
    val languageTitle: String get() = context.getString(R.string.dualtube_translate_to)
    val modeTitle: String get() = context.getString(R.string.dualtube_mode)
    val displayTitle: String get() = context.getString(R.string.dualtube_display)
    val moreTitle: String get() = context.getString(R.string.dualtube_more)
    val appearanceTitle: String get() = context.getString(R.string.dualtube_appearance)
    val detailsTitle: String get() = context.getString(R.string.dualtube_diagnostics)
    val translateNowTitle: String get() = context.getString(R.string.dualtube_translate_now)

    /** The language, for the row that opens the list of languages. */
    fun languageSummary(): String =
        TrackPicker.targets(tracks).firstOrNull { it.first == settings.targetLanguage }?.second
            ?: java.util.Locale.forLanguageTag(settings.targetLanguage).getDisplayLanguage(java.util.Locale.ENGLISH)

    fun modeSummary(): String = modeLabel(settings.translationMode).substringBefore(" (")

    /** "Spanish · Only when ready-made", for the row that opens the Translation page. */
    fun translationSummary(): String =
        if (settings.translationMode == TranslationMode.OFF) modeSummary() else "${languageSummary()} · ${modeSummary()}"

    fun displaySummary(): String = displayLabel(context, settings.displayMode)

    /** When to translate, ticked on the page itself, and a row for the language. */
    fun showTranslation(dialog: AppDialogPresenter, style: ChoiceStyle?) {
        appendChoices(dialog, modeTitle, modeOptions(), style)
        val language = UiOptionItem.from(languageTitle) { showLanguages(dialog, style) }
        dialog.appendSingleButton(style?.withValue(language) { languageSummary() } ?: language)
        dialog.showDialog(translationTitle)
    }

    fun showLanguages(dialog: AppDialogPresenter, style: ChoiceStyle?) {
        val options = ordered(TrackPicker.targets(tracks)).map { (code, name) ->
            Triple(name, { code == settings.targetLanguage }, { settings.targetLanguage = code })
        }
        appendChoices(dialog, languageTitle, options, style)
        dialog.showDialog(languageTitle)
    }

    fun showDisplay(dialog: AppDialogPresenter, style: ChoiceStyle?) {
        val options = DisplayMode.values().map { mode ->
            Triple(displayLabel(context, mode), { mode == settings.displayMode }, { settings.displayMode = mode })
        }
        appendChoices(dialog, displayTitle, options, style, after = onLayoutChanged)
        dialog.showDialog(displayTitle)
    }

    private fun modeOptions() = TranslationMode.values().map { mode ->
        Triple(modeLabel(mode), { mode == settings.translationMode }, { settings.translationMode = mode })
    }

    private fun modeLabel(mode: TranslationMode): String = context.getString(
        when (mode) {
            TranslationMode.READY_MADE -> R.string.dualtube_mode_ready_made
            TranslationMode.ALWAYS -> R.string.dualtube_mode_always
            TranslationMode.OFF -> R.string.dualtube_mode_off
        },
    )

    /** The rows of a list where one is ticked: [after] runs once a row was picked. */
    private fun appendChoices(
        dialog: AppDialogPresenter,
        title: String,
        options: List<Triple<String, () -> Boolean, () -> Unit>>,
        style: ChoiceStyle?,
        after: () -> Unit = onChanged,
    ) {
        if (style == null) {
            dialog.appendRadioCategory(title, options.map { (label, chosen, select) -> radio(label, chosen(), after, select) })
            return
        }
        options.forEach { (label, chosen, select) ->
            val item = UiOptionItem.from(label, {
                select()
                after()
                style.made()
            }, chosen())
            dialog.appendSingleSwitch(style.choice(item, ChoiceStyle.Chosen { chosen() }))
        }
    }

    fun showAppearance(dialog: AppDialogPresenter) {
        dialog.appendRadioCategory(context.getString(R.string.dualtube_text_size), sizeOptions())
        dialog.appendSingleSwitch(
            toggle(R.string.dualtube_translation_on_top, settings.translationOnTop, onLayoutChanged) {
                settings.translationOnTop = it
            },
        )
        dialog.appendSingleSwitch(
            toggle(R.string.dualtube_remote, settings.remoteControlsLines, onLayoutChanged) {
                settings.remoteControlsLines = it
            },
        )
        dialog.showDialog(appearanceTitle)
    }

    fun showDetails(dialog: AppDialogPresenter) {
        dialog.appendLongTextCategory(detailsTitle, UiOptionItem.from(DualSubReport.text()))
        dialog.showDialog(detailsTitle)
    }

    fun canTranslateNow(): Boolean = canTranslateNow.invoke()

    fun translateNow() = translateNow.invoke()

    /** Plain rows for SmartTube's own captions menu; the captions panel draws its own. */
    fun appendEntries(dialog: AppDialogPresenter) {
        dialog.appendSingleButton(UiOptionItem.from(translationTitle) { showTranslation(dialog, null) })
        dialog.appendSingleButton(UiOptionItem.from(displayTitle) { showDisplay(dialog, null) })
        if (canTranslateNow()) dialog.appendSingleButton(UiOptionItem.from(translateNowTitle) { translateNow() })
        dialog.appendSingleButton(UiOptionItem.from(appearanceTitle) { showAppearance(dialog) })
        dialog.appendSingleButton(UiOptionItem.from(detailsTitle) { showDetails(dialog) })
    }

    private fun toggle(label: Int, checked: Boolean, after: () -> Unit = onChanged, store: (Boolean) -> Unit): OptionItem =
        UiOptionItem.from(context.getString(label), { option ->
            store(option.isSelected)
            after()
        }, checked)

    private fun radio(label: String, checked: Boolean, after: () -> Unit = onChanged, select: () -> Unit): OptionItem =
        UiOptionItem.from(label, {
            select()
            after()
        }, checked)

    private fun sizeOptions(): List<OptionItem> =
        listOf(0.8f, 1f, 1.2f, 1.4f).map { scale ->
            radio("${(scale * 100).toInt()}%", scale == settings.textScale, onLayoutChanged) { settings.textScale = scale }
        }

    companion object {
        fun displayLabel(context: Context, mode: DisplayMode): String = context.getString(
            when (mode) {
                DisplayMode.BOTH -> R.string.dualtube_display_both
                DisplayMode.ORIGINAL_ONLY -> R.string.dualtube_display_original
                DisplayMode.TRANSLATION_ONLY -> R.string.dualtube_display_translation
            },
        )

        /** The common languages first, the rest as YouTube lists them. */
        fun ordered(languages: List<Pair<String, String>>): List<Pair<String, String>> =
            languages.sortedBy { language ->
                COMMON_LANGUAGES.indexOf(language.first).takeIf { it >= 0 } ?: COMMON_LANGUAGES.size
            }

        private val COMMON_LANGUAGES = listOf("en", "fr", "ar", "es", "de", "tr", "it", "pt", "ru", "uk", "pl", "zh-Hans")
    }
}
