package net.umnia.dualtube

import android.content.Context

class DualSubSettings(context: Context) {
    private val preferences = context.applicationContext.getSharedPreferences("dualtube", Context.MODE_PRIVATE)

    var enabled: Boolean
        get() = preferences.getBoolean("enabled", true)
        set(value) = preferences.edit().putBoolean("enabled", value).apply()

    var targetLanguage: String
        get() = preferences.getString("target", "en") ?: "en"
        set(value) = preferences.edit().putString("target", value).apply()

    var textScale: Float
        get() = preferences.getFloat("scale", 1f)
        set(value) = preferences.edit().putFloat("scale", value).apply()

    var translationOnTop: Boolean
        get() = preferences.getBoolean("translation_on_top", false)
        set(value) = preferences.edit().putBoolean("translation_on_top", value).apply()

    var showTranslation: Boolean
        get() = preferences.getBoolean("show_translation", true)
        set(value) = preferences.edit().putBoolean("show_translation", value).apply()

    var remoteControlsLines: Boolean
        get() = preferences.getBoolean("remote_lines", true)
        set(value) = preferences.edit().putBoolean("remote_lines", value).apply()
}
