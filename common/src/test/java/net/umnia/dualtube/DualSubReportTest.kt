package net.umnia.dualtube

import org.junit.Assert.assertFalse
import org.junit.Assert.assertTrue
import org.junit.Test

class DualSubReportTest {
    @Test
    fun keepsStepsOfTheLatestVideoOnly() {
        DualSubReport.begin("one")
        DualSubReport.step("first video step")
        DualSubReport.begin("two")
        DualSubReport.step("second video step")

        val text = DualSubReport.text()

        assertTrue(text.contains("two") && text.contains("second video step"))
        assertFalse(text.contains("first video step"))
    }

    @Test
    fun rewritesALiveLineInsteadOfRepeatingIt() {
        DualSubReport.begin("v")
        DualSubReport.live("req", "HTTP 429, 1 tries")
        DualSubReport.live("req", "HTTP 429, 2 tries")

        val text = DualSubReport.text()

        assertTrue(text.contains("2 tries"))
        assertFalse(text.contains("1 tries"))
        DualSubReport.endLive("req")
        assertTrue(DualSubReport.text().contains("2 tries"))
        assertFalse(DualSubReport.text().contains("Ongoing"))
    }

    @Test
    fun keepsOnlyTheLastSixtySteps() {
        DualSubReport.begin("v")
        repeat(100) { DualSubReport.step("step $it") }

        val text = DualSubReport.text()

        assertFalse(text.contains("step 0\n") || text.endsWith("step 0"))
        assertTrue(text.contains("step 99"))
    }
}
