package net.umnia.dualtube

import org.junit.Assert.assertEquals
import org.junit.Assert.assertNull
import org.junit.Test

class TranscriptTest {
    private val rows = listOf(
        Row(1_000, 3_000, "eins", "one"),
        Row(4_000, 6_000, "zwei", "two"),
        Row(20_000, 22_000, "drei", "three"),
    )

    @Test
    fun replayGoesToTheStartOfThisLineThenThePreviousOne() {
        assertEquals(4_000L, replayTarget(rows, 5_900))
        assertEquals(1_000L, replayTarget(rows, 4_200))
        assertEquals(1_000L, replayTarget(rows, 1_100))
        assertNull(replayTarget(rows, 500))
    }

    @Test
    fun nextJumpsToTheFollowingLine() {
        assertEquals(1_000L, nextTarget(rows, 0))
        assertEquals(20_000L, nextTarget(rows, 4_500))
        assertNull(nextTarget(rows, 21_000))
    }

    @Test
    fun shortGapsKeepTheLineUpButLongOnesClearIt() {
        assertEquals("eins", visibleRow(rows, 3_500)?.original)
        assertNull(visibleRow(rows, 10_000))
    }

    @Test
    fun aCueWithoutADurationLastsUntilTheNext() {
        val clipped = clipOverlaps(listOf(CaptionLine(0, 0, "a"), CaptionLine(900, 900, "b")))

        assertEquals(listOf(900L, 1_900L), clipped.map { it.endMs })
    }
}
