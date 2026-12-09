package net.umnia.dualtube

import android.os.Handler
import android.os.Looper
import android.view.KeyEvent
import android.view.View
import androidx.fragment.app.Fragment
import com.liskovsoft.mediaserviceinterfaces.data.MediaSubtitle
import com.liskovsoft.sharedutils.helpers.MessageHelpers
import com.liskovsoft.sharedutils.mylogger.Log
import com.liskovsoft.sharedutils.rx.RxHelper
import com.liskovsoft.smartyoutubetv2.common.app.models.data.Video
import com.liskovsoft.smartyoutubetv2.common.app.models.playback.BasePlayerController
import com.liskovsoft.smartyoutubetv2.common.app.presenters.AppDialogPresenter
import com.liskovsoft.youtubeapi.service.YouTubeServiceManager
import io.reactivex.disposables.Disposable

class DualSubController : BasePlayerController() {
    private val handler = Handler(Looper.getMainLooper())
    private var work: Disposable? = null
    private var overlay: DualSubOverlay? = null
    private var videoId: String? = null
    private var tracks: List<MediaSubtitle> = emptyList()
    private var chosenSource: MediaSubtitle? = null
    private var rows: List<Row> = emptyList()
    private var ownLanguage = false
    private var controlsFading = false
    private var askNow = false

    private val controlsGone = Runnable {
        controlsFading = false
        if (rows.isNotEmpty()) render()
    }

    private val tick = object : Runnable {
        override fun run() {
            render()
            handler.postDelayed(this, TICK_MS)
        }
    }

    override fun onNewVideo(item: Video?) {
        if (item?.videoId != videoId) {
            // The up arrow hides the translation; one slip shouldn't last for every video.
            settings()?.flipped = false
            askNow = false
            chosenSource = null
            tracks = emptyList()
            stop()
        }
    }

    override fun onVideoLoaded(item: Video?) {
        if (isEmbedPlayer) return // muted previews on the home screen
        videoId = item?.videoId
        reload()
    }

    override fun onEngineReleased() {
        stop()
    }

    override fun onViewDestroyed() {
        stop()
        overlay?.remove()
        overlay = null
    }

    /**
     * The lines move up as soon as the controls appear, and come down only once these have faded.
     *
     * With the arrows busy moving between lines, skipping by seconds is on the timeline,
     * so the controls open there. SmartTube can leave the selector on the last button used.
     */
    override fun onControlsShown(shown: Boolean) {
        handler.removeCallbacks(controlsGone)
        controlsFading = !shown
        if (!shown) handler.postDelayed(controlsGone, CONTROLS_FADE_MS)
        if (shown && rows.isNotEmpty()) render()
        if (shown && controlsLines()) handler.post { focusTimeline() }
    }

    override fun onKeyDown(keyCode: Int): Boolean {
        val player = player ?: return false
        val settings = settings() ?: return false
        // Only while the controls are hidden; otherwise the arrows move between buttons.
        if (!controlsLines() || player.isOverlayShown) return false

        // Just open: SmartTube would also pass this key on and move past the timeline.
        if (keyCode == KeyEvent.KEYCODE_DPAD_DOWN) {
            player.showControls(true)
            return true
        }

        val target = when (keyCode) {
            KeyEvent.KEYCODE_DPAD_LEFT -> replayTarget(rows, player.positionMs)
            KeyEvent.KEYCODE_DPAD_RIGHT -> nextTarget(rows, player.positionMs)
            KeyEvent.KEYCODE_DPAD_UP -> {
                settings.flipped = !settings.flipped
                context?.let { overlay()?.showNotice("Showing: ${DualSubMenu.displayLabel(it, settings.shownMode).lowercase()}") }
                render()
                return true
            }
            else -> null
        } ?: return false

        player.positionMs = target + SEEK_NUDGE_MS
        render()
        return true
    }

    /** Called from SmartTube's own captions menu. */
    fun appendMenuEntry(dialog: AppDialogPresenter) {
        menu()?.appendEntries(dialog)
    }

    /** The pages behind the captions panel. */
    fun menu(): DualSubMenu? {
        val appContext = context ?: return null
        return DualSubMenu(
            appContext,
            DualSubSettings(appContext),
            tracks,
            onChanged = {
                // Changing anything about the lines means wanting to see them.
                DualSubSettings(appContext).captionsOn = true
                reload()
            },
            onLayoutChanged = {
                // Only how the lines look, so nothing is loaded or translated again.
                DualSubSettings(appContext).captionsOn = true
                overlay?.applySettings()
                if (rows.isNotEmpty()) render()
            },
            canTranslateNow = {
                !ownLanguage && rows.isNotEmpty() && rows.none { it.translation != null } &&
                    DualSubSettings(appContext).translationMode != TranslationMode.ALWAYS
            },
            translateNow = {
                askNow = true
                DualSubSettings(appContext).captionsOn = true
                reload()
            },
        )
    }

    /** One line of a list in the captions panel. */
    class Choice(val title: String, private val chosen: () -> Boolean, private val select: () -> Unit) {
        fun isChosen(): Boolean = chosen()
        fun select() = select.invoke()
    }

    /** "Off" and the video's own tracks; empty if there are none to offer. */
    fun captionChoices(offTitle: String, autoSuffix: String): List<Choice> {
        val settings = settings() ?: return emptyList()
        val originals = TrackPicker.originals(tracks)
        if (!settings.enabled || originals.isEmpty()) return emptyList()

        val off = Choice(offTitle, { !isOn(settings) }) {
            if (ownLanguage) settings.ownLanguageOn = false else settings.captionsOn = false
            render()
        }
        return listOf(off) + originals.map { track ->
            val name = track.name?.trimEnd('*') ?: track.languageCode.orEmpty()
            val title = if (TrackPicker.isAutoGenerated(track) && "(" !in name) "$name $autoSuffix" else name
            Choice(title, {
                val shown = chosenSource ?: TrackPicker.source(tracks, settings.targetLanguage)
                isOn(settings) && shown?.baseUrl == track.baseUrl
            }) {
                chosenSource = track
                settings.captionsOn = true
                settings.ownLanguageOn = true
                reload()
            }
        }
    }

    /** Whether the lines are on, or null if this video has none to show. */
    fun captionsState(): Boolean? = if (rows.isEmpty()) null else settings()?.let { isOn(it) }

    /** The captions button. False leaves the press to SmartTube's own subtitles. */
    fun toggleCaptions(): Boolean {
        val settings = settings() ?: return false
        if (rows.isEmpty()) return false
        if (ownLanguage) {
            settings.ownLanguageOn = !settings.ownLanguageOn
        } else {
            settings.captionsOn = !settings.captionsOn
        }
        render()
        return true
    }

    private fun isOn(settings: DualSubSettings) =
        if (ownLanguage) settings.ownLanguageOn else settings.captionsOn

    private fun reload() {
        val id = videoId ?: return
        val appContext = context ?: return
        val settings = DualSubSettings(appContext)
        val loader = DualSubLoader(CaptionDownloader(appContext))
        val target = settings.targetLanguage
        DualSubReport.begin(id)
        stop()
        overlay?.applySettings()

        work = YouTubeServiceManager.instance().mediaItemService.getFormatInfoObserve(id)
            .flatMap { info ->
                tracks = info.subtitles.orEmpty()
                val source = chosenSource ?: TrackPicker.source(tracks, target)
                // Answers twice when the translation takes a while: original lines first.
                RxHelper.create<LoadedCaptions> { emitter ->
                    val loaded = if (settings.enabled && source != null && !info.isLive) {
                        loader.load(id, tracks, source, target, settings.translationMode, askNow, emitter::isDisposed) { emitter.onNext(it) }
                    } else {
                        LoadedCaptions(emptyList())
                    }
                    emitter.onNext(loaded)
                    emitter.onComplete()
                }
            }
            .subscribe(
                { loaded -> start(loaded) },
                { error ->
                    DualSubReport.step("Failed: ${error.message}")
                    report("captions failed: ${error.message}")
                },
            )
    }

    private fun start(loaded: LoadedCaptions) {
        rows = loaded.rows
        ownLanguage = loaded.ownLanguage
        Log.d(TAG, "${rows.size} rows ${loaded.problem.orEmpty()}")
        if (rows.isNotEmpty()) {
            DualSubReport.step("Showing ${rows.size} lines, ${rows.count { it.translation != null }} with a translation, ${rows.count { it.translation == it.original }} the same as the original${loaded.problem?.let { " ($it)" }.orEmpty()}; showing ${settings()?.shownMode?.name?.lowercase()?.replace('_', ' ')}${if (settings()?.flipped == true) " (swapped by the up arrow)" else ""}")
        }
        loaded.problem?.let { report(it) }
        handler.removeCallbacks(tick)
        if (rows.isNotEmpty()) handler.post(tick)
    }

    /** Stops showing and gives SmartTube's own subtitles back. */
    private fun stop() {
        work?.dispose() // drops a result that belongs to the previous video
        handler.removeCallbacks(tick)
        val wasShowing = rows.isNotEmpty()
        rows = emptyList()
        overlay?.show(null, raised = false)
        if (wasShowing) player?.showSubtitles(true)
    }

    private fun render() {
        val player = player ?: return
        val overlay = overlay() ?: return
        // SmartTube turns its subtitles back on after dialogs close, so keep hiding them.
        player.showSubtitles(false)
        // Hidden while browsing suggestions or seeking, where they would cover the thumbnails.
        val hidden = settings()?.let { isOn(it) } == false ||
            player.isInPIPMode || player.isSuggestionsShown || isSeekPreviewShown()
        val row = if (hidden) null else visibleRow(rows, player.positionMs)
        overlay.show(row, raised = player.isOverlayShown || controlsFading)
    }

    private fun overlay(): DualSubOverlay? {
        val activity = (player as? Fragment)?.activity ?: return null
        val current = overlay
        if (current != null && current.activity === activity) return current
        current?.remove()
        return DualSubOverlay(activity, DualSubSettings(activity)).also { overlay = it }
    }

    private fun settings(): DualSubSettings? = context?.let { DualSubSettings(it) }

    // With the captions off there are no lines to move between, so the arrows seek as usual.
    private fun controlsLines(): Boolean =
        rows.isNotEmpty() && settings()?.let { it.remoteControlsLines && isOn(it) } == true

    private fun focusTimeline() {
        if (player?.isSuggestionsShown != false) return
        val activity = (player as? Fragment)?.activity ?: return
        // Leanback's view, looked up by name because this module can't see its ids.
        val id = activity.resources.getIdentifier("playback_progress", "id", activity.packageName)
        activity.findViewById<View>(id)?.requestFocus()
    }

    private fun isSeekPreviewShown(): Boolean {
        val activity = (player as? Fragment)?.activity ?: return false
        // By name, like the timeline above.
        val id = activity.resources.getIdentifier("thumbs_row_wrapper", "id", activity.packageName)
        return activity.findViewById<View>(id)?.visibility == View.VISIBLE
    }

    private fun report(message: String) {
        Log.e(TAG, message)
        context?.let { MessageHelpers.showLongMessage(it, "Dual subtitles: $message") }
    }

    private companion object {
        const val TAG = "DualSub"
        const val TICK_MS = 100L
        const val SEEK_NUDGE_MS = 10L
        const val CONTROLS_FADE_MS = 150L // just over lb_playback_controls_fade_out_ms
    }
}
