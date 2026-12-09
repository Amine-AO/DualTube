package net.umnia.dualtube

import org.junit.Assert.assertEquals
import org.junit.Assert.assertTrue
import org.junit.Test

class SentenceMatchTest {
    private val english = listOf(
        CaptionLine(0, 2_500, "The nest is quiet"),
        CaptionLine(2_500, 5_000, "and mother and father embrace."),
        CaptionLine(5_000, 7_500, "Baby has its dinner."),
        CaptionLine(7_500, 10_000, "Every night is the same."),
    )
    // The dub's lines drift a little and cut sentences in other places.
    private val spanish = listOf(
        CaptionLine(0, 2_400, "El nido está tranquilo y padre y madre"),
        CaptionLine(2_400, 6_500, "se abrazan. El bebé tiene su cena."),
        CaptionLine(6_500, 9_500, "Cada noche es igual."),
    )

    private fun rowsOf(lines: List<CaptionLine>) = lines.map { Row(it.startMs, it.endMs, it.text, null) }

    @Test
    fun pairsWholeSentencesAroundTheSameTime() {
        val paired = withSentenceTranslations(rowsOf(english), english, spanish)

        assertEquals(
            listOf("El nido está tranquilo", "y padre y madre se abrazan.", "El bebé tiene su cena.", "Cada noche es igual."),
            paired.map { it.translation },
        )
    }

    @Test
    fun spreadsOneSentenceOverTwoItTranslates() {
        val ours = listOf(
            CaptionLine(0, 3_000, "She plucks the strands to imitate struggling prey."),
            CaptionLine(3_000, 5_500, "Drawing the spider in to its death."),
        )
        val theirs = listOf(
            CaptionLine(0, 5_000, "Sie zupft an den Fäden, um zappelnde Beute zu imitieren, und lockt die Spinne heran."),
        )

        val paired = withSentenceTranslations(rowsOf(ours), ours, theirs)

        assertTrue(paired.all { !it.translation.isNullOrEmpty() })
        assertEquals(theirs[0].text, paired.joinToString(" ") { it.translation!! })
    }

    @Test
    fun leavesASentenceFarAwayInTimeUnpaired() {
        val ours = listOf(CaptionLine(0, 2_000, "Hello."), CaptionLine(30_000, 32_000, "Goodbye."))
        val theirs = listOf(CaptionLine(0, 2_000, "Hola."))

        assertEquals(listOf(SentencePair(0..0, 0..0)), matchInOrder(ours, theirs))
    }

    @Test
    fun keepsInStepWhenTheTracksStretchOverAPauseDifferently() {
        // From a real video: the dub stretches its line back over a pause, 8 s early.
        val ours = listOf(
            CaptionLine(435_000, 446_870, "He's had enough."),
            CaptionLine(446_880, 462_750, "Time for a rest with mother."),
            CaptionLine(462_760, 466_000, "And this is his reward."),
            CaptionLine(466_000, 475_750, "Ripe mangoes, sweet and juicy."),
        )
        val theirs = listOf(
            CaptionLine(432_986, 438_657, "Er hat genug."),
            CaptionLine(438_657, 454_399, "Zeit für eine Rast bei der Mutter."),
            CaptionLine(454_399, 466_299, "Und das ist seine Belohnung."),
            CaptionLine(466_299, 474_406, "Reife Mangos, süß und saftig."),
        )

        assertEquals((0..3).map { SentencePair(it..it, it..it) }, matchInOrder(ours, theirs))
    }

    @Test
    fun coversALongUnpunctuatedSentenceWithAllTheTranslationsOfIt() {
        // Auto-generated captions without sentence marks: one long "sentence" against three.
        val ours = listOf(
            CaptionLine(0, 12_000, "so the nest is quiet and mother and father embrace baby has its dinner every night is the same"),
        )
        val theirs = listOf(
            CaptionLine(0, 4_000, "The nest is quiet and mother and father embrace."),
            CaptionLine(4_000, 8_000, "Baby has its dinner."),
            CaptionLine(8_000, 12_000, "Every night is the same."),
        )

        assertEquals(listOf(SentencePair(0..0, 0..2)), matchInOrder(ours, theirs))
    }

    @Test
    fun makesWholeSentences() {
        assertEquals(
            listOf("El nido está tranquilo y padre y madre se abrazan.", "El bebé tiene su cena.", "Cada noche es igual."),
            sentences(spanish).map { it.text },
        )
    }

    @Test
    fun matchesOneToOneWhenInStep() {
        val a = listOf(CaptionLine(0, 1_000, "A."), CaptionLine(2_000, 3_000, "B."))
        assertEquals(listOf(SentencePair(0..0, 0..0), SentencePair(1..1, 1..1)), matchInOrder(a, a))
    }
}
