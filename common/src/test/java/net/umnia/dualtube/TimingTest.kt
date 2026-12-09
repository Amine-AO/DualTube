package net.umnia.dualtube

import org.junit.Assert.assertEquals
import org.junit.Test

class TimingTest {
    private val speech = (0 until 40).map { CaptionLine(it * 3_000L, it * 3_000L + 2_000, "line $it") }

    private fun moved(byMs: Long) = speech.map { it.copy(startMs = it.startMs + byMs, endMs = it.endMs + byMs) }

    @Test
    fun findsNoShiftWhenInStep() {
        assertEquals(0L, bestOffsetMs(speech, speech))
    }

    @Test
    fun findsALateTrack() {
        assertEquals(700L, bestOffsetMs(speech, moved(700)))
    }

    @Test
    fun findsAnEarlyTrack() {
        assertEquals(-1_200L, bestOffsetMs(speech, moved(-1_200)))
    }

    @Test
    fun measuresEachPart() {
        assertEquals(listOf(500L), offsetsByPart(speech, moved(500)))
    }

    @Test
    fun movesALateTrackBack() {
        assertEquals(speech, alignedTo(speech, moved(800)))
    }

    @Test
    fun splitsALineAtTheEndOfASentence() {
        val line = CaptionLine(0, 3_000, "abrazan. El bebé tiene su cena. Cada")
        val pieces = splitAtSentences(listOf(line))

        assertEquals(listOf("abrazan.", "El bebé tiene su cena.", "Cada"), pieces.map { it.text })
        assertEquals(0L, pieces.first().startMs)
        assertEquals(3_000L, pieces.last().endMs)
        assertEquals(pieces[0].endMs, pieces[1].startMs)
    }

    @Test
    fun leavesAWholeSentenceAlone() {
        val line = CaptionLine(0, 2_000, "Hola, mundo.")
        assertEquals(listOf(line), splitAtSentences(listOf(line)))
    }

    @Test
    fun splitsJapaneseWithoutSpaces() {
        val pieces = splitAtSentences(listOf(CaptionLine(0, 3_000, "メスを見つけなければならない。あそこにいた。オスが鳴く")))
        assertEquals(listOf("メスを見つけなければならない。", "あそこにいた。", "オスが鳴く"), pieces.map { it.text })
    }

    @Test
    fun splitsAtTheDevanagariFullStop() {
        val pieces = splitAtSentences(listOf(CaptionLine(0, 3_000, "मेंढक यहाँ-वहाँ हर जगह हैं। इसे देखना")))
        assertEquals(listOf("मेंढक यहाँ-वहाँ हर जगह हैं।", "इसे देखना"), pieces.map { it.text })
    }

    @Test
    fun keepsADecimalNumberWhole() {
        assertEquals(1, splitAtSentences(listOf(CaptionLine(0, 3_000, "It weighs 3.5 kilos and"))).size)
    }
}
