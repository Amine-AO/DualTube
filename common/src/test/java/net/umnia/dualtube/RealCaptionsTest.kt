package net.umnia.dualtube

import org.junit.Assert.assertEquals
import org.junit.Test

/** Excerpts of files YouTube actually sent to the TV: one hand-written, one auto-generated. */
class RealCaptionsTest {
    private fun lines(name: String) =
        decodeCaptions(javaClass.classLoader!!.getResourceAsStream("dualtube/$name.vtt")!!.readBytes())

    @Test
    fun rollingAutoCaptionsKeepEveryLineOnce() {
        assertEquals(
            listOf(
                "Ich habe jetzt schon keinen Bock mehr.",
                "Es ist kalt.",
                "Ja, so hochmotiviert startete ich auf",
                "meine Fahrradweltreise. Meine Eltern",
                "haben noch eine kleine Überraschung",
            ),
            lines("asr-de").map { it.text },
        )
    }

    @Test
    fun autoCaptionsAreJoinedIntoSentencesWithTheirTranslation() {
        val rows = buildRows(lines("asr-de"), lines("asr-to-en"), joinSentences = true)

        assertEquals("Ja, so hochmotiviert startete ich auf meine Fahrradweltreise. Meine Eltern", rows[2].original)
        assertEquals(
            "Yes, I started my cycling world tour with such high motivation. My parents",
            rows[2].translation,
        )
        assertEquals(3800L, rows[2].startMs)
    }

    @Test
    fun handWrittenCaptionsPairOneToOne() {
        val rows = buildRows(lines("manual-de"), lines("manual-to-en"), joinSentences = false)

        assertEquals(5, rows.size)
        assertEquals("Das ist eines der leckersten Krustentiere.", rows[1].original)
        assertEquals("This is one of the tastiest crustaceans.", rows[1].translation)
    }
}
