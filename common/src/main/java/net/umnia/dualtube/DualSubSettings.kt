package net.umnia.dualtube

import android.content.Context

/** How readily a translation is asked for; asking is what YouTube sometimes turns down. */
enum class TranslationMode {
    /** Only a track that is there already (a person's, or YouTube's auto-dub): no waiting. */
    READY_MADE,
    /** And when there is none, YouTube's translation, then Google's. */
    ALWAYS,
    /** The original line only. */
    OFF,
}

/** Which of the two lines are shown. */
enum class DisplayMode {
    BOTH,
    ORIGINAL_ONLY,
    TRANSLATION_ONLY;

    /** What the up arrow swaps to, and back. */
    fun flipped(): DisplayMode = when (this) {
        BOTH -> ORIGINAL_ONLY
        ORIGINAL_ONLY -> BOTH
        TRANSLATION_ONLY -> ORIGINAL_ONLY
    }
}

/** What to draw for a row: with no translation, the original is shown whatever the mode. */
class LinesToShow(val original: Boolean, val translation: Boolean)

fun linesToShow(mode: DisplayMode, flipped: Boolean, hasTranslation: Boolean): LinesToShow {
    if (!hasTranslation) return LinesToShow(original = true, translation = false)
    return when (if (flipped) mode.flipped() else mode) {
        DisplayMode.BOTH -> LinesToShow(original = true, translation = true)
        DisplayMode.ORIGINAL_ONLY -> LinesToShow(original = true, translation = false)
        DisplayMode.TRANSLATION_ONLY -> LinesToShow(original = false, translation = true)
    }
}

class DualSubSettings(context: Context) {
    private val preferences = context.applicationContext.getSharedPreferences("dualtube", Context.MODE_PRIVATE)

    init {
        // The old on/off switch is gone: "Off" in the captions list does the same.
        if (!preferences.getBoolean("enabled", true)) {
            preferences.edit().putBoolean("enabled", true).putBoolean("captions_on", false).apply()
        }
    }

    var translationMode: TranslationMode
        get() = runCatching { TranslationMode.valueOf(preferences.getString("translation_mode", null).orEmpty()) }
            .getOrDefault(TranslationMode.READY_MADE)
        set(value) = preferences.edit().putString("translation_mode", value.name).apply()

    var enabled: Boolean
        get() = preferences.getBoolean("enabled", true)
        set(value) = preferences.edit().putBoolean("enabled", value).apply()

    /** The player's captions button: off hides both lines without unloading them. */
    var captionsOn: Boolean
        get() = preferences.getBoolean("captions_on", true)
        set(value) = preferences.edit().putBoolean("captions_on", value).apply()

    /** The same button on videos already in your language, where they start off. */
    var ownLanguageOn: Boolean
        get() = preferences.getBoolean("own_language_on", false)
        set(value) = preferences.edit().putBoolean("own_language_on", value).apply()

    var targetLanguage: String
        get() = preferences.getString("target", "en") ?: "en"
        set(value) = preferences.edit().putString("target", value).apply()

    var textScale: Float
        get() = preferences.getFloat("scale", 1f)
        set(value) = preferences.edit().putFloat("scale", value).apply()

    var translationOnTop: Boolean
        get() = preferences.getBoolean("translation_on_top", false)
        set(value) = preferences.edit().putBoolean("translation_on_top", value).apply()

    var displayMode: DisplayMode
        get() = runCatching { DisplayMode.valueOf(preferences.getString("display_mode", null).orEmpty()) }
            .getOrDefault(DisplayMode.BOTH)
        set(value) = preferences.edit().putString("display_mode", value.name).apply()

    /** The up arrow: swaps the display mode for now; back to normal with each new video. */
    var flipped: Boolean
        get() = preferences.getBoolean("flipped", false)
        set(value) = preferences.edit().putBoolean("flipped", value).apply()

    /** What is on screen now: the mode, or its swap. */
    val shownMode: DisplayMode get() = if (flipped) displayMode.flipped() else displayMode

    var remoteControlsLines: Boolean
        get() = preferences.getBoolean("remote_lines", true)
        set(value) = preferences.edit().putBoolean("remote_lines", value).apply()
}
