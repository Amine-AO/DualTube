package net.umnia.dualtube

import android.content.Context
import com.liskovsoft.mediaserviceinterfaces.data.MediaSubtitle
import com.liskovsoft.smartyoutubetv2.common.R
import com.liskovsoft.smartyoutubetv2.common.app.models.playback.ui.OptionItem
import com.liskovsoft.smartyoutubetv2.common.app.models.playback.ui.UiOptionItem
import com.liskovsoft.smartyoutubetv2.common.app.presenters.AppDialogPresenter

/** The "Dual subtitles" dialog, opened from SmartTube's captions menu. */
class DualSubMenu(
    private val context: Context,
    private val settings: DualSubSettings,
    private val tracks: List<MediaSubtitle>,
    private val chosenSource: MediaSubtitle?,
    private val onSourceChosen: (MediaSubtitle?) -> Unit,
    private val onChanged: () -> Unit,
    private val onLayoutChanged: () -> Unit,
) {
    fun appendEntry(dialog: AppDialogPresenter) {
        val title = context.getString(R.string.dualtube_title)
        dialog.appendSingleButton(UiOptionItem.from(title) { show(dialog, title) })
        val diagnostics = context.getString(R.string.dualtube_diagnostics)
        dialog.appendSingleButton(UiOptionItem.from(diagnostics) {
            dialog.appendLongTextCategory(diagnostics, UiOptionItem.from(DualSubReport.text()))
            dialog.showDialog(diagnostics)
        })
    }

    private fun show(dialog: AppDialogPresenter, title: String) {
        dialog.appendSingleSwitch(
            toggle(R.string.dualtube_enabled, settings.enabled) { settings.enabled = it },
        )
        dialog.appendRadioCategory(context.getString(R.string.dualtube_translate_to), targetOptions())
        dialog.appendRadioCategory(context.getString(R.string.dualtube_video_language), sourceOptions())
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
        dialog.showDialog(title)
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

    private fun targetOptions(): List<OptionItem> {
        return ordered(TrackPicker.targets(tracks)).map { (code, name) ->
            radio(name, code == settings.targetLanguage) { settings.targetLanguage = code }
        }
    }

    private fun sourceOptions(): List<OptionItem> {
        val automatic = radio(context.getString(R.string.dualtube_automatic), chosenSource == null) {
            onSourceChosen(null)
        }
        return listOf(automatic) + TrackPicker.originals(tracks).map { track ->
            radio(track.name?.trimEnd('*') ?: track.languageCode, track.baseUrl == chosenSource?.baseUrl) {
                onSourceChosen(track)
            }
        }
    }

    private fun sizeOptions(): List<OptionItem> =
        listOf(0.8f, 1f, 1.2f, 1.4f).map { scale ->
            radio("${(scale * 100).toInt()}%", scale == settings.textScale, onLayoutChanged) { settings.textScale = scale }
        }

    companion object {
        /** The common languages first, the rest as YouTube lists them. */
        fun ordered(languages: List<Pair<String, String>>): List<Pair<String, String>> =
            languages.sortedBy { language ->
                COMMON_LANGUAGES.indexOf(language.first).takeIf { it >= 0 } ?: COMMON_LANGUAGES.size
            }

        private val COMMON_LANGUAGES = listOf("en", "fr", "ar", "es", "de", "tr", "it", "pt", "ru", "uk", "pl", "zh-Hans")
    }
}
