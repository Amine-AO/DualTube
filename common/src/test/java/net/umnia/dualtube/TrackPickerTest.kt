package net.umnia.dualtube

import com.liskovsoft.mediaserviceinterfaces.data.MediaSubtitle
import org.junit.Assert.assertEquals
import org.junit.Assert.assertNull
import org.junit.Test

class TrackPickerTest {
    private class Track(
        private val language: String,
        private val kind: String?,
        private val url: String = "https://yt/timedtext?lang=$language&kind=$kind",
    ) : MediaSubtitle {
        override fun getBaseUrl() = url
        override fun isTranslatable() = true
        override fun getLanguageCode() = language
        override fun getVssId() = language
        override fun getName() = "$language*"
        override fun getMimeType() = "text/vtt"
        override fun getCodecs() = "wvtt"
        override fun getType() = kind
    }

    @Test
    fun prefersManualCaptionsInTheSpokenLanguage() {
        val tracks = listOf(Track("en", null), Track("de-DE", null), Track("de", "asr"))

        assertEquals("de-DE", TrackPicker.source(tracks, "en")?.languageCode)
    }

    @Test
    fun worksForAnySpokenLanguage() {
        val tracks = listOf(Track("de", null), Track("ja", "asr"))

        assertEquals("ja", TrackPicker.source(tracks, "en")?.languageCode)
    }

    @Test
    fun withoutAutoCaptionsTakesOneThatIsNotTheTargetLanguage() {
        val tracks = listOf(Track("en", null), Track("es", null))

        assertEquals("es", TrackPicker.source(tracks, "en")?.languageCode)
    }

    @Test
    fun ignoresTranslationsAndAutoDubTranscripts() {
        val dub = Track("ar", "asr", "https://yt/timedtext?lang=ar&variant=timing-optimized")
        val translated = Track("en", "asr", "https://yt/timedtext?lang=de&tlang=en")
        val tracks = listOf(dub, translated, Track("de", "asr"))

        assertEquals("de", TrackPicker.source(tracks, "en")?.languageCode)
        assertEquals(listOf("en" to "en"), TrackPicker.targets(tracks))
    }

    @Test
    fun translatesFromTheSourceTrack() {
        val source = Track("de", null, "https://yt/timedtext?lang=de")

        assertEquals("https://yt/timedtext?lang=de&tlang=en", TrackPicker.translationUrl(source, "en"))
    }

    @Test
    fun findsAHumanTranslationButNotAnAutoOne() {
        assertEquals("en", TrackPicker.humanTranslation(listOf(Track("en", null)), "en")?.languageCode)
        assertNull(TrackPicker.humanTranslation(listOf(Track("en", "asr")), "en"))
    }
}
