package net.umnia.dualtube

import org.junit.Assert.assertEquals
import org.junit.Assert.assertNull
import org.junit.Test

/** Places in a real video where YouTube's English ran ahead of the German. */
class DisplacedSentenceTest {
    private fun lines(name: String) =
        decodeCaptions(javaClass.classLoader!!.getResourceAsStream("dualtube/$name.vtt")!!.readBytes())

    private fun rows(name: String) = buildRows(lines("$name-de"), lines("$name-en"), joinSentences = false)

    private fun rowContaining(name: String, german: String) = rows(name).first { german in it.original }

    @Test
    fun joinsTheLinesOfASentenceThatEnglishReordered() {
        val row = rowContaining("hotel", "Kieler Kaufmann")

        assertEquals(
            "* Vogelgezwitscher * Auf einer Anhöhe unweit der Förde liegt das Traditionshotel Kieler Kaufmann.",
            row.original,
        )
        assertEquals(
            "* Birdsong * The traditional hotel Kieler Kaufmann is located on a hill not far from the fjord.",
            row.translation,
        )
    }

    @Test
    fun goesBackAsFarAsTheEnglishSentenceStarts() {
        val row = rowContaining("salad", "Arbeitstag")

        assertEquals(
            "Er ist hier der Küchenchef. Mit den Vorbereitungen der Salatbar fängt für Marco Eckstedt der Arbeitstag an.",
            row.original,
        )
        assertEquals(
            "He is the head chef here. Marco Eckstedt's workday begins with the preparation of the salad bar.",
            row.translation,
        )
    }

    @Test
    fun onlyTidiesThePeriodWhenNothingMoved() {
        val row = rowContaining("look", "durch")

        assertEquals("Ich schaue schon mal ein bisschen durch.", row.original)
        assertEquals("I'll take a look around.", row.translation)
    }

    @Test
    fun aLonePeriodWithNothingToJoinIsNotShown() {
        val rows = buildRows(
            listOf(CaptionLine(0, 1_000, "Fertig."), CaptionLine(1_000, 2_000, "Los.")),
            listOf(CaptionLine(0, 1_000, "Done."), CaptionLine(1_000, 2_000, ".")),
            joinSentences = false,
        )

        assertNull(rows[1].translation)
    }

    @Test
    fun frenchSpacingBeforeAQuestionMarkIsLeftAlone() {
        val rows = buildRows(
            listOf(CaptionLine(0, 1_000, "Wie geht's?")),
            listOf(CaptionLine(0, 1_000, "Comment ça va ?")),
            joinSentences = false,
        )

        assertEquals("Comment ça va ?", rows[0].translation)
    }
}
